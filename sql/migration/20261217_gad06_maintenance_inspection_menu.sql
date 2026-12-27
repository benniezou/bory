-- ============================================================
-- GAD-06 宿舍管理 批次6C：宿舍维修 / 维修材料费用明细 / 宿舍检查计划 / 检查项目 /
--                         检查执行记录 / 检查结果明细 / 整改任务 菜单与权限种子
--   父目录：4653（行政管理）
--   页面（7）：宿舍维修管理 / 维修材料费用明细 / 宿舍检查计划 / 宿舍检查项目 /
--             宿舍检查执行记录 / 检查结果明细 / 整改任务
--   按钮（40）：与 DormMaintenancePermissions / DormMaintenanceLinePermissions /
--               DormInspectionPlanPermissions / DormInspectionItemPermissions /
--               DormInspectionPermissions / DormInspectionResultPermissions /
--               DormRectificationPermissions 常量一一对应
--               （合计 47 个权限码，含页面 list 权限）
--     * 宿舍维修管理：6500-6508（maintenance:list 为页面权限；query/add/edit/assign/start/complete/verify/cancel）
--     * 维修材料费用明细：6510-6514（maintenance-line:list 为页面权限；query/add/edit/delete）
--     * 宿舍检查计划：6520-6524（inspection-plan:list 为页面权限；query/add/edit/status）
--     * 宿舍检查项目：6530-6535（inspection-item:list 为页面权限；query/add/edit/delete/status）
--     * 宿舍检查执行记录：6540-6546（inspection:list 为页面权限；query/add/edit/complete/verify/cancel）
--     * 检查结果明细：6550-6554（inspection-result:list 为页面权限；query/add/edit/delete）
--     * 整改任务：6560-6569（rectification:list 为页面权限；query/add/edit/start/mark-overdue/resume/complete/verify/cancel）
--   菜单 ID 段：6500-6569（区块 6500-6599）
--   页面 order_num：140-146（顺序承接批次6B）
--
-- 幂等：按 menu_id 与 perms 双键 NOT EXISTS 守卫，可重复执行。
-- 回滚：
--   DELETE FROM sys_role_menu WHERE menu_id BETWEEN 6500 AND 6599;
--   DELETE FROM sys_menu WHERE menu_id BETWEEN 6500 AND 6599;
-- ============================================================

SET NAMES utf8mb4;

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, 4653, x.order_num, x.path, x.component, '', '',
       1, 0, 'C', '0', '0', x.perms, '#', 'admin', NOW(), x.remark
