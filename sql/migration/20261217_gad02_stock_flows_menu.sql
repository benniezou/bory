-- ============================================================
-- GAD-02 行政零星采购 批次0：库存作业菜单与权限种子
--   父目录：4653（行政管理 / 零星采购）
--   页面（8）：调拨/盘点/冻结/报废/补货预警/库存月结/业务冲销/采购订单关联
--   按钮（45）：与 SupplyPermissions 常量一一对应
--   菜单 ID 段：5000-5099（已核对本地 aerps 现最大 menu_id=4996）
--
-- 幂等：按 menu_id 与 perms 双键 NOT EXISTS 守卫，可重复执行。
-- 回滚：
--   DELETE FROM sys_role_menu WHERE menu_id BETWEEN 5000 AND 5099;
--   DELETE FROM sys_menu WHERE menu_id BETWEEN 5000 AND 5099;
-- ============================================================

SET NAMES utf8mb4;

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, 4653, x.order_num, x.path, x.component, '', '',
       1, 0, 'C', '0', '0', x.perms, '#', 'admin', NOW(), x.remark
FROM (
    SELECT 5000 AS menu_id, '库存调拨' AS menu_name, 21 AS order_num,
           'purchase-stock-transfer' AS path, 'gad/purchase/stock-transfer/index' AS component,
           'gad:supply:stock:transfer:list' AS perms, 'GAD-02.2.4 库存调拨' AS remark
    UNION ALL SELECT 5010, '库存盘点', 22, 'purchase-stock-count', 'gad/purchase/stock-count/index',
           'gad:supply:stock:count:list', 'GAD-02.2.5 库存盘点'
    UNION ALL SELECT 5020, '库存冻结', 23, 'purchase-stock-freeze', 'gad/purchase/stock-freeze/index',
           'gad:supply:stock:freeze:list', 'GAD-02.2.6 库存冻结'
    UNION ALL SELECT 5030, '库存报废', 24, 'purchase-stock-scrap', 'gad/purchase/stock-scrap/index',
           'gad:supply:stock:scrap:list', 'GAD-02.2.6 库存报废'
    UNION ALL SELECT 5040, '补货预警', 25, 'purchase-stock-warning', 'gad/purchase/stock-warning/index',
           'gad:supply:stock:alert:list', 'GAD-02.2.7 安全库存与补货预警'
    UNION ALL SELECT 5050, '库存月结', 26, 'purchase-stock-period-close', 'gad/purchase/stock-period-close/index',
           'gad:supply:stock:period:list', 'GAD-02.2.7 库存月结'
    UNION ALL SELECT 5060, '业务冲销', 27, 'purchase-stock-reversal', 'gad/purchase/stock-reversal/index',
           'gad:supply:stock:reversal:list', 'GAD-02.2.7 库存业务冲销'
    UNION ALL SELECT 5070, '采购订单关联', 28, 'purchase-order-link', 'gad/purchase/order-link/index',
           'gad:supply:order-link:list', 'GAD-02.2.7 采购订单关联'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, x.parent_id, x.order_num, '', NULL, NULL, '',
       1, 0, 'F', '0', '0', x.perms, '#', 'admin', NOW(), 'GAD-02 库存作业'
FROM (
    SELECT 5001 AS menu_id, '调拨查询' AS menu_name, 5000 AS parent_id, 1 AS order_num, 'gad:supply:stock:transfer:query' AS perms
    UNION ALL SELECT 5002, '调拨新增', 5000, 2, 'gad:supply:stock:transfer:add'
    UNION ALL SELECT 5003, '调拨审批/驳回', 5000, 3, 'gad:supply:stock:transfer:review'
    UNION ALL SELECT 5004, '调拨发运', 5000, 4, 'gad:supply:stock:transfer:ship'
    UNION ALL SELECT 5005, '调拨签收', 5000, 5, 'gad:supply:stock:transfer:receive'
    UNION ALL SELECT 5006, '调拨取消', 5000, 6, 'gad:supply:stock:transfer:cancel'
    UNION ALL SELECT 5011, '盘点查询', 5010, 1, 'gad:supply:stock:count:query'
    UNION ALL SELECT 5012, '盘点新增', 5010, 2, 'gad:supply:stock:count:add'
    UNION ALL SELECT 5013, '盘点录入', 5010, 3, 'gad:supply:stock:count:entry'
    UNION ALL SELECT 5014, '盘点复盘', 5010, 4, 'gad:supply:stock:count:recheck'
    UNION ALL SELECT 5015, '盘点提交', 5010, 5, 'gad:supply:stock:count:submit'
    UNION ALL SELECT 5016, '盘点审批/驳回', 5010, 6, 'gad:supply:stock:count:review'
    UNION ALL SELECT 5017, '盘点查看账面数', 5010, 7, 'gad:supply:stock:count:view_book'
    UNION ALL SELECT 5018, '盘点过账', 5010, 8, 'gad:supply:stock:count:confirm'
    UNION ALL SELECT 5019, '盘点取消', 5010, 9, 'gad:supply:stock:count:cancel'
    UNION ALL SELECT 5021, '冻结查询', 5020, 1, 'gad:supply:stock:freeze:query'
    UNION ALL SELECT 5022, '冻结新增', 5020, 2, 'gad:supply:stock:freeze:add'
    UNION ALL SELECT 5023, '解冻复核', 5020, 3, 'gad:supply:stock:freeze:release'
    UNION ALL SELECT 5024, '冻结取消', 5020, 4, 'gad:supply:stock:freeze:cancel'
    UNION ALL SELECT 5031, '报废查询', 5030, 1, 'gad:supply:stock:scrap:query'
    UNION ALL SELECT 5032, '报废新增', 5030, 2, 'gad:supply:stock:scrap:add'
    UNION ALL SELECT 5033, '报废审批/驳回', 5030, 3, 'gad:supply:stock:scrap:review'
    UNION ALL SELECT 5034, '报废处置', 5030, 4, 'gad:supply:stock:scrap:dispose'
    UNION ALL SELECT 5035, '报废取消', 5030, 5, 'gad:supply:stock:scrap:cancel'
    UNION ALL SELECT 5041, '预警查询', 5040, 1, 'gad:supply:stock:alert:query'
    UNION ALL SELECT 5042, '预警评估', 5040, 2, 'gad:supply:stock:alert:evaluate'
    UNION ALL SELECT 5043, '预警确认', 5040, 3, 'gad:supply:stock:alert:acknowledge'
    UNION ALL SELECT 5044, '预警处理', 5040, 4, 'gad:supply:stock:alert:handle'
    UNION ALL SELECT 5045, '预警关闭', 5040, 5, 'gad:supply:stock:alert:close'
    UNION ALL SELECT 5046, '预警忽略', 5040, 6, 'gad:supply:stock:alert:ignore'
    UNION ALL SELECT 5047, '预警重开', 5040, 7, 'gad:supply:stock:alert:reopen'
    UNION ALL SELECT 5051, '月结查询', 5050, 1, 'gad:supply:stock:period:query'
    UNION ALL SELECT 5052, '月结生成', 5050, 2, 'gad:supply:stock:period:generate'
    UNION ALL SELECT 5053, '月结核对', 5050, 3, 'gad:supply:stock:period:check'
    UNION ALL SELECT 5054, '月结关闭', 5050, 4, 'gad:supply:stock:period:close'
    UNION ALL SELECT 5055, '月结重开', 5050, 5, 'gad:supply:stock:period:reopen'
    UNION ALL SELECT 5061, '冲销查询', 5060, 1, 'gad:supply:stock:reversal:query'
    UNION ALL SELECT 5062, '冲销新增', 5060, 2, 'gad:supply:stock:reversal:add'
    UNION ALL SELECT 5063, '冲销审批/驳回', 5060, 3, 'gad:supply:stock:reversal:review'
    UNION ALL SELECT 5064, '冲销过账', 5060, 4, 'gad:supply:stock:reversal:post'
    UNION ALL SELECT 5065, '冲销取消', 5060, 5, 'gad:supply:stock:reversal:cancel'
    UNION ALL SELECT 5071, '订单关联查询', 5070, 1, 'gad:supply:order-link:query'
    UNION ALL SELECT 5072, '订单关联新增', 5070, 2, 'gad:supply:order-link:add'
    UNION ALL SELECT 5073, '订单关联移除', 5070, 3, 'gad:supply:order-link:remove'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.menu_id BETWEEN 5000 AND 5099
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm
                   WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);

SELECT (SELECT COUNT(*) FROM sys_menu WHERE menu_id BETWEEN 5000 AND 5099) AS menus_added,
       (SELECT COUNT(*) FROM sys_role_menu WHERE role_id = 1 AND menu_id BETWEEN 5000 AND 5099) AS grants_added;
