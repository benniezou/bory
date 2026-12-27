-- ============================================================
-- GAD-10 行政费用管理 批次8C：财务交接批次、财务交接批次明细、财务对账记录、
--   行政费用异常记录、行政费用附件关联建表（5 张表）
--   1. gad_expense_finance_batch       GAD行政费用财务交接批次
--   2. gad_expense_finance_batch_line  GAD行政费用财务交接批次明细
--   3. gad_expense_reconciliation      GAD行政费用财务对账记录
--   4. gad_expense_exception           GAD行政费用异常记录
--   5. gad_expense_file                GAD行政费用附件关联
--
-- 建表语句与 deploy/gad/02-DDL/原文/批次11-GAD-10行政费用管理.sql 保持一致（逐字摘录，未改动）。
-- 幂等：CREATE TABLE IF NOT EXISTS，可重复执行。
-- 回滚（仅回滚本批，注意先备份数据）：
--   DROP TABLE IF EXISTS gad_expense_file;
--   DROP TABLE IF EXISTS gad_expense_exception;
--   DROP TABLE IF EXISTS gad_expense_reconciliation;
--   DROP TABLE IF EXISTS gad_expense_finance_batch_line;
--   DROP TABLE IF EXISTS gad_expense_finance_batch;
-- ============================================================

SET NAMES utf8mb4;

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
