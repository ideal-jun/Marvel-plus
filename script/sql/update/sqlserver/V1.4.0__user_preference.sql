CREATE TABLE sys_user_preference (
    user_id BIGINT NOT NULL,
    preference_key VARCHAR(64) NOT NULL,
    preference_value NVARCHAR(MAX) NOT NULL,
    create_time DATETIME2 NOT NULL,
    update_time DATETIME2 NOT NULL,
    PRIMARY KEY(user_id, preference_key)
);
