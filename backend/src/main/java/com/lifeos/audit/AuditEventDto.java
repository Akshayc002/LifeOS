package com.lifeos.audit;

import com.lifeos.audit.domain.AuditEventEntity;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * Public read DTO for audit events.
 */
public record AuditEventDto(
        UUID id,
        String actor,
        String action,
        String targetType,
        String targetId,
        Map<String, Object> metadata,
        Instant createdAt
) {
    public static AuditEventDto from(AuditEventEntity entity) {
        return new AuditEventDto(
                entity.getId(),
                entity.getActor(),
                entity.getAction(),
                entity.getTargetType(),
                entity.getTargetId(),
                entity.getMetadata(),
                entity.getCreatedAt()
        );
    }
}
