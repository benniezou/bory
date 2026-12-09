-- ============================================================================
-- 资产管理模块（bory-ams）结构基线 —— 从开发库 aerps 导出的**只读结构快照**
--
-- 生成方式：mysqldump --no-data --skip-add-drop-table --single-transaction
-- 来源环境：MySQL 9.7.1 / schema aerps
-- 导出时间：2026-12-08 16:06:28 UTC
-- 表数量：45（31 asset_* + 3 eam_* + 11 mold_*）
-- 排除项：asset_place_bak_20261203（一次性备份表，非结构资产）
--
-- 与 sql/aerps.sql 的差异（aerps.sql 是 2026-12-07 的旧快照，已过期）：
--   asset_info 新增 alias_name / nameplate_no / tax_type / agent / responsible_person
--             / mgmt_category / category_code / introduce_status 等管制卡字段
--   —— 这些字段在 aerps.sql 中 0 命中，以本文件为准
--
-- 幂等性：所有 CREATE TABLE 已改写为 CREATE TABLE IF NOT EXISTS。
--   注意：IF NOT EXISTS 对已存在的表**静默跳过、不报错也不改结构**，
--   因此本文件只能"从零建库"，不能用来把旧库对齐到新结构。
--   对齐旧库请用 90_verify.sql 找出差异后单独写 ALTER。
--
-- 已知遗留问题（本次导出如实保留，未擅自修正）：
--   1. 排序规则三分：utf8mb4_unicode_ci(23) / utf8mb4_0900_ai_ci(20) / utf8mb4_general_ci(2)。
--      general_ci 仅 asset_category 与 asset_category_depreciation 两张表（本文件共 45 张）。
--      asset_info.category_code 是 0900_ai_ci 而 asset_category.category_code 是 general_ci，
--      两列直接 JOIN 实测报 ERROR 1267（现网代码未做该列间 JOIN，故未爆）。
--   2. mold_maintenance_order / mold_maintenance_plan / mold_repair_order 三张表在 Java 侧零引用。
--   3. IT 档案扩展层（asset_it_computer / asset_it_server / asset_it_portable /
--      asset_it_info_device）由 sql/asset/08_asset_it_extension.sql 负责，本文件不重复收录，
--      因此上面的 45 张是「不含 IT 扩展」的口径。开发库在 2026-12-09 之前缺这四张表，
--      而 asset_transfer_log（08 的第 5 张表）已存在且为空 —— 说明 08 曾完整执行过、
--      四张表是事后被手工 DROP 的。现已从 git show bfcb63c^:sql/asset/08_asset_it_extension.sql
--      恢复该脚本并在开发库重放，库中四张表已就位。
--      全新库若只跑本目录 01~05，得到的是「无 IT 扩展」状态：AssetInfoServiceImpl 的
--      删除资产流程与前端「IT 扩展」页签会因 ERROR 1146 失败，需要额外执行 sql/asset/08。
-- ============================================================================


