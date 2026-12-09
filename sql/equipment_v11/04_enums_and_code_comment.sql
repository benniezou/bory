-- 设备管理 V1.1 · 04 枚举扩展 + 编号来源改口（裁定③配套）
--
-- 做三件事，全部可重放：
--   1. `md_equipment.equipment_type` 枚举补 TRANSPORT / AUXILIARY。现网实测有 186 行
--      （B03 车辆 37 + B05 动力电器 149，占 17.9%）在原 8 值枚举里只能落 OTHER，
--      台账按类型筛选时分不出来。此处只改列注释（VARCHAR(32) 装得下，无需改类型）。
--   2. 把已迁的 186 行按 category_code 前缀回填成正确类型。回填谓词与 02 的 CASE 同形，
--      所以重放 02（新库）与跑本脚本（老库）终态一致。
--   3. `eam_equipment.equip_code` 的列注释原写「=资产编号快照」，裁定③后新建档走
--      EQUIPMENT 编号规则生成，该注释不再成立；存量值按裁定**不改写**（仍等于资产编号）。
--
-- 不做的事：不给 md_equipment.equipment_type 注册 sys_dict_type。现在没有任何前端消费方
-- （`erp_asset_equipment_type` 那个 4 值字典属固定资产侧的 equipmentType 字段，语义不同），
-- 先建字典只会复制 ams_baseline 已知遗留 #2「权限登记了但没有载体」那种状态。
-- 等 md_ 台账界面落地时随界面一起注册。

SET NAMES utf8mb4;

ALTER TABLE md_equipment
    MODIFY COLUMN equipment_type VARCHAR(32) NOT NULL
    COMMENT '设备类型：PRODUCTION/COMPUTER/SERVER/NETWORK/SURVEILLANCE/INSPECTION/OFFICE/TRANSPORT/AUXILIARY/OTHER（TRANSPORT/AUXILIARY 为 2026-12-09 按现网数据补，见 00_README）';

-- 回填：只动当前落 OTHER 的行，已正确分类型的行不受影响（幂等）
UPDATE md_equipment
   SET equipment_type = 'TRANSPORT'
 WHERE equipment_category LIKE 'B03%'
   AND equipment_type = 'OTHER';

UPDATE md_equipment
   SET equipment_type = 'AUXILIARY'
 WHERE equipment_category LIKE 'B05%'
   AND equipment_type = 'OTHER';

ALTER TABLE eam_equipment
    MODIFY COLUMN equip_code VARCHAR(64) NOT NULL
    COMMENT '设备运营编号。2026-12-09 起新建档由 EQUIPMENT 编号规则生成（EQP-yyyyMM-00001）；存量记录仍等于 asset_info.asset_code，按裁定不改写';
