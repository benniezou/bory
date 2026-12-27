-- 20261228_pm_project_id_sink.sql
-- PM-69-D / BORY-12-0336：项目关联键下沉方案 A —— 三张主单加可空 project_id + 索引，
--   并新建 bus_project_link_change 关联变更留痕表（索引 §未决11/12 已批口径）。
-- 执行库：aerps（主库 mysql 容器，127.0.0.1:3306；正式库 DDL 待用户授权后执行，
--   执行前全库备份 mysqldump --single-transaction aerps 存 deploy/backups/，
--   并按纪律跑 deploy/scripts/register-migration.sh 登记）。
--
-- 原因：production_order / qm_inspection_task / md_equipment_repair 三张业务主单实测均无
--   project_id（PM-69-D D01 核验），项目归集只能靠模糊匹配推断，违反 R06；本批把关联键
--   下沉为列单值（R01/R02/R04），配 1 张只追加留痕表闭合 R09（历史可追溯）。
--   存量三表历史行全部保持 NULL，不回填（A04 §九）。
-- 幂等：MySQL 无 ADD COLUMN IF NOT EXISTS，列/索引先查 information_schema 再 PREPARE 执行
--   （照 20261227_outbound_outbox_lease.sql 既有做法）；建表 CREATE TABLE IF NOT EXISTS。
--   重复执行为空操作，可安全重放。
-- 回滚（确认无业务写入依赖后手工执行）：
--   ALTER TABLE production_order DROP INDEX idx_production_order_project_id, DROP COLUMN project_id;
--   ALTER TABLE qm_inspection_task DROP INDEX idx_qm_inspection_task_project_id, DROP COLUMN project_id;
--   ALTER TABLE md_equipment_repair DROP INDEX idx_md_equipment_repair_project_id, DROP COLUMN project_id;
--   DROP TABLE IF EXISTS bus_project_link_change;
--   （回滚代码分支需同步移除 /project 端点与留痕写入，避免写路径指向缺失表。）
--
-- @author bory @date 2026-12-28

SET NAMES utf8mb4;

