package com.lifeos.knowledge.web.dto;

import com.lifeos.capture.web.dto.TagDto;
import com.lifeos.knowledge.domain.ExtractionStatus;
import com.lifeos.knowledge.domain.KnowledgeItemType;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record KnowledgeItemDto(
        UUID id,
        UUID collectionId,
        String collectionName,
        KnowledgeItemType itemType,
        String title,
        String description,
        String sourceUrl,
        String normalizedUrl,
        String sourceDomain,
        String contentMd,
        String codeLanguage,
        UUID storedFileId,
        String originalFilename,
        String detectedContentType,
        Long fileSizeBytes,
        ExtractionStatus extractionStatus,
        String extractedText,
        String extractionError,
        Integer pageCount,
        UUID sourceInboxItemId,
        List<TagDto> tags,
        Instant createdAt,
        Instant updatedAt
) {
}
