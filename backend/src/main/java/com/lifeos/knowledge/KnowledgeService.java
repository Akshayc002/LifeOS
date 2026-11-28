package com.lifeos.knowledge;

import com.lifeos.audit.AuditService;
import com.lifeos.capture.CaptureService;
import com.lifeos.capture.TagService;
import com.lifeos.capture.UrlNormalizer;
import com.lifeos.capture.web.dto.InboxItemDto;
import com.lifeos.capture.web.dto.TagDto;
import com.lifeos.files.StorageProperties;
import com.lifeos.files.StorageService;
import com.lifeos.files.domain.StoredFileEntity;
import com.lifeos.files.domain.StoredFileRepository;
import com.lifeos.knowledge.domain.ExtractionStatus;
import com.lifeos.knowledge.domain.KnowledgeCollectionEntity;
import com.lifeos.knowledge.domain.KnowledgeCollectionRepository;
import com.lifeos.knowledge.domain.KnowledgeItemEntity;
import com.lifeos.knowledge.domain.KnowledgeItemRepository;
import com.lifeos.knowledge.domain.KnowledgeItemType;
import com.lifeos.knowledge.domain.KnowledgeLinkEntity;
import com.lifeos.knowledge.domain.KnowledgeLinkRepository;
import com.lifeos.knowledge.domain.KnowledgeLinkTargetType;
import com.lifeos.knowledge.web.dto.ConvertInboxToKnowledgeRequest;
import com.lifeos.knowledge.web.dto.CreateCollectionRequest;
import com.lifeos.knowledge.web.dto.CreateKnowledgeItemRequest;
import com.lifeos.knowledge.web.dto.CreateKnowledgeLinkRequest;
import com.lifeos.knowledge.web.dto.KnowledgeCollectionDto;
import com.lifeos.knowledge.web.dto.KnowledgeDetailDto;
import com.lifeos.knowledge.web.dto.KnowledgeItemDto;
import com.lifeos.knowledge.web.dto.KnowledgeLinkDto;
import com.lifeos.knowledge.web.dto.UpdateKnowledgeItemRequest;
import com.lifeos.projects.domain.IdeaEntity;
import com.lifeos.projects.domain.IdeaRepository;
import com.lifeos.projects.domain.ProjectEntity;
import com.lifeos.projects.domain.ProjectRepository;
import com.lifeos.projects.domain.TaskEntity;
import com.lifeos.projects.domain.TaskRepository;
import com.lifeos.shared.web.ApiException;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * Manages Knowledge Hub collections, bookmarks, notes, uploaded documents, text extraction, and backlinks.
 */
@Service
public class KnowledgeService {

    private static final Logger log = LoggerFactory.getLogger(KnowledgeService.class);
    public static final String ENTITY_TYPE_KNOWLEDGE_ITEM = "KNOWLEDGE_ITEM";
    private static final long MAX_UPLOAD_BYTES = 25L * 1024L * 1024L;

    private final KnowledgeCollectionRepository collectionRepository;
    private final KnowledgeItemRepository itemRepository;
    private final KnowledgeLinkRepository linkRepository;
    private final StoredFileRepository storedFileRepository;
    private final StorageService storageService;
    private final StorageProperties storageProperties;
    private final TextExtractionService extractionService;
    private final TagService tagService;
    private final CaptureService captureService;
    private final AuditService auditService;
    private final ProjectRepository projectRepository;
    private final TaskRepository taskRepository;
    private final IdeaRepository ideaRepository;

