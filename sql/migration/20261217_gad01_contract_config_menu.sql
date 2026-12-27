-- ============================================================
-- GAD-01 行政基础管理 批次1A：行政合同 / 服务配置 菜单与权限种子
--   父目录：4653（行政管理 / 基础管理）
--   页面（2）：行政合同 / 服务配置
--   按钮（14）：与 ContractPermissions / ConfigPermissions 常量一一对应
--   菜单 ID 段：5100-5149（已核对 sql/migration 现最大 menu_id < 5100）
--
-- 幂等：按 menu_id 与 perms 双键 NOT EXISTS 守卫，可重复执行。
-- 回滚：
--   DELETE FROM sys_role_menu WHERE menu_id BETWEEN 5100 AND 5149;
--   DELETE FROM sys_menu WHERE menu_id BETWEEN 5100 AND 5149;
-- ============================================================

SET NAMES utf8mb4;

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, 4653, x.order_num, x.path, x.component, '', '',
       1, 0, 'C', '0', '0', x.perms, '#', 'admin', NOW(), x.remark
FROM (
    SELECT 5100 AS menu_id, '行政合同' AS menu_name, 33 AS order_num,
           'contract' AS path, 'gad/base/contract/index' AS component,
           'gad:base:contract:list' AS perms, 'GAD-01.04 行政合同档案' AS remark
    UNION ALL SELECT 5110, '服务配置', 34, 'service-config', 'gad/base/service-config/index',
           'gad:base:config:list', 'GAD-01.09 行政服务配置'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, x.parent_id, x.order_num, '', NULL, NULL, '',
       1, 0, 'F', '0', '0', x.perms, '#', 'admin', NOW(), 'GAD-01 行政基础管理'
FROM (
    SELECT 5101 AS menu_id, '合同查询' AS menu_name, 5100 AS parent_id, 1 AS order_num, 'gad:base:contract:query' AS perms
    UNION ALL SELECT 5102, '合同新增', 5100, 2, 'gad:base:contract:add'
    UNION ALL SELECT 5103, '合同修改', 5100, 3, 'gad:base:contract:edit'
    UNION ALL SELECT 5104, '合同提交', 5100, 4, 'gad:base:contract:submit'
    UNION ALL SELECT 5105, '合同审核/驳回', 5100, 5, 'gad:base:contract:review'
    UNION ALL SELECT 5106, '合同终止', 5100, 6, 'gad:base:contract:terminate'
    UNION ALL SELECT 5107, '合同关闭', 5100, 7, 'gad:base:contract:close'
    UNION ALL SELECT 5108, '合同到期提醒', 5100, 8, 'gad:base:contract:expire'
    UNION ALL SELECT 5111, '服务配置查询', 5110, 1, 'gad:base:config:query'
    UNION ALL SELECT 5112, '服务配置新增', 5110, 2, 'gad:base:config:add'
    UNION ALL SELECT 5113, '服务配置修改', 5110, 3, 'gad:base:config:edit'
    UNION ALL SELECT 5114, '服务配置启用/停用', 5110, 4, 'gad:base:config:enable'
    UNION ALL SELECT 5115, '服务配置变更历史', 5110, 5, 'gad:base:config:history'
    UNION ALL SELECT 5116, '服务配置取值', 5110, 6, 'gad:base:config:value'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.menu_id BETWEEN 5100 AND 5149
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm
                   WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);

SELECT (SELECT COUNT(*) FROM sys_menu WHERE menu_id BETWEEN 5100 AND 5149) AS menus_added,
       (SELECT COUNT(*) FROM sys_role_menu WHERE role_id = 1 AND menu_id BETWEEN 5100 AND 5149) AS grants_added;
