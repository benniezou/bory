-- 20261221_gad_visitor_checkin_remark.sql
-- 统一来访管理：入访登记备注落库（POST /gad/visitor/visit/{id}/checkin 的 remark 原被忽略）。
-- 执行库：aerps（主库 mysql 容器；脚本不写死库名，以 DATABASE() 为作用域）。
-- 幂等：列已存在时跳过；可重复执行。
-- 回滚：ALTER TABLE gad_visitor_appointment DROP COLUMN checkin_remark;
-- 执行前备份；执行后按纪律用 deploy/scripts/register-migration.sh 登记 sys_schema_migration。

SET @ddl := (
  SELECT IF(COUNT(*) = 0,
    'ALTER TABLE gad_visitor_appointment ADD COLUMN checkin_remark varchar(500) NULL COMMENT ''入访登记备注'' AFTER checkin_method',
    'SELECT 1')
  FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'gad_visitor_appointment'
    AND COLUMN_NAME = 'checkin_remark'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 后置校验（只读）
SELECT COUNT(*) AS col_cnt FROM information_schema.COLUMNS
 WHERE TABLE_SCHEMA = DATABASE()
   AND TABLE_NAME = 'gad_visitor_appointment'
   AND COLUMN_NAME = 'checkin_remark';
