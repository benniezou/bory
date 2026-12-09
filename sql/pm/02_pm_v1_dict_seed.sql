-- ============================================================================
-- 制造业 ERP 项目管理 V1.0 —— 字典种子（幂等：按 dict_type / dict_value 守卫）
-- 命名：erp_pm_<域>_<项>，沿用库内 erp_* 惯例
-- 来源标注：remark = 「PM V1.0 方案定义」= 字段字典·状态与枚举页给出的值域；
--           「PM V1.0 默认值」= 方案未给值域，由本轮实现定义，待业务确认（见 per/PM_V1.0_待审枚举清单.md）
-- ============================================================================

SET @dict_id := (SELECT COALESCE(MAX(dict_id), 0) FROM sys_dict_type);
SET @dict_code := (SELECT COALESCE(MAX(dict_code), 0) FROM sys_dict_data);

-- 项目状态 (erp_pm_project_status)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, '项目状态', 'erp_pm_project_status', '0', 'admin', NOW(), 'PM V1.0 方案定义（字段字典·状态与枚举）'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pm_project_status');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, '草稿', 'DRAFT', 'erp_pm_project_status', '', 'info', 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_project_status' AND dict_value = 'DRAFT');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '进行中', 'ACTIVE', 'erp_pm_project_status', '', 'primary', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_project_status' AND dict_value = 'ACTIVE');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 3, '暂停', 'ON_HOLD', 'erp_pm_project_status', '', 'warning', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_project_status' AND dict_value = 'ON_HOLD');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 4, '已结项', 'CLOSED', 'erp_pm_project_status', '', 'success', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_project_status' AND dict_value = 'CLOSED');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 5, '已取消', 'CANCELLED', 'erp_pm_project_status', '', 'danger', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_project_status' AND dict_value = 'CANCELLED');

-- 项目结项状态 (erp_pm_closure_status)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, '项目结项状态', 'erp_pm_closure_status', '0', 'admin', NOW(), 'PM V1.0 方案定义（字段字典·状态与枚举）'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pm_closure_status');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, '未开始', 'NOT_STARTED', 'erp_pm_closure_status', '', 'info', 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_closure_status' AND dict_value = 'NOT_STARTED');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '检查中', 'CHECKING', 'erp_pm_closure_status', '', 'warning', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_closure_status' AND dict_value = 'CHECKING');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 3, '检查通过待关闭', 'READY', 'erp_pm_closure_status', '', 'primary', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_closure_status' AND dict_value = 'READY');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 4, '已关闭', 'CLOSED', 'erp_pm_closure_status', '', 'success', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_closure_status' AND dict_value = 'CLOSED');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 5, '检查未通过', 'REJECTED', 'erp_pm_closure_status', '', 'danger', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_closure_status' AND dict_value = 'REJECTED');

-- 任务状态 (erp_pm_task_status)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, '任务状态', 'erp_pm_task_status', '0', 'admin', NOW(), 'PM V1.0 方案定义（字段字典·状态与枚举）'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pm_task_status');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, '待开始', 'TODO', 'erp_pm_task_status', '', 'info', 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_task_status' AND dict_value = 'TODO');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '进行中', 'IN_PROGRESS', 'erp_pm_task_status', '', 'primary', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_task_status' AND dict_value = 'IN_PROGRESS');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 3, '阻塞', 'BLOCKED', 'erp_pm_task_status', '', 'warning', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_task_status' AND dict_value = 'BLOCKED');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 4, '已完成', 'COMPLETED', 'erp_pm_task_status', '', 'success', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_task_status' AND dict_value = 'COMPLETED');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 5, '已取消', 'CANCELLED', 'erp_pm_task_status', '', 'danger', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_task_status' AND dict_value = 'CANCELLED');

-- 任务成员角色 (erp_pm_task_member_role)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, '任务成员角色', 'erp_pm_task_member_role', '0', 'admin', NOW(), 'PM V1.0 方案定义（字段字典·状态与枚举）'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pm_task_member_role');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, '共同责任人', 'RESPONSIBLE', 'erp_pm_task_member_role', '', 'primary', 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_task_member_role' AND dict_value = 'RESPONSIBLE');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '协作人', 'COLLABORATOR', 'erp_pm_task_member_role', '', 'info', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_task_member_role' AND dict_value = 'COLLABORATOR');

-- 任务成员责任状态 (erp_pm_task_member_status)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, '任务成员责任状态', 'erp_pm_task_member_status', '0', 'admin', NOW(), 'PM V1.0 方案定义（字段字典·状态与枚举）'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pm_task_member_status');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, '进行中', 'ACTIVE', 'erp_pm_task_member_status', '', 'info', 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_task_member_status' AND dict_value = 'ACTIVE');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '已完成', 'COMPLETED', 'erp_pm_task_member_status', '', 'success', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_task_member_status' AND dict_value = 'COMPLETED');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 3, '已退出', 'WITHDRAWN', 'erp_pm_task_member_status', '', 'danger', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_task_member_status' AND dict_value = 'WITHDRAWN');

-- 工时记录状态 (erp_pm_worklog_status)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, '工时记录状态', 'erp_pm_worklog_status', '0', 'admin', NOW(), 'PM V1.0 方案定义（字段字典·状态与枚举）'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pm_worklog_status');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, '草稿', 'DRAFT', 'erp_pm_worklog_status', '', 'info', 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_worklog_status' AND dict_value = 'DRAFT');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '已确认', 'CONFIRMED', 'erp_pm_worklog_status', '', 'success', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_worklog_status' AND dict_value = 'CONFIRMED');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 3, '已冲销', 'VOID', 'erp_pm_worklog_status', '', 'danger', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_worklog_status' AND dict_value = 'VOID');

