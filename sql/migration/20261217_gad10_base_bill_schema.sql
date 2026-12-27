-- ============================================================
-- GAD-10 行政费用管理 批次8A：费用分类、费用政策、预算期间、费用单、费用明细、费用调整冲销建表（6 张表）
--   1. gad_expense_category           GAD行政费用分类
--   2. gad_expense_policy             GAD行政费用管理政策
--   3. gad_expense_budget_period      GAD行政费用预算期间
--   4. gad_expense                     GAD行政费用单
--   5. gad_expense_line               GAD行政费用明细
--   6. gad_expense_adjustment         GAD行政费用调整及冲销记录
--
-- 建表语句与 deploy/gad/02-DDL/原文/批次11-GAD-10行政费用管理.sql 保持一致（逐字摘录，未改动）。
-- 幂等：CREATE TABLE IF NOT EXISTS，可重复执行。
-- 回滚（仅回滚本批，注意先备份数据）：
--   DROP TABLE IF EXISTS gad_expense_adjustment;
--   DROP TABLE IF EXISTS gad_expense_line;
--   DROP TABLE IF EXISTS gad_expense;
--   DROP TABLE IF EXISTS gad_expense_budget_period;
--   DROP TABLE IF EXISTS gad_expense_policy;
--   DROP TABLE IF EXISTS gad_expense_category;
-- ============================================================

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS gad_expense_category (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    category_code       VARCHAR(64)  NOT NULL COMMENT '费用分类编码',
    category_name       VARCHAR(128) NOT NULL COMMENT '费用分类名称',
    parent_id           BIGINT       DEFAULT NULL COMMENT '上级分类ID',
    category_path       VARCHAR(1000) DEFAULT NULL COMMENT '分类路径',
    expense_nature      VARCHAR(24)  NOT NULL DEFAULT 'OPERATING'
                                    COMMENT 'OPERATING/CAPITAL/OTHER',
    default_tax_rate    DECIMAL(8,4) DEFAULT NULL COMMENT '默认税率',
    requires_invoice    TINYINT      NOT NULL DEFAULT 0 COMMENT '是否要求发票',
    requires_budget     TINYINT      NOT NULL DEFAULT 0 COMMENT '是否要求预算控制',
    status              VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE/INACTIVE',
    sort_order          INT          NOT NULL DEFAULT 0,
    remark              VARCHAR(1000) DEFAULT NULL,
    created_by          BIGINT       NOT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by          BIGINT       DEFAULT NULL,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_expense_category (company_id, category_code),
    KEY idx_gad_expense_category_parent (company_id, parent_id, sort_order)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD行政费用分类';

CREATE TABLE IF NOT EXISTS gad_expense_policy (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    policy_code         VARCHAR(64)  NOT NULL COMMENT '政策编码',
    policy_name         VARCHAR(128) NOT NULL COMMENT '政策名称',
    category_id         BIGINT       DEFAULT NULL COMMENT '适用费用分类ID',
    source_domain       VARCHAR(32)  DEFAULT NULL COMMENT '适用业务域',
    max_amount          DECIMAL(20,6) DEFAULT NULL COMMENT '单笔金额上限',
    currency_code       CHAR(3)      DEFAULT NULL COMMENT '适用币种',
    requires_invoice    TINYINT      NOT NULL DEFAULT 0 COMMENT '是否要求发票',
    requires_review     TINYINT      NOT NULL DEFAULT 0 COMMENT '是否需要人工审核',
    allow_over_budget   TINYINT      NOT NULL DEFAULT 0 COMMENT '是否允许超预算',
    effective_from      DATE         NOT NULL COMMENT '生效日期',
    effective_to        DATE         DEFAULT NULL COMMENT '失效日期',
    policy_version      INT          NOT NULL DEFAULT 1 COMMENT '政策版本',
    policy_status       VARCHAR(20)  NOT NULL DEFAULT 'DRAFT'
                                    COMMENT 'DRAFT/ACTIVE/INACTIVE',
    policy_description  VARCHAR(2000) DEFAULT NULL,
    created_by          BIGINT       NOT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_expense_policy (company_id, policy_code, policy_version),
    KEY idx_gad_expense_policy_effective (company_id, policy_status, effective_from, effective_to),
    KEY idx_gad_expense_policy_category (company_id, category_id, policy_status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD行政费用管理政策';

CREATE TABLE IF NOT EXISTS gad_expense_budget_period (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    period_code         VARCHAR(32)  NOT NULL COMMENT '预算期间编码',
    period_name         VARCHAR(128) NOT NULL COMMENT '预算期间名称',
    period_type         VARCHAR(20)  NOT NULL COMMENT 'MONTH/QUARTER/YEAR',
    start_date          DATE         NOT NULL COMMENT '开始日期',
    end_date            DATE         NOT NULL COMMENT '结束日期',
    period_status       VARCHAR(20)  NOT NULL DEFAULT 'OPEN' COMMENT 'OPEN/CLOSED',
    created_by          BIGINT       NOT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_expense_budget_period (company_id, period_code),
    KEY idx_gad_expense_budget_period_date (company_id, start_date, end_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD行政费用预算期间';

CREATE TABLE IF NOT EXISTS gad_expense (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '费用所属公司ID',
    site_id             BIGINT       DEFAULT NULL COMMENT '工厂/站点ID',
    expense_no          VARCHAR(64)  NOT NULL COMMENT '费用单号',
    expense_title       VARCHAR(255) NOT NULL COMMENT '费用标题',
    expense_type        VARCHAR(24)  NOT NULL COMMENT 'DIRECT/ALLOCATED/ADJUSTMENT',
    source_domain       VARCHAR(32)  NOT NULL COMMENT '来源业务域',
    source_business_type VARCHAR(48) NOT NULL COMMENT '来源业务类型',
    source_business_id  BIGINT       DEFAULT NULL COMMENT '来源业务ID',
    source_business_no  VARCHAR(64)  DEFAULT NULL COMMENT '来源业务单号',
    source_line_id      BIGINT       DEFAULT NULL COMMENT '来源业务明细ID',
    source_event_id     VARCHAR(128) DEFAULT NULL COMMENT '来源事件唯一标识',
    expense_category_id BIGINT       NOT NULL COMMENT '费用分类ID',
    expense_category_snapshot VARCHAR(128) NOT NULL COMMENT '费用分类名称快照',
    expense_date        DATE         NOT NULL COMMENT '费用发生日期',
    accounting_date     DATE         DEFAULT NULL COMMENT '财务归属日期',
    department_id       BIGINT       DEFAULT NULL COMMENT '费用承担部门ID',
    department_name     VARCHAR(128) DEFAULT NULL COMMENT '部门名称快照',
    responsible_employee_id BIGINT   DEFAULT NULL COMMENT '责任员工HRM ID',
    responsible_name    VARCHAR(128) DEFAULT NULL COMMENT '责任人姓名快照',
    supplier_id         BIGINT       DEFAULT NULL COMMENT '供应商模块供应商ID',
    supplier_name       VARCHAR(255) DEFAULT NULL COMMENT '供应商名称快照',
    invoice_no          VARCHAR(128) DEFAULT NULL COMMENT '发票号码',
    invoice_date        DATE         DEFAULT NULL COMMENT '发票日期',
    invoice_type        VARCHAR(32)  DEFAULT NULL COMMENT '发票类型',
    currency_code       CHAR(3)      NOT NULL COMMENT '交易币种',
    exchange_rate       DECIMAL(20,10) DEFAULT NULL COMMENT '财务汇率快照',
    net_amount          DECIMAL(20,6) NOT NULL DEFAULT 0 COMMENT '未税金额',
    tax_amount          DECIMAL(20,6) NOT NULL DEFAULT 0 COMMENT '税额',
    gross_amount        DECIMAL(20,6) NOT NULL DEFAULT 0 COMMENT '含税金额',
    base_currency_code  CHAR(3)      DEFAULT NULL COMMENT '本位币',
    base_net_amount     DECIMAL(20,6) DEFAULT NULL COMMENT '本位币未税金额',
    base_tax_amount     DECIMAL(20,6) DEFAULT NULL COMMENT '本位币税额',
    base_gross_amount   DECIMAL(20,6) DEFAULT NULL COMMENT '本位币含税金额',
    expense_description VARCHAR(2000) DEFAULT NULL COMMENT '费用说明',
    expense_status      VARCHAR(24)  NOT NULL DEFAULT 'DRAFT'
                                    COMMENT 'DRAFT/SUBMITTED/CONFIRMED/REJECTED/CANCELLED/POSTED/CLOSED',
    review_result       VARCHAR(24)  DEFAULT NULL COMMENT 'PENDING/APPROVED/REJECTED/RETURNED',
    review_comment      VARCHAR(1000) DEFAULT NULL COMMENT '审核意见',
    reviewed_by         BIGINT       DEFAULT NULL COMMENT '审核人',
    reviewed_at         DATETIME     DEFAULT NULL COMMENT '审核时间',
    confirmed_by        BIGINT       DEFAULT NULL COMMENT '确认人',
    confirmed_at        DATETIME     DEFAULT NULL COMMENT '确认时间',
    finance_status      VARCHAR(24)  NOT NULL DEFAULT 'NOT_SENT'
                                    COMMENT 'NOT_SENT/PENDING/SUCCESS/FAILED/REVERSED',
    finance_document_no VARCHAR(128) DEFAULT NULL COMMENT '财务凭证号',
    finance_posted_at   DATETIME     DEFAULT NULL COMMENT '财务过账时间',
    version             INT          NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    created_by          BIGINT       NOT NULL COMMENT '创建人',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by          BIGINT       DEFAULT NULL,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_expense_no (company_id, expense_no),
    KEY idx_gad_expense_source (company_id, source_domain, source_business_type, source_business_id),
    KEY idx_gad_expense_source_event (company_id, source_event_id),
    KEY idx_gad_expense_date (company_id, expense_date, expense_status),
    KEY idx_gad_expense_category (company_id, expense_category_id, expense_date),
    KEY idx_gad_expense_department (company_id, department_id, expense_date),
    KEY idx_gad_expense_finance (company_id, finance_status, expense_date),
    KEY idx_gad_expense_supplier (company_id, supplier_id, expense_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD行政费用单';

CREATE TABLE IF NOT EXISTS gad_expense_line (
    id                  BIGINT       NOT NULL COMMENT '主键',
    expense_id          BIGINT       NOT NULL COMMENT '费用单ID',
    line_no             INT          NOT NULL COMMENT '行号',
    source_line_id      BIGINT       DEFAULT NULL COMMENT '来源业务明细ID',
    line_description    VARCHAR(1000) NOT NULL COMMENT '费用明细说明',
    expense_category_id BIGINT       NOT NULL COMMENT '费用分类ID',
    quantity            DECIMAL(18,6) DEFAULT NULL COMMENT '数量',
    unit_code           VARCHAR(32)  DEFAULT NULL COMMENT '单位',
    unit_price          DECIMAL(20,6) DEFAULT NULL COMMENT '单价',
    net_amount          DECIMAL(20,6) NOT NULL DEFAULT 0 COMMENT '未税金额',
    tax_rate            DECIMAL(8,4) DEFAULT NULL COMMENT '税率',
    tax_amount          DECIMAL(20,6) NOT NULL DEFAULT 0 COMMENT '税额',
    gross_amount        DECIMAL(20,6) NOT NULL DEFAULT 0 COMMENT '含税金额',
    department_id       BIGINT       DEFAULT NULL COMMENT '费用承担部门ID',
    cost_center_code    VARCHAR(64)  DEFAULT NULL COMMENT '成本中心编码快照',
    project_code        VARCHAR(64)  DEFAULT NULL COMMENT '项目编码快照',
    remark              VARCHAR(1000) DEFAULT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_expense_line (expense_id, line_no),
    KEY idx_gad_expense_line_category (expense_id, expense_category_id),
    KEY idx_gad_expense_line_department (department_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD行政费用明细';

CREATE TABLE IF NOT EXISTS gad_expense_adjustment (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    adjustment_no       VARCHAR(64)  NOT NULL COMMENT '调整单号',
    original_expense_id BIGINT       NOT NULL COMMENT '原费用单ID',
    adjustment_type     VARCHAR(24)  NOT NULL COMMENT 'REVERSAL/INCREASE/DECREASE/CORRECTION',
    adjustment_reason   VARCHAR(2000) NOT NULL COMMENT '调整原因',
    adjustment_amount   DECIMAL(20,6) NOT NULL COMMENT '调整金额',
    currency_code       CHAR(3)      NOT NULL COMMENT '币种',
    adjustment_date     DATE         NOT NULL COMMENT '调整日期',
    adjustment_status   VARCHAR(20)  NOT NULL DEFAULT 'DRAFT'
                                    COMMENT 'DRAFT/CONFIRMED/CANCELLED/POSTED',
    reviewed_by         BIGINT       DEFAULT NULL COMMENT '复核人',
    reviewed_at         DATETIME     DEFAULT NULL COMMENT '复核时间',
    created_by          BIGINT       NOT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_expense_adjustment_no (company_id, adjustment_no),
    KEY idx_gad_expense_adjustment_original (company_id, original_expense_id),
    KEY idx_gad_expense_adjustment_date (company_id, adjustment_date, adjustment_status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD行政费用调整及冲销记录';
