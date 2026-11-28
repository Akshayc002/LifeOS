-- Phase 5: Personal Assistant & Voice (Threads, Source-cited Messages, Approval-gated Proposals)

CREATE TABLE assistant_threads (
    id UUID PRIMARY KEY,
    owner_user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    title VARCHAR(200) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_assistant_threads_owner ON assistant_threads(owner_user_id, updated_at DESC);

CREATE TABLE assistant_messages (
    id UUID PRIMARY KEY,
    thread_id UUID NOT NULL REFERENCES assistant_threads(id) ON DELETE CASCADE,
    owner_user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    role VARCHAR(16) NOT NULL,
    content TEXT NOT NULL,
    input_mode VARCHAR(16) NOT NULL DEFAULT 'TEXT',
    model_mode VARCHAR(32) NOT NULL DEFAULT 'LOCAL_GROUNDED',
    sources_json JSONB NOT NULL DEFAULT '[]'::jsonb,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_assistant_messages_thread ON assistant_messages(thread_id, created_at ASC);

CREATE TABLE assistant_proposals (
    id UUID PRIMARY KEY,
    thread_id UUID NOT NULL REFERENCES assistant_threads(id) ON DELETE CASCADE,
    message_id UUID NOT NULL REFERENCES assistant_messages(id) ON DELETE CASCADE,
    owner_user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    action_type VARCHAR(32) NOT NULL,
    status VARCHAR(24) NOT NULL DEFAULT 'PENDING',
    summary VARCHAR(300) NOT NULL,
    payload_json JSONB NOT NULL DEFAULT '{}'::jsonb,
    created_entity_type VARCHAR(40),
    created_entity_id UUID,
    created_route VARCHAR(255),
    error_message TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    resolved_at TIMESTAMPTZ
);

CREATE INDEX idx_assistant_proposals_thread ON assistant_proposals(thread_id, created_at ASC);