-- 预算状态 (erp_pm_budget_status)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, '预算状态', 'erp_pm_budget_status', '0', 'admin', NOW(), 'PM V1.0 方案定义（字段字典·状态与枚举）'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pm_budget_status');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, '草稿', 'DRAFT', 'erp_pm_budget_status', '', 'info', 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_budget_status' AND dict_value = 'DRAFT');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '生效', 'ACTIVE', 'erp_pm_budget_status', '', 'primary', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_budget_status' AND dict_value = 'ACTIVE');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 3, '冻结', 'FROZEN', 'erp_pm_budget_status', '', 'warning', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_budget_status' AND dict_value = 'FROZEN');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 4, '已关闭', 'CLOSED', 'erp_pm_budget_status', '', 'success', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_budget_status' AND dict_value = 'CLOSED');

-- 阶段评审结果 (erp_pm_gate_result)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, '阶段评审结果', 'erp_pm_gate_result', '0', 'admin', NOW(), 'PM V1.0 方案定义（字段字典·状态与枚举）'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pm_gate_result');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, '通过', 'PASS', 'erp_pm_gate_result', '', 'success', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_gate_result' AND dict_value = 'PASS');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '有条件通过', 'CONDITIONAL_PASS', 'erp_pm_gate_result', '', 'warning', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_gate_result' AND dict_value = 'CONDITIONAL_PASS');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 3, '不通过', 'FAIL', 'erp_pm_gate_result', '', 'danger', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_gate_result' AND dict_value = 'FAIL');

-- 交付物交付状态 (erp_pm_delivery_status)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, '交付物交付状态', 'erp_pm_delivery_status', '0', 'admin', NOW(), 'PM V1.0 方案定义（字段字典·状态与枚举）'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pm_delivery_status');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, '已计划', 'PLANNED', 'erp_pm_delivery_status', '', 'info', 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_delivery_status' AND dict_value = 'PLANNED');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '审核中', 'IN_REVIEW', 'erp_pm_delivery_status', '', 'warning', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_delivery_status' AND dict_value = 'IN_REVIEW');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 3, '已验收', 'ACCEPTED', 'erp_pm_delivery_status', '', 'primary', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_delivery_status' AND dict_value = 'ACCEPTED');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 4, '已交付', 'DELIVERED', 'erp_pm_delivery_status', '', 'success', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_delivery_status' AND dict_value = 'DELIVERED');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 5, '已驳回', 'REJECTED', 'erp_pm_delivery_status', '', 'danger', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_delivery_status' AND dict_value = 'REJECTED');

-- 项目/需求优先级 (erp_pm_priority)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, '项目/需求优先级', 'erp_pm_priority', '0', 'admin', NOW(), 'PM V1.0 默认值（待业务确认）'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pm_priority');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, '低', 'LOW', 'erp_pm_priority', '', 'info', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_priority' AND dict_value = 'LOW');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '普通', 'NORMAL', 'erp_pm_priority', '', 'primary', 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_priority' AND dict_value = 'NORMAL');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 3, '高', 'HIGH', 'erp_pm_priority', '', 'warning', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_priority' AND dict_value = 'HIGH');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 4, '紧急', 'URGENT', 'erp_pm_priority', '', 'danger', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_priority' AND dict_value = 'URGENT');

-- 项目来源 (erp_pm_project_source)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, '项目来源', 'erp_pm_project_source', '0', 'admin', NOW(), 'PM V1.0 默认值（待业务确认）'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pm_project_source');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, '客户项目', 'CUSTOMER', 'erp_pm_project_source', '', 'primary', 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_project_source' AND dict_value = 'CUSTOMER');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '内部项目', 'INTERNAL', 'erp_pm_project_source', '', 'info', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_project_source' AND dict_value = 'INTERNAL');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 3, '研发项目', 'RD', 'erp_pm_project_source', '', 'warning', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_project_source' AND dict_value = 'RD');

-- 项目成员角色 (erp_pm_project_member_role)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, '项目成员角色', 'erp_pm_project_member_role', '0', 'admin', NOW(), 'PM V1.0 默认值（待业务确认）'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pm_project_member_role');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, '项目经理', 'PM', 'erp_pm_project_member_role', '', 'primary', 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_project_member_role' AND dict_value = 'PM');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '工程师', 'ENGINEER', 'erp_pm_project_member_role', '', 'info', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_project_member_role' AND dict_value = 'ENGINEER');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 3, '品质', 'QA', 'erp_pm_project_member_role', '', 'warning', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_project_member_role' AND dict_value = 'QA');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 4, '采购', 'PURCHASER', 'erp_pm_project_member_role', '', 'info', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_project_member_role' AND dict_value = 'PURCHASER');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 5, '财务', 'FINANCE', 'erp_pm_project_member_role', '', 'info', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_project_member_role' AND dict_value = 'FINANCE');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 6, '其他', 'OTHER', 'erp_pm_project_member_role', '', 'info', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_project_member_role' AND dict_value = 'OTHER');

