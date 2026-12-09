-- ============================================================================
-- 资产域（bory-ams：asset / eam / tooling）菜单与权限基线
-- 幂等：目录/页面按 (parent_id, path) 守卫，按钮按 (parent_id, perms) 守卫
-- 来源：开发库 aerps.sys_menu 快照（2026-12-09），113 行 = 4 目录 + 18 页面 + 91 按钮
-- 与 sql/pm/04_pm_v1_menu.sql 同风格：不写死 menu_id（交给自增），create_time 用 NOW()
-- 未复现开发库的 update_by / update_time（属运行时审计列，不作为种子内容）
-- ============================================================================

-- 根目录 资产管理 (开发库 menu_id=3410)
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '资产管理', 0, 5, 'asset', NULL, NULL, 'Asset', 1, 0, 'M', '0', '0', '', 'component', '资产管理模块目录', 'admin', NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = 0 AND path = 'asset');
SET @menu_root_asset := (SELECT menu_id FROM sys_menu WHERE parent_id = 0 AND path = 'asset' LIMIT 1);

-- 根目录 基础数据 (开发库 menu_id=3140)
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '基础数据', 0, 9, 'md', NULL, NULL, '', 1, 0, 'M', '0', '0', '', 'build', '', 'admin', NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = 0 AND path = 'md');
SET @menu_root_md := (SELECT menu_id FROM sys_menu WHERE parent_id = 0 AND path = 'md' LIMIT 1);

-- 根目录 模具管理 (开发库 menu_id=3580)
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '模具管理', 0, 15, 'tooling', NULL, NULL, '', 1, 0, 'M', '0', '0', NULL, 'tool', '模具档案/使用/寿命/保养/维修目录', 'admin', NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = 0 AND path = 'tooling');
SET @menu_root_tooling := (SELECT menu_id FROM sys_menu WHERE parent_id = 0 AND path = 'tooling' LIMIT 1);

-- 根目录 设备管理 (开发库 menu_id=3667)
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '设备管理', 0, 60, 'eam', NULL, NULL, '', 1, 0, 'M', '0', '0', NULL, 'tool', 'EAM设备管理目录', 'admin', NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = 0 AND path = 'eam');
SET @menu_root_eam := (SELECT menu_id FROM sys_menu WHERE parent_id = 0 AND path = 'eam' LIMIT 1);

-- md / 资产分类
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '资产分类', @menu_root_md, 1, 'category', 'asset/category/index', NULL, '', 1, 0, 'C', '0', '0', 'asset:category:list', 'list', '固定资产分类字典与分类默认折旧规则', 'admin', NOW()
FROM DUAL WHERE @menu_root_md IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_root_md AND path = 'category');
SET @menu_md_category := (SELECT menu_id FROM sys_menu WHERE parent_id = @menu_root_md AND path = 'category' LIMIT 1);
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '分类查询', @menu_md_category, 1, '', '', NULL, '', 1, 0, 'F', '0', '0', 'asset:category:query', '#', NULL, 'admin', NOW()
FROM DUAL WHERE @menu_md_category IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_md_category AND perms = 'asset:category:query');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '分类新增', @menu_md_category, 2, '', '', NULL, '', 1, 0, 'F', '0', '0', 'asset:category:add', '#', NULL, 'admin', NOW()
FROM DUAL WHERE @menu_md_category IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_md_category AND perms = 'asset:category:add');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '分类修改', @menu_md_category, 3, '', '', NULL, '', 1, 0, 'F', '0', '0', 'asset:category:edit', '#', NULL, 'admin', NOW()
FROM DUAL WHERE @menu_md_category IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_md_category AND perms = 'asset:category:edit');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '分类删除', @menu_md_category, 4, '', '', NULL, '', 1, 0, 'F', '0', '0', 'asset:category:remove', '#', NULL, 'admin', NOW()
FROM DUAL WHERE @menu_md_category IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_md_category AND perms = 'asset:category:remove');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '折旧默认规则', @menu_md_category, 5, '', '', NULL, '', 1, 0, 'F', '0', '0', 'asset:category:depreciation', '#', NULL, 'admin', NOW()
FROM DUAL WHERE @menu_md_category IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_md_category AND perms = 'asset:category:depreciation');

