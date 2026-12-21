DROP TABLE IF EXISTS sys_config, sys_dept, sys_oss, sys_oss_config, sys_role, sys_role_menu, sys_role_dept, sys_menu,
    sys_notice, sys_message, sys_user, sys_user_role, sys_user_post;
CREATE TABLE sys_oss (oss_id BIGINT PRIMARY KEY, service VARCHAR);
CREATE TABLE sys_oss_config (
    oss_config_id BIGINT PRIMARY KEY, config_key VARCHAR(30), status CHAR(1),
    access_key VARCHAR, secret_key VARCHAR, bucket_name VARCHAR, prefix VARCHAR, endpoint VARCHAR,
    domain_url VARCHAR, is_https CHAR(1), region VARCHAR, ext1 VARCHAR, remark VARCHAR, access_policy CHAR(1),
    create_dept BIGINT, create_by BIGINT, create_time TIMESTAMP, update_by BIGINT, update_time TIMESTAMP,
    CONSTRAINT reject_target CHECK (oss_config_id <> 3 OR status <> 'Y')
);
INSERT INTO sys_oss_config (oss_config_id, config_key, status) VALUES (1,'old','Y'), (2,'new','N'), (3,'invalid','N');
CREATE TABLE sys_role (
    role_id BIGINT PRIMARY KEY, role_key VARCHAR, role_name VARCHAR, role_sort INT, data_scope VARCHAR,
    menu_check_strictly BOOLEAN, dept_check_strictly BOOLEAN, status VARCHAR, del_flag CHAR(1) DEFAULT '0',
    remark VARCHAR, create_dept BIGINT, create_by BIGINT, create_time TIMESTAMP, update_by BIGINT, update_time TIMESTAMP
);
INSERT INTO sys_role (role_id,role_key,data_scope) VALUES (7,'reader','1');
CREATE TABLE sys_role_menu (role_id BIGINT, menu_id BIGINT);
CREATE TABLE sys_role_dept (role_id BIGINT, dept_id BIGINT);
INSERT INTO sys_role_menu VALUES (7,11);
INSERT INTO sys_role_dept VALUES (7,42);
CREATE TABLE sys_menu (menu_id BIGINT PRIMARY KEY, parent_id BIGINT);
INSERT INTO sys_menu VALUES (10,0),(11,10),(12,0),(13,12);
CREATE TABLE sys_notice (
    notice_id BIGINT PRIMARY KEY, notice_title VARCHAR, notice_content VARCHAR, notice_scope VARCHAR, target_ids VARCHAR, notice_type VARCHAR, remark VARCHAR,
    status CHAR(1), create_dept BIGINT, create_by BIGINT, create_time TIMESTAMP, update_by BIGINT, update_time TIMESTAMP
);
CREATE TABLE sys_message (
    message_id BIGINT PRIMARY KEY, title VARCHAR, category VARCHAR, type VARCHAR, source VARCHAR,
    message VARCHAR CHECK (message NOT LIKE '%rollback%'), content VARCHAR, data_json VARCHAR, path VARCHAR,
    send_user_ids VARCHAR, create_dept BIGINT, create_by BIGINT, create_time TIMESTAMP, update_by BIGINT, update_time TIMESTAMP
);
CREATE TABLE sys_user (
    user_id BIGINT PRIMARY KEY, dept_id BIGINT, user_name VARCHAR UNIQUE, nick_name VARCHAR,
    user_type VARCHAR, email VARCHAR, phone_number VARCHAR, gender VARCHAR, avatar BIGINT, password VARCHAR,
    status VARCHAR, del_flag CHAR(1) DEFAULT '0', login_ip VARCHAR, login_date TIMESTAMP, remark VARCHAR,
    create_dept BIGINT, create_by BIGINT, create_time TIMESTAMP, update_by BIGINT, update_time TIMESTAMP
);
CREATE TABLE sys_user_role (user_id BIGINT, role_id BIGINT);
CREATE TABLE sys_user_post (user_id BIGINT, post_id BIGINT);
CREATE TABLE sys_config (
    config_id BIGINT PRIMARY KEY, config_key VARCHAR, config_name VARCHAR, config_type VARCHAR,
    config_value VARCHAR, remark VARCHAR, create_dept BIGINT, create_by BIGINT, create_time TIMESTAMP,
    update_by BIGINT, update_time TIMESTAMP
);
INSERT INTO sys_config (config_id, config_key, config_type, config_value)
VALUES (1,'sys.user.initPassword','Y','fixture-only'), (2,'sample','N','cached');
CREATE TABLE sys_dept (
    dept_id BIGINT PRIMARY KEY, parent_id BIGINT, dept_name VARCHAR, dept_category VARCHAR, order_num INT,
    leader BIGINT, phone VARCHAR, email VARCHAR, status VARCHAR, del_flag CHAR(1) DEFAULT '0', ancestors VARCHAR,
    create_dept BIGINT, create_by BIGINT, create_time TIMESTAMP, update_by BIGINT, update_time TIMESTAMP
);
INSERT INTO sys_dept (dept_id,parent_id,dept_name,ancestors) VALUES (42,0,'root','0'), (43,42,'child','0,42');

DROP TABLE IF EXISTS sys_async_task;
CREATE TABLE sys_async_task (
    task_id VARCHAR(36) NOT NULL PRIMARY KEY,
    task_type VARCHAR(16) NOT NULL,
    business_key VARCHAR(100) NOT NULL UNIQUE,
    payload TEXT,
    status VARCHAR(16) NOT NULL,
    retry_count INT NOT NULL,
    next_retry_time BIGINT NOT NULL,
    locked_until BIGINT NOT NULL,
    error_message VARCHAR(200),
    create_time BIGINT NOT NULL,
    finish_time BIGINT
);
CREATE INDEX idx_async_ready ON sys_async_task(status,next_retry_time);
