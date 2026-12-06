-- ============================================================================
-- IT 资产扩展表与资产流转记录表 DDL (MySQL 8.0)
-- 架构约定：
--   1. 以 asset_info 为主台账，四类 IT 设备扩展表通过 asset_id (1:1) 挂载；
--      编号、名称、品牌型号、序列号、部门保管人、位置、财务折旧、状态等已在主表。
--   2. 雪花算法 BIGINT 主键；del_flag + active_flag 生成列实现软删除后唯一性生效。
--   3. 字符集 utf8mb4 / utf8mb4_unicode_ci（与 07 脚本一致），存储引擎 InnoDB。
--   4. 脚本幂等：全部 CREATE TABLE IF NOT EXISTS，可重复执行（EamDdlScriptIT 风格验证）。
-- 说明：
--   - 本扩展层与既有 asset_computer_info / asset_server_info 并存（双轨）：
--     既有表承担建档基础扩展，本层承担 IT 精细化档案与流转。
--   - asset_transfer_log.from_place_id / to_place_id 指向地点主数据（bory 站点表 Site），
--     非本仓库不存在的 asset_place 表，字段注释按 site 口径理解。
-- 前置依赖：第 6 节需要 sql/number_engine/01_number_engine_ddl.sql（sys_number_rule /
--   sys_number_rule_segment，迁移预留）与旧编码引擎表 sys_code_rule / sys_code_sequence 已就绪；
--   未部署 number_engine 的环境可仅执行第 1-5 节（建表与种子互不依赖）。
-- ============================================================================

SET NAMES utf8mb4;

