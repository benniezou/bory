-- =========================================================
-- BORY GAD-10 行政费用管理
-- 第11批：费用分类、费用政策、费用登记、费用分摊、
--         预算控制、财务交接、对账
-- MySQL 8.0+
-- =========================================================
-- ---------------------------------------------------------
-- 1. 行政费用分类
-- ---------------------------------------------------------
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
-- ---------------------------------------------------------
-- 2. 行政费用管理政策
-- ---------------------------------------------------------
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
-- ---------------------------------------------------------
-- 3. 行政费用预算期间
-- ---------------------------------------------------------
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
-- ---------------------------------------------------------
-- 4. 行政费用单
-- ---------------------------------------------------------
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
-- ---------------------------------------------------------
-- 5. 行政费用明细
-- ---------------------------------------------------------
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
-- ---------------------------------------------------------
-- 6. 行政费用冲销及调整记录
-- ---------------------------------------------------------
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
-- ---------------------------------------------------------
-- 7. 费用分摊方案
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_expense_allocation_rule (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    rule_code           VARCHAR(64)  NOT NULL COMMENT '分摊规则编码',
    rule_name           VARCHAR(128) NOT NULL COMMENT '分摊规则名称',
    rule_type           VARCHAR(24)  NOT NULL COMMENT 'FIXED_RATIO/EQUAL/QUANTITY/HEADCOUNT/CUSTOM',
    source_domain       VARCHAR(32)  DEFAULT NULL COMMENT '适用来源业务域',
    expense_category_id BIGINT       DEFAULT NULL COMMENT '适用费用分类',
    allocation_basis    VARCHAR(32)  DEFAULT NULL COMMENT '分摊依据',
    rule_config         JSON         DEFAULT NULL COMMENT '分摊规则配置',
    effective_from      DATE         NOT NULL COMMENT '生效日期',
    effective_to        DATE         DEFAULT NULL COMMENT '失效日期',
    rule_status         VARCHAR(20)  NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT/ACTIVE/INACTIVE',
    rule_version        INT          NOT NULL DEFAULT 1 COMMENT '规则版本',
    created_by          BIGINT       NOT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_expense_allocation_rule (company_id, rule_code, rule_version),
    KEY idx_gad_expense_allocation_rule_effective (company_id, rule_status, effective_from, effective_to)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD行政费用分摊方案';
-- ---------------------------------------------------------
-- 8. 费用分摊单
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_expense_allocation (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    allocation_no       VARCHAR(64)  NOT NULL COMMENT '分摊单号',
    source_expense_id   BIGINT       NOT NULL COMMENT '来源费用单ID',
    rule_id             BIGINT       DEFAULT NULL COMMENT '分摊规则ID',
    rule_version        INT          DEFAULT NULL COMMENT '分摊规则版本快照',
    allocation_date     DATE         NOT NULL COMMENT '分摊日期',
    currency_code       CHAR(3)      NOT NULL COMMENT '币种',
    total_amount        DECIMAL(20,6) NOT NULL COMMENT '分摊总额',
    allocated_amount   DECIMAL(20,6) NOT NULL DEFAULT 0 COMMENT '已分摊金额',
    remaining_amount   DECIMAL(20,6) NOT NULL DEFAULT 0 COMMENT '未分摊金额',
    allocation_status  VARCHAR(20)  NOT NULL DEFAULT 'DRAFT'
                                    COMMENT 'DRAFT/CONFIRMED/CANCELLED',
    allocation_remark  VARCHAR(1000) DEFAULT NULL,
    confirmed_by        BIGINT       DEFAULT NULL COMMENT '确认人',
    confirmed_at        DATETIME     DEFAULT NULL COMMENT '确认时间',
    created_by          BIGINT       NOT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_expense_allocation_no (company_id, allocation_no),
    KEY idx_gad_expense_allocation_source (company_id, source_expense_id),
    KEY idx_gad_expense_allocation_date (company_id, allocation_date, allocation_status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD行政费用分摊单';
-- ---------------------------------------------------------
-- 9. 费用分摊明细
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_expense_allocation_line (
    id                  BIGINT       NOT NULL COMMENT '主键',
    allocation_id       BIGINT       NOT NULL COMMENT '分摊单ID',
    line_no             INT          NOT NULL COMMENT '行号',
    target_company_id   BIGINT       NOT NULL COMMENT '承担公司ID',
    target_department_id BIGINT      DEFAULT NULL COMMENT '承担部门ID',
    target_cost_center  VARCHAR(64)  DEFAULT NULL COMMENT '承担成本中心编码',
    target_project_code VARCHAR(64)  DEFAULT NULL COMMENT '承担项目编码',
    allocation_ratio    DECIMAL(12,8) DEFAULT NULL COMMENT '分摊比例',
    allocation_basis_value DECIMAL(20,6) DEFAULT NULL COMMENT '分摊依据数值',
    allocated_amount    DECIMAL(20,6) NOT NULL COMMENT '分摊金额',
    currency_code       CHAR(3)      NOT NULL COMMENT '币种',
    line_remark         VARCHAR(1000) DEFAULT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_expense_allocation_line (allocation_id, line_no),
    KEY idx_gad_expense_allocation_target (target_company_id, target_department_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD行政费用分摊明细';
-- ---------------------------------------------------------
-- 10. 行政费用预算
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_expense_budget (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '预算公司ID',
    budget_no           VARCHAR(64)  NOT NULL COMMENT '预算编号',
    budget_name         VARCHAR(128) NOT NULL COMMENT '预算名称',
    budget_period_id    BIGINT       NOT NULL COMMENT '预算期间ID',
    expense_category_id BIGINT       DEFAULT NULL COMMENT '费用分类ID',
    department_id       BIGINT       DEFAULT NULL COMMENT '预算部门ID',
    cost_center_code    VARCHAR(64)  DEFAULT NULL COMMENT '成本中心编码',
    currency_code       CHAR(3)      NOT NULL COMMENT '预算币种',
    budget_amount       DECIMAL(20,6) NOT NULL COMMENT '预算金额',
    adjusted_amount     DECIMAL(20,6) NOT NULL DEFAULT 0 COMMENT '调整金额',
    consumed_amount     DECIMAL(20,6) NOT NULL DEFAULT 0 COMMENT '已占用金额',
    actual_amount       DECIMAL(20,6) NOT NULL DEFAULT 0 COMMENT '实际发生金额',
    available_amount   DECIMAL(20,6) NOT NULL DEFAULT 0 COMMENT '可用金额',
    control_mode        VARCHAR(24)  NOT NULL DEFAULT 'WARNING'
                                    COMMENT 'NONE/WARNING/BLOCK',
    budget_status       VARCHAR(20)  NOT NULL DEFAULT 'DRAFT'
                                    COMMENT 'DRAFT/ACTIVE/FROZEN/CLOSED',
    created_by          BIGINT       NOT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by          BIGINT       DEFAULT NULL,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_expense_budget_no (company_id, budget_no),
    KEY idx_gad_expense_budget_period (company_id, budget_period_id, budget_status),
    KEY idx_gad_expense_budget_department (company_id, department_id, expense_category_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD行政费用预算';
-- ---------------------------------------------------------
-- 11. 行政费用预算调整记录
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_expense_budget_adjustment (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    adjustment_no       VARCHAR(64)  NOT NULL COMMENT '预算调整单号',
    budget_id           BIGINT       NOT NULL COMMENT '预算ID',
    adjustment_type     VARCHAR(24)  NOT NULL COMMENT 'INCREASE/DECREASE/TRANSFER',
    adjustment_amount   DECIMAL(20,6) NOT NULL COMMENT '调整金额',
    currency_code       CHAR(3)      NOT NULL COMMENT '币种',
    source_budget_id    BIGINT       DEFAULT NULL COMMENT '调出预算ID',
    target_budget_id    BIGINT       DEFAULT NULL COMMENT '调入预算ID',
    adjustment_reason   VARCHAR(2000) NOT NULL COMMENT '调整原因',
    adjustment_status   VARCHAR(20)  NOT NULL DEFAULT 'DRAFT'
                                    COMMENT 'DRAFT/CONFIRMED/CANCELLED',
    reviewed_by         BIGINT       DEFAULT NULL COMMENT '复核人',
    reviewed_at         DATETIME     DEFAULT NULL COMMENT '复核时间',
    created_by          BIGINT       NOT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_expense_budget_adjustment (company_id, adjustment_no),
    KEY idx_gad_expense_budget_adjustment_budget (budget_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD行政费用预算调整记录';
-- ---------------------------------------------------------
-- 12. 预算占用及释放流水
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_expense_budget_transaction (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    budget_id           BIGINT       NOT NULL COMMENT '预算ID',
    transaction_no      VARCHAR(64)  NOT NULL COMMENT '预算流水编号',
    transaction_type    VARCHAR(24)  NOT NULL COMMENT 'RESERVE/RELEASE/ACTUAL/ADJUSTMENT/REVERSAL',
    source_business_type VARCHAR(48) NOT NULL COMMENT '来源业务类型',
    source_business_id  BIGINT       NOT NULL COMMENT '来源业务ID',
    source_line_id      BIGINT       DEFAULT NULL COMMENT '来源明细ID',
    transaction_amount  DECIMAL(20,6) NOT NULL COMMENT '本次金额',
    currency_code       CHAR(3)      NOT NULL COMMENT '币种',
    transaction_date    DATETIME     NOT NULL COMMENT '发生时间',
    idempotency_key     VARCHAR(128) NOT NULL COMMENT '幂等键',
    remark              VARCHAR(1000) DEFAULT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_expense_budget_transaction_no (company_id, transaction_no),
    UNIQUE KEY uk_gad_expense_budget_transaction_idem (company_id, idempotency_key),
    KEY idx_gad_expense_budget_transaction_budget (company_id, budget_id, transaction_date),
    KEY idx_gad_expense_budget_transaction_source (company_id, source_business_type, source_business_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD行政费用预算流水';
-- ---------------------------------------------------------
-- 13. GAD财务交接批次
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_expense_finance_batch (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    batch_no            VARCHAR(64)  NOT NULL COMMENT '财务交接批次号',
    batch_date          DATE         NOT NULL COMMENT '交接日期',
    accounting_period   VARCHAR(16)  NOT NULL COMMENT '财务期间',
    currency_code       CHAR(3)      NOT NULL COMMENT '交接币种',
    document_count      INT          NOT NULL DEFAULT 0 COMMENT '单据数量',
    total_net_amount    DECIMAL(20,6) NOT NULL DEFAULT 0 COMMENT '未税金额',
    total_tax_amount    DECIMAL(20,6) NOT NULL DEFAULT 0 COMMENT '税额',
    total_gross_amount  DECIMAL(20,6) NOT NULL DEFAULT 0 COMMENT '含税金额',
    batch_status        VARCHAR(24)  NOT NULL DEFAULT 'CREATED'
                                    COMMENT 'CREATED/VALIDATING/READY/SENDING/SUCCESS/PARTIAL_FAILED/FAILED/CANCELLED',
    external_batch_id   VARCHAR(128) DEFAULT NULL COMMENT '财务系统批次ID',
    external_result     JSON         DEFAULT NULL COMMENT '财务接口返回摘要',
    sent_at             DATETIME     DEFAULT NULL COMMENT '发送时间',
    completed_at        DATETIME     DEFAULT NULL COMMENT '完成时间',
    error_message       VARCHAR(2000) DEFAULT NULL COMMENT '错误信息',
    created_by          BIGINT       NOT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_expense_finance_batch (company_id, batch_no),
    KEY idx_gad_expense_finance_batch_period (company_id, accounting_period, batch_status),
    KEY idx_gad_expense_finance_batch_date (company_id, batch_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD行政费用财务交接批次';
-- ---------------------------------------------------------
-- 14. 财务交接批次明细
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_expense_finance_batch_line (
    id                  BIGINT       NOT NULL COMMENT '主键',
    batch_id            BIGINT       NOT NULL COMMENT '交接批次ID',
    expense_id          BIGINT       NOT NULL COMMENT '行政费用单ID',
    expense_no_snapshot VARCHAR(64)  NOT NULL COMMENT '费用单号快照',
    line_amount         DECIMAL(20,6) NOT NULL COMMENT '交接金额',
    currency_code       CHAR(3)      NOT NULL COMMENT '币种',
    external_document_no VARCHAR(128) DEFAULT NULL COMMENT '财务系统单据号',
    line_status         VARCHAR(24)  NOT NULL DEFAULT 'PENDING'
                                    COMMENT 'PENDING/SUCCESS/FAILED/REJECTED',
    error_code          VARCHAR(64)  DEFAULT NULL COMMENT '错误代码',
    error_message       VARCHAR(2000) DEFAULT NULL COMMENT '错误说明',
    processed_at        DATETIME     DEFAULT NULL COMMENT '处理时间',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_expense_finance_batch_expense (batch_id, expense_id),
    KEY idx_gad_expense_finance_batch_line_status (batch_id, line_status),
    KEY idx_gad_expense_finance_batch_line_expense (expense_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD行政费用财务交接批次明细';
-- ---------------------------------------------------------
-- 15. 行政费用财务对账记录
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_expense_reconciliation (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    reconciliation_no   VARCHAR(64)  NOT NULL COMMENT '对账编号',
    reconciliation_type VARCHAR(24)  NOT NULL COMMENT 'BATCH/EXPENSE/PERIOD',
    batch_id            BIGINT       DEFAULT NULL COMMENT '财务交接批次ID',
    accounting_period   VARCHAR(16)  DEFAULT NULL COMMENT '财务期间',
    internal_amount     DECIMAL(20,6) NOT NULL DEFAULT 0 COMMENT 'GAD金额',
    external_amount     DECIMAL(20,6) NOT NULL DEFAULT 0 COMMENT '财务系统金额',
    difference_amount   DECIMAL(20,6) NOT NULL DEFAULT 0 COMMENT '差异金额',
    currency_code       CHAR(3)      NOT NULL COMMENT '币种',
    reconciliation_result VARCHAR(24) NOT NULL COMMENT 'MATCHED/DIFFERENT/MISSING/ERROR',
    reconciliation_status VARCHAR(20) NOT NULL DEFAULT 'OPEN' COMMENT 'OPEN/CONFIRMED/CLOSED',
    difference_reason   VARCHAR(2000) DEFAULT NULL COMMENT '差异原因',
    handled_by          BIGINT       DEFAULT NULL COMMENT '处理人',
    handled_at          DATETIME     DEFAULT NULL COMMENT '处理时间',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_expense_reconciliation_no (company_id, reconciliation_no),
    KEY idx_gad_expense_reconciliation_batch (company_id, batch_id),
    KEY idx_gad_expense_reconciliation_period (company_id, accounting_period, reconciliation_result)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD行政费用财务对账记录';
-- ---------------------------------------------------------
-- 16. 行政费用异常记录
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_expense_exception (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    exception_no        VARCHAR(64)  NOT NULL COMMENT '异常编号',
    exception_type      VARCHAR(32)  NOT NULL COMMENT 'DUPLICATE/BUDGET/INVOICE/FINANCE/ALLOCATION/DATA/OTHER',
    severity            VARCHAR(16)  NOT NULL DEFAULT 'NORMAL' COMMENT 'LOW/NORMAL/HIGH/CRITICAL',
    business_type       VARCHAR(32)  NOT NULL COMMENT 'EXPENSE/BUDGET/ALLOCATION/FINANCE/OTHER',
    business_id         BIGINT       NOT NULL COMMENT '关联业务ID',
    exception_description VARCHAR(2000) NOT NULL COMMENT '异常说明',
    exception_status    VARCHAR(24)  NOT NULL DEFAULT 'OPEN'
                                    COMMENT 'OPEN/PROCESSING/RESOLVED/IGNORED/CLOSED',
    assigned_employee_id BIGINT      DEFAULT NULL COMMENT '处理责任人HRM员工ID',
    resolution          VARCHAR(2000) DEFAULT NULL COMMENT '处理结果',
    resolved_by         BIGINT       DEFAULT NULL COMMENT '处理人',
    resolved_at         DATETIME     DEFAULT NULL COMMENT '处理时间',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_expense_exception_no (company_id, exception_no),
    KEY idx_gad_expense_exception_status (company_id, exception_status, severity),
    KEY idx_gad_expense_exception_business (company_id, business_type, business_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD行政费用异常记录';
-- ---------------------------------------------------------
-- 17. 行政费用附件关联
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_expense_file (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    expense_id          BIGINT       NOT NULL COMMENT '费用单ID',
    file_relation_id    BIGINT       NOT NULL COMMENT '公共附件关系ID',
    file_category       VARCHAR(32)  NOT NULL COMMENT 'INVOICE/RECEIPT/CONTRACT/PROOF/OTHER',
    relation_status     VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE/INACTIVE',
    created_by          BIGINT       NOT NULL COMMENT '关联人',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_expense_file (company_id, expense_id, file_relation_id),
    KEY idx_gad_expense_file_expense (expense_id, relation_status),
    KEY idx_gad_expense_file_relation (file_relation_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD行政费用附件关联';