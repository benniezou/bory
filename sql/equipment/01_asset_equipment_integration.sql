-- =============================================================================
-- 资产与设备一体化管理：数据库增量脚本（幂等）
-- 适用库：aerps（MySQL 8.0）
-- 内容：
--   1. asset_info 补齐《财产设备管制卡》字段 + 设备引入状态
--   2. 新建 eqp_device / eqp_detail_production / eqp_detail_it / eqp_menu_asset_mapping
--   3. 初始化税别、设备运行状态、主子关系角色字典
--   4. 初始化设备一体化管理菜单与按钮权限
-- 说明：本机无 mysql CLI，使用 .superpowers/sdd/.../SqlRunner.java 执行；
--       脚本按语句拆分执行，不含存储过程，可重复执行。
-- =============================================================================

-- -----------------------------------------------------------------------------
-- 1. asset_info 管制卡字段
-- -----------------------------------------------------------------------------

SET @ddl = IF((SELECT COUNT(*) FROM information_schema.columns
               WHERE table_schema = DATABASE() AND table_name = 'asset_info' AND column_name = 'alias_name') = 0,
    'ALTER TABLE asset_info ADD COLUMN alias_name VARCHAR(128) NULL COMMENT ''别名'' AFTER asset_name',
    'SELECT 1');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = IF((SELECT COUNT(*) FROM information_schema.columns
               WHERE table_schema = DATABASE() AND table_name = 'asset_info' AND column_name = 'nameplate_no') = 0,
    'ALTER TABLE asset_info ADD COLUMN nameplate_no VARCHAR(64) NULL COMMENT ''铭牌编号/出厂序列号'' AFTER serial_no',
    'SELECT 1');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = IF((SELECT COUNT(*) FROM information_schema.columns
               WHERE table_schema = DATABASE() AND table_name = 'asset_info' AND column_name = 'tax_type') = 0,
    'ALTER TABLE asset_info ADD COLUMN tax_type VARCHAR(32) NULL COMMENT ''税别（字典 erp_asset_tax_type）'' AFTER acquisition_type',
    'SELECT 1');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = IF((SELECT COUNT(*) FROM information_schema.columns
               WHERE table_schema = DATABASE() AND table_name = 'asset_info' AND column_name = 'manufacturer') = 0,
    'ALTER TABLE asset_info ADD COLUMN manufacturer VARCHAR(128) NULL COMMENT ''制造厂商'' AFTER brand',
    'SELECT 1');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = IF((SELECT COUNT(*) FROM information_schema.columns
               WHERE table_schema = DATABASE() AND table_name = 'asset_info' AND column_name = 'agent') = 0,
    'ALTER TABLE asset_info ADD COLUMN agent VARCHAR(128) NULL COMMENT ''代理厂商'' AFTER manufacturer',
    'SELECT 1');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = IF((SELECT COUNT(*) FROM information_schema.columns
               WHERE table_schema = DATABASE() AND table_name = 'asset_info' AND column_name = 'mgmt_category') = 0,
    'ALTER TABLE asset_info ADD COLUMN mgmt_category VARCHAR(20) NULL COMMENT ''管理类别'' AFTER asset_status',
    'SELECT 1');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = IF((SELECT COUNT(*) FROM information_schema.columns
               WHERE table_schema = DATABASE() AND table_name = 'asset_info' AND column_name = 'responsible_person') = 0,
    'ALTER TABLE asset_info ADD COLUMN responsible_person VARCHAR(64) NULL COMMENT ''责任者'' AFTER custodian_name',
    'SELECT 1');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = IF((SELECT COUNT(*) FROM information_schema.columns
               WHERE table_schema = DATABASE() AND table_name = 'asset_info' AND column_name = 'introduce_status') = 0,
    'ALTER TABLE asset_info ADD COLUMN introduce_status TINYINT NOT NULL DEFAULT 0 COMMENT ''设备引入状态（0-未引入 1-已引入设备档案）'' AFTER asset_status',
    'SELECT 1');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = IF((SELECT COUNT(*) FROM information_schema.statistics
               WHERE table_schema = DATABASE() AND table_name = 'asset_info' AND index_name = 'idx_category_introduce') = 0,
    'ALTER TABLE asset_info ADD INDEX idx_category_introduce (category_code, introduce_status)',
    'SELECT 1');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- -----------------------------------------------------------------------------
