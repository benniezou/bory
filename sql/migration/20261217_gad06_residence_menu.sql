-- ============================================================
-- GAD-06 宿舍管理 批次6B：住宿申请 / 审核记录 / 入住分配 / 住宿人员关系历史 /
--                         入住交接 / 调宿 / 退宿 / 退宿物品明细 菜单与权限种子
--   父目录：4653（行政管理）
--   页面（8）：住宿申请 / 申请审核记录 / 入住分配 / 住宿人员关系历史 /
--             入住交接 / 调宿管理 / 退宿管理 / 退宿物品明细
--   按钮（34）：与 DormApplicationPermissions / DormApplicationReviewPermissions /
--               DormAllocationPermissions / DormResidentHistoryPermissions /
--               DormHandoverPermissions / DormTransferPermissions /
--               DormCheckoutPermissions / DormCheckoutItemPermissions 常量一一对应
--               （合计 42 个权限码，含页面 list 权限）
--     * 住宿申请：6400-6406（application:list 为页面权限；query/add/edit/submit/confirm/cancel）
--     * 申请审核记录：6410-6411（application-review:list 为页面权限；query，只读）
--     * 入住分配：6420-6425（allocation:list 为页面权限；query/add/cancel/checkin/terminate）
--     * 住宿人员关系历史：6430-6431（resident-history:list 为页面权限；query，只读）
--     * 入住交接：6440-6443（handover:list 为页面权限；query/add/confirm）
--     * 调宿管理：6450-6457（transfer:list 为页面权限；query/add/edit/submit/confirm/cancel/complete）
--     * 退宿管理：6460-6467（checkout:list 为页面权限；query/add/edit/submit/confirm/cancel/complete）
--     * 退宿物品明细：6470-6474（checkout-item:list 为页面权限；query/edit/delete/check）
--   菜单 ID 段：6400-6474（区块 6400-6499）
--
-- 幂等：按 menu_id 与 perms 双键 NOT EXISTS 守卫，可重复执行。
-- 回滚：
--   DELETE FROM sys_role_menu WHERE menu_id BETWEEN 6400 AND 6499;
--   DELETE FROM sys_menu WHERE menu_id BETWEEN 6400 AND 6499;
-- ============================================================

SET NAMES utf8mb4;

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, 4653, x.order_num, x.path, x.component, '', '',
       1, 0, 'C', '0', '0', x.perms, '#', 'admin', NOW(), x.remark
