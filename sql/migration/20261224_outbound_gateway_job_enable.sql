-- ============================================================================
-- 20261224_outbound_gateway_job_enable.sql
-- 外呼网关发版第 ④ 步（后半）：启用「外呼网关到期任务派发」Quartz 入口
--   前置：新镜像 bory-backend:1.0.1（= da9ba576，含 OutboundRetryScheduler）已在跑，
--         BORY_SCHEDULER_ENABLED=true，且 ScheduleJobServiceImpl 启动重建已验（总数=15, 暂停=9, 失败=0）
--   注意：Quartz 用 RAMJobStore（spring.quartz.job-store-type=memory，任务源即 sys_job），
--         改库不会让运行中的触发器即时生效，必须重启后端实例重建调度
-- 幂等：仅当 status<>'0' 才置 0；重复执行 0 行变更
-- 回滚：UPDATE sys_job SET status='1' WHERE job_id=114;  （随后重启实例才会真正停掉触发器）
-- ============================================================================
SET NAMES utf8mb4;

UPDATE `sys_job`
SET `status` = '0', `update_by` = 'admin', `update_time` = NOW()
WHERE `job_id` = 114
  AND `invoke_target` = 'apiOutboundDispatchTask.pollDueTasks()'
  AND `status` <> '0';

-- 自校验（只读）：期望 enabled=7 / paused=8，且 114 为 status='0'
-- SELECT CONCAT('total=', COUNT(*), ' enabled=', SUM(status='0'), ' paused=', SUM(status='1')) FROM sys_job;
-- SELECT job_id, job_name, status, cron_expression FROM sys_job WHERE job_id = 114;
