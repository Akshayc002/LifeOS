package com.lifeos.finance.web.dto;

import com.lifeos.finance.domain.TransactionDirection;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class CsvImportDtos {
    private CsvImportDtos() {}

    public record CsvPreviewRowDto(
            int rowNumber,
            LocalDate txnDate,
            TransactionDirection direction,
            BigDecimal amount,
            String merchant,
            String notes,
            UUID suggestedCategoryId,
            String rowHash,
            boolean possibleDuplicate,
            String duplicateReason,
            Map<String, String> rawRow
    ) {}

    public record CsvPreviewResponseDto(
            UUID accountId,
            String filename,
            int totalRows,
            int duplicateCount,
            List<String> warnings,
            List<CsvPreviewRowDto> rows
    ) {}

    public record CsvCommitRowRequest(
            @NotNull LocalDate txnDate,
            @NotNull TransactionDirection direction,
            @NotNull BigDecimal amount,
            String merchant,
            String notes,
            UUID categoryId,
            String rowHash,
            Map<String, String> rawRow
    ) {}

    public record CsvCommitRequest(
            @NotNull UUID accountId,
            @NotEmpty @Valid List<CsvCommitRowRequest> rows
    ) {}

    public record CsvCommitResponseDto(
            UUID importBatchId,
            int importedCount
    ) {}
}
