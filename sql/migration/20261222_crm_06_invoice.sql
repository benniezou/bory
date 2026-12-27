-- ============================================================================
-- 20261222_crm_06_invoice.sql
-- BORY CRM P1 DDL — CRM-06 销售发票管理（5 张表）
--   1) crm_invoice_application      销售开票申请（主表）
--   2) crm_invoice_application_item 开票申请明细（明细表）
--   3) crm_invoice_approval         开票审批记录（审批历史表）
--   4) crm_invoice_sync             ERP 发票同步记录（同步表）
--   5) crm_invoice_relation_sync    ERP 发票业务关联同步（同步表）
--
-- 口径依据：CRM-06 详细设计与 DDL 复核 + CRM-09.2 跨模块关系审计 + CRM-09.3 统一审计
--   - ERP 财务是正式发票开具、号码、红冲、作废及财务处理的权威来源，CRM 只做申请与同步查询
--   - 客户开票资料在申请中保存快照；敏感银行账号信息由接口权限控制查看
--   - 幂等：CREATE TABLE IF NOT EXISTS
--
-- 口径裁定（相对早期文档）：
--   1) application_code → application_no（CRM-IA）；net_amount → untaxed_amount；
--      currency_code 统一 VARCHAR(12)；原 ERP 发票 ID 统一 VARCHAR(128)。
--   2) application_status 按 09.3 §七收敛为 DRAFT/SUBMITTED/APPROVED/REJECTED/CANCELLED；
--      原 PENDING_APPROVAL 对应 SUBMITTED，原 SUBMITTED_TO_ERP 由 erp_submitted_at 表达，
--      原 PARTIALLY_INVOICED/INVOICED 由 crm_invoice_sync 汇总表达（CRM 申请状态与 ERP 开票状态分离）。
--   3) crm_invoice_sync 保留独立 ERP 发票状态 invoice_status（ISSUED/RED_ISSUED/VOIDED/CANCELLED）
--      及 sync_status（PENDING/SUCCESS/FAILED），不得与 application_status 混用。
--   4) ERP 同步表按 09.3 §二.3 统一：source_system、source_company_id、
--      erp_document_id VARCHAR(128)、sync_status、last_sync_time、source_updated_at，
--      唯一键 uk_source_document (source_system, source_company_id, erp_document_id)；
--      原 synced_at、全局 erp_invoice_id / erp_relation_id 唯一键作废；
--      erp_invoice_code / erp_invoice_id / erp_relation_id 映射为 erp_document_code / erp_document_id。
--   5) 按 CRM-09.2 补齐：crm_invoice_sync 增加 red_erp_invoice_id VARCHAR(128)；
--      crm_invoice_relation_sync 字段扩展为 invoice_sync_id、erp_invoice_id、erp_invoice_item_id、
--      erp_receivable_id、erp_receivable_item_id、contract_id、receivable_plan_id、
--      relation_amount、currency_code，plan_id → receivable_plan_id。
--   6) 子表补齐 company_id、公共审计字段（明细/审批记录不含 version）；version 默认 1。
--
-- 执行说明：先在隔离库验证；生产库 aerps 需按 BORY SQL 迁移流程授权执行并登记。
-- 回滚（确认无业务数据后手工执行）：
--   DROP TABLE IF EXISTS crm_invoice_relation_sync;
--   DROP TABLE IF EXISTS crm_invoice_sync;
--   DROP TABLE IF EXISTS crm_invoice_approval;
--   DROP TABLE IF EXISTS crm_invoice_application_item;
--   DROP TABLE IF EXISTS crm_invoice_application;
-- ============================================================================
SET NAMES utf8mb4;

