-- ============================================================
-- GAD-06 宿舍管理 批次6A：宿舍基础档案与公共历史 菜单与权限种子
--   父目录：4653（行政管理）
--   页面（8）：宿舍类型 / 宿舍楼栋 / 宿舍楼层 / 宿舍房间 / 宿舍床位 / 宿舍设施档案 /
--             宿舍档案变更历史 / 宿舍业务历史
--   按钮（26）：与 DormTypePermissions / DormBuildingPermissions / DormFloorPermissions /
--               DormRoomPermissions / DormBedPermissions / DormFacilityPermissions /
--               DormMasterHistoryPermissions / DormBusinessHistoryPermissions 常量一一对应
--               （合计 34 个权限码，含页面 list 权限）
--     * 宿舍类型：6300-6304（type:list 为页面权限；query/add/edit/status）
--     * 宿舍楼栋：6305-6309（building:list 为页面权限；query/add/edit/status）
--     * 宿舍楼层：6310-6314（floor:list 为页面权限；query/add/edit/status）
--     * 宿舍房间：6315-6319（room:list 为页面权限；query/add/edit/status）
--     * 宿舍床位：6320-6324（bed:list 为页面权限；query/add/edit/status）
--     * 宿舍设施档案：6325-6329（facility:list 为页面权限；query/add/edit/status）
--     * 宿舍档案变更历史：6330-6331（master-history:list 为页面权限；query）
--     * 宿舍业务历史：6332-6333（business-history:list 为页面权限；query）
--   菜单 ID 段：6300-6333
--
-- 幂等：按 menu_id 与 perms 双键 NOT EXISTS 守卫，可重复执行。
-- 回滚：
--   DELETE FROM sys_role_menu WHERE menu_id BETWEEN 6300 AND 6333;
--   DELETE FROM sys_menu WHERE menu_id BETWEEN 6300 AND 6333;
-- ============================================================

SET NAMES utf8mb4;

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, 4653, x.order_num, x.path, x.component, '', '',
       1, 0, 'C', '0', '0', x.perms, '#', 'admin', NOW(), x.remark
