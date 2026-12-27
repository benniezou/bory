-- ============================================================================
-- 20261218_site_v2_p2_data_migration.sql
-- 地点基础档案 V2（五顶级领域）P2：历史地点树归位、字段回填、路径重算与审计留痕
--
-- 依赖（按顺序执行）：
--   1) 20261218_site_v2_p0_precheck_backup.sql（备份 bak_site_v2_p0_site / site_usage / site_change_log）
--   2) 20261218_site_v2_p1_schema.sql（domain_code/location_type/is_selectable/qr_content/longitude/latitude/root_domain）
--   3) 20261218_site_v2_p1_dict_and_root_seed.sql（五个系统顶级根 TOP-OFFICE/TOP-WAREHOUSE/TOP-DUTY/TOP-DORMITORY/TOP-PRODUCTION）
--
-- 本脚本按已确认的映射迁移现有 6 个历史顶级根（基准：有效地点 1058 个）：
--   * C1 高晟仓库（1020 个节点）整体挂到 TOP-WAREHOUSE，domain=WAREHOUSE，仓库/库区/库位类型保持；
--   * C2 仓库地点（13 个节点）整体挂到 TOP-WAREHOUSE，domain=WAREHOUSE；
--   * Z 值班地点（19 个节点）：本体挂到 TOP-DUTY（domain=DUTY）；18 个下级按业务拆分：
--       - 办公（10）：Z01 管理部、Z02 财务部、Z03 工务部、Z04 营销部、Z06 资材部、Z07 食堂、
--                    Z08 泵房、Z13 品保部、Z14 研发部、Z16 仓库课 → TOP-OFFICE；
--       - 生产（8）： Z05 粉末二楼、Z09 组装课、Z10 滚齿加工课、Z11 主轴加工课、Z12 注塑成型课、
--                    Z15 制造部、Z17 粉末成型课、Z18 废铁屑区 → TOP-PRODUCTION；
--   * G001 昆山高晟（2 个节点）：本体 → TOP-PRODUCTION；下级 D001 A栋办公楼 → TOP-OFFICE；
--   * G 昆山高晟精密机电有限公司（2 个节点）：本体 → TOP-PRODUCTION；下级 G01 总经理室 → TOP-OFFICE；
--   * A 信息设备地点（2 个节点）：A 与下级 A01 机房 → TOP-OFFICE；A01 主用途 GENERAL → IT_EQUIPMENT。
--
-- 迁移后预期（含 P1 新增 5 个系统根，共 1063 个有效节点）：
--   WAREHOUSE  1034（TOP-WAREHOUSE 1 + C1 1020 + C2 13）
--   OFFICE       15（TOP-OFFICE 1 + Z 办公子节点 10 + G01 + D001 + A/A01 2）
--   DUTY          2（TOP-DUTY 1 + Z 1）
--   DORMITORY     1（TOP-DORMITORY 1）
--   PRODUCTION   11（TOP-PRODUCTION 1 + Z 生产子节点 8 + G + G001）
--
-- 处理步骤：
--   1) 变量读取五个系统顶级根 ID（缺失则临时表 NOT NULL 报错中止）；
--   2) 按映射重挂历史根与拆分节点；
--   3) 递归重建全部有效节点的 node_path/node_level 并按领域根回填 domain_code；
--   4) 回填 location_type（显式语义类型优先，其余按 primary_usage 兼容映射）；
--   5) 回填 is_selectable（系统根 0，其余有效节点 1）；A01 主用途与 site_usage 同步改 IT_EQUIPMENT；
--   6) 已逻辑删除行按用途兜底回填 domain_code/location_type，避免收紧约束时出现 NULL；
--   7) 全部行 domain_code 非空后收紧 NOT NULL（幂等、有 NULL 时跳过并输出告警）；
--   8) 对本次发生变化的有效节点追加 site_change_log（operation_type='MIGRATE'，仅追加一次）；
--   9) 输出迁移前后核对指标（领域分布/层级/旧根位置/空值/孤儿节点）。
--
-- 幂等：重挂、字段回填、路径重建均可重复执行；site_change_log 以
--       (site_id + operation_type='MIGRATE' + change_reason) 去重，不重复追加。
-- 回滚：本脚本会改动 site/site_usage 并追加不可变日志；如需回滚，使用 P0 备份表人工恢复：
--       * site 表：先禁用外键/触发器影响评估后，以 bak_site_v2_p0_site 对照恢复 parent_id/node_path/node_level/primary_usage；
--       * site_usage 以 bak_site_v2_p0_site_usage 恢复 A01 用途行；
--       * site_change_log 只追加不可删，MIGRATE 记录保留作为迁移审计，不回滚删除。
-- ============================================================================
SET NAMES utf8mb4;

