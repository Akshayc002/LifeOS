package com.lifeos.finance.web.dto;

import com.lifeos.finance.domain.InvestmentType;
import com.lifeos.finance.domain.RecurringFrequency;
import com.lifeos.finance.domain.TransactionDirection;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class PlanningDtos {
    private PlanningDtos() {}

    public record BudgetStatusDto(
            UUID id,
            UUID categoryId,
            String categoryName,
            String yearMonth,
            BigDecimal limitAmount,
            BigDecimal spentAmount,
            BigDecimal varianceAmount,
            String currency
    ) {}

    public record UpsertBudgetRequest(
            @NotNull UUID categoryId,
            @NotBlank @Pattern(regexp = "\\d{4}-\\d{2}", message = "Month must be YYYY-MM.")
            String yearMonth,
            @NotNull @DecimalMin("0.01") BigDecimal limitAmount
    ) {}

    public record RecurringRuleDto(
            UUID id,
            UUID accountId,
            String accountName,
            UUID categoryId,
            String categoryName,
            TransactionDirection direction,
            BigDecimal amount,
            String currency,
            String merchant,
            String notes,
            RecurringFrequency frequency,
            LocalDate nextRunDate,
            boolean active
    ) {}

    public record CreateRecurringRuleRequest(
            @NotNull UUID accountId,
            UUID categoryId,
            @NotNull TransactionDirection direction,
            @NotNull @DecimalMin("0.01") BigDecimal amount,
            @Size(max = 160) String merchant,
            String notes,
            @NotNull RecurringFrequency frequency,
            @NotNull LocalDate nextRunDate
    ) {}

    public record LiabilityDto(
            UUID id,
            String name,
            String lender,
            BigDecimal principalAmount,
            BigDecimal outstandingBalance,
            BigDecimal interestRate,
            BigDecimal emiAmount,
            Integer dueDay,
            Integer tenureMonths,
            String currency,
            String notes,
            Instant updatedAt
    ) {}

    public record CreateLiabilityRequest(
            @NotBlank @Size(max = 160) String name,
            @Size(max = 120) String lender,
            @NotNull @DecimalMin("0.00") BigDecimal principalAmount,
            @NotNull @DecimalMin("0.00") BigDecimal outstandingBalance,
            BigDecimal interestRate,
            BigDecimal emiAmount,
            Integer dueDay,
            Integer tenureMonths,
            String notes
    ) {}

    public record InvestmentDto(
            UUID id,
            String name,
            InvestmentType investmentType,
            BigDecimal investedAmount,
            BigDecimal currentValue,
            BigDecimal gainLossAmount,
            String currency,
            String institution,
            LocalDate maturityDate,
            LocalDate valueAsOfDate,
            String valueSource,
            String notes,
            Instant updatedAt
    ) {}

    public record CreateInvestmentRequest(
            @NotBlank @Size(max = 160) String name,
            @NotNull InvestmentType investmentType,
            @NotNull @DecimalMin("0.00") BigDecimal investedAmount,
            @NotNull @DecimalMin("0.00") BigDecimal currentValue,
            @Size(max = 120) String institution,
            LocalDate maturityDate,
            LocalDate valueAsOfDate,
            @Size(max = 120) String valueSource,
            String notes
    ) {}

    public record CategoryBreakdownDto(
            UUID categoryId,
            String categoryName,
            BigDecimal spentAmount,
            BigDecimal budgetLimit
    ) {}

    public record MonthlyTrendPointDto(
            String yearMonth,
            BigDecimal incomeTotal,
            BigDecimal expenseTotal,
            BigDecimal netSavings
    ) {}

    public record MonthlyReportDto(
            String yearMonth,
            String currency,
            BigDecimal totalNetBalance,
            BigDecimal incomeTotal,
            BigDecimal expenseTotal,
            BigDecimal netSavings,
            BigDecimal transferVolume,
            List<CategoryBreakdownDto> categoryBreakdown,
            List<BudgetStatusDto> budgets,
            List<MonthlyTrendPointDto> monthlyTrend,
            BigDecimal totalLiabilityBalance,
            BigDecimal totalMonthlyEmi,
            BigDecimal totalInvestmentValue
    ) {}
}
