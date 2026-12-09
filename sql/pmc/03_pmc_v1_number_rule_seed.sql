-- ============================================================================
-- 制造业 ERP PMC 生产计划管理中心 V1.0 —— 业务编号规则种子
-- 两套引擎并存，本文件按引擎分节各写一份（先例见 sql/ams_baseline/05_number_rule_asset.sql）：
--   § 现行引擎 sys_code_rule / sys_code_sequence —— IBusinessCodeService.generate() 读取
--     （PMC 全部业务代码走这一套：需求单/MPS/排程/齐套/预警/变更发号）
--   § 备用引擎 sys_number_rule / sys_number_rule_segment —— IBusinessNumberService.generate() 读取
--     （为后续按条件/版本化发号预留，形状与库内既有规则一致）
-- 幂等键：sys_code_rule 用 uk_code_rule(rule_code)；sys_number_rule 用 uk_rule_version(rule_code, version)
--         sys_number_rule_segment 用 (rule_id, segment_code)，rule_id 由上一条规则定位，不依赖开发库主键值
-- 主键 id 非自增，沿用固定值（仅作标识，无语义）；不导入 sys_code_sequence / sys_number_sequence，
-- 那是已消耗的水位计数，属业务数据。
-- 新增 6 条：需求单 / MPS 计划 / 排程计划 / 齐套检查单 / 预警单 / 变更单，格式统一 PREFIX-yyyyMM-00001。
-- ============================================================================

-- § 现行引擎：sys_code_rule（6 条）
INSERT INTO sys_code_rule (id, rule_code, rule_name, prefix, date_format, sequence_length, reset_type, status)
SELECT 1000000000000000101, 'PMC_DEMAND', 'PMC需求单号', 'DEM', 'yyyyMM', 5, 'MONTH', '0'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_code_rule WHERE rule_code = 'PMC_DEMAND');
INSERT INTO sys_code_rule (id, rule_code, rule_name, prefix, date_format, sequence_length, reset_type, status)
SELECT 1000000000000000102, 'PMC_MPS_PLAN', 'PMC主生产计划号', 'MPS', 'yyyyMM', 5, 'MONTH', '0'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_code_rule WHERE rule_code = 'PMC_MPS_PLAN');
INSERT INTO sys_code_rule (id, rule_code, rule_name, prefix, date_format, sequence_length, reset_type, status)
SELECT 1000000000000000103, 'PMC_SCHEDULE_PLAN', 'PMC排程计划号', 'SCH', 'yyyyMM', 5, 'MONTH', '0'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_code_rule WHERE rule_code = 'PMC_SCHEDULE_PLAN');
INSERT INTO sys_code_rule (id, rule_code, rule_name, prefix, date_format, sequence_length, reset_type, status)
SELECT 1000000000000000104, 'PMC_KIT_CHECK', 'PMC齐套检查单号', 'KIT', 'yyyyMM', 5, 'MONTH', '0'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_code_rule WHERE rule_code = 'PMC_KIT_CHECK');
INSERT INTO sys_code_rule (id, rule_code, rule_name, prefix, date_format, sequence_length, reset_type, status)
SELECT 1000000000000000105, 'PMC_ALERT', 'PMC预警单号', 'ALT', 'yyyyMM', 5, 'MONTH', '0'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_code_rule WHERE rule_code = 'PMC_ALERT');
INSERT INTO sys_code_rule (id, rule_code, rule_name, prefix, date_format, sequence_length, reset_type, status)
SELECT 1000000000000000106, 'PMC_CHANGE', 'PMC计划变更单号', 'CHG', 'yyyyMM', 5, 'MONTH', '0'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_code_rule WHERE rule_code = 'PMC_CHANGE');

-- § 备用引擎：sys_number_rule + sys_number_rule_segment（6 条，PREFIX/DATE(yyyyMM)/SEQUENCE 5 位，MONTHLY / GLOBAL）
SET @rule_id := (SELECT COALESCE(MAX(id), 0) FROM sys_number_rule);
SET @seg_id := (SELECT COALESCE(MAX(id), 0) FROM sys_number_rule_segment);

-- 需求单号 (PMC_DEMAND) → DEM-yyyyMM-00001
INSERT INTO sys_number_rule (id, rule_code, rule_name, business_type, version, priority, condition_config, reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length, sequence_max, overflow_policy, effective_time, expire_time, status, remark, create_by, create_time, update_by, update_time, del_flag)
SELECT @rule_id := @rule_id + 1, 'PMC_DEMAND', 'PMC需求单号', 'PMC_DEMAND', 1, 100, NULL, 'MONTHLY', 'GLOBAL', NULL, 1, 1, 5, NULL, 'ERROR', NULL, NULL, 1, 'PMC V1.0 业务编号规则', 'admin', NOW(), NULL, NOW(), '0'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule WHERE rule_code = 'PMC_DEMAND');
SET @rid := (SELECT id FROM sys_number_rule WHERE rule_code = 'PMC_DEMAND' LIMIT 1);
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S1', '固定前缀', 'FIXED', 'DEM', NULL, NULL, NULL, 1, 1, NULL, NOW()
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

