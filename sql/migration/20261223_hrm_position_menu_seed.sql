-- ============================================================================
-- 20261223_hrm_position_menu_seed.sql
-- C-12 权限对账缺口补齐：hrm 职务/职务类别/职等 三组 hasPermi 权限串在用但 sys_menu 无行
--   来源判据：bash scripts/ops/perms-menu-audit.sh（R2=15 条，全在 hrm 域）
--   代码侧：bory-admin/.../web/controller/hrm/position/{Job,JobCategory,JobGrade}Controller.java
--   页面侧：bory-ui/src/views/hrm/position/{job,jobCategory,jobGrade}/index.vue
--
-- 本脚本只补菜单，不动业务表：hr_job / hr_job_category / hr_job_grade / hr_position_relation
-- 四张表仍未建（见 sql/migration/20261222_hrm_position_management_schema.sql，未执行未登记），
-- 菜单建好后非 admin 仍会在列表接口拿到"表不存在"，两者需同批放行。
--
-- 幂等：按 perms 判存在，重复执行不产生重复行
-- 回滚（确认无 sys_role_menu 引用后手工执行）：
--   DELETE FROM sys_role_menu WHERE menu_id IN (SELECT menu_id FROM sys_menu
--     WHERE perms LIKE 'hrm:job:%' OR perms LIKE 'hrm:job-category:%' OR perms LIKE 'hrm:job-grade:%');
--   DELETE FROM sys_menu WHERE perms LIKE 'hrm:job:%' OR perms LIKE 'hrm:job-category:%' OR perms LIKE 'hrm:job-grade:%';
-- ============================================================================
SET NAMES utf8mb4;

-- ---------- 1) 三个 C 菜单，挂在既有的"人事管理"（perms='hrm'，menu_type='M'）下 ----------
-- 沿用同级已有排序锚点：4564 职级管理=2、4572 岗位管理=3、4580 组织编制=4
INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '职务类别', m.`menu_id`, 5, 'job-category', 'hrm/position/jobCategory/index', NULL, '', 1, 0, 'C', '0', '0', 'hrm:job-category:list', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'hrm' AND m.`menu_type` = 'M'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'hrm:job-category:list')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '职务管理', m.`menu_id`, 6, 'job', 'hrm/position/job/index', NULL, '', 1, 0, 'C', '0', '0', 'hrm:job:list', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'hrm' AND m.`menu_type` = 'M'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'hrm:job:list')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '职等管理', m.`menu_id`, 7, 'job-grade', 'hrm/position/jobGrade/index', NULL, '', 1, 0, 'C', '0', '0', 'hrm:job-grade:list', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'hrm' AND m.`menu_type` = 'M'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'hrm:job-grade:list')
LIMIT 1;

-- ---------- 2) 每组 4 个按钮，父级取上一步刚落地的 C 菜单（同语句内可见） ----------
INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '职务类别查询', m.`menu_id`, 1, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'hrm:job-category:query', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'hrm:job-category:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'hrm:job-category:query')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '职务类别新增', m.`menu_id`, 2, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'hrm:job-category:add', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'hrm:job-category:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'hrm:job-category:add')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '职务类别修改', m.`menu_id`, 3, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'hrm:job-category:edit', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'hrm:job-category:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'hrm:job-category:edit')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '职务类别删除', m.`menu_id`, 4, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'hrm:job-category:remove', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'hrm:job-category:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'hrm:job-category:remove')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '职务查询', m.`menu_id`, 1, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'hrm:job:query', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'hrm:job:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'hrm:job:query')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '职务新增', m.`menu_id`, 2, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'hrm:job:add', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'hrm:job:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'hrm:job:add')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '职务修改', m.`menu_id`, 3, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'hrm:job:edit', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'hrm:job:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'hrm:job:edit')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '职务删除', m.`menu_id`, 4, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'hrm:job:remove', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'hrm:job:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'hrm:job:remove')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '职等查询', m.`menu_id`, 1, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'hrm:job-grade:query', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'hrm:job-grade:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'hrm:job-grade:query')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '职等新增', m.`menu_id`, 2, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'hrm:job-grade:add', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'hrm:job-grade:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'hrm:job-grade:add')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '职等修改', m.`menu_id`, 3, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'hrm:job-grade:edit', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'hrm:job-grade:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'hrm:job-grade:edit')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '职等删除', m.`menu_id`, 4, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'hrm:job-grade:remove', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'hrm:job-grade:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'hrm:job-grade:remove')
LIMIT 1;

-- ---------- 3) 自校验（只读，可在执行前后各跑一次） ----------
-- 期望：exec 前 missing=15、insertable=15；exec 后 missing=0、insertable=0、rows=15
-- SELECT COUNT(*) AS rows_seeded FROM sys_menu
--  WHERE perms LIKE 'hrm:job:%' OR perms LIKE 'hrm:job-category:%' OR perms LIKE 'hrm:job-grade:%';