-- asset / 资产台账
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '资产台账', @menu_root_asset, 1, 'info', 'asset/info/index', NULL, 'AssetInfo', 1, 0, 'C', '0', '0', 'asset:info:list', 'list', '资产主档台账与分类扩展', 'admin', NOW()
FROM DUAL WHERE @menu_root_asset IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_root_asset AND path = 'info');
SET @menu_asset_info := (SELECT menu_id FROM sys_menu WHERE parent_id = @menu_root_asset AND path = 'info' LIMIT 1);
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '台账查询', @menu_asset_info, 1, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'asset:info:query', '#', '', 'admin', NOW()
FROM DUAL WHERE @menu_asset_info IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_asset_info AND perms = 'asset:info:query');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '台账新增', @menu_asset_info, 2, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'asset:info:add', '#', '', 'admin', NOW()
FROM DUAL WHERE @menu_asset_info IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_asset_info AND perms = 'asset:info:add');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '台账修改', @menu_asset_info, 3, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'asset:info:edit', '#', '', 'admin', NOW()
FROM DUAL WHERE @menu_asset_info IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_asset_info AND perms = 'asset:info:edit');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '台账删除', @menu_asset_info, 4, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'asset:info:remove', '#', '', 'admin', NOW()
FROM DUAL WHERE @menu_asset_info IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_asset_info AND perms = 'asset:info:remove');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '资产导入', @menu_asset_info, 6, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'asset:info:import', '#', 'Excel 导入与模板下载', 'admin', NOW()
FROM DUAL WHERE @menu_asset_info IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_asset_info AND perms = 'asset:info:import');

-- asset / 待转固
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '待转固', @menu_root_asset, 2, 'capitalization', 'asset/capitalization/index', NULL, 'AssetCapitalization', 1, 0, 'C', '0', '0', 'asset:capitalization:list', 'shopping', '采购收货合格行转入待转固池', 'admin', NOW()
FROM DUAL WHERE @menu_root_asset IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_root_asset AND path = 'capitalization');
SET @menu_asset_capitalization := (SELECT menu_id FROM sys_menu WHERE parent_id = @menu_root_asset AND path = 'capitalization' LIMIT 1);
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '待转固查询', @menu_asset_capitalization, 1, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'asset:capitalization:query', '#', '', 'admin', NOW()
FROM DUAL WHERE @menu_asset_capitalization IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_asset_capitalization AND perms = 'asset:capitalization:query');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '转固确认', @menu_asset_capitalization, 2, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'asset:capitalization:confirm', '#', '', 'admin', NOW()
FROM DUAL WHERE @menu_asset_capitalization IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_asset_capitalization AND perms = 'asset:capitalization:confirm');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '放弃转固', @menu_asset_capitalization, 3, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'asset:capitalization:discard', '#', '', 'admin', NOW()
FROM DUAL WHERE @menu_asset_capitalization IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_asset_capitalization AND perms = 'asset:capitalization:discard');

-- asset / 变更调拨
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '变更调拨', @menu_root_asset, 3, 'change', 'asset/change/index', NULL, 'AssetChange', 1, 0, 'C', '0', '0', 'asset:change:list', 'swap', '领用/转移/退库/状态变更', 'admin', NOW()
FROM DUAL WHERE @menu_root_asset IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_root_asset AND path = 'change');
SET @menu_asset_change := (SELECT menu_id FROM sys_menu WHERE parent_id = @menu_root_asset AND path = 'change' LIMIT 1);
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '变更查询', @menu_asset_change, 1, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'asset:change:query', '#', '', 'admin', NOW()
FROM DUAL WHERE @menu_asset_change IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_asset_change AND perms = 'asset:change:query');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '变更登记', @menu_asset_change, 2, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'asset:change:add', '#', '', 'admin', NOW()
FROM DUAL WHERE @menu_asset_change IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_asset_change AND perms = 'asset:change:add');

-- asset / 点检管理
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '点检管理', @menu_root_asset, 4, 'inspection', 'asset/inspection/index', NULL, 'AssetInspection', 1, 0, 'C', '1', '0', 'asset:inspectRecord:list', 'setting', '点检模板与执行记录', 'admin', NOW()
FROM DUAL WHERE @menu_root_asset IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_root_asset AND path = 'inspection');
SET @menu_asset_inspection := (SELECT menu_id FROM sys_menu WHERE parent_id = @menu_root_asset AND path = 'inspection' LIMIT 1);
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '模板查询', @menu_asset_inspection, 1, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'asset:inspectTemplate:query', '#', '', 'admin', NOW()
FROM DUAL WHERE @menu_asset_inspection IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_asset_inspection AND perms = 'asset:inspectTemplate:query');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '模板新增', @menu_asset_inspection, 2, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'asset:inspectTemplate:add', '#', '', 'admin', NOW()
FROM DUAL WHERE @menu_asset_inspection IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_asset_inspection AND perms = 'asset:inspectTemplate:add');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '模板修改', @menu_asset_inspection, 3, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'asset:inspectTemplate:edit', '#', '', 'admin', NOW()
FROM DUAL WHERE @menu_asset_inspection IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_asset_inspection AND perms = 'asset:inspectTemplate:edit');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '模板删除', @menu_asset_inspection, 4, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'asset:inspectTemplate:remove', '#', '', 'admin', NOW()
FROM DUAL WHERE @menu_asset_inspection IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_asset_inspection AND perms = 'asset:inspectTemplate:remove');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '点检查询', @menu_asset_inspection, 5, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'asset:inspectRecord:query', '#', '', 'admin', NOW()
FROM DUAL WHERE @menu_asset_inspection IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_asset_inspection AND perms = 'asset:inspectRecord:query');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '点检执行', @menu_asset_inspection, 6, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'asset:inspectRecord:add', '#', '异常项自动生成维修单', 'admin', NOW()
FROM DUAL WHERE @menu_asset_inspection IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_asset_inspection AND perms = 'asset:inspectRecord:add');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '模板列表', @menu_asset_inspection, 7, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'asset:inspectTemplate:list', '#', '模板 Tab 列表权限（页面权限为点检记录列表）', 'admin', NOW()
FROM DUAL WHERE @menu_asset_inspection IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_asset_inspection AND perms = 'asset:inspectTemplate:list');

