-- 20261212_business_voucher_templates.sql
-- 阶段 5.10 / SM-5.10-006：补齐采购收货、生产/手工入库的来源凭证模板与规则。
-- 背景：库存过账已发布 BusinessDocumentPostedEvent(ERP, PURCHASE_RECEIPT / STOCK_RECEIPT)，
--       但 fm_gl_voucher_template 无对应启用模板，监听器按「无模板即关闭」直接返回，
--       导致库存已过账、总账无凭证。
-- 注意：本脚本只新增配置，不改动业务数据；执行前需财务确认科目口径：
--   采购收货：借 1403 原材料 / 贷 2202 应付账款（暂估）
--   完工与入库：借 1405 库存商品 / 贷 5001.05 其他生产成本
--   冲销：按原分录反向，金额取 outAmount。
-- 执行前必须：1) DDL/科目口径评审；2) 隔离实例演练；3) 经审批后执行；4) register-migration.sh 登记账本。
-- 回滚：
--   DELETE FROM fm_gl_voucher_rule WHERE id IN (2130000000000000201,2130000000000000202,2130000000000000203,2130000000000000204,
--       2130000000000000205,2130000000000000206,2130000000000000207,2130000000000000208);
--   DELETE FROM fm_gl_voucher_template WHERE id IN (2130000000000000104,2130000000000000105,2130000000000000106,2130000000000000107);

INSERT INTO `fm_gl_voucher_template`
  (`id`, `template_code`, `template_name`, `source_system`, `source_type`, `enabled`,
   `create_by`, `create_time`, `is_deleted`, `version`, `remark`)
VALUES
  (2130000000000000104, 'PURCHASE_RECEIPT', '采购收货入库', 'ERP', 'PURCHASE_RECEIPT', 1,
   'migration', NOW(), 0, 0, 'SM-5.10-006 采购收货来源凭证'),
  (2130000000000000105, 'STOCK_RECEIPT', '库存入库', 'ERP', 'STOCK_RECEIPT', 1,
   'migration', NOW(), 0, 0, 'SM-5.10-006 生产完工/手工入库来源凭证'),
  (2130000000000000106, 'PURCHASE_RECEIPT_REVERSE', '采购收货冲销', 'ERP', 'PURCHASE_RECEIPT:REVERSE', 1,
   'migration', NOW(), 0, 0, 'SM-5.10-006 采购收货冲销来源凭证'),
  (2130000000000000107, 'STOCK_RECEIPT_REVERSE', '库存入库冲销', 'ERP', 'STOCK_RECEIPT:REVERSE', 1,
   'migration', NOW(), 0, 0, 'SM-5.10-006 生产完工/手工入库冲销来源凭证');

INSERT INTO `fm_gl_voucher_rule`
  (`id`, `template_id`, `line_no`, `subject_id`, `direction`, `amount_expression`, `summary_template`,
   `create_by`, `create_time`, `is_deleted`, `version`, `remark`)
SELECT 2130000000000000201, t.id, 1, s.id, 'DEBIT', 'inAmount', '采购收货入库',
       'migration', NOW(), 0, 0, 'SM-5.10-006'
  FROM `fm_gl_voucher_template` t, `fm_gl_subject` s
 WHERE t.template_code = 'PURCHASE_RECEIPT' AND s.subject_code = '1403' AND s.is_deleted = 0;

INSERT INTO `fm_gl_voucher_rule`
  (`id`, `template_id`, `line_no`, `subject_id`, `direction`, `amount_expression`, `summary_template`,
   `create_by`, `create_time`, `is_deleted`, `version`, `remark`)
SELECT 2130000000000000202, t.id, 2, s.id, 'CREDIT', 'inAmount', '应付暂估',
       'migration', NOW(), 0, 0, 'SM-5.10-006'
  FROM `fm_gl_voucher_template` t, `fm_gl_subject` s
 WHERE t.template_code = 'PURCHASE_RECEIPT' AND s.subject_code = '2202' AND s.is_deleted = 0;

