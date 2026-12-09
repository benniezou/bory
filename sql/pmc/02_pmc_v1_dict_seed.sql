-- ============================================================================
-- 制造业 ERP PMC 生产计划管理中心 V1.0 —— 字典种子（幂等：按 dict_type / dict_value 守卫）
-- 命名：erp_pmc_<域>_<项>，沿用库内 erp_* 惯例。
-- 值域来源：PMC V1.0 设计定义；标注「本轮定义」的为设计未给值域、由实现定义，待业务确认。
-- 执行顺序：01 建表 → 02 字典 → 03 编号规则 → 04 菜单。
-- ============================================================================

SET @dict_id := (SELECT COALESCE(MAX(dict_id), 0) FROM sys_dict_type);
SET @dict_code := (SELECT COALESCE(MAX(dict_code), 0) FROM sys_dict_data);

-- 需求来源 (erp_pmc_demand_source)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, 'PMC需求来源', 'erp_pmc_demand_source', '0', 'admin', NOW(), 'PMC V1.0 设计定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pmc_demand_source');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, '销售订单', 'SALES_ORDER', 'erp_pmc_demand_source', '', 'primary', 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_demand_source' AND dict_value = 'SALES_ORDER');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '项目', 'PROJECT', 'erp_pmc_demand_source', '', 'success', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_demand_source' AND dict_value = 'PROJECT');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 3, '手工录入', 'MANUAL', 'erp_pmc_demand_source', '', 'info', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_demand_source' AND dict_value = 'MANUAL');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 4, '销售预测', 'FORECAST', 'erp_pmc_demand_source', '', 'warning', 'N', '0', 'admin', NOW(), '本轮定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_demand_source' AND dict_value = 'FORECAST');

-- 需求状态 (erp_pmc_demand_status)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, 'PMC需求状态', 'erp_pmc_demand_status', '0', 'admin', NOW(), 'PMC V1.0 设计定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pmc_demand_status');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, '草稿', 'DRAFT', 'erp_pmc_demand_status', '', 'info', 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_demand_status' AND dict_value = 'DRAFT');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '待计划', 'OPEN', 'erp_pmc_demand_status', '', 'warning', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_demand_status' AND dict_value = 'OPEN');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 3, '计划中', 'PLANNING', 'erp_pmc_demand_status', '', 'primary', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_demand_status' AND dict_value = 'PLANNING');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 4, '已排产', 'PLANNED', 'erp_pmc_demand_status', '', 'success', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_demand_status' AND dict_value = 'PLANNED');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 5, '已关闭', 'CLOSED', 'erp_pmc_demand_status', '', 'info', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_demand_status' AND dict_value = 'CLOSED');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 6, '已取消', 'CANCELLED', 'erp_pmc_demand_status', '', 'danger', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_demand_status' AND dict_value = 'CANCELLED');

-- 需求行状态 (erp_pmc_demand_line_status)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, 'PMC需求行状态', 'erp_pmc_demand_line_status', '0', 'admin', NOW(), 'PMC V1.0 设计定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pmc_demand_line_status');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, '待计划', 'OPEN', 'erp_pmc_demand_line_status', '', 'warning', 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_demand_line_status' AND dict_value = 'OPEN');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '部分排产', 'PARTIAL', 'erp_pmc_demand_line_status', '', 'primary', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_demand_line_status' AND dict_value = 'PARTIAL');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 3, '已排产', 'PLANNED', 'erp_pmc_demand_line_status', '', 'success', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_demand_line_status' AND dict_value = 'PLANNED');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 4, '已关闭', 'CLOSED', 'erp_pmc_demand_line_status', '', 'info', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_demand_line_status' AND dict_value = 'CLOSED');

-- MPS 期间类型 (erp_pmc_mps_period_type)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, 'PMC MPS期间类型', 'erp_pmc_mps_period_type', '0', 'admin', NOW(), 'PMC V1.0 设计定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pmc_mps_period_type');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, '按周', 'WEEK', 'erp_pmc_mps_period_type', '', 'info', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_mps_period_type' AND dict_value = 'WEEK');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '按月', 'MONTH', 'erp_pmc_mps_period_type', '', 'primary', 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_mps_period_type' AND dict_value = 'MONTH');