-- asset / 折旧计提
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '折旧计提', @menu_root_asset, 6, 'depreciation', 'asset/depreciation/index', NULL, 'AssetDepreciation', 1, 0, 'C', '0', '0', 'asset:depreciation:list', 'money', '月度计提批次与明细', 'admin', NOW()
FROM DUAL WHERE @menu_root_asset IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_root_asset AND path = 'depreciation');
SET @menu_asset_depreciation := (SELECT menu_id FROM sys_menu WHERE parent_id = @menu_root_asset AND path = 'depreciation' LIMIT 1);
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '折旧查询', @menu_asset_depreciation, 1, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'asset:depreciation:query', '#', '', 'admin', NOW()
FROM DUAL WHERE @menu_asset_depreciation IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_asset_depreciation AND perms = 'asset:depreciation:query');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '折旧试算', @menu_asset_depreciation, 1, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'asset:depreciation:preview', '#', '', 'admin', NOW()
FROM DUAL WHERE @menu_asset_depreciation IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_asset_depreciation AND perms = 'asset:depreciation:preview');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '折旧执行', @menu_asset_depreciation, 2, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'asset:depreciation:run', '#', '按月计提，同期幂等', 'admin', NOW()
FROM DUAL WHERE @menu_asset_depreciation IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_asset_depreciation AND perms = 'asset:depreciation:run');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '折旧冲销', @menu_asset_depreciation, 2, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'asset:depreciation:reverse', '#', '', 'admin', NOW()
FROM DUAL WHERE @menu_asset_depreciation IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_asset_depreciation AND perms = 'asset:depreciation:reverse');

-- asset / 报废记录
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '报废记录', @menu_root_asset, 7, 'scrap', 'asset/scrap/index', NULL, 'AssetScrap', 1, 0, 'C', '0', '0', 'asset:scrap:list', 'document', '报废单与净值快照', 'admin', NOW()
FROM DUAL WHERE @menu_root_asset IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_root_asset AND path = 'scrap');
SET @menu_asset_scrap := (SELECT menu_id FROM sys_menu WHERE parent_id = @menu_root_asset AND path = 'scrap' LIMIT 1);
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '报废查询', @menu_asset_scrap, 1, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'asset:scrap:query', '#', '', 'admin', NOW()
FROM DUAL WHERE @menu_asset_scrap IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_asset_scrap AND perms = 'asset:scrap:query');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '报废办理', @menu_asset_scrap, 2, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'asset:scrap:add', '#', '', 'admin', NOW()
FROM DUAL WHERE @menu_asset_scrap IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_asset_scrap AND perms = 'asset:scrap:add');

