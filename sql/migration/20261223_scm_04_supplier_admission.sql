-- ============================================================================
-- 20261223_scm_04_supplier_admission.sql
-- BORY SCM G04 供应商准入域 DDL（5 张表）
--   1) scm_supplier_admission              供应商准入申请
--   2) scm_supplier_admission_rule         准入规则（按 rule_code + version_no 多版本）
--   3) scm_supplier_admission_rule_scope   准入规则适用范围
--   4) scm_supplier_admission_rule_step    准入审核环节（最多两级）
--   5) scm_supplier_admission_review       准入审核记录（只追加不覆盖）
--
-- 口径依据：
--   - SCM-00.13.12.9.7.12.3 G04 逐表字段最终审计（第 16～20 张表）
--   - SCM-00.13.12.9.7.10.1 索引与并发唯一性约束审计
--   - SCM-00.13.12.9.7.12.3 F04：首次提交冻结完整规则快照到 rule_snapshot
--   - MySQL 8.x/9.x、InnoDB、utf8mb4、utf8mb4_0900_ai_ci，不使用物理外键
--   - 主键 BIGINT Snowflake（应用生成），不使用自增；JSON 输出统一字符串
--   - 准入申请允许尚未建档；门户提交身份由服务端认证上下文取得，不信任请求体
--   - 审核记录按 admission_id + step_no + review_round 唯一，退回重提开启新轮次
--   - 幂等：CREATE TABLE IF NOT EXISTS；重复执行跳过已存在表
--
-- 回滚（确认无业务数据后手工执行）：
--   DROP TABLE IF EXISTS scm_supplier_admission_review;
--   DROP TABLE IF EXISTS scm_supplier_admission_rule_step;
--   DROP TABLE IF EXISTS scm_supplier_admission_rule_scope;
--   DROP TABLE IF EXISTS scm_supplier_admission_rule;
--   DROP TABLE IF EXISTS scm_supplier_admission;
-- ============================================================================
SET NAMES utf8mb4;

