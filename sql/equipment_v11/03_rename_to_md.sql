-- 设备管理 V1.1 · 03 业务表改名到 md_ 命名空间（裁定②「改名md」）
--
-- ============================================================================
-- ★ 已于 2026-12-09 13:23:42 在 3306/aerps 执行（用户给停机窗口 + 认可 qm_patrol_* 归属变更）。
--   **本脚本不可重放**：旧名已不存在，再跑第一条 RENAME 会 ERROR 1146（表不存在）直接失败。
--   执行时点的四条前置全部满足：实例数现查为 0（IDEA 那个 PID 52322 已 SIGTERM 停掉）、
--   代码侧 47 处 / 24 个文件同批改完并 `mvn -o -DskipTests install` 通过、
--   qm_patrol_* 归属已认可、前置闸 2 的 9 个位置全 0（阳性对照 = 2）。
--   改前/改后指纹逐表相同（含主键的 SUM(CRC32)）：qm_patrol_rule 1 行
--   /4216960642，qm_patrol_schedule 12 行/28865047142，其余 8 张本来就 0 行
--   （空表 CHECKSUM TABLE 恒为 0，所以用的是精确 COUNT，不拿 checksum 当证据）。
--   回滚 = 反向 RENAME 这 10 张表 + 回退代码那一批 commit（数据未动过，无需还原备份；
--   另已用 mysqldump 把两张有数据的巡检表存到 /tmp/pre03_patrol_backup.sql 作兜底）。
-- ============================================================================
-- 执行前必须同时满足四条，缺一别跑：
--   1. 所有在跑的后端实例都停 —— 实例数会飘，动手前现查：
--      ps -eo pid,command | grep com.bory.BoryApplication（2026-12-09 实测 1 个，:8080；
--      同日早先曾同时挂 jar 实例 + :8082 devtools 两个）。MyBatis 预编译语句与实体
--      @TableName 是按启动时的表名绑定的，运行中改名 = 进程立刻全部报表不存在。
--   2. 代码已改完并重新打包：**27 处硬引用 / 14 个文件**（node fs 逐行、只取 snake_case 表名，
--      谓词与逐表拆分见 00_README「改名（裁定②）的实测爆炸半径」）= 10 个 `@TableName`
--      + `AssetBusinessRecordViewMapper` 5 段内联 `@Select` + 3 个 mapper XML 共 12 处。
--      另有 20 处注释（Java javadoc 11 + bory-ui `.ts` 9）不影响运行但要跟改。
--      前端 api 路径不含表名，**没有接口层要改**。本脚本只动数据库。
--      ⚠ 早前这里写的「约 160 处 / 56 文件」把 Java 驼峰字段名和 .md/.sql 文档命中算进来了，
--        作为改名工作量是错的，已按上面的谓词替换。
--   3. qm_patrol_rule / qm_patrol_schedule 的归属变更已确认 —— 把巡检改名进 md_
--      等于把所有权从 bory-qms 挪到设备域。不认可就把这两行注掉。
--   4. 下面「前置闸 2」的 9 个位置全 0 命中 —— 库里存 SQL 的加工配置（dispatch_* / dat_*）
--      若按旧表名硬编码，RENAME 不报错，只在下次跑任务时静默失效，属于最难发现的一类。
--
-- DB 侧依赖实测：aerps 无视图、无存储过程；FK 只有 QRTZ_* 与 supplier_*；
-- 6 个触发器全在 site/customer/inv 的 append-only 表上。这 10 张表零库内依赖，
-- RENAME TABLE 是纯改名（元数据操作，秒级，不复制数据）。
-- 光量视图/存储过程/FK 还不够：**库里存 SQL 的加工配置按表名硬编码时，改名不会报错，
-- 只会在下次跑任务时静默失效**（dispatch_* / dat_* 那一族）。下面「前置闸 2」就是查这个，
-- 2026-12-09 实测 9 个位置全 0 命中，且同谓词换成 sys_user|sys_dept 报 2（探针没失灵）。
-- 从库不用一起改：application-druid.yml 的 slave.enabled=false 且全仓无 @DataSource(SLAVE)
-- 使用点；3307 上的 aerps 只有 31 张框架表，连 eam_equipment 都不存在。详见 00_README。
-- ============================================================================

