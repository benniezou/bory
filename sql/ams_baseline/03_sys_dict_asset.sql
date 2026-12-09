-- ============================================================================
-- 资产域字典基线：37 个 dict_type + 126 条 dict_data
-- 幂等：sys_dict_type 按 dict_type 守卫；sys_dict_data 按唯一键 uk_dict_type_value (dict_type, dict_value) 守卫
-- 来源：开发库 aerps 快照（2026-12-09），前缀 erp_asset_* / erp_eam_* / erp_mold_* / erp_os_mold_* / eqp_*
-- 未复现 dict_id / dict_code（自增代理键）与 update_* 审计列
-- 其中 13 个 type 当前代码零引用，一并保留（对应已隐藏的资产点检页与待建的 eqp_* 档案）：
--   eqp_relation_role —— 主子设备角色
--   eqp_running_status —— 设备运行状态
--   erp_asset_depreciation_entry —— 折旧分录类型
--   erp_asset_inspection_cycle —— 点检周期
--   erp_asset_inspection_result —— 点检结论
--   erp_asset_repair_source —— 维修来源
--   erp_asset_repair_status —— 维修状态
--   erp_asset_value_type —— 点检值类型
--   erp_mold_maintenance_status —— 模具保养状态
--   erp_mold_repair_status —— 模具维修状态
--   erp_os_mold_owner —— 模具归属
--   erp_os_mold_status —— 模具状态
--   erp_os_mold_transfer_type —— 模具流转类型
-- ============================================================================

INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '主子设备角色', 'eqp_relation_role', '0', 'admin', NOW(), '设备一体化-主子/主辅角色'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'eqp_relation_role');
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '设备运行状态', 'eqp_running_status', '0', 'admin', NOW(), '设备一体化-运行状态'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'eqp_running_status');
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '摄像头类型', 'erp_asset_camera_type', '0', 'admin', NOW(), '资产管理'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_asset_camera_type');
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '待转固状态', 'erp_asset_capital_status', '0', 'admin', NOW(), '资产管理'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_asset_capital_status');
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '资产大类', 'erp_asset_category', '0', 'admin', NOW(), '资产管理'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_asset_category');
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '变更类型', 'erp_asset_change_type', '0', 'admin', NOW(), '资产管理'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_asset_change_type');
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '电脑类型', 'erp_asset_computer_type', '0', 'admin', NOW(), '资产管理'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_asset_computer_type');
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '折旧批次类型', 'erp_asset_depreciation_batch_type', '0', 'admin', NOW(), '资产管理'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_asset_depreciation_batch_type');
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '折旧分录类型', 'erp_asset_depreciation_entry', '0', 'admin', NOW(), '资产管理'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_asset_depreciation_entry');
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '折旧方法', 'erp_asset_depreciation_method', '0', 'admin', NOW(), '资产管理'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_asset_depreciation_method');
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '资产折旧起算规则', 'erp_asset_depreciation_start_rule', '0', 'admin', NOW(), '固定资产折旧开始月份规则'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_asset_depreciation_start_rule');
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '折旧批次状态', 'erp_asset_depreciation_status', '0', 'admin', NOW(), '资产管理'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_asset_depreciation_status');
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '设备类型', 'erp_asset_equipment_type', '0', 'admin', NOW(), '资产管理'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_asset_equipment_type');
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '点检周期', 'erp_asset_inspection_cycle', '0', 'admin', NOW(), '资产管理'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_asset_inspection_cycle');
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '点检结论', 'erp_asset_inspection_result', '0', 'admin', NOW(), '资产管理'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_asset_inspection_result');
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '摄像头在线状态', 'erp_asset_online_status', '0', 'admin', NOW(), '资产管理'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_asset_online_status');
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '维修来源', 'erp_asset_repair_source', '0', 'admin', NOW(), '资产管理'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_asset_repair_source');
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '维修状态', 'erp_asset_repair_status', '0', 'admin', NOW(), '资产管理'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_asset_repair_status');
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '设备运行状态', 'erp_asset_running_status', '0', 'admin', NOW(), '资产管理'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_asset_running_status');
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '报废审批状态', 'erp_asset_scrap_approval', '0', 'admin', NOW(), '资产管理'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_asset_scrap_approval');
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '资产取得方式', 'erp_asset_source_type', '0', 'admin', NOW(), '资产管理'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_asset_source_type');
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '资产状态', 'erp_asset_status', '0', 'admin', NOW(), '资产管理'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_asset_status');
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '资产税别', 'erp_asset_tax_type', '0', 'admin', NOW(), '财产设备管制卡-税别'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_asset_tax_type');
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '点检值类型', 'erp_asset_value_type', '0', 'admin', NOW(), '资产管理'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_asset_value_type');
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '设备状态', 'erp_eam_equipment_status', '0', 'admin', NOW(), 'EAM设备状态'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_eam_equipment_status');
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '故障类型', 'erp_eam_fault_type', '0', 'admin', NOW(), 'EAM故障类型'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_eam_fault_type');
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '保养级别', 'erp_eam_maintenance_level', '0', 'admin', NOW(), 'EAM保养级别'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_eam_maintenance_level');
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '模具寿命方式', 'erp_mold_life_method', '0', 'admin', NOW(), '模具主档-计量口径'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_mold_life_method');
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '模具保养状态', 'erp_mold_maintenance_status', '0', 'admin', NOW(), '保养工单-处理状态'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_mold_maintenance_status');
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '模具所有权', 'erp_mold_ownership', '0', 'admin', NOW(), '模具主档-所有权归属'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_mold_ownership');
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '模具维修状态', 'erp_mold_repair_status', '0', 'admin', NOW(), '维修单-处理状态'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_mold_repair_status');
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '模具状态', 'erp_mold_status', '0', 'admin', NOW(), '模具主档-生命周期状态'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_mold_status');
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '模具使用状态', 'erp_mold_usage_status', '0', 'admin', NOW(), '生产使用-使用记录状态'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_mold_usage_status');
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '模具使用类型', 'erp_mold_usage_type', '0', 'admin', NOW(), '生产使用-生产/试模/调试'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_mold_usage_type');
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '模具归属', 'erp_os_mold_owner', '0', 'admin', NOW(), '委外-模具归属'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_os_mold_owner');
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '模具状态', 'erp_os_mold_status', '0', 'admin', NOW(), '委外-模具状态'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_os_mold_status');
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '模具流转类型', 'erp_os_mold_transfer_type', '0', 'admin', NOW(), '委外-模具流转类型'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_os_mold_transfer_type');

INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 2, '辅设备', 'AUX', 'eqp_relation_role', NULL, NULL, 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'eqp_relation_role' AND dict_value = 'AUX');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 1, '主设备', 'MAIN', 'eqp_relation_role', NULL, NULL, 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'eqp_relation_role' AND dict_value = 'MAIN');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 3, '子设备', 'SUB', 'eqp_relation_role', NULL, NULL, 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'eqp_relation_role' AND dict_value = 'SUB');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 3, '维修中', 'REPAIR', 'eqp_running_status', NULL, NULL, 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'eqp_running_status' AND dict_value = 'REPAIR');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 1, '运行中', 'RUNNING', 'eqp_running_status', NULL, NULL, 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'eqp_running_status' AND dict_value = 'RUNNING');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 4, '已报废', 'SCRAPPED', 'eqp_running_status', NULL, NULL, 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'eqp_running_status' AND dict_value = 'SCRAPPED');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 2, '待机闲置', 'STANDBY', 'eqp_running_status', NULL, NULL, 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'eqp_running_status' AND dict_value = 'STANDBY');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 2, '枪机', 'BULLET', 'erp_asset_camera_type', '', 'success', 'N', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_camera_type' AND dict_value = 'BULLET');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 1, '半球', 'DOME', 'erp_asset_camera_type', '', 'primary', 'Y', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_camera_type' AND dict_value = 'DOME');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 3, '球机', 'PTZ', 'erp_asset_camera_type', '', 'info', 'N', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_camera_type' AND dict_value = 'PTZ');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 3, '已转固', 'CONFIRMED', 'erp_asset_capital_status', '', 'success', 'N', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_capital_status' AND dict_value = 'CONFIRMED');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 4, '已放弃', 'DISCARDED', 'erp_asset_capital_status', '', 'danger', 'N', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_capital_status' AND dict_value = 'DISCARDED');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 2, '部分转固', 'PARTIAL', 'erp_asset_capital_status', '', 'primary', 'N', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_capital_status' AND dict_value = 'PARTIAL');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 1, '待转固', 'PENDING', 'erp_asset_capital_status', '', 'warning', 'Y', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_capital_status' AND dict_value = 'PENDING');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 3, '监控设备', 'CAMERA', 'erp_asset_category', '5', 'warning', 'N', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_category' AND dict_value = 'CAMERA');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 2, '电脑设备', 'COMPUTER', 'erp_asset_category', '', 'success', 'N', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_category' AND dict_value = 'COMPUTER');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 1, '生产设备', 'EQUIPMENT', 'erp_asset_category', '5', 'primary', 'Y', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_category' AND dict_value = 'EQUIPMENT');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 5, '通用资产', 'GENERAL', 'erp_asset_category', '', 'info', 'N', '0', 'admin', NOW(), '1'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_category' AND dict_value = 'GENERAL');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 4, '服务器', 'SERVER', 'erp_asset_category', '', 'info', 'N', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_category' AND dict_value = 'SERVER');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 1, '领用', 'ALLOCATE', 'erp_asset_change_type', '', 'primary', 'Y', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_change_type' AND dict_value = 'ALLOCATE');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 3, '退库', 'RETURN', 'erp_asset_change_type', '', 'warning', 'N', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_change_type' AND dict_value = 'RETURN');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 4, '状态变更', 'STATUS_CHANGE', 'erp_asset_change_type', '', 'info', 'N', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_change_type' AND dict_value = 'STATUS_CHANGE');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 2, '转移', 'TRANSFER', 'erp_asset_change_type', '', 'success', 'N', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_change_type' AND dict_value = 'TRANSFER');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 2, '台式机', 'DESKTOP', 'erp_asset_computer_type', '', 'success', 'N', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_computer_type' AND dict_value = 'DESKTOP');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 1, '笔记本', 'LAPTOP', 'erp_asset_computer_type', '', 'primary', 'Y', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_computer_type' AND dict_value = 'LAPTOP');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 3, '工作站', 'WORKSTATION', 'erp_asset_computer_type', '', 'info', 'N', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_computer_type' AND dict_value = 'WORKSTATION');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 1, '正常计提', 'NORMAL', 'erp_asset_depreciation_batch_type', '', 'primary', 'Y', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_depreciation_batch_type' AND dict_value = 'NORMAL');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 2, '冲销批次', 'REVERSAL', 'erp_asset_depreciation_batch_type', '', 'danger', 'N', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_depreciation_batch_type' AND dict_value = 'REVERSAL');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 1, '计提', 'CHARGE', 'erp_asset_depreciation_entry', '', 'primary', 'Y', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_depreciation_entry' AND dict_value = 'CHARGE');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 2, '冲销', 'REVERSAL', 'erp_asset_depreciation_entry', '', 'danger', 'N', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_depreciation_entry' AND dict_value = 'REVERSAL');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 2, '不计提', 'NONE', 'erp_asset_depreciation_method', '', 'info', 'N', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_depreciation_method' AND dict_value = 'NONE');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 1, '直线法', 'STRAIGHT_LINE', 'erp_asset_depreciation_method', '', 'primary', 'Y', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_depreciation_method' AND dict_value = 'STRAIGHT_LINE');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 2, '当月起算', 'CURRENT_MONTH', 'erp_asset_depreciation_start_rule', NULL, 'info', 'N', '0', 'admin', NOW(), '达到折旧条件的当月开始计提'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_depreciation_start_rule' AND dict_value = 'CURRENT_MONTH');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 3, '人工指定', 'MANUAL', 'erp_asset_depreciation_start_rule', NULL, 'warning', 'N', '0', 'admin', NOW(), '按资产档案填写的折旧开始日期起算，必须填写开始日期'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_depreciation_start_rule' AND dict_value = 'MANUAL');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 1, '次月起算', 'NEXT_MONTH', 'erp_asset_depreciation_start_rule', NULL, 'primary', 'Y', '0', 'admin', NOW(), '达到折旧条件的次月开始计提'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_depreciation_start_rule' AND dict_value = 'NEXT_MONTH');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 1, '草稿', 'DRAFT', 'erp_asset_depreciation_status', '', 'info', 'N', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_depreciation_status' AND dict_value = 'DRAFT');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 5, '已失败', 'FAILED', 'erp_asset_depreciation_status', '', 'info', 'N', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_depreciation_status' AND dict_value = 'FAILED');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 2, '已过账', 'POSTED', 'erp_asset_depreciation_status', '', 'success', 'N', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_depreciation_status' AND dict_value = 'POSTED');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 4, '已冲销', 'REVERSED', 'erp_asset_depreciation_status', '', 'danger', 'N', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_depreciation_status' AND dict_value = 'REVERSED');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 3, '执行中', 'RUNNING', 'erp_asset_depreciation_status', '', 'warning', 'Y', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_depreciation_status' AND dict_value = 'RUNNING');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 3, '装配线', 'ASSEMBLY', 'erp_asset_equipment_type', '', 'warning', 'N', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_equipment_type' AND dict_value = 'ASSEMBLY');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 1, 'CNC机床', 'CNC', 'erp_asset_equipment_type', '', 'primary', 'Y', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_equipment_type' AND dict_value = 'CNC');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 2, '注塑机', 'INJECTION', 'erp_asset_equipment_type', '', 'success', 'N', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_equipment_type' AND dict_value = 'INJECTION');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 4, '检测设备', 'TEST', 'erp_asset_equipment_type', '', 'info', 'N', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_equipment_type' AND dict_value = 'TEST');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 1, '每日', 'DAILY', 'erp_asset_inspection_cycle', '', 'primary', 'Y', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_inspection_cycle' AND dict_value = 'DAILY');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 3, '每月', 'MONTHLY', 'erp_asset_inspection_cycle', '', 'info', 'N', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_inspection_cycle' AND dict_value = 'MONTHLY');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 2, '每周', 'WEEKLY', 'erp_asset_inspection_cycle', '', 'success', 'N', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_inspection_cycle' AND dict_value = 'WEEKLY');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 2, '异常', 'ABNORMAL', 'erp_asset_inspection_result', '', 'danger', 'N', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_inspection_result' AND dict_value = 'ABNORMAL');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 1, '正常', 'NORMAL', 'erp_asset_inspection_result', '', 'success', 'Y', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_inspection_result' AND dict_value = 'NORMAL');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 2, '离线', 'OFFLINE', 'erp_asset_online_status', '', 'danger', 'N', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_online_status' AND dict_value = 'OFFLINE');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 1, '在线', 'ONLINE', 'erp_asset_online_status', '', 'success', 'Y', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_online_status' AND dict_value = 'ONLINE');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 2, '点检触发', 'INSPECTION', 'erp_asset_repair_source', '', 'warning', 'N', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_repair_source' AND dict_value = 'INSPECTION');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 1, '手工报修', 'MANUAL', 'erp_asset_repair_source', '', 'primary', 'Y', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_repair_source' AND dict_value = 'MANUAL');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 3, '已完成', 'COMPLETED', 'erp_asset_repair_status', '', 'success', 'N', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_repair_status' AND dict_value = 'COMPLETED');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 1, '待维修', 'PENDING', 'erp_asset_repair_status', '', 'warning', 'Y', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_repair_status' AND dict_value = 'PENDING');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 2, '维修中', 'REPAIRING', 'erp_asset_repair_status', '', 'primary', 'N', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_repair_status' AND dict_value = 'REPAIRING');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 4, '无法修复', 'UNREPAIRABLE', 'erp_asset_repair_status', '', 'danger', 'N', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_repair_status' AND dict_value = 'UNREPAIRABLE');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 2, '故障', 'FAULT', 'erp_asset_running_status', '', 'danger', 'N', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_running_status' AND dict_value = 'FAULT');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 3, '保养中', 'MAINTAIN', 'erp_asset_running_status', '', 'warning', 'N', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_running_status' AND dict_value = 'MAINTAIN');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 1, '正常', 'NORMAL', 'erp_asset_running_status', '', 'success', 'Y', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_running_status' AND dict_value = 'NORMAL');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 2, '已审批', 'APPROVED', 'erp_asset_scrap_approval', '', 'success', 'N', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_scrap_approval' AND dict_value = 'APPROVED');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 1, '待审批', 'PENDING', 'erp_asset_scrap_approval', '', 'warning', 'Y', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_scrap_approval' AND dict_value = 'PENDING');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 3, '投入', 'CONTRIBUTED', 'erp_asset_source_type', NULL, 'warning', 'N', '0', 'admin', NOW(), '投资投入'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_source_type' AND dict_value = 'CONTRIBUTED');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 1, '内购', 'DOMESTIC', 'erp_asset_source_type', NULL, 'primary', 'Y', '0', 'admin', NOW(), '国内采购'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_source_type' AND dict_value = 'DOMESTIC');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 2, '外购', 'OVERSEAS', 'erp_asset_source_type', NULL, 'success', 'N', '0', 'admin', NOW(), '国外采购'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_source_type' AND dict_value = 'OVERSEAS');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 1, '闲置', 'IDLE', 'erp_asset_status', '', 'info', 'Y', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_status' AND dict_value = 'IDLE');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 2, '在用', 'IN_USE', 'erp_asset_status', '', 'success', 'N', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_status' AND dict_value = 'IN_USE');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 3, '维修中', 'REPAIRING', 'erp_asset_status', '', 'warning', 'N', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_status' AND dict_value = 'REPAIRING');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 4, '已报废', 'SCRAPPED', 'erp_asset_status', '', 'danger', 'N', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_status' AND dict_value = 'SCRAPPED');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 1, '内购', 'DOMESTIC', 'erp_asset_tax_type', NULL, NULL, 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_tax_type' AND dict_value = 'DOMESTIC');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 2, '进口免税', 'IMPORT_FREE', 'erp_asset_tax_type', NULL, NULL, 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_tax_type' AND dict_value = 'IMPORT_FREE');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 3, '进口应税', 'IMPORT_TAXED', 'erp_asset_tax_type', NULL, NULL, 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_tax_type' AND dict_value = 'IMPORT_TAXED');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 1, '定性判定', 'BOOLEAN', 'erp_asset_value_type', '', 'primary', 'Y', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_value_type' AND dict_value = 'BOOLEAN');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 2, '定量数值', 'NUMERIC', 'erp_asset_value_type', '', 'success', 'N', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_value_type' AND dict_value = 'NUMERIC');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 4, '计划保养', 'MAINTENANCE', 'erp_eam_equipment_status', NULL, 'primary', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_eam_equipment_status' AND dict_value = 'MAINTENANCE');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 3, '故障维修', 'REPAIRING', 'erp_eam_equipment_status', NULL, 'warning', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_eam_equipment_status' AND dict_value = 'REPAIRING');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 1, '正常运行', 'RUNNING', 'erp_eam_equipment_status', NULL, 'success', 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_eam_equipment_status' AND dict_value = 'RUNNING');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 5, '已报废', 'SCRAPPED', 'erp_eam_equipment_status', NULL, 'danger', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_eam_equipment_status' AND dict_value = 'SCRAPPED');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 2, '待机停用', 'STANDBY', 'erp_eam_equipment_status', NULL, 'info', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_eam_equipment_status' AND dict_value = 'STANDBY');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 2, '电气', 'ELECTRICAL', 'erp_eam_fault_type', NULL, 'default', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_eam_fault_type' AND dict_value = 'ELECTRICAL');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 3, '液压', 'HYDRAULIC', 'erp_eam_fault_type', NULL, 'default', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_eam_fault_type' AND dict_value = 'HYDRAULIC');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 1, '机械', 'MECHANICAL', 'erp_eam_fault_type', NULL, 'default', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_eam_fault_type' AND dict_value = 'MECHANICAL');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 6, '其他', 'OTHER', 'erp_eam_fault_type', NULL, 'default', 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_eam_fault_type' AND dict_value = 'OTHER');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 4, '气动', 'PNEUMATIC', 'erp_eam_fault_type', NULL, 'default', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_eam_fault_type' AND dict_value = 'PNEUMATIC');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 5, '软件', 'SOFTWARE', 'erp_eam_fault_type', NULL, 'default', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_eam_fault_type' AND dict_value = 'SOFTWARE');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 1, '一级保养', 'LEVEL_1', 'erp_eam_maintenance_level', NULL, 'info', 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_eam_maintenance_level' AND dict_value = 'LEVEL_1');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 2, '二级保养', 'LEVEL_2', 'erp_eam_maintenance_level', NULL, 'warning', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_eam_maintenance_level' AND dict_value = 'LEVEL_2');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 3, '年度大修', 'OVERHAUL', 'erp_eam_maintenance_level', NULL, 'danger', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_eam_maintenance_level' AND dict_value = 'OVERHAUL');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 1, '模次', 'COUNTER', 'erp_mold_life_method', '', 'primary', 'N', '0', 'admin', NOW(), '按冲次/循环计数'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_mold_life_method' AND dict_value = 'COUNTER');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 2, '产量', 'OUTPUT_QTY', 'erp_mold_life_method', '', 'success', 'N', '0', 'admin', NOW(), '按产出数量'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_mold_life_method' AND dict_value = 'OUTPUT_QTY');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 5, '已取消', 'CANCELLED', 'erp_mold_maintenance_status', '', 'info', 'N', '0', 'admin', NOW(), '计划取消'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_mold_maintenance_status' AND dict_value = 'CANCELLED');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 4, '已完成', 'COMPLETED', 'erp_mold_maintenance_status', '', 'success', 'N', '0', 'admin', NOW(), '验收通过'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_mold_maintenance_status' AND dict_value = 'COMPLETED');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 1, '待处理', 'PENDING', 'erp_mold_maintenance_status', '', 'warning', 'N', '0', 'admin', NOW(), '待执行'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_mold_maintenance_status' AND dict_value = 'PENDING');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 2, '执行中', 'PROCESSING', 'erp_mold_maintenance_status', '', 'primary', 'N', '0', 'admin', NOW(), '保养执行中'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_mold_maintenance_status' AND dict_value = 'PROCESSING');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 3, '待验收', 'WAIT_ACCEPT', 'erp_mold_maintenance_status', '', 'warning', 'N', '0', 'admin', NOW(), '待验收'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_mold_maintenance_status' AND dict_value = 'WAIT_ACCEPT');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 1, '公司', 'COMPANY', 'erp_mold_ownership', '', 'primary', 'N', '0', 'admin', NOW(), '自有资产'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_mold_ownership' AND dict_value = 'COMPANY');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 2, '客户', 'CUSTOMER', 'erp_mold_ownership', '', 'warning', 'N', '0', 'admin', NOW(), '客户提供'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_mold_ownership' AND dict_value = 'CUSTOMER');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 4, '租赁', 'LEASED', 'erp_mold_ownership', '', 'warning', 'N', '0', 'admin', NOW(), '租赁取得'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_mold_ownership' AND dict_value = 'LEASED');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 3, '供应商', 'SUPPLIER', 'erp_mold_ownership', '', 'info', 'N', '0', 'admin', NOW(), '供应商提供'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_mold_ownership' AND dict_value = 'SUPPLIER');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 6, '已取消', 'CANCELLED', 'erp_mold_repair_status', '', 'info', 'N', '0', 'admin', NOW(), '取消维修'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_mold_repair_status' AND dict_value = 'CANCELLED');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 4, '已完成', 'COMPLETED', 'erp_mold_repair_status', '', 'success', 'N', '0', 'admin', NOW(), '验收通过'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_mold_repair_status' AND dict_value = 'COMPLETED');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 1, '待处理', 'PENDING', 'erp_mold_repair_status', '', 'warning', 'N', '0', 'admin', NOW(), '待维修'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_mold_repair_status' AND dict_value = 'PENDING');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 2, '维修中', 'PROCESSING', 'erp_mold_repair_status', '', 'primary', 'N', '0', 'admin', NOW(), '维修处理中'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_mold_repair_status' AND dict_value = 'PROCESSING');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 5, '验收不通过', 'REJECTED', 'erp_mold_repair_status', '', 'danger', 'N', '0', 'admin', NOW(), '返修'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_mold_repair_status' AND dict_value = 'REJECTED');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 3, '待验收', 'WAIT_ACCEPT', 'erp_mold_repair_status', '', 'warning', 'N', '0', 'admin', NOW(), '待验收'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_mold_repair_status' AND dict_value = 'WAIT_ACCEPT');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 3, '可用', 'AVAILABLE', 'erp_mold_status', '', 'success', 'N', '0', 'admin', NOW(), '可上模'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_mold_status' AND dict_value = 'AVAILABLE');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 1, '草稿', 'DRAFT', 'erp_mold_status', '', 'info', 'N', '0', 'admin', NOW(), '新建待提交'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_mold_status' AND dict_value = 'DRAFT');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 4, '使用中', 'IN_USE', 'erp_mold_status', '', 'primary', 'N', '0', 'admin', NOW(), '已上模'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_mold_status' AND dict_value = 'IN_USE');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 7, '已锁定', 'LOCKED', 'erp_mold_status', '', 'danger', 'N', '0', 'admin', NOW(), '达设计寿命，需放行'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_mold_status' AND dict_value = 'LOCKED');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 5, '保养中', 'MAINTENANCE', 'erp_mold_status', '', 'warning', 'N', '0', 'admin', NOW(), '保养执行中'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_mold_status' AND dict_value = 'MAINTENANCE');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 2, '待验收', 'PENDING_ACCEPTANCE', 'erp_mold_status', '', 'warning', 'N', '0', 'admin', NOW(), '已提交待验收'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_mold_status' AND dict_value = 'PENDING_ACCEPTANCE');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 6, '维修中', 'REPAIRING', 'erp_mold_status', '', 'danger', 'N', '0', 'admin', NOW(), '维修处理中'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_mold_status' AND dict_value = 'REPAIRING');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 8, '已报废', 'SCRAPPED', 'erp_mold_status', '', 'info', 'N', '0', 'admin', NOW(), '不可逆'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_mold_status' AND dict_value = 'SCRAPPED');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 3, '已冲销', 'CANCELLED', 'erp_mold_usage_status', '', 'info', 'N', '0', 'admin', NOW(), '寿命已回退'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_mold_usage_status' AND dict_value = 'CANCELLED');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 2, '已完成', 'COMPLETED', 'erp_mold_usage_status', '', 'success', 'N', '0', 'admin', NOW(), '已下模结算'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_mold_usage_status' AND dict_value = 'COMPLETED');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 1, '使用中', 'USING', 'erp_mold_usage_status', '', 'primary', 'N', '0', 'admin', NOW(), '占用模具'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_mold_usage_status' AND dict_value = 'USING');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 3, '调试', 'DEBUG', 'erp_mold_usage_type', '', 'info', 'N', '0', 'admin', NOW(), '设备调试'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_mold_usage_type' AND dict_value = 'DEBUG');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 1, '生产', 'PRODUCTION', 'erp_mold_usage_type', '', 'primary', 'N', '0', 'admin', NOW(), '绑定生产工单'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_mold_usage_type' AND dict_value = 'PRODUCTION');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 2, '试模', 'TRIAL', 'erp_mold_usage_type', '', 'warning', 'N', '0', 'admin', NOW(), '不绑工单'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_mold_usage_type' AND dict_value = 'TRIAL');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 1, '公司模具', 'COMPANY', 'erp_os_mold_owner', '', 'primary', 'Y', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_os_mold_owner' AND dict_value = 'COMPANY');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 2, '供应商模具', 'SUPPLIER', 'erp_os_mold_owner', '', 'success', 'N', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_os_mold_owner' AND dict_value = 'SUPPLIER');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 1, '厂内', 'AT_COMPANY', 'erp_os_mold_status', '', 'primary', 'Y', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_os_mold_status' AND dict_value = 'AT_COMPANY');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 2, '外协厂', 'AT_SUPPLIER', 'erp_os_mold_status', '', 'success', 'N', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_os_mold_status' AND dict_value = 'AT_SUPPLIER');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 3, '已归还', 'RETURNED', 'erp_os_mold_status', '', 'warning', 'N', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_os_mold_status' AND dict_value = 'RETURNED');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 1, '借出', 'OUT', 'erp_os_mold_transfer_type', '', 'primary', 'Y', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_os_mold_transfer_type' AND dict_value = 'OUT');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 2, '归还', 'RETURN', 'erp_os_mold_transfer_type', '', 'success', 'N', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_os_mold_transfer_type' AND dict_value = 'RETURN');