-- tooling / 模具档案
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '模具档案', @menu_root_tooling, 2, 'archive', 'tooling/archive/index', NULL, 'ToolingArchive', 1, 0, 'C', '0', '0', 'tooling:mold:list', 'form', '模具主档：建档/验收/启停/报废/所有权/位置', 'admin', NOW()
FROM DUAL WHERE @menu_root_tooling IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_root_tooling AND path = 'archive');
SET @menu_tooling_archive := (SELECT menu_id FROM sys_menu WHERE parent_id = @menu_root_tooling AND path = 'archive' LIMIT 1);
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '模具查询', @menu_tooling_archive, 1, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'tooling:mold:query', '#', '', 'admin', NOW()
FROM DUAL WHERE @menu_tooling_archive IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_tooling_archive AND perms = 'tooling:mold:query');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '模具新增', @menu_tooling_archive, 2, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'tooling:mold:add', '#', '', 'admin', NOW()
FROM DUAL WHERE @menu_tooling_archive IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_tooling_archive AND perms = 'tooling:mold:add');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '模具修改', @menu_tooling_archive, 3, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'tooling:mold:edit', '#', '', 'admin', NOW()
FROM DUAL WHERE @menu_tooling_archive IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_tooling_archive AND perms = 'tooling:mold:edit');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '模具删除', @menu_tooling_archive, 4, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'tooling:mold:remove', '#', '', 'admin', NOW()
FROM DUAL WHERE @menu_tooling_archive IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_tooling_archive AND perms = 'tooling:mold:remove');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '启用停用', @menu_tooling_archive, 5, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'tooling:mold:enable', '#', '仅改 enabled 不动 status', 'admin', NOW()
FROM DUAL WHERE @menu_tooling_archive IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_tooling_archive AND perms = 'tooling:mold:enable');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '模具报废', @menu_tooling_archive, 6, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'tooling:mold:scrap', '#', '', 'admin', NOW()
FROM DUAL WHERE @menu_tooling_archive IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_tooling_archive AND perms = 'tooling:mold:scrap');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '位置移动', @menu_tooling_archive, 7, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'tooling:mold:site', '#', '', 'admin', NOW()
FROM DUAL WHERE @menu_tooling_archive IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_tooling_archive AND perms = 'tooling:mold:site');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '所有权变更', @menu_tooling_archive, 8, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'tooling:mold:ownership', '#', '', 'admin', NOW()
FROM DUAL WHERE @menu_tooling_archive IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_tooling_archive AND perms = 'tooling:mold:ownership');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '超寿命放行', @menu_tooling_archive, 9, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'tooling:mold:release', '#', '', 'admin', NOW()
FROM DUAL WHERE @menu_tooling_archive IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_tooling_archive AND perms = 'tooling:mold:release');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '提交验收', @menu_tooling_archive, 10, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'tooling:mold:submit', '#', 'DRAFT→PENDING_ACCEPTANCE', 'admin', NOW()
FROM DUAL WHERE @menu_tooling_archive IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_tooling_archive AND perms = 'tooling:mold:submit');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '验收通过', @menu_tooling_archive, 11, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'tooling:mold:accept', '#', 'PENDING_ACCEPTANCE→AVAILABLE', 'admin', NOW()
FROM DUAL WHERE @menu_tooling_archive IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_tooling_archive AND perms = 'tooling:mold:accept');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '产品新增', @menu_tooling_archive, 12, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'tooling:mold:product:add', '#', '', 'admin', NOW()
FROM DUAL WHERE @menu_tooling_archive IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_tooling_archive AND perms = 'tooling:mold:product:add');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '产品修改', @menu_tooling_archive, 13, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'tooling:mold:product:edit', '#', '', 'admin', NOW()
FROM DUAL WHERE @menu_tooling_archive IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_tooling_archive AND perms = 'tooling:mold:product:edit');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '产品删除', @menu_tooling_archive, 14, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'tooling:mold:product:remove', '#', '', 'admin', NOW()
FROM DUAL WHERE @menu_tooling_archive IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_tooling_archive AND perms = 'tooling:mold:product:remove');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '组件新增', @menu_tooling_archive, 15, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'tooling:mold:component:add', '#', '', 'admin', NOW()
FROM DUAL WHERE @menu_tooling_archive IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_tooling_archive AND perms = 'tooling:mold:component:add');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '组件修改', @menu_tooling_archive, 16, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'tooling:mold:component:edit', '#', '', 'admin', NOW()
FROM DUAL WHERE @menu_tooling_archive IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_tooling_archive AND perms = 'tooling:mold:component:edit');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '组件删除', @menu_tooling_archive, 17, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'tooling:mold:component:remove', '#', '', 'admin', NOW()
FROM DUAL WHERE @menu_tooling_archive IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_tooling_archive AND perms = 'tooling:mold:component:remove');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '附件维护', @menu_tooling_archive, 18, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'tooling:mold:file:manage', '#', '上传/删除共用', 'admin', NOW()
FROM DUAL WHERE @menu_tooling_archive IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_tooling_archive AND perms = 'tooling:mold:file:manage');

-- tooling / 生产使用
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '生产使用', @menu_root_tooling, 3, 'usage', 'tooling/usage/index', NULL, 'ToolingUsage', 1, 0, 'C', '0', '0', 'tooling:usage:list', 'log', '上模/下模/冲销：可用模具选择与使用记录', 'admin', NOW()
FROM DUAL WHERE @menu_root_tooling IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_root_tooling AND path = 'usage');
SET @menu_tooling_usage := (SELECT menu_id FROM sys_menu WHERE parent_id = @menu_root_tooling AND path = 'usage' LIMIT 1);
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '上模', @menu_tooling_usage, 1, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'tooling:usage:start', '#', '可用模具选择后上模登记', 'admin', NOW()
FROM DUAL WHERE @menu_tooling_usage IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_tooling_usage AND perms = 'tooling:usage:start');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '下模', @menu_tooling_usage, 2, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'tooling:usage:finish', '#', '下模结算（006）', 'admin', NOW()
FROM DUAL WHERE @menu_tooling_usage IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_tooling_usage AND perms = 'tooling:usage:finish');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '冲销', @menu_tooling_usage, 3, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'tooling:usage:cancel', '#', '寿命回退（008）', 'admin', NOW()
FROM DUAL WHERE @menu_tooling_usage IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_tooling_usage AND perms = 'tooling:usage:cancel');