FROM (
    SELECT 6300 AS menu_id, '宿舍类型' AS menu_name, 114 AS order_num,
           'dorm-type' AS path, 'gad/dorm/base/type/index' AS component,
           'gad:dorm:type:list' AS perms, 'GAD-06.1 宿舍基础档案与公共历史' AS remark
    UNION ALL SELECT 6305, '宿舍楼栋', 115, 'dorm-building', 'gad/dorm/base/building/index',
           'gad:dorm:building:list', 'GAD-06.1 宿舍基础档案与公共历史'
    UNION ALL SELECT 6310, '宿舍楼层', 116, 'dorm-floor', 'gad/dorm/base/floor/index',
           'gad:dorm:floor:list', 'GAD-06.1 宿舍基础档案与公共历史'
    UNION ALL SELECT 6315, '宿舍房间', 117, 'dorm-room', 'gad/dorm/base/room/index',
           'gad:dorm:room:list', 'GAD-06.1 宿舍基础档案与公共历史'
    UNION ALL SELECT 6320, '宿舍床位', 118, 'dorm-bed', 'gad/dorm/base/bed/index',
           'gad:dorm:bed:list', 'GAD-06.1 宿舍基础档案与公共历史'
    UNION ALL SELECT 6325, '宿舍设施档案', 119, 'dorm-facility', 'gad/dorm/base/facility/index',
           'gad:dorm:facility:list', 'GAD-06.1 宿舍基础档案与公共历史'
    UNION ALL SELECT 6330, '宿舍档案变更历史', 120, 'dorm-master-history', 'gad/dorm/base/master-history/index',
           'gad:dorm:master-history:list', 'GAD-06.1 宿舍档案变更历史'
    UNION ALL SELECT 6332, '宿舍业务历史', 121, 'dorm-business-history', 'gad/dorm/base/business-history/index',
           'gad:dorm:business-history:list', 'GAD-06.1 宿舍业务状态及操作历史'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, x.parent_id, x.order_num, '', NULL, NULL, '',
       1, 0, 'F', '0', '0', x.perms, '#', 'admin', NOW(), 'GAD-06 宿舍管理'
FROM (
    SELECT 6301 AS menu_id, '宿舍类型查询' AS menu_name, 6300 AS parent_id, 1 AS order_num, 'gad:dorm:type:query' AS perms
    UNION ALL SELECT 6302, '宿舍类型新增', 6300, 2, 'gad:dorm:type:add'
    UNION ALL SELECT 6303, '宿舍类型修改', 6300, 3, 'gad:dorm:type:edit'
    UNION ALL SELECT 6304, '宿舍类型状态变更', 6300, 4, 'gad:dorm:type:status'
    UNION ALL SELECT 6306, '宿舍楼栋查询', 6305, 1, 'gad:dorm:building:query'
    UNION ALL SELECT 6307, '宿舍楼栋新增', 6305, 2, 'gad:dorm:building:add'
    UNION ALL SELECT 6308, '宿舍楼栋修改', 6305, 3, 'gad:dorm:building:edit'
    UNION ALL SELECT 6309, '宿舍楼栋状态变更', 6305, 4, 'gad:dorm:building:status'
    UNION ALL SELECT 6311, '宿舍楼层查询', 6310, 1, 'gad:dorm:floor:query'
    UNION ALL SELECT 6312, '宿舍楼层新增', 6310, 2, 'gad:dorm:floor:add'
    UNION ALL SELECT 6313, '宿舍楼层修改', 6310, 3, 'gad:dorm:floor:edit'
    UNION ALL SELECT 6314, '宿舍楼层状态变更', 6310, 4, 'gad:dorm:floor:status'
    UNION ALL SELECT 6316, '宿舍房间查询', 6315, 1, 'gad:dorm:room:query'
    UNION ALL SELECT 6317, '宿舍房间新增', 6315, 2, 'gad:dorm:room:add'
    UNION ALL SELECT 6318, '宿舍房间修改', 6315, 3, 'gad:dorm:room:edit'
    UNION ALL SELECT 6319, '宿舍房间状态变更', 6315, 4, 'gad:dorm:room:status'
    UNION ALL SELECT 6321, '宿舍床位查询', 6320, 1, 'gad:dorm:bed:query'
    UNION ALL SELECT 6322, '宿舍床位新增', 6320, 2, 'gad:dorm:bed:add'
    UNION ALL SELECT 6323, '宿舍床位修改', 6320, 3, 'gad:dorm:bed:edit'
    UNION ALL SELECT 6324, '宿舍床位状态变更', 6320, 4, 'gad:dorm:bed:status'
    UNION ALL SELECT 6326, '宿舍设施档案查询', 6325, 1, 'gad:dorm:facility:query'
    UNION ALL SELECT 6327, '宿舍设施档案新增', 6325, 2, 'gad:dorm:facility:add'
    UNION ALL SELECT 6328, '宿舍设施档案修改', 6325, 3, 'gad:dorm:facility:edit'
    UNION ALL SELECT 6329, '宿舍设施档案状态变更', 6325, 4, 'gad:dorm:facility:status'
    UNION ALL SELECT 6331, '宿舍档案变更历史查询', 6330, 1, 'gad:dorm:master-history:query'
    UNION ALL SELECT 6333, '宿舍业务历史查询', 6332, 1, 'gad:dorm:business-history:query'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.menu_id BETWEEN 6300 AND 6333
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm
                   WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);

SELECT (SELECT COUNT(*) FROM sys_menu WHERE menu_id BETWEEN 6300 AND 6333) AS menus_added,
       (SELECT COUNT(*) FROM sys_role_menu WHERE role_id = 1 AND menu_id BETWEEN 6300 AND 6333) AS grants_added;
