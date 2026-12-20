CREATE TABLE sys_message_state (
    user_id NUMBER(19) NOT NULL,
    message_id NUMBER(19) NOT NULL,
    hidden NUMBER(10) NOT NULL,
    PRIMARY KEY(user_id,message_id)
);