-- MPS 计划状态 (erp_pmc_mps_plan_status)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, 'PMC MPS计划状态', 'erp_pmc_mps_plan_status', '0', 'admin', NOW(), 'PMC V1.0 设计定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pmc_mps_plan_status');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, '草稿', 'DRAFT', 'erp_pmc_mps_plan_status', '', 'info', 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_mps_plan_status' AND dict_value = 'DRAFT');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '已审核', 'APPROVED', 'erp_pmc_mps_plan_status', '', 'primary', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_mps_plan_status' AND dict_value = 'APPROVED');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 3, '已下达', 'RELEASED', 'erp_pmc_mps_plan_status', '', 'success', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_mps_plan_status' AND dict_value = 'RELEASED');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 4, '已关闭', 'CLOSED', 'erp_pmc_mps_plan_status', '', 'info', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_mps_plan_status' AND dict_value = 'CLOSED');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 5, '已取消', 'CANCELLED', 'erp_pmc_mps_plan_status', '', 'danger', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_mps_plan_status' AND dict_value = 'CANCELLED');

-- MPS 行状态 (erp_pmc_mps_line_status)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, 'PMC MPS行状态', 'erp_pmc_mps_line_status', '0', 'admin', NOW(), 'PMC V1.0 设计定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pmc_mps_line_status');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, '草稿', 'DRAFT', 'erp_pmc_mps_line_status', '', 'info', 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_mps_line_status' AND dict_value = 'DRAFT');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '已审核', 'APPROVED', 'erp_pmc_mps_line_status', '', 'primary', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_mps_line_status' AND dict_value = 'APPROVED');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 3, '已排程', 'SCHEDULED', 'erp_pmc_mps_line_status', '', 'warning', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_mps_line_status' AND dict_value = 'SCHEDULED');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 4, '已建工单', 'ORDERED', 'erp_pmc_mps_line_status', '', 'success', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_mps_line_status' AND dict_value = 'ORDERED');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 5, '已关闭', 'CLOSED', 'erp_pmc_mps_line_status', '', 'info', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_mps_line_status' AND dict_value = 'CLOSED');

-- 排程计划状态 (erp_pmc_schedule_plan_status)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, 'PMC排程计划状态', 'erp_pmc_schedule_plan_status', '0', 'admin', NOW(), 'PMC V1.0 设计定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pmc_schedule_plan_status');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, '草稿', 'DRAFT', 'erp_pmc_schedule_plan_status', '', 'info', 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_schedule_plan_status' AND dict_value = 'DRAFT');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '已发布', 'PUBLISHED', 'erp_pmc_schedule_plan_status', '', 'success', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_schedule_plan_status' AND dict_value = 'PUBLISHED');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 3, '已关闭', 'CLOSED', 'erp_pmc_schedule_plan_status', '', 'info', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_schedule_plan_status' AND dict_value = 'CLOSED');

-- 排程任务状态 (erp_pmc_schedule_task_status)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, 'PMC排程任务状态', 'erp_pmc_schedule_task_status', '0', 'admin', NOW(), 'PMC V1.0 设计定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pmc_schedule_task_status');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, '待建单', 'PENDING', 'erp_pmc_schedule_task_status', '', 'info', 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_schedule_task_status' AND dict_value = 'PENDING');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '已建单', 'ORDERED', 'erp_pmc_schedule_task_status', '', 'primary', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_schedule_task_status' AND dict_value = 'ORDERED');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 3, '已下达', 'RELEASED', 'erp_pmc_schedule_task_status', '', 'warning', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_schedule_task_status' AND dict_value = 'RELEASED');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 4, '进行中', 'IN_PROGRESS', 'erp_pmc_schedule_task_status', '', 'primary', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_schedule_task_status' AND dict_value = 'IN_PROGRESS');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 5, '已完工', 'COMPLETED', 'erp_pmc_schedule_task_status', '', 'success', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_schedule_task_status' AND dict_value = 'COMPLETED');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 6, '已取消', 'CANCELLED', 'erp_pmc_schedule_task_status', '', 'danger', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_schedule_task_status' AND dict_value = 'CANCELLED');

-- 班次 (erp_pmc_shift_code)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, 'PMC班次', 'erp_pmc_shift_code', '0', 'admin', NOW(), '本轮定义：设计未给班次值域，默认只给白班，待业务确认'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pmc_shift_code');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, '白班', 'DAY', 'erp_pmc_shift_code', '', 'primary', 'Y', '0', 'admin', NOW(), '本轮定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_shift_code' AND dict_value = 'DAY');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '中班', 'MID', 'erp_pmc_shift_code', '', 'info', 'N', '0', 'admin', NOW(), '本轮定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_shift_code' AND dict_value = 'MID');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 3, '夜班', 'NIGHT', 'erp_pmc_shift_code', '', 'info', 'N', '0', 'admin', NOW(), '本轮定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_shift_code' AND dict_value = 'NIGHT');

