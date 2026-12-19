-- 先备份并停止旧版本应用，确认没有其他客户端依赖。
START TRANSACTION;
DELETE rm FROM sys_role_menu rm JOIN sys_menu m ON rm.menu_id = m.menu_id
WHERE m.perms LIKE 'system:client:%';
DELETE FROM sys_menu WHERE perms LIKE 'system:client:%';
DELETE FROM sys_config WHERE config_key = 'sys.account.registerUser';
DELETE FROM sys_dict_data WHERE dict_type = 'sys_grant_type';
DELETE FROM sys_dict_type WHERE dict_type = 'sys_grant_type';
COMMIT;

-- MySQL DDL 隐式提交，保留历史日志中的客户端和设备列。
DROP TABLE IF EXISTS sys_client;
