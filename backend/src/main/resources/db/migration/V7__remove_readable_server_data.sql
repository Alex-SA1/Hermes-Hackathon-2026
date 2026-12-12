-- Room is the source of truth. Refuse to discard legacy server-only data on another
-- installation; export or reconcile it with the user's phone before applying V7.
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM user_apps) OR EXISTS (SELECT 1 FROM app_classes)
       OR EXISTS (SELECT 1 FROM pattern_events) OR EXISTS (SELECT 1 FROM pattern_event_apps)
       OR EXISTS (SELECT 1 FROM check_ins) OR EXISTS (SELECT 1 FROM journal_entries)
       OR EXISTS (SELECT 1 FROM user_settings) THEN
        RAISE EXCEPTION 'Legacy readable wellbeing data exists; migrate it to Android before V7';
    END IF;
END $$;

DROP TABLE pattern_event_apps;
DROP TABLE check_ins;
DROP TABLE journal_entries;
DROP TABLE pattern_events;
DROP TABLE app_classes;
DROP TABLE user_settings;
DROP TABLE user_apps;
DROP TABLE sync_changes;
DROP TABLE sync_streams;