-- 2. 设备管理表
-- -----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS `eqp_device` (
  `id`                    BIGINT        NOT NULL AUTO_INCREMENT COMMENT '设备主键ID',
  `asset_id`              BIGINT        NOT NULL COMMENT '关联固定资产ID（强制从资产引入；附属子设备继承主设备asset_id）',
  `is_independent_asset`  TINYINT       NOT NULL DEFAULT 1 COMMENT '是否独立资产卡片（1-独立资产引入, 0-随主资产拆分的附属子设备）',
  `device_code`           VARCHAR(64)   NOT NULL COMMENT '设备管理编号（默认继承财产编号或按编码规则生成）',
  `device_name`           VARCHAR(128)  NOT NULL COMMENT '设备名称（默认同步资产名称，子设备可自定义部件名）',
  `menu_type`             VARCHAR(32)   NOT NULL COMMENT '所属设备分档菜单编码（PROD_EQP/IT_DESKTOP/IT_SERVER）',
  `parent_id`             BIGINT        NOT NULL DEFAULT 0 COMMENT '主设备ID（0表示主设备/总体设备；>0表示隶属的主设备ID）',
  `relation_role`         VARCHAR(20)   NOT NULL DEFAULT 'MAIN' COMMENT '层级角色（MAIN-主设备, AUX-辅设备, SUB-子设备）',
  `sort_order`            INT           NOT NULL DEFAULT 0 COMMENT '子/辅设备排序号',
  `running_status`        VARCHAR(20)   NOT NULL DEFAULT 'RUNNING' COMMENT '运行状态（RUNNING/STANDBY/REPAIR/SCRAPPED）',
  `install_date`          DATE          DEFAULT NULL COMMENT '投产/启用日期',
  `ext_json`              JSON          DEFAULT NULL COMMENT '通用动态扩展属性槽位',
  `remark`                VARCHAR(500)  DEFAULT NULL COMMENT '工程/管理备注',
  `update_by_name`        VARCHAR(64)   DEFAULT '' COMMENT '更新人姓名快照',
  `create_by`             VARCHAR(64)   DEFAULT '' COMMENT '创建者',
  `create_time`           DATETIME      DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by`             VARCHAR(64)   DEFAULT '' COMMENT '更新者',
  `update_time`           DATETIME      DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `del_flag`              CHAR(1)       NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_device_code` (`device_code`),
  KEY `idx_asset_id` (`asset_id`),
  KEY `idx_menu_parent` (`menu_type`, `parent_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='设备管理主表（支持分菜单与主子/主辅层级）';

CREATE TABLE IF NOT EXISTS `eqp_detail_production` (
  `device_id`             BIGINT        NOT NULL COMMENT '关联设备ID（主键即外键，1:1）',
  `phase_type`            VARCHAR(20)   DEFAULT NULL COMMENT '电流相数（如 单相、三相）',
  `voltage_v`             VARCHAR(32)   DEFAULT NULL COMMENT '电压 V（如 220V、380V）',
  `current_a`             VARCHAR(32)   DEFAULT NULL COMMENT '电流 A',
  `power_hp`              VARCHAR(32)   DEFAULT NULL COMMENT '功率 HP / kW',
  `air_pressure`          VARCHAR(32)   DEFAULT NULL COMMENT '额定气压（MPa）',
  `production_line`       VARCHAR(64)   DEFAULT NULL COMMENT '所属产线/工位（如 流水线-01）',
  `inspection_cycle_days` INT           DEFAULT 30 COMMENT '点检保养周期（天）',
  `safety_level`          VARCHAR(20)   DEFAULT NULL COMMENT '安全/特种设备等级',
  PRIMARY KEY (`device_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='生产设备专业技术明细表';

CREATE TABLE IF NOT EXISTS `eqp_detail_it` (
  `device_id`             BIGINT        NOT NULL COMMENT '关联设备ID（主键即外键，1:1）',
  `cpu_model`             VARCHAR(64)   DEFAULT NULL COMMENT 'CPU 型号',
  `ram_spec`              VARCHAR(32)   DEFAULT NULL COMMENT '内存规格（如 16GB DDR4）',
  `disk_spec`             VARCHAR(64)   DEFAULT NULL COMMENT '硬盘规格（如 512GB NVMe SSD）',
  `os_version`            VARCHAR(64)   DEFAULT NULL COMMENT '操作系统版本',
  `ip_address`            VARCHAR(45)   DEFAULT NULL COMMENT 'IP 地址',
  `mac_address`           VARCHAR(32)   DEFAULT NULL COMMENT 'MAC 地址',
  `monitor_info`          VARCHAR(128)  DEFAULT NULL COMMENT '配套显示器型号/序列号',
  `domain_user`           VARCHAR(64)   DEFAULT NULL COMMENT '实际使用人/域账号',
  PRIMARY KEY (`device_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='台式电脑及信息设备专业明细表';

CREATE TABLE IF NOT EXISTS `eqp_menu_asset_mapping` (
  `id`                    BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `menu_type`             VARCHAR(32)   NOT NULL COMMENT '设备菜单编码（如 PROD_EQP, IT_DESKTOP）',
  `menu_name`             VARCHAR(64)   NOT NULL COMMENT '设备菜单名称（如 生产设备, 台式电脑）',
  `asset_category_codes`  VARCHAR(128)  NOT NULL COMMENT '允许引入的资产类别代码集合（逗号分隔；前缀匹配，! 开头为排除项，如 B,!B0101）',
  `detail_table_type`     VARCHAR(32)   NOT NULL COMMENT '扩展明细策略（PRODUCTION, IT, GENERIC_JSON）',
  `code_rule_prefix`      VARCHAR(20)   DEFAULT NULL COMMENT '设备编号前缀（为空则直接沿用财产编号）',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_menu_type` (`menu_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='设备分档菜单与资产分类映射配置表';

-- 初始化菜单映射：生产设备纳入 B 门类，但排除计算机与视频监控子树
INSERT INTO `eqp_menu_asset_mapping` (`menu_type`, `menu_name`, `asset_category_codes`, `detail_table_type`, `code_rule_prefix`)
SELECT 'PROD_EQP', '生产设备管理', 'B,!B010101,!B010102,!B010103,!B010104,!B010105,!B070103', 'PRODUCTION', NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `eqp_menu_asset_mapping` WHERE `menu_type` = 'PROD_EQP');

INSERT INTO `eqp_menu_asset_mapping` (`menu_type`, `menu_name`, `asset_category_codes`, `detail_table_type`, `code_rule_prefix`)
SELECT 'IT_DESKTOP', '台式电脑管理', 'B010102', 'IT', 'PC-'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `eqp_menu_asset_mapping` WHERE `menu_type` = 'IT_DESKTOP');

INSERT INTO `eqp_menu_asset_mapping` (`menu_type`, `menu_name`, `asset_category_codes`, `detail_table_type`, `code_rule_prefix`)
SELECT 'IT_SERVER', '信息网络设备', 'B010101,B010104,B010105,B070103', 'IT', 'SRV-'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `eqp_menu_asset_mapping` WHERE `menu_type` = 'IT_SERVER');

-- -----------------------------------------------------------------------------
-- 3. 字典初始化
-- -----------------------------------------------------------------------------

INSERT INTO `sys_dict_type` (`dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `remark`)
SELECT '资产税别', 'erp_asset_tax_type', '0', 'admin', NOW(), '财产设备管制卡-税别'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_asset_tax_type');

INSERT INTO `sys_dict_type` (`dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `remark`)
SELECT '设备运行状态', 'eqp_running_status', '0', 'admin', NOW(), '设备一体化-运行状态'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'eqp_running_status');

INSERT INTO `sys_dict_type` (`dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `remark`)
SELECT '主子设备角色', 'eqp_relation_role', '0', 'admin', NOW(), '设备一体化-主子/主辅角色'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'eqp_relation_role');

INSERT INTO `sys_dict_data` (`dict_sort`, `dict_label`, `dict_value`, `dict_type`, `is_default`, `status`, `create_by`, `create_time`)
SELECT 1, '内购', 'DOMESTIC', 'erp_asset_tax_type', 'Y', '0', 'admin', NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_asset_tax_type' AND `dict_value` = 'DOMESTIC');

INSERT INTO `sys_dict_data` (`dict_sort`, `dict_label`, `dict_value`, `dict_type`, `is_default`, `status`, `create_by`, `create_time`)
SELECT 2, '进口免税', 'IMPORT_FREE', 'erp_asset_tax_type', 'N', '0', 'admin', NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_asset_tax_type' AND `dict_value` = 'IMPORT_FREE');

INSERT INTO `sys_dict_data` (`dict_sort`, `dict_label`, `dict_value`, `dict_type`, `is_default`, `status`, `create_by`, `create_time`)
SELECT 3, '进口应税', 'IMPORT_TAXED', 'erp_asset_tax_type', 'N', '0', 'admin', NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_asset_tax_type' AND `dict_value` = 'IMPORT_TAXED');

INSERT INTO `sys_dict_data` (`dict_sort`, `dict_label`, `dict_value`, `dict_type`, `is_default`, `status`, `create_by`, `create_time`)
SELECT 1, '运行中', 'RUNNING', 'eqp_running_status', 'Y', '0', 'admin', NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'eqp_running_status' AND `dict_value` = 'RUNNING');

INSERT INTO `sys_dict_data` (`dict_sort`, `dict_label`, `dict_value`, `dict_type`, `is_default`, `status`, `create_by`, `create_time`)
SELECT 2, '待机闲置', 'STANDBY', 'eqp_running_status', 'N', '0', 'admin', NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'eqp_running_status' AND `dict_value` = 'STANDBY');

INSERT INTO `sys_dict_data` (`dict_sort`, `dict_label`, `dict_value`, `dict_type`, `is_default`, `status`, `create_by`, `create_time`)
SELECT 3, '维修中', 'REPAIR', 'eqp_running_status', 'N', '0', 'admin', NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'eqp_running_status' AND `dict_value` = 'REPAIR');

