-- 20261215_q069_purchase_order_change.sql
-- Q069 / BORY-12-0144：采购订单变更单（前后快照 JSON / 变更原因 / 审批）与已审批订单变更通道（bory-erp）。
-- 执行库：aerps（主库 mysql 容器，127.0.0.1:3306；脚本不写死库名，以 DATABASE() 为作用域）。
-- 备份：新建表无需数据备份；变更不影响存量 purchase_order/purchase_order_item 行。
--       回滚窗口内建议先
--       mysqldump aerps purchase_order purchase_order_item sys_menu | gzip > backups/20261215_q069_purchase_change_base.sql.gz
--       （本脚本不代跑生产命令，执行人在变更单里自证）。
-- 原因（前提句实测复核，基线 91a93c0）：PurchaseOrderServiceImpl.updateOrder 只允许
--       AUDIT_DRAFT(0)/AUDIT_REJECTED(3) 修改且强制 OptimisticLockUtils.requireVersion，
--       已审批生效(AUDIT_APPROVED=2)订单无任何合法变更路径；全仓无 purchase_order_change
--       表/实体/代码，变更前后值、变更原因、审批人均无承载。本单新增变更单表与已审批变更流程：
--       提交变更申请（冻结 before_data/after_data JSON + 原因，不动订单）
--       → 审批通过后按 after_data 回写订单头/明细并落审批留痕（订单仍保持已生效状态）
--       → 驳回只改变更单状态、不改订单；草稿/已驳回订单仍走原 updateOrder 直接编辑。
-- 幂等：CREATE TABLE IF NOT EXISTS；菜单按钮 NOT EXISTS 守卫，可安全重放；
--       脚本只新增对象，不改存量数据。
-- 执行前必须：DDL/DML 评审 + 生产执行前审批（runbooks/ddl-review-checklist.md）；
--       执行后按既有纪律用 deploy/scripts/register-migration.sh 登记 sys_schema_migration 账本。
-- 注意：代码侧 submitOrderChange/approveOrderChange/rejectOrderChange 及变更单查询
--       已引用新表与新按钮权限 purchase:order:change，本脚本须先于新版本发布执行。
-- 回滚：
--   DROP TABLE IF EXISTS purchase_order_change;
--   DELETE FROM sys_menu WHERE perms = 'purchase:order:change';
-- 验证：文末只读 SELECT——[V1] 变更单表存在；[V2] 表列齐全；[V3] 唯一键/索引就位；
--       [V4] 新按钮权限恰有 1 行。

SET NAMES utf8mb4;

-- ============================================================
-- 1) 采购订单变更单表
--    audit_status 口径同 erp_doc_audit_status（1审批中 2已生效 3已驳回）；
--    before_data/after_data 为订单头+明细快照 JSON（服务端序列化，防伪造受控字段）；
--    po_version 记录申请时刻订单版本号，审批通过时比对，订单已被其它变更推进则拒绝套用旧快照。
-- ============================================================
CREATE TABLE IF NOT EXISTS `purchase_order_change` (
  `id` bigint NOT NULL COMMENT '主键（雪花ID）',
  `change_no` varchar(96) NOT NULL COMMENT '变更单号（订单号 + "-C" + 两位序号，唯一键兜底并发重复）',
  `po_id` bigint NOT NULL COMMENT '采购订单ID（purchase_order.id）',
  `po_no` varchar(64) DEFAULT NULL COMMENT '采购订单号快照（申请时刻）',
  `po_version` int DEFAULT NULL COMMENT '申请时刻采购订单版本号（审批通过时比对防静默覆盖）',
  `change_type` varchar(16) NOT NULL COMMENT '变更类型（QTY 数量 / DELIVERY 交期 / PRICE 价格 / ITEMS 明细 / MIXED 混合）',
  `change_reason` varchar(500) NOT NULL COMMENT '变更原因（必填，最多 500 字）',
  `before_data` json NOT NULL COMMENT '变更前订单快照 JSON（订单头 + 明细）',
  `after_data` json NOT NULL COMMENT '变更后订单快照 JSON（目标订单头 + 明细，审批通过后按此回写）',
  `audit_status` varchar(2) NOT NULL DEFAULT '1' COMMENT '审批状态（1审批中 2已生效 3已驳回，字典 erp_doc_audit_status）',
  `apply_by` varchar(64) DEFAULT NULL COMMENT '申请人用户名（登录名）',
  `apply_time` datetime DEFAULT NULL COMMENT '申请时间',
  `approve_by` varchar(64) DEFAULT NULL COMMENT '审批人用户名（登录名）',
  `approve_time` datetime DEFAULT NULL COMMENT '审批时间',
  `approve_opinion` varchar(500) DEFAULT NULL COMMENT '审批意见（驳回必填；通过可空，服务端补默认文案）',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `del_flag` char(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_po_change_no` (`change_no`),
  KEY `idx_po_change_po` (`po_id`,`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='采购订单变更单表（Q069/BORY-12-0144）';

-- ============================================================
-- 2) 按钮权限登记（挂在采购订单菜单之下，沿用 Q052~Q055 NOT EXISTS 口径）
--    提交变更申请权限 purchase:order:change（审批/驳回/查询复用既有
--    purchase:order:approve / purchase:order:reject / purchase:order:query）。
-- ============================================================
INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '采购订单变更', m.`menu_id`, 17, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'purchase:order:change', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'purchase:order:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`parent_id` = m.`menu_id` AND x.`perms` = 'purchase:order:change')
LIMIT 1;

-- ============================================================
-- 只读验证段（执行后人工核对，勿改动数据）
-- ============================================================
-- [V1] 变更单表存在（应返回 1 行）
SELECT table_name FROM information_schema.tables
WHERE table_schema = DATABASE() AND table_name = 'purchase_order_change';

-- [V2] 表列齐全（应返回 21 行）
SELECT column_name FROM information_schema.columns
WHERE table_schema = DATABASE() AND table_name = 'purchase_order_change'
ORDER BY ordinal_position;

-- [V3] 唯一键/索引就位（应含 PRIMARY / uk_po_change_no / idx_po_change_po）
SELECT index_name, column_name FROM information_schema.statistics
WHERE table_schema = DATABASE() AND table_name = 'purchase_order_change';

-- [V4] 新按钮权限恰有 1 行
SELECT perms, COUNT(*) AS cnt FROM sys_menu
WHERE perms = 'purchase:order:change'
GROUP BY perms;
