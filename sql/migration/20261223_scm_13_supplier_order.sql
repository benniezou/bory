-- ============================================================================
-- 20261223_scm_13_supplier_order.sql
-- BORY SCM G13 供应商采购订单协同域 DDL（4 张表）
--   1) scm_supplier_order                      供应商订单协同主表
--   2) scm_supplier_order_line                 供应商订单协同行项目
--   3) scm_supplier_order_confirmation         供应商订单确认主表
--   4) scm_supplier_order_confirmation_line    供应商订单确认明细
--
-- 口径依据：
--   - SCM-00.13.12.9.7.12.6 G13-G16 逐表字段最终审计（G13 部分，字段权威）
--   - PUR 是采购订单及订单行权威来源，SCM 不创建第二套采购订单
--   - 供应商确认不直接修改 PUR 正式订单，确认明细数量为单次确认数量
--   - 订单同步按 source_system + source_order_id 唯一，旧版本拒绝覆盖
--   - 确认单允许多轮，同订单同轮次唯一；外部请求按 source_system + source_request_id 幂等
--   - 不重复建立第二套订单行累计数量约束，由事务维护累计确认数量
--   - MySQL 8.x/9.x、InnoDB、utf8mb4、utf8mb4_0900_ai_ci，不使用物理外键
--   - 主键 BIGINT Snowflake（应用生成），不使用自增
--   - 幂等：CREATE TABLE IF NOT EXISTS；重复执行跳过已存在表
--
-- 回滚（确认无业务数据后手工执行）：
--   DROP TABLE IF EXISTS scm_supplier_order_confirmation_line;
--   DROP TABLE IF EXISTS scm_supplier_order_confirmation;
--   DROP TABLE IF EXISTS scm_supplier_order_line;
--   DROP TABLE IF EXISTS scm_supplier_order;
-- ============================================================================
SET NAMES utf8mb4;

