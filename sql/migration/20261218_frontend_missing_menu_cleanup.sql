-- =============================================================================
-- 20261218_frontend_missing_menu_cleanup.sql
--
-- 背景   : 2026-12-18 登录后出现 SERVICE「页面加载失败」，定位为阶段 01 路由
--          初始化对缺失前端组件抛错，触发点是 sys_menu 中 15 条启用菜单的
--          component 指向当前 bory-ui/src/views 不存在的页面。
--          前端已改为缺失组件占位页兜底；本脚本清理这 15 条失效菜单及其
--          递归子权限（按钮）。
-- 范围   : 按 component 精确匹配 15 条根菜单，并递归收集其全部后代：
--            15 条菜单(C) + 59 条按钮(F) = 74 条 sys_menu 记录。
--          按处理方式区分：
--            - 26 条权限仍被 5 个后端控制器 @PreAuthorize 引用，仅禁用
--              （status='1'）不删除，保留菜单行及其角色授权行。对应 5 个
--              根菜单 + 21 个按钮：
--                print:agent:{list,query,add,edit,reset,remove}
--                production:workcenter:{list,query,add,edit,remove}
--                production:employee:{list,query,add,edit,remove}
--                production:team:{list,query,add,edit,remove}
--                production:operationresource:{list,query,add,edit,remove}
--            - 其余 48 条（10 条菜单 + 38 条按钮）无代码引用，删除菜单并
--              删除对应 sys_role_menu 授权；本地 aerps 实测仅普通角色
--              role_id=2 授予 3414 及其 7 个按钮，共 8 条，均属此 48 条。
--          不修改业务表、字典、编码规则；qms:patrol 关联字典/编码规则等
--          仍见 20261216_qms_patrol_cleanup.sql。
-- 注意   : asset/inspection/index 可对应现存 eam/inspection/index，
--          print/agent/index 可对应现存 print/agent/printer/index；
--          本脚本按当前 component 匹配，不自动改路径。若要保留这两个入口，
--          请先修改 component 指向现存页面，再重新运行预检（已修复的菜单
--          不会被本脚本处理）。
-- 过滤   : sys_menu.status='1' 禁用后，sys_menu 树查询（status=0）与权限
--          查询（m.status='0'）都不会返回这些菜单/权限；角色授权行保留，
--          后续补齐前端或恢复使用时可改回 status='0'。
-- 执行前 : 1) 备份 aerps（deploy/scripts/backup.sh）；
--          2) 先只运行第 1 段只读预检并核对清单。
-- 备份   : 首次执行将全部 74 条目标菜单固定写入
--          bak_20261218_missing_menu_sys_menu，将对应角色授权写入
--          bak_20261218_missing_menu_role_menu；重放不覆盖首次快照。
-- 幂等   : 备份表 CREATE TABLE IF NOT EXISTS；禁用按 disposition='disable'
--          执行（重放影响 0 行）；删除按 disposition='delete' 执行（重放删除
--          0 行）。重放时预检仅剩保留的 26 条禁用记录，属于正常现象。
-- 回滚   : 见文末注释。
-- =============================================================================
SET NAMES utf8mb4;

