CREATE TABLE IF NOT EXISTS incidents(
 id uuid PRIMARY KEY,service text NOT NULL,status text NOT NULL CHECK(status IN ('OPEN','RECOVERING','RESOLVED')),
 title text NOT NULL,event_count integer NOT NULL DEFAULT 1,opened_at timestamptz NOT NULL DEFAULT now(),
 last_seen_at timestamptz NOT NULL DEFAULT now(),resolved_at timestamptz
);
CREATE UNIQUE INDEX IF NOT EXISTS one_active_incident ON incidents(service) WHERE status IN ('OPEN','RECOVERING');
CREATE TABLE IF NOT EXISTS failure_events(
 event_id uuid PRIMARY KEY,incident_id uuid REFERENCES incidents(id),service text NOT NULL,event_type text NOT NULL,
 correlation_id text NOT NULL,message text NOT NULL,occurred_at timestamptz NOT NULL,received_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS event_incident ON failure_events(incident_id,occurred_at DESC);
CREATE TABLE IF NOT EXISTS recovery_audit(
 id uuid PRIMARY KEY,incident_id uuid NOT NULL REFERENCES incidents(id),actor text NOT NULL,result text NOT NULL,
 detail text NOT NULL,created_at timestamptz NOT NULL DEFAULT now()
);
