CREATE TABLE sys_async_task (
    task_id VARCHAR2(36) NOT NULL PRIMARY KEY,
    task_type VARCHAR2(16) NOT NULL,
    business_key VARCHAR2(100) NOT NULL UNIQUE,
    payload CLOB,
    status VARCHAR2(16) NOT NULL,
    retry_count NUMBER(10) NOT NULL,
    next_retry_time NUMBER(19) NOT NULL,
    locked_until NUMBER(19) NOT NULL,
    error_message VARCHAR2(200),
    create_time NUMBER(19) NOT NULL,
    finish_time NUMBER(19)
);
CREATE INDEX idx_async_ready ON sys_async_task(status,next_retry_time);
insert into sys_menu values(1761400000000000890, '异步任务', 1761400000000000002, 5, 'task', 'monitor/task/index', '', 'N', 'Y', 'C', '0', '0', 'monitor:task:list', 'online', '', '', 1761000000000000103, 1761100000000000001, CURRENT_TIMESTAMP, null, null, '异步任务');
insert into sys_menu values(1761400000000000891, '重试任务', 1761400000000000890, 6, '#', '', '', 'N', 'Y', 'F', '0', '0', 'monitor:task:retry', 'online', '', '', 1761000000000000103, 1761100000000000001, CURRENT_TIMESTAMP, null, null, '重试任务');
insert into sys_menu values(1761400000000000892, '清理任务', 1761400000000000890, 7, '#', '', '', 'N', 'Y', 'F', '0', '0', 'monitor:task:clean', 'online', '', '', 1761000000000000103, 1761100000000000001, CURRENT_TIMESTAMP, null, null, '清理任务');
