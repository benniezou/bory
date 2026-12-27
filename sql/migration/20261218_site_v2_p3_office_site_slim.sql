-- ============================================================================
-- 20261218_site_v2_p3_office_site_slim.sql
-- 地点基础档案 V2（五顶级领域）P3：gad_office_site 瘦身为办公业务扩展档案
--
-- 背景与决策：
--   * gad_office_site 基线 0 行（历史表 0 行），地点名称/类型/地址已由 site 主档统一承载；
--   * 删除重复列 site_name / site_type / address_detail，避免办公场所再做第二份地点主档；
--   * location_id 收紧为 NOT NULL（办公场所必须关联 site.id，且业务侧校验 domain_code=OFFICE）。
--
-- 依赖：P1 结构脚本已执行；建议与 P3/P4 后端办公场所瘦身代码同批上线。
-- 安全守卫：
--   * 若 gad_office_site 非空，则不删除三列（防止误删已有档案数据），输出告警明细供人工先迁移；
--   * 若 location_id 存在 NULL 行，则不收紧 NOT NULL，输出告警明细供人工补关联。
-- 幂等：所有 DDL 均通过 information_schema 检查 + PREPARE/EXECUTE，可重复执行。
-- 回滚（仅在未写入办公档案业务数据时手工执行）：
--   ALTER TABLE gad_office_site
--     MODIFY COLUMN location_id BIGINT DEFAULT NULL COMMENT '关联 site.id',
--     ADD COLUMN site_name VARCHAR(128) NOT NULL DEFAULT '' COMMENT '办公场所名称（已废弃）' AFTER site_code,
--     ADD COLUMN site_type VARCHAR(32) DEFAULT NULL COMMENT '场所类型（已废弃）' AFTER purpose_code,
--     ADD COLUMN address_detail VARCHAR(500) DEFAULT NULL COMMENT '详细地址（已废弃）' AFTER site_type;
-- ============================================================================
SET NAMES utf8mb4;

-- ---------------------------------------------------------------------------
-- 0) 迁移前体检（只读）
-- ---------------------------------------------------------------------------
SELECT 'gad_office_site_rows' AS check_item, COUNT(*) AS rows_cnt FROM gad_office_site
UNION ALL
SELECT 'gad_office_site_history_rows', COUNT(*) FROM gad_office_site_history;

SELECT COUNT(*) AS office_site_null_location_rows
FROM gad_office_site
WHERE location_id IS NULL;

SELECT id, company_id, site_code, purpose_code, location_id
FROM gad_office_site
WHERE location_id IS NULL
LIMIT 50;

SET @office_rows := (SELECT COUNT(*) FROM gad_office_site);
SET @office_null_location := (SELECT COUNT(*) FROM gad_office_site WHERE location_id IS NULL);

-- ---------------------------------------------------------------------------
-- 1) 删除重复列 site_name / site_type / address_detail（仅当表为空且列存在）
-- ---------------------------------------------------------------------------
SET @c := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'gad_office_site' AND column_name = 'site_name');
SET @s := IF(@office_rows = 0 AND @c > 0,
    'ALTER TABLE gad_office_site DROP COLUMN site_name',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'gad_office_site' AND column_name = 'site_type');
SET @s := IF(@office_rows = 0 AND @c > 0,
    'ALTER TABLE gad_office_site DROP COLUMN site_type',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'gad_office_site' AND column_name = 'address_detail');
SET @s := IF(@office_rows = 0 AND @c > 0,
    'ALTER TABLE gad_office_site DROP COLUMN address_detail',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- ---------------------------------------------------------------------------
-- 2) location_id 收紧 NOT NULL（仅当无 NULL 行且当前可空）
-- ---------------------------------------------------------------------------
SET @location_nullable := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'gad_office_site'
      AND column_name = 'location_id' AND is_nullable = 'YES');
SET @s := IF(@office_null_location = 0 AND @location_nullable = 1,
    'ALTER TABLE gad_office_site MODIFY COLUMN location_id BIGINT NOT NULL COMMENT ''关联 site.id（办公域 OFFICE 下的地点）''',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- ---------------------------------------------------------------------------
-- 3) 结果与守卫告警（只读）
-- ---------------------------------------------------------------------------
SELECT IF(@office_rows = 0, 'OK: gad_office_site 为空，重复列已按需删除',
          CONCAT('WARN: gad_office_site 有 ', @office_rows, ' 行，已跳过删除 site_name/site_type/address_detail，请先迁移存量办公档案')) AS drop_columns_result;

SELECT IF(@office_null_location = 0, 'OK: location_id 已收紧 NOT NULL',
          CONCAT('WARN: gad_office_site 仍有 ', @office_null_location, ' 行 location_id 为 NULL，已跳过 NOT NULL 收紧')) AS location_id_result;

SELECT column_name, column_type, is_nullable, column_default, extra
FROM information_schema.columns
WHERE table_schema = DATABASE() AND table_name = 'gad_office_site'
ORDER BY ordinal_position;

SELECT index_name, non_unique,
       GROUP_CONCAT(column_name ORDER BY seq_in_index SEPARATOR ',') AS columns
FROM information_schema.statistics
WHERE table_schema = DATABASE() AND table_name = 'gad_office_site'
GROUP BY index_name, non_unique
ORDER BY index_name;
