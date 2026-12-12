-- 20261213_q067_purchase_approval.sql
-- Q067 / BORY-12-0142：采购订单/申请审批字段与审批留痕流水落地（bory-erp）。
-- 执行库：aerps（主库 mysql 容器，127.0.0.1:3306；脚本不写死库名，以 DATABASE() 为作用域）。
-- 备份：新建表无需数据备份；加列均可空、不动存量行，回滚窗口内建议先
--       mysqldump aerps purchase_order purchase_requisition | gzip > backups/20261213_q067_purchase_headers.sql.gz
--       （本脚本不代跑生产命令，执行人在变更单里自证）。
-- 原因（前提句实测复核，基线 17b2665）：purchase_order/purchase_requisition 的
--       audit_status 字典声明了 3=已驳回，但全仓唯一状态写入口
--       PurchaseOrderServiceImpl.approveOrder 只置 audit_status=2（草稿/已驳回→生效），
--       AUDIT_REJECTED("3") 在守卫里被读（updateOrder/deleteOrderByIds）却无任何写入路径；
--       purchase_requisition 的 PR_CLOSED("3") 同样只被 convertToOrder 读侧拦截、无写入路径；
--       两表均无审批人/审批时间/审批意见字段（对照销售侧 sales_order.approved_by/approved_time
--       已落地），驳回原因与「谁批的、几点批的」在库内不可追溯。Q012 快照列
--       （supplier_code/supplier_name）与 Q066 供应商校验均未覆盖审批字段面。
-- 方案边界：本单不做多级审批流（1=审批中 仍无自动写入方，预留语义），
--       只补齐 单级 approve/reject/withdraw（+PR close）的字段承载、流水承载与按钮权限；
--       代码侧同步新增端点并让状态迁移与留痕同事务落库。存量单据不回刷
--       （历史「谁批的」已不可考，留空即如实缺省）。
-- 幂等：CREATE TABLE IF NOT EXISTS；加列按 information_schema 守卫，重复执行为 0 行空操作；
--       菜单按钮 NOT EXISTS 守卫，可安全重放。
-- 执行前必须：DDL/DML 评审 + 生产执行前审批（runbooks/ddl-review-checklist.md）；
--       执行后按既有纪律用 deploy/scripts/register-migration.sh 登记 sys_schema_migration 账本。
-- 注意：代码侧 approve/reject/withdraw 已引用新列与流水表，本脚本须先于新版本发布执行。
-- 回滚：
--   DROP TABLE IF EXISTS purchase_approval_record;
--   ALTER TABLE purchase_order DROP COLUMN approved_by, DROP COLUMN approved_time, DROP COLUMN audit_opinion;
--   ALTER TABLE purchase_requisition DROP COLUMN approved_by, DROP COLUMN approved_time, DROP COLUMN audit_opinion;
--   DELETE FROM sys_menu WHERE perms IN ('purchase:order:reject','purchase:order:withdraw',
--         'purchase:requisition:reject','purchase:requisition:withdraw','purchase:requisition:close');
-- 验证：文末只读 SELECT——[V1] 流水表存在；[V2] 两主表三列就位；[V3] uk/idx 就位；
--       [V4] 新按钮权限恰有 5 行。

SET NAMES utf8mb4;