-- tooling / 寿命管理
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '寿命管理', @menu_root_tooling, 4, 'life', 'tooling/life/index', NULL, 'ToolingLife', 1, 0, 'C', '0', '0', 'tooling:life:list', 'chart', '寿命台账/人工调整/预警列表/超寿命放行', 'admin', NOW()
FROM DUAL WHERE @menu_root_tooling IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_root_tooling AND path = 'life');
SET @menu_tooling_life := (SELECT menu_id FROM sys_menu WHERE parent_id = @menu_root_tooling AND path = 'life' LIMIT 1);
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '寿命调整', @menu_tooling_life, 1, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'tooling:life:adjust', '#', '人工调整累计寿命/修改设计寿命（写 ADJUST 台账）', 'admin', NOW()
FROM DUAL WHERE @menu_tooling_life IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_tooling_life AND perms = 'tooling:life:adjust');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '预警查看', @menu_tooling_life, 2, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'tooling:life:warning', '#', '按预警等级排序的模具列表', 'admin', NOW()
FROM DUAL WHERE @menu_tooling_life IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_tooling_life AND perms = 'tooling:life:warning');

-- tooling / 基础配置
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '基础配置', @menu_root_tooling, 7, 'config', 'tooling/config/index', NULL, 'ToolingConfig', 1, 0, 'C', '0', '0', 'tooling:config:list', 'edit', '模具类型与预警阈值', 'admin', NOW()
FROM DUAL WHERE @menu_root_tooling IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_root_tooling AND path = 'config');
SET @menu_tooling_config := (SELECT menu_id FROM sys_menu WHERE parent_id = @menu_root_tooling AND path = 'config' LIMIT 1);
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '类型配置查询', @menu_tooling_config, 1, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'tooling:config:query', '#', '', 'admin', NOW()
FROM DUAL WHERE @menu_tooling_config IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_tooling_config AND perms = 'tooling:config:query');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '类型配置编辑', @menu_tooling_config, 2, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'tooling:config:edit', '#', '', 'admin', NOW()
FROM DUAL WHERE @menu_tooling_config IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_tooling_config AND perms = 'tooling:config:edit');

-- eam / 设备工作台
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '设备工作台', @menu_root_eam, 1, 'dashboard', 'eam/dashboard/index', NULL, '', 1, 0, 'C', '0', '0', 'eam:dashboard:view', 'dashboard', NULL, 'admin', NOW()
FROM DUAL WHERE @menu_root_eam IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_root_eam AND path = 'dashboard');
SET @menu_eam_dashboard := (SELECT menu_id FROM sys_menu WHERE parent_id = @menu_root_eam AND path = 'dashboard' LIMIT 1);

-- eam / 设备档案
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '设备档案', @menu_root_eam, 2, 'archive', 'eam/archive/index', NULL, '', 1, 0, 'C', '0', '0', 'eam:equipment:list', 'build', NULL, 'admin', NOW()
FROM DUAL WHERE @menu_root_eam IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_root_eam AND path = 'archive');
SET @menu_eam_archive := (SELECT menu_id FROM sys_menu WHERE parent_id = @menu_root_eam AND path = 'archive' LIMIT 1);
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '设备查询', @menu_eam_archive, 1, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'eam:equipment:query', '#', NULL, 'admin', NOW()
FROM DUAL WHERE @menu_eam_archive IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_eam_archive AND perms = 'eam:equipment:query');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '设备新增', @menu_eam_archive, 2, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'eam:equipment:add', '#', NULL, 'admin', NOW()
FROM DUAL WHERE @menu_eam_archive IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_eam_archive AND perms = 'eam:equipment:add');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '设备修改', @menu_eam_archive, 3, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'eam:equipment:edit', '#', NULL, 'admin', NOW()
FROM DUAL WHERE @menu_eam_archive IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_eam_archive AND perms = 'eam:equipment:edit');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '设备删除', @menu_eam_archive, 4, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'eam:equipment:remove', '#', NULL, 'admin', NOW()
FROM DUAL WHERE @menu_eam_archive IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_eam_archive AND perms = 'eam:equipment:remove');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '设备导出', @menu_eam_archive, 5, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'eam:equipment:export', '#', NULL, 'admin', NOW()
FROM DUAL WHERE @menu_eam_archive IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_eam_archive AND perms = 'eam:equipment:export');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '设备引入', @menu_eam_archive, 6, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'eam:equipment:import', '#', NULL, 'admin', NOW()
FROM DUAL WHERE @menu_eam_archive IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_eam_archive AND perms = 'eam:equipment:import');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '同步快照', @menu_eam_archive, 7, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'eam:equipment:sync', '#', NULL, 'admin', NOW()
FROM DUAL WHERE @menu_eam_archive IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_eam_archive AND perms = 'eam:equipment:sync');

