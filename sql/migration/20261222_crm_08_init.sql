-- ============================================================================
-- 20261222_crm_08_init.sql
-- BORY CRM P1/P2 初始化种子 — 数据字典与业务编号规则
--   A. sys_dict_type / sys_dict_data：49 个字典类型、222 个字典项
--      - 固定枚举：按 20261222_crm_01..07 DDL 字段注释与 CRM-09.3/09.5 口径落地（英文大写入库）
--      - 初始化基线：客户来源、客户分类、客户等级、默认付款条件、付款方式、发票类型、问题分类 7 个可扩展字典
--   B. sys_number_rule / sys_number_rule_segment：13 条 CRM 业务编号规则
--      - 规则编码与业务编号字段一一对应；月度重置、全局流水、6 位、超限 EXPAND、启用状态
--      - 格式：{前缀}-yyyyMM-6位月流水（如 CRM-CT-202612-000001）
--
-- 口径裁定（相对早期文档）：
--   1) CRM 编号前缀按 CRM-09.3 已定 10 个（CRM-CU/FP/QT/CT/CC/RP/PY/CF/IA/ST）
--      另按 DDL 需要补充 3 个：CRM-CA（crm_customer_activity.activity_no）、
--      CRM-QV（crm_quote_version.version_code）、CRM-RA（crm_receivable_plan_adjustment.adjustment_no）。
--   2) 编号规则统一 MONTHLY / GLOBAL / sequence_length=6 / overflow_policy=EXPAND / status=1；
--      编号由统一编号引擎生成，后端只读、删除不回收，唯一索引覆盖 (company_id, 编号字段)。
--   3) 字典类型统一使用 crm_ 前缀独立维护，不复用 ERP 字典类型；可扩展基线值与现有 ERP 客户分级/付款条件保持一致。
--   4) 枚举值以 20261222_crm_01..07 最终 DDL 字段注释为准（CRM-09.5 简化示例已被最终 DDL 覆盖）。
--
-- 幂等：字典类型按 dict_type 判存在；字典数据按 (dict_type, dict_value) 判存在；
--       编号规则按 rule_code 判存在；片段按 id 与 (rule_id, segment_code) 判存在。重复执行不产生重复行。
--
-- 执行说明：先在隔离库验证；生产库 aerps 需按 BORY SQL 迁移流程授权执行并登记。
-- 回滚（确认无业务引用后手工执行）：
--   DELETE FROM sys_dict_data WHERE dict_type IN (
--     'crm_customer_type', 'crm_customer_status', 'crm_customer_source', 'crm_customer_category', 'crm_customer_level', 'crm_customer_payment_term',
--     'crm_contact_status', 'crm_contact_decision_role', 'crm_contact_preferred_method', 'crm_address_status', 'crm_address_type', 'crm_followup_plan_type',
--     'crm_followup_priority', 'crm_followup_plan_status', 'crm_activity_type', 'crm_activity_direction', 'crm_activity_status', 'crm_activity_contact_role',
--     'crm_activity_employee_role', 'crm_quote_status', 'crm_quote_version_status', 'crm_quote_customer_feedback', 'crm_quote_approval_status', 'crm_send_method',
--     'crm_approval_action', 'crm_contract_type', 'crm_contract_status', 'crm_contract_change_type', 'crm_contract_change_status', 'crm_contract_change_action',
--     'crm_receivable_plan_status', 'crm_adjustment_status', 'crm_payment_status', 'crm_payment_method', 'crm_collection_followup_type', 'crm_collection_followup_status',
--     'crm_sync_status', 'crm_invoice_application_type', 'crm_invoice_type', 'crm_invoice_title_type', 'crm_invoice_application_status', 'crm_invoice_direction',
--     'crm_invoice_status', 'crm_service_ticket_type', 'crm_service_problem_category', 'crm_service_problem_priority', 'crm_service_ticket_status', 'crm_service_process_type',
--     'crm_satisfaction_level');
--   DELETE FROM sys_dict_type WHERE dict_type IN (
--     'crm_customer_type', 'crm_customer_status', 'crm_customer_source', 'crm_customer_category', 'crm_customer_level', 'crm_customer_payment_term',
--     'crm_contact_status', 'crm_contact_decision_role', 'crm_contact_preferred_method', 'crm_address_status', 'crm_address_type', 'crm_followup_plan_type',
--     'crm_followup_priority', 'crm_followup_plan_status', 'crm_activity_type', 'crm_activity_direction', 'crm_activity_status', 'crm_activity_contact_role',
--     'crm_activity_employee_role', 'crm_quote_status', 'crm_quote_version_status', 'crm_quote_customer_feedback', 'crm_quote_approval_status', 'crm_send_method',
--     'crm_approval_action', 'crm_contract_type', 'crm_contract_status', 'crm_contract_change_type', 'crm_contract_change_status', 'crm_contract_change_action',
--     'crm_receivable_plan_status', 'crm_adjustment_status', 'crm_payment_status', 'crm_payment_method', 'crm_collection_followup_type', 'crm_collection_followup_status',
--     'crm_sync_status', 'crm_invoice_application_type', 'crm_invoice_type', 'crm_invoice_title_type', 'crm_invoice_application_status', 'crm_invoice_direction',
--     'crm_invoice_status', 'crm_service_ticket_type', 'crm_service_problem_category', 'crm_service_problem_priority', 'crm_service_ticket_status', 'crm_service_process_type',
--     'crm_satisfaction_level');
--   DELETE s FROM sys_number_rule_segment s JOIN sys_number_rule r ON r.id = s.rule_id
--     WHERE r.rule_code IN (
--       'CRM_CUSTOMER', 'CRM_FOLLOWUP_PLAN', 'CRM_CUSTOMER_ACTIVITY', 'CRM_QUOTE',
--       'CRM_QUOTE_VERSION', 'CRM_CONTRACT', 'CRM_CONTRACT_CHANGE', 'CRM_RECEIVABLE_PLAN',
--       'CRM_RECEIVABLE_ADJUSTMENT', 'CRM_PAYMENT', 'CRM_COLLECTION_FOLLOWUP', 'CRM_INVOICE_APPLICATION',
--       'CRM_SERVICE_TICKET');
--   DELETE FROM sys_number_rule WHERE rule_code IN (
--     'CRM_CUSTOMER', 'CRM_FOLLOWUP_PLAN', 'CRM_CUSTOMER_ACTIVITY', 'CRM_QUOTE',
--     'CRM_QUOTE_VERSION', 'CRM_CONTRACT', 'CRM_CONTRACT_CHANGE', 'CRM_RECEIVABLE_PLAN',
--     'CRM_RECEIVABLE_ADJUSTMENT', 'CRM_PAYMENT', 'CRM_COLLECTION_FOLLOWUP', 'CRM_INVOICE_APPLICATION',
--     'CRM_SERVICE_TICKET');
-- ============================================================================
SET NAMES utf8mb4;

-- ============================================================================
-- A. 数据字典种子
-- ============================================================================
-- A.1 字典类型（49 个）

-- 客户类型 / crm_customer_type（固定枚举）
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '客户类型', 'crm_customer_type', '0', 'admin', sysdate(), 'CRM 客户类型（固定枚举）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'crm_customer_type');

-- 客户状态 / crm_customer_status（固定枚举）
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '客户状态', 'crm_customer_status', '0', 'admin', sysdate(), 'CRM 客户状态（固定枚举）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'crm_customer_status');

-- 客户来源 / crm_customer_source（初始化基线，可扩展）
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '客户来源', 'crm_customer_source', '0', 'admin', sysdate(), 'CRM 客户来源（初始化字典基线，可按业务扩展）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'crm_customer_source');

-- 客户分类 / crm_customer_category（初始化基线，可扩展）
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '客户分类', 'crm_customer_category', '0', 'admin', sysdate(), 'CRM 客户分类（初始化字典基线，可按业务扩展）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'crm_customer_category');

-- 客户等级 / crm_customer_level（初始化基线，可扩展）
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '客户等级', 'crm_customer_level', '0', 'admin', sysdate(), 'CRM 客户等级（初始化字典基线，与现有 ERP 客户分级 A/B/C/D 对齐）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'crm_customer_level');

-- 默认付款条件 / crm_customer_payment_term（初始化基线，可扩展）
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '默认付款条件', 'crm_customer_payment_term', '0', 'admin', sysdate(), 'CRM 客户默认付款条件（初始化字典基线，与现有 ERP 付款条件对齐）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'crm_customer_payment_term');

-- 联系人状态 / crm_contact_status（固定枚举）
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '联系人状态', 'crm_contact_status', '0', 'admin', sysdate(), 'CRM 联系人状态（固定枚举）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'crm_contact_status');

-- 联系人角色 / crm_contact_decision_role（固定枚举）
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '联系人角色', 'crm_contact_decision_role', '0', 'admin', sysdate(), 'CRM 联系人角色（固定枚举）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'crm_contact_decision_role');

-- 首选联系方式 / crm_contact_preferred_method（固定枚举）
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '首选联系方式', 'crm_contact_preferred_method', '0', 'admin', sysdate(), 'CRM 联系人首选联系方式（固定枚举）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'crm_contact_preferred_method');

-- 地址状态 / crm_address_status（固定枚举）
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '地址状态', 'crm_address_status', '0', 'admin', sysdate(), 'CRM 客户地址状态（固定枚举）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'crm_address_status');

-- 地址类型 / crm_address_type（固定枚举）
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '地址类型', 'crm_address_type', '0', 'admin', sysdate(), 'CRM 客户地址类型（固定枚举）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'crm_address_type');

-- 跟进计划类型 / crm_followup_plan_type（固定枚举）
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '跟进计划类型', 'crm_followup_plan_type', '0', 'admin', sysdate(), 'CRM 跟进计划类型（固定枚举）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'crm_followup_plan_type');

-- 跟进优先级 / crm_followup_priority（固定枚举）
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '跟进优先级', 'crm_followup_priority', '0', 'admin', sysdate(), 'CRM 跟进计划优先级（固定枚举）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'crm_followup_priority');

-- 跟进计划状态 / crm_followup_plan_status（固定枚举）
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '跟进计划状态', 'crm_followup_plan_status', '0', 'admin', sysdate(), 'CRM 跟进计划状态（固定枚举）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'crm_followup_plan_status');

-- 活动类型 / crm_activity_type（固定枚举）
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '活动类型', 'crm_activity_type', '0', 'admin', sysdate(), 'CRM 客户活动类型（固定枚举）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'crm_activity_type');

-- 活动方向 / crm_activity_direction（固定枚举）
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '活动方向', 'crm_activity_direction', '0', 'admin', sysdate(), 'CRM 客户活动方向（固定枚举）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'crm_activity_direction');

-- 活动状态 / crm_activity_status（固定枚举）
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '活动状态', 'crm_activity_status', '0', 'admin', sysdate(), 'CRM 客户活动状态（固定枚举）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'crm_activity_status');

-- 联系人参与角色 / crm_activity_contact_role（固定枚举）
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '联系人参与角色', 'crm_activity_contact_role', '0', 'admin', sysdate(), 'CRM 活动客户联系人参与角色（固定枚举）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'crm_activity_contact_role');

-- 员工参与角色 / crm_activity_employee_role（固定枚举）
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '员工参与角色', 'crm_activity_employee_role', '0', 'admin', sysdate(), 'CRM 活动内部员工参与角色（固定枚举）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'crm_activity_employee_role');

-- 报价状态 / crm_quote_status（固定枚举）
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '报价状态', 'crm_quote_status', '0', 'admin', sysdate(), 'CRM 销售报价状态（固定枚举）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'crm_quote_status');

-- 版本状态 / crm_quote_version_status（固定枚举）
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '版本状态', 'crm_quote_version_status', '0', 'admin', sysdate(), 'CRM 报价版本状态（固定枚举）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'crm_quote_version_status');

-- 客户反馈 / crm_quote_customer_feedback（固定枚举）
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '客户反馈', 'crm_quote_customer_feedback', '0', 'admin', sysdate(), 'CRM 报价客户反馈（固定枚举）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'crm_quote_customer_feedback');

-- 审批状态 / crm_quote_approval_status（固定枚举）
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '审批状态', 'crm_quote_approval_status', '0', 'admin', sysdate(), 'CRM 报价审批状态（固定枚举）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'crm_quote_approval_status');

-- 发送方式 / crm_send_method（固定枚举）
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '发送方式', 'crm_send_method', '0', 'admin', sysdate(), 'CRM 报价发送客户方式（固定枚举）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'crm_send_method');

-- 审批操作 / crm_approval_action（固定枚举）
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '审批操作', 'crm_approval_action', '0', 'admin', sysdate(), 'CRM 审批记录操作类型（固定枚举，报价/合同/开票审批共用）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'crm_approval_action');

-- 合同类型 / crm_contract_type（固定枚举）
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '合同类型', 'crm_contract_type', '0', 'admin', sysdate(), 'CRM 销售合同类型（固定枚举）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'crm_contract_type');

-- 合同状态 / crm_contract_status（固定枚举）
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '合同状态', 'crm_contract_status', '0', 'admin', sysdate(), 'CRM 销售合同状态（固定枚举）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'crm_contract_status');

-- 变更类型 / crm_contract_change_type（固定枚举）
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '变更类型', 'crm_contract_change_type', '0', 'admin', sysdate(), 'CRM 合同变更类型（固定枚举）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'crm_contract_change_type');

-- 变更状态 / crm_contract_change_status（固定枚举）
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '变更状态', 'crm_contract_change_status', '0', 'admin', sysdate(), 'CRM 合同变更状态（固定枚举）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'crm_contract_change_status');

-- 变更操作 / crm_contract_change_action（固定枚举）
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '变更操作', 'crm_contract_change_action', '0', 'admin', sysdate(), 'CRM 合同变更明细操作（固定枚举）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'crm_contract_change_action');

-- 应收计划状态 / crm_receivable_plan_status（固定枚举）
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '应收计划状态', 'crm_receivable_plan_status', '0', 'admin', sysdate(), 'CRM 应收计划状态（固定枚举）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'crm_receivable_plan_status');

-- 调整状态 / crm_adjustment_status（固定枚举）
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '调整状态', 'crm_adjustment_status', '0', 'admin', sysdate(), 'CRM 应收计划调整状态（固定枚举）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'crm_adjustment_status');

-- 申报状态 / crm_payment_status（固定枚举）
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '申报状态', 'crm_payment_status', '0', 'admin', sysdate(), 'CRM 客户付款申报状态（固定枚举）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'crm_payment_status');

-- 付款方式 / crm_payment_method（初始化基线，可扩展）
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '付款方式', 'crm_payment_method', '0', 'admin', sysdate(), 'CRM 客户申报付款方式（初始化字典基线，可按业务扩展）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'crm_payment_method');

-- 催收跟进方式 / crm_collection_followup_type（固定枚举）
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '催收跟进方式', 'crm_collection_followup_type', '0', 'admin', sysdate(), 'CRM 催收跟进方式（固定枚举）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'crm_collection_followup_type');

-- 催收跟进状态 / crm_collection_followup_status（固定枚举）
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '催收跟进状态', 'crm_collection_followup_status', '0', 'admin', sysdate(), 'CRM 催收跟进状态（固定枚举）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'crm_collection_followup_status');

-- 同步状态 / crm_sync_status（固定枚举）
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '同步状态', 'crm_sync_status', '0', 'admin', sysdate(), 'CRM ERP 同步状态（固定枚举，5 张同步表共用）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'crm_sync_status');

-- 申请类型 / crm_invoice_application_type（固定枚举）
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '申请类型', 'crm_invoice_application_type', '0', 'admin', sysdate(), 'CRM 开票申请类型（固定枚举）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'crm_invoice_application_type');

-- 发票类型 / crm_invoice_type（初始化基线，可扩展）
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '发票类型', 'crm_invoice_type', '0', 'admin', sysdate(), 'CRM 发票类型（初始化字典基线，可按业务扩展）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'crm_invoice_type');

-- 抬头类型 / crm_invoice_title_type（固定枚举）
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '抬头类型', 'crm_invoice_title_type', '0', 'admin', sysdate(), 'CRM 发票抬头类型（固定枚举）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'crm_invoice_title_type');

-- 申请状态 / crm_invoice_application_status（固定枚举）
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '申请状态', 'crm_invoice_application_status', '0', 'admin', sysdate(), 'CRM 开票申请状态（固定枚举）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'crm_invoice_application_status');

-- 发票方向 / crm_invoice_direction（固定枚举）
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '发票方向', 'crm_invoice_direction', '0', 'admin', sysdate(), 'CRM ERP 发票方向（固定枚举）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'crm_invoice_direction');

