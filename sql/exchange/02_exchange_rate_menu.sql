-- =====================================================
-- ERP 汇率管理模块 V1.0 —— 菜单与权限
-- 挂载位置：基础数据（sys_menu.path='md'，parent_id=0）
-- 幂等：按 parent_id + path / perms 去重，可重复执行
-- =====================================================

SET @md_dir_id = (SELECT `menu_id` FROM `sys_menu` WHERE `parent_id` = 0 AND `path` = 'md' LIMIT 1);

-- 1. 币种档案
INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT '币种档案', @md_dir_id, 10, 'currency', 'md/exchangeRate/currency/index', NULL, '', 1, 0, 'C', '0', '0', 'md:currency:list', 'money', 'admin', NOW()
FROM DUAL WHERE @md_dir_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `parent_id` = @md_dir_id AND `path` = 'currency');

-- 2. 汇率档案
INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT '汇率档案', @md_dir_id, 11, 'rate', 'md/exchangeRate/archive/index', NULL, '', 1, 0, 'C', '0', '0', 'md:exchangeRate:list', 'chart', 'admin', NOW()
FROM DUAL WHERE @md_dir_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `parent_id` = @md_dir_id AND `path` = 'rate');

-- 3. 汇率同步记录
INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT '汇率同步', @md_dir_id, 12, 'sync', 'md/exchangeRate/sync/index', NULL, '', 1, 0, 'C', '0', '0', 'md:exchangeRate:syncLog', 'log', 'admin', NOW()
FROM DUAL WHERE @md_dir_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `parent_id` = @md_dir_id AND `path` = 'sync');

-- 4. 人民币换算
INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT '人民币换算', @md_dir_id, 13, 'convert', 'md/exchangeRate/convert/index', NULL, '', 1, 0, 'C', '0', '0', 'md:exchangeRate:convert', 'component', 'admin', NOW()
FROM DUAL WHERE @md_dir_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `parent_id` = @md_dir_id AND `path` = 'convert');

SET @currency_menu_id = (SELECT `menu_id` FROM `sys_menu` WHERE `parent_id` = @md_dir_id AND `path` = 'currency' LIMIT 1);
SET @rate_menu_id     = (SELECT `menu_id` FROM `sys_menu` WHERE `parent_id` = @md_dir_id AND `path` = 'rate' LIMIT 1);
SET @sync_menu_id     = (SELECT `menu_id` FROM `sys_menu` WHERE `parent_id` = @md_dir_id AND `path` = 'sync' LIMIT 1);

-- 按钮：币种查询 / 币种编辑
INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT '币种查询', @currency_menu_id, 1, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'md:currency:query', '#', 'admin', NOW()
FROM DUAL WHERE @currency_menu_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `parent_id` = @currency_menu_id AND `perms` = 'md:currency:query');

INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT '币种编辑', @currency_menu_id, 2, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'md:currency:edit', '#', 'admin', NOW()
FROM DUAL WHERE @currency_menu_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `parent_id` = @currency_menu_id AND `perms` = 'md:currency:edit');

-- 按钮：汇率查询
INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT '汇率查询', @rate_menu_id, 1, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'md:exchangeRate:query', '#', 'admin', NOW()
FROM DUAL WHERE @rate_menu_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `parent_id` = @rate_menu_id AND `perms` = 'md:exchangeRate:query');

-- 按钮：手动同步
INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT '手动同步', @sync_menu_id, 1, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'md:exchangeRate:sync', '#', 'admin', NOW()
FROM DUAL WHERE @sync_menu_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `parent_id` = @sync_menu_id AND `perms` = 'md:exchangeRate:sync');
