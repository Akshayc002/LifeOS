package com.lifeos.finance.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "fin_investments")
public class FinInvestmentEntity {

    @Id
    private UUID id;

    @Column(name = "owner_user_id", nullable = false)
    private UUID ownerUserId;

    @Column(name = "name", nullable = false, length = 160)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "investment_type", nullable = false, length = 24)
    private InvestmentType investmentType;

    @Column(name = "invested_amount", nullable = false, precision = 18, scale = 2)
    private BigDecimal investedAmount;

    @Column(name = "current_value", nullable = false, precision = 18, scale = 2)
    private BigDecimal currentValue;

    @Column(name = "currency", nullable = false, length = 3)
    private String currency;

    @Column(name = "institution", length = 120)
    private String institution;

    @Column(name = "maturity_date")
    private LocalDate maturityDate;

    @Column(name = "value_as_of_date", nullable = false)
    private LocalDate valueAsOfDate;

    @Column(name = "value_source", nullable = false, length = 120)
    private String valueSource;

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected FinInvestmentEntity() {}

    public FinInvestmentEntity(
            UUID id,
            UUID ownerUserId,
            String name,
            InvestmentType investmentType,
            BigDecimal investedAmount,
            BigDecimal currentValue,
            String currency,
            String institution,
            LocalDate maturityDate,
            LocalDate valueAsOfDate,
            String valueSource,
            String notes,
            Instant createdAt,
            Instant updatedAt) {
        this.id = id;
        this.ownerUserId = ownerUserId;
        this.name = name;
        this.investmentType = investmentType;
        this.investedAmount = investedAmount;
        this.currentValue = currentValue;
        this.currency = currency;
        this.institution = institution;
        this.maturityDate = maturityDate;
        this.valueAsOfDate = valueAsOfDate;
        this.valueSource = valueSource;
        this.notes = notes;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public UUID getId() { return id; }
    public UUID getOwnerUserId() { return ownerUserId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public InvestmentType getInvestmentType() { return investmentType; }
    public void setInvestmentType(InvestmentType investmentType) { this.investmentType = investmentType; }
    public BigDecimal getInvestedAmount() { return investedAmount; }
    public void setInvestedAmount(BigDecimal investedAmount) { this.investedAmount = investedAmount; }
    public BigDecimal getCurrentValue() { return currentValue; }
    public void setCurrentValue(BigDecimal currentValue) { this.currentValue = currentValue; }
    public String getCurrency() { return currency; }
    public String getInstitution() { return institution; }
    public void setInstitution(String institution) { this.institution = institution; }
    public LocalDate getMaturityDate() { return maturityDate; }
    public void setMaturityDate(LocalDate maturityDate) { this.maturityDate = maturityDate; }
    public LocalDate getValueAsOfDate() { return valueAsOfDate; }
    public void setValueAsOfDate(LocalDate valueAsOfDate) { this.valueAsOfDate = valueAsOfDate; }
    public String getValueSource() { return valueSource; }
    public void setValueSource(String valueSource) { this.valueSource = valueSource; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
