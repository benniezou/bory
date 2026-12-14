-- 20261214_q312_hrm_menu.sql
-- HRM V1 计划A：组织人事部分菜单种子（1 顶层目录 + 14 一级菜单 + 53 按钮）
-- 规格：docs/superpowers/specs/2026-12-14-hrm-v1-design.md §6 权限矩阵
-- 执行库：aerps（本机 Docker mysql 容器）
-- 变更原因：HRM V1 后端 14 个 Controller（bory-admin/src/main/java/com/bory/web/controller/hrm/*.java）
--   上线，需登记「人事管理」菜单树与按钮权限并授予 admin 全量。
--   权限串集合以控制器 @PreAuthorize 实际字符串为准：共 67 个去重后 hrm 权限串
--   （= 13 个一级菜单自身 :list 串 + 扩展资料菜单自身 :query 串 + 53 个按钮串；
--    扩展资料 Controller 无 list 端点，故其菜单行 perms 取 hrm:employee-extension:query），
--   另加顶层目录 perms='hrm' 共 68 行 perms LIKE 'hrm%'。
-- 幂等：每条 INSERT 以 perms 为键 NOT EXISTS 守卫（重放 0 行插入）；admin 授权 INSERT IGNORE
--   依赖 sys_role_menu (role_id, menu_id) 复合主键。
-- 菜单 ID 全自增：不出现任何固定 ID（尤其禁止 3200–3399 区间；实测 sys_menu 自动增量已远超该区间）。
-- 执行前：备份 aerps（deploy/scripts/backup.sh）；确认 sys_menu 无 hrm% 记录（2026-12-14 实测 0 条）。
-- 回滚（人工确认后执行，默认注释）：
--   DELETE rm FROM sys_role_menu rm JOIN sys_menu m ON m.menu_id = rm.menu_id
--     WHERE m.perms = 'hrm' OR m.perms LIKE 'hrm:%';
--   DELETE FROM sys_menu WHERE perms LIKE 'hrm:%';
--   DELETE FROM sys_menu WHERE perms = 'hrm';
-- 扩展：劳务（hrm:labor-*）菜单由后续计划追加到本文件末尾（同幂等模式）。
SET NAMES utf8mb4;

-- =====================================================================
-- 段 1：顶层目录「人事管理」
-- =====================================================================
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '人事管理', 0, 60, 'hrm', NULL, 1, 0, 'M', '0', '0', 'hrm', 'user', 'admin', NOW(), 'HRM人事管理目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'hrm');
SET @hrm_dir := (SELECT menu_id FROM sys_menu WHERE perms = 'hrm' LIMIT 1);

-- =====================================================================
-- 段 2：一级菜单 + 按钮（order 1..14 与 brief 菜单清单一致）
-- =====================================================================

-- 2.1 组织架构（控制器 perms：9 串 = list + query/add/edit/remove/move/disable/version/root）
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '组织架构', @hrm_dir, 1, 'organization', 'hrm/organization/index', 1, 0,
       'C', '0', '0', 'hrm:organization:list', 'tree', 'admin', NOW(), 'HRM组织架构'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'hrm:organization:list');
SET @org_menu := (SELECT menu_id FROM sys_menu WHERE perms = 'hrm:organization:list' LIMIT 1);

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT CONCAT('组织', v.act_name), @org_menu, v.ord, '', NULL, 1, 0, 'F', '0', '0', v.perm, '#', 'admin', NOW(), ''
FROM (
    SELECT '查询' AS act_name, 1 AS ord, 'hrm:organization:query' AS perm
    UNION ALL SELECT '新增', 2, 'hrm:organization:add'
    UNION ALL SELECT '修改', 3, 'hrm:organization:edit'
    UNION ALL SELECT '删除', 4, 'hrm:organization:remove'
    UNION ALL SELECT '移动', 5, 'hrm:organization:move'
    UNION ALL SELECT '停用', 6, 'hrm:organization:disable'
    UNION ALL SELECT '版本', 7, 'hrm:organization:version'
    UNION ALL SELECT '根组织', 8, 'hrm:organization:root'
) v
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m WHERE m.perms = v.perm);

-- 2.2 职级管理（5 串）
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '职级管理', @hrm_dir, 2, 'job-level', 'hrm/jobLevel/index', 1, 0,
       'C', '0', '0', 'hrm:job-level:list', 'build', 'admin', NOW(), 'HRM职级管理'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'hrm:job-level:list');
SET @jlv_menu := (SELECT menu_id FROM sys_menu WHERE perms = 'hrm:job-level:list' LIMIT 1);

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT CONCAT('职级', v.act_name), @jlv_menu, v.ord, '', NULL, 1, 0, 'F', '0', '0', v.perm, '#', 'admin', NOW(), ''
FROM (
    SELECT '查询' AS act_name, 1 AS ord, 'hrm:job-level:query' AS perm
    UNION ALL SELECT '新增', 2, 'hrm:job-level:add'
    UNION ALL SELECT '修改', 3, 'hrm:job-level:edit'
    UNION ALL SELECT '删除', 4, 'hrm:job-level:remove'
) v
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m WHERE m.perms = v.perm);

-- 2.3 岗位管理（5 串）
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '岗位管理', @hrm_dir, 3, 'position', 'hrm/position/index', 1, 0,
       'C', '0', '0', 'hrm:position:list', 'component', 'admin', NOW(), 'HRM岗位管理'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'hrm:position:list');
SET @pos_menu := (SELECT menu_id FROM sys_menu WHERE perms = 'hrm:position:list' LIMIT 1);

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT CONCAT('岗位', v.act_name), @pos_menu, v.ord, '', NULL, 1, 0, 'F', '0', '0', v.perm, '#', 'admin', NOW(), ''
FROM (
    SELECT '查询' AS act_name, 1 AS ord, 'hrm:position:query' AS perm
    UNION ALL SELECT '新增', 2, 'hrm:position:add'
    UNION ALL SELECT '修改', 3, 'hrm:position:edit'
    UNION ALL SELECT '删除', 4, 'hrm:position:remove'
) v
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m WHERE m.perms = v.perm);

-- 2.4 组织编制（5 串）
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '组织编制', @hrm_dir, 4, 'org-position', 'hrm/orgPosition/index', 1, 0,
       'C', '0', '0', 'hrm:org-position:list', 'form', 'admin', NOW(), 'HRM组织编制'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'hrm:org-position:list');
SET @orgpos_menu := (SELECT menu_id FROM sys_menu WHERE perms = 'hrm:org-position:list' LIMIT 1);

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT CONCAT('编制', v.act_name), @orgpos_menu, v.ord, '', NULL, 1, 0, 'F', '0', '0', v.perm, '#', 'admin', NOW(), ''
FROM (
    SELECT '查询' AS act_name, 1 AS ord, 'hrm:org-position:query' AS perm
    UNION ALL SELECT '新增', 2, 'hrm:org-position:add'
    UNION ALL SELECT '修改', 3, 'hrm:org-position:edit'
    UNION ALL SELECT '删除', 4, 'hrm:org-position:remove'
) v
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m WHERE m.perms = v.perm);

-- 2.5 员工管理（5 串）
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '员工管理', @hrm_dir, 5, 'employee', 'hrm/employee/index', 1, 0,
       'C', '0', '0', 'hrm:employee:list', 'peoples', 'admin', NOW(), 'HRM员工管理'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'hrm:employee:list');
SET @emp_menu := (SELECT menu_id FROM sys_menu WHERE perms = 'hrm:employee:list' LIMIT 1);

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT CONCAT('员工', v.act_name), @emp_menu, v.ord, '', NULL, 1, 0, 'F', '0', '0', v.perm, '#', 'admin', NOW(), ''
FROM (
    SELECT '查询' AS act_name, 1 AS ord, 'hrm:employee:query' AS perm
    UNION ALL SELECT '新增', 2, 'hrm:employee:add'
    UNION ALL SELECT '修改', 3, 'hrm:employee:edit'
    UNION ALL SELECT '删除', 4, 'hrm:employee:remove'
) v
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m WHERE m.perms = v.perm);

-- 2.6 用工关系（5 串：list + query/add/edit/end）
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '用工关系', @hrm_dir, 6, 'employment', 'hrm/employment/index', 1, 0,
       'C', '0', '0', 'hrm:employment:list', 'user', 'admin', NOW(), 'HRM用工关系'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'hrm:employment:list');
SET @empl_menu := (SELECT menu_id FROM sys_menu WHERE perms = 'hrm:employment:list' LIMIT 1);

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT CONCAT('用工', v.act_name), @empl_menu, v.ord, '', NULL, 1, 0, 'F', '0', '0', v.perm, '#', 'admin', NOW(), ''
FROM (
    SELECT '查询' AS act_name, 1 AS ord, 'hrm:employment:query' AS perm
    UNION ALL SELECT '新增', 2, 'hrm:employment:add'
    UNION ALL SELECT '修改', 3, 'hrm:employment:edit'
    UNION ALL SELECT '结束', 4, 'hrm:employment:end'
) v
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m WHERE m.perms = v.perm);

-- 2.7 任职记录（控制器仅 list/query 只读：2 串 + 1 按钮）
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '任职记录', @hrm_dir, 7, 'assignment', 'hrm/assignment/index', 1, 0,
       'C', '0', '0', 'hrm:employee-assignment:list', 'edit', 'admin', NOW(), 'HRM任职记录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'hrm:employee-assignment:list');
SET @asg_menu := (SELECT menu_id FROM sys_menu WHERE perms = 'hrm:employee-assignment:list' LIMIT 1);

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT CONCAT('任职', v.act_name), @asg_menu, v.ord, '', NULL, 1, 0, 'F', '0', '0', v.perm, '#', 'admin', NOW(), ''
FROM (
    SELECT '查询' AS act_name, 1 AS ord, 'hrm:employee-assignment:query' AS perm
) v
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m WHERE m.perms = v.perm);

-- 2.8 人事异动（5 串：list + query/add/approve/execute）
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '人事异动', @hrm_dir, 8, 'change', 'hrm/change/index', 1, 0,
       'C', '0', '0', 'hrm:employee-change:list', 'log', 'admin', NOW(), 'HRM人事异动'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'hrm:employee-change:list');
SET @chg_menu := (SELECT menu_id FROM sys_menu WHERE perms = 'hrm:employee-change:list' LIMIT 1);

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT CONCAT('异动', v.act_name), @chg_menu, v.ord, '', NULL, 1, 0, 'F', '0', '0', v.perm, '#', 'admin', NOW(), ''
FROM (
    SELECT '查询' AS act_name, 1 AS ord, 'hrm:employee-change:query' AS perm
    UNION ALL SELECT '新增', 2, 'hrm:employee-change:add'
    UNION ALL SELECT '审批', 3, 'hrm:employee-change:approve'
    UNION ALL SELECT '执行', 4, 'hrm:employee-change:execute'
) v
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m WHERE m.perms = v.perm);

-- 2.9 合同管理（5 串）
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '合同管理', @hrm_dir, 9, 'contract', 'hrm/contract/index', 1, 0,
       'C', '0', '0', 'hrm:employee-contract:list', 'documentation', 'admin', NOW(), 'HRM合同管理'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'hrm:employee-contract:list');
SET @con_menu := (SELECT menu_id FROM sys_menu WHERE perms = 'hrm:employee-contract:list' LIMIT 1);

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT CONCAT('合同', v.act_name), @con_menu, v.ord, '', NULL, 1, 0, 'F', '0', '0', v.perm, '#', 'admin', NOW(), ''
FROM (
    SELECT '查询' AS act_name, 1 AS ord, 'hrm:employee-contract:query' AS perm
    UNION ALL SELECT '新增', 2, 'hrm:employee-contract:add'
    UNION ALL SELECT '修改', 3, 'hrm:employee-contract:edit'
    UNION ALL SELECT '删除', 4, 'hrm:employee-contract:remove'
) v
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m WHERE m.perms = v.perm);

-- 2.10 技能资格（6 串：list + query/add/edit/remove/verify）
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '技能资格', @hrm_dir, 10, 'skill', 'hrm/skill/index', 1, 0,
       'C', '0', '0', 'hrm:employee-skill:list', 'skill', 'admin', NOW(), 'HRM技能资格'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'hrm:employee-skill:list');
SET @skl_menu := (SELECT menu_id FROM sys_menu WHERE perms = 'hrm:employee-skill:list' LIMIT 1);

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT CONCAT('技能', v.act_name), @skl_menu, v.ord, '', NULL, 1, 0, 'F', '0', '0', v.perm, '#', 'admin', NOW(), ''
FROM (
    SELECT '查询' AS act_name, 1 AS ord, 'hrm:employee-skill:query' AS perm
    UNION ALL SELECT '新增', 2, 'hrm:employee-skill:add'
    UNION ALL SELECT '修改', 3, 'hrm:employee-skill:edit'
    UNION ALL SELECT '删除', 4, 'hrm:employee-skill:remove'
    UNION ALL SELECT '验证', 5, 'hrm:employee-skill:verify'
) v
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m WHERE m.perms = v.perm);

-- 2.11 员工附件（5 串）
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '员工附件', @hrm_dir, 11, 'attachment', 'hrm/attachment/index', 1, 0,
       'C', '0', '0', 'hrm:employee-attachment:list', 'upload', 'admin', NOW(), 'HRM员工附件'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'hrm:employee-attachment:list');
SET @att_menu := (SELECT menu_id FROM sys_menu WHERE perms = 'hrm:employee-attachment:list' LIMIT 1);

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT CONCAT('附件', v.act_name), @att_menu, v.ord, '', NULL, 1, 0, 'F', '0', '0', v.perm, '#', 'admin', NOW(), ''
FROM (
    SELECT '查询' AS act_name, 1 AS ord, 'hrm:employee-attachment:query' AS perm
    UNION ALL SELECT '新增', 2, 'hrm:employee-attachment:add'
    UNION ALL SELECT '修改', 3, 'hrm:employee-attachment:edit'
    UNION ALL SELECT '删除', 4, 'hrm:employee-attachment:remove'
) v
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m WHERE m.perms = v.perm);

-- 2.12 班组分配（5 串）
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '班组分配', @hrm_dir, 12, 'team-assignment', 'hrm/teamAssignment/index', 1, 0,
       'C', '0', '0', 'hrm:employee-team-assignment:list', 'peoples', 'admin', NOW(), 'HRM班组分配'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'hrm:employee-team-assignment:list');
SET @tma_menu := (SELECT menu_id FROM sys_menu WHERE perms = 'hrm:employee-team-assignment:list' LIMIT 1);

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT CONCAT('班组', v.act_name), @tma_menu, v.ord, '', NULL, 1, 0, 'F', '0', '0', v.perm, '#', 'admin', NOW(), ''
FROM (
    SELECT '查询' AS act_name, 1 AS ord, 'hrm:employee-team-assignment:query' AS perm
    UNION ALL SELECT '新增', 2, 'hrm:employee-team-assignment:add'
    UNION ALL SELECT '修改', 3, 'hrm:employee-team-assignment:edit'
    UNION ALL SELECT '删除', 4, 'hrm:employee-team-assignment:remove'
) v
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m WHERE m.perms = v.perm);

-- 2.13 工号序列（3 串：list + query/edit）
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '工号序列', @hrm_dir, 13, 'no-sequence', 'hrm/noSequence/index', 1, 0,
       'C', '0', '0', 'hrm:employee-no-sequence:list', 'validCode', 'admin', NOW(), 'HRM工号序列'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'hrm:employee-no-sequence:list');
SET @nos_menu := (SELECT menu_id FROM sys_menu WHERE perms = 'hrm:employee-no-sequence:list' LIMIT 1);

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT CONCAT('序列', v.act_name), @nos_menu, v.ord, '', NULL, 1, 0, 'F', '0', '0', v.perm, '#', 'admin', NOW(), ''
FROM (
    SELECT '查询' AS act_name, 1 AS ord, 'hrm:employee-no-sequence:query' AS perm
    UNION ALL SELECT '修改', 2, 'hrm:employee-no-sequence:edit'
) v
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m WHERE m.perms = v.perm);

-- 2.14 扩展资料（控制器仅 query/edit 2 串且无 list 端点：菜单自身用 query，按钮仅修改=edit）
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '扩展资料', @hrm_dir, 14, 'extension', 'hrm/extension/index', 1, 0,
       'C', '0', '0', 'hrm:employee-extension:query', 'form', 'admin', NOW(), 'HRM扩展资料'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'hrm:employee-extension:query');
SET @ext_menu := (SELECT menu_id FROM sys_menu WHERE perms = 'hrm:employee-extension:query' LIMIT 1);

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT CONCAT('扩展', v.act_name), @ext_menu, v.ord, '', NULL, 1, 0, 'F', '0', '0', v.perm, '#', 'admin', NOW(), ''
FROM (
    SELECT '修改' AS act_name, 1 AS ord, 'hrm:employee-extension:edit' AS perm
) v
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m WHERE m.perms = v.perm);

-- =====================================================================
-- 段 3：admin 全量授权（目录 + 14 菜单 + 53 按钮；INSERT IGNORE 幂等）
-- =====================================================================
INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, m.menu_id FROM sys_role r CROSS JOIN sys_menu m
WHERE r.role_key = 'admin' AND (m.perms = 'hrm' OR m.perms LIKE 'hrm:%');

-- =====================================================================
-- 段 4：只读后置校验（仅供人工/流水线核对，不改变数据）
-- 预期：perms 总数 68；admin 授权 68；3200–3399 区间 hrm 行 0
-- =====================================================================
SELECT 'perms_total' AS chk, COUNT(*) AS cnt FROM sys_menu WHERE perms LIKE 'hrm%'
UNION ALL
SELECT 'admin_granted', COUNT(*) FROM sys_role_menu rm JOIN sys_menu m ON m.menu_id = rm.menu_id
  WHERE rm.role_id = (SELECT role_id FROM sys_role WHERE role_key = 'admin')
    AND (m.perms = 'hrm' OR m.perms LIKE 'hrm:%')
UNION ALL
SELECT 'fixed_id_conflict', COUNT(*) FROM sys_menu WHERE menu_id BETWEEN 3200 AND 3399 AND perms LIKE 'hrm%';
