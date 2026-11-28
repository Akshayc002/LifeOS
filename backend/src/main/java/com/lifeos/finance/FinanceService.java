package com.lifeos.finance;

import com.lifeos.audit.AuditService;
import com.lifeos.finance.domain.CategoryKind;
import com.lifeos.finance.domain.FinAccountEntity;
import com.lifeos.finance.domain.FinAccountRepository;
import com.lifeos.finance.domain.FinBudgetEntity;
import com.lifeos.finance.domain.FinBudgetRepository;
import com.lifeos.finance.domain.FinCategoryEntity;
import com.lifeos.finance.domain.FinCategoryRepository;
import com.lifeos.finance.domain.FinInvestmentEntity;
import com.lifeos.finance.domain.FinInvestmentRepository;
import com.lifeos.finance.domain.FinLiabilityEntity;
import com.lifeos.finance.domain.FinLiabilityRepository;
import com.lifeos.finance.domain.FinRecurringRuleEntity;
import com.lifeos.finance.domain.FinRecurringRuleRepository;
import com.lifeos.finance.domain.FinTransactionEntity;
import com.lifeos.finance.domain.FinTransactionRepository;
import com.lifeos.finance.domain.FinTransactionSplitEntity;
import com.lifeos.finance.domain.FinTransactionSplitRepository;
import com.lifeos.finance.domain.RecurringFrequency;
import com.lifeos.finance.domain.TransactionDirection;
import com.lifeos.finance.domain.TransactionSourceType;
import com.lifeos.finance.web.dto.AccountDtos.AccountDto;
import com.lifeos.finance.web.dto.AccountDtos.CreateAccountRequest;
import com.lifeos.finance.web.dto.CategoryDtos.CategoryDto;
import com.lifeos.finance.web.dto.CategoryDtos.CreateCategoryRequest;
import com.lifeos.finance.web.dto.CsvImportDtos.CsvCommitRequest;
import com.lifeos.finance.web.dto.CsvImportDtos.CsvCommitResponseDto;
import com.lifeos.finance.web.dto.CsvImportDtos.CsvCommitRowRequest;
import com.lifeos.finance.web.dto.CsvImportDtos.CsvPreviewResponseDto;
import com.lifeos.finance.web.dto.CsvImportDtos.CsvPreviewRowDto;
import com.lifeos.finance.web.dto.PlanningDtos.BudgetStatusDto;
import com.lifeos.finance.web.dto.PlanningDtos.CategoryBreakdownDto;
import com.lifeos.finance.web.dto.PlanningDtos.CreateInvestmentRequest;
import com.lifeos.finance.web.dto.PlanningDtos.CreateLiabilityRequest;
import com.lifeos.finance.web.dto.PlanningDtos.CreateRecurringRuleRequest;
import com.lifeos.finance.web.dto.PlanningDtos.InvestmentDto;
import com.lifeos.finance.web.dto.PlanningDtos.LiabilityDto;
import com.lifeos.finance.web.dto.PlanningDtos.MonthlyReportDto;
import com.lifeos.finance.web.dto.PlanningDtos.MonthlyTrendPointDto;
import com.lifeos.finance.web.dto.PlanningDtos.RecurringRuleDto;
import com.lifeos.finance.web.dto.PlanningDtos.UpsertBudgetRequest;
import com.lifeos.finance.web.dto.TransactionDtos.CreateTransactionRequest;
import com.lifeos.finance.web.dto.TransactionDtos.SplitLineDto;
import com.lifeos.finance.web.dto.TransactionDtos.SplitLineRequest;
import com.lifeos.finance.web.dto.TransactionDtos.TransactionDto;
import com.lifeos.finance.web.dto.TransactionDtos.UpdateTransactionRequest;
import com.lifeos.identity.IdentityService;
import com.lifeos.shared.web.ApiException;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * Core Finance Center service enforcing BigDecimal arithmetic, transfer exclusion from income/expense,
 * CSV statement preview/duplicate detection before commit, budgets, recurring rules, liabilities, and investments.
 */
@Service
public class FinanceService {

    private static final BigDecimal ZERO = new BigDecimal("0.00");

    private final FinAccountRepository accountRepository;
    private final FinCategoryRepository categoryRepository;
    private final FinTransactionRepository transactionRepository;
    private final FinTransactionSplitRepository splitRepository;
    private final FinBudgetRepository budgetRepository;
    private final FinRecurringRuleRepository recurringRepository;
    private final FinLiabilityRepository liabilityRepository;
    private final FinInvestmentRepository investmentRepository;
    private final CsvStatementParser csvParser;
    private final IdentityService identityService;
    private final AuditService auditService;

    public FinanceService(
            FinAccountRepository accountRepository,
            FinCategoryRepository categoryRepository,
            FinTransactionRepository transactionRepository,
            FinTransactionSplitRepository splitRepository,
            FinBudgetRepository budgetRepository,
            FinRecurringRuleRepository recurringRepository,
            FinLiabilityRepository liabilityRepository,
            FinInvestmentRepository investmentRepository,
            CsvStatementParser csvParser,
            IdentityService identityService,
            AuditService auditService) {
        this.accountRepository = accountRepository;
        this.categoryRepository = categoryRepository;
        this.transactionRepository = transactionRepository;
        this.splitRepository = splitRepository;
        this.budgetRepository = budgetRepository;
        this.recurringRepository = recurringRepository;
        this.liabilityRepository = liabilityRepository;
        this.investmentRepository = investmentRepository;
        this.csvParser = csvParser;
        this.identityService = identityService;
        this.auditService = auditService;
    }

