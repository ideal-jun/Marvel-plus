CREATE TABLE sys_user_preference (
    user_id NUMBER(19) NOT NULL,
    preference_key VARCHAR2(64) NOT NULL,
    preference_value CLOB NOT NULL,
    create_time TIMESTAMP NOT NULL,
    update_time TIMESTAMP NOT NULL,
    PRIMARY KEY(user_id, preference_key)
);
