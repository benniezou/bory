-- 20261213_q093_mps_lifecycle.sql
-- Q093 / BORY-12-0172：MPS 计划生命周期补全（下达/关闭/取消）伴生列 + 拆分/合并按钮权限登记。
-- 执行库：aerps（主库 mysql 容器，127.0.0.1:3306）。
--
-- 备份（执行前必做，沿用 backups/ 目录惯例）：
--   mysqldump --single-transaction aerps pmc_mps_plan sys_menu | gzip > backups/20261213_q093_pre_tables.sql.gz
--
-- 原因：审计确认「MPS 状态字典 5 态仅 DRAFT/APPROVED 被消费，排程计划仅 DRAFT/PUBLISHED，
--   无 split/merge 端点，CLOSED 字典值无消费」（phase8/out/ISSUE-8.5-01_production_issues.md
--   8.5-10；PmcMpsServiceImpl 常量）。代码侧已补 release/close/cancel 服务与端点
--   （关闭前校验未建单行/排程任务；取消释放 pegging 并回落需求行状态），
--   计划头需要落下达/关闭/取消的操作人、时间与取消原因审计列；
--   字典 erp_pmc_mps_plan_status 现网已含 DRAFT/APPROVED/RELEASED/CLOSED/CANCELLED 五值，
--   本脚本不改字典，只补 pmc_mps_plan 列与 sys_menu 按钮权限
--   （pmc:mps:release / pmc:mps:close / pmc:mps:cancel / pmc:mps:split / pmc:mps:merge）。
--
-- 幂等：加列按 information_schema.columns 守卫（重复执行为跳过空操作）；
--   菜单 INSERT 带 NOT EXISTS 守卫（同 perms 子按钮存在则 0 行插入）。
-- 回滚：
--   ALTER TABLE aerps.pmc_mps_plan
--     DROP COLUMN released_by, DROP COLUMN released_time,
--     DROP COLUMN closed_by, DROP COLUMN closed_time,
--     DROP COLUMN cancelled_by, DROP COLUMN cancelled_time, DROP COLUMN cancel_reason;
--   DELETE FROM aerps.sys_menu WHERE perms IN ('pmc:mps:release','pmc:mps:close','pmc:mps:cancel',
--                                              'pmc:mps:split','pmc:mps:merge');
--   （回滚代码分支需同步移除新端点，否则 SELECT 列缺表列会报错——先发脚本、后上代码。）
-- 执行后：按既有纪律用 deploy/scripts/register-migration.sh 登记 sys_schema_migration 账本。

SET NAMES utf8mb4;

-- ============================================================
-- 1) pmc_mps_plan 生命周期审计列（逐列 information_schema 守卫）
-- ============================================================
SET @add_released_by := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
                      WHERE table_schema = DATABASE() AND table_name = 'pmc_mps_plan'
                        AND column_name = 'released_by'),
              'SELECT ''released_by 已存在，跳过'' AS skip_add_column',
              'ALTER TABLE pmc_mps_plan ADD COLUMN released_by VARCHAR(64) NULL COMMENT ''下达操作人（Q093，APPROVED→RELEASED）'' AFTER approved_time')
);
PREPARE st FROM @add_released_by; EXECUTE st; DEALLOCATE PREPARE st;

SET @add_released_time := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
                      WHERE table_schema = DATABASE() AND table_name = 'pmc_mps_plan'
                        AND column_name = 'released_time'),
              'SELECT ''released_time 已存在，跳过'' AS skip_add_column',
              'ALTER TABLE pmc_mps_plan ADD COLUMN released_time DATETIME NULL COMMENT ''下达时间（Q093）'' AFTER released_by')
);
PREPARE st FROM @add_released_time; EXECUTE st; DEALLOCATE PREPARE st;

SET @add_closed_by := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
                      WHERE table_schema = DATABASE() AND table_name = 'pmc_mps_plan'
                        AND column_name = 'closed_by'),
              'SELECT ''closed_by 已存在，跳过'' AS skip_add_column',
              'ALTER TABLE pmc_mps_plan ADD COLUMN closed_by VARCHAR(64) NULL COMMENT ''关闭操作人（Q093，RELEASED→CLOSED，关闭前校验无未建单行/排程任务）'' AFTER released_time')
);
PREPARE st FROM @add_closed_by; EXECUTE st; DEALLOCATE PREPARE st;

