-- 20261222_insp_v10_schema_align.sql
-- 巡检功能重构 V1.0：统一巡检引擎 DDL 对齐（仅增量，不重建表）。
--   1) insp_template 新增 category_code（巡检分类编码，可选）与 form_style（STANDARD 标准表单 / CHECKLIST 检查清单），
--      并新增索引 idx_insp_template_category(category_code, status)；
--   2) insp_plan.overdue_policy 扩为 VARCHAR(32)，取值 KEEP_OPEN（逾期可继续，默认）/ CANCEL_ON_OVERDUE（逾期自动取消）；
--   3) insp_plan_schedule 新增 interval_unit（INTERVAL 周期单位：DAY 天 / HOUR 小时，默认 DAY）；
--   4) insp_task 新增记录列表查询索引 idx_insp_task_record(task_status, submitted_at)；
--   5) 编号规则新增 INSP_TEMPLATE_CODE：IS+yyyyMMdd+4 位日流水（如 IS202612210001）。
-- 幂等：information_schema 守卫动态 DDL；编号规则 NOT EXISTS 守卫。
-- 回滚：
--   ALTER TABLE insp_template DROP INDEX idx_insp_template_category, DROP COLUMN form_style, DROP COLUMN category_code;
--   ALTER TABLE insp_plan MODIFY COLUMN overdue_policy VARCHAR(16) NOT NULL DEFAULT 'KEEP_OPEN' COMMENT '逾期策略';
--   ALTER TABLE insp_plan_schedule DROP COLUMN interval_unit;
--   ALTER TABLE insp_task DROP INDEX idx_insp_task_record;
--   DELETE s FROM sys_number_rule_segment s JOIN sys_number_rule r ON r.id = s.rule_id WHERE r.rule_code = 'INSP_TEMPLATE_CODE';
--   DELETE FROM sys_number_rule WHERE rule_code = 'INSP_TEMPLATE_CODE';
SET NAMES utf8mb4;

-- ============ 1) insp_template: category_code / form_style / idx_insp_template_category ============
SET @c := (SELECT COUNT(*) FROM information_schema.columns
           WHERE table_schema = DATABASE() AND table_name = 'insp_template' AND column_name = 'category_code');
SET @s := IF(@c = 0,
    'ALTER TABLE insp_template ADD COLUMN category_code VARCHAR(64) DEFAULT NULL COMMENT ''巡检分类编码'' AFTER item_usage',
    'SELECT 1');
PREPARE st FROM @s;
EXECUTE st;
DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
           WHERE table_schema = DATABASE() AND table_name = 'insp_template' AND column_name = 'form_style');
SET @s := IF(@c = 0,
    'ALTER TABLE insp_template ADD COLUMN form_style VARCHAR(32) NOT NULL DEFAULT ''STANDARD'' COMMENT ''表单样式：STANDARD标准表单/CHECKLIST检查清单'' AFTER category_code',
    'SELECT 1');
PREPARE st FROM @s;
EXECUTE st;
DEALLOCATE PREPARE st;

SET @i := (SELECT COUNT(*) FROM information_schema.statistics
           WHERE table_schema = DATABASE() AND table_name = 'insp_template' AND index_name = 'idx_insp_template_category');
SET @s := IF(@i = 0,
    'ALTER TABLE insp_template ADD KEY idx_insp_template_category (category_code, status)',
    'SELECT 1');
PREPARE st FROM @s;
EXECUTE st;
DEALLOCATE PREPARE st;

-- ============ 2) insp_plan.overdue_policy 扩为 VARCHAR(32) ============
SET @c := (SELECT COUNT(*) FROM information_schema.columns
           WHERE table_schema = DATABASE() AND table_name = 'insp_plan' AND column_name = 'overdue_policy'
             AND character_maximum_length < 32);
SET @s := IF(@c > 0,
    'ALTER TABLE insp_plan MODIFY COLUMN overdue_policy VARCHAR(32) NOT NULL DEFAULT ''KEEP_OPEN'' COMMENT ''逾期策略：KEEP_OPEN逾期可继续/CANCEL_ON_OVERDUE逾期自动取消''',
    'SELECT 1');
