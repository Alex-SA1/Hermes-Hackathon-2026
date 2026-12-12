CREATE TABLE registered_devices (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES app_users(id) ON DELETE CASCADE,
    installation_id UUID NOT NULL,
    platform VARCHAR(40) NOT NULL,
    device_type VARCHAR(40) NOT NULL,
    display_name VARCHAR(100) NOT NULL,
    registered_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    last_seen_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    removed_at TIMESTAMPTZ,
    CONSTRAINT registered_devices_user_installation_unique UNIQUE (user_id, installation_id),
    CONSTRAINT registered_devices_name_nonblank CHECK (length(trim(display_name)) > 0),
    CONSTRAINT registered_devices_platform_check CHECK (platform IN ('ANDROID', 'CHROME_EXTENSION')),
    CONSTRAINT registered_devices_type_check CHECK (device_type IN ('PHONE', 'TABLET', 'BROWSER_EXTENSION')),
    CONSTRAINT registered_devices_platform_type_check CHECK (
        (platform = 'ANDROID' AND device_type IN ('PHONE', 'TABLET')) OR
        (platform = 'CHROME_EXTENSION' AND device_type = 'BROWSER_EXTENSION')
    )
);
CREATE INDEX registered_devices_user_active_idx ON registered_devices(user_id, removed_at, last_seen_at DESC);

-- Existing sessions have no installation identifier. They remain valid until expiry or logout.
-- New sign-ins always create a device and bind their session to it.
ALTER TABLE auth_sessions
    ADD COLUMN device_id UUID REFERENCES registered_devices(id) ON DELETE CASCADE;
CREATE INDEX auth_sessions_device_id_idx ON auth_sessions(device_id);
