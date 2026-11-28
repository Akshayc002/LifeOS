package com.lifeos.capture;

import com.lifeos.capture.domain.EntityTagEntity;
import com.lifeos.capture.domain.EntityTagRepository;
import com.lifeos.capture.domain.TagEntity;
import com.lifeos.capture.domain.TagRepository;
import com.lifeos.capture.web.dto.TagDto;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Manages user-scoped tags and entity-tag associations across modules.
 */
@Service
public class TagService {

    private final TagRepository tagRepository;
    private final EntityTagRepository entityTagRepository;

    public TagService(TagRepository tagRepository, EntityTagRepository entityTagRepository) {
        this.tagRepository = tagRepository;
        this.entityTagRepository = entityTagRepository;
    }

    @Transactional(readOnly = true)
    public List<TagDto> listTags(UUID ownerId) {
        return tagRepository.findByOwnerUserIdOrderByNameAsc(ownerId).stream()
                .map(TagService::toDto)
                .toList();
    }

    @Transactional
    public List<TagDto> replaceTags(UUID ownerId, String entityType, UUID entityId, List<String> rawTagNames) {
        entityTagRepository.deleteByOwnerUserIdAndEntityTypeAndEntityId(ownerId, entityType, entityId);
        if (rawTagNames == null || rawTagNames.isEmpty()) {
            return List.of();
        }

        Map<String, String> uniqueNames = new LinkedHashMap<>();
        for (String raw : rawTagNames) {
            if (raw == null) {
                continue;
            }
            String trimmed = raw.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            String normalized = trimmed.toLowerCase(Locale.ROOT);
            uniqueNames.putIfAbsent(normalized, trimmed);
        }

        Instant now = Instant.now();
        List<TagDto> result = new ArrayList<>();
        for (Map.Entry<String, String> entry : uniqueNames.entrySet()) {
            String normalized = entry.getKey();
            String displayName = entry.getValue();

            TagEntity tag = tagRepository.findByOwnerUserIdAndNormalizedName(ownerId, normalized)
                    .orElseGet(() -> tagRepository.save(new TagEntity(
                            UUID.randomUUID(),
                            ownerId,
                            displayName,
                            normalized,
                            null,
                            now
                    )));

            entityTagRepository.save(new EntityTagEntity(
                    UUID.randomUUID(),
                    ownerId,
                    tag.getId(),
                    entityType,
                    entityId,
                    now
            ));
            result.add(toDto(tag));
        }
        return result;
    }

    @Transactional
    public void deleteAssociations(UUID ownerId, String entityType, UUID entityId) {
        entityTagRepository.deleteByOwnerUserIdAndEntityTypeAndEntityId(ownerId, entityType, entityId);
    }

    @Transactional(readOnly = true)
    public Map<UUID, List<TagDto>> loadTagsByEntity(UUID ownerId, String entityType, Collection<UUID> entityIds) {
        if (entityIds == null || entityIds.isEmpty()) {
            return Map.of();
        }
        List<Object[]> rows = entityTagRepository.findTagsForEntities(ownerId, entityType, entityIds);
        Map<UUID, List<TagDto>> grouped = new HashMap<>();
        for (Object[] row : rows) {
            UUID entityId = (UUID) row[0];
            TagEntity tag = (TagEntity) row[1];
            grouped.computeIfAbsent(entityId, ignored -> new ArrayList<>()).add(toDto(tag));
        }
        return grouped;
    }

    public static String normalizeTag(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return raw.trim().toLowerCase(Locale.ROOT);
    }

    private static TagDto toDto(TagEntity tag) {
        return new TagDto(tag.getId(), tag.getName(), tag.getNormalizedName(), tag.getColor());
    }
}
