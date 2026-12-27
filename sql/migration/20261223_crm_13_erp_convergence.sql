-- ============================================================================
-- 20261223_crm_13_erp_convergence.sql
-- BORY CRM 收敛 P1：ERP 客户/联系人/地址/合约/合约行 → CRM 幂等迁移
--
-- 一、范围与策略（方案 A 并存，保留 ERP 源表，不删除旧表/旧入口数据）
--   1) 条件增加 CRM 兼容列（仅 DB 列，不加入 CRM Entity/DTO）：
--      crm_customer: default_warehouse_site_id / default_tax_rate / currency_code /
--                    invoice_title / is_also_supplier / linked_supplier_id
--      crm_contract: external_contract_no（保存 ERP 原 customer_contract.contract_no）
--      crm_contract_item: import_forbidden
--   2) 条件拓宽金额列为 DECIMAL(30,6)，保留 13 份合约/25 行超大金额（最大约 1.52e16），
--      不截断、不丢精度；同时覆盖合同变更表金额列，防止后续变更溢出。
--   3) 仅迁移 ERP 有效数据（del_flag='0'）：客户 78、联系人 79、地址 77、
--      合约 3832（ACTIVE 2526 / EXPIRED 1306）、合约行 4886。
--   4) 保留 ERP 源 ID 作为 CRM 主键；所有 INSERT 使用 WHERE NOT EXISTS 按主键幂等，
--      重复执行影响 0 行。
--   5) 金额严格按 CRM CrmContractServiceImpl.calculateAmounts 口径计算：
--      - gross = quantity * unit_price
--      - total/untaxed 基数 = ROUND(gross * 1.000000, 2)（迁移折扣率固定 1）
--      - 含税行：total = base；untaxed = ROUND(total / (1 + tax_rate), 2)；
--                tax = ROUND(total - untaxed, 2)
--      - 未税行：untaxed = base；tax = ROUND(untaxed * tax_rate, 2)；
--                total = untaxed + tax
--      - discount_amount = ROUND(gross - base, 2)（139 行非零负折扣原样保留）
--      - tax_rate = ROUND(源 tax_rate / 100, 6)（百分比 → 小数，6 位）
--   6) crm_contract.owner_employee_id 统一使用 admin 用户 ID 占位（生产 hr_employee 0 行，
--      ERP 源 owner 为 sys_user 且当前全为空，无法映射员工）；源 salesperson_name 保留在
--      旧表备份。crm_contract.dept_id 置空，customer.owner/dept 置空。
--   7) 迁移后 486 份无明细合约（ACTIVE 305 份）在 CRM 可见但销售不可引用（旧系统同样无行）。
--
-- 二、执行前提与顺序
--   - 先备份生产 aerps；在隔离库（bory-mysql 127.0.0.1:3308）完整演练通过后再执行生产。
--   - 依赖 CRM 基础表已存在（crm_customer/crm_contact/crm_address/crm_contract 等）。
--   - 源表 customer_contact/customer_address 等仍保留，旧入口继续可读。
--
-- 三、回滚（人工确认后执行，默认不执行；先确认无 CRM 原生数据依赖这些 ID）
--   DELETE FROM crm_contract_item WHERE id IN (SELECT id FROM customer_contract_line WHERE del_flag='0');
--   DELETE FROM crm_contract WHERE id IN (SELECT id FROM customer_contract WHERE del_flag='0');
--   DELETE FROM crm_customer_address WHERE id IN (SELECT id FROM customer_address WHERE del_flag='0');
--   DELETE FROM crm_customer_contact WHERE id IN (SELECT id FROM customer_contact WHERE del_flag='0');
--   DELETE FROM crm_customer WHERE id IN (SELECT id FROM customer WHERE del_flag='0');
--   -- 兼容列与金额列宽回退需先处理超大金额行（13 合约/25 行）并确认无 CRM 新数据，
--   -- 否则 MODIFY 回 DECIMAL(20,6) 会溢出失败/截断，不建议自动执行。
--   -- ALTER TABLE crm_customer DROP COLUMN ...; ALTER TABLE crm_contract DROP COLUMN external_contract_no;
--   -- ALTER TABLE crm_contract_item DROP COLUMN import_forbidden;
-- ============================================================================
SET NAMES utf8mb4;
SET @admin_user_id := COALESCE((SELECT user_id FROM sys_user WHERE user_name = 'admin' LIMIT 1), 0);

-- ============================================================================
-- 1) 条件增加 CRM 兼容列
-- ============================================================================
SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'crm_customer' AND COLUMN_NAME = 'default_warehouse_site_id');
SET @ddl := IF(@col_exists = 0,
    'ALTER TABLE `crm_customer` ADD COLUMN `default_warehouse_site_id` BIGINT NULL COMMENT ''销售订单默认发货地点ID（兼容列）''',
    'SELECT ''crm_customer.default_warehouse_site_id skipped'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'crm_customer' AND COLUMN_NAME = 'default_tax_rate');
