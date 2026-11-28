package com.lifeos.knowledge.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "knowledge_items")
public class KnowledgeItemEntity {

    @Id
    private UUID id;

    @Column(name = "owner_user_id", nullable = false)
    private UUID ownerUserId;

    @Column(name = "collection_id")
    private UUID collectionId;

    @Enumerated(EnumType.STRING)
    @Column(name = "item_type", nullable = false, length = 32)
    private KnowledgeItemType itemType;

    @Column(name = "title", nullable = false, length = 250)
    private String title;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "source_url", length = 2048)
    private String sourceUrl;

    @Column(name = "normalized_url", length = 2048)
    private String normalizedUrl;

    @Column(name = "source_domain", length = 255)
    private String sourceDomain;

    @Column(name = "content_md", columnDefinition = "TEXT")
    private String contentMd;

    @Column(name = "code_language", length = 40)
    private String codeLanguage;

    @Column(name = "stored_file_id")
    private UUID storedFileId;

    @Enumerated(EnumType.STRING)
    @Column(name = "extraction_status", nullable = false, length = 24)
    private ExtractionStatus extractionStatus;

    @Column(name = "extracted_text", columnDefinition = "TEXT")
    private String extractedText;

    @Column(name = "extraction_error", columnDefinition = "TEXT")
    private String extractionError;

    @Column(name = "page_count")
    private Integer pageCount;

    @Column(name = "source_inbox_item_id")
    private UUID sourceInboxItemId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected KnowledgeItemEntity() {
    }

    public KnowledgeItemEntity(
            UUID id,
            UUID ownerUserId,
            UUID collectionId,
            KnowledgeItemType itemType,
            String title,
            String description,
            String sourceUrl,
            String normalizedUrl,
            String sourceDomain,
            String contentMd,
            String codeLanguage,
            UUID storedFileId,
            ExtractionStatus extractionStatus,
            String extractedText,
            String extractionError,
            Integer pageCount,
            UUID sourceInboxItemId,
            Instant createdAt,
            Instant updatedAt) {
        this.id = id;
        this.ownerUserId = ownerUserId;
        this.collectionId = collectionId;
        this.itemType = itemType;
        this.title = title;
        this.description = description;
        this.sourceUrl = sourceUrl;
        this.normalizedUrl = normalizedUrl;
        this.sourceDomain = sourceDomain;
        this.contentMd = contentMd;
        this.codeLanguage = codeLanguage;
        this.storedFileId = storedFileId;
        this.extractionStatus = extractionStatus;
        this.extractedText = extractedText;
        this.extractionError = extractionError;
        this.pageCount = pageCount;
        this.sourceInboxItemId = sourceInboxItemId;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public UUID getId() {
        return id;
    }

    public UUID getOwnerUserId() {
        return ownerUserId;
    }

    public UUID getCollectionId() {
        return collectionId;
    }

    public void setCollectionId(UUID collectionId) {
        this.collectionId = collectionId;
    }

    public KnowledgeItemType getItemType() {
        return itemType;
    }

    public void setItemType(KnowledgeItemType itemType) {
        this.itemType = itemType;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getSourceUrl() {
        return sourceUrl;
    }

    public void setSourceUrl(String sourceUrl) {
        this.sourceUrl = sourceUrl;
    }

    public String getNormalizedUrl() {
        return normalizedUrl;
    }

    public void setNormalizedUrl(String normalizedUrl) {
        this.normalizedUrl = normalizedUrl;
    }

    public String getSourceDomain() {
        return sourceDomain;
    }

    public void setSourceDomain(String sourceDomain) {
        this.sourceDomain = sourceDomain;
    }

    public String getContentMd() {
        return contentMd;
    }

    public void setContentMd(String contentMd) {
        this.contentMd = contentMd;
    }

    public String getCodeLanguage() {
        return codeLanguage;
    }

    public void setCodeLanguage(String codeLanguage) {
        this.codeLanguage = codeLanguage;
    }

    public UUID getStoredFileId() {
        return storedFileId;
    }

    public void setStoredFileId(UUID storedFileId) {
        this.storedFileId = storedFileId;
    }

    public ExtractionStatus getExtractionStatus() {
        return extractionStatus;
    }

    public void setExtractionStatus(ExtractionStatus extractionStatus) {
        this.extractionStatus = extractionStatus;
    }

    public String getExtractedText() {
        return extractedText;
    }

    public void setExtractedText(String extractedText) {
        this.extractedText = extractedText;
    }

    public String getExtractionError() {
        return extractionError;
    }

    public void setExtractionError(String extractionError) {
        this.extractionError = extractionError;
    }

    public Integer getPageCount() {
        return pageCount;
    }

    public void setPageCount(Integer pageCount) {
        this.pageCount = pageCount;
    }

    public UUID getSourceInboxItemId() {
        return sourceInboxItemId;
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