INSERT INTO `sys_dict_data` (`dict_sort`, `dict_label`, `dict_value`, `dict_type`, `is_default`, `status`, `create_by`, `create_time`)
SELECT 4, '已报废', 'SCRAPPED', 'eqp_running_status', 'N', '0', 'admin', NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'eqp_running_status' AND `dict_value` = 'SCRAPPED');

INSERT INTO `sys_dict_data` (`dict_sort`, `dict_label`, `dict_value`, `dict_type`, `is_default`, `status`, `create_by`, `create_time`)
SELECT 1, '主设备', 'MAIN', 'eqp_relation_role', 'Y', '0', 'admin', NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'eqp_relation_role' AND `dict_value` = 'MAIN');

INSERT INTO `sys_dict_data` (`dict_sort`, `dict_label`, `dict_value`, `dict_type`, `is_default`, `status`, `create_by`, `create_time`)
SELECT 2, '辅设备', 'AUX', 'eqp_relation_role', 'N', '0', 'admin', NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'eqp_relation_role' AND `dict_value` = 'AUX');

INSERT INTO `sys_dict_data` (`dict_sort`, `dict_label`, `dict_value`, `dict_type`, `is_default`, `status`, `create_by`, `create_time`)
SELECT 3, '子设备', 'SUB', 'eqp_relation_role', 'N', '0', 'admin', NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'eqp_relation_role' AND `dict_value` = 'SUB');

