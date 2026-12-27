-- ============================================================================
-- 20261223_scm_01_supplier_master.sql
-- BORY SCM G01 供应商基础域 DDL（8 张表）
--   1) scm_supplier                       供应商主档
--   2) scm_supplier_profile_version       供应商档案版本
--   3) scm_supplier_category              供应商分类字典
--   4) scm_supplier_category_rel          供应商分类关系
--   5) scm_supplier_contact               供应商联系人
--   6) scm_supplier_contact_version       供应商联系人版本（G01 审计 F01 补充）
--   7) scm_supplier_contact_type          联系人职责字典
--   8) scm_supplier_contact_type_rel      联系人职责关系
--
-- 口径依据：
--   - SCM-00.13.12.9.7.12.3 G01～G06 逐表字段最终审计
--   - SCM-00.13.12.9.7.10.1 G01～G06 索引与并发唯一性约束审计
--   - MySQL 8.x/9.x、InnoDB、utf8mb4、utf8mb4_0900_ai_ci，不使用物理外键
--   - 主键 BIGINT Snowflake（应用生成），不使用自增；JSON 输出统一字符串
--   - 单一公司，不增加 company_id / tenant_id
--   - 与现有 legacy supplier 表并存，不修改 legacy supplier* 表
--   - 幂等：CREATE TABLE IF NOT EXISTS；重复执行跳过已存在表
--
-- 回滚（确认无业务数据后手工执行）：
--   DROP TABLE IF EXISTS scm_supplier_contact_type_rel;
--   DROP TABLE IF EXISTS scm_supplier_contact_type;
--   DROP TABLE IF EXISTS scm_supplier_contact_version;
--   DROP TABLE IF EXISTS scm_supplier_contact;
--   DROP TABLE IF EXISTS scm_supplier_category_rel;
--   DROP TABLE IF EXISTS scm_supplier_category;
--   DROP TABLE IF EXISTS scm_supplier_profile_version;
--   DROP TABLE IF EXISTS scm_supplier;
-- ============================================================================
SET NAMES utf8mb4;

