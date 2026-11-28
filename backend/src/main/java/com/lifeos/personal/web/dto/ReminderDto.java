package com.lifeos.personal.web.dto;

import com.lifeos.personal.domain.ReminderRecurrence;
import com.lifeos.personal.domain.ReminderStatus;
import java.time.Instant;
import java.util.UUID;

public record ReminderDto(
        UUID id,
        String title,
        String notes,
        Instant remindAt,
        ReminderRecurrence recurrence,
        ReminderStatus status,
        String linkedEntityType,
        UUID linkedEntityId,
        Instant completedAt,
        Instant createdAt,
        Instant updatedAt
) {
}
