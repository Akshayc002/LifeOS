package com.lifeos.personal.web.dto;

public record ReminderActionResultDto(
        ReminderDto reminder,
        ReminderDto nextOccurrence
) {
}
