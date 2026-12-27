-- =============================================================================
-- 20261222_plm_menu_cleanup.sql
--
-- 背景   : 项目管理(menu_id=3761)下保留了 12 条 visible=1 的旧平铺菜单，侧边栏
--          不显示但挂着全部 F 类按钮权限，造成后台“菜单管理里功能很多、实际
--          侧边栏页面很少”。按 2026-12-09 新建的目录结构(档案管理 3900 /
--          计划与任务 3911 / 预算与成本 3920 / 质量与风险 3930 / 项目基础配置
--          3950)收敛为一套：
--            - 8 条与可见子页组件完全相同的重复隐藏入口：删除；
--            - 3763 项目档案(已被 项目列表 3901 + 项目详情 3960 取代)、
--              3770 任务中心(已被 项目任务 3913 + 工时登记 3916 等取代)：删除；
--            - 3762 项目工作台 为独有入口：恢复 visible='0' 显示；
--            - 3960 项目详情 保持隐藏（/project/detail/:id 详情路由，由列表页跳转）。
-- 范围   : sys_menu 10 条隐藏旧菜单删除 + 其下 53 个 F 按钮改挂到可见子页
--          + 1 条(3762)恢复显示；删除 sys_role_menu 中对应授权行（本地 aerps
--          实测 0 行）。不修改业务表、字典、编码规则。
-- 按钮迁移: 旧父级 -> 新父级（按钮 menu_id 不变，perms/path 不变）
--            3780 预算中心 -> 3921 项目预算      6 个 pm:budget:*
--            3787 成本管理 -> 3922 项目成本      6 个 pm:cost:*
--            3794 需求管理 -> 3932 项目需求      4 个 pm:requirement:*
--            3810 问题变更 -> 3931 项目问题      5 个 pm:issue:*
--            3816 交付物   -> 3933 项目交付物    6 个 pm:deliverable:*
--            3823 文件中心 -> 3940 项目文件中心  7 个 pm:file:*（含 4501 安全扫描回写）
--            3830 结项管理 -> 3935 项目结项      4 个 pm:closure:*
--            3763 项目档案 -> 3901 项目列表      6 个 pm:project:*
--            3770 任务中心 -> 3913 项目任务      9 个 pm:task:*
--            3835 项目变更    无按钮，直接删除
--          各页 *:list 权限保留在可见子页(3901/3913/3921/3922/3931/3932/3933/
--          3935/3940)上，登录鉴权与角色授权不受影响。
-- 执行前 : 1) 备份 aerps（deploy/scripts/backup.sh）；
--          2) 先只运行第 1 段只读预检并核对清单；
--          3) 通过 deploy/scripts/register-migration.sh 登记到
--             sys_schema_migration 后再执行。
-- 备份   : 首次执行将涉及行（10 条待删菜单 + 53 个按钮 + 3762 改前快照 = 64 行）
--          固定写入 bak_20261222_plm_menu_cleanup_sys_menu，对应角色授权写入
--          bak_20261222_plm_menu_cleanup_role_menu；重放不覆盖首次快照。
-- 幂等   : 备份表 CREATE TABLE IF NOT EXISTS；按钮改挂按 parent_id=旧父级 限定
--          （重放影响 0 行）；3762 恢复限定 visible='1'（重放 0 行）；删除按
--          menu_id IN (...) 且无子节点残留 执行（重放 0 行）。
-- 回滚   : 见文末注释。
-- =============================================================================
SET NAMES utf8mb4;