FROM (
    SELECT 6500 AS menu_id, '宿舍维修管理' AS menu_name, 140 AS order_num,
           'dorm-maintenance' AS path, 'gad/dorm/maintenance/maintenance/index' AS component,
           'gad:dorm:maintenance:list' AS perms, 'GAD-06.16 宿舍维修管理' AS remark
    UNION ALL SELECT 6510, '维修材料费用明细', 141, 'dorm-maintenance-line',
           'gad/dorm/maintenance/line/index',
           'gad:dorm:maintenance-line:list', 'GAD-06.17 宿舍维修材料费用明细'
    UNION ALL SELECT 6520, '宿舍检查计划', 142, 'dorm-inspection-plan',
           'gad/dorm/inspection/plan/index',
           'gad:dorm:inspection-plan:list', 'GAD-06.18 宿舍检查计划'
    UNION ALL SELECT 6530, '宿舍检查项目', 143, 'dorm-inspection-item',
           'gad/dorm/inspection/item/index',
           'gad:dorm:inspection-item:list', 'GAD-06.19 宿舍检查项目'
    UNION ALL SELECT 6540, '宿舍检查执行记录', 144, 'dorm-inspection',
           'gad/dorm/inspection/inspection/index',
           'gad:dorm:inspection:list', 'GAD-06.20 宿舍检查执行记录'
    UNION ALL SELECT 6550, '检查结果明细', 145, 'dorm-inspection-result',
           'gad/dorm/inspection/result/index',
           'gad:dorm:inspection-result:list', 'GAD-06.21 宿舍检查结果明细'
    UNION ALL SELECT 6560, '整改任务', 146, 'dorm-rectification',
           'gad/dorm/inspection/rectification/index',
           'gad:dorm:rectification:list', 'GAD-06.22 宿舍整改任务'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, x.parent_id, x.order_num, '', NULL, NULL, '',
       1, 0, 'F', '0', '0', x.perms, '#', 'admin', NOW(), 'GAD-06 宿舍管理'
FROM (
    SELECT 6501 AS menu_id, '宿舍维修查询' AS menu_name, 6500 AS parent_id, 1 AS order_num, 'gad:dorm:maintenance:query' AS perms
    UNION ALL SELECT 6502, '宿舍维修新增', 6500, 2, 'gad:dorm:maintenance:add'
    UNION ALL SELECT 6503, '宿舍维修修改', 6500, 3, 'gad:dorm:maintenance:edit'
    UNION ALL SELECT 6504, '宿舍维修指派', 6500, 4, 'gad:dorm:maintenance:assign'
    UNION ALL SELECT 6505, '宿舍维修开始', 6500, 5, 'gad:dorm:maintenance:start'
    UNION ALL SELECT 6506, '宿舍维修完成', 6500, 6, 'gad:dorm:maintenance:complete'
    UNION ALL SELECT 6507, '宿舍维修验收', 6500, 7, 'gad:dorm:maintenance:verify'
    UNION ALL SELECT 6508, '宿舍维修取消', 6500, 8, 'gad:dorm:maintenance:cancel'
    UNION ALL SELECT 6511, '维修费用明细查询', 6510, 1, 'gad:dorm:maintenance-line:query'
    UNION ALL SELECT 6512, '维修费用明细新增', 6510, 2, 'gad:dorm:maintenance-line:add'
    UNION ALL SELECT 6513, '维修费用明细修改', 6510, 3, 'gad:dorm:maintenance-line:edit'
    UNION ALL SELECT 6514, '维修费用明细删除', 6510, 4, 'gad:dorm:maintenance-line:delete'
    UNION ALL SELECT 6521, '宿舍检查计划查询', 6520, 1, 'gad:dorm:inspection-plan:query'
    UNION ALL SELECT 6522, '宿舍检查计划新增', 6520, 2, 'gad:dorm:inspection-plan:add'
    UNION ALL SELECT 6523, '宿舍检查计划修改', 6520, 3, 'gad:dorm:inspection-plan:edit'
    UNION ALL SELECT 6524, '宿舍检查计划状态变更', 6520, 4, 'gad:dorm:inspection-plan:status'
    UNION ALL SELECT 6531, '宿舍检查项目查询', 6530, 1, 'gad:dorm:inspection-item:query'
    UNION ALL SELECT 6532, '宿舍检查项目新增', 6530, 2, 'gad:dorm:inspection-item:add'
    UNION ALL SELECT 6533, '宿舍检查项目修改', 6530, 3, 'gad:dorm:inspection-item:edit'
    UNION ALL SELECT 6534, '宿舍检查项目删除', 6530, 4, 'gad:dorm:inspection-item:delete'
    UNION ALL SELECT 6535, '宿舍检查项目状态变更', 6530, 5, 'gad:dorm:inspection-item:status'
    UNION ALL SELECT 6541, '宿舍检查记录查询', 6540, 1, 'gad:dorm:inspection:query'
    UNION ALL SELECT 6542, '宿舍检查记录新增', 6540, 2, 'gad:dorm:inspection:add'
    UNION ALL SELECT 6543, '宿舍检查记录修改', 6540, 3, 'gad:dorm:inspection:edit'
    UNION ALL SELECT 6544, '宿舍检查完成', 6540, 4, 'gad:dorm:inspection:complete'
    UNION ALL SELECT 6545, '宿舍检查复核', 6540, 5, 'gad:dorm:inspection:verify'
    UNION ALL SELECT 6546, '宿舍检查取消', 6540, 6, 'gad:dorm:inspection:cancel'
    UNION ALL SELECT 6551, '检查结果明细查询', 6550, 1, 'gad:dorm:inspection-result:query'
    UNION ALL SELECT 6552, '检查结果明细新增', 6550, 2, 'gad:dorm:inspection-result:add'
    UNION ALL SELECT 6553, '检查结果明细修改', 6550, 3, 'gad:dorm:inspection-result:edit'
    UNION ALL SELECT 6554, '检查结果明细删除', 6550, 4, 'gad:dorm:inspection-result:delete'
    UNION ALL SELECT 6561, '整改任务查询', 6560, 1, 'gad:dorm:rectification:query'
    UNION ALL SELECT 6562, '整改任务新增', 6560, 2, 'gad:dorm:rectification:add'
    UNION ALL SELECT 6563, '整改任务修改', 6560, 3, 'gad:dorm:rectification:edit'
    UNION ALL SELECT 6564, '整改任务开始处理', 6560, 4, 'gad:dorm:rectification:start'
    UNION ALL SELECT 6565, '整改任务标记逾期', 6560, 5, 'gad:dorm:rectification:mark-overdue'
    UNION ALL SELECT 6566, '整改任务恢复处理', 6560, 6, 'gad:dorm:rectification:resume'
    UNION ALL SELECT 6567, '整改任务完成', 6560, 7, 'gad:dorm:rectification:complete'
    UNION ALL SELECT 6568, '整改任务验收', 6560, 8, 'gad:dorm:rectification:verify'
    UNION ALL SELECT 6569, '整改任务取消', 6560, 9, 'gad:dorm:rectification:cancel'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.menu_id BETWEEN 6500 AND 6599
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm
                   WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);

SELECT (SELECT COUNT(*) FROM sys_menu WHERE menu_id BETWEEN 6500 AND 6599) AS menus_added,
       (SELECT COUNT(*) FROM sys_role_menu WHERE role_id = 1 AND menu_id BETWEEN 6500 AND 6599) AS grants_added;
