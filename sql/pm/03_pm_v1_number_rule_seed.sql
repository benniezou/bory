-- ============================================================================
-- 制造业 ERP 项目管理 V1.0 —— 业务编号规则种子（幂等：按 rule_code / segment_code 守卫）
-- 源：BusinessNumberService（sys_number_rule + sys_number_rule_segment）
-- 项目编号复用库内既有 PROJECT 规则（PRJ-yyyyMM-00001），此处不重复创建。
-- 新增 13 条：PREFIX-yyyyMM-00001（MONTHLY / GLOBAL / 5 位流水），片段形状与 PROJECT 一致。
-- ============================================================================

SET @rule_id := (SELECT COALESCE(MAX(id), 0) FROM sys_number_rule);
SET @seg_id := (SELECT COALESCE(MAX(id), 0) FROM sys_number_rule_segment);

-- 项目任务编码 (PM_TASK) → TSK-yyyyMM-00001
INSERT INTO sys_number_rule (id, rule_code, rule_name, business_type, version, priority, condition_config, reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length, sequence_max, overflow_policy, effective_time, expire_time, status, remark, create_by, create_time, update_by, update_time, del_flag)
SELECT @rule_id := @rule_id + 1, 'PM_TASK', '项目任务编码', 'PM_TASK', 1, 100, NULL, 'MONTHLY', 'GLOBAL', NULL, 1, 1, 5, NULL, 'ERROR', NULL, NULL, 1, 'PM V1.0 业务编号规则', 'admin', NOW(), NULL, NOW(), '0'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule WHERE rule_code = 'PM_TASK');
SET @rid := (SELECT id FROM sys_number_rule WHERE rule_code = 'PM_TASK' LIMIT 1);
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S1', '固定前缀', 'FIXED', 'TSK', NULL, NULL, NULL, 1, 1, NULL, NOW()
FROM DUAL WHERE @rid IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @rid AND segment_code = 'S1');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S2', '分隔符', 'SEPARATOR', '-', NULL, NULL, NULL, 2, 1, NULL, NOW()
FROM DUAL WHERE @rid IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @rid AND segment_code = 'S2');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S3', '日期段', 'DATE', NULL, NULL, 'yyyyMM', NULL, 3, 1, NULL, NOW()
FROM DUAL WHERE @rid IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @rid AND segment_code = 'S3');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S4', '分隔符', 'SEPARATOR', '-', NULL, NULL, NULL, 4, 1, NULL, NOW()
FROM DUAL WHERE @rid IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @rid AND segment_code = 'S4');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S9', '流水号', 'SEQUENCE', NULL, NULL, NULL, NULL, 5, 1, NULL, NOW()
FROM DUAL WHERE @rid IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @rid AND segment_code = 'S9');

-- 项目预算编号 (PM_BUDGET) → BUD-yyyyMM-00001
INSERT INTO sys_number_rule (id, rule_code, rule_name, business_type, version, priority, condition_config, reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length, sequence_max, overflow_policy, effective_time, expire_time, status, remark, create_by, create_time, update_by, update_time, del_flag)
SELECT @rule_id := @rule_id + 1, 'PM_BUDGET', '项目预算编号', 'PM_BUDGET', 1, 100, NULL, 'MONTHLY', 'GLOBAL', NULL, 1, 1, 5, NULL, 'ERROR', NULL, NULL, 1, 'PM V1.0 业务编号规则', 'admin', NOW(), NULL, NOW(), '0'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule WHERE rule_code = 'PM_BUDGET');
SET @rid := (SELECT id FROM sys_number_rule WHERE rule_code = 'PM_BUDGET' LIMIT 1);
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S1', '固定前缀', 'FIXED', 'BUD', NULL, NULL, NULL, 1, 1, NULL, NOW()
FROM DUAL WHERE @rid IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @rid AND segment_code = 'S1');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S2', '分隔符', 'SEPARATOR', '-', NULL, NULL, NULL, 2, 1, NULL, NOW()
FROM DUAL WHERE @rid IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @rid AND segment_code = 'S2');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S3', '日期段', 'DATE', NULL, NULL, 'yyyyMM', NULL, 3, 1, NULL, NOW()
FROM DUAL WHERE @rid IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @rid AND segment_code = 'S3');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S4', '分隔符', 'SEPARATOR', '-', NULL, NULL, NULL, 4, 1, NULL, NOW()
FROM DUAL WHERE @rid IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @rid AND segment_code = 'S4');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S9', '流水号', 'SEQUENCE', NULL, NULL, NULL, NULL, 5, 1, NULL, NOW()
FROM DUAL WHERE @rid IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @rid AND segment_code = 'S9');

