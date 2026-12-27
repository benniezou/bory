-- 20261220_insp_unified_dict_seed.sql
-- 统一巡检/点检/EAM保养引擎字典种子（尽量精简，前后端共用同一口径）。
-- 幂等：sys_dict_type 按 dict_type 判存在；sys_dict_data 按 (dict_type,dict_value) 判存在。
-- 回滚（确认无业务数据引用时手工执行）：
--   DELETE FROM sys_dict_data WHERE dict_type IN ('insp_business_domain','insp_item_usage','insp_item_data_type','insp_item_data_source','insp_item_collection_strategy','insp_plan_status','insp_task_status','insp_rectification_status','insp_abnormal_level','eam_maintenance_type','eam_maintenance_trigger_mode','eam_maintenance_operation_type');
--   DELETE FROM sys_dict_type WHERE dict_type IN ('insp_business_domain','insp_item_usage','insp_item_data_type','insp_item_data_source','insp_item_collection_strategy','insp_plan_status','insp_task_status','insp_rectification_status','insp_abnormal_level','eam_maintenance_type','eam_maintenance_trigger_mode','eam_maintenance_operation_type');
SET NAMES utf8mb4;

INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '巡检业务域', 'insp_business_domain', '0', 'admin', sysdate(), '统一巡检/EAM保养引擎字典：巡检业务域'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'insp_business_domain');
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '巡检项目用途', 'insp_item_usage', '0', 'admin', sysdate(), '统一巡检/EAM保养引擎字典：巡检项目用途'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'insp_item_usage');
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '巡检项目数据类型', 'insp_item_data_type', '0', 'admin', sysdate(), '统一巡检/EAM保养引擎字典：巡检项目数据类型'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'insp_item_data_type');
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '巡检项目数据来源', 'insp_item_data_source', '0', 'admin', sysdate(), '统一巡检/EAM保养引擎字典：巡检项目数据来源'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'insp_item_data_source');
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '巡检项目采集策略', 'insp_item_collection_strategy', '0', 'admin', sysdate(), '统一巡检/EAM保养引擎字典：巡检项目采集策略'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'insp_item_collection_strategy');
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '巡检计划状态', 'insp_plan_status', '0', 'admin', sysdate(), '统一巡检/EAM保养引擎字典：巡检计划状态'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'insp_plan_status');
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '巡检任务状态', 'insp_task_status', '0', 'admin', sysdate(), '统一巡检/EAM保养引擎字典：巡检任务状态'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'insp_task_status');
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '整改单状态', 'insp_rectification_status', '0', 'admin', sysdate(), '统一巡检/EAM保养引擎字典：整改单状态'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'insp_rectification_status');
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '异常等级', 'insp_abnormal_level', '0', 'admin', sysdate(), '统一巡检/EAM保养引擎字典：异常等级'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'insp_abnormal_level');
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '保养类型', 'eam_maintenance_type', '0', 'admin', sysdate(), '统一巡检/EAM保养引擎字典：保养类型'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'eam_maintenance_type');
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '保养触发模式', 'eam_maintenance_trigger_mode', '0', 'admin', sysdate(), '统一巡检/EAM保养引擎字典：保养触发模式'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'eam_maintenance_trigger_mode');
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '保养作业类型', 'eam_maintenance_operation_type', '0', 'admin', sysdate(), '统一巡检/EAM保养引擎字典：保养作业类型'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'eam_maintenance_operation_type');

-- insp_business_domain: 巡检业务域
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 1, '行政管理', 'ADM', 'insp_business_domain', 'primary', 'N', '0', 'admin', sysdate(), '统一巡检/EAM保养引擎'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'insp_business_domain' AND dict_value = 'ADM');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 2, '设备管理', 'EAM', 'insp_business_domain', 'success', 'N', '0', 'admin', sysdate(), '统一巡检/EAM保养引擎'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'insp_business_domain' AND dict_value = 'EAM');

