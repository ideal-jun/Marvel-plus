CREATE TABLE sys_async_task (
    task_id NVARCHAR(36) NOT NULL PRIMARY KEY,
    task_type NVARCHAR(16) NOT NULL,
    business_key NVARCHAR(100) NOT NULL UNIQUE,
    payload NVARCHAR(MAX),
    status NVARCHAR(16) NOT NULL,
    retry_count INT NOT NULL,
    next_retry_time BIGINT NOT NULL,
    locked_until BIGINT NOT NULL,
    error_message NVARCHAR(200),
    create_time BIGINT NOT NULL,
    finish_time BIGINT
);
CREATE INDEX idx_async_ready ON sys_async_task(status,next_retry_time);
insert into sys_menu values(1761400000000000890, N'异步任务', 1761400000000000002, 5, 'task', 'monitor/task/index', '', 'N', 'Y', 'C', '0', '0', 'monitor:task:list', 'online', '', '', 1761000000000000103, 1761100000000000001, CURRENT_TIMESTAMP, null, null, N'异步任务');
insert into sys_menu values(1761400000000000891, N'重试任务', 1761400000000000890, 6, '#', '', '', 'N', 'Y', 'F', '0', '0', 'monitor:task:retry', 'online', '', '', 1761000000000000103, 1761100000000000001, CURRENT_TIMESTAMP, null, null, N'重试任务');
insert into sys_menu values(1761400000000000892, N'清理任务', 1761400000000000890, 7, '#', '', '', 'N', 'Y', 'F', '0', '0', 'monitor:task:clean', 'online', '', '', 1761000000000000103, 1761100000000000001, CURRENT_TIMESTAMP, null, null, N'清理任务');
