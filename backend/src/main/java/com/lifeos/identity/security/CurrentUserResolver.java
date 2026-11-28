package com.lifeos.identity.security;

import com.lifeos.shared.web.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;

/**
 * Resolves the authenticated LifeOS principal cleanly inside controllers.
 */
public final class CurrentUserResolver {

    private CurrentUserResolver() {
    }

    public static LifeosUserDetails require(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof LifeosUserDetails details)) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Authentication required.");
        }
        return details;
    }
}
