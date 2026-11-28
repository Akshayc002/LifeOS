package com.lifeos.projects.web.dto;

public record ProjectHealthDto(
        String level,
        long overdueCount,
        long blockedCount,
        long openTaskCount,
        long doneTaskCount,
        long daysSinceLastActivity,
        String explanation
) {
}