-- 预算调整编号 (PM_BUDGET_CHANGE) → BCH-yyyyMM-00001
INSERT INTO sys_number_rule (id, rule_code, rule_name, business_type, version, priority, condition_config, reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length, sequence_max, overflow_policy, effective_time, expire_time, status, remark, create_by, create_time, update_by, update_time, del_flag)
SELECT @rule_id := @rule_id + 1, 'PM_BUDGET_CHANGE', '预算调整编号', 'PM_BUDGET_CHANGE', 1, 100, NULL, 'MONTHLY', 'GLOBAL', NULL, 1, 1, 5, NULL, 'ERROR', NULL, NULL, 1, 'PM V1.0 业务编号规则', 'admin', NOW(), NULL, NOW(), '0'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule WHERE rule_code = 'PM_BUDGET_CHANGE');
SET @rid := (SELECT id FROM sys_number_rule WHERE rule_code = 'PM_BUDGET_CHANGE' LIMIT 1);
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S1', '固定前缀', 'FIXED', 'BCH', NULL, NULL, NULL, 1, 1, NULL, NOW()
FROM DUAL WHERE @rid IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @rid AND segment_code = 'S1');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S2', '分隔符', 'SEPARATOR', '-', NULL, NULL, NULL, 2, 1, NULL, NOW()
FROM DUAL WHERE @rid IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @rid AND segment_code = 'S2');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S3', '日期段', 'DATE', NULL, NULL, 'yyyyMM', NULL, 3, 1, NULL, NOW()
FROM DUAL WHERE @rid IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @rid AND segment_code = 'S3');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S4', '分隔符', 'SEPARATOR', '-', NULL, NULL, NULL, 4, 1, NULL, NOW()
FROM DUAL WHERE @rid IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @rid AND segment_code = 'S4');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S9', '流水号', 'SEQUENCE', NULL, NULL, NULL, NULL, 5, 1, NULL, NOW()
FROM DUAL WHERE @rid IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @rid AND segment_code = 'S9');

-- 项目成本编号 (PM_COST) → CST-yyyyMM-00001
INSERT INTO sys_number_rule (id, rule_code, rule_name, business_type, version, priority, condition_config, reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length, sequence_max, overflow_policy, effective_time, expire_time, status, remark, create_by, create_time, update_by, update_time, del_flag)
SELECT @rule_id := @rule_id + 1, 'PM_COST', '项目成本编号', 'PM_COST', 1, 100, NULL, 'MONTHLY', 'GLOBAL', NULL, 1, 1, 5, NULL, 'ERROR', NULL, NULL, 1, 'PM V1.0 业务编号规则', 'admin', NOW(), NULL, NOW(), '0'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule WHERE rule_code = 'PM_COST');
SET @rid := (SELECT id FROM sys_number_rule WHERE rule_code = 'PM_COST' LIMIT 1);
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S1', '固定前缀', 'FIXED', 'CST', NULL, NULL, NULL, 1, 1, NULL, NOW()
FROM DUAL WHERE @rid IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @rid AND segment_code = 'S1');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S2', '分隔符', 'SEPARATOR', '-', NULL, NULL, NULL, 2, 1, NULL, NOW()
FROM DUAL WHERE @rid IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @rid AND segment_code = 'S2');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S3', '日期段', 'DATE', NULL, NULL, 'yyyyMM', NULL, 3, 1, NULL, NOW()
FROM DUAL WHERE @rid IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @rid AND segment_code = 'S3');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S4', '分隔符', 'SEPARATOR', '-', NULL, NULL, NULL, 4, 1, NULL, NOW()
FROM DUAL WHERE @rid IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @rid AND segment_code = 'S4');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S9', '流水号', 'SEQUENCE', NULL, NULL, NULL, NULL, 5, 1, NULL, NOW()
FROM DUAL WHERE @rid IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @rid AND segment_code = 'S9');

