package com.lifeos.identity.web.dto;

public record AuthStatusDto(
        boolean initialized,
        boolean authenticated,
        UserSummaryDto user
) {
}
