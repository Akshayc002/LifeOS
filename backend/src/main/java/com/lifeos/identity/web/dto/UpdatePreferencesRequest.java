package com.lifeos.identity.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.Map;

public record UpdatePreferencesRequest(
        @NotBlank(message = "Currency is required")
        @Pattern(regexp = "^[A-Z]{3}$", message = "Currency must be a 3-letter ISO code")
        String defaultCurrency,

        @NotBlank(message = "Timezone is required")
        @Size(max = 64)
        String timezone,

        @NotBlank(message = "Theme is required")
        @Pattern(regexp = "^(light|dark|system)$", message = "Theme must be light, dark, or system")
        String theme,

        Map<String, Object> dashboardLayout
) {
}