PREPARE st FROM @s;
EXECUTE st;
DEALLOCATE PREPARE st;

-- ============ 3) insp_plan_schedule: interval_unit ============
SET @c := (SELECT COUNT(*) FROM information_schema.columns
           WHERE table_schema = DATABASE() AND table_name = 'insp_plan_schedule' AND column_name = 'interval_unit');
SET @s := IF(@c = 0,
    'ALTER TABLE insp_plan_schedule ADD COLUMN interval_unit VARCHAR(8) NOT NULL DEFAULT ''DAY'' COMMENT ''间隔单位（INTERVAL使用）：DAY天/HOUR小时'' AFTER interval_value',
    'SELECT 1');
PREPARE st FROM @s;
EXECUTE st;
DEALLOCATE PREPARE st;

-- ============ 4) insp_task: idx_insp_task_record ============
SET @i := (SELECT COUNT(*) FROM information_schema.statistics
           WHERE table_schema = DATABASE() AND table_name = 'insp_task' AND index_name = 'idx_insp_task_record');
SET @s := IF(@i = 0,
    'ALTER TABLE insp_task ADD KEY idx_insp_task_record (task_status, submitted_at)',
    'SELECT 1');
PREPARE st FROM @s;
EXECUTE st;
DEALLOCATE PREPARE st;

-- ============ 5) 编号规则 INSP_TEMPLATE_CODE（IS+yyyyMMdd+4 位日流水） ============
INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT 202612212300000108, 'INSP_TEMPLATE_CODE', '巡检标准编码', 'INSP_TEMPLATE_CODE', 1, 100, NULL,
       'DAILY', 'GLOBAL', NULL, 1, 1, 4,
       NULL, 'EXPAND', NULL, NULL, 1, 'IS+yyyyMMdd+4位日流水（如 IS202612210001）',
       'admin', NOW(), 'admin', NOW(), '0'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule r WHERE r.rule_code = 'INSP_TEMPLATE_CODE');

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     format_pattern, segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value,
       x.format_pattern, x.segment_order, 1, x.remark, NOW()
FROM (
    SELECT 202612212300001081 AS id, 'INSP_TEMPLATE_CODE' AS rule_code, 'prefix' AS segment_code, '巡检标准编码前缀' AS segment_name,
           'FIXED' AS segment_type, 'IS' AS segment_value, NULL AS format_pattern, 1 AS segment_order,
           '固定前缀 IS' AS remark
    UNION ALL
    SELECT 202612212300001082, 'INSP_TEMPLATE_CODE', 'date', '巡检标准编码日期', 'DATE', NULL, 'yyyyMMdd', 2, '日期 yyyyMMdd'
    UNION ALL
    SELECT 202612212300001083, 'INSP_TEMPLATE_CODE', 'seq', '巡检标准编码日流水', 'SEQUENCE', NULL, NULL, 3, '4 位日流水号'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id)
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_code = x.segment_code);

-- ============ 后置校验（只读） ============
SELECT table_name, column_name, column_type, is_nullable, column_default
FROM information_schema.columns
WHERE table_schema = DATABASE()
  AND ((table_name = 'insp_template' AND column_name IN ('category_code', 'form_style'))
    OR (table_name = 'insp_plan' AND column_name = 'overdue_policy')
    OR (table_name = 'insp_plan_schedule' AND column_name = 'interval_unit'))
ORDER BY table_name, ordinal_position;

SELECT table_name, index_name, GROUP_CONCAT(column_name ORDER BY seq_in_index) AS cols
FROM information_schema.statistics
WHERE table_schema = DATABASE()
  AND index_name IN ('idx_insp_template_category', 'idx_insp_task_record')
GROUP BY table_name, index_name;

SELECT r.rule_code, r.rule_name, r.reset_type, r.sequence_length, COUNT(s.id) AS segment_cnt
FROM sys_number_rule r
LEFT JOIN sys_number_rule_segment s ON s.rule_id = r.id AND s.enabled = 1
WHERE r.rule_code = 'INSP_TEMPLATE_CODE'
GROUP BY r.rule_code, r.rule_name, r.reset_type, r.sequence_length;
