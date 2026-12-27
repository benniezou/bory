-- ============================================================
-- GAD-08 车辆管理 批次3C：成本 / 安全 / 业务历史 菜单与权限种子
--   父目录：4653（车辆管理）
--   页面（7）：车辆维修保养 / 车辆费用 / 车辆违章 / 车辆事故 / 车辆异常 / 叉车运行 / 车辆业务历史
--   按钮（41）：与 VehicleMaintenancePermissions / VehicleExpensePermissions / VehicleViolationPermissions /
--               VehicleAccidentPermissions / VehicleExceptionPermissions / ForkliftOperationPermissions /
--               VehicleHistoryPermissions 常量一一对应（合计 48 个权限码，含页面 list 权限）
--     * 车辆维修保养：5450-5459（maintenance:list 为页面权限；
--       query/add/edit/line/confirm/start/finish/accept/cancel）
--     * 车辆费用：5460-5466（expense:list 为页面权限；query/add/edit/confirm/cancel/sync）
--     * 车辆违章：5470-5477（violation:list 为页面权限；
--       query/add/edit/handle/dispute/complete/cancel）
--     * 车辆事故：5480-5487（accident:list 为页面权限；
--       query/add/edit/investigate/process/resolve/close）
--     * 车辆异常：5490-5496（exception:list 为页面权限；
--       query/add/edit/process/resolve/close）
--     * 叉车运行：5500-5505（forklift:list 为页面权限；
--       query/add/complete/abnormal/cancel）
--     * 车辆业务历史：5510-5511（history:list 为页面权限；query）
--   菜单 ID 段：5450-5511
--
-- 幂等：按 menu_id 与 perms 双键 NOT EXISTS 守卫，可重复执行。
-- 回滚：
--   DELETE FROM sys_role_menu WHERE menu_id BETWEEN 5450 AND 5511;
--   DELETE FROM sys_menu WHERE menu_id BETWEEN 5450 AND 5511;
-- ============================================================

SET NAMES utf8mb4;

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, 4653, x.order_num, x.path, x.component, '', '',
       1, 0, 'C', '0', '0', x.perms, '#', 'admin', NOW(), x.remark
