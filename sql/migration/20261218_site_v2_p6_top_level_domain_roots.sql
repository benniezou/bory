-- ============================================================================
-- 20261218_site_v2_p6_top_level_domain_roots.sql
-- 地点基础档案 V2 P6：允许在同一顶级领域下新增与系统领域根并列的业务顶级节点
--
-- 背景：
--   P1 的 root_domain / uk_site_root_domain 约束为「每个领域仅一个 parent_id=0 且未删除的顶级根」。
--   业务确认顶级地点可由管理员新增后，需要允许多个同领域顶级节点，同时继续保证五个 SYSTEM
--   顶级领域根每领域唯一。
--
-- 方案：
--   1) 删除旧 root_domain 生成列及其唯一键 uk_site_root_domain；
--   2) 新增 system_root_domain 生成列，仅对 parent_id=0、primary_usage='SYSTEM'、del_flag='0'
--      的行取 domain_code，其余为 NULL；
--   3) 对 system_root_domain 建唯一键，保护五个系统顶级领域根不重复；
--   4) 业务顶级节点不受该唯一键约束，可同领域并列存在。
--
-- 依赖：20261218_site_v2_p1_schema.sql、20261218_site_v2_p1_dict_and_root_seed.sql、
--       20261218_site_v2_p2_data_migration.sql 已执行。
-- 执行库：主库 aerps。
-- 幂等：列/索引均先检查 information_schema，再条件执行；备份表 CREATE TABLE IF NOT EXISTS。
-- 备份：首次执行创建 bak_site_v2_p6_site；重复执行不覆盖既有备份。
-- 回滚（仅当不存在同领域多个 SYSTEM 顶级根，且业务顶级节点已先挂入具体父节点或删除时执行）：
--   ALTER TABLE site DROP INDEX uk_site_system_root_domain;
--   ALTER TABLE site DROP COLUMN system_root_domain;
--   ALTER TABLE site ADD COLUMN root_domain varchar(32)
--       GENERATED ALWAYS AS (IF(parent_id = 0 AND del_flag = '0', domain_code, NULL)) STORED
--       COMMENT '领域根唯一守卫：仅 parent_id=0 且未删除行的 domain_code，其余为 NULL' AFTER latitude;
--   ALTER TABLE site ADD UNIQUE KEY uk_site_root_domain (root_domain);
-- 校验：脚本末尾只读输出顶级节点领域分布、系统根数量与索引状态。
-- ============================================================================
SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS bak_site_v2_p6_site AS SELECT * FROM site;

-- ---------------------------------------------------------------------------
-- 1) 移除旧「一个领域一个顶级根」约束
-- ---------------------------------------------------------------------------
SET @c := (SELECT COUNT(*) FROM information_schema.statistics
    WHERE table_schema = DATABASE() AND table_name = 'site' AND index_name = 'uk_site_root_domain');
SET @s := IF(@c > 0, 'ALTER TABLE site DROP INDEX uk_site_root_domain', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'site' AND column_name = 'root_domain');
SET @s := IF(@c > 0, 'ALTER TABLE site DROP COLUMN root_domain', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- ---------------------------------------------------------------------------
-- 2) 新增仅约束 SYSTEM 顶级领域根的唯一守卫
-- ---------------------------------------------------------------------------
SET @c := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'site' AND column_name = 'system_root_domain');
SET @s := IF(@c = 0,
    'ALTER TABLE site ADD COLUMN system_root_domain varchar(32) GENERATED ALWAYS AS (IF(parent_id = 0 AND primary_usage = ''SYSTEM'' AND del_flag = ''0'', domain_code, NULL)) STORED COMMENT ''系统顶级领域根唯一守卫：仅 parent_id=0、SYSTEM 用途且未删除行的 domain_code，其余为 NULL'' AFTER latitude',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.statistics
    WHERE table_schema = DATABASE() AND table_name = 'site' AND index_name = 'uk_site_system_root_domain');
SET @s := IF(@c = 0,
    'ALTER TABLE site ADD UNIQUE KEY uk_site_system_root_domain (system_root_domain)',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- ---------------------------------------------------------------------------
-- 3) 只读校验
-- ---------------------------------------------------------------------------
SELECT domain_code,
       COUNT(*) AS top_level_count,
       SUM(CASE WHEN primary_usage = 'SYSTEM' THEN 1 ELSE 0 END) AS system_root_count,
       SUM(CASE WHEN primary_usage <> 'SYSTEM' THEN 1 ELSE 0 END) AS business_top_count
FROM site
WHERE parent_id = 0 AND del_flag = '0'
GROUP BY domain_code
ORDER BY domain_code;

SELECT index_name, non_unique,
       GROUP_CONCAT(column_name ORDER BY seq_in_index SEPARATOR ',') AS columns
FROM information_schema.statistics
WHERE table_schema = DATABASE() AND table_name = 'site'
  AND index_name IN ('uk_site_root_domain', 'uk_site_system_root_domain')
GROUP BY index_name, non_unique
ORDER BY index_name;
