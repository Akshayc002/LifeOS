package com.lifeos.finance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lifeos.AbstractIntegrationTest;
import com.lifeos.audit.domain.AuditEventRepository;
import com.lifeos.finance.domain.FinAccountRepository;
import com.lifeos.finance.domain.FinBudgetRepository;
import com.lifeos.finance.domain.FinCategoryRepository;
import com.lifeos.finance.domain.FinInvestmentRepository;
import com.lifeos.finance.domain.FinLiabilityRepository;
import com.lifeos.finance.domain.FinRecurringRuleRepository;
import com.lifeos.finance.domain.FinTransactionRepository;
import com.lifeos.finance.domain.FinTransactionSplitRepository;
import com.lifeos.identity.domain.UserPreferenceRepository;
import com.lifeos.identity.domain.UserRepository;
import com.lifeos.identity.security.AuthRateLimiter;
import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.YearMonth;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

class FinanceCenterIntegrationTest extends AbstractIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private FinTransactionSplitRepository splitRepository;
    @Autowired private FinTransactionRepository transactionRepository;
    @Autowired private FinRecurringRuleRepository recurringRepository;
    @Autowired private FinBudgetRepository budgetRepository;
    @Autowired private FinLiabilityRepository liabilityRepository;
    @Autowired private FinInvestmentRepository investmentRepository;
    @Autowired private FinCategoryRepository categoryRepository;
    @Autowired private FinAccountRepository accountRepository;
    @Autowired private AuditEventRepository auditEventRepository;
    @Autowired private UserPreferenceRepository preferenceRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private AuthRateLimiter rateLimiter;

    private Cookie xsrf;
    private MockHttpSession ownerSession;

    @BeforeEach
    void setupOwner() throws Exception {
        splitRepository.deleteAll();
        transactionRepository.deleteAll();
        recurringRepository.deleteAll();
        budgetRepository.deleteAll();
        liabilityRepository.deleteAll();
        investmentRepository.deleteAll();
        categoryRepository.deleteAll();
        accountRepository.deleteAll();
        auditEventRepository.deleteAll();
        preferenceRepository.deleteAll();
        userRepository.deleteAll();
        rateLimiter.reset("login:127.0.0.1");
        rateLimiter.reset("bootstrap:127.0.0.1");

        MvcResult init = mockMvc.perform(get("/api/v1/auth/status"))
                .andExpect(status().isOk())
                .andReturn();
        xsrf = init.getResponse().getCookie("XSRF-TOKEN");

        MvcResult bootstrap = mockMvc.perform(post("/api/v1/auth/bootstrap")
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "akshay@example.com",
                                  "displayName": "Akshay",
                                  "password": "StrongPassword!123"
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        ownerSession = (MockHttpSession) bootstrap.getRequest().getSession(false);
    }

    @Test
    void decimalLedgerTransfersCsvPreviewSplitsBudgetsAndReportsWork() throws Exception {
        mockMvc.perform(get("/api/v1/finance/accounts")).andExpect(status().isUnauthorized());

        // 1. Create Bank & Wallet accounts
        MvcResult bankRes = mockMvc.perform(post("/api/v1/finance/accounts")
                        .session(ownerSession).cookie(xsrf).header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "HDFC Savings", "accountType": "BANK", "openingBalance": 10000.50}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        String bankId = objectMapper.readTree(bankRes.getResponse().getContentAsString()).get("id").asText();

        MvcResult walletRes = mockMvc.perform(post("/api/v1/finance/accounts")
                        .session(ownerSession).cookie(xsrf).header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "UPI Wallet", "accountType": "WALLET", "openingBalance": 500.00}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        String walletId = objectMapper.readTree(walletRes.getResponse().getContentAsString()).get("id").asText();

        // Load seeded default categories
        MvcResult catsRes = mockMvc.perform(get("/api/v1/finance/categories").session(ownerSession))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode cats = objectMapper.readTree(catsRes.getResponse().getContentAsString());
        String groceriesId = null;
        String utilitiesId = null;
        String salaryId = null;
        for (JsonNode c : cats) {
            if ("Groceries".equals(c.get("name").asText())) groceriesId = c.get("id").asText();
            if ("Utilities".equals(c.get("name").asText())) utilitiesId = c.get("id").asText();
            if ("Salary".equals(c.get("name").asText())) salaryId = c.get("id").asText();
        }
        assertThat(groceriesId).isNotNull();

        LocalDate today = LocalDate.now();
        String ym = YearMonth.from(today).toString();

        // 2. Record Income (50000.00), Transfer (2000.00), and Split Expense (1200.25 = 800.00 + 400.25)
        mockMvc.perform(post("/api/v1/finance/transactions")
                        .session(ownerSession).cookie(xsrf).header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "accountId": "%s",
                                  "categoryId": "%s",
                                  "direction": "INCOME",
                                  "amount": 50000.00,
                                  "txnDate": "%s",
                                  "merchant": "Acme Tech Payroll"
                                }
                                """.formatted(bankId, salaryId, today)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/finance/transactions")
                        .session(ownerSession).cookie(xsrf).header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "accountId": "%s",
                                  "transferAccountId": "%s",
                                  "direction": "TRANSFER",
                                  "amount": 2000.00,
                                  "txnDate": "%s",
                                  "merchant": "Wallet Topup"
                                }
                                """.formatted(bankId, walletId, today)))
                .andExpect(status().isCreated());

        // Invalid split sum must return 400
        mockMvc.perform(post("/api/v1/finance/transactions")
                        .session(ownerSession).cookie(xsrf).header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "accountId": "%s",
                                  "direction": "EXPENSE",
                                  "amount": 1200.25,
                                  "txnDate": "%s",
                                  "merchant": "Supermart",
                                  "splits": [
                                    {"categoryId": "%s", "amount": 500.00}
                                  ]
                                }
                                """.formatted(walletId, today, groceriesId)))
                .andExpect(status().isBadRequest());

        // Valid split expense
        mockMvc.perform(post("/api/v1/finance/transactions")
                        .session(ownerSession).cookie(xsrf).header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "accountId": "%s",
                                  "direction": "EXPENSE",
                                  "amount": 1200.25,
                                  "txnDate": "%s",
                                  "merchant": "Supermart",
                                  "splits": [
                                    {"categoryId": "%s", "amount": 800.00, "notes": "Food"},
                                    {"categoryId": "%s", "amount": 400.25, "notes": "Bulbs"}
                                  ]
                                }
                                """.formatted(walletId, today, groceriesId, utilitiesId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.splits.length()").value(2));

        // 3. Budget + Monthly Report confirms Transfer is excluded from Income/Expense!
        mockMvc.perform(put("/api/v1/finance/budgets")
                        .session(ownerSession).cookie(xsrf).header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"categoryId": "%s", "yearMonth": "%s", "limitAmount": 5000.00}
                                """.formatted(groceriesId, ym)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.spentAmount").value(800.00))
                .andExpect(jsonPath("$.varianceAmount").value(4200.00));

        mockMvc.perform(get("/api/v1/finance/reports/monthly").session(ownerSession).param("month", ym))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.incomeTotal").value(50000.00))
                .andExpect(jsonPath("$.expenseTotal").value(1200.25))
                .andExpect(jsonPath("$.netSavings").value(48799.75))
                .andExpect(jsonPath("$.transferVolume").value(2000.00));

        // 4. CSV Preview detects duplicate against existing Supermart expense on walletId
        String csv = "Date,Description,Debit,Credit\n"
                + today + ",Supermart,1200.25,\n"
                + today + ",Coffee House,250.00,\n";
        MockMultipartFile csvFile = new MockMultipartFile(
                "file", "statement.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8));

        MvcResult previewRes = mockMvc.perform(multipart("/api/v1/finance/imports/preview")
                        .file(csvFile)
                        .param("accountId", walletId)
                        .session(ownerSession).cookie(xsrf).header("X-XSRF-TOKEN", xsrf.getValue()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalRows").value(2))
                .andExpect(jsonPath("$.duplicateCount").value(1))
                .andExpect(jsonPath("$.rows[0].possibleDuplicate").value(true))
                .andExpect(jsonPath("$.rows[1].possibleDuplicate").value(false))
                .andReturn();

        JsonNode coffeeRow = objectMapper.readTree(previewRes.getResponse().getContentAsString()).get("rows").get(1);
        mockMvc.perform(post("/api/v1/finance/imports/commit")
                        .session(ownerSession).cookie(xsrf).header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "accountId": "%s",
                                  "rows": [
                                    {
                                      "txnDate": "%s",
                                      "direction": "EXPENSE",
                                      "amount": 250.00,
                                      "merchant": "Coffee House",
                                      "rowHash": "%s"
                                    }
                                  ]
                                }
                                """.formatted(walletId, today, coffeeRow.get("rowHash").asText())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.importedCount").value(1));

        // 5. Liabilities, Investments, Recurring, Global Search, CSV Export
        mockMvc.perform(post("/api/v1/finance/liabilities")
                        .session(ownerSession).cookie(xsrf).header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Home Loan", "lender": "SBI", "principalAmount": 3000000, "outstandingBalance": 2500000, "interestRate": 8.5, "emiAmount": 28500}
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/finance/investments")
                        .session(ownerSession).cookie(xsrf).header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Nifty 50 Index SIP", "investmentType": "SIP", "investedAmount": 100000, "currentValue": 118500, "valueSource": "AMC Statement"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.gainLossAmount").value(18500.00));

        mockMvc.perform(get("/api/v1/search").session(ownerSession).param("q", "Coffee").param("types", "FINANCE_TRANSACTION"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCount").value(1));

        MvcResult exportCsv = mockMvc.perform(get("/api/v1/finance/export/transactions.csv").session(ownerSession))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(new String(exportCsv.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8))
                .contains("Coffee House");
    }
}