-- insp_item_usage: 巡检项目用途
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 1, '巡检', 'INSPECTION', 'insp_item_usage', 'primary', 'N', '0', 'admin', sysdate(), '统一巡检/EAM保养引擎'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'insp_item_usage' AND dict_value = 'INSPECTION');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 2, '专项检查', 'SPECIAL', 'insp_item_usage', 'warning', 'N', '0', 'admin', sysdate(), '统一巡检/EAM保养引擎'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'insp_item_usage' AND dict_value = 'SPECIAL');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 3, '保养', 'MAINTENANCE', 'insp_item_usage', 'success', 'N', '0', 'admin', sysdate(), '统一巡检/EAM保养引擎'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'insp_item_usage' AND dict_value = 'MAINTENANCE');

-- insp_item_data_type: 巡检项目数据类型
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 1, '是否', 'BOOLEAN', 'insp_item_data_type', 'primary', 'N', '0', 'admin', sysdate(), '统一巡检/EAM保养引擎'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'insp_item_data_type' AND dict_value = 'BOOLEAN');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 2, '数值', 'NUMBER', 'insp_item_data_type', 'primary', 'N', '0', 'admin', sysdate(), '统一巡检/EAM保养引擎'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'insp_item_data_type' AND dict_value = 'NUMBER');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 3, '单选', 'SINGLE_SELECT', 'insp_item_data_type', 'primary', 'N', '0', 'admin', sysdate(), '统一巡检/EAM保养引擎'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'insp_item_data_type' AND dict_value = 'SINGLE_SELECT');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 4, '多选', 'MULTI_SELECT', 'insp_item_data_type', 'primary', 'N', '0', 'admin', sysdate(), '统一巡检/EAM保养引擎'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'insp_item_data_type' AND dict_value = 'MULTI_SELECT');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 5, '文本', 'TEXT', 'insp_item_data_type', 'primary', 'N', '0', 'admin', sysdate(), '统一巡检/EAM保养引擎'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'insp_item_data_type' AND dict_value = 'TEXT');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 6, '日期', 'DATE', 'insp_item_data_type', 'info', 'N', '0', 'admin', sysdate(), '统一巡检/EAM保养引擎'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'insp_item_data_type' AND dict_value = 'DATE');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 7, '日期时间', 'DATETIME', 'insp_item_data_type', 'info', 'N', '0', 'admin', sysdate(), '统一巡检/EAM保养引擎'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'insp_item_data_type' AND dict_value = 'DATETIME');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 8, '文件', 'FILE', 'insp_item_data_type', 'info', 'N', '0', 'admin', sysdate(), '统一巡检/EAM保养引擎'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'insp_item_data_type' AND dict_value = 'FILE');

-- insp_item_data_source: 巡检项目数据来源
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 1, '手工录入', 'MANUAL', 'insp_item_data_source', 'primary', 'N', '0', 'admin', sysdate(), '统一巡检/EAM保养引擎'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'insp_item_data_source' AND dict_value = 'MANUAL');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 2, '接口采集', 'API', 'insp_item_data_source', 'warning', 'N', '0', 'admin', sysdate(), '统一巡检/EAM保养引擎'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'insp_item_data_source' AND dict_value = 'API');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 3, '系统取值', 'SYSTEM', 'insp_item_data_source', 'info', 'N', '0', 'admin', sysdate(), '统一巡检/EAM保养引擎'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'insp_item_data_source' AND dict_value = 'SYSTEM');

-- insp_item_collection_strategy: 巡检项目采集策略
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 1, '只读', 'READ_ONLY', 'insp_item_collection_strategy', 'info', 'N', '0', 'admin', sysdate(), '统一巡检/EAM保养引擎'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'insp_item_collection_strategy' AND dict_value = 'READ_ONLY');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 2, '可编辑', 'EDITABLE', 'insp_item_collection_strategy', 'primary', 'N', '0', 'admin', sysdate(), '统一巡检/EAM保养引擎'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'insp_item_collection_strategy' AND dict_value = 'EDITABLE');

