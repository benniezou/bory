-- ============================================================================
-- bory-asset 完整扩展模块 MySQL 8.0 DDL 脚本
-- 包含：电脑管理、服务器管理（含磁盘/网卡/服务子表）、安防监控、通用设备点检、生产设备及关联映射（共 19 张表）
-- 规范说明：
--   1. 所有主表均包含多组织维度（company_id, factory_id, plant_code）及审计字段（create_by/create_time/update_by/update_time/update_by_name），与仓库 BaseEntity 口径一致
--   2. 逻辑删除采用 is_deleted (0-有效, 1-已删除)，配合虚拟生成列 active_flag = IF(is_deleted = 0, 1, NULL) 实现软删后唯一索引可复用
--   3. 乐观锁采用 version 字段，字符集统一 utf8mb4_unicode_ci
-- ============================================================================

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- ============================================================================
-- 一、 电脑管理子域 (3张表)
-- ============================================================================

-- 1. 电脑信息台账表
DROP TABLE IF EXISTS `asset_computer_info`;
CREATE TABLE `asset_computer_info` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `company_id` bigint NOT NULL DEFAULT 0 COMMENT '公司ID',
  `factory_id` bigint NOT NULL DEFAULT 0 COMMENT '工厂ID',
  `plant_code` varchar(32) NOT NULL DEFAULT '' COMMENT '工厂编码',
  `asset_id` bigint NOT NULL COMMENT '关联统一资产主表ID(asset_info.id)',
  `computer_code` varchar(64) NOT NULL COMMENT '电脑编号',
  `computer_name` varchar(128) DEFAULT NULL COMMENT '电脑名称/主机名',
  `computer_type` varchar(32) NOT NULL COMMENT '电脑类型(DESKTOP-台式机/LAPTOP-笔记本/WORKSTATION-工作站/IPC-工控机)',
  `cpu_model` varchar(128) DEFAULT NULL COMMENT 'CPU型号',
  `memory_size` varchar(64) DEFAULT NULL COMMENT '内存规格(如 16GB DDR4)',
  `disk_info` varchar(255) DEFAULT NULL COMMENT '硬盘配置说明',
  `graphics_card` varchar(128) DEFAULT NULL COMMENT '显卡型号',
  `motherboard` varchar(128) DEFAULT NULL COMMENT '主板型号',
  `operating_system` varchar(128) DEFAULT NULL COMMENT '操作系统版本',
  `ip_address` varchar(64) DEFAULT NULL COMMENT 'IP地址',
  `mac_address` varchar(64) DEFAULT NULL COMMENT 'MAC地址',
  `computer_user` varchar(64) DEFAULT NULL COMMENT '当前使用人',
  `computer_location` varchar(128) DEFAULT NULL COMMENT '物理放置位置',
  `install_date` date DEFAULT NULL COMMENT '装机/启用日期',
  `antivirus_status` varchar(32) DEFAULT NULL COMMENT '杀毒/安全策略状态(INSTALLED/UNINSTALLED/ABNORMAL)',
  `computer_status` varchar(32) NOT NULL DEFAULT 'IN_USE' COMMENT '电脑状态(IDLE-闲置/IN_USE-在用/REPAIRING-维修中/SCRAPPED-报废)',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `create_by` varchar(64) DEFAULT NULL COMMENT '创建人',
  `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT NULL COMMENT '更新人',
  `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `update_by_name` varchar(64) DEFAULT NULL COMMENT '更新人姓名快照',
  `is_deleted` tinyint NOT NULL DEFAULT 0 COMMENT '逻辑删除标志(0-正常, 1-已删除)',
  `active_flag` tinyint GENERATED ALWAYS AS (IF(`is_deleted` = 0, 1, NULL)) VIRTUAL COMMENT '有效记录生成列(用于唯一索引过滤)',
  `version` int NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_computer_asset_active` (`asset_id`, `active_flag`),
  UNIQUE KEY `uk_computer_code_active` (`computer_code`, `active_flag`),
  KEY `idx_computer_org` (`company_id`, `factory_id`),
  KEY `idx_computer_ip` (`ip_address`),
  KEY `idx_computer_status` (`computer_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='电脑信息台账表';

-- 2. 电脑配置变更历史表
DROP TABLE IF EXISTS `asset_computer_config_history`;
CREATE TABLE `asset_computer_config_history` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `company_id` bigint NOT NULL DEFAULT 0 COMMENT '公司ID',
  `factory_id` bigint NOT NULL DEFAULT 0 COMMENT '工厂ID',
  `plant_code` varchar(32) NOT NULL DEFAULT '' COMMENT '工厂编码',
  `computer_id` bigint NOT NULL COMMENT '电脑台账ID(asset_computer_info.id)',
  `change_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '变更时间',
  `before_config` json DEFAULT NULL COMMENT '变更前配置JSON快照',
  `after_config` json NOT NULL COMMENT '变更后配置JSON快照',
  `change_reason` varchar(255) DEFAULT NULL COMMENT '变更原因说明',
  `operator_id` bigint DEFAULT NULL COMMENT '变更操作人ID',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `create_by` varchar(64) DEFAULT NULL COMMENT '创建人',
  `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT NULL COMMENT '更新人',
  `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `update_by_name` varchar(64) DEFAULT NULL COMMENT '更新人姓名快照',
  `is_deleted` tinyint NOT NULL DEFAULT 0 COMMENT '逻辑删除标志(0-正常, 1-已删除)',
  `active_flag` tinyint GENERATED ALWAYS AS (IF(`is_deleted` = 0, 1, NULL)) VIRTUAL COMMENT '有效记录生成列',
  `version` int NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  PRIMARY KEY (`id`),
  KEY `idx_comp_hist_computer` (`computer_id`, `change_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='电脑配置变更历史表';

