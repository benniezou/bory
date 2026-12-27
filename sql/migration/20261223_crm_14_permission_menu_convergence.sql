-- ============================================================================
-- 20261223_crm_14_permission_menu_convergence.sql
-- BORY CRM 收敛 P2：角色授权 CRM 客户/合同菜单，收敛旧 ERP 客户/合约入口（幂等）
--
-- 一、背景与范围
--   1) 生产现状：CRM 菜单（202612221600100001 根目录、202612221600100101 客户管理、
--      202612221600100401 销售合同及按钮）仅授予超级管理员；业务角色仍持有旧 ERP
--      客户档案(2154)和客户合约(3161)菜单，导致销售订单切换 CRM 后无 crm:customer:list /
--      crm:contract:list 权限。
--   2) 授权 CRM 菜单（17 条 sys_role_menu，按 (role_id, menu_id) NOT EXISTS 幂等）：
--      - common（普通角色）：CRM 根目录 + 客户管理（只读）
--      - salesperson（业务员）：CRM 根目录 + 客户管理 + 客户新增/修改 + 销售合同
--      - sales_manager（业务主管）：CRM 根目录 + 客户管理 + 客户新增/修改/停用
--        + 销售合同 + 合同审批 + 合同变更
--      - export_customs（出口关务）：CRM 根目录 + 客户管理（只读）
--      说明：CRM 合同页新建/修改/提交仅受 crm:contract:list 保护，export_customs 原为
--      合约只读，故本次不授予其 CRM 销售合同菜单，避免扩大写权限；其旧合约只读入口暂保留。
--   3) 收敛旧 ERP 入口（77 条 sys_role_menu 精确删除，保留回滚）：
--      - common（10 条）：旧客户档案 2154 及客户分配/银行/负责人履历/标签/日志按钮
--      - salesperson（26 条）：旧客户档案及联系人/地址/银行/标签/日志/明文查看按钮，
--        旧客户合约 3161 及合约查询/新增/修改/导入按钮
--      - sales_manager（34 条）：同上，含客户删除/分配及合约删除/生效/终止按钮
--      - export_customs（7 条）：旧客户档案及客户查询/导出/联系人查询/地址查询按钮；
--        保留旧客户合约 3161 + 合约查询 3162（只读）
--      - 保留客户管理目录 2153 及全部销售订单/销售发货菜单权限
--        （3151、3152 及 3153-3160、3169、4542、4543 不删除）
--      - 保留超级管理员既有 CRM + 旧 ERP 全部映射，作为过渡期兜底与回滚参照
--
-- 二、幂等策略
--   - INSERT ... WHERE NOT EXISTS ((role_id, menu_id))，仅匹配启用角色/菜单
--     （sys_role.status='0' AND del_flag='0'、sys_menu.status='0'），重复执行影响 0 行。
--   - DELETE 按 (role_key, menu_id) 精确匹配，重复执行影响 0 行。
--   - 不修改 sys_menu.visible/status，不改脚本，不删除旧 ERP 表。
--
-- 三、回滚（人工确认后执行，默认不执行）
--   1) 回收本次新增的 CRM 菜单授权（17 条）：
--      DELETE rm
--      FROM sys_role_menu rm
--      JOIN sys_role r ON r.role_id = rm.role_id
--      JOIN (
--        SELECT 'common' AS role_key, 202612221600100001 AS menu_id
--        UNION ALL SELECT 'common', 202612221600100101
--        UNION ALL SELECT 'salesperson', 202612221600100001
--        UNION ALL SELECT 'salesperson', 202612221600100101
--        UNION ALL SELECT 'salesperson', 202612221600100401
--        UNION ALL SELECT 'salesperson', 202612221600100111
--        UNION ALL SELECT 'salesperson', 202612221600100112
--        UNION ALL SELECT 'sales_manager', 202612221600100001
--        UNION ALL SELECT 'sales_manager', 202612221600100101
--        UNION ALL SELECT 'sales_manager', 202612221600100401
--        UNION ALL SELECT 'sales_manager', 202612221600100111
--        UNION ALL SELECT 'sales_manager', 202612221600100112
--        UNION ALL SELECT 'sales_manager', 202612221600100113
--        UNION ALL SELECT 'sales_manager', 202612221600100411
--        UNION ALL SELECT 'sales_manager', 202612221600100412
--        UNION ALL SELECT 'export_customs', 202612221600100001
--        UNION ALL SELECT 'export_customs', 202612221600100101
--      ) g ON g.role_key = r.role_key AND g.menu_id = rm.menu_id;
--   2) 恢复本次删除的旧 ERP 客户/合约映射（77 条）：
--      INSERT INTO sys_role_menu (role_id, menu_id)
--      SELECT r.role_id, g.menu_id
--      FROM (
--        SELECT 'common' AS role_key, 2154 AS menu_id
--        UNION ALL SELECT 'common', 2160
--        UNION ALL SELECT 'common', 3141
--        UNION ALL SELECT 'common', 3142
--        UNION ALL SELECT 'common', 3143
--        UNION ALL SELECT 'common', 3144
--        UNION ALL SELECT 'common', 3145
--        UNION ALL SELECT 'common', 3147
--        UNION ALL SELECT 'common', 3148
--        UNION ALL SELECT 'common', 3149
--        UNION ALL SELECT 'salesperson', 2154
--        UNION ALL SELECT 'salesperson', 2155
--        UNION ALL SELECT 'salesperson', 2156
--        UNION ALL SELECT 'salesperson', 2157
--        UNION ALL SELECT 'salesperson', 2159
--        UNION ALL SELECT 'salesperson', 2161
--        UNION ALL SELECT 'salesperson', 2162
--        UNION ALL SELECT 'salesperson', 2163
--        UNION ALL SELECT 'salesperson', 2164
--        UNION ALL SELECT 'salesperson', 2165
--        UNION ALL SELECT 'salesperson', 2166
--        UNION ALL SELECT 'salesperson', 2167
--        UNION ALL SELECT 'salesperson', 2168
--        UNION ALL SELECT 'salesperson', 2169
--        UNION ALL SELECT 'salesperson', 2170
--        UNION ALL SELECT 'salesperson', 3141
--        UNION ALL SELECT 'salesperson', 3145
--        UNION ALL SELECT 'salesperson', 3147
--        UNION ALL SELECT 'salesperson', 3148
--        UNION ALL SELECT 'salesperson', 3149
--        UNION ALL SELECT 'salesperson', 3161
--        UNION ALL SELECT 'salesperson', 3162
--        UNION ALL SELECT 'salesperson', 3163
--        UNION ALL SELECT 'salesperson', 3164
--        UNION ALL SELECT 'salesperson', 3168
--        UNION ALL SELECT 'salesperson', 4502
--        UNION ALL SELECT 'sales_manager', 2154
--        UNION ALL SELECT 'sales_manager', 2155
--        UNION ALL SELECT 'sales_manager', 2156
--        UNION ALL SELECT 'sales_manager', 2157
--        UNION ALL SELECT 'sales_manager', 2158
--        UNION ALL SELECT 'sales_manager', 2159
--        UNION ALL SELECT 'sales_manager', 2160
--        UNION ALL SELECT 'sales_manager', 2161
--        UNION ALL SELECT 'sales_manager', 2162
--        UNION ALL SELECT 'sales_manager', 2163
--        UNION ALL SELECT 'sales_manager', 2164
--        UNION ALL SELECT 'sales_manager', 2165
--        UNION ALL SELECT 'sales_manager', 2166
--        UNION ALL SELECT 'sales_manager', 2167
--        UNION ALL SELECT 'sales_manager', 2168
--        UNION ALL SELECT 'sales_manager', 2169
--        UNION ALL SELECT 'sales_manager', 2170
--        UNION ALL SELECT 'sales_manager', 3141
--        UNION ALL SELECT 'sales_manager', 3142
--        UNION ALL SELECT 'sales_manager', 3143
--        UNION ALL SELECT 'sales_manager', 3144
--        UNION ALL SELECT 'sales_manager', 3145
--        UNION ALL SELECT 'sales_manager', 3147
--        UNION ALL SELECT 'sales_manager', 3148
--        UNION ALL SELECT 'sales_manager', 3149
--        UNION ALL SELECT 'sales_manager', 3161
--        UNION ALL SELECT 'sales_manager', 3162
--        UNION ALL SELECT 'sales_manager', 3163
--        UNION ALL SELECT 'sales_manager', 3164
--        UNION ALL SELECT 'sales_manager', 3165
--        UNION ALL SELECT 'sales_manager', 3166
--        UNION ALL SELECT 'sales_manager', 3167
--        UNION ALL SELECT 'sales_manager', 3168
--        UNION ALL SELECT 'sales_manager', 4502
--        UNION ALL SELECT 'export_customs', 2154
--        UNION ALL SELECT 'export_customs', 2155
--        UNION ALL SELECT 'export_customs', 2159
--        UNION ALL SELECT 'export_customs', 2161
--        UNION ALL SELECT 'export_customs', 2162
--        UNION ALL SELECT 'export_customs', 2166
--        UNION ALL SELECT 'export_customs', 2167
--      ) g
--      JOIN sys_role r ON r.role_key = g.role_key
--      JOIN sys_menu m ON m.menu_id = g.menu_id
--      WHERE NOT EXISTS (
--          SELECT 1 FROM sys_role_menu x
--          WHERE x.role_id = r.role_id AND x.menu_id = m.menu_id
--      );
--   注意：回滚第 1 步按精确角色+菜单删除，如后续人工额外授权给同角色同菜单，
--   回滚前需先核对该 17 条映射来源。
-- ============================================================================
SET NAMES utf8mb4;

