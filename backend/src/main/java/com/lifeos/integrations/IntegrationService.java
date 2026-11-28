package com.lifeos.integrations;

import com.lifeos.audit.AuditService;
import com.lifeos.export.CoreExportService;
import com.lifeos.integrations.GitHubIntegrationClient.ExternalWriteResult;
import com.lifeos.integrations.domain.IntegrationActionProposalEntity;
import com.lifeos.integrations.domain.IntegrationActionProposalRepository;
import com.lifeos.integrations.domain.IntegrationConnectionEntity;
import com.lifeos.integrations.domain.IntegrationConnectionRepository;
import com.lifeos.integrations.domain.IntegrationEnums.ConnectionStatus;
import com.lifeos.integrations.domain.IntegrationEnums.IntegrationActionType;
import com.lifeos.integrations.domain.IntegrationEnums.IntegrationProvider;
import com.lifeos.integrations.domain.IntegrationEnums.ProposalStatus;
import com.lifeos.integrations.domain.IntegrationSyncItemEntity;
import com.lifeos.integrations.domain.IntegrationSyncItemRepository;
import com.lifeos.integrations.web.dto.IntegrationDtos.ActionProposalDto;
import com.lifeos.integrations.web.dto.IntegrationDtos.ConnectionDto;
import com.lifeos.integrations.web.dto.IntegrationDtos.GoogleAuthUrlDto;
import com.lifeos.integrations.web.dto.IntegrationDtos.IntegrationOverviewDto;
import com.lifeos.integrations.web.dto.IntegrationDtos.ProposeActionRequest;
import com.lifeos.integrations.web.dto.IntegrationDtos.SyncedItemDto;
import com.lifeos.shared.web.ApiException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Coordinates optional Google & GitHub connections, AES-GCM encrypted tokens,
 * read-first syncing, and approval-gated external writes.
 */
@Service
public class IntegrationService {

    private static final List<String> DEFAULT_GOOGLE_READONLY_SCOPES = List.of(
            "https://www.googleapis.com/auth/calendar.readonly",
            "https://www.googleapis.com/auth/gmail.readonly",
            "https://www.googleapis.com/auth/drive.readonly"
    );

    private static final List<String> GOOGLE_WRITE_SCOPES = List.of(
            "https://www.googleapis.com/auth/calendar.events",
            "https://www.googleapis.com/auth/gmail.compose",
            "https://www.googleapis.com/auth/drive.file"
    );

    private final IntegrationProperties properties;
    private final TokenEncryptionService encryptionService;
    private final IntegrationConnectionRepository connectionRepository;
    private final IntegrationSyncItemRepository syncItemRepository;
    private final IntegrationActionProposalRepository proposalRepository;
    private final GoogleIntegrationClient googleClient;
    private final GitHubIntegrationClient githubClient;
    private final CoreExportService coreExportService;
    private final AuditService auditService;

    public IntegrationService(
            IntegrationProperties properties,
            TokenEncryptionService encryptionService,
            IntegrationConnectionRepository connectionRepository,
            IntegrationSyncItemRepository syncItemRepository,
            IntegrationActionProposalRepository proposalRepository,
            GoogleIntegrationClient googleClient,
            GitHubIntegrationClient githubClient,
            CoreExportService coreExportService,
            AuditService auditService) {
        this.properties = properties;
        this.encryptionService = encryptionService;
        this.connectionRepository = connectionRepository;
        this.syncItemRepository = syncItemRepository;
        this.proposalRepository = proposalRepository;
        this.googleClient = googleClient;
        this.githubClient = githubClient;
        this.coreExportService = coreExportService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public IntegrationOverviewDto getOverview(UUID ownerId) {
        Map<IntegrationProvider, IntegrationConnectionEntity> existing = connectionRepository
                .findByOwnerUserIdOrderByProviderAsc(ownerId).stream()
                .collect(java.util.stream.Collectors.toMap(IntegrationConnectionEntity::getProvider, c -> c));

        List<ConnectionDto> connections = List.of(
                toConnectionDto(IntegrationProvider.GOOGLE, existing.get(IntegrationProvider.GOOGLE),
                        properties.getGoogle().isConfigured()),
                toConnectionDto(IntegrationProvider.GITHUB, existing.get(IntegrationProvider.GITHUB), true)
        );

        List<SyncedItemDto> synced = syncItemRepository
                .findByOwnerUserIdOrderByOccurredAtDescSyncedAtDesc(ownerId).stream()
                .map(IntegrationService::toSyncedDto)
                .toList();

        List<ActionProposalDto> proposals = proposalRepository
                .findByOwnerUserIdOrderByCreatedAtDesc(ownerId).stream()
                .map(IntegrationService::toProposalDto)
                .toList();

        return new IntegrationOverviewDto(connections, synced, proposals);
    }

    // --- Google OAuth ---

    @Transactional
    public GoogleAuthUrlDto startGoogleAuth(UUID ownerId, boolean includeWriteScopes) {
        if (!properties.getGoogle().isConfigured()) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "Google OAuth credentials are not configured (set LIFEOS_GOOGLE_CLIENT_ID and LIFEOS_GOOGLE_CLIENT_SECRET)."
            );
        }
        List<String> scopes = new ArrayList<>(DEFAULT_GOOGLE_READONLY_SCOPES);
        if (includeWriteScopes) {
            scopes.addAll(GOOGLE_WRITE_SCOPES);
        }

