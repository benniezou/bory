-- ============================================================================
-- QMS V1.0 —— 隐藏旧「品保管理」菜单（不删除，可逆）
-- 背景：质量管理(QMS)菜单上线后，旧的品保管理(qc)入口隐藏，避免双入口并存。
-- 旧模块代码 (bory-qc) 与 quality_* 表保持不动；如需回滚，执行本文件末尾的还原语句。
-- 幂等：重复执行无副作用。
-- ============================================================================

UPDATE sys_menu SET visible = '1' WHERE menu_id = 3300 OR (parent_id = 0 AND path = 'qc');
UPDATE sys_menu SET visible = '1' WHERE parent_id IN (SELECT x.menu_id FROM (SELECT menu_id FROM sys_menu WHERE parent_id = 0 AND path = 'qc') x);
UPDATE sys_menu SET visible = '1' WHERE parent_id IN (
    SELECT y.menu_id FROM (
        SELECT menu_id FROM sys_menu WHERE parent_id IN (SELECT z.menu_id FROM (SELECT menu_id FROM sys_menu WHERE parent_id = 0 AND path = 'qc') z)
    ) y
);

-- 还原语句（回滚时手工执行）：
-- UPDATE sys_menu SET visible = '0' WHERE menu_id IN (3300);
-- UPDATE sys_menu SET visible = '0' WHERE parent_id IN (SELECT x.menu_id FROM (SELECT menu_id FROM sys_menu WHERE parent_id = 0 AND path = 'qc') x);
-- UPDATE sys_menu SET visible = '0' WHERE parent_id IN (
--     SELECT y.menu_id FROM (
--         SELECT menu_id FROM sys_menu WHERE parent_id IN (SELECT z.menu_id FROM (SELECT menu_id FROM sys_menu WHERE parent_id = 0 AND path = 'qc') z)
--     ) y
-- );
