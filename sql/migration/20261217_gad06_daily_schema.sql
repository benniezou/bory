-- ============================================================
-- GAD-06 宿舍管理 批次6E：宿舍访客登记 / 宿舍公共区域使用记录 /
--                         宿舍业务异常记录 / 宿舍统计快照 表结构
--   来源：deploy/gad/02-DDL/原文/批次07-GAD-06宿舍管理.sql（第 751-850、870-895 行）
--     * 27. 宿舍访客登记            gad_dormitory_visitor
--     * 28. 宿舍公共区域使用记录    gad_dormitory_common_area_usage
--     * 29. 宿舍业务异常记录        gad_dormitory_exception
--     * 31. 宿舍统计快照            gad_dormitory_statistics_snapshot
--   （第 30 张 gad_dormitory_business_history 已随 6A 基础批次落地，本批不重复建表）
--   DDL 与原文完全一致（含注释、默认值、索引、ENGINE/CHARSET/COLLATE）。
--
-- 幂等：CREATE TABLE IF NOT EXISTS，可重复执行。
-- 回滚（仅回滚本批）：
--   DROP TABLE IF EXISTS gad_dormitory_statistics_snapshot;
--   DROP TABLE IF EXISTS gad_dormitory_exception;
--   DROP TABLE IF EXISTS gad_dormitory_common_area_usage;
--   DROP TABLE IF EXISTS gad_dormitory_visitor;
-- ============================================================

SET NAMES utf8mb4;

