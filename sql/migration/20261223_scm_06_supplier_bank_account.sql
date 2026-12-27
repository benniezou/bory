-- ============================================================================
-- 20261223_scm_06_supplier_bank_account.sql
-- BORY SCM G06 供应商银行账户域 DDL（5 张表）
--   1) scm_supplier_bank_account          银行账户主表
--   2) scm_supplier_bank_account_version  银行账户版本（加密账号、脱敏、HMAC 查重）
--   3) scm_supplier_bank_change           银行账户变更申请
--   4) scm_supplier_bank_change_review    银行变更审核记录（只追加不覆盖）
--   5) scm_supplier_bank_control          银行账户主账户并发控制表
--
-- 口径依据：
--   - SCM-00.13.12.9.7.12.3 G06 逐表字段最终审计（第 24～28 张表）
--   - SCM-00.13.12.9.7.10.1 G06 索引与并发唯一性审计（按最终字段裁剪）
--   - SCM-00.13.12.9.6.2：账号加密保存、默认脱敏，审核与真实性验证分离
--   - SCM-00.13.12.9.4：主账户唯一性由控制表行锁事务保证
--   - MySQL 8.x/9.x、InnoDB、utf8mb4、utf8mb4_0900_ai_ci，不使用物理外键
--   - 主键 BIGINT Snowflake（应用生成），不使用自增
--   - 幂等：CREATE TABLE IF NOT EXISTS；重复执行跳过已存在表
--
-- 说明：
--   - scm_supplier_bank_change_review 最终字段无 submission_no/step_no/review_round，
--     不设置审核轮次唯一索引，审核记录由服务层按追加方式写入。
--   - 银行账号仅保存 AES-256-GCM 密文、脱敏串和 HMAC-SHA256 摘要，不保存明文。
--
-- 回滚（确认无业务数据后手工执行）：
--   DROP TABLE IF EXISTS scm_supplier_bank_control;
--   DROP TABLE IF EXISTS scm_supplier_bank_change_review;
--   DROP TABLE IF EXISTS scm_supplier_bank_change;
--   DROP TABLE IF EXISTS scm_supplier_bank_account_version;
--   DROP TABLE IF EXISTS scm_supplier_bank_account;
-- ============================================================================
SET NAMES utf8mb4;