-- ---------------------------------------------------------------------------
-- 0) 前置只读检查 + 备份表存在性确认（备份表不存在会直接报错）
-- ---------------------------------------------------------------------------
SELECT 'p0_backup_site' AS check_item, COUNT(*) AS rows_cnt FROM bak_site_v2_p0_site
UNION ALL SELECT 'p0_backup_usage', COUNT(*) FROM bak_site_v2_p0_site_usage
UNION ALL SELECT 'p0_backup_log', COUNT(*) FROM bak_site_v2_p0_site_change_log;

SELECT 'top_roots_expected_5' AS check_item, COUNT(*) AS rows_cnt
FROM site
WHERE del_flag = '0' AND parent_id = 0 AND primary_usage = 'SYSTEM'
  AND site_code IN ('TOP-OFFICE', 'TOP-WAREHOUSE', 'TOP-DUTY', 'TOP-DORMITORY', 'TOP-PRODUCTION');

SELECT 'legacy_roots_expected_6' AS check_item, COUNT(*) AS rows_cnt
FROM site
WHERE del_flag = '0'
  AND site_code IN ('C1', 'C2', 'Z', 'G', 'G001', 'A');

-- ---------------------------------------------------------------------------
-- 1) 读取五大系统根 ID，缺失则中止（临时表 NOT NULL 约束触发 1048）
-- ---------------------------------------------------------------------------
SET @top_office_id := (SELECT id FROM site WHERE site_code = 'TOP-OFFICE' AND parent_id = 0 AND del_flag = '0' LIMIT 1);
SET @top_warehouse_id := (SELECT id FROM site WHERE site_code = 'TOP-WAREHOUSE' AND parent_id = 0 AND del_flag = '0' LIMIT 1);
SET @top_duty_id := (SELECT id FROM site WHERE site_code = 'TOP-DUTY' AND parent_id = 0 AND del_flag = '0' LIMIT 1);
SET @top_dormitory_id := (SELECT id FROM site WHERE site_code = 'TOP-DORMITORY' AND parent_id = 0 AND del_flag = '0' LIMIT 1);
SET @top_production_id := (SELECT id FROM site WHERE site_code = 'TOP-PRODUCTION' AND parent_id = 0 AND del_flag = '0' LIMIT 1);

DROP TEMPORARY TABLE IF EXISTS tmp_site_v2_guard;
CREATE TEMPORARY TABLE tmp_site_v2_guard (id BIGINT NOT NULL) ENGINE=InnoDB;
INSERT INTO tmp_site_v2_guard (id) VALUES
    (@top_office_id), (@top_warehouse_id), (@top_duty_id), (@top_dormitory_id), (@top_production_id);
DROP TEMPORARY TABLE tmp_site_v2_guard;

-- ---------------------------------------------------------------------------
-- 2) 按映射重挂历史根与拆分节点（仅改 parent_id，路径在下一步统一重建）
-- ---------------------------------------------------------------------------
-- 2.1 C1/C2 整体下沉到顶级仓库地点下
UPDATE site
SET parent_id = @top_warehouse_id, update_by = 'migration', update_time = sysdate()
WHERE del_flag = '0' AND site_code IN ('C1', 'C2') AND parent_id <> @top_warehouse_id;

-- 2.2 Z 值班地点本体留在顶级值班地点下
UPDATE site
SET parent_id = @top_duty_id, update_by = 'migration', update_time = sysdate()
WHERE del_flag = '0' AND site_code = 'Z' AND parent_id <> @top_duty_id;

-- 2.3 Z 的办公类下级 → 顶级办公地点
UPDATE site
SET parent_id = @top_office_id, update_by = 'migration', update_time = sysdate()
WHERE del_flag = '0'
  AND site_code IN ('Z01', 'Z02', 'Z03', 'Z04', 'Z06', 'Z07', 'Z08', 'Z13', 'Z14', 'Z16')
  AND parent_id <> @top_office_id;

