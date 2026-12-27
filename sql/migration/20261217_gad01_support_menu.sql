-- ============================================================
-- GAD-01 行政基础管理 批次10：公共支撑剩余（编码流水 / 幂等记录）菜单与权限种子
--   父目录：4653（行政管理 / 基础管理）
--   页面（2）：编码流水 / 幂等记录
--   按钮（8）：与 CodeSequencePermissions / IdempotencyRecordPermissions 常量一一对应
--     * 编码流水：7700-7704（code-sequence:list 为页面权限；query/add/edit/next）
--     * 幂等记录：7710-7714（idempotency:list 为页面权限；query/acquire/complete/fail）
--   菜单 ID 段：7700-7719
--
-- 幂等：按 menu_id 与 perms 双键 NOT EXISTS 守卫，可重复执行。
-- 回滚：
--   DELETE FROM sys_role_menu WHERE menu_id BETWEEN 7700 AND 7719;
--   DELETE FROM sys_menu WHERE menu_id BETWEEN 7700 AND 7719;
-- ============================================================

SET NAMES utf8mb4;

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, 4653, x.order_num, x.path, x.component, '', '',
       1, 0, 'C', '0', '0', x.perms, '#', 'admin', NOW(), x.remark
FROM (
    SELECT 7700 AS menu_id, '编码流水' AS menu_name, 234 AS order_num,
           'code-sequence' AS path, 'gad/base/code-sequence/index' AS component,
           'gad:base:code-sequence:list' AS perms, 'GAD-01 公共编码流水' AS remark
    UNION ALL SELECT 7710, '幂等记录', 235, 'idempotency-record', 'gad/base/idempotency/index',
           'gad:base:idempotency:list', 'GAD-01 公共业务幂等控制'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, x.parent_id, x.order_num, '', NULL, NULL, '',
       1, 0, 'F', '0', '0', x.perms, '#', 'admin', NOW(), 'GAD-01 行政基础管理'
FROM (
    SELECT 7701 AS menu_id, '编码流水查询' AS menu_name, 7700 AS parent_id, 1 AS order_num, 'gad:base:code-sequence:query' AS perms
    UNION ALL SELECT 7702, '编码流水新增', 7700, 2, 'gad:base:code-sequence:add'
    UNION ALL SELECT 7703, '编码流水修改', 7700, 3, 'gad:base:code-sequence:edit'
    UNION ALL SELECT 7704, '生成业务编码', 7700, 4, 'gad:base:code-sequence:next'
    UNION ALL SELECT 7711, '幂等记录查询', 7710, 1, 'gad:base:idempotency:query'
    UNION ALL SELECT 7712, '幂等占用', 7710, 2, 'gad:base:idempotency:acquire'
    UNION ALL SELECT 7713, '幂等完成', 7710, 3, 'gad:base:idempotency:complete'
    UNION ALL SELECT 7714, '幂等失败', 7710, 4, 'gad:base:idempotency:fail'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.menu_id BETWEEN 7700 AND 7719
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm
                   WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);

SELECT (SELECT COUNT(*) FROM sys_menu WHERE menu_id BETWEEN 7700 AND 7719) AS menus_added,
       (SELECT COUNT(*) FROM sys_role_menu WHERE role_id = 1 AND menu_id BETWEEN 7700 AND 7719) AS grants_added;
