package com.lifeos.capture;

import com.lifeos.audit.AuditService;
import com.lifeos.capture.domain.CaptureSourceType;
import com.lifeos.capture.domain.CaptureType;
import com.lifeos.capture.domain.InboxItemEntity;
import com.lifeos.capture.domain.InboxItemRepository;
import com.lifeos.capture.domain.InboxStatus;
import com.lifeos.capture.web.dto.CreateInboxItemRequest;
import com.lifeos.capture.web.dto.DuplicateMatchDto;
import com.lifeos.capture.web.dto.InboxItemDto;
import com.lifeos.capture.web.dto.InboxSummaryDto;
import com.lifeos.capture.web.dto.TagDto;
import com.lifeos.capture.web.dto.UpdateInboxItemRequest;
import com.lifeos.shared.web.ApiException;
import com.lifeos.shared.web.PageDto;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Manages Universal Capture Inbox items, URL duplicate suggestions, and classification updates.
 */
@Service
public class CaptureService {

    public static final String ENTITY_TYPE_INBOX_ITEM = "INBOX_ITEM";

    private final InboxItemRepository inboxItemRepository;
    private final TagService tagService;
    private final AuditService auditService;

    public CaptureService(
            InboxItemRepository inboxItemRepository,
            TagService tagService,
            AuditService auditService) {
        this.inboxItemRepository = inboxItemRepository;
        this.tagService = tagService;
        this.auditService = auditService;
    }

    @Transactional
    public InboxItemDto capture(UUID ownerId, CreateInboxItemRequest request) {
        String rawContent = request.rawContent().trim();
        CaptureType type = request.captureType() != null ? request.captureType() : CaptureType.UNCLASSIFIED;
        CaptureSourceType sourceType = request.sourceType() != null ? request.sourceType() : CaptureSourceType.MANUAL;

        String candidateUrl = request.sourceUrl();
        if ((candidateUrl == null || candidateUrl.isBlank()) && looksLikeSingleHttpUrl(rawContent)) {
            candidateUrl = rawContent;
            if (request.captureType() == null) {
                type = CaptureType.LINK;
            }
        } else if (type == CaptureType.LINK && (candidateUrl == null || candidateUrl.isBlank())) {
            candidateUrl = rawContent;
        }

        UrlNormalizer.NormalizedUrl normalizedUrl = UrlNormalizer.validateAndNormalize(candidateUrl);
        Instant now = Instant.now();
        UUID id = UUID.randomUUID();

        InboxItemEntity entity = new InboxItemEntity(
                id,
                ownerId,
                normalizeOptionalTitle(request.title()),
                rawContent,
                type,
                InboxStatus.INBOX,
                sourceType,
                normalizedUrl != null ? normalizedUrl.original() : null,
                normalizedUrl != null ? normalizedUrl.normalized() : null,
                Map.of(),
                now,
                now
        );
        inboxItemRepository.save(entity);

        List<TagDto> tags = tagService.replaceTags(ownerId, ENTITY_TYPE_INBOX_ITEM, id, request.tags());
        List<DuplicateMatchDto> duplicates = findDuplicates(ownerId, entity.getNormalizedUrl(), entity.getId());

        return toDto(entity, tags, duplicates);
    }

    @Transactional(readOnly = true)
    public PageDto<InboxItemDto> list(
            UUID ownerId,
            InboxStatus status,
            CaptureType captureType,
            String tag,
            int page,
            int size) {
        int boundedPage = Math.max(page, 0);
        int boundedSize = Math.min(Math.max(size, 1), 100);
        Page<InboxItemEntity> result = inboxItemRepository.searchInbox(
                ownerId,
                status,
                captureType,
                TagService.normalizeTag(tag),
                PageRequest.of(boundedPage, boundedSize)
        );

        List<UUID> ids = result.getContent().stream().map(InboxItemEntity::getId).toList();
        Map<UUID, List<TagDto>> tagsByItem = tagService.loadTagsByEntity(ownerId, ENTITY_TYPE_INBOX_ITEM, ids);

        Page<InboxItemDto> mapped = result.map(item -> toDto(
                item,
                tagsByItem.getOrDefault(item.getId(), List.of()),
                findDuplicates(ownerId, item.getNormalizedUrl(), item.getId())
        ));
        return PageDto.from(mapped);
    }

    @Transactional(readOnly = true)
    public InboxSummaryDto summary(UUID ownerId) {
        long inboxCount = inboxItemRepository.countByOwnerUserIdAndStatus(ownerId, InboxStatus.INBOX);
        long archivedCount = inboxItemRepository.countByOwnerUserIdAndStatus(ownerId, InboxStatus.ARCHIVED);
        List<InboxItemEntity> recentEntities =
                inboxItemRepository.findTop5ByOwnerUserIdAndStatusOrderByCapturedAtDesc(ownerId, InboxStatus.INBOX);
        List<UUID> ids = recentEntities.stream().map(InboxItemEntity::getId).toList();
        Map<UUID, List<TagDto>> tagsByItem = tagService.loadTagsByEntity(ownerId, ENTITY_TYPE_INBOX_ITEM, ids);

        List<InboxItemDto> recent = recentEntities.stream()
                .map(item -> toDto(item, tagsByItem.getOrDefault(item.getId(), List.of()), List.of()))
                .toList();
        return new InboxSummaryDto(inboxCount, archivedCount, recent);
    }

