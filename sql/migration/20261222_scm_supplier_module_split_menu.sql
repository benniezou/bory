-- 20261222_scm_supplier_module_split_menu.sql
-- 供应商管理从 bory-erp 拆入 bory-scm：前端视图由 views/erp/supplier/info 迁至 views/scm/supplier/info
-- 仅同步 sys_menu.component；菜单 path、权限码与 HTTP 路由 /supplier/** 保持不变
-- 回滚：UPDATE sys_menu SET component = 'erp/supplier/info/index' WHERE menu_id = 2137 AND component = 'scm/supplier/info/index';
SET NAMES utf8mb4;

UPDATE sys_menu SET component = 'scm/supplier/info/index' WHERE menu_id = 2137 AND component = 'erp/supplier/info/index';
