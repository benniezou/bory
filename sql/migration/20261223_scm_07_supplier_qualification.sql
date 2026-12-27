-- ============================================================================
-- 20261223_scm_07_supplier_qualification.sql
-- BORY SCM G07 供应商资质管理域 DDL（7 张表）
--   1) scm_supplier_qualification_type        资质类型
--   2) scm_supplier_qualification_rule        资质规则（版本化）
--   3) scm_supplier_qualification_rule_scope  资质规则适用范围（发布时冻结）
--   4) scm_supplier_qualification             供应商资质档案主表
--   5) scm_supplier_qualification_scope       资质当前生效适用范围
--   6) scm_supplier_qualification_version     资质版本（快照、文件、审核状态）
--   7) scm_supplier_qualification_review      资质审核记录（只追加不覆盖）
--
-- 口径依据：
--   - SCM-00.13.12.9.7.12.4 G07-G09 逐表字段最终审计（G07 部分）
--   - SCM-00.13.12.9.6.2：资质版本不覆盖，审核只追加，当前版本指针切换仅在生效时
--   - MySQL 8.x/9.x、InnoDB、utf8mb4、utf8mb4_0900_ai_ci，不使用物理外键
--   - 主键 BIGINT Snowflake（应用生成），不使用自增
--   - 幂等：CREATE TABLE IF NOT EXISTS；重复执行跳过已存在表
--
-- 说明：
--   - qualification_scope 仅在版本生效时写入并替换当前生效范围；草稿/审核阶段的
--     适用范围保存在 qualification_version.qualification_snapshot 中。
--   - 含可空列的业务唯一组合由服务层事务校验并配合唯一索引兜底。
--
-- 回滚（确认无业务数据后手工执行）：
--   DROP TABLE IF EXISTS scm_supplier_qualification_review;
--   DROP TABLE IF EXISTS scm_supplier_qualification_version;
--   DROP TABLE IF EXISTS scm_supplier_qualification_scope;
--   DROP TABLE IF EXISTS scm_supplier_qualification;
--   DROP TABLE IF EXISTS scm_supplier_qualification_rule_scope;
--   DROP TABLE IF EXISTS scm_supplier_qualification_rule;
--   DROP TABLE IF EXISTS scm_supplier_qualification_type;
-- ============================================================================
SET NAMES utf8mb4;

