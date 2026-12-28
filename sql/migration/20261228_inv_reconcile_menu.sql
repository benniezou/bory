-- ============================================================================
-- 20261228_inv_reconcile_menu.sql
-- 库存台账对账只读复核页菜单（仓库管理目录下，位于库存盘点之后）。
--   页面：bory-ui/src/views/erp/inv/stock/reconcile/index.vue
--   接口：/inv/reconcile/latest、/inv/reconcile/audit、/inv/reconcile/recheck（只读 GET）
--   执行库：aerps（待用户授权后执行；执行前单表备份 sys_menu 并走 register-migration.sh 登记）。
--   授权：不写 sys_role_menu（默认不授予，admin 通配可用），由业务方按角色分配。
--   幂等：按 component 或 perms 判重，重复执行 0 变更。
--   回滚：DELETE FROM sys_menu WHERE component = 'erp/inv/stock/reconcile/index';
-- ============================================================================
SET NAMES utf8mb4;

SET @PARENT = COALESCE(
    (SELECT menu_id FROM `sys_menu` WHERE menu_id = 3100 AND menu_type = 'M' LIMIT 1),
    (SELECT menu_id FROM `sys_menu`
      WHERE menu_name = '仓库管理' AND menu_type = 'M' AND path = 'inv'
      LIMIT 1)
);

INSERT INTO `sys_menu`
    (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,
     `menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`,`remark`)
SELECT '对账复核', @PARENT, 7, 'reconcile', 'erp/inv/stock/reconcile/index', NULL, '', 1, 0,
       'C', '0', '0', 'inventory:reconcile:view', 'document', 'admin', NOW(),
       '库存台账对账只读复核：审计主档、差异 items 与失败 errors，支持按仓库ID单仓重算'
FROM DUAL
WHERE @PARENT IS NOT NULL
  AND NOT EXISTS (
      SELECT 1 FROM `sys_menu` x
      WHERE x.`component` = 'erp/inv/stock/reconcile/index'
         OR x.`perms` = 'inventory:reconcile:view'
  );

-- 自校验（只读，执行后跑）：
-- SELECT menu_id, menu_name, parent_id, order_num, menu_type, path, component, perms, visible, status
--   FROM sys_menu WHERE component = 'erp/inv/stock/reconcile/index' OR perms = 'inventory:reconcile:view';
-- SELECT COUNT(*) FROM sys_role_menu rm JOIN sys_menu m ON m.menu_id = rm.menu_id
--  WHERE m.perms = 'inventory:reconcile:view';  -- 期望 0（未给业务角色授权）
