ALTER TABLE follow_up_tasks
ADD COLUMN idempotency_key CHAR(36)
    CHARACTER SET ascii
    COLLATE ascii_bin
    NULL,
ADD CONSTRAINT uk_follow_up_idempotency
    UNIQUE (idempotency_key);