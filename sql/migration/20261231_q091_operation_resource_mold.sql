-- 20261231_q091_operation_resource_mold.sql
-- Q091 / BORY-12-0170：工序资源要求（mes_operation_resource）写侧接线补列 + 报工设备/模具接线列 + 菜单权限登记。
-- 执行库：aerps（主库 mysql 容器，127.0.0.1:3306）。
--
-- 备份（执行前必做，沿用 backups/ 目录惯例）：
--   mysqldump --single-transaction aerps mes_operation_resource production_work_report sys_menu \
--     | gzip > backups/20261231_q091_pre_tables.sql.gz
--   （两表均为存量表，无建表需求；重放安全）
--
-- 原因：审计确认「md_equipment 1,041 台、AMS EAM 完备，生产代码 0 引用；报工
--   equipment_code 全空自由文本；mes_operation_resource 0 行；mes_mold_* 零代码、
--   mold/mold_usage 全 0」。本脚本：
--   1) 给 mes_operation_resource 补 BaseEntity 审计列（update_by/update_time，
--      现表仅 create_*，MyBatis-Plus 自动填充会写不存在的列）与工序/资源去重索引；
--   2) 给 production_work_report 补设备名称快照列 equipment_name 与模具接线列
--      mold_id/mold_code/mold_name/mold_usage_id（Q091 报工校验设备台账、接续
--      AMS 模具使用记录/自动上模后落快照与关联）；
--   3) 登记 production:operationresource:* 菜单权限。
--   模具生产工单（mes_mold_production）与 os_order_mold 打通涉及业务裁定，不在本脚本。
--
-- 幂等：加列/加索引按 information_schema 守卫；菜单 INSERT 带 NOT EXISTS 守卫，
--   重复执行为 0 行空操作。
-- 回滚：
--   ALTER TABLE aerps.production_work_report DROP INDEX idx_wr_equipment, DROP INDEX idx_wr_mold, DROP INDEX idx_wr_mold_usage,
--     DROP COLUMN mold_usage_id, DROP COLUMN mold_name, DROP COLUMN mold_code, DROP COLUMN mold_id, DROP COLUMN equipment_name;
--   ALTER TABLE aerps.mes_operation_resource DROP INDEX uk_or_resource, DROP INDEX idx_or_routing,
--     DROP COLUMN update_time, DROP COLUMN update_by;
--   DELETE FROM aerps.sys_menu WHERE perms LIKE 'production:operationresource:%';
--   （sys_menu 亦可用备份恢复。）
-- 执行后：按既有纪律用 deploy/scripts/register-migration.sh 登记 sys_schema_migration 账本。

SET NAMES utf8mb4;

-- ============================================================
-- 1) mes_operation_resource 审计列与守卫索引（现表零行，加列/唯一键安全）
-- ============================================================
SET @add_or_upd_by := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
                      WHERE table_schema = DATABASE() AND table_name = 'mes_operation_resource'
                        AND column_name = 'update_by'),
              'SELECT ''update_by 列已存在，跳过加列'' AS skip_add_column',
              'ALTER TABLE mes_operation_resource ADD COLUMN update_by VARCHAR(64) NULL COMMENT ''更新者'' AFTER create_time')
);
PREPARE st FROM @add_or_upd_by; EXECUTE st; DEALLOCATE PREPARE st;

SET @add_or_upd_time := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
                      WHERE table_schema = DATABASE() AND table_name = 'mes_operation_resource'
                        AND column_name = 'update_time'),
              'SELECT ''update_time 列已存在，跳过加列'' AS skip_add_column',
              'ALTER TABLE mes_operation_resource ADD COLUMN update_time DATETIME(3) NULL COMMENT ''更新时间'' AFTER update_by')
);
PREPARE st FROM @add_or_upd_time; EXECUTE st; DEALLOCATE PREPARE st;