-- insp_plan_status: 巡检计划状态
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 1, '草稿', 'DRAFT', 'insp_plan_status', 'info', 'N', '0', 'admin', sysdate(), '统一巡检/EAM保养引擎'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'insp_plan_status' AND dict_value = 'DRAFT');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 2, '启用', 'ACTIVE', 'insp_plan_status', 'success', 'N', '0', 'admin', sysdate(), '统一巡检/EAM保养引擎'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'insp_plan_status' AND dict_value = 'ACTIVE');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 3, '暂停', 'SUSPENDED', 'insp_plan_status', 'warning', 'N', '0', 'admin', sysdate(), '统一巡检/EAM保养引擎'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'insp_plan_status' AND dict_value = 'SUSPENDED');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 4, '关闭', 'CLOSED', 'insp_plan_status', 'danger', 'N', '0', 'admin', sysdate(), '统一巡检/EAM保养引擎'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'insp_plan_status' AND dict_value = 'CLOSED');

-- insp_task_status: 巡检任务状态
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 1, '待执行', 'PENDING', 'insp_task_status', 'info', 'N', '0', 'admin', sysdate(), '统一巡检/EAM保养引擎'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'insp_task_status' AND dict_value = 'PENDING');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 2, '执行中', 'IN_PROGRESS', 'insp_task_status', 'warning', 'N', '0', 'admin', sysdate(), '统一巡检/EAM保养引擎'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'insp_task_status' AND dict_value = 'IN_PROGRESS');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 3, '待验收', 'PENDING_ACCEPTANCE', 'insp_task_status', 'primary', 'N', '0', 'admin', sysdate(), '统一巡检/EAM保养引擎'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'insp_task_status' AND dict_value = 'PENDING_ACCEPTANCE');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 4, '已完成', 'COMPLETED', 'insp_task_status', 'success', 'N', '0', 'admin', sysdate(), '统一巡检/EAM保养引擎'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'insp_task_status' AND dict_value = 'COMPLETED');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 5, '已取消', 'CANCELLED', 'insp_task_status', 'danger', 'N', '0', 'admin', sysdate(), '统一巡检/EAM保养引擎'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'insp_task_status' AND dict_value = 'CANCELLED');

-- insp_rectification_status: 整改单状态
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 1, '待处理', 'PENDING', 'insp_rectification_status', 'info', 'N', '0', 'admin', sysdate(), '统一巡检/EAM保养引擎'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'insp_rectification_status' AND dict_value = 'PENDING');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 2, '整改中', 'IN_PROGRESS', 'insp_rectification_status', 'warning', 'N', '0', 'admin', sysdate(), '统一巡检/EAM保养引擎'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'insp_rectification_status' AND dict_value = 'IN_PROGRESS');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 3, '待复查', 'PENDING_REVIEW', 'insp_rectification_status', 'primary', 'N', '0', 'admin', sysdate(), '统一巡检/EAM保养引擎'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'insp_rectification_status' AND dict_value = 'PENDING_REVIEW');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 4, '已关闭', 'CLOSED', 'insp_rectification_status', 'success', 'N', '0', 'admin', sysdate(), '统一巡检/EAM保养引擎'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'insp_rectification_status' AND dict_value = 'CLOSED');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 5, '已取消', 'CANCELLED', 'insp_rectification_status', 'danger', 'N', '0', 'admin', sysdate(), '统一巡检/EAM保养引擎'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'insp_rectification_status' AND dict_value = 'CANCELLED');

-- insp_abnormal_level: 异常等级
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 1, '一般', 'LOW', 'insp_abnormal_level', 'info', 'N', '0', 'admin', sysdate(), '统一巡检/EAM保养引擎'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'insp_abnormal_level' AND dict_value = 'LOW');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 2, '较重', 'MEDIUM', 'insp_abnormal_level', 'warning', 'N', '0', 'admin', sysdate(), '统一巡检/EAM保养引擎'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'insp_abnormal_level' AND dict_value = 'MEDIUM');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 3, '严重', 'HIGH', 'insp_abnormal_level', 'danger', 'N', '0', 'admin', sysdate(), '统一巡检/EAM保养引擎'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'insp_abnormal_level' AND dict_value = 'HIGH');

