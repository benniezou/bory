-- 设备管理 V1.1 · 第五阶段 · 09 IT 专业设备接入统一设备身份
--
-- 用户第五阶段规格（2026-12-09）：
--   电脑终端 / 服务器及虚拟机 / 网络设备 / 监控设备 / 硬件配置变更历史 / 服务器磁盘、网络和服务信息；
--   不新建维修、点检、保养业务表，接入已完成的 md_equipment_* 统一业务服务。
--
-- 本脚本只做「结构接入」，不写业务数据：
--   1) 七张 IT 档案/业务表挂接统一设备身份 equipment_id（md_equipment.id），
--      可空：先有档案后补身份的过渡行允许为空；唯一性只约束「同一设备最多一条有效档案」。
--   2) asset_it_computer 补 motherboard（电脑业务字段的唯一非派生项；使用人/部门/位置/启用日期/
--      状态/编号一律从 asset_info JOIN 现取，不复制成第二份真相 —— 见 00_README 第十轮）。
--   3) asset_server_info 按 V1.1 裁定成为服务器业务档案主体，吸收 asset_it_server 的专业配置列
--      （两表现网均 0 行，这是合并的唯一窗口；子表 asset_server_disk / network / service /
--      config_history 继续按 server_id → asset_server_info.id 关联，不动）。
--      asset_id 放宽为可空：虚拟机/无固资卡设备可以只有设备身份（md_equipment），没有固定资产卡。
--      新增 host_server_id：虚拟机指向宿主机 asset_server_info.id。
--   4) 配置变更历史改挂统一档案：asset_computer_config_history.computer_id 注释指向
--      asset_it_computer.id（asset_server_config_history.server_id 原本就指向 asset_server_info.id）。
--
-- 与基线脚本的关系（同 #10 口径）：`sql/ams_baseline/01_ddl_asset_domain.sql` 不改写，
--   全新环境先跑基线、再跑本脚本；已上线库直接跑本脚本（幂等，重放空操作）。
--
-- 已知重叠列（literal 吸收的代价，登记待裁 #18）：service_status/run_status、memory_size/memory_gb、
--   disk_config/storage_raid_config、ip_address/business_ip、management_ip/oob_mgmt_ip、
--   operating_system/os_hypervisor、cpu_cores/cpu_total_cores —— 本脚本按裁定原样吸收专业列，
--   合并口径与旧表退场一起裁。
--
-- 执行：docker exec -i -e MYSQL_PWD=$P mysql mysql -uroot aerps < sql/equipment_v11/09_it_equipment_link.sql

SET NAMES utf8mb4;

-- ============================================================================
-- 1. 七张表挂接统一设备身份 equipment_id（可空 + 生效唯一）
--    active_equipment_flag 只对有效行取 1（删除行取 NULL），
--    UNIQUE(equipment_id, active_equipment_flag) ⇒ 同一设备最多一条有效档案；
--    equipment_id 为 NULL 的行不参与约束（尚未接入身份的过渡行）。
-- ============================================================================

