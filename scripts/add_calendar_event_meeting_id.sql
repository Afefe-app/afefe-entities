-- Link calendar sessions to the external meetings / Jitsi platform.
ALTER TABLE calendar_event
    ADD COLUMN IF NOT EXISTS meeting_id UUID;

CREATE INDEX IF NOT EXISTS idx_calendar_event_meeting_id
    ON calendar_event (meeting_id)
    WHERE meeting_id IS NOT NULL;
