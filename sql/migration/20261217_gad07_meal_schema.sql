-- ============================================================
-- GAD-07 员工餐厅 批次7B：餐饮补贴、就餐记录、冲销、导入批次建表（7 张表）
--   1. gad_canteen_subsidy_rule          GAD餐饮补贴标准
--   2. gad_canteen_employee_subsidy      GAD员工餐饮补贴资格
--   3. gad_canteen_meal_record           GAD员工就餐记录
--   4. gad_canteen_meal_record_line      GAD员工就餐记录菜品明细
--   5. gad_canteen_meal_reversal         GAD员工就餐消费冲销记录
--   6. gad_canteen_meal_import_batch     GAD餐厅就餐记录导入批次
--   7. gad_canteen_meal_import_line      GAD餐厅就餐记录导入明细
--
-- 建表语句与 deploy/gad/02-DDL/原文/批次08-GAD-07员工餐厅.sql 保持一致（逐字摘录，未改动）。
-- 幂等：CREATE TABLE IF NOT EXISTS，可重复执行。
-- 回滚（仅回滚本批，注意先备份数据）：
--   DROP TABLE IF EXISTS gad_canteen_meal_import_line;
--   DROP TABLE IF EXISTS gad_canteen_meal_import_batch;
--   DROP TABLE IF EXISTS gad_canteen_meal_reversal;
--   DROP TABLE IF EXISTS gad_canteen_meal_record_line;
--   DROP TABLE IF EXISTS gad_canteen_meal_record;
--   DROP TABLE IF EXISTS gad_canteen_employee_subsidy;
--   DROP TABLE IF EXISTS gad_canteen_subsidy_rule;
-- ============================================================

SET NAMES utf8mb4;