-- 项目成员状态 (erp_pm_project_member_status)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, '项目成员状态', 'erp_pm_project_member_status', '0', 'admin', NOW(), 'PM V1.0 默认值（待业务确认）'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pm_project_member_status');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, '在岗', 'ACTIVE', 'erp_pm_project_member_status', '', 'primary', 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_project_member_status' AND dict_value = 'ACTIVE');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '暂停', 'SUSPENDED', 'erp_pm_project_member_status', '', 'warning', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_project_member_status' AND dict_value = 'SUSPENDED');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 3, '已退出', 'LEFT', 'erp_pm_project_member_status', '', 'danger', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_project_member_status' AND dict_value = 'LEFT');

-- 项目阶段状态 (erp_pm_phase_status)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, '项目阶段状态', 'erp_pm_phase_status', '0', 'admin', NOW(), 'PM V1.0 默认值（待业务确认）'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pm_phase_status');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, '未开始', 'NOT_STARTED', 'erp_pm_phase_status', '', 'info', 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_phase_status' AND dict_value = 'NOT_STARTED');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '进行中', 'IN_PROGRESS', 'erp_pm_phase_status', '', 'primary', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_phase_status' AND dict_value = 'IN_PROGRESS');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 3, '已完成', 'COMPLETED', 'erp_pm_phase_status', '', 'success', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_phase_status' AND dict_value = 'COMPLETED');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 4, '已取消', 'CANCELLED', 'erp_pm_phase_status', '', 'danger', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_phase_status' AND dict_value = 'CANCELLED');

-- 任务类型 (erp_pm_task_type)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, '任务类型', 'erp_pm_task_type', '0', 'admin', NOW(), 'PM V1.0 默认值（待业务确认）'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pm_task_type');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, '普通', 'NORMAL', 'erp_pm_task_type', '', 'info', 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_task_type' AND dict_value = 'NORMAL');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '研发', 'RD', 'erp_pm_task_type', '', 'primary', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_task_type' AND dict_value = 'RD');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 3, '试制', 'PROTOTYPE', 'erp_pm_task_type', '', 'warning', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_task_type' AND dict_value = 'PROTOTYPE');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 4, '测试', 'TEST', 'erp_pm_task_type', '', 'primary', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_task_type' AND dict_value = 'TEST');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 5, '采购', 'PURCHASE', 'erp_pm_task_type', '', 'info', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_task_type' AND dict_value = 'PURCHASE');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 6, '其他', 'OTHER', 'erp_pm_task_type', '', 'info', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_task_type' AND dict_value = 'OTHER');

-- 任务依赖类型 (erp_pm_task_dependency_type)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, '任务依赖类型', 'erp_pm_task_dependency_type', '0', 'admin', NOW(), 'PM V1.0 默认值（待业务确认）'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pm_task_dependency_type');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, '完成-开始', 'FS', 'erp_pm_task_dependency_type', '', 'primary', 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_task_dependency_type' AND dict_value = 'FS');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '开始-开始', 'SS', 'erp_pm_task_dependency_type', '', 'info', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_task_dependency_type' AND dict_value = 'SS');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 3, '完成-完成', 'FF', 'erp_pm_task_dependency_type', '', 'info', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_task_dependency_type' AND dict_value = 'FF');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 4, '开始-完成', 'SF', 'erp_pm_task_dependency_type', '', 'warning', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_task_dependency_type' AND dict_value = 'SF');

-- 里程碑状态 (erp_pm_milestone_status)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, '里程碑状态', 'erp_pm_milestone_status', '0', 'admin', NOW(), 'PM V1.0 默认值（待业务确认）'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pm_milestone_status');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, '待达成', 'PENDING', 'erp_pm_milestone_status', '', 'info', 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_milestone_status' AND dict_value = 'PENDING');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '已达成', 'ACHIEVED', 'erp_pm_milestone_status', '', 'success', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_milestone_status' AND dict_value = 'ACHIEVED');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 3, '已逾期', 'MISSED', 'erp_pm_milestone_status', '', 'warning', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_milestone_status' AND dict_value = 'MISSED');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 4, '已取消', 'CANCELLED', 'erp_pm_milestone_status', '', 'danger', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_milestone_status' AND dict_value = 'CANCELLED');

-- 预算调整状态 (erp_pm_budget_change_status)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, '预算调整状态', 'erp_pm_budget_change_status', '0', 'admin', NOW(), 'PM V1.0 默认值（待业务确认）'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pm_budget_change_status');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, '草稿', 'DRAFT', 'erp_pm_budget_change_status', '', 'info', 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_budget_change_status' AND dict_value = 'DRAFT');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '已提交', 'SUBMITTED', 'erp_pm_budget_change_status', '', 'warning', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_budget_change_status' AND dict_value = 'SUBMITTED');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 3, '已确认', 'CONFIRMED', 'erp_pm_budget_change_status', '', 'success', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_budget_change_status' AND dict_value = 'CONFIRMED');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 4, '已驳回', 'REJECTED', 'erp_pm_budget_change_status', '', 'danger', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_budget_change_status' AND dict_value = 'REJECTED');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 5, '已取消', 'CANCELLED', 'erp_pm_budget_change_status', '', 'danger', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_budget_change_status' AND dict_value = 'CANCELLED');