-- ---------- 1) 供应商准入申请 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_admission` (
  `id` BIGINT NOT NULL COMMENT '准入申请主键ID，Snowflake',
  `admission_code` VARCHAR(48) NOT NULL COMMENT '准入申请编号，后端统一生成，永久唯一',
  `supplier_id` BIGINT DEFAULT NULL COMMENT '申请关联的已有供应商ID（scm_supplier.id，可空）',
  `applicant_type` VARCHAR(24) NOT NULL COMMENT '申请人类型：INTERNAL/PORTAL',
  `applicant_id` VARCHAR(128) DEFAULT NULL COMMENT '申请人内部/外部标识',
  `applicant_supplier_id` BIGINT DEFAULT NULL COMMENT '门户申请人所属供应商ID（服务端认证上下文取得）',
  `proposed_supplier_name` VARCHAR(200) NOT NULL COMMENT '申请企业名称',
  `proposed_supplier_data` JSON NOT NULL COMMENT '申请资料快照（注册编号仅保存密文与摘要）',
  `admission_status` VARCHAR(24) NOT NULL DEFAULT 'DRAFT'
    COMMENT '准入状态：DRAFT/SUBMITTED/UNDER_REVIEW/RETURNED/APPROVED/REJECTED/WITHDRAWN/CANCELLED',
  `rule_id` BIGINT DEFAULT NULL COMMENT '首次提交匹配的准入规则ID',
  `rule_version_no` INT DEFAULT NULL COMMENT '首次提交冻结的规则版本号',
  `rule_snapshot` JSON DEFAULT NULL COMMENT '首次提交冻结的完整规则快照',
  `submitted_at` DATETIME(3) DEFAULT NULL COMMENT '提交时间',
  `admission_result_at` DATETIME(3) DEFAULT NULL COMMENT '准入结果时间',
  `created_supplier_id` BIGINT DEFAULT NULL COMMENT '准入通过后创建的正式供应商ID',
  `created_profile_version_id` BIGINT DEFAULT NULL COMMENT '准入通过后创建的档案版本ID',
  `remark` VARCHAR(1000) DEFAULT NULL COMMENT '备注',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_admission_code` (`admission_code`),
  KEY `idx_admission_status` (`admission_status`, `created_at`),
  KEY `idx_admission_applicant` (`applicant_id`, `created_at`),
  KEY `idx_admission_supplier` (`created_supplier_id`, `admission_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商准入申请';

-- ---------- 2) 准入规则 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_admission_rule` (
  `id` BIGINT NOT NULL COMMENT '准入规则主键ID，Snowflake',
  `rule_code` VARCHAR(48) NOT NULL COMMENT '规则编码（同编码多版本）',
  `rule_name` VARCHAR(128) NOT NULL COMMENT '规则名称',
  `version_no` INT NOT NULL COMMENT '规则版本号（同 rule_code 递增）',
  `rule_status` VARCHAR(24) NOT NULL DEFAULT 'DRAFT'
    COMMENT '规则状态：DRAFT/ACTIVE/INACTIVE',
  `effective_at` DATETIME(3) NOT NULL COMMENT '生效时间',
  `expire_at` DATETIME(3) DEFAULT NULL COMMENT '失效时间',
  `max_review_level` TINYINT NOT NULL DEFAULT 1 COMMENT '最大审核层级（1～2）',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_admission_rule_code_version` (`rule_code`, `version_no`),
  KEY `idx_admission_rule_status` (`rule_status`, `effective_at`, `expire_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商准入规则';

-- ---------- 3) 准入规则适用范围 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_admission_rule_scope` (
  `id` BIGINT NOT NULL COMMENT '规则适用范围主键ID，Snowflake',
  `rule_id` BIGINT NOT NULL COMMENT '准入规则ID（scm_supplier_admission_rule.id）',
  `category_dimension` VARCHAR(24) NOT NULL COMMENT '分类维度',
  `category_id` BIGINT NOT NULL COMMENT '分类ID',
  `business_scope_code` VARCHAR(48) DEFAULT NULL COMMENT '合作范围编码',
  `material_category_id` BIGINT DEFAULT NULL COMMENT '物料类别ID',
  `is_exclude` TINYINT NOT NULL DEFAULT 0 COMMENT '是否排除范围：1排除，0包含',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_admission_rule_scope` (`rule_id`, `category_dimension`, `category_id`,
    `business_scope_code`, `material_category_id`, `is_exclude`),
  KEY `idx_admission_scope_lookup` (`category_dimension`, `category_id`, `rule_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商准入规则适用范围';

-- ---------- 4) 准入审核环节 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_admission_rule_step` (
  `id` BIGINT NOT NULL COMMENT '审核环节主键ID，Snowflake',
  `rule_id` BIGINT NOT NULL COMMENT '准入规则ID（scm_supplier_admission_rule.id）',
  `step_no` TINYINT NOT NULL COMMENT '审核层级（1～2）',
  `department_id` BIGINT DEFAULT NULL COMMENT '审核部门ID',
  `permission_code` VARCHAR(128) NOT NULL COMMENT '审核权限编码',
  `required_flag` TINYINT NOT NULL DEFAULT 1 COMMENT '是否必审：1必审，0可选',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_admission_rule_step` (`rule_id`, `step_no`),
  KEY `idx_admission_step_permission` (`rule_id`, `permission_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商准入审核环节';

-- ---------- 5) 准入审核记录 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_admission_review` (
  `id` BIGINT NOT NULL COMMENT '审核记录主键ID，Snowflake',
  `admission_id` BIGINT NOT NULL COMMENT '准入申请ID（scm_supplier_admission.id）',
  `step_no` TINYINT NOT NULL COMMENT '审核层级（0 表示撤回/取消系统记录）',
  `review_round` INT NOT NULL COMMENT '审核轮次（同申请内递增）',
  `reviewer_id` BIGINT NOT NULL COMMENT '审核人ID',
  `review_result` VARCHAR(24) NOT NULL COMMENT '审核结果：APPROVED/REJECTED/RETURNED/WITHDRAWN/CANCELLED',
  `review_comment` VARCHAR(1000) DEFAULT NULL COMMENT '审核意见或撤回/取消原因',
  `reviewed_at` DATETIME(3) NOT NULL COMMENT '审核时间',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_admission_review_step` (`admission_id`, `step_no`, `review_round`),
  KEY `idx_admission_review` (`admission_id`, `reviewed_at`),
  KEY `idx_admission_reviewer` (`reviewer_id`, `reviewed_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商准入审核记录';
