-- Phase 5.1: Assistant AI Provider Settings (AES-256-GCM encrypted API key) & Voice preferences

CREATE TABLE assistant_settings (
    owner_user_id UUID PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
    provider VARCHAR(32) NOT NULL DEFAULT 'LOCAL_GROUNDED',
    model_name VARCHAR(120),
    base_url VARCHAR(500),
    encrypted_api_key TEXT,
    auto_run_low_risk BOOLEAN NOT NULL DEFAULT TRUE,
    voice_replies_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