-- =============================================================================
-- 1) 只读预检
-- =============================================================================
DROP TEMPORARY TABLE IF EXISTS tmp_20261222_plm_menu_map;
CREATE TEMPORARY TABLE tmp_20261222_plm_menu_map (
    old_parent BIGINT NOT NULL,
    new_parent BIGINT NOT NULL,
    PRIMARY KEY (old_parent)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

INSERT INTO tmp_20261222_plm_menu_map (old_parent, new_parent) VALUES
    (3780, 3921),
    (3787, 3922),
    (3794, 3932),
    (3810, 3931),
    (3816, 3933),
    (3823, 3940),
    (3830, 3935),
    (3763, 3901),
    (3770, 3913);

DROP TEMPORARY TABLE IF EXISTS tmp_20261222_plm_delete_ids;
CREATE TEMPORARY TABLE tmp_20261222_plm_delete_ids (
    menu_id BIGINT NOT NULL,
    PRIMARY KEY (menu_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

INSERT INTO tmp_20261222_plm_delete_ids (menu_id) VALUES
    (3780), (3787), (3794), (3810), (3835),
    (3816), (3823), (3830), (3763), (3770);

-- 1.1 待删旧菜单当前状态（首次执行预期 10 行，重放预期 0 行）
SELECT m.menu_id, m.parent_id, m.menu_name, m.path, m.component, m.perms, m.visible, m.status
FROM sys_menu m
JOIN tmp_20261222_plm_delete_ids d ON d.menu_id = m.menu_id
ORDER BY m.menu_id;

-- 1.2 按钮改挂明细（首次执行预期 53 行：old_parent=当前父级、new_parent=目标）
SELECT c.menu_id AS btn_id, c.menu_name, c.perms, c.parent_id AS old_parent, mp.new_parent
FROM sys_menu c
JOIN tmp_20261222_plm_menu_map mp ON mp.old_parent = c.parent_id
WHERE c.menu_type = 'F'
ORDER BY mp.old_parent, c.menu_id;

-- 1.3 目标汇总（临时表不可在同一语句内重复引用，分四条统计）
--     首次参考：10 / 53 / 1 / 0；重放参考：0 / 0 / 0 / 0
SELECT 'delete_menus' AS item, COUNT(*) AS cnt, 'first: 10' AS expect_ref
FROM sys_menu m
JOIN tmp_20261222_plm_delete_ids d ON d.menu_id = m.menu_id;

SELECT 'reparent_pending_buttons' AS item, COUNT(*) AS cnt, 'first: 53' AS expect_ref
FROM sys_menu c
JOIN tmp_20261222_plm_menu_map mp ON mp.old_parent = c.parent_id
WHERE c.menu_type = 'F';

SELECT 'restore_pending_workbench' AS item, COUNT(*) AS cnt, 'first: 1' AS expect_ref
FROM sys_menu
WHERE menu_id = 3762 AND visible = '1';

SELECT 'delete_role_menu' AS item, COUNT(*) AS cnt, 'first: 0' AS expect_ref_local
FROM sys_role_menu rm
JOIN tmp_20261222_plm_delete_ids d ON d.menu_id = rm.menu_id;

-- 1.4 隐藏旧菜单/按钮的角色授权明细（本地 aerps 预期 0 行）
SELECT rm.role_id, r.role_name, rm.menu_id
FROM sys_role_menu rm
JOIN sys_menu m ON m.menu_id = rm.menu_id
LEFT JOIN sys_role r ON r.role_id = rm.role_id
JOIN tmp_20261222_plm_delete_ids d
  ON d.menu_id = m.menu_id OR d.menu_id = m.parent_id
ORDER BY rm.role_id, rm.menu_id;

-- 1.5 新父级可见性核对（预期 9 行均 visible='0'、status='0'）
SELECT m.menu_id, m.parent_id, m.menu_name, m.component, m.perms, m.visible, m.status
FROM sys_menu m
WHERE m.menu_id IN (SELECT new_parent FROM tmp_20261222_plm_menu_map)
ORDER BY m.menu_id;

-- =============================================================================
-- 2) 首次执行快照备份（永久表；仅首次捕获，重放不覆盖）
-- =============================================================================
CREATE TABLE IF NOT EXISTS bak_20261222_plm_menu_cleanup_sys_menu AS
SELECT m.*
FROM sys_menu m
WHERE m.menu_id IN (3762, 3780, 3787, 3794, 3810, 3835, 3816, 3823, 3830, 3763, 3770)
   OR m.parent_id IN (3780, 3787, 3794, 3810, 3835, 3816, 3823, 3830, 3763, 3770);

CREATE TABLE IF NOT EXISTS bak_20261222_plm_menu_cleanup_role_menu AS
SELECT rm.*
FROM sys_role_menu rm
JOIN bak_20261222_plm_menu_cleanup_sys_menu b ON b.menu_id = rm.menu_id;

SELECT 'bak_sys_menu' AS chk, COUNT(*) AS cnt, 64 AS expect_ref_first_run
FROM bak_20261222_plm_menu_cleanup_sys_menu;

SELECT 'bak_role_menu' AS chk, COUNT(*) AS cnt, 0 AS expect_ref_local
FROM bak_20261222_plm_menu_cleanup_role_menu;

-- =============================================================================
-- 3) 单事务清理：按钮改挂 -> 恢复工作台显示 -> 删除旧菜单
-- =============================================================================
START TRANSACTION;

-- 3.1 按钮改挂到可见子页（首次 53 行，重放 0 行）
UPDATE sys_menu m
JOIN tmp_20261222_plm_menu_map mp ON mp.old_parent = m.parent_id
SET m.parent_id = mp.new_parent
WHERE m.menu_type = 'F';
SELECT ROW_COUNT() AS reparented_buttons;

-- 3.2 项目工作台恢复显示（首次 1 行，重放 0 行）
UPDATE sys_menu
SET visible = '0'
WHERE menu_id = 3762
  AND visible = '1';
SELECT ROW_COUNT() AS restored_workbench;

-- 3.3 删除旧菜单的角色授权（本地 0 行；先删关联避免孤儿授权）
DELETE rm
FROM sys_role_menu rm
JOIN tmp_20261222_plm_delete_ids d ON d.menu_id = rm.menu_id;
SELECT ROW_COUNT() AS deleted_sys_role_menu;

-- 3.4 仅当无子节点残留时删除旧菜单，避免产生孤儿按钮
DROP TEMPORARY TABLE IF EXISTS tmp_20261222_plm_blocked_parents;
CREATE TEMPORARY TABLE tmp_20261222_plm_blocked_parents (
    parent_id BIGINT NOT NULL,
    PRIMARY KEY (parent_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

INSERT INTO tmp_20261222_plm_blocked_parents (parent_id)
SELECT DISTINCT c.parent_id
FROM sys_menu c
JOIN tmp_20261222_plm_delete_ids d ON d.menu_id = c.parent_id;

DELETE m
FROM sys_menu m
JOIN tmp_20261222_plm_delete_ids d ON d.menu_id = m.menu_id
LEFT JOIN tmp_20261222_plm_blocked_parents b ON b.parent_id = m.menu_id
WHERE b.parent_id IS NULL;
SELECT ROW_COUNT() AS deleted_sys_menu;

-- 核对行数：首次预期 53 / 1 / 0 / 10，重放预期 0 / 0 / 0 / 0
-- 若核对异常请执行 ROLLBACK 并排查 blocked_parents 是否非空
SELECT COUNT(*) AS blocked_parents_cnt FROM tmp_20261222_plm_blocked_parents;

COMMIT;

-- =============================================================================
-- 4) 清理后校验（参考值为本地 aerps 首次执行结果）
-- =============================================================================
-- 4.1 项目管理直属仍隐藏的菜单：预期仅 1 行（3960 项目详情）
SELECT menu_id, menu_name, path, perms, visible
FROM sys_menu
WHERE parent_id = 3761 AND visible = '1'
ORDER BY order_num, menu_id;

-- 4.2 10 条旧菜单残留：预期 0
SELECT 'residual_old_menus' AS chk, COUNT(*) AS cnt, 0 AS expect_ref
FROM sys_menu m
JOIN tmp_20261222_plm_delete_ids d ON d.menu_id = m.menu_id;

-- 4.3 按钮归属：预期 3901=6、3913=9、3921=6、3922=6、3931=5、3932=4、3933=6、3935=4、3940=7
SELECT parent_id, COUNT(*) AS btn_cnt
FROM sys_menu
WHERE menu_type = 'F'
  AND parent_id IN (SELECT new_parent FROM tmp_20261222_plm_menu_map)
GROUP BY parent_id
ORDER BY parent_id;

SELECT 'reparented_buttons_total' AS chk, COUNT(*) AS cnt, 53 AS expect_ref
FROM sys_menu
WHERE menu_type = 'F'
  AND parent_id IN (SELECT new_parent FROM tmp_20261222_plm_menu_map);

-- 4.4 孤儿按钮：预期 0
SELECT 'orphan_buttons' AS chk, COUNT(*) AS cnt, 0 AS expect_ref
FROM sys_menu m
LEFT JOIN sys_menu p ON p.menu_id = m.parent_id
WHERE m.parent_id <> 0 AND p.menu_id IS NULL;

-- 4.5 项目工作台显示状态：预期 visible='0'
SELECT menu_id, menu_name, visible, status FROM sys_menu WHERE menu_id = 3762;

-- 4.6 快照回查：53 个按钮全部保留，parent_id 已由旧父级迁到新父级
SELECT b.parent_id AS old_parent, m.parent_id AS new_parent, COUNT(*) AS cnt
FROM bak_20261222_plm_menu_cleanup_sys_menu b
JOIN sys_menu m ON m.menu_id = b.menu_id
WHERE b.menu_type = 'F'
GROUP BY b.parent_id, m.parent_id
ORDER BY b.parent_id;

DROP TEMPORARY TABLE IF EXISTS tmp_20261222_plm_blocked_parents;
DROP TEMPORARY TABLE IF EXISTS tmp_20261222_plm_delete_ids;
DROP TEMPORARY TABLE IF EXISTS tmp_20261222_plm_menu_map;

-- =============================================================================
-- 5) 回滚（仅在需要恢复时手工执行，先核对备份表行数）
-- =============================================================================
-- START TRANSACTION;
-- -- 还原 10 条被删旧菜单
-- INSERT IGNORE INTO sys_menu
-- SELECT * FROM bak_20261222_plm_menu_cleanup_sys_menu WHERE menu_type = 'C';
-- -- 还原按钮旧父级与 3762 改前 visible
-- UPDATE sys_menu m
-- JOIN bak_20261222_plm_menu_cleanup_sys_menu b ON b.menu_id = m.menu_id
-- SET m.parent_id = b.parent_id, m.visible = b.visible
-- WHERE m.menu_type IN ('C', 'F');
-- -- 还原角色授权
-- INSERT IGNORE INTO sys_role_menu
-- SELECT * FROM bak_20261222_plm_menu_cleanup_role_menu;
-- COMMIT;
