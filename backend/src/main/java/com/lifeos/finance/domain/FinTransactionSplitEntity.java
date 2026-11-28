package com.lifeos.finance.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "fin_transaction_splits")
public class FinTransactionSplitEntity {

    @Id
    private UUID id;

    @Column(name = "owner_user_id", nullable = false)
    private UUID ownerUserId;

    @Column(name = "transaction_id", nullable = false)
    private UUID transactionId;

    @Column(name = "category_id")
    private UUID categoryId;

    @Column(name = "amount", nullable = false, precision = 18, scale = 2)
    private BigDecimal amount;

    @Column(name = "notes", length = 250)
    private String notes;

    protected FinTransactionSplitEntity() {}

    public FinTransactionSplitEntity(
            UUID id,
            UUID ownerUserId,
            UUID transactionId,
            UUID categoryId,
            BigDecimal amount,
            String notes) {
        this.id = id;
        this.ownerUserId = ownerUserId;
        this.transactionId = transactionId;
        this.categoryId = categoryId;
        this.amount = amount;
        this.notes = notes;
    }

    public UUID getId() { return id; }
    public UUID getOwnerUserId() { return ownerUserId; }
    public UUID getTransactionId() { return transactionId; }
    public UUID getCategoryId() { return categoryId; }
    public BigDecimal getAmount() { return amount; }
    public String getNotes() { return notes; }
}