-- ----------------------------------------------------------------------------
-- 1. 信息设备扩展表 (asset_it_info_device)
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `asset_it_info_device` (
  `id` BIGINT NOT NULL COMMENT '主键ID（雪花算法）',
  `asset_id` BIGINT NOT NULL COMMENT '关联主资产ID（asset_info.id）',
  `device_category` VARCHAR(32) NOT NULL COMMENT '设备大类（NETWORK/SECURITY/PERIPHERAL/AV/STORAGE/OTHER）',
  `device_sub_category` VARCHAR(32) DEFAULT NULL COMMENT '设备小类（如三层交换机、防火墙、激光打印机等）',
  `hardware_version` VARCHAR(64) DEFAULT NULL COMMENT '硬件版本',
  `firmware_version` VARCHAR(64) DEFAULT NULL COMMENT '固件/软件版本',
  `mgmt_ip` VARCHAR(45) DEFAULT NULL COMMENT '管理IP地址（IPv4/IPv6）',
  `vlan_id` VARCHAR(64) DEFAULT NULL COMMENT '业务VLAN（支持逗号分隔多值，如 10,20,100）',
  `subnet_mask` VARCHAR(45) DEFAULT NULL COMMENT '子网掩码',
  `mac_address` VARCHAR(32) DEFAULT NULL COMMENT '主MAC地址',
  `uplink_port_info` VARCHAR(128) DEFAULT NULL COMMENT '上下联端口映射',
  `maintainer_id` BIGINT DEFAULT NULL COMMENT '运维接口人用户ID',
  `maintainer_name` VARCHAR(64) DEFAULT NULL COMMENT '运维接口人姓名',
  `warranty_level` VARCHAR(64) DEFAULT NULL COMMENT '维保SLA级别（无/5x8 NBD/7x24x4H/7x24x2H/原厂上门）',
  `service_contract_no` VARCHAR(64) DEFAULT NULL COMMENT '原厂服务/合同号',
  `inspection_cycle` VARCHAR(32) DEFAULT NULL COMMENT '巡检周期（WEEKLY/MONTHLY/QUARTERLY/HALF_YEARLY/YEARLY）',
  `last_inspection_time` DATETIME DEFAULT NULL COMMENT '最近巡检时间（系统回写）',
  `del_flag` CHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0代表存在，2代表删除）',
  `active_flag` BIGINT GENERATED ALWAYS AS (CASE WHEN `del_flag` = '0' THEN 0 ELSE `id` END) STORED COMMENT '有效记录标识列',
  `create_by` VARCHAR(64) DEFAULT '' COMMENT '创建者',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by` VARCHAR(64) DEFAULT '' COMMENT '更新者',
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `update_by_name` VARCHAR(64) DEFAULT '' COMMENT '更新者姓名',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_it_info_asset_active` (`asset_id`, `active_flag`),
  KEY `idx_it_info_mgmt_ip` (`mgmt_ip`),
  KEY `idx_it_info_category` (`device_category`, `device_sub_category`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='IT信息设备扩展表';

-- ----------------------------------------------------------------------------
-- 2. 电脑设备扩展表 (asset_it_computer)
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `asset_it_computer` (
  `id` BIGINT NOT NULL COMMENT '主键ID（雪花算法）',
  `asset_id` BIGINT NOT NULL COMMENT '关联主资产ID（asset_info.id）',
  `hostname` VARCHAR(64) NOT NULL COMMENT '计算机名/主机名',
  `domain_status` VARCHAR(32) DEFAULT 'WORKGROUP' COMMENT '域控加入状态（JOINED/UNJOINED/WORKGROUP/ABNORMAL）',
  `computer_type` VARCHAR(32) NOT NULL DEFAULT 'DESKTOP' COMMENT '电脑类型（DESKTOP/AIO/WORKSTATION/MINI_PC）',
  `chassis_form` VARCHAR(32) DEFAULT NULL COMMENT '机箱形态（TOWER/SMALL/MINI/AIO）',
  `cpu_model` VARCHAR(100) NOT NULL COMMENT 'CPU型号',
  `cpu_cores` TINYINT UNSIGNED DEFAULT NULL COMMENT 'CPU物理核数',
  `cpu_threads` SMALLINT UNSIGNED DEFAULT NULL COMMENT 'CPU线程数（默认核数*2）',
  `memory_gb` INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '内存总容量（GB）',
  `memory_detail` VARCHAR(128) DEFAULT NULL COMMENT '内存条规格与插槽占用（如 2x16GB DDR5, 2/4槽）',
  `sys_disk_type` VARCHAR(32) DEFAULT 'NVME_SSD' COMMENT '系统盘类型（NVME_SSD/SATA_SSD/HDD）',
  `sys_disk_gb` INT UNSIGNED DEFAULT 512 COMMENT '系统盘容量（GB）',
  `data_disk_gb` INT UNSIGNED DEFAULT 0 COMMENT '数据盘总容量（GB）',
  `gpu_model` VARCHAR(128) DEFAULT NULL COMMENT '显卡型号及显存',
  `monitor_asset_ids` VARCHAR(255) DEFAULT NULL COMMENT '关联显示器主资产ID集合（逗号分隔）',
  `wired_mac` VARCHAR(32) DEFAULT NULL COMMENT '有线网卡MAC地址',
  `wireless_mac` VARCHAR(32) DEFAULT NULL COMMENT '无线网卡MAC地址',
  `ip_address` VARCHAR(45) DEFAULT NULL COMMENT 'IP地址（IPv4/IPv6）',
  `ip_assign_mode` VARCHAR(20) DEFAULT 'DHCP' COMMENT 'IP分配方式（DHCP/STATIC/DHCP_RESERVED）',
  `os_version` VARCHAR(100) DEFAULT NULL COMMENT '操作系统版本',
  `os_license_type` VARCHAR(32) DEFAULT NULL COMMENT '操作系统授权类型（OEM/KMS/MAK/VOLUME/SUBSCRIPTION）',
  `edr_status` VARCHAR(32) DEFAULT NULL COMMENT '杀毒/EDR纳管状态（ONLINE/OFFLINE/UNINSTALLED/UNLOADED）',
  `usb_policy` VARCHAR(32) DEFAULT NULL COMMENT 'USB/外设管控策略（ALLOW_ALL/BLOCK_STORAGE/BLOCK_ALL/WHITELIST）',
  `disk_encryption_status` VARCHAR(32) NOT NULL DEFAULT 'UNKNOWN' COMMENT '磁盘加密状态（ENABLED/DISABLED/PARTIAL/UNKNOWN）',
  `del_flag` CHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0代表存在，2代表删除）',
  `active_flag` BIGINT GENERATED ALWAYS AS (CASE WHEN `del_flag` = '0' THEN 0 ELSE `id` END) STORED COMMENT '有效记录标识列',
  `create_by` VARCHAR(64) DEFAULT '' COMMENT '创建者',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by` VARCHAR(64) DEFAULT '' COMMENT '更新者',
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `update_by_name` VARCHAR(64) DEFAULT '' COMMENT '更新者姓名',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_it_comp_asset_active` (`asset_id`, `active_flag`),
  KEY `idx_it_comp_hostname` (`hostname`),
  KEY `idx_it_comp_wired_mac` (`wired_mac`),
  KEY `idx_it_comp_wireless_mac` (`wireless_mac`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='IT电脑设备扩展表';

-- ----------------------------------------------------------------------------
-- 3. 服务器设备扩展表 (asset_it_server)
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `asset_it_server` (
  `id` BIGINT NOT NULL COMMENT '主键ID（雪花算法）',
  `asset_id` BIGINT NOT NULL COMMENT '关联主资产ID（asset_info.id）',
  `hostname` VARCHAR(128) NOT NULL COMMENT '服务器主机名/FQDN',
  `form_factor` VARCHAR(32) NOT NULL DEFAULT '2U_RACK' COMMENT '形态规格（1U_RACK/2U_RACK/4U_RACK/BLADE/CABINET_NODE/TOWER）',
  `rack_units` TINYINT UNSIGNED NOT NULL DEFAULT 2 COMMENT '占用机架高度（U）',
  `chassis_no` VARCHAR(64) DEFAULT NULL COMMENT '机箱/刀框编号',
  `cabinet_asset_id` BIGINT DEFAULT NULL COMMENT '所在机柜主资产ID（asset_info.id）',
  `cabinet_no` VARCHAR(32) NOT NULL COMMENT '机柜编号快照',
  `start_u` TINYINT UNSIGNED NOT NULL COMMENT '起始U位',
  `end_u` TINYINT UNSIGNED NOT NULL COMMENT '结束U位',
  `business_system` VARCHAR(128) NOT NULL COMMENT '承载核心业务/系统',
  `env_type` VARCHAR(20) NOT NULL DEFAULT 'PROD' COMMENT '环境属性（PROD/STAGE/TEST/DEV/DR）',
  `criticality_level` VARCHAR(20) NOT NULL DEFAULT 'TIER2' COMMENT '重要性等级（TIER1/TIER2/TIER3/TIER4）',
  `sa_owner_id` BIGINT DEFAULT NULL COMMENT '系统管理员ID',
  `sa_owner_name` VARCHAR(64) NOT NULL COMMENT '系统管理员姓名',
  `app_owner_id` BIGINT DEFAULT NULL COMMENT '应用负责人ID',
  `app_owner_name` VARCHAR(64) DEFAULT NULL COMMENT '应用负责人姓名',
  `backup_owner_name` VARCHAR(64) DEFAULT NULL COMMENT '备岗人员姓名',
  `cpu_model` VARCHAR(128) NOT NULL COMMENT 'CPU型号及规格',
  `cpu_sockets` TINYINT UNSIGNED NOT NULL DEFAULT 2 COMMENT 'CPU路数',
  `cpu_total_cores` SMALLINT UNSIGNED NOT NULL DEFAULT 0 COMMENT 'CPU总物理核数',
  `memory_gb` INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '内存总容量（GB）',
  `memory_detail` VARCHAR(128) DEFAULT NULL COMMENT '内存速率及插槽占用',
  `storage_raid_config` VARCHAR(255) NOT NULL COMMENT '本地磁盘、RAID级别及存储控制器',
  `network_config` VARCHAR(255) DEFAULT NULL COMMENT '网卡速率、数量及绑定模式',
  `power_config` VARCHAR(64) NOT NULL DEFAULT '1+1冗余' COMMENT '电源模块规格与冗余状态',
  `business_ip` VARCHAR(45) DEFAULT NULL COMMENT '业务主IP地址',
  `oob_mgmt_ip` VARCHAR(45) DEFAULT NULL COMMENT '带外管理IP（iDRAC/iLO/iBMC/IPMI）',
  `oob_mgmt_url` VARCHAR(128) DEFAULT NULL COMMENT '带外管理访问地址',
  `os_hypervisor` VARCHAR(128) DEFAULT NULL COMMENT '操作系统/虚拟化/容器宿主版本',
  `monitor_agent_status` VARCHAR(32) DEFAULT NULL COMMENT '监控纳管状态（MANAGED/UNMANAGED/ABNORMAL）',
  `warranty_level` VARCHAR(64) DEFAULT NULL COMMENT '维保SLA级别',
  `key_spare_parts` VARCHAR(255) DEFAULT NULL COMMENT '关键备件清单（标签多选）',
  `run_status` VARCHAR(20) NOT NULL DEFAULT 'RUNNING' COMMENT '服务器运行状态（RUNNING/MAINTENANCE/STOPPED/FAULT）',
  `del_flag` CHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0代表存在，2代表删除）',
  `active_flag` BIGINT GENERATED ALWAYS AS (CASE WHEN `del_flag` = '0' THEN 0 ELSE `id` END) STORED COMMENT '有效记录标识列',
  `create_by` VARCHAR(64) DEFAULT '' COMMENT '创建者',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by` VARCHAR(64) DEFAULT '' COMMENT '更新者',
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `update_by_name` VARCHAR(64) DEFAULT '' COMMENT '更新者姓名',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_it_srv_asset_active` (`asset_id`, `active_flag`),
  KEY `idx_it_srv_cabinet_u` (`cabinet_no`, `start_u`, `end_u`),
  KEY `idx_it_srv_biz_env` (`business_system`, `env_type`),
  KEY `idx_it_srv_business_ip` (`business_ip`),
  KEY `idx_it_srv_oob_ip` (`oob_mgmt_ip`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='IT服务器设备扩展表';

-- ----------------------------------------------------------------------------
-- 4. 便携设备扩展表 (asset_it_portable)
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `asset_it_portable` (
  `id` BIGINT NOT NULL COMMENT '主键ID（雪花算法）',
  `asset_id` BIGINT NOT NULL COMMENT '关联主资产ID（asset_info.id）',
  `device_type` VARCHAR(32) NOT NULL DEFAULT 'LAPTOP' COMMENT '设备分类（LAPTOP/TABLET/INDUSTRIAL_PDA/SMARTPHONE/OTHER）',
  `imei1` VARCHAR(32) DEFAULT NULL COMMENT 'IMEI1（手机/PDA适用）',
  `imei2` VARCHAR(32) DEFAULT NULL COMMENT 'IMEI2（双卡终端适用）',
  `cpu_model` VARCHAR(100) DEFAULT NULL COMMENT 'CPU/芯片型号',
  `memory_gb` INT UNSIGNED DEFAULT NULL COMMENT '内存容量（GB）',
  `storage_gb` INT UNSIGNED DEFAULT NULL COMMENT '存储容量（GB）',
  `screen_inch` DECIMAL(4,1) DEFAULT NULL COMMENT '屏幕尺寸（英寸）',
  `wifi_mac` VARCHAR(32) DEFAULT NULL COMMENT 'Wi-Fi MAC地址',
  `sim_card_no` VARCHAR(32) DEFAULT NULL COMMENT 'SIM/流量卡号',
  `usage_mode` VARCHAR(32) NOT NULL DEFAULT 'LONG_TERM' COMMENT '领用/借用属性（LONG_TERM/TEMP_BORROW/PROJECT_DEDICATED）',
  `expected_return_date` DATE DEFAULT NULL COMMENT '预计归还日期（短期借用场景）',
  `mdm_status` VARCHAR(32) NOT NULL DEFAULT 'UNENROLLED' COMMENT 'MDM纳管状态（ENROLLED/UNENROLLED/EXEMPT）',
  `encryption_status` VARCHAR(32) NOT NULL DEFAULT 'UNKNOWN' COMMENT '整盘/数据加密状态（ENABLED/DISABLED/UNKNOWN）',
  `remote_wipe_tested` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '远程擦除/定位验证（0-否，1-是）',
  `accessories_info` VARCHAR(255) DEFAULT NULL COMMENT '随附配件明细（标签多选）',
  `del_flag` CHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0代表存在，2代表删除）',
  `active_flag` BIGINT GENERATED ALWAYS AS (CASE WHEN `del_flag` = '0' THEN 0 ELSE `id` END) STORED COMMENT '有效记录标识列',
  `create_by` VARCHAR(64) DEFAULT '' COMMENT '创建者',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by` VARCHAR(64) DEFAULT '' COMMENT '更新者',
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `update_by_name` VARCHAR(64) DEFAULT '' COMMENT '更新者姓名',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_it_port_asset_active` (`asset_id`, `active_flag`),
  KEY `idx_it_port_imei1` (`imei1`),
  KEY `idx_it_port_wifi_mac` (`wifi_mac`),
  KEY `idx_it_port_return_date` (`usage_mode`, `expected_return_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='IT便携设备扩展表';

-- ----------------------------------------------------------------------------
-- 5. 资产流转记录表 (asset_transfer_log) - 通用主台账关联版
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `asset_transfer_log` (
  `id` BIGINT NOT NULL COMMENT '流转记录主键ID（雪花算法）',
  `transfer_no` VARCHAR(32) NOT NULL COMMENT '流转单号',
  `asset_id` BIGINT NOT NULL COMMENT '关联主资产ID（asset_info.id）',
  `action_type` VARCHAR(24) NOT NULL COMMENT '流转动作（RECEIVE/BORROW/RETURN/TRANSFER/STOCKTAKE_ADJ；维修/报废走 EAM 工单与报废单）',
  `before_status` VARCHAR(20) NOT NULL COMMENT '变更前资产状态',
  `after_status` VARCHAR(20) NOT NULL COMMENT '变更后资产状态',
  `from_dept_id` BIGINT DEFAULT NULL COMMENT '原使用/保管部门ID',
  `from_dept_name` VARCHAR(64) DEFAULT NULL COMMENT '原使用/保管部门名称',
  `to_dept_id` BIGINT DEFAULT NULL COMMENT '新使用/保管部门ID',
  `to_dept_name` VARCHAR(64) DEFAULT NULL COMMENT '新使用/保管部门名称',
  `from_user_id` BIGINT DEFAULT NULL COMMENT '原使用/保管人ID',
  `from_user_name` VARCHAR(64) DEFAULT NULL COMMENT '原使用/保管人姓名',
  `to_user_id` BIGINT DEFAULT NULL COMMENT '新使用/保管人ID',
  `to_user_name` VARCHAR(64) DEFAULT NULL COMMENT '新使用/保管人姓名',
  `from_place_id` BIGINT DEFAULT NULL COMMENT '原存放地点ID（地点主数据 site.id）',
  `from_location` VARCHAR(128) DEFAULT NULL COMMENT '原存放地点快照',
  `to_place_id` BIGINT DEFAULT NULL COMMENT '新存放地点ID（地点主数据 site.id）',
  `to_location` VARCHAR(128) DEFAULT NULL COMMENT '新存放地点快照',
  `expected_return_date` DATE DEFAULT NULL COMMENT '预计归还日期（借用场景）',
  `actual_return_date` DATE DEFAULT NULL COMMENT '实际归还日期（归还场景）',
  `accessory_snapshot` VARCHAR(255) DEFAULT NULL COMMENT '随附配件交接快照',
  `handler_id` BIGINT DEFAULT NULL COMMENT '经办人ID',
  `handler_name` VARCHAR(64) NOT NULL COMMENT '经办人姓名',
  `approver_name` VARCHAR(64) DEFAULT NULL COMMENT '审批人姓名',
  `action_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '流转发生时间',
  `reason` VARCHAR(255) DEFAULT NULL COMMENT '流转原因/盘点调整说明（必填）/借用说明',
  `del_flag` CHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0代表存在，2代表删除）',
  `active_flag` BIGINT GENERATED ALWAYS AS (CASE WHEN `del_flag` = '0' THEN 0 ELSE `id` END) STORED COMMENT '有效记录标识列',
  `create_by` VARCHAR(64) DEFAULT '' COMMENT '创建者',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by` VARCHAR(64) DEFAULT '' COMMENT '更新者',
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `update_by_name` VARCHAR(64) DEFAULT '' COMMENT '更新者姓名',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_transfer_no_active` (`transfer_no`, `active_flag`),
  KEY `idx_transfer_asset_time` (`asset_id`, `action_time`),
  KEY `idx_transfer_to_user_action` (`to_user_id`, `action_type`),
  KEY `idx_transfer_borrow_return` (`action_type`, `actual_return_date`, `expected_return_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='资产流转记录表';

-- ----------------------------------------------------------------------------
-- 6. 编码中心规则种子：资产流转单号 ASSET_TRANSFER
--    格式: TR-yyyyMMdd-0001（prefix 'TR' + 日期段 + '-' + 4 位流水），DAY 重置。
--    6.1 生效引擎: sys_code_rule（IBusinessCodeService 当前实现读旧表，status '0'=启用）；
--        流水行 sys_code_sequence 由引擎首次取号时 insert ignore 自动初始化。
--    6.2 迁移预留: sys_number_rule / sys_number_rule_segment（新引擎表，未来切换用），
--        同样幂等，按 rule_code+version / segment_code 判重。
-- ----------------------------------------------------------------------------
INSERT INTO sys_code_rule (id, rule_code, rule_name, prefix, date_format, sequence_length, reset_type, status)
SELECT UUID_SHORT(), 'ASSET_TRANSFER', '资产流转单号', 'TR', 'yyyyMMdd', 4, 'DAY', '0'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_code_rule WHERE rule_code = 'ASSET_TRANSFER');

-- 6.2 新引擎表种子（迁移预留；sys_number_rule.status：0草稿/1启用/2停用）
INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, reset_type, sequence_scope,
     sequence_start, sequence_step, sequence_length, overflow_policy, status,
     create_by, update_by, del_flag)
SELECT UUID_SHORT(), 'ASSET_TRANSFER', '资产流转单号', 'ASSET_TRANSFER', 1, 100, 'DAILY', 'GLOBAL',
       1, 1, 4, 'ERROR', 1, 'migration', 'migration', '0'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule WHERE rule_code = 'ASSET_TRANSFER' AND version = 1);

-- 纠正早期误写为草稿/停用态的种子行（仅限本脚本创建的 migration 行）：确保启用
UPDATE sys_number_rule SET status = 1
WHERE rule_code = 'ASSET_TRANSFER' AND version = 1 AND create_by = 'migration' AND status <> 1;

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT UUID_SHORT(), r.id, 'S1', '固定前缀', 'FIXED', 'TR', NULL, NULL, NULL, 1, 1, NULL
FROM sys_number_rule r
WHERE r.rule_code = 'ASSET_TRANSFER' AND r.version = 1
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_code = 'S1');

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT UUID_SHORT(), r.id, 'S2', '分隔符', 'SEPARATOR', '-', NULL, NULL, NULL, 2, 1, NULL
FROM sys_number_rule r
WHERE r.rule_code = 'ASSET_TRANSFER' AND r.version = 1
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_code = 'S2');

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT UUID_SHORT(), r.id, 'S3', '日期段', 'DATE', NULL, NULL, 'yyyyMMdd', NULL, 3, 1, NULL
FROM sys_number_rule r
WHERE r.rule_code = 'ASSET_TRANSFER' AND r.version = 1
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_code = 'S3');

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT UUID_SHORT(), r.id, 'S4', '分隔符', 'SEPARATOR', '-', NULL, NULL, NULL, 4, 1, NULL
FROM sys_number_rule r
WHERE r.rule_code = 'ASSET_TRANSFER' AND r.version = 1
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_code = 'S4');

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT UUID_SHORT(), r.id, 'S9', '流水号', 'SEQUENCE', NULL, NULL, NULL, NULL, 5, 1, NULL
FROM sys_number_rule r
WHERE r.rule_code = 'ASSET_TRANSFER' AND r.version = 1
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_code = 'S9');