    // --- Accounts ---

    @Transactional(readOnly = true)
    public List<AccountDto> listAccounts(UUID ownerId) {
        List<FinAccountEntity> accounts = accountRepository.findByOwnerUserIdOrderByArchivedAscNameAsc(ownerId);
        List<FinTransactionEntity> allTxns = transactionRepository.findByOwnerUserIdOrderByTxnDateDescCreatedAtDesc(ownerId);
        Map<UUID, BigDecimal> deltas = computeAccountDeltas(allTxns);
        return accounts.stream().map(a -> toAccountDto(a, deltas.getOrDefault(a.getId(), ZERO))).toList();
    }

    @Transactional
    public AccountDto createAccount(UUID ownerId, CreateAccountRequest request) {
        String defaultCurrency = identityService.getPreferences(ownerId).defaultCurrency();
        String currency = (request.currency() != null && !request.currency().isBlank())
                ? request.currency().trim().toUpperCase(Locale.ROOT)
                : defaultCurrency;
        BigDecimal opening = money(request.openingBalance() != null ? request.openingBalance() : ZERO);
        Instant now = Instant.now();

        FinAccountEntity entity = new FinAccountEntity(
                UUID.randomUUID(),
                ownerId,
                request.name().trim(),
                request.accountType(),
                currency,
                opening,
                normalizeOptional(request.institutionName()),
                false,
                now,
                now
        );
        accountRepository.save(entity);
        return toAccountDto(entity, ZERO);
    }

    @Transactional
    public void deleteAccount(UUID ownerId, UUID accountId) {
        FinAccountEntity entity = requireAccount(ownerId, accountId);
        accountRepository.delete(entity);
    }

    // --- Categories ---

    @Transactional
    public List<CategoryDto> listCategories(UUID ownerId) {
        ensureDefaultCategories(ownerId);
        return categoryRepository.findByOwnerUserIdOrderByKindAscNameAsc(ownerId).stream()
                .map(c -> new CategoryDto(c.getId(), c.getName(), c.getKind(), c.getColor(), c.getCreatedAt()))
                .toList();
    }

    @Transactional
    public CategoryDto createCategory(UUID ownerId, CreateCategoryRequest request) {
        ensureDefaultCategories(ownerId);
        Instant now = Instant.now();
        FinCategoryEntity entity = new FinCategoryEntity(
                UUID.randomUUID(),
                ownerId,
                request.name().trim(),
                request.kind(),
                normalizeOptional(request.color()),
                now,
                now
        );
        categoryRepository.save(entity);
        return new CategoryDto(entity.getId(), entity.getName(), entity.getKind(), entity.getColor(), entity.getCreatedAt());
    }

