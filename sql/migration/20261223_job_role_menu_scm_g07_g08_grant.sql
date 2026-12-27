-- ============================================================================
-- 20261223_job_role_menu_scm_g07_g08_grant.sql
-- 岗位角色补齐 SCM G07 供应商资质 / G08 供应商物料与供货资格菜单权限（增量）
--
-- 一、背景与范围
--   P3 岗位权限矩阵（20261223_job_role_menu_matrix.sql）于 2026-12-23 11:32 落地后，
--   SCM G07/G08 种子迁移（11:36 / 11:49）向 2137 供应商档案页面新增 36 个权限按钮
--   （menu_id 202612221600100851 ~ 202612221600100886），原矩阵未覆盖。
--   本脚本仅向以下 6 个岗位角色增量补齐 110 条 sys_role_menu 映射：
--   - 生管 (pmc): +12 -> 200
--   - 采购 (buyer): +24 -> 129
--   - iqc (iqc): +12 -> 77
--   - 品质主管 (qa_manager): +14 -> 148
--   - 资材主管 (material_manager): +36 -> 366
--   - 进口关务 (import_customs): +12 -> 95
--   不触碰 admin/common/dev/ops/salesperson/sales_manager 及既有 20 岗位已授予的 4683 条映射。
--
-- 二、授权边界
--   - pmc / iqc / import_customs：仅列表/查询只读权限（12 项）。
--   - buyer：可维护供应商资质档案（新增/修改/提交）、供应商物料合作（全量 7 项）、
--     供货资格申请（申请/修改/提交/取消）；排除资质类型和资质规则的增改启停 8 项，
--     以及供应商资质审核/生效、供货资格申请审核/生效 4 项。
--   - qa_manager：只读权限 12 项 + 供应商资质审核(supplier:qualification:review)、
--     供货资格申请审核(supplier:supply:review)；不含生效权限。
--   - material_manager：全部 36 项（不授予 supplier:contact:unmask）。
--   - 不新增任何敏感明文查看权限。
--
-- 三、幂等策略
--   INSERT ... SELECT ... WHERE NOT EXISTS ((role_id, menu_id))，仅匹配启用角色/菜单
--   （sys_role.del_flag='0' AND status='0'、sys_menu.status='0'）；重复执行影响 0 行。
--   已有手工授予的行不会被删除。
--
-- 四、回滚（人工确认后执行，默认不执行；仅删除本脚本涉及的 36 个按钮映射）
--   DELETE rm FROM sys_role_menu rm
--   JOIN sys_role r ON r.role_id = rm.role_id
--   WHERE r.role_key IN (
--     'pmc',
--     'buyer',
--     'iqc',
--     'qa_manager',
--     'material_manager',
--     'import_customs'
--   ) AND rm.menu_id IN (
--     202612221600100851, 202612221600100852, 202612221600100853, 202612221600100854,
--     202612221600100855, 202612221600100856, 202612221600100857, 202612221600100858,
--     202612221600100859, 202612221600100860, 202612221600100861, 202612221600100862,
--     202612221600100863, 202612221600100864, 202612221600100865, 202612221600100866,
--     202612221600100867, 202612221600100868, 202612221600100869, 202612221600100870,
--     202612221600100871, 202612221600100872, 202612221600100873, 202612221600100874,
--     202612221600100875, 202612221600100876, 202612221600100877, 202612221600100878,
--     202612221600100879, 202612221600100880, 202612221600100881, 202612221600100882,
--     202612221600100883, 202612221600100884, 202612221600100885, 202612221600100886
--   );
-- ============================================================================
SET NAMES utf8mb4;

-- 增量授权统计（生成时）：
--   pmc                  + 12 total= 200
--   buyer                + 24 total= 129
--   iqc                  + 12 total=  77
--   qa_manager           + 14 total= 148
--   material_manager     + 36 total= 366
--   import_customs       + 12 total=  95
--   TOTAL +110

-- ----------------------------------------------------------------------------
-- 生管 (pmc) | +12 -> 200
--   新增权限: supplier:qualification:type:list, supplier:qualification:type:query, supplier:qualification:rule:list, supplier:qualification:rule:query, supplier:qualification:list, supplier:qualification:query, supplier:material:list, supplier:material:query, supplier:supply:list, supplier:supply:query, supplier:supply:apply:list, supplier:supply:apply:query
-- ----------------------------------------------------------------------------
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, m.menu_id
FROM sys_role r
JOIN sys_menu m ON m.menu_id IN (
    202612221600100851, 202612221600100852, 202612221600100857, 202612221600100858, 202612221600100863, 202612221600100864, 202612221600100870, 202612221600100871, 202612221600100877, 202612221600100878, 202612221600100879, 202612221600100880
)
WHERE r.role_key = 'pmc' AND r.status = '0' AND r.del_flag = '0'
  AND m.status = '0'
  AND NOT EXISTS (
      SELECT 1 FROM sys_role_menu x
      WHERE x.role_id = r.role_id AND x.menu_id = m.menu_id
  );

