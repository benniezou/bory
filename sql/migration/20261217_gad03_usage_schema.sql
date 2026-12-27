-- ============================================================
-- GAD-03 办公资源管理 批次4D：共享预约/借用/维护/检查/异常建表（7 张表）
--   1. gad_resource_booking           GAD共享办公资源预约
--   2. gad_resource_loan              GAD办公资源借用单
--   3. gad_resource_loan_line         GAD办公资源借用明细
--   4. gad_resource_maintenance       GAD办公资源维护任务
--   5. gad_resource_maintenance_line  GAD办公资源维护项目明细
--   6. gad_resource_inspection        GAD办公资源检查记录
--   7. gad_resource_exception         GAD办公资源异常记录
--
-- 建表语句与 deploy/gad/02-DDL/原文/批次04-GAD-03办公资源管理.sql 保持一致（逐字摘录，未作改动）。
-- 幂等：CREATE TABLE IF NOT EXISTS，可重复执行。
-- 回滚（仅回滚本批，注意先备份数据）：
--   DROP TABLE IF EXISTS gad_resource_exception;
--   DROP TABLE IF EXISTS gad_resource_inspection;
--   DROP TABLE IF EXISTS gad_resource_maintenance_line;
--   DROP TABLE IF EXISTS gad_resource_maintenance;
--   DROP TABLE IF EXISTS gad_resource_loan_line;
--   DROP TABLE IF EXISTS gad_resource_loan;
--   DROP TABLE IF EXISTS gad_resource_booking;
-- ============================================================

SET NAMES utf8mb4;

