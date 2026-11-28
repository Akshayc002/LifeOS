package com.lifeos.assistant.domain;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AssistantSettingsRepository extends JpaRepository<AssistantSettingsEntity, UUID> {
}
