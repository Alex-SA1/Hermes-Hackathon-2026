CREATE TABLE sync_streams (
    user_id UUID PRIMARY KEY REFERENCES app_users(id) ON DELETE CASCADE,
    last_sequence BIGINT NOT NULL DEFAULT 0 CHECK (last_sequence >= 0)
);

CREATE TABLE sync_changes (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES app_users(id) ON DELETE CASCADE,
    sequence BIGINT NOT NULL CHECK (sequence > 0),
    resource_type VARCHAR(64) NOT NULL,
    resource_id UUID NOT NULL,
    operation VARCHAR(16) NOT NULL CHECK (operation IN ('UPSERT', 'DELETE')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT sync_changes_user_sequence_unique UNIQUE (user_id, sequence)
);
CREATE INDEX sync_changes_user_cursor_idx ON sync_changes(user_id, sequence);

CREATE TABLE device_push_tokens (
    device_id UUID PRIMARY KEY,
    user_id UUID NOT NULL,
    token TEXT NOT NULL UNIQUE,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT device_push_tokens_device_owner_fk FOREIGN KEY (user_id, device_id)
        REFERENCES registered_devices(user_id, id) ON DELETE CASCADE,
    CONSTRAINT device_push_tokens_nonblank CHECK (length(trim(token)) > 0)
);
CREATE INDEX device_push_tokens_user_idx ON device_push_tokens(user_id);
