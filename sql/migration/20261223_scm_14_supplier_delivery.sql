-- ============================================================================
-- 20261223_scm_14_supplier_delivery.sql
-- BORY SCM G14 供应商交付管理域 DDL（12 张表）
--   1)  scm_supplier_delivery_plan                 供应商交付计划主表
--   2)  scm_supplier_delivery_plan_version         交付计划版本
--   3)  scm_supplier_delivery_appointment          送货预约主表
--   4)  scm_supplier_delivery_appointment_line     送货预约明细
--   5)  scm_supplier_asn                           供应商发货通知主表
--   6)  scm_supplier_asn_line                      ASN 发货明细
--   7)  scm_supplier_receipt_feedback              WMS 收货反馈
--   8)  scm_delivery_resource                      企业收货资源
--   9)  scm_delivery_resource_capacity             收货资源容量规则
--   10) scm_delivery_resource_reservation          收货资源占用记录
--   11) scm_supplier_asn_appointment_rel           ASN 与预约关联
--   12) scm_supplier_asn_version                   ASN 版本快照
--
-- 口径依据：
--   - SCM-00.13.12.9.7.12.6 G13-G16 逐表字段最终审计（G14 部分，字段权威）
--   - 交付计划、送货预约、ASN、收货反馈四个业务对象分离，不合并为送货单
--   - 计划版本和 ASN 版本提交后只追加，不覆盖历史
--   - 预约不等于发货，ASN 不等于预约；ASN 与预约多对多
--   - ASN 同时记录实际生产来源主体/地点、供应商发货地点、BORY 接收地点
--   - WMS 收货反馈按 source_system + source_event_id 幂等，支持同一 ASN 行多次部分收货
--   - 资源容量冲突通过事务锁资源并校验时间区间，不依赖普通唯一索引保证时间不重叠
--   - MySQL 8.x/9.x、InnoDB、utf8mb4、utf8mb4_0900_ai_ci，不使用物理外键
--   - 主键 BIGINT Snowflake（应用生成），不使用自增
--   - 幂等：CREATE TABLE IF NOT EXISTS；重复执行跳过已存在表
--
-- 回滚（确认无业务数据后手工执行）：
--   DROP TABLE IF EXISTS scm_supplier_asn_version;
--   DROP TABLE IF EXISTS scm_supplier_asn_appointment_rel;
--   DROP TABLE IF EXISTS scm_delivery_resource_reservation;
--   DROP TABLE IF EXISTS scm_delivery_resource_capacity;
--   DROP TABLE IF EXISTS scm_delivery_resource;
--   DROP TABLE IF EXISTS scm_supplier_receipt_feedback;
--   DROP TABLE IF EXISTS scm_supplier_asn_line;
--   DROP TABLE IF EXISTS scm_supplier_asn;
--   DROP TABLE IF EXISTS scm_supplier_delivery_appointment_line;
--   DROP TABLE IF EXISTS scm_supplier_delivery_appointment;
--   DROP TABLE IF EXISTS scm_supplier_delivery_plan_version;
--   DROP TABLE IF EXISTS scm_supplier_delivery_plan;
-- ============================================================================
SET NAMES utf8mb4;

