-- =====================================================================
-- 设备管理系统（EAM）V1.0 —— 建表脚本
-- 适用：MySQL 8+；幂等可重复执行
-- =====================================================================

-- 1. 设备档案（一资产一设备，字段为资产快照）
CREATE TABLE IF NOT EXISTS `eam_equipment` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `company_id` bigint NOT NULL DEFAULT 0 COMMENT '公司ID',
  `factory_id` bigint NOT NULL DEFAULT 0 COMMENT '工厂ID',
  `plant_code` varchar(32) NOT NULL DEFAULT '' COMMENT '工厂编码',
  `asset_id` bigint NOT NULL COMMENT '关联固定资产asset_info.id',
  `equip_code` varchar(64) NOT NULL COMMENT '设备编码(=资产编号快照)',
  `asset_name` varchar(128) NOT NULL COMMENT '资产名称快照',
  `category_id` bigint DEFAULT NULL COMMENT '固定资产分类ID快照',
  `category_code` varchar(64) DEFAULT NULL COMMENT '分类编码快照',
  `category_name` varchar(128) DEFAULT NULL COMMENT '分类名称快照',
  `model_spec` varchar(200) DEFAULT NULL COMMENT '规格型号快照',
  `manufacturer` varchar(128) DEFAULT NULL COMMENT '厂商/品牌快照',
  `serial_no` varchar(128) DEFAULT NULL COMMENT '序列号快照',
  `unit` varchar(32) DEFAULT NULL COMMENT '计量单位快照',
  `enable_date` date DEFAULT NULL COMMENT '启用日期快照(优先asset_equipment_info.commission_date,否则资产enable_date/purchase_date)',
  `asset_value` decimal(14,2) DEFAULT NULL COMMENT '资产原值快照',
  `workshop` varchar(100) DEFAULT NULL COMMENT '所属车间',
  `line_name` varchar(100) DEFAULT NULL COMMENT '产线/工位',
  `responsible_person` varchar(64) DEFAULT NULL COMMENT '责任人(默认资产保管人)',
  `status` varchar(32) NOT NULL DEFAULT 'RUNNING' COMMENT '设备状态(RUNNING/STANDBY/REPAIRING/MAINTENANCE/SCRAPPED)',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `create_by` varchar(64) DEFAULT NULL COMMENT '创建人',
  `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT NULL COMMENT '更新人',
  `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `update_by_name` varchar(64) DEFAULT NULL COMMENT '更新人姓名快照',
  `is_deleted` tinyint NOT NULL DEFAULT 0 COMMENT '逻辑删除标志(0-正常,1-已删除)',
  `active_flag` tinyint GENERATED ALWAYS AS (IF(`is_deleted` = 0, 1, NULL)) VIRTUAL COMMENT '有效记录生成列',
  `version` int NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_equip_asset_active` (`asset_id`, `active_flag`),
  UNIQUE KEY `uk_equip_code_active` (`equip_code`, `active_flag`),
  KEY `idx_equip_category` (`category_id`),
  KEY `idx_equip_workshop_status` (`workshop`, `status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='设备档案表';

-- 2. 保养任务
CREATE TABLE IF NOT EXISTS `eam_maintenance_task` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `company_id` bigint NOT NULL DEFAULT 0 COMMENT '公司ID',
  `factory_id` bigint NOT NULL DEFAULT 0 COMMENT '工厂ID',
  `plant_code` varchar(32) NOT NULL DEFAULT '' COMMENT '工厂编码',
  `task_no` varchar(64) NOT NULL COMMENT '任务号(编码引擎EAM_MAINTENANCE)',
  `equip_id` bigint NOT NULL COMMENT '设备ID(eam_equipment.id)',
  `equip_code` varchar(64) DEFAULT NULL COMMENT '设备编码快照',
  `equip_name` varchar(128) DEFAULT NULL COMMENT '设备名称快照',
  `level` varchar(32) NOT NULL COMMENT '保养级别(LEVEL_1/LEVEL_2/OVERHAUL)',
  `plan_date` date NOT NULL COMMENT '计划保养日期',
  `actual_finish_time` datetime(3) DEFAULT NULL COMMENT '实际完工时间',
  `executor` varchar(64) DEFAULT NULL COMMENT '执行人',
  `status` varchar(32) NOT NULL DEFAULT 'SCHEDULED' COMMENT '状态(SCHEDULED/EXECUTING/COMPLETED)',
  `work_hours` decimal(6,2) NOT NULL DEFAULT 0 COMMENT '工时(小时)',
  `checklist_summary` varchar(1000) DEFAULT NULL COMMENT '作业标准与项目清单',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `create_by` varchar(64) DEFAULT NULL COMMENT '创建人',
  `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT NULL COMMENT '更新人',
  `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `update_by_name` varchar(64) DEFAULT NULL COMMENT '更新人姓名快照',
  `is_deleted` tinyint NOT NULL DEFAULT 0 COMMENT '逻辑删除标志(0-正常,1-已删除)',
  `active_flag` tinyint GENERATED ALWAYS AS (IF(`is_deleted` = 0, 1, NULL)) VIRTUAL COMMENT '有效记录生成列',
  `version` int NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_task_no_active` (`task_no`, `active_flag`),
  KEY `idx_task_equip_plan` (`equip_id`, `plan_date`),
  KEY `idx_task_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='设备保养任务表';

