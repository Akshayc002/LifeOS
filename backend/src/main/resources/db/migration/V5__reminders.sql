-- Phase 1 M1.4: Personal Reminders

CREATE TABLE reminders (
    id UUID PRIMARY KEY,
    owner_user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    title VARCHAR(200) NOT NULL,
    notes TEXT,
    remind_at TIMESTAMPTZ NOT NULL,
    recurrence VARCHAR(24) NOT NULL DEFAULT 'NONE',
    status VARCHAR(24) NOT NULL DEFAULT 'PENDING',
    linked_entity_type VARCHAR(40),
    linked_entity_id UUID,
    completed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_reminders_owner_status_remind
    ON reminders(owner_user_id, status, remind_at ASC);
