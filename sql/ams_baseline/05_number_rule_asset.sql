-- ============================================================================
-- 资产域编号规则基线：两套引擎并存，本文件按引擎分节各写一份
--   § 现行引擎 sys_code_rule / sys_code_sequence —— IBusinessCodeService.generate() 读取
--   § 备用引擎 sys_number_rule / sys_number_rule_segment —— IBusinessNumberService.generate() 读取
-- 幂等键：sys_code_rule 用 uk_code_rule(rule_code)；sys_number_rule 用 uk_rule_version(rule_code, version)
--         sys_number_rule_segment 用 (rule_id, segment_code)，rule_id 由上一条规则定位，不依赖开发库主键值
-- 主键 id 非自增，沿用开发库值（仅作为标识，无语义）
-- 不导入 sys_code_sequence / sys_number_sequence：那是已消耗的水位计数，属业务数据
-- ============================================================================

-- § 现行引擎：sys_code_rule（13 条）
INSERT INTO sys_code_rule (id, rule_code, rule_name, prefix, date_format, sequence_length, reset_type, status)
SELECT 1000000000000000033, 'ASSET_CAPITALIZATION', '待转固单号', 'CAP', 'yyyyMMdd', 4, 'DAY', '0'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_code_rule WHERE rule_code = 'ASSET_CAPITALIZATION');
INSERT INTO sys_code_rule (id, rule_code, rule_name, prefix, date_format, sequence_length, reset_type, status)
SELECT 1000000000000000028, 'ASSET_CHANGE', '资产变更单号', 'CHG', 'yyyyMMdd', 4, 'DAY', '0'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_code_rule WHERE rule_code = 'ASSET_CHANGE');
INSERT INTO sys_code_rule (id, rule_code, rule_name, prefix, date_format, sequence_length, reset_type, status)
SELECT 1000000000000000031, 'ASSET_DEPRECIATION', '资产折旧批次号', 'DEP', 'yyyyMM', 4, 'MONTH', '0'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_code_rule WHERE rule_code = 'ASSET_DEPRECIATION');
INSERT INTO sys_code_rule (id, rule_code, rule_name, prefix, date_format, sequence_length, reset_type, status)
SELECT 1000000000000000027, 'ASSET_INFO', '资产编号', 'Z', 'yyyyMM', 4, 'DAY', '0'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_code_rule WHERE rule_code = 'ASSET_INFO');
INSERT INTO sys_code_rule (id, rule_code, rule_name, prefix, date_format, sequence_length, reset_type, status)
SELECT 1000000000000000029, 'ASSET_INSPECTION', '资产点检记录号', 'INS', 'yyyyMMdd', 4, 'DAY', '0'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_code_rule WHERE rule_code = 'ASSET_INSPECTION');
INSERT INTO sys_code_rule (id, rule_code, rule_name, prefix, date_format, sequence_length, reset_type, status)
SELECT 1000000000000000030, 'ASSET_REPAIR', '资产维修工单号', 'REP', 'yyyyMMdd', 4, 'DAY', '0'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_code_rule WHERE rule_code = 'ASSET_REPAIR');
INSERT INTO sys_code_rule (id, rule_code, rule_name, prefix, date_format, sequence_length, reset_type, status)
SELECT 1000000000000000032, 'ASSET_SCRAP', '资产报废单号', 'SCR', 'yyyyMMdd', 4, 'DAY', '0'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_code_rule WHERE rule_code = 'ASSET_SCRAP');
INSERT INTO sys_code_rule (id, rule_code, rule_name, prefix, date_format, sequence_length, reset_type, status)
SELECT 102195224448600138, 'ASSET_TRANSFER', '资产流转单号', 'TR', 'yyyyMMdd', 4, 'DAY', '0'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_code_rule WHERE rule_code = 'ASSET_TRANSFER');
INSERT INTO sys_code_rule (id, rule_code, rule_name, prefix, date_format, sequence_length, reset_type, status)
SELECT 1000000000000000005, 'EQUIPMENT', '设备', 'EQP', 'yyyyMM', 5, 'MONTH', '0'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_code_rule WHERE rule_code = 'EQUIPMENT');
INSERT INTO sys_code_rule (id, rule_code, rule_name, prefix, date_format, sequence_length, reset_type, status)
SELECT 1000000000000000044, 'MOLD_MAINT_ORDER', '模具保养工单', 'MW', 'yyyyMM', 5, 'MONTH', '0'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_code_rule WHERE rule_code = 'MOLD_MAINT_ORDER');
INSERT INTO sys_code_rule (id, rule_code, rule_name, prefix, date_format, sequence_length, reset_type, status)
SELECT 1000000000000000043, 'MOLD_MAINT_PLAN', '模具保养计划', 'MP', 'yyyyMM', 5, 'MONTH', '0'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_code_rule WHERE rule_code = 'MOLD_MAINT_PLAN');
INSERT INTO sys_code_rule (id, rule_code, rule_name, prefix, date_format, sequence_length, reset_type, status)
SELECT 1000000000000000045, 'MOLD_REPAIR', '模具维修单', 'MR', 'yyyyMM', 5, 'MONTH', '0'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_code_rule WHERE rule_code = 'MOLD_REPAIR');
INSERT INTO sys_code_rule (id, rule_code, rule_name, prefix, date_format, sequence_length, reset_type, status)
SELECT 1000000000000000042, 'MOLD_USAGE', '模具使用单', 'MU', 'yyyyMM', 5, 'MONTH', '0'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_code_rule WHERE rule_code = 'MOLD_USAGE');

