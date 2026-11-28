package com.lifeos.knowledge.web.dto;

import com.lifeos.knowledge.domain.KnowledgeItemType;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record ConvertInboxToKnowledgeRequest(
        UUID collectionId,
        KnowledgeItemType itemType,
        @Size(max = 250)
        String title
) {
}
