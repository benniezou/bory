-- ============================================================================
-- 20261223_sales_archive_menu_role_grant.sql
-- BORY ERP 业务员/业务主管 客户管理其余页面菜单补齐（销售订单/发货/客户合约），幂等
--
-- 一、变更范围
--   1) 共同授予（salesperson + sales_manager）：
--      3151 销售订单（页面 sales:order:list）
--        3153 订单查询 / 3154 订单新增 / 3169 订单导入
--      3152 销售发货（页面 sales:delivery:list）
--        3157 发货查询 / 3158 发货新增 / 4542 发货修改
--      3161 客户合约（页面 customer:contract:list）
--        3162 合约查询 / 3163 合约新增 / 3164 合约修改 / 3168 合约导入
--   2) 仅 sales_manager 额外授予：
--      3155 订单审核 / 3156 订单作废
--      3159 发货过账 / 3160 发货作废 / 4543 发货反审核
--      3165 合约删除 / 3166 合约生效 / 3167 合约终止
--   3) 职责边界：业务员可录单、维护与查询，不授予审核/作废/过账/反审核/
--      合约生效终止删除等强控制权限；业务主管拥有三页面全部菜单权限。
--   4) 既有客户档案/联系人/地址/银行/负责人/标签/日志菜单权限保持不变。
--
-- 二、幂等策略
--   INSERT 按 (role_id, menu_id) NOT EXISTS 守卫；重复执行影响行数为 0。
--
-- 三、回滚（人工确认后执行，默认不执行；仅回收本脚本新增授权）
--   DELETE rm FROM sys_role_menu rm
--   JOIN sys_role r ON r.role_id = rm.role_id
--   WHERE (r.role_key = 'salesperson'
--          AND rm.menu_id IN (3151,3153,3154,3169,
--                             3152,3157,3158,4542,
--                             3161,3162,3163,3164,3168))
--      OR (r.role_key = 'sales_manager'
--          AND rm.menu_id IN (3151,3152,3153,3154,3155,3156,3157,3158,3159,3160,
--                             3161,3162,3163,3164,3165,3166,3167,3168,3169,
--                             4542,4543));
-- ============================================================================
SET NAMES utf8mb4;

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, g.menu_id
FROM (
    SELECT 'salesperson' AS role_key, 3151 AS menu_id
    UNION ALL SELECT 'salesperson', 3153
    UNION ALL SELECT 'salesperson', 3154
    UNION ALL SELECT 'salesperson', 3169
    UNION ALL SELECT 'salesperson', 3152
    UNION ALL SELECT 'salesperson', 3157
    UNION ALL SELECT 'salesperson', 3158
    UNION ALL SELECT 'salesperson', 4542
    UNION ALL SELECT 'salesperson', 3161
    UNION ALL SELECT 'salesperson', 3162
    UNION ALL SELECT 'salesperson', 3163
    UNION ALL SELECT 'salesperson', 3164
    UNION ALL SELECT 'salesperson', 3168
    UNION ALL SELECT 'sales_manager', 3151
    UNION ALL SELECT 'sales_manager', 3152
    UNION ALL SELECT 'sales_manager', 3153
    UNION ALL SELECT 'sales_manager', 3154
    UNION ALL SELECT 'sales_manager', 3155
    UNION ALL SELECT 'sales_manager', 3156
    UNION ALL SELECT 'sales_manager', 3157
    UNION ALL SELECT 'sales_manager', 3158
    UNION ALL SELECT 'sales_manager', 3159
    UNION ALL SELECT 'sales_manager', 3160
    UNION ALL SELECT 'sales_manager', 3161
    UNION ALL SELECT 'sales_manager', 3162
    UNION ALL SELECT 'sales_manager', 3163
    UNION ALL SELECT 'sales_manager', 3164
    UNION ALL SELECT 'sales_manager', 3165
    UNION ALL SELECT 'sales_manager', 3166
    UNION ALL SELECT 'sales_manager', 3167
    UNION ALL SELECT 'sales_manager', 3168
    UNION ALL SELECT 'sales_manager', 3169
    UNION ALL SELECT 'sales_manager', 4542
    UNION ALL SELECT 'sales_manager', 4543
) g
JOIN sys_role r ON r.role_key = g.role_key AND r.status = '0' AND r.del_flag = '0'
JOIN sys_menu m ON m.menu_id = g.menu_id AND m.status = '0'
WHERE NOT EXISTS (
    SELECT 1 FROM sys_role_menu x
    WHERE x.role_id = r.role_id AND x.menu_id = m.menu_id
);

-- ---------- 后置校验（只读） ----------
SELECT r.role_key, COUNT(rm.menu_id) AS granted_cnt
FROM sys_role r
LEFT JOIN sys_role_menu rm ON rm.role_id = r.role_id
 AND rm.menu_id IN (
   2153,2154,3151,3152,3153,3154,3155,3156,3157,3158,3159,3160,
   3161,3162,3163,3164,3165,3166,3167,3168,3169,4542,4543)
WHERE r.role_key IN ('salesperson', 'sales_manager')
GROUP BY r.role_key
ORDER BY r.role_key;

SELECT r.role_key, m.menu_id, m.menu_name, m.perms
FROM sys_role_menu rm
JOIN sys_role r ON r.role_id = rm.role_id
JOIN sys_menu m ON m.menu_id = rm.menu_id
WHERE r.role_key IN ('salesperson', 'sales_manager')
  AND m.menu_id IN (
   3151,3152,3153,3154,3155,3156,3157,3158,3159,3160,
   3161,3162,3163,3164,3165,3166,3167,3168,3169,4542,4543)
ORDER BY r.role_key, m.menu_id;
