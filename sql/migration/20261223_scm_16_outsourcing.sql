-- ============================================================================
-- 20261223_scm_16_outsourcing.sql
-- BORY SCM G16 供应商委外协同域 DDL（4 张表）
--   1) scm_outsourcing_order             委外协同订单主表
--   2) scm_outsourcing_progress          委外进度反馈
--   3) scm_outsourcing_material_feedback 委外物料交接反馈
--   4) scm_outsourcing_task_rel          委外协同订单与MES任务关系
--
-- 口径依据：
--   - SCM-00.13.12.9.7.12.6 G13-G16 逐表字段最终审计（G16 部分，字段权威）
--   - PUR 是采购订单及订单行权威来源，SCM 不创建第二套采购订单，不同步覆盖 PUR
--   - 委外订单按 source_system + source_order_id + source_order_line_id 行粒度唯一，旧版本拒绝覆盖
--   - 进度反馈允许多轮，同订单同轮次唯一；外部请求按 source_request_id 幂等
--   - 进度审核不直接篡改 MES 生产完成数量，completed_quantity_snapshot 仅保存快照
--   - MES 是生产任务与执行权威，SCM 只建立订单与多任务关系；同订单同任务唯一，任务可关联多订单
--   - 物料交接反馈按 source_system + source_event_id 幂等，不更新订单累计发货量或库存
--   - MySQL 8.x/9.x、InnoDB、utf8mb4、utf8mb4_0900_ai_ci，不使用物理外键
--   - 主键 BIGINT Snowflake（应用生成），不使用自增
--   - 幂等：CREATE TABLE IF NOT EXISTS；重复执行跳过已存在表
--
-- 回滚（确认无业务数据后手工执行）：
--   DROP TABLE IF EXISTS scm_outsourcing_task_rel;
--   DROP TABLE IF EXISTS scm_outsourcing_material_feedback;
--   DROP TABLE IF EXISTS scm_outsourcing_progress;
--   DROP TABLE IF EXISTS scm_outsourcing_order;
-- ============================================================================
SET NAMES utf8mb4;

