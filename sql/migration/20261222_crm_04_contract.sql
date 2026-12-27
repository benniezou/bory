-- ============================================================================
-- 20261222_crm_04_contract.sql
-- BORY CRM P1 DDL — CRM-04 销售合同管理（5 张表）
--   1) crm_contract              合同主档（主表）
--   2) crm_contract_item         合同明细（明细表）
--   3) crm_contract_change       合同变更主表（主表）
--   4) crm_contract_change_item  合同变更明细（明细表）
--   5) crm_contract_approval     合同/变更审批记录（审批历史表）
--
-- 口径依据：CRM-04 详细设计与 DDL 复核（含 §12 修订建议）+ CRM-09.3 字段与索引统一审计
--   - 主表公共字段含 version（默认 1）；明细表/审批记录不含 version
--   - 金额/数量/单价 DECIMAL(20,6)，税率/折扣率 DECIMAL(9,6)，汇率 DECIMAL(20,10)
--   - 合同文件统一走 BORY 文件管理（业务类型 CRM_CONTRACT），本模块不建文件存储表
--   - 幂等：CREATE TABLE IF NOT EXISTS
--
-- 口径裁定（相对早期文档）：
--   1) contract_code → contract_no（CRM-CT）；change_code → change_no VARCHAR(48)（CRM-CC）；
--      原 INT 变更序号改名 change_seq，保持 crm_contract.last_change_no 为最近变更序号。
--      crm_contract_change 同时保留 (contract_id, change_no)、(company_id, change_no) 唯一，
--      以及 (contract_id, change_seq) 唯一。
--   2) D01（报价版本允许拆分多份合同）：crm_contract.source_quote_version_id 仅建普通索引，
--      不建唯一索引。
--   3) version 为乐观锁版本；新增 contract_version 为合同业务版本号，合同变更应用后递增；
--      crm_contract_change 增加 contract_version_before / contract_version_after。
--   4) 金额字段统一：net_amount → untaxed_amount，line_total → total_amount；
--      currency_code 统一 VARCHAR(12)；exchange_rate 统一 DECIMAL(20,10)。
--   5) 采纳 CRM-04 §12 修订建议：crm_contract 增加 seller_name_snapshot、
--      customer_contact_name_snapshot、signed_contract_file_id、contract_version；
--      crm_contract_change 增加 old_currency_code、new_currency_code、applied_by；
--      crm_contract_change_item 增加变更前后折扣金额、未税金额、税额、交付日期
--      （old_/new_line_total 改名 old_/new_total_amount）；
--      crm_contract_approval 增加 approval_round。
--   6) 子表补齐 company_id；department_id → dept_id；公共审计字段统一。
--   7) crm_contract_status 枚举与 09.3 §七一致：
--      DRAFT/PENDING_APPROVAL/APPROVED/PENDING_SIGNATURE/ACTIVE/COMPLETED/TERMINATED/CANCELLED/EXPIRED。
--
-- 执行说明：先在隔离库验证；生产库 aerps 需按 BORY SQL 迁移流程授权执行并登记。
-- 回滚（确认无业务数据后手工执行）：
--   DROP TABLE IF EXISTS crm_contract_approval;
--   DROP TABLE IF EXISTS crm_contract_change_item;
--   DROP TABLE IF EXISTS crm_contract_change;
--   DROP TABLE IF EXISTS crm_contract_item;
--   DROP TABLE IF EXISTS crm_contract;
-- ============================================================================
SET NAMES utf8mb4;

