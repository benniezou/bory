-- ============================================================================
-- 20261223_scm_02_supplier_site.sql
-- BORY SCM G02 供应商地点域 DDL（3 张表）
--   1) scm_supplier_site          供应商地点主档
--   2) scm_supplier_site_usage    供应商地点用途关系（保留有效期历史）
--   3) scm_supplier_site_version  供应商地点版本快照
--
-- 口径依据：
--   - SCM-00.13.12.9.7.12.3 G01～G06 逐表字段最终审计
--   - SCM-00.13.12.9.7.10.1 索引与并发唯一性约束审计
--   - MySQL 8.x/9.x、InnoDB、utf8mb4、utf8mb4_0900_ai_ci，不使用物理外键
--   - 主键 BIGINT Snowflake（应用生成），不使用自增；JSON 输出统一字符串
--   - 供应商地点与 BORY 企业地点（site）完全独立
--   - 同一供应商地点编码唯一；同一地点相同用途当前有效关系只能有一条
--   - 幂等：CREATE TABLE IF NOT EXISTS；重复执行跳过已存在表
--
-- 回滚（确认无业务数据后手工执行）：
--   DROP TABLE IF EXISTS scm_supplier_site_version;
--   DROP TABLE IF EXISTS scm_supplier_site_usage;
--   DROP TABLE IF EXISTS scm_supplier_site;
-- ============================================================================
SET NAMES utf8mb4;

-- ---------- 1) 供应商地点主档 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_site` (
  `id` BIGINT NOT NULL COMMENT '供应商地点主键ID，Snowflake',
  `supplier_id` BIGINT NOT NULL COMMENT '供应商ID（scm_supplier.id）',
  `site_code` VARCHAR(48) NOT NULL COMMENT '地点编码，后端统一生成，供应商内唯一',
  `site_name` VARCHAR(128) NOT NULL COMMENT '地点名称',
  `country_code` CHAR(2) DEFAULT NULL COMMENT '国家/地区代码',
  `province` VARCHAR(100) DEFAULT NULL COMMENT '省/州',
  `city` VARCHAR(100) DEFAULT NULL COMMENT '城市',
  `district` VARCHAR(100) DEFAULT NULL COMMENT '区/县',
  `address` VARCHAR(500) DEFAULT NULL COMMENT '详细地址',
  `longitude` DECIMAL(11,8) DEFAULT NULL COMMENT '经度',
  `latitude` DECIMAL(10,8) DEFAULT NULL COMMENT '纬度',
  `contact_name` VARCHAR(100) DEFAULT NULL COMMENT '地点联系人姓名',
  `contact_phone` VARCHAR(40) DEFAULT NULL COMMENT '地点联系电话',
  `status` VARCHAR(24) NOT NULL DEFAULT 'DRAFT'
    COMMENT '地点状态：DRAFT/PENDING_REVIEW/ACTIVE/SUSPENDED/CLOSED',
  `current_version_id` BIGINT DEFAULT NULL COMMENT '当前版本ID（scm_supplier_site_version.id）',
  `version` INT NOT NULL DEFAULT 1 COMMENT '当前业务版本号（乐观锁）',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_supplier_site_code` (`supplier_id`, `site_code`),
  KEY `idx_supplier_site_status` (`supplier_id`, `status`),
  KEY `idx_supplier_site_name` (`supplier_id`, `site_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商地点主档';

-- ---------- 2) 供应商地点用途关系 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_site_usage` (
  `id` BIGINT NOT NULL COMMENT '地点用途关系主键ID，Snowflake',
  `supplier_site_id` BIGINT NOT NULL COMMENT '供应商地点ID（scm_supplier_site.id）',
  `usage_code` VARCHAR(32) NOT NULL COMMENT '用途编码：OFFICE/PRODUCTION/WAREHOUSE/SHIPPING/SERVICE/OTHER',
  `is_primary` TINYINT NOT NULL DEFAULT 0 COMMENT '是否主要用途地点：0否，1是',
  `is_current` TINYINT NOT NULL DEFAULT 1 COMMENT '当前有效标记：1当前有效，0历史失效',
  `effective_at` DATETIME(3) NOT NULL COMMENT '生效时间',
  `expire_at` DATETIME(3) DEFAULT NULL COMMENT '失效时间，当前有效为空',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `current_site_usage_key` VARCHAR(64)
    GENERATED ALWAYS AS (
      CASE
        WHEN `is_current` = 1 THEN CONCAT(`supplier_site_id`, ':', `usage_code`)
        ELSE NULL
      END
    ) STORED COMMENT '当前有效用途组合唯一辅助字段（非业务字段）',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_site_usage_current` (`current_site_usage_key`),
  KEY `idx_site_usage_site_current` (`supplier_site_id`, `is_current`, `usage_code`),
  KEY `idx_site_usage_code_current` (`usage_code`, `is_current`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商地点用途关系';

-- ---------- 3) 供应商地点版本快照 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_site_version` (
  `id` BIGINT NOT NULL COMMENT '地点版本主键ID，Snowflake',
  `supplier_site_id` BIGINT NOT NULL COMMENT '供应商地点ID（scm_supplier_site.id）',
  `version_no` INT NOT NULL COMMENT '版本序号',
  `change_reason` VARCHAR(500) DEFAULT NULL COMMENT '变更原因',
  `site_snapshot` JSON NOT NULL COMMENT '地点完整快照（含当次有效用途）',
  `snapshot_schema_version` INT NOT NULL DEFAULT 1 COMMENT '快照结构版本',
  `snapshot_digest` CHAR(64) NOT NULL COMMENT '快照 SHA-256 摘要',
  `effective_at` DATETIME(3) NOT NULL COMMENT '生效时间',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_supplier_site_version` (`supplier_site_id`, `version_no`),
  KEY `idx_site_version_effective` (`supplier_site_id`, `effective_at`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商地点版本快照';
