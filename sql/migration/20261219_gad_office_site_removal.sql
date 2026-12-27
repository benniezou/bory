-- 20261219_gad_office_site_removal.sql
-- 背景：地点 V2 重构后，地点档案（site）为地点信息唯一基准；「办公场所档案」及
--   「办公场所变更历史」已整体下线（后端 com.bory.gad.site.office.**、OfficeSiteController、
--   前端 views/gad/site/office-location/**、api/gad/site/office-*.ts 均已删除）。
-- 本脚本清理数据库残留：办公场所菜单与角色授权、gad_place_usage 字典、两张办公场所表。
-- 请购交付地点校验改走地点主档端口 SiteLocationGateway，不再依赖办公场所档案。
-- 执行前：
--   1) 已备份 gad_office_site / gad_office_site_history 至
--      deploy/backups/20261219_gad_office_site_before_drop.sql.gz（含 .sha256）；
--   2) 确认包含本次清理的构建已部署（/gad/base/place/** 端点已下线，前端页面已移除）。
-- 幂等：DELETE / DROP TABLE IF EXISTS 可重复执行。
-- 回滚：从上述备份恢复两张表；菜单/字典从全库备份或历史迁移脚本恢复。
SET NAMES utf8mb4;

-- ============ 1. 菜单与角色授权 ============
-- 覆盖菜单 4654「办公场所」及按钮 4655-4659（按 perms/component 匹配，不依赖固定 menu_id）
DELETE rm FROM sys_role_menu rm
JOIN sys_menu m ON m.menu_id = rm.menu_id
WHERE m.perms LIKE 'gad:base:place:%'
   OR m.component LIKE '%office-location%';

DELETE FROM sys_menu
WHERE perms LIKE 'gad:base:place:%'
   OR component LIKE '%office-location%';

-- ============ 2. 字典 ============
-- GAD 字典（gad_dict_type / gad_dict_item）
DELETE i FROM gad_dict_item i
JOIN gad_dict_type t ON t.id = i.dict_type_id
WHERE t.dict_code = 'gad_place_usage';

DELETE FROM gad_dict_type WHERE dict_code = 'gad_place_usage';

-- 系统字典兜底清理（当前无数据，保持幂等）
DELETE FROM sys_dict_data WHERE dict_type = 'gad_place_usage';
DELETE FROM sys_dict_type WHERE dict_type = 'gad_place_usage';

-- ============ 3. 办公场所档案与变更历史表 ============
DROP TABLE IF EXISTS gad_office_site_history;
DROP TABLE IF EXISTS gad_office_site;

-- ============ 4. 后置校验（只读） ============
-- 预期：menu_left=0、role_menu_left=0、gad_dict_type_left=0、gad_dict_item_left=0、
--       sys_dict_type_left=0、sys_dict_data_left=0、office_table_left=0
SELECT 'menu_left' AS chk, COUNT(*) AS cnt FROM sys_menu
  WHERE perms LIKE 'gad:base:place:%' OR component LIKE '%office-location%'
UNION ALL
SELECT 'role_menu_left', COUNT(*) FROM sys_role_menu rm
  JOIN sys_menu m ON m.menu_id = rm.menu_id
  WHERE m.perms LIKE 'gad:base:place:%' OR m.component LIKE '%office-location%'
UNION ALL
SELECT 'gad_dict_type_left', COUNT(*) FROM gad_dict_type WHERE dict_code = 'gad_place_usage'
UNION ALL
SELECT 'gad_dict_item_left', COUNT(*) FROM gad_dict_item i
  JOIN gad_dict_type t ON t.id = i.dict_type_id WHERE t.dict_code = 'gad_place_usage'
UNION ALL
SELECT 'sys_dict_type_left', COUNT(*) FROM sys_dict_type WHERE dict_type = 'gad_place_usage'
UNION ALL
SELECT 'sys_dict_data_left', COUNT(*) FROM sys_dict_data WHERE dict_type = 'gad_place_usage'
UNION ALL
SELECT 'office_table_left', COUNT(*) FROM information_schema.tables
  WHERE table_schema = DATABASE() AND table_name IN ('gad_office_site', 'gad_office_site_history');
