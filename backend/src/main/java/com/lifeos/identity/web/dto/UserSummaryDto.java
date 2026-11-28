package com.lifeos.identity.web.dto;

import java.util.UUID;

public record UserSummaryDto(
        UUID id,
        String email,
        String displayName
) {
}