SET @add_closed_time := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
                      WHERE table_schema = DATABASE() AND table_name = 'pmc_mps_plan'
                        AND column_name = 'closed_time'),
              'SELECT ''closed_time 已存在，跳过'' AS skip_add_column',
              'ALTER TABLE pmc_mps_plan ADD COLUMN closed_time DATETIME NULL COMMENT ''关闭时间（Q093）'' AFTER closed_by')
);
PREPARE st FROM @add_closed_time; EXECUTE st; DEALLOCATE PREPARE st;

SET @add_cancelled_by := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
                      WHERE table_schema = DATABASE() AND table_name = 'pmc_mps_plan'
                        AND column_name = 'cancelled_by'),
              'SELECT ''cancelled_by 已存在，跳过'' AS skip_add_column',
              'ALTER TABLE pmc_mps_plan ADD COLUMN cancelled_by VARCHAR(64) NULL COMMENT ''取消操作人（Q093，DRAFT/APPROVED/RELEASED→CANCELLED）'' AFTER closed_time')
);
PREPARE st FROM @add_cancelled_by; EXECUTE st; DEALLOCATE PREPARE st;

SET @add_cancelled_time := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
                      WHERE table_schema = DATABASE() AND table_name = 'pmc_mps_plan'
                        AND column_name = 'cancelled_time'),
              'SELECT ''cancelled_time 已存在，跳过'' AS skip_add_column',
              'ALTER TABLE pmc_mps_plan ADD COLUMN cancelled_time DATETIME NULL COMMENT ''取消时间（Q093）'' AFTER cancelled_by')
);
PREPARE st FROM @add_cancelled_time; EXECUTE st; DEALLOCATE PREPARE st;

SET @add_cancel_reason := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
                      WHERE table_schema = DATABASE() AND table_name = 'pmc_mps_plan'
                        AND column_name = 'cancel_reason'),
              'SELECT ''cancel_reason 已存在，跳过'' AS skip_add_column',
              'ALTER TABLE pmc_mps_plan ADD COLUMN cancel_reason VARCHAR(255) NULL COMMENT ''取消原因（Q093，服务层限长 255，不截断）'' AFTER cancelled_time')
);
PREPARE st FROM @add_cancel_reason; EXECUTE st; DEALLOCATE PREPARE st;

-- ============================================================
-- 2) 按钮权限登记（父节点以 perms='pmc:mps:list' 的目录菜单定位；NOT EXISTS 幂等）
-- ============================================================
INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT 'MPS下达', m.`menu_id`, 8, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pmc:mps:release', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'pmc:mps:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`parent_id` = m.`menu_id` AND x.`perms` = 'pmc:mps:release')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT 'MPS关闭', m.`menu_id`, 9, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pmc:mps:close', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'pmc:mps:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`parent_id` = m.`menu_id` AND x.`perms` = 'pmc:mps:close')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT 'MPS取消', m.`menu_id`, 10, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pmc:mps:cancel', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'pmc:mps:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`parent_id` = m.`menu_id` AND x.`perms` = 'pmc:mps:cancel')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT 'MPS拆分', m.`menu_id`, 11, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pmc:mps:split', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'pmc:mps:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`parent_id` = m.`menu_id` AND x.`perms` = 'pmc:mps:split')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT 'MPS合并', m.`menu_id`, 12, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pmc:mps:merge', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'pmc:mps:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`parent_id` = m.`menu_id` AND x.`perms` = 'pmc:mps:merge')
LIMIT 1;

-- 只读后置校验：pmc_mps_plan 应含 7 个新列；sys_menu 应恰有 5 行新 perms。
SELECT column_name, column_type, is_nullable
  FROM information_schema.columns
 WHERE table_schema = DATABASE() AND table_name = 'pmc_mps_plan'
   AND column_name IN ('released_by','released_time','closed_by','closed_time',
                       'cancelled_by','cancelled_time','cancel_reason');
SELECT menu_id, menu_name, parent_id, perms FROM sys_menu
 WHERE perms IN ('pmc:mps:release','pmc:mps:close','pmc:mps:cancel','pmc:mps:split','pmc:mps:merge');
