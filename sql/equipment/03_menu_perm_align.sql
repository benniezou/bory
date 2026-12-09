-- =============================================================================
-- 设备一体化：菜单按钮权限标识对齐
--
-- 01 脚本按设计文档预置了 equipment:device:bind，后端主子挂载接口实际使用
-- equipment:device:attach（新建附属子设备 / 解绑子设备共用），此处将历史数据
-- 对齐，避免按钮可见但接口 403。脚本幂等，可重复执行。
-- =============================================================================

UPDATE `sys_menu` SET `perms` = 'equipment:device:attach'
WHERE `perms` = 'equipment:device:bind';

UPDATE `sys_menu` SET `menu_name` = '附属子设备'
WHERE `perms` = 'equipment:device:attach' AND `menu_name` = '主子绑定';
