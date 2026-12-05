-- 资产台账导入：Excel 导入与模板下载按钮权限
-- 幂等：已存在同 perms 的按钮则跳过
insert into sys_menu (menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, update_by, update_time, remark)
select '资产导入', 3411, 6, '', null, null, '', 1, 0, 'F', '0', '0',
       'asset:info:import', '#', 'admin', sysdate(), '', null, 'Excel 导入与模板下载'
from dual
where not exists (select 1 from sys_menu where perms = 'asset:info:import');
