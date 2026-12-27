-- ============================================================================
-- 20261222_crm_05_receivable.sql
-- BORY CRM P1 DDL — CRM-05 应收与回款管理（7 张表）
--   1) crm_receivable_plan            合同应收计划（主表）
--   2) crm_receivable_plan_adjustment 应收计划调整历史（主表，D02）
--   3) crm_payment_record             客户付款申报（主表）
--   4) crm_collection_followup        应收催收跟进（主表）
--   5) crm_receivable_sync            ERP 应收同步快照（同步表）
--   6) crm_receipt_sync               ERP 到账同步快照（同步表）
--   7) crm_receipt_allocation_sync    ERP 到账与应收分配同步（同步表）
--
-- 口径依据：CRM-05 详细设计与 DDL 复核 + CRM-09.2 跨模块关系审计 + CRM-09.3 统一审计
--   - 主表公共字段含 version（默认 1）；同步表同样使用主表公共字段 + 同步扩展字段
--   - 金额/数量/单价 DECIMAL(20,6)，税率/比例 DECIMAL(9,6)，汇率 DECIMAL(20,10)
--   - ERP 权威：CRM 只展示同步后的应收/到账/核销，不执行财务核销，不允许修改同步金额
--   - 幂等：CREATE TABLE IF NOT EXISTS
--
-- 口径裁定（相对早期文档）：
--   1) 编号改名：plan_code → plan_no（CRM-RP）、payment_code → payment_no（CRM-PY）、
--      followup_code → followup_no（CRM-CF）；唯一索引均覆盖 (company_id, 编号)。
--      crm_receivable_plan_adjustment.adjustment_no 前缀 09.3 未列出，由 P2 数据字典确认。
--   2) 引用改名：plan_id → receivable_plan_id；erp_receivable_id / erp_receipt_id
--      统一 VARCHAR(128)（09.3 ERP 原始 ID 规范）；currency_code 统一 VARCHAR(12)。
--   3) 状态按 09.3 §七收敛：
--      - plan_status：DRAFT/ACTIVE/COMPLETED/CANCELLED（原 PENDING/SUPERSEDED 不再使用，
--        调整留痕由 crm_receivable_plan_adjustment 承担）。
--      - payment_status：DRAFT/SUBMITTED/CONFIRMED/REJECTED/CANCELLED（原 6 态收敛）；
--        默认 DRAFT，submitted_by / submitted_at 改为可空（草稿阶段尚未提交）。
--      - followup_status 保持 PENDING/COMPLETED/CANCELLED。
--   4) 采纳 D02（09.3 §六）：新增 crm_receivable_plan_adjustment，字段按 09.3 建议结构，
--      并补齐主表公共字段（create_by/create_time/update_by/update_time/del_flag/version）。
--   5) 应收计划分期唯一约束收紧为 UNIQUE(contract_id, installment_no)（不含 del_flag；
--      计划不可物理删除，期次不复用）。
--   6) ERP 同步表按 09.3 §二.3 统一：新增 source_system、source_company_id、
--      erp_document_id VARCHAR(128)、sync_status(PENDING/SUCCESS/FAILED，默认 PENDING)、
--      last_sync_time、source_updated_at，唯一键改为 uk_source_document
--      (source_system, source_company_id, erp_document_id)；原 synced_at / erp_*_id BIGINT /
--      全局 erp 唯一键作废；erp_receivable_code / erp_receipt_code 改名 erp_document_code。
--      crm_receipt_allocation_sync 的 receipt_id / receivable_id 改名 receipt_sync_id /
--      receivable_sync_id，并按 09.2 增加 erp_receipt_item_id、erp_receivable_item_id。
--   7) crm_collection_followup 增加 erp_receivable_id VARCHAR(128)，区分 CRM 应收计划
--      （receivable_plan_id）与 ERP 应收单（解决 09.5 “应收ID”歧义）。
--   8) 公共审计字段统一为 create_by/create_time/update_by/update_time；version 默认 1。
--
-- 执行说明：先在隔离库验证；生产库 aerps 需按 BORY SQL 迁移流程授权执行并登记。
-- 回滚（确认无业务数据后手工执行）：
--   DROP TABLE IF EXISTS crm_receipt_allocation_sync;
--   DROP TABLE IF EXISTS crm_receipt_sync;
--   DROP TABLE IF EXISTS crm_receivable_sync;
--   DROP TABLE IF EXISTS crm_collection_followup;
--   DROP TABLE IF EXISTS crm_payment_record;
--   DROP TABLE IF EXISTS crm_receivable_plan_adjustment;
--   DROP TABLE IF EXISTS crm_receivable_plan;
-- ============================================================================
SET NAMES utf8mb4;