-- ---------- 1) 资质类型 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_qualification_type` (
  `id` BIGINT NOT NULL COMMENT '资质类型主键ID，Snowflake',
  `qualification_type_code` VARCHAR(48) NOT NULL COMMENT '资质类型编码，唯一',
  `qualification_type_name` VARCHAR(128) NOT NULL COMMENT '资质类型名称',
  `qualification_category` VARCHAR(32) NOT NULL COMMENT '资质分类：BUSINESS_LICENSE/TAX/QUALITY_SYSTEM/ENVIRONMENT/SAFETY/PRODUCTION/INDUSTRY/AUTHORIZATION/OTHER',
  `owner_type` VARCHAR(24) NOT NULL COMMENT '归属主体类型：SUPPLIER/SOURCE/SOURCE_SITE',
  `description` VARCHAR(1000) DEFAULT NULL COMMENT '说明',
  `required_review` TINYINT NOT NULL DEFAULT 1 COMMENT '是否必须审核：0否 1是',
  `expiry_required` TINYINT NOT NULL DEFAULT 0 COMMENT '是否必填有效期：0否 1是',
  `default_warning_days` INT NOT NULL DEFAULT 30 COMMENT '默认预警天数',
  `default_expiry_action` VARCHAR(32) NOT NULL DEFAULT 'WARNING_ONLY'
    COMMENT '默认到期动作：WARNING_ONLY/BLOCK_NEW_QUALIFICATION/SUSPEND_RELATED_SUPPLY/REQUIRE_REVIEW',
  `status` VARCHAR(24) NOT NULL DEFAULT 'ACTIVE' COMMENT '状态：ACTIVE/INACTIVE',
  `sort_order` INT NOT NULL DEFAULT 0 COMMENT '排序号',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) DEFAULT NULL COMMENT '修改时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_qualification_type_code` (`qualification_type_code`),
  KEY `idx_qualification_type_status` (`status`, `sort_order`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商资质类型';

-- ---------- 2) 资质规则 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_qualification_rule` (
  `id` BIGINT NOT NULL COMMENT '资质规则主键ID，Snowflake',
  `rule_code` VARCHAR(48) NOT NULL COMMENT '规则编码',
  `rule_name` VARCHAR(128) NOT NULL COMMENT '规则名称',
  `version_no` INT NOT NULL DEFAULT 1 COMMENT '规则版本号（同一编码自增）',
  `rule_status` VARCHAR(24) NOT NULL DEFAULT 'DRAFT' COMMENT '规则状态：DRAFT/ACTIVE/INACTIVE',
  `effective_at` DATETIME(3) NOT NULL COMMENT '生效时间',
  `expire_at` DATETIME(3) DEFAULT NULL COMMENT '失效时间',
  `priority` INT NOT NULL DEFAULT 0 COMMENT '优先级',
  `description` VARCHAR(1000) DEFAULT NULL COMMENT '说明',
  `created_by` BIGINT NOT NULL COMMENT '创建人ID（系统用户ID）',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_qualification_rule_version` (`rule_code`, `version_no`),
  KEY `idx_qualification_rule_status` (`rule_status`, `effective_at`, `expire_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商资质规则';

-- ---------- 3) 资质规则适用范围 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_qualification_rule_scope` (
  `id` BIGINT NOT NULL COMMENT '规则适用范围主键ID，Snowflake',
  `rule_id` BIGINT NOT NULL COMMENT '资质规则ID（scm_supplier_qualification_rule.id）',
  `category_dimension` VARCHAR(24) DEFAULT NULL COMMENT '分类维度：SUBJECT_NATURE/BUSINESS_SCOPE',
  `category_id` BIGINT DEFAULT NULL COMMENT '分类ID',
  `business_scope_code` VARCHAR(48) DEFAULT NULL COMMENT '经营范围编码',
  `material_category_id` BIGINT DEFAULT NULL COMMENT '物料分类ID',
  `risk_level` VARCHAR(24) DEFAULT NULL COMMENT '风险等级：LOW/MEDIUM/HIGH/CRITICAL',
  `qualification_type_id` BIGINT NOT NULL COMMENT '资质类型ID（scm_supplier_qualification_type.id）',
  `owner_type` VARCHAR(24) NOT NULL COMMENT '归属主体类型：SUPPLIER/SOURCE/SOURCE_SITE',
  `required_flag` TINYINT NOT NULL DEFAULT 1 COMMENT '是否必需：0否 1是',
  `warning_days` INT NOT NULL DEFAULT 30 COMMENT '预警天数',
  `expiry_action` VARCHAR(32) NOT NULL DEFAULT 'WARNING_ONLY' COMMENT '到期动作',
  `is_exclude` TINYINT NOT NULL DEFAULT 0 COMMENT '是否排除项：0否 1是',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_qualification_rule_scope` (
    `rule_id`, `category_dimension`, `category_id`, `business_scope_code`,
    `material_category_id`, `risk_level`, `qualification_type_id`, `owner_type`,
    `required_flag`, `expiry_action`, `is_exclude`
  ),
  KEY `idx_qualification_rule_scope_lookup` (`qualification_type_id`, `owner_type`, `rule_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商资质规则适用范围';

-- ---------- 4) 供应商资质档案 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_qualification` (
  `id` BIGINT NOT NULL COMMENT '资质档案主键ID，Snowflake',
  `qualification_code` VARCHAR(48) NOT NULL COMMENT '资质档案编码，后端统一生成，全局唯一',
  `owner_type` VARCHAR(24) NOT NULL COMMENT '归属主体类型：SUPPLIER/SOURCE/SOURCE_SITE',
  `owner_id` BIGINT NOT NULL COMMENT '归属主体ID',
  `qualification_type_id` BIGINT NOT NULL COMMENT '资质类型ID（scm_supplier_qualification_type.id）',
  `qualification_name` VARCHAR(200) NOT NULL COMMENT '资质名称',
  `certificate_no` VARCHAR(128) DEFAULT NULL COMMENT '当前生效版本证书编号快照',
  `issuing_authority` VARCHAR(200) DEFAULT NULL COMMENT '当前生效版本发证机构快照',
  `issue_date` DATE DEFAULT NULL COMMENT '当前生效版本发证日期快照',
  `first_submit_at` DATETIME(3) DEFAULT NULL COMMENT '首次提交审核时间',
  `current_version_id` BIGINT DEFAULT NULL COMMENT '当前有效版本ID（scm_supplier_qualification_version.id）',
  `qualification_status` VARCHAR(24) NOT NULL DEFAULT 'PENDING'
    COMMENT '资质状态：PENDING/ACTIVE/EXPIRED/SUSPENDED/REVOKED/CLOSED',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) DEFAULT NULL COMMENT '修改时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_qualification_code` (`qualification_code`),
  KEY `idx_qualification_owner` (`owner_type`, `owner_id`, `qualification_status`),
  KEY `idx_qualification_type` (`qualification_type_id`, `qualification_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商资质档案';

-- ---------- 5) 资质当前生效适用范围 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_qualification_scope` (
  `id` BIGINT NOT NULL COMMENT '资质适用范围主键ID，Snowflake',
  `qualification_id` BIGINT NOT NULL COMMENT '资质档案ID（scm_supplier_qualification.id）',
  `scope_type` VARCHAR(32) NOT NULL COMMENT '范围类型：ALL/MATERIAL/MATERIAL_CATEGORY/SOURCE_SITE/SUPPLY_SCOPE',
  `material_category_id` BIGINT DEFAULT NULL COMMENT '物料分类ID',
  `material_id` BIGINT DEFAULT NULL COMMENT '物料ID',
  `business_scope_code` VARCHAR(48) DEFAULT NULL COMMENT '经营范围编码',
  `source_site_id` BIGINT DEFAULT NULL COMMENT '来源场地ID',
  `scope_status` VARCHAR(24) NOT NULL DEFAULT 'ACTIVE' COMMENT '范围状态：ACTIVE/INACTIVE',
  `effective_at` DATETIME(3) NOT NULL COMMENT '生效时间',
  `expire_at` DATETIME(3) DEFAULT NULL COMMENT '失效时间',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_qualification_scope` (
    `qualification_id`, `scope_type`, `material_category_id`, `material_id`,
    `business_scope_code`, `source_site_id`
  ),
  KEY `idx_qualification_scope_lookup` (`qualification_id`, `scope_status`, `scope_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商资质当前生效适用范围';

-- ---------- 6) 资质版本 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_qualification_version` (
  `id` BIGINT NOT NULL COMMENT '资质版本主键ID，Snowflake',
  `qualification_id` BIGINT NOT NULL COMMENT '资质档案ID（scm_supplier_qualification.id）',
  `version_no` INT NOT NULL COMMENT '资质版本号（从1开始，不覆盖旧版本）',
  `certificate_no` VARCHAR(128) DEFAULT NULL COMMENT '证书编号',
  `issuing_authority` VARCHAR(200) DEFAULT NULL COMMENT '发证机构',
  `issue_date` DATE DEFAULT NULL COMMENT '发证日期',
  `effective_date` DATE DEFAULT NULL COMMENT '生效日期',
  `expire_date` DATE DEFAULT NULL COMMENT '有效期截止日期',
  `file_id` BIGINT NOT NULL COMMENT '证据文件ID（BORY 统一文件ID）',
  `qualification_snapshot` JSON NOT NULL COMMENT '资质版本快照（含适用范围）',
  `snapshot_schema_version` INT NOT NULL DEFAULT 1 COMMENT '快照结构版本',
  `snapshot_digest` CHAR(64) NOT NULL COMMENT '快照摘要（SHA-256 十六进制）',
  `review_status` VARCHAR(24) NOT NULL DEFAULT 'DRAFT'
    COMMENT '审核状态：DRAFT/SUBMITTED/UNDER_REVIEW/APPROVED/REJECTED/RETURNED',
  `version_status` VARCHAR(24) NOT NULL DEFAULT 'PENDING'
    COMMENT '版本状态：PENDING/ACTIVE/SUPERSEDED/EXPIRED/REVOKED',
  `submitted_at` DATETIME(3) DEFAULT NULL COMMENT '提交审核时间',
  `effective_at` DATETIME(3) DEFAULT NULL COMMENT '版本生效时间',
  `created_by` BIGINT NOT NULL COMMENT '创建人ID（系统用户ID）',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_qualification_version` (`qualification_id`, `version_no`),
  KEY `idx_qualification_version_status` (`qualification_id`, `version_status`, `review_status`),
  KEY `idx_qualification_version_expire` (`version_status`, `expire_date`),
  KEY `idx_qualification_version_file` (`file_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商资质版本';

-- ---------- 7) 资质审核记录 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_qualification_review` (
  `id` BIGINT NOT NULL COMMENT '资质审核记录主键ID，Snowflake',
  `qualification_id` BIGINT NOT NULL COMMENT '资质档案ID（scm_supplier_qualification.id）',
  `qualification_version_id` BIGINT NOT NULL COMMENT '资质版本ID（scm_supplier_qualification_version.id）',
  `review_round` INT NOT NULL COMMENT '审核轮次（同一版本从1递增）',
  `reviewer_id` BIGINT NOT NULL COMMENT '审核人ID（系统用户ID）',
  `review_result` VARCHAR(24) NOT NULL COMMENT '审核结果：APPROVED/REJECTED/RETURNED',
  `review_comment` VARCHAR(1000) DEFAULT NULL COMMENT '审核意见',
  `rejected_reason` VARCHAR(1000) DEFAULT NULL COMMENT '驳回原因',
  `reviewed_at` DATETIME(3) NOT NULL COMMENT '审核时间',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_qualification_review_round` (`qualification_version_id`, `review_round`),
  KEY `idx_qualification_review_result` (`review_result`, `created_at`),
  KEY `idx_qualification_reviewer` (`reviewer_id`, `reviewed_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商资质审核记录';