    @Transactional
    public InboxItemDto update(UUID ownerId, UUID itemId, UpdateInboxItemRequest request) {
        InboxItemEntity entity = inboxItemRepository.findByIdAndOwnerUserId(itemId, ownerId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Inbox item not found."));

        if (request.title() != null) {
            entity.setTitle(normalizeOptionalTitle(request.title()));
        }
        if (request.captureType() != null) {
            entity.setCaptureType(request.captureType());
        }
        if (request.status() != null) {
            entity.setStatus(request.status());
        }
        if (request.sourceUrl() != null) {
            UrlNormalizer.NormalizedUrl normalizedUrl = UrlNormalizer.validateAndNormalize(request.sourceUrl());
            entity.setSourceUrl(normalizedUrl != null ? normalizedUrl.original() : null);
            entity.setNormalizedUrl(normalizedUrl != null ? normalizedUrl.normalized() : null);
        }
        entity.setUpdatedAt(Instant.now());
        inboxItemRepository.save(entity);

        List<TagDto> tags = request.tags() != null
                ? tagService.replaceTags(ownerId, ENTITY_TYPE_INBOX_ITEM, entity.getId(), request.tags())
                : tagService.loadTagsByEntity(ownerId, ENTITY_TYPE_INBOX_ITEM, List.of(entity.getId()))
                        .getOrDefault(entity.getId(), List.of());

        List<DuplicateMatchDto> duplicates = findDuplicates(ownerId, entity.getNormalizedUrl(), entity.getId());
        return toDto(entity, tags, duplicates);
    }

    @Transactional(readOnly = true)
    public InboxItemDto getForConversion(UUID ownerId, UUID itemId) {
        InboxItemEntity entity = inboxItemRepository.findByIdAndOwnerUserId(itemId, ownerId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Inbox item not found."));
        if (entity.getConvertedEntityId() != null) {
            throw new ApiException(HttpStatus.CONFLICT, "Inbox item was already converted.");
        }
        List<TagDto> tags = tagService.loadTagsByEntity(ownerId, ENTITY_TYPE_INBOX_ITEM, List.of(itemId))
                .getOrDefault(itemId, List.of());
        return toDto(entity, tags, List.of());
    }

    @Transactional
    public void markConverted(UUID ownerId, UUID itemId, String targetEntityType, UUID targetEntityId) {
        InboxItemEntity entity = inboxItemRepository.findByIdAndOwnerUserId(itemId, ownerId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Inbox item not found."));
        if (entity.getConvertedEntityId() != null) {
            throw new ApiException(HttpStatus.CONFLICT, "Inbox item was already converted.");
        }
        entity.setStatus(InboxStatus.PROCESSED);
        entity.setConvertedEntityType(targetEntityType);
        entity.setConvertedEntityId(targetEntityId);
        entity.setUpdatedAt(Instant.now());
        inboxItemRepository.save(entity);
    }

    @Transactional
    public void delete(UUID ownerId, UUID itemId) {
        InboxItemEntity entity = inboxItemRepository.findByIdAndOwnerUserId(itemId, ownerId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Inbox item not found."));

        tagService.deleteAssociations(ownerId, ENTITY_TYPE_INBOX_ITEM, itemId);
        inboxItemRepository.delete(entity);

        auditService.record(
                ownerId,
                "USER",
                "INBOX_ITEM_DELETED",
                ENTITY_TYPE_INBOX_ITEM,
                itemId.toString(),
                Map.of("captureType", entity.getCaptureType().name())
        );
    }

    private List<DuplicateMatchDto> findDuplicates(UUID ownerId, String normalizedUrl, UUID selfId) {
        if (normalizedUrl == null) {
            return List.of();
        }
        return inboxItemRepository
                .findByOwnerUserIdAndNormalizedUrlAndIdNotOrderByCapturedAtDesc(ownerId, normalizedUrl, selfId)
                .stream()
                .map(m -> new DuplicateMatchDto(m.getId(), m.getTitle(), m.getRawContent(), m.getStatus(), m.getCapturedAt()))
                .toList();
    }

    private static boolean looksLikeSingleHttpUrl(String value) {
        if (value.isEmpty() || value.chars().anyMatch(Character::isWhitespace)) {
            return false;
        }
        String lower = value.toLowerCase();
        return lower.startsWith("http://") || lower.startsWith("https://");
    }

    private static String normalizeOptionalTitle(String title) {
        if (title == null) {
            return null;
        }
        String trimmed = title.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static InboxItemDto toDto(
            InboxItemEntity entity,
            List<TagDto> tags,
            List<DuplicateMatchDto> duplicates) {
        return new InboxItemDto(
                entity.getId(),
                entity.getTitle(),
                entity.getRawContent(),
                entity.getCaptureType(),
                entity.getStatus(),
                entity.getSourceType(),
                entity.getSourceUrl(),
                entity.getNormalizedUrl(),
                entity.getConvertedEntityType(),
                entity.getConvertedEntityId(),
                tags,
                duplicates,
                entity.getCapturedAt(),
                entity.getUpdatedAt()
        );
    }
}