-- 2.4 Z 的生产类下级 → 顶级生产地点
UPDATE site
SET parent_id = @top_production_id, update_by = 'migration', update_time = sysdate()
WHERE del_flag = '0'
  AND site_code IN ('Z05', 'Z09', 'Z10', 'Z11', 'Z12', 'Z15', 'Z17', 'Z18')
  AND parent_id <> @top_production_id;

-- 2.5 G/G001 厂区公司节点 → 顶级生产地点；G01/D001 办公节点 → 顶级办公地点
UPDATE site
SET parent_id = @top_production_id, update_by = 'migration', update_time = sysdate()
WHERE del_flag = '0' AND site_code IN ('G', 'G001') AND parent_id <> @top_production_id;

UPDATE site
SET parent_id = @top_office_id, update_by = 'migration', update_time = sysdate()
WHERE del_flag = '0' AND site_code IN ('G01', 'D001') AND parent_id <> @top_office_id;

-- 2.6 A 信息设备地点（含下级 A01 机房）整体 → 顶级办公地点
UPDATE site
SET parent_id = @top_office_id, update_by = 'migration', update_time = sysdate()
WHERE del_flag = '0' AND site_code = 'A' AND parent_id <> @top_office_id;

-- ---------------------------------------------------------------------------
-- 3) 递归重建全部有效节点的路径/层级，并按所在领域根回填 domain_code
--    （A01 仍留在 A 下，随 A 子树整体落入 OFFICE 领域）
-- ---------------------------------------------------------------------------
DROP TEMPORARY TABLE IF EXISTS tmp_site_v2_tree;
CREATE TEMPORARY TABLE tmp_site_v2_tree (
    id BIGINT NOT NULL,
    root_id BIGINT NOT NULL,
    node_path VARCHAR(512) NOT NULL,
    node_level INT NOT NULL,
    root_domain VARCHAR(32) DEFAULT NULL,
    PRIMARY KEY (id),
    KEY idx_tmp_site_v2_tree_root (root_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

INSERT INTO tmp_site_v2_tree (id, root_id, node_path, node_level, root_domain)
WITH RECURSIVE tree AS (
    SELECT s.id AS id,
           s.id AS root_id,
           CAST(CONCAT('/0/', s.id, '/') AS CHAR(512)) AS node_path,
           1 AS node_level,
           CASE s.site_code
               WHEN 'TOP-OFFICE' THEN 'OFFICE'
               WHEN 'TOP-WAREHOUSE' THEN 'WAREHOUSE'
               WHEN 'TOP-DUTY' THEN 'DUTY'
               WHEN 'TOP-DORMITORY' THEN 'DORMITORY'
               WHEN 'TOP-PRODUCTION' THEN 'PRODUCTION'
               ELSE s.domain_code
           END AS root_domain
    FROM site s
    WHERE s.parent_id = 0 AND s.del_flag = '0'
    UNION ALL
    SELECT c.id AS id,
           t.root_id AS root_id,
           CAST(CONCAT(t.node_path, c.id, '/') AS CHAR(512)) AS node_path,
           t.node_level + 1 AS node_level,
           t.root_domain AS root_domain
    FROM site c
    JOIN tree t ON c.parent_id = t.id
    WHERE c.del_flag = '0'
)
SELECT id, root_id, node_path, node_level, root_domain FROM tree;

UPDATE site s
JOIN tmp_site_v2_tree t ON t.id = s.id
SET s.node_path = t.node_path,
    s.node_level = t.node_level,
    s.domain_code = t.root_domain,
    s.update_by = 'migration',
    s.update_time = sysdate()
WHERE NOT (s.node_path <=> t.node_path)
   OR s.node_level <> t.node_level
   OR NOT (s.domain_code <=> t.root_domain);

-- ---------------------------------------------------------------------------
-- 4) 回填物理类型 location_type（仅 NULL 行；显式业务节点优先，其余按主用途兼容映射）
-- ---------------------------------------------------------------------------
UPDATE site
SET location_type = CASE
        WHEN site_code IN ('C1', 'C2') THEN 'WAREHOUSE'
        WHEN site_code = 'Z' THEN 'STATION'
        WHEN site_code IN ('Z01', 'Z02', 'Z03', 'Z04', 'Z06', 'Z07', 'Z13', 'Z14', 'Z16', 'G01') THEN 'ROOM'
        WHEN site_code = 'Z08' THEN 'UTILITY'
        WHEN site_code IN ('Z05', 'Z09', 'Z10', 'Z11', 'Z12', 'Z15', 'Z17') THEN 'WORKSHOP'
        WHEN site_code = 'Z18' THEN 'AREA'
        WHEN site_code IN ('G', 'G001', 'D001') THEN 'BUILDING'
        WHEN site_code = 'A' THEN 'AREA'
        WHEN site_code = 'A01' THEN 'UTILITY'
        WHEN primary_usage = 'WAREHOUSE' THEN 'WAREHOUSE'
        WHEN primary_usage = 'ZONE' THEN 'ZONE'
        WHEN primary_usage = 'BIN' THEN 'BIN'
        WHEN primary_usage = 'PRODUCTION' THEN 'LINE'
        WHEN primary_usage = 'EQUIPMENT' THEN 'STATION'
        WHEN primary_usage IN ('OFFICE', 'MEETING', 'TRAINING', 'DORMITORY') THEN 'ROOM'
        WHEN primary_usage IN ('SAFETY', 'IT_EQUIPMENT') THEN 'UTILITY'
        WHEN primary_usage = 'DUTY' THEN 'STATION'
        ELSE 'OTHER'
    END,
    update_by = 'migration',
    update_time = sysdate()
WHERE del_flag = '0' AND location_type IS NULL;

-- ---------------------------------------------------------------------------
-- 5) is_selectable 回填：系统根 0，其余有效节点 1
-- ---------------------------------------------------------------------------
UPDATE site
SET is_selectable = CASE
        WHEN parent_id = 0 AND primary_usage = 'SYSTEM' THEN 0
        ELSE 1
    END,
    update_by = 'migration',
    update_time = sysdate()