-- 1.1 asset_it_computer（del_flag 家族）
SET @s := (SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
             WHERE table_schema=DATABASE() AND table_name='asset_it_computer' AND column_name='equipment_id'),
           'DO 0',
           'ALTER TABLE asset_it_computer
              ADD COLUMN equipment_id BIGINT NULL COMMENT ''统一设备身份ID(md_equipment.id)'',
              ADD COLUMN active_equipment_flag TINYINT GENERATED ALWAYS AS (CASE WHEN del_flag = ''0'' THEN 1 ELSE NULL END) VIRTUAL COMMENT ''有效档案标识(equipment_id 维度)'''));
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;
SET @s := (SELECT IF(EXISTS(SELECT 1 FROM information_schema.statistics
             WHERE table_schema=DATABASE() AND table_name='asset_it_computer' AND index_name='uk_it_comp_equipment_active'),
           'DO 0',
           'ALTER TABLE asset_it_computer ADD UNIQUE KEY uk_it_comp_equipment_active (equipment_id, active_equipment_flag)'));
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- 1.2 asset_it_portable（del_flag 家族）
SET @s := (SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
             WHERE table_schema=DATABASE() AND table_name='asset_it_portable' AND column_name='equipment_id'),
           'DO 0',
           'ALTER TABLE asset_it_portable
              ADD COLUMN equipment_id BIGINT NULL COMMENT ''统一设备身份ID(md_equipment.id)'',
              ADD COLUMN active_equipment_flag TINYINT GENERATED ALWAYS AS (CASE WHEN del_flag = ''0'' THEN 1 ELSE NULL END) VIRTUAL COMMENT ''有效档案标识(equipment_id 维度)'''));
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;
SET @s := (SELECT IF(EXISTS(SELECT 1 FROM information_schema.statistics
             WHERE table_schema=DATABASE() AND table_name='asset_it_portable' AND index_name='uk_it_port_equipment_active'),
           'DO 0',
           'ALTER TABLE asset_it_portable ADD UNIQUE KEY uk_it_port_equipment_active (equipment_id, active_equipment_flag)'));
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- 1.3 asset_it_server（del_flag 家族；切换后不再写入，保留挂接列供过渡与历史核对）
SET @s := (SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
             WHERE table_schema=DATABASE() AND table_name='asset_it_server' AND column_name='equipment_id'),
           'DO 0',
           'ALTER TABLE asset_it_server
              ADD COLUMN equipment_id BIGINT NULL COMMENT ''统一设备身份ID(md_equipment.id)'',
              ADD COLUMN active_equipment_flag TINYINT GENERATED ALWAYS AS (CASE WHEN del_flag = ''0'' THEN 1 ELSE NULL END) VIRTUAL COMMENT ''有效档案标识(equipment_id 维度)'''));
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;
SET @s := (SELECT IF(EXISTS(SELECT 1 FROM information_schema.statistics
             WHERE table_schema=DATABASE() AND table_name='asset_it_server' AND index_name='uk_it_srv_equipment_active'),
           'DO 0',
           'ALTER TABLE asset_it_server ADD UNIQUE KEY uk_it_srv_equipment_active (equipment_id, active_equipment_flag)'));
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- 1.4 asset_it_info_device（del_flag 家族；网络/安全/外围/音视频/存储）
SET @s := (SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
             WHERE table_schema=DATABASE() AND table_name='asset_it_info_device' AND column_name='equipment_id'),
           'DO 0',
           'ALTER TABLE asset_it_info_device
              ADD COLUMN equipment_id BIGINT NULL COMMENT ''统一设备身份ID(md_equipment.id)'',
              ADD COLUMN active_equipment_flag TINYINT GENERATED ALWAYS AS (CASE WHEN del_flag = ''0'' THEN 1 ELSE NULL END) VIRTUAL COMMENT ''有效档案标识(equipment_id 维度)'''));
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;
SET @s := (SELECT IF(EXISTS(SELECT 1 FROM information_schema.statistics
             WHERE table_schema=DATABASE() AND table_name='asset_it_info_device' AND index_name='uk_it_info_equipment_active'),
           'DO 0',
           'ALTER TABLE asset_it_info_device ADD UNIQUE KEY uk_it_info_equipment_active (equipment_id, active_equipment_flag)'));
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- 1.5 asset_server_info（is_deleted 家族；第五阶段后为服务器唯一档案主体）
SET @s := (SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
             WHERE table_schema=DATABASE() AND table_name='asset_server_info' AND column_name='equipment_id'),
           'DO 0',
           'ALTER TABLE asset_server_info
              ADD COLUMN equipment_id BIGINT NULL COMMENT ''统一设备身份ID(md_equipment.id)'',
              ADD COLUMN active_equipment_flag TINYINT GENERATED ALWAYS AS (CASE WHEN is_deleted = 0 THEN 1 ELSE NULL END) VIRTUAL COMMENT ''有效档案标识(equipment_id 维度)'''));
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;
SET @s := (SELECT IF(EXISTS(SELECT 1 FROM information_schema.statistics
             WHERE table_schema=DATABASE() AND table_name='asset_server_info' AND index_name='uk_server_equipment_active'),
           'DO 0',
           'ALTER TABLE asset_server_info ADD UNIQUE KEY uk_server_equipment_active (equipment_id, active_equipment_flag)'));
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- 1.6 asset_surveillance_device（is_deleted 家族；NVR/DVR 等监控主机）
SET @s := (SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
             WHERE table_schema=DATABASE() AND table_name='asset_surveillance_device' AND column_name='equipment_id'),
           'DO 0',
           'ALTER TABLE asset_surveillance_device
              ADD COLUMN equipment_id BIGINT NULL COMMENT ''统一设备身份ID(md_equipment.id)'',
              ADD COLUMN active_equipment_flag TINYINT GENERATED ALWAYS AS (CASE WHEN is_deleted = 0 THEN 1 ELSE NULL END) VIRTUAL COMMENT ''有效档案标识(equipment_id 维度)'''));
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;
SET @s := (SELECT IF(EXISTS(SELECT 1 FROM information_schema.statistics
             WHERE table_schema=DATABASE() AND table_name='asset_surveillance_device' AND index_name='uk_surv_dev_equipment_active'),
           'DO 0',
           'ALTER TABLE asset_surveillance_device ADD UNIQUE KEY uk_surv_dev_equipment_active (equipment_id, active_equipment_flag)'));
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- 1.7 asset_camera_info（is_deleted 家族；摄像头点位）
SET @s := (SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
             WHERE table_schema=DATABASE() AND table_name='asset_camera_info' AND column_name='equipment_id'),
           'DO 0',
           'ALTER TABLE asset_camera_info
              ADD COLUMN equipment_id BIGINT NULL COMMENT ''统一设备身份ID(md_equipment.id)'',
              ADD COLUMN active_equipment_flag TINYINT GENERATED ALWAYS AS (CASE WHEN is_deleted = 0 THEN 1 ELSE NULL END) VIRTUAL COMMENT ''有效档案标识(equipment_id 维度)'''));
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;
SET @s := (SELECT IF(EXISTS(SELECT 1 FROM information_schema.statistics
             WHERE table_schema=DATABASE() AND table_name='asset_camera_info' AND index_name='uk_camera_equipment_active'),
           'DO 0',
           'ALTER TABLE asset_camera_info ADD UNIQUE KEY uk_camera_equipment_active (equipment_id, active_equipment_flag)'));
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- ============================================================================
-- 2. asset_it_computer 补主板型号（电脑业务字段中唯一不能从 asset_info 派生的列）
-- ============================================================================
SET @s := (SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
             WHERE table_schema=DATABASE() AND table_name='asset_it_computer' AND column_name='motherboard'),
           'DO 0',
           'ALTER TABLE asset_it_computer ADD COLUMN motherboard VARCHAR(128) NULL COMMENT ''主板型号'' AFTER gpu_model'));
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- ============================================================================
-- 3. asset_server_info 成为服务器业务档案主体
-- ============================================================================

-- 3.1 asset_id 放宽为可空（唯一键 uk_server_asset_active 保留：NULL 不参与唯一，多台虚拟机可无固资卡）
SET @s := (SELECT IF((SELECT is_nullable FROM information_schema.columns
             WHERE table_schema=DATABASE() AND table_name='asset_server_info' AND column_name='asset_id') = 'YES',
           'DO 0',
           'ALTER TABLE asset_server_info MODIFY COLUMN asset_id BIGINT NULL COMMENT ''关联统一资产主表ID(asset_info.id, 允许为空：无固资卡的虚拟机/设备)'''));
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- 3.2 吸收 asset_it_server 专业配置列（语义逐列一致；cpu_model/hostname 两表同名，直接用既有列）。
--     相对 it_server 的放宽：cabinet_no/business_system/sa_owner_name/storage_raid_config 的
--     NOT NULL 补 DEFAULT ''、start_u/end_u 改可空 —— 引入草稿先占位、虚拟机无固定 U 位。
SET @s := (SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
             WHERE table_schema=DATABASE() AND table_name='asset_server_info' AND column_name='form_factor'),
           'DO 0',
           'ALTER TABLE asset_server_info ADD COLUMN form_factor VARCHAR(32) NOT NULL DEFAULT ''2U_RACK'' COMMENT ''形态规格(1U_RACK/2U_RACK/4U_RACK/BLADE/CABINET_NODE/TOWER)'' AFTER server_purpose'));
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @s := (SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
             WHERE table_schema=DATABASE() AND table_name='asset_server_info' AND column_name='rack_units'),
           'DO 0',
           'ALTER TABLE asset_server_info ADD COLUMN rack_units TINYINT UNSIGNED NOT NULL DEFAULT 2 COMMENT ''占用机架高度(U)'' AFTER form_factor'));
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @s := (SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
             WHERE table_schema=DATABASE() AND table_name='asset_server_info' AND column_name='chassis_no'),
           'DO 0',
           'ALTER TABLE asset_server_info ADD COLUMN chassis_no VARCHAR(64) NULL COMMENT ''机箱/刀框编号'' AFTER rack_units'));
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @s := (SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
             WHERE table_schema=DATABASE() AND table_name='asset_server_info' AND column_name='cabinet_asset_id'),
           'DO 0',
           'ALTER TABLE asset_server_info ADD COLUMN cabinet_asset_id BIGINT NULL COMMENT ''所在机柜主资产ID(asset_info.id)'' AFTER chassis_no'));
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @s := (SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
             WHERE table_schema=DATABASE() AND table_name='asset_server_info' AND column_name='cabinet_no'),
           'DO 0',
           'ALTER TABLE asset_server_info ADD COLUMN cabinet_no VARCHAR(32) NOT NULL DEFAULT '''' COMMENT ''机柜编号快照'' AFTER cabinet_asset_id'));
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @s := (SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
             WHERE table_schema=DATABASE() AND table_name='asset_server_info' AND column_name='start_u'),
           'DO 0',
           'ALTER TABLE asset_server_info ADD COLUMN start_u TINYINT UNSIGNED NULL COMMENT ''起始U位'' AFTER cabinet_no'));
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @s := (SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
             WHERE table_schema=DATABASE() AND table_name='asset_server_info' AND column_name='end_u'),
           'DO 0',
           'ALTER TABLE asset_server_info ADD COLUMN end_u TINYINT UNSIGNED NULL COMMENT ''结束U位'' AFTER start_u'));
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @s := (SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
             WHERE table_schema=DATABASE() AND table_name='asset_server_info' AND column_name='business_system'),
           'DO 0',
           'ALTER TABLE asset_server_info ADD COLUMN business_system VARCHAR(128) NOT NULL DEFAULT '''' COMMENT ''承载核心业务/系统'' AFTER end_u'));
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @s := (SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
             WHERE table_schema=DATABASE() AND table_name='asset_server_info' AND column_name='env_type'),
           'DO 0',
           'ALTER TABLE asset_server_info ADD COLUMN env_type VARCHAR(20) NOT NULL DEFAULT ''PROD'' COMMENT ''环境属性(PROD/STAGE/TEST/DEV/DR)'' AFTER business_system'));
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @s := (SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
             WHERE table_schema=DATABASE() AND table_name='asset_server_info' AND column_name='criticality_level'),
           'DO 0',
           'ALTER TABLE asset_server_info ADD COLUMN criticality_level VARCHAR(20) NOT NULL DEFAULT ''TIER2'' COMMENT ''重要性等级(TIER1/TIER2/TIER3/TIER4)'' AFTER env_type'));
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @s := (SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
             WHERE table_schema=DATABASE() AND table_name='asset_server_info' AND column_name='sa_owner_id'),
           'DO 0',
           'ALTER TABLE asset_server_info ADD COLUMN sa_owner_id BIGINT NULL COMMENT ''系统管理员ID'' AFTER criticality_level'));
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @s := (SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
             WHERE table_schema=DATABASE() AND table_name='asset_server_info' AND column_name='sa_owner_name'),
           'DO 0',
           'ALTER TABLE asset_server_info ADD COLUMN sa_owner_name VARCHAR(64) NOT NULL DEFAULT '''' COMMENT ''系统管理员姓名'' AFTER sa_owner_id'));
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @s := (SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
             WHERE table_schema=DATABASE() AND table_name='asset_server_info' AND column_name='app_owner_id'),
           'DO 0',
           'ALTER TABLE asset_server_info ADD COLUMN app_owner_id BIGINT NULL COMMENT ''应用负责人ID'' AFTER sa_owner_name'));
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @s := (SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
             WHERE table_schema=DATABASE() AND table_name='asset_server_info' AND column_name='app_owner_name'),
           'DO 0',
           'ALTER TABLE asset_server_info ADD COLUMN app_owner_name VARCHAR(64) NULL COMMENT ''应用负责人姓名'' AFTER app_owner_id'));
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @s := (SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
             WHERE table_schema=DATABASE() AND table_name='asset_server_info' AND column_name='backup_owner_name'),
           'DO 0',
           'ALTER TABLE asset_server_info ADD COLUMN backup_owner_name VARCHAR(64) NULL COMMENT ''备岗人员姓名'' AFTER app_owner_name'));
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @s := (SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
             WHERE table_schema=DATABASE() AND table_name='asset_server_info' AND column_name='cpu_sockets'),
           'DO 0',
           'ALTER TABLE asset_server_info ADD COLUMN cpu_sockets TINYINT UNSIGNED NOT NULL DEFAULT 2 COMMENT ''CPU路数'' AFTER backup_owner_name'));
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @s := (SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
             WHERE table_schema=DATABASE() AND table_name='asset_server_info' AND column_name='cpu_total_cores'),
           'DO 0',
           'ALTER TABLE asset_server_info ADD COLUMN cpu_total_cores SMALLINT UNSIGNED NOT NULL DEFAULT 0 COMMENT ''CPU总物理核数'' AFTER cpu_sockets'));
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @s := (SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
             WHERE table_schema=DATABASE() AND table_name='asset_server_info' AND column_name='memory_gb'),
           'DO 0',
           'ALTER TABLE asset_server_info ADD COLUMN memory_gb INT UNSIGNED NOT NULL DEFAULT 0 COMMENT ''内存总容量(GB)'' AFTER cpu_total_cores'));
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @s := (SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
             WHERE table_schema=DATABASE() AND table_name='asset_server_info' AND column_name='memory_detail'),
           'DO 0',
           'ALTER TABLE asset_server_info ADD COLUMN memory_detail VARCHAR(128) NULL COMMENT ''内存速率及插槽占用'' AFTER memory_gb'));
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @s := (SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
             WHERE table_schema=DATABASE() AND table_name='asset_server_info' AND column_name='storage_raid_config'),
           'DO 0',
           'ALTER TABLE asset_server_info ADD COLUMN storage_raid_config VARCHAR(255) NOT NULL DEFAULT '''' COMMENT ''本地磁盘、RAID级别及存储控制器'' AFTER memory_detail'));
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @s := (SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
             WHERE table_schema=DATABASE() AND table_name='asset_server_info' AND column_name='network_config'),
           'DO 0',
           'ALTER TABLE asset_server_info ADD COLUMN network_config VARCHAR(255) NULL COMMENT ''网卡速率、数量及绑定模式'' AFTER storage_raid_config'));
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @s := (SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
             WHERE table_schema=DATABASE() AND table_name='asset_server_info' AND column_name='power_config'),
           'DO 0',
           'ALTER TABLE asset_server_info ADD COLUMN power_config VARCHAR(64) NOT NULL DEFAULT ''1+1冗余'' COMMENT ''电源模块规格与冗余状态'' AFTER network_config'));
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @s := (SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
             WHERE table_schema=DATABASE() AND table_name='asset_server_info' AND column_name='business_ip'),
           'DO 0',
           'ALTER TABLE asset_server_info ADD COLUMN business_ip VARCHAR(45) NULL COMMENT ''业务主IP地址'' AFTER power_config'));
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @s := (SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
             WHERE table_schema=DATABASE() AND table_name='asset_server_info' AND column_name='oob_mgmt_ip'),
           'DO 0',
           'ALTER TABLE asset_server_info ADD COLUMN oob_mgmt_ip VARCHAR(45) NULL COMMENT ''带外管理IP(iDRAC/iLO/iBMC/IPMI)'' AFTER business_ip'));
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @s := (SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
             WHERE table_schema=DATABASE() AND table_name='asset_server_info' AND column_name='oob_mgmt_url'),
           'DO 0',
           'ALTER TABLE asset_server_info ADD COLUMN oob_mgmt_url VARCHAR(128) NULL COMMENT ''带外管理访问地址'' AFTER oob_mgmt_ip'));
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @s := (SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
             WHERE table_schema=DATABASE() AND table_name='asset_server_info' AND column_name='os_hypervisor'),
           'DO 0',
           'ALTER TABLE asset_server_info ADD COLUMN os_hypervisor VARCHAR(128) NULL COMMENT ''操作系统/虚拟化/容器宿主版本'' AFTER oob_mgmt_url'));
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @s := (SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
             WHERE table_schema=DATABASE() AND table_name='asset_server_info' AND column_name='monitor_agent_status'),
           'DO 0',
           'ALTER TABLE asset_server_info ADD COLUMN monitor_agent_status VARCHAR(32) NULL COMMENT ''监控纳管状态(MANAGED/UNMANAGED/ABNORMAL)'' AFTER os_hypervisor'));
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @s := (SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
             WHERE table_schema=DATABASE() AND table_name='asset_server_info' AND column_name='warranty_level'),
           'DO 0',
           'ALTER TABLE asset_server_info ADD COLUMN warranty_level VARCHAR(64) NULL COMMENT ''维保SLA级别'' AFTER monitor_agent_status'));
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @s := (SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
             WHERE table_schema=DATABASE() AND table_name='asset_server_info' AND column_name='key_spare_parts'),
           'DO 0',
           'ALTER TABLE asset_server_info ADD COLUMN key_spare_parts VARCHAR(255) NULL COMMENT ''关键备件清单'' AFTER warranty_level'));
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @s := (SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
             WHERE table_schema=DATABASE() AND table_name='asset_server_info' AND column_name='run_status'),
           'DO 0',
           'ALTER TABLE asset_server_info ADD COLUMN run_status VARCHAR(20) NOT NULL DEFAULT ''RUNNING'' COMMENT ''服务器运行状态(RUNNING/MAINTENANCE/STOPPED/FAULT)'' AFTER key_spare_parts'));
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- 3.3 虚拟机宿主关系（VM：server_type='VM' 且 host_server_id 指向物理宿主 asset_server_info.id）
SET @s := (SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
             WHERE table_schema=DATABASE() AND table_name='asset_server_info' AND column_name='host_server_id'),
           'DO 0',
           'ALTER TABLE asset_server_info ADD COLUMN host_server_id BIGINT NULL COMMENT ''宿主机服务器ID(asset_server_info.id; server_type=VM 时指向物理宿主)'' AFTER server_type'));
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- 3.4 查询索引（机柜 U 位冲突检测 / IP 检索 / 宿主台账）
SET @s := (SELECT IF(EXISTS(SELECT 1 FROM information_schema.statistics
             WHERE table_schema=DATABASE() AND table_name='asset_server_info' AND index_name='idx_server_cabinet_u'),
           'DO 0',
           'ALTER TABLE asset_server_info ADD KEY idx_server_cabinet_u (cabinet_no, start_u, end_u)'));
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @s := (SELECT IF(EXISTS(SELECT 1 FROM information_schema.statistics
             WHERE table_schema=DATABASE() AND table_name='asset_server_info' AND index_name='idx_server_business_ip'),
           'DO 0',
           'ALTER TABLE asset_server_info ADD KEY idx_server_business_ip (business_ip)'));
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @s := (SELECT IF(EXISTS(SELECT 1 FROM information_schema.statistics
             WHERE table_schema=DATABASE() AND table_name='asset_server_info' AND index_name='idx_server_oob_ip'),
           'DO 0',
           'ALTER TABLE asset_server_info ADD KEY idx_server_oob_ip (oob_mgmt_ip)'));
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @s := (SELECT IF(EXISTS(SELECT 1 FROM information_schema.statistics
             WHERE table_schema=DATABASE() AND table_name='asset_server_info' AND index_name='idx_server_host'),
           'DO 0',
           'ALTER TABLE asset_server_info ADD KEY idx_server_host (host_server_id)'));
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- ============================================================================
-- 4. 配置变更历史改挂统一档案
--    asset_computer_config_history.computer_id：asset_computer_info.id → asset_it_computer.id
--    （asset_server_config_history.server_id 原本就指向 asset_server_info.id，无需改）
--    MODIFY 是整列重定义：NOT NULL 必须原样带上，否则会把列改成可空。
-- ============================================================================
SET @s := (SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
             WHERE table_schema=DATABASE() AND table_name='asset_computer_config_history'
               AND column_name='computer_id' AND column_comment LIKE '%asset_it_computer%'),
           'DO 0',
           'ALTER TABLE asset_computer_config_history MODIFY COLUMN computer_id BIGINT NOT NULL COMMENT ''电脑档案ID(asset_it_computer.id)'''));
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- ============================================================================
-- 5. 落库后自证（缺一行或数字不符就别往下走）
-- ============================================================================
SELECT CONCAT('七表 equipment_id 就位=', SUM(c), '/7  active_equipment_flag 就位=', SUM(g), '/7') AS `09 身份列`,
       IF(SUM(c) = 7 AND SUM(g) = 7, 'PASS', 'FAIL') AS `结论`
  FROM (SELECT
          (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE()
             AND column_name='equipment_id' AND table_name IN
             ('asset_it_computer','asset_it_portable','asset_it_server','asset_it_info_device',
              'asset_server_info','asset_surveillance_device','asset_camera_info')) AS c,
          (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE()
             AND column_name='active_equipment_flag' AND table_name IN
             ('asset_it_computer','asset_it_portable','asset_it_server','asset_it_info_device',
              'asset_server_info','asset_surveillance_device','asset_camera_info')) AS g) x;

