package com.lifeos.search;

import com.lifeos.search.web.dto.SearchResponseDto;
import com.lifeos.search.web.dto.SearchResultItemDto;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Performs cross-module PostgreSQL full-text search (with safe substring fallback)
 * scoped strictly to the authenticated owner across Phase 1 entities.
 */
@Service
public class GlobalSearchService {

    private static final int MAX_LIMIT = 50;
    private static final int DEFAULT_LIMIT = 20;

    private record SearchSource(
            SearchEntityType entityType,
            String table,
            String titleExpr,
            String snippetExpr,
            String statusExpr,
            String routeExpr,
            String documentExpr
    ) {}

    private static final List<SearchSource> SOURCES = List.of(
            new SearchSource(
                    SearchEntityType.PROJECT,
                    "projects",
                    "title",
                    "coalesce(nullif(objective, ''), scope, '')",
                    "status",
                    "'/projects/' || id::text",
                    "coalesce(title, '') || ' ' || coalesce(objective, '') || ' ' || coalesce(scope, '')"
            ),
            new SearchSource(
                    SearchEntityType.TASK,
                    "tasks",
                    "title",
                    "coalesce(description, '')",
                    "status",
                    "CASE WHEN project_id IS NOT NULL THEN '/projects/' || project_id::text ELSE '/projects?tab=tasks' END",
                    "coalesce(title, '') || ' ' || coalesce(description, '')"
            ),
            new SearchSource(
                    SearchEntityType.IDEA,
                    "ideas",
                    "title",
                    "coalesce(nullif(description, ''), nullif(problem_statement, ''), potential_value, '')",
                    "status",
                    "'/projects?tab=ideas'",
                    "coalesce(title, '') || ' ' || coalesce(description, '') || ' ' || coalesce(problem_statement, '') || ' ' || coalesce(potential_value, '')"
            ),
            new SearchSource(
                    SearchEntityType.PROJECT_NOTE,
                    "project_notes",
                    "title",
                    "content_md",
                    "'NOTE'",
                    "'/projects/' || project_id::text",
                    "coalesce(title, '') || ' ' || coalesce(content_md, '')"
            ),
            new SearchSource(
                    SearchEntityType.REMINDER,
                    "reminders",
                    "title",
                    "coalesce(notes, '')",
                    "status",
                    "'/personal'",
                    "coalesce(title, '') || ' ' || coalesce(notes, '')"
            ),
            new SearchSource(
                    SearchEntityType.KNOWLEDGE_ITEM,
                    "knowledge_items",
                    "title",
                    "coalesce(nullif(description, ''), nullif(content_md, ''), nullif(extracted_text, ''), source_url, '')",
                    "item_type",
                    "'/knowledge/' || id::text",
                    "coalesce(title, '') || ' ' || coalesce(description, '') || ' ' || coalesce(source_domain, '') || ' ' || coalesce(source_url, '') || ' ' || coalesce(content_md, '') || ' ' || coalesce(extracted_text, '')"
            ),
            new SearchSource(
                    SearchEntityType.FINANCE_TRANSACTION,
                    "fin_transactions",
                    "coalesce(nullif(merchant, ''), direction || ' ' || amount::text)",
                    "direction || ' · ' || amount::text || ' ' || currency || CASE WHEN notes IS NOT NULL THEN ' · ' || notes ELSE '' END",
                    "direction",
                    "'/finance'",
                    "coalesce(merchant, '') || ' ' || coalesce(notes, '')"
            ),
            new SearchSource(
                    SearchEntityType.INBOX_ITEM,
                    "inbox_items",
                    "coalesce(nullif(title, ''), left(raw_content, 80))",
                    "coalesce(raw_content, '') || CASE WHEN source_url IS NOT NULL THEN ' · ' || source_url ELSE '' END",
                    "status",
                    "'/capture'",
                    "coalesce(title, '') || ' ' || coalesce(raw_content, '') || ' ' || coalesce(source_url, '')"
            )
    );

    private final NamedParameterJdbcTemplate jdbcTemplate;