-- ---------- 1) 供应商订单协同主表 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_order` (
  `id` BIGINT NOT NULL COMMENT '主键ID，Snowflake',
  `scm_order_code` VARCHAR(48) NOT NULL COMMENT 'SCM协同编号，后端统一生成',
  `source_system` VARCHAR(32) NOT NULL DEFAULT 'PUR' COMMENT '来源系统，默认PUR',
  `source_order_id` VARCHAR(128) NOT NULL COMMENT 'PUR订单ID',
  `source_order_code` VARCHAR(64) NOT NULL COMMENT 'PUR订单编号快照',
  `source_version` VARCHAR(64) NOT NULL COMMENT 'PUR订单版本',
  `supplier_id` BIGINT NOT NULL COMMENT '供应商ID（scm_supplier.id）',
  `supplier_code_snapshot` VARCHAR(48) NOT NULL COMMENT '供应商编码快照',
  `supplier_name_snapshot` VARCHAR(200) NOT NULL COMMENT '供应商名称快照',
  `order_type` VARCHAR(32) NOT NULL COMMENT '采购订单类型快照',
  `currency_code` VARCHAR(8) NOT NULL COMMENT '币种',
  `order_amount_snapshot` DECIMAL(20,6) DEFAULT NULL COMMENT '订单金额快照',
  `order_date` DATE NOT NULL COMMENT '订单日期',
  `requested_delivery_date` DATE DEFAULT NULL COMMENT '要求交付日期',
  `order_status_snapshot` VARCHAR(32) NOT NULL COMMENT 'PUR订单状态快照',
  `collaboration_status` VARCHAR(32) NOT NULL
    COMMENT '协同状态：PENDING_CONFIRMATION/CONFIRMED/PARTIAL_CONFIRMED/CHANGE_REQUESTED/REJECTED/CANCELLED/CLOSED',
  `last_synced_at` DATETIME(3) DEFAULT NULL COMMENT '最近同步时间',
  `source_digest` CHAR(64) DEFAULT NULL COMMENT '来源摘要',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) DEFAULT NULL COMMENT '更新时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_supplier_order_code` (`scm_order_code`),
  UNIQUE KEY `uk_supplier_order_source` (`source_system`, `source_order_id`),
  KEY `idx_supplier_order_supplier` (`supplier_id`, `order_status_snapshot`, `order_date`),
  KEY `idx_supplier_order_source_version` (`source_system`, `source_order_id`, `source_version`),
  KEY `idx_supplier_order_sync` (`last_synced_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商订单协同主表';

-- ---------- 2) 供应商订单协同行项目 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_order_line` (
  `id` BIGINT NOT NULL COMMENT '主键ID，Snowflake',
  `supplier_order_id` BIGINT NOT NULL COMMENT 'SCM协同订单ID',
  `source_order_line_id` VARCHAR(128) NOT NULL COMMENT 'PUR订单行ID',
  `source_order_line_no` VARCHAR(48) NOT NULL COMMENT 'PUR订单行号',
  `material_id` BIGINT NOT NULL COMMENT 'BORY物料ID',
  `material_code_snapshot` VARCHAR(64) NOT NULL COMMENT '物料编码快照',
  `material_name_snapshot` VARCHAR(200) NOT NULL COMMENT '物料名称快照',
  `specification_snapshot` VARCHAR(500) DEFAULT NULL COMMENT '规格快照',
  `unit_code` VARCHAR(24) NOT NULL COMMENT '采购单位',
  `order_quantity` DECIMAL(20,6) NOT NULL COMMENT '订单数量',
  `confirmed_quantity` DECIMAL(20,6) NOT NULL DEFAULT 0.000000 COMMENT '累计已确认数量',
  `delivered_quantity` DECIMAL(20,6) NOT NULL DEFAULT 0.000000 COMMENT '已通知发货数量',
  `received_quantity_snapshot` DECIMAL(20,6) NOT NULL DEFAULT 0.000000 COMMENT '已收货数量快照',
  `requested_delivery_date` DATE DEFAULT NULL COMMENT '要求交期',
  `confirmed_delivery_date` DATE DEFAULT NULL COMMENT '供应商确认交期',
  `source_id` BIGINT DEFAULT NULL COMMENT '生产来源主体ID',
  `source_site_id` BIGINT DEFAULT NULL COMMENT '生产地点ID',
  `supply_qualification_id` BIGINT DEFAULT NULL COMMENT '供货资格ID',
  `qualification_version_id` BIGINT DEFAULT NULL COMMENT '资格版本ID',
  `receive_location_id` BIGINT NOT NULL COMMENT 'BORY接收地点ID',
  `line_status_snapshot` VARCHAR(32) NOT NULL COMMENT '订单行状态快照',
  `source_version` VARCHAR(64) NOT NULL COMMENT '来源版本',
  `updated_at` DATETIME(3) DEFAULT NULL COMMENT '更新时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_supplier_order_line_source` (`supplier_order_id`, `source_order_line_id`),
  KEY `idx_order_line_material` (`material_id`, `supplier_order_id`),
  KEY `idx_order_line_delivery` (`supplier_order_id`, `requested_delivery_date`),
  KEY `idx_order_line_qualification` (`supply_qualification_id`, `qualification_version_id`),
  KEY `idx_order_line_source` (`source_order_line_id`, `source_version`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商订单协同行项目';

-- ---------- 3) 供应商订单确认主表 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_order_confirmation` (
  `id` BIGINT NOT NULL COMMENT '主键ID，Snowflake',
  `confirmation_code` VARCHAR(48) NOT NULL COMMENT '确认编号，后端统一生成',
  `supplier_order_id` BIGINT NOT NULL COMMENT 'SCM订单ID',
  `supplier_id` BIGINT NOT NULL COMMENT '供应商ID',
  `confirmation_round` INT NOT NULL COMMENT '确认轮次（同订单内递增）',
  `confirmation_type` VARCHAR(24) NOT NULL COMMENT '确认类型：FULL/PARTIAL/REJECT/CHANGE_REQUEST',
  `confirmation_status` VARCHAR(24) NOT NULL COMMENT '确认状态：SUBMITTED/ACCEPTED/REJECTED',
  `source_request_id` VARCHAR(128) DEFAULT NULL COMMENT '外部请求ID',
  `source_system` VARCHAR(32) DEFAULT NULL COMMENT '请求来源',
  `supplier_message` VARCHAR(2000) DEFAULT NULL COMMENT '供应商说明',
  `submitted_by_type` VARCHAR(24) NOT NULL COMMENT '提交人类型：INTERNAL/SUPPLIER/SYSTEM',
  `submitted_by_id` VARCHAR(128) NOT NULL COMMENT '提交人标识',
  `submitted_at` DATETIME(3) NOT NULL COMMENT '提交时间',
  `reviewed_by` BIGINT DEFAULT NULL COMMENT '内部处理人用户ID',
  `reviewed_at` DATETIME(3) DEFAULT NULL COMMENT '处理时间',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_confirmation_code` (`confirmation_code`),
  UNIQUE KEY `uk_confirmation_round` (`supplier_order_id`, `confirmation_round`),
  UNIQUE KEY `uk_confirmation_source_request` (`source_system`, `source_request_id`),
  KEY `idx_confirmation_order` (`supplier_order_id`, `confirmation_status`, `created_at`),
  KEY `idx_confirmation_supplier` (`supplier_id`, `confirmation_status`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商订单确认主表';

-- ---------- 4) 供应商订单确认明细 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_order_confirmation_line` (
  `id` BIGINT NOT NULL COMMENT '主键ID，Snowflake',
  `confirmation_id` BIGINT NOT NULL COMMENT '确认主表ID',
  `order_line_id` BIGINT NOT NULL COMMENT 'SCM订单行ID',
  `confirmed_quantity` DECIMAL(20,6) NOT NULL COMMENT '本次确认数量',
  `confirmed_delivery_date` DATE DEFAULT NULL COMMENT '本次确认交期',
  `previous_delivery_date` DATE DEFAULT NULL COMMENT '原交期',
  `change_reason` VARCHAR(1000) DEFAULT NULL COMMENT '变更原因',
  `line_confirmation_status` VARCHAR(24) NOT NULL COMMENT '明细确认状态',
  `source_request_line_id` VARCHAR(128) DEFAULT NULL COMMENT '外部请求明细ID',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_confirmation_line` (`confirmation_id`, `order_line_id`),
  KEY `idx_confirmation_line_order` (`order_line_id`, `created_at`),
  KEY `idx_confirmation_line_delivery` (`confirmed_delivery_date`, `line_confirmation_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商订单确认明细';
