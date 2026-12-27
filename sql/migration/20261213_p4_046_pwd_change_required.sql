-- P4-046：sys_user.pwd_change_required 首次登录须改密标记（D-046 已批准）
-- 幂等：列已存在时跳过；可重复执行。
-- 附带：清空 sys_config.sys.user.initPassword 的历史弱口令 123456（导入改用一次性随机密码后该键不再被程序读取）。

SET @ddl := (
  SELECT IF(COUNT(*) = 0,
    'ALTER TABLE sys_user ADD COLUMN pwd_change_required tinyint NOT NULL DEFAULT 0 COMMENT ''首次登录须改密（0否 1是）'' AFTER pwd_update_date',
    'SELECT 1')
  FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_user' AND COLUMN_NAME = 'pwd_change_required'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

UPDATE sys_config SET config_value = '', update_time = NOW()
 WHERE config_key = 'sys.user.initPassword' AND config_value = '123456';

-- 后置校验（只读）
SELECT COUNT(*) AS col_cnt FROM information_schema.COLUMNS
 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_user' AND COLUMN_NAME = 'pwd_change_required';
SELECT config_id, config_key, config_value FROM sys_config WHERE config_key = 'sys.user.initPassword';
