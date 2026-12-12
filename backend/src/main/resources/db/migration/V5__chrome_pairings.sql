CREATE TABLE chrome_pairings (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES app_users(id) ON DELETE CASCADE,
    installation_id UUID NOT NULL,
    display_name VARCHAR(100) NOT NULL,
    request_token_hash CHAR(64) NOT NULL UNIQUE,
    verification_code CHAR(6) NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    expires_at TIMESTAMPTZ NOT NULL,
    consumed_at TIMESTAMPTZ,
    CONSTRAINT chrome_pairings_status_check CHECK (status IN ('PENDING', 'APPROVED', 'DENIED')),
    CONSTRAINT chrome_pairings_expiry_check CHECK (expires_at > created_at)
);
CREATE INDEX chrome_pairings_user_pending_idx ON chrome_pairings(user_id, status, expires_at DESC);
CREATE INDEX chrome_pairings_expiry_idx ON chrome_pairings(expires_at);