WHERE del_flag = '0'
  AND is_selectable <> CASE
        WHEN parent_id = 0 AND primary_usage = 'SYSTEM' THEN 0
        ELSE 1
    END;

-- ---------------------------------------------------------------------------
-- 6) A01 机房：主用途与 site_usage 同步 GENERAL -> IT_EQUIPMENT（有冲突则跳过并告警）
-- ---------------------------------------------------------------------------
SET @a01_id := (SELECT id FROM site WHERE site_code = 'A01' AND del_flag = '0' LIMIT 1);
SET @a01_it_exists := (SELECT COUNT(*) FROM site_usage
    WHERE @a01_id IS NOT NULL AND site_id = @a01_id AND usage_code = 'IT_EQUIPMENT' AND del_flag = '0');
SET @a01_primary_exists := (SELECT COUNT(*) FROM site_usage
    WHERE @a01_id IS NOT NULL AND site_id = @a01_id AND usage_code = 'GENERAL' AND is_primary = 1 AND del_flag = '0');

UPDATE site_usage
SET usage_code = 'IT_EQUIPMENT',
    update_by = 'migration',
    update_time = sysdate()
WHERE @a01_id IS NOT NULL
  AND @a01_it_exists = 0
  AND @a01_primary_exists = 1
  AND site_id = @a01_id
  AND usage_code = 'GENERAL'
  AND is_primary = 1
  AND del_flag = '0';

UPDATE site
SET primary_usage = 'IT_EQUIPMENT',
    update_by = 'migration',
    update_time = sysdate()
WHERE @a01_id IS NOT NULL
  AND @a01_it_exists = 0
  AND @a01_primary_exists = 1
  AND id = @a01_id
  AND primary_usage = 'GENERAL';

SELECT 'a01_usage_migration' AS check_item,
       @a01_id AS a01_id,
       @a01_it_exists AS existing_it_usage_rows,
       @a01_primary_exists AS existing_general_primary_rows,
       (SELECT primary_usage FROM site WHERE id = @a01_id) AS a01_primary_usage_after;

