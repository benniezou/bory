-- ============================================================================
-- 修复「接口授权」菜单页面空白
-- 现象：点击顶栏/侧栏「接口授权」进入 /auth 后内容区空白。
-- 原因：sys_menu 2100 为目录(M)且无子页面，而前端存在对应工作台页面
--       src/views/dispatch/api/index.vue（公司/应用/接口定义三栏），
--       没有任何菜单行指向它，路由生成后该页无组件可渲染。
-- 处理：2100 目录改为菜单(C)，组件指向 dispatch/api/index；按钮权限
--       (2101-2135) 仍作为其子级继续生效。
-- 说明：仅改菜单类型与组件，不动菜单名/路径/可见性，可回滚（见末尾）。
-- 幂等：重复执行无副作用。
-- ============================================================================

UPDATE sys_menu
SET menu_type = 'C',
    component = 'dispatch/api/index'
WHERE menu_id = 2100
  AND (menu_type <> 'C' OR component IS NULL OR component <> 'dispatch/api/index');

-- 回滚语句（如确认该页不再使用，手工执行）：
-- UPDATE sys_menu SET menu_type = 'M', component = NULL WHERE menu_id = 2100;