SELECT CONCAT('七表 identity 唯一键就位=', y.n, '/7') AS `09 身份唯一键`,
       IF(y.n = 7, 'PASS', 'FAIL') AS `结论`
  FROM (SELECT COUNT(DISTINCT table_name) AS n FROM information_schema.statistics
         WHERE table_schema=DATABASE() AND index_name IN
               ('uk_it_comp_equipment_active','uk_it_port_equipment_active','uk_it_srv_equipment_active',
                'uk_it_info_equipment_active','uk_server_equipment_active','uk_surv_dev_equipment_active',
                'uk_camera_equipment_active')) y;

SELECT CONCAT('asset_server_info 专业列就位=', z.n, '/31  host_server_id=', IF(z.h = 1, '有', '无'),
              '  asset_id可空=', IF(z.nul = 'YES', '是', '否')) AS `09 服务器合并`,
       IF(z.n = 31 AND z.h = 1 AND z.nul = 'YES', 'PASS', 'FAIL') AS `结论`
  FROM (SELECT SUM(column_name <> 'asset_id') AS n,
               SUM(column_name = 'host_server_id') AS h,
               MAX(IF(column_name = 'asset_id', is_nullable, NULL)) AS nul
          FROM information_schema.columns
         WHERE table_schema=DATABASE() AND table_name='asset_server_info'
           AND column_name IN
               ('asset_id','form_factor','rack_units','chassis_no','cabinet_asset_id','cabinet_no','start_u','end_u',
                'business_system','env_type','criticality_level','sa_owner_id','sa_owner_name','app_owner_id',
                'app_owner_name','backup_owner_name','cpu_sockets','cpu_total_cores','memory_gb','memory_detail',
                'storage_raid_config','network_config','power_config','business_ip','oob_mgmt_ip','oob_mgmt_url',
                'os_hypervisor','monitor_agent_status','warranty_level','key_spare_parts','run_status',
                'host_server_id')) z;

SELECT CONCAT('asset_it_computer.motherboard=', IF(m.n = 1, '有', '无'),
              '  历史表注释改口=', IF(h.n = 1, '已改', '未改')) AS `09 电脑与历史`,
       IF(m.n = 1 AND h.n = 1, 'PASS', 'FAIL') AS `结论`
  FROM (SELECT COUNT(*) AS n FROM information_schema.columns
         WHERE table_schema=DATABASE() AND table_name='asset_it_computer' AND column_name='motherboard') m,
       (SELECT COUNT(*) AS n FROM information_schema.columns
         WHERE table_schema=DATABASE() AND table_name='asset_computer_config_history'
           AND column_name='computer_id' AND column_comment LIKE '%asset_it_computer%') h;
