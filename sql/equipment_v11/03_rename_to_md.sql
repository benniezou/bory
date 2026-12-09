-- 设备管理 V1.1 · 03 业务表改名到 md_ 命名空间（裁定②「改名md」）
--
-- ============================================================================
-- 未执行。执行前必须同时满足三条，缺一别跑：
--   1. 所有在跑的后端实例都停 —— 实例数会飘，动手前现查：
--      ps -eo pid,command | grep com.bory.BoryApplication（2026-12-09 实测 1 个，:8080；
--      同日早先曾同时挂 jar 实例 + :8082 devtools 两个）。MyBatis 预编译语句与实体
--      @TableName 是按启动时的表名绑定的，运行中改名 = 进程立刻全部报表不存在。
--   2. 代码已改完并重新打包：约 160 处引用、56 个文件（node fs 全仓统计，含 bory-ui）。
--      本脚本只动数据库，Java @TableName / mapper XML / 前端 api 路径要同一批改完。
--   3. qm_patrol_rule / qm_patrol_schedule 的归属变更已确认 —— 把巡检改名进 md_
--      等于把所有权从 bory-qms 挪到设备域。不认可就把这两行注掉。
--
-- DB 侧依赖实测：aerps 无视图、无存储过程；FK 只有 QRTZ_* 与 supplier_*；
-- 6 个触发器全在 site/customer/inv 的 append-only 表上。这 10 张表零库内依赖，
-- RENAME TABLE 是纯改名（元数据操作，秒级，不复制数据）。
-- ============================================================================

SET NAMES utf8mb4;

-- 改名前先取指纹（跑完 03 后用同名查询对撞，行数与 CRC32 必须逐表不变）
SELECT table_name AS `表`, table_rows AS `估算行数(仅参考)`
  FROM information_schema.tables
 WHERE table_schema = DATABASE()
   AND table_name IN ('asset_repair_record','asset_repair_part','asset_inspection_record',
                      'asset_inspection_template','asset_inspection_item',
                      'asset_equipment_inspection_binding','eam_maintenance_task',
                      'eam_calibration_record','qm_patrol_rule','qm_patrol_schedule');

-- 维修（0 行）
RENAME TABLE asset_repair_record      TO md_equipment_repair;
RENAME TABLE asset_repair_part        TO md_equipment_repair_part;

-- 点检（模板/项目/记录/绑定全 0 行）
RENAME TABLE asset_inspection_record  TO md_equipment_inspection;
RENAME TABLE asset_inspection_template TO md_equipment_inspection_template;
RENAME TABLE asset_inspection_item    TO md_equipment_inspection_item;
RENAME TABLE asset_equipment_inspection_binding TO md_equipment_inspection_binding;

-- 保养 / 校准（0 行）
RENAME TABLE eam_maintenance_task     TO md_equipment_maintenance_task;
RENAME TABLE eam_calibration_record   TO md_equipment_calibration_record;

-- 巡检（1 条规则 + 12 条排程；equipment_id 现网全为 NULL —— 归属变更待确认）
RENAME TABLE qm_patrol_rule           TO md_equipment_patrol_rule;
RENAME TABLE qm_patrol_schedule       TO md_equipment_patrol_schedule;

-- ---------------------------------------------------------------------------
-- 改名之后，各表的身份列含义要一并改口（值不用重写，因为 02 保留了旧 ID）：
--   md_equipment_repair.asset_id            仍指向 asset_info.id —— 维修单挂的是资产，
--                                           要按设备查维修须 JOIN md_equipment ON asset_id
--   md_equipment_inspection.asset_id        同上
--   md_equipment_inspection_binding.equipment_id  原注释「asset_equipment_info.id」，
--                                           该表 0 行 → 直接重解释为 md_equipment.id
--   md_equipment_maintenance_task.equip_id  原指向 eam_equipment.id；02 保留旧 ID，
--                                           故同值即 md_equipment.id，无需 UPDATE
--   md_equipment_calibration_record.equip_id 同上
--   md_equipment_patrol_*.equipment_id      原先无宿主定义（注释只写「设备ID」且全 NULL），
--                                           改名后正式定为 md_equipment.id，须补列注释
-- 这一步只改注释与文档，不改数据：
-- ---------------------------------------------------------------------------
ALTER TABLE md_equipment_inspection_binding
    MODIFY COLUMN equipment_id BIGINT NOT NULL COMMENT '设备ID(md_equipment.id)';
ALTER TABLE md_equipment_patrol_rule
    MODIFY COLUMN equipment_id BIGINT NULL COMMENT '设备ID(md_equipment.id)';
ALTER TABLE md_equipment_patrol_schedule
    MODIFY COLUMN equipment_id BIGINT NULL COMMENT '设备ID(md_equipment.id)';
ALTER TABLE md_equipment_maintenance_task
    MODIFY COLUMN equip_id BIGINT NOT NULL COMMENT '设备ID(md_equipment.id)';
ALTER TABLE md_equipment_calibration_record
    MODIFY COLUMN equip_id BIGINT NOT NULL COMMENT '设备ID(md_equipment.id)';
