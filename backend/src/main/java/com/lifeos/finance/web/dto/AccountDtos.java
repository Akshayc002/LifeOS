package com.lifeos.finance.web.dto;

import com.lifeos.finance.domain.AccountType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public final class AccountDtos {
    private AccountDtos() {}

    public record AccountDto(
            UUID id,
            String name,
            AccountType accountType,
            String currency,
            BigDecimal openingBalance,
            BigDecimal currentBalance,
            String institutionName,
            boolean archived,
            Instant createdAt,
            Instant updatedAt
    ) {}

    public record CreateAccountRequest(
            @NotBlank(message = "Account name is required.")
            @Size(max = 120)
            String name,
            @NotNull(message = "Account type is required.")
            AccountType accountType,
            @Size(min = 3, max = 3)
            String currency,
            BigDecimal openingBalance,
            @Size(max = 120)
            String institutionName
    ) {}
}
