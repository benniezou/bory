-- 20261221_hrm_id_type_dict.sql
-- HRM 员工证件类型字典（hrm_id_type），供员工新增/编辑下拉与详情展示复用。
-- 幂等：sys_dict_type 按 dict_type 判存在；sys_dict_data 按 (dict_type, dict_value) 判存在。
-- 值长度均不超过 hr_employee.id_type VARCHAR(20)。
-- 回滚（确认无业务数据引用时手工执行）：
--   DELETE FROM sys_dict_data WHERE dict_type = 'hrm_id_type';
--   DELETE FROM sys_dict_type WHERE dict_type = 'hrm_id_type';
SET NAMES utf8mb4;

INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '员工证件类型', 'hrm_id_type', '0', 'admin', sysdate(), 'HRM 员工证件类型字典'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'hrm_id_type');

INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 1, '居民身份证', 'ID_CARD', 'hrm_id_type', 'primary', 'N', '0', 'admin', sysdate(), 'HRM 员工证件类型'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'hrm_id_type' AND dict_value = 'ID_CARD');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 2, '护照', 'PASSPORT', 'hrm_id_type', 'primary', 'N', '0', 'admin', sysdate(), 'HRM 员工证件类型'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'hrm_id_type' AND dict_value = 'PASSPORT');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 3, '港澳居民来往内地通行证', 'HK_MACAO_PASS', 'hrm_id_type', 'primary', 'N', '0', 'admin', sysdate(), 'HRM 员工证件类型'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'hrm_id_type' AND dict_value = 'HK_MACAO_PASS');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 4, '台湾居民来往大陆通行证', 'TAIWAN_PASS', 'hrm_id_type', 'primary', 'N', '0', 'admin', sysdate(), 'HRM 员工证件类型'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'hrm_id_type' AND dict_value = 'TAIWAN_PASS');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 5, '军官证', 'MILITARY_ID', 'hrm_id_type', 'primary', 'N', '0', 'admin', sysdate(), 'HRM 员工证件类型'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'hrm_id_type' AND dict_value = 'MILITARY_ID');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 6, '外国人永久居留身份证', 'FOREIGN_PERMANENT_ID', 'hrm_id_type', 'primary', 'N', '0', 'admin', sysdate(), 'HRM 员工证件类型'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'hrm_id_type' AND dict_value = 'FOREIGN_PERMANENT_ID');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 7, '其他', 'OTHER', 'hrm_id_type', 'primary', 'N', '0', 'admin', sysdate(), 'HRM 员工证件类型'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'hrm_id_type' AND dict_value = 'OTHER');