-- ---------- 1) 合同应收计划 ----------
CREATE TABLE IF NOT EXISTS `crm_receivable_plan` (
  `id` BIGINT NOT NULL COMMENT '应收计划ID，Snowflake',
  `plan_no` VARCHAR(48) NOT NULL COMMENT '应收计划编号（CRM-RP，后端生成，前端只读）',

  `company_id` BIGINT NOT NULL COMMENT 'CRM业务归属公司ID',
  `customer_id` BIGINT NOT NULL COMMENT '客户ID（crm_customer.id）',
  `contract_id` BIGINT NOT NULL COMMENT '合同ID（crm_contract.id）',
  `contract_change_id` BIGINT DEFAULT NULL COMMENT '来源合同变更ID（crm_contract_change.id）',

  `installment_no` INT NOT NULL COMMENT '分期期次（合同内从 1 递增，不复用）',
  `installment_name` VARCHAR(100) NOT NULL COMMENT '分期名称',
  `payment_condition` VARCHAR(500) DEFAULT NULL COMMENT '付款条件',

  `plan_ratio` DECIMAL(9,6) DEFAULT NULL COMMENT '计划付款比例',
  `currency_code` VARCHAR(12) NOT NULL COMMENT '币种代码',
  `plan_amount` DECIMAL(20,6) NOT NULL COMMENT '计划应收金额',

  `plan_date` DATE NOT NULL COMMENT '计划应收日期',

  `plan_status` VARCHAR(24) NOT NULL DEFAULT 'DRAFT'
    COMMENT '计划状态：DRAFT/ACTIVE/COMPLETED/CANCELLED',

  `erp_receivable_id` VARCHAR(128) DEFAULT NULL COMMENT '已生成 ERP 应收单ID（未同步为空）',
  `erp_receivable_code` VARCHAR(64) DEFAULT NULL COMMENT '已生成 ERP 应收单编号',

  `remarks` VARCHAR(1000) DEFAULT NULL COMMENT '备注',

  `create_by` BIGINT DEFAULT NULL COMMENT '创建人用户ID',
  `create_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新人用户ID',
  `update_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
    ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `del_flag` CHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志：0正常，2删除',
  `version` INT NOT NULL DEFAULT 1 COMMENT '乐观锁版本号',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_company_plan_no` (`company_id`, `plan_no`),
  UNIQUE KEY `uk_crm_receivable_plan_installment` (`contract_id`, `installment_no`),
  KEY `idx_crm_receivable_plan_customer` (`company_id`, `customer_id`, `plan_status`, `plan_date`),
  KEY `idx_crm_receivable_plan_contract` (`contract_id`, `plan_status`),
  KEY `idx_crm_receivable_plan_date` (`plan_status`, `plan_date`),
  KEY `idx_crm_receivable_plan_erp` (`erp_receivable_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='CRM合同应收计划';

-- ---------- 2) 应收计划调整历史（D02） ----------
CREATE TABLE IF NOT EXISTS `crm_receivable_plan_adjustment` (
  `id` BIGINT NOT NULL COMMENT '应收计划调整主键ID，Snowflake',
  `adjustment_no` VARCHAR(48) NOT NULL COMMENT '调整编号（后端生成，前端只读，不可回收）',

  `company_id` BIGINT NOT NULL COMMENT 'CRM业务归属公司ID',
  `receivable_plan_id` BIGINT NOT NULL COMMENT '应收计划ID（crm_receivable_plan.id）',
  `contract_id` BIGINT NOT NULL COMMENT '合同ID（crm_contract.id）',
  `contract_change_id` BIGINT DEFAULT NULL COMMENT '来源合同变更ID（crm_contract_change.id）',

  `before_amount` DECIMAL(20,6) NOT NULL COMMENT '调整前计划金额',
  `after_amount` DECIMAL(20,6) NOT NULL COMMENT '调整后计划金额',
  `before_date` DATE NOT NULL COMMENT '调整前计划应收日期',
  `after_date` DATE NOT NULL COMMENT '调整后计划应收日期',

  `adjust_reason` VARCHAR(1000) NOT NULL COMMENT '调整原因',

  `adjust_status` VARCHAR(24) NOT NULL DEFAULT 'DRAFT'
    COMMENT '调整状态：DRAFT/PENDING_APPROVAL/APPROVED/REJECTED/APPLIED/CANCELLED',

  `approved_by` BIGINT DEFAULT NULL COMMENT '审核人用户ID',
  `approved_at` DATETIME(3) DEFAULT NULL COMMENT '审核时间',
  `applied_by` BIGINT DEFAULT NULL COMMENT '应用人用户ID',
  `applied_at` DATETIME(3) DEFAULT NULL COMMENT '应用时间',

  `create_by` BIGINT DEFAULT NULL COMMENT '创建人用户ID',
  `create_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新人用户ID',
  `update_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
    ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `del_flag` CHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志：0正常，2删除',
  `version` INT NOT NULL DEFAULT 1 COMMENT '乐观锁版本号',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_company_adjustment_no` (`company_id`, `adjustment_no`),
  KEY `idx_crm_plan_adjustment_plan_time` (`receivable_plan_id`, `create_time`),
  KEY `idx_crm_plan_adjustment_contract` (`contract_id`),
  KEY `idx_crm_plan_adjustment_change` (`contract_change_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='CRM应收计划调整历史';

-- ---------- 3) 客户付款申报 ----------
CREATE TABLE IF NOT EXISTS `crm_payment_record` (
  `id` BIGINT NOT NULL COMMENT '付款申报ID，Snowflake',
  `payment_no` VARCHAR(48) NOT NULL COMMENT '付款申报编号（CRM-PY，后端生成，前端只读）',

  `company_id` BIGINT NOT NULL COMMENT 'CRM业务归属公司ID',
  `customer_id` BIGINT NOT NULL COMMENT '客户ID（crm_customer.id）',
  `contract_id` BIGINT NOT NULL COMMENT '合同ID（crm_contract.id）',
  `receivable_plan_id` BIGINT DEFAULT NULL COMMENT '应收计划ID（crm_receivable_plan.id）',

  `payment_date` DATE NOT NULL COMMENT '客户申报付款日期',
  `payment_amount` DECIMAL(20,6) NOT NULL COMMENT '客户申报付款金额',
  `currency_code` VARCHAR(12) NOT NULL COMMENT '付款币种代码',

  `payer_name` VARCHAR(200) DEFAULT NULL COMMENT '付款方名称',
  `payment_reference` VARCHAR(100) DEFAULT NULL COMMENT '付款参考号',
  `payment_method` VARCHAR(32) DEFAULT NULL COMMENT '客户申报付款方式字典编码',

  `payment_status` VARCHAR(24) NOT NULL DEFAULT 'DRAFT'
    COMMENT '申报状态：DRAFT/SUBMITTED/CONFIRMED/REJECTED/CANCELLED',

  `erp_receipt_id` VARCHAR(128) DEFAULT NULL COMMENT '关联ERP到账记录ID（核实后回填）',
  `verification_remark` VARCHAR(1000) DEFAULT NULL COMMENT '财务核实说明',

  `submitted_by` BIGINT DEFAULT NULL COMMENT '申报人用户ID',
  `submitted_at` DATETIME(3) DEFAULT NULL COMMENT '申报时间',

  `verified_by` BIGINT DEFAULT NULL COMMENT '核实人用户ID',
  `verified_at` DATETIME(3) DEFAULT NULL COMMENT '核实时间',

  `remarks` VARCHAR(1000) DEFAULT NULL COMMENT '备注',

  `create_by` BIGINT DEFAULT NULL COMMENT '创建人用户ID',
  `create_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新人用户ID',
  `update_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
    ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `del_flag` CHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志：0正常，2删除',
  `version` INT NOT NULL DEFAULT 1 COMMENT '乐观锁版本号',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_company_payment_no` (`company_id`, `payment_no`),
  KEY `idx_crm_payment_record_customer` (`company_id`, `customer_id`, `payment_date`),
  KEY `idx_crm_payment_record_contract` (`contract_id`, `payment_status`),
  KEY `idx_crm_payment_record_plan` (`receivable_plan_id`, `payment_status`),
  KEY `idx_crm_payment_record_erp` (`erp_receipt_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='CRM客户付款申报记录';

-- ---------- 4) 应收催收跟进 ----------
CREATE TABLE IF NOT EXISTS `crm_collection_followup` (
  `id` BIGINT NOT NULL COMMENT '催收跟进ID，Snowflake',
  `followup_no` VARCHAR(48) NOT NULL COMMENT '催收跟进编号（CRM-CF，后端生成，前端只读）',

  `company_id` BIGINT NOT NULL COMMENT 'CRM业务归属公司ID',
  `customer_id` BIGINT NOT NULL COMMENT '客户ID（crm_customer.id）',
  `contract_id` BIGINT NOT NULL COMMENT '合同ID（crm_contract.id）',
  `receivable_plan_id` BIGINT DEFAULT NULL COMMENT 'CRM应收计划ID（crm_receivable_plan.id）',
  `erp_receivable_id` VARCHAR(128) DEFAULT NULL COMMENT 'ERP应收单ID（同步后的正式应收）',

  `owner_employee_id` BIGINT NOT NULL COMMENT '跟进负责人ID',

  `followup_type` VARCHAR(24) NOT NULL
    COMMENT '跟进方式：PHONE/EMAIL/VISIT/ONLINE/OTHER',

  `followup_at` DATETIME(3) NOT NULL COMMENT '跟进时间',
  `contact_person` VARCHAR(100) DEFAULT NULL COMMENT '客户联系人',

  `followup_result` VARCHAR(2000) NOT NULL COMMENT '跟进结果',
  `next_followup_at` DATETIME(3) DEFAULT NULL COMMENT '下次跟进时间',

  `followup_status` VARCHAR(24) NOT NULL DEFAULT 'COMPLETED'
    COMMENT '状态：PENDING/COMPLETED/CANCELLED',

  `remarks` VARCHAR(1000) DEFAULT NULL COMMENT '备注',

  `create_by` BIGINT DEFAULT NULL COMMENT '创建人用户ID',
  `create_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新人用户ID',
  `update_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
    ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `del_flag` CHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志：0正常，2删除',
  `version` INT NOT NULL DEFAULT 1 COMMENT '乐观锁版本号',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_company_followup_no` (`company_id`, `followup_no`),
  KEY `idx_crm_collection_followup_customer` (`company_id`, `customer_id`, `followup_at`),
  KEY `idx_crm_collection_followup_plan` (`receivable_plan_id`, `followup_at`),
  KEY `idx_crm_collection_followup_erp` (`erp_receivable_id`),
  KEY `idx_crm_collection_followup_owner` (`owner_employee_id`, `next_followup_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='CRM应收催收跟进记录';

-- ---------- 5) ERP 应收同步快照 ----------
CREATE TABLE IF NOT EXISTS `crm_receivable_sync` (
  `id` BIGINT NOT NULL COMMENT '应收同步记录ID，Snowflake',

  `source_system` VARCHAR(32) NOT NULL COMMENT 'ERP来源系统标识',
  `source_company_id` BIGINT NOT NULL COMMENT 'ERP来源公司ID',
  `erp_document_id` VARCHAR(128) NOT NULL COMMENT 'ERP应收单ID',
  `erp_document_code` VARCHAR(64) NOT NULL COMMENT 'ERP应收单编号',

  `company_id` BIGINT NOT NULL COMMENT 'CRM业务归属公司ID',
  `customer_id` BIGINT NOT NULL COMMENT '客户ID（crm_customer.id）',
  `contract_id` BIGINT DEFAULT NULL COMMENT 'CRM合同ID（crm_contract.id）',
  `receivable_plan_id` BIGINT DEFAULT NULL COMMENT 'CRM应收计划ID（crm_receivable_plan.id）',

  `currency_code` VARCHAR(12) NOT NULL COMMENT '币种代码',

  `receivable_amount` DECIMAL(20,6) NOT NULL COMMENT '原始应收金额',
  `written_off_amount` DECIMAL(20,6) NOT NULL DEFAULT 0.000000 COMMENT '已核销金额',
  `outstanding_amount` DECIMAL(20,6) NOT NULL DEFAULT 0.000000 COMMENT '未核销余额',

  `receivable_date` DATE DEFAULT NULL COMMENT '应收日期',
  `due_date` DATE DEFAULT NULL COMMENT '到期日期',

  `erp_status` VARCHAR(32) DEFAULT NULL COMMENT 'ERP应收单状态',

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
  KEY `idx_crm_receivable_sync_customer` (`company_id`, `customer_id`, `due_date`),
  KEY `idx_crm_receivable_sync_contract` (`contract_id`),
  KEY `idx_crm_receivable_sync_plan` (`receivable_plan_id`),
  KEY `idx_crm_receivable_sync_due` (`erp_status`, `due_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='CRM ERP应收同步快照';

-- ---------- 6) ERP 到账同步快照 ----------
CREATE TABLE IF NOT EXISTS `crm_receipt_sync` (
  `id` BIGINT NOT NULL COMMENT '到账同步记录ID，Snowflake',

  `source_system` VARCHAR(32) NOT NULL COMMENT 'ERP来源系统标识',
  `source_company_id` BIGINT NOT NULL COMMENT 'ERP来源公司ID',
  `erp_document_id` VARCHAR(128) NOT NULL COMMENT 'ERP到账（收款）记录ID',
  `erp_document_code` VARCHAR(64) NOT NULL COMMENT 'ERP到账单编号',

  `company_id` BIGINT NOT NULL COMMENT 'CRM业务归属公司ID',
  `customer_id` BIGINT NOT NULL COMMENT '客户ID（crm_customer.id）',
  `contract_id` BIGINT DEFAULT NULL COMMENT 'CRM合同ID（crm_contract.id）',

  `currency_code` VARCHAR(12) NOT NULL COMMENT '到账币种代码',

  `receipt_date` DATE NOT NULL COMMENT '实际到账日期',
  `receipt_amount` DECIMAL(20,6) NOT NULL COMMENT '实际到账金额',
  `allocated_amount` DECIMAL(20,6) NOT NULL DEFAULT 0.000000 COMMENT '已分配金额',
  `unallocated_amount` DECIMAL(20,6) NOT NULL DEFAULT 0.000000 COMMENT '未分配金额',

  `erp_status` VARCHAR(32) DEFAULT NULL COMMENT 'ERP到账状态',
  `writeoff_status` VARCHAR(32) DEFAULT NULL COMMENT 'ERP核销状态',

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
  KEY `idx_crm_receipt_sync_customer` (`company_id`, `customer_id`, `receipt_date`),
  KEY `idx_crm_receipt_sync_contract` (`contract_id`),
  KEY `idx_crm_receipt_sync_status` (`erp_status`, `writeoff_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='CRM ERP到账同步快照';

-- ---------- 7) ERP 到账与应收分配同步 ----------
CREATE TABLE IF NOT EXISTS `crm_receipt_allocation_sync` (
  `id` BIGINT NOT NULL COMMENT '到账分配同步ID，Snowflake',

  `source_system` VARCHAR(32) NOT NULL COMMENT 'ERP来源系统标识',
  `source_company_id` BIGINT NOT NULL COMMENT 'ERP来源公司ID',
  `erp_document_id` VARCHAR(128) NOT NULL COMMENT 'ERP到账分配记录ID',

  `erp_receipt_id` VARCHAR(128) NOT NULL COMMENT 'ERP到账记录ID',
  `erp_receipt_item_id` VARCHAR(128) DEFAULT NULL COMMENT 'ERP到账明细ID（如有）',
  `erp_receivable_id` VARCHAR(128) NOT NULL COMMENT 'ERP应收单ID',
  `erp_receivable_item_id` VARCHAR(128) DEFAULT NULL COMMENT 'ERP应收单明细ID（如有）',

  `receipt_sync_id` BIGINT DEFAULT NULL COMMENT 'CRM到账同步记录ID（crm_receipt_sync.id）',
  `receivable_sync_id` BIGINT DEFAULT NULL COMMENT 'CRM应收同步记录ID（crm_receivable_sync.id）',

  `company_id` BIGINT NOT NULL COMMENT 'CRM业务归属公司ID',
  `customer_id` BIGINT NOT NULL COMMENT '客户ID（crm_customer.id）',

  `currency_code` VARCHAR(12) NOT NULL COMMENT '核销币种代码',
  `allocated_amount` DECIMAL(20,6) NOT NULL COMMENT '分配核销金额',

  `allocation_date` DATE DEFAULT NULL COMMENT '分配日期',
  `erp_status` VARCHAR(32) DEFAULT NULL COMMENT 'ERP分配状态',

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
  KEY `idx_crm_receipt_allocation_receipt` (`erp_receipt_id`),
  KEY `idx_crm_receipt_allocation_receivable` (`erp_receivable_id`),
  KEY `idx_crm_receipt_allocation_receipt_sync` (`receipt_sync_id`),
  KEY `idx_crm_receipt_allocation_receivable_sync` (`receivable_sync_id`),
  KEY `idx_crm_receipt_allocation_customer` (`company_id`, `customer_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='CRM ERP到账与应收分配同步表';
