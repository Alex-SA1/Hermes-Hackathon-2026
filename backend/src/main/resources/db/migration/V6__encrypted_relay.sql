CREATE TABLE relay_streams (
    device_id UUID PRIMARY KEY REFERENCES registered_devices(id) ON DELETE CASCADE,
    last_sequence BIGINT NOT NULL DEFAULT 0 CHECK (last_sequence >= 0),
    acknowledged_sequence BIGINT NOT NULL DEFAULT 0 CHECK (acknowledged_sequence >= 0),
    CONSTRAINT relay_stream_ack_check CHECK (acknowledged_sequence <= last_sequence)
);

CREATE TABLE relay_receipts (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES app_users(id) ON DELETE CASCADE,
    sender_device_id UUID NOT NULL REFERENCES registered_devices(id) ON DELETE CASCADE,
    recipient_device_id UUID NOT NULL REFERENCES registered_devices(id) ON DELETE CASCADE,
    sequence BIGINT NOT NULL CHECK (sequence > 0),
    payload_hash CHAR(64) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT relay_receipts_recipient_sequence_unique UNIQUE (recipient_device_id, sequence)
);
CREATE INDEX relay_receipts_created_idx ON relay_receipts(created_at);

CREATE TABLE relay_messages (
    id UUID PRIMARY KEY REFERENCES relay_receipts(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES app_users(id) ON DELETE CASCADE,
    sender_device_id UUID NOT NULL REFERENCES registered_devices(id) ON DELETE CASCADE,
    recipient_device_id UUID NOT NULL REFERENCES registered_devices(id) ON DELETE CASCADE,
    sequence BIGINT NOT NULL CHECK (sequence > 0),
    nonce VARCHAR(24) NOT NULL,
    ciphertext TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT relay_messages_recipient_sequence_unique UNIQUE (recipient_device_id, sequence)
);
CREATE INDEX relay_messages_recipient_cursor_idx ON relay_messages(recipient_device_id, sequence);

ALTER TABLE chrome_pairings ADD COLUMN browser_public_key TEXT;
ALTER TABLE chrome_pairings ADD COLUMN key_envelope TEXT;