-- eam / 维修工单
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '维修工单', @menu_root_eam, 3, 'repair', 'eam/repair/index', NULL, 'AssetRepair', 1, 0, 'C', '0', '0', 'eam:repair:list', 'tool', '报修/维修/完结', 'admin', NOW()
FROM DUAL WHERE @menu_root_eam IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_root_eam AND path = 'repair');
SET @menu_eam_repair := (SELECT menu_id FROM sys_menu WHERE parent_id = @menu_root_eam AND path = 'repair' LIMIT 1);
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '维修查询', @menu_eam_repair, 1, 'repair', 'eam/repair/index', NULL, '', 1, 0, 'F', '0', '0', 'eam:repair:query', '#', '', 'admin', NOW()
FROM DUAL WHERE @menu_eam_repair IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_eam_repair AND perms = 'eam:repair:query');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '维修报修', @menu_eam_repair, 2, 'repair', 'eam/repair/index', NULL, '', 1, 0, 'F', '0', '0', 'eam:repair:add', '#', '', 'admin', NOW()
FROM DUAL WHERE @menu_eam_repair IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_eam_repair AND perms = 'eam:repair:add');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '开始维修', @menu_eam_repair, 3, 'repair', 'eam/repair/index', NULL, '', 1, 0, 'F', '0', '0', 'eam:repair:start', '#', '', 'admin', NOW()
FROM DUAL WHERE @menu_eam_repair IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_eam_repair AND perms = 'eam:repair:start');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '完结核验', @menu_eam_repair, 4, 'repair', 'eam/repair/index', NULL, '', 1, 0, 'F', '0', '0', 'eam:repair:complete', '#', '', 'admin', NOW()
FROM DUAL WHERE @menu_eam_repair IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_eam_repair AND perms = 'eam:repair:complete');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '无法修复', @menu_eam_repair, 5, 'repair', 'eam/repair/index', NULL, '', 1, 0, 'F', '0', '0', 'eam:repair:unrepairable', '#', '资产保持维修中，待报废处理', 'admin', NOW()
FROM DUAL WHERE @menu_eam_repair IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_eam_repair AND perms = 'eam:repair:unrepairable');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '备件登记', @menu_eam_repair, 6, 'repair', 'eam/repair/index', NULL, '', 1, 0, 'F', '0', '0', 'eam:repair:part', '#', '', 'admin', NOW()
FROM DUAL WHERE @menu_eam_repair IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_eam_repair AND perms = 'eam:repair:part');