-- ---------------------------------------------------------
-- 27. 宿舍访客登记
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_dormitory_visitor (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    visitor_record_no   VARCHAR(64)  NOT NULL COMMENT '宿舍访客登记编号',
    resident_employee_id BIGINT      NOT NULL COMMENT '被访住宿员工HRM ID',
    visitor_name        VARCHAR(128) NOT NULL COMMENT '访客姓名',
    visitor_mobile      VARCHAR(64)  DEFAULT NULL COMMENT '访客联系电话',
    visitor_org         VARCHAR(255) DEFAULT NULL COMMENT '访客单位',
    relationship_desc   VARCHAR(128) DEFAULT NULL COMMENT '与住宿员工关系',
    building_id         BIGINT       NOT NULL COMMENT '楼栋ID',
    room_id             BIGINT       NOT NULL COMMENT '被访房间ID',
    visit_reason        VARCHAR(1000) DEFAULT NULL COMMENT '来访事由',
    expected_arrival_at DATETIME     DEFAULT NULL COMMENT '预计到访时间',
    actual_arrival_at   DATETIME     DEFAULT NULL COMMENT '实际到访时间',
    actual_leave_at     DATETIME     DEFAULT NULL COMMENT '实际离开时间',
    status              VARCHAR(24)  NOT NULL DEFAULT 'REGISTERED'
                                    COMMENT 'REGISTERED/CONFIRMED/ARRIVED/LEFT/REJECTED/CANCELLED',
    confirmed_by        BIGINT       DEFAULT NULL COMMENT '人工确认人',
    confirmed_at        DATETIME     DEFAULT NULL COMMENT '确认时间',
    recorded_by         BIGINT       NOT NULL COMMENT '登记人',
    remark              VARCHAR(1000) DEFAULT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                    ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_dormitory_visitor_no (company_id, visitor_record_no),
    KEY idx_gad_dormitory_visitor_resident (resident_employee_id, actual_arrival_at),
    KEY idx_gad_dormitory_visitor_room (room_id, status, expected_arrival_at),
    KEY idx_gad_dormitory_visitor_company (company_id, status, actual_arrival_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD宿舍访客登记';

-- ---------------------------------------------------------
-- 28. 宿舍公共区域使用记录
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_dormitory_common_area_usage (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    usage_no            VARCHAR(64)  NOT NULL COMMENT '公共区域使用编号',
    building_id         BIGINT       NOT NULL COMMENT '楼栋ID',
    location_id         BIGINT       NOT NULL COMMENT '公共区域地点md_location.id',
    area_name           VARCHAR(128) NOT NULL COMMENT '区域名称',
    applicant_employee_id BIGINT     NOT NULL COMMENT '申请员工HRM ID',
    planned_start_at    DATETIME     NOT NULL COMMENT '计划开始时间',
    planned_end_at      DATETIME     NOT NULL COMMENT '计划结束时间',
    actual_start_at     DATETIME     DEFAULT NULL COMMENT '实际开始时间',
    actual_end_at       DATETIME     DEFAULT NULL COMMENT '实际结束时间',
    usage_purpose       VARCHAR(1000) DEFAULT NULL COMMENT '使用目的',
    status              VARCHAR(24)  NOT NULL DEFAULT 'SUBMITTED'
                                    COMMENT 'SUBMITTED/CONFIRMED/IN_USE/COMPLETED/REJECTED/CANCELLED',
    confirmed_by        BIGINT       DEFAULT NULL COMMENT '人工确认人',
    confirmed_at        DATETIME     DEFAULT NULL COMMENT '确认时间',
    remark              VARCHAR(1000) DEFAULT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                    ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_dormitory_common_area_usage (company_id, usage_no),
    KEY idx_gad_dormitory_common_area_period (location_id, planned_start_at, planned_end_at, status),
    KEY idx_gad_dormitory_common_area_employee (applicant_employee_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD宿舍公共区域使用记录';

-- ---------------------------------------------------------
-- 29. 宿舍业务异常记录
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_dormitory_exception (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    exception_no        VARCHAR(64)  NOT NULL COMMENT '异常编号',
    exception_type      VARCHAR(32)  NOT NULL COMMENT 'OVER_OCCUPANCY/DAMAGE/UNAUTHORIZED/OVERDUE/SAFETY/OTHER',
    source_type         VARCHAR(32)  DEFAULT NULL COMMENT 'APPLICATION/ALLOCATION/ROOM/MAINTENANCE/INSPECTION/FEE/OTHER',
    source_id           BIGINT       DEFAULT NULL COMMENT '来源业务ID',
    employee_id         BIGINT       DEFAULT NULL COMMENT '关联员工HRM ID',
    building_id         BIGINT       DEFAULT NULL COMMENT '楼栋ID',
    room_id             BIGINT       DEFAULT NULL COMMENT '房间ID',
    severity            VARCHAR(16)  NOT NULL DEFAULT 'MEDIUM'
                                    COMMENT 'LOW/MEDIUM/HIGH/CRITICAL',
    description         VARCHAR(2000) NOT NULL COMMENT '异常描述',
    occurred_at         DATETIME     NOT NULL COMMENT '发生时间',
    reported_by         BIGINT       NOT NULL COMMENT '报告人',
    assigned_to         BIGINT       DEFAULT NULL COMMENT '处理责任人',
    status              VARCHAR(24)  NOT NULL DEFAULT 'OPEN'
                                    COMMENT 'OPEN/PROCESSING/RESOLVED/CLOSED',
    resolution          VARCHAR(2000) DEFAULT NULL COMMENT '处理结果',
    resolved_by         BIGINT       DEFAULT NULL COMMENT '处理人',
    resolved_at         DATETIME     DEFAULT NULL COMMENT '处理时间',
    verified_by         BIGINT       DEFAULT NULL COMMENT '复核人',
    verified_at         DATETIME     DEFAULT NULL COMMENT '复核时间',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                    ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_dormitory_exception_no (company_id, exception_no),
    KEY idx_gad_dormitory_exception_source (source_type, source_id),
    KEY idx_gad_dormitory_exception_employee (employee_id, occurred_at),
    KEY idx_gad_dormitory_exception_status (company_id, status, severity, occurred_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD宿舍业务异常';

-- ---------------------------------------------------------
-- 31. 宿舍统计快照
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_dormitory_statistics_snapshot (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    snapshot_date       DATE         NOT NULL COMMENT '统计日期',
    building_id         BIGINT       DEFAULT NULL COMMENT '楼栋ID，NULL表示公司汇总',
    room_total          INT          NOT NULL DEFAULT 0 COMMENT '房间总数',
    bed_total           INT          NOT NULL DEFAULT 0 COMMENT '床位总数',
    bed_occupied        INT          NOT NULL DEFAULT 0 COMMENT '已入住床位',
    bed_reserved        INT          NOT NULL DEFAULT 0 COMMENT '已预留床位',
    bed_available       INT          NOT NULL DEFAULT 0 COMMENT '可用床位',
    bed_maintenance     INT          NOT NULL DEFAULT 0 COMMENT '维修床位',
    employee_count      INT          NOT NULL DEFAULT 0 COMMENT '住宿员工人数',
    occupancy_rate      DECIMAL(8,4) NOT NULL DEFAULT 0 COMMENT '入住率',
    monthly_fee_amount  DECIMAL(18,2) NOT NULL DEFAULT 0 COMMENT '当月费用金额',
    outstanding_amount  DECIMAL(18,2) NOT NULL DEFAULT 0 COMMENT '未结费用金额',
    exception_count     INT          NOT NULL DEFAULT 0 COMMENT '异常数量',
    generated_at        DATETIME     NOT NULL COMMENT '生成时间',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_dormitory_statistics (company_id, snapshot_date, building_id),
    KEY idx_gad_dormitory_statistics_date (company_id, snapshot_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD宿舍统计快照';