-- ---------------------------------------------------------------------------
-- 7) 逻辑删除行兜底回填（防止 domain_code NOT NULL 收紧失败）
-- ---------------------------------------------------------------------------
UPDATE site
SET domain_code = COALESCE(domain_code, CASE
        WHEN primary_usage IN ('WAREHOUSE', 'ZONE', 'BIN') THEN 'WAREHOUSE'
        WHEN primary_usage = 'PRODUCTION' THEN 'PRODUCTION'
        WHEN primary_usage = 'DUTY' THEN 'DUTY'
        WHEN primary_usage = 'DORMITORY' THEN 'DORMITORY'
        ELSE 'OFFICE'
    END),
    location_type = COALESCE(location_type, CASE
        WHEN primary_usage = 'WAREHOUSE' THEN 'WAREHOUSE'
        WHEN primary_usage = 'ZONE' THEN 'ZONE'
        WHEN primary_usage = 'BIN' THEN 'BIN'
        WHEN primary_usage = 'PRODUCTION' THEN 'LINE'
        WHEN primary_usage = 'EQUIPMENT' THEN 'STATION'
        WHEN primary_usage IN ('OFFICE', 'MEETING', 'TRAINING', 'DORMITORY') THEN 'ROOM'
        WHEN primary_usage IN ('SAFETY', 'IT_EQUIPMENT') THEN 'UTILITY'
        WHEN primary_usage = 'DUTY' THEN 'STATION'
        ELSE 'OTHER'
    END),
    is_selectable = COALESCE(is_selectable, 1)
WHERE del_flag <> '0'
  AND (domain_code IS NULL OR location_type IS NULL OR is_selectable IS NULL);

-- ---------------------------------------------------------------------------
-- 8) 收紧 domain_code NOT NULL（仅当全表无 NULL 且当前可空时执行）
-- ---------------------------------------------------------------------------
SET @domain_null_cnt := (SELECT COUNT(*) FROM site WHERE domain_code IS NULL);
SET @domain_is_nullable := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'site' AND column_name = 'domain_code' AND is_nullable = 'YES');
SET @s := IF(@domain_null_cnt = 0 AND @domain_is_nullable = 1,
    'ALTER TABLE site MODIFY COLUMN domain_code varchar(32) NOT NULL COMMENT ''所属顶级领域：OFFICE/WAREHOUSE/DUTY/DORMITORY/PRODUCTION，由顶级领域根继承''',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SELECT IF(@domain_null_cnt = 0, 'OK: domain_code 已收紧 NOT NULL',
          CONCAT('WARN: 仍有 ', @domain_null_cnt, ' 行 domain_code 为 NULL，已跳过 NOT NULL 收紧，请排查孤儿地点')) AS schema_tighten_result;

-- ---------------------------------------------------------------------------
-- 9) 追加 MIGRATE 审计日志（只追加一次，幂等）
-- ---------------------------------------------------------------------------
INSERT INTO site_change_log (site_id, site_code, operation_type, before_snapshot, after_snapshot,
                             change_reason, operator, operate_time)
SELECT s.id,
       s.site_code,
       'MIGRATE',
       JSON_OBJECT(
           'siteName', b.site_name,
           'parentId', b.parent_id,
           'nodePath', b.node_path,
           'nodeLevel', b.node_level,
           'primaryUsage', b.primary_usage,
           'status', b.status
       ),
       JSON_OBJECT(
           'siteName', s.site_name,
           'parentId', s.parent_id,
           'nodePath', s.node_path,
           'nodeLevel', s.node_level,
           'primaryUsage', s.primary_usage,
           'domainCode', s.domain_code,
           'locationType', s.location_type,
           'isSelectable', s.is_selectable,
           'status', s.status
       ),
       'V2 P2 五域数据迁移',
       'migration',
       sysdate()
FROM site s
JOIN bak_site_v2_p0_site b ON b.id = s.id
WHERE s.del_flag = '0'
  AND NOT EXISTS (
      SELECT 1 FROM site_change_log l
      WHERE l.site_id = s.id
        AND l.operation_type = 'MIGRATE'
        AND l.change_reason = 'V2 P2 五域数据迁移'
  )
  AND (
      NOT (s.parent_id <=> b.parent_id)
      OR NOT (s.node_path <=> b.node_path)
      OR s.node_level <> b.node_level
      OR NOT (s.primary_usage <=> b.primary_usage)
  );

