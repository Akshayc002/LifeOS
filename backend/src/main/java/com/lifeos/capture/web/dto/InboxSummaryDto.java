package com.lifeos.capture.web.dto;

import java.util.List;

public record InboxSummaryDto(
        long inboxCount,
        long archivedCount,
        List<InboxItemDto> recentItems
) {
}