-- -----------------------------------------------------------------------------
-- 4. 菜单与按钮权限
-- -----------------------------------------------------------------------------

INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT '设备一体化', 0, 6, 'eqp', NULL, NULL, '', 1, 0, 'M', '0', '0', NULL, 'tool', 'admin', NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `parent_id` = 0 AND `path` = 'eqp');

SET @eqp_dir_id = (SELECT `menu_id` FROM `sys_menu` WHERE `parent_id` = 0 AND `path` = 'eqp' LIMIT 1);

INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT '生产设备管理', @eqp_dir_id, 1, 'prod', 'equipment/device/index', '{"menuType":"PROD_EQP"}', '', 1, 1, 'C', '0', '0', 'equipment:device:list', 'build', 'admin', NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `parent_id` = @eqp_dir_id AND `path` = 'prod');

INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT '台式电脑管理', @eqp_dir_id, 2, 'desktop', 'equipment/device/index', '{"menuType":"IT_DESKTOP"}', '', 1, 1, 'C', '0', '0', 'equipment:device:list', 'monitor', 'admin', NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `parent_id` = @eqp_dir_id AND `path` = 'desktop');

INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT '信息网络设备', @eqp_dir_id, 3, 'server', 'equipment/device/index', '{"menuType":"IT_SERVER"}', '', 1, 1, 'C', '0', '0', 'equipment:device:list', 'server', 'admin', NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `parent_id` = @eqp_dir_id AND `path` = 'server');

