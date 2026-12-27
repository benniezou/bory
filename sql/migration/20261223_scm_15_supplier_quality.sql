-- ============================================================================
-- 20261223_scm_15_supplier_quality.sql
-- BORY SCM G15 供应商外部质量协同域 DDL（4 张表）
--   1) scm_supplier_quality_issue         外部质量协同问题主表
--   2) scm_supplier_quality_response      供应商质量响应主表
--   3) scm_supplier_quality_action        供应商质量改善措施表
--   4) scm_supplier_quality_issue_rel     质量问题与供应商责任关系表
--
-- 口径依据：
--   - SCM-00.13.12.9.7.12.6 G13-G16 逐表字段最终审计（G15 部分，字段权威）
--   - QMS 是内部质量检验与质量裁决的权威模块，SCM 只管理供应商外部质量协同
--   - 质量问题来源按 source_system + source_issue_id 幂等，不重复建立 QMS 检验结果
--   - 一个质量问题可关联多个供应商责任主体，责任比例合计由事务控制在 1 以内
--   - 供应商响应允许多轮，同问题同供应商同轮次唯一；外部请求按 source_request_id 幂等
--   - 质量问题、响应、措施均为协同事实，不直接裁决 QMS 内部质量结论
--   - MySQL 8.x/9.x、InnoDB、utf8mb4、utf8mb4_0900_ai_ci，不使用物理外键
--   - 主键 BIGINT Snowflake（应用生成），不使用自增
--   - 幂等：CREATE TABLE IF NOT EXISTS；重复执行跳过已存在表
--
-- 回滚（确认无业务数据后手工执行）：
--   DROP TABLE IF EXISTS scm_supplier_quality_issue_rel;
--   DROP TABLE IF EXISTS scm_supplier_quality_action;
--   DROP TABLE IF EXISTS scm_supplier_quality_response;
--   DROP TABLE IF EXISTS scm_supplier_quality_issue;
-- ============================================================================
SET NAMES utf8mb4;