    public KnowledgeService(
            KnowledgeCollectionRepository collectionRepository,
            KnowledgeItemRepository itemRepository,
            KnowledgeLinkRepository linkRepository,
            StoredFileRepository storedFileRepository,
            StorageService storageService,
            StorageProperties storageProperties,
            TextExtractionService extractionService,
            TagService tagService,
            CaptureService captureService,
            AuditService auditService,
            ProjectRepository projectRepository,
            TaskRepository taskRepository,
            IdeaRepository ideaRepository) {
        this.collectionRepository = collectionRepository;
        this.itemRepository = itemRepository;
        this.linkRepository = linkRepository;
        this.storedFileRepository = storedFileRepository;
        this.storageService = storageService;
        this.storageProperties = storageProperties;
        this.extractionService = extractionService;
        this.tagService = tagService;
        this.captureService = captureService;
        this.auditService = auditService;
        this.projectRepository = projectRepository;
        this.taskRepository = taskRepository;
        this.ideaRepository = ideaRepository;
    }

    // --- Collections ---

    @Transactional(readOnly = true)
    public List<KnowledgeCollectionDto> listCollections(UUID ownerId) {
        return collectionRepository.findByOwnerUserIdOrderByNameAsc(ownerId).stream()
                .map(c -> new KnowledgeCollectionDto(
                        c.getId(),
                        c.getName(),
                        c.getDescription(),
                        c.getColor(),
                        itemRepository.countByOwnerUserIdAndCollectionId(ownerId, c.getId()),
                        c.getCreatedAt(),
                        c.getUpdatedAt()
                ))
                .toList();
    }

    @Transactional
    public KnowledgeCollectionDto createCollection(UUID ownerId, CreateCollectionRequest request) {
        Instant now = Instant.now();
        KnowledgeCollectionEntity entity = new KnowledgeCollectionEntity(
                UUID.randomUUID(),
                ownerId,
                request.name().trim(),
                normalizeOptional(request.description()),
                normalizeOptional(request.color()),
                now,
                now
        );
        collectionRepository.save(entity);
        return new KnowledgeCollectionDto(
                entity.getId(),
                entity.getName(),
                entity.getDescription(),
                entity.getColor(),
                0L,
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }

    @Transactional
    public void deleteCollection(UUID ownerId, UUID collectionId) {
        KnowledgeCollectionEntity entity = collectionRepository.findByIdAndOwnerUserId(collectionId, ownerId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Collection not found."));
        collectionRepository.delete(entity);
    }

    // --- Knowledge Items ---

    @Transactional(readOnly = true)
    public List<KnowledgeItemDto> listItems(
            UUID ownerId,
            UUID collectionId,
            KnowledgeItemType itemType,
            ExtractionStatus extractionStatus,
            String tag) {
        List<KnowledgeItemEntity> items = itemRepository.filterItems(
                ownerId,
                collectionId,
                itemType,
                extractionStatus,
                TagService.normalizeTag(tag)
        );
        return mapItemList(ownerId, items);
    }

    @Transactional(readOnly = true)
    public List<KnowledgeItemDto> listRecent(UUID ownerId) {
        return mapItemList(ownerId, itemRepository.findTop5ByOwnerUserIdOrderByUpdatedAtDesc(ownerId));
    }

    @Transactional(readOnly = true)
    public KnowledgeDetailDto getDetail(UUID ownerId, UUID itemId) {
        KnowledgeItemEntity entity = requireOwnedItem(ownerId, itemId);
        KnowledgeItemDto itemDto = mapSingleItem(ownerId, entity);

        List<KnowledgeLinkDto> outgoing = linkRepository
                .findByOwnerUserIdAndSourceItemIdOrderByCreatedAtDesc(ownerId, itemId).stream()
                .map(l -> resolveLinkDto(ownerId, l, entity.getTitle()))
                .toList();

        List<KnowledgeLinkDto> backlinks = linkRepository
                .findByOwnerUserIdAndTargetTypeAndTargetIdOrderByCreatedAtDesc(
                        ownerId, KnowledgeLinkTargetType.KNOWLEDGE_ITEM, itemId)
                .stream()
                .map(l -> {
                    String sourceTitle = itemRepository.findByIdAndOwnerUserId(l.getSourceItemId(), ownerId)
                            .map(KnowledgeItemEntity::getTitle)
                            .orElse("Unknown item");
                    return resolveLinkDto(ownerId, l, sourceTitle);
                })
                .toList();

        return new KnowledgeDetailDto(itemDto, outgoing, backlinks);
    }

    @Transactional
    public KnowledgeItemDto createItem(UUID ownerId, CreateKnowledgeItemRequest request) {
        validateCollection(ownerId, request.collectionId());
        UrlNormalizer.NormalizedUrl normalizedUrl = UrlNormalizer.validateAndNormalize(request.sourceUrl());

        KnowledgeItemType type = request.itemType();
        if (type == null) {
            type = normalizedUrl != null ? KnowledgeItemType.LINK : KnowledgeItemType.NOTE;
        }

        Instant now = Instant.now();
        UUID id = UUID.randomUUID();

        KnowledgeItemEntity entity = new KnowledgeItemEntity(
                id,
                ownerId,
                request.collectionId(),
                type,
                request.title().trim(),
                normalizeOptional(request.description()),
                normalizedUrl != null ? normalizedUrl.original() : null,
                normalizedUrl != null ? normalizedUrl.normalized() : null,
                extractDomain(normalizedUrl != null ? normalizedUrl.normalized() : null),
                normalizeOptional(request.contentMd()),
                normalizeOptional(request.codeLanguage()),
                null,
                ExtractionStatus.NOT_APPLICABLE,
                null,
                null,
                null,
                null,
                now,
                now
        );
        itemRepository.save(entity);

        List<TagDto> tags = tagService.replaceTags(ownerId, ENTITY_TYPE_KNOWLEDGE_ITEM, id, request.tags());
        return toDto(entity, resolveCollectionName(ownerId, entity.getCollectionId()), null, tags);
    }

    @Transactional
    public KnowledgeItemDto uploadDocument(
            UUID ownerId,
            MultipartFile file,
            UUID collectionId,
            String titleOverride,
            String description,
            String contentMd,
            List<String> tags) {
        if (file == null || file.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Uploaded file cannot be empty.");
        }
        if (file.getSize() > MAX_UPLOAD_BYTES) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "File exceeds the 25 MB upload limit.");
        }
        validateCollection(ownerId, collectionId);

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Unable to read uploaded file bytes.");
        }