-- ---------- 1) 供应商交付计划主表 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_delivery_plan` (
  `id` BIGINT NOT NULL COMMENT '主键ID，Snowflake',
  `plan_code` VARCHAR(48) NOT NULL COMMENT '交付计划编号，后端统一生成',
  `supplier_order_id` BIGINT NOT NULL COMMENT 'SCM订单ID',
  `order_line_id` BIGINT NOT NULL COMMENT 'SCM订单行ID',
  `supplier_id` BIGINT NOT NULL COMMENT '供应商ID',
  `plan_status` VARCHAR(24) NOT NULL COMMENT '计划状态：ACTIVE/CANCELLED/CLOSED',
  `current_version_id` BIGINT DEFAULT NULL COMMENT '当前版本ID',
  `planned_quantity` DECIMAL(20,6) NOT NULL COMMENT '计划交付总量',
  `confirmed_quantity` DECIMAL(20,6) NOT NULL DEFAULT 0.000000 COMMENT '供应商确认总量',
  `completed_quantity` DECIMAL(20,6) NOT NULL DEFAULT 0.000000 COMMENT '已完成交付量快照',
  `planned_start_date` DATE DEFAULT NULL COMMENT '计划开始日期',
  `planned_finish_date` DATE NOT NULL COMMENT '计划结束日期',
  `last_version_no` INT NOT NULL DEFAULT 0 COMMENT '最新版本号',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) DEFAULT NULL COMMENT '更新时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_delivery_plan_code` (`plan_code`),
  KEY `idx_delivery_plan_order_line` (`order_line_id`, `plan_status`),
  KEY `idx_delivery_plan_supplier` (`supplier_id`, `plan_status`, `planned_finish_date`),
  KEY `idx_delivery_plan_order` (`supplier_order_id`, `plan_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商交付计划主表';

-- ---------- 2) 交付计划版本 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_delivery_plan_version` (
  `id` BIGINT NOT NULL COMMENT '主键ID，Snowflake',
  `plan_id` BIGINT NOT NULL COMMENT '交付计划ID',
  `version_no` INT NOT NULL COMMENT '版本号',
  `planned_quantity` DECIMAL(20,6) NOT NULL COMMENT '计划数量',
  `planned_delivery_date` DATE NOT NULL COMMENT '计划交付日期',
  `planned_delivery_time` DATETIME(3) DEFAULT NULL COMMENT '计划交付时间',
  `source_type` VARCHAR(24) NOT NULL COMMENT '版本来源：INTERNAL/SUPPLIER/SYSTEM',
  `change_reason` VARCHAR(1000) DEFAULT NULL COMMENT '变更原因',
  `version_snapshot` JSON NOT NULL COMMENT '完整版本快照',
  `snapshot_schema_version` INT NOT NULL DEFAULT 1 COMMENT '快照结构版本',
  `snapshot_digest` CHAR(64) NOT NULL COMMENT '快照摘要',
  `version_status` VARCHAR(24) NOT NULL COMMENT '版本状态：DRAFT/PUBLISHED/SUPERSEDED',
  `submitted_by_type` VARCHAR(24) NOT NULL COMMENT '提交人类型',
  `submitted_by_id` VARCHAR(128) NOT NULL COMMENT '提交人标识',
  `submitted_at` DATETIME(3) NOT NULL COMMENT '提交时间',
  `approved_by` BIGINT DEFAULT NULL COMMENT '审核人用户ID',
  `approved_at` DATETIME(3) DEFAULT NULL COMMENT '审核时间',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_delivery_plan_version` (`plan_id`, `version_no`),
  KEY `idx_delivery_plan_version_status` (`plan_id`, `version_status`),
  KEY `idx_delivery_plan_version_date` (`version_status`, `planned_delivery_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM交付计划版本（只追加）';

-- ---------- 3) 送货预约主表 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_delivery_appointment` (
  `id` BIGINT NOT NULL COMMENT '主键ID，Snowflake',
  `appointment_code` VARCHAR(48) NOT NULL COMMENT '预约编号，后端统一生成',
  `supplier_id` BIGINT NOT NULL COMMENT '供应商ID',
  `supplier_site_id` BIGINT DEFAULT NULL COMMENT '供应商发货地点ID',
  `receive_location_id` BIGINT NOT NULL COMMENT 'BORY接收地点ID',
  `appointment_date` DATE NOT NULL COMMENT '预约日期',
  `appointment_start_at` DATETIME(3) NOT NULL COMMENT '预约开始时间',
  `appointment_end_at` DATETIME(3) NOT NULL COMMENT '预约结束时间',
  `appointment_status` VARCHAR(24) NOT NULL
    COMMENT '预约状态：DRAFT/SUBMITTED/CONFIRMED/REJECTED/CANCELLED/COMPLETED/NO_SHOW',
  `resource_id` BIGINT DEFAULT NULL COMMENT '收货资源ID',
  `vehicle_no` VARCHAR(48) DEFAULT NULL COMMENT '车辆编号',
  `driver_name` VARCHAR(64) DEFAULT NULL COMMENT '司机姓名',
  `driver_phone` VARCHAR(32) DEFAULT NULL COMMENT '司机电话',
  `estimated_package_count` INT DEFAULT NULL COMMENT '预计包装数量',
  `estimated_quantity` DECIMAL(20,6) DEFAULT NULL COMMENT '预计送货数量',
  `request_id` VARCHAR(128) DEFAULT NULL COMMENT '外部预约请求ID',
  `supplier_remark` VARCHAR(1000) DEFAULT NULL COMMENT '供应商备注',
  `reviewed_by` BIGINT DEFAULT NULL COMMENT '内部审核人用户ID',
  `reviewed_at` DATETIME(3) DEFAULT NULL COMMENT '审核时间',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_appointment_code` (`appointment_code`),
  UNIQUE KEY `uk_appointment_request` (`request_id`),
  KEY `idx_appointment_supplier` (`supplier_id`, `appointment_status`, `appointment_start_at`),
  KEY `idx_appointment_receive` (`receive_location_id`, `appointment_status`, `appointment_start_at`),
  KEY `idx_appointment_resource` (`resource_id`, `appointment_start_at`, `appointment_end_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商送货预约主表';

-- ---------- 4) 送货预约明细 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_delivery_appointment_line` (
  `id` BIGINT NOT NULL COMMENT '主键ID，Snowflake',
  `appointment_id` BIGINT NOT NULL COMMENT '预约主表ID',
  `order_line_id` BIGINT NOT NULL COMMENT 'SCM订单行ID',
  `delivery_plan_id` BIGINT DEFAULT NULL COMMENT '交付计划ID',
  `material_id` BIGINT NOT NULL COMMENT '物料ID',
  `planned_quantity` DECIMAL(20,6) NOT NULL COMMENT '本次预约数量',
  `unit_code` VARCHAR(24) NOT NULL COMMENT '单位',
  `package_count` INT DEFAULT NULL COMMENT '包装数量',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_appointment_line` (`appointment_id`, `order_line_id`),
  KEY `idx_appointment_line_order` (`order_line_id`, `appointment_id`),
  KEY `idx_appointment_line_plan` (`delivery_plan_id`, `appointment_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商送货预约明细';

-- ---------- 5) 供应商发货通知主表 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_asn` (
  `id` BIGINT NOT NULL COMMENT '主键ID，Snowflake',
  `asn_code` VARCHAR(48) NOT NULL COMMENT 'ASN编号，后端统一生成',
  `supplier_id` BIGINT NOT NULL COMMENT '供应商ID',
  `supplier_order_id` BIGINT NOT NULL COMMENT 'SCM订单ID',
  `supplier_site_id` BIGINT DEFAULT NULL COMMENT '供应商发货地点ID',
  `source_id` BIGINT DEFAULT NULL COMMENT '实际生产来源主体ID',
  `source_site_id` BIGINT DEFAULT NULL COMMENT '实际生产地点ID',
  `receive_location_id` BIGINT NOT NULL COMMENT 'BORY接收地点ID',
  `appointment_required` TINYINT NOT NULL DEFAULT 0 COMMENT '是否要求预约：0否1是',
  `shipment_date` DATETIME(3) NOT NULL COMMENT '实际发货时间',
  `estimated_arrival_at` DATETIME(3) DEFAULT NULL COMMENT '预计到达时间',
  `logistics_company` VARCHAR(128) DEFAULT NULL COMMENT '物流公司',
  `vehicle_no` VARCHAR(48) DEFAULT NULL COMMENT '车辆编号',
  `tracking_no` VARCHAR(128) DEFAULT NULL COMMENT '物流单号',
  `asn_status` VARCHAR(24) NOT NULL COMMENT 'ASN状态：DRAFT/SUBMITTED/CANCELLED/CLOSED',
  `current_version_id` BIGINT DEFAULT NULL COMMENT '当前ASN版本ID',
  `source_system` VARCHAR(32) DEFAULT NULL COMMENT '来源系统',
  `source_asn_id` VARCHAR(128) DEFAULT NULL COMMENT '外部ASN ID',
  `source_request_id` VARCHAR(128) DEFAULT NULL COMMENT '幂等请求ID',
  `submitted_by_type` VARCHAR(24) NOT NULL COMMENT '提交人类型',
  `submitted_by_id` VARCHAR(128) NOT NULL COMMENT '提交人标识',
  `submitted_at` DATETIME(3) DEFAULT NULL COMMENT '提交时间',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_asn_code` (`asn_code`),
  UNIQUE KEY `uk_asn_source` (`source_system`, `source_asn_id`),
  UNIQUE KEY `uk_asn_source_request` (`source_system`, `source_request_id`),
  KEY `idx_asn_supplier` (`supplier_id`, `asn_status`, `shipment_date`),
  KEY `idx_asn_receive` (`receive_location_id`, `asn_status`, `shipment_date`),
  KEY `idx_asn_order` (`supplier_order_id`, `asn_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商发货通知主表';

-- ---------- 6) ASN 发货明细 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_asn_line` (
  `id` BIGINT NOT NULL COMMENT '主键ID，Snowflake',
  `asn_id` BIGINT NOT NULL COMMENT 'ASN主表ID',
  `line_no` INT NOT NULL COMMENT '行号',
  `order_line_id` BIGINT NOT NULL COMMENT 'SCM订单行ID',
  `material_id` BIGINT NOT NULL COMMENT '物料ID',
  `material_code_snapshot` VARCHAR(64) NOT NULL COMMENT '物料编码快照',
  `supply_qualification_id` BIGINT DEFAULT NULL COMMENT '供货资格ID',
  `qualification_version_id` BIGINT DEFAULT NULL COMMENT '资格版本ID',
  `source_id` BIGINT DEFAULT NULL COMMENT '实际生产来源主体ID',
  `source_site_id` BIGINT DEFAULT NULL COMMENT '实际生产地点ID',
  `supplier_site_id` BIGINT DEFAULT NULL COMMENT '实际发货地点ID',
  `receive_location_id` BIGINT NOT NULL COMMENT '接收地点ID',
  `supplier_batch_no` VARCHAR(64) DEFAULT NULL COMMENT '供应商批次',
  `manufacturer_batch_no` VARCHAR(64) DEFAULT NULL COMMENT '制造商批次',
  `shipment_quantity` DECIMAL(20,6) NOT NULL COMMENT '发货数量',
  `unit_code` VARCHAR(24) NOT NULL COMMENT '单位',
  `package_count` INT DEFAULT NULL COMMENT '包装数量',
  `production_date` DATE DEFAULT NULL COMMENT '生产日期',
  `expiry_date` DATE DEFAULT NULL COMMENT '有效期',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_asn_line_no` (`asn_id`, `line_no`),
  KEY `idx_asn_line_order` (`order_line_id`, `asn_id`),
  KEY `idx_asn_line_material` (`material_id`, `asn_id`),
  KEY `idx_asn_line_qualification` (`supply_qualification_id`, `qualification_version_id`),
  KEY `idx_asn_line_batch` (`material_id`, `supplier_batch_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商ASN发货明细';

-- ---------- 7) WMS 收货反馈 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_receipt_feedback` (
  `id` BIGINT NOT NULL COMMENT '主键ID，Snowflake',
  `feedback_code` VARCHAR(48) NOT NULL COMMENT '反馈编号，后端统一生成',
  `asn_id` BIGINT NOT NULL COMMENT 'ASN ID',
  `asn_line_id` BIGINT NOT NULL COMMENT 'ASN明细ID',
  `supplier_order_id` BIGINT NOT NULL COMMENT 'SCM订单ID',
  `order_line_id` BIGINT NOT NULL COMMENT 'SCM订单行ID',
  `source_system` VARCHAR(32) NOT NULL DEFAULT 'WMS' COMMENT '来源系统，默认WMS',
  `source_event_id` VARCHAR(128) NOT NULL COMMENT 'WMS来源事件ID',
  `wms_receipt_id` VARCHAR(128) NOT NULL COMMENT 'WMS收货单ID',
  `wms_receipt_line_id` VARCHAR(128) NOT NULL COMMENT 'WMS收货行ID',
  `source_version` VARCHAR(64) DEFAULT NULL COMMENT '来源版本',
  `received_quantity` DECIMAL(20,6) NOT NULL COMMENT '本次收货数量',
  `accepted_quantity` DECIMAL(20,6) DEFAULT NULL COMMENT '合格接收数量',
  `rejected_quantity` DECIMAL(20,6) DEFAULT NULL COMMENT '不合格数量',
  `receipt_status` VARCHAR(24) NOT NULL COMMENT '收货处理状态：RECEIVED/PARTIAL/REJECTED/PROCESSED',
  `received_at` DATETIME(3) NOT NULL COMMENT '实际收货时间',
  `processed_at` DATETIME(3) DEFAULT NULL COMMENT 'SCM处理时间',
  `feedback_snapshot` JSON DEFAULT NULL COMMENT '来源数据快照',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_receipt_feedback_code` (`feedback_code`),
  UNIQUE KEY `uk_receipt_feedback_source` (`source_system`, `source_event_id`),
  KEY `idx_receipt_feedback_asn` (`asn_id`, `asn_line_id`, `received_at`),
  KEY `idx_receipt_feedback_order` (`supplier_order_id`, `order_line_id`, `received_at`),
  KEY `idx_receipt_feedback_status` (`receipt_status`, `received_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCMWMS收货反馈';

-- ---------- 8) 企业收货资源 ----------
CREATE TABLE IF NOT EXISTS `scm_delivery_resource` (
  `id` BIGINT NOT NULL COMMENT '主键ID，Snowflake',
  `resource_code` VARCHAR(48) NOT NULL COMMENT '资源编码，后端统一生成',
  `resource_name` VARCHAR(128) NOT NULL COMMENT '资源名称',
  `receive_location_id` BIGINT NOT NULL COMMENT '所属接收地点ID',
  `resource_type` VARCHAR(32) NOT NULL COMMENT '资源类型：DOCK/GATE/UNLOADING_AREA/OTHER',
  `capacity_unit` VARCHAR(24) DEFAULT NULL COMMENT '容量单位',
  `default_capacity` DECIMAL(20,6) DEFAULT NULL COMMENT '默认容量',
  `max_vehicle_count` INT DEFAULT NULL COMMENT '最大车辆数',
  `booking_interval_minutes` INT DEFAULT NULL COMMENT '预约时间粒度（分钟）',
  `resource_status` VARCHAR(24) NOT NULL COMMENT '资源状态：ACTIVE/INACTIVE/MAINTENANCE/DISABLED',
  `description` VARCHAR(500) DEFAULT NULL COMMENT '说明',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) DEFAULT NULL COMMENT '更新时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_delivery_resource_code` (`receive_location_id`, `resource_code`),
  KEY `idx_delivery_resource_status` (`receive_location_id`, `resource_status`),
  KEY `idx_delivery_resource_type` (`resource_type`, `resource_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM企业收货资源';

-- ---------- 9) 收货资源容量规则 ----------
CREATE TABLE IF NOT EXISTS `scm_delivery_resource_capacity` (
  `id` BIGINT NOT NULL COMMENT '主键ID，Snowflake',
  `resource_id` BIGINT NOT NULL COMMENT '收货资源ID',
  `capacity_rule_code` VARCHAR(48) NOT NULL COMMENT '容量规则编码，后端统一生成',
  `weekday` TINYINT NOT NULL COMMENT '星期：1-7',
  `start_time` TIME NOT NULL COMMENT '开始时间',
  `end_time` TIME NOT NULL COMMENT '结束时间',
  `capacity_value` DECIMAL(20,6) NOT NULL COMMENT '可预约容量',
  `capacity_unit` VARCHAR(24) NOT NULL COMMENT '容量单位',
  `max_appointment_count` INT DEFAULT NULL COMMENT '最大预约数',
  `effective_at` DATETIME(3) NOT NULL COMMENT '生效时间',
  `expire_at` DATETIME(3) DEFAULT NULL COMMENT '失效时间',
  `rule_status` VARCHAR(24) NOT NULL COMMENT '规则状态：ACTIVE/INACTIVE',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_resource_capacity_code` (`capacity_rule_code`),
  KEY `idx_resource_capacity_effective` (`resource_id`, `effective_at`, `expire_at`),
  KEY `idx_resource_capacity_status` (`resource_id`, `rule_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM收货资源容量规则';

-- ---------- 10) 收货资源占用记录 ----------
CREATE TABLE IF NOT EXISTS `scm_delivery_resource_reservation` (
  `id` BIGINT NOT NULL COMMENT '主键ID，Snowflake',
  `resource_id` BIGINT NOT NULL COMMENT '资源ID',
  `appointment_id` BIGINT NOT NULL COMMENT '预约ID',
  `reservation_code` VARCHAR(48) NOT NULL COMMENT '占用编号，后端统一生成',
  `start_at` DATETIME(3) NOT NULL COMMENT '开始时间',
  `end_at` DATETIME(3) NOT NULL COMMENT '结束时间',
  `reserved_capacity` DECIMAL(20,6) NOT NULL COMMENT '占用容量',
  `capacity_unit` VARCHAR(24) NOT NULL COMMENT '容量单位',
  `reservation_status` VARCHAR(24) NOT NULL COMMENT '占用状态：ACTIVE/RELEASED/CANCELLED',
  `released_at` DATETIME(3) DEFAULT NULL COMMENT '释放时间',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_resource_reservation_code` (`reservation_code`),
  UNIQUE KEY `uk_resource_appointment` (`appointment_id`, `resource_id`),
  KEY `idx_resource_reservation_time` (`resource_id`, `reservation_status`, `start_at`, `end_at`),
  KEY `idx_resource_reservation_appointment` (`appointment_id`, `reservation_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM收货资源占用记录';

-- ---------- 11) ASN 与预约关联 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_asn_appointment_rel` (
  `id` BIGINT NOT NULL COMMENT '主键ID，Snowflake',
  `asn_id` BIGINT NOT NULL COMMENT 'ASN ID',
  `appointment_id` BIGINT NOT NULL COMMENT '预约ID',
  `relation_type` VARCHAR(24) NOT NULL COMMENT '关联类型：PRIMARY/SPLIT/SUPPLEMENT',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_asn_appointment_rel` (`asn_id`, `appointment_id`),
  KEY `idx_appointment_asn` (`appointment_id`, `asn_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM ASN与预约关联';

-- ---------- 12) ASN 版本快照 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_asn_version` (
  `id` BIGINT NOT NULL COMMENT '主键ID，Snowflake',
  `asn_id` BIGINT NOT NULL COMMENT 'ASN ID',
  `version_no` INT NOT NULL COMMENT '版本号',
  `asn_snapshot` JSON NOT NULL COMMENT 'ASN完整快照',
  `snapshot_schema_version` INT NOT NULL DEFAULT 1 COMMENT '快照结构版本',
  `snapshot_digest` CHAR(64) NOT NULL COMMENT '快照摘要',
  `change_reason` VARCHAR(1000) DEFAULT NULL COMMENT '变更原因',
  `version_status` VARCHAR(24) NOT NULL COMMENT '版本状态：PUBLISHED/SUPERSEDED',
  `submitted_by_type` VARCHAR(24) NOT NULL COMMENT '提交人类型',
  `submitted_by_id` VARCHAR(128) NOT NULL COMMENT '提交人标识',
  `submitted_at` DATETIME(3) NOT NULL COMMENT '提交时间',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_asn_version` (`asn_id`, `version_no`),
  KEY `idx_asn_version_status` (`asn_id`, `version_status`),
  KEY `idx_asn_version_created` (`asn_id`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM ASN版本快照（只追加）';