SET NAMES utf8mb4;

-- 改名前先取指纹（跑完 03 后用同名查询对撞，行数与 CRC32 必须逐表不变）
SELECT table_name AS `表`, table_rows AS `估算行数(仅参考)`
  FROM information_schema.tables
 WHERE table_schema = DATABASE()
   AND table_name IN ('asset_repair_record','asset_repair_part','asset_inspection_record',
                      'asset_inspection_template','asset_inspection_item',
                      'asset_equipment_inspection_binding','eam_maintenance_task',
                      'eam_calibration_record','qm_patrol_rule','qm_patrol_schedule');

-- ---------------------------------------------------------------------------
-- 前置闸 2：库内加工配置是否按旧表名硬编码。必须 9 行全 0 才往下改名。
-- 跨库/跨排序规则一律 CAST(... AS BINARY)（asset_info=0900_ai_ci、
-- borys 侧多为 general_ci，直接 REGEXP 会 ERROR 1267）。
-- ---------------------------------------------------------------------------
SET @alt := 'asset_repair_record|asset_repair_part|asset_inspection_record|asset_inspection_template|asset_inspection_item|asset_equipment_inspection_binding|eam_maintenance_task|eam_calibration_record|qm_patrol_rule|qm_patrol_schedule';

SELECT u.`配置位置`, u.`命中` FROM (
  SELECT 'aerps.dispatch_info' AS `配置位置`, COUNT(*) AS `命中` FROM aerps.dispatch_info
   WHERE CAST(CONCAT_WS('|',source_database,source_table,target_database,target_table,update_key,source_out_key,CAST(field_rules AS CHAR)) AS BINARY) REGEXP CAST(@alt AS BINARY)
  UNION ALL
  SELECT 'borys.dat_dispatch', COUNT(*) FROM borys.dat_dispatch
   WHERE CAST(CONCAT_WS('|',source_database,source_table,target_database,target_table,update_key,source_out_key,CAST(field_rules AS CHAR)) AS BINARY) REGEXP CAST(@alt AS BINARY)
  UNION ALL
  SELECT 'aerps.dispatch_source_table', COUNT(*) FROM aerps.dispatch_source_table
   WHERE CAST(CONCAT_WS('|',code,name,target_table,where_condition,source_database,pk_column) AS BINARY) REGEXP CAST(@alt AS BINARY)
  UNION ALL
  SELECT 'borys.dat_source_table', COUNT(*) FROM borys.dat_source_table
   WHERE CAST(CONCAT_WS('|',code,name,target_table,where_condition,source_database,pk_column) AS BINARY) REGEXP CAST(@alt AS BINARY)
  UNION ALL
  SELECT 'aerps.dispatch_sql_view', COUNT(*) FROM aerps.dispatch_sql_view
   WHERE CAST(CONCAT_WS('|',sql_content,CAST(param_config AS CHAR),source_name,database_name) AS BINARY) REGEXP CAST(@alt AS BINARY)
  UNION ALL
  SELECT 'borys.dat_sql_view', COUNT(*) FROM borys.dat_sql_view
   WHERE CAST(CONCAT_WS('|',sql_content,CAST(param_config AS CHAR),source_name,database_name) AS BINARY) REGEXP CAST(@alt AS BINARY)
  UNION ALL
  SELECT 'aerps.dispatch_source_column', COUNT(*) FROM aerps.dispatch_source_column
   WHERE CAST(CONCAT_WS('|',code,name,transform_expr,target_column) AS BINARY) REGEXP CAST(@alt AS BINARY)
  UNION ALL
  SELECT 'aerps.dispatch_function', COUNT(*) FROM aerps.dispatch_function
   WHERE CAST(CONCAT_WS('|',expression,code,name) AS BINARY) REGEXP CAST(@alt AS BINARY)
  UNION ALL
  SELECT 'borys.dat_field_function', COUNT(*) FROM borys.dat_field_function
   WHERE CAST(CONCAT_WS('|',expression,code,name) AS BINARY) REGEXP CAST(@alt AS BINARY)
) u ORDER BY u.`命中` DESC, u.`配置位置`;