        String originalFilename = sanitizeFilename(file.getOriginalFilename());
        String contentType = (file.getContentType() != null && !file.getContentType().isBlank())
                ? file.getContentType()
                : "application/octet-stream";

        TextExtractionService.ExtractionResult extraction =
                extractionService.extract(originalFilename, contentType, bytes);

        Instant now = Instant.now();
        UUID fileId = UUID.randomUUID();
        String storageKey = ownerId + "/knowledge/" + fileId + "-" + originalFilename;

        storageService.putObject(storageKey, new ByteArrayInputStream(bytes), bytes.length, contentType);

        StoredFileEntity storedFile = new StoredFileEntity(
                fileId,
                ownerId,
                "S3",
                storageProperties.bucket(),
                storageKey,
                originalFilename,
                contentType,
                bytes.length,
                sha256Hex(bytes),
                "AVAILABLE",
                now,
                now
        );
        storedFileRepository.save(storedFile);

        UUID itemId = UUID.randomUUID();
        String title = (titleOverride != null && !titleOverride.isBlank())
                ? titleOverride.trim()
                : originalFilename;
        if (title.length() > 250) {
            title = title.substring(0, 250);
        }

        KnowledgeItemEntity entity = new KnowledgeItemEntity(
                itemId,
                ownerId,
                collectionId,
                extraction.isPdf() ? KnowledgeItemType.PDF : KnowledgeItemType.DOCUMENT,
                title,
                normalizeOptional(description),
                null,
                null,
                null,
                normalizeOptional(contentMd),
                null,
                fileId,
                extraction.status(),
                extraction.extractedText(),
                extraction.errorMessage(),
                extraction.pageCount(),
                null,
                now,
                now
        );
        itemRepository.save(entity);

