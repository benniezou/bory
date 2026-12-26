-- ============================================================================
-- 20261226_eam_b6b_menu_restructure.sql
-- EAM-00-B B6b（方案 A 全域收敛）：设备管理菜单归口 + insp/maint 权限前缀收敛
--   背景：insp 统一引擎与 eam_maintenance_* 保养引擎的权限前缀/URL 已由
--         B6b-T1 后端收敛为 eam:insp:* / eam:maint:* 与 /eam/insp* / /eam/maint*，
--         前端页面目录已迁至 views/eam/*（提交随本批）。本脚本同步 DB 菜单面。
--   变更：
--     1) 设备管理(3667) 自 资产管理(3410) 下提升为顶级目录（order_num=9，
--        位于财务管理 7 与生产管理 10 之间）；3667 已授权 2199000000000000016，
--        提升不影响其可见性。
--     2) 点检引擎 5 个页面菜单（7901/7902/7903/7904/7931）自 行政管理(4653)
--        迁入 设备管理(3667)，order_num 31-35；其下 F 按钮随行不受影响。
--     3) 授权补偿：insp 菜单现有授权角色 2199000000000000023/24（人事主管/人事）
--        补 3667 父级授权 2 条，否则重挂父级后菜单树断链不可见。
--     4) perms 前缀收敛：gad:insp:% -> eam:insp:%（18 行：5 C + 13 F）；
--        gad:eam:maint:list -> eam:maint:list（3 行：7921/7922/7923）。
--     5) component 路径收敛：gad/insp/* -> eam/insp/*（5 行）、
--        gad/eam/maint/* -> eam/maint/*（3 行）、
--        gad/eam/overview|equipment -> eam/overview|equipment（3668/3669/3674）。
--   不做：menu_name 不改（巡检*文案随 EAM 文案批次统一）；4653 的目录级
--         perms='gad' 保留（行政域自身标记）；维修/校准空壳菜单已随 Q4 清退。
--   幂等：UPDATE 按新值命中 0 行、INSERT IGNORE 重复执行无副作用。
--   回滚：见文末 UPDATE/DELETE 逆操作（快照取自 2026-12-26 现库）。
--   登记：./deploy/scripts/register-migration.sh \
--           sql/migration/20261226_eam_b6b_menu_restructure.sql \
--           "B6b 设备管理菜单归口与 insp/maint 权限前缀收敛"
-- ============================================================================
SET NAMES utf8mb4;

-- ============ 0. 执行前只读核查（期望值见注释，不符先停下人工核对） ============
-- 期望：gad_insp_perms=18
SELECT COUNT(*) AS gad_insp_perms FROM sys_menu WHERE perms LIKE 'gad:insp:%';
-- 期望：maint_list_perms=3
SELECT COUNT(*) AS maint_list_perms FROM sys_menu WHERE perms = 'gad:eam:maint:list';
-- 期望：gad_components=11（insp 5 + maint 3 + 3668/3669/3674）
SELECT COUNT(*) AS gad_components FROM sys_menu
WHERE component LIKE 'gad/insp/%' OR component LIKE 'gad/eam/%';
-- 期望：3667 当前父级=3410、insp 5 页当前父级=4653
SELECT menu_id, parent_id, order_num FROM sys_menu
WHERE menu_id IN (3667, 7901, 7902, 7903, 7904, 7931) ORDER BY menu_id;

-- ============ 1. 设备管理提升为顶级目录 ============
UPDATE sys_menu SET parent_id = 0, order_num = 9 WHERE menu_id = 3667;

-- ============ 2. 点检引擎页面菜单迁入设备管理 ============
UPDATE sys_menu SET parent_id = 3667, order_num = 31 WHERE menu_id = 7901;
UPDATE sys_menu SET parent_id = 3667, order_num = 32 WHERE menu_id = 7902;
UPDATE sys_menu SET parent_id = 3667, order_num = 33 WHERE menu_id = 7903;
UPDATE sys_menu SET parent_id = 3667, order_num = 34 WHERE menu_id = 7904;
UPDATE sys_menu SET parent_id = 3667, order_num = 35 WHERE menu_id = 7931;

-- ============ 3. 授权补偿（insp 现授权角色补父级 3667） ============
INSERT IGNORE INTO sys_role_menu (role_id, menu_id) VALUES
(2199000000000000023, 3667),
(2199000000000000024, 3667);

-- ============ 4. 权限前缀收敛 ============
UPDATE sys_menu SET perms = REPLACE(perms, 'gad:insp:', 'eam:insp:')
WHERE perms LIKE 'gad:insp:%';

UPDATE sys_menu SET perms = 'eam:maint:list'
WHERE perms = 'gad:eam:maint:list';

-- ============ 5. 组件路径收敛 ============
UPDATE sys_menu SET component = REPLACE(component, 'gad/insp/', 'eam/insp/')
WHERE component LIKE 'gad/insp/%';

UPDATE sys_menu SET component = REPLACE(component, 'gad/eam/', 'eam/')
WHERE component LIKE 'gad/eam/%';

-- ============ 6. 执行后核验（期望全部为 0 / 2 / 3667） ============
SELECT COUNT(*) AS resid_perms FROM sys_menu WHERE perms LIKE 'gad:insp:%' OR perms = 'gad:eam:maint:list';
SELECT COUNT(*) AS resid_components FROM sys_menu WHERE component LIKE 'gad/insp/%' OR component LIKE 'gad/eam/%';
SELECT COUNT(*) AS comp_grants FROM sys_role_menu WHERE menu_id = 3667 AND role_id IN (2199000000000000023, 2199000000000000024);
SELECT menu_id, parent_id, order_num FROM sys_menu
WHERE menu_id IN (3667, 7901, 7902, 7903, 7904, 7931) ORDER BY menu_id;

-- ============================================================================
-- 回滚（按需手工执行，恢复 2026-12-26 现库快照）
-- ----------------------------------------------------------------------------
-- UPDATE sys_menu SET parent_id = 3410, order_num = 60 WHERE menu_id = 3667;
-- UPDATE sys_menu SET parent_id = 4653, order_num = 41 WHERE menu_id = 7901;
-- UPDATE sys_menu SET parent_id = 4653, order_num = 42 WHERE menu_id = 7902;
-- UPDATE sys_menu SET parent_id = 4653, order_num = 43 WHERE menu_id = 7903;
-- UPDATE sys_menu SET parent_id = 4653, order_num = 44 WHERE menu_id = 7904;
-- UPDATE sys_menu SET parent_id = 4653, order_num = 44 WHERE menu_id = 7931;
-- DELETE FROM sys_role_menu WHERE menu_id = 3667 AND role_id IN (2199000000000000023, 2199000000000000024);
-- UPDATE sys_menu SET perms = REPLACE(perms, 'eam:insp:', 'gad:insp:') WHERE perms LIKE 'eam:insp:%';
-- UPDATE sys_menu SET perms = 'gad:eam:maint:list' WHERE menu_id IN (7921, 7922, 7923);
-- UPDATE sys_menu SET component = REPLACE(component, 'eam/insp/', 'gad/insp/') WHERE component LIKE 'eam/insp/%';
-- UPDATE sys_menu SET component = CONCAT('gad/', component) WHERE menu_id IN (3668, 3669, 3674, 7921, 7922, 7923);
-- （迁移后这 6 行为 eam/overview/dashboard/index、eam/equipment/index、
--   eam/overview/statistics/index、eam/maint/standard|plan|task/index，
--   加 gad/ 前缀即恢复原值）
-- ============================================================================
