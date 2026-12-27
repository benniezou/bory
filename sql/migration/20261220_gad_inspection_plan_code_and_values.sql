-- 20261220_gad_inspection_plan_code_and_values.sql
-- 行政巡检（GAD-09）：
--   1) 巡检计划编码改为统一编号引擎自动生成：XJB + yyyyMMdd + 4 位日流水（如 XJB202612200001），按日重置；
--   2) 巡检项目增加值区间（value_range）；巡检结果增加值区间快照（value_range）、获取值（obtained_value）、实际值（actual_value）。
-- 执行前备份：deploy/backups/20261220_inspection_before_code_values.sql.gz（含 .sha256）
-- 幂等：规则/号段按 rule_code/主键判存在；新增列按 information_schema.COLUMNS 判定后动态执行。
-- 回滚（仅回滚本批，备份恢复优先）：
--   DELETE s FROM sys_number_rule_segment s JOIN sys_number_rule r ON r.id = s.rule_id WHERE r.rule_code = 'GAD_INSPECTION_PLAN';
--   DELETE FROM sys_number_rule WHERE rule_code = 'GAD_INSPECTION_PLAN';
--   ALTER TABLE gad_admin_inspection_item DROP COLUMN value_range;
--   ALTER TABLE gad_admin_inspection_result DROP COLUMN value_range, DROP COLUMN obtained_value, DROP COLUMN actual_value;
SET NAMES utf8mb4;

-- ============ 1. 巡检计划编码规则 GAD_INSPECTION_PLAN ============
INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT 202612201600000101, 'GAD_INSPECTION_PLAN', 'GAD行政巡检计划编号', 'GAD_INSPECTION_PLAN', 1, 100, NULL,
       'DAILY', 'GLOBAL', NULL, 1, 1, 4,
       NULL, 'EXPAND', NULL, NULL, 1, 'XJB+yyyyMMdd+4位日流水（如 XJB202612200001）',
       'admin', NOW(), 'admin', NOW(), '0'
FROM DUAL
WHERE NOT EXISTS (
    SELECT 1 FROM sys_number_rule r WHERE r.rule_code = 'GAD_INSPECTION_PLAN'
);

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     format_pattern, segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value,
       x.format_pattern, x.segment_order, 1, x.remark, NOW()
FROM (
    SELECT 202612201600000301 AS id, 'GAD_INSPECTION_PLAN' AS rule_code,
           'xjb_prefix' AS segment_code, '行政巡检计划编号前缀' AS segment_name,
           'FIXED' AS segment_type, 'XJB' AS segment_value,
           NULL AS format_pattern, 1 AS segment_order, '固定前缀 XJB' AS remark
    UNION ALL
    SELECT 202612201600000302, 'GAD_INSPECTION_PLAN', 'xjb_date', '行政巡检计划编号日期',
           'DATE', NULL, 'yyyyMMdd', 2, '日期 yyyyMMdd'
    UNION ALL
    SELECT 202612201600000303, 'GAD_INSPECTION_PLAN', 'xjb_seq', '行政巡检计划编号日流水',
           'SEQUENCE', NULL, NULL, 3, '4 位日流水号'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (
    SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id
)
AND NOT EXISTS (
    SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_code = x.segment_code
);

-- ============ 2. 巡检项目：值区间 ============
SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_admin_inspection_item' AND COLUMN_NAME = 'value_range');
SET @ddl := IF(@col_exists = 0,
    'ALTER TABLE `gad_admin_inspection_item` ADD COLUMN `value_range` VARCHAR(255) NULL DEFAULT NULL COMMENT ''值区间'' AFTER `item_description`',
    'SELECT ''gad_admin_inspection_item.value_range exists'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ============ 3. 巡检结果：值区间快照、获取值、实际值 ============
SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_admin_inspection_result' AND COLUMN_NAME = 'value_range');
SET @ddl := IF(@col_exists = 0,
    'ALTER TABLE `gad_admin_inspection_result` ADD COLUMN `value_range` VARCHAR(255) NULL DEFAULT NULL COMMENT ''值区间快照'' AFTER `item_name_snapshot`',
    'SELECT ''gad_admin_inspection_result.value_range exists'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_admin_inspection_result' AND COLUMN_NAME = 'obtained_value');
SET @ddl := IF(@col_exists = 0,
    'ALTER TABLE `gad_admin_inspection_result` ADD COLUMN `obtained_value` VARCHAR(500) NULL DEFAULT NULL COMMENT ''获取值'' AFTER `result_value`',
    'SELECT ''gad_admin_inspection_result.obtained_value exists'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_admin_inspection_result' AND COLUMN_NAME = 'actual_value');
SET @ddl := IF(@col_exists = 0,
    'ALTER TABLE `gad_admin_inspection_result` ADD COLUMN `actual_value` VARCHAR(500) NULL DEFAULT NULL COMMENT ''实际值'' AFTER `obtained_value`',
    'SELECT ''gad_admin_inspection_result.actual_value exists'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ============ 4. 后置校验（只读） ============
-- 预期：rule_cnt=1，segment_cnt=3，四个列存在标志均为 1。
SELECT 'gad_inspection_plan_rule' AS chk, COUNT(*) AS cnt
  FROM sys_number_rule
  WHERE rule_code = 'GAD_INSPECTION_PLAN'
UNION ALL
SELECT 'gad_inspection_plan_rule_segments', COUNT(*)
  FROM sys_number_rule_segment s
  JOIN sys_number_rule r ON r.id = s.rule_id
  WHERE r.rule_code = 'GAD_INSPECTION_PLAN'
UNION ALL
SELECT 'item_value_range_col', COUNT(*)
  FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_admin_inspection_item' AND COLUMN_NAME = 'value_range'
UNION ALL
SELECT 'result_value_range_col', COUNT(*)
  FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_admin_inspection_result' AND COLUMN_NAME = 'value_range'
UNION ALL
SELECT 'result_obtained_value_col', COUNT(*)
  FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_admin_inspection_result' AND COLUMN_NAME = 'obtained_value'
UNION ALL
SELECT 'result_actual_value_col', COUNT(*)
  FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_admin_inspection_result' AND COLUMN_NAME = 'actual_value';
