-- Phase 4: Integrations (Encrypted OAuth/PAT connections, Synced snapshots, Approval-gated external actions)

CREATE TABLE integration_connections (
    id UUID PRIMARY KEY,
    owner_user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    provider VARCHAR(32) NOT NULL,
    status VARCHAR(24) NOT NULL DEFAULT 'DISCONNECTED',
    account_label VARCHAR(200),
    granted_scopes TEXT,
    encrypted_access_token TEXT,
    encrypted_refresh_token TEXT,
    token_expires_at TIMESTAMPTZ,
    oauth_state VARCHAR(120),
    last_synced_at TIMESTAMPTZ,
    last_error TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_integration_conn_owner_provider UNIQUE (owner_user_id, provider)
);

CREATE TABLE integration_action_proposals (
    id UUID PRIMARY KEY,
    owner_user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    provider VARCHAR(32) NOT NULL,
    action_type VARCHAR(40) NOT NULL,
    status VARCHAR(24) NOT NULL DEFAULT 'PENDING',
    summary VARCHAR(300) NOT NULL,
    payload_json JSONB NOT NULL DEFAULT '{}'::jsonb,
    external_id VARCHAR(200),
    external_url VARCHAR(2048),
    error_message TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    resolved_at TIMESTAMPTZ
);

CREATE INDEX idx_integration_proposals_owner_status
    ON integration_action_proposals(owner_user_id, status, created_at DESC);

CREATE TABLE integration_sync_items (
    id UUID PRIMARY KEY,
    owner_user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    provider VARCHAR(32) NOT NULL,
    item_kind VARCHAR(32) NOT NULL,
    external_id VARCHAR(200) NOT NULL,
    title VARCHAR(300) NOT NULL,
    subtitle VARCHAR(400),
    external_url VARCHAR(2048),
    occurred_at TIMESTAMPTZ,
    metadata_json JSONB NOT NULL DEFAULT '{}'::jsonb,
    synced_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_integration_sync_item UNIQUE (owner_user_id, provider, item_kind, external_id)
);

CREATE INDEX idx_integration_sync_owner_kind
    ON integration_sync_items(owner_user_id, provider, item_kind, synced_at DESC);
