-- ============================================================================
-- 20261223_scm_10_supplier_performance.sql
-- BORY SCM G10 供应商绩效管理域 DDL（6 张表）
--   1) scm_supplier_performance_rule          绩效评价规则（版本化）
--   2) scm_supplier_performance_rule_item     绩效评价规则指标
--   3) scm_supplier_performance_assessment    绩效评价主表（正式评价冻结历史）
--   4) scm_supplier_performance_metric        绩效指标结果明细
--   5) scm_supplier_performance_snapshot      绩效数据采集快照
--   6) scm_supplier_performance_adjustment    绩效人工调整记录
--
-- 口径依据：
--   - SCM-00.13.12.9.7.12.5 G10-G12 逐表字段最终审计（G10 部分，字段权威）
--   - 绩效评价、风险等级、供应商管理等级、采购策略、采购份额为五个独立概念
--   - 评价冻结规则版本、周期、原始指标、计算结果及来源版本
--   - 缺失指标按 NO_DATA/EXCLUDED/INVALID/MANUAL 记录，不按零分扣减
--   - 人工调整只追加独立记录，不覆盖客观指标及历史评价
--   - 正式评价（APPROVED 且未作废）通过生成列 effective_supplier_id 实现条件唯一
--   - 不写 PUR/WMS/QMS 原始业务数据表，来源事实以来源模块为权威
--   - MySQL 8.x/9.x、InnoDB、utf8mb4、utf8mb4_0900_ai_ci，不使用物理外键
--   - 主键 BIGINT Snowflake（应用生成），不使用自增
--   - 幂等：CREATE TABLE IF NOT EXISTS；重复执行跳过已存在表
--
-- 回滚（确认无业务数据后手工执行）：
--   DROP TABLE IF EXISTS scm_supplier_performance_adjustment;
--   DROP TABLE IF EXISTS scm_supplier_performance_snapshot;
--   DROP TABLE IF EXISTS scm_supplier_performance_metric;
--   DROP TABLE IF EXISTS scm_supplier_performance_assessment;
--   DROP TABLE IF EXISTS scm_supplier_performance_rule_item;
--   DROP TABLE IF EXISTS scm_supplier_performance_rule;
-- ============================================================================
SET NAMES utf8mb4;

-- ---------- 1) 绩效评价规则 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_performance_rule` (
  `id` BIGINT NOT NULL COMMENT '规则主键ID，Snowflake',
  `rule_code` VARCHAR(48) NOT NULL COMMENT '规则编码（同编码多版本）',
  `rule_name` VARCHAR(128) NOT NULL COMMENT '规则名称',
  `version_no` INT NOT NULL DEFAULT 1 COMMENT '规则版本号',
  `assessment_scope` VARCHAR(24) NOT NULL
    COMMENT '评价范围：SUPPLIER/SUPPLIER_MATERIAL/SOURCE/SOURCE_SITE',
  `business_scope_code` VARCHAR(48) DEFAULT 'ALL' COMMENT '合作业务范围，ALL表示全部',
  `assessment_cycle` VARCHAR(24) NOT NULL COMMENT '评价周期：MONTHLY/QUARTERLY/ANNUAL/CUSTOM',
  `minimum_completeness` DECIMAL(8,4) NOT NULL DEFAULT 0.8000 COMMENT '最低数据完整度（0到1）',
  `allow_partial_assessment` TINYINT NOT NULL DEFAULT 0 COMMENT '是否允许部分评价：1是0否',
  `effective_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '生效时间',
  `expire_at` DATETIME(3) DEFAULT NULL COMMENT '失效时间',
  `rule_status` VARCHAR(24) NOT NULL DEFAULT 'DRAFT'
    COMMENT '规则状态：DRAFT/ACTIVE/SUPERSEDED/DISABLED',
  `description` VARCHAR(1000) DEFAULT NULL COMMENT '规则说明',
  `created_by` BIGINT NOT NULL COMMENT '创建人用户ID',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_perf_rule_version` (`rule_code`, `version_no`),
  KEY `idx_perf_rule_status` (`rule_status`, `assessment_scope`, `assessment_cycle`),
  KEY `idx_perf_rule_code_status` (`rule_code`, `rule_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商绩效评价规则';