-- 3. 校准台账（一设备一条有效记录；状态查询时按 next_cal_date 计算，不落库）
CREATE TABLE IF NOT EXISTS `eam_calibration_record` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `company_id` bigint NOT NULL DEFAULT 0 COMMENT '公司ID',
  `factory_id` bigint NOT NULL DEFAULT 0 COMMENT '工厂ID',
  `plant_code` varchar(32) NOT NULL DEFAULT '' COMMENT '工厂编码',
  `equip_id` bigint NOT NULL COMMENT '设备ID(eam_equipment.id)',
  `equip_code` varchar(64) DEFAULT NULL COMMENT '设备编码快照',
  `equip_name` varchar(128) DEFAULT NULL COMMENT '设备名称快照',
  `cert_no` varchar(64) NOT NULL COMMENT '校准证书编号',
  `accuracy_class` varchar(64) DEFAULT NULL COMMENT '精度等级/允许误差',
  `calibration_cycle_months` int NOT NULL DEFAULT 12 COMMENT '校准周期(月)',
  `last_cal_date` date NOT NULL COMMENT '上次校准日期',
  `next_cal_date` date NOT NULL COMMENT '下次到期日期',
  `agency` varchar(128) DEFAULT NULL COMMENT '校准/检定机构',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `create_by` varchar(64) DEFAULT NULL COMMENT '创建人',
  `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT NULL COMMENT '更新人',
  `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `update_by_name` varchar(64) DEFAULT NULL COMMENT '更新人姓名快照',
  `is_deleted` tinyint NOT NULL DEFAULT 0 COMMENT '逻辑删除标志(0-正常,1-已删除)',
  `active_flag` tinyint GENERATED ALWAYS AS (IF(`is_deleted` = 0, 1, NULL)) VIRTUAL COMMENT '有效记录生成列',
  `version` int NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_cal_equip_active` (`equip_id`, `active_flag`),
  KEY `idx_cal_next_date` (`next_cal_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='设备校准台账表';

-- 4. asset_repair_record 增量列（可空追加，information_schema 守卫，可重复执行）
SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'asset_repair_record' AND COLUMN_NAME = 'fault_type');
SET @ddl := IF(@col_exists = 0,
    'ALTER TABLE asset_repair_record ADD COLUMN fault_type VARCHAR(64) NULL COMMENT ''故障类型(字典erp_eam_fault_type)'' AFTER source_id',
    'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'asset_repair_record' AND COLUMN_NAME = 'start_time');
SET @ddl := IF(@col_exists = 0,
    'ALTER TABLE asset_repair_record ADD COLUMN start_time DATETIME(3) NULL COMMENT ''开始维修时间''',
    'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'asset_repair_record' AND COLUMN_NAME = 'finish_time');
SET @ddl := IF(@col_exists = 0,
    'ALTER TABLE asset_repair_record ADD COLUMN finish_time DATETIME(3) NULL COMMENT ''完工时间''',
    'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'asset_repair_record' AND COLUMN_NAME = 'downtime_minutes');
SET @ddl := IF(@col_exists = 0,
    'ALTER TABLE asset_repair_record ADD COLUMN downtime_minutes INT NOT NULL DEFAULT 0 COMMENT ''停机分钟(finish_time-start_time)''',
    'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;