-- 项目变更编号 (PM_CHANGE) → CHG-yyyyMM-00001
INSERT INTO sys_number_rule (id, rule_code, rule_name, business_type, version, priority, condition_config, reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length, sequence_max, overflow_policy, effective_time, expire_time, status, remark, create_by, create_time, update_by, update_time, del_flag)
SELECT @rule_id := @rule_id + 1, 'PM_CHANGE', '项目变更编号', 'PM_CHANGE', 1, 100, NULL, 'MONTHLY', 'GLOBAL', NULL, 1, 1, 5, NULL, 'ERROR', NULL, NULL, 1, 'PM V1.0 业务编号规则', 'admin', NOW(), NULL, NOW(), '0'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule WHERE rule_code = 'PM_CHANGE');
SET @rid := (SELECT id FROM sys_number_rule WHERE rule_code = 'PM_CHANGE' LIMIT 1);
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S1', '固定前缀', 'FIXED', 'CHG', NULL, NULL, NULL, 1, 1, NULL, NOW()
FROM DUAL WHERE @rid IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @rid AND segment_code = 'S1');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S2', '分隔符', 'SEPARATOR', '-', NULL, NULL, NULL, 2, 1, NULL, NOW()
FROM DUAL WHERE @rid IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @rid AND segment_code = 'S2');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S3', '日期段', 'DATE', NULL, NULL, 'yyyyMM', NULL, 3, 1, NULL, NOW()
FROM DUAL WHERE @rid IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @rid AND segment_code = 'S3');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S4', '分隔符', 'SEPARATOR', '-', NULL, NULL, NULL, 4, 1, NULL, NOW()
FROM DUAL WHERE @rid IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @rid AND segment_code = 'S4');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S9', '流水号', 'SEQUENCE', NULL, NULL, NULL, NULL, 5, 1, NULL, NOW()
FROM DUAL WHERE @rid IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @rid AND segment_code = 'S9');

-- 项目交付物编号 (PM_DELIVERABLE) → DLV-yyyyMM-00001
INSERT INTO sys_number_rule (id, rule_code, rule_name, business_type, version, priority, condition_config, reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length, sequence_max, overflow_policy, effective_time, expire_time, status, remark, create_by, create_time, update_by, update_time, del_flag)
SELECT @rule_id := @rule_id + 1, 'PM_DELIVERABLE', '项目交付物编号', 'PM_DELIVERABLE', 1, 100, NULL, 'MONTHLY', 'GLOBAL', NULL, 1, 1, 5, NULL, 'ERROR', NULL, NULL, 1, 'PM V1.0 业务编号规则', 'admin', NOW(), NULL, NOW(), '0'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule WHERE rule_code = 'PM_DELIVERABLE');
SET @rid := (SELECT id FROM sys_number_rule WHERE rule_code = 'PM_DELIVERABLE' LIMIT 1);
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S1', '固定前缀', 'FIXED', 'DLV', NULL, NULL, NULL, 1, 1, NULL, NOW()
FROM DUAL WHERE @rid IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @rid AND segment_code = 'S1');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S2', '分隔符', 'SEPARATOR', '-', NULL, NULL, NULL, 2, 1, NULL, NOW()
FROM DUAL WHERE @rid IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @rid AND segment_code = 'S2');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S3', '日期段', 'DATE', NULL, NULL, 'yyyyMM', NULL, 3, 1, NULL, NOW()
FROM DUAL WHERE @rid IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @rid AND segment_code = 'S3');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S4', '分隔符', 'SEPARATOR', '-', NULL, NULL, NULL, 4, 1, NULL, NOW()
FROM DUAL WHERE @rid IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @rid AND segment_code = 'S4');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S9', '流水号', 'SEQUENCE', NULL, NULL, NULL, NULL, 5, 1, NULL, NOW()
FROM DUAL WHERE @rid IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @rid AND segment_code = 'S9');

