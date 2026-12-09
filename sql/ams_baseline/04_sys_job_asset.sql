-- ============================================================================
-- 资产域定时任务基线：3 个 Quartz 任务 + 看门狗阈值参数
-- 幂等：sys_job 按 invoke_target 守卫、sys_config 按 config_key 守卫；
--       job_id / config_id 交给自增（开发库的 104/105/107、100 不作为契约）
-- status：'0'=启用、'1'=暂停（见 com.bory.quartz.util.ScheduleConstants.Status）。
--   三条在开发库均为 '0'：104/105 于 2026-12-09 执行"交付步骤启用"（两个 bean 已确实上线，
--   remark 里的待启用条件已满足），本文件按启用后的状态收录。
-- 不写 QRTZ_* 运行态：ScheduleConfig 整类被注释掉，本仓库跑的是 Spring Boot 默认的
--   **内存 JobStore**（开发库 QRTZ_TRIGGERS 实测 0 行）。触发器只在应用启动时由
--   SysJobServiceImpl 依本表重新注册，所以**光改库不会让正在跑的实例生效**，
--   要么重启、要么走界面 /monitor/job/changeStatus。
--   另注：内存 JobStore 不共享，同时起两个实例会让每个启用任务各跑一遍（开发库
--   2026-12-08 18:25 那一轮 sys_job_log 里「模具寿命预警刷新」「生产巡检自动排程」各 2 行）。
--   折旧侧靠 uk_depreciation_active_period 挡重复计提，看门狗的补偿本身可重复执行。
-- ============================================================================

INSERT INTO sys_job (job_name, job_group, invoke_target, cron_expression, misfire_policy, concurrent, status, remark, create_by, create_time)
SELECT '资产月度折旧计提', 'DEFAULT', 'assetDepreciationTask.run()', '0 30 1 1 * ?', '3', '1', '0', '计提上一个自然月，账期幂等（uk_depreciation_active_period）；2026-12-09 交付启用', 'admin', NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_job WHERE invoke_target = 'assetDepreciationTask.run()');
INSERT INTO sys_job (job_name, job_group, invoke_target, cron_expression, misfire_policy, concurrent, status, remark, create_by, create_time)
SELECT '折旧批次看门狗', 'DEFAULT', 'assetDepreciationWatchdogTask.recoverStaleRuns()', '0 */5 * * * ?', '3', '1', '0', '超时 RUNNING 批次冲销为 FAILED，阈值取 sys_config.asset.depreciation.staleMinutes；2026-12-09 交付启用', 'admin', NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_job WHERE invoke_target = 'assetDepreciationWatchdogTask.recoverStaleRuns()');
INSERT INTO sys_job (job_name, job_group, invoke_target, cron_expression, misfire_policy, concurrent, status, remark, create_by, create_time)
SELECT '模具寿命预警刷新', 'SYSTEM', 'moldLifeWarningTask.refresh()', '0 25 * * * ?', '3', '1', '0', '每小时按 70/85/95 阈值刷新等级并对超寿命模具兜底锁定', 'admin', NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_job WHERE invoke_target = 'moldLifeWarningTask.refresh()');

-- 看门狗超时阈值。取值 30 不是新决定：它等于代码里的回落常量
--   AssetDepreciationWatchdogTask.DEFAULT_STALE_MINUTES（bory-ams/.../asset/task/AssetDepreciationWatchdogTask.java:47），
--   写进库只是把「隐式默认」变成界面可调参数。
--   副作用要知道：一旦入库，日后改代码默认值不会再影响运行时行为，以本行为准。
--   SysConfigServiceImpl.selectConfigByKey 在缓存缺失时回读 DB，所以补行无需清 Redis。
INSERT INTO sys_config (config_name, config_key, config_value, config_type, create_by, create_time, remark)
SELECT '资产折旧计提超时阈值(分钟)', 'asset.depreciation.staleMinutes', '30', 'N', 'admin', NOW(), '等于 AssetDepreciationWatchdogTask.DEFAULT_STALE_MINUTES 回落值；2026-12-09 随 104/105 启用一并显式化'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_config WHERE config_key = 'asset.depreciation.staleMinutes');