-- ---------- 1) 供应商主档 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier` (
  `id` BIGINT NOT NULL COMMENT '供应商主键ID，Snowflake',
  `supplier_code` VARCHAR(48) NOT NULL COMMENT '供应商编码，后端统一生成，永久唯一',
  `supplier_name` VARCHAR(200) NOT NULL COMMENT '供应商名称',
  `supplier_name_en` VARCHAR(200) DEFAULT NULL COMMENT '供应商英文名称',
  `supplier_short_name` VARCHAR(100) DEFAULT NULL COMMENT '供应商简称',
  `registration_country_code` CHAR(2) DEFAULT NULL COMMENT '注册国家/地区代码',
  `registration_type` VARCHAR(32) DEFAULT NULL COMMENT '注册证件类型',
  `registration_no_encrypted` VARCHAR(512) DEFAULT NULL COMMENT '注册编号密文',
  `registration_no_hash` CHAR(64) DEFAULT NULL COMMENT '注册编号 HMAC-SHA256 摘要',
  `legal_representative` VARCHAR(100) DEFAULT NULL COMMENT '法定代表人',
  `registered_address` VARCHAR(500) DEFAULT NULL COMMENT '注册地址',
  `business_address` VARCHAR(500) DEFAULT NULL COMMENT '经营地址',
  `establishment_date` DATE DEFAULT NULL COMMENT '成立日期',
  `registered_capital` DECIMAL(20,6) DEFAULT NULL COMMENT '注册资本',
  `registered_capital_currency` CHAR(3) DEFAULT NULL COMMENT '注册资本币种',
  `business_scope` TEXT DEFAULT NULL COMMENT '经营范围',
  `admission_status` VARCHAR(24) NOT NULL DEFAULT 'DRAFT'
    COMMENT '准入状态：DRAFT/SUBMITTED/UNDER_REVIEW/RETURNED/APPROVED/REJECTED/WITHDRAWN/CANCELLED',
  `cooperation_status` VARCHAR(24) NOT NULL DEFAULT 'NOT_STARTED'
    COMMENT '合作状态：NOT_STARTED/ACTIVE/SUSPENDED/TERMINATED',
  `risk_level` VARCHAR(24) NOT NULL DEFAULT 'LOW'
    COMMENT '风险等级：LOW/MEDIUM/HIGH/CRITICAL',
  `management_level_code` VARCHAR(24) NOT NULL DEFAULT 'NORMAL'
    COMMENT '管理等级：STRATEGIC/KEY/NORMAL',
  `management_level_change_id` BIGINT DEFAULT NULL COMMENT '最近一次管理等级变更ID',
  `management_level_updated_at` DATETIME(3) DEFAULT NULL COMMENT '管理等级更新时间',
  `current_profile_version_id` BIGINT DEFAULT NULL COMMENT '当前档案版本ID（scm_supplier_profile_version.id）',
  `profile_version` INT NOT NULL DEFAULT 1 COMMENT '当前档案业务版本号',
  `supplier_status` VARCHAR(24) NOT NULL DEFAULT 'DRAFT' COMMENT '综合状态缓存（仅展示，不作为独立状态权威）',
  `remark` VARCHAR(1000) DEFAULT NULL COMMENT '备注',
  `created_by` BIGINT NOT NULL COMMENT '创建人用户ID',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_by` BIGINT DEFAULT NULL COMMENT '修改人用户ID',
  `updated_at` DATETIME(3) DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除标志：0正常，1已清理（不表示终止合作）',
  `active_registration_key` VARCHAR(160)
    GENERATED ALWAYS AS (
      CASE
        WHEN `deleted` = 0
         AND `registration_country_code` IS NOT NULL
         AND `registration_type` IS NOT NULL
         AND `registration_no_hash` IS NOT NULL
        THEN CONCAT(`registration_country_code`, '|', `registration_type`, '|', `registration_no_hash`)
        ELSE NULL
      END
    ) STORED COMMENT '有效注册编号组合唯一辅助字段（非业务字段）',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_supplier_code` (`supplier_code`),
  UNIQUE KEY `uk_supplier_registration` (`active_registration_key`),
  KEY `idx_supplier_name` (`supplier_name`),
  KEY `idx_supplier_admission_status` (`admission_status`, `created_at`),
  KEY `idx_supplier_cooperation_status` (`cooperation_status`, `updated_at`),
  KEY `idx_supplier_risk` (`risk_level`, `cooperation_status`),
  KEY `idx_supplier_management` (`management_level_code`, `cooperation_status`),
  KEY `idx_supplier_profile_version` (`current_profile_version_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商主档';