-- 项目问题编号 (PM_ISSUE) → ISS-yyyyMM-00001
INSERT INTO sys_number_rule (id, rule_code, rule_name, business_type, version, priority, condition_config, reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length, sequence_max, overflow_policy, effective_time, expire_time, status, remark, create_by, create_time, update_by, update_time, del_flag)
SELECT @rule_id := @rule_id + 1, 'PM_ISSUE', '项目问题编号', 'PM_ISSUE', 1, 100, NULL, 'MONTHLY', 'GLOBAL', NULL, 1, 1, 5, NULL, 'ERROR', NULL, NULL, 1, 'PM V1.0 业务编号规则', 'admin', NOW(), NULL, NOW(), '0'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule WHERE rule_code = 'PM_ISSUE');
SET @rid := (SELECT id FROM sys_number_rule WHERE rule_code = 'PM_ISSUE' LIMIT 1);
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S1', '固定前缀', 'FIXED', 'ISS', NULL, NULL, NULL, 1, 1, NULL, NOW()
FROM DUAL WHERE @rid IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @rid AND segment_code = 'S1');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S2', '分隔符', 'SEPARATOR', '-', NULL, NULL, NULL, 2, 1, NULL, NOW()
FROM DUAL WHERE @rid IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @rid AND segment_code = 'S2');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S3', '日期段', 'DATE', NULL, NULL, 'yyyyMM', NULL, 3, 1, NULL, NOW()
FROM DUAL WHERE @rid IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @rid AND segment_code = 'S3');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S4', '分隔符', 'SEPARATOR', '-', NULL, NULL, NULL, 4, 1, NULL, NOW()
FROM DUAL WHERE @rid IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @rid AND segment_code = 'S4');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S9', '流水号', 'SEQUENCE', NULL, NULL, NULL, NULL, 5, 1, NULL, NOW()
FROM DUAL WHERE @rid IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @rid AND segment_code = 'S9');

-- 项目里程碑编码 (PM_MILESTONE) → MS-yyyyMM-00001
INSERT INTO sys_number_rule (id, rule_code, rule_name, business_type, version, priority, condition_config, reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length, sequence_max, overflow_policy, effective_time, expire_time, status, remark, create_by, create_time, update_by, update_time, del_flag)
SELECT @rule_id := @rule_id + 1, 'PM_MILESTONE', '项目里程碑编码', 'PM_MILESTONE', 1, 100, NULL, 'MONTHLY', 'GLOBAL', NULL, 1, 1, 5, NULL, 'ERROR', NULL, NULL, 1, 'PM V1.0 业务编号规则', 'admin', NOW(), NULL, NOW(), '0'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule WHERE rule_code = 'PM_MILESTONE');
SET @rid := (SELECT id FROM sys_number_rule WHERE rule_code = 'PM_MILESTONE' LIMIT 1);
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S1', '固定前缀', 'FIXED', 'MS', NULL, NULL, NULL, 1, 1, NULL, NOW()
FROM DUAL WHERE @rid IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @rid AND segment_code = 'S1');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S2', '分隔符', 'SEPARATOR', '-', NULL, NULL, NULL, 2, 1, NULL, NOW()
FROM DUAL WHERE @rid IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @rid AND segment_code = 'S2');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S3', '日期段', 'DATE', NULL, NULL, 'yyyyMM', NULL, 3, 1, NULL, NOW()
FROM DUAL WHERE @rid IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @rid AND segment_code = 'S3');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S4', '分隔符', 'SEPARATOR', '-', NULL, NULL, NULL, 4, 1, NULL, NOW()
FROM DUAL WHERE @rid IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @rid AND segment_code = 'S4');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S9', '流水号', 'SEQUENCE', NULL, NULL, NULL, NULL, 5, 1, NULL, NOW()
FROM DUAL WHERE @rid IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @rid AND segment_code = 'S9');

-- 项目阶段编码 (PM_PHASE) → PH-yyyyMM-00001
INSERT INTO sys_number_rule (id, rule_code, rule_name, business_type, version, priority, condition_config, reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length, sequence_max, overflow_policy, effective_time, expire_time, status, remark, create_by, create_time, update_by, update_time, del_flag)
SELECT @rule_id := @rule_id + 1, 'PM_PHASE', '项目阶段编码', 'PM_PHASE', 1, 100, NULL, 'MONTHLY', 'GLOBAL', NULL, 1, 1, 5, NULL, 'ERROR', NULL, NULL, 1, 'PM V1.0 业务编号规则', 'admin', NOW(), NULL, NOW(), '0'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule WHERE rule_code = 'PM_PHASE');
SET @rid := (SELECT id FROM sys_number_rule WHERE rule_code = 'PM_PHASE' LIMIT 1);
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S1', '固定前缀', 'FIXED', 'PH', NULL, NULL, NULL, 1, 1, NULL, NOW()
FROM DUAL WHERE @rid IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @rid AND segment_code = 'S1');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S2', '分隔符', 'SEPARATOR', '-', NULL, NULL, NULL, 2, 1, NULL, NOW()
FROM DUAL WHERE @rid IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @rid AND segment_code = 'S2');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S3', '日期段', 'DATE', NULL, NULL, 'yyyyMM', NULL, 3, 1, NULL, NOW()
FROM DUAL WHERE @rid IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @rid AND segment_code = 'S3');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S4', '分隔符', 'SEPARATOR', '-', NULL, NULL, NULL, 4, 1, NULL, NOW()
FROM DUAL WHERE @rid IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @rid AND segment_code = 'S4');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S9', '流水号', 'SEQUENCE', NULL, NULL, NULL, NULL, 5, 1, NULL, NOW()
FROM DUAL WHERE @rid IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @rid AND segment_code = 'S9');

