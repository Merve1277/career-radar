ALTER TABLE applications
    ADD COLUMN category varchar(16) CHECK (category IN ('PUBLIC','BANK','DEFENSE','PRIVATE')),
    ADD COLUMN application_url varchar(2048) CHECK (application_url LIKE 'https://%'),
    ADD COLUMN quota integer CHECK (quota BETWEEN 1 AND 1000000),
    ADD COLUMN employment_type varchar(100),
    ADD COLUMN recruitment_type varchar(120),
    ADD COLUMN opens_on date,
    ADD COLUMN deadline_time time CHECK (deadline_time IS NULL OR deadline IS NOT NULL),
    ADD COLUMN exam_on date,
    ADD COLUMN kpss_type varchar(32),
    ADD COLUMN kpss_year integer CHECK (kpss_year BETWEEN 2000 AND 9999),
    ADD COLUMN minimum_score numeric CHECK (minimum_score BETWEEN 0 AND 100),
    ADD COLUMN education varchar(250),
    ADD COLUMN degrees varchar(1000),
    ADD COLUMN codes varchar(500),
    ADD COLUMN requirements varchar(2000),
    ADD COLUMN documents varchar(2000),
    ADD COLUMN remind_week boolean NOT NULL DEFAULT false,
    ADD COLUMN remind_three boolean NOT NULL DEFAULT false,
    ADD COLUMN remind_one boolean NOT NULL DEFAULT false,
    ADD CHECK (opens_on <= deadline),
    ADD CHECK (opens_on <= applied_on),
    ADD UNIQUE (account_id,id);

CREATE TABLE application_reminders (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    account_id uuid NOT NULL,
    application_id uuid NOT NULL,
    kind text NOT NULL CHECK (kind IN ('DEADLINE','EXAM','INTERVIEW')),
    event_date date NOT NULL,
    lead_days integer NOT NULL CHECK (lead_days IN (1,3,7)),
    due_at timestamptz NOT NULL,
    read_at timestamptz,
    FOREIGN KEY(account_id,application_id) REFERENCES applications(account_id,id) ON DELETE CASCADE,
    UNIQUE (application_id,kind,event_date,lead_days)
);
CREATE INDEX reminder_inbox ON application_reminders(account_id,due_at DESC);

-- Publish by visibility time, without depending on the ingestion scheduler.
CREATE FUNCTION plan_application_reminders() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE
    today date := (now() AT TIME ZONE 'Europe/Istanbul')::date;
BEGIN
    DELETE FROM application_reminders r WHERE r.application_id=NEW.id AND (
        NEW.status IN ('REJECTED','WITHDRAWN','OFFER')
        OR (r.kind='DEADLINE' AND (NEW.status<>'PLANNED' OR NEW.deadline IS DISTINCT FROM r.event_date))
        OR (r.kind='EXAM' AND NEW.exam_on IS DISTINCT FROM r.event_date)
        OR (r.kind='INTERVIEW' AND NEW.interview_on IS DISTINCT FROM r.event_date)
        OR NOT CASE r.lead_days WHEN 7 THEN NEW.remind_week WHEN 3 THEN NEW.remind_three ELSE NEW.remind_one END
    );
    IF NEW.status IN ('REJECTED','WITHDRAWN','OFFER') THEN RETURN NEW; END IF;
    INSERT INTO application_reminders(account_id,application_id,kind,event_date,lead_days,due_at)
    SELECT NEW.account_id,NEW.id,event.kind,event.day,lead.days,
        greatest(now(), (event.day-lead.days)::timestamp AT TIME ZONE 'Europe/Istanbul')
    FROM (VALUES ('DEADLINE',CASE WHEN NEW.status='PLANNED' THEN NEW.deadline END),
                 ('EXAM',NEW.exam_on),('INTERVIEW',NEW.interview_on)) event(kind,day)
    CROSS JOIN (VALUES (7,NEW.remind_week),(3,NEW.remind_three),(1,NEW.remind_one)) lead(days,enabled)
    WHERE lead.enabled AND event.day-lead.days >= today
    ON CONFLICT (application_id,kind,event_date,lead_days) DO NOTHING;
    RETURN NEW;
END $$;
CREATE TRIGGER update_application_reminders AFTER INSERT OR UPDATE ON applications
    FOR EACH ROW EXECUTE FUNCTION plan_application_reminders();