-- ---------------------------------------------------------
-- 27. 共享办公资源预约
-- 共享设施使用预约；预约不直接改变资源主状态
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_resource_booking (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    booking_no          VARCHAR(64)  NOT NULL COMMENT '预约单号',
    resource_id         BIGINT       NOT NULL COMMENT '共享资源ID',
    applicant_id        BIGINT       NOT NULL COMMENT '申请人',
    applicant_dept_id   BIGINT       DEFAULT NULL COMMENT '申请部门',
    booking_purpose     VARCHAR(1000) NOT NULL COMMENT '预约用途',
    start_at            DATETIME     NOT NULL COMMENT '预约开始时间',
    end_at              DATETIME     NOT NULL COMMENT '预约结束时间',
    booking_qty         DECIMAL(18,4) NOT NULL DEFAULT 1 COMMENT '预约数量',
    attendee_count      INT          DEFAULT NULL COMMENT '使用人数',
    status              VARCHAR(24)  NOT NULL DEFAULT 'DRAFT'
                                    COMMENT 'DRAFT/SUBMITTED/CONFIRMED/REJECTED/CANCELLED/IN_USE/COMPLETED/NO_SHOW',
    submitted_at        DATETIME     DEFAULT NULL COMMENT '提交时间',
    confirmed_by        BIGINT       DEFAULT NULL COMMENT '确认人',
    confirmed_at        DATETIME     DEFAULT NULL COMMENT '确认时间',
    checked_in_at       DATETIME     DEFAULT NULL COMMENT '实际开始使用时间',
    checked_out_at      DATETIME     DEFAULT NULL COMMENT '实际结束使用时间',
    cancel_reason       VARCHAR(500) DEFAULT NULL COMMENT '取消原因',
    rule_version        INT          DEFAULT NULL COMMENT '预约规则版本快照',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                    ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_resource_booking_no (company_id, booking_no),
    KEY idx_gad_resource_booking_resource_time (resource_id, start_at, end_at, status),
    KEY idx_gad_resource_booking_applicant (applicant_id, start_at),
    KEY idx_gad_resource_booking_company_status (company_id, status, start_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD共享办公资源预约';

-- ---------------------------------------------------------
-- 28. 办公资源借用单
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_resource_loan (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    loan_no             VARCHAR(64)  NOT NULL COMMENT '借用单号',
    borrower_id         BIGINT       NOT NULL COMMENT '借用人',
    borrower_dept_id    BIGINT       DEFAULT NULL COMMENT '借用部门',
    loan_purpose        VARCHAR(1000) NOT NULL COMMENT '借用用途',
    expected_return_at  DATETIME     NOT NULL COMMENT '预计归还时间',
    actual_return_at    DATETIME     DEFAULT NULL COMMENT '实际归还时间',
    status              VARCHAR(24)  NOT NULL DEFAULT 'DRAFT'
                                    COMMENT 'DRAFT/SUBMITTED/CONFIRMED/REJECTED/BORROWED/PARTIAL_RETURN/RETURNED/OVERDUE/CANCELLED',
    submitted_at        DATETIME     DEFAULT NULL COMMENT '提交时间',
    confirmed_by        BIGINT       DEFAULT NULL COMMENT '借出确认人',
    confirmed_at        DATETIME     DEFAULT NULL COMMENT '借出确认时间',
    return_confirmed_by BIGINT      DEFAULT NULL COMMENT '归还验收人',
    return_confirmed_at DATETIME     DEFAULT NULL COMMENT '归还验收时间',
    rule_version        INT          DEFAULT NULL COMMENT '借用规则版本',
    remark              VARCHAR(500) DEFAULT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_resource_loan_no (company_id, loan_no),
    KEY idx_gad_resource_loan_borrower (borrower_id, status, expected_return_at),
    KEY idx_gad_resource_loan_company_status (company_id, status, expected_return_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD办公资源借用单';

-- ---------------------------------------------------------
-- 29. 办公资源借用明细
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_resource_loan_line (
    id                  BIGINT       NOT NULL COMMENT '主键',
    loan_id             BIGINT       NOT NULL COMMENT '借用单ID',
    line_no             INT          NOT NULL COMMENT '行号',
    resource_id         BIGINT       NOT NULL COMMENT '资源ID',
    allocation_id       BIGINT       DEFAULT NULL COMMENT '原分配关系ID',
    loan_qty            DECIMAL(18,4) NOT NULL DEFAULT 1 COMMENT '借用数量',
    returned_qty        DECIMAL(18,4) NOT NULL DEFAULT 0 COMMENT '已归还数量',
    condition_before    VARCHAR(1000) DEFAULT NULL COMMENT '借出前状况',
    condition_after     VARCHAR(1000) DEFAULT NULL COMMENT '归还后状况',
    line_status         VARCHAR(24)  NOT NULL DEFAULT 'PENDING'
                                    COMMENT 'PENDING/BORROWED/PARTIAL_RETURN/RETURNED/OVERDUE',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                    ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_resource_loan_line (loan_id, line_no),
    KEY idx_gad_resource_loan_line_resource (resource_id, line_status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD办公资源借用明细';

-- ---------------------------------------------------------
-- 30. 办公资源维护任务
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_resource_maintenance (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    maintenance_no      VARCHAR(64)  NOT NULL COMMENT '维护单号',
    resource_id         BIGINT       NOT NULL COMMENT '资源ID',
    maintenance_type    VARCHAR(24)  NOT NULL COMMENT 'PREVENTIVE/REPAIR/INSPECTION/CALIBRATION/OTHER',
    source_type         VARCHAR(24)  NOT NULL COMMENT 'SCHEDULED/TEMPORARY/FAULT',
    plan_start_at       DATETIME     DEFAULT NULL COMMENT '计划开始时间',
    plan_end_at         DATETIME     DEFAULT NULL COMMENT '计划结束时间',
    actual_start_at     DATETIME     DEFAULT NULL COMMENT '实际开始时间',
    actual_end_at       DATETIME     DEFAULT NULL COMMENT '实际结束时间',
    provider_id         BIGINT       DEFAULT NULL COMMENT '行政服务商ID',
    responsible_id      BIGINT       DEFAULT NULL COMMENT '责任人',
    maintenance_content VARCHAR(2000) DEFAULT NULL COMMENT '维护内容',
    result_description  VARCHAR(2000) DEFAULT NULL COMMENT '维护结果',
    cost_amount         DECIMAL(18,2) DEFAULT NULL COMMENT '维护费用',
    currency_code       VARCHAR(8)   DEFAULT NULL COMMENT '币种',
    status              VARCHAR(24)  NOT NULL DEFAULT 'DRAFT'
                                    COMMENT 'DRAFT/PLANNED/PROCESSING/WAIT_ACCEPTANCE/COMPLETED/CANCELLED',
    accepted_by         BIGINT       DEFAULT NULL COMMENT '验收人',
    accepted_at         DATETIME     DEFAULT NULL COMMENT '验收时间',
    rule_version        INT          DEFAULT NULL COMMENT '维护规则版本',
    created_by          BIGINT       DEFAULT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                    ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_resource_maintenance_no (company_id, maintenance_no),
    KEY idx_gad_resource_maintenance_resource (company_id, resource_id, status),
    KEY idx_gad_resource_maintenance_plan (company_id, plan_start_at, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD办公资源维护任务';

-- ---------------------------------------------------------
-- 31. 办公资源维护明细/项目
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_resource_maintenance_line (
    id                  BIGINT       NOT NULL COMMENT '主键',
    maintenance_id      BIGINT       NOT NULL COMMENT '维护任务ID',
    line_no             INT          NOT NULL COMMENT '行号',
    item_code           VARCHAR(64)  NOT NULL COMMENT '维护项目编码',
    item_name           VARCHAR(128) NOT NULL COMMENT '维护项目名称',
    standard_desc       VARCHAR(1000) DEFAULT NULL COMMENT '标准要求',
    result_desc         VARCHAR(1000) DEFAULT NULL COMMENT '实际结果',
    result_status       VARCHAR(20)  DEFAULT NULL COMMENT 'PASS/FAIL/NA',
    cost_amount         DECIMAL(18,2) DEFAULT NULL COMMENT '项目费用',
    remark              VARCHAR(500) DEFAULT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_resource_maintenance_line (maintenance_id, line_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD办公资源维护项目明细';

-- ---------------------------------------------------------
-- 32. 办公资源检查记录
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_resource_inspection (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    inspection_no       VARCHAR(64)  NOT NULL COMMENT '检查单号',
    resource_id         BIGINT       NOT NULL COMMENT '资源ID',
    inspection_type     VARCHAR(24)  NOT NULL COMMENT 'PERIODIC/TEMPORARY/SAFETY/OTHER',
    planned_at          DATETIME     DEFAULT NULL COMMENT '计划检查时间',
    inspected_at        DATETIME     DEFAULT NULL COMMENT '实际检查时间',
    inspector_id        BIGINT       NOT NULL COMMENT '检查人',
    result_status       VARCHAR(20)  NOT NULL COMMENT 'PASS/FAIL/CONDITIONAL',
    finding_description VARCHAR(2000) DEFAULT NULL COMMENT '检查发现',
    corrective_action   VARCHAR(2000) DEFAULT NULL COMMENT '整改措施',
    next_inspection_at  DATETIME     DEFAULT NULL COMMENT '下次检查时间',
    rule_version        INT          DEFAULT NULL COMMENT '检查规则版本',
    status              VARCHAR(20)  NOT NULL DEFAULT 'COMPLETED'
                                    COMMENT 'PLANNED/PROCESSING/COMPLETED/CANCELLED',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_resource_inspection_no (company_id, inspection_no),
    KEY idx_gad_resource_inspection_resource (company_id, resource_id, inspected_at),
    KEY idx_gad_resource_inspection_next (company_id, next_inspection_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD办公资源检查记录';

-- ---------------------------------------------------------
-- 33. 办公资源异常记录
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_resource_exception (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    exception_no        VARCHAR(64)  NOT NULL COMMENT '异常编号',
    resource_id         BIGINT       NOT NULL COMMENT '资源ID',
    exception_type      VARCHAR(32)  NOT NULL COMMENT 'DAMAGE/LOSS/FAULT/LOCATION/OWNERSHIP/OVERDUE/OTHER',
    severity            VARCHAR(16)  NOT NULL DEFAULT 'MEDIUM'
                                    COMMENT 'LOW/MEDIUM/HIGH/CRITICAL',
    description         VARCHAR(2000) NOT NULL COMMENT '异常描述',
    occurred_at         DATETIME     DEFAULT NULL COMMENT '发生时间',
    reported_by         BIGINT       NOT NULL COMMENT '报告人',
    status              VARCHAR(24)  NOT NULL DEFAULT 'OPEN'
                                    COMMENT 'OPEN/ASSIGNED/PROCESSING/RESOLVED/CLOSED',
    assigned_to         BIGINT       DEFAULT NULL COMMENT '处理责任人',
    resolution          VARCHAR(2000) DEFAULT NULL COMMENT '处理结果',
    resolved_by         BIGINT       DEFAULT NULL COMMENT '解决人',
    resolved_at         DATETIME     DEFAULT NULL COMMENT '解决时间',
    verified_by         BIGINT       DEFAULT NULL COMMENT '复核人',
    verified_at         DATETIME     DEFAULT NULL COMMENT '复核时间',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_resource_exception_no (company_id, exception_no),
    KEY idx_gad_resource_exception_resource (company_id, resource_id, status),
    KEY idx_gad_resource_exception_status (company_id, status, severity, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD办公资源异常记录';
