-- Phase 1 M1.5: PostgreSQL Full-Text Search GIN Indexes across Phase 1 Core Entities

CREATE INDEX idx_inbox_items_fts
    ON inbox_items
    USING GIN (to_tsvector('english', coalesce(title, '') || ' ' || coalesce(raw_content, '') || ' ' || coalesce(source_url, '')));

CREATE INDEX idx_ideas_fts
    ON ideas
    USING GIN (to_tsvector('english', coalesce(title, '') || ' ' || coalesce(description, '') || ' ' || coalesce(problem_statement, '') || ' ' || coalesce(potential_value, '')));

CREATE INDEX idx_projects_fts
    ON projects
    USING GIN (to_tsvector('english', coalesce(title, '') || ' ' || coalesce(objective, '') || ' ' || coalesce(scope, '')));

CREATE INDEX idx_tasks_fts
    ON tasks
    USING GIN (to_tsvector('english', coalesce(title, '') || ' ' || coalesce(description, '')));

CREATE INDEX idx_project_notes_fts
    ON project_notes
    USING GIN (to_tsvector('english', coalesce(title, '') || ' ' || coalesce(content_md, '')));

CREATE INDEX idx_reminders_fts
    ON reminders
    USING GIN (to_tsvector('english', coalesce(title, '') || ' ' || coalesce(notes, '')));
