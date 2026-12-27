-- 20261222_hrm_position_management_menu.sql
-- HRM 岗位管理重构菜单：职务类别/职务/职等 3 个页面 + 12 个页面按钮 + 岗位下 5 个上下级关系权限
-- 执行库：aerps；幂等：按 perms NOT EXISTS；菜单 ID 全自增，不占用 3200-3399。
-- 回滚（人工确认后执行，默认注释）：
--   DELETE rm FROM sys_role_menu rm JOIN sys_menu m ON m.menu_id = rm.menu_id
--     WHERE m.perms LIKE 'hrm:job-category:%' OR m.perms LIKE 'hrm:job:%'
--        OR m.perms LIKE 'hrm:job-grade:%' OR m.perms LIKE 'hrm:position-relation:%';
--   DELETE FROM sys_menu WHERE perms LIKE 'hrm:job-category:%' OR perms LIKE 'hrm:job:%'
--        OR perms LIKE 'hrm:job-grade:%' OR perms LIKE 'hrm:position-relation:%';
SET NAMES utf8mb4;

SET @hrm_dir := (SELECT menu_id FROM sys_menu WHERE perms = 'hrm' LIMIT 1);

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '职务类别管理', @hrm_dir, 15, 'job-category', 'hrm/position/jobCategory/index', 1, 0,
       'C', '0', '0', 'hrm:job-category:list', 'list', 'admin', NOW(), 'HRM职务类别管理'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'hrm:job-category:list');
SET @jc_menu := (SELECT menu_id FROM sys_menu WHERE perms = 'hrm:job-category:list' LIMIT 1);
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT CONCAT('职务类别', v.act_name), @jc_menu, v.ord, '', NULL, 1, 0, 'F', '0', '0', v.perm, '#', 'admin', NOW(), ''
FROM (
    SELECT '查询' AS act_name, 1 AS ord, 'hrm:job-category:query' AS perm
    UNION ALL SELECT '新增', 2, 'hrm:job-category:add'
    UNION ALL SELECT '修改', 3, 'hrm:job-category:edit'
    UNION ALL SELECT '删除', 4, 'hrm:job-category:remove'
) v
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m WHERE m.perms = v.perm);

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '职务管理', @hrm_dir, 16, 'job', 'hrm/position/job/index', 1, 0,
       'C', '0', '0', 'hrm:job:list', 'list', 'admin', NOW(), 'HRM职务管理'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'hrm:job:list');
SET @job_menu := (SELECT menu_id FROM sys_menu WHERE perms = 'hrm:job:list' LIMIT 1);
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT CONCAT('职务', v.act_name), @job_menu, v.ord, '', NULL, 1, 0, 'F', '0', '0', v.perm, '#', 'admin', NOW(), ''
FROM (
    SELECT '查询' AS act_name, 1 AS ord, 'hrm:job:query' AS perm
    UNION ALL SELECT '新增', 2, 'hrm:job:add'
    UNION ALL SELECT '修改', 3, 'hrm:job:edit'
    UNION ALL SELECT '删除', 4, 'hrm:job:remove'
) v
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m WHERE m.perms = v.perm);

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '职等管理', @hrm_dir, 17, 'job-grade', 'hrm/position/jobGrade/index', 1, 0,
       'C', '0', '0', 'hrm:job-grade:list', 'build', 'admin', NOW(), 'HRM职等管理'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'hrm:job-grade:list');
SET @jg_menu := (SELECT menu_id FROM sys_menu WHERE perms = 'hrm:job-grade:list' LIMIT 1);
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT CONCAT('职等', v.act_name), @jg_menu, v.ord, '', NULL, 1, 0, 'F', '0', '0', v.perm, '#', 'admin', NOW(), ''
FROM (
    SELECT '查询' AS act_name, 1 AS ord, 'hrm:job-grade:query' AS perm
    UNION ALL SELECT '新增', 2, 'hrm:job-grade:add'
    UNION ALL SELECT '修改', 3, 'hrm:job-grade:edit'
    UNION ALL SELECT '删除', 4, 'hrm:job-grade:remove'
) v
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m WHERE m.perms = v.perm);

SET @pos_menu := (SELECT menu_id FROM sys_menu WHERE perms = 'hrm:position:list' LIMIT 1);
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT CONCAT('关系', v.act_name), @pos_menu, v.ord, '', NULL, 1, 0, 'F', '0', '0', v.perm, '#', 'admin', NOW(), ''
FROM (
    SELECT '列表' AS act_name, 5 AS ord, 'hrm:position-relation:list' AS perm
    UNION ALL SELECT '查询', 6, 'hrm:position-relation:query'
    UNION ALL SELECT '新增', 7, 'hrm:position-relation:add'
    UNION ALL SELECT '修改', 8, 'hrm:position-relation:edit'
    UNION ALL SELECT '删除', 9, 'hrm:position-relation:remove'
) v
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m WHERE m.perms = v.perm);

INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, m.menu_id FROM sys_role r CROSS JOIN sys_menu m
WHERE r.role_key = 'admin' AND (
    m.perms LIKE 'hrm:job-category:%' OR m.perms LIKE 'hrm:job:%'
    OR m.perms LIKE 'hrm:job-grade:%' OR m.perms LIKE 'hrm:position-relation:%'
);

SELECT 'new_position_perms' AS chk, COUNT(*) AS cnt FROM sys_menu
WHERE perms LIKE 'hrm:job-category:%' OR perms LIKE 'hrm:job:%'
   OR perms LIKE 'hrm:job-grade:%' OR perms LIKE 'hrm:position-relation:%'
UNION ALL
SELECT 'fixed_id_conflict', COUNT(*) FROM sys_menu
WHERE menu_id BETWEEN 3200 AND 3399 AND perms LIKE 'hrm%';
-- 预期：new_position_perms=20（4 组各 5 串），fixed_id_conflict=0