SET @add_or_idx := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.statistics
                      WHERE table_schema = DATABASE() AND table_name = 'mes_operation_resource'
                        AND index_name = 'idx_or_routing'),
              'SELECT ''idx_or_routing 已存在，跳过加索引'' AS skip_add_index',
              'ALTER TABLE mes_operation_resource ADD KEY idx_or_routing (routing_operation_id, resource_type)')
);
PREPARE st FROM @add_or_idx; EXECUTE st; DEALLOCATE PREPARE st;

SET @add_or_uk := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.statistics
                      WHERE table_schema = DATABASE() AND table_name = 'mes_operation_resource'
                        AND index_name = 'uk_or_resource'),
              'SELECT ''uk_or_resource 已存在，跳过加索引'' AS skip_add_index',
              'ALTER TABLE mes_operation_resource ADD UNIQUE KEY uk_or_resource (routing_operation_id, resource_type, resource_id)')
);
PREPARE st FROM @add_or_uk; EXECUTE st; DEALLOCATE PREPARE st;

-- ============================================================
-- 2) production_work_report 设备/模具接线列（19 行存量，全部可空，重放空操作）
-- ============================================================
SET @add_wr_eqp_name := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
                      WHERE table_schema = DATABASE() AND table_name = 'production_work_report'
                        AND column_name = 'equipment_name'),
              'SELECT ''equipment_name 列已存在，跳过加列'' AS skip_add_column',
              'ALTER TABLE production_work_report ADD COLUMN equipment_name VARCHAR(128) NULL COMMENT ''设备名称快照（Q091 报工按 md_equipment 主档写入）'' AFTER equipment_code')
);
PREPARE st FROM @add_wr_eqp_name; EXECUTE st; DEALLOCATE PREPARE st;

SET @add_wr_mold_id := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
                      WHERE table_schema = DATABASE() AND table_name = 'production_work_report'
                        AND column_name = 'mold_id'),
              'SELECT ''mold_id 列已存在，跳过加列'' AS skip_add_column',
              'ALTER TABLE production_work_report ADD COLUMN mold_id BIGINT NULL COMMENT ''模具ID（mold.id，Q091 报工接 AMS 模具使用记录，可空）'' AFTER equipment_name')
);
PREPARE st FROM @add_wr_mold_id; EXECUTE st; DEALLOCATE PREPARE st;

SET @add_wr_mold_code := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
                      WHERE table_schema = DATABASE() AND table_name = 'production_work_report'
                        AND column_name = 'mold_code'),
              'SELECT ''mold_code 列已存在，跳过加列'' AS skip_add_column',
              'ALTER TABLE production_work_report ADD COLUMN mold_code VARCHAR(64) NULL COMMENT ''模具编码快照（报工时按 mold 主档写入）'' AFTER mold_id')
);
PREPARE st FROM @add_wr_mold_code; EXECUTE st; DEALLOCATE PREPARE st;

SET @add_wr_mold_name := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
                      WHERE table_schema = DATABASE() AND table_name = 'production_work_report'
                        AND column_name = 'mold_name'),
              'SELECT ''mold_name 列已存在，跳过加列'' AS skip_add_column',
              'ALTER TABLE production_work_report ADD COLUMN mold_name VARCHAR(128) NULL COMMENT ''模具名称快照（报工时按 mold 主档写入）'' AFTER mold_code')
);
PREPARE st FROM @add_wr_mold_name; EXECUTE st; DEALLOCATE PREPARE st;

SET @add_wr_mold_usage := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
                      WHERE table_schema = DATABASE() AND table_name = 'production_work_report'
                        AND column_name = 'mold_usage_id'),
              'SELECT ''mold_usage_id 列已存在，跳过加列'' AS skip_add_column',
              'ALTER TABLE production_work_report ADD COLUMN mold_usage_id BIGINT NULL COMMENT ''模具使用记录ID（mold_usage.id，Q091 报工接续/自动上模后落库，下模结算按此归集）'' AFTER mold_name')
);
PREPARE st FROM @add_wr_mold_usage; EXECUTE st; DEALLOCATE PREPARE st;