-- eam / 点检管理
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '点检管理', @menu_root_eam, 4, 'inspection', 'eam/inspection/index', NULL, '', 1, 0, 'C', '0', '0', 'eam:inspectionRecord:list', 'eye-open', NULL, 'admin', NOW()
FROM DUAL WHERE @menu_root_eam IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_root_eam AND path = 'inspection');
SET @menu_eam_inspection := (SELECT menu_id FROM sys_menu WHERE parent_id = @menu_root_eam AND path = 'inspection' LIMIT 1);
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '点检模板列表', @menu_eam_inspection, 1, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'eam:inspectionTemplate:list', '#', NULL, 'admin', NOW()
FROM DUAL WHERE @menu_eam_inspection IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_eam_inspection AND perms = 'eam:inspectionTemplate:list');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '点检模板查询', @menu_eam_inspection, 2, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'eam:inspectionTemplate:query', '#', NULL, 'admin', NOW()
FROM DUAL WHERE @menu_eam_inspection IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_eam_inspection AND perms = 'eam:inspectionTemplate:query');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '点检模板新增', @menu_eam_inspection, 3, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'eam:inspectionTemplate:add', '#', NULL, 'admin', NOW()
FROM DUAL WHERE @menu_eam_inspection IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_eam_inspection AND perms = 'eam:inspectionTemplate:add');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '点检模板修改', @menu_eam_inspection, 4, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'eam:inspectionTemplate:edit', '#', NULL, 'admin', NOW()
FROM DUAL WHERE @menu_eam_inspection IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_eam_inspection AND perms = 'eam:inspectionTemplate:edit');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '点检模板删除', @menu_eam_inspection, 5, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'eam:inspectionTemplate:remove', '#', NULL, 'admin', NOW()
FROM DUAL WHERE @menu_eam_inspection IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_eam_inspection AND perms = 'eam:inspectionTemplate:remove');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '点检项目列表', @menu_eam_inspection, 6, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'eam:inspectionItem:list', '#', NULL, 'admin', NOW()
FROM DUAL WHERE @menu_eam_inspection IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_eam_inspection AND perms = 'eam:inspectionItem:list');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '点检项目查询', @menu_eam_inspection, 7, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'eam:inspectionItem:query', '#', NULL, 'admin', NOW()
FROM DUAL WHERE @menu_eam_inspection IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_eam_inspection AND perms = 'eam:inspectionItem:query');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '点检项目新增', @menu_eam_inspection, 8, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'eam:inspectionItem:add', '#', NULL, 'admin', NOW()
FROM DUAL WHERE @menu_eam_inspection IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_eam_inspection AND perms = 'eam:inspectionItem:add');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '点检项目修改', @menu_eam_inspection, 9, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'eam:inspectionItem:edit', '#', NULL, 'admin', NOW()
FROM DUAL WHERE @menu_eam_inspection IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_eam_inspection AND perms = 'eam:inspectionItem:edit');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '点检项目删除', @menu_eam_inspection, 10, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'eam:inspectionItem:remove', '#', NULL, 'admin', NOW()
FROM DUAL WHERE @menu_eam_inspection IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_eam_inspection AND perms = 'eam:inspectionItem:remove');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '点检记录查询', @menu_eam_inspection, 11, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'eam:inspectionRecord:query', '#', NULL, 'admin', NOW()
FROM DUAL WHERE @menu_eam_inspection IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_eam_inspection AND perms = 'eam:inspectionRecord:query');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '点检记录新增', @menu_eam_inspection, 12, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'eam:inspectionRecord:add', '#', NULL, 'admin', NOW()
FROM DUAL WHERE @menu_eam_inspection IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_eam_inspection AND perms = 'eam:inspectionRecord:add');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '点检记录修改', @menu_eam_inspection, 13, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'eam:inspectionRecord:edit', '#', NULL, 'admin', NOW()
FROM DUAL WHERE @menu_eam_inspection IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_eam_inspection AND perms = 'eam:inspectionRecord:edit');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '点检记录删除', @menu_eam_inspection, 14, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'eam:inspectionRecord:remove', '#', NULL, 'admin', NOW()
FROM DUAL WHERE @menu_eam_inspection IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_eam_inspection AND perms = 'eam:inspectionRecord:remove');

-- eam / 保养管理
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '保养管理', @menu_root_eam, 5, 'maintenance', 'eam/maintenance/index', NULL, '', 1, 0, 'C', '0', '0', 'eam:maintenance:list', 'date', NULL, 'admin', NOW()
FROM DUAL WHERE @menu_root_eam IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_root_eam AND path = 'maintenance');
SET @menu_eam_maintenance := (SELECT menu_id FROM sys_menu WHERE parent_id = @menu_root_eam AND path = 'maintenance' LIMIT 1);
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '保养查询', @menu_eam_maintenance, 1, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'eam:maintenance:query', '#', NULL, 'admin', NOW()
FROM DUAL WHERE @menu_eam_maintenance IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_eam_maintenance AND perms = 'eam:maintenance:query');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '保养新增', @menu_eam_maintenance, 2, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'eam:maintenance:add', '#', NULL, 'admin', NOW()
FROM DUAL WHERE @menu_eam_maintenance IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_eam_maintenance AND perms = 'eam:maintenance:add');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '保养修改', @menu_eam_maintenance, 3, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'eam:maintenance:edit', '#', NULL, 'admin', NOW()
FROM DUAL WHERE @menu_eam_maintenance IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_eam_maintenance AND perms = 'eam:maintenance:edit');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '保养删除', @menu_eam_maintenance, 4, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'eam:maintenance:remove', '#', NULL, 'admin', NOW()
FROM DUAL WHERE @menu_eam_maintenance IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_eam_maintenance AND perms = 'eam:maintenance:remove');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '开始执行', @menu_eam_maintenance, 5, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'eam:maintenance:start', '#', NULL, 'admin', NOW()
FROM DUAL WHERE @menu_eam_maintenance IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_eam_maintenance AND perms = 'eam:maintenance:start');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '保养完工', @menu_eam_maintenance, 6, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'eam:maintenance:complete', '#', NULL, 'admin', NOW()
FROM DUAL WHERE @menu_eam_maintenance IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_eam_maintenance AND perms = 'eam:maintenance:complete');