SELECT CONCAT('对照（换成 sys_user|sys_dept 应报 >0，报 0 说明这条谓词失灵）=', COUNT(*)) AS `探针有效性`
  FROM aerps.dispatch_info
 WHERE CAST(CONCAT_WS('|',source_database,source_table,target_database,target_table) AS BINARY)
       REGEXP CAST('sys_user|sys_dept' AS BINARY);

-- 维修（0 行）
RENAME TABLE asset_repair_record      TO md_equipment_repair;
RENAME TABLE asset_repair_part        TO md_equipment_repair_part;

-- 点检（模板/项目/记录/绑定全 0 行）
RENAME TABLE asset_inspection_record  TO md_equipment_inspection;
RENAME TABLE asset_inspection_template TO md_equipment_inspection_template;
RENAME TABLE asset_inspection_item    TO md_equipment_inspection_item;
RENAME TABLE asset_equipment_inspection_binding TO md_equipment_inspection_binding;

-- 保养 / 校准（0 行）
RENAME TABLE eam_maintenance_task     TO md_equipment_maintenance_task;
RENAME TABLE eam_calibration_record   TO md_equipment_calibration_record;

-- 巡检（1 条规则 + 12 条排程；equipment_id 现网全为 NULL —— 归属变更待确认）
RENAME TABLE qm_patrol_rule           TO md_equipment_patrol_rule;
RENAME TABLE qm_patrol_schedule       TO md_equipment_patrol_schedule;

-- ---------------------------------------------------------------------------
-- 改名之后，各表的身份列含义要一并改口（值不用重写，因为 02 保留了旧 ID）：
--   md_equipment_repair.asset_id            仍指向 asset_info.id —— 维修单挂的是资产，
--                                           要按设备查维修须 JOIN md_equipment ON asset_id
--   md_equipment_inspection.asset_id        同上
--   md_equipment_inspection_binding.equipment_id  原注释「asset_equipment_info.id」，
--                                           该表 0 行 → 直接重解释为 md_equipment.id
--   md_equipment_maintenance_task.equip_id  原指向 eam_equipment.id；02 保留旧 ID，
--                                           故同值即 md_equipment.id，无需 UPDATE
--   md_equipment_calibration_record.equip_id 同上
--   md_equipment_patrol_*.equipment_id      原先无宿主定义（注释只写「设备ID」且全 NULL），
--                                           改名后正式定为 md_equipment.id，须补列注释
-- 这一步只改注释与文档，不改数据：
-- ---------------------------------------------------------------------------
ALTER TABLE md_equipment_inspection_binding
    MODIFY COLUMN equipment_id BIGINT NOT NULL COMMENT '设备ID(md_equipment.id)';
ALTER TABLE md_equipment_patrol_rule
    MODIFY COLUMN equipment_id BIGINT NULL COMMENT '设备ID(md_equipment.id)';
ALTER TABLE md_equipment_patrol_schedule
    MODIFY COLUMN equipment_id BIGINT NULL COMMENT '设备ID(md_equipment.id)';
ALTER TABLE md_equipment_maintenance_task
    MODIFY COLUMN equip_id BIGINT NOT NULL COMMENT '设备ID(md_equipment.id)';
ALTER TABLE md_equipment_calibration_record
    MODIFY COLUMN equip_id BIGINT NOT NULL COMMENT '设备ID(md_equipment.id)';