-- ============================================================
-- 1) production_order：project_id 列 + 索引（D01 索引建议：等值过滤普通索引即可，R02 单值天然唯一）
-- ============================================================
SET @col_exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'production_order'
    AND COLUMN_NAME = 'project_id'
);
SET @ddl := IF(
  @col_exists = 0,
  'ALTER TABLE `production_order` ADD COLUMN `project_id` BIGINT NULL DEFAULT NULL COMMENT ''关联项目ID（pm_project.id），NULL=未关联；项目归档后保留原值禁置空'' AFTER `mrp_suggestion_id`',
  'SELECT ''production_order.project_id exists'' AS msg'
);
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @idx_exists := (
  SELECT COUNT(*) FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'production_order'
    AND INDEX_NAME = 'idx_production_order_project_id'
);
SET @ddl := IF(
  @idx_exists = 0,
  'ALTER TABLE `production_order` ADD INDEX `idx_production_order_project_id` (`project_id`)',
  'SELECT ''production_order.idx_production_order_project_id exists'' AS msg'
);
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ============================================================
-- 2) qm_inspection_task：同型加列 + 索引（无 version 列，改指向走 project_id 等值 CAS，A04 LK13）
-- ============================================================
SET @col_exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'qm_inspection_task'
    AND COLUMN_NAME = 'project_id'
);
SET @ddl := IF(
  @col_exists = 0,
  'ALTER TABLE `qm_inspection_task` ADD COLUMN `project_id` BIGINT NULL DEFAULT NULL COMMENT ''关联项目ID（pm_project.id），NULL=未关联；继承只认 production_order_id 上游（PM-G67）'' AFTER `production_operation_id`',
  'SELECT ''qm_inspection_task.project_id exists'' AS msg'
);
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @idx_exists := (
  SELECT COUNT(*) FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'qm_inspection_task'
    AND INDEX_NAME = 'idx_qm_inspection_task_project_id'
);
SET @ddl := IF(
  @idx_exists = 0,
  'ALTER TABLE `qm_inspection_task` ADD INDEX `idx_qm_inspection_task_project_id` (`project_id`)',
  'SELECT ''qm_inspection_task.idx_qm_inspection_task_project_id exists'' AS msg'
);
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ============================================================
-- 3) md_equipment_repair：同型加列 + 索引（实体 AssetRepairRecord 实测在 bory-eam，文档 bory-gad 记载有误 §9 C9）
-- ============================================================
SET @col_exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'md_equipment_repair'
    AND COLUMN_NAME = 'project_id'
);
SET @ddl := IF(
  @col_exists = 0,
  'ALTER TABLE `md_equipment_repair` ADD COLUMN `project_id` BIGINT NULL DEFAULT NULL COMMENT ''关联项目ID（pm_project.id），NULL=未关联；仅显式关联无继承（PM-G79），模具链维修一期为空（PM-G01 前置）'' AFTER `completed_time`',
  'SELECT ''md_equipment_repair.project_id exists'' AS msg'
);
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @idx_exists := (
  SELECT COUNT(*) FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'md_equipment_repair'
    AND INDEX_NAME = 'idx_md_equipment_repair_project_id'
);
SET @ddl := IF(
  @idx_exists = 0,
  'ALTER TABLE `md_equipment_repair` ADD INDEX `idx_md_equipment_repair_project_id` (`project_id`)',
  'SELECT ''md_equipment_repair.idx_md_equipment_repair_project_id exists'' AS msg'
);
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ============================================================
-- 4) bus_project_link_change：关联变更留痕表（方案 A 单表，PM-G73 已批）
--    只追加表：不提供 UPDATE/DELETE 业务通道；biz_id 按主单ID留痕（单号可重用非稳定键，
--    D01-01 实测结论）；审计列按业务口径落列，不复用 create_by/update_by 语义
--    （照 production_order_state_log 纪律）。
-- ============================================================
CREATE TABLE IF NOT EXISTS `bus_project_link_change` (
  `id`             BIGINT       NOT NULL COMMENT '主键，雪花ID',
  `biz_type`       VARCHAR(16)  NOT NULL COMMENT '业务域：MES_ORDER/QMS_TASK/EAM_REPAIR',
  `biz_id`         BIGINT       NOT NULL COMMENT '业务主单ID（留痕稳定键，不用单号）',
  `biz_no`         VARCHAR(64)  NULL COMMENT '业务单号快照（mo_no/task_no/repair_no）',
  `old_project_id` BIGINT       NULL COMMENT '变更前项目ID（pm_project.id），BIND 时为空',
  `new_project_id` BIGINT       NULL COMMENT '变更后项目ID（pm_project.id），UNBIND 时为空',
  `change_type`    VARCHAR(16)  NOT NULL COMMENT '变更类型：BIND/REBIND/UNBIND',
  `change_reason`  VARCHAR(500) NOT NULL COMMENT '变更原因（必填，准入矩阵 ③④ 要求）',
  `operator_id`    BIGINT       NOT NULL COMMENT '操作人用户ID（sys_user.user_id），系统受控路径为 0',
  `operator_name`  VARCHAR(64)  NOT NULL COMMENT '操作人账号/姓名快照',
  `change_time`    DATETIME(3)  NOT NULL COMMENT '变更时间（服务端时间）',
  `source`         VARCHAR(16)  NOT NULL DEFAULT 'MANUAL' COMMENT '来源：MANUAL/SYSTEM（下推继承、子树级联为 SYSTEM）',
  `approval_no`    VARCHAR(64)  NULL COMMENT '例外授权审批单号（ON_HOLD 双签等场景，一期字符串不带外键）',
  `ext_payload`    JSON         NULL COMMENT '扩展载荷（照 state_log ext_payload 惯例，文档未强制列，按参照物补充）',
  PRIMARY KEY (`id`),
  KEY `idx_bplc_biz_timeline` (`biz_type`, `biz_id`, `change_time`),
  KEY `idx_bplc_new_project` (`new_project_id`),
  KEY `idx_bplc_old_project` (`old_project_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='项目关联变更留痕表（三域共写，只追加不修改，PM-69-D 方案A）';

-- ============================================================
-- 自校验（只读，执行后跑）
-- ============================================================
-- 1) 三表 project_id 列均存在（期望 col_cnt = 3）
-- SELECT COUNT(*) AS col_cnt FROM information_schema.columns
--  WHERE table_schema = DATABASE()
--    AND ((table_name = 'production_order' AND column_name = 'project_id')
--      OR (table_name = 'qm_inspection_task' AND column_name = 'project_id')
--      OR (table_name = 'md_equipment_repair' AND column_name = 'project_id'));
-- 2) 三索引均存在（期望 idx_cnt = 3）
-- SELECT COUNT(DISTINCT index_name) AS idx_cnt FROM information_schema.statistics
--  WHERE table_schema = DATABASE()
--    AND index_name IN ('idx_production_order_project_id',
--                       'idx_qm_inspection_task_project_id',
--                       'idx_md_equipment_repair_project_id');
-- 3) 留痕表列数 = 14、索引数 = 4（PK + 3 KEY）
-- SELECT COUNT(*) AS col_cnt FROM information_schema.columns
--  WHERE table_schema = DATABASE() AND table_name = 'bus_project_link_change';
-- SELECT COUNT(DISTINCT index_name) AS idx_cnt FROM information_schema.statistics
--  WHERE table_schema = DATABASE() AND table_name = 'bus_project_link_change';
