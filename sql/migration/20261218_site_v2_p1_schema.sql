-- ============================================================================
-- 20261218_site_v2_p1_schema.sql
-- 地点基础档案 V2（五顶级领域）P1：site 结构增量 DDL（幂等、纯增量、不写业务数据）
--
-- 依赖：先执行 20261218_site_v2_p0_precheck_backup.sql（P0 基线备份）。
-- 范围（仅 site 表）：
--   1) domain_code    所属顶级领域（OFFICE/WAREHOUSE/DUTY/DORMITORY/PRODUCTION），P1 允许 NULL，
--                     P2 回填所有历史数据后再收紧 NOT NULL（旧 6 个根节点在 P2 重挂到新顶级根下）；
--   2) location_type  物理结构类型（BUILDING/FLOOR/AREA/ROOM/WORKSHOP/LINE/CELL/STATION/DOCK/UTILITY/WAREHOUSE/ZONE/BIN/OTHER），
--                     P1 允许 NULL，P2 回填；
--   3) is_selectable  是否允许业务选择器选中（1=可选；系统顶级根置 0，其余默认 1）；
--   4) longitude/latitude  经纬度（可选，供地图/定位扩展）；
--   5) qr_content     二维码信息存储内容（VARCHAR(32)，手工录入，不自动生成；仅可选业务节点使用，
--                     系统顶级根不使用；如需全局防重可在 P3/P4 由服务层/唯一键补充）；
--   6) root_domain    生成列（仅 parent_id=0 且 del_flag='0' 的行取 domain_code，其余为 NULL）
--                     + 唯一键 uk_site_root_domain，保证每个领域有且仅有一个系统顶级根；
--   7) 查询索引：idx_site_domain_status、idx_site_domain_type。
--
-- 不在本脚本内：gad_office_site 瘦身（删重复 site_name/site_type/address_detail、location_id 收紧 NOT NULL）
-- 必须与后端/前端字段迁移同批上线，留待 P3/P4 配套 migration；本脚本保持现有代码兼容。
-- 本脚本不包含任何 INSERT/UPDATE/DELETE 业务表数据；字典与五顶级根种子见
-- 20261218_site_v2_p1_dict_and_root_seed.sql（必须先执行本脚本）。
-- 幂等：所有 DDL 通过 information_schema 检查 + PREPARE/EXECUTE。
-- 回滚（仅在确认放弃 V2 改造且未写入业务数据时手工执行）：
--   ALTER TABLE site DROP INDEX idx_site_domain_status;
--   ALTER TABLE site DROP INDEX idx_site_domain_type;
--   ALTER TABLE site DROP INDEX uk_site_root_domain;
--   ALTER TABLE site DROP COLUMN root_domain, DROP COLUMN latitude, DROP COLUMN longitude,
--                    DROP COLUMN qr_content, DROP COLUMN is_selectable, DROP COLUMN location_type, DROP COLUMN domain_code;
-- ============================================================================
SET NAMES utf8mb4;

-- ---------------------------------------------------------------------------
-- 1) site.domain_code
-- ---------------------------------------------------------------------------
SET @c := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'site' AND column_name = 'domain_code');
SET @s := IF(@c = 0,
    'ALTER TABLE site ADD COLUMN domain_code varchar(32) DEFAULT NULL COMMENT ''所属顶级领域：OFFICE/WAREHOUSE/DUTY/DORMITORY/PRODUCTION；P2 回填后收紧 NOT NULL'' AFTER node_level',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- ---------------------------------------------------------------------------
-- 2) site.location_type
-- ---------------------------------------------------------------------------
SET @c := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'site' AND column_name = 'location_type');
SET @s := IF(@c = 0,
    'ALTER TABLE site ADD COLUMN location_type varchar(32) DEFAULT NULL COMMENT ''物理结构类型：BUILDING/FLOOR/AREA/ROOM/WORKSHOP/LINE/CELL/STATION/DOCK/UTILITY/WAREHOUSE/ZONE/BIN/OTHER；P2 回填'' AFTER domain_code',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- ---------------------------------------------------------------------------
-- 3) site.is_selectable
-- ---------------------------------------------------------------------------
SET @c := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'site' AND column_name = 'is_selectable');
SET @s := IF(@c = 0,
    'ALTER TABLE site ADD COLUMN is_selectable tinyint NOT NULL DEFAULT 1 COMMENT ''业务选择器是否可选：1=可选；系统顶级根固定为 0（仅作领域入口/层级容器）'' AFTER location_type',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- ---------------------------------------------------------------------------
-- 4) site.longitude / latitude
-- ---------------------------------------------------------------------------
SET @c := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'site' AND column_name = 'longitude');
SET @s := IF(@c = 0,
    'ALTER TABLE site ADD COLUMN longitude decimal(10,7) DEFAULT NULL COMMENT ''经度（WGS84，可选）'' AFTER address',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'site' AND column_name = 'latitude');