-- ---------- 1) 外部质量协同问题主表 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_quality_issue` (
  `id` BIGINT NOT NULL COMMENT '主键ID，Snowflake',
  `issue_code` VARCHAR(48) NOT NULL COMMENT '质量问题协同编号，后端统一生成',
  `source_system` VARCHAR(32) NOT NULL DEFAULT 'QMS' COMMENT '来源系统，默认QMS',
  `source_issue_id` VARCHAR(128) NOT NULL COMMENT 'QMS质量问题ID',
  `source_issue_code` VARCHAR(64) DEFAULT NULL COMMENT 'QMS质量问题编号快照',
  `source_version` VARCHAR(64) DEFAULT NULL COMMENT '来源版本',
  `issue_type` VARCHAR(32) NOT NULL COMMENT '问题类型',
  `issue_level` VARCHAR(24) NOT NULL COMMENT '问题等级',
  `material_id` BIGINT NOT NULL COMMENT '物料ID',
  `supplier_id` BIGINT NOT NULL COMMENT '主责供应商ID',
  `supplier_batch_no` VARCHAR(64) DEFAULT NULL COMMENT '供应商批次',
  `manufacturer_batch_no` VARCHAR(64) DEFAULT NULL COMMENT '制造商批次',
  `source_id` BIGINT DEFAULT NULL COMMENT '生产来源主体ID',
  `source_site_id` BIGINT DEFAULT NULL COMMENT '生产地点ID',
  `asn_id` BIGINT DEFAULT NULL COMMENT '关联ASN ID',
  `asn_line_id` BIGINT DEFAULT NULL COMMENT '关联ASN明细ID',
  `issue_description` VARCHAR(2000) NOT NULL COMMENT '问题描述',
  `affected_quantity` DECIMAL(20,6) DEFAULT NULL COMMENT '影响数量',
  `issue_status` VARCHAR(24) NOT NULL COMMENT '问题状态：OPEN/RESPONDING/ACTION/CLOSED',
  `discovered_at` DATETIME(3) NOT NULL COMMENT '发现时间',
  `notified_at` DATETIME(3) DEFAULT NULL COMMENT '通知供应商时间',
  `closed_at` DATETIME(3) DEFAULT NULL COMMENT '关闭时间',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_quality_issue_code` (`issue_code`),
  UNIQUE KEY `uk_quality_issue_source` (`source_system`, `source_issue_id`),
  KEY `idx_quality_issue_status` (`issue_status`, `issue_level`, `created_at`),
  KEY `idx_quality_issue_material` (`material_id`, `created_at`),
  KEY `idx_quality_issue_supplier` (`supplier_id`, `issue_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商质量问题主表';

-- ---------- 2) 供应商质量响应主表 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_quality_response` (
  `id` BIGINT NOT NULL COMMENT '主键ID，Snowflake',
  `response_code` VARCHAR(48) NOT NULL COMMENT '响应编号，后端统一生成',
  `issue_id` BIGINT NOT NULL COMMENT '质量问题ID',
  `supplier_id` BIGINT NOT NULL COMMENT '响应供应商ID',
  `response_round` INT NOT NULL COMMENT '响应轮次（同问题同供应商内递增）',
  `response_type` VARCHAR(24) NOT NULL COMMENT '响应类型：INITIAL/SUPPLEMENT/CLOSE/REJECT',
  `problem_analysis` VARCHAR(3000) DEFAULT NULL COMMENT '问题分析',
  `containment_action` VARCHAR(3000) DEFAULT NULL COMMENT '临时遏制措施',
  `corrective_action` VARCHAR(3000) DEFAULT NULL COMMENT '纠正措施',
  `preventive_action` VARCHAR(3000) DEFAULT NULL COMMENT '预防措施',
  `expected_finish_at` DATETIME(3) DEFAULT NULL COMMENT '预计完成时间',
  `response_status` VARCHAR(24) NOT NULL COMMENT '响应状态：SUBMITTED/ACCEPTED/REJECTED',
  `source_request_id` VARCHAR(128) DEFAULT NULL COMMENT '外部响应请求ID',
  `submitted_by_type` VARCHAR(24) NOT NULL COMMENT '提交人类型：INTERNAL/SUPPLIER/SYSTEM',
  `submitted_by_id` VARCHAR(128) NOT NULL COMMENT '提交人标识',
  `submitted_at` DATETIME(3) NOT NULL COMMENT '提交时间',
  `reviewed_by` BIGINT DEFAULT NULL COMMENT '内部评审人用户ID',
  `reviewed_at` DATETIME(3) DEFAULT NULL COMMENT '评审时间',
  `review_remark` VARCHAR(1000) DEFAULT NULL COMMENT '评审意见',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_quality_response_code` (`response_code`),
  UNIQUE KEY `uk_quality_response_round` (`issue_id`, `supplier_id`, `response_round`),
  UNIQUE KEY `uk_quality_response_request` (`source_request_id`),
  KEY `idx_quality_response_issue` (`issue_id`, `response_status`, `created_at`),
  KEY `idx_quality_response_supplier` (`supplier_id`, `response_status`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商质量响应主表';

-- ---------- 3) 供应商质量改善措施表 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_quality_action` (
  `id` BIGINT NOT NULL COMMENT '主键ID，Snowflake',
  `action_code` VARCHAR(48) NOT NULL COMMENT '措施编号，后端统一生成',
  `issue_id` BIGINT NOT NULL COMMENT '质量问题ID',
  `response_id` BIGINT DEFAULT NULL COMMENT '关联响应ID',
  `supplier_id` BIGINT NOT NULL COMMENT '责任供应商ID',
  `action_type` VARCHAR(32) NOT NULL COMMENT '措施类型',
  `action_description` VARCHAR(2000) NOT NULL COMMENT '措施描述',
  `responsible_contact_id` VARCHAR(128) DEFAULT NULL COMMENT '供应商责任联系人标识',
  `internal_owner_id` BIGINT DEFAULT NULL COMMENT '内部跟进人用户ID',
  `planned_finish_at` DATETIME(3) NOT NULL COMMENT '计划完成时间',
  `actual_finish_at` DATETIME(3) DEFAULT NULL COMMENT '实际完成时间',
  `action_status` VARCHAR(24) NOT NULL COMMENT '措施状态：OPEN/IN_PROGRESS/COMPLETED/VERIFIED/CANCELLED',
  `evidence_file_id` BIGINT DEFAULT NULL COMMENT '完成证据文件ID',
  `verification_reference_id` VARCHAR(128) DEFAULT NULL COMMENT '验证引用ID',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) DEFAULT NULL COMMENT '更新时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_quality_action_code` (`action_code`),
  KEY `idx_quality_action_issue` (`issue_id`, `action_status`),
  KEY `idx_quality_action_owner` (`internal_owner_id`, `action_status`),
  KEY `idx_quality_action_response` (`response_id`, `action_status`),
  KEY `idx_quality_action_due` (`action_status`, `planned_finish_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商质量改善措施表';

-- ---------- 4) 质量问题与供应商责任关系表 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_quality_issue_rel` (
  `id` BIGINT NOT NULL COMMENT '主键ID，Snowflake',
  `issue_id` BIGINT NOT NULL COMMENT '质量问题ID',
  `supplier_id` BIGINT NOT NULL COMMENT '供应商ID',
  `responsibility_type` VARCHAR(32) NOT NULL COMMENT '责任类型',
  `responsibility_ratio` DECIMAL(12,6) NOT NULL COMMENT '责任比例（0,1]',
  `responsibility_status` VARCHAR(24) NOT NULL COMMENT '责任状态：PENDING/CONFIRMED/DISPUTED/CLOSED',
  `source_id` BIGINT DEFAULT NULL COMMENT '生产来源主体ID',
  `source_site_id` BIGINT DEFAULT NULL COMMENT '生产地点ID',
  `remark` VARCHAR(1000) DEFAULT NULL COMMENT '备注',
  `confirmed_by` BIGINT DEFAULT NULL COMMENT '确认人用户ID',
  `confirmed_at` DATETIME(3) DEFAULT NULL COMMENT '确认时间',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_quality_issue_supplier_rel` (`issue_id`, `supplier_id`, `responsibility_type`),
  KEY `idx_quality_rel_supplier` (`supplier_id`, `issue_id`),
  KEY `idx_quality_rel_status` (`issue_id`, `responsibility_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM质量问题与供应商责任关系表';