-- 日历日期类型 (erp_pmc_calendar_day_type)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, 'PMC日历日期类型', 'erp_pmc_calendar_day_type', '0', 'admin', NOW(), 'PMC V1.0 设计定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pmc_calendar_day_type');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, '工作日', 'WORK', 'erp_pmc_calendar_day_type', '', 'success', 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_calendar_day_type' AND dict_value = 'WORK');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '休息日', 'REST', 'erp_pmc_calendar_day_type', '', 'info', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_calendar_day_type' AND dict_value = 'REST');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 3, '节假日', 'HOLIDAY', 'erp_pmc_calendar_day_type', '', 'danger', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_calendar_day_type' AND dict_value = 'HOLIDAY');

-- 齐套检查类型 (erp_pmc_kit_check_type)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, 'PMC齐套检查类型', 'erp_pmc_kit_check_type', '0', 'admin', NOW(), 'PMC V1.0 设计定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pmc_kit_check_type');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, '模拟齐套', 'SIMULATION', 'erp_pmc_kit_check_type', '', 'primary', 'Y', '0', 'admin', NOW(), '不锁料'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_kit_check_type' AND dict_value = 'SIMULATION');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '下达复核', 'RELEASE', 'erp_pmc_kit_check_type', '', 'warning', 'N', '0', 'admin', NOW(), '本轮定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_kit_check_type' AND dict_value = 'RELEASE');

-- 齐套检查范围 (erp_pmc_kit_scope)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, 'PMC齐套检查范围', 'erp_pmc_kit_scope', '0', 'admin', NOW(), 'PMC V1.0 设计定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pmc_kit_scope');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, '全部待下达工单', 'ALL', 'erp_pmc_kit_scope', '', 'primary', 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_kit_scope' AND dict_value = 'ALL');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '按车间', 'SITE', 'erp_pmc_kit_scope', '', 'info', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_kit_scope' AND dict_value = 'SITE');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 3, '按排程计划', 'SCHEDULE', 'erp_pmc_kit_scope', '', 'info', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_kit_scope' AND dict_value = 'SCHEDULE');

-- 齐套检查状态 (erp_pmc_kit_check_status)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, 'PMC齐套检查状态', 'erp_pmc_kit_check_status', '0', 'admin', NOW(), '本轮定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pmc_kit_check_status');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, '检查中', 'RUNNING', 'erp_pmc_kit_check_status', '', 'warning', 'N', '0', 'admin', NOW(), '本轮定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_kit_check_status' AND dict_value = 'RUNNING');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '已完成', 'COMPLETED', 'erp_pmc_kit_check_status', '', 'success', 'Y', '0', 'admin', NOW(), '本轮定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_kit_check_status' AND dict_value = 'COMPLETED');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 3, '失败', 'FAILED', 'erp_pmc_kit_check_status', '', 'danger', 'N', '0', 'admin', NOW(), '本轮定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_kit_check_status' AND dict_value = 'FAILED');

-- 齐套行状态 (erp_pmc_kit_line_status)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, 'PMC齐套行状态', 'erp_pmc_kit_line_status', '0', 'admin', NOW(), 'PMC V1.0 设计定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pmc_kit_line_status');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, '可齐套', 'KITTING', 'erp_pmc_kit_line_status', '', 'success', 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_kit_line_status' AND dict_value = 'KITTING');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '缺料', 'SHORTAGE', 'erp_pmc_kit_line_status', '', 'danger', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_kit_line_status' AND dict_value = 'SHORTAGE');

-- 预警类型 (erp_pmc_alert_type)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, 'PMC预警类型', 'erp_pmc_alert_type', '0', 'admin', NOW(), 'PMC V1.0 设计定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pmc_alert_type');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, '缺料', 'SHORTAGE', 'erp_pmc_alert_type', '', 'danger', 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_alert_type' AND dict_value = 'SHORTAGE');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '延期', 'DELAY', 'erp_pmc_alert_type', '', 'warning', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_alert_type' AND dict_value = 'DELAY');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 3, '产能超限', 'CAPACITY', 'erp_pmc_alert_type', '', 'warning', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_alert_type' AND dict_value = 'CAPACITY');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 4, '数量偏差', 'QTY', 'erp_pmc_alert_type', '', 'info', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_alert_type' AND dict_value = 'QTY');

