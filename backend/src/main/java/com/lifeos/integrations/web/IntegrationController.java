package com.lifeos.integrations.web;

import com.lifeos.identity.security.CurrentUserResolver;
import com.lifeos.integrations.IntegrationService;
import com.lifeos.integrations.domain.IntegrationEnums.IntegrationProvider;
import com.lifeos.integrations.web.dto.IntegrationDtos.ActionProposalDto;
import com.lifeos.integrations.web.dto.IntegrationDtos.ConnectGithubRequest;
import com.lifeos.integrations.web.dto.IntegrationDtos.ConnectionDto;
import com.lifeos.integrations.web.dto.IntegrationDtos.GoogleAuthUrlDto;
import com.lifeos.integrations.web.dto.IntegrationDtos.IntegrationOverviewDto;
import com.lifeos.integrations.web.dto.IntegrationDtos.ProposeActionRequest;
import com.lifeos.integrations.web.dto.IntegrationDtos.SyncedItemDto;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST API for optional Google & GitHub integrations, sync, and approval-gated external actions.
 */
@RestController
@RequestMapping("/api/v1/integrations")
public class IntegrationController {

    private final IntegrationService integrationService;

    public IntegrationController(IntegrationService integrationService) {
        this.integrationService = integrationService;
    }

    @GetMapping
    public IntegrationOverviewDto getOverview(Authentication authentication) {
        return integrationService.getOverview(CurrentUserResolver.require(authentication).getUserId());
    }

    @PostMapping("/google/auth-url")
    public GoogleAuthUrlDto startGoogleAuth(
            Authentication authentication,
            @RequestParam(defaultValue = "false") boolean includeWriteScopes) {
        return integrationService.startGoogleAuth(
                CurrentUserResolver.require(authentication).getUserId(), includeWriteScopes);
    }

    @GetMapping("/google/callback")
    public ResponseEntity<Void> googleCallback(
            Authentication authentication,
            @RequestParam(required = false) String code,
            @RequestParam(required = false) String state,
            @RequestParam(required = false) String error) {
        String redirect = integrationService.completeGoogleCallback(
                CurrentUserResolver.require(authentication).getUserId(), code, state, error);
        return ResponseEntity.status(HttpStatus.FOUND).location(URI.create(redirect)).build();
    }

    @PostMapping("/github/connect")
    public ConnectionDto connectGithub(
            Authentication authentication,
            @Valid @RequestBody ConnectGithubRequest request) {
        return integrationService.connectGithub(
                CurrentUserResolver.require(authentication).getUserId(), request.personalAccessToken());
    }

    @PostMapping("/{provider}/sync")
    public List<SyncedItemDto> syncProvider(
            Authentication authentication,
            @PathVariable IntegrationProvider provider) {
        return integrationService.syncProvider(CurrentUserResolver.require(authentication).getUserId(), provider);
    }

    @DeleteMapping("/{provider}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void disconnect(
            Authentication authentication,
            @PathVariable IntegrationProvider provider) {
        integrationService.disconnect(CurrentUserResolver.require(authentication).getUserId(), provider);
    }

    @PostMapping("/proposals")
    @ResponseStatus(HttpStatus.CREATED)
    public ActionProposalDto proposeAction(
            Authentication authentication,
            @Valid @RequestBody ProposeActionRequest request) {
        return integrationService.proposeAction(CurrentUserResolver.require(authentication).getUserId(), request);
    }

    @PostMapping("/proposals/{proposalId}/approve")
    public ActionProposalDto approveProposal(
            Authentication authentication,
            @PathVariable UUID proposalId) {
        return integrationService.approveProposal(CurrentUserResolver.require(authentication).getUserId(), proposalId);
    }

    @PostMapping("/proposals/{proposalId}/reject")
    public ActionProposalDto rejectProposal(
            Authentication authentication,
            @PathVariable UUID proposalId) {
        return integrationService.rejectProposal(CurrentUserResolver.require(authentication).getUserId(), proposalId);
    }
}