SET @s := IF(@c = 0,
    'ALTER TABLE site ADD COLUMN latitude decimal(10,7) DEFAULT NULL COMMENT ''纬度（WGS84，可选）'' AFTER longitude',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- ---------------------------------------------------------------------------
-- 5) site.qr_content（二维码信息存储内容，32 位，手工录入，不自动生成）
-- ---------------------------------------------------------------------------
SET @c := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'site' AND column_name = 'qr_content');
SET @s := IF(@c = 0,
    'ALTER TABLE site ADD COLUMN qr_content varchar(32) DEFAULT NULL COMMENT ''二维码信息存储内容（32位，手工录入，不自动生成；仅可选业务节点使用）'' AFTER is_selectable',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- ---------------------------------------------------------------------------
-- 6) site.root_domain 生成列 + 领域根唯一守卫
--    注意：仅 parent_id=0 且 del_flag='0' 的行参与唯一约束；旧 6 个根节点 domain_code 为 NULL，
--    root_domain 也为 NULL（唯一索引允许多个 NULL）。P2 须先把旧根重挂到新顶级根再回填 domain_code，
--    避免与系统顶级根 domain_code 冲突。
-- ---------------------------------------------------------------------------
SET @c := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'site' AND column_name = 'root_domain');
SET @s := IF(@c = 0,
    'ALTER TABLE site ADD COLUMN root_domain varchar(32) GENERATED ALWAYS AS (IF(parent_id = 0 AND del_flag = ''0'', domain_code, NULL)) STORED COMMENT ''领域根唯一守卫：仅 parent_id=0 且未删除行的 domain_code，其余为 NULL'' AFTER latitude',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.statistics
    WHERE table_schema = DATABASE() AND table_name = 'site' AND index_name = 'uk_site_root_domain');
SET @s := IF(@c = 0,
    'ALTER TABLE site ADD UNIQUE KEY uk_site_root_domain (root_domain)',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- ---------------------------------------------------------------------------
-- 7) 领域查询索引
-- ---------------------------------------------------------------------------
SET @c := (SELECT COUNT(*) FROM information_schema.statistics
    WHERE table_schema = DATABASE() AND table_name = 'site' AND index_name = 'idx_site_domain_status');
SET @s := IF(@c = 0,
    'ALTER TABLE site ADD KEY idx_site_domain_status (domain_code, status, del_flag)',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.statistics
    WHERE table_schema = DATABASE() AND table_name = 'site' AND index_name = 'idx_site_domain_type');
SET @s := IF(@c = 0,
    'ALTER TABLE site ADD KEY idx_site_domain_type (domain_code, location_type, del_flag)',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- ---------------------------------------------------------------------------
-- 8) 结构确认（只读）
-- ---------------------------------------------------------------------------
SELECT column_name, column_type, is_nullable, column_default, extra
FROM information_schema.columns
WHERE table_schema = DATABASE() AND table_name = 'site'
  AND column_name IN ('domain_code', 'location_type', 'is_selectable', 'qr_content', 'longitude', 'latitude', 'root_domain')
ORDER BY ordinal_position;

SELECT index_name, non_unique,
       GROUP_CONCAT(column_name ORDER BY seq_in_index SEPARATOR ',') AS columns
FROM information_schema.statistics
WHERE table_schema = DATABASE() AND table_name = 'site'
  AND index_name IN ('uk_site_root_domain', 'idx_site_domain_status', 'idx_site_domain_type')
GROUP BY index_name, non_unique
ORDER BY index_name;