-- ============================================================================
-- 1) 授予业务角色 CRM 客户/合同菜单
-- ============================================================================
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, g.menu_id
FROM (
    SELECT 'common' AS role_key, 202612221600100001 AS menu_id
    UNION ALL SELECT 'common', 202612221600100101
    UNION ALL SELECT 'salesperson', 202612221600100001
    UNION ALL SELECT 'salesperson', 202612221600100101
    UNION ALL SELECT 'salesperson', 202612221600100401
    UNION ALL SELECT 'salesperson', 202612221600100111
    UNION ALL SELECT 'salesperson', 202612221600100112
    UNION ALL SELECT 'sales_manager', 202612221600100001
    UNION ALL SELECT 'sales_manager', 202612221600100101
    UNION ALL SELECT 'sales_manager', 202612221600100401
    UNION ALL SELECT 'sales_manager', 202612221600100111
    UNION ALL SELECT 'sales_manager', 202612221600100112
    UNION ALL SELECT 'sales_manager', 202612221600100113
    UNION ALL SELECT 'sales_manager', 202612221600100411
    UNION ALL SELECT 'sales_manager', 202612221600100412
    UNION ALL SELECT 'export_customs', 202612221600100001
    UNION ALL SELECT 'export_customs', 202612221600100101
) g
JOIN sys_role r ON r.role_key = g.role_key AND r.status = '0' AND r.del_flag = '0'
JOIN sys_menu m ON m.menu_id = g.menu_id AND m.status = '0'
WHERE NOT EXISTS (
    SELECT 1 FROM sys_role_menu x
    WHERE x.role_id = r.role_id AND x.menu_id = m.menu_id
);