SET @eqp_prod_id = (SELECT `menu_id` FROM `sys_menu` WHERE `parent_id` = @eqp_dir_id AND `path` = 'prod' LIMIT 1);
SET @eqp_desktop_id = (SELECT `menu_id` FROM `sys_menu` WHERE `parent_id` = @eqp_dir_id AND `path` = 'desktop' LIMIT 1);
SET @eqp_server_id = (SELECT `menu_id` FROM `sys_menu` WHERE `parent_id` = @eqp_dir_id AND `path` = 'server' LIMIT 1);

INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT '设备查询', @eqp_prod_id, 1, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'equipment:device:query', '#', 'admin', NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `perms` = 'equipment:device:query' AND `parent_id` = @eqp_prod_id);

INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT '设备查询', @eqp_desktop_id, 1, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'equipment:device:query', '#', 'admin', NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `perms` = 'equipment:device:query' AND `parent_id` = @eqp_desktop_id);

INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT '设备查询', @eqp_server_id, 1, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'equipment:device:query', '#', 'admin', NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `perms` = 'equipment:device:query' AND `parent_id` = @eqp_server_id);

INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT '从资产引入', @eqp_prod_id, 2, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'equipment:device:import', '#', 'admin', NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `perms` = 'equipment:device:import' AND `parent_id` = @eqp_prod_id);

INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT '从资产引入', @eqp_desktop_id, 2, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'equipment:device:import', '#', 'admin', NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `perms` = 'equipment:device:import' AND `parent_id` = @eqp_desktop_id);

INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT '从资产引入', @eqp_server_id, 2, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'equipment:device:import', '#', 'admin', NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `perms` = 'equipment:device:import' AND `parent_id` = @eqp_server_id);

INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT '设备编辑', @eqp_prod_id, 3, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'equipment:device:edit', '#', 'admin', NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `perms` = 'equipment:device:edit' AND `parent_id` = @eqp_prod_id);

INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT '设备编辑', @eqp_desktop_id, 3, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'equipment:device:edit', '#', 'admin', NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `perms` = 'equipment:device:edit' AND `parent_id` = @eqp_desktop_id);

INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT '设备编辑', @eqp_server_id, 3, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'equipment:device:edit', '#', 'admin', NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `perms` = 'equipment:device:edit' AND `parent_id` = @eqp_server_id);

INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT '主子绑定', @eqp_prod_id, 4, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'equipment:device:bind', '#', 'admin', NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `perms` = 'equipment:device:bind' AND `parent_id` = @eqp_prod_id);

INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT '主子绑定', @eqp_desktop_id, 4, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'equipment:device:bind', '#', 'admin', NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `perms` = 'equipment:device:bind' AND `parent_id` = @eqp_desktop_id);

INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT '主子绑定', @eqp_server_id, 4, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'equipment:device:bind', '#', 'admin', NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `perms` = 'equipment:device:bind' AND `parent_id` = @eqp_server_id);

INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT '新建附属子设备', @eqp_prod_id, 5, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'equipment:device:attach', '#', 'admin', NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `perms` = 'equipment:device:attach' AND `parent_id` = @eqp_prod_id);

INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT '新建附属子设备', @eqp_desktop_id, 5, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'equipment:device:attach', '#', 'admin', NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `perms` = 'equipment:device:attach' AND `parent_id` = @eqp_desktop_id);

INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT '新建附属子设备', @eqp_server_id, 5, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'equipment:device:attach', '#', 'admin', NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `perms` = 'equipment:device:attach' AND `parent_id` = @eqp_server_id);

INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT '设备删除', @eqp_prod_id, 6, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'equipment:device:remove', '#', 'admin', NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `perms` = 'equipment:device:remove' AND `parent_id` = @eqp_prod_id);

INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT '设备删除', @eqp_desktop_id, 6, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'equipment:device:remove', '#', 'admin', NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `perms` = 'equipment:device:remove' AND `parent_id` = @eqp_desktop_id);

INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT '设备删除', @eqp_server_id, 6, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'equipment:device:remove', '#', 'admin', NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `perms` = 'equipment:device:remove' AND `parent_id` = @eqp_server_id);
