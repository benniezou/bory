-- ============================================================
-- GAD-03 办公资源管理 批次4C1：分配申请 / 正式分配 / 资源交接 / 资源回收 菜单与权限种子
--   父目录：4653（行政管理）
--   页面（4）：资源分配申请 / 正式分配关系 / 资源交接 / 资源回收
--   按钮（27）：与 ResourceAllocationApplicationPermissions / ResourceAllocationPermissions /
--               ResourceHandoverPermissions / ResourceRecoveryPermissions 常量一一对应（合计 31 个权限码，含页面 list 权限）
--     * 资源分配申请：5700-5708（alloc-app:list 为页面权限；query/add/edit/submit/review/confirm/withdraw/cancel）
--     * 正式分配关系：5715-5720（allocation:list 为页面权限；query/end/recall/expire/history）
--     * 资源交接：5725-5732（handover:list 为页面权限；query/add/edit/submit/confirm/reject/cancel）
--     * 资源回收：5740-5747（recovery:list 为页面权限；query/add/edit/submit/confirm/reject/cancel）
--   菜单 ID 段：5700-5747
--
-- 幂等：按 menu_id 与 perms 双键 NOT EXISTS 守卫，可重复执行。
-- 回滚：
--   DELETE FROM sys_role_menu WHERE menu_id BETWEEN 5700 AND 5747;
--   DELETE FROM sys_menu WHERE menu_id BETWEEN 5700 AND 5747;
-- ============================================================

SET NAMES utf8mb4;

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, 4653, x.order_num, x.path, x.component, '', '',
       1, 0, 'C', '0', '0', x.perms, '#', 'admin', NOW(), x.remark
FROM (
    SELECT 5700 AS menu_id, '资源分配申请' AS menu_name, 79 AS order_num,
           'allocation-application' AS path, 'gad/resource/allocation-application/index' AS component,
           'gad:resource:alloc-app:list' AS perms, 'GAD-03.3 办公资源分配申请' AS remark
    UNION ALL SELECT 5715, '正式分配关系', 80, 'resource-allocation', 'gad/resource/allocation/index',
           'gad:resource:allocation:list', 'GAD-03.3 办公资源正式分配关系'
    UNION ALL SELECT 5725, '资源交接', 81, 'resource-handover', 'gad/resource/handover/index',
           'gad:resource:handover:list', 'GAD-03.3 办公资源交接'
    UNION ALL SELECT 5740, '资源回收', 82, 'resource-recovery', 'gad/resource/recovery/index',
           'gad:resource:recovery:list', 'GAD-03.3 办公资源回收'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, x.parent_id, x.order_num, '', NULL, NULL, '',
       1, 0, 'F', '0', '0', x.perms, '#', 'admin', NOW(), 'GAD-03 办公资源管理'
FROM (
    SELECT 5701 AS menu_id, '分配申请查询' AS menu_name, 5700 AS parent_id, 1 AS order_num, 'gad:resource:alloc-app:query' AS perms
    UNION ALL SELECT 5702, '分配申请新增', 5700, 2, 'gad:resource:alloc-app:add'
    UNION ALL SELECT 5703, '分配申请修改', 5700, 3, 'gad:resource:alloc-app:edit'
    UNION ALL SELECT 5704, '分配申请提交', 5700, 4, 'gad:resource:alloc-app:submit'
    UNION ALL SELECT 5705, '分配申请审核', 5700, 5, 'gad:resource:alloc-app:review'
    UNION ALL SELECT 5706, '分配申请确认', 5700, 6, 'gad:resource:alloc-app:confirm'
    UNION ALL SELECT 5707, '分配申请撤回', 5700, 7, 'gad:resource:alloc-app:withdraw'
    UNION ALL SELECT 5708, '分配申请取消', 5700, 8, 'gad:resource:alloc-app:cancel'
    UNION ALL SELECT 5716, '分配关系查询', 5715, 1, 'gad:resource:allocation:query'
    UNION ALL SELECT 5717, '分配关系结束', 5715, 2, 'gad:resource:allocation:end'
    UNION ALL SELECT 5718, '分配关系召回', 5715, 3, 'gad:resource:allocation:recall'
    UNION ALL SELECT 5719, '分配关系标记过期', 5715, 4, 'gad:resource:allocation:expire'
    UNION ALL SELECT 5720, '分配历史查询', 5715, 5, 'gad:resource:allocation:history'
    UNION ALL SELECT 5726, '交接单查询', 5725, 1, 'gad:resource:handover:query'
    UNION ALL SELECT 5727, '交接单新增', 5725, 2, 'gad:resource:handover:add'
    UNION ALL SELECT 5728, '交接单修改', 5725, 3, 'gad:resource:handover:edit'
    UNION ALL SELECT 5729, '交接单提交', 5725, 4, 'gad:resource:handover:submit'
    UNION ALL SELECT 5730, '交接单确认', 5725, 5, 'gad:resource:handover:confirm'
    UNION ALL SELECT 5731, '交接单驳回', 5725, 6, 'gad:resource:handover:reject'
    UNION ALL SELECT 5732, '交接单取消', 5725, 7, 'gad:resource:handover:cancel'
    UNION ALL SELECT 5741, '回收单查询', 5740, 1, 'gad:resource:recovery:query'
    UNION ALL SELECT 5742, '回收单新增', 5740, 2, 'gad:resource:recovery:add'
    UNION ALL SELECT 5743, '回收单修改', 5740, 3, 'gad:resource:recovery:edit'
    UNION ALL SELECT 5744, '回收单提交', 5740, 4, 'gad:resource:recovery:submit'
    UNION ALL SELECT 5745, '回收单确认', 5740, 5, 'gad:resource:recovery:confirm'
    UNION ALL SELECT 5746, '回收单驳回', 5740, 6, 'gad:resource:recovery:reject'
    UNION ALL SELECT 5747, '回收单取消', 5740, 7, 'gad:resource:recovery:cancel'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.menu_id BETWEEN 5700 AND 5747
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm
                   WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);

SELECT (SELECT COUNT(*) FROM sys_menu WHERE menu_id BETWEEN 5700 AND 5747) AS menus_added,
       (SELECT COUNT(*) FROM sys_role_menu WHERE role_id = 1 AND menu_id BETWEEN 5700 AND 5747) AS grants_added;