-- ----------------------------------------------------------------------------
-- 采购 (buyer) | +24 -> 129
--   新增权限: supplier:qualification:type:list, supplier:qualification:type:query, supplier:qualification:rule:list, supplier:qualification:rule:query, supplier:qualification:list, supplier:qualification:query, supplier:qualification:add, supplier:qualification:edit, supplier:qualification:submit, supplier:material:list, supplier:material:query, supplier:material:add, supplier:material:edit, supplier:material:activate, supplier:material:suspend, supplier:material:terminate, supplier:supply:list, supplier:supply:query, supplier:supply:apply:list, supplier:supply:apply:query, supplier:supply:apply:add, supplier:supply:apply:edit, supplier:supply:apply:submit, supplier:supply:apply:cancel
-- ----------------------------------------------------------------------------
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, m.menu_id
FROM sys_role r
JOIN sys_menu m ON m.menu_id IN (
    202612221600100851, 202612221600100852, 202612221600100857, 202612221600100858, 202612221600100863, 202612221600100864, 202612221600100865, 202612221600100866, 202612221600100867, 202612221600100870, 202612221600100871, 202612221600100872,
    202612221600100873, 202612221600100874, 202612221600100875, 202612221600100876, 202612221600100877, 202612221600100878, 202612221600100879, 202612221600100880, 202612221600100881, 202612221600100882, 202612221600100883, 202612221600100884
)
WHERE r.role_key = 'buyer' AND r.status = '0' AND r.del_flag = '0'
  AND m.status = '0'
  AND NOT EXISTS (
      SELECT 1 FROM sys_role_menu x
      WHERE x.role_id = r.role_id AND x.menu_id = m.menu_id
  );

-- ----------------------------------------------------------------------------
-- iqc (iqc) | +12 -> 77
--   新增权限: supplier:qualification:type:list, supplier:qualification:type:query, supplier:qualification:rule:list, supplier:qualification:rule:query, supplier:qualification:list, supplier:qualification:query, supplier:material:list, supplier:material:query, supplier:supply:list, supplier:supply:query, supplier:supply:apply:list, supplier:supply:apply:query
-- ----------------------------------------------------------------------------
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, m.menu_id
FROM sys_role r
JOIN sys_menu m ON m.menu_id IN (
    202612221600100851, 202612221600100852, 202612221600100857, 202612221600100858, 202612221600100863, 202612221600100864, 202612221600100870, 202612221600100871, 202612221600100877, 202612221600100878, 202612221600100879, 202612221600100880
)
WHERE r.role_key = 'iqc' AND r.status = '0' AND r.del_flag = '0'
  AND m.status = '0'
  AND NOT EXISTS (
      SELECT 1 FROM sys_role_menu x
      WHERE x.role_id = r.role_id AND x.menu_id = m.menu_id
  );

-- ----------------------------------------------------------------------------
-- 品质主管 (qa_manager) | +14 -> 148
--   新增权限: supplier:qualification:type:list, supplier:qualification:type:query, supplier:qualification:rule:list, supplier:qualification:rule:query, supplier:qualification:list, supplier:qualification:query, supplier:qualification:review, supplier:material:list, supplier:material:query, supplier:supply:list, supplier:supply:query, supplier:supply:apply:list, supplier:supply:apply:query, supplier:supply:review
-- ----------------------------------------------------------------------------
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, m.menu_id
FROM sys_role r
JOIN sys_menu m ON m.menu_id IN (
    202612221600100851, 202612221600100852, 202612221600100857, 202612221600100858, 202612221600100863, 202612221600100864, 202612221600100868, 202612221600100870, 202612221600100871, 202612221600100877, 202612221600100878, 202612221600100879,
    202612221600100880, 202612221600100885
)
WHERE r.role_key = 'qa_manager' AND r.status = '0' AND r.del_flag = '0'
  AND m.status = '0'
  AND NOT EXISTS (
      SELECT 1 FROM sys_role_menu x
      WHERE x.role_id = r.role_id AND x.menu_id = m.menu_id
  );

