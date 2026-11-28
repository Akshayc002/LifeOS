package com.lifeos.identity.web;

import com.lifeos.identity.IdentityService;
import com.lifeos.identity.security.CurrentUserResolver;
import com.lifeos.identity.security.LifeosUserDetails;
import com.lifeos.identity.web.dto.UpdatePreferencesRequest;
import com.lifeos.identity.web.dto.UserPreferencesDto;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Exposes user preference settings (currency, timezone, theme, dashboard layout).
 */
@RestController
@RequestMapping("/api/v1/settings/preferences")
public class PreferencesController {

    private final IdentityService identityService;

    public PreferencesController(IdentityService identityService) {
        this.identityService = identityService;
    }

    @GetMapping
    public UserPreferencesDto getPreferences(Authentication authentication) {
        LifeosUserDetails user = CurrentUserResolver.require(authentication);
        return identityService.getPreferences(user.getUserId());
    }

    @PutMapping
    public UserPreferencesDto updatePreferences(
            Authentication authentication,
            @Valid @RequestBody UpdatePreferencesRequest request) {
        LifeosUserDetails user = CurrentUserResolver.require(authentication);
        return identityService.updatePreferences(user.getUserId(), request);
    }
}
