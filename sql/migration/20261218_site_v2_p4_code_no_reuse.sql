-- ============================================================================
-- 20261218_site_v2_p4_code_no_reuse.sql
-- 地点基础档案 V2（五顶级领域）P4：地点编码删除后不再复用（库层唯一守卫升级）
--
-- 背景与决策：
--   * 旧结构用生成列 code_active = IF(del_flag='0', site_code, NULL) + uk_site_code，
--     只约束有效行，逻辑删除后同一 site_code 可再次写入，历史引用可能指向重名新节点；
--   * 已确认「编码删除后不再复用」：改用 UNIQUE KEY uk_site_code_full (site_code)，
--     覆盖有效行与已删除行；移除生成的 code_active 列与旧唯一索引 uk_site_code。
--   * 服务层已同步通过 SiteMapper.countAnyByCode（含 del_flag）在写入前做占用校验，
--     本脚本为库层兜底，二者口径一致。
--
-- 依赖：P1 结构脚本已执行；P2 已完成历史节点迁移（避免迁移期间编码冲突）。
-- 安全守卫：
--   * 先检查全表（含逻辑删除行）是否存在重复 site_code；存在重复时不执行任何索引变更，
--     输出重复明细供人工处理后再重跑；
--   * 仅当旧索引 uk_site_code 确实建立在 code_active 上时才删除，避免误删其他唯一键；
--   * 仅当 code_active 列不再被任何索引引用时才删除该生成列。
-- 幂等：所有 DDL 通过 information_schema + PREPARE/EXECUTE 守卫，可重复执行。
-- 回滚（仅在尚未出现删除后编码复发时手工执行）：
--   ALTER TABLE site DROP INDEX uk_site_code_full;
--   ALTER TABLE site ADD COLUMN code_active varchar(48)
--     GENERATED ALWAYS AS (IF(del_flag = '0', site_code, NULL)) STORED
--     COMMENT '有效行编码唯一守卫（删除后为NULL）' AFTER del_flag;
--   ALTER TABLE site ADD UNIQUE KEY uk_site_code (code_active);
-- ============================================================================
SET NAMES utf8mb4;

-- ---------------------------------------------------------------------------
-- 0) 编码重复检查（全表，包含已删除行）
-- ---------------------------------------------------------------------------
SELECT site_code, COUNT(*) AS rows_cnt,
       GROUP_CONCAT(id ORDER BY id) AS site_ids,
       GROUP_CONCAT(CONCAT(id, ':', del_flag) ORDER BY id) AS id_del_flags
FROM site
GROUP BY site_code
HAVING COUNT(*) > 1
ORDER BY site_code;

SET @dup_site_code_cnt := (
    SELECT COUNT(*) FROM (
        SELECT site_code FROM site GROUP BY site_code HAVING COUNT(*) > 1
    ) d
);

-- ---------------------------------------------------------------------------
-- 1) 新增全量唯一键 uk_site_code_full (site_code)（仅当无重复且索引不存在）
-- ---------------------------------------------------------------------------
SET @new_uk_exists := (SELECT COUNT(*) FROM information_schema.statistics
    WHERE table_schema = DATABASE() AND table_name = 'site' AND index_name = 'uk_site_code_full');

SET @s := IF(@dup_site_code_cnt = 0 AND @new_uk_exists = 0,
    'ALTER TABLE site ADD UNIQUE KEY uk_site_code_full (site_code)',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- ---------------------------------------------------------------------------
-- 2) 删除旧的有效行唯一索引 uk_site_code（仅当它建立在生成列 code_active 上）
-- ---------------------------------------------------------------------------
SET @old_uk_exists_on_code_active := (SELECT COUNT(*) FROM information_schema.statistics
    WHERE table_schema = DATABASE() AND table_name = 'site'
      AND index_name = 'uk_site_code' AND column_name = 'code_active');

SET @s := IF(@dup_site_code_cnt = 0 AND @old_uk_exists_on_code_active > 0,
    'ALTER TABLE site DROP INDEX uk_site_code',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- ---------------------------------------------------------------------------
-- 3) 清理不再使用的生成列 code_active（仅当列存在且无索引引用）
-- ---------------------------------------------------------------------------
SET @code_active_col_exists := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'site' AND column_name = 'code_active');
SET @code_active_idx_refs := (SELECT COUNT(*) FROM information_schema.statistics
    WHERE table_schema = DATABASE() AND table_name = 'site' AND column_name = 'code_active');

SET @s := IF(@dup_site_code_cnt = 0 AND @code_active_col_exists > 0 AND @code_active_idx_refs = 0,
    'ALTER TABLE site DROP COLUMN code_active',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- ---------------------------------------------------------------------------
-- 4) 结果与守卫告警（只读）
-- ---------------------------------------------------------------------------
SELECT IF(@dup_site_code_cnt = 0,
          'OK: site_code 全表无重复，已启用 uk_site_code_full（删除后编码不可复用）',
          CONCAT('WARN: site_code 存在 ', @dup_site_code_cnt, ' 组重复（含已删除行），已跳过索引变更，请先处理重复编码')) AS code_unique_result;

SELECT index_name, non_unique,
       GROUP_CONCAT(column_name ORDER BY seq_in_index SEPARATOR ',') AS columns
FROM information_schema.statistics
WHERE table_schema = DATABASE() AND table_name = 'site'
  AND index_name IN ('uk_site_code_full', 'uk_site_code', 'uk_site_root_domain')
GROUP BY index_name, non_unique
ORDER BY index_name;

SELECT column_name, column_type, extra
FROM information_schema.columns
WHERE table_schema = DATABASE() AND table_name = 'site'
  AND column_name IN ('site_code', 'code_active')
ORDER BY ordinal_position;