-- ERP发票状态 / crm_invoice_status（固定枚举）
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT 'ERP发票状态', 'crm_invoice_status', '0', 'admin', sysdate(), 'CRM ERP 实际发票状态（固定枚举，只读同步展示）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'crm_invoice_status');

-- 服务类型 / crm_service_ticket_type（固定枚举）
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '服务类型', 'crm_service_ticket_type', '0', 'admin', sysdate(), 'CRM 客户服务类型（固定枚举）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'crm_service_ticket_type');

-- 问题分类 / crm_service_problem_category（初始化基线，可扩展）
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '问题分类', 'crm_service_problem_category', '0', 'admin', sysdate(), 'CRM 客户服务问题分类（初始化字典基线，可按业务扩展）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'crm_service_problem_category');

-- 问题优先级 / crm_service_problem_priority（固定枚举）
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '问题优先级', 'crm_service_problem_priority', '0', 'admin', sysdate(), 'CRM 客户服务问题优先级（固定枚举）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'crm_service_problem_priority');

-- 服务单状态 / crm_service_ticket_status（固定枚举）
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '服务单状态', 'crm_service_ticket_status', '0', 'admin', sysdate(), 'CRM 客户服务单状态（固定枚举）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'crm_service_ticket_status');

-- 处理类型 / crm_service_process_type（固定枚举）
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '处理类型', 'crm_service_process_type', '0', 'admin', sysdate(), 'CRM 客户服务处理类型（固定枚举）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'crm_service_process_type');

-- 满意度等级 / crm_satisfaction_level（固定枚举）
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '满意度等级', 'crm_satisfaction_level', '0', 'admin', sysdate(), 'CRM 客户满意度等级（固定枚举）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'crm_satisfaction_level');

-- ---------------------------------------------------------------------------
-- A.2 字典数据（固定枚举按 DDL 注释；可扩展基线按初始化值）
-- ---------------------------------------------------------------------------