    @Transactional
    public void deleteCategory(UUID ownerId, UUID categoryId) {
        FinCategoryEntity entity = categoryRepository.findByIdAndOwnerUserId(categoryId, ownerId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Category not found."));
        categoryRepository.delete(entity);
    }

    // --- Transactions ---

    @Transactional(readOnly = true)
    public List<TransactionDto> listTransactions(
            UUID ownerId,
            UUID accountId,
            TransactionDirection direction,
            LocalDate startDate,
            LocalDate endDate) {
        List<FinTransactionEntity> txns = transactionRepository.filterTransactions(
                ownerId, accountId, direction, startDate, endDate);
        return mapTransactions(ownerId, txns);
    }

    @Transactional
    public TransactionDto createTransaction(UUID ownerId, CreateTransactionRequest request) {
        FinAccountEntity account = requireAccount(ownerId, request.accountId());
        FinAccountEntity transferAccount = validateDirectionAndTransfer(
                ownerId, request.direction(), request.accountId(), request.transferAccountId());
        if (request.categoryId() != null) {
            requireCategory(ownerId, request.categoryId());
        }

        BigDecimal amount = money(request.amount());
        validateSplits(ownerId, amount, request.splits(), request.direction());

        Instant now = Instant.now();
        UUID txnId = UUID.randomUUID();
        FinTransactionEntity entity = new FinTransactionEntity(
                txnId,
                ownerId,
                account.getId(),
                transferAccount != null ? transferAccount.getId() : null,
                request.direction() == TransactionDirection.TRANSFER ? null : request.categoryId(),
                request.direction(),
                amount,
                account.getCurrency(),
                request.txnDate(),
                normalizeOptional(request.merchant()),
                normalizeOptional(request.notes()),
                TransactionSourceType.MANUAL,
                null,
                null,
                Map.of(),
                now,
                now
        );
        transactionRepository.save(entity);
        saveSplits(ownerId, txnId, request.splits());

        return mapSingleTransaction(ownerId, entity);
    }

    @Transactional
    public TransactionDto updateTransaction(UUID ownerId, UUID txnId, UpdateTransactionRequest request) {
        FinTransactionEntity entity = transactionRepository.findByIdAndOwnerUserId(txnId, ownerId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Transaction not found."));

        UUID newAccountId = request.accountId() != null ? request.accountId() : entity.getAccountId();
        FinAccountEntity account = requireAccount(ownerId, newAccountId);
        TransactionDirection newDir = request.direction() != null ? request.direction() : entity.getDirection();
        UUID newTransferId = request.transferAccountId() != null
                ? request.transferAccountId()
                : (newDir == TransactionDirection.TRANSFER ? entity.getTransferAccountId() : null);

        validateDirectionAndTransfer(ownerId, newDir, newAccountId, newTransferId);

        if (request.categoryId() != null) {
            requireCategory(ownerId, request.categoryId());
            entity.setCategoryId(request.categoryId());
        }
        if (newDir == TransactionDirection.TRANSFER) {
            entity.setCategoryId(null);
        }

        entity.setAccountId(newAccountId);
        entity.setCurrency(account.getCurrency());
        entity.setDirection(newDir);
        entity.setTransferAccountId(newDir == TransactionDirection.TRANSFER ? newTransferId : null);

        if (request.amount() != null) {
            entity.setAmount(money(request.amount()));
        }
        if (request.txnDate() != null) {
            entity.setTxnDate(request.txnDate());
        }
        if (request.merchant() != null) {
            entity.setMerchant(normalizeOptional(request.merchant()));
        }
        if (request.notes() != null) {
            entity.setNotes(normalizeOptional(request.notes()));
        }

        if (request.splits() != null) {
            validateSplits(ownerId, entity.getAmount(), request.splits(), entity.getDirection());
            splitRepository.deleteByOwnerAndTransaction(ownerId, txnId);
            saveSplits(ownerId, txnId, request.splits());
        }

        entity.setUpdatedAt(Instant.now());
        transactionRepository.save(entity);
        return mapSingleTransaction(ownerId, entity);
    }

    @Transactional
    public void deleteTransaction(UUID ownerId, UUID txnId) {
        FinTransactionEntity entity = transactionRepository.findByIdAndOwnerUserId(txnId, ownerId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Transaction not found."));
        splitRepository.deleteByOwnerAndTransaction(ownerId, txnId);
        transactionRepository.delete(entity);
        auditService.record(
                ownerId,
                "USER",
                "FINANCE_TRANSACTION_DELETED",
                "FIN_TRANSACTION",
                txnId.toString(),
                Map.of("amount", entity.getAmount().toString(), "direction", entity.getDirection().name())
        );
    }

    // --- CSV Statement Import Preview & Commit ---

    @Transactional(readOnly = true)
    public CsvPreviewResponseDto previewCsvImport(UUID ownerId, UUID accountId, MultipartFile file) {
        requireAccount(ownerId, accountId);
        if (file == null || file.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Uploaded CSV file is empty.");
        }
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Unable to read CSV file.");
        }

        CsvStatementParser.ParseOutcome outcome = csvParser.parse(accountId, bytes);
        List<CsvPreviewRowDto> previewRows = new ArrayList<>();
        int duplicates = 0;

        for (CsvStatementParser.ParsedRow row : outcome.rows()) {
            boolean isDup = transactionRepository.existsByOwnerUserIdAndImportRowHash(ownerId, row.rowHash());
            if (!isDup) {
                isDup = hasSameDateAmountMatch(ownerId, accountId, row.txnDate(), row.amount(), row.direction());
            }
            if (isDup) {
                duplicates++;
            }
            previewRows.add(new CsvPreviewRowDto(
                    row.rowNumber(),
                    row.txnDate(),
                    row.direction(),
                    row.amount(),
                    row.merchant(),
                    "",
                    null,
                    row.rowHash(),
                    isDup,
                    isDup ? "Matches an existing transaction on this account (date, amount, direction)." : null,
                    row.rawRow()
            ));
        }

        return new CsvPreviewResponseDto(
                accountId,
                file.getOriginalFilename(),
                previewRows.size(),
                duplicates,
                outcome.warnings(),
                previewRows
        );
    }

    @Transactional
    public CsvCommitResponseDto commitCsvImport(UUID ownerId, CsvCommitRequest request) {
        FinAccountEntity account = requireAccount(ownerId, request.accountId());
        UUID batchId = UUID.randomUUID();
        Instant now = Instant.now();
        int count = 0;

        for (CsvCommitRowRequest row : request.rows()) {
            if (row.amount() == null || row.amount().compareTo(BigDecimal.ZERO) <= 0) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Imported row amount must be positive.");
            }
            if (row.direction() == TransactionDirection.TRANSFER) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "CSV import rows must be INCOME or EXPENSE.");
            }
            if (row.categoryId() != null) {
                requireCategory(ownerId, row.categoryId());
            }
            BigDecimal amount = money(row.amount());
            String hash = (row.rowHash() != null && !row.rowHash().isBlank())
                    ? row.rowHash()
                    : CsvStatementParser.computeHash(account.getId(), row.txnDate(), amount, row.direction(), row.merchant());

            Map<String, Object> rawJson = row.rawRow() != null
                    ? new LinkedHashMap<>(row.rawRow())
                    : Map.of();

            FinTransactionEntity entity = new FinTransactionEntity(
                    UUID.randomUUID(),
                    ownerId,
                    account.getId(),
                    null,
                    row.categoryId(),
                    row.direction(),
                    amount,
                    account.getCurrency(),
                    row.txnDate(),
                    normalizeOptional(row.merchant()),
                    normalizeOptional(row.notes()),
                    TransactionSourceType.CSV_IMPORT,
                    batchId,
                    hash,
                    rawJson,
                    now,
                    now
            );
            transactionRepository.save(entity);
            count++;
        }