        String state = UUID.randomUUID().toString();
        Instant now = Instant.now();
        IntegrationConnectionEntity conn = connectionRepository
                .findByOwnerUserIdAndProvider(ownerId, IntegrationProvider.GOOGLE)
                .orElseGet(() -> new IntegrationConnectionEntity(
                        UUID.randomUUID(), ownerId, IntegrationProvider.GOOGLE, ConnectionStatus.DISCONNECTED, now, now));

        conn.setOauthState(state);
        conn.setLastError(null);
        conn.setUpdatedAt(now);
        connectionRepository.save(conn);

        return new GoogleAuthUrlDto(googleClient.buildAuthorizationUrl(state, scopes), scopes);
    }

    @Transactional
    public String completeGoogleCallback(UUID ownerId, String code, String state, String error) {
        IntegrationConnectionEntity conn = connectionRepository
                .findByOwnerUserIdAndProvider(ownerId, IntegrationProvider.GOOGLE)
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "No pending Google OAuth request."));

        if (error != null && !error.isBlank()) {
            conn.setStatus(ConnectionStatus.ERROR);
            conn.setLastError("Google authorization declined: " + error);
            conn.setOauthState(null);
            conn.setUpdatedAt(Instant.now());
            connectionRepository.save(conn);
            return properties.getFrontendRedirectUrl() + "?error=" + error;
        }

        if (state == null || !state.equals(conn.getOauthState())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid Google OAuth state.");
        }

        GoogleIntegrationClient.TokenResponse tokens = googleClient.exchangeCode(code);
        Instant now = Instant.now();
        conn.setStatus(ConnectionStatus.CONNECTED);
        conn.setEncryptedAccessToken(encryptionService.encrypt(tokens.accessToken()));
        if (tokens.refreshToken() != null && !tokens.refreshToken().isBlank()) {
            conn.setEncryptedRefreshToken(encryptionService.encrypt(tokens.refreshToken()));
        }
        conn.setTokenExpiresAt(now.plusSeconds(tokens.expiresInSeconds()));
        conn.setGrantedScopes(tokens.scope());
        conn.setAccountLabel("Google Account");
        conn.setOauthState(null);
        conn.setLastError(null);
        conn.setUpdatedAt(now);
        connectionRepository.save(conn);

        auditService.record(ownerId, "USER", "INTEGRATION_CONNECTED", "INTEGRATION", "GOOGLE",
                Map.of("scopes", tokens.scope() != null ? tokens.scope() : ""));
        return properties.getFrontendRedirectUrl() + "?connected=google";
    }

    // --- GitHub PAT ---

    @Transactional
    public ConnectionDto connectGithub(UUID ownerId, String rawToken) {
        String trimmed = rawToken == null ? "" : rawToken.trim();
        if (trimmed.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "GitHub token is required.");
        }

        GitHubIntegrationClient.GithubProfile profile = githubClient.verifyToken(trimmed);
        Instant now = Instant.now();

        IntegrationConnectionEntity conn = connectionRepository
                .findByOwnerUserIdAndProvider(ownerId, IntegrationProvider.GITHUB)
                .orElseGet(() -> new IntegrationConnectionEntity(
                        UUID.randomUUID(), ownerId, IntegrationProvider.GITHUB, ConnectionStatus.DISCONNECTED, now, now));

        conn.setStatus(ConnectionStatus.CONNECTED);
        conn.setAccountLabel("@" + profile.login());
        conn.setGrantedScopes(profile.scopes());
        conn.setEncryptedAccessToken(encryptionService.encrypt(trimmed));
        conn.setLastError(null);
        conn.setUpdatedAt(now);
        connectionRepository.save(conn);

        auditService.record(ownerId, "USER", "INTEGRATION_CONNECTED", "INTEGRATION", "GITHUB",
                Map.of("accountLabel", conn.getAccountLabel()));
        return toConnectionDto(IntegrationProvider.GITHUB, conn, true);
    }

    // --- Disconnect / Revoke ---

    @Transactional
    public void disconnect(UUID ownerId, IntegrationProvider provider) {
        IntegrationConnectionEntity conn = connectionRepository
                .findByOwnerUserIdAndProvider(ownerId, provider)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Connection not found."));

        if (provider == IntegrationProvider.GOOGLE && conn.getEncryptedAccessToken() != null) {
            googleClient.revokeToken(encryptionService.decrypt(conn.getEncryptedAccessToken()));
        }

        conn.setStatus(ConnectionStatus.DISCONNECTED);
        conn.setEncryptedAccessToken(null);
        conn.setEncryptedRefreshToken(null);
        conn.setTokenExpiresAt(null);
        conn.setGrantedScopes(null);
        conn.setOauthState(null);
        conn.setLastError(null);
        conn.setUpdatedAt(Instant.now());
        connectionRepository.save(conn);

        syncItemRepository.deleteByOwnerUserIdAndProvider(ownerId, provider);
        auditService.record(ownerId, "USER", "INTEGRATION_DISCONNECTED", "INTEGRATION", provider.name(), Map.of());
    }

    // --- Sync ---

    @Transactional
    public List<SyncedItemDto> syncProvider(UUID ownerId, IntegrationProvider provider) {
        IntegrationConnectionEntity conn = requireConnected(ownerId, provider);
        Instant now = Instant.now();

        try {
            if (provider == IntegrationProvider.GITHUB) {
                String token = encryptionService.decrypt(conn.getEncryptedAccessToken());
                List<GitHubIntegrationClient.GithubSyncItem> items = githubClient.syncRepositoriesAndIssues(token);
                for (var item : items) {
                    upsertSyncItem(ownerId, IntegrationProvider.GITHUB, item.itemKind(), item.externalId(),
                            item.title(), item.subtitle(), item.externalUrl(), item.occurredAt(), item.metadata(), now);
                }
            } else {
                String token = ensureValidGoogleAccessToken(conn, now);
                List<String> partialErrors = new ArrayList<>();
                syncGoogleSection(() -> googleClient.syncCalendarEvents(token), ownerId, now, partialErrors, "Calendar");
                syncGoogleSection(() -> googleClient.syncGmailMessages(token), ownerId, now, partialErrors, "Gmail");
                syncGoogleSection(() -> googleClient.syncDriveFiles(token), ownerId, now, partialErrors, "Drive");
                if (!partialErrors.isEmpty()) {
                    conn.setLastError("Partial sync warning: " + String.join("; ", partialErrors));
                } else {
                    conn.setLastError(null);
                }
            }
            conn.setLastSyncedAt(now);
            conn.setUpdatedAt(now);
            connectionRepository.save(conn);
        } catch (ApiException ex) {
            if (ex.getStatus() == HttpStatus.UNAUTHORIZED) {
                conn.setStatus(ConnectionStatus.REVOKED);
            } else {
                conn.setStatus(ConnectionStatus.ERROR);
            }
            conn.setLastError(ex.getMessage());
            conn.setUpdatedAt(now);
            connectionRepository.save(conn);
            throw ex;
        }

        return syncItemRepository.findByOwnerUserIdOrderByOccurredAtDescSyncedAtDesc(ownerId).stream()
                .filter(s -> s.getProvider() == provider)
                .map(IntegrationService::toSyncedDto)
                .toList();
    }

    // --- Approval-gated External Write Proposals ---

    @Transactional
    public ActionProposalDto proposeAction(UUID ownerId, ProposeActionRequest request) {
        requireConnected(ownerId, request.provider());
        validateProposalProviderMatch(request.provider(), request.actionType());

        Instant now = Instant.now();
        IntegrationActionProposalEntity entity = new IntegrationActionProposalEntity(
                UUID.randomUUID(),
                ownerId,
                request.provider(),
                request.actionType(),
                ProposalStatus.PENDING,
                request.summary().trim(),
                request.payload(),
                now
        );
        proposalRepository.save(entity);

        auditService.record(ownerId, "USER", "INTEGRATION_ACTION_PROPOSED", "INTEGRATION_PROPOSAL",
                entity.getId().toString(), Map.of("actionType", request.actionType().name()));
        return toProposalDto(entity);
    }

    @Transactional
    public ActionProposalDto approveProposal(UUID ownerId, UUID proposalId) {
        IntegrationActionProposalEntity proposal = proposalRepository.findByIdAndOwnerUserId(proposalId, ownerId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Proposal not found."));
        if (proposal.getStatus() != ProposalStatus.PENDING) {
            throw new ApiException(HttpStatus.CONFLICT, "Proposal has already been resolved.");
        }

        IntegrationConnectionEntity conn = requireConnected(ownerId, proposal.getProvider());
        Instant now = Instant.now();

        try {
            ExternalWriteResult result = executeProposal(ownerId, conn, proposal, now);
            proposal.setStatus(ProposalStatus.EXECUTED);
            proposal.setExternalId(result.externalId());
            proposal.setExternalUrl(result.externalUrl());
            proposal.setResolvedAt(now);
            proposalRepository.save(proposal);

            auditService.record(ownerId, "USER", "INTEGRATION_ACTION_APPROVED", "INTEGRATION_PROPOSAL",
                    proposalId.toString(), Map.of("actionType", proposal.getActionType().name()));
            return toProposalDto(proposal);
        } catch (Exception ex) {
            proposal.setStatus(ProposalStatus.FAILED);
            proposal.setErrorMessage(ex.getMessage());
            proposal.setResolvedAt(now);
            proposalRepository.save(proposal);
            throw ex;
        }
    }

    @Transactional
    public ActionProposalDto rejectProposal(UUID ownerId, UUID proposalId) {
        IntegrationActionProposalEntity proposal = proposalRepository.findByIdAndOwnerUserId(proposalId, ownerId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Proposal not found."));
        if (proposal.getStatus() != ProposalStatus.PENDING) {
            throw new ApiException(HttpStatus.CONFLICT, "Proposal has already been resolved.");
        }
        proposal.setStatus(ProposalStatus.REJECTED);
        proposal.setResolvedAt(Instant.now());
        proposalRepository.save(proposal);

        auditService.record(ownerId, "USER", "INTEGRATION_ACTION_REJECTED", "INTEGRATION_PROPOSAL",
                proposalId.toString(), Map.of("actionType", proposal.getActionType().name()));
        return toProposalDto(proposal);
    }

    // --- Helpers ---

    private ExternalWriteResult executeProposal(
            UUID ownerId,
            IntegrationConnectionEntity conn,
            IntegrationActionProposalEntity proposal,
            Instant now) {
        Map<String, Object> payload = proposal.getPayloadJson();
        return switch (proposal.getActionType()) {
            case CREATE_GITHUB_ISSUE -> {
                String token = encryptionService.decrypt(conn.getEncryptedAccessToken());
                yield githubClient.createIssue(
                        token,
                        String.valueOf(payload.getOrDefault("repo", "")),
                        String.valueOf(payload.getOrDefault("title", proposal.getSummary())),
                        String.valueOf(payload.getOrDefault("body", ""))
                );
            }
            case CREATE_CALENDAR_EVENT -> {
                String token = ensureValidGoogleAccessToken(conn, now);
                yield googleClient.createCalendarEvent(token, payload);
            }
            case CREATE_GMAIL_DRAFT -> {
                String token = ensureValidGoogleAccessToken(conn, now);
                String to = String.valueOf(payload.getOrDefault("to", ""));
                String subject = String.valueOf(payload.getOrDefault("subject", proposal.getSummary()));
                String body = String.valueOf(payload.getOrDefault("body", ""));
                String rfc2822 = "To: " + to + "\r\nSubject: " + subject + "\r\nContent-Type: text/plain; charset=UTF-8\r\n\r\n" + body;
                String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(rfc2822.getBytes(StandardCharsets.UTF_8));
                yield googleClient.createGmailDraft(token, raw);
            }
            case BACKUP_TO_DRIVE -> {
                String token = ensureValidGoogleAccessToken(conn, now);
                byte[] exportBytes = coreExportService.exportCoreJson(ownerId);
                String filename = "lifeos-backup-" + LocalDate.now(ZoneOffset.UTC) + ".json";
                yield googleClient.uploadBackupToDrive(token, filename, exportBytes);
            }
        };
    }

    private String ensureValidGoogleAccessToken(IntegrationConnectionEntity conn, Instant now) {
        if (conn.getTokenExpiresAt() != null
                && conn.getTokenExpiresAt().isBefore(now.plusSeconds(60))
                && conn.getEncryptedRefreshToken() != null) {
            String refresh = encryptionService.decrypt(conn.getEncryptedRefreshToken());
            var refreshed = googleClient.refreshAccessToken(refresh);
            conn.setEncryptedAccessToken(encryptionService.encrypt(refreshed.accessToken()));
            conn.setTokenExpiresAt(now.plusSeconds(refreshed.expiresInSeconds()));
            conn.setUpdatedAt(now);
            connectionRepository.save(conn);
        }
        return encryptionService.decrypt(conn.getEncryptedAccessToken());
    }

    @FunctionalInterface
    private interface GoogleFetcher {
        List<GoogleIntegrationClient.GoogleSyncItem> fetch();
    }

    private void syncGoogleSection(
            GoogleFetcher fetcher,
            UUID ownerId,
            Instant now,
            List<String> partialErrors,
            String sectionName) {
        try {
            for (var item : fetcher.fetch()) {
                upsertSyncItem(ownerId, IntegrationProvider.GOOGLE, item.itemKind(), item.externalId(),
                        item.title(), item.subtitle(), item.externalUrl(), item.occurredAt(), item.metadata(), now);
            }
        } catch (Exception ex) {
            partialErrors.add(sectionName + ": " + ex.getMessage());
        }
    }

    private void upsertSyncItem(
            UUID ownerId,
            IntegrationProvider provider,
            String itemKind,
            String externalId,
            String title,
            String subtitle,
            String externalUrl,
            Instant occurredAt,
            Map<String, Object> metadata,
            Instant now) {
        IntegrationSyncItemEntity entity = syncItemRepository
                .findByOwnerUserIdAndProviderAndItemKindAndExternalId(ownerId, provider, itemKind, externalId)
                .orElseGet(() -> new IntegrationSyncItemEntity(
                        UUID.randomUUID(), ownerId, provider, itemKind, externalId,
                        truncate(title, 300), truncate(subtitle, 400), externalUrl, occurredAt, metadata, now));
        entity.setTitle(truncate(title, 300));
        entity.setSubtitle(truncate(subtitle, 400));
        entity.setExternalUrl(externalUrl);
        entity.setOccurredAt(occurredAt);
        entity.setMetadataJson(metadata != null ? metadata : Map.of());
        entity.setSyncedAt(now);
        syncItemRepository.save(entity);
    }

    private IntegrationConnectionEntity requireConnected(UUID ownerId, IntegrationProvider provider) {
        IntegrationConnectionEntity conn = connectionRepository.findByOwnerUserIdAndProvider(ownerId, provider)
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, provider + " is not connected."));
        if (conn.getStatus() != ConnectionStatus.CONNECTED || conn.getEncryptedAccessToken() == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, provider + " is not actively connected.");
        }
        return conn;
    }

    private static void validateProposalProviderMatch(IntegrationProvider provider, IntegrationActionType type) {
        boolean valid = (provider == IntegrationProvider.GITHUB && type == IntegrationActionType.CREATE_GITHUB_ISSUE)
                || (provider == IntegrationProvider.GOOGLE && type != IntegrationActionType.CREATE_GITHUB_ISSUE);
        if (!valid) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Action type " + type + " does not match provider " + provider);
        }
    }

    private static ConnectionDto toConnectionDto(
            IntegrationProvider provider,
            IntegrationConnectionEntity conn,
            boolean configured) {
        if (conn == null) {
            return new ConnectionDto(provider, ConnectionStatus.DISCONNECTED, configured, null, List.of(), null, null, null);
        }
        List<String> scopes = (conn.getGrantedScopes() == null || conn.getGrantedScopes().isBlank())
                ? List.of()
                : Arrays.stream(conn.getGrantedScopes().split("[,\\s]+")).filter(s -> !s.isBlank()).toList();
        return new ConnectionDto(
                provider,
                conn.getStatus(),
                configured,
                conn.getAccountLabel(),
                scopes,
                conn.getTokenExpiresAt(),
                conn.getLastSyncedAt(),
                conn.getLastError()
        );
    }

    private static SyncedItemDto toSyncedDto(IntegrationSyncItemEntity s) {
        return new SyncedItemDto(
                s.getId(), s.getProvider(), s.getItemKind(), s.getExternalId(),
                s.getTitle(), s.getSubtitle(), s.getExternalUrl(), s.getOccurredAt(), s.getMetadataJson(), s.getSyncedAt()
        );
    }

    private static ActionProposalDto toProposalDto(IntegrationActionProposalEntity p) {
        return new ActionProposalDto(
                p.getId(), p.getProvider(), p.getActionType(), p.getStatus(), p.getSummary(),
                p.getPayloadJson(), p.getExternalId(), p.getExternalUrl(), p.getErrorMessage(),
                p.getCreatedAt(), p.getResolvedAt()
        );
    }

    private static String truncate(String val, int max) {
        if (val == null) return null;
        return val.length() <= max ? val : val.substring(0, max);
    }
}
