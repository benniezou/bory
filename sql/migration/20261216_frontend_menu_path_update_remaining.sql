-- 20261216_frontend_menu_path_update_remaining.sql
-- 第三轮前端目录整理：pmc(plan/execution)、fms(workbench)、dispatch->dataproc、material->md、site
-- 同步 sys_menu.component，菜单 path、权限码与 HTTP 路由保持不变
-- 回滚：按下方 id 与旧 component 反向更新
SET NAMES utf8mb4;

UPDATE sys_menu SET component = 'dataproc/dispatch/source/index'   WHERE menu_id = 2001 AND component = 'dispatch/source/index';
UPDATE sys_menu SET component = 'dataproc/dispatch/standard/index' WHERE menu_id = 2008 AND component = 'dispatch/standard/index';
UPDATE sys_menu SET component = 'dataproc/dispatch/info/index'     WHERE menu_id = 2014 AND component = 'dispatch/info/index';
UPDATE sys_menu SET component = 'dataproc/dispatch/runlog/index'   WHERE menu_id = 2020 AND component = 'dispatch/runlog/index';
UPDATE sys_menu SET component = 'dataproc/sqldev/index'            WHERE menu_id = 2023 AND component = 'dispatch/sqldev/index';
UPDATE sys_menu SET component = 'dataproc/dispatch/setting/index'  WHERE menu_id = 2029 AND component = 'dispatch/setting/index';
UPDATE sys_menu SET component = 'dataproc/auth/index'              WHERE menu_id = 2100 AND component = 'dispatch/api/index';

UPDATE sys_menu SET component = 'md/material/index' WHERE menu_id = 2172 AND component = 'material/info/index';
UPDATE sys_menu SET component = 'md/bom/index'      WHERE menu_id = 2178 AND component = 'material/bom/index';

UPDATE sys_menu SET component = 'site/index' WHERE menu_id = 2222 AND component = 'site/info/index';

UPDATE sys_menu SET component = 'pmc/plan/demand/index'        WHERE menu_id = 3837 AND component = 'pmc/demand/index';
UPDATE sys_menu SET component = 'pmc/plan/mps/index'           WHERE menu_id = 3844 AND component = 'pmc/mps/index';
UPDATE sys_menu SET component = 'pmc/plan/schedule/index'      WHERE menu_id = 3851 AND component = 'pmc/schedule/index';
UPDATE sys_menu SET component = 'pmc/plan/calendar/index'      WHERE menu_id = 3858 AND component = 'pmc/calendar/index';
UPDATE sys_menu SET component = 'pmc/execution/kit/index'      WHERE menu_id = 3863 AND component = 'pmc/kit/index';
UPDATE sys_menu SET component = 'pmc/execution/monitor/index'  WHERE menu_id = 3866 AND component = 'pmc/monitor/index';
UPDATE sys_menu SET component = 'pmc/plan/change/index'        WHERE menu_id = 3869 AND component = 'pmc/change/index';

UPDATE sys_menu SET component = 'fms/workbench/index' WHERE menu_id = 4061 AND component = 'fms/dashboard/index';
