-- =====================================================================
-- Q039 (BORY-12-0088) 时区口径收敛 · 只读验证脚本
-- 执行库：主库 mysql 容器（127.0.0.1:3306）内应用实际使用的 schema（仓库默认 aerps；
--         若部署以 DB_URL 覆盖为其它库，则在覆盖目标库执行）。
-- 原因：mapper 写入口径从 now() 统一为 sysdate()（对齐 bory-system/bory-quartz 既有主流
--         惯例），配合数据源 connectionTimeZone=Asia/Shanghai + forceConnectionTimeZoneToSession=true
--         把 DB 会话钉在 +08:00；并以 BoryApplication 静态块固定 JVM 默认时区 Asia/Shanghai，
--         消除同一行 start_time(Java) 与 create_time(DB) 差 8 小时的口径分裂。
-- 关键实测（mysql 容器, MySQL 9.7.1, system_time_zone=UTC）：
--   默认会话  : NOW()=SYSDATE()=UTC_TIMESTAMP()=2026-12-12 19:03:31（会话未钉→落 UTC，属裸客户端预期）
--   +08:00 会话: NOW()=SYSDATE()=2026-12-13 03:03:33, UTC_TIMESTAMP()=2026-12-12 19:03:33
--   即本部署版本 SYSDATE() 跟随会话时区（9.7 文档 SYSDATE 节已无「不受 time_zone 影响」表述，
--   且 sysdate_is_now 变量已不存在），NOW() 与 sysdate() 在应用钉住的 +08:00 会话下同值，
--   本单 now()→sysdate() 收敛方向成立、无 UTC 回退风险。
-- 回滚说明：本脚本全部为 SELECT，无副作用，可反复执行，无需回滚。
-- 读法：第 0/1 节经「裸客户端 + SET time_zone='+08:00'」模拟应用连接口径；
--       第 2~4 节须待应用以新配置（含 forceConnectionTimeZoneToSession）重启后产生的新行复核。
-- =====================================================================

-- 0) 口径等价性探针：钉会话 +08:00 后 NOW() 与 SYSDATE() 必须同值（分钟级）。
--    验收：equal_minutes = 0，且 now_beijing_hours = 8（相对 UTC）。
SET time_zone='+08:00';
SELECT NOW() AS now_v, SYSDATE() AS sysdate_v, UTC_TIMESTAMP() AS utc_v,
       TIMESTAMPDIFF(SECOND, NOW(), SYSDATE()) AS diff_seconds,
       TIMESTAMPDIFF(HOUR, UTC_TIMESTAMP(), NOW()) AS now_beijing_hours;

-- 1) 服务端与当前会话时区：global=SYSTEM 且容器实测 system_time_zone=UTC 时，
--    必须依赖驱动 forceConnectionTimeZoneToSession 把 session 钉为 +08:00；
--    验收：经应用连接（或本脚本第 0 节 SET 后）session_vs_utc_hours = 8。
SELECT @@global.time_zone AS global_tz, @@system_time_zone AS system_tz,
       @@session.time_zone AS session_tz,
       NOW() AS now_session, UTC_TIMESTAMP() AS utc_now,
       TIMESTAMPDIFF(HOUR, UTC_TIMESTAMP(), NOW()) AS session_vs_utc_hours;

-- 2) sys_job_log：create_time(sysdate()) 与 start_time(Java Date) 同口径复核。
--    基线病灶实测：修复前最新行 start_time=2026-12-12 04:25:00 / create_time=2026-12-11 20:25:00
--    （差 8 小时，Java 侧北京时间 vs DB 侧 UTC）。
--    验收：修复后新增行 diff_minutes 应为 0（±1 分钟容差内）。
SELECT job_log_id, job_name, start_time, create_time,
       TIMESTAMPDIFF(MINUTE, start_time, create_time) AS diff_minutes
  FROM sys_job_log
 WHERE start_time IS NOT NULL
 ORDER BY job_log_id DESC
 LIMIT 20;

-- 3) 历史遗留行识别（只统计不修数）：create_time 比 start_time 早约 8 小时的行，
--    即「JVM/DB 任一侧按 UTC 落库」时期的存量证据，留给后续裁定是否回填。
SELECT COUNT(*) AS legacy_utc_window_rows
  FROM sys_job_log
 WHERE start_time IS NOT NULL
   AND TIMESTAMPDIFF(HOUR, create_time, start_time) BETWEEN 7 AND 9;

-- 4) DEFAULT CURRENT_TIMESTAMP 列跨口径抽查（md_equipment_patrol_schedule：
--    created_at 由 DB 默认值填、generated_at 由 Java 填）。
--    验收：修复后新增行 diff_minutes 应接近 0。
SELECT id, generated_at, created_at,
       TIMESTAMPDIFF(MINUTE, generated_at, created_at) AS diff_minutes
  FROM md_equipment_patrol_schedule
 ORDER BY id DESC
 LIMIT 10;

-- 存量数据回填（若裁定执行，另立工单）：对 legacy 窗口行执行
--   UPDATE <tbl> SET create_time = create_time + INTERVAL 8 HOUR WHERE <utc 窗口条件>;
-- 属 DML，须先备份并逐表验证后执行；本次修复不做（遵循「不动存量数据」约束）。
