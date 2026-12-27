-- ============================================================================
-- 20261223_scm_05_supplier_change.sql
-- BORY SCM G05 供应商档案变更域 DDL（3 张表）
--   1) scm_supplier_change          供应商变更申请
--   2) scm_supplier_change_item     供应商变更明细
--   3) scm_supplier_change_review   供应商变更审核记录（只追加不覆盖）
--
-- 口径依据：
--   - SCM-00.13.12.9.7.12.3 G05 逐表字段最终审计（第 21～23 张表）
--   - SCM-00.13.12.9.7.11 全量索引去重最终审计（按最终字段裁剪）
--   - SCM-00.13.12.9.5 状态机：DRAFT/SUBMITTED/UNDER_REVIEW/RETURNED/APPROVED/REJECTED/CANCELLED/APPLIED
--   - SCM-00.13.12.9.6.2：原值与新值必须可区分；敏感信息禁止写入明细 JSON
--   - SCM-00.13.12.3：审核通过后应用时必须校验 base_profile_version，防止并发覆盖
--   - MySQL 8.x/9.x、InnoDB、utf8mb4、utf8mb4_0900_ai_ci，不使用物理外键
--   - 主键 BIGINT Snowflake（应用生成），不使用自增；JSON 输出统一字符串
--   - 变更编号由后端统一发号（SCM_SUPPLIER_CHANGE），不允许前端生成
--   - 幂等：CREATE TABLE IF NOT EXISTS；重复执行跳过已存在表
--
-- 回滚（确认无业务数据后手工执行）：
--   DROP TABLE IF EXISTS scm_supplier_change_review;
--   DROP TABLE IF EXISTS scm_supplier_change_item;
--   DROP TABLE IF EXISTS scm_supplier_change;
-- ============================================================================
SET NAMES utf8mb4;

-- ---------- 1) 供应商变更申请 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_change` (
  `id` BIGINT NOT NULL COMMENT '变更申请主键ID，Snowflake',
  `change_code` VARCHAR(48) NOT NULL COMMENT '变更申请编号，后端统一生成，永久唯一',
  `supplier_id` BIGINT NOT NULL COMMENT '供应商ID（scm_supplier.id）',
  `change_type` VARCHAR(24) NOT NULL COMMENT '变更类型：NORMAL/IMPORTANT/HIGH_RISK',
  `change_status` VARCHAR(24) NOT NULL DEFAULT 'DRAFT'
    COMMENT '状态：DRAFT/SUBMITTED/UNDER_REVIEW/RETURNED/APPROVED/REJECTED/CANCELLED/APPLIED',
  `base_profile_version` INT NOT NULL COMMENT '申请时供应商基础档案版本（应用时必须一致）',
  `applied_profile_version_id` BIGINT DEFAULT NULL COMMENT '应用后生成的档案版本ID（scm_supplier_profile_version.id）',
  `change_reason` VARCHAR(1000) NOT NULL COMMENT '变更原因（必填）',
  `applicant_id` BIGINT NOT NULL COMMENT '申请人ID（系统用户ID）',
  `submitted_at` DATETIME(3) DEFAULT NULL COMMENT '提交时间',
  `approved_at` DATETIME(3) DEFAULT NULL COMMENT '审核通过时间',
  `applied_at` DATETIME(3) DEFAULT NULL COMMENT '正式生效时间',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_supplier_change_code` (`change_code`),
  KEY `idx_supplier_change_status` (`supplier_id`, `change_status`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商档案变更申请';

-- ---------- 2) 供应商变更明细 ----------
-- 普通变更和重要变更共用明细表，但按 change_type 使用不同审核规则；
-- 最终字段审计无 item_no，唯一约束按 (change_id, field_path) 落地，避免同一字段重复变更。
CREATE TABLE IF NOT EXISTS `scm_supplier_change_item` (
  `id` BIGINT NOT NULL COMMENT '变更明细主键ID，Snowflake',
  `change_id` BIGINT NOT NULL COMMENT '变更申请ID（scm_supplier_change.id）',
  `field_path` VARCHAR(200) NOT NULL COMMENT '变更字段路径（如 businessAddress）',
  `old_value` JSON DEFAULT NULL COMMENT '原值（JSON；敏感信息禁止明文写入）',
  `new_value` JSON DEFAULT NULL COMMENT '新值（JSON；敏感信息禁止明文写入）',
  `change_category` VARCHAR(24) NOT NULL COMMENT '变更类别：NORMAL/IMPORTANT/HIGH_RISK',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_supplier_change_item_path` (`change_id`, `field_path`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商档案变更明细';

-- ---------- 3) 供应商变更审核记录 ----------
-- 最终字段审计无 submission_no/step_no，唯一约束按 (change_id, review_round) 落地；
-- 审核记录只追加不覆盖，退回重提后进入下一审核轮次。
CREATE TABLE IF NOT EXISTS `scm_supplier_change_review` (
  `id` BIGINT NOT NULL COMMENT '审核记录主键ID，Snowflake',
  `change_id` BIGINT NOT NULL COMMENT '变更申请ID（scm_supplier_change.id）',
  `review_round` INT NOT NULL COMMENT '审核轮次（从1开始，退回重提后递增）',
  `reviewer_id` BIGINT NOT NULL COMMENT '审核人ID（系统用户ID）',
  `review_result` VARCHAR(24) NOT NULL COMMENT '审核结果：APPROVED/REJECTED/RETURNED',
  `review_comment` VARCHAR(1000) DEFAULT NULL COMMENT '审核意见',
  `reviewed_at` DATETIME(3) NOT NULL COMMENT '审核时间',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_supplier_change_review_round` (`change_id`, `review_round`),
  KEY `idx_change_reviewer` (`reviewer_id`, `reviewed_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商档案变更审核记录';
