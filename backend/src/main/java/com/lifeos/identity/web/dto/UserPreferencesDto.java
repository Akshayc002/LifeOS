package com.lifeos.identity.web.dto;

import java.util.Map;

public record UserPreferencesDto(
        String defaultCurrency,
        String timezone,
        String theme,
        Map<String, Object> dashboardLayout
) {
}
