-- Phase 1 M1.1: Universal Capture Inbox & Shared Tagging

CREATE TABLE inbox_items (
    id UUID PRIMARY KEY,
    owner_user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    title VARCHAR(200),
    raw_content TEXT NOT NULL,
    capture_type VARCHAR(32) NOT NULL DEFAULT 'UNCLASSIFIED',
    status VARCHAR(24) NOT NULL DEFAULT 'INBOX',
    source_type VARCHAR(32) NOT NULL DEFAULT 'MANUAL',
    source_url VARCHAR(2048),
    normalized_url VARCHAR(2048),
    source_metadata JSONB NOT NULL DEFAULT '{}'::jsonb,
    converted_entity_type VARCHAR(40),
    converted_entity_id UUID,
    captured_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_inbox_items_owner_status_captured
    ON inbox_items(owner_user_id, status, captured_at DESC);

CREATE INDEX idx_inbox_items_owner_norm_url
    ON inbox_items(owner_user_id, normalized_url)
    WHERE normalized_url IS NOT NULL;

CREATE TABLE tags (
    id UUID PRIMARY KEY,
    owner_user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    name VARCHAR(64) NOT NULL,
    normalized_name VARCHAR(64) NOT NULL,
    color VARCHAR(24),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_tags_owner_normalized UNIQUE (owner_user_id, normalized_name)
);

CREATE TABLE entity_tags (
    id UUID PRIMARY KEY,
    owner_user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    tag_id UUID NOT NULL REFERENCES tags(id) ON DELETE CASCADE,
    entity_type VARCHAR(40) NOT NULL,
    entity_id UUID NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_entity_tags_unique UNIQUE (tag_id, entity_type, entity_id)
);

CREATE INDEX idx_entity_tags_lookup
    ON entity_tags(owner_user_id, entity_type, entity_id);
