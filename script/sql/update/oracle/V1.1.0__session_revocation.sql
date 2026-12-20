CREATE TABLE sys_session_revocation (
    event_id VARCHAR2(36) NOT NULL PRIMARY KEY,
    user_id NUMBER(19) NOT NULL,
    cutoff_ms NUMBER(19) NOT NULL
);
