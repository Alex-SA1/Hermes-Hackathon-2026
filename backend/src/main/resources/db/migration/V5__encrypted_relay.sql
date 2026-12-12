-- Local-first: the user's data lives in Room on the phone. The server keeps accounts, devices,
-- and a queue of encrypted envelopes it cannot read.
DROP TABLE sync_changes;
DROP TABLE sync_streams;
DROP TABLE check_ins;
DROP TABLE journal_entries;
DROP TABLE user_settings;
DROP TABLE pattern_event_apps;
DROP TABLE pattern_events;
DROP TABLE app_classes;
DROP TABLE user_apps;

-- One row per target device. Acknowledging an envelope deletes it.
CREATE TABLE relay_envelopes (
    id UUID PRIMARY KEY,
    sequence BIGINT GENERATED ALWAYS AS IDENTITY,
    user_id UUID NOT NULL REFERENCES app_users(id) ON DELETE CASCADE,
    sender_device_id UUID NOT NULL,
    target_device_id UUID NOT NULL,
    payload BYTEA NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT relay_envelopes_sender_owner_fk FOREIGN KEY (user_id, sender_device_id)
        REFERENCES registered_devices(user_id, id) ON DELETE CASCADE,
    CONSTRAINT relay_envelopes_target_owner_fk FOREIGN KEY (user_id, target_device_id)
        REFERENCES registered_devices(user_id, id) ON DELETE CASCADE,
    CONSTRAINT relay_envelopes_other_device_check CHECK (sender_device_id <> target_device_id),
    CONSTRAINT relay_envelopes_payload_size_check CHECK (octet_length(payload) BETWEEN 1 AND 65536)
);
CREATE INDEX relay_envelopes_target_idx ON relay_envelopes(target_device_id, sequence);
CREATE INDEX relay_envelopes_created_idx ON relay_envelopes(created_at);
