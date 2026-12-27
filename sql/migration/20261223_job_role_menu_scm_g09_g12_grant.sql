-- ============================================================================
-- 20261223_job_role_menu_scm_g09_g12_grant.sql
-- 岗位角色补齐 SCM G09-G12 供应商风险/绩效/管理策略份额/改善计划菜单权限（增量）
--
-- 一、背景与范围
--   SCM G09 风险（20261223_scm_09_supplier_risk_seed.sql）、G10-G12 绩效/管理策略份额/改善计划
--   （20261223_scm_10/11/12_*_seed.sql）向 2137 供应商档案页面新增 84 个权限按钮
--   （menu_id 202612221600100887 ~ 202612221600100970），P3 岗位矩阵及 G07/G08 补齐脚本未覆盖。
--   本脚本仅向以下 6 个岗位角色增量补齐 282 条 sys_role_menu 映射：
--   - 生管 (pmc): +34 -> 234
--   - 采购 (buyer): +56 -> 185
--   - iqc (iqc): +34 -> 111
--   - 品质主管 (qa_manager): +40 -> 188
--   - 资材主管 (material_manager): +84 -> 450
--   - 进口关务 (import_customs): +34 -> 129
--   不触碰 admin/common/dev/ops/salesperson/sales_manager 及既有 20 岗位已授予的 4793 条映射。
--
-- 二、授权边界
--   - pmc / iqc / import_customs：仅列表/查询只读权限（34 项）。
--   - buyer：经营操作权限（56 项）：
--     · 风险/绩效/管理等级标签/策略/份额/改善计划的列表与查询；采购策略解析、采购权限校验；
--     · 风险评估提交、风险事件登记/处理/状态变更、采购影响登记/处置；
--     · 供应商暂停申请/取消/恢复申请、业务限制申请/解除申请；
--     · 绩效评价提交、绩效调整申请；管理标签分配/结束、管理等级变更申请；
--     · 改善计划新增/取消、改善行动新增/提交。
--     排除 28 项管理/审批/发布类权限：
--     · 风险规则/硬触发规则新增与启用，绩效规则新增与启用，管理标签新增；
--     · 风险评估确认、绩效评价确认/作废、绩效调整审核；
--     · 暂停审批/驳回/恢复审批，业务限制启用/解除/取消/过期；
--     · 管理等级变更审批/驳回，采购策略新增/版本新增/发布，份额策略新增/版本新增/发布；
--     · 改善验证新增、改善计划关闭。
--   - qa_manager：只读权限 34 项 + 质量审核/验证权限 6 项：
--     风险评估确认、暂停审批/驳回/恢复审批、改善验证新增、改善计划关闭。
--   - material_manager：全部 84 项（不授予 supplier:contact:unmask）。
--   - 不新增任何敏感明文查看权限。
--
-- 三、幂等策略
--   INSERT ... SELECT ... WHERE NOT EXISTS ((role_id, menu_id))，仅匹配启用角色/菜单
--   （sys_role.del_flag='0' AND status='0'、sys_menu.status='0'）；重复执行影响 0 行。
--   已有手工授予的行不会被删除。
--
-- 四、回滚（人工确认后执行，默认不执行；仅删除本脚本涉及的 84 个按钮映射）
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
--     202612221600100887, 202612221600100888, 202612221600100889, 202612221600100890,
--     202612221600100891, 202612221600100892, 202612221600100893, 202612221600100894,
--     202612221600100895, 202612221600100896, 202612221600100897, 202612221600100898,
--     202612221600100899, 202612221600100900, 202612221600100901, 202612221600100902,
--     202612221600100903, 202612221600100904, 202612221600100905, 202612221600100906,
--     202612221600100907, 202612221600100908, 202612221600100909, 202612221600100910,
--     202612221600100911, 202612221600100912, 202612221600100913, 202612221600100914,
--     202612221600100915, 202612221600100916, 202612221600100917, 202612221600100918,
--     202612221600100919, 202612221600100920, 202612221600100921, 202612221600100922,
--     202612221600100923, 202612221600100924, 202612221600100925, 202612221600100926,
--     202612221600100927, 202612221600100928, 202612221600100929, 202612221600100930,
--     202612221600100931, 202612221600100932, 202612221600100933, 202612221600100934,
--     202612221600100935, 202612221600100936, 202612221600100937, 202612221600100938,
--     202612221600100939, 202612221600100940, 202612221600100941, 202612221600100942,
--     202612221600100943, 202612221600100944, 202612221600100945, 202612221600100946,
--     202612221600100947, 202612221600100948, 202612221600100949, 202612221600100950,
--     202612221600100951, 202612221600100952, 202612221600100953, 202612221600100954,
--     202612221600100955, 202612221600100956, 202612221600100957, 202612221600100958,
--     202612221600100959, 202612221600100960, 202612221600100961, 202612221600100962,
--     202612221600100963, 202612221600100964, 202612221600100965, 202612221600100966,
--     202612221600100967, 202612221600100968, 202612221600100969, 202612221600100970
--   );
-- ============================================================================
SET NAMES utf8mb4;