        auditService.record(
                ownerId,
                "USER",
                "FINANCE_CSV_IMPORTED",
                "FIN_IMPORT_BATCH",
                batchId.toString(),
                Map.of("accountId", account.getId().toString(), "importedCount", count)
        );
        return new CsvCommitResponseDto(batchId, count);
    }

    // --- Budgets ---

    @Transactional(readOnly = true)
    public List<BudgetStatusDto> listBudgets(UUID ownerId, String yearMonthStr) {
        YearMonth ym = parseYearMonth(yearMonthStr);
        String defaultCurrency = identityService.getPreferences(ownerId).defaultCurrency();
        Map<UUID, FinCategoryEntity> categories = categoryRepository.findByOwnerUserIdOrderByKindAscNameAsc(ownerId)
                .stream().collect(Collectors.toMap(FinCategoryEntity::getId, c -> c));
        Map<UUID, BigDecimal> spentByCat = computeCategorySpendForMonth(ownerId, ym);

        return budgetRepository.findByOwnerUserIdAndYearMonthOrderByCreatedAtAsc(ownerId, ym.toString())
                .stream()
                .map(b -> {
                    BigDecimal spent = spentByCat.getOrDefault(b.getCategoryId(), ZERO);
                    BigDecimal variance = b.getLimitAmount().subtract(spent).setScale(2, RoundingMode.HALF_UP);
                    FinCategoryEntity cat = categories.get(b.getCategoryId());
                    return new BudgetStatusDto(
                            b.getId(),
                            b.getCategoryId(),
                            cat != null ? cat.getName() : "Category",
                            b.getYearMonth(),
                            b.getLimitAmount(),
                            spent,
                            variance,
                            b.getCurrency() != null ? b.getCurrency() : defaultCurrency
                    );
                })
                .toList();
    }

    @Transactional
    public BudgetStatusDto upsertBudget(UUID ownerId, UpsertBudgetRequest request) {
        FinCategoryEntity cat = requireCategory(ownerId, request.categoryId());
        YearMonth ym = parseYearMonth(request.yearMonth());
        String currency = identityService.getPreferences(ownerId).defaultCurrency();
        Instant now = Instant.now();
        BigDecimal limit = money(request.limitAmount());

        FinBudgetEntity entity = budgetRepository
                .findByOwnerUserIdAndCategoryIdAndYearMonth(ownerId, cat.getId(), ym.toString())
                .orElseGet(() -> new FinBudgetEntity(
                        UUID.randomUUID(), ownerId, cat.getId(), ym.toString(), limit, currency, now, now));
        entity.setLimitAmount(limit);
        entity.setUpdatedAt(now);
        budgetRepository.save(entity);

        BigDecimal spent = computeCategorySpendForMonth(ownerId, ym).getOrDefault(cat.getId(), ZERO);
        return new BudgetStatusDto(
                entity.getId(),
                cat.getId(),
                cat.getName(),
                ym.toString(),
                limit,
                spent,
                limit.subtract(spent).setScale(2, RoundingMode.HALF_UP),
                entity.getCurrency()
        );
    }

    @Transactional
    public void deleteBudget(UUID ownerId, UUID budgetId) {
        FinBudgetEntity entity = budgetRepository.findByIdAndOwnerUserId(budgetId, ownerId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Budget not found."));
        budgetRepository.delete(entity);
    }

    // --- Recurring Rules ---

    @Transactional(readOnly = true)
    public List<RecurringRuleDto> listRecurringRules(UUID ownerId) {
        Map<UUID, FinAccountEntity> accounts = accountRepository.findByOwnerUserIdOrderByArchivedAscNameAsc(ownerId)
                .stream().collect(Collectors.toMap(FinAccountEntity::getId, a -> a));
        Map<UUID, FinCategoryEntity> categories = categoryRepository.findByOwnerUserIdOrderByKindAscNameAsc(ownerId)
                .stream().collect(Collectors.toMap(FinCategoryEntity::getId, c -> c));
        return recurringRepository.findByOwnerUserIdOrderByNextRunDateAsc(ownerId).stream()
                .map(r -> toRecurringDto(r, accounts.get(r.getAccountId()), categories.get(r.getCategoryId())))
                .toList();
    }

    @Transactional
    public RecurringRuleDto createRecurringRule(UUID ownerId, CreateRecurringRuleRequest request) {
        if (request.direction() == TransactionDirection.TRANSFER) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Recurring rules support INCOME or EXPENSE only.");
        }
        FinAccountEntity account = requireAccount(ownerId, request.accountId());
        FinCategoryEntity cat = request.categoryId() != null ? requireCategory(ownerId, request.categoryId()) : null;
        Instant now = Instant.now();

        FinRecurringRuleEntity rule = new FinRecurringRuleEntity(
                UUID.randomUUID(),
                ownerId,
                account.getId(),
                cat != null ? cat.getId() : null,
                request.direction(),
                money(request.amount()),
                account.getCurrency(),
                normalizeOptional(request.merchant()),
                normalizeOptional(request.notes()),
                request.frequency(),
                request.nextRunDate(),
                true,
                now,
                now
        );
        recurringRepository.save(rule);
        return toRecurringDto(rule, account, cat);
    }

    @Transactional
    public TransactionDto executeRecurringRule(UUID ownerId, UUID ruleId) {
        FinRecurringRuleEntity rule = recurringRepository.findByIdAndOwnerUserId(ruleId, ownerId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Recurring rule not found."));
        FinAccountEntity account = requireAccount(ownerId, rule.getAccountId());

        Instant now = Instant.now();
        FinTransactionEntity txn = new FinTransactionEntity(
                UUID.randomUUID(),
                ownerId,
                account.getId(),
                null,
                rule.getCategoryId(),
                rule.getDirection(),
                rule.getAmount(),
                rule.getCurrency(),
                rule.getNextRunDate(),
                rule.getMerchant(),
                rule.getNotes(),
                TransactionSourceType.RECURRING,
                null,
                null,
                Map.of(),
                now,
                now
        );
        transactionRepository.save(txn);

        rule.setNextRunDate(advanceDate(rule.getNextRunDate(), rule.getFrequency()));
        rule.setUpdatedAt(now);
        recurringRepository.save(rule);

        return mapSingleTransaction(ownerId, txn);
    }

    @Transactional
    public void deleteRecurringRule(UUID ownerId, UUID ruleId) {
        FinRecurringRuleEntity rule = recurringRepository.findByIdAndOwnerUserId(ruleId, ownerId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Recurring rule not found."));
        recurringRepository.delete(rule);
    }

    // --- Liabilities & Investments ---

    @Transactional(readOnly = true)
    public List<LiabilityDto> listLiabilities(UUID ownerId) {
        return liabilityRepository.findByOwnerUserIdOrderByOutstandingBalanceDesc(ownerId).stream()
                .map(FinanceService::toLiabilityDto)
                .toList();
    }

    @Transactional
    public LiabilityDto createLiability(UUID ownerId, CreateLiabilityRequest request) {
        String currency = identityService.getPreferences(ownerId).defaultCurrency();
        Instant now = Instant.now();
        FinLiabilityEntity entity = new FinLiabilityEntity(
                UUID.randomUUID(),
                ownerId,
                request.name().trim(),
                normalizeOptional(request.lender()),
                money(request.principalAmount()),
                money(request.outstandingBalance()),
                request.interestRate() != null ? request.interestRate().setScale(3, RoundingMode.HALF_UP) : new BigDecimal("0.000"),
                request.emiAmount() != null ? money(request.emiAmount()) : ZERO,
                request.dueDay(),
                request.tenureMonths(),
                currency,
                normalizeOptional(request.notes()),
                now,
                now
        );
        liabilityRepository.save(entity);
        return toLiabilityDto(entity);
    }

    @Transactional
    public void deleteLiability(UUID ownerId, UUID liabilityId) {
        FinLiabilityEntity entity = liabilityRepository.findByIdAndOwnerUserId(liabilityId, ownerId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Liability not found."));
        liabilityRepository.delete(entity);
    }

    @Transactional(readOnly = true)
    public List<InvestmentDto> listInvestments(UUID ownerId) {
        return investmentRepository.findByOwnerUserIdOrderByCurrentValueDesc(ownerId).stream()
                .map(FinanceService::toInvestmentDto)
                .toList();
    }

    @Transactional
    public InvestmentDto createInvestment(UUID ownerId, CreateInvestmentRequest request) {
        String currency = identityService.getPreferences(ownerId).defaultCurrency();
        Instant now = Instant.now();
        FinInvestmentEntity entity = new FinInvestmentEntity(
                UUID.randomUUID(),
                ownerId,
                request.name().trim(),
                request.investmentType(),
                money(request.investedAmount()),
                money(request.currentValue()),
                currency,
                normalizeOptional(request.institution()),
                request.maturityDate(),
                request.valueAsOfDate() != null ? request.valueAsOfDate() : LocalDate.now(),
                (request.valueSource() != null && !request.valueSource().isBlank())
                        ? request.valueSource().trim()
                        : "Manual entry",
                normalizeOptional(request.notes()),
                now,
                now
        );
        investmentRepository.save(entity);
        return toInvestmentDto(entity);
    }

    @Transactional
    public void deleteInvestment(UUID ownerId, UUID investmentId) {
        FinInvestmentEntity entity = investmentRepository.findByIdAndOwnerUserId(investmentId, ownerId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Investment not found."));
        investmentRepository.delete(entity);
    }

    // --- Reports & CSV Export ---

    @Transactional(readOnly = true)
    public MonthlyReportDto getMonthlyReport(UUID ownerId, String yearMonthStr) {
        YearMonth ym = parseYearMonth(yearMonthStr);
        String currency = identityService.getPreferences(ownerId).defaultCurrency();

        List<AccountDto> accounts = listAccounts(ownerId);
        BigDecimal totalNetBalance = accounts.stream()
                .map(AccountDto::currentBalance)
                .reduce(ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        LocalDate monthStart = ym.atDay(1);
        LocalDate monthEnd = ym.atEndOfMonth();
        List<FinTransactionEntity> monthTxns = transactionRepository.findByOwnerUserIdAndTxnDateBetween(
                ownerId, monthStart, monthEnd);

        BigDecimal incomeTotal = ZERO;
        BigDecimal expenseTotal = ZERO;
        BigDecimal transferVolume = ZERO;

        for (FinTransactionEntity t : monthTxns) {
            if (t.getDirection() == TransactionDirection.INCOME) {
                incomeTotal = incomeTotal.add(t.getAmount());
            } else if (t.getDirection() == TransactionDirection.EXPENSE) {
                expenseTotal = expenseTotal.add(t.getAmount());
            } else if (t.getDirection() == TransactionDirection.TRANSFER) {
                transferVolume = transferVolume.add(t.getAmount());
            }
        }

        incomeTotal = incomeTotal.setScale(2, RoundingMode.HALF_UP);
        expenseTotal = expenseTotal.setScale(2, RoundingMode.HALF_UP);
        transferVolume = transferVolume.setScale(2, RoundingMode.HALF_UP);
        BigDecimal netSavings = incomeTotal.subtract(expenseTotal).setScale(2, RoundingMode.HALF_UP);

        Map<UUID, FinCategoryEntity> categories = categoryRepository.findByOwnerUserIdOrderByKindAscNameAsc(ownerId)
                .stream().collect(Collectors.toMap(FinCategoryEntity::getId, c -> c));
        Map<UUID, BigDecimal> spentByCat = computeCategorySpendForMonth(ownerId, ym);
        Map<UUID, BigDecimal> budgetByCat = budgetRepository
                .findByOwnerUserIdAndYearMonthOrderByCreatedAtAsc(ownerId, ym.toString()).stream()
                .collect(Collectors.toMap(FinBudgetEntity::getCategoryId, FinBudgetEntity::getLimitAmount, (a, b) -> a));

        List<CategoryBreakdownDto> breakdown = spentByCat.entrySet().stream()
                .map(e -> {
                    FinCategoryEntity cat = categories.get(e.getKey());
                    return new CategoryBreakdownDto(
                            e.getKey(),
                            cat != null ? cat.getName() : "Uncategorized",
                            e.getValue(),
                            e.getKey() != null ? budgetByCat.get(e.getKey()) : null
                    );
                })
                .sorted(Comparator.comparing(CategoryBreakdownDto::spentAmount).reversed())
                .toList();

        List<BudgetStatusDto> budgets = listBudgets(ownerId, ym.toString());

        List<MonthlyTrendPointDto> trend = new ArrayList<>();
        for (int i = 5; i >= 0; i--) {
            YearMonth pointYm = ym.minusMonths(i);
            List<FinTransactionEntity> pts = transactionRepository.findByOwnerUserIdAndTxnDateBetween(
                    ownerId, pointYm.atDay(1), pointYm.atEndOfMonth());
            BigDecimal ptInc = ZERO;
            BigDecimal ptExp = ZERO;
            for (FinTransactionEntity t : pts) {
                if (t.getDirection() == TransactionDirection.INCOME) ptInc = ptInc.add(t.getAmount());
                else if (t.getDirection() == TransactionDirection.EXPENSE) ptExp = ptExp.add(t.getAmount());
            }
            ptInc = ptInc.setScale(2, RoundingMode.HALF_UP);
            ptExp = ptExp.setScale(2, RoundingMode.HALF_UP);
            trend.add(new MonthlyTrendPointDto(pointYm.toString(), ptInc, ptExp, ptInc.subtract(ptExp).setScale(2, RoundingMode.HALF_UP)));
        }

        List<FinLiabilityEntity> liabilities = liabilityRepository.findByOwnerUserIdOrderByOutstandingBalanceDesc(ownerId);
        BigDecimal totalLiabilityBalance = liabilities.stream()
                .map(FinLiabilityEntity::getOutstandingBalance)
                .reduce(ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalMonthlyEmi = liabilities.stream()
                .map(FinLiabilityEntity::getEmiAmount)
                .reduce(ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP);

        BigDecimal totalInvestmentValue = investmentRepository.findByOwnerUserIdOrderByCurrentValueDesc(ownerId).stream()
                .map(FinInvestmentEntity::getCurrentValue)
                .reduce(ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP);

        return new MonthlyReportDto(
                ym.toString(),
                currency,
                totalNetBalance,
                incomeTotal,
                expenseTotal,
                netSavings,
                transferVolume,
                breakdown,
                budgets,
                trend,
                totalLiabilityBalance,
                totalMonthlyEmi,
                totalInvestmentValue
        );
    }

    @Transactional
    public byte[] exportTransactionsCsv(UUID ownerId) {
        List<TransactionDto> txns = listTransactions(ownerId, null, null, null, null);
        StringBuilder sb = new StringBuilder();
        sb.append("id,txnDate,direction,amount,currency,accountName,transferAccountName,categoryName,merchant,notes,sourceType\r\n");
        for (TransactionDto t : txns) {
            sb.append(csvCell(t.id())).append(',')
                    .append(csvCell(t.txnDate())).append(',')
                    .append(csvCell(t.direction())).append(',')
                    .append(csvCell(t.amount())).append(',')
                    .append(csvCell(t.currency())).append(',')
                    .append(csvCell(t.accountName())).append(',')
                    .append(csvCell(t.transferAccountName())).append(',')
                    .append(csvCell(t.categoryName())).append(',')
                    .append(csvCell(t.merchant())).append(',')
                    .append(csvCell(t.notes())).append(',')
                    .append(csvCell(t.sourceType())).append("\r\n");
        }
        auditService.record(
                ownerId,
                "USER",
                "FINANCE_CSV_EXPORTED",
                "FIN_EXPORT",
                ownerId.toString(),
                Map.of("transactionCount", txns.size())
        );
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    // --- Internal Helpers ---

    private Map<UUID, BigDecimal> computeCategorySpendForMonth(UUID ownerId, YearMonth ym) {
        List<FinTransactionEntity> monthTxns = transactionRepository.findByOwnerUserIdAndTxnDateBetween(
                ownerId, ym.atDay(1), ym.atEndOfMonth());
        List<UUID> expenseIds = monthTxns.stream()
                .filter(t -> t.getDirection() == TransactionDirection.EXPENSE)
                .map(FinTransactionEntity::getId)
                .toList();

        Map<UUID, List<FinTransactionSplitEntity>> splitsByTxn = expenseIds.isEmpty()
                ? Map.of()
                : splitRepository.findByOwnerUserIdAndTransactionIdIn(ownerId, expenseIds).stream()
                        .collect(Collectors.groupingBy(FinTransactionSplitEntity::getTransactionId));

        Map<UUID, BigDecimal> spentByCat = new HashMap<>();
        for (FinTransactionEntity t : monthTxns) {
            if (t.getDirection() != TransactionDirection.EXPENSE) {
                continue;
            }
            List<FinTransactionSplitEntity> splits = splitsByTxn.get(t.getId());
            if (splits != null && !splits.isEmpty()) {
                for (FinTransactionSplitEntity s : splits) {
                    spentByCat.merge(s.getCategoryId(), s.getAmount(), BigDecimal::add);
                }
            } else {
                spentByCat.merge(t.getCategoryId(), t.getAmount(), BigDecimal::add);
            }
        }
        return spentByCat;
    }

    private Map<UUID, BigDecimal> computeAccountDeltas(List<FinTransactionEntity> txns) {
        Map<UUID, BigDecimal> deltas = new HashMap<>();
        for (FinTransactionEntity t : txns) {
            if (t.getDirection() == TransactionDirection.INCOME) {
                deltas.merge(t.getAccountId(), t.getAmount(), BigDecimal::add);
            } else if (t.getDirection() == TransactionDirection.EXPENSE) {
                deltas.merge(t.getAccountId(), t.getAmount().negate(), BigDecimal::add);
            } else if (t.getDirection() == TransactionDirection.TRANSFER) {
                deltas.merge(t.getAccountId(), t.getAmount().negate(), BigDecimal::add);
                if (t.getTransferAccountId() != null) {
                    deltas.merge(t.getTransferAccountId(), t.getAmount(), BigDecimal::add);
                }
            }
        }
        return deltas;
    }

    private boolean hasSameDateAmountMatch(
            UUID ownerId,
            UUID accountId,
            LocalDate date,
            BigDecimal amount,
            TransactionDirection direction) {
        return transactionRepository.findByOwnerUserIdAndTxnDateBetween(ownerId, date, date).stream()
                .anyMatch(t -> t.getAccountId().equals(accountId)
                        && t.getDirection() == direction
                        && t.getAmount().compareTo(amount) == 0);
    }

    private FinAccountEntity validateDirectionAndTransfer(
            UUID ownerId,
            TransactionDirection direction,
            UUID accountId,
            UUID transferAccountId) {
        if (direction == TransactionDirection.TRANSFER) {
            if (transferAccountId == null) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Destination account is required for transfers.");
            }
            if (transferAccountId.equals(accountId)) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Source and destination accounts must differ for transfers.");
            }
            return requireAccount(ownerId, transferAccountId);
        }
        return null;
    }

    private void validateSplits(
            UUID ownerId,
            BigDecimal totalAmount,
            List<SplitLineRequest> splits,
            TransactionDirection direction) {
        if (splits == null || splits.isEmpty()) {
            return;
        }
        if (direction == TransactionDirection.TRANSFER) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Transfers cannot have split categories.");
        }
        BigDecimal sum = ZERO;
        for (SplitLineRequest s : splits) {
            if (s.categoryId() != null) {
                requireCategory(ownerId, s.categoryId());
            }
            sum = sum.add(money(s.amount()));
        }
        if (sum.compareTo(totalAmount) != 0) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "Split amounts (" + sum + ") must equal transaction amount (" + totalAmount + ")."
            );
        }
    }

    private void saveSplits(UUID ownerId, UUID txnId, List<SplitLineRequest> splits) {
        if (splits == null || splits.isEmpty()) {
            return;
        }
        for (SplitLineRequest s : splits) {
            splitRepository.save(new FinTransactionSplitEntity(
                    UUID.randomUUID(),
                    ownerId,
                    txnId,
                    s.categoryId(),
                    money(s.amount()),
                    normalizeOptional(s.notes())
            ));
        }
    }

    private void ensureDefaultCategories(UUID ownerId) {
        if (categoryRepository.countByOwnerUserId(ownerId) > 0) {
            return;
        }
        Instant now = Instant.now();
        List<String> expenseDefaults = List.of(
                "Groceries", "Dining", "Utilities", "Transport", "Rent & Housing", "Health", "Subscriptions", "Shopping", "Other"
        );
        for (String name : expenseDefaults) {
            categoryRepository.save(new FinCategoryEntity(UUID.randomUUID(), ownerId, name, CategoryKind.EXPENSE, null, now, now));
        }
        List<String> incomeDefaults = List.of("Salary", "Freelance", "Interest & Dividends", "Other Income");
        for (String name : incomeDefaults) {
            categoryRepository.save(new FinCategoryEntity(UUID.randomUUID(), ownerId, name, CategoryKind.INCOME, null, now, now));
        }
    }

    private List<TransactionDto> mapTransactions(UUID ownerId, List<FinTransactionEntity> entities) {
        if (entities.isEmpty()) return List.of();
        Map<UUID, FinAccountEntity> accounts = accountRepository.findByOwnerUserIdOrderByArchivedAscNameAsc(ownerId)
                .stream().collect(Collectors.toMap(FinAccountEntity::getId, a -> a));
        Map<UUID, FinCategoryEntity> categories = categoryRepository.findByOwnerUserIdOrderByKindAscNameAsc(ownerId)
                .stream().collect(Collectors.toMap(FinCategoryEntity::getId, c -> c));
        List<UUID> ids = entities.stream().map(FinTransactionEntity::getId).toList();
        Map<UUID, List<FinTransactionSplitEntity>> splitsByTxn = splitRepository
                .findByOwnerUserIdAndTransactionIdIn(ownerId, ids).stream()
                .collect(Collectors.groupingBy(FinTransactionSplitEntity::getTransactionId));

        return entities.stream().map(t -> toTxnDto(t, accounts, categories, splitsByTxn.getOrDefault(t.getId(), List.of()))).toList();
    }

    private TransactionDto mapSingleTransaction(UUID ownerId, FinTransactionEntity entity) {
        return mapTransactions(ownerId, List.of(entity)).get(0);
    }

    private static TransactionDto toTxnDto(
            FinTransactionEntity t,
            Map<UUID, FinAccountEntity> accounts,
            Map<UUID, FinCategoryEntity> categories,
            List<FinTransactionSplitEntity> splits) {
        FinAccountEntity acc = accounts.get(t.getAccountId());
        FinAccountEntity trAcc = t.getTransferAccountId() != null ? accounts.get(t.getTransferAccountId()) : null;
        FinCategoryEntity cat = t.getCategoryId() != null ? categories.get(t.getCategoryId()) : null;

        List<SplitLineDto> splitDtos = splits.stream().map(s -> {
            FinCategoryEntity sc = s.getCategoryId() != null ? categories.get(s.getCategoryId()) : null;
            return new SplitLineDto(s.getId(), s.getCategoryId(), sc != null ? sc.getName() : null, s.getAmount(), s.getNotes());
        }).toList();

        return new TransactionDto(
                t.getId(),
                t.getAccountId(),
                acc != null ? acc.getName() : "Account",
                t.getTransferAccountId(),
                trAcc != null ? trAcc.getName() : null,
                t.getCategoryId(),
                cat != null ? cat.getName() : null,
                t.getDirection(),
                t.getAmount(),
                t.getCurrency(),
                t.getTxnDate(),
                t.getMerchant(),
                t.getNotes(),
                t.getSourceType(),
                t.getImportBatchId(),
                splitDtos,
                t.getCreatedAt(),
                t.getUpdatedAt()
        );
    }

    private static AccountDto toAccountDto(FinAccountEntity a, BigDecimal delta) {
        return new AccountDto(
                a.getId(),
                a.getName(),
                a.getAccountType(),
                a.getCurrency(),
                a.getOpeningBalance(),
                a.getOpeningBalance().add(delta).setScale(2, RoundingMode.HALF_UP),
                a.getInstitutionName(),
                a.isArchived(),
                a.getCreatedAt(),
                a.getUpdatedAt()
        );
    }

    private static RecurringRuleDto toRecurringDto(
            FinRecurringRuleEntity r,
            FinAccountEntity account,
            FinCategoryEntity category) {
        return new RecurringRuleDto(
                r.getId(),
                r.getAccountId(),
                account != null ? account.getName() : "Account",
                r.getCategoryId(),
                category != null ? category.getName() : null,
                r.getDirection(),
                r.getAmount(),
                r.getCurrency(),
                r.getMerchant(),
                r.getNotes(),
                r.getFrequency(),
                r.getNextRunDate(),
                r.isActive()
        );
    }

    private static LiabilityDto toLiabilityDto(FinLiabilityEntity l) {
        return new LiabilityDto(
                l.getId(),
                l.getName(),
                l.getLender(),
                l.getPrincipalAmount(),
                l.getOutstandingBalance(),
                l.getInterestRate(),
                l.getEmiAmount(),
                l.getDueDay(),
                l.getTenureMonths(),
                l.getCurrency(),
                l.getNotes(),
                l.getUpdatedAt()
        );
    }

    private static InvestmentDto toInvestmentDto(FinInvestmentEntity i) {
        return new InvestmentDto(
                i.getId(),
                i.getName(),
                i.getInvestmentType(),
                i.getInvestedAmount(),
                i.getCurrentValue(),
                i.getCurrentValue().subtract(i.getInvestedAmount()).setScale(2, RoundingMode.HALF_UP),
                i.getCurrency(),
                i.getInstitution(),
                i.getMaturityDate(),
                i.getValueAsOfDate(),
                i.getValueSource(),
                i.getNotes(),
                i.getUpdatedAt()
        );
    }

    private FinAccountEntity requireAccount(UUID ownerId, UUID accountId) {
        return accountRepository.findByIdAndOwnerUserId(accountId, ownerId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Financial account not found."));
    }

    private FinCategoryEntity requireCategory(UUID ownerId, UUID categoryId) {
        return categoryRepository.findByIdAndOwnerUserId(categoryId, ownerId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Category not found."));
    }

    private static YearMonth parseYearMonth(String raw) {
        if (raw == null || raw.isBlank()) {
            return YearMonth.now();
        }
        try {
            return YearMonth.parse(raw.trim());
        } catch (Exception ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid month format; expected YYYY-MM.");
        }
    }

    private static LocalDate advanceDate(LocalDate current, RecurringFrequency frequency) {
        return switch (frequency) {
            case DAILY -> current.plusDays(1);
            case WEEKLY -> current.plusWeeks(1);
            case MONTHLY -> current.plusMonths(1);
            case YEARLY -> current.plusYears(1);
        };
    }

    private static BigDecimal money(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    private static String normalizeOptional(String s) {
        if (s == null) return null;
        String trimmed = s.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static String csvCell(Object val) {
        if (val == null) return "";
        String s = val.toString();
        if (s.indexOf(',') >= 0 || s.indexOf('"') >= 0 || s.indexOf('\n') >= 0 || s.indexOf('\r') >= 0) {
            return '"' + s.replace("\"", "\"\"") + '"';
        }
        return s;
    }
}