-- 3. 电脑维修记录表
DROP TABLE IF EXISTS `asset_computer_repair_record`;
CREATE TABLE `asset_computer_repair_record` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `company_id` bigint NOT NULL DEFAULT 0 COMMENT '公司ID',
  `factory_id` bigint NOT NULL DEFAULT 0 COMMENT '工厂ID',
  `plant_code` varchar(32) NOT NULL DEFAULT '' COMMENT '工厂编码',
  `repair_no` varchar(64) NOT NULL COMMENT '维修单号',
  `computer_id` bigint NOT NULL COMMENT '电脑台账ID(asset_computer_info.id)',
  `asset_id` bigint NOT NULL COMMENT '关联统一资产主表ID(asset_info.id)',
  `report_user_id` bigint NOT NULL COMMENT '报修人ID',
  `report_date` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '报修时间',
  `fault_type` varchar(64) DEFAULT NULL COMMENT '故障类型(HARDWARE-硬件/SYSTEM-系统/NETWORK-网络/PERIPHERAL-外设)',
  `fault_description` varchar(1000) NOT NULL COMMENT '故障现象描述',
  `fault_image` varchar(1000) DEFAULT NULL COMMENT '故障现场图片URL(多张逗号分隔)',
  `repair_method` varchar(1000) DEFAULT NULL COMMENT '维修处理方案与过程',
  `repair_user_id` bigint DEFAULT NULL COMMENT '维修工程师ID',
  `repair_start_time` datetime DEFAULT NULL COMMENT '维修开始时间',
  `repair_end_time` datetime DEFAULT NULL COMMENT '维修完成时间',
  `repair_cost` decimal(12, 2) DEFAULT 0.00 COMMENT '维修费用(元)',
  `replacement_parts` varchar(500) DEFAULT NULL COMMENT '更换配件清单',
  `repair_result` varchar(32) DEFAULT NULL COMMENT '维修结果(FIXED-已修复/UNREPAIRABLE-无法修复/OUTSOURCED-委外)',
  `repair_status` varchar(32) NOT NULL DEFAULT 'PENDING' COMMENT '单据状态(PENDING-待处理/IN_PROGRESS-维修中/COMPLETED-已完工/ACCEPTED-已验收)',
  `acceptance_user_id` bigint DEFAULT NULL COMMENT '验收人ID',
  `acceptance_time` datetime DEFAULT NULL COMMENT '验收时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `create_by` varchar(64) DEFAULT NULL COMMENT '创建人',
  `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT NULL COMMENT '更新人',
  `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `update_by_name` varchar(64) DEFAULT NULL COMMENT '更新人姓名快照',
  `is_deleted` tinyint NOT NULL DEFAULT 0 COMMENT '逻辑删除标志(0-正常, 1-已删除)',
  `active_flag` tinyint GENERATED ALWAYS AS (IF(`is_deleted` = 0, 1, NULL)) VIRTUAL COMMENT '有效记录生成列',
  `version` int NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_comp_repair_no_active` (`repair_no`, `active_flag`),
  KEY `idx_comp_repair_computer` (`computer_id`),
  KEY `idx_comp_repair_status` (`repair_status`, `report_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='电脑维修记录表';


-- ============================================================================
-- 二、 服务器管理子域 (5张表)
-- ============================================================================

-- 4. 服务器信息主表
DROP TABLE IF EXISTS `asset_server_info`;
CREATE TABLE `asset_server_info` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `company_id` bigint NOT NULL DEFAULT 0 COMMENT '公司ID',
  `factory_id` bigint NOT NULL DEFAULT 0 COMMENT '工厂ID',
  `plant_code` varchar(32) NOT NULL DEFAULT '' COMMENT '工厂编码',
  `asset_id` bigint NOT NULL COMMENT '关联统一资产主表ID(asset_info.id)',
  `server_code` varchar(64) NOT NULL COMMENT '服务器编号',
  `server_name` varchar(128) NOT NULL COMMENT '服务器名称',
  `server_type` varchar(32) NOT NULL COMMENT '服务器类型(PHYSICAL-物理机/VM-虚拟机/CLOUD-云服务器/BLADE-刀片机)',
  `manufacturer` varchar(64) DEFAULT NULL COMMENT '厂商(Dell/HPE/Huawei/Inspur等)',
  `server_model` varchar(128) DEFAULT NULL COMMENT '服务器型号',
  `cpu_model` varchar(128) DEFAULT NULL COMMENT 'CPU型号',
  `cpu_cores` int DEFAULT NULL COMMENT 'CPU总核数',
  `memory_size` varchar(64) DEFAULT NULL COMMENT '总内存容量(如 128GB ECC)',
  `disk_config` varchar(255) DEFAULT NULL COMMENT '磁盘阵列与总容量摘要',
  `operating_system` varchar(128) DEFAULT NULL COMMENT '操作系统(如 Rocky Linux 9.4 / Windows Server 2022)',
  `ip_address` varchar(64) DEFAULT NULL COMMENT '主业务IP地址',
  `management_ip` varchar(64) DEFAULT NULL COMMENT '带外管理IP(iDRAC/iLO/BMC)',
  `hostname` varchar(128) DEFAULT NULL COMMENT '操作系统主机名',
  `rack_location` varchar(128) DEFAULT NULL COMMENT '机房与机柜U位(如 A机房-03柜-U12)',
  `server_purpose` varchar(255) DEFAULT NULL COMMENT '服务器用途说明',
  `service_status` varchar(32) NOT NULL DEFAULT 'RUNNING' COMMENT '运行状态(RUNNING-运行中/STANDBY-备用/MAINTENANCE-维护中/OFFLINE-已下线)',
  `online_date` date DEFAULT NULL COMMENT '上线投运日期',
  `warranty_end_date` date DEFAULT NULL COMMENT '原厂维保到期日期',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `create_by` varchar(64) DEFAULT NULL COMMENT '创建人',
  `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT NULL COMMENT '更新人',
  `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `update_by_name` varchar(64) DEFAULT NULL COMMENT '更新人姓名快照',
  `is_deleted` tinyint NOT NULL DEFAULT 0 COMMENT '逻辑删除标志(0-正常, 1-已删除)',
  `active_flag` tinyint GENERATED ALWAYS AS (IF(`is_deleted` = 0, 1, NULL)) VIRTUAL COMMENT '有效记录生成列',
  `version` int NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_server_asset_active` (`asset_id`, `active_flag`),
  UNIQUE KEY `uk_server_code_active` (`server_code`, `active_flag`),
  KEY `idx_server_org` (`company_id`, `factory_id`),
  KEY `idx_server_ip` (`ip_address`),
  KEY `idx_server_status` (`service_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='服务器信息主表';

