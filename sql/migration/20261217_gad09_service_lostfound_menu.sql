-- ============================================================
-- GAD-09 行政事务管理 批次2A：行政服务 / 失物招领 菜单与权限种子
--   父目录：4653（行政管理）
--   页面（4）：行政服务分类 / 行政服务项目 / 行政服务申请 / 失物招领
--   按钮（35）：与 ServiceCatalogPermissions / ServiceRequestPermissions / LostFoundPermissions
--               常量一一对应（合计 39 个权限码，含页面 list 权限）
--     * 行政服务分类：5200-5204（category:list 为页面权限；query/add/edit/status）
--     * 行政服务项目：5210-5215（item:list 为页面权限；query/add/edit/status/requirement）
--     * 行政服务申请：5225-5237（request:list 为页面权限；
--       query/add/edit/submit/review/handle/complete/confirm/reopen/withdraw/cancel/evaluate）
--     * 失物招领：5245-5259（lostfound:list 为页面权限；
--       query/add/edit/store/transfer/destroy/close/claim/claimquery/verify/review/deliver/confirm/cancel）
--   菜单 ID 段：5200-5264
--
-- 幂等：按 menu_id 与 perms 双键 NOT EXISTS 守卫，可重复执行。
-- 回滚：
--   DELETE FROM sys_role_menu WHERE menu_id BETWEEN 5200 AND 5264;
--   DELETE FROM sys_menu WHERE menu_id BETWEEN 5200 AND 5264;
-- ============================================================

SET NAMES utf8mb4;

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, 4653, x.order_num, x.path, x.component, '', '',
       1, 0, 'C', '0', '0', x.perms, '#', 'admin', NOW(), x.remark
FROM (
    SELECT 5200 AS menu_id, '行政服务分类' AS menu_name, 38 AS order_num,
           'service-category' AS path, 'gad/affair/service-category/index' AS component,
           'gad:affair:category:list' AS perms, 'GAD-09.1 行政服务分类' AS remark
    UNION ALL SELECT 5210, '行政服务项目', 39, 'service-item', 'gad/affair/service-item/index',
           'gad:affair:item:list', 'GAD-09.2 行政服务项目'
    UNION ALL SELECT 5225, '行政服务申请', 40, 'service-request', 'gad/affair/service-request/index',
           'gad:affair:request:list', 'GAD-09.3 行政服务申请'
    UNION ALL SELECT 5245, '失物招领', 41, 'lost-found', 'gad/affair/lost-found/index',
           'gad:affair:lostfound:list', 'GAD-09.18 失物招领'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, x.parent_id, x.order_num, '', NULL, NULL, '',
       1, 0, 'F', '0', '0', x.perms, '#', 'admin', NOW(), 'GAD-09 行政事务管理'
FROM (
    SELECT 5201 AS menu_id, '服务分类查询' AS menu_name, 5200 AS parent_id, 1 AS order_num, 'gad:affair:category:query' AS perms
    UNION ALL SELECT 5202, '服务分类新增', 5200, 2, 'gad:affair:category:add'
    UNION ALL SELECT 5203, '服务分类修改', 5200, 3, 'gad:affair:category:edit'
    UNION ALL SELECT 5204, '服务分类启停', 5200, 4, 'gad:affair:category:status'
    UNION ALL SELECT 5211, '服务项目查询', 5210, 1, 'gad:affair:item:query'
    UNION ALL SELECT 5212, '服务项目新增', 5210, 2, 'gad:affair:item:add'
    UNION ALL SELECT 5213, '服务项目修改', 5210, 3, 'gad:affair:item:edit'
    UNION ALL SELECT 5214, '服务项目启停', 5210, 4, 'gad:affair:item:status'
    UNION ALL SELECT 5215, '服务项目要求维护', 5210, 5, 'gad:affair:item:requirement'
    UNION ALL SELECT 5226, '服务申请查询', 5225, 1, 'gad:affair:request:query'
    UNION ALL SELECT 5227, '服务申请新增', 5225, 2, 'gad:affair:request:add'
    UNION ALL SELECT 5228, '服务申请修改', 5225, 3, 'gad:affair:request:edit'
    UNION ALL SELECT 5229, '服务申请提交', 5225, 4, 'gad:affair:request:submit'
    UNION ALL SELECT 5230, '服务申请审核', 5225, 5, 'gad:affair:request:review'
    UNION ALL SELECT 5231, '服务申请处理', 5225, 6, 'gad:affair:request:handle'
    UNION ALL SELECT 5232, '服务申请完成', 5225, 7, 'gad:affair:request:complete'
    UNION ALL SELECT 5233, '服务申请确认', 5225, 8, 'gad:affair:request:confirm'
    UNION ALL SELECT 5234, '服务申请退回重开', 5225, 9, 'gad:affair:request:reopen'
    UNION ALL SELECT 5235, '服务申请撤回', 5225, 10, 'gad:affair:request:withdraw'
    UNION ALL SELECT 5236, '服务申请取消', 5225, 11, 'gad:affair:request:cancel'
    UNION ALL SELECT 5237, '服务申请评价', 5225, 12, 'gad:affair:request:evaluate'
    UNION ALL SELECT 5246, '失物记录查询', 5245, 1, 'gad:affair:lostfound:query'
    UNION ALL SELECT 5247, '失物登记', 5245, 2, 'gad:affair:lostfound:add'
    UNION ALL SELECT 5248, '失物修改', 5245, 3, 'gad:affair:lostfound:edit'
    UNION ALL SELECT 5249, '失物入库保管', 5245, 4, 'gad:affair:lostfound:store'
    UNION ALL SELECT 5250, '失物移交', 5245, 5, 'gad:affair:lostfound:transfer'
    UNION ALL SELECT 5251, '失物销毁', 5245, 6, 'gad:affair:lostfound:destroy'
    UNION ALL SELECT 5252, '失物关闭', 5245, 7, 'gad:affair:lostfound:close'
    UNION ALL SELECT 5253, '失物认领申请', 5245, 8, 'gad:affair:lostfound:claim'
    UNION ALL SELECT 5254, '失物认领查询', 5245, 9, 'gad:affair:lostfound:claimquery'
    UNION ALL SELECT 5255, '失物认领核验', 5245, 10, 'gad:affair:lostfound:verify'
    UNION ALL SELECT 5256, '失物认领审批', 5245, 11, 'gad:affair:lostfound:review'
    UNION ALL SELECT 5257, '失物认领交付', 5245, 12, 'gad:affair:lostfound:deliver'
    UNION ALL SELECT 5258, '失物领取确认', 5245, 13, 'gad:affair:lostfound:confirm'
    UNION ALL SELECT 5259, '失物认领取消', 5245, 14, 'gad:affair:lostfound:cancel'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.menu_id BETWEEN 5200 AND 5264
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm
                   WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);

SELECT (SELECT COUNT(*) FROM sys_menu WHERE menu_id BETWEEN 5200 AND 5264) AS menus_added,
       (SELECT COUNT(*) FROM sys_role_menu WHERE role_id = 1 AND menu_id BETWEEN 5200 AND 5264) AS grants_added;
