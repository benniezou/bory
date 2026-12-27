-- ============================================================================
-- 20261223_customer_archive_menu_role_grant.sql
-- BORY ERP 业务员/业务主管客户档案页面菜单补齐，幂等
--
-- 一、变更范围
--   按角色补齐客户档案目录（2153）、页面（2154）及页面功能所需按钮菜单：
--   1) 共同授予（salesperson + sales_manager）：
--      2153 客户管理（目录）
--      2154 客户档案（页面，customer:info:list）
--      2155 客户查询 / 2156 客户新增 / 2157 客户修改 / 2159 客户导出
--      2161-2165 联系人列表/查询/新增/修改/删除
--      2166-2170 地址列表/查询/新增/修改/删除
--      3141 银行账户列表（只读）
--      3145 负责人履历列表
--      3147 客户标签列表 / 3148 客户标签绑定
--      3149 客户变更日志
--   2) 仅 sales_manager 额外授予：
--      2158 客户删除
--      3142-3144 银行账户新增/修改/删除
--   3) 已存在授权保持不动（不在本脚本 DELETE 范围）：
--      - salesperson  : 4502 customer:info:unmask
--      - sales_manager: 2160 customer:info:assign + 4502 customer:info:unmask
--   4) 3146 负责人移交（customer:owner:add）已因接口权限收口到
--      customer:info:assign 而失效，本次不授予；移交能力仅 sales_manager 具备。
--
-- 二、幂等策略
--   INSERT 按 (role_id, menu_id) NOT EXISTS 守卫；重复执行影响行数为 0。
--
-- 三、回滚（人工确认后执行，默认不执行；仅回收本脚本新增授权）
--   DELETE rm FROM sys_role_menu rm
--   JOIN sys_role r ON r.role_id = rm.role_id
--   WHERE (r.role_key = 'salesperson'
--          AND rm.menu_id IN (2153,2154,2155,2156,2157,2159,
--                             2161,2162,2163,2164,2165,2166,2167,2168,2169,2170,
--                             3141,3145,3147,3148,3149))
--      OR (r.role_key = 'sales_manager'
--          AND rm.menu_id IN (2153,2154,2155,2156,2157,2158,2159,
--                             2161,2162,2163,2164,2165,2166,2167,2168,2169,2170,
--                             3141,3142,3143,3144,3145,3147,3148,3149));
-- ============================================================================
SET NAMES utf8mb4;

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, g.menu_id
FROM (
    SELECT 'salesperson' AS role_key, 2153 AS menu_id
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
    UNION ALL SELECT 'sales_manager', 2153
    UNION ALL SELECT 'sales_manager', 2154
    UNION ALL SELECT 'sales_manager', 2155
    UNION ALL SELECT 'sales_manager', 2156
    UNION ALL SELECT 'sales_manager', 2157
    UNION ALL SELECT 'sales_manager', 2158
    UNION ALL SELECT 'sales_manager', 2159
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
) g
JOIN sys_role r ON r.role_key = g.role_key AND r.del_flag = '0'
JOIN sys_menu m ON m.menu_id = g.menu_id AND m.status = '0'
WHERE NOT EXISTS (
    SELECT 1 FROM sys_role_menu x
    WHERE x.role_id = r.role_id AND x.menu_id = m.menu_id
);

-- ---------- 后置校验（只读） ----------
SELECT r.role_key, COUNT(rm.menu_id) AS customer_menu_count
FROM sys_role r
LEFT JOIN sys_role_menu rm
  ON rm.role_id = r.role_id
 AND rm.menu_id IN (
     2153,2154,2155,2156,2157,2158,2159,2160,2161,2162,2163,2164,2165,
     2166,2167,2168,2169,2170,3141,3142,3143,3144,3145,3146,3147,3148,3149,4502)
WHERE r.role_key IN ('salesperson', 'sales_manager') AND r.del_flag = '0'
GROUP BY r.role_key
ORDER BY r.role_key;

SELECT r.role_key, m.menu_id, m.menu_name, m.perms, m.menu_type
FROM sys_role_menu rm
JOIN sys_role r ON r.role_id = rm.role_id
JOIN sys_menu m ON m.menu_id = rm.menu_id
WHERE r.role_key IN ('salesperson', 'sales_manager')
  AND m.menu_id IN (
     2153,2154,2155,2156,2157,2158,2159,2160,2161,2162,2163,2164,2165,
     2166,2167,2168,2169,2170,3141,3142,3143,3144,3145,3146,3147,3148,3149,4502)
ORDER BY r.role_key, m.menu_id;
