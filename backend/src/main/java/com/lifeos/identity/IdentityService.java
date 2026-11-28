package com.lifeos.identity;

import com.lifeos.audit.AuditService;
import com.lifeos.identity.domain.UserEntity;
import com.lifeos.identity.domain.UserPreferenceEntity;
import com.lifeos.identity.domain.UserPreferenceRepository;
import com.lifeos.identity.domain.UserRepository;
import com.lifeos.identity.web.dto.BootstrapRequest;
import com.lifeos.identity.web.dto.UpdatePreferencesRequest;
import com.lifeos.identity.web.dto.UserPreferencesDto;
import com.lifeos.identity.web.dto.UserSummaryDto;
import com.lifeos.shared.web.ApiException;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Currency;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Manages single-owner account initialization and user preferences.
 */
@Service
public class IdentityService {

    private final UserRepository userRepository;
    private final UserPreferenceRepository preferenceRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;
    private final String defaultCurrency;
    private final String defaultTimezone;

    public IdentityService(
            UserRepository userRepository,
            UserPreferenceRepository preferenceRepository,
            PasswordEncoder passwordEncoder,
            AuditService auditService,
            @Value("${lifeos.defaults.currency:INR}") String defaultCurrency,
            @Value("${lifeos.defaults.timezone:Asia/Kolkata}") String defaultTimezone) {
        this.userRepository = userRepository;
        this.preferenceRepository = preferenceRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
        this.defaultCurrency = defaultCurrency;
        this.defaultTimezone = defaultTimezone;
    }

    @Transactional(readOnly = true)
    public boolean isInitialized() {
        return userRepository.count() > 0;
    }

    /**
     * Bootstraps the initial personal owner account when no users exist yet.
     */
    @Transactional
    public synchronized UserSummaryDto bootstrapOwner(BootstrapRequest request) {
        if (userRepository.count() > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "LifeOS is already initialized. Public registration is disabled.");
        }

        Instant now = Instant.now();
        UUID userId = UUID.randomUUID();
        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);
        String displayName = request.displayName().trim();

        UserEntity user = new UserEntity(
                userId,
                normalizedEmail,
                displayName,
                passwordEncoder.encode(request.password()),
                true,
                now,
                now
        );
        userRepository.save(user);

        UserPreferenceEntity preferences = new UserPreferenceEntity(
                userId,
                defaultCurrency,
                defaultTimezone,
                "system",
                Map.of(),
                now,
                now
        );
        preferenceRepository.save(preferences);

        auditService.record(
                userId,
                "USER",
                "OWNER_BOOTSTRAPPED",
                "USER",
                userId.toString(),
                Map.of("defaultCurrency", defaultCurrency, "timezone", defaultTimezone)
        );

        return new UserSummaryDto(user.getId(), user.getEmail(), user.getDisplayName());
    }

    @Transactional(readOnly = true)
    public UserPreferencesDto getPreferences(UUID userId) {
        UserPreferenceEntity pref = preferenceRepository.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Preferences not found."));
        return toDto(pref);
    }

    @Transactional
    public UserPreferencesDto updatePreferences(UUID userId, UpdatePreferencesRequest request) {
        validateCurrency(request.defaultCurrency());
        validateTimezone(request.timezone());

        UserPreferenceEntity pref = preferenceRepository.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Preferences not found."));

        pref.setDefaultCurrency(request.defaultCurrency());
        pref.setTimezone(request.timezone());
        pref.setTheme(request.theme());
        if (request.dashboardLayout() != null) {
            pref.setDashboardLayout(request.dashboardLayout());
        }
        pref.setUpdatedAt(Instant.now());
        preferenceRepository.save(pref);

        auditService.record(
                userId,
                "USER",
                "PREFERENCES_UPDATED",
                "USER_PREFERENCE",
                userId.toString(),
                Map.of(
                        "defaultCurrency", pref.getDefaultCurrency(),
                        "timezone", pref.getTimezone(),
                        "theme", pref.getTheme()
                )
        );

        return toDto(pref);
    }

    private static void validateCurrency(String currencyCode) {
        boolean valid = Currency.getAvailableCurrencies().stream()
                .anyMatch(c -> c.getCurrencyCode().equals(currencyCode));
        if (!valid) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Unsupported ISO currency code: " + currencyCode);
        }
    }

    private static void validateTimezone(String timezone) {
        if (!ZoneId.getAvailableZoneIds().contains(timezone)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid IANA timezone: " + timezone);
        }
    }

    private static UserPreferencesDto toDto(UserPreferenceEntity pref) {
        return new UserPreferencesDto(
                pref.getDefaultCurrency(),
                pref.getTimezone(),
                pref.getTheme(),
                pref.getDashboardLayout()
        );
    }
}
