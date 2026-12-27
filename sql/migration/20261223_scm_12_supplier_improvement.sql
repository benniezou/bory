-- ============================================================================
-- 20261223_scm_12_supplier_improvement.sql
-- BORY SCM G12 供应商改善计划域 DDL（3 张表）
--   1) scm_supplier_improvement_plan          供应商改善计划
--   2) scm_supplier_improvement_action        改善行动明细
--   3) scm_supplier_improvement_verification  改善验证记录（多轮只追加）
--
-- 口径依据：
--   - SCM-00.13.12.9.7.12.5 G10-G12 逐表字段最终审计（G12 部分，字段权威）
--   - 改善计划把绩效、风险、质量、交付问题转为可追踪整改任务
--   - 不重复 QMS 质量异常处理流程，QMS 仍为内部质量判定与闭环权威
--   - 外部责任人通过 responsible_type + responsible_id 区分，不混用内部员工ID
--   - 验证失败后新增轮次，不覆盖历史验证记录
--   - 满足验证条件后才允许正式关闭计划
--   - MySQL 8.x/9.x、InnoDB、utf8mb4、utf8mb4_0900_ai_ci，不使用物理外键
--   - 主键 BIGINT Snowflake（应用生成），不使用自增
--   - 幂等：CREATE TABLE IF NOT EXISTS；重复执行跳过已存在表
--
-- 回滚（确认无业务数据后手工执行）：
--   DROP TABLE IF EXISTS scm_supplier_improvement_verification;
--   DROP TABLE IF EXISTS scm_supplier_improvement_action;
--   DROP TABLE IF EXISTS scm_supplier_improvement_plan;
-- ============================================================================
SET NAMES utf8mb4;

