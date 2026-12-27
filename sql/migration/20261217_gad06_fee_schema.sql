-- ============================================================
-- GAD-06 宿舍管理 批次6D：宿舍收费标准 / 宿舍费用账单 / 宿舍费用账单明细 /
--                         宿舍费用归集交接记录 表结构
--   来源：deploy/gad/02-DDL/原文/批次07-GAD-06宿舍管理.sql（第 631-750 行）
--     * 23. 宿舍收费标准            gad_dormitory_fee_rule
--     * 24. 宿舍费用账单            gad_dormitory_bill
--     * 25. 宿舍费用账单明细        gad_dormitory_bill_line
--     * 26. 宿舍费用归集交接记录    gad_dormitory_expense_sync_log
--   DDL 与原文完全一致（含注释、默认值、索引、ENGINE/CHARSET/COLLATE）。
--
-- 幂等：CREATE TABLE IF NOT EXISTS，可重复执行。
-- 回滚（仅回滚本批）：
--   DROP TABLE IF EXISTS gad_dormitory_expense_sync_log;
--   DROP TABLE IF EXISTS gad_dormitory_bill_line;
--   DROP TABLE IF EXISTS gad_dormitory_bill;
--   DROP TABLE IF EXISTS gad_dormitory_fee_rule;
-- ============================================================

SET NAMES utf8mb4;

