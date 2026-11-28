package com.lifeos.knowledge.web.dto;

import com.lifeos.knowledge.domain.KnowledgeItemType;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

public record UpdateKnowledgeItemRequest(
        UUID collectionId,
        Boolean clearCollection,
        KnowledgeItemType itemType,
        @Size(max = 250)
        String title,
        @Size(max = 5000)
        String description,
        @Size(max = 2048)
        String sourceUrl,
        String contentMd,
        @Size(max = 40)
        String codeLanguage,
        List<String> tags
) {
}