-- ---------- 1) 销售开票申请 ----------
CREATE TABLE IF NOT EXISTS `crm_invoice_application` (
  `id` BIGINT NOT NULL COMMENT '开票申请ID，Snowflake',
  `application_no` VARCHAR(48) NOT NULL COMMENT '开票申请编号（CRM-IA，后端生成，前端只读）',

  `company_id` BIGINT NOT NULL COMMENT 'CRM业务归属公司ID',
  `customer_id` BIGINT NOT NULL COMMENT '客户ID（crm_customer.id）',
  `contract_id` BIGINT NOT NULL COMMENT '合同ID（crm_contract.id）',

  `application_type` VARCHAR(24) NOT NULL DEFAULT 'NORMAL'
    COMMENT '申请类型：NORMAL/RED/OTHER',

  `original_invoice_id` BIGINT DEFAULT NULL COMMENT '红字申请对应原发票ID（crm_invoice_sync.id）',

  `customer_name_snapshot` VARCHAR(200) NOT NULL COMMENT '开票客户名称快照',
  `taxpayer_no_snapshot` VARCHAR(64) DEFAULT NULL COMMENT '纳税人识别号快照',
  `invoice_address_snapshot` VARCHAR(500) DEFAULT NULL COMMENT '开票地址快照',
  `invoice_phone_snapshot` VARCHAR(64) DEFAULT NULL COMMENT '开票电话快照',
  `bank_name_snapshot` VARCHAR(200) DEFAULT NULL COMMENT '开户银行快照',
  `bank_account_snapshot` VARCHAR(100) DEFAULT NULL COMMENT '银行账号快照（敏感，限制查看权限）',

  `invoice_type` VARCHAR(32) NOT NULL COMMENT '发票类型字典编码',
  `invoice_title_type` VARCHAR(24) DEFAULT NULL COMMENT '抬头类型：COMPANY/PERSON',

  `currency_code` VARCHAR(12) NOT NULL COMMENT '币种代码',
  `tax_included` TINYINT(1) NOT NULL DEFAULT 1 COMMENT '是否含税：0否，1是',

  `untaxed_amount` DECIMAL(20,6) NOT NULL DEFAULT 0.000000 COMMENT '不含税金额',
  `tax_amount` DECIMAL(20,6) NOT NULL DEFAULT 0.000000 COMMENT '税额',
  `total_amount` DECIMAL(20,6) NOT NULL DEFAULT 0.000000 COMMENT '含税金额',

  `application_reason` VARCHAR(1000) DEFAULT NULL COMMENT '开票原因',

  `application_status` VARCHAR(24) NOT NULL DEFAULT 'DRAFT'
    COMMENT '申请状态：DRAFT/SUBMITTED/APPROVED/REJECTED/CANCELLED',

  `submitted_at` DATETIME(3) DEFAULT NULL COMMENT '提交审批时间',
  `erp_submitted_at` DATETIME(3) DEFAULT NULL COMMENT '提交ERP时间',

  `remarks` VARCHAR(1000) DEFAULT NULL COMMENT '备注',

  `create_by` BIGINT DEFAULT NULL COMMENT '创建人用户ID',
  `create_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新人用户ID',
  `update_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
    ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `del_flag` CHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志：0正常，2删除',
  `version` INT NOT NULL DEFAULT 1 COMMENT '乐观锁版本号',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_company_application_no` (`company_id`, `application_no`),
  KEY `idx_crm_invoice_application_customer` (`company_id`, `customer_id`, `application_status`),
  KEY `idx_crm_invoice_application_contract` (`contract_id`, `application_status`),
  KEY `idx_crm_invoice_application_original` (`original_invoice_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='CRM销售开票申请';

-- ---------- 2) 开票申请明细 ----------
CREATE TABLE IF NOT EXISTS `crm_invoice_application_item` (
  `id` BIGINT NOT NULL COMMENT '开票明细ID，Snowflake',
  `company_id` BIGINT NOT NULL COMMENT 'CRM业务归属公司ID（与申请主表一致）',
  `application_id` BIGINT NOT NULL COMMENT '开票申请ID（crm_invoice_application.id）',

  `line_no` INT NOT NULL COMMENT '明细行号',

  `product_id` BIGINT DEFAULT NULL COMMENT 'ERP产品ID',
  `product_code` VARCHAR(64) DEFAULT NULL COMMENT '产品编码快照',
  `product_name` VARCHAR(200) NOT NULL COMMENT '商品名称快照',
  `specification` VARCHAR(500) DEFAULT NULL COMMENT '规格型号快照',
  `unit_code` VARCHAR(32) DEFAULT NULL COMMENT '单位快照',

  `quantity` DECIMAL(20,6) DEFAULT NULL COMMENT '数量',
  `unit_price` DECIMAL(20,6) DEFAULT NULL COMMENT '单价',

  `untaxed_amount` DECIMAL(20,6) NOT NULL COMMENT '不含税金额',
  `tax_rate` DECIMAL(9,6) NOT NULL COMMENT '税率',
  `tax_amount` DECIMAL(20,6) NOT NULL COMMENT '税额',
  `total_amount` DECIMAL(20,6) NOT NULL COMMENT '含税金额',

  `invoice_item_category` VARCHAR(64) DEFAULT NULL COMMENT '税务商品分类编码',
  `remarks` VARCHAR(500) DEFAULT NULL COMMENT '备注',

  `create_by` BIGINT DEFAULT NULL COMMENT '创建人用户ID',
  `create_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新人用户ID',
  `update_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
    ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `del_flag` CHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志：0正常，2删除',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_crm_invoice_application_item_line` (`application_id`, `line_no`),
  KEY `idx_crm_invoice_application_item_product` (`product_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='CRM销售开票申请明细';

-- ---------- 3) 开票审批记录 ----------
CREATE TABLE IF NOT EXISTS `crm_invoice_approval` (
  `id` BIGINT NOT NULL COMMENT '开票审批记录ID，Snowflake',
  `company_id` BIGINT NOT NULL COMMENT 'CRM业务归属公司ID（与申请主表一致）',
  `application_id` BIGINT NOT NULL COMMENT '开票申请ID（crm_invoice_application.id）',

  `approval_round` INT NOT NULL DEFAULT 1 COMMENT '审批轮次',
  `approval_level` TINYINT NOT NULL DEFAULT 1 COMMENT '审批层级',

  `approval_action` VARCHAR(24) NOT NULL
    COMMENT '操作：SUBMIT/APPROVE/REJECT/WITHDRAW',

  `approver_employee_id` BIGINT DEFAULT NULL COMMENT '审批人员工ID',

  `approval_comment` VARCHAR(1000) DEFAULT NULL COMMENT '审批意见',
  `approval_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '审批操作时间',

  `create_by` BIGINT DEFAULT NULL COMMENT '操作人用户ID',
  `create_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新人用户ID',
  `update_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
    ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `del_flag` CHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志：0正常，2删除',

  PRIMARY KEY (`id`),
  KEY `idx_crm_invoice_approval_application` (`application_id`, `approval_round`, `approval_at`),
  KEY `idx_crm_invoice_approval_employee` (`approver_employee_id`, `approval_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='CRM销售开票审批记录';

-- ---------- 4) ERP 发票同步记录 ----------
CREATE TABLE IF NOT EXISTS `crm_invoice_sync` (
  `id` BIGINT NOT NULL COMMENT '发票同步记录ID，Snowflake',

  `source_system` VARCHAR(32) NOT NULL COMMENT 'ERP来源系统标识',
  `source_company_id` BIGINT NOT NULL COMMENT 'ERP来源公司ID',
  `erp_document_id` VARCHAR(128) NOT NULL COMMENT 'ERP发票ID',
  `erp_document_code` VARCHAR(64) NOT NULL COMMENT 'ERP发票单据编号',

  `invoice_number` VARCHAR(100) DEFAULT NULL COMMENT '正式发票号码',
  `invoice_code` VARCHAR(100) DEFAULT NULL COMMENT '正式发票代码',

  `company_id` BIGINT NOT NULL COMMENT 'CRM业务归属公司ID',
  `customer_id` BIGINT NOT NULL COMMENT '客户ID（crm_customer.id）',
  `contract_id` BIGINT DEFAULT NULL COMMENT 'CRM合同ID（crm_contract.id）',
  `application_id` BIGINT DEFAULT NULL COMMENT 'CRM开票申请ID（crm_invoice_application.id）',

  `original_erp_invoice_id` VARCHAR(128) DEFAULT NULL COMMENT '原发票ERP ID（红字发票关联原发票）',
  `red_erp_invoice_id` VARCHAR(128) DEFAULT NULL COMMENT '红字发票ERP ID（原发票关联红字发票）',

  `invoice_type` VARCHAR(32) NOT NULL COMMENT '发票类型字典编码',
  `invoice_direction` VARCHAR(16) NOT NULL DEFAULT 'NORMAL'
    COMMENT '方向：NORMAL/RED',

  `customer_name_snapshot` VARCHAR(200) NOT NULL COMMENT '客户名称快照',
  `taxpayer_no_snapshot` VARCHAR(64) DEFAULT NULL COMMENT '客户税号快照',

  `currency_code` VARCHAR(12) NOT NULL COMMENT '币种代码',

  `untaxed_amount` DECIMAL(20,6) NOT NULL COMMENT '不含税金额',
  `tax_amount` DECIMAL(20,6) NOT NULL COMMENT '税额',
  `total_amount` DECIMAL(20,6) NOT NULL COMMENT '含税金额',

  `invoice_date` DATE DEFAULT NULL COMMENT '开票日期',
  `invoice_status` VARCHAR(24) NOT NULL
    COMMENT 'ERP实际发票状态：ISSUED/RED_ISSUED/VOIDED/CANCELLED',

  `red_reason` VARCHAR(1000) DEFAULT NULL COMMENT '红冲原因',
  `erp_status` VARCHAR(32) DEFAULT NULL COMMENT 'ERP单据状态',

  `sync_status` VARCHAR(24) NOT NULL DEFAULT 'PENDING'
    COMMENT '同步状态：PENDING/SUCCESS/FAILED',
  `last_sync_time` DATETIME(3) DEFAULT NULL COMMENT '最近同步时间',
  `source_updated_at` DATETIME(3) DEFAULT NULL COMMENT 'ERP源数据更新时间',

  `create_by` BIGINT DEFAULT NULL COMMENT '创建人用户ID（同步任务写入为空）',
  `create_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新人用户ID（同步任务写入为空）',
  `update_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
    ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `del_flag` CHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志：0正常，2删除',
  `version` INT NOT NULL DEFAULT 1 COMMENT '乐观锁版本号',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_source_document` (`source_system`, `source_company_id`, `erp_document_id`),
  KEY `idx_crm_invoice_sync_customer` (`company_id`, `customer_id`, `invoice_date`),
  KEY `idx_crm_invoice_sync_contract` (`contract_id`),
  KEY `idx_crm_invoice_sync_application` (`application_id`),
  KEY `idx_crm_invoice_sync_number` (`invoice_number`),
  KEY `idx_crm_invoice_sync_original` (`original_erp_invoice_id`),
  KEY `idx_crm_invoice_sync_red` (`red_erp_invoice_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='CRM ERP发票同步记录';

-- ---------- 5) ERP 发票业务关联同步 ----------
CREATE TABLE IF NOT EXISTS `crm_invoice_relation_sync` (
  `id` BIGINT NOT NULL COMMENT '发票关联同步ID，Snowflake',

  `source_system` VARCHAR(32) NOT NULL COMMENT 'ERP来源系统标识',
  `source_company_id` BIGINT NOT NULL COMMENT 'ERP来源公司ID',
  `erp_document_id` VARCHAR(128) NOT NULL COMMENT 'ERP发票业务关联ID',

  `invoice_sync_id` BIGINT DEFAULT NULL COMMENT 'CRM发票同步记录ID（crm_invoice_sync.id）',
  `erp_invoice_id` VARCHAR(128) NOT NULL COMMENT 'ERP发票ID',
  `erp_invoice_item_id` VARCHAR(128) DEFAULT NULL COMMENT 'ERP发票明细ID（如有）',

  `erp_receivable_id` VARCHAR(128) DEFAULT NULL COMMENT 'ERP应收单ID',
  `erp_receivable_item_id` VARCHAR(128) DEFAULT NULL COMMENT 'ERP应收单明细ID（如有）',

  `contract_id` BIGINT DEFAULT NULL COMMENT 'CRM合同ID（crm_contract.id）',
  `receivable_plan_id` BIGINT DEFAULT NULL COMMENT 'CRM应收计划ID（crm_receivable_plan.id）',

  `company_id` BIGINT NOT NULL COMMENT 'CRM业务归属公司ID',
  `customer_id` BIGINT NOT NULL COMMENT '客户ID（crm_customer.id）',

  `currency_code` VARCHAR(12) NOT NULL COMMENT '币种代码',
  `relation_amount` DECIMAL(20,6) NOT NULL COMMENT '关联金额',

  `sync_status` VARCHAR(24) NOT NULL DEFAULT 'PENDING'
    COMMENT '同步状态：PENDING/SUCCESS/FAILED',
  `last_sync_time` DATETIME(3) DEFAULT NULL COMMENT '最近同步时间',
  `source_updated_at` DATETIME(3) DEFAULT NULL COMMENT 'ERP源数据更新时间',

  `create_by` BIGINT DEFAULT NULL COMMENT '创建人用户ID（同步任务写入为空）',
  `create_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新人用户ID（同步任务写入为空）',
  `update_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
    ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `del_flag` CHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志：0正常，2删除',
  `version` INT NOT NULL DEFAULT 1 COMMENT '乐观锁版本号',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_source_document` (`source_system`, `source_company_id`, `erp_document_id`),
  KEY `idx_crm_invoice_relation_invoice` (`erp_invoice_id`),
  KEY `idx_crm_invoice_relation_invoice_sync` (`invoice_sync_id`),
  KEY `idx_crm_invoice_relation_receivable` (`erp_receivable_id`),
  KEY `idx_crm_invoice_relation_contract` (`contract_id`),
  KEY `idx_crm_invoice_relation_plan` (`receivable_plan_id`),
  KEY `idx_crm_invoice_relation_customer` (`company_id`, `customer_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='CRM ERP发票业务关联同步表';