-- 增量授权统计（生成时）：
--   pmc                  + 34 total= 234
--   buyer                + 56 total= 185
--   iqc                  + 34 total= 111
--   qa_manager           + 40 total= 188
--   material_manager     + 84 total= 450
--   import_customs       + 34 total= 129
--   TOTAL +282

-- ----------------------------------------------------------------------------
-- 生管 (pmc) | +34 -> 234
--   新增权限: supplier:risk:rule:list, supplier:risk:rule:query, supplier:risk:trigger:list, supplier:risk:assessment:list, supplier:risk:assessment:query, supplier:risk:event:list, supplier:risk:event:query, supplier:risk:suspension:list, supplier:risk:suspension:query, supplier:risk:restriction:list, supplier:risk:restriction:query, supplier:risk:impact:list, supplier:risk:impact:query, supplier:performance:rule:list, supplier:performance:rule:query, supplier:performance:assessment:list, supplier:performance:assessment:query, supplier:performance:adjustment:list, supplier:management:level:list, supplier:management:level:query, supplier:management:tag:list, supplier:management:tag:relation:list, supplier:management:change:list, supplier:management:change:query, supplier:strategy:list, supplier:strategy:query, supplier:strategy:version:list, supplier:strategy:version:query, supplier:allocation:policy:list, supplier:allocation:policy:query, supplier:allocation:version:list, supplier:allocation:version:query, supplier:improvement:plan:list, supplier:improvement:plan:query
-- ----------------------------------------------------------------------------
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, m.menu_id
FROM sys_role r
JOIN sys_menu m ON m.menu_id IN (
    202612221600100887, 202612221600100888, 202612221600100891, 202612221600100894, 202612221600100895, 202612221600100898, 202612221600100899, 202612221600100903, 202612221600100904, 202612221600100911, 202612221600100912, 202612221600100919,
    202612221600100920, 202612221600100924, 202612221600100925, 202612221600100928, 202612221600100929, 202612221600100933, 202612221600100936, 202612221600100937, 202612221600100938, 202612221600100941, 202612221600100943, 202612221600100944,
    202612221600100948, 202612221600100949, 202612221600100951, 202612221600100952, 202612221600100956, 202612221600100957, 202612221600100959, 202612221600100960, 202612221600100963, 202612221600100964
)
WHERE r.role_key = 'pmc' AND r.status = '0' AND r.del_flag = '0'
  AND m.status = '0'
  AND NOT EXISTS (
      SELECT 1 FROM sys_role_menu x
      WHERE x.role_id = r.role_id AND x.menu_id = m.menu_id
  );

