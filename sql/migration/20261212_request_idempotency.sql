-- 20261212_request_idempotency.sql
-- 阶段 5.7 请求级幂等整改：业务写入口增加客户端请求号并建立唯一索引。
-- 背景：超时重试/重复点击在 5 秒 @RepeatSubmit 窗口外会生成第二张单据，
--       随后各自过账造成重复库存/财务副作用；单号唯一只防同号，不防重复提交。
-- 方案：由前端为每次「点击提交」生成唯一 requestId，重试时携带同一个值；
--       服务端先按 requestId 判重返回首次结果，唯一索引兜底并发穿透。
-- 兼容：列可空，未携带 requestId 的旧客户端行为不变；NULL 不参与唯一冲突。
-- 执行前必须：1) DDL 评审；2) 隔离实例演练；3) 经审批后执行；4) register-migration.sh 登记账本。
-- 回滚：
--   ALTER TABLE purchase_receipt DROP INDEX uk_purchase_receipt_request, DROP COLUMN request_id;
--   ALTER TABLE inv_receipt DROP INDEX uk_inv_receipt_request, DROP COLUMN request_id;
--   ALTER TABLE inv_issue DROP INDEX uk_inv_issue_request, DROP COLUMN request_id;
--   ALTER TABLE fm_ap_payment DROP INDEX uk_fm_ap_payment_request, DROP COLUMN request_id;
--   ALTER TABLE fm_ar_receipt DROP INDEX uk_fm_ar_receipt_request, DROP COLUMN request_id;
--   ALTER TABLE fm_ap_writeoff DROP INDEX uk_fm_ap_writeoff_request, DROP COLUMN request_id;
--   ALTER TABLE fm_ar_writeoff DROP INDEX uk_fm_ar_writeoff_request, DROP COLUMN request_id;

ALTER TABLE `purchase_receipt`
  ADD COLUMN `request_id` varchar(64) DEFAULT NULL COMMENT '客户端请求号（创建幂等键）' AFTER `receipt_no`,
  ADD UNIQUE KEY `uk_purchase_receipt_request` (`request_id`);

ALTER TABLE `inv_receipt`
  ADD COLUMN `request_id` varchar(64) DEFAULT NULL COMMENT '客户端请求号（创建幂等键）' AFTER `receipt_no`,
  ADD UNIQUE KEY `uk_inv_receipt_request` (`request_id`);

ALTER TABLE `inv_issue`
  ADD COLUMN `request_id` varchar(64) DEFAULT NULL COMMENT '客户端请求号（创建幂等键）' AFTER `issue_no`,
  ADD UNIQUE KEY `uk_inv_issue_request` (`request_id`);

ALTER TABLE `fm_ap_payment`
  ADD COLUMN `request_id` varchar(64) DEFAULT NULL COMMENT '客户端请求号（创建幂等键）' AFTER `payment_no`,
  ADD UNIQUE KEY `uk_fm_ap_payment_request` (`request_id`);

ALTER TABLE `fm_ar_receipt`
  ADD COLUMN `request_id` varchar(64) DEFAULT NULL COMMENT '客户端请求号（创建幂等键）' AFTER `receipt_no`,
  ADD UNIQUE KEY `uk_fm_ar_receipt_request` (`request_id`);

ALTER TABLE `fm_ap_writeoff`
  ADD COLUMN `request_id` varchar(64) DEFAULT NULL COMMENT '客户端请求号（核销幂等键）' AFTER `invoice_id`,
  ADD UNIQUE KEY `uk_fm_ap_writeoff_request` (`request_id`);

ALTER TABLE `fm_ar_writeoff`
  ADD COLUMN `request_id` varchar(64) DEFAULT NULL COMMENT '客户端请求号（核销幂等键）' AFTER `invoice_id`,
  ADD UNIQUE KEY `uk_fm_ar_writeoff_request` (`request_id`);