-- =============================================================================
-- 1) 只读预检
-- =============================================================================
DROP TEMPORARY TABLE IF EXISTS tmp_20261218_missing_menu_roots;
CREATE TEMPORARY TABLE tmp_20261218_missing_menu_roots (
    component VARCHAR(255) NOT NULL,
    PRIMARY KEY (component)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

INSERT INTO tmp_20261218_missing_menu_roots (component) VALUES
    ('asset/inspection/index'),
    ('qms/standard/patrol/index'),
    ('production/mes/operation/index'),
    ('production/mes/routing/index'),
    ('production/mes/woOperation/index'),
    ('production/mes/dispatch/index'),
    ('production/mes/execution/index'),
    ('production/mes/mold/index'),
    ('production/mes/exception/index'),
    ('production/mes/trace/index'),
    ('print/agent/index'),
    ('production/workcenter/index'),
    ('production/employee/index'),
    ('production/team/index'),
    ('production/operationresource/index');

-- 1.1 命中根菜单：首次执行预期 15 行；重放时预期 5 行（保留的禁用菜单）
SELECT m.menu_id, m.menu_name, m.parent_id, m.menu_type, m.component, m.perms, m.visible, m.status
FROM sys_menu m
JOIN tmp_20261218_missing_menu_roots r ON r.component = m.component
ORDER BY m.menu_id;

-- 仍被后端控制器 @PreAuthorize 引用的权限：仅禁用不删除
DROP TEMPORARY TABLE IF EXISTS tmp_20261218_active_backend_perms;
CREATE TEMPORARY TABLE tmp_20261218_active_backend_perms (
    perms VARCHAR(100) NOT NULL,
    PRIMARY KEY (perms)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

INSERT INTO tmp_20261218_active_backend_perms (perms) VALUES
    ('print:agent:list'),
    ('print:agent:query'),
    ('print:agent:add'),
    ('print:agent:edit'),
    ('print:agent:reset'),
    ('print:agent:remove'),
    ('production:workcenter:list'),
    ('production:workcenter:query'),
    ('production:workcenter:add'),
    ('production:workcenter:edit'),
    ('production:workcenter:remove'),
    ('production:employee:list'),
    ('production:employee:query'),
    ('production:employee:add'),
    ('production:employee:edit'),
    ('production:employee:remove'),
    ('production:team:list'),
    ('production:team:query'),
    ('production:team:add'),
    ('production:team:edit'),
    ('production:team:remove'),
    ('production:operationresource:list'),
    ('production:operationresource:query'),
    ('production:operationresource:add'),
    ('production:operationresource:edit'),
    ('production:operationresource:remove');

-- 收集 15 条根菜单及其全部后代
DROP TEMPORARY TABLE IF EXISTS tmp_20261218_missing_menu_targets;
CREATE TEMPORARY TABLE tmp_20261218_missing_menu_targets (
    menu_id BIGINT NOT NULL,
    parent_id BIGINT NOT NULL,
    menu_name VARCHAR(50) DEFAULT NULL,
    menu_type CHAR(1) DEFAULT NULL,
    component VARCHAR(255) DEFAULT NULL,
    perms VARCHAR(100) DEFAULT NULL,
    depth INT NOT NULL,
    disposition VARCHAR(8) NOT NULL DEFAULT 'delete',
    PRIMARY KEY (menu_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

INSERT INTO tmp_20261218_missing_menu_targets
    (menu_id, parent_id, menu_name, menu_type, component, perms, depth)
WITH RECURSIVE menu_tree AS (
    SELECT m.menu_id, m.parent_id, m.menu_name, m.menu_type, m.component, m.perms, 0 AS depth
    FROM sys_menu m
    JOIN tmp_20261218_missing_menu_roots r ON r.component = m.component
    UNION ALL
    SELECT c.menu_id, c.parent_id, c.menu_name, c.menu_type, c.component, c.perms, t.depth + 1
    FROM sys_menu c
    JOIN menu_tree t ON c.parent_id = t.menu_id
)
SELECT menu_id, parent_id, menu_name, menu_type, component, perms, depth
FROM menu_tree;

UPDATE tmp_20261218_missing_menu_targets t
JOIN tmp_20261218_active_backend_perms a ON a.perms = t.perms
SET t.disposition = 'disable';

-- 1.2 待处理明细：disposition=disable 仅禁用保留，delete 删除
SELECT t.menu_id, t.parent_id, t.menu_name, t.menu_type, t.component, t.perms, t.depth, t.disposition
FROM tmp_20261218_missing_menu_targets t
ORDER BY t.depth, t.disposition, t.parent_id, t.menu_id;

-- 1.3 目标汇总（首次执行参考值：roots=15、descendant_buttons=59、targets=74、
--     disable_keep=26、delete_menu=48；重放时仅剩保留的 26 条）
SELECT
    COUNT(*) AS targets,
    SUM(CASE WHEN t.depth = 0 THEN 1 ELSE 0 END) AS roots,
    SUM(CASE WHEN t.depth > 0 THEN 1 ELSE 0 END) AS descendant_buttons,
    SUM(CASE WHEN t.disposition = 'disable' THEN 1 ELSE 0 END) AS disable_keep,
    SUM(CASE WHEN t.disposition = 'delete' THEN 1 ELSE 0 END) AS delete_menu
FROM tmp_20261218_missing_menu_targets t;

SELECT 'delete_role_menu' AS chk, COUNT(*) AS cnt, 8 AS expect_ref_local
FROM sys_role_menu rm
JOIN tmp_20261218_missing_menu_targets t ON t.menu_id = rm.menu_id
WHERE t.disposition = 'delete';

SELECT 'keep_role_menu' AS chk, COUNT(*) AS cnt, 0 AS expect_ref_local
FROM sys_role_menu rm
JOIN tmp_20261218_missing_menu_targets t ON t.menu_id = rm.menu_id
WHERE t.disposition = 'disable';

-- 1.3.1 仅禁用保留的菜单/权限明细（首次执行预期 26 行）
SELECT t.menu_id, t.parent_id, t.menu_name, t.menu_type, t.perms, t.depth
FROM tmp_20261218_missing_menu_targets t
WHERE t.disposition = 'disable'
ORDER BY t.perms;

-- 1.4 目标菜单的角色授权明细（delete 将删除，disable 保留）
SELECT rm.role_id, r.role_name, rm.menu_id, t.disposition
FROM sys_role_menu rm
JOIN tmp_20261218_missing_menu_targets t ON t.menu_id = rm.menu_id
LEFT JOIN sys_role r ON r.role_id = rm.role_id
ORDER BY t.disposition, rm.role_id, rm.menu_id;

-- =============================================================================
-- 2) 首次执行快照备份（永久表；仅在首次执行时捕获，重放不覆盖）
-- =============================================================================
CREATE TABLE IF NOT EXISTS bak_20261218_missing_menu_sys_menu AS
SELECT m.*
FROM sys_menu m
JOIN tmp_20261218_missing_menu_targets t ON t.menu_id = m.menu_id;

CREATE TABLE IF NOT EXISTS bak_20261218_missing_menu_role_menu AS
SELECT rm.*
FROM sys_role_menu rm
JOIN bak_20261218_missing_menu_sys_menu b ON b.menu_id = rm.menu_id;

SELECT 'bak_sys_menu' AS chk, COUNT(*) AS cnt, 74 AS expect_ref_first_run
FROM bak_20261218_missing_menu_sys_menu;

SELECT 'bak_role_menu' AS chk, COUNT(*) AS cnt, 8 AS expect_ref_local
FROM bak_20261218_missing_menu_role_menu;

-- =============================================================================
-- 3) 单事务清理：后端引用权限仅禁用，其余删除
-- =============================================================================
START TRANSACTION;

-- 清理前计数（首次执行参考：26 / 48 / 8；重放为 0 / 0 / 0）
SELECT COUNT(*) AS pre_disable_pending
FROM sys_menu m
JOIN tmp_20261218_missing_menu_targets t ON t.menu_id = m.menu_id
WHERE t.disposition = 'disable'
  AND COALESCE(m.status, '0') <> '1';

SELECT COUNT(*) AS pre_delete_sys_menu
FROM sys_menu m
JOIN tmp_20261218_missing_menu_targets t ON t.menu_id = m.menu_id
WHERE t.disposition = 'delete';

SELECT COUNT(*) AS pre_delete_role_menu
FROM sys_role_menu rm
JOIN tmp_20261218_missing_menu_targets t ON t.menu_id = rm.menu_id
WHERE t.disposition = 'delete';

-- 3.1 仍被后端引用的 26 条：仅 status 置 '1' 禁用，保留菜单与角色授权行
UPDATE sys_menu m
JOIN tmp_20261218_missing_menu_targets t ON t.menu_id = m.menu_id
SET m.status = '1'
WHERE t.disposition = 'disable'
  AND COALESCE(m.status, '0') <> '1';
SELECT ROW_COUNT() AS disabled_sys_menu;

-- 3.2 其余 48 条：先删角色关联，再删菜单（sys_role_menu 无外键，避免孤儿授权）
DELETE rm
FROM sys_role_menu rm
JOIN tmp_20261218_missing_menu_targets t ON t.menu_id = rm.menu_id
WHERE t.disposition = 'delete';
SELECT ROW_COUNT() AS deleted_sys_role_menu;

DELETE m
FROM sys_menu m
JOIN tmp_20261218_missing_menu_targets t ON t.menu_id = m.menu_id
WHERE t.disposition = 'delete';
SELECT ROW_COUNT() AS deleted_sys_menu;

-- 核对行数后提交；如核对异常请执行 ROLLBACK
COMMIT;

-- =============================================================================
-- 4) 清理后校验（参考值为本地 aerps 首次执行结果）
-- =============================================================================
SELECT 'remaining_enabled_roots' AS chk, COUNT(*) AS cnt, 0 AS expect_ref
FROM sys_menu m
JOIN tmp_20261218_missing_menu_roots r ON r.component = m.component
WHERE COALESCE(m.status, '0') <> '1';

SELECT 'remaining_enabled_targets_by_backup' AS chk, COUNT(*) AS cnt, 0 AS expect_ref
FROM sys_menu m
JOIN bak_20261218_missing_menu_sys_menu b ON b.menu_id = m.menu_id
WHERE COALESCE(m.status, '0') <> '1';

SELECT 'remaining_disabled_targets_by_backup' AS chk, COUNT(*) AS cnt, 26 AS expect_ref
FROM sys_menu m
JOIN bak_20261218_missing_menu_sys_menu b ON b.menu_id = m.menu_id
WHERE m.status = '1';

SELECT 'remaining_targets_by_backup' AS chk, COUNT(*) AS cnt, 26 AS expect_ref
FROM sys_menu m
JOIN bak_20261218_missing_menu_sys_menu b ON b.menu_id = m.menu_id;

-- 仅禁用菜单保留角色授权；本地 aerps 该 26 条无角色授权，预期 0。
-- 其他环境若曾给普通角色授予这些权限，此值会 > 0，属于保留禁用的正常结果。
SELECT 'remaining_role_menu_by_backup' AS chk, COUNT(*) AS cnt, 0 AS expect_ref_local
FROM sys_role_menu rm
JOIN bak_20261218_missing_menu_sys_menu b ON b.menu_id = rm.menu_id;

DROP TEMPORARY TABLE IF EXISTS tmp_20261218_missing_menu_targets;
DROP TEMPORARY TABLE IF EXISTS tmp_20261218_active_backend_perms;
DROP TEMPORARY TABLE IF EXISTS tmp_20261218_missing_menu_roots;

-- =============================================================================
-- 5) 回滚（仅在需要恢复时手工执行，先核对备份表行数）
-- =============================================================================
-- START TRANSACTION;
-- INSERT IGNORE INTO sys_menu
-- SELECT * FROM bak_20261218_missing_menu_sys_menu;
-- UPDATE sys_menu m
-- JOIN bak_20261218_missing_menu_sys_menu b ON b.menu_id = m.menu_id
-- SET m.status = b.status;
-- INSERT IGNORE INTO sys_role_menu
-- SELECT * FROM bak_20261218_missing_menu_role_menu;
-- COMMIT;