-- ----------------------------------------------------------------------------
-- 采购 (buyer) | +56 -> 185
--   新增权限: supplier:risk:rule:list, supplier:risk:rule:query, supplier:risk:trigger:list, supplier:risk:assessment:list, supplier:risk:assessment:query, supplier:risk:assessment:add, supplier:risk:event:list, supplier:risk:event:query, supplier:risk:event:add, supplier:risk:event:action, supplier:risk:event:status, supplier:risk:suspension:list, supplier:risk:suspension:query, supplier:risk:suspension:add, supplier:risk:suspension:cancel, supplier:risk:suspension:restore:request, supplier:risk:restriction:list, supplier:risk:restriction:query, supplier:risk:restriction:add, supplier:risk:restriction:release:request, supplier:risk:impact:list, supplier:risk:impact:query, supplier:risk:impact:add, supplier:risk:impact:decision, supplier:risk:permission:check, supplier:performance:rule:list, supplier:performance:rule:query, supplier:performance:assessment:list, supplier:performance:assessment:query, supplier:performance:assessment:add, supplier:performance:adjustment:list, supplier:performance:adjustment:add, supplier:management:level:list, supplier:management:level:query, supplier:management:tag:list, supplier:management:tag:assign, supplier:management:tag:relation:list, supplier:management:tag:relation:end, supplier:management:change:list, supplier:management:change:query, supplier:management:change:add, supplier:strategy:list, supplier:strategy:query, supplier:strategy:version:list, supplier:strategy:version:query, supplier:strategy:resolve, supplier:allocation:policy:list, supplier:allocation:policy:query, supplier:allocation:version:list, supplier:allocation:version:query, supplier:improvement:plan:list, supplier:improvement:plan:query, supplier:improvement:plan:add, supplier:improvement:action:add, supplier:improvement:action:submit, supplier:improvement:plan:cancel
-- ----------------------------------------------------------------------------
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, m.menu_id
FROM sys_role r
JOIN sys_menu m ON m.menu_id IN (
    202612221600100887, 202612221600100888, 202612221600100891, 202612221600100894, 202612221600100895, 202612221600100896, 202612221600100898, 202612221600100899, 202612221600100900, 202612221600100901, 202612221600100902, 202612221600100903,
    202612221600100904, 202612221600100905, 202612221600100908, 202612221600100909, 202612221600100911, 202612221600100912, 202612221600100913, 202612221600100915, 202612221600100919, 202612221600100920, 202612221600100921, 202612221600100922,
    202612221600100923, 202612221600100924, 202612221600100925, 202612221600100928, 202612221600100929, 202612221600100930, 202612221600100933, 202612221600100934, 202612221600100936, 202612221600100937, 202612221600100938, 202612221600100940,
    202612221600100941, 202612221600100942, 202612221600100943, 202612221600100944, 202612221600100945, 202612221600100948, 202612221600100949, 202612221600100951, 202612221600100952, 202612221600100955, 202612221600100956, 202612221600100957,
    202612221600100959, 202612221600100960, 202612221600100963, 202612221600100964, 202612221600100965, 202612221600100966, 202612221600100967, 202612221600100970
)
WHERE r.role_key = 'buyer' AND r.status = '0' AND r.del_flag = '0'
  AND m.status = '0'
  AND NOT EXISTS (
      SELECT 1 FROM sys_role_menu x
      WHERE x.role_id = r.role_id AND x.menu_id = m.menu_id
  );

-- ----------------------------------------------------------------------------
-- iqc (iqc) | +34 -> 111
--   新增权限: supplier:risk:rule:list, supplier:risk:rule:query, supplier:risk:trigger:list, supplier:risk:assessment:list, supplier:risk:assessment:query, supplier:risk:event:list, supplier:risk:event:query, supplier:risk:suspension:list, supplier:risk:suspension:query, supplier:risk:restriction:list, supplier:risk:restriction:query, supplier:risk:impact:list, supplier:risk:impact:query, supplier:performance:rule:list, supplier:performance:rule:query, supplier:performance:assessment:list, supplier:performance:assessment:query, supplier:performance:adjustment:list, supplier:management:level:list, supplier:management:level:query, supplier:management:tag:list, supplier:management:tag:relation:list, supplier:management:change:list, supplier:management:change:query, supplier:strategy:list, supplier:strategy:query, supplier:strategy:version:list, supplier:strategy:version:query, supplier:allocation:policy:list, supplier:allocation:policy:query, supplier:allocation:version:list, supplier:allocation:version:query, supplier:improvement:plan:list, supplier:improvement:plan:query
-- ----------------------------------------------------------------------------
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, m.menu_id
FROM sys_role r
JOIN sys_menu m ON m.menu_id IN (
    202612221600100887, 202612221600100888, 202612221600100891, 202612221600100894, 202612221600100895, 202612221600100898, 202612221600100899, 202612221600100903, 202612221600100904, 202612221600100911, 202612221600100912, 202612221600100919,
    202612221600100920, 202612221600100924, 202612221600100925, 202612221600100928, 202612221600100929, 202612221600100933, 202612221600100936, 202612221600100937, 202612221600100938, 202612221600100941, 202612221600100943, 202612221600100944,
    202612221600100948, 202612221600100949, 202612221600100951, 202612221600100952, 202612221600100956, 202612221600100957, 202612221600100959, 202612221600100960, 202612221600100963, 202612221600100964
)
WHERE r.role_key = 'iqc' AND r.status = '0' AND r.del_flag = '0'
  AND m.status = '0'
  AND NOT EXISTS (
      SELECT 1 FROM sys_role_menu x
      WHERE x.role_id = r.role_id AND x.menu_id = m.menu_id
  );

