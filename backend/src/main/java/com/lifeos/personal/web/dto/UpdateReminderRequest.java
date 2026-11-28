package com.lifeos.personal.web.dto;

import com.lifeos.personal.domain.ReminderRecurrence;
import com.lifeos.personal.domain.ReminderStatus;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public record UpdateReminderRequest(
        @Size(max = 200)
        String title,

        @Size(max = 5000)
        String notes,

        Instant remindAt,

        ReminderRecurrence recurrence,

        ReminderStatus status
) {
}