        List<TagDto> savedTags = tagService.replaceTags(ownerId, ENTITY_TYPE_KNOWLEDGE_ITEM, itemId, tags);
        auditService.record(
                ownerId,
                "USER",
                "KNOWLEDGE_DOCUMENT_UPLOADED",
                ENTITY_TYPE_KNOWLEDGE_ITEM,
                itemId.toString(),
                Map.of(
                        "filename", originalFilename,
                        "extractionStatus", extraction.status().name(),
                        "sizeBytes", bytes.length
                )
        );
        return toDto(entity, resolveCollectionName(ownerId, entity.getCollectionId()), storedFile, savedTags);
    }

    public record StoredFileDownload(StoredFileEntity metadata, InputStream stream) {}

    @Transactional(readOnly = true)
    public StoredFileDownload downloadItemFile(UUID ownerId, UUID itemId) {
        KnowledgeItemEntity item = requireOwnedItem(ownerId, itemId);
        if (item.getStoredFileId() == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "No file is attached to this knowledge item.");
        }
        StoredFileEntity file = storedFileRepository.findByIdAndOwnerUserId(item.getStoredFileId(), ownerId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Stored file metadata not found."));
        return new StoredFileDownload(file, storageService.openObject(file.getStorageKey()));
    }

    @Transactional
    public KnowledgeItemDto updateItem(UUID ownerId, UUID itemId, UpdateKnowledgeItemRequest request) {
        KnowledgeItemEntity entity = requireOwnedItem(ownerId, itemId);

        if (Boolean.TRUE.equals(request.clearCollection())) {
            entity.setCollectionId(null);
        } else if (request.collectionId() != null) {
            validateCollection(ownerId, request.collectionId());
            entity.setCollectionId(request.collectionId());
        }

        if (request.itemType() != null) {
            entity.setItemType(request.itemType());
        }
        if (request.title() != null) {
            String trimmed = request.title().trim();
            if (trimmed.isEmpty()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Title cannot be blank.");
            }
            entity.setTitle(trimmed);
        }
        if (request.description() != null) {
            entity.setDescription(normalizeOptional(request.description()));
        }
        if (request.sourceUrl() != null) {
            if (request.sourceUrl().isBlank()) {
                entity.setSourceUrl(null);
                entity.setNormalizedUrl(null);
                entity.setSourceDomain(null);
            } else {
                UrlNormalizer.NormalizedUrl norm = UrlNormalizer.validateAndNormalize(request.sourceUrl());
                entity.setSourceUrl(norm.original());
                entity.setNormalizedUrl(norm.normalized());
                entity.setSourceDomain(extractDomain(norm.normalized()));
            }
        }
        if (request.contentMd() != null) {
            entity.setContentMd(normalizeOptional(request.contentMd()));
        }
        if (request.codeLanguage() != null) {
            entity.setCodeLanguage(normalizeOptional(request.codeLanguage()));
        }

        entity.setUpdatedAt(Instant.now());
        itemRepository.save(entity);

        if (request.tags() != null) {
            tagService.replaceTags(ownerId, ENTITY_TYPE_KNOWLEDGE_ITEM, itemId, request.tags());
        }
        return mapSingleItem(ownerId, entity);
    }

    @Transactional
    public void deleteItem(UUID ownerId, UUID itemId) {
        KnowledgeItemEntity entity = requireOwnedItem(ownerId, itemId);
        tagService.deleteAssociations(ownerId, ENTITY_TYPE_KNOWLEDGE_ITEM, itemId);
        linkRepository.deleteByOwnerUserIdAndSourceItemId(ownerId, itemId);
        linkRepository.deleteByOwnerUserIdAndTargetTypeAndTargetId(
                ownerId, KnowledgeLinkTargetType.KNOWLEDGE_ITEM, itemId);

        UUID fileId = entity.getStoredFileId();
        itemRepository.delete(entity);

        if (fileId != null) {
            storedFileRepository.findByIdAndOwnerUserId(fileId, ownerId).ifPresent(file -> {
                try {
                    storageService.deleteObject(file.getStorageKey());
                } catch (Exception ex) {
                    log.warn("Failed to delete object {} from storage: {}", file.getStorageKey(), ex.getMessage());
                }
                storedFileRepository.delete(file);
            });
        }

        auditService.record(
                ownerId,
                "USER",
                "KNOWLEDGE_ITEM_DELETED",
                ENTITY_TYPE_KNOWLEDGE_ITEM,
                itemId.toString(),
                Map.of("title", entity.getTitle(), "itemType", entity.getItemType().name())
        );
    }

    @Transactional
    public KnowledgeItemDto convertFromInbox(
            UUID ownerId,
            UUID inboxItemId,
            ConvertInboxToKnowledgeRequest request) {
        InboxItemDto inbox = captureService.getForConversion(ownerId, inboxItemId);
        validateCollection(ownerId, request != null ? request.collectionId() : null);

        String title = (request != null && request.title() != null && !request.title().isBlank())
                ? request.title().trim()
                : (inbox.title() != null && !inbox.title().isBlank()
                        ? inbox.title()
                        : truncate(inbox.rawContent(), 120));

        KnowledgeItemType itemType = (request != null && request.itemType() != null)
                ? request.itemType()
                : (inbox.sourceUrl() != null ? KnowledgeItemType.LINK : KnowledgeItemType.NOTE);

        Instant now = Instant.now();
        UUID itemId = UUID.randomUUID();
        KnowledgeItemEntity entity = new KnowledgeItemEntity(
                itemId,
                ownerId,
                request != null ? request.collectionId() : null,
                itemType,
                title,
                null,
                inbox.sourceUrl(),
                inbox.normalizedUrl(),
                extractDomain(inbox.normalizedUrl()),
                inbox.rawContent(),
                null,
                null,
                ExtractionStatus.NOT_APPLICABLE,
                null,
                null,
                null,
                inboxItemId,
                now,
                now
        );
        itemRepository.save(entity);

        List<String> tagNames = inbox.tags().stream().map(TagDto::name).toList();
        List<TagDto> savedTags = tagService.replaceTags(ownerId, ENTITY_TYPE_KNOWLEDGE_ITEM, itemId, tagNames);

        captureService.markConverted(ownerId, inboxItemId, ENTITY_TYPE_KNOWLEDGE_ITEM, itemId);
        auditService.record(
                ownerId,
                "USER",
                "INBOX_CONVERTED_TO_KNOWLEDGE",
                ENTITY_TYPE_KNOWLEDGE_ITEM,
                itemId.toString(),
                Map.of("sourceInboxItemId", inboxItemId.toString())
        );
        return toDto(entity, resolveCollectionName(ownerId, entity.getCollectionId()), null, savedTags);
    }

    // --- Links & Backlinks ---

    @Transactional
    public KnowledgeLinkDto addLink(UUID ownerId, UUID sourceItemId, CreateKnowledgeLinkRequest request) {
        KnowledgeItemEntity source = requireOwnedItem(ownerId, sourceItemId);
        if (request.targetType() == KnowledgeLinkTargetType.KNOWLEDGE_ITEM && sourceItemId.equals(request.targetId())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Cannot link a knowledge item to itself.");
        }
        verifyTargetExists(ownerId, request.targetType(), request.targetId());

        if (linkRepository.findByOwnerUserIdAndSourceItemIdAndTargetTypeAndTargetId(
                ownerId, sourceItemId, request.targetType(), request.targetId()).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "Link already exists.");
        }

        KnowledgeLinkEntity link = new KnowledgeLinkEntity(
                UUID.randomUUID(),
                ownerId,
                sourceItemId,
                request.targetType(),
                request.targetId(),
                normalizeOptional(request.relationLabel()),
                Instant.now()
        );
        linkRepository.save(link);
        return resolveLinkDto(ownerId, link, source.getTitle());
    }

    @Transactional
    public void removeLink(UUID ownerId, UUID sourceItemId, UUID linkId) {
        KnowledgeLinkEntity link = linkRepository.findByIdAndOwnerUserId(linkId, ownerId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Link not found."));
        if (!link.getSourceItemId().equals(sourceItemId)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Link not found for this knowledge item.");
        }
        linkRepository.delete(link);
    }

    @Transactional(readOnly = true)
    public List<KnowledgeLinkDto> listBacklinksForTarget(UUID ownerId, KnowledgeLinkTargetType targetType, UUID targetId) {
        return linkRepository.findByOwnerUserIdAndTargetTypeAndTargetIdOrderByCreatedAtDesc(ownerId, targetType, targetId)
                .stream()
                .map(l -> {
                    String sourceTitle = itemRepository.findByIdAndOwnerUserId(l.getSourceItemId(), ownerId)
                            .map(KnowledgeItemEntity::getTitle)
                            .orElse("Unknown item");
                    return resolveLinkDto(ownerId, l, sourceTitle);
                })
                .toList();
    }

    // --- Helpers ---

    private KnowledgeItemEntity requireOwnedItem(UUID ownerId, UUID itemId) {
        return itemRepository.findByIdAndOwnerUserId(itemId, ownerId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Knowledge item not found."));
    }

    private void validateCollection(UUID ownerId, UUID collectionId) {
        if (collectionId == null) {
            return;
        }
        collectionRepository.findByIdAndOwnerUserId(collectionId, ownerId)
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "Collection not found."));
    }

    private void verifyTargetExists(UUID ownerId, KnowledgeLinkTargetType targetType, UUID targetId) {
        boolean exists = switch (targetType) {
            case KNOWLEDGE_ITEM -> itemRepository.findByIdAndOwnerUserId(targetId, ownerId).isPresent();
            case PROJECT -> projectRepository.findByIdAndOwnerUserId(targetId, ownerId).isPresent();
            case TASK -> taskRepository.findByIdAndOwnerUserId(targetId, ownerId).isPresent();
            case IDEA -> ideaRepository.findByIdAndOwnerUserId(targetId, ownerId).isPresent();
        };
        if (!exists) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Target " + targetType + " not found.");
        }
    }

    private KnowledgeLinkDto resolveLinkDto(UUID ownerId, KnowledgeLinkEntity link, String sourceTitle) {
        String targetTitle;
        String targetRoute;
        switch (link.getTargetType()) {
            case KNOWLEDGE_ITEM -> {
                targetTitle = itemRepository.findByIdAndOwnerUserId(link.getTargetId(), ownerId)
                        .map(KnowledgeItemEntity::getTitle)
                        .orElse("Unknown item");
                targetRoute = "/knowledge/" + link.getTargetId();
            }
            case PROJECT -> {
                targetTitle = projectRepository.findByIdAndOwnerUserId(link.getTargetId(), ownerId)
                        .map(ProjectEntity::getTitle)
                        .orElse("Unknown project");
                targetRoute = "/projects/" + link.getTargetId();
            }
            case TASK -> {
                TaskEntity task = taskRepository.findByIdAndOwnerUserId(link.getTargetId(), ownerId).orElse(null);
                targetTitle = task != null ? task.getTitle() : "Unknown task";
                targetRoute = (task != null && task.getProjectId() != null)
                        ? "/projects/" + task.getProjectId()
                        : "/projects?tab=tasks";
            }
            case IDEA -> {
                targetTitle = ideaRepository.findByIdAndOwnerUserId(link.getTargetId(), ownerId)
                        .map(IdeaEntity::getTitle)
                        .orElse("Unknown idea");
                targetRoute = "/projects?tab=ideas";
            }
            default -> {
                targetTitle = "Unknown";
                targetRoute = "/knowledge";
            }
        }
        return new KnowledgeLinkDto(
                link.getId(),
                link.getSourceItemId(),
                sourceTitle,
                link.getTargetType(),
                link.getTargetId(),
                targetTitle,
                targetRoute,
                link.getRelationLabel(),
                link.getCreatedAt()
        );
    }

    private List<KnowledgeItemDto> mapItemList(UUID ownerId, List<KnowledgeItemEntity> entities) {
        if (entities.isEmpty()) {
            return List.of();
        }
        List<UUID> ids = entities.stream().map(KnowledgeItemEntity::getId).toList();
        Map<UUID, List<TagDto>> tagsByItem = tagService.loadTagsByEntity(ownerId, ENTITY_TYPE_KNOWLEDGE_ITEM, ids);
        Map<UUID, String> collectionNames = collectionRepository.findByOwnerUserIdOrderByNameAsc(ownerId).stream()
                .collect(Collectors.toMap(KnowledgeCollectionEntity::getId, KnowledgeCollectionEntity::getName));

        return entities.stream().map(entity -> {
            StoredFileEntity file = entity.getStoredFileId() == null
                    ? null
                    : storedFileRepository.findByIdAndOwnerUserId(entity.getStoredFileId(), ownerId).orElse(null);
            return toDto(
                    entity,
                    entity.getCollectionId() == null ? null : collectionNames.get(entity.getCollectionId()),
                    file,
                    tagsByItem.getOrDefault(entity.getId(), List.of())
            );
        }).toList();
    }

    private KnowledgeItemDto mapSingleItem(UUID ownerId, KnowledgeItemEntity entity) {
        List<TagDto> tags = tagService.loadTagsByEntity(ownerId, ENTITY_TYPE_KNOWLEDGE_ITEM, List.of(entity.getId()))
                .getOrDefault(entity.getId(), List.of());
        StoredFileEntity file = entity.getStoredFileId() == null
                ? null
                : storedFileRepository.findByIdAndOwnerUserId(entity.getStoredFileId(), ownerId).orElse(null);
        return toDto(entity, resolveCollectionName(ownerId, entity.getCollectionId()), file, tags);
    }

    private String resolveCollectionName(UUID ownerId, UUID collectionId) {
        if (collectionId == null) {
            return null;
        }
        return collectionRepository.findByIdAndOwnerUserId(collectionId, ownerId)
                .map(KnowledgeCollectionEntity::getName)
                .orElse(null);
    }

    private static KnowledgeItemDto toDto(
            KnowledgeItemEntity entity,
            String collectionName,
            StoredFileEntity file,
            List<TagDto> tags) {
        return new KnowledgeItemDto(
                entity.getId(),
                entity.getCollectionId(),
                collectionName,
                entity.getItemType(),
                entity.getTitle(),
                entity.getDescription(),
                entity.getSourceUrl(),
                entity.getNormalizedUrl(),
                entity.getSourceDomain(),
                entity.getContentMd(),
                entity.getCodeLanguage(),
                entity.getStoredFileId(),
                file != null ? file.getOriginalFilename() : null,
                file != null ? file.getDetectedContentType() : null,
                file != null ? file.getSizeBytes() : null,
                entity.getExtractionStatus(),
                entity.getExtractedText(),
                entity.getExtractionError(),
                entity.getPageCount(),
                entity.getSourceInboxItemId(),
                tags,
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }

    private static String extractDomain(String url) {
        if (url == null || url.isBlank()) {
            return null;
        }
        try {
            return URI.create(url).getHost();
        } catch (Exception ex) {
            return null;
        }
    }

    private static String sanitizeFilename(String raw) {
        if (raw == null || raw.isBlank()) {
            return "document.bin";
        }
        String base = raw.replace('\\', '/');
        int slash = base.lastIndexOf('/');
        if (slash >= 0) {
            base = base.substring(slash + 1);
        }
        String sanitized = base.replaceAll("[^A-Za-z0-9._-]", "_");
        return sanitized.isBlank() ? "document.bin" : sanitized;
    }

    private static String sha256Hex(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }

    private static String normalizeOptional(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static String truncate(String value, int max) {
        if (value == null) {
            return "Captured item";
        }
        String trimmed = value.trim();
        return trimmed.length() <= max ? trimmed : trimmed.substring(0, max - 1) + "…";
    }
}