-- § 备用引擎：sys_number_rule（16 条，含 ASSET_INFO v1/v2 双版本）
INSERT INTO sys_number_rule (id, rule_code, rule_name, business_type, version, priority, condition_config, reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length, sequence_max, overflow_policy, effective_time, expire_time, status, remark, create_by, create_time, del_flag)
SELECT 102195224448598764, 'ASSET_CAPITALIZATION', '待转固单号', 'ASSET_CAPITALIZATION', 1, 100, NULL, 'DAILY', 'GLOBAL', NULL, 1, 1, 4, NULL, 'ERROR', NULL, NULL, 1, '由 sys_code_rule 迁移生成 V1（格式与旧引擎一致）', 'admin', NOW(), '0'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule WHERE rule_code = 'ASSET_CAPITALIZATION' AND version = 1);
INSERT INTO sys_number_rule (id, rule_code, rule_name, business_type, version, priority, condition_config, reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length, sequence_max, overflow_policy, effective_time, expire_time, status, remark, create_by, create_time, del_flag)
SELECT 102195224448598759, 'ASSET_CHANGE', '资产变更单号', 'ASSET_CHANGE', 1, 100, NULL, 'DAILY', 'GLOBAL', NULL, 1, 1, 4, NULL, 'ERROR', NULL, NULL, 1, '由 sys_code_rule 迁移生成 V1（格式与旧引擎一致）', 'admin', NOW(), '0'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule WHERE rule_code = 'ASSET_CHANGE' AND version = 1);
INSERT INTO sys_number_rule (id, rule_code, rule_name, business_type, version, priority, condition_config, reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length, sequence_max, overflow_policy, effective_time, expire_time, status, remark, create_by, create_time, del_flag)
SELECT 102195224448598762, 'ASSET_DEPRECIATION', '资产折旧批次号', 'ASSET_DEPRECIATION', 1, 100, NULL, 'MONTHLY', 'GLOBAL', NULL, 1, 1, 4, NULL, 'ERROR', NULL, NULL, 1, '由 sys_code_rule 迁移生成 V1（格式与旧引擎一致）', 'admin', NOW(), '0'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule WHERE rule_code = 'ASSET_DEPRECIATION' AND version = 1);
INSERT INTO sys_number_rule (id, rule_code, rule_name, business_type, version, priority, condition_config, reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length, sequence_max, overflow_policy, effective_time, expire_time, status, remark, create_by, create_time, del_flag)
SELECT 102195224448598758, 'ASSET_INFO', '资产编号', 'ASSET_INFO', 1, 100, NULL, 'MONTHLY', 'GLOBAL', NULL, 1, 1, 4, NULL, 'ERROR', NULL, NULL, 2, '由 sys_code_rule 迁移生成 V1（格式与旧引擎一致）', 'admin', NOW(), '0'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule WHERE rule_code = 'ASSET_INFO' AND version = 1);
INSERT INTO sys_number_rule (id, rule_code, rule_name, business_type, version, priority, condition_config, reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length, sequence_max, overflow_policy, effective_time, expire_time, status, remark, create_by, create_time, del_flag)
SELECT 2128724182270586882, 'ASSET_INFO', '资产编号', 'ASSET_INFO', 2, 100, NULL, 'MONTHLY', 'GLOBAL', NULL, 1, 1, 4, NULL, 'ERROR', '2026-12-04 00:00:00.000000', NULL, 1, '由 sys_code_rule 迁移生成 V1（格式与旧引擎一致）', 'admin', NOW(), '0'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule WHERE rule_code = 'ASSET_INFO' AND version = 2);
INSERT INTO sys_number_rule (id, rule_code, rule_name, business_type, version, priority, condition_config, reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length, sequence_max, overflow_policy, effective_time, expire_time, status, remark, create_by, create_time, del_flag)
SELECT 102195224448598760, 'ASSET_INSPECTION', '资产点检记录号', 'ASSET_INSPECTION', 1, 100, NULL, 'DAILY', 'GLOBAL', NULL, 1, 1, 4, NULL, 'ERROR', NULL, NULL, 1, '由 sys_code_rule 迁移生成 V1（格式与旧引擎一致）', 'admin', NOW(), '0'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule WHERE rule_code = 'ASSET_INSPECTION' AND version = 1);
INSERT INTO sys_number_rule (id, rule_code, rule_name, business_type, version, priority, condition_config, reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length, sequence_max, overflow_policy, effective_time, expire_time, status, remark, create_by, create_time, del_flag)
SELECT 102195224448598761, 'ASSET_REPAIR', '资产维修工单号', 'ASSET_REPAIR', 1, 100, NULL, 'DAILY', 'GLOBAL', NULL, 1, 1, 4, NULL, 'ERROR', NULL, NULL, 1, '由 sys_code_rule 迁移生成 V1（格式与旧引擎一致）', 'admin', NOW(), '0'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule WHERE rule_code = 'ASSET_REPAIR' AND version = 1);
INSERT INTO sys_number_rule (id, rule_code, rule_name, business_type, version, priority, condition_config, reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length, sequence_max, overflow_policy, effective_time, expire_time, status, remark, create_by, create_time, del_flag)
SELECT 102195224448598763, 'ASSET_SCRAP', '资产报废单号', 'ASSET_SCRAP', 1, 100, NULL, 'DAILY', 'GLOBAL', NULL, 1, 1, 4, NULL, 'ERROR', NULL, NULL, 1, '由 sys_code_rule 迁移生成 V1（格式与旧引擎一致）', 'admin', NOW(), '0'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule WHERE rule_code = 'ASSET_SCRAP' AND version = 1);
INSERT INTO sys_number_rule (id, rule_code, rule_name, business_type, version, priority, condition_config, reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length, sequence_max, overflow_policy, effective_time, expire_time, status, remark, create_by, create_time, del_flag)
SELECT 2128796513068147001, 'ASSET_TRANSFER', '资产流转单号', 'ASSET_TRANSFER', 1, 100, NULL, 'DAILY', 'GLOBAL', NULL, 1, 1, 4, NULL, 'ERROR', NULL, NULL, 1, NULL, 'admin', NOW(), '0'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule WHERE rule_code = 'ASSET_TRANSFER' AND version = 1);
INSERT INTO sys_number_rule (id, rule_code, rule_name, business_type, version, priority, condition_config, reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length, sequence_max, overflow_policy, effective_time, expire_time, status, remark, create_by, create_time, del_flag)
SELECT 102195224448599094, 'EAM_INSPECTION', '设备点检单号', 'EAM_INSPECTION', 1, 100, NULL, 'MONTHLY', 'GLOBAL', NULL, 1, 1, 5, NULL, 'ERROR', NULL, NULL, 1, 'INSP+yyyyMM+5位流水', 'admin', NOW(), '0'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule WHERE rule_code = 'EAM_INSPECTION' AND version = 1);
INSERT INTO sys_number_rule (id, rule_code, rule_name, business_type, version, priority, condition_config, reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length, sequence_max, overflow_policy, effective_time, expire_time, status, remark, create_by, create_time, del_flag)
SELECT 102195224448599090, 'EAM_MAINTENANCE', '设备保养任务号', 'EAM_MAINTENANCE', 1, 100, NULL, 'MONTHLY', 'GLOBAL', NULL, 1, 1, 5, NULL, 'ERROR', NULL, NULL, 1, 'PM+yyyyMM+5位流水', 'admin', NOW(), '0'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule WHERE rule_code = 'EAM_MAINTENANCE' AND version = 1);
INSERT INTO sys_number_rule (id, rule_code, rule_name, business_type, version, priority, condition_config, reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length, sequence_max, overflow_policy, effective_time, expire_time, status, remark, create_by, create_time, del_flag)
SELECT 102195224448598736, 'EQUIPMENT', '设备', 'EQUIPMENT', 1, 100, NULL, 'MONTHLY', 'GLOBAL', NULL, 1, 1, 5, NULL, 'ERROR', NULL, NULL, 1, '由 sys_code_rule 迁移生成 V1（格式与旧引擎一致）', 'admin', NOW(), '0'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule WHERE rule_code = 'EQUIPMENT' AND version = 1);
INSERT INTO sys_number_rule (id, rule_code, rule_name, business_type, version, priority, condition_config, reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length, sequence_max, overflow_policy, effective_time, expire_time, status, remark, create_by, create_time, del_flag)
SELECT 102195224448598775, 'MOLD_MAINT_ORDER', '模具保养工单', 'MOLD_MAINT_ORDER', 1, 100, NULL, 'MONTHLY', 'GLOBAL', NULL, 1, 1, 5, NULL, 'ERROR', NULL, NULL, 1, '由 sys_code_rule 迁移生成 V1（格式与旧引擎一致）', 'admin', NOW(), '0'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule WHERE rule_code = 'MOLD_MAINT_ORDER' AND version = 1);
INSERT INTO sys_number_rule (id, rule_code, rule_name, business_type, version, priority, condition_config, reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length, sequence_max, overflow_policy, effective_time, expire_time, status, remark, create_by, create_time, del_flag)
SELECT 102195224448598774, 'MOLD_MAINT_PLAN', '模具保养计划', 'MOLD_MAINT_PLAN', 1, 100, NULL, 'MONTHLY', 'GLOBAL', NULL, 1, 1, 5, NULL, 'ERROR', NULL, NULL, 1, '由 sys_code_rule 迁移生成 V1（格式与旧引擎一致）', 'admin', NOW(), '0'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule WHERE rule_code = 'MOLD_MAINT_PLAN' AND version = 1);
INSERT INTO sys_number_rule (id, rule_code, rule_name, business_type, version, priority, condition_config, reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length, sequence_max, overflow_policy, effective_time, expire_time, status, remark, create_by, create_time, del_flag)
SELECT 102195224448598776, 'MOLD_REPAIR', '模具维修单', 'MOLD_REPAIR', 1, 100, NULL, 'MONTHLY', 'GLOBAL', NULL, 1, 1, 5, NULL, 'ERROR', NULL, NULL, 1, '由 sys_code_rule 迁移生成 V1（格式与旧引擎一致）', 'admin', NOW(), '0'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule WHERE rule_code = 'MOLD_REPAIR' AND version = 1);
INSERT INTO sys_number_rule (id, rule_code, rule_name, business_type, version, priority, condition_config, reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length, sequence_max, overflow_policy, effective_time, expire_time, status, remark, create_by, create_time, del_flag)
SELECT 102195224448598773, 'MOLD_USAGE', '模具使用单', 'MOLD_USAGE', 1, 100, NULL, 'MONTHLY', 'GLOBAL', NULL, 1, 1, 5, NULL, 'ERROR', NULL, NULL, 1, '由 sys_code_rule 迁移生成 V1（格式与旧引擎一致）', 'admin', NOW(), '0'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule WHERE rule_code = 'MOLD_USAGE' AND version = 1);

