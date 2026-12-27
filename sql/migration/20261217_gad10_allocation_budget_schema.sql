-- ============================================================
-- GAD-10 行政费用管理 批次8B：费用分摊规则、费用分摊单、费用分摊明细、
--   行政费用预算、预算调整记录、预算流水建表（6 张表）
--   1. gad_expense_allocation_rule       GAD行政费用分摊方案
--   2. gad_expense_allocation            GAD行政费用分摊单
--   3. gad_expense_allocation_line       GAD行政费用分摊明细
--   4. gad_expense_budget                GAD行政费用预算
--   5. gad_expense_budget_adjustment     GAD行政费用预算调整记录
--   6. gad_expense_budget_transaction    GAD行政费用预算流水
--
-- 建表语句与 deploy/gad/02-DDL/原文/批次11-GAD-10行政费用管理.sql 保持一致（逐字摘录，未改动）。
-- 幂等：CREATE TABLE IF NOT EXISTS，可重复执行。
-- 回滚（仅回滚本批，注意先备份数据）：
--   DROP TABLE IF EXISTS gad_expense_budget_transaction;
--   DROP TABLE IF EXISTS gad_expense_budget_adjustment;
--   DROP TABLE IF EXISTS gad_expense_budget;
--   DROP TABLE IF EXISTS gad_expense_allocation_line;
--   DROP TABLE IF EXISTS gad_expense_allocation;
--   DROP TABLE IF EXISTS gad_expense_allocation_rule;
-- ============================================================

SET NAMES utf8mb4;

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