SET @ddl := IF(@col_exists = 0,
    'ALTER TABLE `crm_customer` ADD COLUMN `default_tax_rate` DECIMAL(9,6) NOT NULL DEFAULT 0.130000 COMMENT ''默认销售税率（小数，兼容列）''',
    'SELECT ''crm_customer.default_tax_rate skipped'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'crm_customer' AND COLUMN_NAME = 'currency_code');
SET @ddl := IF(@col_exists = 0,
    'ALTER TABLE `crm_customer` ADD COLUMN `currency_code` VARCHAR(12) NOT NULL DEFAULT ''CNY'' COMMENT ''默认交易币种（兼容列）''',
    'SELECT ''crm_customer.currency_code skipped'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'crm_customer' AND COLUMN_NAME = 'invoice_title');
SET @ddl := IF(@col_exists = 0,
    'ALTER TABLE `crm_customer` ADD COLUMN `invoice_title` VARCHAR(160) NULL COMMENT ''开票抬头（兼容列）''',
    'SELECT ''crm_customer.invoice_title skipped'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'crm_customer' AND COLUMN_NAME = 'is_also_supplier');
SET @ddl := IF(@col_exists = 0,
    'ALTER TABLE `crm_customer` ADD COLUMN `is_also_supplier` TINYINT(1) NOT NULL DEFAULT 0 COMMENT ''是否同时为供应商（兼容列）''',
    'SELECT ''crm_customer.is_also_supplier skipped'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'crm_customer' AND COLUMN_NAME = 'linked_supplier_id');
SET @ddl := IF(@col_exists = 0,
    'ALTER TABLE `crm_customer` ADD COLUMN `linked_supplier_id` BIGINT NULL COMMENT ''关联供应商ID（兼容列）''',
    'SELECT ''crm_customer.linked_supplier_id skipped'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'crm_contract' AND COLUMN_NAME = 'external_contract_no');
SET @ddl := IF(@col_exists = 0,
    'ALTER TABLE `crm_contract` ADD COLUMN `external_contract_no` VARCHAR(64) NULL COMMENT ''ERP 外部合同号（兼容列）''',
    'SELECT ''crm_contract.external_contract_no skipped'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'crm_contract_item' AND COLUMN_NAME = 'import_forbidden');
