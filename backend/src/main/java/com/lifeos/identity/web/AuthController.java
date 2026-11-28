package com.lifeos.identity.web;

import com.lifeos.audit.AuditService;
import com.lifeos.identity.IdentityService;
import com.lifeos.identity.security.AuthRateLimiter;
import com.lifeos.identity.security.CurrentUserResolver;
import com.lifeos.identity.security.LifeosUserDetails;
import com.lifeos.identity.web.dto.AuthStatusDto;
import com.lifeos.identity.web.dto.BootstrapRequest;
import com.lifeos.identity.web.dto.LoginRequest;
import com.lifeos.identity.web.dto.UserSummaryDto;
import com.lifeos.shared.web.ApiException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Handles single-owner bootstrap, session login/logout, and current-session inspection.
 */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final IdentityService identityService;
    private final AuthenticationManager authenticationManager;
    private final UserDetailsService userDetailsService;
    private final SecurityContextRepository securityContextRepository;
    private final AuthRateLimiter rateLimiter;
    private final AuditService auditService;

    public AuthController(
            IdentityService identityService,
            AuthenticationManager authenticationManager,
            UserDetailsService userDetailsService,
            SecurityContextRepository securityContextRepository,
            AuthRateLimiter rateLimiter,
            AuditService auditService) {
        this.identityService = identityService;
        this.authenticationManager = authenticationManager;
        this.userDetailsService = userDetailsService;
        this.securityContextRepository = securityContextRepository;
        this.rateLimiter = rateLimiter;
        this.auditService = auditService;
    }

    @GetMapping("/status")
    public AuthStatusDto status(Authentication authentication) {
        boolean initialized = identityService.isInitialized();
        if (authentication != null && authentication.getPrincipal() instanceof LifeosUserDetails details) {
            return new AuthStatusDto(
                    initialized,
                    true,
                    new UserSummaryDto(details.getUserId(), details.getEmail(), details.getDisplayName())
            );
        }
        return new AuthStatusDto(initialized, false, null);
    }

    @PostMapping("/bootstrap")
    @ResponseStatus(HttpStatus.CREATED)
    public UserSummaryDto bootstrap(
            @Valid @RequestBody BootstrapRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {
        String key = "bootstrap:" + httpRequest.getRemoteAddr();
        rateLimiter.checkAllowed(key);

        UserSummaryDto created = identityService.bootstrapOwner(request);
        LifeosUserDetails userDetails = (LifeosUserDetails) userDetailsService.loadUserByUsername(created.email());
        Authentication auth = UsernamePasswordAuthenticationToken.authenticated(
                userDetails,
                null,
                userDetails.getAuthorities()
        );
        saveSession(auth, httpRequest, httpResponse);
        rateLimiter.reset(key);
        return created;
    }

    @PostMapping("/login")
    public UserSummaryDto login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {
        String key = "login:" + httpRequest.getRemoteAddr();
        rateLimiter.checkAllowed(key);

        try {
            Authentication auth = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.email().trim(), request.password())
            );
            // Rotate session on login to prevent session fixation
            HttpSession existing = httpRequest.getSession(false);
            if (existing != null) {
                existing.invalidate();
            }
            saveSession(auth, httpRequest, httpResponse);
            rateLimiter.reset(key);

            LifeosUserDetails details = (LifeosUserDetails) auth.getPrincipal();
            auditService.record(details.getUserId(), "USER", "LOGIN_SUCCEEDED", "SESSION", null, Map.of());
            return new UserSummaryDto(details.getUserId(), details.getEmail(), details.getDisplayName());
        } catch (AuthenticationException ex) {
            rateLimiter.recordFailure(key);
            auditService.record(null, "ANONYMOUS", "LOGIN_FAILED", "SESSION", null, Map.of());
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password.");
        }
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(
            Authentication authentication,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {
        LifeosUserDetails details = CurrentUserResolver.require(authentication);
        auditService.record(details.getUserId(), "USER", "LOGOUT", "SESSION", null, Map.of());

        HttpSession session = httpRequest.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        SecurityContext empty = SecurityContextHolder.createEmptyContext();
        SecurityContextHolder.clearContext();
        securityContextRepository.saveContext(empty, httpRequest, httpResponse);
    }

    @GetMapping("/me")
    public UserSummaryDto me(Authentication authentication) {
        LifeosUserDetails details = CurrentUserResolver.require(authentication);
        return new UserSummaryDto(details.getUserId(), details.getEmail(), details.getDisplayName());
    }

    private void saveSession(Authentication auth, HttpServletRequest request, HttpServletResponse response) {
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(auth);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, request, response);
    }
}
