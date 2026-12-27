-- ============================================================================
-- 20261222_crm_03_quote.sql
-- BORY CRM P1 DDL — CRM-03 销售报价管理（4 张表）
--   1) crm_quote           报价主表（主表）
--   2) crm_quote_version   报价版本（带乐观锁的从属主表）
--   3) crm_quote_item      报价明细（明细表）
--   4) crm_quote_approval  报价审批记录（审批历史表）
--
-- 口径依据：CRM-03 详细设计与 DDL 复核（含 §12 修订建议）+ CRM-09.3 字段与索引统一审计
--   - 主表/从属主表公共字段含 version（默认 1）；明细表/审批记录不含 version
--   - 金额/数量/单价 DECIMAL(20,6)，税率/折扣率 DECIMAL(9,6)，汇率 DECIMAL(20,10)
--   - 编号唯一索引覆盖 (company_id, 编号)，软删除不豁免唯一
--   - 幂等：CREATE TABLE IF NOT EXISTS
--
-- 口径裁定（相对早期文档）：
--   1) quote_code 改名 quote_no（CRM-QT，如 CRM-QT-202612-000001）；
--      version_code 唯一索引由全局唯一调整为 (company_id, version_code)。
--   2) quote_status 按 09.3 收敛为 DRAFT/ACTIVE/CLOSED（原 DRAFT/IN_PROGRESS/ACCEPTED/
--      REJECTED/EXPIRED/CONVERTED/CANCELLED 的细分结果由 version_status、customer_feedback
--      及 convert_contract_time 表达）。
--   3) version_status 按 09.3 收敛为 DRAFT/SUBMITTED/CONFIRMED/REJECTED/EXPIRED
--      （原 SENT 由 sent_at 表达，SUPERSEDED 由新版本生效表达，CANCELLED 由 del_flag/审批驳回表达）。
--   4) 金额字段统一：net_amount → untaxed_amount，line_total → total_amount；
--      currency_code 统一 VARCHAR(12)；exchange_rate 统一 DECIMAL(20,10)。
--   5) 采纳 CRM-03 §12 修订建议：crm_quote 增加 convert_contract_time；
--      crm_quote_version 增加客户/联系人/收货地址快照、quote_file_id、send_method、send_remark；
--      crm_quote_item 增加 sort_order；crm_quote_approval 增加 approval_round 与公共审计字段；
--      crm_quote_version、crm_quote_item、crm_quote_approval 补齐 company_id。
--   6) department_id → dept_id；公共审计字段统一为 create_by/create_time/update_by/update_time。
--   7) 09.3 表清单 CRM-03 仅列 3 张（未含 crm_quote_approval），按 CRM-03 实际业务需要纳入 P1。
--
-- 执行说明：先在隔离库验证；生产库 aerps 需按 BORY SQL 迁移流程授权执行并登记。
-- 回滚（确认无业务数据后手工执行）：
--   DROP TABLE IF EXISTS crm_quote_approval;
--   DROP TABLE IF EXISTS crm_quote_item;
--   DROP TABLE IF EXISTS crm_quote_version;
--   DROP TABLE IF EXISTS crm_quote;
-- ============================================================================
SET NAMES utf8mb4;