-- ----------------------------------------------------------------------------
-- 资材主管 (material_manager) | +36 -> 366
--   新增权限: supplier:qualification:type:list, supplier:qualification:type:query, supplier:qualification:type:add, supplier:qualification:type:edit, supplier:qualification:type:enable, supplier:qualification:type:disable, supplier:qualification:rule:list, supplier:qualification:rule:query, supplier:qualification:rule:add, supplier:qualification:rule:edit, supplier:qualification:rule:enable, supplier:qualification:rule:disable, supplier:qualification:list, supplier:qualification:query, supplier:qualification:add, supplier:qualification:edit, supplier:qualification:submit, supplier:qualification:review, supplier:qualification:apply, supplier:material:list, supplier:material:query, supplier:material:add, supplier:material:edit, supplier:material:activate, supplier:material:suspend, supplier:material:terminate, supplier:supply:list, supplier:supply:query, supplier:supply:apply:list, supplier:supply:apply:query, supplier:supply:apply:add, supplier:supply:apply:edit, supplier:supply:apply:submit, supplier:supply:apply:cancel, supplier:supply:review, supplier:supply:apply
-- ----------------------------------------------------------------------------
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, m.menu_id
FROM sys_role r
JOIN sys_menu m ON m.menu_id IN (
    202612221600100851, 202612221600100852, 202612221600100853, 202612221600100854, 202612221600100855, 202612221600100856, 202612221600100857, 202612221600100858, 202612221600100859, 202612221600100860, 202612221600100861, 202612221600100862,
    202612221600100863, 202612221600100864, 202612221600100865, 202612221600100866, 202612221600100867, 202612221600100868, 202612221600100869, 202612221600100870, 202612221600100871, 202612221600100872, 202612221600100873, 202612221600100874,
    202612221600100875, 202612221600100876, 202612221600100877, 202612221600100878, 202612221600100879, 202612221600100880, 202612221600100881, 202612221600100882, 202612221600100883, 202612221600100884, 202612221600100885, 202612221600100886
)
WHERE r.role_key = 'material_manager' AND r.status = '0' AND r.del_flag = '0'
  AND m.status = '0'
  AND NOT EXISTS (
      SELECT 1 FROM sys_role_menu x
      WHERE x.role_id = r.role_id AND x.menu_id = m.menu_id
  );

-- ----------------------------------------------------------------------------
-- 进口关务 (import_customs) | +12 -> 95
--   新增权限: supplier:qualification:type:list, supplier:qualification:type:query, supplier:qualification:rule:list, supplier:qualification:rule:query, supplier:qualification:list, supplier:qualification:query, supplier:material:list, supplier:material:query, supplier:supply:list, supplier:supply:query, supplier:supply:apply:list, supplier:supply:apply:query
-- ----------------------------------------------------------------------------
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, m.menu_id
FROM sys_role r
JOIN sys_menu m ON m.menu_id IN (
    202612221600100851, 202612221600100852, 202612221600100857, 202612221600100858, 202612221600100863, 202612221600100864, 202612221600100870, 202612221600100871, 202612221600100877, 202612221600100878, 202612221600100879, 202612221600100880
)
WHERE r.role_key = 'import_customs' AND r.status = '0' AND r.del_flag = '0'
  AND m.status = '0'
  AND NOT EXISTS (
      SELECT 1 FROM sys_role_menu x
      WHERE x.role_id = r.role_id AND x.menu_id = m.menu_id
  );

-- ---------- 后置校验（只读） ----------
-- 1) 受影响的 6 个岗位角色：G07/G08 新增按钮数应为 pmc=12 buyer=24 iqc=12 qa_manager=14 material_manager=36 import_customs=12
SELECT r.role_key, COUNT(rm.menu_id) AS g07_g08_btn_cnt
FROM sys_role r
LEFT JOIN sys_role_menu rm ON rm.role_id = r.role_id
  AND rm.menu_id BETWEEN 202612221600100851 AND 202612221600100886
WHERE r.del_flag = '0' AND r.role_key IN ('pmc', 'buyer', 'iqc', 'qa_manager', 'material_manager', 'import_customs')
GROUP BY r.role_key
ORDER BY r.role_key;

-- 2) 20 个岗位角色总量（应与 6555 一致）
SELECT r.role_key, COUNT(rm.menu_id) AS linked_total,
       COALESCE(SUM(m.menu_type = 'M'), 0) AS dirs_m,
       COALESCE(SUM(m.menu_type = 'C'), 0) AS pages_c,
       COALESCE(SUM(m.menu_type = 'F'), 0) AS buttons_f
