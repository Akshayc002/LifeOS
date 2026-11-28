package com.lifeos.finance.web;

import com.lifeos.finance.FinanceService;
import com.lifeos.finance.domain.TransactionDirection;
import com.lifeos.finance.web.dto.AccountDtos.AccountDto;
import com.lifeos.finance.web.dto.AccountDtos.CreateAccountRequest;
import com.lifeos.finance.web.dto.CategoryDtos.CategoryDto;
import com.lifeos.finance.web.dto.CategoryDtos.CreateCategoryRequest;
import com.lifeos.finance.web.dto.CsvImportDtos.CsvCommitRequest;
import com.lifeos.finance.web.dto.CsvImportDtos.CsvCommitResponseDto;
import com.lifeos.finance.web.dto.CsvImportDtos.CsvPreviewResponseDto;
import com.lifeos.finance.web.dto.PlanningDtos.BudgetStatusDto;
import com.lifeos.finance.web.dto.PlanningDtos.CreateInvestmentRequest;
import com.lifeos.finance.web.dto.PlanningDtos.CreateLiabilityRequest;
import com.lifeos.finance.web.dto.PlanningDtos.CreateRecurringRuleRequest;
import com.lifeos.finance.web.dto.PlanningDtos.InvestmentDto;
import com.lifeos.finance.web.dto.PlanningDtos.LiabilityDto;
import com.lifeos.finance.web.dto.PlanningDtos.MonthlyReportDto;
import com.lifeos.finance.web.dto.PlanningDtos.RecurringRuleDto;
import com.lifeos.finance.web.dto.PlanningDtos.UpsertBudgetRequest;
import com.lifeos.finance.web.dto.TransactionDtos.CreateTransactionRequest;
import com.lifeos.finance.web.dto.TransactionDtos.TransactionDto;
import com.lifeos.finance.web.dto.TransactionDtos.UpdateTransactionRequest;
import com.lifeos.identity.security.CurrentUserResolver;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * REST API for Finance Center (accounts, categories, transactions, CSV import, budgets, recurring, liabilities, investments, reports).
 */
@RestController
@RequestMapping("/api/v1/finance")
public class FinanceController {

    private static final MediaType TEXT_CSV = MediaType.parseMediaType("text/csv;charset=UTF-8");

    private final FinanceService financeService;

    public FinanceController(FinanceService financeService) {
        this.financeService = financeService;
    }

    @GetMapping("/accounts")
    public List<AccountDto> listAccounts(Authentication authentication) {
        return financeService.listAccounts(CurrentUserResolver.require(authentication).getUserId());
    }

    @PostMapping("/accounts")
    @ResponseStatus(HttpStatus.CREATED)
    public AccountDto createAccount(Authentication authentication, @Valid @RequestBody CreateAccountRequest request) {
        return financeService.createAccount(CurrentUserResolver.require(authentication).getUserId(), request);
    }

    @DeleteMapping("/accounts/{accountId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAccount(Authentication authentication, @PathVariable UUID accountId) {
        financeService.deleteAccount(CurrentUserResolver.require(authentication).getUserId(), accountId);
    }

    @GetMapping("/categories")
    public List<CategoryDto> listCategories(Authentication authentication) {
        return financeService.listCategories(CurrentUserResolver.require(authentication).getUserId());
    }

    @PostMapping("/categories")
    @ResponseStatus(HttpStatus.CREATED)
    public CategoryDto createCategory(Authentication authentication, @Valid @RequestBody CreateCategoryRequest request) {
        return financeService.createCategory(CurrentUserResolver.require(authentication).getUserId(), request);
    }

    @DeleteMapping("/categories/{categoryId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteCategory(Authentication authentication, @PathVariable UUID categoryId) {
        financeService.deleteCategory(CurrentUserResolver.require(authentication).getUserId(), categoryId);
    }

    @GetMapping("/transactions")
    public List<TransactionDto> listTransactions(
            Authentication authentication,
            @RequestParam(required = false) UUID accountId,
            @RequestParam(required = false) TransactionDirection direction,
            @RequestParam(required = false) LocalDate startDate,
            @RequestParam(required = false) LocalDate endDate) {
        return financeService.listTransactions(
                CurrentUserResolver.require(authentication).getUserId(), accountId, direction, startDate, endDate);
    }

    @PostMapping("/transactions")
    @ResponseStatus(HttpStatus.CREATED)
    public TransactionDto createTransaction(
            Authentication authentication,
            @Valid @RequestBody CreateTransactionRequest request) {
        return financeService.createTransaction(CurrentUserResolver.require(authentication).getUserId(), request);
    }

    @PatchMapping("/transactions/{txnId}")
    public TransactionDto updateTransaction(
            Authentication authentication,
            @PathVariable UUID txnId,
            @Valid @RequestBody UpdateTransactionRequest request) {
        return financeService.updateTransaction(CurrentUserResolver.require(authentication).getUserId(), txnId, request);
    }

    @DeleteMapping("/transactions/{txnId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteTransaction(Authentication authentication, @PathVariable UUID txnId) {
        financeService.deleteTransaction(CurrentUserResolver.require(authentication).getUserId(), txnId);
    }