-- ---------- 1) 委外协同订单主表 ----------
CREATE TABLE IF NOT EXISTS `scm_outsourcing_order` (
  `id` BIGINT NOT NULL COMMENT '主键ID，Snowflake',
  `outsourcing_code` VARCHAR(48) NOT NULL COMMENT '委外协同编号，后端统一生成',
  `source_system` VARCHAR(32) NOT NULL DEFAULT 'PUR' COMMENT '来源系统，默认PUR',
  `source_order_id` VARCHAR(128) NOT NULL COMMENT 'PUR订单ID',
  `source_order_code` VARCHAR(64) NOT NULL COMMENT 'PUR订单编号快照',
  `source_order_line_id` VARCHAR(128) DEFAULT NULL COMMENT 'PUR订单行ID',
  `source_version` VARCHAR(64) NOT NULL COMMENT 'PUR订单版本',
  `supplier_id` BIGINT NOT NULL COMMENT '供应商ID（scm_supplier.id）',
  `source_id` BIGINT DEFAULT NULL COMMENT '生产来源主体ID',
  `source_site_id` BIGINT DEFAULT NULL COMMENT '生产地点ID',
  `material_id` BIGINT DEFAULT NULL COMMENT '物料ID',
  `outsourcing_type` VARCHAR(32) NOT NULL COMMENT '委外类型：PROCESSING/ASSEMBLY/SURFACE_TREATMENT/HEAT_TREATMENT/OTHER',
  `planned_quantity` DECIMAL(20,6) NOT NULL COMMENT '计划委外数量',
  `completed_quantity_snapshot` DECIMAL(20,6) NOT NULL DEFAULT 0.000000 COMMENT 'MES完成数量快照',
  `planned_start_at` DATETIME(3) DEFAULT NULL COMMENT '计划开始时间',
  `planned_finish_at` DATETIME(3) DEFAULT NULL COMMENT '计划完成时间',
  `actual_finish_at` DATETIME(3) DEFAULT NULL COMMENT '实际完成时间',
  `collaboration_status` VARCHAR(32) NOT NULL
    COMMENT '协同状态：WAITING_CONFIRMATION/CONFIRMED/IN_PROGRESS/PARTIALLY_COMPLETED/COMPLETED/EXCEPTION/CLOSED/CANCELLED',
  `last_progress_at` DATETIME(3) DEFAULT NULL COMMENT '最近进度反馈时间',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) DEFAULT NULL COMMENT '更新时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_outsourcing_order_code` (`outsourcing_code`),
  UNIQUE KEY `uk_outsourcing_source_line` (`source_system`, `source_order_id`, `source_order_line_id`),
  KEY `idx_outsourcing_supplier` (`supplier_id`, `collaboration_status`),
  KEY `idx_outsourcing_order_date` (`planned_finish_at`, `collaboration_status`),
  KEY `idx_outsourcing_sync` (`source_system`, `source_order_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商委外协同订单主表';

-- ---------- 2) 委外进度反馈 ----------
CREATE TABLE IF NOT EXISTS `scm_outsourcing_progress` (
  `id` BIGINT NOT NULL COMMENT '主键ID，Snowflake',
  `progress_code` VARCHAR(48) NOT NULL COMMENT '进度反馈编号，后端统一生成',
  `outsourcing_order_id` BIGINT NOT NULL COMMENT '委外协同订单ID',
  `supplier_id` BIGINT NOT NULL COMMENT '供应商ID',
  `progress_round` INT NOT NULL COMMENT '反馈轮次（同订单内递增）',
  `progress_stage` VARCHAR(32) NOT NULL
    COMMENT '进度阶段：NOT_STARTED/MATERIAL_PREPARATION/PROCESSING/QUALITY_CHECK/COMPLETED/SHIPPING/RECEIVED',
  `planned_quantity` DECIMAL(20,6) DEFAULT NULL COMMENT '计划数量',
  `completed_quantity` DECIMAL(20,6) DEFAULT NULL COMMENT '累计完成数量声明',
  `reported_quantity` DECIMAL(20,6) NOT NULL COMMENT '本次汇报数量',
  `expected_finish_at` DATETIME(3) DEFAULT NULL COMMENT '预计完成时间',
  `actual_finish_at` DATETIME(3) DEFAULT NULL COMMENT '实际完成时间',
  `progress_description` VARCHAR(2000) DEFAULT NULL COMMENT '进度说明',
  `delay_flag` TINYINT NOT NULL DEFAULT 0 COMMENT '是否延期：0否1是',
  `delay_reason` VARCHAR(1000) DEFAULT NULL COMMENT '延期原因',
  `source_request_id` VARCHAR(128) DEFAULT NULL COMMENT '外部进度请求ID',
  `submitted_by_type` VARCHAR(24) NOT NULL COMMENT '提交人类型：INTERNAL/SUPPLIER/SYSTEM',
  `submitted_by_id` VARCHAR(128) NOT NULL COMMENT '提交人标识',
  `submitted_at` DATETIME(3) NOT NULL COMMENT '提交时间',
  `review_status` VARCHAR(24) NOT NULL COMMENT '审核状态：SUBMITTED/ACCEPTED/REJECTED',
  `reviewed_by` BIGINT DEFAULT NULL COMMENT '审核人用户ID',
  `reviewed_at` DATETIME(3) DEFAULT NULL COMMENT '审核时间',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_outsourcing_progress_code` (`progress_code`),
  UNIQUE KEY `uk_outsourcing_progress_round` (`outsourcing_order_id`, `progress_round`),
  UNIQUE KEY `uk_outsourcing_progress_request` (`outsourcing_order_id`, `source_request_id`),
  KEY `idx_outsourcing_progress_order` (`outsourcing_order_id`, `submitted_at`),
  KEY `idx_outsourcing_progress_status` (`review_status`, `submitted_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商委外进度反馈';

-- ---------- 3) 委外物料交接反馈 ----------
CREATE TABLE IF NOT EXISTS `scm_outsourcing_material_feedback` (
  `id` BIGINT NOT NULL COMMENT '主键ID，Snowflake',
  `feedback_code` VARCHAR(48) NOT NULL COMMENT '物料反馈编号，后端统一生成',
  `outsourcing_order_id` BIGINT NOT NULL COMMENT '委外协同订单ID',
  `supplier_id` BIGINT NOT NULL COMMENT '供应商ID',
  `material_id` BIGINT NOT NULL COMMENT '物料ID',
  `material_code_snapshot` VARCHAR(64) NOT NULL COMMENT '物料编码快照',
  `feedback_type` VARCHAR(24) NOT NULL
    COMMENT '反馈类型：MATERIAL_ISSUE/MATERIAL_RECEIPT/MATERIAL_RETURN/FINISHED_RECEIPT/MATERIAL_ADJUSTMENT',
  `source_system` VARCHAR(32) DEFAULT NULL COMMENT '来源系统',
  `source_event_id` VARCHAR(128) DEFAULT NULL COMMENT '外部事件ID',
  `source_document_id` VARCHAR(128) DEFAULT NULL COMMENT '来源单据ID',
  `wms_transaction_id` VARCHAR(128) DEFAULT NULL COMMENT 'WMS事务ID',
  `batch_no` VARCHAR(64) DEFAULT NULL COMMENT '批次号',
  `feedback_quantity` DECIMAL(20,6) NOT NULL COMMENT '交接数量',
  `unit_code` VARCHAR(24) NOT NULL COMMENT '单位',
  `feedback_status` VARCHAR(24) NOT NULL COMMENT '反馈状态：SUBMITTED/PROCESSED/REJECTED',
  `occurred_at` DATETIME(3) NOT NULL COMMENT '发生时间',
  `submitted_by_type` VARCHAR(24) NOT NULL COMMENT '提交人类型',
  `submitted_by_id` VARCHAR(128) NOT NULL COMMENT '提交人标识',
  `feedback_snapshot` JSON DEFAULT NULL COMMENT '来源快照',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_outsourcing_material_code` (`feedback_code`),
  UNIQUE KEY `uk_outsourcing_material_event` (`source_system`, `source_event_id`),
  KEY `idx_outsourcing_material_order` (`outsourcing_order_id`, `material_id`),
  KEY `idx_outsourcing_material_supplier` (`supplier_id`, `occurred_at`),
  KEY `idx_outsourcing_material_time` (`occurred_at`, `feedback_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商委外物料交接反馈';

-- ---------- 4) 委外协同订单与MES任务关系 ----------
CREATE TABLE IF NOT EXISTS `scm_outsourcing_task_rel` (
  `id` BIGINT NOT NULL COMMENT '主键ID，Snowflake',
  `outsourcing_order_id` BIGINT NOT NULL COMMENT '委外协同订单ID',
  `source_system` VARCHAR(32) NOT NULL DEFAULT 'MES' COMMENT '任务来源系统，默认MES',
  `mes_task_id` VARCHAR(128) NOT NULL COMMENT 'MES任务ID',
  `mes_task_code` VARCHAR(64) DEFAULT NULL COMMENT 'MES任务编号快照',
  `mes_task_version` VARCHAR(64) DEFAULT NULL COMMENT 'MES任务版本',
  `relation_type` VARCHAR(24) NOT NULL COMMENT '关系类型：PRIMARY/SPLIT/SUPPLEMENT',
  `related_quantity` DECIMAL(20,6) DEFAULT NULL COMMENT '关联数量',
  `relation_status` VARCHAR(24) NOT NULL COMMENT '关系状态：ACTIVE/REMOVED',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_outsourcing_task_rel` (`outsourcing_order_id`, `mes_task_id`),
  KEY `idx_outsourcing_task_mes` (`mes_task_id`, `outsourcing_order_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM委外协同订单与MES任务关系';