INSERT INTO `fm_gl_voucher_rule`
  (`id`, `template_id`, `line_no`, `subject_id`, `direction`, `amount_expression`, `summary_template`,
   `create_by`, `create_time`, `is_deleted`, `version`, `remark`)
SELECT 2130000000000000203, t.id, 1, s.id, 'DEBIT', 'inAmount', '完工/其它入库',
       'migration', NOW(), 0, 0, 'SM-5.10-006'
  FROM `fm_gl_voucher_template` t, `fm_gl_subject` s
 WHERE t.template_code = 'STOCK_RECEIPT' AND s.subject_code = '1405' AND s.is_deleted = 0;

INSERT INTO `fm_gl_voucher_rule`
  (`id`, `template_id`, `line_no`, `subject_id`, `direction`, `amount_expression`, `summary_template`,
   `create_by`, `create_time`, `is_deleted`, `version`, `remark`)
SELECT 2130000000000000204, t.id, 2, s.id, 'CREDIT', 'inAmount', '结转生产成本',
       'migration', NOW(), 0, 0, 'SM-5.10-006'
  FROM `fm_gl_voucher_template` t, `fm_gl_subject` s
 WHERE t.template_code = 'STOCK_RECEIPT' AND s.subject_code = '5001.05' AND s.is_deleted = 0;

INSERT INTO `fm_gl_voucher_rule`
  (`id`, `template_id`, `line_no`, `subject_id`, `direction`, `amount_expression`, `summary_template`,
   `create_by`, `create_time`, `is_deleted`, `version`, `remark`)
SELECT 2130000000000000205, t.id, 1, s.id, 'CREDIT', 'outAmount', '采购收货冲销',
       'migration', NOW(), 0, 0, 'SM-5.10-006'
  FROM `fm_gl_voucher_template` t, `fm_gl_subject` s
 WHERE t.template_code = 'PURCHASE_RECEIPT_REVERSE' AND s.subject_code = '1403' AND s.is_deleted = 0;

INSERT INTO `fm_gl_voucher_rule`
  (`id`, `template_id`, `line_no`, `subject_id`, `direction`, `amount_expression`, `summary_template`,
   `create_by`, `create_time`, `is_deleted`, `version`, `remark`)
SELECT 2130000000000000206, t.id, 2, s.id, 'DEBIT', 'outAmount', '冲回应付暂估',
       'migration', NOW(), 0, 0, 'SM-5.10-006'
  FROM `fm_gl_voucher_template` t, `fm_gl_subject` s
 WHERE t.template_code = 'PURCHASE_RECEIPT_REVERSE' AND s.subject_code = '2202' AND s.is_deleted = 0;

INSERT INTO `fm_gl_voucher_rule`
  (`id`, `template_id`, `line_no`, `subject_id`, `direction`, `amount_expression`, `summary_template`,
   `create_by`, `create_time`, `is_deleted`, `version`, `remark`)
SELECT 2130000000000000207, t.id, 1, s.id, 'CREDIT', 'outAmount', '完工/其它入库冲销',
       'migration', NOW(), 0, 0, 'SM-5.10-006'
  FROM `fm_gl_voucher_template` t, `fm_gl_subject` s
 WHERE t.template_code = 'STOCK_RECEIPT_REVERSE' AND s.subject_code = '1405' AND s.is_deleted = 0;

INSERT INTO `fm_gl_voucher_rule`
  (`id`, `template_id`, `line_no`, `subject_id`, `direction`, `amount_expression`, `summary_template`,
   `create_by`, `create_time`, `is_deleted`, `version`, `remark`)
SELECT 2130000000000000208, t.id, 2, s.id, 'DEBIT', 'outAmount', '冲回生产成本',
       'migration', NOW(), 0, 0, 'SM-5.10-006'
  FROM `fm_gl_voucher_template` t, `fm_gl_subject` s
 WHERE t.template_code = 'STOCK_RECEIPT_REVERSE' AND s.subject_code = '5001.05' AND s.is_deleted = 0;