-- eam_maintenance_type: 保养类型
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 1, '日常保养', 'ROUTINE', 'eam_maintenance_type', 'primary', 'N', '0', 'admin', sysdate(), '统一巡检/EAM保养引擎'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'eam_maintenance_type' AND dict_value = 'ROUTINE');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 2, '预防性保养', 'PREVENTIVE', 'eam_maintenance_type', 'success', 'N', '0', 'admin', sysdate(), '统一巡检/EAM保养引擎'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'eam_maintenance_type' AND dict_value = 'PREVENTIVE');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 3, '大修', 'OVERHAUL', 'eam_maintenance_type', 'danger', 'N', '0', 'admin', sysdate(), '统一巡检/EAM保养引擎'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'eam_maintenance_type' AND dict_value = 'OVERHAUL');

-- eam_maintenance_trigger_mode: 保养触发模式
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 1, '日历周期', 'CALENDAR', 'eam_maintenance_trigger_mode', 'primary', 'N', '0', 'admin', sysdate(), '统一巡检/EAM保养引擎'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'eam_maintenance_trigger_mode' AND dict_value = 'CALENDAR');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 2, '运行时长', 'RUN_HOURS', 'eam_maintenance_trigger_mode', 'warning', 'N', '0', 'admin', sysdate(), '统一巡检/EAM保养引擎'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'eam_maintenance_trigger_mode' AND dict_value = 'RUN_HOURS');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 3, '生产数量', 'PRODUCTION_QTY', 'eam_maintenance_trigger_mode', 'warning', 'N', '0', 'admin', sysdate(), '统一巡检/EAM保养引擎'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'eam_maintenance_trigger_mode' AND dict_value = 'PRODUCTION_QTY');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 4, '复合触发', 'COMBINED', 'eam_maintenance_trigger_mode', 'info', 'N', '0', 'admin', sysdate(), '统一巡检/EAM保养引擎'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'eam_maintenance_trigger_mode' AND dict_value = 'COMBINED');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 5, '手动', 'MANUAL', 'eam_maintenance_trigger_mode', 'info', 'N', '0', 'admin', sysdate(), '统一巡检/EAM保养引擎'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'eam_maintenance_trigger_mode' AND dict_value = 'MANUAL');

-- eam_maintenance_operation_type: 保养作业类型
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 1, '检查', 'CHECK', 'eam_maintenance_operation_type', 'primary', 'N', '0', 'admin', sysdate(), '统一巡检/EAM保养引擎'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'eam_maintenance_operation_type' AND dict_value = 'CHECK');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 2, '清洁', 'CLEAN', 'eam_maintenance_operation_type', 'primary', 'N', '0', 'admin', sysdate(), '统一巡检/EAM保养引擎'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'eam_maintenance_operation_type' AND dict_value = 'CLEAN');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 3, '润滑', 'LUBRICATE', 'eam_maintenance_operation_type', 'primary', 'N', '0', 'admin', sysdate(), '统一巡检/EAM保养引擎'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'eam_maintenance_operation_type' AND dict_value = 'LUBRICATE');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 4, '更换', 'REPLACE', 'eam_maintenance_operation_type', 'warning', 'N', '0', 'admin', sysdate(), '统一巡检/EAM保养引擎'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'eam_maintenance_operation_type' AND dict_value = 'REPLACE');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 5, '调整', 'ADJUST', 'eam_maintenance_operation_type', 'primary', 'N', '0', 'admin', sysdate(), '统一巡检/EAM保养引擎'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'eam_maintenance_operation_type' AND dict_value = 'ADJUST');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 6, '测试', 'TEST', 'eam_maintenance_operation_type', 'info', 'N', '0', 'admin', sysdate(), '统一巡检/EAM保养引擎'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'eam_maintenance_operation_type' AND dict_value = 'TEST');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 7, '其他', 'OTHER', 'eam_maintenance_operation_type', 'info', 'N', '0', 'admin', sysdate(), '统一巡检/EAM保养引擎'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'eam_maintenance_operation_type' AND dict_value = 'OTHER');

-- 后置校验（只读）
SELECT dict_type, COUNT(*) AS item_cnt FROM sys_dict_data WHERE dict_type IN ('insp_business_domain','insp_item_usage','insp_item_data_type','insp_item_data_source','insp_item_collection_strategy','insp_plan_status','insp_task_status','insp_rectification_status','insp_abnormal_level','eam_maintenance_type','eam_maintenance_trigger_mode','eam_maintenance_operation_type') GROUP BY dict_type ORDER BY dict_type;