FROM (
    SELECT 5450 AS menu_id, '车辆维修保养' AS menu_name, 63 AS order_num,
           'vehicle-maintenance' AS path, 'gad/vehicle/maintenance/index' AS component,
           'gad:vehicle:maintenance:list' AS perms, 'GAD-08 车辆维修保养' AS remark
    UNION ALL SELECT 5460, '车辆费用', 64, 'vehicle-expense', 'gad/vehicle/expense/index',
           'gad:vehicle:expense:list', 'GAD-08 车辆费用'
    UNION ALL SELECT 5470, '车辆违章', 65, 'vehicle-violation', 'gad/vehicle/violation/index',
           'gad:vehicle:violation:list', 'GAD-08 车辆违章'
    UNION ALL SELECT 5480, '车辆事故', 66, 'vehicle-accident', 'gad/vehicle/accident/index',
           'gad:vehicle:accident:list', 'GAD-08 车辆事故'
    UNION ALL SELECT 5490, '车辆异常', 67, 'vehicle-exception', 'gad/vehicle/exception/index',
           'gad:vehicle:exception:list', 'GAD-08 车辆异常'
    UNION ALL SELECT 5500, '叉车运行', 68, 'forklift-operation', 'gad/vehicle/forklift/index',
           'gad:vehicle:forklift:list', 'GAD-08 叉车运行'
    UNION ALL SELECT 5510, '车辆业务历史', 69, 'vehicle-history', 'gad/vehicle/history/index',
           'gad:vehicle:history:list', 'GAD-08 车辆业务历史'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, x.parent_id, x.order_num, '', NULL, NULL, '',
       1, 0, 'F', '0', '0', x.perms, '#', 'admin', NOW(), 'GAD-08 车辆管理'
FROM (
    SELECT 5451 AS menu_id, '维修查询' AS menu_name, 5450 AS parent_id, 1 AS order_num, 'gad:vehicle:maintenance:query' AS perms
    UNION ALL SELECT 5452, '维修新增', 5450, 2, 'gad:vehicle:maintenance:add'
    UNION ALL SELECT 5453, '维修修改', 5450, 3, 'gad:vehicle:maintenance:edit'
    UNION ALL SELECT 5454, '维修明细维护', 5450, 4, 'gad:vehicle:maintenance:line'
    UNION ALL SELECT 5455, '维修确认', 5450, 5, 'gad:vehicle:maintenance:confirm'
    UNION ALL SELECT 5456, '维修开始', 5450, 6, 'gad:vehicle:maintenance:start'
    UNION ALL SELECT 5457, '维修完工', 5450, 7, 'gad:vehicle:maintenance:finish'
    UNION ALL SELECT 5458, '维修验收', 5450, 8, 'gad:vehicle:maintenance:accept'
    UNION ALL SELECT 5459, '维修取消', 5450, 9, 'gad:vehicle:maintenance:cancel'
    UNION ALL SELECT 5461, '费用查询', 5460, 1, 'gad:vehicle:expense:query'
    UNION ALL SELECT 5462, '费用新增', 5460, 2, 'gad:vehicle:expense:add'
    UNION ALL SELECT 5463, '费用修改', 5460, 3, 'gad:vehicle:expense:edit'
    UNION ALL SELECT 5464, '费用确认', 5460, 4, 'gad:vehicle:expense:confirm'
    UNION ALL SELECT 5465, '费用取消', 5460, 5, 'gad:vehicle:expense:cancel'
    UNION ALL SELECT 5466, '费用归集', 5460, 6, 'gad:vehicle:expense:sync'
    UNION ALL SELECT 5471, '违章查询', 5470, 1, 'gad:vehicle:violation:query'
    UNION ALL SELECT 5472, '违章新增', 5470, 2, 'gad:vehicle:violation:add'
    UNION ALL SELECT 5473, '违章修改', 5470, 3, 'gad:vehicle:violation:edit'
    UNION ALL SELECT 5474, '违章处理', 5470, 4, 'gad:vehicle:violation:handle'
    UNION ALL SELECT 5475, '违章申诉', 5470, 5, 'gad:vehicle:violation:dispute'
    UNION ALL SELECT 5476, '违章完成', 5470, 6, 'gad:vehicle:violation:complete'
    UNION ALL SELECT 5477, '违章取消', 5470, 7, 'gad:vehicle:violation:cancel'
    UNION ALL SELECT 5481, '事故查询', 5480, 1, 'gad:vehicle:accident:query'
    UNION ALL SELECT 5482, '事故新增', 5480, 2, 'gad:vehicle:accident:add'
    UNION ALL SELECT 5483, '事故修改', 5480, 3, 'gad:vehicle:accident:edit'
    UNION ALL SELECT 5484, '事故调查', 5480, 4, 'gad:vehicle:accident:investigate'
    UNION ALL SELECT 5485, '事故处理', 5480, 5, 'gad:vehicle:accident:process'
    UNION ALL SELECT 5486, '事故解决', 5480, 6, 'gad:vehicle:accident:resolve'
    UNION ALL SELECT 5487, '事故结案', 5480, 7, 'gad:vehicle:accident:close'
    UNION ALL SELECT 5491, '异常查询', 5490, 1, 'gad:vehicle:exception:query'
    UNION ALL SELECT 5492, '异常新增', 5490, 2, 'gad:vehicle:exception:add'
    UNION ALL SELECT 5493, '异常修改', 5490, 3, 'gad:vehicle:exception:edit'
    UNION ALL SELECT 5494, '异常处理', 5490, 4, 'gad:vehicle:exception:process'
    UNION ALL SELECT 5495, '异常解决', 5490, 5, 'gad:vehicle:exception:resolve'
    UNION ALL SELECT 5496, '异常关闭', 5490, 6, 'gad:vehicle:exception:close'
    UNION ALL SELECT 5501, '叉车记录查询', 5500, 1, 'gad:vehicle:forklift:query'
    UNION ALL SELECT 5502, '叉车记录新增', 5500, 2, 'gad:vehicle:forklift:add'
    UNION ALL SELECT 5503, '叉车运行完成', 5500, 3, 'gad:vehicle:forklift:complete'
    UNION ALL SELECT 5504, '叉车异常登记', 5500, 4, 'gad:vehicle:forklift:abnormal'
    UNION ALL SELECT 5505, '叉车记录取消', 5500, 5, 'gad:vehicle:forklift:cancel'
    UNION ALL SELECT 5511, '历史查询', 5510, 1, 'gad:vehicle:history:query'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.menu_id BETWEEN 5450 AND 5511
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm
                   WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);

SELECT (SELECT COUNT(*) FROM sys_menu WHERE menu_id BETWEEN 5450 AND 5511) AS menus_added,
       (SELECT COUNT(*) FROM sys_role_menu WHERE role_id = 1 AND menu_id BETWEEN 5450 AND 5511) AS grants_added;
