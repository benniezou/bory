-- 20261213_q089_work_center.sql
-- Q089 / BORY-12-0168：工作中心主档建表 + 工序报工引用列 + 统一编码中心 WORK_CENTER 规则 + 菜单权限登记。
-- 执行库：aerps（主库 mysql 容器，127.0.0.1:3306）。
--
-- 备份（执行前必做，沿用 backups/ 目录惯例）：
--   mysqldump --single-transaction aerps production_work_report sys_menu sys_number_rule \
--     | gzip > backups/20261213_q089_pre_tables.sql.gz
--   （work_center 为新表，无存量备份需求；重放安全）
--
-- 原因：审计确认「无工作中心表；work_center 相关列仅存在于零代码/设备桥接表，
--   PMC/MES 代码 0 引用；工单车间汇总仅按站点计工单数」。本脚本落主档表
--   work_center（编码/产线/班次/标准产能/负责人/状态），给 production_work_report
--   补工序引用列 work_center_id/work_center_name，并登记 WC-YYYYMM-XXXXX 发号规则
--   与 production:workcenter:* 菜单权限。
--
-- 幂等：CREATE TABLE IF NOT EXISTS；加列/加索引按 information_schema 守卫；
--   编码规则与菜单 INSERT 均带 NOT EXISTS 守卫，重复执行为 0 行空操作。
-- 回滚：
--   ALTER TABLE aerps.production_work_report DROP INDEX idx_wr_work_center, DROP COLUMN work_center_id, DROP COLUMN work_center_name;
--   DROP TABLE IF EXISTS aerps.work_center;
--   DELETE s FROM aerps.sys_number_rule_segment s JOIN aerps.sys_number_rule r ON r.id=s.rule_id
--     WHERE r.rule_code='WORK_CENTER' AND r.version=1;
--   DELETE FROM aerps.sys_number_rule WHERE rule_code='WORK_CENTER';
--   DELETE FROM aerps.sys_menu WHERE perms LIKE 'production:workcenter:%';
--   （sys_menu / sys_number_* 亦可用备份恢复。）
-- 执行后：按既有纪律用 deploy/scripts/register-migration.sh 登记 sys_schema_migration 账本。

SET NAMES utf8mb4;

-- ============================================================
-- 1) 工作中心主档表
-- ============================================================
CREATE TABLE IF NOT EXISTS work_center (
    id                  BIGINT NOT NULL COMMENT '主键，雪花ID',
    wc_code             VARCHAR(64) NOT NULL COMMENT '工作中心编码（WC-YYYYMM-XXXXX，统一编码中心 WORK_CENTER 发号，创建后不可改）',
    wc_name             VARCHAR(128) NOT NULL COMMENT '工作中心名称',
    workshop_site_id    BIGINT NULL COMMENT '所属车间地点ID（site.id，usage=AREA/PLANT 层级）',
    production_line     VARCHAR(64) NULL COMMENT '产线描述（如 SMT一线）',
    shift_name          VARCHAR(32) NULL COMMENT '班次（如 单班/两班倒/三班倒）',
    std_daily_capacity  DECIMAL(18,4) NULL COMMENT '标准日产能（合格品/天；PMC 日历未维护日的兜底产能来源，同车间多中心求和）',
    capacity_uom        VARCHAR(32) NULL COMMENT '产能计量单位说明（如 件/台）',
    owner_name          VARCHAR(64) NULL COMMENT '负责人',
    status              VARCHAR(16) NOT NULL DEFAULT 'ENABLED' COMMENT '状态：ENABLED 启用 / DISABLED 停用（与 site 主档口径一致）',
    del_flag            CHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
    create_by           VARCHAR(64) NULL COMMENT '创建者',
    create_time         DATETIME NULL COMMENT '创建时间',
    update_by           VARCHAR(64) NULL COMMENT '更新者',
    update_time         DATETIME NULL COMMENT '更新时间',
    remark              VARCHAR(500) NULL COMMENT '备注',
    PRIMARY KEY (id),
    UNIQUE KEY uk_wc_code (wc_code, del_flag),
    KEY idx_wc_site_status (workshop_site_id, status, del_flag),
    KEY idx_wc_name (wc_name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='工作中心主档（Q089）';

-- ============================================================
-- 2) 工序报工引用列（information_schema 守卫，重放空操作）
-- ============================================================
SET @add_wc_id := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
                      WHERE table_schema = DATABASE() AND table_name = 'production_work_report'
                        AND column_name = 'work_center_id'),
              'SELECT ''work_center_id 列已存在，跳过加列'' AS skip_add_column',
              'ALTER TABLE production_work_report ADD COLUMN work_center_id BIGINT NULL COMMENT ''工作中心ID（work_center.id，Q089 工序引用主档，可空）'' AFTER workstation_site_name')
);
PREPARE st FROM @add_wc_id; EXECUTE st; DEALLOCATE PREPARE st;

SET @add_wc_name := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
                      WHERE table_schema = DATABASE() AND table_name = 'production_work_report'
                        AND column_name = 'work_center_name'),
              'SELECT ''work_center_name 列已存在，跳过加列'' AS skip_add_column',
              'ALTER TABLE production_work_report ADD COLUMN work_center_name VARCHAR(128) NULL COMMENT ''工作中心名称快照（报工时按主档写入，主档改名不回刷）'' AFTER work_center_id')
);
PREPARE st FROM @add_wc_name; EXECUTE st; DEALLOCATE PREPARE st;