-- 成本类别 (erp_pm_cost_category)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, '成本类别', 'erp_pm_cost_category', '0', 'admin', NOW(), 'PM V1.0 默认值（待业务确认）'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pm_cost_category');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, '人工', 'LABOR', 'erp_pm_cost_category', '', 'primary', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_cost_category' AND dict_value = 'LABOR');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '材料', 'MATERIAL', 'erp_pm_cost_category', '', 'primary', 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_cost_category' AND dict_value = 'MATERIAL');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 3, '设备', 'EQUIPMENT', 'erp_pm_cost_category', '', 'info', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_cost_category' AND dict_value = 'EQUIPMENT');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 4, '外协', 'OUTSOURCE', 'erp_pm_cost_category', '', 'warning', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_cost_category' AND dict_value = 'OUTSOURCE');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 5, '差旅', 'TRAVEL', 'erp_pm_cost_category', '', 'info', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_cost_category' AND dict_value = 'TRAVEL');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 6, '其他', 'OTHER', 'erp_pm_cost_category', '', 'info', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_cost_category' AND dict_value = 'OTHER');

-- 成本来源类型 (erp_pm_cost_source_type)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, '成本来源类型', 'erp_pm_cost_source_type', '0', 'admin', NOW(), 'PM V1.0 默认值（待业务确认）'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pm_cost_source_type');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, '手工录入', 'MANUAL', 'erp_pm_cost_source_type', '', 'info', 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_cost_source_type' AND dict_value = 'MANUAL');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '采购', 'PURCHASE', 'erp_pm_cost_source_type', '', 'primary', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_cost_source_type' AND dict_value = 'PURCHASE');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 3, '工时折算', 'WORKLOG', 'erp_pm_cost_source_type', '', 'info', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_cost_source_type' AND dict_value = 'WORKLOG');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 4, '导入', 'IMPORT', 'erp_pm_cost_source_type', '', 'warning', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_cost_source_type' AND dict_value = 'IMPORT');

-- 成本审核状态 (erp_pm_cost_status)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, '成本审核状态', 'erp_pm_cost_status', '0', 'admin', NOW(), 'PM V1.0 默认值（待业务确认）'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pm_cost_status');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, '草稿', 'DRAFT', 'erp_pm_cost_status', '', 'info', 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_cost_status' AND dict_value = 'DRAFT');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '已确认', 'CONFIRMED', 'erp_pm_cost_status', '', 'success', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_cost_status' AND dict_value = 'CONFIRMED');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 3, '已作废', 'VOID', 'erp_pm_cost_status', '', 'danger', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_cost_status' AND dict_value = 'VOID');

-- 项目变更类型 (erp_pm_change_type)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, '项目变更类型', 'erp_pm_change_type', '0', 'admin', NOW(), 'PM V1.0 默认值（待业务确认）'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pm_change_type');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, '范围', 'SCOPE', 'erp_pm_change_type', '', 'primary', 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_change_type' AND dict_value = 'SCOPE');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '进度', 'SCHEDULE', 'erp_pm_change_type', '', 'warning', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_change_type' AND dict_value = 'SCHEDULE');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 3, '成本', 'COST', 'erp_pm_change_type', '', 'primary', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_change_type' AND dict_value = 'COST');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 4, '技术', 'TECHNICAL', 'erp_pm_change_type', '', 'info', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_change_type' AND dict_value = 'TECHNICAL');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 5, '其他', 'OTHER', 'erp_pm_change_type', '', 'info', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_change_type' AND dict_value = 'OTHER');

-- 项目变更状态 (erp_pm_change_status)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, '项目变更状态', 'erp_pm_change_status', '0', 'admin', NOW(), 'PM V1.0 默认值（待业务确认）'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pm_change_status');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, '草稿', 'DRAFT', 'erp_pm_change_status', '', 'info', 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_change_status' AND dict_value = 'DRAFT');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '已提交', 'SUBMITTED', 'erp_pm_change_status', '', 'warning', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_change_status' AND dict_value = 'SUBMITTED');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 3, '已批准', 'APPROVED', 'erp_pm_change_status', '', 'success', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_change_status' AND dict_value = 'APPROVED');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 4, '已驳回', 'REJECTED', 'erp_pm_change_status', '', 'danger', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_change_status' AND dict_value = 'REJECTED');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 5, '已取消', 'CANCELLED', 'erp_pm_change_status', '', 'danger', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_change_status' AND dict_value = 'CANCELLED');

-- 交付物类型 (erp_pm_deliverable_type)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, '交付物类型', 'erp_pm_deliverable_type', '0', 'admin', NOW(), 'PM V1.0 默认值（待业务确认）'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pm_deliverable_type');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, '文档', 'DOCUMENT', 'erp_pm_deliverable_type', '', 'info', 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_deliverable_type' AND dict_value = 'DOCUMENT');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '图纸', 'DRAWING', 'erp_pm_deliverable_type', '', 'primary', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_deliverable_type' AND dict_value = 'DRAWING');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 3, '样品', 'SAMPLE', 'erp_pm_deliverable_type', '', 'warning', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_deliverable_type' AND dict_value = 'SAMPLE');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 4, '报告', 'REPORT', 'erp_pm_deliverable_type', '', 'info', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_deliverable_type' AND dict_value = 'REPORT');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 5, '软件', 'SOFTWARE', 'erp_pm_deliverable_type', '', 'primary', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_deliverable_type' AND dict_value = 'SOFTWARE');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 6, '其他', 'OTHER', 'erp_pm_deliverable_type', '', 'info', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_deliverable_type' AND dict_value = 'OTHER');