    public GlobalSearchService(NamedParameterJdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional(readOnly = true)
    public SearchResponseDto search(UUID ownerId, String rawQuery, Set<SearchEntityType> filterTypes, int requestedLimit) {
        String query = rawQuery == null ? "" : rawQuery.trim();
        if (query.isEmpty()) {
            return new SearchResponseDto("", 0, List.of());
        }

        int limit = Math.min(Math.max(requestedLimit <= 0 ? DEFAULT_LIMIT : requestedLimit, 1), MAX_LIMIT);
        Set<SearchEntityType> activeTypes = (filterTypes == null || filterTypes.isEmpty())
                ? EnumSet.allOf(SearchEntityType.class)
                : filterTypes;

        String likePattern = "%" + escapeLike(query.toLowerCase(Locale.ROOT)) + "%";
        List<SearchResultItemDto> combined = new ArrayList<>();

        for (SearchSource source : SOURCES) {
            if (!activeTypes.contains(source.entityType())) {
                continue;
            }
            combined.addAll(querySource(source, ownerId, query, likePattern, limit));
        }

        combined.sort(Comparator
                .comparingDouble(SearchResultItemDto::score).reversed()
                .thenComparing(SearchResultItemDto::updatedAt, Comparator.reverseOrder()));

        List<SearchResultItemDto> trimmed = combined.size() > limit
                ? combined.subList(0, limit)
                : combined;

        return new SearchResponseDto(query, combined.size(), trimmed);
    }

    private List<SearchResultItemDto> querySource(
            SearchSource source,
            UUID ownerId,
            String query,
            String likePattern,
            int limit) {
        String tsvector = "to_tsvector('english', " + source.documentExpr() + ")";
        String tsquery = "websearch_to_tsquery('english', :q)";
        String sql = """
                SELECT id,
                       %s AS title,
                       %s AS raw_snippet,
                       %s AS status,
                       %s AS route,
                       CASE
                           WHEN %s @@ %s THEN ts_rank(%s, %s) + 0.5
                           ELSE 0.1
                       END AS score,
                       updated_at
                FROM %s
                WHERE owner_user_id = :ownerId
                  AND (
                      %s @@ %s
                      OR lower(%s) LIKE :likePattern ESCAPE '\\'
                  )
                ORDER BY score DESC, updated_at DESC
                LIMIT :limit
                """.formatted(
                source.titleExpr(),
                source.snippetExpr(),
                source.statusExpr(),
                source.routeExpr(),
                tsvector,
                tsquery,
                tsvector,
                tsquery,
                source.table(),
                tsvector,
                tsquery,
                source.documentExpr()
        );

        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("ownerId", ownerId)
                .addValue("q", query)
                .addValue("likePattern", likePattern)
                .addValue("limit", limit);

        return jdbcTemplate.query(sql, params, (rs, rowNum) -> {
            Timestamp ts = rs.getTimestamp("updated_at");
            return new SearchResultItemDto(
                    rs.getObject("id", UUID.class),
                    source.entityType(),
                    rs.getString("title"),
                    buildSnippet(rs.getString("raw_snippet"), query),
                    rs.getString("status"),
                    rs.getString("route"),
                    rs.getDouble("score"),
                    ts != null ? ts.toInstant() : Instant.EPOCH
            );
        });
    }

    private static String escapeLike(String input) {
        return input
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
    }

    private static String buildSnippet(String rawText, String query) {
        if (rawText == null || rawText.isBlank()) {
            return "";
        }
        String collapsed = rawText.replaceAll("\\s+", " ").trim();
        if (collapsed.length() <= 140) {
            return collapsed;
        }
        String lowerText = collapsed.toLowerCase(Locale.ROOT);
        String lowerQuery = query.toLowerCase(Locale.ROOT);
        int idx = lowerText.indexOf(lowerQuery);
        if (idx < 0) {
            String[] terms = lowerQuery.split("\\s+");
            for (String term : terms) {
                if (!term.isBlank()) {
                    idx = lowerText.indexOf(term);
                    if (idx >= 0) {
                        break;
                    }
                }
            }
        }
        if (idx < 0 || idx < 45) {
            return collapsed.substring(0, 137) + "…";
        }
        int start = Math.max(0, idx - 40);
        int end = Math.min(collapsed.length(), start + 135);
        String prefix = start > 0 ? "…" : "";
        String suffix = end < collapsed.length() ? "…" : "";
        return prefix + collapsed.substring(start, end).trim() + suffix;
    }
}