-- 样品试制编号 (PM_PROTOTYPE) → PRT-yyyyMM-00001
INSERT INTO sys_number_rule (id, rule_code, rule_name, business_type, version, priority, condition_config, reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length, sequence_max, overflow_policy, effective_time, expire_time, status, remark, create_by, create_time, update_by, update_time, del_flag)
SELECT @rule_id := @rule_id + 1, 'PM_PROTOTYPE', '样品试制编号', 'PM_PROTOTYPE', 1, 100, NULL, 'MONTHLY', 'GLOBAL', NULL, 1, 1, 5, NULL, 'ERROR', NULL, NULL, 1, 'PM V1.0 业务编号规则', 'admin', NOW(), NULL, NOW(), '0'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule WHERE rule_code = 'PM_PROTOTYPE');
SET @rid := (SELECT id FROM sys_number_rule WHERE rule_code = 'PM_PROTOTYPE' LIMIT 1);
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S1', '固定前缀', 'FIXED', 'PRT', NULL, NULL, NULL, 1, 1, NULL, NOW()
FROM DUAL WHERE @rid IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @rid AND segment_code = 'S1');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S2', '分隔符', 'SEPARATOR', '-', NULL, NULL, NULL, 2, 1, NULL, NOW()
FROM DUAL WHERE @rid IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @rid AND segment_code = 'S2');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S3', '日期段', 'DATE', NULL, NULL, 'yyyyMM', NULL, 3, 1, NULL, NOW()
FROM DUAL WHERE @rid IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @rid AND segment_code = 'S3');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S4', '分隔符', 'SEPARATOR', '-', NULL, NULL, NULL, 4, 1, NULL, NOW()
FROM DUAL WHERE @rid IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @rid AND segment_code = 'S4');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S9', '流水号', 'SEQUENCE', NULL, NULL, NULL, NULL, 5, 1, NULL, NOW()
FROM DUAL WHERE @rid IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @rid AND segment_code = 'S9');

-- 项目需求编号 (PM_REQUIREMENT) → REQ-yyyyMM-00001
INSERT INTO sys_number_rule (id, rule_code, rule_name, business_type, version, priority, condition_config, reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length, sequence_max, overflow_policy, effective_time, expire_time, status, remark, create_by, create_time, update_by, update_time, del_flag)
SELECT @rule_id := @rule_id + 1, 'PM_REQUIREMENT', '项目需求编号', 'PM_REQUIREMENT', 1, 100, NULL, 'MONTHLY', 'GLOBAL', NULL, 1, 1, 5, NULL, 'ERROR', NULL, NULL, 1, 'PM V1.0 业务编号规则', 'admin', NOW(), NULL, NOW(), '0'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule WHERE rule_code = 'PM_REQUIREMENT');
SET @rid := (SELECT id FROM sys_number_rule WHERE rule_code = 'PM_REQUIREMENT' LIMIT 1);
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S1', '固定前缀', 'FIXED', 'REQ', NULL, NULL, NULL, 1, 1, NULL, NOW()
FROM DUAL WHERE @rid IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @rid AND segment_code = 'S1');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S2', '分隔符', 'SEPARATOR', '-', NULL, NULL, NULL, 2, 1, NULL, NOW()
FROM DUAL WHERE @rid IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @rid AND segment_code = 'S2');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S3', '日期段', 'DATE', NULL, NULL, 'yyyyMM', NULL, 3, 1, NULL, NOW()
FROM DUAL WHERE @rid IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @rid AND segment_code = 'S3');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S4', '分隔符', 'SEPARATOR', '-', NULL, NULL, NULL, 4, 1, NULL, NOW()
FROM DUAL WHERE @rid IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @rid AND segment_code = 'S4');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S9', '流水号', 'SEQUENCE', NULL, NULL, NULL, NULL, 5, 1, NULL, NOW()
FROM DUAL WHERE @rid IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @rid AND segment_code = 'S9');

