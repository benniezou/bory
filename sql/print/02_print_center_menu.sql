-- =====================================================
-- ERP 打印中心 V1.0 —— 菜单与权限
-- 挂载位置：一级目录「打印中心」（parent_id=0，path='print'）
-- 幂等：按 parent_id + path / perms 去重，可重复执行
-- =====================================================

-- 1. 一级目录
INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT '打印中心', 0, 17, 'print', NULL, NULL, '', 1, 0, 'M', '0', '0', NULL, 'print', 'admin', NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `parent_id` = 0 AND `path` = 'print');

SET @print_dir_id = (SELECT `menu_id` FROM `sys_menu` WHERE `parent_id` = 0 AND `path` = 'print' LIMIT 1);

-- 2. 菜单
INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT '模板管理', @print_dir_id, 1, 'template', 'print/template/index', NULL, 'PrintTemplate', 1, 0, 'C', '0', '0', 'print:template:list', 'form', 'admin', NOW()
FROM DUAL WHERE @print_dir_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `parent_id` = @print_dir_id AND `path` = 'template');

INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT '打印任务', @print_dir_id, 2, 'job', 'print/job/index', NULL, 'PrintJob', 1, 0, 'C', '0', '0', 'print:job:list', 'job', 'admin', NOW()
FROM DUAL WHERE @print_dir_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `parent_id` = @print_dir_id AND `path` = 'job');

INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT '打印机管理', @print_dir_id, 3, 'printer', 'print/printer/index', NULL, 'PrintPrinter', 1, 0, 'C', '0', '0', 'print:printer:list', 'component', 'admin', NOW()
FROM DUAL WHERE @print_dir_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `parent_id` = @print_dir_id AND `path` = 'printer');

SET @template_menu_id = (SELECT `menu_id` FROM `sys_menu` WHERE `parent_id` = @print_dir_id AND `path` = 'template' LIMIT 1);
SET @job_menu_id      = (SELECT `menu_id` FROM `sys_menu` WHERE `parent_id` = @print_dir_id AND `path` = 'job' LIMIT 1);
SET @printer_menu_id  = (SELECT `menu_id` FROM `sys_menu` WHERE `parent_id` = @print_dir_id AND `path` = 'printer' LIMIT 1);

-- 3. 按钮：模板管理
INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT '模板查询', @template_menu_id, 1, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'print:template:query', '#', 'admin', NOW()
FROM DUAL WHERE @template_menu_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `parent_id` = @template_menu_id AND `perms` = 'print:template:query');

INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT '模板新增', @template_menu_id, 2, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'print:template:add', '#', 'admin', NOW()
FROM DUAL WHERE @template_menu_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `parent_id` = @template_menu_id AND `perms` = 'print:template:add');

INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT '模板编辑', @template_menu_id, 3, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'print:template:edit', '#', 'admin', NOW()
FROM DUAL WHERE @template_menu_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `parent_id` = @template_menu_id AND `perms` = 'print:template:edit');

INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT '模板删除', @template_menu_id, 4, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'print:template:remove', '#', 'admin', NOW()
FROM DUAL WHERE @template_menu_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `parent_id` = @template_menu_id AND `perms` = 'print:template:remove');

INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT '模板批准', @template_menu_id, 5, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'print:template:approve', '#', 'admin', NOW()
FROM DUAL WHERE @template_menu_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `parent_id` = @template_menu_id AND `perms` = 'print:template:approve');

-- 4. 按钮：打印任务
INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT '任务查询', @job_menu_id, 1, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'print:job:query', '#', 'admin', NOW()
FROM DUAL WHERE @job_menu_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `parent_id` = @job_menu_id AND `perms` = 'print:job:query');

INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT '任务新增', @job_menu_id, 2, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'print:job:add', '#', 'admin', NOW()
FROM DUAL WHERE @job_menu_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `parent_id` = @job_menu_id AND `perms` = 'print:job:add');

INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT '任务取消', @job_menu_id, 3, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'print:job:cancel', '#', 'admin', NOW()
FROM DUAL WHERE @job_menu_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `parent_id` = @job_menu_id AND `perms` = 'print:job:cancel');

INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT '结果上报', @job_menu_id, 4, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'print:job:report', '#', 'admin', NOW()
FROM DUAL WHERE @job_menu_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `parent_id` = @job_menu_id AND `perms` = 'print:job:report');

INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT '任务重打', @job_menu_id, 5, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'print:job:reprint', '#', 'admin', NOW()
FROM DUAL WHERE @job_menu_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `parent_id` = @job_menu_id AND `perms` = 'print:job:reprint');

-- 5. 按钮：打印机管理
INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT '打印机查询', @printer_menu_id, 1, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'print:printer:query', '#', 'admin', NOW()
FROM DUAL WHERE @printer_menu_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `parent_id` = @printer_menu_id AND `perms` = 'print:printer:query');

INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT '打印机新增', @printer_menu_id, 2, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'print:printer:add', '#', 'admin', NOW()
FROM DUAL WHERE @printer_menu_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `parent_id` = @printer_menu_id AND `perms` = 'print:printer:add');

INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT '打印机编辑', @printer_menu_id, 3, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'print:printer:edit', '#', 'admin', NOW()
FROM DUAL WHERE @printer_menu_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `parent_id` = @printer_menu_id AND `perms` = 'print:printer:edit');

INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT '打印机删除', @printer_menu_id, 4, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'print:printer:remove', '#', 'admin', NOW()
FROM DUAL WHERE @printer_menu_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `parent_id` = @printer_menu_id AND `perms` = 'print:printer:remove');

-- 6. 按钮：打印任务的 PDF 渲染与下载（渲染引擎接入）
INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT 'PDF生成', @job_menu_id, 6, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'print:job:render', '#', 'admin', NOW()
FROM DUAL WHERE @job_menu_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `parent_id` = @job_menu_id AND `perms` = 'print:job:render');

INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT 'PDF下载', @job_menu_id, 7, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'print:job:download', '#', 'admin', NOW()
FROM DUAL WHERE @job_menu_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `parent_id` = @job_menu_id AND `perms` = 'print:job:download');
