-- ============================================================================
-- 20261225_crm_contract_write_permissions.sql
-- BORY CRM-P2-1：拆分销售合同写权限（crm:contract:add / crm:contract:edit）菜单与角色授权（幂等）
--
-- 一、用途
--   后端 CrmContractController 合同写端点已从 crm:contract:list 拆分为：
--     - POST /crm/contract                     crm:contract:add
--     - POST /crm/contract/from-quote-version  crm:contract:add
--     - PUT  /crm/contract/{id}                crm:contract:edit
--     - POST /crm/contract/{id}/submit         crm:contract:edit
--   crm:contract:list 仅保留给查询接口与附件查看，不再保护任何合同写操作。
--   本脚本只做两件事：
--     1) 在现有「销售合同」页面（crm:contract:list，menu_id=202612221600100401）下
--        新增两个 F 按钮菜单：
--          202612221600100413 合同新增 crm:contract:add  order_num=3
--          202612221600100414 合同修改 crm:contract:edit order_num=4
--        （既有按钮 202612221600100411 合同审批 order_num=1、
--          202612221600100412 合同变更 order_num=2 保持不变）
--     2) 为原先凭 crm:contract:list 具备合同写能力的启用角色补授两个新按钮：
--          - admin（超级管理员）：后端命中 *:*:* 且菜单树全量，此处仍按仓库惯例
--            （20261223_crm_12_menu_role_grant.sql / 20261214_q312_hrm_menu.sql）
--            显式补齐 sys_role_menu 映射，便于角色管理界面回显
--          - salesperson（业务员）：20261223_crm_14_permission_menu_convergence.sql
--            已授予销售合同页面 202612221600100401
--          - sales_manager（销售主管）：同上，另持有 411 合同审批 / 412 合同变更
--        不授予 common（普通角色，crm_14 仅授予只读客户页）与 export_customs
--        （出口关务，crm_14 明确未授予 CRM 销售合同菜单，避免给只读角色扩权）。
--        核实依据：全 sql/ 中 crm:contract:list 仅由 20261222_crm_10_menu_permissions.sql
--        建菜单、20261223_crm_12_menu_role_grant.sql 授 admin、
--        20261223_crm_14_permission_menu_convergence.sql 授 salesperson / sales_manager；
--        20261223_job_role_menu_matrix.sql 声明不触碰上述销售角色，且 export_customs 仅含旧 ERP 菜单。
--
-- 二、菜单 ID 冲突核查（全 sql/ 与全仓库检索确认）
--   202612221600100413 / 202612221600100414 在既有 sql/（含 08_init 编号段
--   202612221600000101~202612221600001305，以及 crm_10 按钮段
--   111~113/311~312/411~412/511/611/711~712 与后续全部迁移）中均未占用；
--   权限码 crm:contract:add / crm:contract:edit 在既有 sql/ 中未出现。
--
-- 三、部署顺序与风险提示
--   【须先执行本脚本，或与后端发布同步完成】后端校验切换到 crm:contract:add/edit 后，
--   若本脚本尚未执行：非 admin 角色（salesperson / sales_manager）将失去合同新建、修改、
--   提交审批及报价转合同能力（查询/详情/附件查看不受影响）；admin 因 *:*:* 不受影响。
--   本脚本不回收任何既有权限，不下发 DDL，不删除数据。
--
-- 四、执行前只读核对（手工执行，不在本脚本中自动执行）
--   1) 确认菜单 ID 与权限码未占用（预期 0 行）：
--      SELECT menu_id, menu_name, perms, menu_type, status
--        FROM sys_menu
--       WHERE menu_id IN (202612221600100413, 202612221600100414)
--          OR perms IN ('crm:contract:add', 'crm:contract:edit');
--   2) 确认 CRM 根目录与销售合同页面存在（预期 crm_root / contract_page 均非空，
--      contract_page 通常为 202612221600100401）：
--      SELECT c.menu_id AS crm_root, p.menu_id AS contract_page
--        FROM (SELECT menu_id FROM sys_menu WHERE perms = 'crm' LIMIT 1) c
--        LEFT JOIN sys_menu p
--          ON p.parent_id = c.menu_id AND p.path = 'contract' AND p.menu_type = 'C';
--   3) 核对当前持有销售合同页面（crm:contract:list）的启用角色：
--      SELECT r.role_key, r.role_name, r.status, r.del_flag
--        FROM sys_role_menu rm
--        JOIN sys_role r ON r.role_id = rm.role_id
--        JOIN sys_menu m ON m.menu_id = rm.menu_id
--       WHERE m.perms = 'crm:contract:list' AND m.menu_type = 'C'
--       ORDER BY r.role_key;
--      -- 预期包含 admin / salesperson / sales_manager；不应包含 common / export_customs。
--
-- 五、幂等策略
--   - 按钮菜单：INSERT ... SELECT ... WHERE @crm_contract_menu IS NOT NULL
--     AND NOT EXISTS (menu_id 或 perms 已存在)；重复执行插入 0 行，不报主键冲突。
--   - 角色授权：INSERT ... SELECT ... WHERE NOT EXISTS ((role_id, menu_id))，
--     仅匹配启用角色/菜单（sys_role.status='0' AND del_flag='0'、sys_menu.status='0'），
--     重复执行影响 0 行；按权限码解析菜单，兼容既有菜单 ID 不同的环境。
--
-- 六、执行后核验（只读，手工执行，不在本脚本中自动执行）
--   1) 新按钮菜单（预期 2 行：F，parent_id=202612221600100401，order_num=3/4，status='0'）：
--      SELECT menu_id, menu_name, parent_id, order_num, menu_type, perms, status
--        FROM sys_menu
--       WHERE menu_id IN (202612221600100413, 202612221600100414)
--          OR perms IN ('crm:contract:add', 'crm:contract:edit')
--       ORDER BY menu_id;
--   2) 角色授权（预期 admin / salesperson / sales_manager 各 contract_add=1、contract_edit=1；
--      common / export_customs 各 0/0）：
--      SELECT r.role_key,
--             SUM(CASE WHEN m.perms = 'crm:contract:add'  THEN 1 ELSE 0 END) AS contract_add,
--             SUM(CASE WHEN m.perms = 'crm:contract:edit' THEN 1 ELSE 0 END) AS contract_edit
--        FROM sys_role r
--        LEFT JOIN sys_role_menu rm ON rm.role_id = r.role_id
--        LEFT JOIN sys_menu m
--          ON m.menu_id = rm.menu_id
--         AND m.perms IN ('crm:contract:add', 'crm:contract:edit')
--       WHERE r.role_key IN ('admin', 'salesperson', 'sales_manager', 'common', 'export_customs')
--       GROUP BY r.role_key
--       ORDER BY r.role_key;
--
-- 七、回滚（人工确认后执行，默认不执行，不在本脚本执行）
--   DELETE rm
--     FROM sys_role_menu rm
--     JOIN sys_menu m ON m.menu_id = rm.menu_id
--    WHERE m.perms IN ('crm:contract:add', 'crm:contract:edit');
--   DELETE FROM sys_menu
--    WHERE menu_id IN (202612221600100413, 202612221600100414)
--      AND perms IN ('crm:contract:add', 'crm:contract:edit');
-- ============================================================================
SET NAMES utf8mb4;

