-- Phase 1 M1.2: Ideas Backlog, Triage, and Base Projects Table

CREATE TABLE projects (
    id UUID PRIMARY KEY,
    owner_user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    title VARCHAR(200) NOT NULL,
    objective TEXT,
    scope TEXT,
    status VARCHAR(24) NOT NULL DEFAULT 'PLANNED',
    priority VARCHAR(16) NOT NULL DEFAULT 'MEDIUM',
    start_date DATE,
    target_date DATE,
    source_idea_id UUID,
    last_activity_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_projects_owner_status
    ON projects(owner_user_id, status, updated_at DESC);

CREATE TABLE ideas (
    id UUID PRIMARY KEY,
    owner_user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    title VARCHAR(200) NOT NULL,
    description TEXT,
    problem_statement TEXT,
    target_user VARCHAR(200),
    potential_value VARCHAR(300),
    effort_estimate VARCHAR(24),
    status VARCHAR(24) NOT NULL DEFAULT 'CAPTURED',
    source_inbox_item_id UUID REFERENCES inbox_items(id) ON DELETE SET NULL,
    converted_project_id UUID REFERENCES projects(id) ON DELETE SET NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_ideas_owner_status_updated
    ON ideas(owner_user_id, status, updated_at DESC);

ALTER TABLE projects
    ADD CONSTRAINT fk_projects_source_idea
    FOREIGN KEY (source_idea_id) REFERENCES ideas(id) ON DELETE SET NULL;