-- ---------------------------------------------------------------------------
-- 10) 迁移结果核对（只读）
-- ---------------------------------------------------------------------------
SELECT 'reconciliation_active_total_expected_1063' AS metric, COUNT(*) AS value
FROM site WHERE del_flag = '0'
UNION ALL
SELECT 'reconciliation_system_roots_expected_5', COUNT(*)
FROM site WHERE del_flag = '0' AND parent_id = 0 AND primary_usage = 'SYSTEM'
UNION ALL
SELECT 'reconciliation_domain_null_rows_expected_0', COUNT(*)
FROM site WHERE domain_code IS NULL
UNION ALL
SELECT 'reconciliation_location_type_null_rows_expected_0', COUNT(*)
FROM site WHERE del_flag = '0' AND location_type IS NULL
UNION ALL
SELECT 'reconciliation_migrate_logs_inserted', COUNT(*)
FROM site_change_log WHERE operation_type = 'MIGRATE' AND change_reason = 'V2 P2 五域数据迁移';

-- 领域分布（含 5 个系统根，预期：WAREHOUSE 1034 / OFFICE 15 / DUTY 2 / DORMITORY 1 / PRODUCTION 11）
SELECT domain_code, COUNT(*) AS active_cnt,
       SUM(CASE WHEN status = 'ENABLED' THEN 1 ELSE 0 END) AS enabled_cnt,
       SUM(CASE WHEN is_selectable = 1 THEN 1 ELSE 0 END) AS selectable_cnt
FROM site
WHERE del_flag = '0'
GROUP BY domain_code
ORDER BY FIELD(domain_code, 'OFFICE', 'WAREHOUSE', 'DUTY', 'DORMITORY', 'PRODUCTION');

-- 层级分布（迁移后 C1/C2 整体下沉一级，其子节点层级同步 +1；输出供与 P0 基线核对）
SELECT node_level, COUNT(*) AS active_cnt
FROM site
WHERE del_flag = '0'
GROUP BY node_level
ORDER BY node_level;

-- 历史根与拆分节点定位核对（预期上级：C1/C2->TOP-WAREHOUSE；Z->TOP-DUTY；
-- Z 办公 10 个与 Z05/Z09...生产 8 个分别挂 TOP-OFFICE/TOP-PRODUCTION；G/G001->TOP-PRODUCTION；D001/G01/A->TOP-OFFICE；A01->A）
SELECT s.site_code, s.site_name, s.domain_code, s.location_type, s.parent_id, p.site_code AS parent_code,
       s.node_path, s.node_level, s.is_selectable, s.primary_usage
FROM site s
LEFT JOIN site p ON p.id = s.parent_id AND p.del_flag = '0'
WHERE s.del_flag = '0'
  AND s.site_code IN ('C1', 'C2', 'Z', 'G', 'G001', 'A', 'A01', 'D001', 'G01',
                      'Z01', 'Z02', 'Z03', 'Z04', 'Z05', 'Z06', 'Z07', 'Z08', 'Z09',
                      'Z10', 'Z11', 'Z12', 'Z13', 'Z14', 'Z15', 'Z16', 'Z17', 'Z18')
ORDER BY FIELD(s.site_code, 'C1', 'C2', 'Z', 'Z01', 'Z02', 'Z03', 'Z04', 'Z05', 'Z06', 'Z07', 'Z08',
               'Z09', 'Z10', 'Z11', 'Z12', 'Z13', 'Z14', 'Z15', 'Z16', 'Z17', 'Z18',
               'G', 'G01', 'G001', 'D001', 'A', 'A01');

-- 有效节点不在任何系统根树下的孤儿检查（预期 0）
SELECT COUNT(*) AS orphan_active_nodes
FROM site s
LEFT JOIN tmp_site_v2_tree t ON t.id = s.id
WHERE s.del_flag = '0' AND t.id IS NULL;

-- 编码重复检查（含已删除行；P4 全量唯一索引前置检查，预期 0）
SELECT site_code, COUNT(*) AS rows_cnt, GROUP_CONCAT(id ORDER BY id) AS ids
FROM site
GROUP BY site_code
HAVING COUNT(*) > 1;

DROP TEMPORARY TABLE IF EXISTS tmp_site_v2_tree;