-- 交付物审核状态 (erp_pm_deliverable_review_status)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, '交付物审核状态', 'erp_pm_deliverable_review_status', '0', 'admin', NOW(), 'PM V1.0 默认值（待业务确认）'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pm_deliverable_review_status');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, '待审核', 'PENDING', 'erp_pm_deliverable_review_status', '', 'info', 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_deliverable_review_status' AND dict_value = 'PENDING');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '已通过', 'APPROVED', 'erp_pm_deliverable_review_status', '', 'success', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_deliverable_review_status' AND dict_value = 'APPROVED');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 3, '已驳回', 'REJECTED', 'erp_pm_deliverable_review_status', '', 'danger', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_deliverable_review_status' AND dict_value = 'REJECTED');

-- 问题类型 (erp_pm_issue_type)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, '问题类型', 'erp_pm_issue_type', '0', 'admin', NOW(), 'PM V1.0 默认值（待业务确认）'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pm_issue_type');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, '技术', 'TECHNICAL', 'erp_pm_issue_type', '', 'primary', 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_issue_type' AND dict_value = 'TECHNICAL');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '品质', 'QUALITY', 'erp_pm_issue_type', '', 'warning', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_issue_type' AND dict_value = 'QUALITY');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 3, '进度', 'SCHEDULE', 'erp_pm_issue_type', '', 'info', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_issue_type' AND dict_value = 'SCHEDULE');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 4, '资源', 'RESOURCE', 'erp_pm_issue_type', '', 'info', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_issue_type' AND dict_value = 'RESOURCE');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 5, '供应', 'SUPPLY', 'erp_pm_issue_type', '', 'warning', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_issue_type' AND dict_value = 'SUPPLY');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 6, '其他', 'OTHER', 'erp_pm_issue_type', '', 'info', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_issue_type' AND dict_value = 'OTHER');

-- 问题状态 (erp_pm_issue_status)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, '问题状态', 'erp_pm_issue_status', '0', 'admin', NOW(), 'PM V1.0 默认值（待业务确认）'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pm_issue_status');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, '待处理', 'OPEN', 'erp_pm_issue_status', '', 'danger', 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_issue_status' AND dict_value = 'OPEN');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '处理中', 'IN_PROGRESS', 'erp_pm_issue_status', '', 'primary', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_issue_status' AND dict_value = 'IN_PROGRESS');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 3, '已解决', 'RESOLVED', 'erp_pm_issue_status', '', 'success', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_issue_status' AND dict_value = 'RESOLVED');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 4, '已关闭', 'CLOSED', 'erp_pm_issue_status', '', 'info', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_issue_status' AND dict_value = 'CLOSED');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 5, '已取消', 'CANCELLED', 'erp_pm_issue_status', '', 'info', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_issue_status' AND dict_value = 'CANCELLED');

-- 问题严重程度 (erp_pm_issue_severity)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, '问题严重程度', 'erp_pm_issue_severity', '0', 'admin', NOW(), 'PM V1.0 默认值（待业务确认）'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pm_issue_severity');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, '低', 'LOW', 'erp_pm_issue_severity', '', 'info', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_issue_severity' AND dict_value = 'LOW');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '中', 'MEDIUM', 'erp_pm_issue_severity', '', 'primary', 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_issue_severity' AND dict_value = 'MEDIUM');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 3, '高', 'HIGH', 'erp_pm_issue_severity', '', 'warning', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_issue_severity' AND dict_value = 'HIGH');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 4, '严重', 'CRITICAL', 'erp_pm_issue_severity', '', 'danger', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_issue_severity' AND dict_value = 'CRITICAL');

-- 试制测试状态 (erp_pm_prototype_test_status)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, '试制测试状态', 'erp_pm_prototype_test_status', '0', 'admin', NOW(), 'PM V1.0 默认值（待业务确认）'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pm_prototype_test_status');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, '待测试', 'PENDING', 'erp_pm_prototype_test_status', '', 'info', 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_prototype_test_status' AND dict_value = 'PENDING');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '测试中', 'TESTING', 'erp_pm_prototype_test_status', '', 'primary', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_prototype_test_status' AND dict_value = 'TESTING');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 3, '通过', 'PASSED', 'erp_pm_prototype_test_status', '', 'success', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_prototype_test_status' AND dict_value = 'PASSED');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 4, '不通过', 'FAILED', 'erp_pm_prototype_test_status', '', 'danger', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_prototype_test_status' AND dict_value = 'FAILED');

-- 客户反馈状态 (erp_pm_customer_feedback_status)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, '客户反馈状态', 'erp_pm_customer_feedback_status', '0', 'admin', NOW(), 'PM V1.0 默认值（待业务确认）'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pm_customer_feedback_status');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, '待反馈', 'PENDING', 'erp_pm_customer_feedback_status', '', 'info', 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_customer_feedback_status' AND dict_value = 'PENDING');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '已反馈', 'RECEIVED', 'erp_pm_customer_feedback_status', '', 'primary', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_customer_feedback_status' AND dict_value = 'RECEIVED');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 3, '已确认', 'APPROVED', 'erp_pm_customer_feedback_status', '', 'success', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_customer_feedback_status' AND dict_value = 'APPROVED');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 4, '已否决', 'REJECTED', 'erp_pm_customer_feedback_status', '', 'danger', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_customer_feedback_status' AND dict_value = 'REJECTED');