-- ---------- 1) 合同主档 ----------
CREATE TABLE IF NOT EXISTS `crm_contract` (
  `id` BIGINT NOT NULL COMMENT '合同主键ID，Snowflake',
  `contract_no` VARCHAR(48) NOT NULL COMMENT '合同编号（CRM-CT，后端生成，前端只读）',
  `contract_name` VARCHAR(200) NOT NULL COMMENT '合同名称',

  `contract_type` VARCHAR(32) NOT NULL DEFAULT 'SALES'
    COMMENT '合同类型：SALES/OTHER',

  `company_id` BIGINT NOT NULL COMMENT 'CRM业务归属公司ID',
  `dept_id` BIGINT DEFAULT NULL COMMENT '负责部门ID',
  `owner_employee_id` BIGINT NOT NULL COMMENT '合同负责人ID',

  `customer_id` BIGINT NOT NULL COMMENT '客户ID（crm_customer.id）',
  `contact_id` BIGINT DEFAULT NULL COMMENT '客户联系人ID（crm_customer_contact.id）',

  `source_quote_id` BIGINT DEFAULT NULL COMMENT '来源报价单ID（crm_quote.id）',
  `source_quote_version_id` BIGINT DEFAULT NULL
    COMMENT '来源报价版本ID（crm_quote_version.id，D01 允许一版本转多合同，不建唯一索引）',

  `seller_name_snapshot` VARCHAR(200) DEFAULT NULL COMMENT '签约主体名称快照',
  `customer_name_snapshot` VARCHAR(200) NOT NULL COMMENT '客户名称快照',
  `customer_contact_name_snapshot` VARCHAR(100) DEFAULT NULL COMMENT '签约联系人快照',
  `customer_taxpayer_no_snapshot` VARCHAR(64) DEFAULT NULL COMMENT '客户税号快照',

  `currency_code` VARCHAR(12) NOT NULL COMMENT '合同币种代码',
  `exchange_rate` DECIMAL(20,10) DEFAULT NULL COMMENT '参考汇率快照',
  `tax_included` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否含税：0否，1是',

  `original_amount` DECIMAL(20,6) NOT NULL DEFAULT 0.000000 COMMENT '合同初始金额',
  `current_amount` DECIMAL(20,6) NOT NULL DEFAULT 0.000000 COMMENT '当前合同金额（变更应用后更新）',

  `contract_version` INT NOT NULL DEFAULT 1 COMMENT '合同业务版本号（变更应用后递增）',
  `signed_contract_file_id` BIGINT DEFAULT NULL COMMENT '正式合同文件ID（BORY 统一文件管理 sys_file.id）',

  `signed_date` DATE DEFAULT NULL COMMENT '合同签署日期',
  `effective_date` DATE DEFAULT NULL COMMENT '合同生效日期',
  `expiry_date` DATE DEFAULT NULL COMMENT '合同到期日期',
  `delivery_date` DATE DEFAULT NULL COMMENT '约定交付日期',

  `payment_terms` VARCHAR(2000) DEFAULT NULL COMMENT '付款条款',
  `delivery_terms` VARCHAR(2000) DEFAULT NULL COMMENT '交付条款',
  `warranty_terms` VARCHAR(2000) DEFAULT NULL COMMENT '保固条款',
  `other_terms` TEXT COMMENT '其他合同条款',

  `contract_status` VARCHAR(24) NOT NULL DEFAULT 'DRAFT'
    COMMENT '合同状态：DRAFT/PENDING_APPROVAL/APPROVED/PENDING_SIGNATURE/ACTIVE/COMPLETED/TERMINATED/CANCELLED/EXPIRED',

  `signed_at` DATETIME(3) DEFAULT NULL COMMENT '双方签署完成时间',
  `completed_at` DATETIME(3) DEFAULT NULL COMMENT '合同完成时间',
  `terminated_at` DATETIME(3) DEFAULT NULL COMMENT '合同终止时间',
  `termination_reason` VARCHAR(1000) DEFAULT NULL COMMENT '合同终止原因',

  `last_change_no` INT NOT NULL DEFAULT 0 COMMENT '最近变更序号（对应 crm_contract_change.change_seq）',

  `remarks` VARCHAR(1000) DEFAULT NULL COMMENT '合同备注',

  `create_by` BIGINT DEFAULT NULL COMMENT '创建人用户ID',
  `create_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新人用户ID',
  `update_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
    ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `del_flag` CHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志：0正常，2删除',
  `version` INT NOT NULL DEFAULT 1 COMMENT '乐观锁版本号',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_company_contract_no` (`company_id`, `contract_no`),
  KEY `idx_crm_contract_customer` (`company_id`, `customer_id`, `contract_status`, `del_flag`),
  KEY `idx_crm_contract_customer_time` (`customer_id`, `contract_status`, `create_time`),
  KEY `idx_crm_contract_owner` (`company_id`, `owner_employee_id`, `contract_status`),
  KEY `idx_crm_contract_dept` (`company_id`, `dept_id`, `contract_status`),
  KEY `idx_crm_contract_source_quote` (`source_quote_id`),
  KEY `idx_crm_contract_source_version` (`source_quote_version_id`),
  KEY `idx_crm_contract_expiry` (`contract_status`, `expiry_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='CRM销售合同主档';

-- ---------- 2) 合同明细 ----------
CREATE TABLE IF NOT EXISTS `crm_contract_item` (
  `id` BIGINT NOT NULL COMMENT '合同明细主键ID，Snowflake',
  `company_id` BIGINT NOT NULL COMMENT 'CRM业务归属公司ID（与合同主档一致）',
  `contract_id` BIGINT NOT NULL COMMENT '合同ID（crm_contract.id）',

  `line_no` INT NOT NULL COMMENT '合同明细行号',
  `source_quote_item_id` BIGINT DEFAULT NULL COMMENT '来源报价明细ID（crm_quote_item.id）',

  `product_id` BIGINT DEFAULT NULL COMMENT 'ERP产品ID',
  `product_code` VARCHAR(64) NOT NULL COMMENT '产品编码快照',
  `product_name` VARCHAR(200) NOT NULL COMMENT '产品名称快照',
  `specification` VARCHAR(500) DEFAULT NULL COMMENT '产品规格快照',
  `unit_code` VARCHAR(32) NOT NULL COMMENT '计量单位快照',

  `quantity` DECIMAL(20,6) NOT NULL COMMENT '合同数量',
  `unit_price` DECIMAL(20,6) NOT NULL COMMENT '合同单价',

  `discount_rate` DECIMAL(9,6) NOT NULL DEFAULT 1.000000 COMMENT '折扣系数',
  `discount_amount` DECIMAL(20,6) NOT NULL DEFAULT 0.000000 COMMENT '折扣金额',

  `tax_rate` DECIMAL(9,6) NOT NULL DEFAULT 0.000000 COMMENT '税率',

  `untaxed_amount` DECIMAL(20,6) NOT NULL DEFAULT 0.000000 COMMENT '不含税金额',
  `tax_amount` DECIMAL(20,6) NOT NULL DEFAULT 0.000000 COMMENT '税额',
  `total_amount` DECIMAL(20,6) NOT NULL DEFAULT 0.000000 COMMENT '明细含税总金额',

  `delivery_date` DATE DEFAULT NULL COMMENT '明细约定交付日期',
  `remarks` VARCHAR(500) DEFAULT NULL COMMENT '明细备注',

  `create_by` BIGINT DEFAULT NULL COMMENT '创建人用户ID',
  `create_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新人用户ID',
  `update_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
    ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `del_flag` CHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志：0正常，2删除',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_crm_contract_item_line` (`contract_id`, `line_no`),
  KEY `idx_crm_contract_item_product` (`product_id`),
  KEY `idx_crm_contract_item_quote` (`source_quote_item_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='CRM销售合同明细';

-- ---------- 3) 合同变更主表 ----------
CREATE TABLE IF NOT EXISTS `crm_contract_change` (
  `id` BIGINT NOT NULL COMMENT '合同变更主键ID，Snowflake',
  `company_id` BIGINT NOT NULL COMMENT 'CRM业务归属公司ID（与合同主档一致）',
  `change_no` VARCHAR(48) NOT NULL COMMENT '合同变更编号（CRM-CC，后端生成，前端只读）',

  `contract_id` BIGINT NOT NULL COMMENT '合同ID（crm_contract.id）',
  `change_seq` INT NOT NULL COMMENT '合同内变更序号（1 起递增，对应 crm_contract.last_change_no）',

  `change_type` VARCHAR(32) NOT NULL
    COMMENT '变更类型：AMOUNT/QUANTITY/PRICE/DELIVERY/PAYMENT/TERMS/OTHER',

  `change_title` VARCHAR(200) NOT NULL COMMENT '变更标题',
  `change_reason` VARCHAR(1000) NOT NULL COMMENT '变更原因',

  `contract_version_before` INT NOT NULL COMMENT '变更应用前合同业务版本号',
  `contract_version_after` INT DEFAULT NULL COMMENT '变更应用后合同业务版本号',

  `old_amount` DECIMAL(20,6) NOT NULL COMMENT '变更前合同金额',
  `new_amount` DECIMAL(20,6) NOT NULL COMMENT '变更后合同金额',

  `old_currency_code` VARCHAR(12) DEFAULT NULL COMMENT '变更前币种代码',
  `new_currency_code` VARCHAR(12) DEFAULT NULL COMMENT '变更后币种代码',

  `effective_date` DATE DEFAULT NULL COMMENT '变更生效日期',

  `change_status` VARCHAR(24) NOT NULL DEFAULT 'DRAFT'
    COMMENT '状态：DRAFT/PENDING_APPROVAL/APPROVED/REJECTED/APPLIED/CANCELLED',

  `submitted_at` DATETIME(3) DEFAULT NULL COMMENT '提交审批时间',
  `approved_at` DATETIME(3) DEFAULT NULL COMMENT '审批通过时间',
  `applied_by` BIGINT DEFAULT NULL COMMENT '变更应用人用户ID',
  `applied_at` DATETIME(3) DEFAULT NULL COMMENT '应用变更时间',

  `remarks` VARCHAR(1000) DEFAULT NULL COMMENT '备注',

  `create_by` BIGINT DEFAULT NULL COMMENT '创建人用户ID',
  `create_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新人用户ID',
  `update_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
    ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `del_flag` CHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志：0正常，2删除',
  `version` INT NOT NULL DEFAULT 1 COMMENT '乐观锁版本号',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_crm_contract_change_no` (`contract_id`, `change_no`),
  UNIQUE KEY `uk_company_change_no` (`company_id`, `change_no`),
  UNIQUE KEY `uk_crm_contract_change_seq` (`contract_id`, `change_seq`),
  KEY `idx_crm_contract_change_status` (`contract_id`, `change_status`),
  KEY `idx_crm_contract_change_effective` (`effective_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='CRM销售合同变更主表';

-- ---------- 4) 合同变更明细 ----------
CREATE TABLE IF NOT EXISTS `crm_contract_change_item` (
  `id` BIGINT NOT NULL COMMENT '合同变更明细主键ID，Snowflake',
  `company_id` BIGINT NOT NULL COMMENT 'CRM业务归属公司ID（与合同主档一致）',
  `change_id` BIGINT NOT NULL COMMENT '合同变更ID（crm_contract_change.id）',
  `contract_item_id` BIGINT DEFAULT NULL COMMENT '原合同明细ID（crm_contract_item.id，ADD 时为空）',

  `change_action` VARCHAR(16) NOT NULL
    COMMENT '变更操作：ADD/UPDATE/REMOVE',
  `line_no` INT NOT NULL COMMENT '变更明细行号',

  `old_product_id` BIGINT DEFAULT NULL COMMENT '变更前产品ID',
  `new_product_id` BIGINT DEFAULT NULL COMMENT '变更后产品ID',

  `old_product_code` VARCHAR(64) DEFAULT NULL COMMENT '变更前产品编码',
  `new_product_code` VARCHAR(64) DEFAULT NULL COMMENT '变更后产品编码',

  `old_product_name` VARCHAR(200) DEFAULT NULL COMMENT '变更前产品名称',
  `new_product_name` VARCHAR(200) DEFAULT NULL COMMENT '变更后产品名称',

  `old_specification` VARCHAR(500) DEFAULT NULL COMMENT '变更前规格',
  `new_specification` VARCHAR(500) DEFAULT NULL COMMENT '变更后规格',

  `old_unit_code` VARCHAR(32) DEFAULT NULL COMMENT '变更前单位',
  `new_unit_code` VARCHAR(32) DEFAULT NULL COMMENT '变更后单位',

  `old_quantity` DECIMAL(20,6) DEFAULT NULL COMMENT '变更前数量',
  `new_quantity` DECIMAL(20,6) DEFAULT NULL COMMENT '变更后数量',

  `old_unit_price` DECIMAL(20,6) DEFAULT NULL COMMENT '变更前单价',
  `new_unit_price` DECIMAL(20,6) DEFAULT NULL COMMENT '变更后单价',

  `old_discount_rate` DECIMAL(9,6) DEFAULT NULL COMMENT '变更前折扣系数',
  `new_discount_rate` DECIMAL(9,6) DEFAULT NULL COMMENT '变更后折扣系数',

  `old_discount_amount` DECIMAL(20,6) DEFAULT NULL COMMENT '变更前折扣金额',
  `new_discount_amount` DECIMAL(20,6) DEFAULT NULL COMMENT '变更后折扣金额',

  `old_tax_rate` DECIMAL(9,6) DEFAULT NULL COMMENT '变更前税率',
  `new_tax_rate` DECIMAL(9,6) DEFAULT NULL COMMENT '变更后税率',

  `old_untaxed_amount` DECIMAL(20,6) DEFAULT NULL COMMENT '变更前不含税金额',
  `new_untaxed_amount` DECIMAL(20,6) DEFAULT NULL COMMENT '变更后不含税金额',

  `old_tax_amount` DECIMAL(20,6) DEFAULT NULL COMMENT '变更前税额',
  `new_tax_amount` DECIMAL(20,6) DEFAULT NULL COMMENT '变更后税额',

  `old_total_amount` DECIMAL(20,6) DEFAULT NULL COMMENT '变更前明细含税总金额',
  `new_total_amount` DECIMAL(20,6) DEFAULT NULL COMMENT '变更后明细含税总金额',

  `old_delivery_date` DATE DEFAULT NULL COMMENT '变更前交付日期',
  `new_delivery_date` DATE DEFAULT NULL COMMENT '变更后交付日期',

  `remarks` VARCHAR(500) DEFAULT NULL COMMENT '变更说明',

  `create_by` BIGINT DEFAULT NULL COMMENT '创建人用户ID',
  `create_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新人用户ID',
  `update_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
    ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `del_flag` CHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志：0正常，2删除',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_crm_contract_change_item_line` (`change_id`, `line_no`),
  KEY `idx_crm_contract_change_item_contract_item` (`contract_item_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='CRM销售合同变更明细';

-- ---------- 5) 合同审批记录 ----------
CREATE TABLE IF NOT EXISTS `crm_contract_approval` (
  `id` BIGINT NOT NULL COMMENT '合同审批记录主键ID，Snowflake',
  `company_id` BIGINT NOT NULL COMMENT 'CRM业务归属公司ID（与合同主档一致）',

  `contract_id` BIGINT NOT NULL COMMENT '合同ID（crm_contract.id）',
  `change_id` BIGINT DEFAULT NULL COMMENT '合同变更ID（crm_contract_change.id），为空表示合同本身审批',

  `approval_round` INT NOT NULL DEFAULT 1 COMMENT '审批轮次',
  `approval_action` VARCHAR(24) NOT NULL
    COMMENT '操作：SUBMIT/APPROVE/REJECT/WITHDRAW',
  `approval_level` TINYINT NOT NULL DEFAULT 1 COMMENT '审批层级',

  `approver_employee_id` BIGINT DEFAULT NULL COMMENT '审批人员工ID',
  `approval_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '审批操作时间',

  `approval_comment` VARCHAR(1000) DEFAULT NULL COMMENT '审批意见',

  `create_by` BIGINT DEFAULT NULL COMMENT '操作人用户ID',
  `create_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新人用户ID',
  `update_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
    ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `del_flag` CHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志：0正常，2删除',

  PRIMARY KEY (`id`),
  KEY `idx_crm_contract_approval_contract` (`contract_id`, `approval_at`),
  KEY `idx_crm_contract_approval_change` (`change_id`, `approval_at`),
  KEY `idx_crm_contract_approval_employee` (`approver_employee_id`, `approval_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='CRM销售合同审批记录';
