-- ============================================================================
-- 20261223_scm_09_supplier_risk.sql
-- BORY SCM G09 供应商风险管理域 DDL（14 张表）
--   1) scm_supplier_risk_rule                         风险评分规则（版本化）
--   2) scm_supplier_risk_rule_item                    风险评分规则指标
--   3) scm_supplier_risk_hard_trigger_rule            风险硬触发规则（版本化）
--   4) scm_supplier_risk_assessment                   风险评估记录（结果不可变，复评新建）
--   5) scm_supplier_risk_assessment_item              风险评估指标明细
--   6) scm_supplier_risk_event                        风险事件
--   7) scm_supplier_risk_event_action                 风险事件处理记录（只追加）
--   8) scm_supplier_risk_event_assessment_rel         风险事件与评估关联
--   9) scm_supplier_suspension                        供应商暂停
--   10) scm_supplier_suspension_history               供应商暂停状态历史（只追加）
--   11) scm_supplier_business_restriction             供应商统一业务限制
--   12) scm_supplier_business_restriction_history     供应商业务限制状态历史（只追加）
--   13) scm_supplier_purchase_impact                  供应商采购影响
--   14) scm_supplier_purchase_impact_item             供应商采购影响明细
--
-- 口径依据：
--   - SCM-00.13.12.9.7.12.4 G07-G09 逐表字段最终审计（G09 部分）
--   - 风险事件、风险评估、暂停、业务限制四层严格分离，不合并
--   - 加权评分与硬触发并行执行，硬触发结果优先于加权分数，但不改写加权数值分
--   - 评估结果不可变，复评新建记录并通过 previous_assessment_id 关联
--   - 多限制独立并存，解除其中一条不得影响其他限制
--   - 采购影响数量为快照，PUR/WMS 为权威数据，执行前必须重新读取确认
--   - 不写 PUR 正式采购订单表，不自动取消已有采购订单
--   - MySQL 8.x/9.x、InnoDB、utf8mb4、utf8mb4_0900_ai_ci，不使用物理外键
--   - 主键 BIGINT Snowflake（应用生成），不使用自增
--   - 幂等：CREATE TABLE IF NOT EXISTS；重复执行跳过已存在表
--
-- 回滚（确认无业务数据后手工执行）：
--   DROP TABLE IF EXISTS scm_supplier_purchase_impact_item;
--   DROP TABLE IF EXISTS scm_supplier_purchase_impact;
--   DROP TABLE IF EXISTS scm_supplier_business_restriction_history;
--   DROP TABLE IF EXISTS scm_supplier_business_restriction;
--   DROP TABLE IF EXISTS scm_supplier_suspension_history;
--   DROP TABLE IF EXISTS scm_supplier_suspension;
--   DROP TABLE IF EXISTS scm_supplier_risk_event_assessment_rel;
--   DROP TABLE IF EXISTS scm_supplier_risk_event_action;
--   DROP TABLE IF EXISTS scm_supplier_risk_event;
--   DROP TABLE IF EXISTS scm_supplier_risk_assessment_item;
--   DROP TABLE IF EXISTS scm_supplier_risk_assessment;
--   DROP TABLE IF EXISTS scm_supplier_risk_hard_trigger_rule;
--   DROP TABLE IF EXISTS scm_supplier_risk_rule_item;
--   DROP TABLE IF EXISTS scm_supplier_risk_rule;
-- ============================================================================
SET NAMES utf8mb4;

-- ---------- 1) 风险评分规则 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_risk_rule` (
  `id` BIGINT NOT NULL COMMENT '规则主键ID，Snowflake',
  `rule_code` VARCHAR(48) NOT NULL COMMENT '规则编码（同编码多版本）',
  `rule_name` VARCHAR(128) NOT NULL COMMENT '规则名称',
  `version_no` INT NOT NULL DEFAULT 1 COMMENT '规则版本号',
  `assessment_scope` VARCHAR(32) NOT NULL COMMENT '评估范围：SUPPLIER/SOURCE/SOURCE_SITE/SUPPLIER_MATERIAL',
  `effective_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '生效时间',
  `expire_at` DATETIME(3) DEFAULT NULL COMMENT '失效时间',
  `low_max_score` DECIMAL(6,2) NOT NULL DEFAULT 24.00 COMMENT 'LOW 上限分',
  `medium_max_score` DECIMAL(6,2) NOT NULL DEFAULT 49.00 COMMENT 'MEDIUM 上限分',
  `high_max_score` DECIMAL(6,2) NOT NULL DEFAULT 74.00 COMMENT 'HIGH 上限分',
  `critical_min_score` DECIMAL(6,2) NOT NULL DEFAULT 75.00 COMMENT 'CRITICAL 起始分',
  `rule_status` VARCHAR(24) NOT NULL DEFAULT 'DRAFT'
    COMMENT '规则状态：DRAFT/ACTIVE/SUPERSEDED/DISABLED',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_risk_rule_version` (`rule_code`, `version_no`),
  KEY `idx_risk_rule_status` (`rule_status`, `assessment_scope`, `effective_at`),
  KEY `idx_risk_rule_code_status` (`rule_code`, `rule_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商风险评分规则';

