-- 20261228_esop_fe0708_menus.sql（sql/migration，FE-07/FE-08 菜单种子，追加式新建，不改任何既有 SQL）
-- BORY-ESOP FE-07 历史追溯与版本回放 + FE-08 统计分析与管理看板：两页面菜单 + 按钮权限。
-- 父目录「ESOP现场管理」由 20261228_esop_v1_seed.sql 建立（path=mes-esop，type=M，parent_id=0）；
-- 本文件仅在目录存在时挂载，幂等可重放（NOT EXISTS 守卫），菜单 ID 自增不占固定号段（惯例同 v1_seed）。
--
-- 路由对应（后端动态下发，前端不改 router）：
--   /mes-esop/replay     → mes/esop/replay/index      （FE-07 七页面 tab 收敛）
--   /mes-esop/dashboard  → mes/esop/dashboard/index   （FE-08 四层分析看板）
--
-- 权限设计说明：
--   页面可见权限为新增 mes:esop:replay:view / mes:esop:dashboard:view；
--   只读数据接口同时接受 v1_seed 既有权限（mes:esop:execution:list / match:replay / match:history /
--   match:test / exception:list / sop:standard:query / sop:standard:version 等）与 FE-07 聚合别名
--   mes:esop:replay:query（视图 B 重算 /match/test 同时接受 mes:esop:replay:simulate）；
--   本文件不重复种既有 perms（NOT EXISTS 亦会跳过）。
--   按钮权限新增：
--     mes:esop:replay:query     追溯查询（13 条件列表 + 六 Tab 详情入口）
--     mes:esop:replay:simulate  视图 B 近似重算（诊断专用；审计一律以视图 A 为准，K02/FE-G59）
--     mes:esop:replay:export    只读导出（导出件须含水印与审计留痕，FE-G66；后端导出端点未建，UI 占位）
--     mes:esop:dashboard:query  看板取数（服务端分页 total 计数；兼容 execution/list、match/history、exception/list 的只读计数别名）
--     mes:esop:dashboard:export 看板导出（同上占位纪律）
--   追溯数据范围权限（组织/工位/专业范围，FE-G68/G79）留待裁定后另文件追加。
--
-- 回滚（仅本文件新增行；执行前人工确认）：
--   DELETE FROM sys_menu WHERE perms IN ('mes:esop:replay:query','mes:esop:replay:simulate','mes:esop:replay:export',
--         'mes:esop:dashboard:query','mes:esop:dashboard:export','mes:esop:replay:view','mes:esop:dashboard:view');
-- 执行后：deploy/scripts/register-migration.sh sql/migration/20261228_esop_fe0708_menus.sql "ESOP FE-07/08 菜单与按钮权限种子"

-- ============ 1) 页面菜单：ESOP 历史追溯与版本回放（FE-07） ============
SET @esop_dir := (SELECT menu_id FROM `sys_menu` WHERE `menu_name` = 'ESOP现场管理' AND `menu_type` = 'M' AND `parent_id` = 0 LIMIT 1);

INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT 'ESOP历史追溯', @esop_dir, 5, 'replay', 'mes/esop/replay/index', NULL, '', 1, 0, 'C', '0', '0', 'mes:esop:replay:view', 'time', 'admin', NOW()
FROM DUAL
WHERE @esop_dir IS NOT NULL AND NOT EXISTS (SELECT 1 FROM `sys_menu` m WHERE m.`perms` = 'mes:esop:replay:view');

SET @esop_replay_menu := (SELECT menu_id FROM `sys_menu` WHERE `perms` = 'mes:esop:replay:view' LIMIT 1);

INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT x.menu_name, @esop_replay_menu, x.order_num, '', NULL, NULL, '', 1, 0, 'F', '0', '0', x.perms, '#', 'admin', NOW()
FROM (
    SELECT '追溯查询' AS menu_name, 1 AS order_num, 'mes:esop:replay:query' AS perms
    UNION ALL SELECT '视图B近似重算（诊断）', 2, 'mes:esop:replay:simulate'
    UNION ALL SELECT '只读导出（水印+留痕）', 3, 'mes:esop:replay:export'
) x
WHERE @esop_replay_menu IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` m WHERE m.`perms` = x.perms);

-- ============ 2) 页面菜单：ESOP 统计分析与管理看板（FE-08） ============
INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT 'ESOP统计看板', @esop_dir, 6, 'dashboard', 'mes/esop/dashboard/index', NULL, '', 1, 0, 'C', '0', '0', 'mes:esop:dashboard:view', 'chart', 'admin', NOW()
FROM DUAL
WHERE @esop_dir IS NOT NULL AND NOT EXISTS (SELECT 1 FROM `sys_menu` m WHERE m.`perms` = 'mes:esop:dashboard:view');

SET @esop_dash_menu := (SELECT menu_id FROM `sys_menu` WHERE `perms` = 'mes:esop:dashboard:view' LIMIT 1);

INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT x.menu_name, @esop_dash_menu, x.order_num, '', NULL, NULL, '', 1, 0, 'F', '0', '0', x.perms, '#', 'admin', NOW()
FROM (
    SELECT '看板取数' AS menu_name, 1 AS order_num, 'mes:esop:dashboard:query' AS perms
    UNION ALL SELECT '看板导出（占位纪律同 FE-07）', 2, 'mes:esop:dashboard:export'
) x
WHERE @esop_dash_menu IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` m WHERE m.`perms` = x.perms);
