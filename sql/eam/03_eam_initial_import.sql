-- =====================================================================
-- 设备管理系统（EAM）V1.0 —— 存量设备初始化（可选）
-- 按固定资产 B 门类全量引入设备档案；幂等跳过已引入资产
-- B 门类过滤说明：asset_category.category_code 为层级编码（B/B01/B01010101），
--   national_code 为国标 8 位码（B 分支均为 A02xxxxxx，不以 B 开头），故不能用 national_code LIKE 'B%'
-- 依赖：已执行 01_eam_ddl.sql
-- 字段来源：asset_info（资产主表）+ asset_equipment_info（设备扩展，1:1，uk asset_id）
-- =====================================================================
INSERT INTO eam_equipment (id, company_id, factory_id, plant_code, asset_id, equip_code, asset_name,
    category_id, category_code, category_name, model_spec, manufacturer, serial_no, unit, enable_date,
    asset_value, responsible_person, status, create_by, create_time, update_by, update_time, is_deleted, version)
SELECT UUID_SHORT(), IFNULL(a.company_id,0), IFNULL(e.factory_id,0), IFNULL(e.plant_code,''),
       a.id, a.asset_code, a.asset_name, a.category_id, a.category_code, a.category_name,
       IFNULL(e.equipment_model, a.spec_model), IFNULL(e.manufacturer, a.brand), IFNULL(e.serial_number, a.serial_no),
       a.unit, COALESCE(e.commission_date, a.enable_date, a.purchase_date), a.original_value,
       a.custodian_name,
       CASE a.asset_status WHEN 'IDLE' THEN 'STANDBY' WHEN 'REPAIRING' THEN 'REPAIRING' ELSE 'RUNNING' END,
       'migration', SYSDATE(), 'migration', SYSDATE(), 0, 0
FROM asset_info a
JOIN asset_category c ON c.id = a.category_id AND c.del_flag = '0' AND c.category_code LIKE 'B%'
LEFT JOIN asset_equipment_info e ON e.asset_id = a.id AND e.is_deleted = 0
WHERE a.del_flag = '0' AND a.asset_status <> 'SCRAPPED'
  AND NOT EXISTS (SELECT 1 FROM eam_equipment q WHERE q.asset_id = a.id AND q.is_deleted = 0);
