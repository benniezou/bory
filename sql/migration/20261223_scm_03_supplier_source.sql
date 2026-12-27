-- ============================================================================
-- 20261223_scm_03_supplier_source.sql
-- BORY SCM G03 生产来源主体及生产地点域 DDL（5 张表）
--   1) scm_supplier_source             生产来源主体
--   2) scm_supplier_source_version     生产来源主体版本快照
--   3) scm_supplier_source_rel         供应商与生产来源关系（保留版本历史）
--   4) scm_supplier_source_site        实际生产地点
--   5) scm_supplier_source_site_version 生产地点版本快照
--
-- 口径依据：
--   - SCM-00.13.12.9.7.12.3 G01～G06 逐表字段最终审计
--   - SCM-00.13.12.9.7.10.1 索引与并发唯一性约束审计
--   - SCM-00.13.12.9.7.12.3 F03：生产来源关系补充关系版本号与历史版本
--   - MySQL 8.x/9.x、InnoDB、utf8mb4、utf8mb4_0900_ai_ci，不使用物理外键
--   - 主键 BIGINT Snowflake（应用生成），不使用自增；JSON 输出统一字符串
--   - 生产来源主体可被多个供应商共享；生产地点独立于供应商地点与 BORY 企业地点
--   - 同一供应商同一来源同一关系类型仅允许一条当前关系，历史版本通过 version_no 保留
--   - 幂等：CREATE TABLE IF NOT EXISTS；重复执行跳过已存在表
--
-- 回滚（确认无业务数据后手工执行）：
--   DROP TABLE IF EXISTS scm_supplier_source_site_version;
--   DROP TABLE IF EXISTS scm_supplier_source_site;
--   DROP TABLE IF EXISTS scm_supplier_source_rel;
--   DROP TABLE IF EXISTS scm_supplier_source_version;
--   DROP TABLE IF EXISTS scm_supplier_source;
-- ============================================================================
SET NAMES utf8mb4;