-- 需求类型 (erp_pm_requirement_type)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, '需求类型', 'erp_pm_requirement_type', '0', 'admin', NOW(), 'PM V1.0 默认值（待业务确认）'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pm_requirement_type');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, '功能', 'FUNCTIONAL', 'erp_pm_requirement_type', '', 'primary', 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_requirement_type' AND dict_value = 'FUNCTIONAL');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '性能', 'PERFORMANCE', 'erp_pm_requirement_type', '', 'warning', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_requirement_type' AND dict_value = 'PERFORMANCE');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 3, '外观', 'APPEARANCE', 'erp_pm_requirement_type', '', 'info', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_requirement_type' AND dict_value = 'APPEARANCE');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 4, '包装', 'PACKAGING', 'erp_pm_requirement_type', '', 'info', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_requirement_type' AND dict_value = 'PACKAGING');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 5, '其他', 'OTHER', 'erp_pm_requirement_type', '', 'info', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_requirement_type' AND dict_value = 'OTHER');

-- 需求状态 (erp_pm_requirement_status)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, '需求状态', 'erp_pm_requirement_status', '0', 'admin', NOW(), 'PM V1.0 默认值（待业务确认）'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pm_requirement_status');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, '草稿', 'DRAFT', 'erp_pm_requirement_status', '', 'info', 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_requirement_status' AND dict_value = 'DRAFT');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '已确认', 'CONFIRMED', 'erp_pm_requirement_status', '', 'primary', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_requirement_status' AND dict_value = 'CONFIRMED');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 3, '开发中', 'IN_DEV', 'erp_pm_requirement_status', '', 'warning', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_requirement_status' AND dict_value = 'IN_DEV');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 4, '已验证', 'VERIFIED', 'erp_pm_requirement_status', '', 'success', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_requirement_status' AND dict_value = 'VERIFIED');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 5, '已关闭', 'CLOSED', 'erp_pm_requirement_status', '', 'info', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_requirement_status' AND dict_value = 'CLOSED');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 6, '已取消', 'CANCELLED', 'erp_pm_requirement_status', '', 'danger', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_requirement_status' AND dict_value = 'CANCELLED');

-- 需求来源 (erp_pm_requirement_source)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, '需求来源', 'erp_pm_requirement_source', '0', 'admin', NOW(), 'PM V1.0 默认值（待业务确认）'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pm_requirement_source');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, '客户', 'CUSTOMER', 'erp_pm_requirement_source', '', 'primary', 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_requirement_source' AND dict_value = 'CUSTOMER');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '销售', 'SALES', 'erp_pm_requirement_source', '', 'info', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_requirement_source' AND dict_value = 'SALES');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 3, '内部', 'INTERNAL', 'erp_pm_requirement_source', '', 'info', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_requirement_source' AND dict_value = 'INTERNAL');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 4, '售后', 'AFTERSALES', 'erp_pm_requirement_source', '', 'warning', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_requirement_source' AND dict_value = 'AFTERSALES');

-- 项目状态动作 (erp_pm_status_action)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, '项目状态动作', 'erp_pm_status_action', '0', 'admin', NOW(), 'PM V1.0 默认值（待业务确认）'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pm_status_action');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, '创建', 'CREATE', 'erp_pm_status_action', '', 'info', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_status_action' AND dict_value = 'CREATE');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '编辑', 'UPDATE', 'erp_pm_status_action', '', 'info', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_status_action' AND dict_value = 'UPDATE');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 3, '提交', 'SUBMIT', 'erp_pm_status_action', '', 'primary', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_status_action' AND dict_value = 'SUBMIT');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 4, '启动', 'START', 'erp_pm_status_action', '', 'primary', 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_status_action' AND dict_value = 'START');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 5, '暂停', 'PAUSE', 'erp_pm_status_action', '', 'warning', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_status_action' AND dict_value = 'PAUSE');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 6, '恢复', 'RESUME', 'erp_pm_status_action', '', 'primary', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_status_action' AND dict_value = 'RESUME');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 7, '结项', 'CLOSE', 'erp_pm_status_action', '', 'success', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_status_action' AND dict_value = 'CLOSE');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 8, '重开', 'REOPEN', 'erp_pm_status_action', '', 'warning', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_status_action' AND dict_value = 'REOPEN');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 9, '取消', 'CANCEL', 'erp_pm_status_action', '', 'danger', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_status_action' AND dict_value = 'CANCEL');

-- BOM关联状态 (erp_pm_bom_relation_status)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, 'BOM关联状态', 'erp_pm_bom_relation_status', '0', 'admin', NOW(), 'PM V1.0 默认值（待业务确认）'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pm_bom_relation_status');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, '生效', 'ACTIVE', 'erp_pm_bom_relation_status', '', 'primary', 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_bom_relation_status' AND dict_value = 'ACTIVE');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '已替换', 'REPLACED', 'erp_pm_bom_relation_status', '', 'info', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_bom_relation_status' AND dict_value = 'REPLACED');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 3, '已发布', 'RELEASED', 'erp_pm_bom_relation_status', '', 'success', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_bom_relation_status' AND dict_value = 'RELEASED');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 4, '已作废', 'OBSOLETE', 'erp_pm_bom_relation_status', '', 'danger', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_bom_relation_status' AND dict_value = 'OBSOLETE');

-- 检验关联类型 (erp_pm_qa_link_type)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, '检验关联类型', 'erp_pm_qa_link_type', '0', 'admin', NOW(), 'PM V1.0 默认值（待业务确认）'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pm_qa_link_type');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, '来料检验', 'IQC', 'erp_pm_qa_link_type', '', 'primary', 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_qa_link_type' AND dict_value = 'IQC');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '过程检验', 'IPQC', 'erp_pm_qa_link_type', '', 'info', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_qa_link_type' AND dict_value = 'IPQC');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 3, '终检', 'FQC', 'erp_pm_qa_link_type', '', 'warning', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_qa_link_type' AND dict_value = 'FQC');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 4, '出货检验', 'OQC', 'erp_pm_qa_link_type', '', 'primary', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_qa_link_type' AND dict_value = 'OQC');