-- ---------------------------------------------------------------------------
-- 1) 解析 CRM 根目录与销售合同页面菜单 ID（兼容根目录/页面 ID 不同的环境）
-- ---------------------------------------------------------------------------
SET @crm_dir := (SELECT menu_id FROM sys_menu WHERE perms = 'crm' LIMIT 1);
SET @crm_contract_menu := (
    SELECT menu_id FROM sys_menu
     WHERE parent_id = @crm_dir AND path = 'contract' AND menu_type = 'C'
     LIMIT 1
);

-- ---------------------------------------------------------------------------
-- 2) 新增销售合同写权限按钮（F）：合同新增 / 合同修改
-- ---------------------------------------------------------------------------
INSERT INTO sys_menu
    (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
     is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, @crm_contract_menu, x.order_num, '', NULL, NULL, '',
       1, 0, 'F', '0', '0', x.perms, '#', 'admin', NOW(), x.remark
FROM (
    SELECT 202612221600100413 AS menu_id, '合同新增' AS menu_name, 3 AS order_num,
           'crm:contract:add' AS perms, 'CRM销售合同新增/报价转合同' AS remark
    UNION ALL SELECT 202612221600100414, '合同修改', 4,
           'crm:contract:edit', 'CRM销售合同修改与提交审批'
) x
WHERE @crm_contract_menu IS NOT NULL
  AND NOT EXISTS (
      SELECT 1 FROM sys_menu m
      WHERE m.menu_id = x.menu_id OR m.perms = x.perms
  );

-- ---------------------------------------------------------------------------
-- 3) 补授启用角色合同写按钮（admin / salesperson / sales_manager）
--    common 与 export_customs 不授予，避免给只读角色扩权
-- ---------------------------------------------------------------------------
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, m.menu_id
FROM sys_role r
JOIN sys_menu m ON m.perms IN ('crm:contract:add', 'crm:contract:edit')
WHERE r.role_key IN ('admin', 'salesperson', 'sales_manager')
  AND r.status = '0' AND r.del_flag = '0'
  AND m.status = '0'
  AND NOT EXISTS (
      SELECT 1 FROM sys_role_menu x
      WHERE x.role_id = r.role_id AND x.menu_id = m.menu_id
  );
