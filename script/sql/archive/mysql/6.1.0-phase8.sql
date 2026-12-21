-- Marvel-Plus 6.1.0 第八阶段，仅用于完成第七阶段切换的 MySQL 单体库。
-- 先停止应用、核对演示数据并备份。仅在执行器遇错即停时执行。末尾 DROP TABLE 隐式提交。
CREATE TEMPORARY TABLE phase8_check (ok TINYINT NOT NULL CHECK (ok = 1));
START TRANSACTION;
INSERT INTO phase8_check SELECT COUNT(*)=0 FROM sys_oss WHERE service IN ('qiniu','aliyun','qcloud','image');
INSERT INTO phase8_check SELECT COUNT(*)=0 FROM sys_oss_config WHERE status='Y' AND config_key IN ('qiniu','aliyun','qcloud','image');
DELETE FROM sys_oss_config WHERE (oss_config_id,config_key) IN (
  (1761900000000000002,'qiniu'),(1761900000000000003,'aliyun'),
  (1761900000000000004,'qcloud'),(1761900000000000005,'image')
) AND status='N' AND bucket_name IN (
  -- 旧版示例桶名的原始字节，仅匹配迁移前的两个固定值。
  _utf8mb4 X'72756F7969', _utf8mb4 X'72756F79692D31323430303030303030'
);
DELETE FROM sys_config WHERE config_key='sys.oss.previewListResource';
DELETE FROM sys_role_menu WHERE menu_id IN (1761400000000001040,1761400000000001043,1761400000000001046,1761400000000001047,1761400000000011806);
DELETE FROM sys_menu WHERE menu_id IN (1761400000000001040,1761400000000001043,1761400000000001046,1761400000000001047,1761400000000011806) AND menu_type='F';
UPDATE sys_menu SET perms='workflow:definition:query'
 WHERE menu_id=1761400000000011700 AND component='workflow/processDefinition/design' AND perms='workflow:leave:edit';
INSERT INTO phase8_check SELECT COUNT(*)=0 FROM sys_role_menu r LEFT JOIN sys_menu m USING(menu_id) WHERE m.menu_id IS NULL;
INSERT INTO phase8_check SELECT COUNT(*)=1 FROM sys_menu WHERE component='workflow/processDefinition/design' AND perms='workflow:definition:query';
COMMIT;
DROP TEMPORARY TABLE phase8_check;

-- 以下表属于已下线的代码生成、第三方登录、示例、SnailAI 和 SnailJob。
DROP TABLE IF EXISTS
    gen_table,
    gen_table_column,
    sai_agent,
    sai_agent_conversation,
    sai_agent_conversation_record,
    sai_agent_mcp_server,
    sai_agent_skill,
    sai_agent_usage_stat,
    sai_app,
    sai_client_node,
    sai_mcp_server,
    sai_model_config,
    sai_model_provider,
    sai_model_usage_stat,
    sai_openapi_user,
    sai_rag,
    sai_rag_chunk,
    sai_rag_document,
    sai_rag_document_image,
    sai_resource,
    sai_skill,
    sai_skill_file,
    sai_store_instance,
    sai_user,
    sai_user_agent,
    sj_distributed_lock,
    sj_group_config,
    sj_job,
    sj_job_executor,
    sj_job_log_message,
    sj_job_summary,
    sj_job_task,
    sj_job_task_batch,
    sj_namespace,
    sj_notify_config,
    sj_notify_recipient,
    sj_retry,
    sj_retry_dead_letter,
    sj_retry_scene_config,
    sj_retry_summary,
    sj_retry_task,
    sj_retry_task_log_message,
    sj_server_node,
    sj_system_user,
    sj_system_user_permission,
    sj_workflow,
    sj_workflow_node,
    sj_workflow_task_batch,
    sys_social,
    test_demo,
    test_leave,
    test_tree;