-- ----------------------------------------------------------------------------
-- 品质主管 (qa_manager) | +40 -> 188
--   新增权限: supplier:risk:rule:list, supplier:risk:rule:query, supplier:risk:trigger:list, supplier:risk:assessment:list, supplier:risk:assessment:query, supplier:risk:assessment:confirm, supplier:risk:event:list, supplier:risk:event:query, supplier:risk:suspension:list, supplier:risk:suspension:query, supplier:risk:suspension:approve, supplier:risk:suspension:reject, supplier:risk:suspension:restore:approve, supplier:risk:restriction:list, supplier:risk:restriction:query, supplier:risk:impact:list, supplier:risk:impact:query, supplier:performance:rule:list, supplier:performance:rule:query, supplier:performance:assessment:list, supplier:performance:assessment:query, supplier:performance:adjustment:list, supplier:management:level:list, supplier:management:level:query, supplier:management:tag:list, supplier:management:tag:relation:list, supplier:management:change:list, supplier:management:change:query, supplier:strategy:list, supplier:strategy:query, supplier:strategy:version:list, supplier:strategy:version:query, supplier:allocation:policy:list, supplier:allocation:policy:query, supplier:allocation:version:list, supplier:allocation:version:query, supplier:improvement:plan:list, supplier:improvement:plan:query, supplier:improvement:verification:add, supplier:improvement:plan:close
-- ----------------------------------------------------------------------------
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, m.menu_id
FROM sys_role r
JOIN sys_menu m ON m.menu_id IN (
    202612221600100887, 202612221600100888, 202612221600100891, 202612221600100894, 202612221600100895, 202612221600100897, 202612221600100898, 202612221600100899, 202612221600100903, 202612221600100904, 202612221600100906, 202612221600100907,
    202612221600100910, 202612221600100911, 202612221600100912, 202612221600100919, 202612221600100920, 202612221600100924, 202612221600100925, 202612221600100928, 202612221600100929, 202612221600100933, 202612221600100936, 202612221600100937,
    202612221600100938, 202612221600100941, 202612221600100943, 202612221600100944, 202612221600100948, 202612221600100949, 202612221600100951, 202612221600100952, 202612221600100956, 202612221600100957, 202612221600100959, 202612221600100960,
    202612221600100963, 202612221600100964, 202612221600100968, 202612221600100969
)
WHERE r.role_key = 'qa_manager' AND r.status = '0' AND r.del_flag = '0'
  AND m.status = '0'
  AND NOT EXISTS (
      SELECT 1 FROM sys_role_menu x
      WHERE x.role_id = r.role_id AND x.menu_id = m.menu_id
  );