-- ============================================================================
-- 2) 收敛旧 ERP 客户档案/客户合约入口（仅删除精确映射，保留销售订单/发货）
-- ============================================================================
DELETE rm
FROM sys_role_menu rm
JOIN sys_role r ON r.role_id = rm.role_id
JOIN (
    SELECT 'common' AS role_key, 2154 AS menu_id
    UNION ALL SELECT 'common', 2160
    UNION ALL SELECT 'common', 3141
    UNION ALL SELECT 'common', 3142
    UNION ALL SELECT 'common', 3143
    UNION ALL SELECT 'common', 3144
    UNION ALL SELECT 'common', 3145
    UNION ALL SELECT 'common', 3147
    UNION ALL SELECT 'common', 3148
    UNION ALL SELECT 'common', 3149
    UNION ALL SELECT 'salesperson', 2154
    UNION ALL SELECT 'salesperson', 2155
    UNION ALL SELECT 'salesperson', 2156
    UNION ALL SELECT 'salesperson', 2157
    UNION ALL SELECT 'salesperson', 2159
    UNION ALL SELECT 'salesperson', 2161
    UNION ALL SELECT 'salesperson', 2162
    UNION ALL SELECT 'salesperson', 2163
    UNION ALL SELECT 'salesperson', 2164
    UNION ALL SELECT 'salesperson', 2165
    UNION ALL SELECT 'salesperson', 2166
    UNION ALL SELECT 'salesperson', 2167
    UNION ALL SELECT 'salesperson', 2168
    UNION ALL SELECT 'salesperson', 2169
    UNION ALL SELECT 'salesperson', 2170
    UNION ALL SELECT 'salesperson', 3141
    UNION ALL SELECT 'salesperson', 3145
    UNION ALL SELECT 'salesperson', 3147
    UNION ALL SELECT 'salesperson', 3148
    UNION ALL SELECT 'salesperson', 3149
    UNION ALL SELECT 'salesperson', 3161
    UNION ALL SELECT 'salesperson', 3162
    UNION ALL SELECT 'salesperson', 3163
    UNION ALL SELECT 'salesperson', 3164
    UNION ALL SELECT 'salesperson', 3168
    UNION ALL SELECT 'salesperson', 4502
    UNION ALL SELECT 'sales_manager', 2154
    UNION ALL SELECT 'sales_manager', 2155
    UNION ALL SELECT 'sales_manager', 2156
    UNION ALL SELECT 'sales_manager', 2157
    UNION ALL SELECT 'sales_manager', 2158
    UNION ALL SELECT 'sales_manager', 2159
    UNION ALL SELECT 'sales_manager', 2160
    UNION ALL SELECT 'sales_manager', 2161
    UNION ALL SELECT 'sales_manager', 2162
    UNION ALL SELECT 'sales_manager', 2163
    UNION ALL SELECT 'sales_manager', 2164
    UNION ALL SELECT 'sales_manager', 2165
    UNION ALL SELECT 'sales_manager', 2166
    UNION ALL SELECT 'sales_manager', 2167
    UNION ALL SELECT 'sales_manager', 2168
    UNION ALL SELECT 'sales_manager', 2169
    UNION ALL SELECT 'sales_manager', 2170
    UNION ALL SELECT 'sales_manager', 3141
    UNION ALL SELECT 'sales_manager', 3142
    UNION ALL SELECT 'sales_manager', 3143
    UNION ALL SELECT 'sales_manager', 3144
    UNION ALL SELECT 'sales_manager', 3145
    UNION ALL SELECT 'sales_manager', 3147
    UNION ALL SELECT 'sales_manager', 3148
    UNION ALL SELECT 'sales_manager', 3149
    UNION ALL SELECT 'sales_manager', 3161
    UNION ALL SELECT 'sales_manager', 3162
    UNION ALL SELECT 'sales_manager', 3163
    UNION ALL SELECT 'sales_manager', 3164
    UNION ALL SELECT 'sales_manager', 3165
    UNION ALL SELECT 'sales_manager', 3166
    UNION ALL SELECT 'sales_manager', 3167
    UNION ALL SELECT 'sales_manager', 3168
    UNION ALL SELECT 'sales_manager', 4502
    UNION ALL SELECT 'export_customs', 2154
    UNION ALL SELECT 'export_customs', 2155
    UNION ALL SELECT 'export_customs', 2159
    UNION ALL SELECT 'export_customs', 2161
    UNION ALL SELECT 'export_customs', 2162
    UNION ALL SELECT 'export_customs', 2166
    UNION ALL SELECT 'export_customs', 2167
) g ON g.role_key = r.role_key AND g.menu_id = rm.menu_id;