-- ---------------------------------------------------------
-- 11. 餐饮补贴标准
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_canteen_subsidy_rule (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    subsidy_code        VARCHAR(64)  NOT NULL COMMENT '补贴标准编码',
    subsidy_name        VARCHAR(128) NOT NULL COMMENT '补贴标准名称',
    employee_type      VARCHAR(32)  DEFAULT NULL COMMENT '适用员工类型',
    department_id       BIGINT       DEFAULT NULL COMMENT '适用部门ID',
    meal_period_id      BIGINT       DEFAULT NULL COMMENT '适用餐次ID',
    subsidy_method      VARCHAR(24)  NOT NULL COMMENT 'FIXED_AMOUNT/RATE/FULL_SUBSIDY',
    subsidy_amount      DECIMAL(18,2) DEFAULT NULL COMMENT '固定补贴金额',
    subsidy_rate        DECIMAL(8,4) DEFAULT NULL COMMENT '补贴比例',
    max_subsidy_amount  DECIMAL(18,2) DEFAULT NULL COMMENT '单次补贴上限',
    currency_code       VARCHAR(8)   NOT NULL COMMENT '币种',
    effective_from      DATE         NOT NULL COMMENT '生效日期',
    effective_to        DATE         DEFAULT NULL COMMENT '失效日期',
    status              VARCHAR(20)  NOT NULL DEFAULT 'DRAFT'
                                    COMMENT 'DRAFT/ACTIVE/INACTIVE',
    created_by          BIGINT       NOT NULL COMMENT '创建人',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                    ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_canteen_subsidy_rule (company_id, subsidy_code),
    KEY idx_gad_canteen_subsidy_scope (company_id, employee_type, department_id, meal_period_id),
    KEY idx_gad_canteen_subsidy_period (status, effective_from, effective_to)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD餐饮补贴标准';
-- ---------------------------------------------------------
-- 12. 员工餐饮补贴资格
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_canteen_employee_subsidy (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    employee_id         BIGINT       NOT NULL COMMENT 'HRM员工ID',
    employee_name       VARCHAR(128) NOT NULL COMMENT '员工姓名快照',
    subsidy_rule_id     BIGINT       NOT NULL COMMENT '补贴标准ID',
    valid_from          DATE         NOT NULL COMMENT '生效日期',
    valid_to            DATE         DEFAULT NULL COMMENT '失效日期',
    subsidy_status      VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE'
                                    COMMENT 'ACTIVE/SUSPENDED/EXPIRED/REVOKED',
    source_type         VARCHAR(24)  NOT NULL DEFAULT 'MANUAL'
                                    COMMENT 'MANUAL/HR_EVENT/IMPORT',
    confirmed_by        BIGINT       DEFAULT NULL COMMENT '确认人',
    confirmed_at        DATETIME     DEFAULT NULL COMMENT '确认时间',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                    ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_gad_canteen_employee_subsidy (company_id, employee_id, subsidy_status),
    KEY idx_gad_canteen_employee_subsidy_rule (subsidy_rule_id, valid_from, valid_to)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD员工餐饮补贴资格';
-- ---------------------------------------------------------
-- 13. 员工就餐记录
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_canteen_meal_record (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    meal_record_no      VARCHAR(64)  NOT NULL COMMENT '就餐记录编号',
    canteen_id          BIGINT       NOT NULL COMMENT '餐厅ID',
    service_plan_id     BIGINT       DEFAULT NULL COMMENT '供餐计划ID',
    meal_period_id      BIGINT       NOT NULL COMMENT '餐次ID',
    employee_id         BIGINT       DEFAULT NULL COMMENT 'HRM员工ID，非员工就餐可为空',
    employee_name       VARCHAR(128) DEFAULT NULL COMMENT '就餐人姓名快照',
    department_id       BIGINT       DEFAULT NULL COMMENT '部门ID快照',
    diner_type          VARCHAR(24)  NOT NULL DEFAULT 'EMPLOYEE'
                                    COMMENT 'EMPLOYEE/VISITOR/CONTRACTOR/OTHER',
    meal_method         VARCHAR(24)  NOT NULL DEFAULT 'DINE_IN'
                                    COMMENT 'DINE_IN/TAKEAWAY',
    meal_at             DATETIME     NOT NULL COMMENT '就餐时间',
    quantity            DECIMAL(18,4) NOT NULL DEFAULT 1 COMMENT '就餐份数',
    gross_amount        DECIMAL(18,2) NOT NULL DEFAULT 0 COMMENT '原始金额',
    subsidy_amount      DECIMAL(18,2) NOT NULL DEFAULT 0 COMMENT '补贴金额',
    payable_amount      DECIMAL(18,2) NOT NULL DEFAULT 0 COMMENT '个人应付金额',
    currency_code       VARCHAR(8)   NOT NULL COMMENT '币种',
    payment_method      VARCHAR(24)  DEFAULT NULL COMMENT 'CASH/CARD/ACCOUNT/OTHER',
    external_record_no  VARCHAR(128) DEFAULT NULL COMMENT '外部消费流水号',
    record_source       VARCHAR(24)  NOT NULL DEFAULT 'MANUAL'
                                    COMMENT 'MANUAL/DEVICE/IMPORT/API',
    record_status       VARCHAR(20)  NOT NULL DEFAULT 'NORMAL'
                                    COMMENT 'NORMAL/REVERSED/VOID',
    recorded_by         BIGINT       DEFAULT NULL COMMENT '记录操作人',
    recorded_at         DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    remark              VARCHAR(1000) DEFAULT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_canteen_meal_record_no (company_id, meal_record_no),
    UNIQUE KEY uk_gad_canteen_external_record (company_id, record_source, external_record_no),
    KEY idx_gad_canteen_meal_employee (company_id, employee_id, meal_at),
    KEY idx_gad_canteen_meal_period (canteen_id, meal_period_id, meal_at),
    KEY idx_gad_canteen_meal_status (company_id, record_status, meal_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD员工就餐记录';
-- ---------------------------------------------------------
-- 14. 就餐记录菜品明细
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_canteen_meal_record_line (
    id                  BIGINT       NOT NULL COMMENT '主键',
    meal_record_id      BIGINT       NOT NULL COMMENT '就餐记录ID',
    line_no             INT          NOT NULL COMMENT '行号',
    dish_id             BIGINT       DEFAULT NULL COMMENT '菜品ID',
    dish_code_snapshot  VARCHAR(64)  DEFAULT NULL COMMENT '菜品编码快照',
    dish_name_snapshot  VARCHAR(128) NOT NULL COMMENT '菜品名称快照',
    quantity            DECIMAL(18,4) NOT NULL DEFAULT 1 COMMENT '数量',
    unit_price          DECIMAL(18,2) NOT NULL DEFAULT 0 COMMENT '单价',
    gross_amount        DECIMAL(18,2) NOT NULL DEFAULT 0 COMMENT '金额',
    subsidy_amount      DECIMAL(18,2) NOT NULL DEFAULT 0 COMMENT '补贴金额',
    payable_amount      DECIMAL(18,2) NOT NULL DEFAULT 0 COMMENT '应付金额',
    currency_code       VARCHAR(8)   NOT NULL COMMENT '币种',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_canteen_meal_record_line (meal_record_id, line_no),
    KEY idx_gad_canteen_meal_record_dish (dish_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD员工就餐记录菜品明细';
-- ---------------------------------------------------------
-- 15. 就餐消费冲销记录
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_canteen_meal_reversal (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    reversal_no         VARCHAR(64)  NOT NULL COMMENT '冲销单号',
    meal_record_id      BIGINT       NOT NULL COMMENT '原就餐记录ID',
    reversal_amount    DECIMAL(18,2) NOT NULL COMMENT '冲销金额',
    currency_code       VARCHAR(8)   NOT NULL COMMENT '币种',
    reversal_reason     VARCHAR(1000) NOT NULL COMMENT '冲销原因',
    reversal_status     VARCHAR(20)  NOT NULL DEFAULT 'CONFIRMED'
                                    COMMENT 'DRAFT/CONFIRMED/CANCELLED',
    confirmed_by        BIGINT       NOT NULL COMMENT '确认人',
    confirmed_at        DATETIME     NOT NULL COMMENT '确认时间',
    created_by          BIGINT       NOT NULL COMMENT '申请人',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_canteen_meal_reversal (company_id, reversal_no),
    KEY idx_gad_canteen_meal_reversal_record (meal_record_id, reversal_status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD员工就餐消费冲销记录';
-- ---------------------------------------------------------
-- 16. 就餐设备/外部系统导入批次
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_canteen_meal_import_batch (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    batch_no            VARCHAR(64)  NOT NULL COMMENT '导入批次号',
    canteen_id          BIGINT       NOT NULL COMMENT '餐厅ID',
    source_system       VARCHAR(64)  NOT NULL COMMENT '来源系统',
    file_relation_id    BIGINT       DEFAULT NULL COMMENT '导入文件附件关系ID',
    total_count         INT          NOT NULL DEFAULT 0 COMMENT '总记录数',
    success_count       INT          NOT NULL DEFAULT 0 COMMENT '成功数',
    failure_count       INT          NOT NULL DEFAULT 0 COMMENT '失败数',
    batch_status        VARCHAR(24)  NOT NULL DEFAULT 'UPLOADED'
                                    COMMENT 'UPLOADED/PRECHECKED/CONFIRMED/PROCESSING/COMPLETED/FAILED/CANCELLED',
    uploaded_by         BIGINT       NOT NULL COMMENT '上传人',
    uploaded_at         DATETIME     NOT NULL COMMENT '上传时间',
    confirmed_by        BIGINT       DEFAULT NULL COMMENT '确认人',
    confirmed_at        DATETIME     DEFAULT NULL COMMENT '确认时间',
    completed_at        DATETIME     DEFAULT NULL COMMENT '完成时间',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_canteen_meal_import_batch (company_id, batch_no),
    KEY idx_gad_canteen_meal_import_status (company_id, batch_status, uploaded_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD餐厅就餐记录导入批次';
-- ---------------------------------------------------------
-- 17. 就餐记录导入明细
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_canteen_meal_import_line (
    id                  BIGINT       NOT NULL COMMENT '主键',
    batch_id            BIGINT       NOT NULL COMMENT '导入批次ID',
    line_no             INT          NOT NULL COMMENT '原始行号',
    source_record_no    VARCHAR(128) DEFAULT NULL COMMENT '来源流水号',
    source_snapshot     JSON         NOT NULL COMMENT '原始记录快照',
    normalized_snapshot JSON         DEFAULT NULL COMMENT '标准化记录快照',
    target_meal_record_id BIGINT      DEFAULT NULL COMMENT '生成就餐记录ID',
    line_status         VARCHAR(24)  NOT NULL DEFAULT 'PENDING'
                                    COMMENT 'PENDING/VALID/INVALID/IMPORTED/SKIPPED',
    error_message       VARCHAR(2000) DEFAULT NULL COMMENT '错误信息',
    idempotency_key     VARCHAR(128) NOT NULL COMMENT '明细幂等键',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                    ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_canteen_meal_import_line (batch_id, line_no),
    UNIQUE KEY uk_gad_canteen_meal_import_idempotency (idempotency_key),
    KEY idx_gad_canteen_meal_import_line_status (batch_id, line_status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD餐厅就餐记录导入明细';
