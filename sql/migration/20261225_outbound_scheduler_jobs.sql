-- ============================================================================
-- 20261225_outbound_scheduler_jobs.sql
-- R10-D P2-2（R8-OUTBOUND-7）：补齐外呼网关三个 Quartz 无参入口的 sys_job 登记
--   背景：此前 sys_job 仅有 job_id=114 apiOutboundDispatchTask.pollDueTasks()，
--         relayOutbox() / reclaimExpiredLeases() / cleanExpiredTasks() 均无登记，
--         生产启用后 Outbox 永不投递、租约崩溃不自愈、历史不清理。
--   入口：bory-dataproc OutboundRetryScheduler，@Component("apiOutboundDispatchTask")
--         三个方法均无参并受 bory.outbound.enabled 总开关保护（关闭时直接返回）。
--   周期口径：
--     115 relayOutbox()           每分钟 0 秒，与 114 的到期派发同节奏
--     116 reclaimExpiredLeases()  每 30 秒，对齐 bory.outbound.retry.lease-sweep-interval=30s
--     117 cleanExpiredTasks()      每日 03:00 低峰，保留期默认 30 天（batch 1000 × 60 批）
--   说明：Quartz 使用 RAMJobStore（任务源即 sys_job），执行后需重启调度实例才重建触发器。
--   前置（只读，执行前跑；期望仅 114 这一条外呼任务，且 115~117 未被占用）：
--     SELECT job_id, job_name, job_group, invoke_target, cron_expression, status
--       FROM sys_job
--      WHERE job_id BETWEEN 114 AND 117 OR invoke_target LIKE 'apiOutboundDispatchTask.%'
--      ORDER BY job_id;
--   幂等：按 invoke_target 判存在，已存在则跳过（不改写既有行的启停/cron），重复执行 0 变更。
--   回滚（先重启调度实例停掉触发器，再按目标删除，避免误删人工另建行）：
--     DELETE FROM sys_job
--      WHERE (job_id = 115 AND invoke_target = 'apiOutboundDispatchTask.relayOutbox()')
--         OR (job_id = 116 AND invoke_target = 'apiOutboundDispatchTask.reclaimExpiredLeases()')
--         OR (job_id = 117 AND invoke_target = 'apiOutboundDispatchTask.cleanExpiredTasks()');
-- ============================================================================
SET NAMES utf8mb4;

-- ---------- 1) Outbox 投递 ----------
INSERT INTO `sys_job`
  (`job_id`, `job_name`, `job_group`, `invoke_target`, `cron_expression`,
   `misfire_policy`, `concurrent`, `status`, `create_by`, `create_time`, `remark`)
SELECT 115, '外呼网关Outbox投递', 'SYSTEM', 'apiOutboundDispatchTask.relayOutbox()', '0 * * * * ?',
       '3', '1', '0', 'admin', NOW(),
       '每分钟投递一批 Outbox 事件；未配置 OutboxPublisher 时不推进事件状态；受 bory.outbound.enabled 总开关保护'
FROM DUAL
WHERE NOT EXISTS (
  SELECT 1 FROM `sys_job` x WHERE x.`invoke_target` = 'apiOutboundDispatchTask.relayOutbox()'
);

-- ---------- 2) 超时租约回收 ----------
INSERT INTO `sys_job`
  (`job_id`, `job_name`, `job_group`, `invoke_target`, `cron_expression`,
   `misfire_policy`, `concurrent`, `status`, `create_by`, `create_time`, `remark`)
SELECT 116, '外呼网关超时租约回收', 'SYSTEM', 'apiOutboundDispatchTask.reclaimExpiredLeases()', '0/30 * * * * ?',
       '3', '1', '0', 'admin', NOW(),
       '每 30 秒回收 RUNNING 超时租约并退还本次尝试；workers 崩溃/卡死后的唯一自救手段；受总开关保护'
FROM DUAL
WHERE NOT EXISTS (
  SELECT 1 FROM `sys_job` x WHERE x.`invoke_target` = 'apiOutboundDispatchTask.reclaimExpiredLeases()'
);

-- ---------- 3) 历史任务保留期清理 ----------
INSERT INTO `sys_job`
  (`job_id`, `job_name`, `job_group`, `invoke_target`, `cron_expression`,
   `misfire_policy`, `concurrent`, `status`, `create_by`, `create_time`, `remark`)
SELECT 117, '外呼网关历史任务清理', 'SYSTEM', 'apiOutboundDispatchTask.cleanExpiredTasks()', '0 0 3 * * ?',
       '3', '1', '0', 'admin', NOW(),
       '每日 03:00 按保留期归档并删除 SUCCESS 任务（单批归档+删除同事务）；受总开关保护'
FROM DUAL
WHERE NOT EXISTS (
  SELECT 1 FROM `sys_job` x WHERE x.`invoke_target` = 'apiOutboundDispatchTask.cleanExpiredTasks()'
);

-- ---------- 自校验（只读；执行后跑）----------
-- 期望 4 行（114~117），三个新入口均 status='0'、concurrent='1'、misfire_policy='3'：
-- SELECT job_id, job_name, job_group, invoke_target, cron_expression, misfire_policy, concurrent, status
--   FROM sys_job WHERE invoke_target LIKE 'apiOutboundDispatchTask.%' ORDER BY job_id;
-- SELECT COUNT(*) AS orphan_targets FROM sys_job
--  WHERE invoke_target IN ('apiOutboundDispatchTask.relayOutbox()',
--                          'apiOutboundDispatchTask.reclaimExpiredLeases()',
--                          'apiOutboundDispatchTask.cleanExpiredTasks()');