-- ---------- 1) 报价主表 ----------
CREATE TABLE IF NOT EXISTS `crm_quote` (
  `id` BIGINT NOT NULL COMMENT '报价主键ID，Snowflake',
  `quote_no` VARCHAR(48) NOT NULL COMMENT '报价编号（CRM-QT，后端生成，前端只读）',

  `company_id` BIGINT NOT NULL COMMENT 'CRM业务归属公司ID',
  `dept_id` BIGINT DEFAULT NULL COMMENT '负责部门ID',
  `owner_employee_id` BIGINT NOT NULL COMMENT '报价负责人ID',

  `customer_id` BIGINT NOT NULL COMMENT '客户ID（crm_customer.id）',
  `contact_id` BIGINT DEFAULT NULL COMMENT '主要客户联系人ID（crm_customer_contact.id）',

  `current_version_no` INT NOT NULL DEFAULT 1 COMMENT '当前版本号',

  `quote_status` VARCHAR(24) NOT NULL DEFAULT 'DRAFT'
    COMMENT '报价状态：DRAFT/ACTIVE/CLOSED',

  `source_activity_id` BIGINT DEFAULT NULL COMMENT '来源客户活动ID（crm_customer_activity.id）',

  `convert_contract_time` DATETIME(3) DEFAULT NULL COMMENT '最近转合同时间',

  `remarks` VARCHAR(1000) DEFAULT NULL COMMENT '报价备注',

  `create_by` BIGINT DEFAULT NULL COMMENT '创建人用户ID',
  `create_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新人用户ID',
  `update_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
    ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `del_flag` CHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志：0正常，2删除',
  `version` INT NOT NULL DEFAULT 1 COMMENT '乐观锁版本号',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_company_quote_no` (`company_id`, `quote_no`),
  KEY `idx_crm_quote_customer` (`company_id`, `customer_id`, `quote_status`, `del_flag`),
  KEY `idx_crm_quote_customer_time` (`customer_id`, `create_time`),
  KEY `idx_crm_quote_owner` (`company_id`, `owner_employee_id`, `quote_status`),
  KEY `idx_crm_quote_dept` (`company_id`, `dept_id`, `quote_status`),
  KEY `idx_crm_quote_source_activity` (`source_activity_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='CRM销售报价主表';

-- ---------- 2) 报价版本 ----------
CREATE TABLE IF NOT EXISTS `crm_quote_version` (
  `id` BIGINT NOT NULL COMMENT '报价版本主键ID，Snowflake',
  `company_id` BIGINT NOT NULL COMMENT 'CRM业务归属公司ID（与报价主表一致）',
  `quote_id` BIGINT NOT NULL COMMENT '报价主表ID（crm_quote.id）',

  `version_no` INT NOT NULL COMMENT '版本序号（1 起递增）',
  `version_code` VARCHAR(64) NOT NULL COMMENT '报价版本编号（后端生成，不可回收）',

  `currency_code` VARCHAR(12) NOT NULL COMMENT '报价币种代码',
  `exchange_rate` DECIMAL(20,10) DEFAULT NULL COMMENT '参考汇率快照',
  `tax_included` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否含税报价：0否，1是',

  `subtotal_amount` DECIMAL(20,6) NOT NULL DEFAULT 0.000000 COMMENT '明细原始金额（折扣前）',
  `discount_amount` DECIMAL(20,6) NOT NULL DEFAULT 0.000000 COMMENT '总折扣金额',
  `untaxed_amount` DECIMAL(20,6) NOT NULL DEFAULT 0.000000 COMMENT '不含税金额',
  `tax_amount` DECIMAL(20,6) NOT NULL DEFAULT 0.000000 COMMENT '税额',
  `total_amount` DECIMAL(20,6) NOT NULL DEFAULT 0.000000 COMMENT '含税报价总金额（untaxed_amount + tax_amount）',

  `valid_from` DATE DEFAULT NULL COMMENT '报价生效日期',
  `valid_until` DATE DEFAULT NULL COMMENT '报价有效截止日期',

  `customer_name_snapshot` VARCHAR(200) DEFAULT NULL COMMENT '客户名称快照',
  `contact_name_snapshot` VARCHAR(100) DEFAULT NULL COMMENT '联系人姓名快照',
  `contact_phone_snapshot` VARCHAR(40) DEFAULT NULL COMMENT '联系人电话快照',
  `contact_email_snapshot` VARCHAR(160) DEFAULT NULL COMMENT '联系人邮箱快照',
  `shipping_address_snapshot` VARCHAR(500) DEFAULT NULL COMMENT '收货地址快照',

  `payment_terms` VARCHAR(1000) DEFAULT NULL COMMENT '付款条款',
  `delivery_terms` VARCHAR(1000) DEFAULT NULL COMMENT '交付条款',
  `delivery_date` DATE DEFAULT NULL COMMENT '预计交付日期',
  `warranty_terms` VARCHAR(1000) DEFAULT NULL COMMENT '保固条款',
  `other_terms` TEXT COMMENT '其他商务条款',

  `quote_file_id` BIGINT DEFAULT NULL COMMENT '报价单文件ID（BORY 统一文件管理 sys_file.id）',
  `send_method` VARCHAR(32) DEFAULT NULL COMMENT '发送客户方式字典编码（如 EMAIL/FAX/WECHAT/OTHER）',
  `send_remark` VARCHAR(500) DEFAULT NULL COMMENT '发送说明',

  `customer_feedback` VARCHAR(24) NOT NULL DEFAULT 'NOT_SENT'
    COMMENT '客户反馈：NOT_SENT/PENDING/ACCEPTED/REJECTED/REVISION_REQUESTED',
  `approval_status` VARCHAR(24) NOT NULL DEFAULT 'NOT_REQUIRED'
    COMMENT '审批状态：NOT_REQUIRED/PENDING/APPROVED/REJECTED',
  `version_status` VARCHAR(24) NOT NULL DEFAULT 'DRAFT'
    COMMENT '版本状态：DRAFT/SUBMITTED/CONFIRMED/REJECTED/EXPIRED',

  `submitted_at` DATETIME(3) DEFAULT NULL COMMENT '提交审批时间',
  `approved_at` DATETIME(3) DEFAULT NULL COMMENT '审批通过时间',
  `sent_at` DATETIME(3) DEFAULT NULL COMMENT '发送客户时间',
  `confirmed_at` DATETIME(3) DEFAULT NULL COMMENT '客户确认时间',

  `revision_reason` VARCHAR(500) DEFAULT NULL COMMENT '版本修改原因',
  `customer_feedback_remark` VARCHAR(1000) DEFAULT NULL COMMENT '客户反馈说明',

  `create_by` BIGINT DEFAULT NULL COMMENT '创建人用户ID',
  `create_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新人用户ID',
  `update_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
    ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `del_flag` CHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志：0正常，2删除',
  `version` INT NOT NULL DEFAULT 1 COMMENT '乐观锁版本号',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_crm_quote_version_no` (`quote_id`, `version_no`),
  UNIQUE KEY `uk_company_version_code` (`company_id`, `version_code`),
  KEY `idx_crm_quote_version_status` (`quote_id`, `version_status`, `del_flag`),
  KEY `idx_crm_quote_version_feedback` (`customer_feedback`, `sent_at`),
  KEY `idx_crm_quote_version_validity` (`version_status`, `valid_until`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='CRM销售报价版本';

-- ---------- 3) 报价明细 ----------
CREATE TABLE IF NOT EXISTS `crm_quote_item` (
  `id` BIGINT NOT NULL COMMENT '报价明细主键ID，Snowflake',
  `company_id` BIGINT NOT NULL COMMENT 'CRM业务归属公司ID（与报价主表一致）',
  `quote_id` BIGINT NOT NULL COMMENT '报价主表ID（crm_quote.id）',
  `quote_version_id` BIGINT NOT NULL COMMENT '报价版本ID（crm_quote_version.id）',

  `line_no` INT NOT NULL COMMENT '明细行号',
  `sort_order` INT NOT NULL DEFAULT 0 COMMENT '展示排序号（默认同 line_no）',

  `product_id` BIGINT DEFAULT NULL COMMENT 'ERP产品ID',
  `product_code` VARCHAR(64) NOT NULL COMMENT '产品编码快照',
  `product_name` VARCHAR(200) NOT NULL COMMENT '产品名称快照',
  `specification` VARCHAR(500) DEFAULT NULL COMMENT '产品规格快照',
  `unit_code` VARCHAR(32) NOT NULL COMMENT '计量单位编码快照',

  `quantity` DECIMAL(20,6) NOT NULL COMMENT '报价数量',
  `unit_price` DECIMAL(20,6) NOT NULL COMMENT '折扣前单价',

  `discount_rate` DECIMAL(9,6) NOT NULL DEFAULT 1.000000
    COMMENT '折扣系数：1表示无折扣，0.9表示九折',
  `discount_amount` DECIMAL(20,6) NOT NULL DEFAULT 0.000000 COMMENT '明细折扣金额',

  `tax_rate` DECIMAL(9,6) NOT NULL DEFAULT 0.000000 COMMENT '税率',

  `untaxed_amount` DECIMAL(20,6) NOT NULL DEFAULT 0.000000 COMMENT '不含税金额',
  `tax_amount` DECIMAL(20,6) NOT NULL DEFAULT 0.000000 COMMENT '税额',
  `total_amount` DECIMAL(20,6) NOT NULL DEFAULT 0.000000 COMMENT '明细含税总金额',

  `remarks` VARCHAR(500) DEFAULT NULL COMMENT '明细备注',

  `create_by` BIGINT DEFAULT NULL COMMENT '创建人用户ID',
  `create_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新人用户ID',
  `update_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
    ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `del_flag` CHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志：0正常，2删除',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_crm_quote_item_line` (`quote_version_id`, `line_no`),
  KEY `idx_crm_quote_item_version` (`quote_version_id`, `sort_order`),
  KEY `idx_crm_quote_item_quote` (`quote_id`),
  KEY `idx_crm_quote_item_product` (`product_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='CRM销售报价明细';

-- ---------- 4) 报价审批记录 ----------
CREATE TABLE IF NOT EXISTS `crm_quote_approval` (
  `id` BIGINT NOT NULL COMMENT '报价审批记录主键ID，Snowflake',
  `company_id` BIGINT NOT NULL COMMENT 'CRM业务归属公司ID（与报价主表一致）',
  `quote_id` BIGINT NOT NULL COMMENT '报价主表ID（crm_quote.id）',
  `quote_version_id` BIGINT NOT NULL COMMENT '报价版本ID（crm_quote_version.id）',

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
  KEY `idx_crm_quote_approval_version` (`quote_version_id`, `approval_at`),
  KEY `idx_crm_quote_approval_quote` (`quote_id`, `approval_at`),
  KEY `idx_crm_quote_approval_employee` (`approver_employee_id`, `approval_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='CRM销售报价审批记录';