-- ---------- 1) 供应商改善计划 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_improvement_plan` (
  `id` BIGINT NOT NULL COMMENT '改善计划主键ID，Snowflake',
  `plan_code` VARCHAR(48) NOT NULL COMMENT '改善计划编号，后端统一生成',
  `supplier_id` BIGINT NOT NULL COMMENT '供应商ID（scm_supplier.id）',
  `plan_name` VARCHAR(200) NOT NULL COMMENT '改善计划名称',
  `improvement_type` VARCHAR(32) NOT NULL
    COMMENT '改善类型：QUALITY/DELIVERY/COST/SERVICE/PERFORMANCE/RISK/COMPLIANCE/CONTINUITY',
  `source_type` VARCHAR(32) NOT NULL
    COMMENT '触发来源：PERFORMANCE_ASSESSMENT/RISK_EVENT/QUALITY_EXCEPTION/DELIVERY_EXCEPTION/MANUAL/AUDIT_FINDING',
  `source_id` BIGINT DEFAULT NULL COMMENT '来源记录ID',
  `source_reference_no` VARCHAR(128) DEFAULT NULL COMMENT '来源业务编号',
  `priority` VARCHAR(24) NOT NULL DEFAULT 'MEDIUM' COMMENT '优先级：LOW/MEDIUM/HIGH/URGENT',
  `plan_status` VARCHAR(24) NOT NULL DEFAULT 'IN_PROGRESS'
    COMMENT '计划状态：IN_PROGRESS/PENDING_VERIFICATION/COMPLETED/CLOSED/CANCELLED',
  `plan_description` VARCHAR(2000) NOT NULL COMMENT '改善内容',
  `expected_result` VARCHAR(2000) DEFAULT NULL COMMENT '预期结果',
  `responsible_supplier_contact_id` BIGINT DEFAULT NULL COMMENT '供应商责任联系人ID',
  `internal_owner_id` BIGINT NOT NULL COMMENT '内部责任人用户ID',
  `planned_start_at` DATETIME(3) DEFAULT NULL COMMENT '计划开始时间',
  `planned_finish_at` DATETIME(3) NOT NULL COMMENT '计划完成时间',
  `actual_finish_at` DATETIME(3) DEFAULT NULL COMMENT '实际完成时间',
  `created_by` BIGINT NOT NULL COMMENT '创建人用户ID',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) DEFAULT NULL COMMENT '修改时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_improvement_plan_code` (`plan_code`),
  KEY `idx_improvement_plan_supplier` (`supplier_id`, `plan_status`, `created_at`),
  KEY `idx_improvement_plan_status` (`plan_status`, `planned_finish_at`),
  KEY `idx_improvement_plan_source` (`source_type`, `source_id`),
  KEY `idx_improvement_plan_owner` (`internal_owner_id`, `plan_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商改善计划';

-- ---------- 2) 改善行动明细 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_improvement_action` (
  `id` BIGINT NOT NULL COMMENT '改善行动主键ID，Snowflake',
  `plan_id` BIGINT NOT NULL COMMENT '改善计划ID（scm_supplier_improvement_plan.id）',
  `action_no` INT NOT NULL COMMENT '计划内行动序号',
  `action_title` VARCHAR(200) NOT NULL COMMENT '行动标题',
  `action_description` VARCHAR(2000) NOT NULL COMMENT '行动内容',
  `responsible_type` VARCHAR(24) NOT NULL COMMENT '责任主体类型：INTERNAL/SUPPLIER/THIRD_PARTY',
  `responsible_id` VARCHAR(128) NOT NULL COMMENT '责任人标识（内部员工ID/供应商联系人ID/第三方标识）',
  `action_status` VARCHAR(24) NOT NULL DEFAULT 'PENDING'
    COMMENT '行动状态：PENDING/SUBMITTED/REWORK_REQUIRED/COMPLETED/CANCELLED',
  `planned_start_at` DATETIME(3) DEFAULT NULL COMMENT '计划开始时间',
  `planned_finish_at` DATETIME(3) NOT NULL COMMENT '计划完成时间',
  `actual_finish_at` DATETIME(3) DEFAULT NULL COMMENT '实际完成时间',
  `completion_result` VARCHAR(2000) DEFAULT NULL COMMENT '完成结果说明',
  `evidence_file_id` BIGINT DEFAULT NULL COMMENT '证据文件ID',
  `submitted_at` DATETIME(3) DEFAULT NULL COMMENT '提交时间',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) DEFAULT NULL COMMENT '修改时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_improvement_action_no` (`plan_id`, `action_no`),
  KEY `idx_improvement_action_plan` (`plan_id`, `action_status`),
  KEY `idx_improvement_action_owner` (`responsible_type`, `responsible_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商改善行动明细';

-- ---------- 3) 改善验证记录 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_improvement_verification` (
  `id` BIGINT NOT NULL COMMENT '改善验证主键ID，Snowflake',
  `verification_code` VARCHAR(48) NOT NULL COMMENT '验证编号，后端统一生成',
  `plan_id` BIGINT NOT NULL COMMENT '改善计划ID',
  `action_id` BIGINT DEFAULT NULL COMMENT '改善行动ID（空表示计划级验证）',
  `verification_round` INT NOT NULL DEFAULT 1 COMMENT '验证轮次（同计划同行动内递增）',
  `verification_type` VARCHAR(32) NOT NULL
    COMMENT '验证方式：DOCUMENT/DATA/SAMPLE/ON_SITE/TRIAL_PRODUCTION/QUALITY_RESULT',
  `verification_result` VARCHAR(24) NOT NULL
    COMMENT '验证结果：PASS/FAIL/PARTIAL/PENDING',
  `verification_description` VARCHAR(2000) DEFAULT NULL COMMENT '验证说明',
  `evidence_file_id` BIGINT DEFAULT NULL COMMENT '验证证据文件ID',
  `verifier_id` BIGINT NOT NULL COMMENT '验证人用户ID',
  `verified_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '验证时间',
  `next_verification_at` DATETIME(3) DEFAULT NULL COMMENT '下次验证时间',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `action_key` BIGINT GENERATED ALWAYS AS (COALESCE(`action_id`, 0)) STORED
    COMMENT '行动规范键（计划级验证归一为0，用于轮次唯一）',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_improvement_verification_code` (`verification_code`),
  UNIQUE KEY `uk_improvement_verification_round` (`plan_id`, `action_key`, `verification_round`),
  KEY `idx_improvement_verification_plan` (`plan_id`, `verified_at`),
  KEY `idx_improvement_verification_action` (`action_id`, `verification_result`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商改善验证记录';
