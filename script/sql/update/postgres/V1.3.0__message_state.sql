CREATE TABLE sys_message_state (
    user_id BIGINT NOT NULL,
    message_id BIGINT NOT NULL,
    hidden INT NOT NULL,
    PRIMARY KEY(user_id,message_id)
);