FROM sys_role r
LEFT JOIN sys_role_menu rm ON rm.role_id = r.role_id
LEFT JOIN sys_menu m ON m.menu_id = rm.menu_id
WHERE r.del_flag = '0' AND r.role_key IN ('accountant', 'cashier', 'finance_manager', 'rd_manager', 'rd', 'pmc', 'buyer', 'hr_manager', 'hr', 'iqc', 'oqc', 'pqc', 'qa_manager', 'product_inspector', 'warehouse_keeper', 'warehouse_manager', 'material_manager', 'it_engineer', 'export_customs', 'import_customs')
GROUP BY r.role_key
ORDER BY r.role_key;

-- 3) 敏感权限泄漏检查（应为 0 行）
SELECT r.role_key, m.menu_id, m.menu_name, m.perms
FROM sys_role_menu rm
JOIN sys_role r ON r.role_id = rm.role_id
JOIN sys_menu m ON m.menu_id = rm.menu_id
WHERE r.del_flag = '0' AND r.role_key IN ('accountant', 'cashier', 'finance_manager', 'rd_manager', 'rd', 'pmc', 'buyer', 'hr_manager', 'hr', 'iqc', 'oqc', 'pqc', 'qa_manager', 'product_inspector', 'warehouse_keeper', 'warehouse_manager', 'material_manager', 'it_engineer', 'export_customs', 'import_customs')
  AND m.perms IN ('customer:info:unmask','supplier:contact:unmask',
                  'gad:visitor:identity:reveal','gad:base:supplier:contact:unmask')
ORDER BY r.role_key, m.menu_id;

-- 4) 采购角色越权检查：资质类型/规则配置修改、审核/生效均不应授予（应为 0 行）
SELECT r.role_key, m.menu_id, m.menu_name, m.perms
FROM sys_role_menu rm
JOIN sys_role r ON r.role_id = rm.role_id
JOIN sys_menu m ON m.menu_id = rm.menu_id
WHERE r.del_flag = '0' AND r.role_key = 'buyer'
  AND m.perms IN (
      'supplier:qualification:type:add','supplier:qualification:type:edit',
      'supplier:qualification:type:enable','supplier:qualification:type:disable',
      'supplier:qualification:rule:add','supplier:qualification:rule:edit',
      'supplier:qualification:rule:enable','supplier:qualification:rule:disable',
      'supplier:qualification:review','supplier:qualification:apply',
      'supplier:supply:review','supplier:supply:apply')
ORDER BY m.menu_id;

-- 5) 父级闭合检查（按钮/页面缺少父级应为 0 行）
SELECT r.role_key, rm.menu_id, m.menu_name, m.menu_type, m.parent_id,
       'missing_parent_or_ancestor' AS issue
FROM sys_role_menu rm
JOIN sys_role r ON r.role_id = rm.role_id
JOIN sys_menu m ON m.menu_id = rm.menu_id
WHERE r.del_flag = '0' AND r.role_key IN ('accountant', 'cashier', 'finance_manager', 'rd_manager', 'rd', 'pmc', 'buyer', 'hr_manager', 'hr', 'iqc', 'oqc', 'pqc', 'qa_manager', 'product_inspector', 'warehouse_keeper', 'warehouse_manager', 'material_manager', 'it_engineer', 'export_customs', 'import_customs')
  AND m.menu_type IN ('C','F')
  AND m.parent_id <> 0
  AND NOT EXISTS (
      SELECT 1 FROM sys_role_menu p
      WHERE p.role_id = rm.role_id AND p.menu_id = m.parent_id
  )
ORDER BY r.role_key, rm.menu_id;

-- 6) 祖先目录递归闭合检查（应为 0 行）
WITH RECURSIVE anc(role_key, role_id, menu_id) AS (
    SELECT r.role_key, r.role_id, rm.menu_id
    FROM sys_role r
    JOIN sys_role_menu rm ON rm.role_id = r.role_id
    WHERE r.del_flag = '0' AND r.role_key IN ('accountant', 'cashier', 'finance_manager', 'rd_manager', 'rd', 'pmc', 'buyer', 'hr_manager', 'hr', 'iqc', 'oqc', 'pqc', 'qa_manager', 'product_inspector', 'warehouse_keeper', 'warehouse_manager', 'material_manager', 'it_engineer', 'export_customs', 'import_customs')
    UNION ALL
    SELECT a.role_key, a.role_id, m.parent_id
    FROM anc a
    JOIN sys_menu m ON m.menu_id = a.menu_id
    WHERE m.parent_id <> 0
)
SELECT a.role_key, COUNT(DISTINCT a.menu_id) AS missing_ancestor_cnt
FROM anc a
WHERE NOT EXISTS (
    SELECT 1 FROM sys_role_menu rm2
    WHERE rm2.role_id = a.role_id AND rm2.menu_id = a.menu_id
)
GROUP BY a.role_key
ORDER BY a.role_key;
