-- ============================================================
-- GAD-08 车辆管理 批次3B（运营作业）：用车申请 / 车辆派车 / 车辆任务 / 车辆行程 / 车辆计量 / 车辆能源 菜单与权限种子
--   父目录：4653（行政管理）
--   页面（6）：用车申请 / 车辆派车 / 车辆任务 / 车辆行程 / 车辆计量 / 车辆能源
--   按钮（38）：与 Application / Dispatch / Task / Trip / Meter / Energy 权限常量一一对应（合计 44 个权限码，含页面 list 权限）
--     * 用车申请：5350-5357（application:list 为页面权限；query/add/edit/submit/review/withdraw/cancel）
--     * 车辆派车：5360-5368（dispatch:list 为页面权限；query/add/edit/confirm/start/return/complete/cancel）
--     * 车辆任务：5370-5377（task:list 为页面权限；query/add/edit/assign/start/complete/cancel）
--     * 车辆行程：5380-5388（trip:list 为页面权限；query/add/edit/depart/return/complete/cancel/stop）
--     * 车辆计量：5390-5393（meter:list 为页面权限；query/add/confirm）
--     * 车辆能源：5395-5400（energy:list 为页面权限；query/add/edit/confirm/reverse）
--   菜单 ID 段：5350-5409
--
-- 幂等：按 menu_id 与 perms 双键 NOT EXISTS 守卫，可重复执行。
-- 回滚：
--   DELETE FROM sys_role_menu WHERE menu_id BETWEEN 5350 AND 5409;
--   DELETE FROM sys_menu WHERE menu_id BETWEEN 5350 AND 5409;
-- ============================================================

SET NAMES utf8mb4;

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, 4653, x.order_num, x.path, x.component, '', '',
       1, 0, 'C', '0', '0', x.perms, '#', 'admin', NOW(), x.remark
