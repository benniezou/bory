-- ============================================================================
-- QMS V1.0 质量管理 —— 菜单与权限（幂等：按 parent_id+path / parent_id+perms 守卫）
-- 根目录：质量管理 (path='qms', parent_id=0, order_num=6)；
-- 区域：质量工作台 / 检验管理 / 不合格管理 / 质量改善 / 质量基础数据 / 质量分析。
-- component 不带前导斜杠，对应 bory-ui/src/views/qms/<page>/index.vue。
-- 权限串命名沿用库内 模块:实体:动作 惯例（qms:task:list 等）。
-- 说明：旧「品保管理」(menu_id=3300) 的隐藏见 05_qms_v1_hide_legacy_qc.sql（可逆）。
-- ============================================================================

-- 根目录：质量管理
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '质量管理', 0, 6, 'qms', NULL, NULL, '', 1, 0, 'M', '0', '0', '', 'validCode', 'admin', NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = 0 AND path = 'qms');

SET @qms_root := (SELECT menu_id FROM sys_menu WHERE parent_id = 0 AND path = 'qms' LIMIT 1);

-- 二级：区域目录 + 质量工作台
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT v.menu_name, @qms_root, v.order_num, v.path, v.component, NULL, '', 1, 0, v.menu_type, '0', '0', v.perms, v.icon, 'admin', NOW()
FROM (
    SELECT '质量工作台' menu_name, 10 order_num, 'workbench' path, 'qms/dashboard/index' component, 'C' menu_type, 'qms:workbench:view' perms, 'dashboard' icon UNION ALL
    SELECT '检验管理', 20, 'inspection', NULL, 'M', '', 'list' UNION ALL
    SELECT '不合格管理', 30, 'nonconformance', NULL, 'M', '', 'warning' UNION ALL
    SELECT '质量改善', 40, 'improve', NULL, 'M', '', 'edit' UNION ALL
    SELECT '质量基础数据', 50, 'standard', NULL, 'M', '', 'form' UNION ALL
    SELECT '质量分析', 60, 'analysis', NULL, 'M', '', 'chart'
) v
WHERE @qms_root IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu m WHERE m.parent_id = @qms_root AND m.path = v.path);

-- 三级：页面菜单
SET @dir_inspection := (SELECT menu_id FROM sys_menu WHERE parent_id = @qms_root AND path = 'inspection' LIMIT 1);
SET @dir_nonconformance := (SELECT menu_id FROM sys_menu WHERE parent_id = @qms_root AND path = 'nonconformance' LIMIT 1);
SET @dir_improve := (SELECT menu_id FROM sys_menu WHERE parent_id = @qms_root AND path = 'improve' LIMIT 1);
SET @dir_standard := (SELECT menu_id FROM sys_menu WHERE parent_id = @qms_root AND path = 'standard' LIMIT 1);
SET @dir_analysis := (SELECT menu_id FROM sys_menu WHERE parent_id = @qms_root AND path = 'analysis' LIMIT 1);

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT v.menu_name, v.parent_id, v.order_num, v.path, v.component, NULL, '', 1, 0, 'C', '0', '0', v.perms, v.icon, 'admin', NOW()
FROM (
    SELECT '检验任务' menu_name, @dir_inspection parent_id, 10 order_num, 'task' path, 'qms/inspection/task/index' component, 'qms:task:list' perms, 'list' icon UNION ALL
    SELECT '检验执行单', @dir_inspection, 20, 'order', 'qms/inspection/order/index', 'qms:order:list', 'form' UNION ALL
    SELECT '不合格品', @dir_nonconformance, 10, 'ncr', 'qms/ncr/index', 'qms:ncr:list', 'warning' UNION ALL
    SELECT '质量冻结', @dir_nonconformance, 20, 'hold', 'qms/hold/index', 'qms:hold:list', 'lock' UNION ALL
    SELECT 'CAPA管理', @dir_improve, 10, 'capa', 'qms/capa/index', 'qms:capa:list', 'edit' UNION ALL
    SELECT '检验项目', @dir_standard, 10, 'item', 'qms/standard/item/index', 'qms:item:list', 'list' UNION ALL
    SELECT '缺陷代码', @dir_standard, 20, 'defect', 'qms/standard/defect/index', 'qms:defect:list', 'list' UNION ALL
    SELECT '抽样方案', @dir_standard, 30, 'sampling', 'qms/standard/sampling/index', 'qms:sampling:list', 'tree' UNION ALL
    SELECT '检验方案', @dir_standard, 40, 'plan', 'qms/standard/plan/index', 'qms:plan:list', 'form' UNION ALL
    SELECT '巡检规则', @dir_standard, 50, 'patrol', 'qms/standard/patrol/index', 'qms:patrol:list', 'time-range' UNION ALL
    SELECT '批次追溯', @dir_analysis, 10, 'trace', 'qms/analysis/trace/index', 'qms:trace:list', 'chart'
) v
WHERE v.parent_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu m WHERE m.parent_id = v.parent_id AND m.path = v.path);