-- § 备用引擎分段：sys_number_rule_segment（76 条）
SET @nr_ASSET_CAPITALIZATION_v1 := (SELECT id FROM sys_number_rule WHERE rule_code = 'ASSET_CAPITALIZATION' AND version = 1 AND del_flag = '0');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 102195224448598816, @nr_ASSET_CAPITALIZATION_v1, 'S1', '固定前缀', 'FIXED', 'CAP', NULL, NULL, NULL, 1, 1, NULL
FROM DUAL WHERE @nr_ASSET_CAPITALIZATION_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_ASSET_CAPITALIZATION_v1 AND segment_code = 'S1');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 102195224448598867, @nr_ASSET_CAPITALIZATION_v1, 'S2', '分隔符', 'SEPARATOR', '-', NULL, NULL, NULL, 2, 1, NULL
FROM DUAL WHERE @nr_ASSET_CAPITALIZATION_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_ASSET_CAPITALIZATION_v1 AND segment_code = 'S2');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 102195224448598918, @nr_ASSET_CAPITALIZATION_v1, 'S3', '日期段', 'DATE', NULL, NULL, 'yyyyMMdd', NULL, 3, 1, NULL
FROM DUAL WHERE @nr_ASSET_CAPITALIZATION_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_ASSET_CAPITALIZATION_v1 AND segment_code = 'S3');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 102195224448598969, @nr_ASSET_CAPITALIZATION_v1, 'S4', '分隔符', 'SEPARATOR', '-', NULL, NULL, NULL, 4, 1, NULL
FROM DUAL WHERE @nr_ASSET_CAPITALIZATION_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_ASSET_CAPITALIZATION_v1 AND segment_code = 'S4');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 102195224448599021, @nr_ASSET_CAPITALIZATION_v1, 'S9', '流水号', 'SEQUENCE', NULL, NULL, NULL, NULL, 5, 1, NULL
FROM DUAL WHERE @nr_ASSET_CAPITALIZATION_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_ASSET_CAPITALIZATION_v1 AND segment_code = 'S9');
SET @nr_ASSET_CHANGE_v1 := (SELECT id FROM sys_number_rule WHERE rule_code = 'ASSET_CHANGE' AND version = 1 AND del_flag = '0');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 102195224448598811, @nr_ASSET_CHANGE_v1, 'S1', '固定前缀', 'FIXED', 'CHG', NULL, NULL, NULL, 1, 1, NULL
FROM DUAL WHERE @nr_ASSET_CHANGE_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_ASSET_CHANGE_v1 AND segment_code = 'S1');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 102195224448598862, @nr_ASSET_CHANGE_v1, 'S2', '分隔符', 'SEPARATOR', '-', NULL, NULL, NULL, 2, 1, NULL
FROM DUAL WHERE @nr_ASSET_CHANGE_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_ASSET_CHANGE_v1 AND segment_code = 'S2');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 102195224448598913, @nr_ASSET_CHANGE_v1, 'S3', '日期段', 'DATE', NULL, NULL, 'yyyyMMdd', NULL, 3, 1, NULL
FROM DUAL WHERE @nr_ASSET_CHANGE_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_ASSET_CHANGE_v1 AND segment_code = 'S3');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 102195224448598964, @nr_ASSET_CHANGE_v1, 'S4', '分隔符', 'SEPARATOR', '-', NULL, NULL, NULL, 4, 1, NULL
FROM DUAL WHERE @nr_ASSET_CHANGE_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_ASSET_CHANGE_v1 AND segment_code = 'S4');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 102195224448599016, @nr_ASSET_CHANGE_v1, 'S9', '流水号', 'SEQUENCE', NULL, NULL, NULL, NULL, 5, 1, NULL
FROM DUAL WHERE @nr_ASSET_CHANGE_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_ASSET_CHANGE_v1 AND segment_code = 'S9');
SET @nr_ASSET_DEPRECIATION_v1 := (SELECT id FROM sys_number_rule WHERE rule_code = 'ASSET_DEPRECIATION' AND version = 1 AND del_flag = '0');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 102195224448598814, @nr_ASSET_DEPRECIATION_v1, 'S1', '固定前缀', 'FIXED', 'DEP', NULL, NULL, NULL, 1, 1, NULL
FROM DUAL WHERE @nr_ASSET_DEPRECIATION_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_ASSET_DEPRECIATION_v1 AND segment_code = 'S1');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 102195224448598865, @nr_ASSET_DEPRECIATION_v1, 'S2', '分隔符', 'SEPARATOR', '-', NULL, NULL, NULL, 2, 1, NULL
FROM DUAL WHERE @nr_ASSET_DEPRECIATION_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_ASSET_DEPRECIATION_v1 AND segment_code = 'S2');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 102195224448598916, @nr_ASSET_DEPRECIATION_v1, 'S3', '日期段', 'DATE', NULL, NULL, 'yyyyMM', NULL, 3, 1, NULL
FROM DUAL WHERE @nr_ASSET_DEPRECIATION_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_ASSET_DEPRECIATION_v1 AND segment_code = 'S3');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 102195224448598967, @nr_ASSET_DEPRECIATION_v1, 'S4', '分隔符', 'SEPARATOR', '-', NULL, NULL, NULL, 4, 1, NULL
FROM DUAL WHERE @nr_ASSET_DEPRECIATION_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_ASSET_DEPRECIATION_v1 AND segment_code = 'S4');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 102195224448599019, @nr_ASSET_DEPRECIATION_v1, 'S9', '流水号', 'SEQUENCE', NULL, NULL, NULL, NULL, 5, 1, NULL
FROM DUAL WHERE @nr_ASSET_DEPRECIATION_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_ASSET_DEPRECIATION_v1 AND segment_code = 'S9');
SET @nr_ASSET_INFO_v1 := (SELECT id FROM sys_number_rule WHERE rule_code = 'ASSET_INFO' AND version = 1 AND del_flag = '0');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 102195224448598810, @nr_ASSET_INFO_v1, 'S1', '固定前缀', 'FIXED', 'Z', NULL, NULL, NULL, 1, 1, NULL
FROM DUAL WHERE @nr_ASSET_INFO_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_ASSET_INFO_v1 AND segment_code = 'S1');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 102195224448598861, @nr_ASSET_INFO_v1, 'S2', '分隔符', 'SEPARATOR', '-', NULL, NULL, NULL, 2, 1, NULL
FROM DUAL WHERE @nr_ASSET_INFO_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_ASSET_INFO_v1 AND segment_code = 'S2');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 102195224448598912, @nr_ASSET_INFO_v1, 'S3', '日期段', 'DATE', NULL, NULL, 'yyyyMM', NULL, 3, 1, NULL
FROM DUAL WHERE @nr_ASSET_INFO_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_ASSET_INFO_v1 AND segment_code = 'S3');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 102195224448598963, @nr_ASSET_INFO_v1, 'S4', '分隔符', 'SEPARATOR', '-', NULL, NULL, NULL, 4, 1, NULL
FROM DUAL WHERE @nr_ASSET_INFO_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_ASSET_INFO_v1 AND segment_code = 'S4');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 102195224448599015, @nr_ASSET_INFO_v1, 'S9', '流水号', 'SEQUENCE', NULL, NULL, NULL, NULL, 5, 1, NULL
FROM DUAL WHERE @nr_ASSET_INFO_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_ASSET_INFO_v1 AND segment_code = 'S9');
SET @nr_ASSET_INFO_v2 := (SELECT id FROM sys_number_rule WHERE rule_code = 'ASSET_INFO' AND version = 2 AND del_flag = '0');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 2128800512475451395, @nr_ASSET_INFO_v2, 'S3', '日期段', 'DATE', NULL, NULL, 'yyyyMM', NULL, 3, 1, NULL
FROM DUAL WHERE @nr_ASSET_INFO_v2 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_ASSET_INFO_v2 AND segment_code = 'S3');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 2128800512475451394, @nr_ASSET_INFO_v2, 'S3_CATEGORY', '分类代码', 'CATEGORY', NULL, 'categoryCode', NULL, NULL, 1, 1, NULL
FROM DUAL WHERE @nr_ASSET_INFO_v2 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_ASSET_INFO_v2 AND segment_code = 'S3_CATEGORY');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 2128800512475451396, @nr_ASSET_INFO_v2, 'S9', '流水号', 'SEQUENCE', NULL, NULL, NULL, NULL, 5, 1, NULL
FROM DUAL WHERE @nr_ASSET_INFO_v2 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_ASSET_INFO_v2 AND segment_code = 'S9');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 2128800512475451397, @nr_ASSET_INFO_v2, 'S_SEP1', '分隔符1', 'SEPARATOR', '-', NULL, NULL, NULL, 2, 1, '分类段与日期段之间'
FROM DUAL WHERE @nr_ASSET_INFO_v2 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_ASSET_INFO_v2 AND segment_code = 'S_SEP1');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 2128800512475451398, @nr_ASSET_INFO_v2, 'S_SEP2', '分隔符2', 'SEPARATOR', '-', NULL, NULL, NULL, 4, 1, '日期段与流水段之间'
FROM DUAL WHERE @nr_ASSET_INFO_v2 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_ASSET_INFO_v2 AND segment_code = 'S_SEP2');
SET @nr_ASSET_INSPECTION_v1 := (SELECT id FROM sys_number_rule WHERE rule_code = 'ASSET_INSPECTION' AND version = 1 AND del_flag = '0');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 102195224448598812, @nr_ASSET_INSPECTION_v1, 'S1', '固定前缀', 'FIXED', 'INS', NULL, NULL, NULL, 1, 1, NULL
FROM DUAL WHERE @nr_ASSET_INSPECTION_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_ASSET_INSPECTION_v1 AND segment_code = 'S1');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 102195224448598863, @nr_ASSET_INSPECTION_v1, 'S2', '分隔符', 'SEPARATOR', '-', NULL, NULL, NULL, 2, 1, NULL
FROM DUAL WHERE @nr_ASSET_INSPECTION_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_ASSET_INSPECTION_v1 AND segment_code = 'S2');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 102195224448598914, @nr_ASSET_INSPECTION_v1, 'S3', '日期段', 'DATE', NULL, NULL, 'yyyyMMdd', NULL, 3, 1, NULL
FROM DUAL WHERE @nr_ASSET_INSPECTION_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_ASSET_INSPECTION_v1 AND segment_code = 'S3');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 102195224448598965, @nr_ASSET_INSPECTION_v1, 'S4', '分隔符', 'SEPARATOR', '-', NULL, NULL, NULL, 4, 1, NULL
FROM DUAL WHERE @nr_ASSET_INSPECTION_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_ASSET_INSPECTION_v1 AND segment_code = 'S4');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 102195224448599017, @nr_ASSET_INSPECTION_v1, 'S9', '流水号', 'SEQUENCE', NULL, NULL, NULL, NULL, 5, 1, NULL
FROM DUAL WHERE @nr_ASSET_INSPECTION_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_ASSET_INSPECTION_v1 AND segment_code = 'S9');
SET @nr_ASSET_REPAIR_v1 := (SELECT id FROM sys_number_rule WHERE rule_code = 'ASSET_REPAIR' AND version = 1 AND del_flag = '0');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 102195224448598813, @nr_ASSET_REPAIR_v1, 'S1', '固定前缀', 'FIXED', 'REP', NULL, NULL, NULL, 1, 1, NULL
FROM DUAL WHERE @nr_ASSET_REPAIR_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_ASSET_REPAIR_v1 AND segment_code = 'S1');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 102195224448598864, @nr_ASSET_REPAIR_v1, 'S2', '分隔符', 'SEPARATOR', '-', NULL, NULL, NULL, 2, 1, NULL
FROM DUAL WHERE @nr_ASSET_REPAIR_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_ASSET_REPAIR_v1 AND segment_code = 'S2');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 102195224448598915, @nr_ASSET_REPAIR_v1, 'S3', '日期段', 'DATE', NULL, NULL, 'yyyyMMdd', NULL, 3, 1, NULL
FROM DUAL WHERE @nr_ASSET_REPAIR_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_ASSET_REPAIR_v1 AND segment_code = 'S3');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 102195224448598966, @nr_ASSET_REPAIR_v1, 'S4', '分隔符', 'SEPARATOR', '-', NULL, NULL, NULL, 4, 1, NULL
FROM DUAL WHERE @nr_ASSET_REPAIR_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_ASSET_REPAIR_v1 AND segment_code = 'S4');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 102195224448599018, @nr_ASSET_REPAIR_v1, 'S9', '流水号', 'SEQUENCE', NULL, NULL, NULL, NULL, 5, 1, NULL
FROM DUAL WHERE @nr_ASSET_REPAIR_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_ASSET_REPAIR_v1 AND segment_code = 'S9');
SET @nr_ASSET_SCRAP_v1 := (SELECT id FROM sys_number_rule WHERE rule_code = 'ASSET_SCRAP' AND version = 1 AND del_flag = '0');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 102195224448598815, @nr_ASSET_SCRAP_v1, 'S1', '固定前缀', 'FIXED', 'SCR', NULL, NULL, NULL, 1, 1, NULL
FROM DUAL WHERE @nr_ASSET_SCRAP_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_ASSET_SCRAP_v1 AND segment_code = 'S1');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 102195224448598866, @nr_ASSET_SCRAP_v1, 'S2', '分隔符', 'SEPARATOR', '-', NULL, NULL, NULL, 2, 1, NULL
FROM DUAL WHERE @nr_ASSET_SCRAP_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_ASSET_SCRAP_v1 AND segment_code = 'S2');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 102195224448598917, @nr_ASSET_SCRAP_v1, 'S3', '日期段', 'DATE', NULL, NULL, 'yyyyMMdd', NULL, 3, 1, NULL
FROM DUAL WHERE @nr_ASSET_SCRAP_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_ASSET_SCRAP_v1 AND segment_code = 'S3');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 102195224448598968, @nr_ASSET_SCRAP_v1, 'S4', '分隔符', 'SEPARATOR', '-', NULL, NULL, NULL, 4, 1, NULL
FROM DUAL WHERE @nr_ASSET_SCRAP_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_ASSET_SCRAP_v1 AND segment_code = 'S4');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 102195224448599020, @nr_ASSET_SCRAP_v1, 'S9', '流水号', 'SEQUENCE', NULL, NULL, NULL, NULL, 5, 1, NULL
FROM DUAL WHERE @nr_ASSET_SCRAP_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_ASSET_SCRAP_v1 AND segment_code = 'S9');
SET @nr_ASSET_TRANSFER_v1 := (SELECT id FROM sys_number_rule WHERE rule_code = 'ASSET_TRANSFER' AND version = 1 AND del_flag = '0');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 2128796513068147002, @nr_ASSET_TRANSFER_v1, 'S1', '固定前缀', 'FIXED', 'TR', NULL, NULL, NULL, 1, 1, NULL
FROM DUAL WHERE @nr_ASSET_TRANSFER_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_ASSET_TRANSFER_v1 AND segment_code = 'S1');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 2128796513068147003, @nr_ASSET_TRANSFER_v1, 'S2', '分隔符', 'SEPARATOR', '-', NULL, NULL, NULL, 2, 1, NULL
FROM DUAL WHERE @nr_ASSET_TRANSFER_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_ASSET_TRANSFER_v1 AND segment_code = 'S2');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 2128796513068147004, @nr_ASSET_TRANSFER_v1, 'S3', '日期段', 'DATE', NULL, NULL, 'yyyyMMdd', NULL, 3, 1, NULL
FROM DUAL WHERE @nr_ASSET_TRANSFER_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_ASSET_TRANSFER_v1 AND segment_code = 'S3');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 2128796513068147005, @nr_ASSET_TRANSFER_v1, 'S4', '分隔符', 'SEPARATOR', '-', NULL, NULL, NULL, 4, 1, NULL
FROM DUAL WHERE @nr_ASSET_TRANSFER_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_ASSET_TRANSFER_v1 AND segment_code = 'S4');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 2128796513068147006, @nr_ASSET_TRANSFER_v1, 'S9', '流水号', 'SEQUENCE', NULL, NULL, NULL, NULL, 5, 1, NULL
FROM DUAL WHERE @nr_ASSET_TRANSFER_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_ASSET_TRANSFER_v1 AND segment_code = 'S9');
SET @nr_EAM_INSPECTION_v1 := (SELECT id FROM sys_number_rule WHERE rule_code = 'EAM_INSPECTION' AND version = 1 AND del_flag = '0');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 102195224448599095, @nr_EAM_INSPECTION_v1, 'S1', '固定前缀', 'FIXED', 'INSP', NULL, NULL, NULL, 1, 1, NULL
FROM DUAL WHERE @nr_EAM_INSPECTION_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_EAM_INSPECTION_v1 AND segment_code = 'S1');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 102195224448599096, @nr_EAM_INSPECTION_v1, 'S2', '日期段', 'DATE', NULL, NULL, 'yyyyMM', NULL, 2, 1, NULL
FROM DUAL WHERE @nr_EAM_INSPECTION_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_EAM_INSPECTION_v1 AND segment_code = 'S2');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 102195224448599097, @nr_EAM_INSPECTION_v1, 'S9', '流水号', 'SEQUENCE', NULL, NULL, NULL, NULL, 3, 1, NULL
FROM DUAL WHERE @nr_EAM_INSPECTION_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_EAM_INSPECTION_v1 AND segment_code = 'S9');
SET @nr_EAM_MAINTENANCE_v1 := (SELECT id FROM sys_number_rule WHERE rule_code = 'EAM_MAINTENANCE' AND version = 1 AND del_flag = '0');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 102195224448599091, @nr_EAM_MAINTENANCE_v1, 'S1', '固定前缀', 'FIXED', 'PM', NULL, NULL, NULL, 1, 1, NULL
FROM DUAL WHERE @nr_EAM_MAINTENANCE_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_EAM_MAINTENANCE_v1 AND segment_code = 'S1');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 102195224448599092, @nr_EAM_MAINTENANCE_v1, 'S2', '日期段', 'DATE', NULL, NULL, 'yyyyMM', NULL, 2, 1, NULL
FROM DUAL WHERE @nr_EAM_MAINTENANCE_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_EAM_MAINTENANCE_v1 AND segment_code = 'S2');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 102195224448599093, @nr_EAM_MAINTENANCE_v1, 'S9', '流水号', 'SEQUENCE', NULL, NULL, NULL, NULL, 3, 1, NULL
FROM DUAL WHERE @nr_EAM_MAINTENANCE_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_EAM_MAINTENANCE_v1 AND segment_code = 'S9');
SET @nr_EQUIPMENT_v1 := (SELECT id FROM sys_number_rule WHERE rule_code = 'EQUIPMENT' AND version = 1 AND del_flag = '0');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 102195224448598788, @nr_EQUIPMENT_v1, 'S1', '固定前缀', 'FIXED', 'EQP', NULL, NULL, NULL, 1, 1, NULL
FROM DUAL WHERE @nr_EQUIPMENT_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_EQUIPMENT_v1 AND segment_code = 'S1');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 102195224448598839, @nr_EQUIPMENT_v1, 'S2', '分隔符', 'SEPARATOR', '-', NULL, NULL, NULL, 2, 1, NULL
FROM DUAL WHERE @nr_EQUIPMENT_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_EQUIPMENT_v1 AND segment_code = 'S2');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 102195224448598890, @nr_EQUIPMENT_v1, 'S3', '日期段', 'DATE', NULL, NULL, 'yyyyMM', NULL, 3, 1, NULL
FROM DUAL WHERE @nr_EQUIPMENT_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_EQUIPMENT_v1 AND segment_code = 'S3');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 102195224448598941, @nr_EQUIPMENT_v1, 'S4', '分隔符', 'SEPARATOR', '-', NULL, NULL, NULL, 4, 1, NULL
FROM DUAL WHERE @nr_EQUIPMENT_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_EQUIPMENT_v1 AND segment_code = 'S4');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 102195224448598993, @nr_EQUIPMENT_v1, 'S9', '流水号', 'SEQUENCE', NULL, NULL, NULL, NULL, 5, 1, NULL
FROM DUAL WHERE @nr_EQUIPMENT_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_EQUIPMENT_v1 AND segment_code = 'S9');
SET @nr_MOLD_MAINT_ORDER_v1 := (SELECT id FROM sys_number_rule WHERE rule_code = 'MOLD_MAINT_ORDER' AND version = 1 AND del_flag = '0');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 102195224448598827, @nr_MOLD_MAINT_ORDER_v1, 'S1', '固定前缀', 'FIXED', 'MW', NULL, NULL, NULL, 1, 1, NULL
FROM DUAL WHERE @nr_MOLD_MAINT_ORDER_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_MOLD_MAINT_ORDER_v1 AND segment_code = 'S1');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 102195224448598878, @nr_MOLD_MAINT_ORDER_v1, 'S2', '分隔符', 'SEPARATOR', '-', NULL, NULL, NULL, 2, 1, NULL
FROM DUAL WHERE @nr_MOLD_MAINT_ORDER_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_MOLD_MAINT_ORDER_v1 AND segment_code = 'S2');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 102195224448598929, @nr_MOLD_MAINT_ORDER_v1, 'S3', '日期段', 'DATE', NULL, NULL, 'yyyyMM', NULL, 3, 1, NULL
FROM DUAL WHERE @nr_MOLD_MAINT_ORDER_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_MOLD_MAINT_ORDER_v1 AND segment_code = 'S3');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 102195224448598980, @nr_MOLD_MAINT_ORDER_v1, 'S4', '分隔符', 'SEPARATOR', '-', NULL, NULL, NULL, 4, 1, NULL
FROM DUAL WHERE @nr_MOLD_MAINT_ORDER_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_MOLD_MAINT_ORDER_v1 AND segment_code = 'S4');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 102195224448599032, @nr_MOLD_MAINT_ORDER_v1, 'S9', '流水号', 'SEQUENCE', NULL, NULL, NULL, NULL, 5, 1, NULL
FROM DUAL WHERE @nr_MOLD_MAINT_ORDER_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_MOLD_MAINT_ORDER_v1 AND segment_code = 'S9');
SET @nr_MOLD_MAINT_PLAN_v1 := (SELECT id FROM sys_number_rule WHERE rule_code = 'MOLD_MAINT_PLAN' AND version = 1 AND del_flag = '0');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 102195224448598826, @nr_MOLD_MAINT_PLAN_v1, 'S1', '固定前缀', 'FIXED', 'MP', NULL, NULL, NULL, 1, 1, NULL
FROM DUAL WHERE @nr_MOLD_MAINT_PLAN_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_MOLD_MAINT_PLAN_v1 AND segment_code = 'S1');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 102195224448598877, @nr_MOLD_MAINT_PLAN_v1, 'S2', '分隔符', 'SEPARATOR', '-', NULL, NULL, NULL, 2, 1, NULL
FROM DUAL WHERE @nr_MOLD_MAINT_PLAN_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_MOLD_MAINT_PLAN_v1 AND segment_code = 'S2');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 102195224448598928, @nr_MOLD_MAINT_PLAN_v1, 'S3', '日期段', 'DATE', NULL, NULL, 'yyyyMM', NULL, 3, 1, NULL
FROM DUAL WHERE @nr_MOLD_MAINT_PLAN_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_MOLD_MAINT_PLAN_v1 AND segment_code = 'S3');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 102195224448598979, @nr_MOLD_MAINT_PLAN_v1, 'S4', '分隔符', 'SEPARATOR', '-', NULL, NULL, NULL, 4, 1, NULL
FROM DUAL WHERE @nr_MOLD_MAINT_PLAN_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_MOLD_MAINT_PLAN_v1 AND segment_code = 'S4');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 102195224448599031, @nr_MOLD_MAINT_PLAN_v1, 'S9', '流水号', 'SEQUENCE', NULL, NULL, NULL, NULL, 5, 1, NULL
FROM DUAL WHERE @nr_MOLD_MAINT_PLAN_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_MOLD_MAINT_PLAN_v1 AND segment_code = 'S9');
SET @nr_MOLD_REPAIR_v1 := (SELECT id FROM sys_number_rule WHERE rule_code = 'MOLD_REPAIR' AND version = 1 AND del_flag = '0');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 102195224448598828, @nr_MOLD_REPAIR_v1, 'S1', '固定前缀', 'FIXED', 'MR', NULL, NULL, NULL, 1, 1, NULL
FROM DUAL WHERE @nr_MOLD_REPAIR_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_MOLD_REPAIR_v1 AND segment_code = 'S1');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 102195224448598879, @nr_MOLD_REPAIR_v1, 'S2', '分隔符', 'SEPARATOR', '-', NULL, NULL, NULL, 2, 1, NULL
FROM DUAL WHERE @nr_MOLD_REPAIR_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_MOLD_REPAIR_v1 AND segment_code = 'S2');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 102195224448598930, @nr_MOLD_REPAIR_v1, 'S3', '日期段', 'DATE', NULL, NULL, 'yyyyMM', NULL, 3, 1, NULL
FROM DUAL WHERE @nr_MOLD_REPAIR_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_MOLD_REPAIR_v1 AND segment_code = 'S3');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 102195224448598981, @nr_MOLD_REPAIR_v1, 'S4', '分隔符', 'SEPARATOR', '-', NULL, NULL, NULL, 4, 1, NULL
FROM DUAL WHERE @nr_MOLD_REPAIR_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_MOLD_REPAIR_v1 AND segment_code = 'S4');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 102195224448599033, @nr_MOLD_REPAIR_v1, 'S9', '流水号', 'SEQUENCE', NULL, NULL, NULL, NULL, 5, 1, NULL
FROM DUAL WHERE @nr_MOLD_REPAIR_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_MOLD_REPAIR_v1 AND segment_code = 'S9');
SET @nr_MOLD_USAGE_v1 := (SELECT id FROM sys_number_rule WHERE rule_code = 'MOLD_USAGE' AND version = 1 AND del_flag = '0');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 102195224448598825, @nr_MOLD_USAGE_v1, 'S1', '固定前缀', 'FIXED', 'MU', NULL, NULL, NULL, 1, 1, NULL
FROM DUAL WHERE @nr_MOLD_USAGE_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_MOLD_USAGE_v1 AND segment_code = 'S1');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 102195224448598876, @nr_MOLD_USAGE_v1, 'S2', '分隔符', 'SEPARATOR', '-', NULL, NULL, NULL, 2, 1, NULL
FROM DUAL WHERE @nr_MOLD_USAGE_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_MOLD_USAGE_v1 AND segment_code = 'S2');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 102195224448598927, @nr_MOLD_USAGE_v1, 'S3', '日期段', 'DATE', NULL, NULL, 'yyyyMM', NULL, 3, 1, NULL
FROM DUAL WHERE @nr_MOLD_USAGE_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_MOLD_USAGE_v1 AND segment_code = 'S3');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 102195224448598978, @nr_MOLD_USAGE_v1, 'S4', '分隔符', 'SEPARATOR', '-', NULL, NULL, NULL, 4, 1, NULL
FROM DUAL WHERE @nr_MOLD_USAGE_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_MOLD_USAGE_v1 AND segment_code = 'S4');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT 102195224448599030, @nr_MOLD_USAGE_v1, 'S9', '流水号', 'SEQUENCE', NULL, NULL, NULL, NULL, 5, 1, NULL
FROM DUAL WHERE @nr_MOLD_USAGE_v1 IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment WHERE rule_id = @nr_MOLD_USAGE_v1 AND segment_code = 'S9');