-- 客户类型 crm_customer_type
INSERT INTO sys_dict_data
    (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT t.sort, t.label, t.val, t.dict_type, t.list_class, t.is_default, '0', 'admin', sysdate(), t.remark
FROM (
    SELECT 1 AS sort, '企业' AS label, 'ENTERPRISE' AS val, 'crm_customer_type' AS dict_type, 'primary' AS list_class, 'Y' AS is_default, 'CRM 客户类型（固定枚举）' AS remark
    UNION ALL SELECT 2 AS sort, '个人' AS label, 'INDIVIDUAL' AS val, 'crm_customer_type' AS dict_type, 'info' AS list_class, 'N' AS is_default, 'CRM 客户类型（固定枚举）' AS remark
    UNION ALL SELECT 3 AS sort, '政府/事业单位' AS label, 'GOVERNMENT' AS val, 'crm_customer_type' AS dict_type, 'info' AS list_class, 'N' AS is_default, 'CRM 客户类型（固定枚举）' AS remark
    UNION ALL SELECT 4 AS sort, '其他' AS label, 'OTHER' AS val, 'crm_customer_type' AS dict_type, 'info' AS list_class, 'N' AS is_default, 'CRM 客户类型（固定枚举）' AS remark
) t
WHERE NOT EXISTS (
    SELECT 1 FROM sys_dict_data d WHERE d.dict_type = 'crm_customer_type' AND d.dict_value = t.val
);

-- 客户状态 crm_customer_status
INSERT INTO sys_dict_data
    (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT t.sort, t.label, t.val, t.dict_type, t.list_class, t.is_default, '0', 'admin', sysdate(), t.remark
FROM (
    SELECT 1 AS sort, '正常' AS label, 'ACTIVE' AS val, 'crm_customer_status' AS dict_type, 'success' AS list_class, 'Y' AS is_default, 'CRM 客户状态（固定枚举）' AS remark
    UNION ALL SELECT 2 AS sort, '停用' AS label, 'INACTIVE' AS val, 'crm_customer_status' AS dict_type, 'danger' AS list_class, 'N' AS is_default, 'CRM 客户状态（固定枚举）' AS remark
) t
WHERE NOT EXISTS (
    SELECT 1 FROM sys_dict_data d WHERE d.dict_type = 'crm_customer_status' AND d.dict_value = t.val
);

-- 客户来源 crm_customer_source
INSERT INTO sys_dict_data
    (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT t.sort, t.label, t.val, t.dict_type, t.list_class, t.is_default, '0', 'admin', sysdate(), t.remark
FROM (
    SELECT 1 AS sort, '展会' AS label, 'EXHIBITION' AS val, 'crm_customer_source' AS dict_type, 'primary' AS list_class, 'N' AS is_default, 'CRM 客户来源（初始化字典基线，可按业务扩展）' AS remark
    UNION ALL SELECT 2 AS sort, '客户转介绍' AS label, 'REFERRAL' AS val, 'crm_customer_source' AS dict_type, 'success' AS list_class, 'N' AS is_default, 'CRM 客户来源（初始化字典基线，可按业务扩展）' AS remark
    UNION ALL SELECT 3 AS sort, '官网/线上' AS label, 'WEBSITE' AS val, 'crm_customer_source' AS dict_type, 'info' AS list_class, 'N' AS is_default, 'CRM 客户来源（初始化字典基线，可按业务扩展）' AS remark
    UNION ALL SELECT 4 AS sort, '电话开发' AS label, 'PHONE' AS val, 'crm_customer_source' AS dict_type, 'info' AS list_class, 'N' AS is_default, 'CRM 客户来源（初始化字典基线，可按业务扩展）' AS remark
    UNION ALL SELECT 5 AS sort, '拜访开发' AS label, 'VISIT' AS val, 'crm_customer_source' AS dict_type, 'info' AS list_class, 'N' AS is_default, 'CRM 客户来源（初始化字典基线，可按业务扩展）' AS remark
    UNION ALL SELECT 6 AS sort, '广告推广' AS label, 'ADVERTISING' AS val, 'crm_customer_source' AS dict_type, 'info' AS list_class, 'N' AS is_default, 'CRM 客户来源（初始化字典基线，可按业务扩展）' AS remark
    UNION ALL SELECT 7 AS sort, '合作伙伴' AS label, 'PARTNER' AS val, 'crm_customer_source' AS dict_type, 'primary' AS list_class, 'N' AS is_default, 'CRM 客户来源（初始化字典基线，可按业务扩展）' AS remark
    UNION ALL SELECT 8 AS sort, '其他' AS label, 'OTHER' AS val, 'crm_customer_source' AS dict_type, 'info' AS list_class, 'N' AS is_default, 'CRM 客户来源（初始化字典基线，可按业务扩展）' AS remark
) t
WHERE NOT EXISTS (
    SELECT 1 FROM sys_dict_data d WHERE d.dict_type = 'crm_customer_source' AND d.dict_value = t.val
);

-- 客户分类 crm_customer_category
INSERT INTO sys_dict_data
    (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT t.sort, t.label, t.val, t.dict_type, t.list_class, t.is_default, '0', 'admin', sysdate(), t.remark
FROM (
    SELECT 1 AS sort, '制造业' AS label, 'MANUFACTURING' AS val, 'crm_customer_category' AS dict_type, 'primary' AS list_class, 'N' AS is_default, 'CRM 客户分类（初始化字典基线，可按业务扩展）' AS remark
    UNION ALL SELECT 2 AS sort, '科技业' AS label, 'TECHNOLOGY' AS val, 'crm_customer_category' AS dict_type, 'success' AS list_class, 'N' AS is_default, 'CRM 客户分类（初始化字典基线，可按业务扩展）' AS remark
    UNION ALL SELECT 3 AS sort, '贸易业' AS label, 'TRADE' AS val, 'crm_customer_category' AS dict_type, 'info' AS list_class, 'N' AS is_default, 'CRM 客户分类（初始化字典基线，可按业务扩展）' AS remark
    UNION ALL SELECT 4 AS sort, '服务业' AS label, 'SERVICE' AS val, 'crm_customer_category' AS dict_type, 'info' AS list_class, 'N' AS is_default, 'CRM 客户分类（初始化字典基线，可按业务扩展）' AS remark
    UNION ALL SELECT 5 AS sort, '其他' AS label, 'OTHER' AS val, 'crm_customer_category' AS dict_type, 'info' AS list_class, 'N' AS is_default, 'CRM 客户分类（初始化字典基线，可按业务扩展）' AS remark
) t
WHERE NOT EXISTS (
    SELECT 1 FROM sys_dict_data d WHERE d.dict_type = 'crm_customer_category' AND d.dict_value = t.val
);

-- 客户等级 crm_customer_level
INSERT INTO sys_dict_data
    (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT t.sort, t.label, t.val, t.dict_type, t.list_class, t.is_default, '0', 'admin', sysdate(), t.remark
FROM (
    SELECT 1 AS sort, 'A级-核心' AS label, 'A' AS val, 'crm_customer_level' AS dict_type, 'success' AS list_class, 'N' AS is_default, 'CRM 客户等级（初始化字典基线，与现有 ERP 客户分级 A/B/C/D 对齐）' AS remark
    UNION ALL SELECT 2 AS sort, 'B级-重点' AS label, 'B' AS val, 'crm_customer_level' AS dict_type, 'primary' AS list_class, 'N' AS is_default, 'CRM 客户等级（初始化字典基线，与现有 ERP 客户分级 A/B/C/D 对齐）' AS remark
    UNION ALL SELECT 3 AS sort, 'C级-普通' AS label, 'C' AS val, 'crm_customer_level' AS dict_type, 'info' AS list_class, 'N' AS is_default, 'CRM 客户等级（初始化字典基线，与现有 ERP 客户分级 A/B/C/D 对齐）' AS remark
    UNION ALL SELECT 4 AS sort, 'D级-潜在' AS label, 'D' AS val, 'crm_customer_level' AS dict_type, 'warning' AS list_class, 'N' AS is_default, 'CRM 客户等级（初始化字典基线，与现有 ERP 客户分级 A/B/C/D 对齐）' AS remark
) t
WHERE NOT EXISTS (
    SELECT 1 FROM sys_dict_data d WHERE d.dict_type = 'crm_customer_level' AND d.dict_value = t.val
);

-- 默认付款条件 crm_customer_payment_term
INSERT INTO sys_dict_data
    (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT t.sort, t.label, t.val, t.dict_type, t.list_class, t.is_default, '0', 'admin', sysdate(), t.remark
FROM (
    SELECT 1 AS sort, '款到发货' AS label, 'COD' AS val, 'crm_customer_payment_term' AS dict_type, 'success' AS list_class, 'N' AS is_default, 'CRM 客户默认付款条件（初始化字典基线，与现有 ERP 付款条件对齐）' AS remark
    UNION ALL SELECT 2 AS sort, '月结30天' AS label, 'NET30' AS val, 'crm_customer_payment_term' AS dict_type, 'primary' AS list_class, 'N' AS is_default, 'CRM 客户默认付款条件（初始化字典基线，与现有 ERP 付款条件对齐）' AS remark
    UNION ALL SELECT 3 AS sort, '月结60天' AS label, 'NET60' AS val, 'crm_customer_payment_term' AS dict_type, 'info' AS list_class, 'N' AS is_default, 'CRM 客户默认付款条件（初始化字典基线，与现有 ERP 付款条件对齐）' AS remark
    UNION ALL SELECT 4 AS sort, '月结90天' AS label, 'NET90' AS val, 'crm_customer_payment_term' AS dict_type, 'warning' AS list_class, 'N' AS is_default, 'CRM 客户默认付款条件（初始化字典基线，与现有 ERP 付款条件对齐）' AS remark
) t
WHERE NOT EXISTS (
    SELECT 1 FROM sys_dict_data d WHERE d.dict_type = 'crm_customer_payment_term' AND d.dict_value = t.val
);

-- 联系人状态 crm_contact_status
INSERT INTO sys_dict_data
    (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT t.sort, t.label, t.val, t.dict_type, t.list_class, t.is_default, '0', 'admin', sysdate(), t.remark
FROM (
    SELECT 1 AS sort, '正常' AS label, 'ACTIVE' AS val, 'crm_contact_status' AS dict_type, 'success' AS list_class, 'Y' AS is_default, 'CRM 联系人状态（固定枚举）' AS remark
    UNION ALL SELECT 2 AS sort, '停用' AS label, 'INACTIVE' AS val, 'crm_contact_status' AS dict_type, 'danger' AS list_class, 'N' AS is_default, 'CRM 联系人状态（固定枚举）' AS remark
) t
WHERE NOT EXISTS (
    SELECT 1 FROM sys_dict_data d WHERE d.dict_type = 'crm_contact_status' AND d.dict_value = t.val
);

-- 联系人角色 crm_contact_decision_role
INSERT INTO sys_dict_data
    (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT t.sort, t.label, t.val, t.dict_type, t.list_class, t.is_default, '0', 'admin', sysdate(), t.remark
FROM (
    SELECT 1 AS sort, '决策人' AS label, 'DECISION' AS val, 'crm_contact_decision_role' AS dict_type, 'primary' AS list_class, 'N' AS is_default, 'CRM 联系人角色（固定枚举）' AS remark
    UNION ALL SELECT 2 AS sort, '技术负责人' AS label, 'TECHNICAL' AS val, 'crm_contact_decision_role' AS dict_type, 'primary' AS list_class, 'N' AS is_default, 'CRM 联系人角色（固定枚举）' AS remark
    UNION ALL SELECT 3 AS sort, '采购负责人' AS label, 'PURCHASING' AS val, 'crm_contact_decision_role' AS dict_type, 'success' AS list_class, 'N' AS is_default, 'CRM 联系人角色（固定枚举）' AS remark
    UNION ALL SELECT 4 AS sort, '财务负责人' AS label, 'FINANCE' AS val, 'crm_contact_decision_role' AS dict_type, 'warning' AS list_class, 'N' AS is_default, 'CRM 联系人角色（固定枚举）' AS remark
    UNION ALL SELECT 5 AS sort, '使用人' AS label, 'USER' AS val, 'crm_contact_decision_role' AS dict_type, 'info' AS list_class, 'N' AS is_default, 'CRM 联系人角色（固定枚举）' AS remark
    UNION ALL SELECT 6 AS sort, '其他' AS label, 'OTHER' AS val, 'crm_contact_decision_role' AS dict_type, 'info' AS list_class, 'N' AS is_default, 'CRM 联系人角色（固定枚举）' AS remark
) t
WHERE NOT EXISTS (
    SELECT 1 FROM sys_dict_data d WHERE d.dict_type = 'crm_contact_decision_role' AND d.dict_value = t.val
);

-- 首选联系方式 crm_contact_preferred_method
INSERT INTO sys_dict_data
    (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT t.sort, t.label, t.val, t.dict_type, t.list_class, t.is_default, '0', 'admin', sysdate(), t.remark
FROM (
    SELECT 1 AS sort, '电话' AS label, 'PHONE' AS val, 'crm_contact_preferred_method' AS dict_type, 'primary' AS list_class, 'N' AS is_default, 'CRM 联系人首选联系方式（固定枚举）' AS remark
    UNION ALL SELECT 2 AS sort, '邮件' AS label, 'EMAIL' AS val, 'crm_contact_preferred_method' AS dict_type, 'info' AS list_class, 'N' AS is_default, 'CRM 联系人首选联系方式（固定枚举）' AS remark
    UNION ALL SELECT 3 AS sort, '微信' AS label, 'WECHAT' AS val, 'crm_contact_preferred_method' AS dict_type, 'success' AS list_class, 'N' AS is_default, 'CRM 联系人首选联系方式（固定枚举）' AS remark
    UNION ALL SELECT 4 AS sort, '其他' AS label, 'OTHER' AS val, 'crm_contact_preferred_method' AS dict_type, 'info' AS list_class, 'N' AS is_default, 'CRM 联系人首选联系方式（固定枚举）' AS remark
) t
WHERE NOT EXISTS (
    SELECT 1 FROM sys_dict_data d WHERE d.dict_type = 'crm_contact_preferred_method' AND d.dict_value = t.val
);

-- 地址状态 crm_address_status
INSERT INTO sys_dict_data
    (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT t.sort, t.label, t.val, t.dict_type, t.list_class, t.is_default, '0', 'admin', sysdate(), t.remark
FROM (
    SELECT 1 AS sort, '正常' AS label, 'ACTIVE' AS val, 'crm_address_status' AS dict_type, 'success' AS list_class, 'Y' AS is_default, 'CRM 客户地址状态（固定枚举）' AS remark
    UNION ALL SELECT 2 AS sort, '停用' AS label, 'INACTIVE' AS val, 'crm_address_status' AS dict_type, 'danger' AS list_class, 'N' AS is_default, 'CRM 客户地址状态（固定枚举）' AS remark
) t
WHERE NOT EXISTS (
    SELECT 1 FROM sys_dict_data d WHERE d.dict_type = 'crm_address_status' AND d.dict_value = t.val
);

-- 地址类型 crm_address_type
INSERT INTO sys_dict_data
    (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT t.sort, t.label, t.val, t.dict_type, t.list_class, t.is_default, '0', 'admin', sysdate(), t.remark
FROM (
    SELECT 1 AS sort, '注册地址' AS label, 'REGISTERED' AS val, 'crm_address_type' AS dict_type, 'info' AS list_class, 'N' AS is_default, 'CRM 客户地址类型（固定枚举）' AS remark
    UNION ALL SELECT 2 AS sort, '办公地址' AS label, 'OFFICE' AS val, 'crm_address_type' AS dict_type, 'primary' AS list_class, 'N' AS is_default, 'CRM 客户地址类型（固定枚举）' AS remark
    UNION ALL SELECT 3 AS sort, '收货地址' AS label, 'SHIPPING' AS val, 'crm_address_type' AS dict_type, 'success' AS list_class, 'N' AS is_default, 'CRM 客户地址类型（固定枚举）' AS remark
    UNION ALL SELECT 4 AS sort, '开票地址' AS label, 'BILLING' AS val, 'crm_address_type' AS dict_type, 'warning' AS list_class, 'N' AS is_default, 'CRM 客户地址类型（固定枚举）' AS remark
    UNION ALL SELECT 5 AS sort, '工厂地址' AS label, 'FACTORY' AS val, 'crm_address_type' AS dict_type, 'primary' AS list_class, 'N' AS is_default, 'CRM 客户地址类型（固定枚举）' AS remark
    UNION ALL SELECT 6 AS sort, '其他' AS label, 'OTHER' AS val, 'crm_address_type' AS dict_type, 'info' AS list_class, 'N' AS is_default, 'CRM 客户地址类型（固定枚举）' AS remark
) t
WHERE NOT EXISTS (
    SELECT 1 FROM sys_dict_data d WHERE d.dict_type = 'crm_address_type' AND d.dict_value = t.val
);

-- 跟进计划类型 crm_followup_plan_type
INSERT INTO sys_dict_data
    (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT t.sort, t.label, t.val, t.dict_type, t.list_class, t.is_default, '0', 'admin', sysdate(), t.remark
FROM (
    SELECT 1 AS sort, '上门拜访' AS label, 'VISIT' AS val, 'crm_followup_plan_type' AS dict_type, 'primary' AS list_class, 'N' AS is_default, 'CRM 跟进计划类型（固定枚举）' AS remark
    UNION ALL SELECT 2 AS sort, '电话沟通' AS label, 'CALL' AS val, 'crm_followup_plan_type' AS dict_type, 'success' AS list_class, 'N' AS is_default, 'CRM 跟进计划类型（固定枚举）' AS remark
    UNION ALL SELECT 3 AS sort, '会议' AS label, 'MEETING' AS val, 'crm_followup_plan_type' AS dict_type, 'info' AS list_class, 'N' AS is_default, 'CRM 跟进计划类型（固定枚举）' AS remark
    UNION ALL SELECT 4 AS sort, '邮件沟通' AS label, 'EMAIL' AS val, 'crm_followup_plan_type' AS dict_type, 'info' AS list_class, 'N' AS is_default, 'CRM 跟进计划类型（固定枚举）' AS remark
    UNION ALL SELECT 5 AS sort, '线上沟通' AS label, 'ONLINE' AS val, 'crm_followup_plan_type' AS dict_type, 'info' AS list_class, 'N' AS is_default, 'CRM 跟进计划类型（固定枚举）' AS remark
    UNION ALL SELECT 6 AS sort, '其他' AS label, 'OTHER' AS val, 'crm_followup_plan_type' AS dict_type, 'info' AS list_class, 'N' AS is_default, 'CRM 跟进计划类型（固定枚举）' AS remark
) t
WHERE NOT EXISTS (
    SELECT 1 FROM sys_dict_data d WHERE d.dict_type = 'crm_followup_plan_type' AND d.dict_value = t.val
);

-- 跟进优先级 crm_followup_priority
INSERT INTO sys_dict_data
    (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT t.sort, t.label, t.val, t.dict_type, t.list_class, t.is_default, '0', 'admin', sysdate(), t.remark
FROM (
    SELECT 1 AS sort, '低' AS label, 'LOW' AS val, 'crm_followup_priority' AS dict_type, 'info' AS list_class, 'N' AS is_default, 'CRM 跟进计划优先级（固定枚举）' AS remark
    UNION ALL SELECT 2 AS sort, '普通' AS label, 'NORMAL' AS val, 'crm_followup_priority' AS dict_type, 'primary' AS list_class, 'Y' AS is_default, 'CRM 跟进计划优先级（固定枚举）' AS remark
    UNION ALL SELECT 3 AS sort, '高' AS label, 'HIGH' AS val, 'crm_followup_priority' AS dict_type, 'warning' AS list_class, 'N' AS is_default, 'CRM 跟进计划优先级（固定枚举）' AS remark
    UNION ALL SELECT 4 AS sort, '紧急' AS label, 'URGENT' AS val, 'crm_followup_priority' AS dict_type, 'danger' AS list_class, 'N' AS is_default, 'CRM 跟进计划优先级（固定枚举）' AS remark
) t
WHERE NOT EXISTS (
    SELECT 1 FROM sys_dict_data d WHERE d.dict_type = 'crm_followup_priority' AND d.dict_value = t.val
);

-- 跟进计划状态 crm_followup_plan_status
INSERT INTO sys_dict_data
    (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT t.sort, t.label, t.val, t.dict_type, t.list_class, t.is_default, '0', 'admin', sysdate(), t.remark
FROM (
    SELECT 1 AS sort, '待处理' AS label, 'PENDING' AS val, 'crm_followup_plan_status' AS dict_type, 'warning' AS list_class, 'Y' AS is_default, 'CRM 跟进计划状态（固定枚举）' AS remark
    UNION ALL SELECT 2 AS sort, '进行中' AS label, 'IN_PROGRESS' AS val, 'crm_followup_plan_status' AS dict_type, 'primary' AS list_class, 'N' AS is_default, 'CRM 跟进计划状态（固定枚举）' AS remark
    UNION ALL SELECT 3 AS sort, '已完成' AS label, 'COMPLETED' AS val, 'crm_followup_plan_status' AS dict_type, 'success' AS list_class, 'N' AS is_default, 'CRM 跟进计划状态（固定枚举）' AS remark
    UNION ALL SELECT 4 AS sort, '已取消' AS label, 'CANCELLED' AS val, 'crm_followup_plan_status' AS dict_type, 'danger' AS list_class, 'N' AS is_default, 'CRM 跟进计划状态（固定枚举）' AS remark
) t
WHERE NOT EXISTS (
    SELECT 1 FROM sys_dict_data d WHERE d.dict_type = 'crm_followup_plan_status' AND d.dict_value = t.val
);

-- 活动类型 crm_activity_type
INSERT INTO sys_dict_data
    (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT t.sort, t.label, t.val, t.dict_type, t.list_class, t.is_default, '0', 'admin', sysdate(), t.remark
FROM (
    SELECT 1 AS sort, '上门拜访' AS label, 'VISIT' AS val, 'crm_activity_type' AS dict_type, 'primary' AS list_class, 'N' AS is_default, 'CRM 客户活动类型（固定枚举）' AS remark
    UNION ALL SELECT 2 AS sort, '电话沟通' AS label, 'CALL' AS val, 'crm_activity_type' AS dict_type, 'success' AS list_class, 'N' AS is_default, 'CRM 客户活动类型（固定枚举）' AS remark
    UNION ALL SELECT 3 AS sort, '会议' AS label, 'MEETING' AS val, 'crm_activity_type' AS dict_type, 'info' AS list_class, 'N' AS is_default, 'CRM 客户活动类型（固定枚举）' AS remark
    UNION ALL SELECT 4 AS sort, '邮件沟通' AS label, 'EMAIL' AS val, 'crm_activity_type' AS dict_type, 'info' AS list_class, 'N' AS is_default, 'CRM 客户活动类型（固定枚举）' AS remark
    UNION ALL SELECT 5 AS sort, '线上沟通' AS label, 'ONLINE' AS val, 'crm_activity_type' AS dict_type, 'info' AS list_class, 'N' AS is_default, 'CRM 客户活动类型（固定枚举）' AS remark
    UNION ALL SELECT 6 AS sort, '其他' AS label, 'OTHER' AS val, 'crm_activity_type' AS dict_type, 'info' AS list_class, 'N' AS is_default, 'CRM 客户活动类型（固定枚举）' AS remark
) t
WHERE NOT EXISTS (
    SELECT 1 FROM sys_dict_data d WHERE d.dict_type = 'crm_activity_type' AND d.dict_value = t.val
);

-- 活动方向 crm_activity_direction
INSERT INTO sys_dict_data
    (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT t.sort, t.label, t.val, t.dict_type, t.list_class, t.is_default, '0', 'admin', sysdate(), t.remark
FROM (
    SELECT 1 AS sort, '主动发出' AS label, 'OUTBOUND' AS val, 'crm_activity_direction' AS dict_type, 'primary' AS list_class, 'N' AS is_default, 'CRM 客户活动方向（固定枚举）' AS remark
    UNION ALL SELECT 2 AS sort, '客户发起' AS label, 'INBOUND' AS val, 'crm_activity_direction' AS dict_type, 'success' AS list_class, 'N' AS is_default, 'CRM 客户活动方向（固定枚举）' AS remark
) t
WHERE NOT EXISTS (
    SELECT 1 FROM sys_dict_data d WHERE d.dict_type = 'crm_activity_direction' AND d.dict_value = t.val
);

-- 活动状态 crm_activity_status
INSERT INTO sys_dict_data
    (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT t.sort, t.label, t.val, t.dict_type, t.list_class, t.is_default, '0', 'admin', sysdate(), t.remark
FROM (
    SELECT 1 AS sort, '正常' AS label, 'NORMAL' AS val, 'crm_activity_status' AS dict_type, 'success' AS list_class, 'Y' AS is_default, 'CRM 客户活动状态（固定枚举）' AS remark
    UNION ALL SELECT 2 AS sort, '已作废' AS label, 'VOIDED' AS val, 'crm_activity_status' AS dict_type, 'danger' AS list_class, 'N' AS is_default, 'CRM 客户活动状态（固定枚举）' AS remark
) t
WHERE NOT EXISTS (
    SELECT 1 FROM sys_dict_data d WHERE d.dict_type = 'crm_activity_status' AND d.dict_value = t.val
);

-- 联系人参与角色 crm_activity_contact_role
INSERT INTO sys_dict_data
    (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT t.sort, t.label, t.val, t.dict_type, t.list_class, t.is_default, '0', 'admin', sysdate(), t.remark
FROM (
    SELECT 1 AS sort, '主要联系人' AS label, 'PRIMARY' AS val, 'crm_activity_contact_role' AS dict_type, 'success' AS list_class, 'N' AS is_default, 'CRM 活动客户联系人参与角色（固定枚举）' AS remark
    UNION ALL SELECT 2 AS sort, '参与人' AS label, 'ATTENDEE' AS val, 'crm_activity_contact_role' AS dict_type, 'info' AS list_class, 'Y' AS is_default, 'CRM 活动客户联系人参与角色（固定枚举）' AS remark
    UNION ALL SELECT 3 AS sort, '决策人' AS label, 'DECISION' AS val, 'crm_activity_contact_role' AS dict_type, 'primary' AS list_class, 'N' AS is_default, 'CRM 活动客户联系人参与角色（固定枚举）' AS remark
    UNION ALL SELECT 4 AS sort, '技术负责人' AS label, 'TECHNICAL' AS val, 'crm_activity_contact_role' AS dict_type, 'primary' AS list_class, 'N' AS is_default, 'CRM 活动客户联系人参与角色（固定枚举）' AS remark
    UNION ALL SELECT 5 AS sort, '其他' AS label, 'OTHER' AS val, 'crm_activity_contact_role' AS dict_type, 'info' AS list_class, 'N' AS is_default, 'CRM 活动客户联系人参与角色（固定枚举）' AS remark
) t
WHERE NOT EXISTS (
    SELECT 1 FROM sys_dict_data d WHERE d.dict_type = 'crm_activity_contact_role' AND d.dict_value = t.val
);

-- 员工参与角色 crm_activity_employee_role
INSERT INTO sys_dict_data
    (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT t.sort, t.label, t.val, t.dict_type, t.list_class, t.is_default, '0', 'admin', sysdate(), t.remark
FROM (
    SELECT 1 AS sort, '负责人' AS label, 'OWNER' AS val, 'crm_activity_employee_role' AS dict_type, 'primary' AS list_class, 'N' AS is_default, 'CRM 活动内部员工参与角色（固定枚举）' AS remark
    UNION ALL SELECT 2 AS sort, '参与人' AS label, 'ATTENDEE' AS val, 'crm_activity_employee_role' AS dict_type, 'info' AS list_class, 'Y' AS is_default, 'CRM 活动内部员工参与角色（固定枚举）' AS remark
    UNION ALL SELECT 3 AS sort, '协助人' AS label, 'ASSISTANT' AS val, 'crm_activity_employee_role' AS dict_type, 'success' AS list_class, 'N' AS is_default, 'CRM 活动内部员工参与角色（固定枚举）' AS remark
    UNION ALL SELECT 4 AS sort, '其他' AS label, 'OTHER' AS val, 'crm_activity_employee_role' AS dict_type, 'info' AS list_class, 'N' AS is_default, 'CRM 活动内部员工参与角色（固定枚举）' AS remark
) t
WHERE NOT EXISTS (
    SELECT 1 FROM sys_dict_data d WHERE d.dict_type = 'crm_activity_employee_role' AND d.dict_value = t.val
);

-- 报价状态 crm_quote_status
INSERT INTO sys_dict_data
    (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT t.sort, t.label, t.val, t.dict_type, t.list_class, t.is_default, '0', 'admin', sysdate(), t.remark
FROM (
    SELECT 1 AS sort, '草稿' AS label, 'DRAFT' AS val, 'crm_quote_status' AS dict_type, 'info' AS list_class, 'Y' AS is_default, 'CRM 销售报价状态（固定枚举）' AS remark
    UNION ALL SELECT 2 AS sort, '生效' AS label, 'ACTIVE' AS val, 'crm_quote_status' AS dict_type, 'success' AS list_class, 'N' AS is_default, 'CRM 销售报价状态（固定枚举）' AS remark
    UNION ALL SELECT 3 AS sort, '已关闭' AS label, 'CLOSED' AS val, 'crm_quote_status' AS dict_type, 'warning' AS list_class, 'N' AS is_default, 'CRM 销售报价状态（固定枚举）' AS remark
) t
WHERE NOT EXISTS (
    SELECT 1 FROM sys_dict_data d WHERE d.dict_type = 'crm_quote_status' AND d.dict_value = t.val
);

-- 版本状态 crm_quote_version_status
INSERT INTO sys_dict_data
    (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT t.sort, t.label, t.val, t.dict_type, t.list_class, t.is_default, '0', 'admin', sysdate(), t.remark
FROM (
    SELECT 1 AS sort, '草稿' AS label, 'DRAFT' AS val, 'crm_quote_version_status' AS dict_type, 'info' AS list_class, 'Y' AS is_default, 'CRM 报价版本状态（固定枚举）' AS remark
    UNION ALL SELECT 2 AS sort, '已提交' AS label, 'SUBMITTED' AS val, 'crm_quote_version_status' AS dict_type, 'primary' AS list_class, 'N' AS is_default, 'CRM 报价版本状态（固定枚举）' AS remark
    UNION ALL SELECT 3 AS sort, '已确认' AS label, 'CONFIRMED' AS val, 'crm_quote_version_status' AS dict_type, 'success' AS list_class, 'N' AS is_default, 'CRM 报价版本状态（固定枚举）' AS remark
    UNION ALL SELECT 4 AS sort, '已驳回' AS label, 'REJECTED' AS val, 'crm_quote_version_status' AS dict_type, 'danger' AS list_class, 'N' AS is_default, 'CRM 报价版本状态（固定枚举）' AS remark
    UNION ALL SELECT 5 AS sort, '已过期' AS label, 'EXPIRED' AS val, 'crm_quote_version_status' AS dict_type, 'warning' AS list_class, 'N' AS is_default, 'CRM 报价版本状态（固定枚举）' AS remark
) t
WHERE NOT EXISTS (
    SELECT 1 FROM sys_dict_data d WHERE d.dict_type = 'crm_quote_version_status' AND d.dict_value = t.val
);

-- 客户反馈 crm_quote_customer_feedback
INSERT INTO sys_dict_data
    (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT t.sort, t.label, t.val, t.dict_type, t.list_class, t.is_default, '0', 'admin', sysdate(), t.remark
FROM (
    SELECT 1 AS sort, '未发送' AS label, 'NOT_SENT' AS val, 'crm_quote_customer_feedback' AS dict_type, 'info' AS list_class, 'Y' AS is_default, 'CRM 报价客户反馈（固定枚举）' AS remark
    UNION ALL SELECT 2 AS sort, '待反馈' AS label, 'PENDING' AS val, 'crm_quote_customer_feedback' AS dict_type, 'warning' AS list_class, 'N' AS is_default, 'CRM 报价客户反馈（固定枚举）' AS remark
    UNION ALL SELECT 3 AS sort, '已接受' AS label, 'ACCEPTED' AS val, 'crm_quote_customer_feedback' AS dict_type, 'success' AS list_class, 'N' AS is_default, 'CRM 报价客户反馈（固定枚举）' AS remark
    UNION ALL SELECT 4 AS sort, '已拒绝' AS label, 'REJECTED' AS val, 'crm_quote_customer_feedback' AS dict_type, 'danger' AS list_class, 'N' AS is_default, 'CRM 报价客户反馈（固定枚举）' AS remark
    UNION ALL SELECT 5 AS sort, '要求修改' AS label, 'REVISION_REQUESTED' AS val, 'crm_quote_customer_feedback' AS dict_type, 'warning' AS list_class, 'N' AS is_default, 'CRM 报价客户反馈（固定枚举）' AS remark
) t
WHERE NOT EXISTS (
    SELECT 1 FROM sys_dict_data d WHERE d.dict_type = 'crm_quote_customer_feedback' AND d.dict_value = t.val
);

-- 审批状态 crm_quote_approval_status
INSERT INTO sys_dict_data
    (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT t.sort, t.label, t.val, t.dict_type, t.list_class, t.is_default, '0', 'admin', sysdate(), t.remark
FROM (
    SELECT 1 AS sort, '无需审批' AS label, 'NOT_REQUIRED' AS val, 'crm_quote_approval_status' AS dict_type, 'info' AS list_class, 'Y' AS is_default, 'CRM 报价审批状态（固定枚举）' AS remark
    UNION ALL SELECT 2 AS sort, '待审批' AS label, 'PENDING' AS val, 'crm_quote_approval_status' AS dict_type, 'warning' AS list_class, 'N' AS is_default, 'CRM 报价审批状态（固定枚举）' AS remark
    UNION ALL SELECT 3 AS sort, '已通过' AS label, 'APPROVED' AS val, 'crm_quote_approval_status' AS dict_type, 'success' AS list_class, 'N' AS is_default, 'CRM 报价审批状态（固定枚举）' AS remark
    UNION ALL SELECT 4 AS sort, '已驳回' AS label, 'REJECTED' AS val, 'crm_quote_approval_status' AS dict_type, 'danger' AS list_class, 'N' AS is_default, 'CRM 报价审批状态（固定枚举）' AS remark
) t
WHERE NOT EXISTS (
    SELECT 1 FROM sys_dict_data d WHERE d.dict_type = 'crm_quote_approval_status' AND d.dict_value = t.val
);

-- 发送方式 crm_send_method
INSERT INTO sys_dict_data
    (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT t.sort, t.label, t.val, t.dict_type, t.list_class, t.is_default, '0', 'admin', sysdate(), t.remark
FROM (
    SELECT 1 AS sort, '邮件' AS label, 'EMAIL' AS val, 'crm_send_method' AS dict_type, 'info' AS list_class, 'N' AS is_default, 'CRM 报价发送客户方式（固定枚举）' AS remark
    UNION ALL SELECT 2 AS sort, '传真' AS label, 'FAX' AS val, 'crm_send_method' AS dict_type, 'info' AS list_class, 'N' AS is_default, 'CRM 报价发送客户方式（固定枚举）' AS remark
    UNION ALL SELECT 3 AS sort, '微信' AS label, 'WECHAT' AS val, 'crm_send_method' AS dict_type, 'success' AS list_class, 'N' AS is_default, 'CRM 报价发送客户方式（固定枚举）' AS remark
    UNION ALL SELECT 4 AS sort, '其他' AS label, 'OTHER' AS val, 'crm_send_method' AS dict_type, 'info' AS list_class, 'N' AS is_default, 'CRM 报价发送客户方式（固定枚举）' AS remark
) t
WHERE NOT EXISTS (
    SELECT 1 FROM sys_dict_data d WHERE d.dict_type = 'crm_send_method' AND d.dict_value = t.val
);

-- 审批操作 crm_approval_action
INSERT INTO sys_dict_data
    (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT t.sort, t.label, t.val, t.dict_type, t.list_class, t.is_default, '0', 'admin', sysdate(), t.remark
FROM (
    SELECT 1 AS sort, '提交' AS label, 'SUBMIT' AS val, 'crm_approval_action' AS dict_type, 'primary' AS list_class, 'N' AS is_default, 'CRM 审批记录操作类型（固定枚举，报价/合同/开票审批共用）' AS remark
    UNION ALL SELECT 2 AS sort, '批准' AS label, 'APPROVE' AS val, 'crm_approval_action' AS dict_type, 'success' AS list_class, 'N' AS is_default, 'CRM 审批记录操作类型（固定枚举，报价/合同/开票审批共用）' AS remark
    UNION ALL SELECT 3 AS sort, '驳回' AS label, 'REJECT' AS val, 'crm_approval_action' AS dict_type, 'danger' AS list_class, 'N' AS is_default, 'CRM 审批记录操作类型（固定枚举，报价/合同/开票审批共用）' AS remark
    UNION ALL SELECT 4 AS sort, '撤回' AS label, 'WITHDRAW' AS val, 'crm_approval_action' AS dict_type, 'warning' AS list_class, 'N' AS is_default, 'CRM 审批记录操作类型（固定枚举，报价/合同/开票审批共用）' AS remark
) t
WHERE NOT EXISTS (
    SELECT 1 FROM sys_dict_data d WHERE d.dict_type = 'crm_approval_action' AND d.dict_value = t.val
);

-- 合同类型 crm_contract_type
INSERT INTO sys_dict_data
    (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT t.sort, t.label, t.val, t.dict_type, t.list_class, t.is_default, '0', 'admin', sysdate(), t.remark
FROM (
    SELECT 1 AS sort, '销售合同' AS label, 'SALES' AS val, 'crm_contract_type' AS dict_type, 'primary' AS list_class, 'Y' AS is_default, 'CRM 销售合同类型（固定枚举）' AS remark
    UNION ALL SELECT 2 AS sort, '其他合同' AS label, 'OTHER' AS val, 'crm_contract_type' AS dict_type, 'info' AS list_class, 'N' AS is_default, 'CRM 销售合同类型（固定枚举）' AS remark
) t
WHERE NOT EXISTS (
    SELECT 1 FROM sys_dict_data d WHERE d.dict_type = 'crm_contract_type' AND d.dict_value = t.val
);

-- 合同状态 crm_contract_status
INSERT INTO sys_dict_data
    (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT t.sort, t.label, t.val, t.dict_type, t.list_class, t.is_default, '0', 'admin', sysdate(), t.remark
FROM (
    SELECT 1 AS sort, '草稿' AS label, 'DRAFT' AS val, 'crm_contract_status' AS dict_type, 'info' AS list_class, 'Y' AS is_default, 'CRM 销售合同状态（固定枚举）' AS remark
    UNION ALL SELECT 2 AS sort, '待审批' AS label, 'PENDING_APPROVAL' AS val, 'crm_contract_status' AS dict_type, 'warning' AS list_class, 'N' AS is_default, 'CRM 销售合同状态（固定枚举）' AS remark
    UNION ALL SELECT 3 AS sort, '已审批' AS label, 'APPROVED' AS val, 'crm_contract_status' AS dict_type, 'primary' AS list_class, 'N' AS is_default, 'CRM 销售合同状态（固定枚举）' AS remark
    UNION ALL SELECT 4 AS sort, '待签署' AS label, 'PENDING_SIGNATURE' AS val, 'crm_contract_status' AS dict_type, 'warning' AS list_class, 'N' AS is_default, 'CRM 销售合同状态（固定枚举）' AS remark
    UNION ALL SELECT 5 AS sort, '生效中' AS label, 'ACTIVE' AS val, 'crm_contract_status' AS dict_type, 'success' AS list_class, 'N' AS is_default, 'CRM 销售合同状态（固定枚举）' AS remark
    UNION ALL SELECT 6 AS sort, '已完成' AS label, 'COMPLETED' AS val, 'crm_contract_status' AS dict_type, 'success' AS list_class, 'N' AS is_default, 'CRM 销售合同状态（固定枚举）' AS remark
    UNION ALL SELECT 7 AS sort, '已终止' AS label, 'TERMINATED' AS val, 'crm_contract_status' AS dict_type, 'danger' AS list_class, 'N' AS is_default, 'CRM 销售合同状态（固定枚举）' AS remark
    UNION ALL SELECT 8 AS sort, '已取消' AS label, 'CANCELLED' AS val, 'crm_contract_status' AS dict_type, 'danger' AS list_class, 'N' AS is_default, 'CRM 销售合同状态（固定枚举）' AS remark
    UNION ALL SELECT 9 AS sort, '已过期' AS label, 'EXPIRED' AS val, 'crm_contract_status' AS dict_type, 'warning' AS list_class, 'N' AS is_default, 'CRM 销售合同状态（固定枚举）' AS remark
) t
WHERE NOT EXISTS (
    SELECT 1 FROM sys_dict_data d WHERE d.dict_type = 'crm_contract_status' AND d.dict_value = t.val
);

-- 变更类型 crm_contract_change_type
INSERT INTO sys_dict_data
    (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT t.sort, t.label, t.val, t.dict_type, t.list_class, t.is_default, '0', 'admin', sysdate(), t.remark
FROM (
    SELECT 1 AS sort, '金额变更' AS label, 'AMOUNT' AS val, 'crm_contract_change_type' AS dict_type, 'primary' AS list_class, 'N' AS is_default, 'CRM 合同变更类型（固定枚举）' AS remark
    UNION ALL SELECT 2 AS sort, '数量变更' AS label, 'QUANTITY' AS val, 'crm_contract_change_type' AS dict_type, 'info' AS list_class, 'N' AS is_default, 'CRM 合同变更类型（固定枚举）' AS remark
    UNION ALL SELECT 3 AS sort, '价格变更' AS label, 'PRICE' AS val, 'crm_contract_change_type' AS dict_type, 'warning' AS list_class, 'N' AS is_default, 'CRM 合同变更类型（固定枚举）' AS remark
    UNION ALL SELECT 4 AS sort, '交付变更' AS label, 'DELIVERY' AS val, 'crm_contract_change_type' AS dict_type, 'info' AS list_class, 'N' AS is_default, 'CRM 合同变更类型（固定枚举）' AS remark
    UNION ALL SELECT 5 AS sort, '付款变更' AS label, 'PAYMENT' AS val, 'crm_contract_change_type' AS dict_type, 'info' AS list_class, 'N' AS is_default, 'CRM 合同变更类型（固定枚举）' AS remark
    UNION ALL SELECT 6 AS sort, '条款变更' AS label, 'TERMS' AS val, 'crm_contract_change_type' AS dict_type, 'info' AS list_class, 'N' AS is_default, 'CRM 合同变更类型（固定枚举）' AS remark
    UNION ALL SELECT 7 AS sort, '其他' AS label, 'OTHER' AS val, 'crm_contract_change_type' AS dict_type, 'info' AS list_class, 'N' AS is_default, 'CRM 合同变更类型（固定枚举）' AS remark
) t
WHERE NOT EXISTS (
    SELECT 1 FROM sys_dict_data d WHERE d.dict_type = 'crm_contract_change_type' AND d.dict_value = t.val
);

-- 变更状态 crm_contract_change_status
INSERT INTO sys_dict_data
    (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT t.sort, t.label, t.val, t.dict_type, t.list_class, t.is_default, '0', 'admin', sysdate(), t.remark
FROM (
    SELECT 1 AS sort, '草稿' AS label, 'DRAFT' AS val, 'crm_contract_change_status' AS dict_type, 'info' AS list_class, 'Y' AS is_default, 'CRM 合同变更状态（固定枚举）' AS remark
    UNION ALL SELECT 2 AS sort, '待审批' AS label, 'PENDING_APPROVAL' AS val, 'crm_contract_change_status' AS dict_type, 'warning' AS list_class, 'N' AS is_default, 'CRM 合同变更状态（固定枚举）' AS remark
    UNION ALL SELECT 3 AS sort, '已批准' AS label, 'APPROVED' AS val, 'crm_contract_change_status' AS dict_type, 'primary' AS list_class, 'N' AS is_default, 'CRM 合同变更状态（固定枚举）' AS remark
    UNION ALL SELECT 4 AS sort, '已驳回' AS label, 'REJECTED' AS val, 'crm_contract_change_status' AS dict_type, 'danger' AS list_class, 'N' AS is_default, 'CRM 合同变更状态（固定枚举）' AS remark
    UNION ALL SELECT 5 AS sort, '已应用' AS label, 'APPLIED' AS val, 'crm_contract_change_status' AS dict_type, 'success' AS list_class, 'N' AS is_default, 'CRM 合同变更状态（固定枚举）' AS remark
    UNION ALL SELECT 6 AS sort, '已取消' AS label, 'CANCELLED' AS val, 'crm_contract_change_status' AS dict_type, 'danger' AS list_class, 'N' AS is_default, 'CRM 合同变更状态（固定枚举）' AS remark
) t
WHERE NOT EXISTS (
    SELECT 1 FROM sys_dict_data d WHERE d.dict_type = 'crm_contract_change_status' AND d.dict_value = t.val
);

-- 变更操作 crm_contract_change_action
INSERT INTO sys_dict_data
    (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT t.sort, t.label, t.val, t.dict_type, t.list_class, t.is_default, '0', 'admin', sysdate(), t.remark
FROM (
    SELECT 1 AS sort, '新增明细' AS label, 'ADD' AS val, 'crm_contract_change_action' AS dict_type, 'success' AS list_class, 'N' AS is_default, 'CRM 合同变更明细操作（固定枚举）' AS remark
    UNION ALL SELECT 2 AS sort, '修改明细' AS label, 'UPDATE' AS val, 'crm_contract_change_action' AS dict_type, 'primary' AS list_class, 'N' AS is_default, 'CRM 合同变更明细操作（固定枚举）' AS remark
    UNION ALL SELECT 3 AS sort, '删除明细' AS label, 'REMOVE' AS val, 'crm_contract_change_action' AS dict_type, 'danger' AS list_class, 'N' AS is_default, 'CRM 合同变更明细操作（固定枚举）' AS remark
) t
WHERE NOT EXISTS (
    SELECT 1 FROM sys_dict_data d WHERE d.dict_type = 'crm_contract_change_action' AND d.dict_value = t.val
);

-- 应收计划状态 crm_receivable_plan_status
INSERT INTO sys_dict_data
    (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT t.sort, t.label, t.val, t.dict_type, t.list_class, t.is_default, '0', 'admin', sysdate(), t.remark
FROM (
    SELECT 1 AS sort, '草稿' AS label, 'DRAFT' AS val, 'crm_receivable_plan_status' AS dict_type, 'info' AS list_class, 'Y' AS is_default, 'CRM 应收计划状态（固定枚举）' AS remark
    UNION ALL SELECT 2 AS sort, '生效' AS label, 'ACTIVE' AS val, 'crm_receivable_plan_status' AS dict_type, 'success' AS list_class, 'N' AS is_default, 'CRM 应收计划状态（固定枚举）' AS remark
    UNION ALL SELECT 3 AS sort, '已完成' AS label, 'COMPLETED' AS val, 'crm_receivable_plan_status' AS dict_type, 'primary' AS list_class, 'N' AS is_default, 'CRM 应收计划状态（固定枚举）' AS remark
    UNION ALL SELECT 4 AS sort, '已取消' AS label, 'CANCELLED' AS val, 'crm_receivable_plan_status' AS dict_type, 'danger' AS list_class, 'N' AS is_default, 'CRM 应收计划状态（固定枚举）' AS remark
) t
WHERE NOT EXISTS (
    SELECT 1 FROM sys_dict_data d WHERE d.dict_type = 'crm_receivable_plan_status' AND d.dict_value = t.val
);

-- 调整状态 crm_adjustment_status
INSERT INTO sys_dict_data
    (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT t.sort, t.label, t.val, t.dict_type, t.list_class, t.is_default, '0', 'admin', sysdate(), t.remark
FROM (
    SELECT 1 AS sort, '草稿' AS label, 'DRAFT' AS val, 'crm_adjustment_status' AS dict_type, 'info' AS list_class, 'Y' AS is_default, 'CRM 应收计划调整状态（固定枚举）' AS remark
    UNION ALL SELECT 2 AS sort, '待审批' AS label, 'PENDING_APPROVAL' AS val, 'crm_adjustment_status' AS dict_type, 'warning' AS list_class, 'N' AS is_default, 'CRM 应收计划调整状态（固定枚举）' AS remark
    UNION ALL SELECT 3 AS sort, '已批准' AS label, 'APPROVED' AS val, 'crm_adjustment_status' AS dict_type, 'primary' AS list_class, 'N' AS is_default, 'CRM 应收计划调整状态（固定枚举）' AS remark
    UNION ALL SELECT 4 AS sort, '已驳回' AS label, 'REJECTED' AS val, 'crm_adjustment_status' AS dict_type, 'danger' AS list_class, 'N' AS is_default, 'CRM 应收计划调整状态（固定枚举）' AS remark
    UNION ALL SELECT 5 AS sort, '已应用' AS label, 'APPLIED' AS val, 'crm_adjustment_status' AS dict_type, 'success' AS list_class, 'N' AS is_default, 'CRM 应收计划调整状态（固定枚举）' AS remark
    UNION ALL SELECT 6 AS sort, '已取消' AS label, 'CANCELLED' AS val, 'crm_adjustment_status' AS dict_type, 'danger' AS list_class, 'N' AS is_default, 'CRM 应收计划调整状态（固定枚举）' AS remark
) t
WHERE NOT EXISTS (
    SELECT 1 FROM sys_dict_data d WHERE d.dict_type = 'crm_adjustment_status' AND d.dict_value = t.val
);

-- 申报状态 crm_payment_status
INSERT INTO sys_dict_data
    (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT t.sort, t.label, t.val, t.dict_type, t.list_class, t.is_default, '0', 'admin', sysdate(), t.remark
FROM (
    SELECT 1 AS sort, '草稿' AS label, 'DRAFT' AS val, 'crm_payment_status' AS dict_type, 'info' AS list_class, 'Y' AS is_default, 'CRM 客户付款申报状态（固定枚举）' AS remark
    UNION ALL SELECT 2 AS sort, '已提交' AS label, 'SUBMITTED' AS val, 'crm_payment_status' AS dict_type, 'warning' AS list_class, 'N' AS is_default, 'CRM 客户付款申报状态（固定枚举）' AS remark
    UNION ALL SELECT 3 AS sort, '已确认' AS label, 'CONFIRMED' AS val, 'crm_payment_status' AS dict_type, 'success' AS list_class, 'N' AS is_default, 'CRM 客户付款申报状态（固定枚举）' AS remark
    UNION ALL SELECT 4 AS sort, '已驳回' AS label, 'REJECTED' AS val, 'crm_payment_status' AS dict_type, 'danger' AS list_class, 'N' AS is_default, 'CRM 客户付款申报状态（固定枚举）' AS remark
    UNION ALL SELECT 5 AS sort, '已取消' AS label, 'CANCELLED' AS val, 'crm_payment_status' AS dict_type, 'danger' AS list_class, 'N' AS is_default, 'CRM 客户付款申报状态（固定枚举）' AS remark
) t
WHERE NOT EXISTS (
    SELECT 1 FROM sys_dict_data d WHERE d.dict_type = 'crm_payment_status' AND d.dict_value = t.val
);

-- 付款方式 crm_payment_method
INSERT INTO sys_dict_data
    (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT t.sort, t.label, t.val, t.dict_type, t.list_class, t.is_default, '0', 'admin', sysdate(), t.remark
FROM (
    SELECT 1 AS sort, '银行转账' AS label, 'BANK_TRANSFER' AS val, 'crm_payment_method' AS dict_type, 'primary' AS list_class, 'N' AS is_default, 'CRM 客户申报付款方式（初始化字典基线，可按业务扩展）' AS remark
    UNION ALL SELECT 2 AS sort, '支票' AS label, 'CHEQUE' AS val, 'crm_payment_method' AS dict_type, 'success' AS list_class, 'N' AS is_default, 'CRM 客户申报付款方式（初始化字典基线，可按业务扩展）' AS remark
    UNION ALL SELECT 3 AS sort, '银行承兑汇票' AS label, 'BANK_ACCEPTANCE' AS val, 'crm_payment_method' AS dict_type, 'info' AS list_class, 'N' AS is_default, 'CRM 客户申报付款方式（初始化字典基线，可按业务扩展）' AS remark
    UNION ALL SELECT 4 AS sort, '商业承兑汇票' AS label, 'COMMERCIAL_ACCEPTANCE' AS val, 'crm_payment_method' AS dict_type, 'warning' AS list_class, 'N' AS is_default, 'CRM 客户申报付款方式（初始化字典基线，可按业务扩展）' AS remark
    UNION ALL SELECT 5 AS sort, '现金' AS label, 'CASH' AS val, 'crm_payment_method' AS dict_type, 'info' AS list_class, 'N' AS is_default, 'CRM 客户申报付款方式（初始化字典基线，可按业务扩展）' AS remark
    UNION ALL SELECT 6 AS sort, '其他' AS label, 'OTHER' AS val, 'crm_payment_method' AS dict_type, 'info' AS list_class, 'N' AS is_default, 'CRM 客户申报付款方式（初始化字典基线，可按业务扩展）' AS remark
) t
WHERE NOT EXISTS (
    SELECT 1 FROM sys_dict_data d WHERE d.dict_type = 'crm_payment_method' AND d.dict_value = t.val
);

-- 催收跟进方式 crm_collection_followup_type
INSERT INTO sys_dict_data
    (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT t.sort, t.label, t.val, t.dict_type, t.list_class, t.is_default, '0', 'admin', sysdate(), t.remark
FROM (
    SELECT 1 AS sort, '电话' AS label, 'PHONE' AS val, 'crm_collection_followup_type' AS dict_type, 'primary' AS list_class, 'N' AS is_default, 'CRM 催收跟进方式（固定枚举）' AS remark
    UNION ALL SELECT 2 AS sort, '邮件' AS label, 'EMAIL' AS val, 'crm_collection_followup_type' AS dict_type, 'info' AS list_class, 'N' AS is_default, 'CRM 催收跟进方式（固定枚举）' AS remark
    UNION ALL SELECT 3 AS sort, '上门拜访' AS label, 'VISIT' AS val, 'crm_collection_followup_type' AS dict_type, 'success' AS list_class, 'N' AS is_default, 'CRM 催收跟进方式（固定枚举）' AS remark
    UNION ALL SELECT 4 AS sort, '线上沟通' AS label, 'ONLINE' AS val, 'crm_collection_followup_type' AS dict_type, 'info' AS list_class, 'N' AS is_default, 'CRM 催收跟进方式（固定枚举）' AS remark
    UNION ALL SELECT 5 AS sort, '其他' AS label, 'OTHER' AS val, 'crm_collection_followup_type' AS dict_type, 'info' AS list_class, 'N' AS is_default, 'CRM 催收跟进方式（固定枚举）' AS remark
) t
WHERE NOT EXISTS (
    SELECT 1 FROM sys_dict_data d WHERE d.dict_type = 'crm_collection_followup_type' AND d.dict_value = t.val
);

-- 催收跟进状态 crm_collection_followup_status
INSERT INTO sys_dict_data
    (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT t.sort, t.label, t.val, t.dict_type, t.list_class, t.is_default, '0', 'admin', sysdate(), t.remark
FROM (
    SELECT 1 AS sort, '待跟进' AS label, 'PENDING' AS val, 'crm_collection_followup_status' AS dict_type, 'warning' AS list_class, 'N' AS is_default, 'CRM 催收跟进状态（固定枚举）' AS remark
    UNION ALL SELECT 2 AS sort, '已完成' AS label, 'COMPLETED' AS val, 'crm_collection_followup_status' AS dict_type, 'success' AS list_class, 'Y' AS is_default, 'CRM 催收跟进状态（固定枚举）' AS remark
    UNION ALL SELECT 3 AS sort, '已取消' AS label, 'CANCELLED' AS val, 'crm_collection_followup_status' AS dict_type, 'danger' AS list_class, 'N' AS is_default, 'CRM 催收跟进状态（固定枚举）' AS remark
) t
WHERE NOT EXISTS (
    SELECT 1 FROM sys_dict_data d WHERE d.dict_type = 'crm_collection_followup_status' AND d.dict_value = t.val
);

-- 同步状态 crm_sync_status
INSERT INTO sys_dict_data
    (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT t.sort, t.label, t.val, t.dict_type, t.list_class, t.is_default, '0', 'admin', sysdate(), t.remark
FROM (
    SELECT 1 AS sort, '待同步' AS label, 'PENDING' AS val, 'crm_sync_status' AS dict_type, 'warning' AS list_class, 'Y' AS is_default, 'CRM ERP 同步状态（固定枚举，5 张同步表共用）' AS remark
    UNION ALL SELECT 2 AS sort, '同步成功' AS label, 'SUCCESS' AS val, 'crm_sync_status' AS dict_type, 'success' AS list_class, 'N' AS is_default, 'CRM ERP 同步状态（固定枚举，5 张同步表共用）' AS remark
    UNION ALL SELECT 3 AS sort, '同步失败' AS label, 'FAILED' AS val, 'crm_sync_status' AS dict_type, 'danger' AS list_class, 'N' AS is_default, 'CRM ERP 同步状态（固定枚举，5 张同步表共用）' AS remark
) t
WHERE NOT EXISTS (
    SELECT 1 FROM sys_dict_data d WHERE d.dict_type = 'crm_sync_status' AND d.dict_value = t.val
);

-- 申请类型 crm_invoice_application_type
INSERT INTO sys_dict_data
    (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT t.sort, t.label, t.val, t.dict_type, t.list_class, t.is_default, '0', 'admin', sysdate(), t.remark
FROM (
    SELECT 1 AS sort, '正常开票' AS label, 'NORMAL' AS val, 'crm_invoice_application_type' AS dict_type, 'primary' AS list_class, 'Y' AS is_default, 'CRM 开票申请类型（固定枚举）' AS remark
    UNION ALL SELECT 2 AS sort, '红字申请' AS label, 'RED' AS val, 'crm_invoice_application_type' AS dict_type, 'danger' AS list_class, 'N' AS is_default, 'CRM 开票申请类型（固定枚举）' AS remark
    UNION ALL SELECT 3 AS sort, '其他' AS label, 'OTHER' AS val, 'crm_invoice_application_type' AS dict_type, 'info' AS list_class, 'N' AS is_default, 'CRM 开票申请类型（固定枚举）' AS remark
) t
WHERE NOT EXISTS (
    SELECT 1 FROM sys_dict_data d WHERE d.dict_type = 'crm_invoice_application_type' AND d.dict_value = t.val
);

-- 发票类型 crm_invoice_type
INSERT INTO sys_dict_data
    (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT t.sort, t.label, t.val, t.dict_type, t.list_class, t.is_default, '0', 'admin', sysdate(), t.remark
FROM (
    SELECT 1 AS sort, '增值税专用发票' AS label, 'VAT_SPECIAL' AS val, 'crm_invoice_type' AS dict_type, 'primary' AS list_class, 'N' AS is_default, 'CRM 发票类型（初始化字典基线，可按业务扩展）' AS remark
    UNION ALL SELECT 2 AS sort, '增值税普通发票' AS label, 'VAT_NORMAL' AS val, 'crm_invoice_type' AS dict_type, 'info' AS list_class, 'N' AS is_default, 'CRM 发票类型（初始化字典基线，可按业务扩展）' AS remark
    UNION ALL SELECT 3 AS sort, '电子增值税专用发票' AS label, 'VAT_E_SPECIAL' AS val, 'crm_invoice_type' AS dict_type, 'success' AS list_class, 'N' AS is_default, 'CRM 发票类型（初始化字典基线，可按业务扩展）' AS remark
    UNION ALL SELECT 4 AS sort, '电子增值税普通发票' AS label, 'VAT_E_NORMAL' AS val, 'crm_invoice_type' AS dict_type, 'info' AS list_class, 'N' AS is_default, 'CRM 发票类型（初始化字典基线，可按业务扩展）' AS remark
    UNION ALL SELECT 5 AS sort, '其他' AS label, 'OTHER' AS val, 'crm_invoice_type' AS dict_type, 'info' AS list_class, 'N' AS is_default, 'CRM 发票类型（初始化字典基线，可按业务扩展）' AS remark
) t
WHERE NOT EXISTS (
    SELECT 1 FROM sys_dict_data d WHERE d.dict_type = 'crm_invoice_type' AND d.dict_value = t.val
);

-- 抬头类型 crm_invoice_title_type
INSERT INTO sys_dict_data
    (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT t.sort, t.label, t.val, t.dict_type, t.list_class, t.is_default, '0', 'admin', sysdate(), t.remark
FROM (
    SELECT 1 AS sort, '企业单位' AS label, 'COMPANY' AS val, 'crm_invoice_title_type' AS dict_type, 'primary' AS list_class, 'N' AS is_default, 'CRM 发票抬头类型（固定枚举）' AS remark
    UNION ALL SELECT 2 AS sort, '个人' AS label, 'PERSON' AS val, 'crm_invoice_title_type' AS dict_type, 'info' AS list_class, 'N' AS is_default, 'CRM 发票抬头类型（固定枚举）' AS remark
) t
WHERE NOT EXISTS (
    SELECT 1 FROM sys_dict_data d WHERE d.dict_type = 'crm_invoice_title_type' AND d.dict_value = t.val
);

-- 申请状态 crm_invoice_application_status
INSERT INTO sys_dict_data
    (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT t.sort, t.label, t.val, t.dict_type, t.list_class, t.is_default, '0', 'admin', sysdate(), t.remark
FROM (
    SELECT 1 AS sort, '草稿' AS label, 'DRAFT' AS val, 'crm_invoice_application_status' AS dict_type, 'info' AS list_class, 'Y' AS is_default, 'CRM 开票申请状态（固定枚举）' AS remark
    UNION ALL SELECT 2 AS sort, '已提交' AS label, 'SUBMITTED' AS val, 'crm_invoice_application_status' AS dict_type, 'warning' AS list_class, 'N' AS is_default, 'CRM 开票申请状态（固定枚举）' AS remark
    UNION ALL SELECT 3 AS sort, '已批准' AS label, 'APPROVED' AS val, 'crm_invoice_application_status' AS dict_type, 'success' AS list_class, 'N' AS is_default, 'CRM 开票申请状态（固定枚举）' AS remark
    UNION ALL SELECT 4 AS sort, '已驳回' AS label, 'REJECTED' AS val, 'crm_invoice_application_status' AS dict_type, 'danger' AS list_class, 'N' AS is_default, 'CRM 开票申请状态（固定枚举）' AS remark
    UNION ALL SELECT 5 AS sort, '已取消' AS label, 'CANCELLED' AS val, 'crm_invoice_application_status' AS dict_type, 'danger' AS list_class, 'N' AS is_default, 'CRM 开票申请状态（固定枚举）' AS remark
) t
WHERE NOT EXISTS (
    SELECT 1 FROM sys_dict_data d WHERE d.dict_type = 'crm_invoice_application_status' AND d.dict_value = t.val
);

-- 发票方向 crm_invoice_direction
INSERT INTO sys_dict_data
    (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT t.sort, t.label, t.val, t.dict_type, t.list_class, t.is_default, '0', 'admin', sysdate(), t.remark
FROM (
    SELECT 1 AS sort, '蓝字发票' AS label, 'NORMAL' AS val, 'crm_invoice_direction' AS dict_type, 'primary' AS list_class, 'Y' AS is_default, 'CRM ERP 发票方向（固定枚举）' AS remark
    UNION ALL SELECT 2 AS sort, '红字发票' AS label, 'RED' AS val, 'crm_invoice_direction' AS dict_type, 'danger' AS list_class, 'N' AS is_default, 'CRM ERP 发票方向（固定枚举）' AS remark
) t
WHERE NOT EXISTS (
    SELECT 1 FROM sys_dict_data d WHERE d.dict_type = 'crm_invoice_direction' AND d.dict_value = t.val
);

-- ERP发票状态 crm_invoice_status
INSERT INTO sys_dict_data
    (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT t.sort, t.label, t.val, t.dict_type, t.list_class, t.is_default, '0', 'admin', sysdate(), t.remark
FROM (
    SELECT 1 AS sort, '已开具' AS label, 'ISSUED' AS val, 'crm_invoice_status' AS dict_type, 'success' AS list_class, 'N' AS is_default, 'CRM ERP 实际发票状态（固定枚举，只读同步展示）' AS remark
    UNION ALL SELECT 2 AS sort, '已红冲' AS label, 'RED_ISSUED' AS val, 'crm_invoice_status' AS dict_type, 'danger' AS list_class, 'N' AS is_default, 'CRM ERP 实际发票状态（固定枚举，只读同步展示）' AS remark
    UNION ALL SELECT 3 AS sort, '已作废' AS label, 'VOIDED' AS val, 'crm_invoice_status' AS dict_type, 'warning' AS list_class, 'N' AS is_default, 'CRM ERP 实际发票状态（固定枚举，只读同步展示）' AS remark
    UNION ALL SELECT 4 AS sort, '已取消' AS label, 'CANCELLED' AS val, 'crm_invoice_status' AS dict_type, 'danger' AS list_class, 'N' AS is_default, 'CRM ERP 实际发票状态（固定枚举，只读同步展示）' AS remark
) t
WHERE NOT EXISTS (
    SELECT 1 FROM sys_dict_data d WHERE d.dict_type = 'crm_invoice_status' AND d.dict_value = t.val
);

-- 服务类型 crm_service_ticket_type
INSERT INTO sys_dict_data
    (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT t.sort, t.label, t.val, t.dict_type, t.list_class, t.is_default, '0', 'admin', sysdate(), t.remark
FROM (
    SELECT 1 AS sort, '质量问题' AS label, 'QUALITY' AS val, 'crm_service_ticket_type' AS dict_type, 'warning' AS list_class, 'N' AS is_default, 'CRM 客户服务类型（固定枚举）' AS remark
    UNION ALL SELECT 2 AS sort, '交付问题' AS label, 'DELIVERY' AS val, 'crm_service_ticket_type' AS dict_type, 'warning' AS list_class, 'N' AS is_default, 'CRM 客户服务类型（固定枚举）' AS remark
    UNION ALL SELECT 3 AS sort, '技术问题' AS label, 'TECHNICAL' AS val, 'crm_service_ticket_type' AS dict_type, 'primary' AS list_class, 'N' AS is_default, 'CRM 客户服务类型（固定枚举）' AS remark
    UNION ALL SELECT 4 AS sort, '售后服务' AS label, 'AFTER_SALES' AS val, 'crm_service_ticket_type' AS dict_type, 'info' AS list_class, 'N' AS is_default, 'CRM 客户服务类型（固定枚举）' AS remark
    UNION ALL SELECT 5 AS sort, '投诉' AS label, 'COMPLAINT' AS val, 'crm_service_ticket_type' AS dict_type, 'danger' AS list_class, 'N' AS is_default, 'CRM 客户服务类型（固定枚举）' AS remark
    UNION ALL SELECT 6 AS sort, '退货' AS label, 'RETURN' AS val, 'crm_service_ticket_type' AS dict_type, 'warning' AS list_class, 'N' AS is_default, 'CRM 客户服务类型（固定枚举）' AS remark
    UNION ALL SELECT 7 AS sort, '换货' AS label, 'EXCHANGE' AS val, 'crm_service_ticket_type' AS dict_type, 'info' AS list_class, 'N' AS is_default, 'CRM 客户服务类型（固定枚举）' AS remark
    UNION ALL SELECT 8 AS sort, '其他' AS label, 'OTHER' AS val, 'crm_service_ticket_type' AS dict_type, 'info' AS list_class, 'N' AS is_default, 'CRM 客户服务类型（固定枚举）' AS remark
) t
WHERE NOT EXISTS (
    SELECT 1 FROM sys_dict_data d WHERE d.dict_type = 'crm_service_ticket_type' AND d.dict_value = t.val
);

-- 问题分类 crm_service_problem_category
INSERT INTO sys_dict_data
    (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT t.sort, t.label, t.val, t.dict_type, t.list_class, t.is_default, '0', 'admin', sysdate(), t.remark
FROM (
    SELECT 1 AS sort, '质量缺陷' AS label, 'QUALITY_DEFECT' AS val, 'crm_service_problem_category' AS dict_type, 'danger' AS list_class, 'N' AS is_default, 'CRM 客户服务问题分类（初始化字典基线，可按业务扩展）' AS remark
    UNION ALL SELECT 2 AS sort, '尺寸超差' AS label, 'DIMENSION_DEVIATION' AS val, 'crm_service_problem_category' AS dict_type, 'warning' AS list_class, 'N' AS is_default, 'CRM 客户服务问题分类（初始化字典基线，可按业务扩展）' AS remark
    UNION ALL SELECT 3 AS sort, '外观不良' AS label, 'APPEARANCE_DEFECT' AS val, 'crm_service_problem_category' AS dict_type, 'warning' AS list_class, 'N' AS is_default, 'CRM 客户服务问题分类（初始化字典基线，可按业务扩展）' AS remark
    UNION ALL SELECT 4 AS sort, '交付延迟' AS label, 'DELIVERY_DELAY' AS val, 'crm_service_problem_category' AS dict_type, 'info' AS list_class, 'N' AS is_default, 'CRM 客户服务问题分类（初始化字典基线，可按业务扩展）' AS remark
    UNION ALL SELECT 5 AS sort, '数量不符' AS label, 'QUANTITY_MISMATCH' AS val, 'crm_service_problem_category' AS dict_type, 'warning' AS list_class, 'N' AS is_default, 'CRM 客户服务问题分类（初始化字典基线，可按业务扩展）' AS remark
    UNION ALL SELECT 6 AS sort, '技术咨询' AS label, 'TECHNICAL_CONSULT' AS val, 'crm_service_problem_category' AS dict_type, 'primary' AS list_class, 'N' AS is_default, 'CRM 客户服务问题分类（初始化字典基线，可按业务扩展）' AS remark
    UNION ALL SELECT 7 AS sort, '其他' AS label, 'OTHER' AS val, 'crm_service_problem_category' AS dict_type, 'info' AS list_class, 'N' AS is_default, 'CRM 客户服务问题分类（初始化字典基线，可按业务扩展）' AS remark
) t
WHERE NOT EXISTS (
    SELECT 1 FROM sys_dict_data d WHERE d.dict_type = 'crm_service_problem_category' AND d.dict_value = t.val
);

-- 问题优先级 crm_service_problem_priority
INSERT INTO sys_dict_data
    (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT t.sort, t.label, t.val, t.dict_type, t.list_class, t.is_default, '0', 'admin', sysdate(), t.remark
FROM (
    SELECT 1 AS sort, '低' AS label, 'LOW' AS val, 'crm_service_problem_priority' AS dict_type, 'info' AS list_class, 'N' AS is_default, 'CRM 客户服务问题优先级（固定枚举）' AS remark
    UNION ALL SELECT 2 AS sort, '普通' AS label, 'NORMAL' AS val, 'crm_service_problem_priority' AS dict_type, 'primary' AS list_class, 'Y' AS is_default, 'CRM 客户服务问题优先级（固定枚举）' AS remark
    UNION ALL SELECT 3 AS sort, '高' AS label, 'HIGH' AS val, 'crm_service_problem_priority' AS dict_type, 'warning' AS list_class, 'N' AS is_default, 'CRM 客户服务问题优先级（固定枚举）' AS remark
    UNION ALL SELECT 4 AS sort, '紧急' AS label, 'URGENT' AS val, 'crm_service_problem_priority' AS dict_type, 'danger' AS list_class, 'N' AS is_default, 'CRM 客户服务问题优先级（固定枚举）' AS remark
) t
WHERE NOT EXISTS (
    SELECT 1 FROM sys_dict_data d WHERE d.dict_type = 'crm_service_problem_priority' AND d.dict_value = t.val
);

-- 服务单状态 crm_service_ticket_status
INSERT INTO sys_dict_data
    (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT t.sort, t.label, t.val, t.dict_type, t.list_class, t.is_default, '0', 'admin', sysdate(), t.remark
FROM (
    SELECT 1 AS sort, '待受理' AS label, 'PENDING' AS val, 'crm_service_ticket_status' AS dict_type, 'warning' AS list_class, 'Y' AS is_default, 'CRM 客户服务单状态（固定枚举）' AS remark
    UNION ALL SELECT 2 AS sort, '已受理' AS label, 'ACCEPTED' AS val, 'crm_service_ticket_status' AS dict_type, 'primary' AS list_class, 'N' AS is_default, 'CRM 客户服务单状态（固定枚举）' AS remark
    UNION ALL SELECT 3 AS sort, '已分派' AS label, 'ASSIGNED' AS val, 'crm_service_ticket_status' AS dict_type, 'primary' AS list_class, 'N' AS is_default, 'CRM 客户服务单状态（固定枚举）' AS remark
    UNION ALL SELECT 4 AS sort, '处理中' AS label, 'PROCESSING' AS val, 'crm_service_ticket_status' AS dict_type, 'primary' AS list_class, 'N' AS is_default, 'CRM 客户服务单状态（固定枚举）' AS remark
    UNION ALL SELECT 5 AS sort, '待客户反馈' AS label, 'WAITING_CUSTOMER' AS val, 'crm_service_ticket_status' AS dict_type, 'warning' AS list_class, 'N' AS is_default, 'CRM 客户服务单状态（固定枚举）' AS remark
    UNION ALL SELECT 6 AS sort, '待内部处理' AS label, 'WAITING_INTERNAL' AS val, 'crm_service_ticket_status' AS dict_type, 'warning' AS list_class, 'N' AS is_default, 'CRM 客户服务单状态（固定枚举）' AS remark
    UNION ALL SELECT 7 AS sort, '已解决' AS label, 'RESOLVED' AS val, 'crm_service_ticket_status' AS dict_type, 'success' AS list_class, 'N' AS is_default, 'CRM 客户服务单状态（固定枚举）' AS remark
    UNION ALL SELECT 8 AS sort, '已关闭' AS label, 'CLOSED' AS val, 'crm_service_ticket_status' AS dict_type, 'success' AS list_class, 'N' AS is_default, 'CRM 客户服务单状态（固定枚举）' AS remark
    UNION ALL SELECT 9 AS sort, '已取消' AS label, 'CANCELLED' AS val, 'crm_service_ticket_status' AS dict_type, 'danger' AS list_class, 'N' AS is_default, 'CRM 客户服务单状态（固定枚举）' AS remark
) t
WHERE NOT EXISTS (
    SELECT 1 FROM sys_dict_data d WHERE d.dict_type = 'crm_service_ticket_status' AND d.dict_value = t.val
);

-- 处理类型 crm_service_process_type
INSERT INTO sys_dict_data
    (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT t.sort, t.label, t.val, t.dict_type, t.list_class, t.is_default, '0', 'admin', sysdate(), t.remark
FROM (
    SELECT 1 AS sort, '沟通记录' AS label, 'COMMUNICATION' AS val, 'crm_service_process_type' AS dict_type, 'info' AS list_class, 'N' AS is_default, 'CRM 客户服务处理类型（固定枚举）' AS remark
    UNION ALL SELECT 2 AS sort, '调查分析' AS label, 'INVESTIGATION' AS val, 'crm_service_process_type' AS dict_type, 'primary' AS list_class, 'N' AS is_default, 'CRM 客户服务处理类型（固定枚举）' AS remark
    UNION ALL SELECT 3 AS sort, '处理方案' AS label, 'SOLUTION' AS val, 'crm_service_process_type' AS dict_type, 'success' AS list_class, 'N' AS is_default, 'CRM 客户服务处理类型（固定枚举）' AS remark
    UNION ALL SELECT 4 AS sort, '后续跟进' AS label, 'FOLLOWUP' AS val, 'crm_service_process_type' AS dict_type, 'info' AS list_class, 'N' AS is_default, 'CRM 客户服务处理类型（固定枚举）' AS remark
    UNION ALL SELECT 5 AS sort, '其他' AS label, 'OTHER' AS val, 'crm_service_process_type' AS dict_type, 'info' AS list_class, 'N' AS is_default, 'CRM 客户服务处理类型（固定枚举）' AS remark
) t
WHERE NOT EXISTS (
    SELECT 1 FROM sys_dict_data d WHERE d.dict_type = 'crm_service_process_type' AND d.dict_value = t.val
);

-- 满意度等级 crm_satisfaction_level
INSERT INTO sys_dict_data
    (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT t.sort, t.label, t.val, t.dict_type, t.list_class, t.is_default, '0', 'admin', sysdate(), t.remark
FROM (
    SELECT 1 AS sort, '非常满意' AS label, 'VERY_SATISFIED' AS val, 'crm_satisfaction_level' AS dict_type, 'success' AS list_class, 'N' AS is_default, 'CRM 客户满意度等级（固定枚举）' AS remark
    UNION ALL SELECT 2 AS sort, '满意' AS label, 'SATISFIED' AS val, 'crm_satisfaction_level' AS dict_type, 'primary' AS list_class, 'N' AS is_default, 'CRM 客户满意度等级（固定枚举）' AS remark
    UNION ALL SELECT 3 AS sort, '一般' AS label, 'NEUTRAL' AS val, 'crm_satisfaction_level' AS dict_type, 'warning' AS list_class, 'N' AS is_default, 'CRM 客户满意度等级（固定枚举）' AS remark
    UNION ALL SELECT 4 AS sort, '不满意' AS label, 'DISSATISFIED' AS val, 'crm_satisfaction_level' AS dict_type, 'danger' AS list_class, 'N' AS is_default, 'CRM 客户满意度等级（固定枚举）' AS remark
) t
WHERE NOT EXISTS (
    SELECT 1 FROM sys_dict_data d WHERE d.dict_type = 'crm_satisfaction_level' AND d.dict_value = t.val
);

-- ============================================================================
-- B. 业务编号规则种子（13 条规则 × 5 片段）
-- ============================================================================

-- ---------- 1) CRM_CUSTOMER（crm_customer.customer_code） ----------
INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT 202612221600000101, 'CRM_CUSTOMER', 'CRM客户编号', 'CRM_CUSTOMER', 1, 100, NULL,
       'MONTHLY', 'GLOBAL', NULL, 1, 1, 6,
       NULL, 'EXPAND', NULL, NULL, 1, 'CRM-CU+yyyyMM+6位月流水（如 CRM-CU-202612-000001），自动生成不可修改',
       'admin', NOW(), 'admin', NOW(), '0'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule r WHERE r.rule_code = 'CRM_CUSTOMER');

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     format_pattern, segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value,
       x.format_pattern, x.segment_order, 1, x.remark, NOW()
FROM (
    SELECT 202612221600000101 AS id, 'CRM_CUSTOMER' AS rule_code, 'prefix' AS segment_code, '客户编号前缀' AS segment_name,
           'FIXED' AS segment_type, 'CRM-CU' AS segment_value,
           NULL AS format_pattern, 1 AS segment_order, '固定前缀 CRM-CU' AS remark
    UNION ALL SELECT 202612221600000102 AS id, 'CRM_CUSTOMER' AS rule_code, 'sep1' AS segment_code, '分隔符' AS segment_name,
           'SEPARATOR' AS segment_type, '-' AS segment_value,
           NULL AS format_pattern, 2 AS segment_order, '分隔符 -' AS remark
    UNION ALL SELECT 202612221600000103 AS id, 'CRM_CUSTOMER' AS rule_code, 'date' AS segment_code, '客户编号日期' AS segment_name,
           'DATE' AS segment_type, NULL AS segment_value,
           'yyyyMM' AS format_pattern, 3 AS segment_order, '日期 yyyyMM' AS remark
    UNION ALL SELECT 202612221600000104 AS id, 'CRM_CUSTOMER' AS rule_code, 'sep2' AS segment_code, '分隔符' AS segment_name,
           'SEPARATOR' AS segment_type, '-' AS segment_value,
           NULL AS format_pattern, 4 AS segment_order, '分隔符 -' AS remark
    UNION ALL SELECT 202612221600000105 AS id, 'CRM_CUSTOMER' AS rule_code, 'seq' AS segment_code, '客户编号月流水' AS segment_name,
           'SEQUENCE' AS segment_type, NULL AS segment_value,
           NULL AS format_pattern, 5 AS segment_order, '6 位月流水号' AS remark
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id)
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_code = x.segment_code);

-- ---------- 2) CRM_FOLLOWUP_PLAN（crm_followup_plan.plan_no） ----------
INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT 202612221600000102, 'CRM_FOLLOWUP_PLAN', 'CRM跟进计划编号', 'CRM_FOLLOWUP_PLAN', 1, 100, NULL,
       'MONTHLY', 'GLOBAL', NULL, 1, 1, 6,
       NULL, 'EXPAND', NULL, NULL, 1, 'CRM-FP+yyyyMM+6位月流水（如 CRM-FP-202612-000001），自动生成不可修改',
       'admin', NOW(), 'admin', NOW(), '0'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule r WHERE r.rule_code = 'CRM_FOLLOWUP_PLAN');

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     format_pattern, segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value,
       x.format_pattern, x.segment_order, 1, x.remark, NOW()
FROM (
    SELECT 202612221600000201 AS id, 'CRM_FOLLOWUP_PLAN' AS rule_code, 'prefix' AS segment_code, '跟进计划编号前缀' AS segment_name,
           'FIXED' AS segment_type, 'CRM-FP' AS segment_value,
           NULL AS format_pattern, 1 AS segment_order, '固定前缀 CRM-FP' AS remark
    UNION ALL SELECT 202612221600000202 AS id, 'CRM_FOLLOWUP_PLAN' AS rule_code, 'sep1' AS segment_code, '分隔符' AS segment_name,
           'SEPARATOR' AS segment_type, '-' AS segment_value,
           NULL AS format_pattern, 2 AS segment_order, '分隔符 -' AS remark
    UNION ALL SELECT 202612221600000203 AS id, 'CRM_FOLLOWUP_PLAN' AS rule_code, 'date' AS segment_code, '跟进计划编号日期' AS segment_name,
           'DATE' AS segment_type, NULL AS segment_value,
           'yyyyMM' AS format_pattern, 3 AS segment_order, '日期 yyyyMM' AS remark
    UNION ALL SELECT 202612221600000204 AS id, 'CRM_FOLLOWUP_PLAN' AS rule_code, 'sep2' AS segment_code, '分隔符' AS segment_name,
           'SEPARATOR' AS segment_type, '-' AS segment_value,
           NULL AS format_pattern, 4 AS segment_order, '分隔符 -' AS remark
    UNION ALL SELECT 202612221600000205 AS id, 'CRM_FOLLOWUP_PLAN' AS rule_code, 'seq' AS segment_code, '跟进计划编号月流水' AS segment_name,
           'SEQUENCE' AS segment_type, NULL AS segment_value,
           NULL AS format_pattern, 5 AS segment_order, '6 位月流水号' AS remark
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id)
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_code = x.segment_code);

-- ---------- 3) CRM_CUSTOMER_ACTIVITY（crm_customer_activity.activity_no） ----------
INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT 202612221600000103, 'CRM_CUSTOMER_ACTIVITY', 'CRM客户活动记录编号', 'CRM_CUSTOMER_ACTIVITY', 1, 100, NULL,
       'MONTHLY', 'GLOBAL', NULL, 1, 1, 6,
       NULL, 'EXPAND', NULL, NULL, 1, 'CRM-CA+yyyyMM+6位月流水（如 CRM-CA-202612-000001），自动生成不可修改',
       'admin', NOW(), 'admin', NOW(), '0'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule r WHERE r.rule_code = 'CRM_CUSTOMER_ACTIVITY');

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     format_pattern, segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value,
       x.format_pattern, x.segment_order, 1, x.remark, NOW()
FROM (
    SELECT 202612221600000301 AS id, 'CRM_CUSTOMER_ACTIVITY' AS rule_code, 'prefix' AS segment_code, '活动记录编号前缀' AS segment_name,
           'FIXED' AS segment_type, 'CRM-CA' AS segment_value,
           NULL AS format_pattern, 1 AS segment_order, '固定前缀 CRM-CA' AS remark
    UNION ALL SELECT 202612221600000302 AS id, 'CRM_CUSTOMER_ACTIVITY' AS rule_code, 'sep1' AS segment_code, '分隔符' AS segment_name,
           'SEPARATOR' AS segment_type, '-' AS segment_value,
           NULL AS format_pattern, 2 AS segment_order, '分隔符 -' AS remark
    UNION ALL SELECT 202612221600000303 AS id, 'CRM_CUSTOMER_ACTIVITY' AS rule_code, 'date' AS segment_code, '活动记录编号日期' AS segment_name,
           'DATE' AS segment_type, NULL AS segment_value,
           'yyyyMM' AS format_pattern, 3 AS segment_order, '日期 yyyyMM' AS remark
    UNION ALL SELECT 202612221600000304 AS id, 'CRM_CUSTOMER_ACTIVITY' AS rule_code, 'sep2' AS segment_code, '分隔符' AS segment_name,
           'SEPARATOR' AS segment_type, '-' AS segment_value,
           NULL AS format_pattern, 4 AS segment_order, '分隔符 -' AS remark
    UNION ALL SELECT 202612221600000305 AS id, 'CRM_CUSTOMER_ACTIVITY' AS rule_code, 'seq' AS segment_code, '活动记录编号月流水' AS segment_name,
           'SEQUENCE' AS segment_type, NULL AS segment_value,
           NULL AS format_pattern, 5 AS segment_order, '6 位月流水号' AS remark
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id)
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_code = x.segment_code);

-- ---------- 4) CRM_QUOTE（crm_quote.quote_no） ----------
INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT 202612221600000104, 'CRM_QUOTE', 'CRM销售报价编号', 'CRM_QUOTE', 1, 100, NULL,
       'MONTHLY', 'GLOBAL', NULL, 1, 1, 6,
       NULL, 'EXPAND', NULL, NULL, 1, 'CRM-QT+yyyyMM+6位月流水（如 CRM-QT-202612-000001），自动生成不可修改',
       'admin', NOW(), 'admin', NOW(), '0'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule r WHERE r.rule_code = 'CRM_QUOTE');

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     format_pattern, segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value,
       x.format_pattern, x.segment_order, 1, x.remark, NOW()
FROM (
    SELECT 202612221600000401 AS id, 'CRM_QUOTE' AS rule_code, 'prefix' AS segment_code, '报价编号前缀' AS segment_name,
           'FIXED' AS segment_type, 'CRM-QT' AS segment_value,
           NULL AS format_pattern, 1 AS segment_order, '固定前缀 CRM-QT' AS remark
    UNION ALL SELECT 202612221600000402 AS id, 'CRM_QUOTE' AS rule_code, 'sep1' AS segment_code, '分隔符' AS segment_name,
           'SEPARATOR' AS segment_type, '-' AS segment_value,
           NULL AS format_pattern, 2 AS segment_order, '分隔符 -' AS remark
    UNION ALL SELECT 202612221600000403 AS id, 'CRM_QUOTE' AS rule_code, 'date' AS segment_code, '报价编号日期' AS segment_name,
           'DATE' AS segment_type, NULL AS segment_value,
           'yyyyMM' AS format_pattern, 3 AS segment_order, '日期 yyyyMM' AS remark
    UNION ALL SELECT 202612221600000404 AS id, 'CRM_QUOTE' AS rule_code, 'sep2' AS segment_code, '分隔符' AS segment_name,
           'SEPARATOR' AS segment_type, '-' AS segment_value,
           NULL AS format_pattern, 4 AS segment_order, '分隔符 -' AS remark
    UNION ALL SELECT 202612221600000405 AS id, 'CRM_QUOTE' AS rule_code, 'seq' AS segment_code, '报价编号月流水' AS segment_name,
           'SEQUENCE' AS segment_type, NULL AS segment_value,
           NULL AS format_pattern, 5 AS segment_order, '6 位月流水号' AS remark
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id)
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_code = x.segment_code);

-- ---------- 5) CRM_QUOTE_VERSION（crm_quote_version.version_code） ----------
INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT 202612221600000105, 'CRM_QUOTE_VERSION', 'CRM报价版本编号', 'CRM_QUOTE_VERSION', 1, 100, NULL,
       'MONTHLY', 'GLOBAL', NULL, 1, 1, 6,
       NULL, 'EXPAND', NULL, NULL, 1, 'CRM-QV+yyyyMM+6位月流水（如 CRM-QV-202612-000001），自动生成不可修改',
       'admin', NOW(), 'admin', NOW(), '0'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule r WHERE r.rule_code = 'CRM_QUOTE_VERSION');

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     format_pattern, segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value,
       x.format_pattern, x.segment_order, 1, x.remark, NOW()
FROM (
    SELECT 202612221600000501 AS id, 'CRM_QUOTE_VERSION' AS rule_code, 'prefix' AS segment_code, '报价版本编号前缀' AS segment_name,
           'FIXED' AS segment_type, 'CRM-QV' AS segment_value,
           NULL AS format_pattern, 1 AS segment_order, '固定前缀 CRM-QV' AS remark
    UNION ALL SELECT 202612221600000502 AS id, 'CRM_QUOTE_VERSION' AS rule_code, 'sep1' AS segment_code, '分隔符' AS segment_name,
           'SEPARATOR' AS segment_type, '-' AS segment_value,
           NULL AS format_pattern, 2 AS segment_order, '分隔符 -' AS remark
    UNION ALL SELECT 202612221600000503 AS id, 'CRM_QUOTE_VERSION' AS rule_code, 'date' AS segment_code, '报价版本编号日期' AS segment_name,
           'DATE' AS segment_type, NULL AS segment_value,
           'yyyyMM' AS format_pattern, 3 AS segment_order, '日期 yyyyMM' AS remark
    UNION ALL SELECT 202612221600000504 AS id, 'CRM_QUOTE_VERSION' AS rule_code, 'sep2' AS segment_code, '分隔符' AS segment_name,
           'SEPARATOR' AS segment_type, '-' AS segment_value,
           NULL AS format_pattern, 4 AS segment_order, '分隔符 -' AS remark
    UNION ALL SELECT 202612221600000505 AS id, 'CRM_QUOTE_VERSION' AS rule_code, 'seq' AS segment_code, '报价版本编号月流水' AS segment_name,
           'SEQUENCE' AS segment_type, NULL AS segment_value,
           NULL AS format_pattern, 5 AS segment_order, '6 位月流水号' AS remark
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id)
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_code = x.segment_code);

-- ---------- 6) CRM_CONTRACT（crm_contract.contract_no） ----------
INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT 202612221600000106, 'CRM_CONTRACT', 'CRM销售合同编号', 'CRM_CONTRACT', 1, 100, NULL,
       'MONTHLY', 'GLOBAL', NULL, 1, 1, 6,
       NULL, 'EXPAND', NULL, NULL, 1, 'CRM-CT+yyyyMM+6位月流水（如 CRM-CT-202612-000001），自动生成不可修改',
       'admin', NOW(), 'admin', NOW(), '0'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule r WHERE r.rule_code = 'CRM_CONTRACT');

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     format_pattern, segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value,
       x.format_pattern, x.segment_order, 1, x.remark, NOW()
FROM (
    SELECT 202612221600000601 AS id, 'CRM_CONTRACT' AS rule_code, 'prefix' AS segment_code, '合同编号前缀' AS segment_name,
           'FIXED' AS segment_type, 'CRM-CT' AS segment_value,
           NULL AS format_pattern, 1 AS segment_order, '固定前缀 CRM-CT' AS remark
    UNION ALL SELECT 202612221600000602 AS id, 'CRM_CONTRACT' AS rule_code, 'sep1' AS segment_code, '分隔符' AS segment_name,
           'SEPARATOR' AS segment_type, '-' AS segment_value,
           NULL AS format_pattern, 2 AS segment_order, '分隔符 -' AS remark
    UNION ALL SELECT 202612221600000603 AS id, 'CRM_CONTRACT' AS rule_code, 'date' AS segment_code, '合同编号日期' AS segment_name,
           'DATE' AS segment_type, NULL AS segment_value,
           'yyyyMM' AS format_pattern, 3 AS segment_order, '日期 yyyyMM' AS remark
    UNION ALL SELECT 202612221600000604 AS id, 'CRM_CONTRACT' AS rule_code, 'sep2' AS segment_code, '分隔符' AS segment_name,
           'SEPARATOR' AS segment_type, '-' AS segment_value,
           NULL AS format_pattern, 4 AS segment_order, '分隔符 -' AS remark
    UNION ALL SELECT 202612221600000605 AS id, 'CRM_CONTRACT' AS rule_code, 'seq' AS segment_code, '合同编号月流水' AS segment_name,
           'SEQUENCE' AS segment_type, NULL AS segment_value,
           NULL AS format_pattern, 5 AS segment_order, '6 位月流水号' AS remark
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id)
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_code = x.segment_code);

-- ---------- 7) CRM_CONTRACT_CHANGE（crm_contract_change.change_no） ----------
INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT 202612221600000107, 'CRM_CONTRACT_CHANGE', 'CRM合同变更编号', 'CRM_CONTRACT_CHANGE', 1, 100, NULL,
       'MONTHLY', 'GLOBAL', NULL, 1, 1, 6,
       NULL, 'EXPAND', NULL, NULL, 1, 'CRM-CC+yyyyMM+6位月流水（如 CRM-CC-202612-000001），自动生成不可修改',
       'admin', NOW(), 'admin', NOW(), '0'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule r WHERE r.rule_code = 'CRM_CONTRACT_CHANGE');

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     format_pattern, segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value,
       x.format_pattern, x.segment_order, 1, x.remark, NOW()
FROM (
    SELECT 202612221600000701 AS id, 'CRM_CONTRACT_CHANGE' AS rule_code, 'prefix' AS segment_code, '合同变更编号前缀' AS segment_name,
           'FIXED' AS segment_type, 'CRM-CC' AS segment_value,
           NULL AS format_pattern, 1 AS segment_order, '固定前缀 CRM-CC' AS remark
    UNION ALL SELECT 202612221600000702 AS id, 'CRM_CONTRACT_CHANGE' AS rule_code, 'sep1' AS segment_code, '分隔符' AS segment_name,
           'SEPARATOR' AS segment_type, '-' AS segment_value,
           NULL AS format_pattern, 2 AS segment_order, '分隔符 -' AS remark
    UNION ALL SELECT 202612221600000703 AS id, 'CRM_CONTRACT_CHANGE' AS rule_code, 'date' AS segment_code, '合同变更编号日期' AS segment_name,
           'DATE' AS segment_type, NULL AS segment_value,
           'yyyyMM' AS format_pattern, 3 AS segment_order, '日期 yyyyMM' AS remark
    UNION ALL SELECT 202612221600000704 AS id, 'CRM_CONTRACT_CHANGE' AS rule_code, 'sep2' AS segment_code, '分隔符' AS segment_name,
           'SEPARATOR' AS segment_type, '-' AS segment_value,
           NULL AS format_pattern, 4 AS segment_order, '分隔符 -' AS remark
    UNION ALL SELECT 202612221600000705 AS id, 'CRM_CONTRACT_CHANGE' AS rule_code, 'seq' AS segment_code, '合同变更编号月流水' AS segment_name,
           'SEQUENCE' AS segment_type, NULL AS segment_value,
           NULL AS format_pattern, 5 AS segment_order, '6 位月流水号' AS remark
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id)
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_code = x.segment_code);

-- ---------- 8) CRM_RECEIVABLE_PLAN（crm_receivable_plan.plan_no） ----------
INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT 202612221600000108, 'CRM_RECEIVABLE_PLAN', 'CRM应收计划编号', 'CRM_RECEIVABLE_PLAN', 1, 100, NULL,
       'MONTHLY', 'GLOBAL', NULL, 1, 1, 6,
       NULL, 'EXPAND', NULL, NULL, 1, 'CRM-RP+yyyyMM+6位月流水（如 CRM-RP-202612-000001），自动生成不可修改',
       'admin', NOW(), 'admin', NOW(), '0'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule r WHERE r.rule_code = 'CRM_RECEIVABLE_PLAN');

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     format_pattern, segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value,
       x.format_pattern, x.segment_order, 1, x.remark, NOW()
FROM (
    SELECT 202612221600000801 AS id, 'CRM_RECEIVABLE_PLAN' AS rule_code, 'prefix' AS segment_code, '应收计划编号前缀' AS segment_name,
           'FIXED' AS segment_type, 'CRM-RP' AS segment_value,
           NULL AS format_pattern, 1 AS segment_order, '固定前缀 CRM-RP' AS remark
    UNION ALL SELECT 202612221600000802 AS id, 'CRM_RECEIVABLE_PLAN' AS rule_code, 'sep1' AS segment_code, '分隔符' AS segment_name,
           'SEPARATOR' AS segment_type, '-' AS segment_value,
           NULL AS format_pattern, 2 AS segment_order, '分隔符 -' AS remark
    UNION ALL SELECT 202612221600000803 AS id, 'CRM_RECEIVABLE_PLAN' AS rule_code, 'date' AS segment_code, '应收计划编号日期' AS segment_name,
           'DATE' AS segment_type, NULL AS segment_value,
           'yyyyMM' AS format_pattern, 3 AS segment_order, '日期 yyyyMM' AS remark
    UNION ALL SELECT 202612221600000804 AS id, 'CRM_RECEIVABLE_PLAN' AS rule_code, 'sep2' AS segment_code, '分隔符' AS segment_name,
           'SEPARATOR' AS segment_type, '-' AS segment_value,
           NULL AS format_pattern, 4 AS segment_order, '分隔符 -' AS remark
    UNION ALL SELECT 202612221600000805 AS id, 'CRM_RECEIVABLE_PLAN' AS rule_code, 'seq' AS segment_code, '应收计划编号月流水' AS segment_name,
           'SEQUENCE' AS segment_type, NULL AS segment_value,
           NULL AS format_pattern, 5 AS segment_order, '6 位月流水号' AS remark
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id)
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_code = x.segment_code);

-- ---------- 9) CRM_RECEIVABLE_ADJUSTMENT（crm_receivable_plan_adjustment.adjustment_no） ----------
INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT 202612221600000109, 'CRM_RECEIVABLE_ADJUSTMENT', 'CRM应收计划调整编号', 'CRM_RECEIVABLE_ADJUSTMENT', 1, 100, NULL,
       'MONTHLY', 'GLOBAL', NULL, 1, 1, 6,
       NULL, 'EXPAND', NULL, NULL, 1, 'CRM-RA+yyyyMM+6位月流水（如 CRM-RA-202612-000001），自动生成不可修改',
       'admin', NOW(), 'admin', NOW(), '0'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule r WHERE r.rule_code = 'CRM_RECEIVABLE_ADJUSTMENT');

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     format_pattern, segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value,
       x.format_pattern, x.segment_order, 1, x.remark, NOW()
FROM (
    SELECT 202612221600000901 AS id, 'CRM_RECEIVABLE_ADJUSTMENT' AS rule_code, 'prefix' AS segment_code, '应收调整编号前缀' AS segment_name,
           'FIXED' AS segment_type, 'CRM-RA' AS segment_value,
           NULL AS format_pattern, 1 AS segment_order, '固定前缀 CRM-RA' AS remark
    UNION ALL SELECT 202612221600000902 AS id, 'CRM_RECEIVABLE_ADJUSTMENT' AS rule_code, 'sep1' AS segment_code, '分隔符' AS segment_name,
           'SEPARATOR' AS segment_type, '-' AS segment_value,
           NULL AS format_pattern, 2 AS segment_order, '分隔符 -' AS remark
    UNION ALL SELECT 202612221600000903 AS id, 'CRM_RECEIVABLE_ADJUSTMENT' AS rule_code, 'date' AS segment_code, '应收调整编号日期' AS segment_name,
           'DATE' AS segment_type, NULL AS segment_value,
           'yyyyMM' AS format_pattern, 3 AS segment_order, '日期 yyyyMM' AS remark
    UNION ALL SELECT 202612221600000904 AS id, 'CRM_RECEIVABLE_ADJUSTMENT' AS rule_code, 'sep2' AS segment_code, '分隔符' AS segment_name,
           'SEPARATOR' AS segment_type, '-' AS segment_value,
           NULL AS format_pattern, 4 AS segment_order, '分隔符 -' AS remark
    UNION ALL SELECT 202612221600000905 AS id, 'CRM_RECEIVABLE_ADJUSTMENT' AS rule_code, 'seq' AS segment_code, '应收调整编号月流水' AS segment_name,
           'SEQUENCE' AS segment_type, NULL AS segment_value,
           NULL AS format_pattern, 5 AS segment_order, '6 位月流水号' AS remark
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id)
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_code = x.segment_code);

-- ---------- 10) CRM_PAYMENT（crm_payment_record.payment_no） ----------
INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT 202612221600000110, 'CRM_PAYMENT', 'CRM付款申报编号', 'CRM_PAYMENT', 1, 100, NULL,
       'MONTHLY', 'GLOBAL', NULL, 1, 1, 6,
       NULL, 'EXPAND', NULL, NULL, 1, 'CRM-PY+yyyyMM+6位月流水（如 CRM-PY-202612-000001），自动生成不可修改',
       'admin', NOW(), 'admin', NOW(), '0'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule r WHERE r.rule_code = 'CRM_PAYMENT');

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     format_pattern, segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value,
       x.format_pattern, x.segment_order, 1, x.remark, NOW()
FROM (
    SELECT 202612221600001001 AS id, 'CRM_PAYMENT' AS rule_code, 'prefix' AS segment_code, '付款申报编号前缀' AS segment_name,
           'FIXED' AS segment_type, 'CRM-PY' AS segment_value,
           NULL AS format_pattern, 1 AS segment_order, '固定前缀 CRM-PY' AS remark
    UNION ALL SELECT 202612221600001002 AS id, 'CRM_PAYMENT' AS rule_code, 'sep1' AS segment_code, '分隔符' AS segment_name,
           'SEPARATOR' AS segment_type, '-' AS segment_value,
           NULL AS format_pattern, 2 AS segment_order, '分隔符 -' AS remark
    UNION ALL SELECT 202612221600001003 AS id, 'CRM_PAYMENT' AS rule_code, 'date' AS segment_code, '付款申报编号日期' AS segment_name,
           'DATE' AS segment_type, NULL AS segment_value,
           'yyyyMM' AS format_pattern, 3 AS segment_order, '日期 yyyyMM' AS remark
    UNION ALL SELECT 202612221600001004 AS id, 'CRM_PAYMENT' AS rule_code, 'sep2' AS segment_code, '分隔符' AS segment_name,
           'SEPARATOR' AS segment_type, '-' AS segment_value,
           NULL AS format_pattern, 4 AS segment_order, '分隔符 -' AS remark
    UNION ALL SELECT 202612221600001005 AS id, 'CRM_PAYMENT' AS rule_code, 'seq' AS segment_code, '付款申报编号月流水' AS segment_name,
           'SEQUENCE' AS segment_type, NULL AS segment_value,
           NULL AS format_pattern, 5 AS segment_order, '6 位月流水号' AS remark
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id)
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_code = x.segment_code);

-- ---------- 11) CRM_COLLECTION_FOLLOWUP（crm_collection_followup.followup_no） ----------
INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT 202612221600000111, 'CRM_COLLECTION_FOLLOWUP', 'CRM催收跟进编号', 'CRM_COLLECTION_FOLLOWUP', 1, 100, NULL,
       'MONTHLY', 'GLOBAL', NULL, 1, 1, 6,
       NULL, 'EXPAND', NULL, NULL, 1, 'CRM-CF+yyyyMM+6位月流水（如 CRM-CF-202612-000001），自动生成不可修改',
       'admin', NOW(), 'admin', NOW(), '0'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule r WHERE r.rule_code = 'CRM_COLLECTION_FOLLOWUP');

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     format_pattern, segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value,
       x.format_pattern, x.segment_order, 1, x.remark, NOW()
FROM (
    SELECT 202612221600001101 AS id, 'CRM_COLLECTION_FOLLOWUP' AS rule_code, 'prefix' AS segment_code, '催收跟进编号前缀' AS segment_name,
           'FIXED' AS segment_type, 'CRM-CF' AS segment_value,
           NULL AS format_pattern, 1 AS segment_order, '固定前缀 CRM-CF' AS remark
    UNION ALL SELECT 202612221600001102 AS id, 'CRM_COLLECTION_FOLLOWUP' AS rule_code, 'sep1' AS segment_code, '分隔符' AS segment_name,
           'SEPARATOR' AS segment_type, '-' AS segment_value,
           NULL AS format_pattern, 2 AS segment_order, '分隔符 -' AS remark
    UNION ALL SELECT 202612221600001103 AS id, 'CRM_COLLECTION_FOLLOWUP' AS rule_code, 'date' AS segment_code, '催收跟进编号日期' AS segment_name,
           'DATE' AS segment_type, NULL AS segment_value,
           'yyyyMM' AS format_pattern, 3 AS segment_order, '日期 yyyyMM' AS remark
    UNION ALL SELECT 202612221600001104 AS id, 'CRM_COLLECTION_FOLLOWUP' AS rule_code, 'sep2' AS segment_code, '分隔符' AS segment_name,
           'SEPARATOR' AS segment_type, '-' AS segment_value,
           NULL AS format_pattern, 4 AS segment_order, '分隔符 -' AS remark
    UNION ALL SELECT 202612221600001105 AS id, 'CRM_COLLECTION_FOLLOWUP' AS rule_code, 'seq' AS segment_code, '催收跟进编号月流水' AS segment_name,
           'SEQUENCE' AS segment_type, NULL AS segment_value,
           NULL AS format_pattern, 5 AS segment_order, '6 位月流水号' AS remark
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id)
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_code = x.segment_code);

-- ---------- 12) CRM_INVOICE_APPLICATION（crm_invoice_application.application_no） ----------
INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT 202612221600000112, 'CRM_INVOICE_APPLICATION', 'CRM开票申请编号', 'CRM_INVOICE_APPLICATION', 1, 100, NULL,
       'MONTHLY', 'GLOBAL', NULL, 1, 1, 6,
       NULL, 'EXPAND', NULL, NULL, 1, 'CRM-IA+yyyyMM+6位月流水（如 CRM-IA-202612-000001），自动生成不可修改',
       'admin', NOW(), 'admin', NOW(), '0'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule r WHERE r.rule_code = 'CRM_INVOICE_APPLICATION');

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     format_pattern, segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value,
       x.format_pattern, x.segment_order, 1, x.remark, NOW()
FROM (
    SELECT 202612221600001201 AS id, 'CRM_INVOICE_APPLICATION' AS rule_code, 'prefix' AS segment_code, '开票申请编号前缀' AS segment_name,
           'FIXED' AS segment_type, 'CRM-IA' AS segment_value,
           NULL AS format_pattern, 1 AS segment_order, '固定前缀 CRM-IA' AS remark
    UNION ALL SELECT 202612221600001202 AS id, 'CRM_INVOICE_APPLICATION' AS rule_code, 'sep1' AS segment_code, '分隔符' AS segment_name,
           'SEPARATOR' AS segment_type, '-' AS segment_value,
           NULL AS format_pattern, 2 AS segment_order, '分隔符 -' AS remark
    UNION ALL SELECT 202612221600001203 AS id, 'CRM_INVOICE_APPLICATION' AS rule_code, 'date' AS segment_code, '开票申请编号日期' AS segment_name,
           'DATE' AS segment_type, NULL AS segment_value,
           'yyyyMM' AS format_pattern, 3 AS segment_order, '日期 yyyyMM' AS remark
    UNION ALL SELECT 202612221600001204 AS id, 'CRM_INVOICE_APPLICATION' AS rule_code, 'sep2' AS segment_code, '分隔符' AS segment_name,
           'SEPARATOR' AS segment_type, '-' AS segment_value,
           NULL AS format_pattern, 4 AS segment_order, '分隔符 -' AS remark
    UNION ALL SELECT 202612221600001205 AS id, 'CRM_INVOICE_APPLICATION' AS rule_code, 'seq' AS segment_code, '开票申请编号月流水' AS segment_name,
           'SEQUENCE' AS segment_type, NULL AS segment_value,
           NULL AS format_pattern, 5 AS segment_order, '6 位月流水号' AS remark
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id)
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_code = x.segment_code);

-- ---------- 13) CRM_SERVICE_TICKET（crm_service_ticket.ticket_no） ----------
INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT 202612221600000113, 'CRM_SERVICE_TICKET', 'CRM客户服务单编号', 'CRM_SERVICE_TICKET', 1, 100, NULL,
       'MONTHLY', 'GLOBAL', NULL, 1, 1, 6,
       NULL, 'EXPAND', NULL, NULL, 1, 'CRM-ST+yyyyMM+6位月流水（如 CRM-ST-202612-000001），自动生成不可修改',
       'admin', NOW(), 'admin', NOW(), '0'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule r WHERE r.rule_code = 'CRM_SERVICE_TICKET');

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     format_pattern, segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value,
       x.format_pattern, x.segment_order, 1, x.remark, NOW()
FROM (
    SELECT 202612221600001301 AS id, 'CRM_SERVICE_TICKET' AS rule_code, 'prefix' AS segment_code, '服务单编号前缀' AS segment_name,
           'FIXED' AS segment_type, 'CRM-ST' AS segment_value,
           NULL AS format_pattern, 1 AS segment_order, '固定前缀 CRM-ST' AS remark
    UNION ALL SELECT 202612221600001302 AS id, 'CRM_SERVICE_TICKET' AS rule_code, 'sep1' AS segment_code, '分隔符' AS segment_name,
           'SEPARATOR' AS segment_type, '-' AS segment_value,
           NULL AS format_pattern, 2 AS segment_order, '分隔符 -' AS remark
    UNION ALL SELECT 202612221600001303 AS id, 'CRM_SERVICE_TICKET' AS rule_code, 'date' AS segment_code, '服务单编号日期' AS segment_name,
           'DATE' AS segment_type, NULL AS segment_value,
           'yyyyMM' AS format_pattern, 3 AS segment_order, '日期 yyyyMM' AS remark
    UNION ALL SELECT 202612221600001304 AS id, 'CRM_SERVICE_TICKET' AS rule_code, 'sep2' AS segment_code, '分隔符' AS segment_name,
           'SEPARATOR' AS segment_type, '-' AS segment_value,
           NULL AS format_pattern, 4 AS segment_order, '分隔符 -' AS remark
    UNION ALL SELECT 202612221600001305 AS id, 'CRM_SERVICE_TICKET' AS rule_code, 'seq' AS segment_code, '服务单编号月流水' AS segment_name,
           'SEQUENCE' AS segment_type, NULL AS segment_value,
           NULL AS format_pattern, 5 AS segment_order, '6 位月流水号' AS remark
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id)
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_code = x.segment_code);

-- ============================================================================
-- C. 后置校验（只读）
-- ============================================================================
SELECT '字典类型数' AS check_item, COUNT(*) AS actual, 49 AS expected
FROM sys_dict_type WHERE dict_type LIKE 'crm\_%'
UNION ALL
SELECT '字典数据数', COUNT(*), 222
FROM sys_dict_data WHERE dict_type LIKE 'crm\_%'
UNION ALL
SELECT '编号规则数', COUNT(*), 13 FROM sys_number_rule WHERE rule_code LIKE 'CRM\_%'
UNION ALL
SELECT '编号片段数', COUNT(*), 65 FROM sys_number_rule_segment s JOIN sys_number_rule r ON r.id = s.rule_id WHERE r.rule_code LIKE 'CRM\_%';

-- 编号规则与片段明细（只读，供人工核对格式）
SELECT r.rule_code, r.rule_name, r.reset_type, r.sequence_scope, r.sequence_length, r.status,
       GROUP_CONCAT(CASE s.segment_type
           WHEN 'FIXED' THEN s.segment_value
           WHEN 'SEPARATOR' THEN s.segment_value
           WHEN 'DATE' THEN CONCAT('<', s.format_pattern, '>')
           WHEN 'SEQUENCE' THEN CONCAT('<SEQ:', r.sequence_length, '>')
           ELSE CONCAT('<', s.segment_type, '>') END ORDER BY s.segment_order SEPARATOR '') AS format_pattern
FROM sys_number_rule r
JOIN sys_number_rule_segment s ON s.rule_id = r.id AND s.enabled = 1
WHERE r.rule_code LIKE 'CRM\_%'
GROUP BY r.id, r.rule_code, r.rule_name, r.reset_type, r.sequence_scope, r.sequence_length, r.status
ORDER BY r.rule_code;
