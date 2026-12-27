-- ============================================================
-- GAD-11 行政报表中心 批次9C：统计快照批次、统计快照明细、集团汇总批次、集团汇总明细、
-- 报表授权配置、报表访问审计、报表数据质量检查记录 菜单与权限种子
--   父目录：4653（行政管理）
--   页面（7）：统计快照批次 / 统计快照明细 / 集团汇总批次 / 集团汇总明细 /
--             报表访问授权 / 报表访问审计 / 报表数据质量检查
--   按钮（19）：与 ReportSnapshotBatchPermissions / ReportSnapshotDataPermissions /
--               ReportGroupSummaryBatchPermissions / ReportGroupSummaryLinePermissions /
--               ReportPermissionPermissions / ReportAccessAuditPermissions /
--               ReportDataQualityCheckPermissions 常量一一对应
--               （合计 26 个权限码，含页面 list 权限）
--     * 统计快照批次：7600-7604（snapshot-batch:list 为页面权限；query/add/complete/fail）
--     * 统计快照明细：7610-7612（snapshot-data:list 为页面权限；query/append）
--     * 集团汇总批次：7620-7624（group-summary-batch:list 为页面权限；query/add/complete/fail）
--     * 集团汇总明细：7630-7632（group-summary-line:list 为页面权限；query/append）
--     * 报表访问授权：7640-7643（permission:list 为页面权限；query/grant/revoke）
--     * 报表访问审计：7650-7652（access-audit:list 为页面权限；query/record）
--     * 报表数据质量检查：7660-7662（data-quality-check:list 为页面权限；query/record）
--   菜单 ID 段：7600-7699（本批实际使用 7600-7662）
--
-- 幂等：按 menu_id 与 perms 双键 NOT EXISTS 守卫，可重复执行。
-- 回滚：
--   DELETE FROM sys_role_menu WHERE menu_id BETWEEN 7600 AND 7699;
--   DELETE FROM sys_menu WHERE menu_id BETWEEN 7600 AND 7699;
-- ============================================================

SET NAMES utf8mb4;

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, 4653, x.order_num, x.path, x.component, '', '',
       1, 0, 'C', '0', '0', x.perms, '#', 'admin', NOW(), x.remark
FROM (
    SELECT 7600 AS menu_id, '统计快照批次' AS menu_name, 227 AS order_num,
           'report-snapshot-batch' AS path,
           'gad/report/snapshot/snapshot-batch/index' AS component,
           'gad:report:snapshot-batch:list' AS perms,
           'GAD-11 批次9C 行政报表统计快照批次' AS remark
    UNION ALL SELECT 7610, '统计快照明细', 228, 'report-snapshot-data',
           'gad/report/snapshot/snapshot-data/index',
           'gad:report:snapshot-data:list', 'GAD-11 批次9C 行政报表统计快照明细'
    UNION ALL SELECT 7620, '集团汇总批次', 229, 'report-group-summary-batch',
           'gad/report/snapshot/group-summary-batch/index',
           'gad:report:group-summary-batch:list', 'GAD-11 批次9C 集团报表汇总批次'
    UNION ALL SELECT 7630, '集团汇总明细', 230, 'report-group-summary-line',
           'gad/report/snapshot/group-summary-line/index',
           'gad:report:group-summary-line:list', 'GAD-11 批次9C 集团汇总明细'
    UNION ALL SELECT 7640, '报表访问授权', 231, 'report-permission',
           'gad/report/governance/permission/index',
           'gad:report:permission:list', 'GAD-11 批次9C 报表访问授权配置'
    UNION ALL SELECT 7650, '报表访问审计', 232, 'report-access-audit',
           'gad/report/governance/access-audit/index',
           'gad:report:access-audit:list', 'GAD-11 批次9C 报表访问审计'
    UNION ALL SELECT 7660, '报表数据质量检查', 233, 'report-data-quality-check',
           'gad/report/governance/data-quality-check/index',
           'gad:report:data-quality-check:list', 'GAD-11 批次9C 报表数据质量检查记录'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, x.parent_id, x.order_num, '', NULL, NULL, '',
       1, 0, 'F', '0', '0', x.perms, '#', 'admin', NOW(), 'GAD-11 行政报表中心'
FROM (
    SELECT 7601 AS menu_id, '统计快照批次查询' AS menu_name, 7600 AS parent_id, 1 AS order_num, 'gad:report:snapshot-batch:query' AS perms
    UNION ALL SELECT 7602, '统计快照批次新增', 7600, 2, 'gad:report:snapshot-batch:add'
    UNION ALL SELECT 7603, '统计快照批次完成', 7600, 3, 'gad:report:snapshot-batch:complete'
    UNION ALL SELECT 7604, '统计快照批次失败', 7600, 4, 'gad:report:snapshot-batch:fail'
    UNION ALL SELECT 7611, '统计快照明细查询', 7610, 1, 'gad:report:snapshot-data:query'
    UNION ALL SELECT 7612, '统计快照明细追加', 7610, 2, 'gad:report:snapshot-data:append'
    UNION ALL SELECT 7621, '集团汇总批次查询', 7620, 1, 'gad:report:group-summary-batch:query'
    UNION ALL SELECT 7622, '集团汇总批次新增', 7620, 2, 'gad:report:group-summary-batch:add'
    UNION ALL SELECT 7623, '集团汇总批次完成', 7620, 3, 'gad:report:group-summary-batch:complete'
    UNION ALL SELECT 7624, '集团汇总批次失败', 7620, 4, 'gad:report:group-summary-batch:fail'
    UNION ALL SELECT 7631, '集团汇总明细查询', 7630, 1, 'gad:report:group-summary-line:query'
    UNION ALL SELECT 7632, '集团汇总明细追加', 7630, 2, 'gad:report:group-summary-line:append'
    UNION ALL SELECT 7641, '报表访问授权查询', 7640, 1, 'gad:report:permission:query'
    UNION ALL SELECT 7642, '报表访问授权授予', 7640, 2, 'gad:report:permission:grant'
    UNION ALL SELECT 7643, '报表访问授权撤销', 7640, 3, 'gad:report:permission:revoke'
    UNION ALL SELECT 7651, '报表访问审计查询', 7650, 1, 'gad:report:access-audit:query'
    UNION ALL SELECT 7652, '报表访问审计登记', 7650, 2, 'gad:report:access-audit:record'
    UNION ALL SELECT 7661, '报表数据质量检查查询', 7660, 1, 'gad:report:data-quality-check:query'
    UNION ALL SELECT 7662, '报表数据质量检查登记', 7660, 2, 'gad:report:data-quality-check:record'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.menu_id BETWEEN 7600 AND 7699
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm
                   WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);

SELECT (SELECT COUNT(*) FROM sys_menu WHERE menu_id BETWEEN 7600 AND 7699) AS menus_added,
       (SELECT COUNT(*) FROM sys_role_menu WHERE role_id = 1 AND menu_id BETWEEN 7600 AND 7699) AS grants_added;
