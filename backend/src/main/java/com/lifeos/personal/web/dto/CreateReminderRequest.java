package com.lifeos.personal.web.dto;

import com.lifeos.personal.domain.ReminderRecurrence;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

public record CreateReminderRequest(
        @NotBlank(message = "Reminder title is required")
        @Size(max = 200)
        String title,

        @Size(max = 5000)
        String notes,

        @NotNull(message = "Reminder time is required")
        Instant remindAt,

        ReminderRecurrence recurrence,

        @Size(max = 40)
        String linkedEntityType,

        UUID linkedEntityId
) {
}
