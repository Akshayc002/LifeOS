package com.lifeos.personal.domain;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReminderRepository extends JpaRepository<ReminderEntity, UUID> {

    Optional<ReminderEntity> findByIdAndOwnerUserId(UUID id, UUID ownerUserId);

    List<ReminderEntity> findByOwnerUserIdOrderByRemindAtAsc(UUID ownerUserId);

    List<ReminderEntity> findByOwnerUserIdAndStatusOrderByRemindAtAsc(UUID ownerUserId, ReminderStatus status);
}