    @PostMapping(value = "/imports/preview", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public CsvPreviewResponseDto previewCsv(
            Authentication authentication,
            @RequestParam UUID accountId,
            @RequestParam("file") MultipartFile file) {
        return financeService.previewCsvImport(
                CurrentUserResolver.require(authentication).getUserId(), accountId, file);
    }

    @PostMapping("/imports/commit")
    @ResponseStatus(HttpStatus.CREATED)
    public CsvCommitResponseDto commitCsv(
            Authentication authentication,
            @Valid @RequestBody CsvCommitRequest request) {
        return financeService.commitCsvImport(CurrentUserResolver.require(authentication).getUserId(), request);
    }

    @GetMapping("/budgets")
    public List<BudgetStatusDto> listBudgets(
            Authentication authentication,
            @RequestParam(required = false) String month) {
        return financeService.listBudgets(CurrentUserResolver.require(authentication).getUserId(), month);
    }

    @PutMapping("/budgets")
    public BudgetStatusDto upsertBudget(
            Authentication authentication,
            @Valid @RequestBody UpsertBudgetRequest request) {
        return financeService.upsertBudget(CurrentUserResolver.require(authentication).getUserId(), request);
    }

    @DeleteMapping("/budgets/{budgetId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteBudget(Authentication authentication, @PathVariable UUID budgetId) {
        financeService.deleteBudget(CurrentUserResolver.require(authentication).getUserId(), budgetId);
    }

    @GetMapping("/recurring")
    public List<RecurringRuleDto> listRecurring(Authentication authentication) {
        return financeService.listRecurringRules(CurrentUserResolver.require(authentication).getUserId());
    }

    @PostMapping("/recurring")
    @ResponseStatus(HttpStatus.CREATED)
    public RecurringRuleDto createRecurring(
            Authentication authentication,
            @Valid @RequestBody CreateRecurringRuleRequest request) {
        return financeService.createRecurringRule(CurrentUserResolver.require(authentication).getUserId(), request);
    }

    @PostMapping("/recurring/{ruleId}/execute")
    @ResponseStatus(HttpStatus.CREATED)
    public TransactionDto executeRecurring(Authentication authentication, @PathVariable UUID ruleId) {
        return financeService.executeRecurringRule(CurrentUserResolver.require(authentication).getUserId(), ruleId);
    }

    @DeleteMapping("/recurring/{ruleId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteRecurring(Authentication authentication, @PathVariable UUID ruleId) {
        financeService.deleteRecurringRule(CurrentUserResolver.require(authentication).getUserId(), ruleId);
    }

    @GetMapping("/liabilities")
    public List<LiabilityDto> listLiabilities(Authentication authentication) {
        return financeService.listLiabilities(CurrentUserResolver.require(authentication).getUserId());
    }

    @PostMapping("/liabilities")
    @ResponseStatus(HttpStatus.CREATED)
    public LiabilityDto createLiability(
            Authentication authentication,
            @Valid @RequestBody CreateLiabilityRequest request) {
        return financeService.createLiability(CurrentUserResolver.require(authentication).getUserId(), request);
    }

    @DeleteMapping("/liabilities/{liabilityId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteLiability(Authentication authentication, @PathVariable UUID liabilityId) {
        financeService.deleteLiability(CurrentUserResolver.require(authentication).getUserId(), liabilityId);
    }

    @GetMapping("/investments")
    public List<InvestmentDto> listInvestments(Authentication authentication) {
        return financeService.listInvestments(CurrentUserResolver.require(authentication).getUserId());
    }

    @PostMapping("/investments")
    @ResponseStatus(HttpStatus.CREATED)
    public InvestmentDto createInvestment(
            Authentication authentication,
            @Valid @RequestBody CreateInvestmentRequest request) {
        return financeService.createInvestment(CurrentUserResolver.require(authentication).getUserId(), request);
    }

    @DeleteMapping("/investments/{investmentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteInvestment(Authentication authentication, @PathVariable UUID investmentId) {
        financeService.deleteInvestment(CurrentUserResolver.require(authentication).getUserId(), investmentId);
    }

    @GetMapping("/reports/monthly")
    public MonthlyReportDto getMonthlyReport(
            Authentication authentication,
            @RequestParam(required = false) String month) {
        return financeService.getMonthlyReport(CurrentUserResolver.require(authentication).getUserId(), month);
    }

    @GetMapping("/export/transactions.csv")
    public ResponseEntity<byte[]> exportTransactionsCsv(Authentication authentication) {
        byte[] bytes = financeService.exportTransactionsCsv(CurrentUserResolver.require(authentication).getUserId());
        HttpHeaders headers = new HttpHeaders();
        headers.setContentDisposition(
                ContentDisposition.attachment().filename("lifeos-transactions-" + LocalDate.now(ZoneOffset.UTC) + ".csv").build());
        headers.setContentType(TEXT_CSV);
        headers.setCacheControl("no-store");
        return ResponseEntity.ok().headers(headers).body(bytes);
    }
}
