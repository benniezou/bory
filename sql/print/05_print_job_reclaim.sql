-- =====================================================
-- Q113 / BORY-12-0327 —— print_job SENT 悬挂回收支撑列
-- Database: aerps / MySQL 8.0 / InnoDB / utf8mb4
-- 背景：claimJob 以 CAS 将待打印(0)置已发送(1)后，代理崩溃/掉线的任务永久停在
--       SENT（队列只取 QUEUED，无回退）。代码侧新增 claimed_at 超时回收 +
--       retry_count 重试上限 + 手动重派端点；本脚本补两张列与重派按钮权限。
-- 幂等：ADD COLUMN 无 IF NOT EXISTS，先查 information_schema 再 PREPARE 执行，
--       重复执行安全跳过（口径同 sql/equipment_v11/05、09）。
-- 执行前必须：1) DDL 评审（runbooks/ddl-review-checklist.md）；2) 备份：
--   mysqldump --single-transaction aerps print_job；3) 经审批后执行；
--   4) register-migration.sh 登记账本。
-- 回滚：调度行为由代码控制（bory.scheduler.enabled / bory.print.reclaim-cron），
--   回滚配置即停用回收；列可保留（NULL 兼容旧行），如需彻底回滚：
--   ALTER TABLE print_job DROP COLUMN claimed_at, DROP COLUMN retry_count;
--   菜单回滚：DELETE FROM sys_menu WHERE perms = 'print:job:requeue';
-- =====================================================

-- 1. print_job.claimed_at：代理认领时间（回收判定基准）
SET @s := (SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
                            WHERE table_schema = DATABASE() AND table_name = 'print_job'
                              AND column_name = 'claimed_at'),
             'SELECT ''print_job.claimed_at exists, skip'' AS msg',
             'ALTER TABLE print_job ADD COLUMN claimed_at DATETIME NULL COMMENT ''代理认领时间（0→1 时写入，SENT 超时回收判定基准，BORY-12-0327）'' AFTER status'));
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- 2. print_job.retry_count：超时退回计数（达上限置失败）
SET @s := (SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
                            WHERE table_schema = DATABASE() AND table_name = 'print_job'
                              AND column_name = 'retry_count'),
             'SELECT ''print_job.retry_count exists, skip'' AS msg',
             'ALTER TABLE print_job ADD COLUMN retry_count INT NOT NULL DEFAULT 0 COMMENT ''SENT 超时退回待打印的累计次数（达 bory.print.claim-max-retry 上限后回收置失败）'' AFTER claimed_at'));
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- 3. 回收扫描索引：status + claimed_at（阈值内悬挂行极少，前缀 status 已可选择性收敛）
SET @s := (SELECT IF(EXISTS(SELECT 1 FROM information_schema.statistics
                            WHERE table_schema = DATABASE() AND table_name = 'print_job'
                              AND index_name = 'idx_print_job_sent_claimed'),
             'SELECT ''idx_print_job_sent_claimed exists, skip'' AS msg',
             'CREATE INDEX idx_print_job_sent_claimed ON print_job (status, claimed_at)'));
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- 4. 存量悬挂行回填（可选，一次性）：历史 SENT 行无 claimed_at，回收器不会触碰；
--    按最后更新时间回填，使其纳入下一轮超时扫描。重复执行时条件天然不满足（幂等）。
UPDATE print_job
SET claimed_at = update_time
WHERE status = '1' AND claimed_at IS NULL;

-- 5. 菜单按钮：任务重派（挂「打印任务」菜单下，幂等口径同 02_print_center_menu.sql）
SET @job_menu_id = (SELECT `menu_id` FROM `sys_menu` WHERE `perms` = 'print:job:list' LIMIT 1);
INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT '任务重派', @job_menu_id, 8, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'print:job:requeue', '#', 'admin', NOW()
FROM DUAL WHERE @job_menu_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `parent_id` = @job_menu_id AND `perms` = 'print:job:requeue');
