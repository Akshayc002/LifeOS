package com.lifeos.files;

import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;

/**
 * Reports S3/MinIO object storage reachability via Spring Boot Actuator.
 */
@Component("objectStorage")
public class StorageHealthIndicator implements HealthIndicator {

    private final StorageService storageService;
    private final StorageProperties properties;

    public StorageHealthIndicator(StorageService storageService, StorageProperties properties) {
        this.storageService = storageService;
        this.properties = properties;
    }

    @Override
    public Health health() {
        if (!properties.healthCheckEnabled()) {
            return Health.up().withDetail("mode", "check-disabled").build();
        }
        if (storageService.isHealthy()) {
            return Health.up().withDetail("bucket", properties.bucket()).build();
        }
        return Health.down().withDetail("bucket", properties.bucket()).build();
    }
}