SET @ddl := IF(@col_exists = 0,
    'ALTER TABLE `crm_contract_item` ADD COLUMN `import_forbidden` TINYINT(1) NOT NULL DEFAULT 0 COMMENT ''是否禁止导入下单（兼容列）''',
    'SELECT ''crm_contract_item.import_forbidden skipped'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ============================================================================
-- 2) 条件拓宽金额列为 DECIMAL(30,6)
-- ============================================================================
SET @need := (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'crm_contract' AND COLUMN_NAME = 'original_amount' AND NUMERIC_PRECISION < 30);
SET @ddl := IF(@need = 1,
    'ALTER TABLE `crm_contract` MODIFY COLUMN `original_amount` DECIMAL(30,6) NOT NULL DEFAULT 0.000000 COMMENT ''合同初始金额''',
    'SELECT ''crm_contract.original_amount width ok'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @need := (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'crm_contract' AND COLUMN_NAME = 'current_amount' AND NUMERIC_PRECISION < 30);
SET @ddl := IF(@need = 1,
    'ALTER TABLE `crm_contract` MODIFY COLUMN `current_amount` DECIMAL(30,6) NOT NULL DEFAULT 0.000000 COMMENT ''当前合同金额（变更应用后更新）''',
    'SELECT ''crm_contract.current_amount width ok'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @need := (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'crm_contract_item' AND COLUMN_NAME = 'discount_amount' AND NUMERIC_PRECISION < 30);
SET @ddl := IF(@need = 1,
    'ALTER TABLE `crm_contract_item` MODIFY COLUMN `discount_amount` DECIMAL(30,6) NOT NULL DEFAULT 0.000000 COMMENT ''折扣金额''',
    'SELECT ''crm_contract_item.discount_amount width ok'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @need := (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'crm_contract_item' AND COLUMN_NAME = 'untaxed_amount' AND NUMERIC_PRECISION < 30);
SET @ddl := IF(@need = 1,
    'ALTER TABLE `crm_contract_item` MODIFY COLUMN `untaxed_amount` DECIMAL(30,6) NOT NULL DEFAULT 0.000000 COMMENT ''不含税金额''',
    'SELECT ''crm_contract_item.untaxed_amount width ok'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @need := (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'crm_contract_item' AND COLUMN_NAME = 'tax_amount' AND NUMERIC_PRECISION < 30);
SET @ddl := IF(@need = 1,
    'ALTER TABLE `crm_contract_item` MODIFY COLUMN `tax_amount` DECIMAL(30,6) NOT NULL DEFAULT 0.000000 COMMENT ''税额''',
    'SELECT ''crm_contract_item.tax_amount width ok'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @need := (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'crm_contract_item' AND COLUMN_NAME = 'total_amount' AND NUMERIC_PRECISION < 30);
SET @ddl := IF(@need = 1,
    'ALTER TABLE `crm_contract_item` MODIFY COLUMN `total_amount` DECIMAL(30,6) NOT NULL DEFAULT 0.000000 COMMENT ''明细含税总金额''',
    'SELECT ''crm_contract_item.total_amount width ok'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @need := (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'crm_contract_change' AND COLUMN_NAME = 'old_amount' AND NUMERIC_PRECISION < 30);
SET @ddl := IF(@need = 1,
    'ALTER TABLE `crm_contract_change` MODIFY COLUMN `old_amount` DECIMAL(30,6) NOT NULL COMMENT ''变更前合同金额''',
    'SELECT ''crm_contract_change.old_amount width ok'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @need := (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'crm_contract_change' AND COLUMN_NAME = 'new_amount' AND NUMERIC_PRECISION < 30);
SET @ddl := IF(@need = 1,
    'ALTER TABLE `crm_contract_change` MODIFY COLUMN `new_amount` DECIMAL(30,6) NOT NULL COMMENT ''变更后合同金额''',
    'SELECT ''crm_contract_change.new_amount width ok'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @need := (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'crm_contract_change_item' AND COLUMN_NAME = 'old_discount_amount' AND NUMERIC_PRECISION < 30);
SET @ddl := IF(@need = 1,
    'ALTER TABLE `crm_contract_change_item` MODIFY COLUMN `old_discount_amount` DECIMAL(30,6) DEFAULT NULL COMMENT ''变更前折扣金额''',
    'SELECT ''crm_contract_change_item.old_discount_amount width ok'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @need := (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'crm_contract_change_item' AND COLUMN_NAME = 'new_discount_amount' AND NUMERIC_PRECISION < 30);
SET @ddl := IF(@need = 1,
    'ALTER TABLE `crm_contract_change_item` MODIFY COLUMN `new_discount_amount` DECIMAL(30,6) DEFAULT NULL COMMENT ''变更后折扣金额''',
    'SELECT ''crm_contract_change_item.new_discount_amount width ok'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @need := (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'crm_contract_change_item' AND COLUMN_NAME = 'old_untaxed_amount' AND NUMERIC_PRECISION < 30);
SET @ddl := IF(@need = 1,
    'ALTER TABLE `crm_contract_change_item` MODIFY COLUMN `old_untaxed_amount` DECIMAL(30,6) DEFAULT NULL COMMENT ''变更前不含税金额''',
    'SELECT ''crm_contract_change_item.old_untaxed_amount width ok'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @need := (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'crm_contract_change_item' AND COLUMN_NAME = 'new_untaxed_amount' AND NUMERIC_PRECISION < 30);
SET @ddl := IF(@need = 1,
    'ALTER TABLE `crm_contract_change_item` MODIFY COLUMN `new_untaxed_amount` DECIMAL(30,6) DEFAULT NULL COMMENT ''变更后不含税金额''',
    'SELECT ''crm_contract_change_item.new_untaxed_amount width ok'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @need := (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'crm_contract_change_item' AND COLUMN_NAME = 'old_tax_amount' AND NUMERIC_PRECISION < 30);
SET @ddl := IF(@need = 1,
    'ALTER TABLE `crm_contract_change_item` MODIFY COLUMN `old_tax_amount` DECIMAL(30,6) DEFAULT NULL COMMENT ''变更前税额''',
    'SELECT ''crm_contract_change_item.old_tax_amount width ok'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @need := (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'crm_contract_change_item' AND COLUMN_NAME = 'new_tax_amount' AND NUMERIC_PRECISION < 30);
SET @ddl := IF(@need = 1,
    'ALTER TABLE `crm_contract_change_item` MODIFY COLUMN `new_tax_amount` DECIMAL(30,6) DEFAULT NULL COMMENT ''变更后税额''',
    'SELECT ''crm_contract_change_item.new_tax_amount width ok'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @need := (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'crm_contract_change_item' AND COLUMN_NAME = 'old_total_amount' AND NUMERIC_PRECISION < 30);
SET @ddl := IF(@need = 1,
    'ALTER TABLE `crm_contract_change_item` MODIFY COLUMN `old_total_amount` DECIMAL(30,6) DEFAULT NULL COMMENT ''变更前明细含税总金额''',
    'SELECT ''crm_contract_change_item.old_total_amount width ok'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @need := (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'crm_contract_change_item' AND COLUMN_NAME = 'new_total_amount' AND NUMERIC_PRECISION < 30);
SET @ddl := IF(@need = 1,
    'ALTER TABLE `crm_contract_change_item` MODIFY COLUMN `new_total_amount` DECIMAL(30,6) DEFAULT NULL COMMENT ''变更后明细含税总金额''',
    'SELECT ''crm_contract_change_item.new_total_amount width ok'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ============================================================================
-- 3) 幂等迁移数据（源 ID 保留；事务内执行）
-- ============================================================================
START TRANSACTION;

DROP TEMPORARY TABLE IF EXISTS `tmp_crm_contract_item_calc`;
CREATE TEMPORARY TABLE `tmp_crm_contract_item_calc` (
  `id` BIGINT NOT NULL PRIMARY KEY,
  `contract_id` BIGINT NOT NULL,
  `line_no` INT NOT NULL,
  `product_id` BIGINT NULL,
  `product_code` VARCHAR(64) NOT NULL,
  `product_name` VARCHAR(200) NOT NULL,
  `specification` VARCHAR(500) NULL,
  `unit_code` VARCHAR(32) NOT NULL,
  `quantity` DECIMAL(20,6) NOT NULL,
  `unit_price` DECIMAL(20,6) NOT NULL,
  `discount_rate` DECIMAL(9,6) NOT NULL,
  `discount_amount` DECIMAL(30,6) NOT NULL,
  `tax_rate` DECIMAL(9,6) NOT NULL,
  `untaxed_amount` DECIMAL(30,6) NOT NULL,
  `tax_amount` DECIMAL(30,6) NOT NULL,
  `total_amount` DECIMAL(30,6) NOT NULL,
  `import_forbidden` TINYINT(1) NOT NULL,
  `remarks` VARCHAR(500) NULL,
  `create_time` DATETIME(3) NULL,
  `update_time` DATETIME(3) NULL
);

INSERT INTO `tmp_crm_contract_item_calc` (
  `id`, `contract_id`, `line_no`, `product_id`, `product_code`, `product_name`,
  `specification`, `unit_code`, `quantity`, `unit_price`, `discount_rate`,
  `discount_amount`, `tax_rate`, `untaxed_amount`, `tax_amount`, `total_amount`,
  `import_forbidden`, `remarks`, `create_time`, `update_time`
)
SELECT
  b.id, b.contract_id, b.line_no, b.material_id, b.material_code, b.material_name,
  b.spec_model, b.base_uom, b.quantity, b.unit_price, CAST(1.000000 AS DECIMAL(9,6)),
  b.discount_amount, b.tr, b.untaxed_amount, b.tax_amount, b.total_amount,
  b.import_forbidden_flag, b.remark, b.create_time, b.update_time
FROM (
  SELECT
    a.id, a.contract_id, a.line_no, a.material_id, a.material_code, a.material_name,
    a.spec_model, a.base_uom, a.quantity, a.unit_price, a.discount_amount, a.tr,
    a.import_forbidden_flag, a.remark, a.create_time, a.update_time,
    CASE WHEN a.is_tax_included = '1' THEN a.gross_r2
         ELSE a.gross_r2 + ROUND(a.gross_r2 * a.tr, 2)
    END AS total_amount,
    CASE WHEN a.is_tax_included = '1' THEN ROUND(a.gross_r2 / (1 + a.tr), 2)
         ELSE a.gross_r2
    END AS untaxed_amount,
    CASE WHEN a.is_tax_included = '1' THEN ROUND(a.gross_r2 - ROUND(a.gross_r2 / (1 + a.tr), 2), 2)
         ELSE ROUND(a.gross_r2 * a.tr, 2)
    END AS tax_amount
  FROM (
    SELECT
      l.id, l.contract_id, l.line_no, l.material_id, l.material_code, l.material_name,
      l.spec_model, l.base_uom,
      CAST(l.contract_qty AS DECIMAL(20,6)) AS quantity,
      CAST(l.contract_price AS DECIMAL(20,6)) AS unit_price,
      ROUND(CAST(l.contract_qty AS DECIMAL(20,6)) * CAST(l.contract_price AS DECIMAL(20,6)), 2) AS gross_r2,
      ROUND(CAST(l.contract_qty AS DECIMAL(20,6)) * CAST(l.contract_price AS DECIMAL(20,6))
            - ROUND(CAST(l.contract_qty AS DECIMAL(20,6)) * CAST(l.contract_price AS DECIMAL(20,6)), 2), 2) AS discount_amount,
      CAST(ROUND(c.tax_rate / 100, 6) AS DECIMAL(9,6)) AS tr,
      l.is_tax_included,
      CASE WHEN l.import_forbidden = '1' THEN 1 ELSE 0 END AS import_forbidden_flag,
      l.remark, l.create_time, l.update_time
    FROM customer_contract_line l
    JOIN customer_contract c ON c.id = l.contract_id AND c.del_flag = '0'
    WHERE l.del_flag = '0'
  ) a
) b;

-- 3.1 客户
INSERT INTO `crm_customer` (
  `id`, `customer_code`, `customer_name`, `customer_short_name`, `customer_type`, `customer_level`,
  `industry_code`, `taxpayer_no`, `credit_limit`, `credit_currency_code`, `payment_term_code`,
  `customer_status`, `status_changed_at`, `is_key_customer`, `remarks`, `company_id`,
  `default_warehouse_site_id`, `default_tax_rate`, `currency_code`, `invoice_title`,
  `is_also_supplier`, `linked_supplier_id`,
  `create_by`, `create_time`, `update_by`, `update_time`, `del_flag`, `version`
)
SELECT
  s.id, s.customer_code, s.customer_name, s.short_name,
  CASE WHEN s.customer_type IN ('1','2','3') THEN 'ENTERPRISE' ELSE 'OTHER' END,
  s.customer_level, s.industry, s.credit_code, s.credit_limit, s.currency, s.payment_term,
  IF(s.status = '0', 'ACTIVE', 'INACTIVE'),
  COALESCE(s.update_time, s.create_time, NOW(3)), 0, s.remark, 1,
  s.default_warehouse_site_id, CAST(ROUND(s.tax_rate / 100, 6) AS DECIMAL(9,6)), s.currency,
  s.invoice_title, CASE WHEN s.is_also_supplier = '1' THEN 1 ELSE 0 END, s.linked_supplier_id,
  @admin_user_id, COALESCE(s.create_time, s.update_time, NOW(3)),
  @admin_user_id, COALESCE(s.update_time, s.create_time, NOW(3)), '0', 1
FROM customer s
WHERE s.del_flag = '0'
  AND NOT EXISTS (SELECT 1 FROM crm_customer t WHERE t.id = s.id);

-- 3.2 联系人
INSERT INTO `crm_customer_contact` (
  `id`, `company_id`, `customer_id`, `contact_name`, `department_name`, `position_name`,
  `mobile`, `email`, `wechat_or_messaging`, `decision_role`, `is_primary`, `contact_status`,
  `remarks`, `create_by`, `create_time`, `update_by`, `update_time`, `del_flag`
)
SELECT
  s.id, 1, s.customer_id, s.contact_name, s.department, s.position,
  s.mobile, s.email, s.wechat,
  CASE s.role_type WHEN '1' THEN 'DECISION' WHEN '2' THEN 'PURCHASING'
                   WHEN '3' THEN 'TECHNICAL' WHEN '4' THEN 'FINANCE' ELSE 'OTHER' END,
  CASE WHEN s.is_default = '1' AND s.status = '0' THEN 1 ELSE 0 END,
  IF(s.status = '0', 'ACTIVE', 'INACTIVE'), s.remark,
  @admin_user_id, COALESCE(s.create_time, s.update_time, NOW(3)),
  @admin_user_id, COALESCE(s.update_time, s.create_time, NOW(3)), '0'
FROM customer_contact s
JOIN crm_customer cu ON cu.id = s.customer_id AND cu.company_id = 1 AND cu.del_flag = '0'
WHERE s.del_flag = '0'
  AND NOT EXISTS (SELECT 1 FROM crm_customer_contact t WHERE t.id = s.id);

-- 3.3 地址
INSERT INTO `crm_customer_address` (
  `id`, `company_id`, `customer_id`, `address_name`, `address_type`, `country_code`,
  `province`, `city`, `district`, `postal_code`, `address_line`, `contact_name`, `contact_phone`,
  `is_default`, `address_status`, `remarks`,
  `create_by`, `create_time`, `update_by`, `update_time`, `del_flag`
)
SELECT
  s.id, 1, s.customer_id,
  CASE s.address_type WHEN '1' THEN '收货地址' WHEN '2' THEN '注册地址'
                      WHEN '3' THEN '发票邮寄地址' ELSE '其他地址' END,
  CASE s.address_type WHEN '1' THEN 'SHIPPING' WHEN '2' THEN 'REGISTERED'
                      WHEN '3' THEN 'BILLING' ELSE 'OTHER' END,
  NULL, s.province, s.city, s.district, s.postal_code, s.detail_address,
  s.receiver_name, s.receiver_mobile,
  CASE WHEN s.is_default = '1' AND s.status = '0' THEN 1 ELSE 0 END,
  IF(s.status = '0', 'ACTIVE', 'INACTIVE'), s.remark,
  @admin_user_id, COALESCE(s.create_time, s.update_time, NOW(3)),
  @admin_user_id, COALESCE(s.update_time, s.create_time, NOW(3)), '0'
FROM customer_address s
JOIN crm_customer cu ON cu.id = s.customer_id AND cu.company_id = 1 AND cu.del_flag = '0'
WHERE s.del_flag = '0'
  AND NOT EXISTS (SELECT 1 FROM crm_customer_address t WHERE t.id = s.id);

-- 3.4 合约主档
INSERT INTO `crm_contract` (
  `id`, `contract_no`, `contract_name`, `contract_type`, `company_id`, `dept_id`, `owner_employee_id`,
  `customer_id`, `contact_id`, `source_quote_id`, `source_quote_version_id`,
  `seller_name_snapshot`, `customer_name_snapshot`, `customer_contact_name_snapshot`,
  `customer_taxpayer_no_snapshot`, `currency_code`, `exchange_rate`, `tax_included`,
  `original_amount`, `current_amount`, `contract_version`, `signed_contract_file_id`,
  `signed_date`, `effective_date`, `expiry_date`, `delivery_date`,
  `payment_terms`, `delivery_terms`, `warranty_terms`, `other_terms`,
  `contract_status`, `signed_at`, `completed_at`, `terminated_at`, `termination_reason`,
  `last_change_no`, `remarks`, `create_by`, `create_time`, `update_by`, `update_time`,
  `del_flag`, `version`, `external_contract_no`
)
SELECT
  s.id, s.system_code, CONCAT(s.system_code, ' - ', s.customer_name), 'SALES', 1, NULL, @admin_user_id,
  s.customer_id, pc.id, NULL, NULL,
  NULL, s.customer_name, pc.contact_name,
  cu.taxpayer_no, s.currency, NULL,
  CASE WHEN EXISTS (
      SELECT 1 FROM customer_contract_line l
      WHERE l.contract_id = s.id AND l.del_flag = '0' AND l.is_tax_included = '1'
  ) THEN 1 ELSE 0 END,
  COALESCE(agg.total_amount, 0.000000), COALESCE(agg.total_amount, 0.000000),
  1, NULL,
  s.sign_date, s.valid_from, s.valid_to, NULL,
  s.payment_term, s.delivery_term, NULL, NULL,
  s.contract_status, NULL, NULL, NULL, NULL,
  0, s.remark,
  @admin_user_id, COALESCE(s.create_time, s.update_time, NOW(3)),
  @admin_user_id, COALESCE(s.update_time, s.create_time, NOW(3)),
  '0', 1, s.contract_no
FROM customer_contract s
JOIN crm_customer cu ON cu.id = s.customer_id AND cu.company_id = 1 AND cu.del_flag = '0'
LEFT JOIN crm_customer_contact pc
  ON pc.company_id = 1 AND pc.customer_id = s.customer_id AND pc.del_flag = '0'
 AND pc.is_primary = 1 AND pc.contact_status = 'ACTIVE'
LEFT JOIN (
  SELECT contract_id, SUM(total_amount) AS total_amount
  FROM tmp_crm_contract_item_calc
  GROUP BY contract_id
) agg ON agg.contract_id = s.id
WHERE s.del_flag = '0'
  AND NOT EXISTS (SELECT 1 FROM crm_contract t WHERE t.id = s.id);

-- 3.5 合约明细
INSERT INTO `crm_contract_item` (
  `id`, `company_id`, `contract_id`, `line_no`, `source_quote_item_id`, `product_id`,
  `product_code`, `product_name`, `specification`, `unit_code`, `quantity`, `unit_price`,
  `discount_rate`, `discount_amount`, `tax_rate`, `untaxed_amount`, `tax_amount`, `total_amount`,
  `delivery_date`, `remarks`, `create_by`, `create_time`, `update_by`, `update_time`,
  `del_flag`, `import_forbidden`
)
SELECT
  tmp.id, 1, tmp.contract_id, tmp.line_no, NULL, tmp.product_id,
  tmp.product_code, tmp.product_name, tmp.specification, tmp.unit_code, tmp.quantity, tmp.unit_price,
  tmp.discount_rate, tmp.discount_amount, tmp.tax_rate, tmp.untaxed_amount, tmp.tax_amount, tmp.total_amount,
  NULL, tmp.remarks,
  @admin_user_id, COALESCE(tmp.create_time, tmp.update_time, NOW(3)),
  @admin_user_id, COALESCE(tmp.update_time, tmp.create_time, NOW(3)),
  '0', tmp.import_forbidden
FROM tmp_crm_contract_item_calc tmp
JOIN crm_contract c ON c.id = tmp.contract_id AND c.company_id = 1 AND c.del_flag = '0'
WHERE NOT EXISTS (SELECT 1 FROM crm_contract_item t WHERE t.id = tmp.id);

COMMIT;
DROP TEMPORARY TABLE IF EXISTS `tmp_crm_contract_item_calc`;

-- ============================================================================
-- 4) 后置只读校验（期望值基于当前生产基线，全部 mismatch 应为 0）
-- ============================================================================
-- 4.1 兼容列与金额列宽
SELECT 'compat_columns' AS check_item, COUNT(*) AS actual, 8 AS expected
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = DATABASE()
  AND ((TABLE_NAME = 'crm_customer' AND COLUMN_NAME IN (
          'default_warehouse_site_id','default_tax_rate','currency_code',
          'invoice_title','is_also_supplier','linked_supplier_id'))
    OR (TABLE_NAME = 'crm_contract' AND COLUMN_NAME = 'external_contract_no')
    OR (TABLE_NAME = 'crm_contract_item' AND COLUMN_NAME = 'import_forbidden'));

SELECT 'widened_amount_columns' AS check_item, COUNT(*) AS actual, 16 AS expected
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = DATABASE()
  AND NUMERIC_PRECISION >= 30
  AND ((TABLE_NAME = 'crm_contract' AND COLUMN_NAME IN ('original_amount','current_amount'))
    OR (TABLE_NAME = 'crm_contract_item' AND COLUMN_NAME IN ('discount_amount','untaxed_amount','tax_amount','total_amount'))
    OR (TABLE_NAME = 'crm_contract_change' AND COLUMN_NAME IN ('old_amount','new_amount'))
    OR (TABLE_NAME = 'crm_contract_change_item' AND COLUMN_NAME IN (
          'old_discount_amount','new_discount_amount','old_untaxed_amount','new_untaxed_amount',
          'old_tax_amount','new_tax_amount','old_total_amount','new_total_amount')));

-- 4.2 迁移行数对账（missing_rows 应为 0；基线 78/79/77/3832/4886）
SELECT 'customer' AS entity,
       (SELECT COUNT(*) FROM customer WHERE del_flag = '0') AS source_rows,
       (SELECT COUNT(*) FROM crm_customer WHERE company_id = 1 AND del_flag = '0') AS crm_rows,
       (SELECT COUNT(*) FROM customer s
        LEFT JOIN crm_customer c ON c.id = s.id AND c.company_id = 1 AND c.del_flag = '0'
        WHERE s.del_flag = '0' AND c.id IS NULL) AS missing_rows
UNION ALL
SELECT 'contact',
       (SELECT COUNT(*) FROM customer_contact WHERE del_flag = '0'),
       (SELECT COUNT(*) FROM crm_customer_contact WHERE company_id = 1 AND del_flag = '0'),
       (SELECT COUNT(*) FROM customer_contact s
        LEFT JOIN crm_customer_contact c ON c.id = s.id AND c.company_id = 1 AND c.del_flag = '0'
        WHERE s.del_flag = '0' AND c.id IS NULL)
UNION ALL
SELECT 'address',
       (SELECT COUNT(*) FROM customer_address WHERE del_flag = '0'),
       (SELECT COUNT(*) FROM crm_customer_address WHERE company_id = 1 AND del_flag = '0'),
       (SELECT COUNT(*) FROM customer_address s
        LEFT JOIN crm_customer_address c ON c.id = s.id AND c.company_id = 1 AND c.del_flag = '0'
        WHERE s.del_flag = '0' AND c.id IS NULL)
UNION ALL
SELECT 'contract',
       (SELECT COUNT(*) FROM customer_contract WHERE del_flag = '0'),
       (SELECT COUNT(*) FROM crm_contract WHERE company_id = 1 AND del_flag = '0'),
       (SELECT COUNT(*) FROM customer_contract s
        LEFT JOIN crm_contract c ON c.id = s.id AND c.company_id = 1 AND c.del_flag = '0'
        WHERE s.del_flag = '0' AND c.id IS NULL)
UNION ALL
SELECT 'contract_item',
       (SELECT COUNT(*) FROM customer_contract_line WHERE del_flag = '0'),
       (SELECT COUNT(*) FROM crm_contract_item WHERE company_id = 1 AND del_flag = '0'),
       (SELECT COUNT(*) FROM customer_contract_line s
        LEFT JOIN crm_contract_item c ON c.id = s.id AND c.company_id = 1 AND c.del_flag = '0'
        WHERE s.del_flag = '0' AND c.id IS NULL);

-- 4.3 孤儿与唯一性
SELECT 'orphan_contact' AS check_item, COUNT(*) AS actual, 0 AS expected
FROM crm_customer_contact t
LEFT JOIN crm_customer c ON c.id = t.customer_id AND c.company_id = t.company_id AND c.del_flag = '0'
WHERE t.company_id = 1 AND t.del_flag = '0' AND c.id IS NULL
UNION ALL
SELECT 'orphan_address', COUNT(*), 0
FROM crm_customer_address t
LEFT JOIN crm_customer c ON c.id = t.customer_id AND c.company_id = t.company_id AND c.del_flag = '0'
WHERE t.company_id = 1 AND t.del_flag = '0' AND c.id IS NULL
UNION ALL
SELECT 'orphan_contract', COUNT(*), 0
FROM crm_contract t
LEFT JOIN crm_customer c ON c.id = t.customer_id AND c.company_id = t.company_id AND c.del_flag = '0'
WHERE t.company_id = 1 AND t.del_flag = '0' AND c.id IS NULL
UNION ALL
SELECT 'orphan_contract_item', COUNT(*), 0
FROM crm_contract_item i
LEFT JOIN crm_contract c ON c.id = i.contract_id AND c.company_id = i.company_id AND c.del_flag = '0'
WHERE i.company_id = 1 AND i.del_flag = '0' AND c.id IS NULL
UNION ALL
SELECT 'duplicate_primary_contact', COUNT(*), 0
FROM (
  SELECT customer_id FROM crm_customer_contact
  WHERE company_id = 1 AND del_flag = '0' AND contact_status = 'ACTIVE' AND is_primary = 1
  GROUP BY customer_id HAVING COUNT(*) > 1
) d
UNION ALL
SELECT 'duplicate_default_address', COUNT(*), 0
FROM (
  SELECT customer_id, address_type FROM crm_customer_address
  WHERE company_id = 1 AND del_flag = '0' AND address_status = 'ACTIVE' AND is_default = 1
  GROUP BY customer_id, address_type HAVING COUNT(*) > 1
) d;

-- 4.4 合同头金额 = 明细合计；迁移合同 original = current
SELECT 'contract_amount_mismatch' AS check_item, COUNT(*) AS actual, 0 AS expected
FROM crm_contract c
LEFT JOIN (
  SELECT contract_id, SUM(total_amount) AS total_amount
  FROM crm_contract_item
  WHERE company_id = 1 AND del_flag = '0'
  GROUP BY contract_id
) i ON i.contract_id = c.id
WHERE c.company_id = 1 AND c.del_flag = '0'
  AND (c.original_amount <> COALESCE(i.total_amount, 0)
       OR c.current_amount <> COALESCE(i.total_amount, 0));

-- 4.5 明细金额公式与税率换算、合同编号映射
SELECT 'item_formula_mismatch' AS check_item, COUNT(*) AS actual, 0 AS expected
FROM (
  SELECT x.*,
    ROUND(x.gross - x.base_r2, 2) AS exp_discount,
    CASE WHEN x.tax_included = 1 THEN x.base_r2
         ELSE x.base_r2 + ROUND(x.base_r2 * x.tax_rate, 2) END AS exp_total,
    CASE WHEN x.tax_included = 1 THEN ROUND(x.base_r2 / (1 + x.tax_rate), 2)
         ELSE x.base_r2 END AS exp_untaxed,
    CASE WHEN x.tax_included = 1 THEN ROUND(x.base_r2 - ROUND(x.base_r2 / (1 + x.tax_rate), 2), 2)
         ELSE ROUND(x.base_r2 * x.tax_rate, 2) END AS exp_tax
  FROM (
    SELECT i.id, i.discount_amount, i.untaxed_amount, i.tax_amount, i.total_amount,
           i.tax_rate, c.tax_included,
           (i.quantity * i.unit_price) AS gross,
           ROUND(i.quantity * i.unit_price * i.discount_rate, 2) AS base_r2
    FROM crm_contract_item i
    JOIN crm_contract c ON c.id = i.contract_id AND c.company_id = i.company_id AND c.del_flag = '0'
    WHERE i.company_id = 1 AND i.del_flag = '0'
  ) x
) y
WHERE y.discount_amount <> y.exp_discount
   OR y.untaxed_amount <> y.exp_untaxed
   OR y.tax_amount <> y.exp_tax
   OR y.total_amount <> y.exp_total;

SELECT 'tax_rate_or_external_no_mismatch' AS check_item, COUNT(*) AS actual, 0 AS expected
FROM crm_contract_item i
JOIN customer_contract_line l ON l.id = i.id AND l.del_flag = '0'
JOIN customer_contract c ON c.id = l.contract_id AND c.del_flag = '0'
JOIN crm_contract t ON t.id = c.id AND t.company_id = 1 AND t.del_flag = '0'
WHERE i.company_id = 1 AND i.del_flag = '0'
  AND (i.tax_rate <> CAST(ROUND(c.tax_rate / 100, 6) AS DECIMAL(9,6))
       OR NOT (t.contract_no COLLATE utf8mb4_general_ci <=> c.system_code)
       OR NOT (t.external_contract_no COLLATE utf8mb4_general_ci <=> c.contract_no));

-- 4.6 关键口径与超精度明细（期望：139 / 25 / 13 / 1 / 486 / 305）
SELECT 'nonzero_discount_rows' AS check_item, COUNT(*) AS actual, 139 AS expected
FROM crm_contract_item
WHERE company_id = 1 AND del_flag = '0' AND discount_amount <> 0
UNION ALL
SELECT 'overflow_items_gt_20_6', COUNT(*), 25
FROM crm_contract_item
WHERE company_id = 1 AND del_flag = '0' AND total_amount > 99999999999999.999999
UNION ALL
SELECT 'overflow_contracts_gt_20_6', COUNT(DISTINCT contract_id), 13
FROM crm_contract_item
WHERE company_id = 1 AND del_flag = '0' AND total_amount > 99999999999999.999999
UNION ALL
SELECT 'tax_included_full_row_ok', COUNT(*), 1
FROM crm_contract_item
WHERE id = 2012366907693981 AND company_id = 1 AND del_flag = '0'
  AND quantity = 99999999999.000000 AND unit_price = 200.000000
  AND tax_rate = 0.130000 AND discount_amount = 0.000000
  AND untaxed_amount = 17699115044070.800000
  AND tax_amount = 2300884955729.200000
  AND total_amount = 19999999999800.000000
UNION ALL
SELECT 'empty_contracts', COUNT(*), 486
FROM crm_contract c
WHERE c.company_id = 1 AND c.del_flag = '0'
  AND NOT EXISTS (SELECT 1 FROM crm_contract_item i WHERE i.contract_id = c.id AND i.del_flag = '0')
UNION ALL
SELECT 'empty_active_contracts', COUNT(*), 305
FROM crm_contract c
WHERE c.company_id = 1 AND c.del_flag = '0' AND c.contract_status = 'ACTIVE'
  AND NOT EXISTS (SELECT 1 FROM crm_contract_item i WHERE i.contract_id = c.id AND i.del_flag = '0')
UNION ALL
SELECT 'contract_owner_placeholder_rows', COUNT(*), 3832
FROM crm_contract
WHERE company_id = 1 AND del_flag = '0' AND owner_employee_id = @admin_user_id;

-- 4.7 源表未被修改（基线：78/79/77/3832/4886）
SELECT 'source_rows_untouched' AS check_item, COUNT(*) AS actual, 1 AS expected
FROM (
  SELECT (SELECT COUNT(*) FROM customer WHERE del_flag = '0') AS n1,
         (SELECT COUNT(*) FROM customer_contact WHERE del_flag = '0') AS n2,
         (SELECT COUNT(*) FROM customer_address WHERE del_flag = '0') AS n3,
         (SELECT COUNT(*) FROM customer_contract WHERE del_flag = '0') AS n4,
         (SELECT COUNT(*) FROM customer_contract_line WHERE del_flag = '0') AS n5
) s
WHERE s.n1 = 78 AND s.n2 = 79 AND s.n3 = 77 AND s.n4 = 3832 AND s.n5 = 4886;
