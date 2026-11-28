package com.lifeos.knowledge.web.dto;

import java.util.List;

public record KnowledgeDetailDto(
        KnowledgeItemDto item,
        List<KnowledgeLinkDto> outgoingLinks,
        List<KnowledgeLinkDto> backlinks
) {
}
