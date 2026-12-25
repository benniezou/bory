-- ============================================================================
-- 20261225_hrm_position_relation_menu_seed.sql
-- HRM-R4-1：岗位上下级关系 5 个权限串补齐（幂等种子）
--   代码侧：bory-admin/.../web/controller/hrm/position/PositionRelationController.java
--           perms = hrm:position-relation:{list,query,add,edit,remove}
--   页面侧：bory-ui/src/views/hrm/position/index.vue、components/PositionRelationPanel.vue
--           （页面实际引用 list / add / edit；接口按五动作统一补齐 query / remove）
--   契约侧：bory-ui/src/api/hrm/position/positionRelation.ts
--
-- 与既有迁移的关系：
--   20261222_hrm_position_management_schema.sql 已建 hr_position_relation 表（未执行未登记）；
--   20261222_hrm_position_management_menu.sql 也定义了同名 5 个 F 权限与 admin 授权（未执行未登记）。
--   本脚本与它重叠但均为按 perms NOT EXISTS 幂等：谁先执行都安全，重复执行不会产生重复行。
--
-- 幂等：按 perms 判存在；菜单 ID 全自增，不占用固定号段（尤其 3200-3399）。
-- 回滚（确认无 sys_role_menu 引用后手工执行，默认注释）：
--   DELETE FROM `sys_role_menu` WHERE `menu_id` IN (
--     SELECT `menu_id` FROM `sys_menu` WHERE `perms` LIKE 'hrm:position-relation:%'
--   );
--   DELETE FROM `sys_menu` WHERE `perms` LIKE 'hrm:position-relation:%';
-- ============================================================================
SET NAMES utf8mb4;

-- ---------- 1) 父级：既有"岗位管理" C 菜单（perms='hrm:position:list'） ----------
SET @pos_menu := (
  SELECT `menu_id` FROM `sys_menu`
  WHERE `perms` = 'hrm:position:list' AND `menu_type` = 'C'
  LIMIT 1
);

-- ---------- 2) 岗位管理下 5 个 F 按钮权限 ----------
-- 排序锚点与 20261222 菜单脚本一致：关系列表=5、查询=6、新增=7、修改=8、删除=9
INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT CONCAT('关系', v.act_name), @pos_menu, v.ord, '', NULL, NULL, '', 1, 0, 'F', '0', '0', v.perm, '#', 'admin', NOW()
FROM (
  SELECT '列表' AS act_name, 5 AS ord, 'hrm:position-relation:list' AS perm
  UNION ALL SELECT '查询', 6, 'hrm:position-relation:query'
  UNION ALL SELECT '新增', 7, 'hrm:position-relation:add'
  UNION ALL SELECT '修改', 8, 'hrm:position-relation:edit'
  UNION ALL SELECT '删除', 9, 'hrm:position-relation:remove'
) v
WHERE @pos_menu IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = v.perm);

-- ---------- 3) admin 角色授权（幂等，按 role_key + perms 关联） ----------
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`)
SELECT r.`role_id`, m.`menu_id`
FROM `sys_role` r
JOIN `sys_menu` m ON m.`perms` IN (
  'hrm:position-relation:list',
  'hrm:position-relation:query',
  'hrm:position-relation:add',
  'hrm:position-relation:edit',
  'hrm:position-relation:remove'
)
WHERE r.`role_key` = 'admin'
  AND NOT EXISTS (
    SELECT 1 FROM `sys_role_menu` x
    WHERE x.`role_id` = r.`role_id` AND x.`menu_id` = m.`menu_id`
  );

-- ---------- 4) 自校验（只读，可在执行前后各跑一次） ----------
-- 期望：exec 前 missing=5；exec 后 missing=0、menu_rows=5、admin_grants=5、fixed_id_conflict=0
-- SELECT COUNT(*) AS menu_rows FROM `sys_menu` WHERE `perms` LIKE 'hrm:position-relation:%';
-- SELECT COUNT(*) AS admin_grants FROM `sys_role_menu` rm
--   JOIN `sys_role` r ON r.`role_id` = rm.`role_id`
--   JOIN `sys_menu` m ON m.`menu_id` = rm.`menu_id`
--  WHERE r.`role_key` = 'admin' AND m.`perms` LIKE 'hrm:position-relation:%';
-- SELECT COUNT(*) AS fixed_id_conflict FROM `sys_menu`
--  WHERE `menu_id` BETWEEN 3200 AND 3399 AND `perms` LIKE 'hrm:position-relation:%';
