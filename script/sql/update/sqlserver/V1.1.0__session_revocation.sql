CREATE TABLE sys_session_revocation (
    event_id NVARCHAR(36) NOT NULL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    cutoff_ms BIGINT NOT NULL
);