FROM (
    SELECT 5350 AS menu_id, '用车申请' AS menu_name, 57 AS order_num,
           'vehicle-application' AS path, 'gad/vehicle/application/index' AS component,
           'gad:vehicle:application:list' AS perms, 'GAD-08 公务用车申请' AS remark
    UNION ALL SELECT 5360, '车辆派车', 58, 'vehicle-dispatch', 'gad/vehicle/dispatch/index',
           'gad:vehicle:dispatch:list', 'GAD-08 车辆派车单'
    UNION ALL SELECT 5370, '车辆任务', 59, 'vehicle-task', 'gad/vehicle/task/index',
           'gad:vehicle:task:list', 'GAD-08 车辆任务'
    UNION ALL SELECT 5380, '车辆行程', 60, 'vehicle-trip', 'gad/vehicle/trip/index',
           'gad:vehicle:trip:list', 'GAD-08 车辆行程'
    UNION ALL SELECT 5390, '车辆计量', 61, 'vehicle-meter', 'gad/vehicle/meter/index',
           'gad:vehicle:meter:list', 'GAD-08 车辆计量记录'
    UNION ALL SELECT 5395, '车辆能源', 62, 'vehicle-energy', 'gad/vehicle/energy/index',
           'gad:vehicle:energy:list', 'GAD-08 车辆能源补给记录'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, x.parent_id, x.order_num, '', NULL, NULL, '',
       1, 0, 'F', '0', '0', x.perms, '#', 'admin', NOW(), 'GAD-08 车辆管理'
FROM (
    SELECT 5351 AS menu_id, '用车申请查询' AS menu_name, 5350 AS parent_id, 1 AS order_num, 'gad:vehicle:application:query' AS perms
    UNION ALL SELECT 5352, '用车申请新增', 5350, 2, 'gad:vehicle:application:add'
    UNION ALL SELECT 5353, '用车申请修改', 5350, 3, 'gad:vehicle:application:edit'
    UNION ALL SELECT 5354, '用车申请提交', 5350, 4, 'gad:vehicle:application:submit'
    UNION ALL SELECT 5355, '用车申请审核', 5350, 5, 'gad:vehicle:application:review'
    UNION ALL SELECT 5356, '用车申请撤回', 5350, 6, 'gad:vehicle:application:withdraw'
    UNION ALL SELECT 5357, '用车申请取消', 5350, 7, 'gad:vehicle:application:cancel'
    UNION ALL SELECT 5361, '派车单查询', 5360, 1, 'gad:vehicle:dispatch:query'
    UNION ALL SELECT 5362, '派车单新增', 5360, 2, 'gad:vehicle:dispatch:add'
    UNION ALL SELECT 5363, '派车单修改', 5360, 3, 'gad:vehicle:dispatch:edit'
    UNION ALL SELECT 5364, '派车单确认', 5360, 4, 'gad:vehicle:dispatch:confirm'
    UNION ALL SELECT 5365, '派车单开始执行', 5360, 5, 'gad:vehicle:dispatch:start'
    UNION ALL SELECT 5366, '派车单登记归还', 5360, 6, 'gad:vehicle:dispatch:return'
    UNION ALL SELECT 5367, '派车单完成', 5360, 7, 'gad:vehicle:dispatch:complete'
    UNION ALL SELECT 5368, '派车单取消', 5360, 8, 'gad:vehicle:dispatch:cancel'
    UNION ALL SELECT 5371, '车辆任务查询', 5370, 1, 'gad:vehicle:task:query'
    UNION ALL SELECT 5372, '车辆任务新增', 5370, 2, 'gad:vehicle:task:add'
    UNION ALL SELECT 5373, '车辆任务修改', 5370, 3, 'gad:vehicle:task:edit'
    UNION ALL SELECT 5374, '车辆任务指派', 5370, 4, 'gad:vehicle:task:assign'
    UNION ALL SELECT 5375, '车辆任务开始', 5370, 5, 'gad:vehicle:task:start'
    UNION ALL SELECT 5376, '车辆任务完成', 5370, 6, 'gad:vehicle:task:complete'
    UNION ALL SELECT 5377, '车辆任务取消', 5370, 7, 'gad:vehicle:task:cancel'
    UNION ALL SELECT 5381, '车辆行程查询', 5380, 1, 'gad:vehicle:trip:query'
    UNION ALL SELECT 5382, '车辆行程新增', 5380, 2, 'gad:vehicle:trip:add'
    UNION ALL SELECT 5383, '车辆行程修改', 5380, 3, 'gad:vehicle:trip:edit'
    UNION ALL SELECT 5384, '车辆行程登记出车', 5380, 4, 'gad:vehicle:trip:depart'
    UNION ALL SELECT 5385, '车辆行程登记收车', 5380, 5, 'gad:vehicle:trip:return'
    UNION ALL SELECT 5386, '车辆行程完成', 5380, 6, 'gad:vehicle:trip:complete'
    UNION ALL SELECT 5387, '车辆行程取消', 5380, 7, 'gad:vehicle:trip:cancel'
    UNION ALL SELECT 5388, '车辆行程停靠点维护', 5380, 8, 'gad:vehicle:trip:stop'
    UNION ALL SELECT 5391, '计量记录查询', 5390, 1, 'gad:vehicle:meter:query'
    UNION ALL SELECT 5392, '计量记录新增', 5390, 2, 'gad:vehicle:meter:add'
    UNION ALL SELECT 5393, '计量记录确认', 5390, 3, 'gad:vehicle:meter:confirm'
    UNION ALL SELECT 5396, '能源记录查询', 5395, 1, 'gad:vehicle:energy:query'
    UNION ALL SELECT 5397, '能源记录新增', 5395, 2, 'gad:vehicle:energy:add'
    UNION ALL SELECT 5398, '能源记录修改', 5395, 3, 'gad:vehicle:energy:edit'
    UNION ALL SELECT 5399, '能源记录确认', 5395, 4, 'gad:vehicle:energy:confirm'
    UNION ALL SELECT 5400, '能源记录冲销', 5395, 5, 'gad:vehicle:energy:reverse'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.menu_id BETWEEN 5350 AND 5409
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm
                   WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);

SELECT (SELECT COUNT(*) FROM sys_menu WHERE menu_id BETWEEN 5350 AND 5409) AS menus_added,
       (SELECT COUNT(*) FROM sys_role_menu WHERE role_id = 1 AND menu_id BETWEEN 5350 AND 5409) AS grants_added;
