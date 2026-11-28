package com.lifeos.search.web;

import com.lifeos.identity.security.CurrentUserResolver;
import com.lifeos.search.GlobalSearchService;
import com.lifeos.search.SearchEntityType;
import com.lifeos.search.web.dto.SearchResponseDto;
import com.lifeos.shared.web.ApiException;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Global cross-module full-text search endpoint.
 */
@RestController
@RequestMapping("/api/v1/search")
public class SearchController {

    private final GlobalSearchService searchService;

    public SearchController(GlobalSearchService searchService) {
        this.searchService = searchService;
    }

    @GetMapping
    public SearchResponseDto search(
            Authentication authentication,
            @RequestParam(name = "q", defaultValue = "") String query,
            @RequestParam(name = "types", required = false) List<String> types,
            @RequestParam(name = "limit", defaultValue = "20") int limit) {
        var user = CurrentUserResolver.require(authentication);
        Set<SearchEntityType> parsedTypes = parseTypes(types);
        return searchService.search(user.getUserId(), query, parsedTypes, limit);
    }

    private static Set<SearchEntityType> parseTypes(List<String> rawTypes) {
        if (rawTypes == null || rawTypes.isEmpty()) {
            return Set.of();
        }
        Set<SearchEntityType> parsed = EnumSet.noneOf(SearchEntityType.class);
        for (String item : rawTypes) {
            if (item == null || item.isBlank()) {
                continue;
            }
            for (String token : item.split(",")) {
                String normalized = token.trim().toUpperCase(Locale.ROOT);
                if (normalized.isEmpty()) {
                    continue;
                }
                try {
                    parsed.add(SearchEntityType.valueOf(normalized));
                } catch (IllegalArgumentException ex) {
                    throw new ApiException(HttpStatus.BAD_REQUEST, "Unsupported search entity type: " + token);
                }
            }
        }
        return parsed;
    }
}
