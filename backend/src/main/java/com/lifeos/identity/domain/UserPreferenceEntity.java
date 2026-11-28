package com.lifeos.identity.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "user_preferences")
public class UserPreferenceEntity {

    @Id
    @Column(name = "user_id")
    private UUID userId;

    @Column(name = "default_currency", nullable = false, length = 3)
    private String defaultCurrency;

    @Column(name = "timezone", nullable = false, length = 64)
    private String timezone;

    @Column(name = "theme", nullable = false, length = 16)
    private String theme;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "dashboard_layout", nullable = false, columnDefinition = "jsonb")
    private Map<String, Object> dashboardLayout;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected UserPreferenceEntity() {
    }

    public UserPreferenceEntity(
            UUID userId,
            String defaultCurrency,
            String timezone,
            String theme,
            Map<String, Object> dashboardLayout,
            Instant createdAt,
            Instant updatedAt) {
        this.userId = userId;
        this.defaultCurrency = defaultCurrency;
        this.timezone = timezone;
        this.theme = theme;
        this.dashboardLayout = dashboardLayout == null ? Map.of() : Map.copyOf(dashboardLayout);
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public UUID getUserId() {
        return userId;
    }

    public String getDefaultCurrency() {
        return defaultCurrency;
    }

    public void setDefaultCurrency(String defaultCurrency) {
        this.defaultCurrency = defaultCurrency;
    }

    public String getTimezone() {
        return timezone;
    }

    public void setTimezone(String timezone) {
        this.timezone = timezone;
    }

    public String getTheme() {
        return theme;
    }

    public void setTheme(String theme) {
        this.theme = theme;
    }

    public Map<String, Object> getDashboardLayout() {
        return dashboardLayout;
    }

    public void setDashboardLayout(Map<String, Object> dashboardLayout) {
        this.dashboardLayout = dashboardLayout == null ? Map.of() : Map.copyOf(dashboardLayout);
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