-- ---------- 2) 供应商档案版本 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_profile_version` (
  `id` BIGINT NOT NULL COMMENT '档案版本主键ID，Snowflake',
  `supplier_id` BIGINT NOT NULL COMMENT '供应商ID（scm_supplier.id）',
  `version_no` INT NOT NULL COMMENT '版本序号',
  `change_id` BIGINT DEFAULT NULL COMMENT '来源变更申请ID',
  `snapshot_schema_version` INT NOT NULL DEFAULT 1 COMMENT '快照结构版本',
  `profile_snapshot` JSON NOT NULL COMMENT '完整档案快照',
  `snapshot_digest` CHAR(64) NOT NULL COMMENT '快照 SHA-256 摘要',
  `change_reason` VARCHAR(500) DEFAULT NULL COMMENT '变更原因',
  `effective_at` DATETIME(3) NOT NULL COMMENT '生效时间',
  `created_by` BIGINT NOT NULL COMMENT '创建人用户ID',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_supplier_profile_version` (`supplier_id`, `version_no`),
  KEY `idx_profile_supplier_created` (`supplier_id`, `created_at`),
  KEY `idx_profile_effective` (`supplier_id`, `effective_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商档案版本';

-- ---------- 3) 供应商分类字典 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_category` (
  `id` BIGINT NOT NULL COMMENT '分类主键ID，Snowflake',
  `category_code` VARCHAR(48) NOT NULL COMMENT '分类编码',
  `category_name` VARCHAR(100) NOT NULL COMMENT '分类名称',
  `category_dimension` VARCHAR(24) NOT NULL COMMENT '分类维度：SUBJECT_NATURE/BUSINESS_SCOPE',
  `parent_id` BIGINT DEFAULT NULL COMMENT '上级分类ID（scm_supplier_category.id）',
  `description` VARCHAR(500) DEFAULT NULL COMMENT '分类说明',
  `sort_order` INT NOT NULL DEFAULT 0 COMMENT '排序',
  `status` VARCHAR(24) NOT NULL DEFAULT 'ACTIVE' COMMENT '状态：ACTIVE/INACTIVE',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_category_code` (`category_dimension`, `category_code`),
  KEY `idx_category_status` (`category_dimension`, `status`, `sort_order`),
  KEY `idx_category_parent` (`parent_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商分类字典';

-- ---------- 4) 供应商分类关系 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_category_rel` (
  `id` BIGINT NOT NULL COMMENT '分类关系主键ID，Snowflake',
  `supplier_id` BIGINT NOT NULL COMMENT '供应商ID（scm_supplier.id）',
  `category_id` BIGINT NOT NULL COMMENT '分类ID（scm_supplier_category.id）',
  `category_dimension` VARCHAR(24) NOT NULL COMMENT '分类维度（服务层校验与分类主档一致）',
  `is_primary` TINYINT NOT NULL DEFAULT 0 COMMENT '是否主要分类：0否，1是',
  `is_current` TINYINT NOT NULL DEFAULT 1 COMMENT '是否当前有效：0否，1是',
  `effective_at` DATETIME(3) NOT NULL COMMENT '生效时间',
  `expire_at` DATETIME(3) DEFAULT NULL COMMENT '失效时间',
  `created_by` BIGINT NOT NULL COMMENT '创建人用户ID',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `current_category_rel_key` VARCHAR(64)
    GENERATED ALWAYS AS (
      CASE
        WHEN `is_current` = 1 THEN CONCAT(`supplier_id`, ':', `category_id`)
        ELSE NULL
      END
    ) STORED COMMENT '当前有效分类关系唯一辅助字段（非业务字段）',
  `primary_category_supplier_id` BIGINT
    GENERATED ALWAYS AS (
      CASE
        WHEN `is_current` = 1 AND `is_primary` = 1 THEN `supplier_id`
        ELSE NULL
      END
    ) STORED COMMENT '各维度当前主要分类唯一辅助字段（非业务字段）',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_supplier_category_current` (`current_category_rel_key`),
  UNIQUE KEY `uk_supplier_primary_category` (`category_dimension`, `primary_category_supplier_id`),
  KEY `idx_category_rel_supplier` (`supplier_id`, `is_current`, `category_dimension`),
  KEY `idx_category_rel_category` (`category_id`, `is_current`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商分类关系';

-- ---------- 5) 供应商联系人 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_contact` (
  `id` BIGINT NOT NULL COMMENT '联系人主键ID，Snowflake',
  `supplier_id` BIGINT NOT NULL COMMENT '供应商ID（scm_supplier.id）',
  `contact_code` VARCHAR(48) NOT NULL COMMENT '联系人编码，后端统一生成',
  `contact_name` VARCHAR(100) NOT NULL COMMENT '姓名',
  `contact_name_en` VARCHAR(100) DEFAULT NULL COMMENT '英文姓名',
  `gender_code` VARCHAR(16) DEFAULT NULL COMMENT '性别编码',
  `mobile` VARCHAR(40) DEFAULT NULL COMMENT '手机号码',
  `telephone` VARCHAR(40) DEFAULT NULL COMMENT '固定电话',
  `email` VARCHAR(254) DEFAULT NULL COMMENT '邮箱',
  `position_name` VARCHAR(100) DEFAULT NULL COMMENT '职务',
  `department_name` VARCHAR(100) DEFAULT NULL COMMENT '部门',
  `preferred_language` VARCHAR(16) DEFAULT NULL COMMENT '首选语言',
  `is_active` TINYINT NOT NULL DEFAULT 1 COMMENT '是否有效：0否，1是',
  `effective_at` DATETIME(3) NOT NULL COMMENT '生效时间',
  `expire_at` DATETIME(3) DEFAULT NULL COMMENT '失效时间',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_supplier_contact_code` (`supplier_id`, `contact_code`),
  KEY `idx_contact_supplier` (`supplier_id`, `is_active`),
  KEY `idx_contact_name` (`supplier_id`, `contact_name`),
  KEY `idx_contact_mobile` (`mobile`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商联系人';

-- ---------- 6) 供应商联系人版本（F01：联系人历史快照） ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_contact_version` (
  `id` BIGINT NOT NULL COMMENT '联系人版本主键ID，Snowflake',
  `contact_id` BIGINT NOT NULL COMMENT '联系人ID（scm_supplier_contact.id）',
  `version_no` INT NOT NULL COMMENT '版本序号',
  `snapshot_schema_version` INT NOT NULL DEFAULT 1 COMMENT '快照结构版本',
  `contact_snapshot` JSON NOT NULL COMMENT '联系人完整快照（含职责关系）',
  `snapshot_digest` CHAR(64) NOT NULL COMMENT '快照 SHA-256 摘要',
  `change_reason` VARCHAR(500) DEFAULT NULL COMMENT '变更原因',
  `effective_at` DATETIME(3) NOT NULL COMMENT '生效时间',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_supplier_contact_version` (`contact_id`, `version_no`),
  KEY `idx_contact_version_created` (`contact_id`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商联系人版本';

-- ---------- 7) 联系人职责字典 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_contact_type` (
  `id` BIGINT NOT NULL COMMENT '职责主键ID，Snowflake',
  `type_code` VARCHAR(32) NOT NULL COMMENT '职责编码',
  `type_name` VARCHAR(100) NOT NULL COMMENT '职责名称',
  `description` VARCHAR(500) DEFAULT NULL COMMENT '描述',
  `sort_order` INT NOT NULL DEFAULT 0 COMMENT '排序',
  `status` VARCHAR(24) NOT NULL DEFAULT 'ACTIVE' COMMENT '状态：ACTIVE/INACTIVE',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_contact_type_code` (`type_code`),
  KEY `idx_contact_type_status` (`status`, `sort_order`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM联系人职责字典';

-- ---------- 8) 联系人职责关系 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_contact_type_rel` (
  `id` BIGINT NOT NULL COMMENT '联系人职责关系主键ID，Snowflake',
  `supplier_id` BIGINT NOT NULL COMMENT '供应商ID（服务层校验与联系人归属一致）',
  `contact_id` BIGINT NOT NULL COMMENT '联系人ID（scm_supplier_contact.id）',
  `contact_type_id` BIGINT NOT NULL COMMENT '职责ID（scm_supplier_contact_type.id）',
  `is_primary` TINYINT NOT NULL DEFAULT 0 COMMENT '是否主要联系人：0否，1是',
  `is_current` TINYINT NOT NULL DEFAULT 1 COMMENT '当前有效：0否，1是',
  `effective_at` DATETIME(3) NOT NULL COMMENT '生效时间',
  `expire_at` DATETIME(3) DEFAULT NULL COMMENT '失效时间',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `current_contact_type_rel_key` VARCHAR(64)
    GENERATED ALWAYS AS (
      CASE
        WHEN `is_current` = 1 THEN CONCAT(`contact_id`, ':', `contact_type_id`)
        ELSE NULL
      END
    ) STORED COMMENT '当前有效职责关系唯一辅助字段（非业务字段）',
  `primary_contact_type_key` VARCHAR(64)
    GENERATED ALWAYS AS (
      CASE
        WHEN `is_current` = 1 AND `is_primary` = 1 THEN CONCAT(`supplier_id`, ':', `contact_type_id`)
        ELSE NULL
      END
    ) STORED COMMENT '同一供应商同一职责当前主要联系人唯一辅助字段（非业务字段）',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_contact_type_rel_current` (`current_contact_type_rel_key`),
  UNIQUE KEY `uk_contact_primary_type` (`primary_contact_type_key`),
  KEY `idx_contact_rel_supplier` (`supplier_id`, `contact_type_id`, `is_current`),
  KEY `idx_contact_rel_contact` (`contact_id`, `is_current`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM联系人职责关系';