-- ---------- 1) 银行账户主表 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_bank_account` (
  `id` BIGINT NOT NULL COMMENT '银行账户主键ID，Snowflake',
  `supplier_id` BIGINT NOT NULL COMMENT '供应商ID（scm_supplier.id）',
  `account_code` VARCHAR(48) NOT NULL COMMENT '内部账户编码，后端统一生成，全局唯一',
  `account_name` VARCHAR(200) NOT NULL COMMENT '账户名称/户名',
  `account_type` VARCHAR(24) NOT NULL COMMENT '账户类型：CORPORATE/PERSONAL/OTHER',
  `account_usage` VARCHAR(32) NOT NULL COMMENT '账户用途：PURCHASE_PAYMENT/SERVICE_PAYMENT/OUTSOURCING_PAYMENT/OTHER',
  `currency_code` CHAR(3) NOT NULL COMMENT '币种代码（ISO 4217）',
  `bank_name` VARCHAR(128) NOT NULL COMMENT '银行名称',
  `bank_branch_name` VARCHAR(200) DEFAULT NULL COMMENT '开户支行',
  `bank_country_code` CHAR(2) NOT NULL COMMENT '银行国家/地区代码（ISO 3166-1 alpha-2）',
  `current_version_id` BIGINT DEFAULT NULL COMMENT '当前有效账户版本ID（scm_supplier_bank_account_version.id）',
  `account_status` VARCHAR(24) NOT NULL DEFAULT 'PENDING'
    COMMENT '账户状态：PENDING/ACTIVE/SUSPENDED/CLOSED',
  `is_primary` TINYINT NOT NULL DEFAULT 0 COMMENT '是否主账户：0否 1是',
  `version` INT NOT NULL DEFAULT 1 COMMENT '乐观锁版本号',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) DEFAULT NULL COMMENT '修改时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_bank_account_code` (`account_code`),
  KEY `idx_bank_account_supplier` (`supplier_id`, `account_status`),
  KEY `idx_bank_account_usage` (`supplier_id`, `currency_code`, `account_usage`),
  KEY `idx_bank_account_current_version` (`current_version_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商银行账户主表';

-- ---------- 2) 银行账户版本 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_bank_account_version` (
  `id` BIGINT NOT NULL COMMENT '账户版本主键ID，Snowflake',
  `bank_account_id` BIGINT NOT NULL COMMENT '银行账户ID（scm_supplier_bank_account.id）',
  `version_no` INT NOT NULL COMMENT '账户版本号（从1开始）',
  `created_from_change_id` BIGINT DEFAULT NULL COMMENT '来源变更申请ID（scm_supplier_bank_change.id）',
  `account_name` VARCHAR(200) NOT NULL COMMENT '账户名称/户名',
  `account_no_encrypted` VARCHAR(512) NOT NULL COMMENT '银行账号密文（AES-256-GCM，Base64）',
  `account_no_masked` VARCHAR(64) NOT NULL COMMENT '银行账号脱敏串（仅尾号）',
  `account_no_hmac` CHAR(64) NOT NULL COMMENT '标准化银行账号 HMAC-SHA256 摘要（十六进制）',
  `bank_name` VARCHAR(128) NOT NULL COMMENT '银行名称',
  `bank_branch_name` VARCHAR(200) DEFAULT NULL COMMENT '开户支行',
  `currency_code` CHAR(3) NOT NULL COMMENT '币种代码',
  `account_usage` VARCHAR(32) NOT NULL COMMENT '账户用途',
  `version_status` VARCHAR(24) NOT NULL DEFAULT 'PENDING'
    COMMENT '版本状态：PENDING/APPROVED/ACTIVE/SUPERSEDED/REJECTED/CANCELLED',
  `verification_status` VARCHAR(24) NOT NULL DEFAULT 'UNVERIFIED'
    COMMENT '真实性验证状态：UNVERIFIED/PENDING/VERIFIED/FAILED/EXPIRED（与财务审核分离）',
  `verification_completed_at` DATETIME(3) DEFAULT NULL COMMENT '真实性验证完成时间',
  `approved_at` DATETIME(3) DEFAULT NULL COMMENT '财务审核通过时间',
  `effective_at` DATETIME(3) DEFAULT NULL COMMENT '版本生效时间',
  `expire_at` DATETIME(3) DEFAULT NULL COMMENT '版本失效时间',
  `key_version` VARCHAR(32) NOT NULL COMMENT '加密密钥版本',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_bank_account_version` (`bank_account_id`, `version_no`),
  KEY `idx_bank_account_hmac` (`account_no_hmac`),
  KEY `idx_bank_version_status` (`bank_account_id`, `version_status`),
  KEY `idx_bank_version_effective` (`bank_account_id`, `effective_at`, `expire_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商银行账户版本';

-- ---------- 3) 银行账户变更申请 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_bank_change` (
  `id` BIGINT NOT NULL COMMENT '变更申请主键ID，Snowflake',
  `change_code` VARCHAR(48) NOT NULL COMMENT '变更编号，后端统一生成，全局唯一',
  `supplier_id` BIGINT NOT NULL COMMENT '供应商ID（scm_supplier.id）',
  `bank_account_id` BIGINT DEFAULT NULL COMMENT '现有银行账户ID（ADD 类型允许为空）',
  `change_type` VARCHAR(24) NOT NULL COMMENT '变更类型：ADD/MODIFY/SET_PRIMARY/SUSPEND/RESTORE/CLOSE',
  `proposed_account_version_id` BIGINT DEFAULT NULL COMMENT '待审核账户版本ID（scm_supplier_bank_account_version.id）',
  `change_status` VARCHAR(24) NOT NULL DEFAULT 'DRAFT'
    COMMENT '申请状态：DRAFT/SUBMITTED/UNDER_REVIEW/RETURNED/APPROVED/REJECTED/CANCELLED/APPLIED',
  `applicant_id` BIGINT NOT NULL COMMENT '申请人ID（系统用户ID）',
  `change_reason` VARCHAR(1000) NOT NULL COMMENT '变更原因（必填）',
  `submitted_at` DATETIME(3) DEFAULT NULL COMMENT '提交时间',
  `approved_at` DATETIME(3) DEFAULT NULL COMMENT '审核通过时间',
  `effective_at` DATETIME(3) DEFAULT NULL COMMENT '生效时间',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_bank_change_code` (`change_code`),
  KEY `idx_bank_change_supplier` (`supplier_id`, `change_status`, `created_at`),
  KEY `idx_bank_change_account` (`bank_account_id`, `change_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商银行账户变更申请';

-- ---------- 4) 银行变更审核记录 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_bank_change_review` (
  `id` BIGINT NOT NULL COMMENT '审核记录主键ID，Snowflake',
  `bank_change_id` BIGINT NOT NULL COMMENT '银行变更申请ID（scm_supplier_bank_change.id）',
  `reviewer_id` BIGINT NOT NULL COMMENT '审核人ID（系统用户ID）',
  `review_result` VARCHAR(24) NOT NULL COMMENT '审核结果：APPROVED/REJECTED/RETURNED',
  `review_comment` VARCHAR(1000) DEFAULT NULL COMMENT '审核意见',
  `reviewed_at` DATETIME(3) NOT NULL COMMENT '审核时间',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  KEY `idx_bank_review_change` (`bank_change_id`, `reviewed_at`),
  KEY `idx_bank_reviewer` (`reviewer_id`, `reviewed_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商银行账户变更审核记录';

-- ---------- 5) 银行账户控制表 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_bank_control` (
  `id` BIGINT NOT NULL COMMENT '控制记录主键ID，Snowflake',
  `supplier_id` BIGINT NOT NULL COMMENT '供应商ID',
  `currency_code` CHAR(3) NOT NULL COMMENT '币种代码',
  `account_usage` VARCHAR(32) NOT NULL COMMENT '账户用途',
  `primary_account_id` BIGINT DEFAULT NULL COMMENT '当前主账户ID（scm_supplier_bank_account.id）',
  `version` INT NOT NULL DEFAULT 1 COMMENT '乐观锁版本号',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '更新时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_bank_control_scope` (`supplier_id`, `currency_code`, `account_usage`),
  KEY `idx_bank_control_account` (`primary_account_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商银行主账户并发控制表';