FROM (
    SELECT 6400 AS menu_id, '住宿申请' AS menu_name, 130 AS order_num,
           'dorm-application' AS path, 'gad/dorm/residence/application/index' AS component,
           'gad:dorm:application:list' AS perms, 'GAD-06.8 住宿申请' AS remark
    UNION ALL SELECT 6410, '申请审核记录', 131, 'dorm-application-review',
           'gad/dorm/residence/application-review/index',
           'gad:dorm:application-review:list', 'GAD-06.9 住宿申请审核记录'
    UNION ALL SELECT 6420, '入住分配', 132, 'dorm-allocation',
           'gad/dorm/residence/allocation/index',
           'gad:dorm:allocation:list', 'GAD-06.10 入住分配'
    UNION ALL SELECT 6430, '住宿人员关系历史', 133, 'dorm-resident-history',
           'gad/dorm/residence/resident-history/index',
           'gad:dorm:resident-history:list', 'GAD-06.11 住宿人员关系历史'
    UNION ALL SELECT 6440, '入住交接', 134, 'dorm-handover',
           'gad/dorm/residence/handover/index',
           'gad:dorm:handover:list', 'GAD-06.12 入住交接'
    UNION ALL SELECT 6450, '调宿管理', 135, 'dorm-transfer',
           'gad/dorm/residence/transfer/index',
           'gad:dorm:transfer:list', 'GAD-06.13 调宿管理'
    UNION ALL SELECT 6460, '退宿管理', 136, 'dorm-checkout',
           'gad/dorm/residence/checkout/index',
           'gad:dorm:checkout:list', 'GAD-06.14 退宿管理'
    UNION ALL SELECT 6470, '退宿物品明细', 137, 'dorm-checkout-item',
           'gad/dorm/residence/checkout-item/index',
           'gad:dorm:checkout-item:list', 'GAD-06.15 退宿物品明细'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, x.parent_id, x.order_num, '', NULL, NULL, '',
       1, 0, 'F', '0', '0', x.perms, '#', 'admin', NOW(), 'GAD-06 宿舍管理'
FROM (
    SELECT 6401 AS menu_id, '住宿申请查询' AS menu_name, 6400 AS parent_id, 1 AS order_num, 'gad:dorm:application:query' AS perms
    UNION ALL SELECT 6402, '住宿申请新增', 6400, 2, 'gad:dorm:application:add'
    UNION ALL SELECT 6403, '住宿申请修改', 6400, 3, 'gad:dorm:application:edit'
    UNION ALL SELECT 6404, '住宿申请提交', 6400, 4, 'gad:dorm:application:submit'
    UNION ALL SELECT 6405, '住宿申请确认', 6400, 5, 'gad:dorm:application:confirm'
    UNION ALL SELECT 6406, '住宿申请取消', 6400, 6, 'gad:dorm:application:cancel'
    UNION ALL SELECT 6411, '申请审核记录查询', 6410, 1, 'gad:dorm:application-review:query'
    UNION ALL SELECT 6421, '入住分配查询', 6420, 1, 'gad:dorm:allocation:query'
    UNION ALL SELECT 6422, '入住分配新增', 6420, 2, 'gad:dorm:allocation:add'
    UNION ALL SELECT 6423, '入住分配取消', 6420, 3, 'gad:dorm:allocation:cancel'
    UNION ALL SELECT 6424, '入住分配办理入住', 6420, 4, 'gad:dorm:allocation:checkin'
    UNION ALL SELECT 6425, '入住分配终止入住', 6420, 5, 'gad:dorm:allocation:terminate'
    UNION ALL SELECT 6431, '住宿人员关系历史查询', 6430, 1, 'gad:dorm:resident-history:query'
    UNION ALL SELECT 6441, '入住交接查询', 6440, 1, 'gad:dorm:handover:query'
    UNION ALL SELECT 6442, '入住交接新增', 6440, 2, 'gad:dorm:handover:add'
    UNION ALL SELECT 6443, '入住交接确认', 6440, 3, 'gad:dorm:handover:confirm'
    UNION ALL SELECT 6451, '调宿申请查询', 6450, 1, 'gad:dorm:transfer:query'
    UNION ALL SELECT 6452, '调宿申请新增', 6450, 2, 'gad:dorm:transfer:add'
    UNION ALL SELECT 6453, '调宿申请修改', 6450, 3, 'gad:dorm:transfer:edit'
    UNION ALL SELECT 6454, '调宿申请提交', 6450, 4, 'gad:dorm:transfer:submit'
    UNION ALL SELECT 6455, '调宿申请确认', 6450, 5, 'gad:dorm:transfer:confirm'
    UNION ALL SELECT 6456, '调宿申请取消', 6450, 6, 'gad:dorm:transfer:cancel'
    UNION ALL SELECT 6457, '调宿完成', 6450, 7, 'gad:dorm:transfer:complete'
    UNION ALL SELECT 6461, '退宿申请查询', 6460, 1, 'gad:dorm:checkout:query'
    UNION ALL SELECT 6462, '退宿申请新增', 6460, 2, 'gad:dorm:checkout:add'
    UNION ALL SELECT 6463, '退宿申请修改', 6460, 3, 'gad:dorm:checkout:edit'
    UNION ALL SELECT 6464, '退宿申请提交', 6460, 4, 'gad:dorm:checkout:submit'
    UNION ALL SELECT 6465, '退宿申请确认', 6460, 5, 'gad:dorm:checkout:confirm'
    UNION ALL SELECT 6466, '退宿申请取消', 6460, 6, 'gad:dorm:checkout:cancel'
    UNION ALL SELECT 6467, '退宿完成', 6460, 7, 'gad:dorm:checkout:complete'
    UNION ALL SELECT 6471, '退宿物品明细查询', 6470, 1, 'gad:dorm:checkout-item:query'
    UNION ALL SELECT 6472, '退宿物品明细维护', 6470, 2, 'gad:dorm:checkout-item:edit'
    UNION ALL SELECT 6473, '退宿物品明细删除', 6470, 3, 'gad:dorm:checkout-item:delete'
    UNION ALL SELECT 6474, '退宿物品明细核对', 6470, 4, 'gad:dorm:checkout-item:check'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.menu_id BETWEEN 6400 AND 6499
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm
                   WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);

SELECT (SELECT COUNT(*) FROM sys_menu WHERE menu_id BETWEEN 6400 AND 6499) AS menus_added,
       (SELECT COUNT(*) FROM sys_role_menu WHERE role_id = 1 AND menu_id BETWEEN 6400 AND 6499) AS grants_added;
