-- 20261216_gad_menu_path_update.sql
-- 前端 GAD 目录按后端业务域整理：views/gad/office-location -> views/gad/site/office-location
-- 同步 sys_menu.component，菜单 path、权限码与路由合同保持不变
-- 回滚：
-- UPDATE sys_menu
-- SET component = 'gad/office-location/index'
-- WHERE perms = 'gad:base:place:list'
--   AND component = 'gad/site/office-location/index';
SET NAMES utf8mb4;

UPDATE sys_menu
SET component = 'gad/site/office-location/index'
WHERE perms = 'gad:base:place:list'
  AND component = 'gad/office-location/index';