-- ----------------------------------------------------------------------------
-- 资材主管 (material_manager) | +84 -> 450
--   新增权限: supplier:risk:rule:list, supplier:risk:rule:query, supplier:risk:rule:add, supplier:risk:rule:activate, supplier:risk:trigger:list, supplier:risk:trigger:add, supplier:risk:trigger:activate, supplier:risk:assessment:list, supplier:risk:assessment:query, supplier:risk:assessment:add, supplier:risk:assessment:confirm, supplier:risk:event:list, supplier:risk:event:query, supplier:risk:event:add, supplier:risk:event:action, supplier:risk:event:status, supplier:risk:suspension:list, supplier:risk:suspension:query, supplier:risk:suspension:add, supplier:risk:suspension:approve, supplier:risk:suspension:reject, supplier:risk:suspension:cancel, supplier:risk:suspension:restore:request, supplier:risk:suspension:restore:approve, supplier:risk:restriction:list, supplier:risk:restriction:query, supplier:risk:restriction:add, supplier:risk:restriction:activate, supplier:risk:restriction:release:request, supplier:risk:restriction:release, supplier:risk:restriction:cancel, supplier:risk:restriction:expire, supplier:risk:impact:list, supplier:risk:impact:query, supplier:risk:impact:add, supplier:risk:impact:decision, supplier:risk:permission:check, supplier:performance:rule:list, supplier:performance:rule:query, supplier:performance:rule:add, supplier:performance:rule:activate, supplier:performance:assessment:list, supplier:performance:assessment:query, supplier:performance:assessment:add, supplier:performance:assessment:confirm, supplier:performance:assessment:void, supplier:performance:adjustment:list, supplier:performance:adjustment:add, supplier:performance:adjustment:review, supplier:management:level:list, supplier:management:level:query, supplier:management:tag:list, supplier:management:tag:add, supplier:management:tag:assign, supplier:management:tag:relation:list, supplier:management:tag:relation:end, supplier:management:change:list, supplier:management:change:query, supplier:management:change:add, supplier:management:change:approve, supplier:management:change:reject, supplier:strategy:list, supplier:strategy:query, supplier:strategy:add, supplier:strategy:version:list, supplier:strategy:version:query, supplier:strategy:version:add, supplier:strategy:version:publish, supplier:strategy:resolve, supplier:allocation:policy:list, supplier:allocation:policy:query, supplier:allocation:policy:add, supplier:allocation:version:list, supplier:allocation:version:query, supplier:allocation:version:add, supplier:allocation:version:publish, supplier:improvement:plan:list, supplier:improvement:plan:query, supplier:improvement:plan:add, supplier:improvement:action:add, supplier:improvement:action:submit, supplier:improvement:verification:add, supplier:improvement:plan:close, supplier:improvement:plan:cancel
-- ----------------------------------------------------------------------------
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, m.menu_id
FROM sys_role r
JOIN sys_menu m ON m.menu_id IN (
    202612221600100887, 202612221600100888, 202612221600100889, 202612221600100890, 202612221600100891, 202612221600100892, 202612221600100893, 202612221600100894, 202612221600100895, 202612221600100896, 202612221600100897, 202612221600100898,
    202612221600100899, 202612221600100900, 202612221600100901, 202612221600100902, 202612221600100903, 202612221600100904, 202612221600100905, 202612221600100906, 202612221600100907, 202612221600100908, 202612221600100909, 202612221600100910,
    202612221600100911, 202612221600100912, 202612221600100913, 202612221600100914, 202612221600100915, 202612221600100916, 202612221600100917, 202612221600100918, 202612221600100919, 202612221600100920, 202612221600100921, 202612221600100922,
    202612221600100923, 202612221600100924, 202612221600100925, 202612221600100926, 202612221600100927, 202612221600100928, 202612221600100929, 202612221600100930, 202612221600100931, 202612221600100932, 202612221600100933, 202612221600100934,
    202612221600100935, 202612221600100936, 202612221600100937, 202612221600100938, 202612221600100939, 202612221600100940, 202612221600100941, 202612221600100942, 202612221600100943, 202612221600100944, 202612221600100945, 202612221600100946,
    202612221600100947, 202612221600100948, 202612221600100949, 202612221600100950, 202612221600100951, 202612221600100952, 202612221600100953, 202612221600100954, 202612221600100955, 202612221600100956, 202612221600100957, 202612221600100958,
    202612221600100959, 202612221600100960, 202612221600100961, 202612221600100962, 202612221600100963, 202612221600100964, 202612221600100965, 202612221600100966, 202612221600100967, 202612221600100968, 202612221600100969, 202612221600100970
)
WHERE r.role_key = 'material_manager' AND r.status = '0' AND r.del_flag = '0'
  AND m.status = '0'
  AND NOT EXISTS (
      SELECT 1 FROM sys_role_menu x
      WHERE x.role_id = r.role_id AND x.menu_id = m.menu_id
  );

