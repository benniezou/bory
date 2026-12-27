-- ============================================================
-- GAD-09 行政事务管理 批次2B：邮件快递 / 印章用印 / 行政巡检 / 事务历史与附件 菜单与权限种子
--   父目录：4653（行政管理）
--   页面（5）：邮件快递 / 印章档案 / 用印申请 / 行政巡检 / 行政事务档案
--   按钮（28）：与 MailPermissions / SealPermissions / SealApplicationPermissions /
--               InspectionPermissions / AffairHistoryPermissions 常量一一对应（合计 33 个权限码，含页面 list 权限）
--     * 邮件快递：5265-5270（mail:list 为页面权限；query/add/edit/action/handover）
--     * 印章档案：5271-5275（seal:list 为页面权限；query/add/edit/status）
--     * 用印申请：5276-5284（sealapp:list 为页面权限；
--       query/add/edit/submit/review/cancel/confirm/use）
--     * 行政巡检：5285-5293（inspection:list 为页面权限；
--       query/plan/item/record/confirm/cancel/rectify/recheck）
--     * 行政事务档案：5294-5297（history:list 为页面权限；query/filebind/fileunbind）
--   菜单 ID 段：5265-5297
--
-- 幂等：按 menu_id 与 perms 双键 NOT EXISTS 守卫，可重复执行。
-- 回滚：
--   DELETE FROM sys_role_menu WHERE menu_id BETWEEN 5265 AND 5297;
--   DELETE FROM sys_menu WHERE menu_id BETWEEN 5265 AND 5297;
-- ============================================================

SET NAMES utf8mb4;

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, 4653, x.order_num, x.path, x.component, '', '',
       1, 0, 'C', '0', '0', x.perms, '#', 'admin', NOW(), x.remark
FROM (
    SELECT 5265 AS menu_id, '邮件快递' AS menu_name, 42 AS order_num,
           'mail' AS path, 'gad/affair/mail/index' AS component,
           'gad:affair:mail:list' AS perms, 'GAD-09 批次2B 邮件快递收发登记' AS remark
    UNION ALL SELECT 5271, '印章档案', 43, 'seal', 'gad/affair/seal/index',
           'gad:affair:seal:list', 'GAD-09 批次2B 印章档案'
    UNION ALL SELECT 5276, '用印申请', 44, 'seal-application', 'gad/affair/seal-application/index',
           'gad:affair:sealapp:list', 'GAD-09 批次2B 用印申请'
    UNION ALL SELECT 5285, '行政巡检', 45, 'inspection', 'gad/affair/inspection/index',
           'gad:affair:inspection:list', 'GAD-09 批次2B 行政巡检'
    UNION ALL SELECT 5294, '行政事务档案', 46, 'affair-history', 'gad/affair/affair-history/index',
           'gad:affair:history:list', 'GAD-09 批次2B 行政事务业务历史与附件'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, x.parent_id, x.order_num, '', NULL, NULL, '',
       1, 0, 'F', '0', '0', x.perms, '#', 'admin', NOW(), 'GAD-09 行政事务管理'
FROM (
    SELECT 5266 AS menu_id, '邮件快递查询' AS menu_name, 5265 AS parent_id, 1 AS order_num, 'gad:affair:mail:query' AS perms
    UNION ALL SELECT 5267, '邮件快递新增', 5265, 2, 'gad:affair:mail:add'
    UNION ALL SELECT 5268, '邮件快递修改', 5265, 3, 'gad:affair:mail:edit'
    UNION ALL SELECT 5269, '邮件快递状态流转', 5265, 4, 'gad:affair:mail:action'
    UNION ALL SELECT 5270, '邮件快递交接登记', 5265, 5, 'gad:affair:mail:handover'
    UNION ALL SELECT 5272, '印章档案查询', 5271, 1, 'gad:affair:seal:query'
    UNION ALL SELECT 5273, '印章档案新增', 5271, 2, 'gad:affair:seal:add'
    UNION ALL SELECT 5274, '印章档案修改', 5271, 3, 'gad:affair:seal:edit'
    UNION ALL SELECT 5275, '印章档案状态变更', 5271, 4, 'gad:affair:seal:status'
    UNION ALL SELECT 5277, '用印申请查询', 5276, 1, 'gad:affair:sealapp:query'
    UNION ALL SELECT 5278, '用印申请新增', 5276, 2, 'gad:affair:sealapp:add'
    UNION ALL SELECT 5279, '用印申请修改', 5276, 3, 'gad:affair:sealapp:edit'
    UNION ALL SELECT 5280, '用印申请提交', 5276, 4, 'gad:affair:sealapp:submit'
    UNION ALL SELECT 5281, '用印申请审核', 5276, 5, 'gad:affair:sealapp:review'
    UNION ALL SELECT 5282, '用印申请取消', 5276, 6, 'gad:affair:sealapp:cancel'
    UNION ALL SELECT 5283, '用印申请确认', 5276, 7, 'gad:affair:sealapp:confirm'
    UNION ALL SELECT 5284, '用印申请实际用印', 5276, 8, 'gad:affair:sealapp:use'
    UNION ALL SELECT 5286, '行政巡检查询', 5285, 1, 'gad:affair:inspection:query'
    UNION ALL SELECT 5287, '行政巡检计划维护', 5285, 2, 'gad:affair:inspection:plan'
    UNION ALL SELECT 5288, '行政巡检项目维护', 5285, 3, 'gad:affair:inspection:item'
    UNION ALL SELECT 5289, '行政巡检记录维护', 5285, 4, 'gad:affair:inspection:record'
    UNION ALL SELECT 5290, '行政巡检记录复核', 5285, 5, 'gad:affair:inspection:confirm'
    UNION ALL SELECT 5291, '行政巡检记录取消', 5285, 6, 'gad:affair:inspection:cancel'
    UNION ALL SELECT 5292, '行政巡检整改处理', 5285, 7, 'gad:affair:inspection:rectify'
    UNION ALL SELECT 5293, '行政巡检整改复查', 5285, 8, 'gad:affair:inspection:recheck'
    UNION ALL SELECT 5295, '事务历史查询', 5294, 1, 'gad:affair:history:query'
    UNION ALL SELECT 5296, '事务附件绑定', 5294, 2, 'gad:affair:history:filebind'
    UNION ALL SELECT 5297, '事务附件解绑', 5294, 3, 'gad:affair:history:fileunbind'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.menu_id BETWEEN 5265 AND 5297
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm
                   WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);

SELECT (SELECT COUNT(*) FROM sys_menu WHERE menu_id BETWEEN 5265 AND 5297) AS menus_added,
       (SELECT COUNT(*) FROM sys_role_menu WHERE role_id = 1 AND menu_id BETWEEN 5265 AND 5297) AS grants_added;