-- ---------------------------------------------------------
-- 23. 宿舍收费标准
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_dormitory_fee_rule (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    rule_code           VARCHAR(64)  NOT NULL COMMENT '收费规则编码',
    rule_name           VARCHAR(128) NOT NULL COMMENT '收费规则名称',
    fee_type            VARCHAR(24)  NOT NULL COMMENT 'RENT/SERVICE/WATER/ELECTRIC/INTERNET/OTHER',
    building_id         BIGINT       DEFAULT NULL COMMENT '适用楼栋ID',
    room_type_id        BIGINT       DEFAULT NULL COMMENT '适用房型ID',
    room_id             BIGINT       DEFAULT NULL COMMENT '适用房间ID',
    charge_method       VARCHAR(24)  NOT NULL COMMENT 'MONTHLY/DAILY/FIXED/METERED',
    unit_price          DECIMAL(18,4) NOT NULL COMMENT '收费单价',
    unit_code           VARCHAR(32)  DEFAULT NULL COMMENT '计费单位',
    currency_code       VARCHAR(8)   NOT NULL COMMENT '币种',
    effective_from      DATE         NOT NULL COMMENT '生效日期',
    effective_to        DATE         DEFAULT NULL COMMENT '失效日期',
    status              VARCHAR(20)  NOT NULL DEFAULT 'DRAFT'
                                    COMMENT 'DRAFT/ACTIVE/INACTIVE',
    remark              VARCHAR(1000) DEFAULT NULL,
    created_by          BIGINT       NOT NULL COMMENT '创建人',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                    ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_dormitory_fee_rule (company_id, rule_code),
    KEY idx_gad_dormitory_fee_rule_scope (company_id, fee_type, building_id, room_type_id),
    KEY idx_gad_dormitory_fee_rule_period (status, effective_from, effective_to)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD宿舍收费标准';
-- ---------------------------------------------------------
-- 24. 宿舍费用账单
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_dormitory_bill (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    bill_no             VARCHAR(64)  NOT NULL COMMENT '账单编号',
    employee_id         BIGINT       NOT NULL COMMENT '员工HRM ID',
    employee_name       VARCHAR(128) NOT NULL COMMENT '员工姓名快照',
    allocation_id       BIGINT       NOT NULL COMMENT '入住分配ID',
    building_id         BIGINT       NOT NULL COMMENT '楼栋ID',
    room_id             BIGINT       NOT NULL COMMENT '房间ID',
    bed_id              BIGINT       NOT NULL COMMENT '床位ID',
    billing_period      VARCHAR(7)   NOT NULL COMMENT '账期YYYY-MM',
    billing_start_date  DATE         NOT NULL COMMENT '计费开始日期',
    billing_end_date    DATE         NOT NULL COMMENT '计费结束日期',
    total_amount        DECIMAL(18,2) NOT NULL DEFAULT 0 COMMENT '账单总金额',
    paid_amount         DECIMAL(18,2) NOT NULL DEFAULT 0 COMMENT '已支付金额',
    outstanding_amount  DECIMAL(18,2) NOT NULL DEFAULT 0 COMMENT '未结金额',
    currency_code       VARCHAR(8)   NOT NULL COMMENT '币种',
    bill_status         VARCHAR(24)  NOT NULL DEFAULT 'DRAFT'
                                    COMMENT 'DRAFT/CONFIRMED/ISSUED/PARTIAL_PAID/PAID/VOID',
    issued_at           DATETIME     DEFAULT NULL COMMENT '账单发布时间',
    confirmed_by        BIGINT       DEFAULT NULL COMMENT '人工确认人',
    confirmed_at        DATETIME     DEFAULT NULL COMMENT '确认时间',
    gad10_collect_status VARCHAR(20) NOT NULL DEFAULT 'PENDING'
                                    COMMENT 'PENDING/SYNCED/FAILED/REVERSED',
    gad10_expense_id    BIGINT       DEFAULT NULL COMMENT 'GAD-10费用记录ID',
    gad10_synced_at     DATETIME     DEFAULT NULL COMMENT '归集时间',
    remark              VARCHAR(1000) DEFAULT NULL,
    created_by          BIGINT       NOT NULL COMMENT '创建人',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                    ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_dormitory_bill_no (company_id, bill_no),
    UNIQUE KEY uk_gad_dormitory_bill_period (company_id, allocation_id, billing_period),
    KEY idx_gad_dormitory_bill_employee (employee_id, billing_period, bill_status),
    KEY idx_gad_dormitory_bill_collect (company_id, gad10_collect_status, billing_period)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD宿舍费用账单';
-- ---------------------------------------------------------
-- 25. 宿舍费用账单明细
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_dormitory_bill_line (
    id                  BIGINT       NOT NULL COMMENT '主键',
    bill_id             BIGINT       NOT NULL COMMENT '账单ID',
    line_no             INT          NOT NULL COMMENT '行号',
    fee_type            VARCHAR(24)  NOT NULL COMMENT 'RENT/SERVICE/WATER/ELECTRIC/INTERNET/OTHER',
    fee_rule_id         BIGINT       DEFAULT NULL COMMENT '收费规则ID',
    fee_description     VARCHAR(500) DEFAULT NULL COMMENT '费用说明',
    quantity            DECIMAL(18,4) NOT NULL DEFAULT 1 COMMENT '计费数量',
    unit_code           VARCHAR(32)  DEFAULT NULL COMMENT '计费单位',
    unit_price          DECIMAL(18,4) NOT NULL DEFAULT 0 COMMENT '单价',
    amount              DECIMAL(18,2) NOT NULL COMMENT '金额',
    currency_code       VARCHAR(8)   NOT NULL COMMENT '币种',
    usage_start_date    DATE         DEFAULT NULL COMMENT '使用开始日期',
    usage_end_date      DATE         DEFAULT NULL COMMENT '使用结束日期',
    calculation_snapshot JSON        DEFAULT NULL COMMENT '费用计算依据快照',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_dormitory_bill_line (bill_id, line_no),
    KEY idx_gad_dormitory_bill_line_type (fee_type, fee_rule_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD宿舍费用账单明细';
-- ---------------------------------------------------------
-- 26. 宿舍费用归集交接记录
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_dormitory_expense_sync_log (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    bill_id             BIGINT       NOT NULL COMMENT '宿舍账单ID',
    sync_key            VARCHAR(128) NOT NULL COMMENT '归集幂等键',
    target_module       VARCHAR(32)  NOT NULL DEFAULT 'GAD-10',
    target_record_id    BIGINT       DEFAULT NULL COMMENT 'GAD-10目标费用记录ID',
    payload_snapshot    JSON         NOT NULL COMMENT '归集数据快照',
    sync_status         VARCHAR(20)  NOT NULL DEFAULT 'PENDING'
                                    COMMENT 'PENDING/SUCCESS/FAILED/REVERSED',
    attempt_count       INT          NOT NULL DEFAULT 0 COMMENT '尝试次数',
    last_attempt_at     DATETIME     DEFAULT NULL COMMENT '最近尝试时间',
    result_message      VARCHAR(2000) DEFAULT NULL COMMENT '处理结果',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                    ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_dormitory_expense_sync_key (company_id, sync_key),
    KEY idx_gad_dormitory_expense_sync_status (company_id, sync_status, created_at),
    KEY idx_gad_dormitory_expense_sync_bill (bill_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD宿舍费用归集交接记录';