-- MPS 计划号 (PMC_MPS_PLAN) → MPS-yyyyMM-00001
INSERT INTO sys_number_rule (id, rule_code, rule_name, business_type, version, priority, condition_config, reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length, sequence_max, overflow_policy, effective_time, expire_time, status, remark, create_by, create_time, update_by, update_time, del_flag)
SELECT @rule_id := @rule_id + 1, 'PMC_MPS_PLAN', 'PMC主生产计划号', 'PMC_MPS_PLAN', 1, 100, NULL, 'MONTHLY', 'GLOBAL', NULL, 1, 1, 5, NULL, 'ERROR', NULL, NULL, 1, 'PMC V1.0 业务编号规则', 'admin', NOW(), NULL, NOW(), '0'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule WHERE rule_code = 'PMC_MPS_PLAN');
SET @rid := (SELECT id FROM sys_number_rule WHERE rule_code = 'PMC_MPS_PLAN' LIMIT 1);
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S1', '固定前缀', 'FIXED', 'MPS', NULL, NULL, NULL, 1, 1, NULL, NOW()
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

-- 排程计划号 (PMC_SCHEDULE_PLAN) → SCH-yyyyMM-00001
INSERT INTO sys_number_rule (id, rule_code, rule_name, business_type, version, priority, condition_config, reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length, sequence_max, overflow_policy, effective_time, expire_time, status, remark, create_by, create_time, update_by, update_time, del_flag)
SELECT @rule_id := @rule_id + 1, 'PMC_SCHEDULE_PLAN', 'PMC排程计划号', 'PMC_SCHEDULE_PLAN', 1, 100, NULL, 'MONTHLY', 'GLOBAL', NULL, 1, 1, 5, NULL, 'ERROR', NULL, NULL, 1, 'PMC V1.0 业务编号规则', 'admin', NOW(), NULL, NOW(), '0'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule WHERE rule_code = 'PMC_SCHEDULE_PLAN');
SET @rid := (SELECT id FROM sys_number_rule WHERE rule_code = 'PMC_SCHEDULE_PLAN' LIMIT 1);
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S1', '固定前缀', 'FIXED', 'SCH', NULL, NULL, NULL, 1, 1, NULL, NOW()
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

-- 齐套检查单号 (PMC_KIT_CHECK) → KIT-yyyyMM-00001
INSERT INTO sys_number_rule (id, rule_code, rule_name, business_type, version, priority, condition_config, reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length, sequence_max, overflow_policy, effective_time, expire_time, status, remark, create_by, create_time, update_by, update_time, del_flag)
SELECT @rule_id := @rule_id + 1, 'PMC_KIT_CHECK', 'PMC齐套检查单号', 'PMC_KIT_CHECK', 1, 100, NULL, 'MONTHLY', 'GLOBAL', NULL, 1, 1, 5, NULL, 'ERROR', NULL, NULL, 1, 'PMC V1.0 业务编号规则', 'admin', NOW(), NULL, NOW(), '0'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule WHERE rule_code = 'PMC_KIT_CHECK');
SET @rid := (SELECT id FROM sys_number_rule WHERE rule_code = 'PMC_KIT_CHECK' LIMIT 1);
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S1', '固定前缀', 'FIXED', 'KIT', NULL, NULL, NULL, 1, 1, NULL, NOW()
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

-- 预警单号 (PMC_ALERT) → ALT-yyyyMM-00001
INSERT INTO sys_number_rule (id, rule_code, rule_name, business_type, version, priority, condition_config, reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length, sequence_max, overflow_policy, effective_time, expire_time, status, remark, create_by, create_time, update_by, update_time, del_flag)
SELECT @rule_id := @rule_id + 1, 'PMC_ALERT', 'PMC预警单号', 'PMC_ALERT', 1, 100, NULL, 'MONTHLY', 'GLOBAL', NULL, 1, 1, 5, NULL, 'ERROR', NULL, NULL, 1, 'PMC V1.0 业务编号规则', 'admin', NOW(), NULL, NOW(), '0'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule WHERE rule_code = 'PMC_ALERT');
SET @rid := (SELECT id FROM sys_number_rule WHERE rule_code = 'PMC_ALERT' LIMIT 1);
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT @seg_id := @seg_id + 1, @rid, 'S1', '固定前缀', 'FIXED', 'ALT', NULL, NULL, NULL, 1, 1, NULL, NOW()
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

-- 变更单号 (PMC_CHANGE) → CHG-yyyyMM-00001
INSERT INTO sys_number_rule (id, rule_code, rule_name, business_type, version, priority, condition_config, reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length, sequence_max, overflow_policy, effective_time, expire_time, status, remark, create_by, create_time, update_by, update_time, del_flag)
SELECT @rule_id := @rule_id + 1, 'PMC_CHANGE', 'PMC计划变更单号', 'PMC_CHANGE', 1, 100, NULL, 'MONTHLY', 'GLOBAL', NULL, 1, 1, 5, NULL, 'ERROR', NULL, NULL, 1, 'PMC V1.0 业务编号规则', 'admin', NOW(), NULL, NOW(), '0'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule WHERE rule_code = 'PMC_CHANGE');
SET @rid := (SELECT id FROM sys_number_rule WHERE rule_code = 'PMC_CHANGE' LIMIT 1);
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
