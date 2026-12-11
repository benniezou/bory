-- 20261212_sys_delete_log.sql
-- 3.6-R10 删除审计追溯整改：统一删除日志（增量方案）。
-- 现状：业务层仅 customer_change_log / site_change_log 有域内日志，其余删除动作只有
--       API 层 sys_oper_log 兜底，缺少业务编码、删除原因与删除前快照。
-- 方案：新增只增不改的 sys_delete_log，按域逐步接入；业务删除与日志写入同事务，
--       删除回滚则日志回滚，避免“有日志无删除/有删除无日志”。
-- 结构说明：日志表只有 operate_time，不建 create_time/update_time 与 del_flag；
--       属字段规范评审登记的日志类例外（与 site_change_log / customer_change_log 口径一致）。
-- 执行前必须：1) DDL 评审（runbooks/ddl-review-checklist.md）；2) 隔离实例演练；
--           3) 经审批后执行；4) register-migration.sh 登记账本。
-- 回滚：DROP TABLE IF EXISTS sys_delete_log;

CREATE TABLE IF NOT EXISTS `sys_delete_log` (
  `id` bigint NOT NULL COMMENT '主键（雪花ID）',
  `module` varchar(32) NOT NULL COMMENT '模块：ERP/MD/MES/PMC/FMS',
  `biz_type` varchar(64) NOT NULL COMMENT '业务类型：SUPPLIER/MATERIAL/BOM/PURCHASE_ORDER 等',
  `biz_id` bigint DEFAULT NULL COMMENT '业务主键',
  `biz_code` varchar(128) DEFAULT NULL COMMENT '业务编码快照（单号/料号/工单号）',
  `before_snapshot` longtext COMMENT '删除前关键字段快照（JSON）',
  `operator` varchar(64) NOT NULL COMMENT '操作人账号；无登录上下文为 SYSTEM',
  `operate_time` datetime NOT NULL COMMENT '操作时间',
  `reason` varchar(500) DEFAULT NULL COMMENT '删除原因（接口未传时为空）',
  PRIMARY KEY (`id`),
  KEY `idx_sys_delete_log_biz` (`biz_type`,`biz_id`),
  KEY `idx_sys_delete_log_operator` (`operator`,`operate_time`),
  KEY `idx_sys_delete_log_time` (`operate_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='统一删除日志（只增不改）';
