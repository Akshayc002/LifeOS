package com.lifeos.audit;

import com.lifeos.audit.domain.AuditEventEntity;
import com.lifeos.audit.domain.AuditEventRepository;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Records and queries user-scoped audit trail events.
 */
@Service
public class AuditService {

    private final AuditEventRepository repository;

    public AuditService(AuditEventRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public void record(
            UUID userId,
            String actor,
            String action,
            String targetType,
            String targetId,
            Map<String, Object> metadata) {
        AuditEventEntity event = new AuditEventEntity(
                UUID.randomUUID(),
                userId,
                actor,
                action,
                targetType,
                targetId,
                metadata,
                Instant.now()
        );
        repository.save(event);
    }

    @Transactional(readOnly = true)
    public Page<AuditEventDto> listForUser(UUID userId, Pageable pageable) {
        return repository.findByUserIdOrderByCreatedAtDesc(userId, pageable)
                .map(AuditEventDto::from);
    }
}
