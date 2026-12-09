-- ============================================================================
-- QMS V1.0 质量管理 —— 业务编号规则种子（sys_code_rule / IBusinessCodeService）
-- 幂等键：uk_code_rule(rule_code)。主键 id 沿用固定值（仅作标识，无语义）。
-- 格式：PREFIX + date_format + 顺序位
--   任务单号按检验类型前缀区分：IQC/FAI/IPQC/OPQC/FQC/OQC-yyyyMMdd-0001
--   执行单 QI / 不合格 NCR / 冻结 HLD / 处置执行 NCA / 验证 CV，按日；CAPA 按月
-- 不导入 sys_code_sequence 水位（业务数据）。
-- ============================================================================

INSERT INTO sys_code_rule (id, rule_code, rule_name, prefix, date_format, sequence_length, reset_type, status)
SELECT 2127400000000000201, 'QMS_TASK_IQC', 'QMS检验任务-IQC', 'IQC', 'yyyyMMdd', 4, 'DAY', '0'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_code_rule WHERE rule_code = 'QMS_TASK_IQC');
INSERT INTO sys_code_rule (id, rule_code, rule_name, prefix, date_format, sequence_length, reset_type, status)
SELECT 2127400000000000202, 'QMS_TASK_FAI', 'QMS检验任务-FAI', 'FAI', 'yyyyMMdd', 4, 'DAY', '0'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_code_rule WHERE rule_code = 'QMS_TASK_FAI');
INSERT INTO sys_code_rule (id, rule_code, rule_name, prefix, date_format, sequence_length, reset_type, status)
SELECT 2127400000000000203, 'QMS_TASK_IPQC', 'QMS检验任务-IPQC', 'IPQC', 'yyyyMMdd', 4, 'DAY', '0'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_code_rule WHERE rule_code = 'QMS_TASK_IPQC');
INSERT INTO sys_code_rule (id, rule_code, rule_name, prefix, date_format, sequence_length, reset_type, status)
SELECT 2127400000000000204, 'QMS_TASK_OPQC', 'QMS检验任务-OPQC', 'OPQC', 'yyyyMMdd', 4, 'DAY', '0'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_code_rule WHERE rule_code = 'QMS_TASK_OPQC');
INSERT INTO sys_code_rule (id, rule_code, rule_name, prefix, date_format, sequence_length, reset_type, status)
SELECT 2127400000000000205, 'QMS_TASK_FQC', 'QMS检验任务-FQC', 'FQC', 'yyyyMMdd', 4, 'DAY', '0'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_code_rule WHERE rule_code = 'QMS_TASK_FQC');
INSERT INTO sys_code_rule (id, rule_code, rule_name, prefix, date_format, sequence_length, reset_type, status)
SELECT 2127400000000000206, 'QMS_TASK_OQC', 'QMS检验任务-OQC', 'OQC', 'yyyyMMdd', 4, 'DAY', '0'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_code_rule WHERE rule_code = 'QMS_TASK_OQC');
INSERT INTO sys_code_rule (id, rule_code, rule_name, prefix, date_format, sequence_length, reset_type, status)
SELECT 2127400000000000207, 'QMS_ORDER', 'QMS检验执行单号', 'QI', 'yyyyMMdd', 4, 'DAY', '0'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_code_rule WHERE rule_code = 'QMS_ORDER');
INSERT INTO sys_code_rule (id, rule_code, rule_name, prefix, date_format, sequence_length, reset_type, status)
SELECT 2127400000000000208, 'QMS_NCR', 'QMS不合格单号', 'NCR', 'yyyyMMdd', 4, 'DAY', '0'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_code_rule WHERE rule_code = 'QMS_NCR');
INSERT INTO sys_code_rule (id, rule_code, rule_name, prefix, date_format, sequence_length, reset_type, status)
SELECT 2127400000000000209, 'QMS_HOLD', 'QMS质量冻结单号', 'HLD', 'yyyyMMdd', 4, 'DAY', '0'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_code_rule WHERE rule_code = 'QMS_HOLD');
INSERT INTO sys_code_rule (id, rule_code, rule_name, prefix, date_format, sequence_length, reset_type, status)
SELECT 2127400000000000210, 'QMS_CAPA', 'QMS CAPA编号', 'CAPA', 'yyyyMM', 4, 'MONTH', '0'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_code_rule WHERE rule_code = 'QMS_CAPA');
INSERT INTO sys_code_rule (id, rule_code, rule_name, prefix, date_format, sequence_length, reset_type, status)
SELECT 2127400000000000211, 'QMS_DISPOSITION_ACTION', 'QMS处置执行记录号', 'NCA', 'yyyyMMdd', 4, 'DAY', '0'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_code_rule WHERE rule_code = 'QMS_DISPOSITION_ACTION');
INSERT INTO sys_code_rule (id, rule_code, rule_name, prefix, date_format, sequence_length, reset_type, status)
SELECT 2127400000000000212, 'QMS_VERIFY', 'QMS CAPA验证编号', 'CV', 'yyyyMMdd', 4, 'DAY', '0'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_code_rule WHERE rule_code = 'QMS_VERIFY');
