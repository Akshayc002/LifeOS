-- Phase 2: Knowledge Hub / Research Vault (Collections, Knowledge Items, Links/Backlinks, FTS)

CREATE TABLE knowledge_collections (
    id UUID PRIMARY KEY,
    owner_user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    name VARCHAR(120) NOT NULL,
    description TEXT,
    color VARCHAR(24),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_knowledge_collections_owner
    ON knowledge_collections(owner_user_id, name);

CREATE TABLE knowledge_items (
    id UUID PRIMARY KEY,
    owner_user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    collection_id UUID REFERENCES knowledge_collections(id) ON DELETE SET NULL,
    item_type VARCHAR(32) NOT NULL DEFAULT 'NOTE',
    title VARCHAR(250) NOT NULL,
    description TEXT,
    source_url VARCHAR(2048),
    normalized_url VARCHAR(2048),
    source_domain VARCHAR(255),
    content_md TEXT,
    code_language VARCHAR(40),
    stored_file_id UUID REFERENCES stored_files(id) ON DELETE SET NULL,
    extraction_status VARCHAR(24) NOT NULL DEFAULT 'NOT_APPLICABLE',
    extracted_text TEXT,
    extraction_error TEXT,
    page_count INT,
    source_inbox_item_id UUID REFERENCES inbox_items(id) ON DELETE SET NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_knowledge_items_owner_updated
    ON knowledge_items(owner_user_id, updated_at DESC);

CREATE INDEX idx_knowledge_items_collection
    ON knowledge_items(owner_user_id, collection_id, updated_at DESC);

CREATE INDEX idx_knowledge_items_fts
    ON knowledge_items
    USING GIN (
        to_tsvector(
            'english',
            coalesce(title, '') || ' ' ||
            coalesce(description, '') || ' ' ||
            coalesce(source_domain, '') || ' ' ||
            coalesce(source_url, '') || ' ' ||
            coalesce(content_md, '') || ' ' ||
            coalesce(extracted_text, '')
        )
    );

CREATE TABLE knowledge_links (
    id UUID PRIMARY KEY,
    owner_user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    source_item_id UUID NOT NULL REFERENCES knowledge_items(id) ON DELETE CASCADE,
    target_type VARCHAR(32) NOT NULL,
    target_id UUID NOT NULL,
    relation_label VARCHAR(80),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_knowledge_links_unique UNIQUE (owner_user_id, source_item_id, target_type, target_id)
);

CREATE INDEX idx_knowledge_links_source
    ON knowledge_links(owner_user_id, source_item_id);

CREATE INDEX idx_knowledge_links_target
    ON knowledge_links(owner_user_id, target_type, target_id);
