CREATE TABLE sys_user_preference (
    user_id BIGINT NOT NULL,
    preference_key VARCHAR(64) NOT NULL,
    preference_value TEXT NOT NULL,
    create_time TIMESTAMP NOT NULL,
    update_time TIMESTAMP NOT NULL,
    PRIMARY KEY(user_id, preference_key)
);
