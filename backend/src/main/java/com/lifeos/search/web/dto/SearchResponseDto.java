package com.lifeos.search.web.dto;

import java.util.List;

public record SearchResponseDto(
        String query,
        int totalCount,
        List<SearchResultItemDto> results
) {
}