-- eam / 校准管理
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '校准管理', @menu_root_eam, 6, 'calibration', 'eam/calibration/index', NULL, '', 1, 0, 'C', '0', '0', 'eam:calibration:list', 'skill', NULL, 'admin', NOW()
FROM DUAL WHERE @menu_root_eam IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_root_eam AND path = 'calibration');
SET @menu_eam_calibration := (SELECT menu_id FROM sys_menu WHERE parent_id = @menu_root_eam AND path = 'calibration' LIMIT 1);
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '校准查询', @menu_eam_calibration, 1, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'eam:calibration:query', '#', NULL, 'admin', NOW()
FROM DUAL WHERE @menu_eam_calibration IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_eam_calibration AND perms = 'eam:calibration:query');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '校准新增', @menu_eam_calibration, 2, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'eam:calibration:add', '#', NULL, 'admin', NOW()
FROM DUAL WHERE @menu_eam_calibration IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_eam_calibration AND perms = 'eam:calibration:add');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '校准修改', @menu_eam_calibration, 3, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'eam:calibration:edit', '#', NULL, 'admin', NOW()
FROM DUAL WHERE @menu_eam_calibration IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_eam_calibration AND perms = 'eam:calibration:edit');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '校准删除', @menu_eam_calibration, 4, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'eam:calibration:remove', '#', NULL, 'admin', NOW()
FROM DUAL WHERE @menu_eam_calibration IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_eam_calibration AND perms = 'eam:calibration:remove');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '校准续期', @menu_eam_calibration, 5, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'eam:calibration:renew', '#', NULL, 'admin', NOW()
FROM DUAL WHERE @menu_eam_calibration IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_eam_calibration AND perms = 'eam:calibration:renew');

-- eam / 设备统计
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, remark, create_by, create_time)
SELECT '设备统计', @menu_root_eam, 7, 'statistics', 'eam/statistics/index', NULL, '', 1, 0, 'C', '0', '0', 'eam:statistics:view', 'chart', NULL, 'admin', NOW()
FROM DUAL WHERE @menu_root_eam IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @menu_root_eam AND path = 'statistics');
SET @menu_eam_statistics := (SELECT menu_id FROM sys_menu WHERE parent_id = @menu_root_eam AND path = 'statistics' LIMIT 1);

-- ----------------------------------------------------------------------------
-- 角色授权：开发库仅「普通角色 role_id=2」持有资产域 67 条菜单授权。
-- 若目标环境不应默认放开，请删除本段（授权属组织策略，不属页面结构）。
-- ----------------------------------------------------------------------------

-- 开发库授权集合：role_id=2（普通角色）× 本域 67 个菜单
-- 用集合式写入而非逐条查表：64 个 perms 在全表内唯一（实测仅 monitor:cache:list / pm:project:query 重复，均不在此集合），
-- 3 个空 perms 的目录按 parent_id=0 + path 定位，结果与开发库行数一致。
-- 注意（开发库既有状态，本文件原样复现不修正）：设备管理目录 path='eam' 未授权，
--   但其子页「维修工单」及 6 个按钮已授权 —— 若沿用此集合，非管理员看不到设备管理整个目录。
-- 若目标环境不应默认放开授权，请删除本段（授权属组织策略，不属页面结构）。
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 2, m.menu_id
  FROM sys_menu m
 WHERE (m.perms IN ('asset:capitalization:confirm', 'asset:capitalization:discard', 'asset:capitalization:list', 'asset:capitalization:query', 'asset:change:add', 'asset:change:list', 'asset:change:query', 'asset:depreciation:list', 'asset:depreciation:preview', 'asset:depreciation:query', 'asset:depreciation:reverse', 'asset:depreciation:run', 'asset:info:add', 'asset:info:edit', 'asset:info:list', 'asset:info:query', 'asset:info:remove', 'asset:inspectRecord:add', 'asset:inspectRecord:list', 'asset:inspectRecord:query', 'asset:inspectTemplate:add', 'asset:inspectTemplate:edit', 'asset:inspectTemplate:list', 'asset:inspectTemplate:query', 'asset:inspectTemplate:remove', 'asset:scrap:add', 'asset:scrap:list', 'asset:scrap:query', 'eam:repair:add', 'eam:repair:complete', 'eam:repair:list', 'eam:repair:part', 'eam:repair:query', 'eam:repair:start', 'eam:repair:unrepairable', 'tooling:config:edit', 'tooling:config:list', 'tooling:config:query', 'tooling:life:adjust', 'tooling:life:list', 'tooling:life:warning', 'tooling:mold:accept', 'tooling:mold:add', 'tooling:mold:component:add', 'tooling:mold:component:edit', 'tooling:mold:component:remove', 'tooling:mold:edit', 'tooling:mold:enable', 'tooling:mold:file:manage', 'tooling:mold:list', 'tooling:mold:ownership', 'tooling:mold:product:add', 'tooling:mold:product:edit', 'tooling:mold:product:remove', 'tooling:mold:query', 'tooling:mold:release', 'tooling:mold:remove', 'tooling:mold:scrap', 'tooling:mold:site', 'tooling:mold:submit', 'tooling:usage:cancel', 'tooling:usage:finish', 'tooling:usage:list', 'tooling:usage:start')
        OR (m.parent_id = 0 AND m.path IN ('asset', 'md', 'tooling')))
   AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = 2 AND rm.menu_id = m.menu_id);
