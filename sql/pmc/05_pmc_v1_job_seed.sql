-- ============================================================================
-- 制造业 ERP PMC 生产计划管理中心 V1.0 —— 定时任务种子（sys_job）
-- 幂等键：job_name（同名已存在则跳过）；job_id 沿用开发库分配段（111 起，与既有 100~107 不冲突）
-- 三件套的启停状态不是随意的：
--   · PMC 快照 / 预警扫描是纯读聚合 + 自有表写入，重复跑幂等，默认启用（status='0'）
--   · MRP 定时运算会生成采购/生产建议，节奏要计划员确认后再开，默认停用（status='1'），
--     在「系统监控 → 定时任务」里点启动即可；闸门与灰度由 MrpWriteGuard 控制，停用期间
--     手动运算不受影响。
-- concurrent='1' = 禁止并发：上一轮没跑完就让下一次触发直接放弃，避免两个批次抢同一计划闸门。
-- misfire_policy='3' = 放弃执行错过的触发（离线补算对计划无意义）。
-- ============================================================================

INSERT INTO sys_job (job_id, job_name, job_group, invoke_target, cron_expression, misfire_policy, concurrent, status, create_by, create_time, remark)
SELECT 111, 'MRP 定时运算', 'SYSTEM', 'mrpAutoRunTask.run()', '0 30 2 * * ?', '3', '1', '1', 'admin', NOW(),
       '按当前启用计划跑一轮全量净需求运算（run_type=SCHEDULED / trigger_source=CRON_SCHEDULE），批次照常落 mrp_plan_run；默认停用，计划员确认节奏后启用'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_job WHERE job_name = 'MRP 定时运算');

INSERT INTO sys_job (job_id, job_name, job_group, invoke_target, cron_expression, misfire_policy, concurrent, status, create_by, create_time, remark)
SELECT 112, 'PMC 执行快照', 'SYSTEM', 'pmcMonitorTask.refreshSnapshot()', '0 10 6 * * ?', '3', '1', '0', 'admin', NOW(),
       '每日按 车间×日期 生成排程任务与工单执行快照，同日重跑覆盖（uk_pmc_snapshot 保证不重复）'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_job WHERE job_name = 'PMC 执行快照');

INSERT INTO sys_job (job_id, job_name, job_group, invoke_target, cron_expression, misfire_policy, concurrent, status, create_by, create_time, remark)
SELECT 113, 'PMC 预警扫描', 'SYSTEM', 'pmcMonitorTask.scanAlerts()', '0 40 * * * ?', '3', '1', '0', 'admin', NOW(),
       '按延期/缺料/产能/数量偏差四类阈值生成预警，同键 OPEN 预警只刷新不重复开单'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_job WHERE job_name = 'PMC 预警扫描');