SET @add_wc_idx := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.statistics
                      WHERE table_schema = DATABASE() AND table_name = 'production_work_report'
                        AND index_name = 'idx_wr_work_center'),
              'SELECT ''idx_wr_work_center 已存在，跳过加索引'' AS skip_add_index',
              'ALTER TABLE production_work_report ADD KEY idx_wr_work_center (work_center_id)')
);
PREPARE st FROM @add_wc_idx; EXECUTE st; DEALLOCATE PREPARE st;

-- ============================================================
-- 3) 统一编码中心 WORK_CENTER 发号规则（WC-YYYYMM-XXXXX）
--    口径对齐 PRODUCTION_ORDER：MONTHLY 重置、GLOBAL 流水、6 位补零、起始 1 步长 1。
--    status=1 启用、version=1、priority=100、无业务条件。
-- ============================================================
INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT 202612230900000001, 'WORK_CENTER', '工作中心编码', 'WORK_CENTER', 1, 100, NULL,
       'MONTHLY', 'GLOBAL', NULL, 1, 1, 5,
       NULL, 'EXPAND', NULL, NULL, 1, 'Q089 工作中心主档发号（WC-YYYYMM-XXXXX）',
       'admin', NOW(), 'admin', NOW(), '0'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule r
                   WHERE r.rule_code = 'WORK_CENTER' AND r.version = 1 AND r.del_flag = '0');

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field,
     format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value, NULL,
       x.format_pattern, NULL, x.segment_order, 1, NULL, NOW()
FROM (
    SELECT 202612230900000101 AS id, 'wc_prefix' AS segment_code, '固定前缀' AS segment_name,
           'FIXED' AS segment_type, 'WC' AS segment_value, NULL AS format_pattern, 1 AS segment_order
    UNION ALL
    SELECT 202612230900000102, 'wc_sep1', '分隔符', 'SEPARATOR', '-', NULL, 2
    UNION ALL
    SELECT 202612230900000103, 'wc_date', '业务月份', 'DATE', NULL, 'yyyyMM', 3
    UNION ALL
    SELECT 202612230900000104, 'wc_sep2', '分隔符', 'SEPARATOR', '-', NULL, 4
    UNION ALL
    SELECT 202612230900000105, 'wc_seq', '流水号', 'SEQUENCE', NULL, NULL, 5
) x
JOIN sys_number_rule r ON r.rule_code = 'WORK_CENTER' AND r.version = 1 AND r.del_flag = '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s
                   WHERE s.rule_id = r.id AND s.segment_code = x.segment_code);

-- ============================================================
-- 4) 菜单权限：工作中心（挂在「生产工单」同级目录下）
-- ============================================================
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time)
SELECT '工作中心', m.parent_id, m.order_num + 5, 'workcenter', 'production/workcenter/index', '', '',
       1, 0, 'C', '0', '0', 'production:workcenter:list', '#',
       'admin', NOW()
FROM sys_menu m
WHERE m.perms = 'production:order:list' AND m.menu_type = 'C'
  AND NOT EXISTS (SELECT 1 FROM sys_menu x WHERE x.perms = 'production:workcenter:list')
LIMIT 1;

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time)
SELECT b.menu_name, c.menu_id, b.order_num, '', NULL, NULL, '', 1, 0, 'F', '0', '0', b.perms, '#',
       'admin', NOW()
FROM (
    SELECT '工作中心查询' AS menu_name, 1 AS order_num, 'production:workcenter:query' AS perms
    UNION ALL SELECT '工作中心新增', 2, 'production:workcenter:add'
    UNION ALL SELECT '工作中心修改', 3, 'production:workcenter:edit'
    UNION ALL SELECT '工作中心删除', 4, 'production:workcenter:remove'
) b
JOIN sys_menu c ON c.perms = 'production:workcenter:list' AND c.menu_type = 'C'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu x
                   WHERE x.parent_id = c.menu_id AND x.perms = b.perms);

-- ============================================================
-- 5) 落库后自证（只读）
-- ============================================================
-- [V1] 应返回 1 行 work_center 表
-- SELECT table_name FROM information_schema.tables
--  WHERE table_schema = DATABASE() AND table_name = 'work_center';
-- [V2] 应返回 2 行 work_center_id / work_center_name
-- SELECT column_name FROM information_schema.columns
--  WHERE table_schema = DATABASE() AND table_name = 'production_work_report'
--    AND column_name IN ('work_center_id', 'work_center_name');
-- [V3] 应返回 1 行规则 + 5 行片段
-- SELECT r.rule_code, COUNT(s.id) AS segments
--   FROM sys_number_rule r LEFT JOIN sys_number_rule_segment s ON s.rule_id = r.id
--  WHERE r.rule_code = 'WORK_CENTER' AND r.del_flag = '0' GROUP BY r.rule_code;
-- [V4] 应返回 1 + 4 行菜单
-- SELECT menu_id, menu_name, menu_type, perms FROM sys_menu
--  WHERE perms LIKE 'production:workcenter:%' ORDER BY menu_type DESC, order_num;
