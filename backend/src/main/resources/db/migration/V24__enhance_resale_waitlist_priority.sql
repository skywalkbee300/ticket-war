ALTER TABLE resale_waitlist_entries
    ADD COLUMN preferred_section VARCHAR(30),
    ADD COLUMN preferred_grade VARCHAR(30),
    ADD COLUMN priority_score INTEGER NOT NULL DEFAULT 0,
    ADD COLUMN payment_retry_count INTEGER NOT NULL DEFAULT 0;
