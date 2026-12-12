-- 20261213_sys_password_history.sql
-- BORY-12-0070（Q029）密码策略加固：密码历史表 + 策略参数（增量方案）。
-- 现状：注册/新增/重置/自助改密已统一走 PasswordPolicy（最短 8 位、复杂度可开关），
--       但无历史密码重复校验；重置强制下线已由 BORY-12-0063（token 吊销）覆盖。
-- 方案：新增 sys_password_history，成功设置密码时追加 BCrypt 散列记录；
--       改密/重置前按 sys.account.passwordHistoryCount 比对最近 N 条，重复则拒绝。
--       参数 sys.account.passwordComplexity 控制复杂度开关（缺省开启）。
-- 幂等：CREATE TABLE IF NOT EXISTS + INSERT ... WHERE NOT EXISTS，可重复执行。
-- 执行库：主库 aerps（application-druid.yml 默认数据源；从库不单独执行）。
-- 备份：纯增量新表与新参数行，无既有数据改动；执行前按 DDL 评审要求完成目标库当日备份即可。
-- 执行前必须：1) DDL 评审（runbooks/ddl-review-checklist.md）；2) 隔离实例演练；
--           3) 经审批后执行；4) register-migration.sh 登记账本。
-- 回滚：DELETE FROM sys_config WHERE config_key IN ('sys.account.passwordComplexity','sys.account.passwordHistoryCount');
--       DROP TABLE IF EXISTS sys_password_history;
-- 注意：应用侧 sys.account.passwordHistoryCount 默认 0（关闭），未执行本 DDL 前开启该参数
--       会导致改密因表缺失而失败——先执行本脚本、再按需把次数调为非 0。

CREATE TABLE IF NOT EXISTS `sys_password_history` (
  `history_id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `password` varchar(100) NOT NULL COMMENT '历史密码BCrypt散列（不落明文）',
  `create_time` datetime DEFAULT NULL COMMENT '记录时间',
  PRIMARY KEY (`history_id`),
  KEY `idx_sys_password_history_user` (`user_id`, `history_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='用户密码历史（改密防重用，只增不改）';

-- 参数种子（幂等：已存在同 key 则跳过；代码侧对缺省值有兜底，本 INSERT 仅为管理界面可见可改）
INSERT INTO sys_config (config_name, config_key, config_value, config_type, create_by, create_time, remark)
SELECT '用户管理-密码复杂度开关', 'sys.account.passwordComplexity', 'true', 'Y', 'admin', sysdate(),
       'true/false。开启时新密码须不在弱口令黑名单且至少含大小写/数字/特殊字符中两类；关闭时仅校验长度8-32'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_config WHERE config_key = 'sys.account.passwordComplexity');

INSERT INTO sys_config (config_name, config_key, config_value, config_type, create_by, create_time, remark)
SELECT '用户管理-密码历史校验次数', 'sys.account.passwordHistoryCount', '0', 'Y', 'admin', sysdate(),
       '0=关闭。设为 N 后禁止使用与最近 N 次相同密码，需先建 sys_password_history 表（BORY-12-0070）'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_config WHERE config_key = 'sys.account.passwordHistoryCount');

-- 存量数据：本表建立前的历史密码不可追溯，首条记录自上线后首次成功改密起累积；
-- 若需把当前在用密码也纳入防重用基线，可在上线窗口执行
--   INSERT INTO sys_password_history (user_id, password, create_time)
--   SELECT user_id, password, update_time FROM sys_user WHERE password IS NOT NULL AND password <> '';
-- 该回填 DML 属可选加固，需另行评审后执行，本脚本默认不含。