-- 文件安全扫描状态 (erp_pm_file_scan_status)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, '文件安全扫描状态', 'erp_pm_file_scan_status', '0', 'admin', NOW(), 'PM V1.0 默认值（待业务确认）'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pm_file_scan_status');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, '待扫描', 'PENDING', 'erp_pm_file_scan_status', '', 'warning', 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_file_scan_status' AND dict_value = 'PENDING');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '扫描通过', 'CLEAN', 'erp_pm_file_scan_status', '', 'success', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_file_scan_status' AND dict_value = 'CLEAN');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 3, '发现威胁', 'INFECTED', 'erp_pm_file_scan_status', '', 'danger', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_file_scan_status' AND dict_value = 'INFECTED');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 4, '扫描异常', 'ERROR', 'erp_pm_file_scan_status', '', 'danger', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_file_scan_status' AND dict_value = 'ERROR');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 5, '已跳过', 'SKIPPED', 'erp_pm_file_scan_status', '', 'info', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_file_scan_status' AND dict_value = 'SKIPPED');

-- 文件状态 (erp_pm_file_status)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, '文件状态', 'erp_pm_file_status', '0', 'admin', NOW(), 'PM V1.0 默认值（待业务确认）'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pm_file_status');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, '已上传', 'UPLOADED', 'erp_pm_file_status', '', 'info', 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_file_status' AND dict_value = 'UPLOADED');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '可用', 'AVAILABLE', 'erp_pm_file_status', '', 'success', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_file_status' AND dict_value = 'AVAILABLE');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 3, '已锁定', 'LOCKED', 'erp_pm_file_status', '', 'warning', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_file_status' AND dict_value = 'LOCKED');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 4, '已归档', 'ARCHIVED', 'erp_pm_file_status', '', 'info', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_file_status' AND dict_value = 'ARCHIVED');

-- 文件目录类型 (erp_pm_file_folder_type)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, '文件目录类型', 'erp_pm_file_folder_type', '0', 'admin', NOW(), 'PM V1.0 默认值（待业务确认）'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pm_file_folder_type');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, '项目目录', 'PROJECT', 'erp_pm_file_folder_type', '', 'primary', 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_file_folder_type' AND dict_value = 'PROJECT');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '任务目录', 'TASK', 'erp_pm_file_folder_type', '', 'info', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_file_folder_type' AND dict_value = 'TASK');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 3, '交付目录', 'DELIVERABLE', 'erp_pm_file_folder_type', '', 'success', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_file_folder_type' AND dict_value = 'DELIVERABLE');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 4, '临时目录', 'TEMP', 'erp_pm_file_folder_type', '', 'warning', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_file_folder_type' AND dict_value = 'TEMP');

-- 文件授权对象类型 (erp_pm_file_target_type)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, '文件授权对象类型', 'erp_pm_file_target_type', '0', 'admin', NOW(), 'PM V1.0 默认值（待业务确认）'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pm_file_target_type');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, '用户', 'USER', 'erp_pm_file_target_type', '', 'primary', 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_file_target_type' AND dict_value = 'USER');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '角色', 'ROLE', 'erp_pm_file_target_type', '', 'info', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_file_target_type' AND dict_value = 'ROLE');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 3, '部门', 'DEPT', 'erp_pm_file_target_type', '', 'warning', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_file_target_type' AND dict_value = 'DEPT');

-- 文件资源类型 (erp_pm_file_resource_type)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, '文件资源类型', 'erp_pm_file_resource_type', '0', 'admin', NOW(), 'PM V1.0 默认值（待业务确认）'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pm_file_resource_type');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, '目录', 'FOLDER', 'erp_pm_file_resource_type', '', 'info', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_file_resource_type' AND dict_value = 'FOLDER');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '文件', 'FILE', 'erp_pm_file_resource_type', '', 'primary', 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_file_resource_type' AND dict_value = 'FILE');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 3, '版本', 'VERSION', 'erp_pm_file_resource_type', '', 'info', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_file_resource_type' AND dict_value = 'VERSION');

-- 文件业务对象类型 (erp_pm_file_object_type)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, '文件业务对象类型', 'erp_pm_file_object_type', '0', 'admin', NOW(), 'PM V1.0 默认值（待业务确认）'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pm_file_object_type');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, '项目', 'PROJECT', 'erp_pm_file_object_type', '', 'primary', 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_file_object_type' AND dict_value = 'PROJECT');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '任务', 'TASK', 'erp_pm_file_object_type', '', 'info', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_file_object_type' AND dict_value = 'TASK');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 3, '交付物', 'DELIVERABLE', 'erp_pm_file_object_type', '', 'success', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_file_object_type' AND dict_value = 'DELIVERABLE');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 4, '需求', 'REQUIREMENT', 'erp_pm_file_object_type', '', 'info', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_file_object_type' AND dict_value = 'REQUIREMENT');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 5, '试品', 'PROTOTYPE', 'erp_pm_file_object_type', '', 'info', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_file_object_type' AND dict_value = 'PROTOTYPE');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 6, '问题', 'ISSUE', 'erp_pm_file_object_type', '', 'warning', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_file_object_type' AND dict_value = 'ISSUE');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 7, '变更', 'CHANGE', 'erp_pm_file_object_type', '', 'warning', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_file_object_type' AND dict_value = 'CHANGE');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 8, '其他', 'OTHER', 'erp_pm_file_object_type', '', 'info', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_file_object_type' AND dict_value = 'OTHER');

