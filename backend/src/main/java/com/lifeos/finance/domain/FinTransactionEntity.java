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
import java.util.Map;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "fin_transactions")
public class FinTransactionEntity {

    @Id
    private UUID id;

    @Column(name = "owner_user_id", nullable = false)
    private UUID ownerUserId;

    @Column(name = "account_id", nullable = false)
    private UUID accountId;

    @Column(name = "transfer_account_id")
    private UUID transferAccountId;

    @Column(name = "category_id")
    private UUID categoryId;

    @Enumerated(EnumType.STRING)
    @Column(name = "direction", nullable = false, length = 16)
    private TransactionDirection direction;

    @Column(name = "amount", nullable = false, precision = 18, scale = 2)
    private BigDecimal amount;

    @Column(name = "currency", nullable = false, length = 3)
    private String currency;

    @Column(name = "txn_date", nullable = false)
    private LocalDate txnDate;

    @Column(name = "merchant", length = 160)
    private String merchant;

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_type", nullable = false, length = 24)
    private TransactionSourceType sourceType;

    @Column(name = "import_batch_id")
    private UUID importBatchId;

    @Column(name = "import_row_hash", length = 64)
    private String importRowHash;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "raw_import_row", nullable = false, columnDefinition = "jsonb")
    private Map<String, Object> rawImportRow;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected FinTransactionEntity() {}

    public FinTransactionEntity(
            UUID id,
            UUID ownerUserId,
            UUID accountId,
            UUID transferAccountId,
            UUID categoryId,
            TransactionDirection direction,
            BigDecimal amount,
            String currency,
            LocalDate txnDate,
            String merchant,
            String notes,
            TransactionSourceType sourceType,
            UUID importBatchId,
            String importRowHash,
            Map<String, Object> rawImportRow,
            Instant createdAt,
            Instant updatedAt) {
        this.id = id;
        this.ownerUserId = ownerUserId;
        this.accountId = accountId;
        this.transferAccountId = transferAccountId;
        this.categoryId = categoryId;
        this.direction = direction;
        this.amount = amount;
        this.currency = currency;
        this.txnDate = txnDate;
        this.merchant = merchant;
        this.notes = notes;
        this.sourceType = sourceType;
        this.importBatchId = importBatchId;
        this.importRowHash = importRowHash;
        this.rawImportRow = rawImportRow != null ? rawImportRow : Map.of();
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public UUID getId() { return id; }
    public UUID getOwnerUserId() { return ownerUserId; }
    public UUID getAccountId() { return accountId; }
    public void setAccountId(UUID accountId) { this.accountId = accountId; }
    public UUID getTransferAccountId() { return transferAccountId; }
    public void setTransferAccountId(UUID transferAccountId) { this.transferAccountId = transferAccountId; }
    public UUID getCategoryId() { return categoryId; }
    public void setCategoryId(UUID categoryId) { this.categoryId = categoryId; }
    public TransactionDirection getDirection() { return direction; }
    public void setDirection(TransactionDirection direction) { this.direction = direction; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
    public LocalDate getTxnDate() { return txnDate; }
    public void setTxnDate(LocalDate txnDate) { this.txnDate = txnDate; }
    public String getMerchant() { return merchant; }
    public void setMerchant(String merchant) { this.merchant = merchant; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public TransactionSourceType getSourceType() { return sourceType; }
    public UUID getImportBatchId() { return importBatchId; }
    public String getImportRowHash() { return importRowHash; }
    public Map<String, Object> getRawImportRow() { return rawImportRow; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