-- ============================================================
-- 1) 采购审批留痕流水表（PO/PR 共用；只追加不改写，惯例对齐 agreement_change）
--    from_status/to_status 的状态维度由 action 决定：
--    APPROVE/REJECT/WITHDRAW 记 audit_status（0草稿 1审批中 2已生效 3已驳回），
--    CLOSE 记单据状态（PO 为 erp_po_status、PR 为 erp_pr_status）的流转。
-- ============================================================
CREATE TABLE IF NOT EXISTS `purchase_approval_record` (
  `id` bigint NOT NULL COMMENT '主键（雪花ID）',
  `doc_type` varchar(8) NOT NULL COMMENT '单据类型（PO 采购订单 / PR 采购申请）',
  `doc_id` bigint NOT NULL COMMENT '单据ID（purchase_order.id / purchase_requisition.id）',
  `doc_no` varchar(64) DEFAULT NULL COMMENT '单据号快照（动作发生时刻）',
  `action` varchar(16) NOT NULL COMMENT '动作（APPROVE 通过 / REJECT 驳回 / WITHDRAW 撤销 / CLOSE 关闭）',
  `from_status` varchar(8) DEFAULT NULL COMMENT '动作前状态（维度随 action，见类注释）',
  `to_status` varchar(8) DEFAULT NULL COMMENT '动作后状态（维度随 action，见类注释）',
  `operator_name` varchar(64) DEFAULT NULL COMMENT '操作人用户名（登录名，与 sales_order.approved_by 口径一致）',
  `opinion` varchar(500) DEFAULT NULL COMMENT '审批意见（驳回必填；其余动作服务端补默认文案）',
  `action_time` datetime DEFAULT NULL COMMENT '动作时间',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `del_flag` char(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除，流水只追加保留列与全库口径一致）',
  PRIMARY KEY (`id`),
  KEY `idx_doc_action_time` (`doc_type`,`doc_id`,`action_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='采购单据审批留痕流水表（Q067/BORY-12-0142）';

-- ============================================================
-- 2) purchase_order：审批人/审批时间/审批意见（最近一次动作快照，历史看流水表）
-- ============================================================
SET @add_po_approved_by := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
                      WHERE table_schema = DATABASE() AND table_name = 'purchase_order'
                        AND column_name = 'approved_by'),
              'SELECT ''purchase_order.approved_by 列已存在，跳过加列'' AS skip_add_column',
              'ALTER TABLE purchase_order ADD COLUMN approved_by VARCHAR(64) NULL COMMENT ''审批人用户名（审批生效时服务端写入，撤销清空，Q067，可空）'' AFTER po_status')
);
PREPARE st FROM @add_po_approved_by; EXECUTE st; DEALLOCATE PREPARE st;

SET @add_po_approved_time := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
                      WHERE table_schema = DATABASE() AND table_name = 'purchase_order'
                        AND column_name = 'approved_time'),
              'SELECT ''purchase_order.approved_time 列已存在，跳过加列'' AS skip_add_column',
              'ALTER TABLE purchase_order ADD COLUMN approved_time DATETIME NULL COMMENT ''最近一次审批生效时间（服务端写入，Q067，可空）'' AFTER approved_by')
);
PREPARE st FROM @add_po_approved_time; EXECUTE st; DEALLOCATE PREPARE st;

SET @add_po_audit_opinion := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
                      WHERE table_schema = DATABASE() AND table_name = 'purchase_order'
                        AND column_name = 'audit_opinion'),
              'SELECT ''purchase_order.audit_opinion 列已存在，跳过加列'' AS skip_add_column',
              'ALTER TABLE purchase_order ADD COLUMN audit_opinion VARCHAR(500) NULL COMMENT ''最近一次审批动作意见（驳回必填原因，Q067，可空）'' AFTER approved_time')
);
PREPARE st FROM @add_po_audit_opinion; EXECUTE st; DEALLOCATE PREPARE st;

-- ============================================================
-- 3) purchase_requisition：同口径三列
-- ============================================================
SET @add_pr_approved_by := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
                      WHERE table_schema = DATABASE() AND table_name = 'purchase_requisition'
                        AND column_name = 'approved_by'),
              'SELECT ''purchase_requisition.approved_by 列已存在，跳过加列'' AS skip_add_column',
              'ALTER TABLE purchase_requisition ADD COLUMN approved_by VARCHAR(64) NULL COMMENT ''审批人用户名（审批通过时服务端写入，撤销清空，Q067，可空）'' AFTER pr_status')
);
PREPARE st FROM @add_pr_approved_by; EXECUTE st; DEALLOCATE PREPARE st;

SET @add_pr_approved_time := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
                      WHERE table_schema = DATABASE() AND table_name = 'purchase_requisition'
                        AND column_name = 'approved_time'),
              'SELECT ''purchase_requisition.approved_time 列已存在，跳过加列'' AS skip_add_column',
              'ALTER TABLE purchase_requisition ADD COLUMN approved_time DATETIME NULL COMMENT ''最近一次审批通过时间（服务端写入，Q067，可空）'' AFTER approved_by')
);
PREPARE st FROM @add_pr_approved_time; EXECUTE st; DEALLOCATE PREPARE st;

SET @add_pr_audit_opinion := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
                      WHERE table_schema = DATABASE() AND table_name = 'purchase_requisition'
                        AND column_name = 'audit_opinion'),
              'SELECT ''purchase_requisition.audit_opinion 列已存在，跳过加列'' AS skip_add_column',
              'ALTER TABLE purchase_requisition ADD COLUMN audit_opinion VARCHAR(500) NULL COMMENT ''最近一次审批动作意见（驳回必填原因，Q067，可空）'' AFTER approved_time')
);
PREPARE st FROM @add_pr_audit_opinion; EXECUTE st; DEALLOCATE PREPARE st;

-- ============================================================
-- 4) 按钮权限登记（挂在采购订单/采购申请菜单之下，沿用 Q052~Q055 NOT EXISTS 口径）
-- ============================================================
INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '采购订单驳回', m.`menu_id`, 15, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'purchase:order:reject', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'purchase:order:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`parent_id` = m.`menu_id` AND x.`perms` = 'purchase:order:reject')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '采购订单撤销审批', m.`menu_id`, 16, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'purchase:order:withdraw', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'purchase:order:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`parent_id` = m.`menu_id` AND x.`perms` = 'purchase:order:withdraw')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '采购申请驳回', m.`menu_id`, 15, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'purchase:requisition:reject', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'purchase:requisition:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`parent_id` = m.`menu_id` AND x.`perms` = 'purchase:requisition:reject')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '采购申请撤销审批', m.`menu_id`, 16, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'purchase:requisition:withdraw', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'purchase:requisition:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`parent_id` = m.`menu_id` AND x.`perms` = 'purchase:requisition:withdraw')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '采购申请关闭', m.`menu_id`, 17, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'purchase:requisition:close', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'purchase:requisition:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`parent_id` = m.`menu_id` AND x.`perms` = 'purchase:requisition:close')
LIMIT 1;

-- ============================================================
-- 只读验证段（执行后人工核对，勿改动数据）
-- ============================================================
-- [V1] 流水表存在（应返回 1 行）
SELECT table_name FROM information_schema.tables
WHERE table_schema = DATABASE() AND table_name = 'purchase_approval_record';

-- [V2] 两主表审批三列就位（应返回 6 行）
SELECT table_name, column_name FROM information_schema.columns
WHERE table_schema = DATABASE()
  AND table_name IN ('purchase_order','purchase_requisition')
  AND column_name IN ('approved_by','approved_time','audit_opinion')
ORDER BY table_name, column_name;

-- [V3] 流水表索引就位（应含 idx_doc_action_time）
SELECT index_name FROM information_schema.statistics
WHERE table_schema = DATABASE() AND table_name = 'purchase_approval_record';

-- [V4] 新按钮权限恰有 5 行
SELECT perms, COUNT(*) AS cnt FROM sys_menu
WHERE perms IN ('purchase:order:reject','purchase:order:withdraw',
                'purchase:requisition:reject','purchase:requisition:withdraw','purchase:requisition:close')
GROUP BY perms;