-- 三级页面 ID
SET @page_task := (SELECT menu_id FROM sys_menu WHERE parent_id = @dir_inspection AND path = 'task' LIMIT 1);
SET @page_order := (SELECT menu_id FROM sys_menu WHERE parent_id = @dir_inspection AND path = 'order' LIMIT 1);
SET @page_ncr := (SELECT menu_id FROM sys_menu WHERE parent_id = @dir_nonconformance AND path = 'ncr' LIMIT 1);
SET @page_hold := (SELECT menu_id FROM sys_menu WHERE parent_id = @dir_nonconformance AND path = 'hold' LIMIT 1);
SET @page_capa := (SELECT menu_id FROM sys_menu WHERE parent_id = @dir_improve AND path = 'capa' LIMIT 1);
SET @page_item := (SELECT menu_id FROM sys_menu WHERE parent_id = @dir_standard AND path = 'item' LIMIT 1);
SET @page_defect := (SELECT menu_id FROM sys_menu WHERE parent_id = @dir_standard AND path = 'defect' LIMIT 1);
SET @page_sampling := (SELECT menu_id FROM sys_menu WHERE parent_id = @dir_standard AND path = 'sampling' LIMIT 1);
SET @page_plan := (SELECT menu_id FROM sys_menu WHERE parent_id = @dir_standard AND path = 'plan' LIMIT 1);
SET @page_patrol := (SELECT menu_id FROM sys_menu WHERE parent_id = @dir_standard AND path = 'patrol' LIMIT 1);
SET @page_trace := (SELECT menu_id FROM sys_menu WHERE parent_id = @dir_analysis AND path = 'trace' LIMIT 1);