-- ---------- 2) 绩效评价指标 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_performance_rule_item` (
  `id` BIGINT NOT NULL COMMENT '规则指标主键ID，Snowflake',
  `rule_id` BIGINT NOT NULL COMMENT '规则ID（scm_supplier_performance_rule.id）',
  `dimension_code` VARCHAR(32) NOT NULL
    COMMENT '评价维度：QUALITY/DELIVERY/COST/SERVICE/COOPERATION',
  `metric_code` VARCHAR(48) NOT NULL COMMENT '指标编码',
  `metric_name` VARCHAR(128) NOT NULL COMMENT '指标名称',
  `metric_weight` DECIMAL(12,6) NOT NULL COMMENT '指标权重（同一规则合计必须为1）',
  `scoring_method` VARCHAR(32) NOT NULL DEFAULT 'SCORE'
    COMMENT '评分方法：SCORE/RATIO/BOOLEAN/THRESHOLD',
  `target_value` DECIMAL(20,8) DEFAULT NULL COMMENT '目标值',
  `warning_threshold` DECIMAL(20,8) DEFAULT NULL COMMENT '预警阈值',
  `qualified_threshold` DECIMAL(20,8) DEFAULT NULL COMMENT '合格阈值',
  `excellent_threshold` DECIMAL(20,8) DEFAULT NULL COMMENT '优秀阈值',
  `data_source` VARCHAR(32) NOT NULL DEFAULT 'SCM'
    COMMENT '数据来源：QMS/PUR/WMS/FMS/MES/SCM/ERP/OTHER',
  `source_metric_code` VARCHAR(64) DEFAULT NULL COMMENT '来源指标编码',
  `missing_strategy` VARCHAR(24) NOT NULL DEFAULT 'REVIEW_REQUIRED'
    COMMENT '缺失数据处理策略：EXCLUDE/REVIEW_REQUIRED',
  `is_enabled` TINYINT NOT NULL DEFAULT 1 COMMENT '是否启用：1是0否',
  `sort_order` INT NOT NULL DEFAULT 1 COMMENT '排序号',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_perf_rule_item_metric` (`rule_id`, `metric_code`),
  KEY `idx_perf_rule_item_rule` (`rule_id`, `sort_order`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商绩效评价规则指标';

-- ---------- 3) 绩效评价主表 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_performance_assessment` (
  `id` BIGINT NOT NULL COMMENT '绩效评价主键ID，Snowflake',
  `assessment_code` VARCHAR(48) NOT NULL COMMENT '评价编号，后端统一生成',
  `supplier_id` BIGINT NOT NULL COMMENT '供应商ID（scm_supplier.id）',
  `assessment_scope` VARCHAR(24) NOT NULL
    COMMENT '评价范围：SUPPLIER/SUPPLIER_MATERIAL/SOURCE/SOURCE_SITE',
  `business_scope_code` VARCHAR(48) DEFAULT 'ALL' COMMENT '业务范围，ALL表示全部',
  `assessment_cycle` VARCHAR(24) NOT NULL COMMENT '周期类型：MONTHLY/QUARTERLY/ANNUAL/CUSTOM',
  `period_start` DATE NOT NULL COMMENT '评价周期开始日期',
  `period_end` DATE NOT NULL COMMENT '评价周期结束日期',
  `rule_id` BIGINT NOT NULL COMMENT '评价规则ID（scm_supplier_performance_rule.id）',
  `rule_version_no` INT NOT NULL COMMENT '冻结的规则版本号',
  `quality_score` DECIMAL(10,4) DEFAULT NULL COMMENT '质量维度得分',
  `delivery_score` DECIMAL(10,4) DEFAULT NULL COMMENT '交付维度得分',
  `cost_score` DECIMAL(10,4) DEFAULT NULL COMMENT '成本维度得分',
  `service_score` DECIMAL(10,4) DEFAULT NULL COMMENT '服务维度得分',
  `cooperation_score` DECIMAL(10,4) DEFAULT NULL COMMENT '配合维度得分',
  `total_score` DECIMAL(10,4) DEFAULT NULL COMMENT '综合得分（缺失全部指标时可为空）',
  `performance_grade` VARCHAR(8) DEFAULT NULL COMMENT '绩效等级：A/B/C/D/E',
  `data_completeness` DECIMAL(8,4) NOT NULL DEFAULT 0.0000 COMMENT '数据完整度（0到1）',
  `included_metric_count` INT NOT NULL DEFAULT 0 COMMENT '纳入指标数',
  `excluded_metric_count` INT NOT NULL DEFAULT 0 COMMENT '排除指标数',
  `previous_assessment_id` BIGINT DEFAULT NULL COMMENT '上期评价ID（复评关联）',
  `assessment_status` VARCHAR(24) NOT NULL DEFAULT 'COMPLETED'
    COMMENT '评价状态：COMPLETED/REVIEW_REQUIRED/APPROVED/VOIDED',
  `assessed_at` DATETIME(3) DEFAULT NULL COMMENT '评价计算时间',
  `reviewed_by` BIGINT DEFAULT NULL COMMENT '审核/确认人用户ID',
  `reviewed_at` DATETIME(3) DEFAULT NULL COMMENT '审核时间',
  `confirmed_at` DATETIME(3) DEFAULT NULL COMMENT '正式确认时间',
  `is_voided` TINYINT NOT NULL DEFAULT 0 COMMENT '是否已作废：1是0否',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `effective_supplier_id` BIGINT GENERATED ALWAYS AS (
    CASE WHEN `assessment_status` = 'APPROVED' AND `is_voided` = 0 THEN `supplier_id` ELSE NULL END
  ) STORED COMMENT '正式有效评价供应商ID（生成列，用于条件唯一）',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_perf_assessment_code` (`assessment_code`),
  UNIQUE KEY `uk_perf_assessment_effective` (`effective_supplier_id`, `assessment_scope`,
    `business_scope_code`, `period_start`, `period_end`),
  KEY `idx_perf_assessment_supplier` (`supplier_id`, `assessment_status`, `period_end`),
  KEY `idx_perf_assessment_rule` (`rule_id`, `rule_version_no`),
  KEY `idx_perf_assessment_previous` (`previous_assessment_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商绩效评价主表';

-- ---------- 4) 绩效指标结果明细 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_performance_metric` (
  `id` BIGINT NOT NULL COMMENT '指标结果主键ID，Snowflake',
  `assessment_id` BIGINT NOT NULL COMMENT '绩效评价ID（scm_supplier_performance_assessment.id）',
  `dimension_code` VARCHAR(32) NOT NULL COMMENT '评价维度',
  `metric_code` VARCHAR(48) NOT NULL COMMENT '指标编码',
  `metric_name` VARCHAR(128) NOT NULL COMMENT '指标名称',
  `actual_value` DECIMAL(20,8) DEFAULT NULL COMMENT '指标实际值',
  `target_value` DECIMAL(20,8) DEFAULT NULL COMMENT '指标目标值',
  `metric_score` DECIMAL(10,4) DEFAULT NULL COMMENT '指标得分',
  `weight_snapshot` DECIMAL(12,6) NOT NULL COMMENT '指标权重快照',
  `weighted_score` DECIMAL(10,4) DEFAULT NULL COMMENT '加权得分',
  `data_status` VARCHAR(24) NOT NULL DEFAULT 'VALID'
    COMMENT '数据状态：VALID/NO_DATA/EXCLUDED/INVALID/MANUAL',
  `source_system` VARCHAR(32) DEFAULT NULL COMMENT '来源系统',
  `source_metric_code` VARCHAR(64) DEFAULT NULL COMMENT '来源指标编码',
  `source_reference_id` VARCHAR(128) DEFAULT NULL COMMENT '来源记录ID',
  `source_version` VARCHAR(64) DEFAULT NULL COMMENT '来源数据版本',
  `calculation_snapshot` LONGTEXT DEFAULT NULL COMMENT '指标计算快照JSON',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_perf_metric_assessment` (`assessment_id`, `metric_code`),
  KEY `idx_perf_metric_dimension` (`assessment_id`, `dimension_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商绩效指标结果明细';

-- ---------- 5) 绩效数据采集快照 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_performance_snapshot` (
  `id` BIGINT NOT NULL COMMENT '采集快照主键ID，Snowflake',
  `assessment_id` BIGINT NOT NULL COMMENT '绩效评价ID',
  `collection_batch_id` VARCHAR(64) NOT NULL COMMENT '采集批次标识（初次采集/补采/纠错重采/复评）',
  `metric_code` VARCHAR(48) NOT NULL COMMENT '指标编码',
  `source_system` VARCHAR(32) NOT NULL COMMENT '来源系统',
  `source_reference_type` VARCHAR(48) NOT NULL COMMENT '来源记录类型',
  `source_reference_id` VARCHAR(128) NOT NULL COMMENT '来源记录ID',
  `source_version` VARCHAR(64) DEFAULT NULL COMMENT '来源数据版本',
  `source_event_id` VARCHAR(128) DEFAULT NULL COMMENT '来源事件ID',
  `included_flag` TINYINT NOT NULL DEFAULT 1 COMMENT '是否纳入评价：1是0否',
  `exclusion_reason` VARCHAR(500) DEFAULT NULL COMMENT '排除原因',
  `raw_value` DECIMAL(20,8) DEFAULT NULL COMMENT '原始指标值',
  `normalized_value` DECIMAL(20,8) DEFAULT NULL COMMENT '标准化值',
  `snapshot_data` LONGTEXT DEFAULT NULL COMMENT '来源数据快照JSON',
  `collected_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '采集时间',
  `source_version_key` VARCHAR(64) GENERATED ALWAYS AS (COALESCE(`source_version`, '')) STORED
    COMMENT '来源版本规范键（空值归一，用于来源去重）',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_perf_snapshot_source` (`assessment_id`, `source_system`, `source_reference_id`,
    `source_version_key`),
  KEY `idx_perf_snapshot_assessment` (`assessment_id`, `metric_code`),
  KEY `idx_perf_snapshot_batch` (`collection_batch_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商绩效数据采集快照';

-- ---------- 6) 绩效人工调整记录 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_performance_adjustment` (
  `id` BIGINT NOT NULL COMMENT '调整记录主键ID，Snowflake',
  `adjustment_code` VARCHAR(48) NOT NULL COMMENT '调整编号，后端统一生成',
  `assessment_id` BIGINT NOT NULL COMMENT '绩效评价ID',
  `metric_id` BIGINT DEFAULT NULL COMMENT '指标结果ID（指标级调整时填写）',
  `adjustment_type` VARCHAR(32) NOT NULL
    COMMENT '调整类型：METRIC_ADJUSTMENT/TOTAL_ADJUSTMENT/GRADE_ADJUSTMENT',
  `original_value` DECIMAL(20,8) DEFAULT NULL COMMENT '调整前原值',
  `adjusted_value` DECIMAL(20,8) DEFAULT NULL COMMENT '调整后值',
  `adjustment_reason` VARCHAR(1000) NOT NULL COMMENT '调整原因',
  `evidence_file_id` BIGINT DEFAULT NULL COMMENT '证据文件ID',
  `adjustment_status` VARCHAR(24) NOT NULL DEFAULT 'PENDING'
    COMMENT '调整状态：PENDING/APPROVED/REJECTED',
  `applicant_id` BIGINT NOT NULL COMMENT '申请人用户ID',
  `reviewed_by` BIGINT DEFAULT NULL COMMENT '审核人用户ID',
  `reviewed_at` DATETIME(3) DEFAULT NULL COMMENT '审核时间',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_perf_adjustment_code` (`adjustment_code`),
  KEY `idx_perf_adjustment_assessment` (`assessment_id`, `adjustment_status`),
  KEY `idx_perf_adjustment_metric` (`metric_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商绩效人工调整记录';