-- ---------- 1) 生产来源主体 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_source` (
  `id` BIGINT NOT NULL COMMENT '生产来源主体主键ID，Snowflake',
  `source_code` VARCHAR(48) NOT NULL COMMENT '来源主体编码，后端统一生成，永久唯一',
  `source_name` VARCHAR(200) NOT NULL COMMENT '来源主体名称',
  `source_type` VARCHAR(32) NOT NULL COMMENT '来源类型：SUPPLIER_SELF/THIRD_PARTY_MANUFACTURER/AUTHORIZED_MANUFACTURER/OTHER',
  `registration_country_code` CHAR(2) DEFAULT NULL COMMENT '注册国家/地区代码',
  `registration_no_hash` CHAR(64) DEFAULT NULL COMMENT '注册编号 HMAC-SHA256 摘要',
  `registration_no_encrypted` VARCHAR(512) DEFAULT NULL COMMENT '注册编号密文',
  `legal_representative` VARCHAR(100) DEFAULT NULL COMMENT '法定代表人',
  `registered_address` VARCHAR(500) DEFAULT NULL COMMENT '注册地址',
  `verification_status` VARCHAR(24) NOT NULL DEFAULT 'UNVERIFIED'
    COMMENT '验证状态：UNVERIFIED/PENDING/VERIFIED/REJECTED',
  `cooperation_status` VARCHAR(24) NOT NULL DEFAULT 'PENDING'
    COMMENT '合作状态：PENDING/ACTIVE/SUSPENDED/TERMINATED',
  `current_version_id` BIGINT DEFAULT NULL COMMENT '当前版本ID（scm_supplier_source_version.id）',
  `version` INT NOT NULL DEFAULT 1 COMMENT '当前业务版本号（乐观锁）',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_source_code` (`source_code`),
  KEY `idx_source_name` (`source_name`),
  KEY `idx_source_status` (`cooperation_status`, `source_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM生产来源主体';

-- ---------- 2) 生产来源主体版本快照 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_source_version` (
  `id` BIGINT NOT NULL COMMENT '来源版本主键ID，Snowflake',
  `source_id` BIGINT NOT NULL COMMENT '生产来源主体ID（scm_supplier_source.id）',
  `version_no` INT NOT NULL COMMENT '版本序号',
  `source_snapshot` JSON NOT NULL COMMENT '生产来源主体完整快照（不包含注册编号明文/密文/摘要）',
  `snapshot_schema_version` INT NOT NULL DEFAULT 1 COMMENT '快照结构版本',
  `snapshot_digest` CHAR(64) NOT NULL COMMENT '快照 SHA-256 摘要',
  `change_reason` VARCHAR(500) DEFAULT NULL COMMENT '变更原因',
  `effective_at` DATETIME(3) NOT NULL COMMENT '生效时间',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_source_version` (`source_id`, `version_no`),
  KEY `idx_source_version_effective` (`source_id`, `effective_at`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM生产来源主体版本快照';

-- ---------- 3) 供应商与生产来源关系 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_source_rel` (
  `id` BIGINT NOT NULL COMMENT '生产来源关系主键ID，Snowflake；每次变更生成新版本行',
  `supplier_id` BIGINT NOT NULL COMMENT '供应商ID（scm_supplier.id）',
  `source_id` BIGINT NOT NULL COMMENT '生产来源主体ID（scm_supplier_source.id）',
  `relationship_type` VARCHAR(32) NOT NULL
    COMMENT '合作关系类型：SELF_MANUFACTURING/AUTHORIZED_DISTRIBUTION/CONTRACT_MANUFACTURING/PROCUREMENT_SOURCE/OTHER',
  `authorization_no` VARCHAR(128) DEFAULT NULL COMMENT '授权编号',
  `authorization_file_id` BIGINT DEFAULT NULL COMMENT '授权文件ID',
  `verification_status` VARCHAR(24) NOT NULL DEFAULT 'UNVERIFIED'
    COMMENT '验证状态：UNVERIFIED/PENDING/VERIFIED/REJECTED',
  `relationship_status` VARCHAR(24) NOT NULL DEFAULT 'PENDING'
    COMMENT '关系状态：PENDING/ACTIVE/SUSPENDED/TERMINATED/EXPIRED',
  `effective_at` DATETIME(3) NOT NULL COMMENT '生效时间',
  `expire_at` DATETIME(3) DEFAULT NULL COMMENT '失效时间',
  `is_current` TINYINT NOT NULL DEFAULT 1 COMMENT '当前有效标记：1当前有效，0历史失效',
  `version_no` INT NOT NULL DEFAULT 1 COMMENT '关系版本号（同一供应商+来源+关系类型递增）',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `current_source_rel_key` VARCHAR(128)
    GENERATED ALWAYS AS (
      CASE
        WHEN `is_current` = 1 THEN CONCAT(`supplier_id`, ':', `source_id`, ':', `relationship_type`)
        ELSE NULL
      END
    ) STORED COMMENT '当前有效关系组合唯一辅助字段（非业务字段）',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_source_rel_current` (`current_source_rel_key`),
  UNIQUE KEY `uk_source_rel_version` (`supplier_id`, `source_id`, `relationship_type`, `version_no`),
  KEY `idx_source_rel_supplier` (`supplier_id`, `relationship_status`),
  KEY `idx_source_rel_source` (`source_id`, `relationship_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商与生产来源关系';

-- ---------- 4) 实际生产地点 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_source_site` (
  `id` BIGINT NOT NULL COMMENT '生产地点主键ID，Snowflake',
  `source_id` BIGINT NOT NULL COMMENT '生产来源主体ID（scm_supplier_source.id）',
  `source_site_code` VARCHAR(48) NOT NULL COMMENT '生产地点编码，后端统一生成，来源主体内唯一',
  `source_site_name` VARCHAR(128) NOT NULL COMMENT '生产地点名称',
  `country_code` CHAR(2) DEFAULT NULL COMMENT '国家/地区代码',
  `province` VARCHAR(100) DEFAULT NULL COMMENT '省/州',
  `city` VARCHAR(100) DEFAULT NULL COMMENT '城市',
  `address` VARCHAR(500) DEFAULT NULL COMMENT '详细地址',
  `production_scope` VARCHAR(1000) DEFAULT NULL COMMENT '生产范围',
  `verification_status` VARCHAR(24) NOT NULL DEFAULT 'UNVERIFIED'
    COMMENT '验证状态：UNVERIFIED/PENDING/VERIFIED/REJECTED',
  `site_status` VARCHAR(24) NOT NULL DEFAULT 'DRAFT'
    COMMENT '生产地点状态：DRAFT/PENDING_REVIEW/ACTIVE/SUSPENDED/CLOSED',
  `current_version_id` BIGINT DEFAULT NULL COMMENT '当前版本ID（scm_supplier_source_site_version.id）',
  `version` INT NOT NULL DEFAULT 1 COMMENT '当前业务版本号（乐观锁）',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_source_site_code` (`source_id`, `source_site_code`),
  KEY `idx_source_site_status` (`source_id`, `site_status`),
  KEY `idx_source_site_name` (`source_id`, `source_site_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM实际生产地点';

-- ---------- 5) 生产地点版本快照 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_source_site_version` (
  `id` BIGINT NOT NULL COMMENT '生产地点版本主键ID，Snowflake',
  `source_site_id` BIGINT NOT NULL COMMENT '生产地点ID（scm_supplier_source_site.id）',
  `version_no` INT NOT NULL COMMENT '版本序号',
  `site_snapshot` JSON NOT NULL COMMENT '生产地点完整快照',
  `snapshot_schema_version` INT NOT NULL DEFAULT 1 COMMENT '快照结构版本',
  `snapshot_digest` CHAR(64) NOT NULL COMMENT '快照 SHA-256 摘要',
  `change_reason` VARCHAR(500) DEFAULT NULL COMMENT '变更原因',
  `effective_at` DATETIME(3) NOT NULL COMMENT '生效时间',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_source_site_version` (`source_site_id`, `version_no`),
  KEY `idx_source_site_version_effective` (`source_site_id`, `effective_at`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM生产地点版本快照';