-- 四级：按钮权限
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT v.menu_name, v.parent_id, v.order_num, '', NULL, NULL, '', 1, 0, 'F', '0', '0', v.perms, '#', 'admin', NOW()
FROM (
    -- 检验任务
    SELECT '任务查询' menu_name, @page_task parent_id, 1 order_num, 'qms:task:query' perms UNION ALL
    SELECT '任务新增', @page_task, 2, 'qms:task:add' UNION ALL
    SELECT '任务修改', @page_task, 3, 'qms:task:edit' UNION ALL
    SELECT '任务删除', @page_task, 4, 'qms:task:remove' UNION ALL
    SELECT '任务分配', @page_task, 5, 'qms:task:assign' UNION ALL
    SELECT '任务取消', @page_task, 6, 'qms:task:cancel' UNION ALL
    -- 检验执行单
    SELECT '执行单查询', @page_order, 1, 'qms:order:query' UNION ALL
    SELECT '开始检验', @page_order, 2, 'qms:order:start' UNION ALL
    SELECT '提交检验', @page_order, 3, 'qms:order:submit' UNION ALL
    SELECT '质量判定', @page_order, 4, 'qms:order:confirm' UNION ALL
    SELECT '复检', @page_order, 5, 'qms:order:reinspect' UNION ALL
    SELECT '执行单取消', @page_order, 6, 'qms:order:cancel' UNION ALL
    -- 不合格品
    SELECT '不合格查询', @page_ncr, 1, 'qms:ncr:query' UNION ALL
    SELECT '不合格登记', @page_ncr, 2, 'qms:ncr:add' UNION ALL
    SELECT '不合格修改', @page_ncr, 3, 'qms:ncr:edit' UNION ALL
    SELECT '不合格删除', @page_ncr, 4, 'qms:ncr:remove' UNION ALL
    SELECT '不合格关闭', @page_ncr, 5, 'qms:ncr:close' UNION ALL
    SELECT '处置评审申请', @page_ncr, 6, 'qms:disposition:add' UNION ALL
    SELECT '处置审批', @page_ncr, 7, 'qms:disposition:approve' UNION ALL
    SELECT '处置执行', @page_ncr, 8, 'qms:action:add' UNION ALL
    SELECT '处置完成', @page_ncr, 9, 'qms:action:complete' UNION ALL
    -- 质量冻结
    SELECT '冻结查询', @page_hold, 1, 'qms:hold:query' UNION ALL
    SELECT '冻结新增', @page_hold, 2, 'qms:hold:add' UNION ALL
    SELECT '授权释放', @page_hold, 3, 'qms:hold:release' UNION ALL
    SELECT '冻结取消', @page_hold, 4, 'qms:hold:cancel' UNION ALL
    -- CAPA
    SELECT 'CAPA查询', @page_capa, 1, 'qms:capa:query' UNION ALL
    SELECT 'CAPA新增', @page_capa, 2, 'qms:capa:add' UNION ALL
    SELECT 'CAPA修改', @page_capa, 3, 'qms:capa:edit' UNION ALL
    SELECT 'CAPA删除', @page_capa, 4, 'qms:capa:remove' UNION ALL
    SELECT 'CAPA关闭', @page_capa, 5, 'qms:capa:close' UNION ALL
    SELECT '措施维护', @page_capa, 6, 'qms:capa:action' UNION ALL
    SELECT '效果验证', @page_capa, 7, 'qms:capa:verify' UNION ALL
    -- 基础数据：检验项目
    SELECT '项目查询', @page_item, 1, 'qms:item:query' UNION ALL
    SELECT '项目新增', @page_item, 2, 'qms:item:add' UNION ALL
    SELECT '项目修改', @page_item, 3, 'qms:item:edit' UNION ALL
    SELECT '项目删除', @page_item, 4, 'qms:item:remove' UNION ALL
    -- 基础数据：缺陷代码
    SELECT '缺陷查询', @page_defect, 1, 'qms:defect:query' UNION ALL
    SELECT '缺陷新增', @page_defect, 2, 'qms:defect:add' UNION ALL
    SELECT '缺陷修改', @page_defect, 3, 'qms:defect:edit' UNION ALL
    SELECT '缺陷删除', @page_defect, 4, 'qms:defect:remove' UNION ALL
    -- 基础数据：抽样方案
    SELECT '抽样查询', @page_sampling, 1, 'qms:sampling:query' UNION ALL
    SELECT '抽样新增', @page_sampling, 2, 'qms:sampling:add' UNION ALL
    SELECT '抽样修改', @page_sampling, 3, 'qms:sampling:edit' UNION ALL
    SELECT '抽样删除', @page_sampling, 4, 'qms:sampling:remove' UNION ALL
    SELECT '抽样发布', @page_sampling, 5, 'qms:sampling:publish' UNION ALL
    -- 基础数据：检验方案
    SELECT '方案查询', @page_plan, 1, 'qms:plan:query' UNION ALL
    SELECT '方案新增', @page_plan, 2, 'qms:plan:add' UNION ALL
    SELECT '方案修改', @page_plan, 3, 'qms:plan:edit' UNION ALL
    SELECT '方案删除', @page_plan, 4, 'qms:plan:remove' UNION ALL
    SELECT '方案发布', @page_plan, 5, 'qms:plan:publish' UNION ALL
    -- 基础数据：巡检规则
    SELECT '巡检查询', @page_patrol, 1, 'qms:patrol:query' UNION ALL
    SELECT '巡检新增', @page_patrol, 2, 'qms:patrol:add' UNION ALL
    SELECT '巡检修改', @page_patrol, 3, 'qms:patrol:edit' UNION ALL
    SELECT '巡检删除', @page_patrol, 4, 'qms:patrol:remove' UNION ALL
    -- 质量分析：追溯
    SELECT '追溯查询', @page_trace, 1, 'qms:trace:query'
) v
WHERE v.parent_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu m WHERE m.parent_id = v.parent_id AND m.perms = v.perms);
