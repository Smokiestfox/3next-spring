CREATE TABLE captures (
    id uuid PRIMARY KEY,
    workspace_id uuid NOT NULL,
    raw_text text NOT NULL,
    source text NOT NULL,
    zone_id text NOT NULL,
    confirmed_hash varchar(64),
    created_at timestamptz NOT NULL,
    UNIQUE (id, workspace_id)
);

CREATE TABLE drafts (
    id uuid PRIMARY KEY,
    capture_id uuid NOT NULL REFERENCES captures(id),
    position integer NOT NULL,
    title text NOT NULL,
    due_date date,
    due_time time,
    UNIQUE (capture_id, position),
    CHECK (due_time IS NULL OR due_date IS NOT NULL)
);

CREATE TABLE tasks (
    id uuid PRIMARY KEY,
    workspace_id uuid NOT NULL,
    capture_id uuid NOT NULL,
    draft_id uuid NOT NULL UNIQUE REFERENCES drafts(id),
    title text NOT NULL,
    due_date date,
    due_time time,
    priority text NOT NULL CHECK (priority IN ('HIGH', 'NORMAL', 'LOW')),
    minutes integer CHECK (minutes BETWEEN 1 AND 720),
    created_at timestamptz NOT NULL,
    completed_at timestamptz,
    FOREIGN KEY (capture_id, workspace_id) REFERENCES captures(id, workspace_id),
    CHECK (due_time IS NULL OR due_date IS NOT NULL)
);

CREATE INDEX tasks_by_workspace ON tasks (workspace_id, created_at DESC);
CREATE INDEX tasks_by_capture ON tasks (capture_id);
