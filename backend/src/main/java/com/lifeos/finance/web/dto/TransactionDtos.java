package com.lifeos.finance.web.dto;

import com.lifeos.finance.domain.TransactionDirection;
import com.lifeos.finance.domain.TransactionSourceType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class TransactionDtos {
    private TransactionDtos() {}

    public record SplitLineDto(
            UUID id,
            UUID categoryId,
            String categoryName,
            BigDecimal amount,
            String notes
    ) {}

    public record SplitLineRequest(
            UUID categoryId,
            @NotNull @DecimalMin(value = "0.01", message = "Split amount must be positive.")
            BigDecimal amount,
            @Size(max = 250)
            String notes
    ) {}

    public record TransactionDto(
            UUID id,
            UUID accountId,
            String accountName,
            UUID transferAccountId,
            String transferAccountName,
            UUID categoryId,
            String categoryName,
            TransactionDirection direction,
            BigDecimal amount,
            String currency,
            LocalDate txnDate,
            String merchant,
            String notes,
            TransactionSourceType sourceType,
            UUID importBatchId,
            List<SplitLineDto> splits,
            Instant createdAt,
            Instant updatedAt
    ) {}

    public record CreateTransactionRequest(
            @NotNull(message = "Account is required.")
            UUID accountId,
            UUID transferAccountId,
            UUID categoryId,
            @NotNull(message = "Direction is required.")
            TransactionDirection direction,
            @NotNull(message = "Amount is required.")
            @DecimalMin(value = "0.01", message = "Amount must be greater than zero.")
            BigDecimal amount,
            @NotNull(message = "Transaction date is required.")
            LocalDate txnDate,
            @Size(max = 160)
            String merchant,
            String notes,
            @Valid List<SplitLineRequest> splits
    ) {}

    public record UpdateTransactionRequest(
            UUID accountId,
            UUID transferAccountId,
            UUID categoryId,
            TransactionDirection direction,
            @DecimalMin(value = "0.01", message = "Amount must be greater than zero.")
            BigDecimal amount,
            LocalDate txnDate,
            @Size(max = 160)
            String merchant,
            String notes,
            @Valid List<SplitLineRequest> splits
    ) {}
}
