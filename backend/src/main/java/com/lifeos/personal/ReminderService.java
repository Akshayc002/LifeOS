package com.lifeos.personal;

import com.lifeos.audit.AuditService;
import com.lifeos.identity.IdentityService;
import com.lifeos.personal.domain.ReminderEntity;
import com.lifeos.personal.domain.ReminderRecurrence;
import com.lifeos.personal.domain.ReminderRepository;
import com.lifeos.personal.domain.ReminderStatus;
import com.lifeos.personal.web.dto.CreateReminderRequest;
import com.lifeos.personal.web.dto.ReminderActionResultDto;
import com.lifeos.personal.web.dto.ReminderDto;
import com.lifeos.personal.web.dto.UpdateReminderRequest;
import com.lifeos.shared.web.ApiException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Manages personal reminders, recurring occurrence scheduling, and audit logging.
 */
@Service
public class ReminderService {

    private final ReminderRepository reminderRepository;
    private final IdentityService identityService;
    private final AuditService auditService;

    public ReminderService(
            ReminderRepository reminderRepository,
            IdentityService identityService,
            AuditService auditService) {
        this.reminderRepository = reminderRepository;
        this.identityService = identityService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<ReminderDto> list(UUID ownerId, ReminderStatus status) {
        List<ReminderEntity> rows = status == null
                ? reminderRepository.findByOwnerUserIdOrderByRemindAtAsc(ownerId)
                : reminderRepository.findByOwnerUserIdAndStatusOrderByRemindAtAsc(ownerId, status);
        return rows.stream().map(ReminderService::toDto).toList();
    }

    @Transactional
    public ReminderDto create(UUID ownerId, CreateReminderRequest request) {
        Instant now = Instant.now();
        ReminderEntity entity = new ReminderEntity(
                UUID.randomUUID(),
                ownerId,
                request.title().trim(),
                normalizeOptional(request.notes()),
                request.remindAt(),
                request.recurrence() != null ? request.recurrence() : ReminderRecurrence.NONE,
                ReminderStatus.PENDING,
                normalizeOptional(request.linkedEntityType()),
                request.linkedEntityId(),
                null,
                now,
                now
        );
        reminderRepository.save(entity);
        return toDto(entity);
    }

    @Transactional
    public ReminderActionResultDto update(UUID ownerId, UUID reminderId, UpdateReminderRequest request) {
        ReminderEntity entity = reminderRepository.findByIdAndOwnerUserId(reminderId, ownerId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Reminder not found."));

        if (request.title() != null) {
            String trimmed = request.title().trim();
            if (trimmed.isEmpty()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Reminder title cannot be blank.");
            }
            entity.setTitle(trimmed);
        }
        if (request.notes() != null) {
            entity.setNotes(normalizeOptional(request.notes()));
        }
        if (request.remindAt() != null) {
            entity.setRemindAt(request.remindAt());
        }
        if (request.recurrence() != null) {
            entity.setRecurrence(request.recurrence());
        }

        Instant now = Instant.now();
        ReminderDto nextOccurrence = null;
        ReminderStatus previousStatus = entity.getStatus();

        if (request.status() != null && request.status() != previousStatus) {
            entity.setStatus(request.status());
            if (request.status() == ReminderStatus.DONE) {
                entity.setCompletedAt(now);
                if (previousStatus == ReminderStatus.PENDING && entity.getRecurrence() != ReminderRecurrence.NONE) {
                    nextOccurrence = scheduleNextOccurrence(ownerId, entity, now);
                }
            } else {
                entity.setCompletedAt(null);
            }
        }

        entity.setUpdatedAt(now);
        reminderRepository.save(entity);

        return new ReminderActionResultDto(toDto(entity), nextOccurrence);
    }

    @Transactional
    public void delete(UUID ownerId, UUID reminderId) {
        ReminderEntity entity = reminderRepository.findByIdAndOwnerUserId(reminderId, ownerId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Reminder not found."));

        reminderRepository.delete(entity);
        auditService.record(
                ownerId,
                "USER",
                "REMINDER_DELETED",
                "REMINDER",
                reminderId.toString(),
                Map.of("title", entity.getTitle())
        );
    }

    private ReminderDto scheduleNextOccurrence(UUID ownerId, ReminderEntity current, Instant now) {
        String timezone = identityService.getPreferences(ownerId).timezone();
        ZoneId zoneId = ZoneId.of(timezone);
        ZonedDateTime zoned = current.getRemindAt().atZone(zoneId);

        ZonedDateTime nextZoned = switch (current.getRecurrence()) {
            case DAILY -> zoned.plusDays(1);
            case WEEKLY -> zoned.plusWeeks(1);
            case MONTHLY -> zoned.plusMonths(1);
            case NONE -> zoned;
        };

        ReminderEntity next = new ReminderEntity(
                UUID.randomUUID(),
                ownerId,
                current.getTitle(),
                current.getNotes(),
                nextZoned.toInstant(),
                current.getRecurrence(),
                ReminderStatus.PENDING,
                current.getLinkedEntityType(),
                current.getLinkedEntityId(),
                null,
                now,
                now
        );
        reminderRepository.save(next);
        return toDto(next);
    }

    private static ReminderDto toDto(ReminderEntity entity) {
        return new ReminderDto(
                entity.getId(),
                entity.getTitle(),
                entity.getNotes(),
                entity.getRemindAt(),
                entity.getRecurrence(),
                entity.getStatus(),
                entity.getLinkedEntityType(),
                entity.getLinkedEntityId(),
                entity.getCompletedAt(),
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }

    private static String normalizeOptional(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
