-- 20261223_q056_material_audit_flow.sql
-- Q056 / BORY-12-0129：物料主档受控状态机（草稿→生效）承载 + 审核流水留痕（bory-md）。
-- 执行库：aerps（主库 mysql 容器，127.0.0.1:3306；脚本不写死库名，以 DATABASE() 为作用域）。
-- 备份：加列前先备份物料主档（mysqldump aerps material | gzip > backups/20261223_q056_material.sql.gz）；
--       material_audit_flow 为新建空表，无需数据备份，回滚窗口内若有流水先逻辑备份再删表
--       （mysqldump aerps material_audit_flow | gzip > backups/20261223_q056_material_audit_flow.sql.gz）。
-- 原因（前提句实测复核，基线 17b2665）：物料主档直接生效、无草稿/审核状态机——
--       新增在 MaterialServiceImpl.applyCreateDefaults:431 直接落 status='0' 正常即时生效，
--       变更在 updateMaterial:276-343（即台账所指 :327-342 的写侧收口段）校验后 updateById 直接落库，
--       changeStatus:394-409 仅在业务状态 0/1/2 间切换；material 表无审核状态列
--       （Material.java 字段面 status/del_flag 之外无 audit 相关列），审核动作零留痕。
-- 方案边界：引入 audit_status（0草稿 1已生效）两态受控流转，新增是否落草稿由应用侧开关
--       bory.material.audit.enabled 决定（默认关 = 维持直接生效，存量行为不破坏）；存量行库端
--       默认 '1' 全部视为已生效，零回填。审核流水表只增不改（口径对齐 material_bom_ecn_log）。
--       多级审批流、审核人分工、是否强制开启等纯业务清单移交裁定，本脚本不预置业务策略。
-- 幂等：加列按 information_schema 守卫（MySQL 不支持 ALTER TABLE ADD COLUMN IF NOT EXISTS，
--       沿用 20261212_purchase_snapshot_backfill.sql 的 PREPARE 惯例），重放是空操作；
--       建表 CREATE TABLE IF NOT EXISTS；菜单按钮权限 NOT EXISTS 守卫，可安全重放。
-- 发布门禁（对齐 BORY-12-0139 纪律）：本脚本未执行前不得发布 HEAD——实体已含 audit_status
--       持久化列，MyBatis-Plus 全字段 select/insert 在缺列库上必报 1054 Unknown column。
-- 执行前必须：1) DDL 评审（runbooks/ddl-review-checklist.md）；2) 隔离实例演练；
--       3) 完成 material 表备份；4) 经审批后执行；
--       5) 执行后按既有纪律用 deploy/scripts/register-migration.sh 登记 sys_schema_migration 账本。
-- 回滚（仅结构，需与代码回滚配套，否则 HEAD 物料查询撞 1054）：
--   ALTER TABLE material DROP COLUMN audit_status;
--   DROP TABLE IF EXISTS material_audit_flow;
--   DELETE FROM sys_menu WHERE perms = 'material:info:approve';
-- 验证：文末只读 SELECT——[V1] audit_status 列就位（char(1) NOT NULL DEFAULT '1'）；
--       [V2] material_audit_flow 表与 idx_material_flow 索引就位；
--       [V3] 存量行全部已生效（audit_status='1' 计数 = 有效物料数）；
--       [V4] perms='material:info:approve' 恰 1 行按钮。

-- ============================================================
-- 1) material 主档加审核状态列（存量行直接生效，零回填不破坏现状）
-- ============================================================
SET @add_col := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
                      WHERE table_schema = DATABASE() AND table_name = 'material'
                        AND column_name = 'audit_status'),
              'SELECT ''material.audit_status 已存在，跳过加列'' AS skip_add_column',
              'ALTER TABLE `material` ADD COLUMN `audit_status` char(1) NOT NULL DEFAULT ''1'' COMMENT ''审核状态（0草稿 1已生效；Q056 受控状态机，存量默认已生效）'' AFTER `status`')
);
PREPARE st FROM @add_col; EXECUTE st; DEALLOCATE PREPARE st;

-- ============================================================
-- 2) 物料审核流水表（只增不改的审计链，无 del_flag，口径对齐 material_bom_ecn_log）
-- ============================================================
CREATE TABLE IF NOT EXISTS `material_audit_flow` (
  `id` bigint NOT NULL COMMENT '主键（雪花ID）',
  `material_id` bigint NOT NULL COMMENT '关联物料主档ID（material.id）',
  `action_type` char(1) NOT NULL COMMENT '动作类型（1新增落草稿 2审核通过 3关键要素变更回落）',
  `from_status` char(1) DEFAULT NULL COMMENT '流转前审核状态（0草稿 1已生效；新增建档为 NULL）',
  `to_status` char(1) NOT NULL COMMENT '流转后审核状态（0草稿 1已生效）',
  `opinion` varchar(255) DEFAULT NULL COMMENT '审核意见/回落原因摘要',
  `create_by` varchar(64) DEFAULT '' COMMENT '操作人（BaseEntity 通用列）',
  `create_time` datetime DEFAULT NULL COMMENT '操作时间（BaseEntity 通用列）',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者（流水只增不改，正常恒为空）',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间（流水只增不改，正常恒为空）',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注（BaseEntity 通用映射列）',
  PRIMARY KEY (`id`),
  KEY `idx_material_flow` (`material_id`, `create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='物料主档审核流水表（Q056/BORY-12-0129）';

-- ============================================================
-- 3) 按钮权限登记（挂在「物料档案」目录菜单 perms='material:info:list' 之下，沿用 Q052/Q053/Q055 口径）
-- ============================================================
INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '物料审核生效', m.`menu_id`, 18, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'material:info:approve', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'material:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`parent_id` = m.`menu_id` AND x.`perms` = 'material:info:approve')
LIMIT 1;

-- ============================================================
-- 后置只读校验
-- ============================================================
-- [V1] 审核状态列就位
SELECT COLUMN_NAME, COLUMN_TYPE, IS_NULLABLE, COLUMN_DEFAULT, COLUMN_COMMENT FROM information_schema.COLUMNS
 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'material' AND COLUMN_NAME = 'audit_status';
-- [V2] 审核流水表与索引就位
SELECT TABLE_NAME, TABLE_COMMENT FROM information_schema.TABLES
 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'material_audit_flow';
SELECT INDEX_NAME, NON_UNIQUE, GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX) AS cols
  FROM information_schema.STATISTICS
 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'material_audit_flow'
 GROUP BY INDEX_NAME, NON_UNIQUE;
-- [V3] 存量行全部已生效（两数应相等：audit_status='1' 的有效物料数 = 有效物料总数）
SELECT SUM(CASE WHEN audit_status = '1' THEN 1 ELSE 0 END) AS effective_cnt,
       COUNT(*) AS total_cnt
  FROM material WHERE del_flag = '0';
-- [V4] 按钮权限恰 1 行
SELECT menu_id, menu_name, parent_id, perms FROM sys_menu WHERE perms = 'material:info:approve';