-- 项目结项编号 (PM_CLOSURE) → CLS-yyyyMM-00001
INSERT INTO sys_number_rule (id, rule_code, rule_name, business_type, version, priority, condition_config, reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length, sequence_max, overflow_policy, effective_time, expire_time, status, remark, create_by, create_time, update_by, update_time, del_flag)
SELECT @rule_id := @rule_id + 1, 'PM_CLOSURE', '项目结项编号', 'PM_CLOSURE', 1, 100, NULL, 'MONTHLY', 'GLOBAL', NULL, 1, 1, 5, NULL, 'ERROR', NULL, NULL, 1, 'PM V1.0 业务编号规则', 'admin', NOW(), NULL, NOW(), '0'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule WHERE rule_code = 'PM_CLOSURE');
SET @rid := (SELECT id FROM sys_number_rule WHERE rule_code = 'PM_CLOSURE' LIMIT 1);
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S1', '固定前缀', 'FIXED', 'CLS', NULL, NULL, NULL, 1, 1, NULL, NOW()
FROM DUAL WHERE @rid IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @rid AND segment_code = 'S1');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S2', '分隔符', 'SEPARATOR', '-', NULL, NULL, NULL, 2, 1, NULL, NOW()
FROM DUAL WHERE @rid IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @rid AND segment_code = 'S2');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S3', '日期段', 'DATE', NULL, NULL, 'yyyyMM', NULL, 3, 1, NULL, NOW()
FROM DUAL WHERE @rid IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @rid AND segment_code = 'S3');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S4', '分隔符', 'SEPARATOR', '-', NULL, NULL, NULL, 4, 1, NULL, NOW()
FROM DUAL WHERE @rid IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @rid AND segment_code = 'S4');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S9', '流水号', 'SEQUENCE', NULL, NULL, NULL, NULL, 5, 1, NULL, NOW()
FROM DUAL WHERE @rid IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @rid AND segment_code = 'S9');

-- 阶段评审编号 (PM_REVIEW) → REV-yyyyMM-00001
INSERT INTO sys_number_rule (id, rule_code, rule_name, business_type, version, priority, condition_config, reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length, sequence_max, overflow_policy, effective_time, expire_time, status, remark, create_by, create_time, update_by, update_time, del_flag)
SELECT @rule_id := @rule_id + 1, 'PM_REVIEW', '阶段评审编号', 'PM_REVIEW', 1, 100, NULL, 'MONTHLY', 'GLOBAL', NULL, 1, 1, 5, NULL, 'ERROR', NULL, NULL, 1, 'PM V1.0 业务编号规则', 'admin', NOW(), NULL, NOW(), '0'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule WHERE rule_code = 'PM_REVIEW');
SET @rid := (SELECT id FROM sys_number_rule WHERE rule_code = 'PM_REVIEW' LIMIT 1);
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S1', '固定前缀', 'FIXED', 'REV', NULL, NULL, NULL, 1, 1, NULL, NOW()
FROM DUAL WHERE @rid IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @rid AND segment_code = 'S1');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S2', '分隔符', 'SEPARATOR', '-', NULL, NULL, NULL, 2, 1, NULL, NOW()
FROM DUAL WHERE @rid IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @rid AND segment_code = 'S2');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S3', '日期段', 'DATE', NULL, NULL, 'yyyyMM', NULL, 3, 1, NULL, NOW()
FROM DUAL WHERE @rid IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @rid AND segment_code = 'S3');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S4', '分隔符', 'SEPARATOR', '-', NULL, NULL, NULL, 4, 1, NULL, NOW()
FROM DUAL WHERE @rid IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @rid AND segment_code = 'S4');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S9', '流水号', 'SEQUENCE', NULL, NULL, NULL, NULL, 5, 1, NULL, NOW()
FROM DUAL WHERE @rid IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @rid AND segment_code = 'S9');
