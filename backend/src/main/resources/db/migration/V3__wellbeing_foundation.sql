-- Composite owner keys let cross-feature references enforce account isolation in PostgreSQL.
ALTER TABLE registered_devices
    ADD CONSTRAINT registered_devices_user_id_id_unique UNIQUE (user_id, id);

CREATE TABLE user_apps (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES app_users(id) ON DELETE CASCADE,
    platform VARCHAR(40) NOT NULL,
    external_app_id VARCHAR(255) NOT NULL,
    display_name VARCHAR(200) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    archived_at TIMESTAMPTZ,
    CONSTRAINT user_apps_user_id_id_unique UNIQUE (user_id, id),
    CONSTRAINT user_apps_identity_unique UNIQUE (user_id, platform, external_app_id),
    CONSTRAINT user_apps_platform_check CHECK (platform IN ('ANDROID', 'CHROME_EXTENSION')),
    CONSTRAINT user_apps_external_id_nonblank CHECK (length(trim(external_app_id)) > 0),
    CONSTRAINT user_apps_display_name_nonblank CHECK (length(trim(display_name)) > 0)
);
CREATE INDEX user_apps_user_active_idx ON user_apps(user_id, archived_at);

CREATE TABLE app_classes (
    app_id UUID PRIMARY KEY,
    user_id UUID NOT NULL,
    risk_level VARCHAR(16) NOT NULL,
    category_code VARCHAR(40) NOT NULL,
    source VARCHAR(16) NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT app_classes_app_owner_fk FOREIGN KEY (user_id, app_id)
        REFERENCES user_apps(user_id, id),
    CONSTRAINT app_classes_risk_check CHECK (risk_level IN ('HIGH', 'MEDIUM', 'SAFE')),
    CONSTRAINT app_classes_source_check CHECK (source IN ('DEFAULT', 'USER')),
    CONSTRAINT app_classes_category_nonblank CHECK (length(trim(category_code)) > 0)
);
CREATE INDEX app_classes_user_idx ON app_classes(user_id);

CREATE TABLE pattern_events (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES app_users(id) ON DELETE CASCADE,
    device_id UUID NOT NULL,
    app_id UUID NOT NULL,
    pattern_code VARCHAR(64) NOT NULL,
    occurred_at TIMESTAMPTZ NOT NULL,
    severity SMALLINT NOT NULL,
    rule_version VARCHAR(40) NOT NULL,
    evidence JSONB NOT NULL DEFAULT '{}'::jsonb,
    recorded_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT pattern_events_user_id_id_unique UNIQUE (user_id, id),
    CONSTRAINT pattern_events_device_owner_fk FOREIGN KEY (user_id, device_id)
        REFERENCES registered_devices(user_id, id),
    CONSTRAINT pattern_events_app_owner_fk FOREIGN KEY (user_id, app_id)
        REFERENCES user_apps(user_id, id),
    CONSTRAINT pattern_events_severity_check CHECK (severity BETWEEN 1 AND 3),
    CONSTRAINT pattern_events_pattern_nonblank CHECK (length(trim(pattern_code)) > 0),
    CONSTRAINT pattern_events_rule_nonblank CHECK (length(trim(rule_version)) > 0),
    CONSTRAINT pattern_events_evidence_object_check CHECK (jsonb_typeof(evidence) = 'object')
);
CREATE INDEX pattern_events_user_time_idx ON pattern_events(user_id, occurred_at DESC, id);
CREATE INDEX pattern_events_user_pattern_time_idx ON pattern_events(user_id, pattern_code, occurred_at DESC);
CREATE INDEX pattern_events_app_time_idx ON pattern_events(app_id, occurred_at DESC);

CREATE TABLE pattern_event_apps (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL,
    pattern_event_id UUID NOT NULL,
    app_id UUID NOT NULL,
    role VARCHAR(24) NOT NULL,
    CONSTRAINT pattern_event_apps_unique UNIQUE (pattern_event_id, app_id),
    CONSTRAINT pattern_event_apps_event_owner_fk FOREIGN KEY (user_id, pattern_event_id)
        REFERENCES pattern_events(user_id, id) ON DELETE CASCADE,
    CONSTRAINT pattern_event_apps_app_owner_fk FOREIGN KEY (user_id, app_id)
        REFERENCES user_apps(user_id, id),
    CONSTRAINT pattern_event_apps_role_check CHECK (role IN ('RELATED', 'SOURCE', 'TARGET'))
);
CREATE INDEX pattern_event_apps_app_idx ON pattern_event_apps(app_id);

CREATE TABLE check_ins (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES app_users(id) ON DELETE CASCADE,
    device_id UUID,
    pattern_event_id UUID,
    prompt_code VARCHAR(64) NOT NULL,
    context_code VARCHAR(40),
    mood_code VARCHAR(40),
    answer_text TEXT,
    occurred_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    is_private BOOLEAN NOT NULL DEFAULT true,
    deleted_at TIMESTAMPTZ,
    CONSTRAINT check_ins_device_owner_fk FOREIGN KEY (user_id, device_id)
        REFERENCES registered_devices(user_id, id),
    CONSTRAINT check_ins_event_owner_fk FOREIGN KEY (user_id, pattern_event_id)
        REFERENCES pattern_events(user_id, id),
    CONSTRAINT check_ins_prompt_nonblank CHECK (length(trim(prompt_code)) > 0),
    CONSTRAINT check_ins_answer_check CHECK (
        deleted_at IS NOT NULL OR context_code IS NOT NULL OR mood_code IS NOT NULL OR
        NULLIF(trim(answer_text), '') IS NOT NULL
    )
);
CREATE INDEX check_ins_user_time_idx ON check_ins(user_id, occurred_at DESC, id);
CREATE INDEX check_ins_event_idx ON check_ins(pattern_event_id) WHERE pattern_event_id IS NOT NULL;

CREATE TABLE journal_entries (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES app_users(id) ON DELETE CASCADE,
    device_id UUID,
    entry_date DATE NOT NULL,
    title VARCHAR(160),
    body TEXT,
    is_private BOOLEAN NOT NULL DEFAULT true,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    deleted_at TIMESTAMPTZ,
    CONSTRAINT journal_entries_device_owner_fk FOREIGN KEY (user_id, device_id)
        REFERENCES registered_devices(user_id, id),
    CONSTRAINT journal_entries_body_check CHECK (
        deleted_at IS NOT NULL OR (body IS NOT NULL AND length(trim(body)) > 0)
    )
);
CREATE INDEX journal_entries_user_date_idx ON journal_entries(user_id, entry_date DESC, id);

CREATE TABLE user_settings (
    user_id UUID PRIMARY KEY REFERENCES app_users(id) ON DELETE CASCADE,
    time_zone VARCHAR(64) NOT NULL,
    bedtime_local TIME,
    work_start_local TIME,
    work_end_local TIME,
    work_days_mask SMALLINT,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT user_settings_timezone_nonblank CHECK (length(trim(time_zone)) > 0),
    CONSTRAINT user_settings_work_schedule_check CHECK (
        (work_start_local IS NULL AND work_end_local IS NULL AND work_days_mask IS NULL) OR
        (work_start_local IS NOT NULL AND work_end_local IS NOT NULL AND work_days_mask BETWEEN 1 AND 127)
    )
);