/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;
/*!40101 SET @OLD_CHARACTER_SET_RESULTS=@@CHARACTER_SET_RESULTS */;
/*!40101 SET @OLD_COLLATION_CONNECTION=@@COLLATION_CONNECTION */;
/*!50503 SET NAMES utf8mb4 */;
/*!40103 SET @OLD_TIME_ZONE=@@TIME_ZONE */;
/*!40103 SET TIME_ZONE='+00:00' */;
/*!40014 SET @OLD_UNIQUE_CHECKS=@@UNIQUE_CHECKS, UNIQUE_CHECKS=0 */;
/*!40014 SET @OLD_FOREIGN_KEY_CHECKS=@@FOREIGN_KEY_CHECKS, FOREIGN_KEY_CHECKS=0 */;
/*!40101 SET @OLD_SQL_MODE=@@SQL_MODE, SQL_MODE='NO_AUTO_VALUE_ON_ZERO' */;
/*!40111 SET @OLD_SQL_NOTES=@@SQL_NOTES, SQL_NOTES=0 */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `asset_camera_info` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `company_id` bigint NOT NULL DEFAULT '0' COMMENT '公司ID',
  `factory_id` bigint NOT NULL DEFAULT '0' COMMENT '工厂ID',
  `plant_code` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '' COMMENT '工厂编码',
  `asset_id` bigint DEFAULT NULL COMMENT '关联统一资产主表ID(asset_info.id, 允许为空)',
  `surveillance_device_id` bigint DEFAULT NULL COMMENT '所属NVR/DVR监控主机ID(asset_surveillance_device.id)',
  `camera_code` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '摄像头编号',
  `camera_name` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '摄像头点位名称',
  `camera_type` varchar(32) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '摄像头类型(BULLET-枪机/DOME-半球/PTZ-球机/FISHEYE-全景)',
  `brand` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '品牌',
  `model` varchar(128) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '型号',
  `channel_no` int DEFAULT NULL COMMENT 'NVR绑定通道号',
  `ip_address` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '摄像头IP地址',
  `installation_location` varchar(128) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '监控点位物理位置',
  `stream_protocol` varchar(32) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '视频流协议(RTSP/GB28181/HLS/FLV)',
  `stream_resource_key` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '流媒体资源标识/国标通道编码',
  `snapshot_address` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '最新抓拍截图地址',
  `recording_enabled` tinyint NOT NULL DEFAULT '1' COMMENT '是否开启录像(1-开启, 0-关闭)',
  `camera_status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'ONLINE' COMMENT '摄像头状态(ONLINE-在线/OFFLINE-离线/FAULT-故障/SCRAPPED-报废)',
  `remark` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '备注',
  `create_by` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '创建人',
  `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '更新人',
  `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `update_by_name` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '更新人姓名快照',
  `is_deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除标志(0-正常, 1-已删除)',
  `active_flag` tinyint GENERATED ALWAYS AS (if((`is_deleted` = 0),1,NULL)) VIRTUAL COMMENT '有效记录生成列',
  `version` int NOT NULL DEFAULT '0' COMMENT '乐观锁版本号',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_camera_code_active` (`camera_code`,`active_flag`),
  UNIQUE KEY `uk_camera_asset_active` (`asset_id`,`active_flag`),
  KEY `idx_camera_device` (`surveillance_device_id`),
  KEY `idx_camera_org` (`company_id`,`factory_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='摄像头设备台账表';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `asset_camera_snapshot` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `company_id` bigint NOT NULL DEFAULT '0' COMMENT '公司ID',
  `factory_id` bigint NOT NULL DEFAULT '0' COMMENT '工厂ID',
  `plant_code` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '' COMMENT '工厂编码',
  `camera_id` bigint NOT NULL COMMENT '摄像头ID(asset_camera_info.id)',
  `snapshot_url` varchar(500) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '截图存储URL',
  `snapshot_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '抓拍时间',
  `file_size` bigint DEFAULT NULL COMMENT '文件大小(字节)',
  `snapshot_source` varchar(32) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '抓拍来源(MANUAL-手动抓拍/SCHEDULED-定时巡检/ALARM-告警联动)',
  `inspection_record_id` bigint DEFAULT NULL COMMENT '关联点检记录ID(asset_inspection_record.id)',
  `remark` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '备注',
  `create_by` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '创建人',
  `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '更新人',
  `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `update_by_name` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '更新人姓名快照',
  `is_deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除标志(0-正常, 1-已删除)',
  `active_flag` tinyint GENERATED ALWAYS AS (if((`is_deleted` = 0),1,NULL)) VIRTUAL COMMENT '有效记录生成列',
  `version` int NOT NULL DEFAULT '0' COMMENT '乐观锁版本号',
  PRIMARY KEY (`id`),
  KEY `idx_cam_snap_camera` (`camera_id`,`snapshot_time`),
  KEY `idx_cam_snap_insp` (`inspection_record_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='摄像头抓拍截图流水表';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `asset_capitalization` (
  `id` bigint NOT NULL COMMENT '主键（雪花ID）',
  `company_id` bigint NOT NULL DEFAULT '1' COMMENT '公司ID（V1固定1）',
  `capitalization_no` varchar(64) NOT NULL COMMENT '待转固单号（编码中心 ASSET_CAPITALIZATION 发号）',
  `receipt_id` bigint NOT NULL COMMENT '采购收货单ID（purchase_receipt.id）',
  `receipt_no` varchar(64) NOT NULL COMMENT '收货单号快照',
  `receipt_item_id` bigint NOT NULL COMMENT '收货明细行ID（幂等根，purchase_receipt_item.id）',
  `po_id` bigint DEFAULT NULL COMMENT '采购订单ID（purchase_order.id）',
  `po_no` varchar(64) DEFAULT NULL COMMENT '采购订单号快照',
  `po_item_id` bigint DEFAULT NULL COMMENT '采购订单明细行ID（purchase_order_item.id）',
  `supplier_id` bigint DEFAULT NULL COMMENT '供应商ID',
  `supplier_name` varchar(128) DEFAULT NULL COMMENT '供应商名称快照',
  `material_id` bigint NOT NULL COMMENT '物料ID（material.id）',
  `material_code` varchar(64) DEFAULT NULL COMMENT '物料编码快照',
  `material_name` varchar(128) DEFAULT NULL COMMENT '物料名称快照',
  `spec_model` varchar(255) DEFAULT NULL COMMENT '规格型号快照',
  `unit_name` varchar(32) DEFAULT NULL COMMENT '计量单位名（如「台」）',
  `asset_category` varchar(32) DEFAULT NULL COMMENT '资产大类快照：字典 erp_asset_category',
  `qualified_qty` decimal(18,4) NOT NULL DEFAULT '0.0000' COMMENT '本行合格可转固总量',
  `capitalized_qty` decimal(18,4) NOT NULL DEFAULT '0.0000' COMMENT '已转固累计量',
  `unit_price` decimal(18,4) NOT NULL DEFAULT '0.0000' COMMENT '来源单价（取订单行单价，资产原值口径）',
  `receipt_date` date DEFAULT NULL COMMENT '验收日期',
  `capital_status` varchar(20) NOT NULL DEFAULT 'PENDING' COMMENT '状态：字典 erp_asset_capital_status',
  `last_asset_id` bigint DEFAULT NULL COMMENT '最近生成的资产卡ID',
  `discard_reason` varchar(500) DEFAULT NULL COMMENT '放弃转固原因',
  `update_by_name` varchar(64) DEFAULT '' COMMENT '更新人姓名快照',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者',
  `create_time` datetime(3) DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者',
  `update_time` datetime(3) DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_cap_no` (`company_id`,`capitalization_no`),
  UNIQUE KEY `uk_cap_receipt_item` (`company_id`,`receipt_item_id`),
  KEY `idx_cap_status` (`company_id`,`capital_status`),
  KEY `idx_cap_material` (`material_id`),
  KEY `idx_cap_receipt` (`company_id`,`receipt_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='待转固资产池';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `asset_category` (
  `id` bigint NOT NULL COMMENT '主键，雪花ID',
  `parent_id` bigint DEFAULT NULL COMMENT '父级分类ID，根节点为空',
  `category_code` varchar(50) COLLATE utf8mb4_general_ci NOT NULL COMMENT '分类编码',
  `national_code` varchar(20) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '国标分类编码（Excel 分类说明列，企业补充细类为空）',
  `category_name` varchar(100) COLLATE utf8mb4_general_ci NOT NULL COMMENT '分类名称',
  `category_level` int NOT NULL DEFAULT '1' COMMENT '分类层级，根节点为1',
  `category_path` varchar(1500) COLLATE utf8mb4_general_ci NOT NULL COMMENT '分类路径，存储祖先ID路径，如 /10001/10002/',
  `is_leaf` tinyint NOT NULL DEFAULT '1' COMMENT '是否末级分类：1是，0否',
  `sort_order` int NOT NULL DEFAULT '0' COMMENT '同级排序号',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态：1启用，0停用',
  `description` varchar(500) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '分类说明',
  `remark` varchar(500) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '备注',
  `create_by` varchar(64) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by` varchar(64) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `del_flag` char(1) COLLATE utf8mb4_general_ci NOT NULL DEFAULT '0' COMMENT '删除标志：0正常，2删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_asset_category_code` (`category_code`),
  KEY `idx_asset_category_parent` (`parent_id`),
  KEY `idx_asset_category_path` (`category_path`(191)),
  KEY `idx_asset_category_status` (`status`),
  KEY `idx_asset_category_level` (`category_level`),
  KEY `idx_asset_category_leaf` (`is_leaf`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='固定资产分类字典';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `asset_category_depreciation` (
  `id` bigint NOT NULL COMMENT '主键，雪花ID',
  `category_id` bigint NOT NULL COMMENT '资产分类ID（末级分类）',
  `depreciation_method` varchar(30) COLLATE utf8mb4_general_ci NOT NULL COMMENT '折旧方法：STRAIGHT_LINE等',
  `useful_life_months` int NOT NULL COMMENT '预计使用年限，单位月',
  `residual_rate` decimal(8,4) NOT NULL DEFAULT '0.0000' COMMENT '预计净残值率，百分数形式，如5%保存为5.0000',
  `annual_depreciation_rate` decimal(12,8) DEFAULT NULL COMMENT '年折旧率（税法口径，小数形式，0.095=9.5%）',
  `depreciation_start_rule` varchar(30) COLLATE utf8mb4_general_ci NOT NULL DEFAULT 'NEXT_MONTH' COMMENT '折旧起算规则：NEXT_MONTH/CURRENT_MONTH/MANUAL',
  `enabled` tinyint NOT NULL DEFAULT '1' COMMENT '是否启用默认折旧参数：1是，0否',
  `remark` varchar(500) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '备注',
  `create_by` varchar(64) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by` varchar(64) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_asset_category_depreciation` (`category_id`),
  KEY `idx_asset_category_depreciation_method` (`depreciation_method`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='固定资产分类默认折旧规则';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `asset_change_record` (
  `id` bigint NOT NULL COMMENT '主键（雪花ID）',
  `company_id` bigint NOT NULL DEFAULT '1' COMMENT '公司ID（V1固定1）',
  `change_no` varchar(64) NOT NULL COMMENT '变更单号（编码中心 ASSET_CHANGE 发号）',
  `asset_id` bigint NOT NULL COMMENT '资产ID（asset_info.id）',
  `asset_code` varchar(64) DEFAULT NULL COMMENT '资产编号快照',
  `asset_name` varchar(128) DEFAULT NULL COMMENT '资产名称快照',
  `change_type` varchar(32) NOT NULL COMMENT '变更类型：字典 erp_asset_change_type',
  `before_dept_id` bigint DEFAULT NULL COMMENT '变更前部门ID',
  `before_dept_name` varchar(64) DEFAULT NULL COMMENT '变更前部门名称快照',
  `after_dept_id` bigint DEFAULT NULL COMMENT '变更后部门ID',
  `after_dept_name` varchar(64) DEFAULT NULL COMMENT '变更后部门名称快照',
  `before_custodian_id` bigint DEFAULT NULL COMMENT '变更前保管人ID',
  `before_custodian_name` varchar(64) DEFAULT NULL COMMENT '变更前保管人姓名快照',
  `after_custodian_id` bigint DEFAULT NULL COMMENT '变更后保管人ID',
  `after_custodian_name` varchar(64) DEFAULT NULL COMMENT '变更后保管人姓名快照',
  `before_site_id` bigint DEFAULT NULL COMMENT '变更前存放地点ID（site.id）',
  `before_site_name` varchar(255) DEFAULT NULL COMMENT '变更前存放地点全路径快照',
  `after_site_id` bigint DEFAULT NULL COMMENT '变更后存放地点ID（site.id）',
  `after_site_name` varchar(255) DEFAULT NULL COMMENT '变更后存放地点全路径快照',
  `change_reason` varchar(500) DEFAULT NULL COMMENT '变更原因',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者',
  `create_time` datetime(3) DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者',
  `update_time` datetime(3) DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_asset_change_no` (`company_id`,`change_no`),
  KEY `idx_change_asset_id` (`asset_id`,`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='资产变更记录';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `asset_computer_config_history` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `company_id` bigint NOT NULL DEFAULT '0' COMMENT '公司ID',
  `factory_id` bigint NOT NULL DEFAULT '0' COMMENT '工厂ID',
  `plant_code` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '' COMMENT '工厂编码',
  `computer_id` bigint NOT NULL COMMENT '电脑台账ID(asset_computer_info.id)',
  `change_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '变更时间',
  `before_config` json DEFAULT NULL COMMENT '变更前配置JSON快照',
  `after_config` json NOT NULL COMMENT '变更后配置JSON快照',
  `change_reason` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '变更原因说明',
  `operator_id` bigint DEFAULT NULL COMMENT '变更操作人ID',
  `remark` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '备注',
  `create_by` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '创建人',
  `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '更新人',
  `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `update_by_name` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '更新人姓名快照',
  `is_deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除标志(0-正常, 1-已删除)',
  `active_flag` tinyint GENERATED ALWAYS AS (if((`is_deleted` = 0),1,NULL)) VIRTUAL COMMENT '有效记录生成列',
  `version` int NOT NULL DEFAULT '0' COMMENT '乐观锁版本号',
  PRIMARY KEY (`id`),
  KEY `idx_comp_hist_computer` (`computer_id`,`change_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='电脑配置变更历史表';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `asset_computer_info` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `company_id` bigint NOT NULL DEFAULT '0' COMMENT '公司ID',
  `factory_id` bigint NOT NULL DEFAULT '0' COMMENT '工厂ID',
  `plant_code` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '' COMMENT '工厂编码',
  `asset_id` bigint NOT NULL COMMENT '关联统一资产主表ID(asset_info.id)',
  `computer_code` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '电脑编号',
  `computer_name` varchar(128) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '电脑名称/主机名',
  `computer_type` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '电脑类型(DESKTOP-台式机/LAPTOP-笔记本/WORKSTATION-工作站/IPC-工控机)',
  `cpu_model` varchar(128) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT 'CPU型号',
  `memory_size` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '内存规格(如 16GB DDR4)',
  `disk_info` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '硬盘配置说明',
  `graphics_card` varchar(128) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '显卡型号',
  `motherboard` varchar(128) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '主板型号',
  `operating_system` varchar(128) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '操作系统版本',
  `ip_address` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT 'IP地址',
  `mac_address` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT 'MAC地址',
  `computer_user` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '当前使用人',
  `computer_location` varchar(128) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '物理放置位置',
  `install_date` date DEFAULT NULL COMMENT '装机/启用日期',
  `antivirus_status` varchar(32) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '杀毒/安全策略状态(INSTALLED/UNINSTALLED/ABNORMAL)',
  `computer_status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'IN_USE' COMMENT '电脑状态(IDLE-闲置/IN_USE-在用/REPAIRING-维修中/SCRAPPED-报废)',
  `remark` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '备注',
  `create_by` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '创建人',
  `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '更新人',
  `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `update_by_name` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '更新人姓名快照',
  `is_deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除标志(0-正常, 1-已删除)',
  `active_flag` tinyint GENERATED ALWAYS AS (if((`is_deleted` = 0),1,NULL)) VIRTUAL COMMENT '有效记录生成列(用于唯一索引过滤)',
  `version` int NOT NULL DEFAULT '0' COMMENT '乐观锁版本号',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_computer_asset_active` (`asset_id`,`active_flag`),
  UNIQUE KEY `uk_computer_code_active` (`computer_code`,`active_flag`),
  KEY `idx_computer_org` (`company_id`,`factory_id`),
  KEY `idx_computer_ip` (`ip_address`),
  KEY `idx_computer_status` (`computer_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='电脑信息台账表';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `asset_computer_repair_record` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `company_id` bigint NOT NULL DEFAULT '0' COMMENT '公司ID',
  `factory_id` bigint NOT NULL DEFAULT '0' COMMENT '工厂ID',
  `plant_code` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '' COMMENT '工厂编码',
  `repair_no` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '维修单号',
  `computer_id` bigint NOT NULL COMMENT '电脑台账ID(asset_computer_info.id)',
  `asset_id` bigint NOT NULL COMMENT '关联统一资产主表ID(asset_info.id)',
  `report_user_id` bigint NOT NULL COMMENT '报修人ID',
  `report_date` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '报修时间',
  `fault_type` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '故障类型(HARDWARE-硬件/SYSTEM-系统/NETWORK-网络/PERIPHERAL-外设)',
  `fault_description` varchar(1000) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '故障现象描述',
  `fault_image` varchar(1000) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '故障现场图片URL(多张逗号分隔)',
  `repair_method` varchar(1000) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '维修处理方案与过程',
  `repair_user_id` bigint DEFAULT NULL COMMENT '维修工程师ID',
  `repair_start_time` datetime DEFAULT NULL COMMENT '维修开始时间',
  `repair_end_time` datetime DEFAULT NULL COMMENT '维修完成时间',
  `repair_cost` decimal(12,2) DEFAULT '0.00' COMMENT '维修费用(元)',
  `replacement_parts` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '更换配件清单',
  `repair_result` varchar(32) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '维修结果(FIXED-已修复/UNREPAIRABLE-无法修复/OUTSOURCED-委外)',
  `repair_status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'PENDING' COMMENT '单据状态(PENDING-待处理/IN_PROGRESS-维修中/COMPLETED-已完工/ACCEPTED-已验收)',
  `acceptance_user_id` bigint DEFAULT NULL COMMENT '验收人ID',
  `acceptance_time` datetime DEFAULT NULL COMMENT '验收时间',
  `remark` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '备注',
  `create_by` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '创建人',
  `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '更新人',
  `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `update_by_name` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '更新人姓名快照',
  `is_deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除标志(0-正常, 1-已删除)',
  `active_flag` tinyint GENERATED ALWAYS AS (if((`is_deleted` = 0),1,NULL)) VIRTUAL COMMENT '有效记录生成列',
  `version` int NOT NULL DEFAULT '0' COMMENT '乐观锁版本号',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_comp_repair_no_active` (`repair_no`,`active_flag`),
  KEY `idx_comp_repair_computer` (`computer_id`),
  KEY `idx_comp_repair_status` (`repair_status`,`report_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='电脑维修记录表';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `asset_depreciation` (
  `id` bigint NOT NULL COMMENT '主键（雪花ID）',
  `company_id` bigint NOT NULL DEFAULT '1' COMMENT '公司ID（V1固定1）',
  `period_month` varchar(7) NOT NULL COMMENT '计提期间（yyyy-MM）',
  `batch_no` varchar(64) NOT NULL COMMENT '批次号（编码中心 ASSET_DEPRECIATION 发号）',
  `asset_count` int NOT NULL DEFAULT '0' COMMENT '计提资产数',
  `asset_total` int NOT NULL DEFAULT '0' COMMENT '本批应处理资产数（快照）',
  `processed_count` int NOT NULL DEFAULT '0' COMMENT '已处理数（分批进度）',
  `last_asset_id` bigint DEFAULT NULL COMMENT '处理进度游标（本页最后一个资产ID）',
  `start_time` datetime(3) DEFAULT NULL COMMENT '执行开始时间',
  `finish_time` datetime(3) DEFAULT NULL COMMENT '执行结束时间',
  `cost_millis` bigint DEFAULT NULL COMMENT '耗时（毫秒）',
  `error_message` varchar(500) DEFAULT NULL COMMENT '失败原因',
  `reversal_of_id` bigint DEFAULT NULL COMMENT '冲销批次指向被冲销批次',
  `reversed_by_id` bigint DEFAULT NULL COMMENT '被冲销批次回指冲销批次',
  `total_depreciation_amount` decimal(18,2) NOT NULL DEFAULT '0.00' COMMENT '本期折旧合计',
  `batch_status` varchar(20) NOT NULL DEFAULT 'RUNNING' COMMENT '批次状态：字典 erp_asset_depreciation_status',
  `batch_type` varchar(20) NOT NULL DEFAULT 'NORMAL' COMMENT '批次类型：字典 erp_asset_depreciation_batch_type',
  `trigger_source` varchar(20) NOT NULL DEFAULT 'MANUAL' COMMENT '触发来源：MANUAL/SCHEDULED',
  `job_id` bigint DEFAULT NULL COMMENT '触发它的 sys_job.job_id',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者',
  `create_time` datetime(3) DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者',
  `update_time` datetime(3) DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `period_active_key` varchar(32) GENERATED ALWAYS AS (if(((`batch_type` = _utf8mb4'NORMAL') and (`batch_status` in (_utf8mb4'RUNNING',_utf8mb4'POSTED'))),concat(`company_id`,_utf8mb4':',`period_month`),NULL)) STORED COMMENT '账期闸门（仅活着的正常批次有值）',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_depreciation_active_period` (`period_active_key`),
  UNIQUE KEY `uk_dep_reversal_of` (`reversal_of_id`),
  KEY `idx_dep_batch_type_status` (`batch_type`,`batch_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='折旧批次';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `asset_depreciation_detail` (
  `id` bigint NOT NULL COMMENT '主键（雪花ID）',
  `company_id` bigint NOT NULL DEFAULT '1' COMMENT '公司ID（V1固定1）',
  `depreciation_id` bigint NOT NULL COMMENT '折旧批次ID（asset_depreciation.id）',
  `period_month` varchar(7) NOT NULL COMMENT '计提期间（yyyy-MM）',
  `asset_id` bigint NOT NULL COMMENT '资产ID（asset_info.id）',
  `asset_code` varchar(64) DEFAULT NULL COMMENT '资产编号快照',
  `asset_name` varchar(128) DEFAULT NULL COMMENT '资产名称快照',
  `original_value` decimal(18,2) DEFAULT NULL COMMENT '原值快照',
  `month_depreciation_amount` decimal(18,2) DEFAULT NULL COMMENT '本月折旧额',
  `entry_type` varchar(20) NOT NULL DEFAULT 'CHARGE' COMMENT '分录类型：字典 erp_asset_depreciation_entry',
  `reversal_of_detail_id` bigint DEFAULT NULL COMMENT '冲销行指向被冲销的 CHARGE 行',
  `accumulated_after` decimal(18,2) DEFAULT NULL COMMENT '计提后累计折旧',
  `net_value_after` decimal(18,2) DEFAULT NULL COMMENT '计提后净值',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者',
  `create_time` datetime(3) DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者',
  `update_time` datetime(3) DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_dep_detail_batch_asset` (`depreciation_id`,`asset_id`),
  KEY `idx_dep_detail_batch_id` (`depreciation_id`),
  KEY `idx_dep_detail_reversal_of` (`reversal_of_detail_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='折旧明细';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `asset_equipment_info` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `company_id` bigint NOT NULL DEFAULT '0' COMMENT '公司ID',
  `factory_id` bigint NOT NULL DEFAULT '0' COMMENT '工厂ID',
  `plant_code` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '' COMMENT '工厂编码',
  `asset_id` bigint NOT NULL COMMENT '关联统一资产主表ID(asset_info.id)',
  `equipment_code` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '生产设备编号',
  `equipment_name` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '生产设备名称',
  `equipment_type` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '设备类别(CNC-加工中心/INJECTION-注塑机/STAMPING-冲压机/ASSEMBLY-装配线/TEST-检测设备)',
  `equipment_model` varchar(128) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '设备规格型号',
  `manufacturer` varchar(128) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '制造厂商',
  `serial_number` varchar(128) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '出厂序列号(S/N)',
  `workshop_id` bigint DEFAULT NULL COMMENT '所属车间ID',
  `production_line_id` bigint DEFAULT NULL COMMENT '所属产线ID',
  `workcenter_id` bigint DEFAULT NULL COMMENT '关联工作中心ID',
  `rated_power` decimal(10,2) DEFAULT NULL COMMENT '额定功率(kW)',
  `voltage_spec` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '电源电压规格(如 380V 3相)',
  `capacity_spec` varchar(128) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '设计产能规格',
  `key_parameters` json DEFAULT NULL COMMENT '关键工艺技术参数JSON',
  `equipment_status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'RUNNING' COMMENT '设备运行状态(RUNNING-运行/IDLE-待机/MAINTENANCE-保养中/REPAIR-故障维修/SCRAPPED-报废)',
  `commission_date` date DEFAULT NULL COMMENT '调试验收投产日期',
  `responsible_user_id` bigint DEFAULT NULL COMMENT '设备责任人ID',
  `remark` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '备注',
  `create_by` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '创建人',
  `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '更新人',
  `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `update_by_name` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '更新人姓名快照',
  `is_deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除标志(0-正常, 1-已删除)',
  `active_flag` tinyint GENERATED ALWAYS AS (if((`is_deleted` = 0),1,NULL)) VIRTUAL COMMENT '有效记录生成列',
  `version` int NOT NULL DEFAULT '0' COMMENT '乐观锁版本号',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_equip_asset_active` (`asset_id`,`active_flag`),
  UNIQUE KEY `uk_equip_code_active` (`equipment_code`,`active_flag`),
  KEY `idx_equip_org` (`company_id`,`factory_id`),
  KEY `idx_equip_line` (`workshop_id`,`production_line_id`,`workcenter_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='生产设备扩展台账表';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `asset_equipment_inspection_binding` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `company_id` bigint NOT NULL DEFAULT '0' COMMENT '公司ID',
  `factory_id` bigint NOT NULL DEFAULT '0' COMMENT '工厂ID',
  `plant_code` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '' COMMENT '工厂编码',
  `equipment_id` bigint NOT NULL COMMENT '生产设备ID(asset_equipment_info.id)',
  `template_id` bigint NOT NULL COMMENT '点检模板ID(asset_inspection_template.id)',
  `inspection_cycle` varchar(32) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '执行周期(SHIFT-每班/DAILY-每日/WEEKLY-每周/MONTHLY-每月)',
  `is_default` tinyint NOT NULL DEFAULT '0' COMMENT '是否默认点检模板(1-是, 0-否)',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态(1-启用, 0-停用)',
  `remark` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '备注',
  `create_by` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '创建人',
  `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '更新人',
  `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `update_by_name` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '更新人姓名快照',
  `is_deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除标志(0-正常, 1-已删除)',
  `active_flag` tinyint GENERATED ALWAYS AS (if((`is_deleted` = 0),1,NULL)) VIRTUAL COMMENT '有效记录生成列',
  `version` int NOT NULL DEFAULT '0' COMMENT '乐观锁版本号',
  PRIMARY KEY (`id`),
  KEY `idx_equip_insp_bind_equip` (`equipment_id`),
  KEY `idx_equip_insp_bind_tpl` (`template_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='生产设备点检模板绑定关系表';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `asset_equipment_product_relation` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `company_id` bigint NOT NULL DEFAULT '0' COMMENT '公司ID',
  `factory_id` bigint NOT NULL DEFAULT '0' COMMENT '工厂ID',
  `plant_code` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '' COMMENT '工厂编码',
  `equipment_id` bigint NOT NULL COMMENT '生产设备ID(asset_equipment_info.id)',
  `product_id` bigint NOT NULL COMMENT '产品/物料ID',
  `product_code` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '产品/物料编码',
  `product_name` varchar(128) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '产品/物料名称',
  `process_id` bigint DEFAULT NULL COMMENT '工序ID',
  `process_code` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '工序编码',
  `process_name` varchar(128) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '工序名称',
  `standard_cycle_time` decimal(10,2) DEFAULT NULL COMMENT '标准单件节拍CT(秒)',
  `standard_capacity_per_hour` decimal(12,2) DEFAULT NULL COMMENT '标准小时产能UPH(件/小时)',
  `mold_id` bigint DEFAULT NULL COMMENT '配套模具ID(可选)',
  `priority_level` int NOT NULL DEFAULT '10' COMMENT '排产优先级(数值越小优先级越高)',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态(1-启用, 0-停用)',
  `remark` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '备注',
  `create_by` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '创建人',
  `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '更新人',
  `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `update_by_name` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '更新人姓名快照',
  `is_deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除标志(0-正常, 1-已删除)',
  `active_flag` tinyint GENERATED ALWAYS AS (if((`is_deleted` = 0),1,NULL)) VIRTUAL COMMENT '有效记录生成列',
  `version` int NOT NULL DEFAULT '0' COMMENT '乐观锁版本号',
  PRIMARY KEY (`id`),
  KEY `idx_equip_prod_equip` (`equipment_id`),
  KEY `idx_equip_prod_product` (`product_id`,`process_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='生产设备与产品工艺产能映射表';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `asset_info` (
  `id` bigint NOT NULL COMMENT '主键（雪花ID）',
  `company_id` bigint NOT NULL DEFAULT '1' COMMENT '公司ID（V1固定1）',
  `asset_code` varchar(64) NOT NULL COMMENT '资产编号',
  `asset_name` varchar(128) NOT NULL COMMENT '资产名称',
  `alias_name` varchar(128) DEFAULT NULL COMMENT '别名',
  `asset_category` varchar(32) NOT NULL COMMENT '资产大类：字典 erp_asset_category',
  `category_id` bigint DEFAULT NULL COMMENT '资产分类ID（末级）',
  `category_code` varchar(50) DEFAULT NULL COMMENT '建档时分类编码快照',
  `category_name` varchar(100) DEFAULT NULL COMMENT '建档时分类名称快照',
  `spec_model` varchar(128) DEFAULT NULL COMMENT '规格型号',
  `serial_no` varchar(64) DEFAULT NULL COMMENT '序列号',
  `nameplate_no` varchar(64) DEFAULT NULL COMMENT '铭牌编号/出厂序列号',
  `brand` varchar(64) DEFAULT NULL COMMENT '品牌',
  `manufacturer` varchar(128) DEFAULT NULL COMMENT '制造厂商',
  `agent` varchar(128) DEFAULT NULL COMMENT '代理厂商',
  `unit` varchar(20) NOT NULL DEFAULT '台' COMMENT '计量单位',
  `purchase_date` date DEFAULT NULL COMMENT '购置日期',
  `enable_date` date DEFAULT NULL COMMENT '启用日期',
  `acquisition_type` varchar(20) NOT NULL COMMENT '取得方式：字典 erp_asset_source_type（内购/外购/投入）',
  `tax_type` varchar(32) DEFAULT NULL COMMENT '税别（字典 erp_asset_tax_type）',
  `original_value` decimal(18,2) NOT NULL DEFAULT '0.00' COMMENT '原值',
  `residual_rate` decimal(5,2) NOT NULL DEFAULT '5.00' COMMENT '预计净残值率(%)',
  `residual_value` decimal(18,2) NOT NULL DEFAULT '0.00' COMMENT '预计净残值',
  `accumulated_depreciation` decimal(18,2) NOT NULL DEFAULT '0.00' COMMENT '累计折旧',
  `net_value` decimal(18,2) NOT NULL DEFAULT '0.00' COMMENT '净值',
  `useful_life_months` int NOT NULL DEFAULT '60' COMMENT '使用寿命(月)',
  `depreciation_method` varchar(32) NOT NULL DEFAULT 'STRAIGHT_LINE' COMMENT '折旧方法：字典 erp_asset_depreciation_method',
  `depreciation_start_rule` varchar(30) DEFAULT NULL COMMENT '实际折旧起算规则',
  `depreciation_start_date` date DEFAULT NULL COMMENT '实际折旧开始日期',
  `dept_id` bigint DEFAULT NULL COMMENT '使用部门ID',
  `dept_name` varchar(64) DEFAULT NULL COMMENT '使用部门快照',
  `custodian_id` bigint DEFAULT NULL COMMENT '保管人ID',
  `custodian_name` varchar(64) DEFAULT NULL COMMENT '保管人快照',
  `responsible_person` varchar(64) DEFAULT NULL COMMENT '责任者',
  `site_id` bigint DEFAULT NULL COMMENT '存放地点ID（site.id）',
  `site_name` varchar(255) DEFAULT NULL COMMENT '存放地点全路径快照（site 名称按层级拼接）',
  `asset_status` varchar(20) NOT NULL DEFAULT 'IDLE' COMMENT '状态：字典 erp_asset_status',
  `introduce_status` tinyint NOT NULL DEFAULT '0' COMMENT '设备引入状态（0-未引入 1-已引入设备档案）',
  `mgmt_category` varchar(20) DEFAULT NULL COMMENT '管理类别',
  `update_by_name` varchar(64) DEFAULT '' COMMENT '更新人姓名快照',
  `del_flag` char(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者',
  `create_time` datetime(3) DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者',
  `update_time` datetime(3) DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_asset_code` (`company_id`,`asset_code`),
  KEY `idx_asset_category_status` (`company_id`,`asset_category`,`asset_status`),
  KEY `idx_asset_custodian` (`company_id`,`custodian_id`),
  KEY `idx_asset_site` (`company_id`,`site_id`),
  KEY `idx_asset_info_category` (`category_id`),
  KEY `idx_category_introduce` (`category_code`,`introduce_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='资产主表';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `asset_inspection_item` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `company_id` bigint NOT NULL DEFAULT '0' COMMENT '公司ID',
  `factory_id` bigint NOT NULL DEFAULT '0' COMMENT '工厂ID',
  `plant_code` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '' COMMENT '工厂编码',
  `item_code` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '点检项目编码',
  `item_name` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '点检项目名称',
  `item_category` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '项目分类(APPEARANCE-外观/ELECTRICAL-电气/TEMPERATURE-温湿度/NETWORK-网络/SAFETY-安全)',
  `check_method` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '检查方式(VISUAL-目视/INSTRUMENT-仪表测量/SYSTEM_CMD-系统指令/MANUAL_TEST-手动测试)',
  `standard_value` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '标准值/合格判定描述',
  `min_value` decimal(14,4) DEFAULT NULL COMMENT '数值下限(定量检查用)',
  `max_value` decimal(14,4) DEFAULT NULL COMMENT '数值上限(定量检查用)',
  `unit` varchar(32) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '计量单位(如 ℃, V, A, %)',
  `required` tinyint NOT NULL DEFAULT '1' COMMENT '是否默认必检(1-是, 0-否)',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态(1-启用, 0-停用)',
  `remark` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '备注',
  `create_by` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '创建人',
  `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '更新人',
  `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `update_by_name` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '更新人姓名快照',
  `is_deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除标志(0-正常, 1-已删除)',
  `active_flag` tinyint GENERATED ALWAYS AS (if((`is_deleted` = 0),1,NULL)) VIRTUAL COMMENT '有效记录生成列',
  `version` int NOT NULL DEFAULT '0' COMMENT '乐观锁版本号',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_insp_item_code_active` (`item_code`,`active_flag`),
  KEY `idx_insp_item_org` (`company_id`,`factory_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='点检标准项目库表';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `asset_inspection_record` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `company_id` bigint NOT NULL DEFAULT '0' COMMENT '公司ID',
  `factory_id` bigint NOT NULL DEFAULT '0' COMMENT '工厂ID',
  `plant_code` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '' COMMENT '工厂编码',
  `inspection_no` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '点检单号',
  `business_type` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '点检业务类型(EQUIPMENT/SERVER/COMPUTER/SURVEILLANCE)',
  `business_id` bigint NOT NULL COMMENT '业务扩展台账ID(如设备/服务器/电脑/监控ID)',
  `asset_id` bigint DEFAULT NULL COMMENT '关联统一资产主表ID(asset_info.id)',
  `template_id` bigint NOT NULL COMMENT '使用的点检模板ID(asset_inspection_template.id)',
  `template_version` int NOT NULL DEFAULT '1' COMMENT '点检时模板版本号快照',
  `inspection_date` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '点检执行时间',
  `inspector_id` bigint NOT NULL COMMENT '点检执行人ID',
  `inspection_status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'DRAFT' COMMENT '点检单状态(DRAFT-草稿/SUBMITTED-已提交/CONFIRMED-已复核)',
  `abnormal_count` int NOT NULL DEFAULT '0' COMMENT '异常项数量',
  `inspection_result` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'PASS' COMMENT '整单点检结论(PASS-正常/ABNORMAL-存在异常)',
  `remark` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '总结备注',
  `submitted_at` datetime DEFAULT NULL COMMENT '提交时间',
  `create_by` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '创建人',
  `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '更新人',
  `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `update_by_name` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '更新人姓名快照',
  `is_deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除标志(0-正常, 1-已删除)',
  `active_flag` tinyint GENERATED ALWAYS AS (if((`is_deleted` = 0),1,NULL)) VIRTUAL COMMENT '有效记录生成列',
  `version` int NOT NULL DEFAULT '0' COMMENT '乐观锁版本号',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_insp_rec_no_active` (`inspection_no`,`active_flag`),
  KEY `idx_insp_rec_biz` (`business_type`,`business_id`),
  KEY `idx_insp_rec_date` (`inspection_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='点检执行记录主表';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `asset_inspection_record_detail` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `company_id` bigint NOT NULL DEFAULT '0' COMMENT '公司ID',
  `factory_id` bigint NOT NULL DEFAULT '0' COMMENT '工厂ID',
  `plant_code` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '' COMMENT '工厂编码',
  `record_id` bigint NOT NULL COMMENT '点检记录主表ID(asset_inspection_record.id)',
  `item_id` bigint DEFAULT NULL COMMENT '点检项目ID快照',
  `item_code` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '点检项目编码快照',
  `item_name` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '点检项目名称快照',
  `check_method` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '检查方式快照',
  `standard_value` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '标准值快照',
  `actual_value` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '实际检查结果/测量值',
  `result` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'PASS' COMMENT '单项结论(PASS-正常/ABNORMAL-异常/NA-不适用)',
  `abnormal_description` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '异常情况描述',
  `attachment_ids` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '现场照片/附件ID列表(逗号分隔)',
  `remark` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '备注',
  `create_by` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '创建人',
  `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '更新人',
  `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `update_by_name` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '更新人姓名快照',
  `is_deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除标志(0-正常, 1-已删除)',
  `active_flag` tinyint GENERATED ALWAYS AS (if((`is_deleted` = 0),1,NULL)) VIRTUAL COMMENT '有效记录生成列',
  `version` int NOT NULL DEFAULT '0' COMMENT '乐观锁版本号',
  PRIMARY KEY (`id`),
  KEY `idx_insp_det_record` (`record_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='点检执行记录明细表';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `asset_inspection_template` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `company_id` bigint NOT NULL DEFAULT '0' COMMENT '公司ID',
  `factory_id` bigint NOT NULL DEFAULT '0' COMMENT '工厂ID',
  `plant_code` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '' COMMENT '工厂编码',
  `template_code` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '点检模板编码',
  `template_name` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '点检模板名称',
  `business_type` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '适用业务类型(EQUIPMENT-生产设备/SERVER-服务器/COMPUTER-电脑/SURVEILLANCE-监控)',
  `inspection_type` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '点检类型(DAILY-日常点检/WEEKLY-周检/MONTHLY-月检/SPECIAL-专项点检)',
  `template_version` int NOT NULL DEFAULT '1' COMMENT '模板业务版本号',
  `description` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '模板适用范围与说明',
  `status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'ACTIVE' COMMENT '模板状态(DRAFT-草稿/ACTIVE-启用/DISABLED-停用)',
  `remark` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '备注',
  `create_by` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '创建人',
  `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '更新人',
  `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `update_by_name` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '更新人姓名快照',
  `is_deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除标志(0-正常, 1-已删除)',
  `active_flag` tinyint GENERATED ALWAYS AS (if((`is_deleted` = 0),1,NULL)) VIRTUAL COMMENT '有效记录生成列',
  `version` int NOT NULL DEFAULT '0' COMMENT '乐观锁版本号',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_insp_tpl_code_active` (`template_code`,`active_flag`),
  KEY `idx_insp_tpl_type` (`business_type`,`inspection_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='点检模板主表';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `asset_inspection_template_item` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `company_id` bigint NOT NULL DEFAULT '0' COMMENT '公司ID',
  `factory_id` bigint NOT NULL DEFAULT '0' COMMENT '工厂ID',
  `plant_code` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '' COMMENT '工厂编码',
  `template_id` bigint NOT NULL COMMENT '点检模板ID(asset_inspection_template.id)',
  `item_id` bigint NOT NULL COMMENT '点检项目ID(asset_inspection_item.id)',
  `sort_order` int NOT NULL DEFAULT '1' COMMENT '展示排序号',
  `required` tinyint NOT NULL DEFAULT '1' COMMENT '模板内是否必检(1-是, 0-否)',
  `standard_value` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '模板覆盖标准值(为空则继承项目库标准)',
  `min_value` decimal(14,4) DEFAULT NULL COMMENT '模板覆盖数值下限',
  `max_value` decimal(14,4) DEFAULT NULL COMMENT '模板覆盖数值上限',
  `remark` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '备注',
  `create_by` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '创建人',
  `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '更新人',
  `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `update_by_name` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '更新人姓名快照',
  `is_deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除标志(0-正常, 1-已删除)',
  `active_flag` tinyint GENERATED ALWAYS AS (if((`is_deleted` = 0),1,NULL)) VIRTUAL COMMENT '有效记录生成列',
  `version` int NOT NULL DEFAULT '0' COMMENT '乐观锁版本号',
  PRIMARY KEY (`id`),
  KEY `idx_insp_tpl_item_tpl` (`template_id`,`sort_order`),
  KEY `idx_insp_tpl_item_item` (`item_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='点检模板明细关联表';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `asset_purchase_relation` (
  `id` bigint NOT NULL COMMENT '主键（雪花ID）',
  `company_id` bigint NOT NULL DEFAULT '1' COMMENT '公司ID（V1固定1）',
  `asset_id` bigint NOT NULL COMMENT '资产ID（asset_info.id）',
  `purchase_order_id` bigint DEFAULT NULL COMMENT '采购订单ID（快照，不建外键）',
  `purchase_order_no` varchar(64) DEFAULT NULL COMMENT '采购订单号快照',
  `receipt_id` bigint DEFAULT NULL COMMENT '采购收货单ID（快照）',
  `receipt_no` varchar(64) DEFAULT NULL COMMENT '采购收货单号快照',
  `receipt_item_id` bigint DEFAULT NULL COMMENT '收货明细行ID',
  `capitalization_id` bigint DEFAULT NULL COMMENT '待转固池行ID',
  `supplier_id` bigint DEFAULT NULL COMMENT '供应商ID（快照）',
  `supplier_name` varchar(128) DEFAULT NULL COMMENT '供应商名称快照',
  `warranty_expire_date` date DEFAULT NULL COMMENT '质保到期日',
  `unit_price` decimal(18,4) DEFAULT NULL COMMENT '来源单价（= 资产原值口径）',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者',
  `create_time` datetime(3) DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者',
  `update_time` datetime(3) DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_asset_purchase_asset` (`company_id`,`asset_id`),
  KEY `idx_apr_receipt_item` (`receipt_item_id`),
  KEY `idx_apr_capitalization` (`capitalization_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='资产采购关联';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `asset_repair_part` (
  `id` bigint NOT NULL COMMENT '主键（雪花ID）',
  `company_id` bigint NOT NULL DEFAULT '1' COMMENT '公司ID（V1固定1）',
  `repair_id` bigint NOT NULL COMMENT '维修工单ID（asset_repair_record.id）',
  `asset_id` bigint NOT NULL COMMENT '资产ID（asset_info.id），冗余用于按设备聚合备件成本',
  `line_no` int NOT NULL COMMENT '工单内备件行号（10/20/30…，不与 inv_issue_item.line_no 对齐）',
  `material_id` bigint NOT NULL COMMENT '物料ID（material.id）',
  `material_code` varchar(64) DEFAULT NULL COMMENT '物料编码快照',
  `material_name` varchar(128) DEFAULT NULL COMMENT '物料名称快照',
  `spec_model` varchar(255) DEFAULT NULL COMMENT '规格型号快照',
  `unit_id` bigint DEFAULT NULL COMMENT '基本单位ID',
  `unit_name` varchar(32) DEFAULT NULL COMMENT '基本单位名',
  `plan_qty` decimal(18,4) NOT NULL DEFAULT '0.0000' COMMENT '计划领用量',
  `issue_id` bigint DEFAULT NULL COMMENT '该行归属的出库单ID（可多张：已过账的锁定、新行进新草稿）',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者',
  `create_time` datetime(3) DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者',
  `update_time` datetime(3) DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_repair_part_line` (`repair_id`,`line_no`),
  KEY `idx_repair_part_asset` (`asset_id`),
  KEY `idx_repair_part_issue` (`issue_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='维修工单备件行（不存数量与成本，查询时 join 出库明细）';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `asset_repair_record` (
  `id` bigint NOT NULL COMMENT '主键（雪花ID）',
  `company_id` bigint NOT NULL DEFAULT '1' COMMENT '公司ID（V1固定1）',
  `repair_no` varchar(64) NOT NULL COMMENT '维修单号（编码中心 ASSET_REPAIR 发号）',
  `asset_id` bigint NOT NULL COMMENT '资产ID（asset_info.id）',
  `asset_code` varchar(64) DEFAULT NULL COMMENT '资产编号快照',
  `asset_name` varchar(128) DEFAULT NULL COMMENT '资产名称快照',
  `source_type` varchar(20) NOT NULL DEFAULT 'MANUAL' COMMENT '来源：字典 erp_asset_repair_source',
  `source_id` bigint DEFAULT NULL COMMENT '来源单据ID（点检记录ID）',
  `fault_type` varchar(64) DEFAULT NULL COMMENT '故障类型(字典erp_eam_fault_type)',
  `fault_desc` varchar(500) NOT NULL COMMENT '故障描述',
  `repair_status` varchar(20) NOT NULL DEFAULT 'PENDING' COMMENT '维修状态：字典 erp_asset_repair_status',
  `repair_person_name` varchar(64) DEFAULT NULL COMMENT '维修人姓名',
  `repair_cost` decimal(18,2) NOT NULL DEFAULT '0.00' COMMENT '维修费用',
  `other_cost` decimal(18,2) NOT NULL DEFAULT '0.00' COMMENT '人工/外包等非备件费用',
  `solution_desc` varchar(500) DEFAULT NULL COMMENT '处理方案',
  `completed_time` datetime(3) DEFAULT NULL COMMENT '完结时间',
  `update_by_name` varchar(64) DEFAULT '' COMMENT '更新人姓名快照',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者',
  `create_time` datetime(3) DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者',
  `update_time` datetime(3) DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `start_time` datetime(3) DEFAULT NULL COMMENT '开始维修时间',
  `downtime_minutes` int NOT NULL DEFAULT '0' COMMENT '停机分钟(finish_time-start_time)',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_asset_repair_no` (`company_id`,`repair_no`),
  KEY `idx_repair_asset_status` (`asset_id`,`repair_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='维修工单';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `asset_scrap_record` (
  `id` bigint NOT NULL COMMENT '主键（雪花ID）',
  `company_id` bigint NOT NULL DEFAULT '1' COMMENT '公司ID（V1固定1）',
  `scrap_no` varchar(64) NOT NULL COMMENT '报废单号（编码中心 ASSET_SCRAP 发号）',
  `asset_id` bigint NOT NULL COMMENT '资产ID（asset_info.id）',
  `asset_code` varchar(64) DEFAULT NULL COMMENT '资产编号快照',
  `asset_name` varchar(128) DEFAULT NULL COMMENT '资产名称快照',
  `scrap_date` date NOT NULL COMMENT '报废日期',
  `scrap_reason` varchar(500) NOT NULL COMMENT '报废原因',
  `net_value_at_scrap` decimal(18,2) NOT NULL DEFAULT '0.00' COMMENT '报废时净值快照',
  `salvage_income` decimal(18,2) NOT NULL DEFAULT '0.00' COMMENT '残值收入',
  `disposal_site_id` bigint DEFAULT NULL COMMENT '处置去向地点ID（site.id）',
  `disposal_site_name` varchar(255) DEFAULT NULL COMMENT '处置去向全路径快照',
  `approval_status` varchar(20) NOT NULL DEFAULT 'PENDING' COMMENT '审批状态：字典 erp_asset_scrap_approval',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者',
  `create_time` datetime(3) DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者',
  `update_time` datetime(3) DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_asset_scrap_no` (`company_id`,`scrap_no`),
  UNIQUE KEY `uk_scrap_asset_id` (`asset_id`),
  KEY `idx_scrap_disposal_site` (`disposal_site_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='报废记录';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `asset_server_config_history` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `company_id` bigint NOT NULL DEFAULT '0' COMMENT '公司ID',
  `factory_id` bigint NOT NULL DEFAULT '0' COMMENT '工厂ID',
  `plant_code` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '' COMMENT '工厂编码',
  `server_id` bigint NOT NULL COMMENT '服务器ID(asset_server_info.id)',
  `change_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '变更时间',
  `before_config` json DEFAULT NULL COMMENT '变更前配置JSON快照',
  `after_config` json NOT NULL COMMENT '变更后配置JSON快照',
  `change_reason` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '变更原因说明',
  `operator_id` bigint DEFAULT NULL COMMENT '变更操作人ID',
  `remark` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '备注',
  `create_by` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '创建人',
  `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '更新人',
  `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `update_by_name` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '更新人姓名快照',
  `is_deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除标志(0-正常, 1-已删除)',
  `active_flag` tinyint GENERATED ALWAYS AS (if((`is_deleted` = 0),1,NULL)) VIRTUAL COMMENT '有效记录生成列',
  `version` int NOT NULL DEFAULT '0' COMMENT '乐观锁版本号',
  PRIMARY KEY (`id`),
  KEY `idx_srv_hist_server` (`server_id`,`change_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='服务器配置变更历史表';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `asset_server_disk` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `company_id` bigint NOT NULL DEFAULT '0' COMMENT '公司ID',
  `factory_id` bigint NOT NULL DEFAULT '0' COMMENT '工厂ID',
  `plant_code` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '' COMMENT '工厂编码',
  `server_id` bigint NOT NULL COMMENT '所属服务器ID(asset_server_info.id)',
  `disk_name` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '磁盘名称/盘符(如 /dev/sda, /dev/nvme0n1, D:)',
  `disk_type` varchar(32) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '介质类型(NVME/SSD/SAS/SATA)',
  `capacity_gb` decimal(12,2) DEFAULT NULL COMMENT '容量(GB)',
  `raid_level` varchar(32) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT 'RAID级别(RAID0/RAID1/RAID5/RAID10/NONE)',
  `mount_point` varchar(128) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '挂载点路径(如 /data)',
  `remark` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '备注',
  `create_by` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '创建人',
  `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '更新人',
  `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `update_by_name` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '更新人姓名快照',
  `is_deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除标志(0-正常, 1-已删除)',
  `active_flag` tinyint GENERATED ALWAYS AS (if((`is_deleted` = 0),1,NULL)) VIRTUAL COMMENT '有效记录生成列',
  `version` int NOT NULL DEFAULT '0' COMMENT '乐观锁版本号',
  PRIMARY KEY (`id`),
  KEY `idx_srv_disk_server` (`server_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='服务器磁盘明细子表';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `asset_server_info` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `company_id` bigint NOT NULL DEFAULT '0' COMMENT '公司ID',
  `factory_id` bigint NOT NULL DEFAULT '0' COMMENT '工厂ID',
  `plant_code` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '' COMMENT '工厂编码',
  `asset_id` bigint NOT NULL COMMENT '关联统一资产主表ID(asset_info.id)',
  `server_code` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '服务器编号',
  `server_name` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '服务器名称',
  `server_type` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '服务器类型(PHYSICAL-物理机/VM-虚拟机/CLOUD-云服务器/BLADE-刀片机)',
  `manufacturer` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '厂商(Dell/HPE/Huawei/Inspur等)',
  `server_model` varchar(128) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '服务器型号',
  `cpu_model` varchar(128) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT 'CPU型号',
  `cpu_cores` int DEFAULT NULL COMMENT 'CPU总核数',
  `memory_size` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '总内存容量(如 128GB ECC)',
  `disk_config` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '磁盘阵列与总容量摘要',
  `operating_system` varchar(128) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '操作系统(如 Rocky Linux 9.4 / Windows Server 2022)',
  `ip_address` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '主业务IP地址',
  `management_ip` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '带外管理IP(iDRAC/iLO/BMC)',
  `hostname` varchar(128) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '操作系统主机名',
  `rack_location` varchar(128) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '机房与机柜U位(如 A机房-03柜-U12)',
  `server_purpose` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '服务器用途说明',
  `service_status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'RUNNING' COMMENT '运行状态(RUNNING-运行中/STANDBY-备用/MAINTENANCE-维护中/OFFLINE-已下线)',
  `online_date` date DEFAULT NULL COMMENT '上线投运日期',
  `warranty_end_date` date DEFAULT NULL COMMENT '原厂维保到期日期',
  `remark` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '备注',
  `create_by` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '创建人',
  `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '更新人',
  `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `update_by_name` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '更新人姓名快照',
  `is_deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除标志(0-正常, 1-已删除)',
  `active_flag` tinyint GENERATED ALWAYS AS (if((`is_deleted` = 0),1,NULL)) VIRTUAL COMMENT '有效记录生成列',
  `version` int NOT NULL DEFAULT '0' COMMENT '乐观锁版本号',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_server_asset_active` (`asset_id`,`active_flag`),
  UNIQUE KEY `uk_server_code_active` (`server_code`,`active_flag`),
  KEY `idx_server_org` (`company_id`,`factory_id`),
  KEY `idx_server_ip` (`ip_address`),
  KEY `idx_server_status` (`service_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='服务器信息主表';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `asset_server_network` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `company_id` bigint NOT NULL DEFAULT '0' COMMENT '公司ID',
  `factory_id` bigint NOT NULL DEFAULT '0' COMMENT '工厂ID',
  `plant_code` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '' COMMENT '工厂编码',
  `server_id` bigint NOT NULL COMMENT '所属服务器ID(asset_server_info.id)',
  `nic_name` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '网卡名称(如 eth0, ens192, bond0)',
  `ip_address` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '网卡IP地址',
  `subnet_mask` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '子网掩码',
  `gateway` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '默认网关',
  `mac_address` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT 'MAC地址',
  `vlan_id` int DEFAULT NULL COMMENT 'VLAN ID',
  `purpose` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '网络用途(BUSINESS-业务网/STORAGE-存储网/HEARTBEAT-心跳网/MGMT-管理网)',
  `remark` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '备注',
  `create_by` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '创建人',
  `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '更新人',
  `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `update_by_name` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '更新人姓名快照',
  `is_deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除标志(0-正常, 1-已删除)',
  `active_flag` tinyint GENERATED ALWAYS AS (if((`is_deleted` = 0),1,NULL)) VIRTUAL COMMENT '有效记录生成列',
  `version` int NOT NULL DEFAULT '0' COMMENT '乐观锁版本号',
  PRIMARY KEY (`id`),
  KEY `idx_srv_net_server` (`server_id`),
  KEY `idx_srv_net_ip` (`ip_address`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='服务器网卡明细子表';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `asset_server_service` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `company_id` bigint NOT NULL DEFAULT '0' COMMENT '公司ID',
  `factory_id` bigint NOT NULL DEFAULT '0' COMMENT '工厂ID',
  `plant_code` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '' COMMENT '工厂编码',
  `server_id` bigint NOT NULL COMMENT '所属服务器ID(asset_server_info.id)',
  `service_name` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '服务/中间件名称(如 MySQL 8.0 / Redis / bory-admin)',
  `service_code` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '服务标识编码',
  `port` int DEFAULT NULL COMMENT '监听端口号',
  `environment` varchar(32) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '部署环境(PROD-生产/STAGING-预发/TEST-测试/DEV-开发)',
  `service_status` varchar(32) COLLATE utf8mb4_unicode_ci DEFAULT 'RUNNING' COMMENT '服务状态(RUNNING-运行中/STOPPED-已停止)',
  `owner_department_id` bigint DEFAULT NULL COMMENT '负责部门ID',
  `remark` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '备注',
  `create_by` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '创建人',
  `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '更新人',
  `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `update_by_name` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '更新人姓名快照',
  `is_deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除标志(0-正常, 1-已删除)',
  `active_flag` tinyint GENERATED ALWAYS AS (if((`is_deleted` = 0),1,NULL)) VIRTUAL COMMENT '有效记录生成列',
  `version` int NOT NULL DEFAULT '0' COMMENT '乐观锁版本号',
  PRIMARY KEY (`id`),
  KEY `idx_srv_svc_server` (`server_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='服务器部署服务明细子表';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `asset_surveillance_device` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `company_id` bigint NOT NULL DEFAULT '0' COMMENT '公司ID',
  `factory_id` bigint NOT NULL DEFAULT '0' COMMENT '工厂ID',
  `plant_code` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '' COMMENT '工厂编码',
  `asset_id` bigint DEFAULT NULL COMMENT '关联统一资产主表ID(asset_info.id, 允许为空)',
  `device_code` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '监控设备编号',
  `device_name` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '监控设备名称',
  `device_type` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '设备类型(NVR-网络录像机/DVR-硬盘录像机/MATRIX-视频矩阵/PLATFORM-流媒体服务器)',
  `brand` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '品牌(海康威视/大华/宇视等)',
  `model` varchar(128) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '设备型号',
  `ip_address` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT 'IP地址',
  `port` int DEFAULT NULL COMMENT '服务端口号',
  `channel_count` int DEFAULT NULL COMMENT '支持最大通道数',
  `storage_capacity` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '存储总容量(如 32TB)',
  `installation_location` varchar(128) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '安装位置',
  `device_status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'ONLINE' COMMENT '设备状态(ONLINE-在线/OFFLINE-离线/FAULT-故障/SCRAPPED-报废)',
  `remark` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '备注',
  `create_by` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '创建人',
  `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '更新人',
  `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `update_by_name` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '更新人姓名快照',
  `is_deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除标志(0-正常, 1-已删除)',
  `active_flag` tinyint GENERATED ALWAYS AS (if((`is_deleted` = 0),1,NULL)) VIRTUAL COMMENT '有效记录生成列',
  `version` int NOT NULL DEFAULT '0' COMMENT '乐观锁版本号',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_surv_dev_code_active` (`device_code`,`active_flag`),
  UNIQUE KEY `uk_surv_dev_asset_active` (`asset_id`,`active_flag`),
  KEY `idx_surv_dev_org` (`company_id`,`factory_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='监控主机(NVR/DVR)台账表';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `asset_transfer_log` (
  `id` bigint NOT NULL COMMENT '流转记录主键ID（雪花算法）',
  `transfer_no` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '流转单号',
  `asset_id` bigint NOT NULL COMMENT '关联主资产ID（asset_info.id）',
  `action_type` varchar(24) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '流转动作（RECEIVE/BORROW/RETURN/TRANSFER/REPAIR_IN/REPAIR_OUT/SCRAP/STOCKTAKE_ADJ）',
  `before_status` varchar(20) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '变更前资产状态',
  `after_status` varchar(20) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '变更后资产状态',
  `from_dept_id` bigint DEFAULT NULL COMMENT '原使用/保管部门ID',
  `from_dept_name` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '原使用/保管部门名称',
  `to_dept_id` bigint DEFAULT NULL COMMENT '新使用/保管部门ID',
  `to_dept_name` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '新使用/保管部门名称',
  `from_user_id` bigint DEFAULT NULL COMMENT '原使用/保管人ID',
  `from_user_name` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '原使用/保管人姓名',
  `to_user_id` bigint DEFAULT NULL COMMENT '新使用/保管人ID',
  `to_user_name` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '新使用/保管人姓名',
  `from_place_id` bigint DEFAULT NULL COMMENT '原存放地点ID（地点主数据 site.id）',
  `from_location` varchar(128) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '原存放地点快照',
  `to_place_id` bigint DEFAULT NULL COMMENT '新存放地点ID（地点主数据 site.id）',
  `to_location` varchar(128) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '新存放地点快照',
  `expected_return_date` date DEFAULT NULL COMMENT '预计归还日期（借用场景）',
  `actual_return_date` date DEFAULT NULL COMMENT '实际归还日期（归还场景）',
  `accessory_snapshot` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '随附配件交接快照',
  `handler_id` bigint DEFAULT NULL COMMENT '经办人ID',
  `handler_name` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '经办人姓名',
  `approver_name` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '审批人姓名',
  `action_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '流转发生时间',
  `reason` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '流转原因/故障描述/报废说明',
  `del_flag` char(1) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '0' COMMENT '删除标志（0代表存在，2代表删除）',
  `active_flag` bigint GENERATED ALWAYS AS ((case when (`del_flag` = _utf8mb4'0') then 0 else `id` end)) STORED COMMENT '有效记录标识列',
  `create_by` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT '' COMMENT '创建者',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT '' COMMENT '更新者',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `update_by_name` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT '' COMMENT '更新者姓名',
  `remark` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_transfer_no_active` (`transfer_no`,`active_flag`),
  KEY `idx_transfer_asset_time` (`asset_id`,`action_time`),
  KEY `idx_transfer_to_user_action` (`to_user_id`,`action_type`),
  KEY `idx_transfer_borrow_return` (`action_type`,`actual_return_date`,`expected_return_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='资产流转记录表';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `eam_calibration_record` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `company_id` bigint NOT NULL DEFAULT '0' COMMENT '公司ID',
  `factory_id` bigint NOT NULL DEFAULT '0' COMMENT '工厂ID',
  `plant_code` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '' COMMENT '工厂编码',
  `equip_id` bigint NOT NULL COMMENT '设备ID(eam_equipment.id)',
  `equip_code` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '设备编码快照',
  `equip_name` varchar(128) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '设备名称快照',
  `cert_no` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '校准证书编号',
  `accuracy_class` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '精度等级/允许误差',
  `calibration_cycle_months` int NOT NULL DEFAULT '12' COMMENT '校准周期(月)',
  `last_cal_date` date NOT NULL COMMENT '上次校准日期',
  `next_cal_date` date NOT NULL COMMENT '下次到期日期',
  `agency` varchar(128) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '校准/检定机构',
  `remark` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '备注',
  `create_by` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '创建人',
  `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '更新人',
  `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `update_by_name` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '更新人姓名快照',
  `is_deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除标志(0-正常,1-已删除)',
  `active_flag` tinyint GENERATED ALWAYS AS (if((`is_deleted` = 0),1,NULL)) VIRTUAL COMMENT '有效记录生成列',
  `version` int NOT NULL DEFAULT '0' COMMENT '乐观锁版本号',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_cal_equip_active` (`equip_id`,`active_flag`),
  KEY `idx_cal_next_date` (`next_cal_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='设备校准台账表';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `eam_equipment` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `company_id` bigint NOT NULL DEFAULT '0' COMMENT '公司ID',
  `factory_id` bigint NOT NULL DEFAULT '0' COMMENT '工厂ID',
  `plant_code` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '' COMMENT '工厂编码',
  `asset_id` bigint NOT NULL COMMENT '关联固定资产asset_info.id',
  `equip_code` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '设备编码(=资产编号快照)',
  `asset_name` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '资产名称快照',
  `category_id` bigint DEFAULT NULL COMMENT '固定资产分类ID快照',
  `category_code` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '分类编码快照',
  `category_name` varchar(128) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '分类名称快照',
  `model_spec` varchar(200) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '规格型号快照',
  `manufacturer` varchar(128) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '厂商/品牌快照',
  `serial_no` varchar(128) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '序列号快照',
  `unit` varchar(32) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '计量单位快照',
  `enable_date` date DEFAULT NULL COMMENT '启用日期快照(优先asset_equipment_info.commission_date,否则资产enable_date/purchase_date)',
  `asset_value` decimal(14,2) DEFAULT NULL COMMENT '资产原值快照',
  `workshop` varchar(100) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '所属车间',
  `line_name` varchar(100) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '产线/工位',
  `responsible_person` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '责任人(默认资产保管人)',
  `status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'RUNNING' COMMENT '设备状态(RUNNING/STANDBY/REPAIRING/MAINTENANCE/SCRAPPED)',
  `remark` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '备注',
  `create_by` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '创建人',
  `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '更新人',
  `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `update_by_name` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '更新人姓名快照',
  `is_deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除标志(0-正常,1-已删除)',
  `active_flag` tinyint GENERATED ALWAYS AS (if((`is_deleted` = 0),1,NULL)) VIRTUAL COMMENT '有效记录生成列',
  `version` int NOT NULL DEFAULT '0' COMMENT '乐观锁版本号',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_equip_asset_active` (`asset_id`,`active_flag`),
  UNIQUE KEY `uk_equip_code_active` (`equip_code`,`active_flag`),
  KEY `idx_equip_category` (`category_id`),
  KEY `idx_equip_workshop_status` (`workshop`,`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='设备档案表';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `eam_maintenance_task` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `company_id` bigint NOT NULL DEFAULT '0' COMMENT '公司ID',
  `factory_id` bigint NOT NULL DEFAULT '0' COMMENT '工厂ID',
  `plant_code` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '' COMMENT '工厂编码',
  `task_no` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '任务号(编码引擎EAM_MAINTENANCE)',
  `equip_id` bigint NOT NULL COMMENT '设备ID(eam_equipment.id)',
  `equip_code` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '设备编码快照',
  `equip_name` varchar(128) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '设备名称快照',
  `level` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '保养级别(LEVEL_1/LEVEL_2/OVERHAUL)',
  `plan_date` date NOT NULL COMMENT '计划保养日期',
  `actual_finish_time` datetime(3) DEFAULT NULL COMMENT '实际完工时间',
  `executor` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '执行人',
  `status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'SCHEDULED' COMMENT '状态(SCHEDULED/EXECUTING/COMPLETED)',
  `work_hours` decimal(6,2) NOT NULL DEFAULT '0.00' COMMENT '工时(小时)',
  `checklist_summary` varchar(1000) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '作业标准与项目清单',
  `remark` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '备注',
  `create_by` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '创建人',
  `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '更新人',
  `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `update_by_name` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '更新人姓名快照',
  `is_deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除标志(0-正常,1-已删除)',
  `active_flag` tinyint GENERATED ALWAYS AS (if((`is_deleted` = 0),1,NULL)) VIRTUAL COMMENT '有效记录生成列',
  `version` int NOT NULL DEFAULT '0' COMMENT '乐观锁版本号',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_task_no_active` (`task_no`,`active_flag`),
  KEY `idx_task_equip_plan` (`equip_id`,`plan_date`),
  KEY `idx_task_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='设备保养任务表';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `mold_component` (
  `id` bigint NOT NULL COMMENT '主键（雪花ID）',
  `mold_id` bigint NOT NULL COMMENT '所属模具ID',
  `component_code` varchar(64) NOT NULL COMMENT '组件编号',
  `component_name` varchar(150) NOT NULL COMMENT '组件名称',
  `component_type` varchar(50) DEFAULT NULL COMMENT '组件类型（模仁/镶件/顶针/滑块等）',
  `material_id` bigint DEFAULT NULL COMMENT '对应备件物料ID（V1仅记录，不扣库存）',
  `specification` varchar(200) DEFAULT NULL COMMENT '规格',
  `quantity` decimal(12,3) NOT NULL DEFAULT '1.000' COMMENT '数量',
  `life_method` varchar(30) DEFAULT NULL COMMENT '组件寿命方式',
  `design_life` decimal(18,3) DEFAULT NULL COMMENT '设计寿命',
  `current_life` decimal(18,3) NOT NULL DEFAULT '0.000' COMMENT '当前累计寿命',
  `status` varchar(20) NOT NULL DEFAULT 'NORMAL' COMMENT '状态：NORMAL/REPLACED/DISABLED',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者',
  `create_time` datetime(3) DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者',
  `update_time` datetime(3) DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_mold_component` (`mold_id`,`component_code`),
  KEY `idx_component_material` (`material_id`),
  KEY `idx_component_status` (`mold_id`,`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='模具组件档案';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `mold_file` (
  `id` bigint NOT NULL COMMENT '主键（雪花ID）',
  `mold_id` bigint NOT NULL COMMENT '模具ID',
  `file_name` varchar(255) NOT NULL COMMENT '文件名称',
  `file_url` varchar(1000) NOT NULL COMMENT '文件存储地址',
  `file_type` varchar(50) DEFAULT NULL COMMENT '扩展名/MIME',
  `file_category` varchar(30) DEFAULT NULL COMMENT '分类：DRAWING/PHOTO/MANUAL/OTHER',
  `file_size` bigint DEFAULT NULL COMMENT '文件大小(字节)',
  `version_no` varchar(50) DEFAULT NULL COMMENT '文件版本号',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `create_by` varchar(64) DEFAULT '' COMMENT '上传人',
  `create_time` datetime(3) DEFAULT NULL COMMENT '上传时间',
  PRIMARY KEY (`id`),
  KEY `idx_mold_file` (`mold_id`,`file_category`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='模具文件';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `mold_life_record` (
  `id` bigint NOT NULL COMMENT '主键（雪花ID）',
  `mold_id` bigint NOT NULL COMMENT '模具ID',
  `usage_id` bigint DEFAULT NULL COMMENT '关联使用记录ID',
  `idem_key` varchar(128) NOT NULL COMMENT '幂等键：INIT/USAGE/REVERSAL/ADJUST/OUTSOURCE（C07）',
  `change_type` varchar(30) NOT NULL COMMENT '变动类型：INITIAL/USAGE/ADJUST/REVERSAL',
  `source_type` varchar(30) DEFAULT NULL COMMENT '来源：USAGE/MANUAL/OUTSOURCE',
  `source_ref` varchar(100) DEFAULT NULL COMMENT '来源单号或业务引用',
  `change_qty` decimal(18,3) NOT NULL COMMENT '寿命变化量（消耗为负）',
  `before_life` decimal(18,3) NOT NULL COMMENT '变化前累计寿命',
  `after_life` decimal(18,3) NOT NULL COMMENT '变化后累计寿命',
  `life_method` varchar(30) NOT NULL COMMENT '寿命方式：COUNTER/OUTPUT_QTY',
  `reason` varchar(500) DEFAULT NULL COMMENT '变化原因',
  `operator_id` bigint DEFAULT NULL COMMENT '操作人ID',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建人',
  `create_time` datetime(3) DEFAULT NULL COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_life_idem` (`idem_key`),
  KEY `idx_mold_time` (`mold_id`,`create_time`),
  KEY `idx_usage_id` (`usage_id`),
  KEY `idx_source_ref` (`source_type`,`source_ref`),
  KEY `idx_change_type` (`change_type`,`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='模具寿命变化台账（只追加）';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `mold_location_log` (
  `id` bigint NOT NULL COMMENT '主键（雪花ID）',
  `mold_id` bigint NOT NULL COMMENT '模具ID',
  `before_site_id` bigint DEFAULT NULL COMMENT '原地点ID',
  `before_site_name` varchar(255) DEFAULT NULL COMMENT '原地点全路径快照',
  `after_site_id` bigint DEFAULT NULL COMMENT '新地点ID',
  `after_site_name` varchar(255) DEFAULT NULL COMMENT '新地点全路径快照',
  `change_reason` varchar(500) DEFAULT NULL COMMENT '变更原因',
  `source_type` varchar(30) DEFAULT NULL COMMENT '来源业务类型',
  `source_id` bigint DEFAULT NULL COMMENT '来源单据ID',
  `operator_id` bigint DEFAULT NULL COMMENT '操作人ID',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建人',
  `create_time` datetime(3) DEFAULT NULL COMMENT '变更时间',
  PRIMARY KEY (`id`),
  KEY `idx_mold_time` (`mold_id`,`create_time`),
  KEY `idx_after_site` (`after_site_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='模具位置变更记录（只追加）';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
-- NOTE 代码零引用（孤儿表）：bory-ams 内无 MoldMaintenanceOrder 实体/Mapper，模具保养工单未落实现
CREATE TABLE IF NOT EXISTS `mold_maintenance_order` (
  `id` bigint NOT NULL COMMENT '主键（雪花ID）',
  `order_no` varchar(64) NOT NULL COMMENT '保养工单号（编码中心 MW）',
  `mold_id` bigint NOT NULL COMMENT '模具ID',
  `plan_id` bigint DEFAULT NULL COMMENT '来源保养计划ID',
  `idempotent_key` varchar(128) NOT NULL COMMENT '幂等键：planId:CAL:yyyyMMdd / planId:LIFE:n / MANUAL:雪花',
  `trigger_type` varchar(30) NOT NULL COMMENT '触发方式：CALENDAR/COUNTER/OUTPUT_QTY/MANUAL',
  `priority` varchar(20) NOT NULL DEFAULT 'NORMAL' COMMENT '优先级：LOW/NORMAL/HIGH',
  `planned_time` datetime DEFAULT NULL COMMENT '计划执行时间',
  `start_time` datetime DEFAULT NULL COMMENT '实际开始时间',
  `finish_time` datetime DEFAULT NULL COMMENT '实际完成时间',
  `responsible_id` bigint DEFAULT NULL COMMENT '负责人ID',
  `executor_id` bigint DEFAULT NULL COMMENT '执行人ID',
  `status` varchar(20) NOT NULL DEFAULT 'PENDING' COMMENT '状态：PENDING/PROCESSING/WAIT_ACCEPT/COMPLETED/CANCELLED',
  `maintenance_content` varchar(2000) DEFAULT NULL COMMENT '保养内容',
  `result` varchar(2000) DEFAULT NULL COMMENT '保养结果',
  `acceptor_id` bigint DEFAULT NULL COMMENT '验收人ID',
  `accept_time` datetime DEFAULT NULL COMMENT '验收时间',
  `cost_amount` decimal(18,2) NOT NULL DEFAULT '0.00' COMMENT '保养费用',
  `remark` varchar(1000) DEFAULT NULL COMMENT '备注',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者',
  `create_time` datetime(3) DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者',
  `update_time` datetime(3) DEFAULT NULL COMMENT '更新时间',
  `del_flag` char(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_order_no` (`order_no`),
  UNIQUE KEY `uk_maint_idem` (`idempotent_key`),
  KEY `idx_mold_status` (`mold_id`,`status`),
  KEY `idx_plan_id` (`plan_id`),
  KEY `idx_planned_status` (`status`,`planned_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='模具保养工单';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
-- NOTE 代码零引用（孤儿表）：同上，保养计划仅有表
CREATE TABLE IF NOT EXISTS `mold_maintenance_plan` (
  `id` bigint NOT NULL COMMENT '主键（雪花ID）',
  `plan_code` varchar(64) NOT NULL COMMENT '保养计划编号（编码中心 MP）',
  `mold_id` bigint NOT NULL COMMENT '模具ID',
  `plan_name` varchar(150) NOT NULL COMMENT '计划名称',
  `trigger_type` varchar(30) NOT NULL COMMENT '触发方式：CALENDAR/COUNTER/OUTPUT_QTY/MANUAL',
  `interval_value` decimal(18,3) DEFAULT NULL COMMENT '触发间隔值',
  `interval_unit` varchar(20) DEFAULT NULL COMMENT '间隔单位：DAY/COUNTER/PIECE',
  `last_maintenance_at` datetime DEFAULT NULL COMMENT '上次保养时间',
  `last_life_value` decimal(18,3) DEFAULT NULL COMMENT '上次保养时累计寿命',
  `next_maintenance_at` datetime DEFAULT NULL COMMENT '下次计划保养时间',
  `next_life_value` decimal(18,3) DEFAULT NULL COMMENT '下次计划保养寿命值',
  `responsible_id` bigint DEFAULT NULL COMMENT '责任人ID',
  `enabled` tinyint NOT NULL DEFAULT '1' COMMENT '是否启用：1是/0否',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者',
  `create_time` datetime(3) DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者',
  `update_time` datetime(3) DEFAULT NULL COMMENT '更新时间',
  `del_flag` char(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
  `plan_code_active` varchar(64) GENERATED ALWAYS AS (if((`del_flag` = _utf8mb4'0'),`plan_code`,NULL)) STORED COMMENT '软删守卫生成列',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_plan_code_active` (`plan_code_active`),
  KEY `idx_mold_enabled` (`mold_id`,`enabled`),
  KEY `idx_next_maintenance` (`enabled`,`next_maintenance_at`),
  KEY `idx_next_life` (`enabled`,`next_life_value`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='模具保养计划';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `mold_product` (
  `id` bigint NOT NULL COMMENT '主键（雪花ID）',
  `mold_id` bigint NOT NULL COMMENT '模具ID',
  `material_id` bigint NOT NULL COMMENT '物料ID（逻辑关联 material）',
  `bom_id` bigint DEFAULT NULL COMMENT 'BOM ID（逻辑关联 material_bom）',
  `bom_key` bigint GENERATED ALWAYS AS (ifnull(`bom_id`,0)) STORED COMMENT 'C05：NULL归一，保证三元唯一键生效',
  `cavity_count` int NOT NULL DEFAULT '1' COMMENT '该产品使用穴数',
  `standard_cycle_time` decimal(12,3) DEFAULT NULL COMMENT '标准循环时间(秒)',
  `standard_output` decimal(12,3) DEFAULT NULL COMMENT '标准单次循环产量',
  `is_default` tinyint NOT NULL DEFAULT '0' COMMENT '是否默认适用模具：1是/0否',
  `effective_date` date DEFAULT NULL COMMENT '生效日期',
  `expiry_date` date DEFAULT NULL COMMENT '失效日期',
  `enabled` tinyint NOT NULL DEFAULT '1' COMMENT '是否启用：1是/0否',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者',
  `create_time` datetime(3) DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者',
  `update_time` datetime(3) DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_mold_material_bom` (`mold_id`,`material_id`,`bom_key`),
  KEY `idx_material_id` (`material_id`),
  KEY `idx_bom_id` (`bom_id`),
  KEY `idx_mold_enabled` (`mold_id`,`enabled`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='模具适用产品关系表';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
-- NOTE 代码零引用（孤儿表）：模具维修单未落实现；IMoldMaintenanceHook 亦无实现方
CREATE TABLE IF NOT EXISTS `mold_repair_order` (
  `id` bigint NOT NULL COMMENT '主键（雪花ID）',
  `repair_no` varchar(64) NOT NULL COMMENT '维修单号（编码中心 MR）',
  `mold_id` bigint NOT NULL COMMENT '模具ID',
  `repair_type` varchar(30) NOT NULL COMMENT '维修方式：INTERNAL/OUTSOURCED',
  `fault_time` datetime NOT NULL COMMENT '故障发生时间',
  `report_time` datetime NOT NULL COMMENT '报修时间',
  `fault_category` varchar(50) DEFAULT NULL COMMENT '故障分类',
  `fault_description` varchar(2000) NOT NULL COMMENT '故障描述',
  `production_order_id` bigint DEFAULT NULL COMMENT '关联生产工单ID',
  `equipment_code` varchar(64) DEFAULT NULL COMMENT '关联设备编码',
  `equipment_name` varchar(128) DEFAULT NULL COMMENT '关联设备名称快照',
  `reporter_id` bigint DEFAULT NULL COMMENT '报修人ID',
  `responsible_id` bigint DEFAULT NULL COMMENT '维修负责人ID',
  `repair_supplier_id` bigint DEFAULT NULL COMMENT '外部维修供应商ID（委外必填）',
  `repair_content` varchar(2000) DEFAULT NULL COMMENT '维修内容',
  `replaced_parts` varchar(2000) DEFAULT NULL COMMENT '更换配件说明',
  `start_time` datetime DEFAULT NULL COMMENT '维修开始时间',
  `finish_time` datetime DEFAULT NULL COMMENT '维修完成时间',
  `repair_cost` decimal(18,2) NOT NULL DEFAULT '0.00' COMMENT '维修费用',
  `status` varchar(20) NOT NULL DEFAULT 'PENDING' COMMENT '状态：PENDING/PROCESSING/WAIT_ACCEPT/COMPLETED/REJECTED/CANCELLED',
  `acceptor_id` bigint DEFAULT NULL COMMENT '验收人ID',
  `accept_time` datetime DEFAULT NULL COMMENT '验收时间',
  `accept_result` varchar(1000) DEFAULT NULL COMMENT '验收结果',
  `remark` varchar(1000) DEFAULT NULL COMMENT '备注',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者',
  `create_time` datetime(3) DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者',
  `update_time` datetime(3) DEFAULT NULL COMMENT '更新时间',
  `del_flag` char(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_repair_no` (`repair_no`),
  KEY `idx_mold_status` (`mold_id`,`status`),
  KEY `idx_report_time` (`report_time`),
  KEY `idx_supplier` (`repair_supplier_id`),
  KEY `idx_production_order` (`production_order_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='模具维修单';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `mold_status_log` (
  `id` bigint NOT NULL COMMENT '主键（雪花ID）',
  `mold_id` bigint NOT NULL COMMENT '模具ID',
  `before_status` varchar(30) DEFAULT NULL COMMENT '原状态',
  `after_status` varchar(30) NOT NULL COMMENT '新状态',
  `source_type` varchar(30) DEFAULT NULL COMMENT '来源：USAGE/MAINTENANCE/REPAIR/MANUAL',
  `source_id` bigint DEFAULT NULL COMMENT '来源单据ID',
  `change_reason` varchar(500) DEFAULT NULL COMMENT '变更原因（含旧→新/放行量）',
  `operator_id` bigint DEFAULT NULL COMMENT '操作人ID',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建人',
  `create_time` datetime(3) DEFAULT NULL COMMENT '变更时间',
  PRIMARY KEY (`id`),
  KEY `idx_mold_time` (`mold_id`,`create_time`),
  KEY `idx_source` (`source_type`,`source_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='模具状态历史（只追加）';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `mold_type_config` (
  `id` bigint NOT NULL COMMENT '主键（雪花ID）',
  `type_code` varchar(30) NOT NULL COMMENT '类型编码：INJECTION/STAMPING/DIE_CASTING/OTHER_MOLD/FIXTURE',
  `type_name` varchar(100) NOT NULL COMMENT '类型名称',
  `life_method` varchar(30) NOT NULL COMMENT '默认寿命方式：COUNTER/OUTPUT_QTY',
  `allowed_life_methods` varchar(64) NOT NULL DEFAULT 'COUNTER,OUTPUT_QTY' COMMENT '允许的寿命方式，逗号串（C11：不用JSON列）',
  `life_unit` varchar(20) NOT NULL DEFAULT '次' COMMENT '默认寿命单位',
  `warning_rate` decimal(5,2) NOT NULL DEFAULT '70.00' COMMENT '提醒比例(%)',
  `alarm_rate` decimal(5,2) NOT NULL DEFAULT '85.00' COMMENT '预警比例(%)',
  `critical_rate` decimal(5,2) NOT NULL DEFAULT '95.00' COMMENT '高风险比例(%)',
  `enabled` tinyint NOT NULL DEFAULT '1' COMMENT '是否启用：1启用/0停用',
  `sort_no` int NOT NULL DEFAULT '0' COMMENT '排序号',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者',
  `create_time` datetime(3) DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者',
  `update_time` datetime(3) DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_type_code` (`type_code`),
  KEY `idx_enabled_sort` (`enabled`,`sort_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='模具类型配置表';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `mold_usage` (
  `id` bigint NOT NULL COMMENT '主键（雪花ID）',
  `usage_no` varchar(64) NOT NULL COMMENT '使用单号（编码中心 MU）',
  `usage_type` varchar(20) NOT NULL DEFAULT 'PRODUCTION' COMMENT '使用类型：PRODUCTION/TRIAL/DEBUG（C04）',
  `mold_id` bigint NOT NULL COMMENT '模具ID',
  `material_id` bigint DEFAULT NULL COMMENT '生产物料ID（TRIAL/DEBUG可空）',
  `bom_id` bigint DEFAULT NULL COMMENT '生产BOM ID',
  `production_order_id` bigint DEFAULT NULL COMMENT '生产工单ID（试模可空）',
  `operation_seq` int DEFAULT NULL COMMENT '工序号快照（C02，替代production_task_id）',
  `equipment_code` varchar(64) DEFAULT NULL COMMENT '设备编码（C02，替代equipment_id）',
  `equipment_name` varchar(128) DEFAULT NULL COMMENT '设备名称快照',
  `operator_id` bigint DEFAULT NULL COMMENT '操作人ID',
  `operator_name` varchar(64) DEFAULT NULL COMMENT '操作人姓名快照',
  `life_method` varchar(30) NOT NULL COMMENT '本次计量方式：COUNTER/OUTPUT_QTY',
  `start_time` datetime NOT NULL COMMENT '上模时间',
  `end_time` datetime DEFAULT NULL COMMENT '下模时间',
  `start_counter` decimal(18,3) DEFAULT NULL COMMENT '开始计数器读数',
  `end_counter` decimal(18,3) DEFAULT NULL COMMENT '结束计数器读数',
  `start_baseline_qty` decimal(18,3) NOT NULL DEFAULT '0.000' COMMENT '上模时工单累计报工（合格+报废）',
  `auto_output_qty` decimal(18,3) NOT NULL DEFAULT '0.000' COMMENT '下模时系统自动产量（基线差）',
  `output_qty` decimal(18,3) NOT NULL DEFAULT '0.000' COMMENT '车间确认产量（寿命以此为准）',
  `adjust_reason` varchar(500) DEFAULT NULL COMMENT '确认值≠自动值时必填',
  `qualified_qty` decimal(18,3) NOT NULL DEFAULT '0.000' COMMENT '合格数量快照',
  `scrap_qty` decimal(18,3) NOT NULL DEFAULT '0.000' COMMENT '不良数量快照',
  `actual_cycles` decimal(18,3) NOT NULL DEFAULT '0.000' COMMENT '实际循环/冲次',
  `life_consumption` decimal(18,3) NOT NULL DEFAULT '0.000' COMMENT '本次寿命消耗量',
  `status` varchar(20) NOT NULL DEFAULT 'USING' COMMENT '状态：USING/COMPLETED/CANCELLED',
  `remark` varchar(1000) DEFAULT NULL COMMENT '备注',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者',
  `create_time` datetime(3) DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者',
  `update_time` datetime(3) DEFAULT NULL COMMENT '更新时间',
  `del_flag` char(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
  `active_mold_id` bigint GENERATED ALWAYS AS (if((`status` = _utf8mb4'USING'),`mold_id`,NULL)) STORED COMMENT 'C06：库级防重复上模',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_usage_no` (`usage_no`),
  UNIQUE KEY `uk_mold_active` (`active_mold_id`),
  KEY `idx_mold_time` (`mold_id`,`start_time`),
  KEY `idx_order` (`production_order_id`),
  KEY `idx_equipment_time` (`equipment_code`,`start_time`),
  KEY `idx_usage_status` (`status`,`start_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='模具生产使用记录';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;

