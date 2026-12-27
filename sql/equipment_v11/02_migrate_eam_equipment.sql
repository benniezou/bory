-- 设备管理 V1.1 · 02 从 eam_equipment 迁移身份（裁定①+③）
--
-- 三个硬约定：
--   1. **保留旧 ID**：md_equipment.id = eam_equipment.id。这样既有引用该 ID 空间的
--      列（eam_maintenance_task.equip_id / eam_calibration_record.equip_id，注释写明
--      指向 eam_equipment.id）改名后只需重解释指向，不必重写值；迁移也整体可逆。
--   2. **不改写存量任何值**（裁定③）：equipment_code 直接沿用 equip_code，而现网实测
--      1040/1040 等于 asset_info.asset_code —— 这是历史写入形状（改口前 buildSnapshot 里的
--      `eq.setEquipCode(asset.getAssetCode())`，2026-12-09 已移除，见 00_README 裁定③），
--      本批只搬运不修正。新建档才走 sys_number_rule 的 EQUIPMENT 规则（EQP-yyyyMM-00001）。
--   3. **INSERT-only**：只补 `md_equipment` 里不存在的 id，不追改、不追删。旧表仍在被
--      线上写入，所以每次切换前重放本脚本即可补齐增量；已迁过的行不回刷。
--
-- 不做静默丢弃：若某行撞 uk_equipment_code_active / uk_equipment_asset_active，
-- 本脚本以 1062 中止而不是跳过 —— 空编号或同资产重复关联必须被看见。

SET NAMES utf8mb4;

INSERT INTO md_equipment (
    id, company_id, factory_id, plant_code,
    equipment_code, equipment_name, equipment_type, equipment_category,
    equipment_model, manufacturer, brand, serial_number,
    asset_id, asset_code, workshop_id, production_line_id, workcenter_id, location_id,
    department_id, responsible_user_id, install_date, commission_date,
    equipment_status, management_source,
    is_deleted, version,
    create_by, create_time, update_by, update_time, remark
)
SELECT
    e.id,
    e.company_id,
    NULLIF(e.factory_id, 0),
    NULLIF(e.plant_code, ''),
    e.equip_code,
    e.asset_name,
    -- 设备大类由资产分类编码前缀推导。B010101(服务器) 必须排在 B01 之前。
    -- B03(车辆) → TRANSPORT、B05(动力/电器) → AUXILIARY：这两档 V1.1 原枚举没有，
    -- 现网实测 37 + 149 = 186 行，若一律落 OTHER 台账按类型就筛不出来（见 00_README 枚举缺口）。
    CASE
        WHEN e.category_code LIKE 'B010101%'                THEN 'SERVER'
        WHEN e.category_code LIKE 'B01%'                    THEN 'COMPUTER'
        WHEN e.category_code LIKE 'B02%'                    THEN 'OFFICE'
        WHEN e.category_code LIKE 'B06%'                    THEN 'NETWORK'
        WHEN e.category_code LIKE 'B07%'                    THEN 'SURVEILLANCE'
        WHEN e.category_code LIKE 'B08%' OR e.category_code LIKE 'B09%'
                                                           THEN 'INSPECTION'
        WHEN e.category_code LIKE 'B03%'                    THEN 'TRANSPORT'
        WHEN e.category_code LIKE 'B05%'                    THEN 'AUXILIARY'
        WHEN e.category_code LIKE 'B04%' OR e.category_code LIKE 'B10%'
             OR e.category_code LIKE 'B11%'                THEN 'PRODUCTION'
        ELSE 'OTHER'
    END,
    e.category_code,
    e.model_spec,
    e.manufacturer,
    NULL,                       -- brand：源列 manufacturer 是「厂商/品牌快照」合一列，不猜拆法
    e.serial_no,
    e.asset_id,
    a.asset_code,               -- 来源资产编号（新建档的设备编号是 EQP- 口径，靠这列还能按资产编号搜）
    NULL, NULL, NULL, NULL,     -- workshop/line/workcenter/location：旧表只有文本列且现网全空
    NULL,                       -- department_id：旧表 responsible_person 是姓名文本，无 ID
    NULL,                       -- responsible_user_id：同上
    NULL,                       -- install_date：旧表无该概念
    e.enable_date,              -- 旧表 enable_date 注释即「启用日期快照」
    CASE e.status
        WHEN 'RUNNING'     THEN 'RUNNING'
        WHEN 'STANDBY'     THEN 'IDLE'
        WHEN 'REPAIRING'   THEN 'REPAIR'
        WHEN 'MAINTENANCE' THEN 'MAINTENANCE'
        WHEN 'SCRAPPED'    THEN 'SCRAPPED'
        ELSE 'IDLE'
    END,
    'ASSET_IMPORT',             -- 现网 1041 行全部由资产引入建档
    e.is_deleted,
    e.version,
    e.create_by, e.create_time, e.update_by, e.update_time, e.remark
FROM eam_equipment e
-- asset_code 取来源资产的现值（不是 equip_code 的旧值）：新建档行 equip_code 已是 EQP- 口径
LEFT JOIN asset_info a ON a.id = e.asset_id
WHERE NOT EXISTS (SELECT 1 FROM md_equipment m WHERE m.id = e.id)
ORDER BY e.id;

-- 迁移映射：主键同样复用来源 id（本批唯一来源是 eam_equipment，故不会自撞；
-- 将来别处补建档案必须改发新雪花，见 00_README「保留旧 ID」的前提约束）。
INSERT INTO md_equipment_migration_map (
    id, source_table, source_id, source_asset_id, equipment_id, equipment_code, migrate_status
)
SELECT
    m.id,
    'eam_equipment',
    m.id,
    m.asset_id,
    m.id,
    m.equipment_code,
    'SUCCESS'
FROM md_equipment m
WHERE NOT EXISTS (
    SELECT 1 FROM md_equipment_migration_map x
     WHERE x.source_table = 'eam_equipment' AND x.source_id = m.id
);