-- 预警严重程度 (erp_pmc_alert_severity)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, 'PMC预警严重程度', 'erp_pmc_alert_severity', '0', 'admin', NOW(), '本轮定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pmc_alert_severity');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, '高', 'HIGH', 'erp_pmc_alert_severity', '', 'danger', 'N', '0', 'admin', NOW(), '本轮定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_alert_severity' AND dict_value = 'HIGH');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '中', 'MEDIUM', 'erp_pmc_alert_severity', '', 'warning', 'Y', '0', 'admin', NOW(), '本轮定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_alert_severity' AND dict_value = 'MEDIUM');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 3, '低', 'LOW', 'erp_pmc_alert_severity', '', 'info', 'N', '0', 'admin', NOW(), '本轮定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_alert_severity' AND dict_value = 'LOW');

-- 预警状态 (erp_pmc_alert_status)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, 'PMC预警状态', 'erp_pmc_alert_status', '0', 'admin', NOW(), 'PMC V1.0 设计定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pmc_alert_status');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, '待处理', 'OPEN', 'erp_pmc_alert_status', '', 'danger', 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_alert_status' AND dict_value = 'OPEN');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '已确认', 'ACKED', 'erp_pmc_alert_status', '', 'warning', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_alert_status' AND dict_value = 'ACKED');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 3, '已关闭', 'CLOSED', 'erp_pmc_alert_status', '', 'success', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_alert_status' AND dict_value = 'CLOSED');

-- 变更类型 (erp_pmc_change_type)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, 'PMC变更类型', 'erp_pmc_change_type', '0', 'admin', NOW(), 'PMC V1.0 设计定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pmc_change_type');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, 'MPS计划变更', 'MPS', 'erp_pmc_change_type', '', 'primary', 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_change_type' AND dict_value = 'MPS');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '排程变更', 'SCHEDULE', 'erp_pmc_change_type', '', 'warning', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_change_type' AND dict_value = 'SCHEDULE');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 3, '数量变更', 'QTY', 'erp_pmc_change_type', '', 'info', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_change_type' AND dict_value = 'QTY');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 4, '交期变更', 'DATE', 'erp_pmc_change_type', '', 'info', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_change_type' AND dict_value = 'DATE');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 5, '取消', 'CANCEL', 'erp_pmc_change_type', '', 'danger', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_change_type' AND dict_value = 'CANCEL');

-- 审核状态 (erp_pmc_audit_status)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, 'PMC审核状态', 'erp_pmc_audit_status', '0', 'admin', NOW(), 'PMC V1.0 设计定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pmc_audit_status');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, '草稿', 'DRAFT', 'erp_pmc_audit_status', '', 'info', 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_audit_status' AND dict_value = 'DRAFT');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '待审核', 'PENDING', 'erp_pmc_audit_status', '', 'warning', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_audit_status' AND dict_value = 'PENDING');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 3, '已审核', 'APPROVED', 'erp_pmc_audit_status', '', 'success', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_audit_status' AND dict_value = 'APPROVED');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 4, '已驳回', 'REJECTED', 'erp_pmc_audit_status', '', 'danger', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_audit_status' AND dict_value = 'REJECTED');

-- 生效状态 (erp_pmc_effect_status)
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, remark)
SELECT @dict_id := @dict_id + 1, 'PMC变更生效状态', 'erp_pmc_effect_status', '0', 'admin', NOW(), '本轮定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pmc_effect_status');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 1, '待生效', 'PENDING', 'erp_pmc_effect_status', '', 'info', 'Y', '0', 'admin', NOW(), '本轮定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_effect_status' AND dict_value = 'PENDING');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 2, '已生效', 'APPLIED', 'erp_pmc_effect_status', '', 'success', 'N', '0', 'admin', NOW(), '本轮定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_effect_status' AND dict_value = 'APPLIED');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT @dict_code := @dict_code + 1, 3, '生效失败', 'FAILED', 'erp_pmc_effect_status', '', 'danger', 'N', '0', 'admin', NOW(), '本轮定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pmc_effect_status' AND dict_value = 'FAILED');
