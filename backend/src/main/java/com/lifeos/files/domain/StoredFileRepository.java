package com.lifeos.files.domain;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StoredFileRepository extends JpaRepository<StoredFileEntity, UUID> {

    Optional<StoredFileEntity> findByIdAndOwnerUserId(UUID id, UUID ownerUserId);
}
