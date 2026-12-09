-- ============================================================================
-- 制造业 ERP 项目管理 V2 —— 项目类型字典（幂等：按 dict_type / dict_value 守卫）
-- 说明：项目档案页面使用 erp_pm_project_type 做分类展示；此前字段已存在但无字典源。
-- ============================================================================

INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_by, create_time, update_by, update_time, remark)
SELECT 2127564569875197090, '项目类型', 'erp_pm_project_type', '0', 'admin', NOW(), NULL, NULL, 'PM V2 项目类型'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pm_project_type');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, update_by, update_time, remark)
SELECT 2127564569875197450, 1, '通用项目', 'GENERAL', 'erp_pm_project_type', '', 'primary', 'Y', '0', 'admin', NOW(), NULL, NULL, '默认项目类型'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_project_type' AND dict_value = 'GENERAL');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, update_by, update_time, remark)
SELECT 2127564569875197451, 2, '研发项目', 'RD', 'erp_pm_project_type', '', 'success', 'N', '0', 'admin', NOW(), NULL, NULL, NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_project_type' AND dict_value = 'RD');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, update_by, update_time, remark)
SELECT 2127564569875197452, 3, '客户定制', 'CUSTOM', 'erp_pm_project_type', '', 'warning', 'N', '0', 'admin', NOW(), NULL, NULL, NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_project_type' AND dict_value = 'CUSTOM');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, update_by, update_time, remark)
SELECT 2127564569875197453, 4, '内部改善', 'IMPROVE', 'erp_pm_project_type', '', 'info', 'N', '0', 'admin', NOW(), NULL, NULL, NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_project_type' AND dict_value = 'IMPROVE');