-- 文件关系类型 (erp_pm_file_relation_type)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, '文件关系类型', 'erp_pm_file_relation_type', '0', 'admin', NOW(), 'PM V1.0 默认值（待业务确认）'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pm_file_relation_type');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, '附件', 'ATTACHMENT', 'erp_pm_file_relation_type', '', 'primary', 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_file_relation_type' AND dict_value = 'ATTACHMENT');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '参考', 'REFERENCE', 'erp_pm_file_relation_type', '', 'info', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_file_relation_type' AND dict_value = 'REFERENCE');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 3, '交付件', 'DELIVERABLE', 'erp_pm_file_relation_type', '', 'success', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_file_relation_type' AND dict_value = 'DELIVERABLE');

-- 工时类型 (erp_pm_worklog_type)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, '工时类型', 'erp_pm_worklog_type', '0', 'admin', NOW(), 'PM V1.0 默认值（待业务确认）'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pm_worklog_type');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, '正常', 'NORMAL', 'erp_pm_worklog_type', '', 'primary', 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_worklog_type' AND dict_value = 'NORMAL');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '加班', 'OVERTIME', 'erp_pm_worklog_type', '', 'warning', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_worklog_type' AND dict_value = 'OVERTIME');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 3, '返工', 'REWORK', 'erp_pm_worklog_type', '', 'danger', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_worklog_type' AND dict_value = 'REWORK');

-- 工时来源 (erp_pm_worklog_source)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, '工时来源', 'erp_pm_worklog_source', '0', 'admin', NOW(), 'PM V1.0 默认值（待业务确认）'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pm_worklog_source');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, '手工录入', 'MANUAL', 'erp_pm_worklog_source', '', 'info', 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_worklog_source' AND dict_value = 'MANUAL');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '计时', 'TIMER', 'erp_pm_worklog_source', '', 'primary', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_worklog_source' AND dict_value = 'TIMER');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 3, '导入', 'IMPORT', 'erp_pm_worklog_source', '', 'warning', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_worklog_source' AND dict_value = 'IMPORT');

-- 阶段评审类型 (erp_pm_gate_review_type)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, '阶段评审类型', 'erp_pm_gate_review_type', '0', 'admin', NOW(), 'PM V1.0 默认值（待业务确认）'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pm_gate_review_type');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, '进入阶段', 'ENTRY', 'erp_pm_gate_review_type', '', 'primary', 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_gate_review_type' AND dict_value = 'ENTRY');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '退出阶段', 'EXIT', 'erp_pm_gate_review_type', '', 'info', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_gate_review_type' AND dict_value = 'EXIT');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 3, '专项', 'ADHOC', 'erp_pm_gate_review_type', '', 'warning', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_gate_review_type' AND dict_value = 'ADHOC');

-- 研发客户确认状态 (erp_pm_rd_customer_approval)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, '研发客户确认状态', 'erp_pm_rd_customer_approval', '0', 'admin', NOW(), 'PM V1.0 默认值（待业务确认）'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pm_rd_customer_approval');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, '待确认', 'PENDING', 'erp_pm_rd_customer_approval', '', 'info', 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_rd_customer_approval' AND dict_value = 'PENDING');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '已确认', 'APPROVED', 'erp_pm_rd_customer_approval', '', 'success', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_rd_customer_approval' AND dict_value = 'APPROVED');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 3, '已否决', 'REJECTED', 'erp_pm_rd_customer_approval', '', 'danger', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_rd_customer_approval' AND dict_value = 'REJECTED');

-- 文件访问动作 (erp_pm_file_access_action)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, '文件访问动作', 'erp_pm_file_access_action', '0', 'admin', NOW(), 'PM V1.0 默认值（待业务确认）'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pm_file_access_action');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, '下载', 'DOWNLOAD', 'erp_pm_file_access_action', '', 'primary', 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_file_access_action' AND dict_value = 'DOWNLOAD');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '预览', 'PREVIEW', 'erp_pm_file_access_action', '', 'info', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_file_access_action' AND dict_value = 'PREVIEW');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 3, '上传', 'UPLOAD', 'erp_pm_file_access_action', '', 'primary', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_file_access_action' AND dict_value = 'UPLOAD');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 4, '删除', 'DELETE', 'erp_pm_file_access_action', '', 'danger', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_file_access_action' AND dict_value = 'DELETE');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 5, '分享', 'SHARE', 'erp_pm_file_access_action', '', 'warning', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_file_access_action' AND dict_value = 'SHARE');

-- 文件访问结果 (erp_pm_file_access_result)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, '文件访问结果', 'erp_pm_file_access_result', '0', 'admin', NOW(), 'PM V1.0 默认值（待业务确认）'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pm_file_access_result');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, '成功', 'SUCCESS', 'erp_pm_file_access_result', '', 'success', 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_file_access_result' AND dict_value = 'SUCCESS');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '拒绝', 'DENIED', 'erp_pm_file_access_result', '', 'danger', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_file_access_result' AND dict_value = 'DENIED');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 3, '不存在', 'NOT_FOUND', 'erp_pm_file_access_result', '', 'warning', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_file_access_result' AND dict_value = 'NOT_FOUND');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 4, '异常', 'ERROR', 'erp_pm_file_access_result', '', 'danger', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_file_access_result' AND dict_value = 'ERROR');