-- ----------------------------------------------------------------------------
-- 进口关务 (import_customs) | +34 -> 129
--   新增权限: supplier:risk:rule:list, supplier:risk:rule:query, supplier:risk:trigger:list, supplier:risk:assessment:list, supplier:risk:assessment:query, supplier:risk:event:list, supplier:risk:event:query, supplier:risk:suspension:list, supplier:risk:suspension:query, supplier:risk:restriction:list, supplier:risk:restriction:query, supplier:risk:impact:list, supplier:risk:impact:query, supplier:performance:rule:list, supplier:performance:rule:query, supplier:performance:assessment:list, supplier:performance:assessment:query, supplier:performance:adjustment:list, supplier:management:level:list, supplier:management:level:query, supplier:management:tag:list, supplier:management:tag:relation:list, supplier:management:change:list, supplier:management:change:query, supplier:strategy:list, supplier:strategy:query, supplier:strategy:version:list, supplier:strategy:version:query, supplier:allocation:policy:list, supplier:allocation:policy:query, supplier:allocation:version:list, supplier:allocation:version:query, supplier:improvement:plan:list, supplier:improvement:plan:query
-- ----------------------------------------------------------------------------
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, m.menu_id
FROM sys_role r
JOIN sys_menu m ON m.menu_id IN (
    202612221600100887, 202612221600100888, 202612221600100891, 202612221600100894, 202612221600100895, 202612221600100898, 202612221600100899, 202612221600100903, 202612221600100904, 202612221600100911, 202612221600100912, 202612221600100919,
    202612221600100920, 202612221600100924, 202612221600100925, 202612221600100928, 202612221600100929, 202612221600100933, 202612221600100936, 202612221600100937, 202612221600100938, 202612221600100941, 202612221600100943, 202612221600100944,
    202612221600100948, 202612221600100949, 202612221600100951, 202612221600100952, 202612221600100956, 202612221600100957, 202612221600100959, 202612221600100960, 202612221600100963, 202612221600100964
)
WHERE r.role_key = 'import_customs' AND r.status = '0' AND r.del_flag = '0'
  AND m.status = '0'
  AND NOT EXISTS (
      SELECT 1 FROM sys_role_menu x
      WHERE x.role_id = r.role_id AND x.menu_id = m.menu_id
  );

-- ---------- 后置校验（只读） ----------
-- 1) 受影响的 6 个岗位角色：G09-G12 新增按钮数应为 pmc=34 buyer=56 iqc=34 qa_manager=40 material_manager=84 import_customs=34
SELECT r.role_key, COUNT(rm.menu_id) AS g09_g12_btn_cnt
FROM sys_role r
LEFT JOIN sys_role_menu rm ON rm.role_id = r.role_id
  AND rm.menu_id BETWEEN 202612221600100887 AND 202612221600100970
WHERE r.del_flag = '0' AND r.role_key IN ('pmc', 'buyer', 'iqc', 'qa_manager', 'material_manager', 'import_customs')
GROUP BY r.role_key
ORDER BY r.role_key;

-- 2) 20 个岗位角色总量（应与 5075 一致）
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

-- 4) 采购角色越权检查：配置新增/启用、审批/驳回/审核/确认/作废/发布/解除/关闭均不应授予（应为 0 行）
SELECT r.role_key, m.menu_id, m.menu_name, m.perms
FROM sys_role_menu rm
JOIN sys_role r ON r.role_id = rm.role_id
JOIN sys_menu m ON m.menu_id = rm.menu_id
WHERE r.del_flag = '0' AND r.role_key = 'buyer'
  AND m.perms IN (
      'supplier:risk:rule:add', 'supplier:risk:rule:activate',
      'supplier:risk:trigger:add', 'supplier:risk:trigger:activate',
      'supplier:risk:assessment:confirm', 'supplier:risk:suspension:approve',
      'supplier:risk:suspension:reject', 'supplier:risk:suspension:restore:approve',
      'supplier:risk:restriction:activate', 'supplier:risk:restriction:release',
      'supplier:risk:restriction:cancel', 'supplier:risk:restriction:expire',
      'supplier:performance:rule:add', 'supplier:performance:rule:activate',
      'supplier:performance:assessment:confirm', 'supplier:performance:assessment:void',
      'supplier:performance:adjustment:review', 'supplier:management:tag:add',
      'supplier:management:change:approve', 'supplier:management:change:reject',
      'supplier:strategy:add', 'supplier:strategy:version:add',
      'supplier:strategy:version:publish', 'supplier:allocation:policy:add',
      'supplier:allocation:version:add', 'supplier:allocation:version:publish',
      'supplier:improvement:verification:add', 'supplier:improvement:plan:close')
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