-- ============================================================================
-- 3) 后置校验（只读）
-- ============================================================================
SELECT r.role_key,
       SUM(CASE WHEN m.menu_id = 202612221600100001 THEN 1 ELSE 0 END) AS crm_root,
       SUM(CASE WHEN m.menu_id = 202612221600100101 THEN 1 ELSE 0 END) AS crm_customer_page,
       SUM(CASE WHEN m.menu_id = 202612221600100401 THEN 1 ELSE 0 END) AS crm_contract_page,
       SUM(CASE WHEN m.menu_id IN (202612221600100111, 202612221600100112, 202612221600100113) THEN 1 ELSE 0 END) AS crm_customer_buttons,
       SUM(CASE WHEN m.menu_id IN (202612221600100411, 202612221600100412) THEN 1 ELSE 0 END) AS crm_contract_buttons
FROM sys_role r
LEFT JOIN sys_role_menu rm ON rm.role_id = r.role_id
LEFT JOIN sys_menu m ON m.menu_id = rm.menu_id
WHERE r.role_key IN ('common', 'salesperson', 'sales_manager', 'export_customs')
GROUP BY r.role_key
ORDER BY r.role_key;

SELECT r.role_key,
       SUM(CASE WHEN rm.menu_id IN (
           2154,2155,2156,2157,2158,2159,2160,2161,2162,2163,2164,2165,
           2166,2167,2168,2169,2170,3141,3142,3143,3144,3145,3146,3147,
           3148,3149,4502) THEN 1 ELSE 0 END) AS old_customer_remaining,
       SUM(CASE WHEN rm.menu_id IN (
           3161,3162,3163,3164,3165,3166,3167,3168) THEN 1 ELSE 0 END) AS old_contract_remaining,
       SUM(CASE WHEN rm.menu_id IN (
           2153,3151,3152,3153,3154,3155,3156,3157,3158,3159,3160,3169,4542,4543) THEN 1 ELSE 0 END) AS sales_entries_preserved
FROM sys_role r
LEFT JOIN sys_role_menu rm ON rm.role_id = r.role_id
WHERE r.role_key IN ('common', 'salesperson', 'sales_manager', 'export_customs')
GROUP BY r.role_key
ORDER BY r.role_key;

SELECT COUNT(*) AS crm_grant_total
FROM sys_role_menu rm
JOIN sys_role r ON r.role_id = rm.role_id
WHERE r.role_key IN ('common', 'salesperson', 'sales_manager', 'export_customs')
  AND rm.menu_id IN (
      202612221600100001,202612221600100101,202612221600100401,
      202612221600100111,202612221600100112,202612221600100113,
      202612221600100411,202612221600100412);