-- ---------- 2) 风险评分规则指标 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_risk_rule_item` (
  `id` BIGINT NOT NULL COMMENT '规则指标主键ID，Snowflake',
  `rule_id` BIGINT NOT NULL COMMENT '规则ID（scm_supplier_risk_rule.id）',
  `dimension_code` VARCHAR(64) NOT NULL COMMENT '维度编码',
  `metric_code` VARCHAR(64) NOT NULL COMMENT '指标编码',
  `metric_name` VARCHAR(128) NOT NULL COMMENT '指标名称',
  `weight` DECIMAL(10,4) NOT NULL COMMENT '指标权重（合计必须为1）',
  `scoring_method` VARCHAR(24) NOT NULL COMMENT '计分方式：SCORE/RATIO/LOWER_BETTER/BOOLEAN',
  `threshold_config` LONGTEXT DEFAULT NULL COMMENT '阈值配置JSON',
  `data_source` VARCHAR(32) NOT NULL COMMENT '数据来源：QMS/PUR/WMS/FMS/MES/SCM/OTHER',
  `source_metric_code` VARCHAR(64) DEFAULT NULL COMMENT '来源指标编码',
  `missing_strategy` VARCHAR(24) NOT NULL DEFAULT 'REVIEW_REQUIRED'
    COMMENT '缺失数据处理策略：REVIEW_REQUIRED/EXCLUDE/CONSERVATIVE',
  `is_enabled` INT NOT NULL DEFAULT 1 COMMENT '是否启用：1是0否',
  `sort_order` INT NOT NULL DEFAULT 1 COMMENT '排序号',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_risk_rule_item` (`rule_id`, `dimension_code`, `metric_code`),
  KEY `idx_risk_rule_item_rule` (`rule_id`, `sort_order`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商风险评分规则指标';

-- ---------- 3) 风险硬触发规则 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_risk_hard_trigger_rule` (
  `id` BIGINT NOT NULL COMMENT '硬触发规则主键ID，Snowflake',
  `trigger_code` VARCHAR(48) NOT NULL COMMENT '触发规则编码（同编码多版本）',
  `trigger_name` VARCHAR(128) NOT NULL COMMENT '触发规则名称',
  `target_type` VARCHAR(32) NOT NULL COMMENT '目标类型（ANY或事件目标类型）',
  `event_type` VARCHAR(48) NOT NULL COMMENT '事件类型（ANY或具体类型）',
  `trigger_condition` LONGTEXT NOT NULL COMMENT '触发条件JSON对象',
  `triggered_level` VARCHAR(16) NOT NULL COMMENT '触发后风险等级：LOW/MEDIUM/HIGH/CRITICAL',
  `action_code` VARCHAR(32) NOT NULL COMMENT '触发动作编码',
  `emergency_flag` INT NOT NULL DEFAULT 0 COMMENT '是否紧急立即阻断：1是0否',
  `approval_required` INT NOT NULL DEFAULT 1 COMMENT '是否需要审批：1是0否',
  `rule_status` VARCHAR(24) NOT NULL DEFAULT 'DRAFT'
    COMMENT '规则状态：DRAFT/ACTIVE/SUPERSEDED/DISABLED',
  `version_no` INT NOT NULL DEFAULT 1 COMMENT '规则版本号',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_hard_trigger_rule` (`trigger_code`, `version_no`),
  KEY `idx_hard_trigger_status` (`rule_status`, `target_type`, `event_type`),
  KEY `idx_hard_trigger_code_status` (`trigger_code`, `rule_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商风险硬触发规则';

-- ---------- 4) 风险评估记录 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_risk_assessment` (
  `id` BIGINT NOT NULL COMMENT '评估主键ID，Snowflake',
  `assessment_code` VARCHAR(48) NOT NULL COMMENT '评估编码，后端统一生成',
  `target_type` VARCHAR(32) NOT NULL COMMENT '评估目标类型：SUPPLIER/SOURCE/SOURCE_SITE/SUPPLIER_MATERIAL',
  `target_id` BIGINT NOT NULL COMMENT '评估目标ID',
  `supplier_id` BIGINT NOT NULL COMMENT '供应商ID（scm_supplier.id）',
  `rule_id` BIGINT NOT NULL COMMENT '使用的评分规则ID（scm_supplier_risk_rule.id）',
  `rule_version_no` INT NOT NULL COMMENT '使用的规则版本号（版本快照）',
  `assessment_type` VARCHAR(32) NOT NULL
    COMMENT '评估类型：SCHEDULED/EVENT_TRIGGERED/MANUAL/DATA_CORRECTED',
  `assessment_score` DECIMAL(10,4) DEFAULT NULL COMMENT '加权风险分数（缺失全部指标时可为空）',
  `risk_level` VARCHAR(16) NOT NULL COMMENT '最终风险等级：LOW/MEDIUM/HIGH/CRITICAL',
  `hard_trigger_flag` INT NOT NULL DEFAULT 0 COMMENT '是否命中硬触发：1是0否',
  `hard_trigger_count` INT NOT NULL DEFAULT 0 COMMENT '命中硬触发数量',
  `previous_assessment_id` BIGINT DEFAULT NULL COMMENT '复评对应的上次评估ID',
  `assessment_snapshot` LONGTEXT NOT NULL COMMENT '评估完整快照JSON',
  `snapshot_schema_version` INT NOT NULL DEFAULT 1 COMMENT '快照结构版本',
  `snapshot_digest` VARCHAR(64) NOT NULL COMMENT '快照摘要（SHA-256）',
  `assessment_status` VARCHAR(24) NOT NULL DEFAULT 'COMPLETED'
    COMMENT '评估状态：CALCULATING/COMPLETED/REVIEW_REQUIRED/CONFIRMED/CANCELLED',
  `assessed_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '评估时间',
  `confirmed_by` BIGINT DEFAULT NULL COMMENT '确认人用户ID',
  `confirmed_at` DATETIME(3) DEFAULT NULL COMMENT '确认时间',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_risk_assessment_code` (`assessment_code`),
  KEY `idx_risk_assessment_target` (`target_type`, `target_id`, `assessed_at`),
  KEY `idx_risk_assessment_supplier` (`supplier_id`, `risk_level`, `assessment_status`),
  KEY `idx_risk_assessment_rule` (`rule_id`, `rule_version_no`),
  KEY `idx_risk_assessment_previous` (`previous_assessment_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商风险评估记录';

-- ---------- 5) 风险评估指标明细 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_risk_assessment_item` (
  `id` BIGINT NOT NULL COMMENT '评估指标明细主键ID，Snowflake',
  `assessment_id` BIGINT NOT NULL COMMENT '评估ID（scm_supplier_risk_assessment.id）',
  `dimension_code` VARCHAR(64) NOT NULL COMMENT '维度编码',
  `metric_code` VARCHAR(64) NOT NULL COMMENT '指标编码',
  `metric_name` VARCHAR(128) NOT NULL COMMENT '指标名称',
  `actual_value` DECIMAL(18,4) DEFAULT NULL COMMENT '指标实际值',
  `target_value` DECIMAL(18,4) DEFAULT NULL COMMENT '指标目标值',
  `metric_score` DECIMAL(10,4) DEFAULT NULL COMMENT '指标得分',
  `weight_snapshot` DECIMAL(10,4) NOT NULL COMMENT '指标权重快照',
  `weighted_score` DECIMAL(10,4) DEFAULT NULL COMMENT '加权得分',
  `data_status` VARCHAR(24) NOT NULL DEFAULT 'VALID'
    COMMENT '数据状态：VALID/NO_DATA/EXCLUDED/INVALID',
  `source_system` VARCHAR(32) DEFAULT NULL COMMENT '来源系统',
  `source_reference_id` VARCHAR(128) DEFAULT NULL COMMENT '来源数据引用ID',
  `source_version` VARCHAR(64) DEFAULT NULL COMMENT '来源数据版本',
  `metric_snapshot` LONGTEXT DEFAULT NULL COMMENT '指标数据快照JSON',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_risk_assessment_item` (`assessment_id`, `metric_code`),
  KEY `idx_risk_assessment_item_dim` (`assessment_id`, `dimension_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商风险评估指标明细';

-- ---------- 6) 风险事件 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_risk_event` (
  `id` BIGINT NOT NULL COMMENT '风险事件主键ID，Snowflake',
  `event_code` VARCHAR(48) NOT NULL COMMENT '风险事件编码，后端统一生成',
  `event_type` VARCHAR(48) NOT NULL COMMENT '风险事件类型',
  `target_type` VARCHAR(32) NOT NULL
    COMMENT '目标类型：SUPPLIER/MATERIAL/SOURCE/SOURCE_SITE/SUPPLIER_MATERIAL/SUPPLY_QUALIFICATION',
  `target_id` BIGINT NOT NULL COMMENT '目标ID',
  `supplier_id` BIGINT DEFAULT NULL COMMENT '供应商ID（scm_supplier.id）',
  `source_system` VARCHAR(32) NOT NULL COMMENT '来源系统（手工登记为MANUAL）',
  `source_event_id` VARCHAR(128) NOT NULL COMMENT '来源事件ID（来源系统+来源事件ID幂等）',
  `source_event_version` VARCHAR(64) DEFAULT NULL COMMENT '来源事件版本',
  `event_level` VARCHAR(16) NOT NULL COMMENT '事件等级：LOW/MEDIUM/HIGH/CRITICAL',
  `event_title` VARCHAR(200) NOT NULL COMMENT '事件标题',
  `event_description` VARCHAR(2000) DEFAULT NULL COMMENT '事件描述',
  `occurred_at` DATETIME(3) NOT NULL COMMENT '发生时间',
  `detected_at` DATETIME(3) NOT NULL COMMENT '发现时间',
  `event_status` VARCHAR(24) NOT NULL DEFAULT 'OPEN'
    COMMENT '事件状态：OPEN/UNDER_ASSESSMENT/ACTION_REQUIRED/PROCESSING/RESOLVED/CLOSED/CANCELLED',
  `hard_trigger_flag` INT NOT NULL DEFAULT 0 COMMENT '是否命中硬触发：1是0否',
  `evidence_file_id` BIGINT DEFAULT NULL COMMENT '证据文件ID',
  `closed_at` DATETIME(3) DEFAULT NULL COMMENT '关闭时间',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_risk_event_code` (`event_code`),
  UNIQUE KEY `uk_risk_event_source` (`source_system`, `source_event_id`),
  KEY `idx_risk_event_supplier` (`supplier_id`, `event_status`, `event_level`),
  KEY `idx_risk_event_target` (`target_type`, `target_id`, `event_status`),
  KEY `idx_risk_event_occurred` (`occurred_at`, `event_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商风险事件';

-- ---------- 7) 风险事件处理记录 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_risk_event_action` (
  `id` BIGINT NOT NULL COMMENT '处理记录主键ID，Snowflake',
  `risk_event_id` BIGINT NOT NULL COMMENT '风险事件ID（scm_supplier_risk_event.id）',
  `action_no` INT NOT NULL COMMENT '事件内处理序号',
  `action_type` VARCHAR(32) NOT NULL COMMENT '处理动作类型',
  `action_result` VARCHAR(24) NOT NULL COMMENT '处理结果：PENDING/IN_PROGRESS/COMPLETED/FAILED/CANCELLED/RECORDED',
  `action_description` VARCHAR(2000) DEFAULT NULL COMMENT '处理说明',
  `operator_type` VARCHAR(24) NOT NULL COMMENT '操作人类型：INTERNAL/SUPPLIER_PORTAL/SYSTEM/EXTERNAL',
  `operator_id` VARCHAR(128) NOT NULL COMMENT '操作人标识（内部为用户ID字符串，外部原样保留）',
  `operated_at` DATETIME(3) NOT NULL COMMENT '处理时间',
  `evidence_file_id` BIGINT DEFAULT NULL COMMENT '证据文件ID',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_risk_event_action_no` (`risk_event_id`, `action_no`),
  KEY `idx_risk_event_action_type` (`risk_event_id`, `action_type`),
  KEY `idx_risk_event_action_operator` (`operator_type`, `operator_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商风险事件处理记录';

-- ---------- 8) 风险事件与评估关联 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_risk_event_assessment_rel` (
  `id` BIGINT NOT NULL COMMENT '关联主键ID，Snowflake',
  `risk_event_id` BIGINT NOT NULL COMMENT '风险事件ID（scm_supplier_risk_event.id）',
  `assessment_id` BIGINT NOT NULL COMMENT '风险评估ID（scm_supplier_risk_assessment.id）',
  `relation_type` VARCHAR(32) NOT NULL COMMENT '关联类型（如MAIN/CONTRIBUTING/EXCLUDED）',
  `contribution_score` DECIMAL(10,4) DEFAULT NULL COMMENT '事件贡献分数',
  `included_flag` INT NOT NULL DEFAULT 1 COMMENT '是否纳入计分：1是0否',
  `exclusion_reason` VARCHAR(500) DEFAULT NULL COMMENT '排除原因',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_event_assessment_rel` (`risk_event_id`, `assessment_id`, `relation_type`),
  KEY `idx_assessment_event_rel` (`assessment_id`, `included_flag`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商风险事件与评估关联';

-- ---------- 9) 供应商暂停 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_suspension` (
  `id` BIGINT NOT NULL COMMENT '暂停主键ID，Snowflake',
  `suspension_code` VARCHAR(48) NOT NULL COMMENT '暂停编码，后端统一生成',
  `supplier_id` BIGINT NOT NULL COMMENT '供应商ID（scm_supplier.id）',
  `suspension_scope` VARCHAR(32) NOT NULL
    COMMENT '暂停范围：SUPPLIER/MATERIAL/SOURCE/SOURCE_SITE/SUPPLY_QUALIFICATION',
  `target_type` VARCHAR(32) NOT NULL COMMENT '暂停目标类型',
  `target_id` BIGINT DEFAULT NULL COMMENT '暂停目标ID',
  `suspension_reason_type` VARCHAR(32) NOT NULL COMMENT '暂停原因类型',
  `risk_event_id` BIGINT DEFAULT NULL COMMENT '关联风险事件ID',
  `risk_assessment_id` BIGINT DEFAULT NULL COMMENT '关联风险评估ID',
  `suspension_status` VARCHAR(24) NOT NULL DEFAULT 'PENDING_APPROVAL'
    COMMENT '暂停状态：PENDING_APPROVAL/ACTIVE/RELEASE_PENDING/RELEASED/REJECTED/CANCELLED',
  `approval_required` INT NOT NULL DEFAULT 1 COMMENT '是否需要审批：1是0否',
  `approved_by` BIGINT DEFAULT NULL COMMENT '审批人用户ID',
  `approved_at` DATETIME(3) DEFAULT NULL COMMENT '审批时间',
  `suspended_at` DATETIME(3) DEFAULT NULL COMMENT '暂停生效时间',
  `planned_restore_at` DATETIME(3) DEFAULT NULL COMMENT '计划恢复时间',
  `reinstated_at` DATETIME(3) DEFAULT NULL COMMENT '恢复时间',
  `suspension_reason` VARCHAR(2000) NOT NULL COMMENT '暂停原因',
  `created_by` BIGINT NOT NULL COMMENT '创建人用户ID',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_supplier_suspension_code` (`suspension_code`),
  KEY `idx_suspension_supplier` (`supplier_id`, `suspension_status`, `suspension_scope`),
  KEY `idx_suspension_scope_target` (`supplier_id`, `suspension_scope`, `target_id`),
  KEY `idx_suspension_risk_event` (`risk_event_id`),
  KEY `idx_suspension_risk_assessment` (`risk_assessment_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商暂停';

-- ---------- 10) 供应商暂停状态历史 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_suspension_history` (
  `id` BIGINT NOT NULL COMMENT '暂停历史主键ID，Snowflake',
  `suspension_id` BIGINT NOT NULL COMMENT '暂停ID（scm_supplier_suspension.id）',
  `transition_no` INT NOT NULL COMMENT '状态流转序号',
  `old_status` VARCHAR(24) DEFAULT NULL COMMENT '变更前状态（创建时为空）',
  `new_status` VARCHAR(24) NOT NULL COMMENT '变更后状态',
  `operation_type` VARCHAR(32) NOT NULL COMMENT '操作类型',
  `operator_id` BIGINT NOT NULL COMMENT '操作人用户ID',
  `operation_reason` VARCHAR(1000) DEFAULT NULL COMMENT '操作原因',
  `operated_at` DATETIME(3) NOT NULL COMMENT '操作时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_suspension_history_no` (`suspension_id`, `transition_no`),
  KEY `idx_suspension_history_status` (`suspension_id`, `new_status`),
  KEY `idx_suspension_history_operator` (`operator_id`, `operated_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商暂停状态历史';

-- ---------- 11) 供应商统一业务限制 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_business_restriction` (
  `id` BIGINT NOT NULL COMMENT '业务限制主键ID，Snowflake',
  `restriction_code` VARCHAR(48) NOT NULL COMMENT '业务限制编码，后端统一生成',
  `supplier_id` BIGINT NOT NULL COMMENT '供应商ID（scm_supplier.id）',
  `restriction_type` VARCHAR(32) NOT NULL COMMENT '限制类型',
  `target_type` VARCHAR(32) NOT NULL COMMENT '限制目标类型',
  `target_id` BIGINT DEFAULT NULL COMMENT '限制目标ID',
  `material_id` BIGINT DEFAULT NULL COMMENT '物料ID（material.id）',
  `source_id` BIGINT DEFAULT NULL COMMENT '生产来源主体ID',
  `source_site_id` BIGINT DEFAULT NULL COMMENT '生产地点ID',
  `receive_location_id` BIGINT DEFAULT NULL COMMENT '接收地点ID（gad_site.id）',
  `action_code` VARCHAR(32) NOT NULL COMMENT '限制动作编码',
  `source_type` VARCHAR(32) NOT NULL COMMENT '限制来源类型',
  `source_id_ref` VARCHAR(128) DEFAULT NULL COMMENT '限制来源记录标识',
  `rule_version` INT DEFAULT NULL COMMENT '规则版本',
  `restriction_status` VARCHAR(24) NOT NULL DEFAULT 'PENDING'
    COMMENT '限制状态：PENDING/ACTIVE/RELEASE_PENDING/RELEASED/EXPIRED/CANCELLED',
  `effective_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '生效时间',
  `expire_at` DATETIME(3) DEFAULT NULL COMMENT '失效时间',
  `release_at` DATETIME(3) DEFAULT NULL COMMENT '解除时间',
  `release_by` BIGINT DEFAULT NULL COMMENT '解除人用户ID',
  `release_reason` VARCHAR(1000) DEFAULT NULL COMMENT '解除原因',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_business_restriction_code` (`restriction_code`),
  KEY `idx_restriction_supplier` (`supplier_id`, `restriction_status`, `action_code`),
  KEY `idx_restriction_target` (`supplier_id`, `target_type`, `target_id`),
  KEY `idx_restriction_material` (`material_id`, `restriction_status`),
  KEY `idx_restriction_source` (`source_type`, `source_id_ref`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商统一业务限制';

-- ---------- 12) 供应商业务限制状态历史 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_business_restriction_history` (
  `id` BIGINT NOT NULL COMMENT '限制历史主键ID，Snowflake',
  `restriction_id` BIGINT NOT NULL COMMENT '业务限制ID（scm_supplier_business_restriction.id）',
  `transition_no` INT NOT NULL COMMENT '状态流转序号',
  `old_status` VARCHAR(24) DEFAULT NULL COMMENT '变更前状态（创建时为空）',
  `new_status` VARCHAR(24) NOT NULL COMMENT '变更后状态',
  `operation_type` VARCHAR(32) NOT NULL COMMENT '操作类型',
  `operator_id` BIGINT NOT NULL COMMENT '操作人用户ID',
  `operation_reason` VARCHAR(1000) DEFAULT NULL COMMENT '操作原因',
  `operated_at` DATETIME(3) NOT NULL COMMENT '操作时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_restriction_history_no` (`restriction_id`, `transition_no`),
  KEY `idx_restriction_history_status` (`restriction_id`, `new_status`),
  KEY `idx_restriction_history_operator` (`operator_id`, `operated_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商业务限制状态历史';

-- ---------- 13) 供应商采购影响 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_purchase_impact` (
  `id` BIGINT NOT NULL COMMENT '采购影响主键ID，Snowflake',
  `impact_code` VARCHAR(48) NOT NULL COMMENT '采购影响编码，后端统一生成',
  `supplier_id` BIGINT NOT NULL COMMENT '供应商ID（scm_supplier.id）',
  `source_system` VARCHAR(32) NOT NULL COMMENT '来源系统（如PUR）',
  `source_order_id` VARCHAR(128) NOT NULL COMMENT '来源订单ID',
  `source_order_version` VARCHAR(64) DEFAULT NULL COMMENT '来源订单版本',
  `risk_event_id` BIGINT DEFAULT NULL COMMENT '关联风险事件ID',
  `risk_assessment_id` BIGINT DEFAULT NULL COMMENT '关联风险评估ID',
  `restriction_id` BIGINT DEFAULT NULL COMMENT '关联业务限制ID',
  `impact_status` VARCHAR(24) NOT NULL DEFAULT 'REVIEW_REQUIRED'
    COMMENT '处置状态：CONTINUE/REVIEW_REQUIRED/SUSPENDED/CANCEL_REQUIRED',
  `impact_summary` VARCHAR(2000) DEFAULT NULL COMMENT '影响摘要',
  `evaluated_at` DATETIME(3) NOT NULL COMMENT '评估时间',
  `resolved_at` DATETIME(3) DEFAULT NULL COMMENT '处理完成时间',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) DEFAULT NULL COMMENT '修改时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_purchase_impact_code` (`impact_code`),
  KEY `idx_purchase_impact_supplier` (`supplier_id`, `impact_status`, `evaluated_at`),
  KEY `idx_purchase_impact_order` (`source_system`, `source_order_id`),
  KEY `idx_purchase_impact_risk_event` (`risk_event_id`),
  KEY `idx_purchase_impact_restriction` (`restriction_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商采购影响';

-- ---------- 14) 供应商采购影响明细 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_purchase_impact_item` (
  `id` BIGINT NOT NULL COMMENT '采购影响明细主键ID，Snowflake',
  `purchase_impact_id` BIGINT NOT NULL COMMENT '采购影响ID（scm_supplier_purchase_impact.id）',
  `source_order_line_id` VARCHAR(128) NOT NULL COMMENT '来源订单行ID',
  `source_order_line_no` VARCHAR(48) DEFAULT NULL COMMENT '来源订单行号',
  `material_id` BIGINT NOT NULL COMMENT '物料ID（material.id）',
  `supply_qualification_id` BIGINT DEFAULT NULL COMMENT '供货资格ID',
  `qualification_version_id` BIGINT DEFAULT NULL COMMENT '供货资格版本ID',
  `source_id` BIGINT DEFAULT NULL COMMENT '生产来源主体ID',
  `source_site_id` BIGINT DEFAULT NULL COMMENT '生产地点ID',
  `receive_location_id` BIGINT DEFAULT NULL COMMENT '接收地点ID',
  `ordered_quantity` DECIMAL(18,4) NOT NULL COMMENT '订单数量（快照）',
  `delivered_quantity` DECIMAL(18,4) NOT NULL COMMENT '已发货数量（快照）',
  `received_quantity` DECIMAL(18,4) NOT NULL COMMENT '已收货数量（快照）',
  `unfulfilled_quantity` DECIMAL(18,4) NOT NULL COMMENT '未履约数量（快照）',
  `impact_status` VARCHAR(24) NOT NULL DEFAULT 'REVIEW_REQUIRED'
    COMMENT '处置状态：CONTINUE/REVIEW_REQUIRED/SUSPENDED/CANCEL_REQUIRED',
  `decision_reason` VARCHAR(1000) DEFAULT NULL COMMENT '处置原因',
  `evaluated_at` DATETIME(3) NOT NULL COMMENT '评估时间',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_purchase_impact_item_line` (`purchase_impact_id`, `source_order_line_id`),
  KEY `idx_purchase_impact_item_material` (`material_id`, `impact_status`),
  KEY `idx_purchase_impact_item_qualification` (`supply_qualification_id`, `qualification_version_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商采购影响明细';