SET @add_wr_eqp_idx := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.statistics
                      WHERE table_schema = DATABASE() AND table_name = 'production_work_report'
                        AND index_name = 'idx_wr_equipment'),
              'SELECT ''idx_wr_equipment 已存在，跳过加索引'' AS skip_add_index',
              'ALTER TABLE production_work_report ADD KEY idx_wr_equipment (equipment_code)')
);
PREPARE st FROM @add_wr_eqp_idx; EXECUTE st; DEALLOCATE PREPARE st;

SET @add_wr_mold_idx := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.statistics
                      WHERE table_schema = DATABASE() AND table_name = 'production_work_report'
                        AND index_name = 'idx_wr_mold'),
              'SELECT ''idx_wr_mold 已存在，跳过加索引'' AS skip_add_index',
              'ALTER TABLE production_work_report ADD KEY idx_wr_mold (mold_id)')
);
PREPARE st FROM @add_wr_mold_idx; EXECUTE st; DEALLOCATE PREPARE st;

SET @add_wr_mold_usage_idx := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.statistics
                      WHERE table_schema = DATABASE() AND table_name = 'production_work_report'
                        AND index_name = 'idx_wr_mold_usage'),
              'SELECT ''idx_wr_mold_usage 已存在，跳过加索引'' AS skip_add_index',
              'ALTER TABLE production_work_report ADD KEY idx_wr_mold_usage (mold_usage_id)')
);
PREPARE st FROM @add_wr_mold_usage_idx; EXECUTE st; DEALLOCATE PREPARE st;

-- ============================================================
-- 3) 菜单权限：工序资源要求（挂在「生产工单」同级目录下，口径同 Q089 工作中心）
-- ============================================================
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time)
SELECT '工序资源要求', m.parent_id, m.order_num + 6, 'operationresource', 'production/operationresource/index', '', '',
       1, 0, 'C', '0', '0', 'production:operationresource:list', '#',
       'admin', NOW()
FROM sys_menu m
WHERE m.perms = 'production:order:list' AND m.menu_type = 'C'
  AND NOT EXISTS (SELECT 1 FROM sys_menu x WHERE x.perms = 'production:operationresource:list')
LIMIT 1;

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time)
SELECT b.menu_name, c.menu_id, b.order_num, '', NULL, NULL, '', 1, 0, 'F', '0', '0', b.perms, '#',
       'admin', NOW()
FROM (
    SELECT '资源要求查询' AS menu_name, 1 AS order_num, 'production:operationresource:query' AS perms
    UNION ALL SELECT '资源要求新增', 2, 'production:operationresource:add'
    UNION ALL SELECT '资源要求修改', 3, 'production:operationresource:edit'
    UNION ALL SELECT '资源要求删除', 4, 'production:operationresource:remove'
) b
JOIN sys_menu c ON c.perms = 'production:operationresource:list' AND c.menu_type = 'C'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu x
                   WHERE x.parent_id = c.menu_id AND x.perms = b.perms);

-- ============================================================
-- 4) 落库后自证（只读）
-- ============================================================
-- [V1] 应返回 2 行 update_by / update_time
-- SELECT column_name FROM information_schema.columns
--  WHERE table_schema = DATABASE() AND table_name = 'mes_operation_resource'
--    AND column_name IN ('update_by', 'update_time');
-- [V2] 应返回 2 个索引 uk_or_resource / idx_or_routing
-- SELECT DISTINCT index_name FROM information_schema.statistics
--  WHERE table_schema = DATABASE() AND table_name = 'mes_operation_resource'
--    AND index_name IN ('uk_or_resource', 'idx_or_routing');
-- [V3] 应返回 5 行设备/模具接线列
-- SELECT column_name FROM information_schema.columns
--  WHERE table_schema = DATABASE() AND table_name = 'production_work_report'
--    AND column_name IN ('equipment_name', 'mold_id', 'mold_code', 'mold_name', 'mold_usage_id');
-- [V4] 应返回 1 + 4 行菜单
-- SELECT menu_id, menu_name, menu_type, perms FROM sys_menu
--  WHERE perms LIKE 'production:operationresource:%' ORDER BY menu_type DESC, order_num;