-- 5. 服务器磁盘明细子表
DROP TABLE IF EXISTS `asset_server_disk`;
CREATE TABLE `asset_server_disk` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `company_id` bigint NOT NULL DEFAULT 0 COMMENT '公司ID',
  `factory_id` bigint NOT NULL DEFAULT 0 COMMENT '工厂ID',
  `plant_code` varchar(32) NOT NULL DEFAULT '' COMMENT '工厂编码',
  `server_id` bigint NOT NULL COMMENT '所属服务器ID(asset_server_info.id)',
  `disk_name` varchar(64) NOT NULL COMMENT '磁盘名称/盘符(如 /dev/sda, /dev/nvme0n1, D:)',
  `disk_type` varchar(32) DEFAULT NULL COMMENT '介质类型(NVME/SSD/SAS/SATA)',
  `capacity_gb` decimal(12, 2) DEFAULT NULL COMMENT '容量(GB)',
  `raid_level` varchar(32) DEFAULT NULL COMMENT 'RAID级别(RAID0/RAID1/RAID5/RAID10/NONE)',
  `mount_point` varchar(128) DEFAULT NULL COMMENT '挂载点路径(如 /data)',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `create_by` varchar(64) DEFAULT NULL COMMENT '创建人',
  `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT NULL COMMENT '更新人',
  `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `update_by_name` varchar(64) DEFAULT NULL COMMENT '更新人姓名快照',
  `is_deleted` tinyint NOT NULL DEFAULT 0 COMMENT '逻辑删除标志(0-正常, 1-已删除)',
  `active_flag` tinyint GENERATED ALWAYS AS (IF(`is_deleted` = 0, 1, NULL)) VIRTUAL COMMENT '有效记录生成列',
  `version` int NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  PRIMARY KEY (`id`),
  KEY `idx_srv_disk_server` (`server_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='服务器磁盘明细子表';

-- 6. 服务器网卡明细子表
DROP TABLE IF EXISTS `asset_server_network`;
CREATE TABLE `asset_server_network` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `company_id` bigint NOT NULL DEFAULT 0 COMMENT '公司ID',
  `factory_id` bigint NOT NULL DEFAULT 0 COMMENT '工厂ID',
  `plant_code` varchar(32) NOT NULL DEFAULT '' COMMENT '工厂编码',
  `server_id` bigint NOT NULL COMMENT '所属服务器ID(asset_server_info.id)',
  `nic_name` varchar(64) DEFAULT NULL COMMENT '网卡名称(如 eth0, ens192, bond0)',
  `ip_address` varchar(64) NOT NULL COMMENT '网卡IP地址',
  `subnet_mask` varchar(64) DEFAULT NULL COMMENT '子网掩码',
  `gateway` varchar(64) DEFAULT NULL COMMENT '默认网关',
  `mac_address` varchar(64) DEFAULT NULL COMMENT 'MAC地址',
  `vlan_id` int DEFAULT NULL COMMENT 'VLAN ID',
  `purpose` varchar(64) DEFAULT NULL COMMENT '网络用途(BUSINESS-业务网/STORAGE-存储网/HEARTBEAT-心跳网/MGMT-管理网)',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `create_by` varchar(64) DEFAULT NULL COMMENT '创建人',
  `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT NULL COMMENT '更新人',
  `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `update_by_name` varchar(64) DEFAULT NULL COMMENT '更新人姓名快照',
  `is_deleted` tinyint NOT NULL DEFAULT 0 COMMENT '逻辑删除标志(0-正常, 1-已删除)',
  `active_flag` tinyint GENERATED ALWAYS AS (IF(`is_deleted` = 0, 1, NULL)) VIRTUAL COMMENT '有效记录生成列',
  `version` int NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  PRIMARY KEY (`id`),
  KEY `idx_srv_net_server` (`server_id`),
  KEY `idx_srv_net_ip` (`ip_address`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='服务器网卡明细子表';

-- 7. 服务器部署服务明细子表
DROP TABLE IF EXISTS `asset_server_service`;
CREATE TABLE `asset_server_service` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `company_id` bigint NOT NULL DEFAULT 0 COMMENT '公司ID',
  `factory_id` bigint NOT NULL DEFAULT 0 COMMENT '工厂ID',
  `plant_code` varchar(32) NOT NULL DEFAULT '' COMMENT '工厂编码',
  `server_id` bigint NOT NULL COMMENT '所属服务器ID(asset_server_info.id)',
  `service_name` varchar(128) NOT NULL COMMENT '服务/中间件名称(如 MySQL 8.0 / Redis / bory-admin)',
  `service_code` varchar(64) DEFAULT NULL COMMENT '服务标识编码',
  `port` int DEFAULT NULL COMMENT '监听端口号',
  `environment` varchar(32) DEFAULT NULL COMMENT '部署环境(PROD-生产/STAGING-预发/TEST-测试/DEV-开发)',
  `service_status` varchar(32) DEFAULT 'RUNNING' COMMENT '服务状态(RUNNING-运行中/STOPPED-已停止)',
  `owner_department_id` bigint DEFAULT NULL COMMENT '负责部门ID',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `create_by` varchar(64) DEFAULT NULL COMMENT '创建人',
  `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT NULL COMMENT '更新人',
  `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `update_by_name` varchar(64) DEFAULT NULL COMMENT '更新人姓名快照',
  `is_deleted` tinyint NOT NULL DEFAULT 0 COMMENT '逻辑删除标志(0-正常, 1-已删除)',
  `active_flag` tinyint GENERATED ALWAYS AS (IF(`is_deleted` = 0, 1, NULL)) VIRTUAL COMMENT '有效记录生成列',
  `version` int NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  PRIMARY KEY (`id`),
  KEY `idx_srv_svc_server` (`server_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='服务器部署服务明细子表';

-- 8. 服务器配置变更历史表
DROP TABLE IF EXISTS `asset_server_config_history`;
CREATE TABLE `asset_server_config_history` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `company_id` bigint NOT NULL DEFAULT 0 COMMENT '公司ID',
  `factory_id` bigint NOT NULL DEFAULT 0 COMMENT '工厂ID',
  `plant_code` varchar(32) NOT NULL DEFAULT '' COMMENT '工厂编码',
  `server_id` bigint NOT NULL COMMENT '服务器ID(asset_server_info.id)',
  `change_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '变更时间',
  `before_config` json DEFAULT NULL COMMENT '变更前配置JSON快照',
  `after_config` json NOT NULL COMMENT '变更后配置JSON快照',
  `change_reason` varchar(255) DEFAULT NULL COMMENT '变更原因说明',
  `operator_id` bigint DEFAULT NULL COMMENT '变更操作人ID',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `create_by` varchar(64) DEFAULT NULL COMMENT '创建人',
  `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT NULL COMMENT '更新人',
  `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `update_by_name` varchar(64) DEFAULT NULL COMMENT '更新人姓名快照',
  `is_deleted` tinyint NOT NULL DEFAULT 0 COMMENT '逻辑删除标志(0-正常, 1-已删除)',
  `active_flag` tinyint GENERATED ALWAYS AS (IF(`is_deleted` = 0, 1, NULL)) VIRTUAL COMMENT '有效记录生成列',
  `version` int NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  PRIMARY KEY (`id`),
  KEY `idx_srv_hist_server` (`server_id`, `change_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='服务器配置变更历史表';


-- ============================================================================
-- 三、 安防监控子域 (3张表)
-- ============================================================================

-- 9. 监控主机(NVR/DVR)台账表
DROP TABLE IF EXISTS `asset_surveillance_device`;
CREATE TABLE `asset_surveillance_device` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `company_id` bigint NOT NULL DEFAULT 0 COMMENT '公司ID',
  `factory_id` bigint NOT NULL DEFAULT 0 COMMENT '工厂ID',
  `plant_code` varchar(32) NOT NULL DEFAULT '' COMMENT '工厂编码',
  `asset_id` bigint DEFAULT NULL COMMENT '关联统一资产主表ID(asset_info.id, 允许为空)',
  `device_code` varchar(64) NOT NULL COMMENT '监控设备编号',
  `device_name` varchar(128) NOT NULL COMMENT '监控设备名称',
  `device_type` varchar(32) NOT NULL COMMENT '设备类型(NVR-网络录像机/DVR-硬盘录像机/MATRIX-视频矩阵/PLATFORM-流媒体服务器)',
  `brand` varchar(64) DEFAULT NULL COMMENT '品牌(海康威视/大华/宇视等)',
  `model` varchar(128) DEFAULT NULL COMMENT '设备型号',
  `ip_address` varchar(64) DEFAULT NULL COMMENT 'IP地址',
  `port` int DEFAULT NULL COMMENT '服务端口号',
  `channel_count` int DEFAULT NULL COMMENT '支持最大通道数',
  `storage_capacity` varchar(64) DEFAULT NULL COMMENT '存储总容量(如 32TB)',
  `installation_location` varchar(128) DEFAULT NULL COMMENT '安装位置',
  `device_status` varchar(32) NOT NULL DEFAULT 'ONLINE' COMMENT '设备状态(ONLINE-在线/OFFLINE-离线/FAULT-故障/SCRAPPED-报废)',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `create_by` varchar(64) DEFAULT NULL COMMENT '创建人',
  `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT NULL COMMENT '更新人',
  `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `update_by_name` varchar(64) DEFAULT NULL COMMENT '更新人姓名快照',
  `is_deleted` tinyint NOT NULL DEFAULT 0 COMMENT '逻辑删除标志(0-正常, 1-已删除)',
  `active_flag` tinyint GENERATED ALWAYS AS (IF(`is_deleted` = 0, 1, NULL)) VIRTUAL COMMENT '有效记录生成列',
  `version` int NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_surv_dev_code_active` (`device_code`, `active_flag`),
  UNIQUE KEY `uk_surv_dev_asset_active` (`asset_id`, `active_flag`),
  KEY `idx_surv_dev_org` (`company_id`, `factory_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='监控主机(NVR/DVR)台账表';

-- 10. 摄像头设备台账表
DROP TABLE IF EXISTS `asset_camera_info`;
CREATE TABLE `asset_camera_info` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `company_id` bigint NOT NULL DEFAULT 0 COMMENT '公司ID',
  `factory_id` bigint NOT NULL DEFAULT 0 COMMENT '工厂ID',
  `plant_code` varchar(32) NOT NULL DEFAULT '' COMMENT '工厂编码',
  `asset_id` bigint DEFAULT NULL COMMENT '关联统一资产主表ID(asset_info.id, 允许为空)',
  `surveillance_device_id` bigint DEFAULT NULL COMMENT '所属NVR/DVR监控主机ID(asset_surveillance_device.id)',
  `camera_code` varchar(64) NOT NULL COMMENT '摄像头编号',
  `camera_name` varchar(128) NOT NULL COMMENT '摄像头点位名称',
  `camera_type` varchar(32) DEFAULT NULL COMMENT '摄像头类型(BULLET-枪机/DOME-半球/PTZ-球机/FISHEYE-全景)',
  `brand` varchar(64) DEFAULT NULL COMMENT '品牌',
  `model` varchar(128) DEFAULT NULL COMMENT '型号',
  `channel_no` int DEFAULT NULL COMMENT 'NVR绑定通道号',
  `ip_address` varchar(64) DEFAULT NULL COMMENT '摄像头IP地址',
  `installation_location` varchar(128) DEFAULT NULL COMMENT '监控点位物理位置',
  `stream_protocol` varchar(32) DEFAULT NULL COMMENT '视频流协议(RTSP/GB28181/HLS/FLV)',
  `stream_resource_key` varchar(255) DEFAULT NULL COMMENT '流媒体资源标识/国标通道编码',
  `snapshot_address` varchar(500) DEFAULT NULL COMMENT '最新抓拍截图地址',
  `recording_enabled` tinyint NOT NULL DEFAULT 1 COMMENT '是否开启录像(1-开启, 0-关闭)',
  `camera_status` varchar(32) NOT NULL DEFAULT 'ONLINE' COMMENT '摄像头状态(ONLINE-在线/OFFLINE-离线/FAULT-故障/SCRAPPED-报废)',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `create_by` varchar(64) DEFAULT NULL COMMENT '创建人',
  `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT NULL COMMENT '更新人',
  `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `update_by_name` varchar(64) DEFAULT NULL COMMENT '更新人姓名快照',
  `is_deleted` tinyint NOT NULL DEFAULT 0 COMMENT '逻辑删除标志(0-正常, 1-已删除)',
  `active_flag` tinyint GENERATED ALWAYS AS (IF(`is_deleted` = 0, 1, NULL)) VIRTUAL COMMENT '有效记录生成列',
  `version` int NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_camera_code_active` (`camera_code`, `active_flag`),
  UNIQUE KEY `uk_camera_asset_active` (`asset_id`, `active_flag`),
  KEY `idx_camera_device` (`surveillance_device_id`),
  KEY `idx_camera_org` (`company_id`, `factory_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='摄像头设备台账表';

-- 11. 摄像头抓拍截图流水表
DROP TABLE IF EXISTS `asset_camera_snapshot`;
CREATE TABLE `asset_camera_snapshot` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `company_id` bigint NOT NULL DEFAULT 0 COMMENT '公司ID',
  `factory_id` bigint NOT NULL DEFAULT 0 COMMENT '工厂ID',
  `plant_code` varchar(32) NOT NULL DEFAULT '' COMMENT '工厂编码',
  `camera_id` bigint NOT NULL COMMENT '摄像头ID(asset_camera_info.id)',
  `snapshot_url` varchar(500) NOT NULL COMMENT '截图存储URL',
  `snapshot_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '抓拍时间',
  `file_size` bigint DEFAULT NULL COMMENT '文件大小(字节)',
  `snapshot_source` varchar(32) DEFAULT NULL COMMENT '抓拍来源(MANUAL-手动抓拍/SCHEDULED-定时巡检/ALARM-告警联动)',
  `inspection_record_id` bigint DEFAULT NULL COMMENT '关联点检记录ID(asset_inspection_record.id)',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `create_by` varchar(64) DEFAULT NULL COMMENT '创建人',
  `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT NULL COMMENT '更新人',
  `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `update_by_name` varchar(64) DEFAULT NULL COMMENT '更新人姓名快照',
  `is_deleted` tinyint NOT NULL DEFAULT 0 COMMENT '逻辑删除标志(0-正常, 1-已删除)',
  `active_flag` tinyint GENERATED ALWAYS AS (IF(`is_deleted` = 0, 1, NULL)) VIRTUAL COMMENT '有效记录生成列',
  `version` int NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  PRIMARY KEY (`id`),
  KEY `idx_cam_snap_camera` (`camera_id`, `snapshot_time`),
  KEY `idx_cam_snap_insp` (`inspection_record_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='摄像头抓拍截图流水表';


-- ============================================================================
-- 四、 通用设备点检子域 (5张表)
-- ============================================================================

-- 12. 点检标准项目库表
DROP TABLE IF EXISTS `asset_inspection_item`;
CREATE TABLE `asset_inspection_item` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `company_id` bigint NOT NULL DEFAULT 0 COMMENT '公司ID',
  `factory_id` bigint NOT NULL DEFAULT 0 COMMENT '工厂ID',
  `plant_code` varchar(32) NOT NULL DEFAULT '' COMMENT '工厂编码',
  `item_code` varchar(64) NOT NULL COMMENT '点检项目编码',
  `item_name` varchar(128) NOT NULL COMMENT '点检项目名称',
  `item_category` varchar(64) DEFAULT NULL COMMENT '项目分类(APPEARANCE-外观/ELECTRICAL-电气/TEMPERATURE-温湿度/NETWORK-网络/SAFETY-安全)',
  `check_method` varchar(64) NOT NULL COMMENT '检查方式(VISUAL-目视/INSTRUMENT-仪表测量/SYSTEM_CMD-系统指令/MANUAL_TEST-手动测试)',
  `standard_value` varchar(255) DEFAULT NULL COMMENT '标准值/合格判定描述',
  `min_value` decimal(14, 4) DEFAULT NULL COMMENT '数值下限(定量检查用)',
  `max_value` decimal(14, 4) DEFAULT NULL COMMENT '数值上限(定量检查用)',
  `unit` varchar(32) DEFAULT NULL COMMENT '计量单位(如 ℃, V, A, %)',
  `required` tinyint NOT NULL DEFAULT 1 COMMENT '是否默认必检(1-是, 0-否)',
  `status` tinyint NOT NULL DEFAULT 1 COMMENT '状态(1-启用, 0-停用)',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `create_by` varchar(64) DEFAULT NULL COMMENT '创建人',
  `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT NULL COMMENT '更新人',
  `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `update_by_name` varchar(64) DEFAULT NULL COMMENT '更新人姓名快照',
  `is_deleted` tinyint NOT NULL DEFAULT 0 COMMENT '逻辑删除标志(0-正常, 1-已删除)',
  `active_flag` tinyint GENERATED ALWAYS AS (IF(`is_deleted` = 0, 1, NULL)) VIRTUAL COMMENT '有效记录生成列',
  `version` int NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_insp_item_code_active` (`item_code`, `active_flag`),
  KEY `idx_insp_item_org` (`company_id`, `factory_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='点检标准项目库表';

-- 13. 点检模板主表
DROP TABLE IF EXISTS `asset_inspection_template`;
CREATE TABLE `asset_inspection_template` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `company_id` bigint NOT NULL DEFAULT 0 COMMENT '公司ID',
  `factory_id` bigint NOT NULL DEFAULT 0 COMMENT '工厂ID',
  `plant_code` varchar(32) NOT NULL DEFAULT '' COMMENT '工厂编码',
  `template_code` varchar(64) NOT NULL COMMENT '点检模板编码',
  `template_name` varchar(128) NOT NULL COMMENT '点检模板名称',
  `business_type` varchar(32) NOT NULL COMMENT '适用业务类型(EQUIPMENT-生产设备/SERVER-服务器/COMPUTER-电脑/SURVEILLANCE-监控)',
  `inspection_type` varchar(32) NOT NULL COMMENT '点检类型(DAILY-日常点检/WEEKLY-周检/MONTHLY-月检/SPECIAL-专项点检)',
  `template_version` int NOT NULL DEFAULT 1 COMMENT '模板业务版本号',
  `description` varchar(500) DEFAULT NULL COMMENT '模板适用范围与说明',
  `status` varchar(32) NOT NULL DEFAULT 'ACTIVE' COMMENT '模板状态(DRAFT-草稿/ACTIVE-启用/DISABLED-停用)',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `create_by` varchar(64) DEFAULT NULL COMMENT '创建人',
  `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT NULL COMMENT '更新人',
  `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `update_by_name` varchar(64) DEFAULT NULL COMMENT '更新人姓名快照',
  `is_deleted` tinyint NOT NULL DEFAULT 0 COMMENT '逻辑删除标志(0-正常, 1-已删除)',
  `active_flag` tinyint GENERATED ALWAYS AS (IF(`is_deleted` = 0, 1, NULL)) VIRTUAL COMMENT '有效记录生成列',
  `version` int NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_insp_tpl_code_active` (`template_code`, `active_flag`),
  KEY `idx_insp_tpl_type` (`business_type`, `inspection_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='点检模板主表';

-- 14. 点检模板明细关联表
DROP TABLE IF EXISTS `asset_inspection_template_item`;
CREATE TABLE `asset_inspection_template_item` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `company_id` bigint NOT NULL DEFAULT 0 COMMENT '公司ID',
  `factory_id` bigint NOT NULL DEFAULT 0 COMMENT '工厂ID',
  `plant_code` varchar(32) NOT NULL DEFAULT '' COMMENT '工厂编码',
  `template_id` bigint NOT NULL COMMENT '点检模板ID(asset_inspection_template.id)',
  `item_id` bigint NOT NULL COMMENT '点检项目ID(asset_inspection_item.id)',
  `sort_order` int NOT NULL DEFAULT 1 COMMENT '展示排序号',
  `required` tinyint NOT NULL DEFAULT 1 COMMENT '模板内是否必检(1-是, 0-否)',
  `standard_value` varchar(255) DEFAULT NULL COMMENT '模板覆盖标准值(为空则继承项目库标准)',
  `min_value` decimal(14, 4) DEFAULT NULL COMMENT '模板覆盖数值下限',
  `max_value` decimal(14, 4) DEFAULT NULL COMMENT '模板覆盖数值上限',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `create_by` varchar(64) DEFAULT NULL COMMENT '创建人',
  `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT NULL COMMENT '更新人',
  `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `update_by_name` varchar(64) DEFAULT NULL COMMENT '更新人姓名快照',
  `is_deleted` tinyint NOT NULL DEFAULT 0 COMMENT '逻辑删除标志(0-正常, 1-已删除)',
  `active_flag` tinyint GENERATED ALWAYS AS (IF(`is_deleted` = 0, 1, NULL)) VIRTUAL COMMENT '有效记录生成列',
  `version` int NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  PRIMARY KEY (`id`),
  KEY `idx_insp_tpl_item_tpl` (`template_id`, `sort_order`),
  KEY `idx_insp_tpl_item_item` (`item_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='点检模板明细关联表';

-- 15. 点检执行记录主表
DROP TABLE IF EXISTS `asset_inspection_record`;
CREATE TABLE `asset_inspection_record` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `company_id` bigint NOT NULL DEFAULT 0 COMMENT '公司ID',
  `factory_id` bigint NOT NULL DEFAULT 0 COMMENT '工厂ID',
  `plant_code` varchar(32) NOT NULL DEFAULT '' COMMENT '工厂编码',
  `inspection_no` varchar(64) NOT NULL COMMENT '点检单号',
  `business_type` varchar(32) NOT NULL COMMENT '点检业务类型(EQUIPMENT/SERVER/COMPUTER/SURVEILLANCE)',
  `business_id` bigint NOT NULL COMMENT '业务扩展台账ID(如设备/服务器/电脑/监控ID)',
  `asset_id` bigint DEFAULT NULL COMMENT '关联统一资产主表ID(asset_info.id)',
  `template_id` bigint NOT NULL COMMENT '使用的点检模板ID(asset_inspection_template.id)',
  `template_version` int NOT NULL DEFAULT 1 COMMENT '点检时模板版本号快照',
  `inspection_date` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '点检执行时间',
  `inspector_id` bigint NOT NULL COMMENT '点检执行人ID',
  `inspection_status` varchar(32) NOT NULL DEFAULT 'DRAFT' COMMENT '点检单状态(DRAFT-草稿/SUBMITTED-已提交/CONFIRMED-已复核)',
  `abnormal_count` int NOT NULL DEFAULT 0 COMMENT '异常项数量',
  `inspection_result` varchar(32) NOT NULL DEFAULT 'PASS' COMMENT '整单点检结论(PASS-正常/ABNORMAL-存在异常)',
  `remark` varchar(500) DEFAULT NULL COMMENT '总结备注',
  `submitted_at` datetime DEFAULT NULL COMMENT '提交时间',
  `create_by` varchar(64) DEFAULT NULL COMMENT '创建人',
  `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT NULL COMMENT '更新人',
  `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `update_by_name` varchar(64) DEFAULT NULL COMMENT '更新人姓名快照',
  `is_deleted` tinyint NOT NULL DEFAULT 0 COMMENT '逻辑删除标志(0-正常, 1-已删除)',
  `active_flag` tinyint GENERATED ALWAYS AS (IF(`is_deleted` = 0, 1, NULL)) VIRTUAL COMMENT '有效记录生成列',
  `version` int NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_insp_rec_no_active` (`inspection_no`, `active_flag`),
  KEY `idx_insp_rec_biz` (`business_type`, `business_id`),
  KEY `idx_insp_rec_date` (`inspection_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='点检执行记录主表';

-- 16. 点检执行记录明细表
DROP TABLE IF EXISTS `asset_inspection_record_detail`;
CREATE TABLE `asset_inspection_record_detail` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `company_id` bigint NOT NULL DEFAULT 0 COMMENT '公司ID',
  `factory_id` bigint NOT NULL DEFAULT 0 COMMENT '工厂ID',
  `plant_code` varchar(32) NOT NULL DEFAULT '' COMMENT '工厂编码',
  `record_id` bigint NOT NULL COMMENT '点检记录主表ID(asset_inspection_record.id)',
  `item_id` bigint DEFAULT NULL COMMENT '点检项目ID快照',
  `item_code` varchar(64) DEFAULT NULL COMMENT '点检项目编码快照',
  `item_name` varchar(128) NOT NULL COMMENT '点检项目名称快照',
  `check_method` varchar(64) NOT NULL COMMENT '检查方式快照',
  `standard_value` varchar(255) DEFAULT NULL COMMENT '标准值快照',
  `actual_value` varchar(255) DEFAULT NULL COMMENT '实际检查结果/测量值',
  `result` varchar(32) NOT NULL DEFAULT 'PASS' COMMENT '单项结论(PASS-正常/ABNORMAL-异常/NA-不适用)',
  `abnormal_description` varchar(500) DEFAULT NULL COMMENT '异常情况描述',
  `attachment_ids` varchar(500) DEFAULT NULL COMMENT '现场照片/附件ID列表(逗号分隔)',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `create_by` varchar(64) DEFAULT NULL COMMENT '创建人',
  `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT NULL COMMENT '更新人',
  `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `update_by_name` varchar(64) DEFAULT NULL COMMENT '更新人姓名快照',
  `is_deleted` tinyint NOT NULL DEFAULT 0 COMMENT '逻辑删除标志(0-正常, 1-已删除)',
  `active_flag` tinyint GENERATED ALWAYS AS (IF(`is_deleted` = 0, 1, NULL)) VIRTUAL COMMENT '有效记录生成列',
  `version` int NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  PRIMARY KEY (`id`),
  KEY `idx_insp_det_record` (`record_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='点检执行记录明细表';


-- ============================================================================
-- 五、 生产设备与关联映射子域 (3张表)
-- ============================================================================

-- 17. 生产设备扩展台账表
DROP TABLE IF EXISTS `asset_equipment_info`;
CREATE TABLE `asset_equipment_info` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `company_id` bigint NOT NULL DEFAULT 0 COMMENT '公司ID',
  `factory_id` bigint NOT NULL DEFAULT 0 COMMENT '工厂ID',
  `plant_code` varchar(32) NOT NULL DEFAULT '' COMMENT '工厂编码',
  `asset_id` bigint NOT NULL COMMENT '关联统一资产主表ID(asset_info.id)',
  `equipment_code` varchar(64) NOT NULL COMMENT '生产设备编号',
  `equipment_name` varchar(128) NOT NULL COMMENT '生产设备名称',
  `equipment_type` varchar(64) DEFAULT NULL COMMENT '设备类别(CNC-加工中心/INJECTION-注塑机/STAMPING-冲压机/ASSEMBLY-装配线/TEST-检测设备)',
  `equipment_model` varchar(128) DEFAULT NULL COMMENT '设备规格型号',
  `manufacturer` varchar(128) DEFAULT NULL COMMENT '制造厂商',
  `serial_number` varchar(128) DEFAULT NULL COMMENT '出厂序列号(S/N)',
  `workshop_id` bigint DEFAULT NULL COMMENT '所属车间ID',
  `production_line_id` bigint DEFAULT NULL COMMENT '所属产线ID',
  `workcenter_id` bigint DEFAULT NULL COMMENT '关联工作中心ID',
  `rated_power` decimal(10, 2) DEFAULT NULL COMMENT '额定功率(kW)',
  `voltage_spec` varchar(64) DEFAULT NULL COMMENT '电源电压规格(如 380V 3相)',
  `capacity_spec` varchar(128) DEFAULT NULL COMMENT '设计产能规格',
  `key_parameters` json DEFAULT NULL COMMENT '关键工艺技术参数JSON',
  `equipment_status` varchar(32) NOT NULL DEFAULT 'RUNNING' COMMENT '设备运行状态(RUNNING-运行/IDLE-待机/MAINTENANCE-保养中/REPAIR-故障维修/SCRAPPED-报废)',
  `commission_date` date DEFAULT NULL COMMENT '调试验收投产日期',
  `responsible_user_id` bigint DEFAULT NULL COMMENT '设备责任人ID',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `create_by` varchar(64) DEFAULT NULL COMMENT '创建人',
  `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT NULL COMMENT '更新人',
  `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `update_by_name` varchar(64) DEFAULT NULL COMMENT '更新人姓名快照',
  `is_deleted` tinyint NOT NULL DEFAULT 0 COMMENT '逻辑删除标志(0-正常, 1-已删除)',
  `active_flag` tinyint GENERATED ALWAYS AS (IF(`is_deleted` = 0, 1, NULL)) VIRTUAL COMMENT '有效记录生成列',
  `version` int NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_equip_asset_active` (`asset_id`, `active_flag`),
  UNIQUE KEY `uk_equip_code_active` (`equipment_code`, `active_flag`),
  KEY `idx_equip_org` (`company_id`, `factory_id`),
  KEY `idx_equip_line` (`workshop_id`, `production_line_id`, `workcenter_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='生产设备扩展台账表';

-- 18. 生产设备点检模板绑定关系表
DROP TABLE IF EXISTS `asset_equipment_inspection_binding`;
CREATE TABLE `asset_equipment_inspection_binding` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `company_id` bigint NOT NULL DEFAULT 0 COMMENT '公司ID',
  `factory_id` bigint NOT NULL DEFAULT 0 COMMENT '工厂ID',
  `plant_code` varchar(32) NOT NULL DEFAULT '' COMMENT '工厂编码',
  `equipment_id` bigint NOT NULL COMMENT '生产设备ID(asset_equipment_info.id)',
  `template_id` bigint NOT NULL COMMENT '点检模板ID(asset_inspection_template.id)',
  `inspection_cycle` varchar(32) DEFAULT NULL COMMENT '执行周期(SHIFT-每班/DAILY-每日/WEEKLY-每周/MONTHLY-每月)',
  `is_default` tinyint NOT NULL DEFAULT 0 COMMENT '是否默认点检模板(1-是, 0-否)',
  `status` tinyint NOT NULL DEFAULT 1 COMMENT '状态(1-启用, 0-停用)',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `create_by` varchar(64) DEFAULT NULL COMMENT '创建人',
  `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT NULL COMMENT '更新人',
  `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `update_by_name` varchar(64) DEFAULT NULL COMMENT '更新人姓名快照',
  `is_deleted` tinyint NOT NULL DEFAULT 0 COMMENT '逻辑删除标志(0-正常, 1-已删除)',
  `active_flag` tinyint GENERATED ALWAYS AS (IF(`is_deleted` = 0, 1, NULL)) VIRTUAL COMMENT '有效记录生成列',
  `version` int NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  PRIMARY KEY (`id`),
  KEY `idx_equip_insp_bind_equip` (`equipment_id`),
  KEY `idx_equip_insp_bind_tpl` (`template_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='生产设备点检模板绑定关系表';

-- 19. 生产设备与产品工艺产能映射表
DROP TABLE IF EXISTS `asset_equipment_product_relation`;
CREATE TABLE `asset_equipment_product_relation` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `company_id` bigint NOT NULL DEFAULT 0 COMMENT '公司ID',
  `factory_id` bigint NOT NULL DEFAULT 0 COMMENT '工厂ID',
  `plant_code` varchar(32) NOT NULL DEFAULT '' COMMENT '工厂编码',
  `equipment_id` bigint NOT NULL COMMENT '生产设备ID(asset_equipment_info.id)',
  `product_id` bigint NOT NULL COMMENT '产品/物料ID',
  `product_code` varchar(64) DEFAULT NULL COMMENT '产品/物料编码',
  `product_name` varchar(128) DEFAULT NULL COMMENT '产品/物料名称',
  `process_id` bigint DEFAULT NULL COMMENT '工序ID',
  `process_code` varchar(64) DEFAULT NULL COMMENT '工序编码',
  `process_name` varchar(128) DEFAULT NULL COMMENT '工序名称',
  `standard_cycle_time` decimal(10, 2) DEFAULT NULL COMMENT '标准单件节拍CT(秒)',
  `standard_capacity_per_hour` decimal(12, 2) DEFAULT NULL COMMENT '标准小时产能UPH(件/小时)',
  `mold_id` bigint DEFAULT NULL COMMENT '配套模具ID(可选)',
  `priority_level` int NOT NULL DEFAULT 10 COMMENT '排产优先级(数值越小优先级越高)',
  `status` tinyint NOT NULL DEFAULT 1 COMMENT '状态(1-启用, 0-停用)',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `create_by` varchar(64) DEFAULT NULL COMMENT '创建人',
  `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT NULL COMMENT '更新人',
  `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `update_by_name` varchar(64) DEFAULT NULL COMMENT '更新人姓名快照',
  `is_deleted` tinyint NOT NULL DEFAULT 0 COMMENT '逻辑删除标志(0-正常, 1-已删除)',
  `active_flag` tinyint GENERATED ALWAYS AS (IF(`is_deleted` = 0, 1, NULL)) VIRTUAL COMMENT '有效记录生成列',
  `version` int NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  PRIMARY KEY (`id`),
  KEY `idx_equip_prod_equip` (`equipment_id`),
  KEY `idx_equip_prod_product` (`product_id`, `process_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='生产设备与产品工艺产能映射表';

SET FOREIGN_KEY_CHECKS = 1;
