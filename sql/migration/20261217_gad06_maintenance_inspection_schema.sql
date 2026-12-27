-- ============================================================
-- GAD-06 宿舍管理 批次6C：宿舍维修申请、维修材料费用明细、
-- 宿舍检查计划、检查项目、检查执行记录、检查结果明细、整改任务（共 7 张表）
-- 表 DDL 逐字复制自 deploy/gad/02-DDL/原文/批次07-GAD-06宿舍管理.sql
-- ============================================================

SET NAMES utf8mb4;

-- ---------------------------------------------------------
-- 16. 宿舍维修申请
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_dormitory_maintenance (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    maintenance_no      VARCHAR(64)  NOT NULL COMMENT '维修单号',
    building_id         BIGINT       NOT NULL COMMENT '楼栋ID',
    room_id             BIGINT       DEFAULT NULL COMMENT '房间ID',
    facility_id         BIGINT       DEFAULT NULL COMMENT '宿舍设施ID',
    applicant_employee_id BIGINT     DEFAULT NULL COMMENT '报修员工HRM ID',
    applicant_name      VARCHAR(128) DEFAULT NULL COMMENT '报修人姓名快照',
    maintenance_type   VARCHAR(32)  NOT NULL COMMENT 'ELECTRIC/WATER/FURNITURE/NETWORK/BUILDING/OTHER',
    priority            VARCHAR(16)  NOT NULL DEFAULT 'NORMAL'
                                    COMMENT 'LOW/NORMAL/HIGH/URGENT',
    problem_description VARCHAR(2000) NOT NULL COMMENT '故障描述',
    reported_at         DATETIME     NOT NULL COMMENT '报修时间',
    assigned_to         BIGINT       DEFAULT NULL COMMENT '维修责任人',
    service_provider_id BIGINT       DEFAULT NULL COMMENT '供应商模块ID',
    planned_start_at    DATETIME     DEFAULT NULL COMMENT '计划维修时间',
    actual_start_at     DATETIME     DEFAULT NULL COMMENT '实际开始时间',
    completed_at        DATETIME     DEFAULT NULL COMMENT '完成时间',
    maintenance_result  VARCHAR(2000) DEFAULT NULL COMMENT '维修结果',
    estimated_cost      DECIMAL(18,2) DEFAULT NULL COMMENT '预计费用',
    actual_cost         DECIMAL(18,2) DEFAULT NULL COMMENT '实际费用',
    currency_code       VARCHAR(8)   DEFAULT NULL COMMENT '币种',
    status              VARCHAR(24)  NOT NULL DEFAULT 'REPORTED'
                                    COMMENT 'REPORTED/ASSIGNED/IN_PROGRESS/COMPLETED/VERIFIED/CANCELLED',
    verified_by         BIGINT       DEFAULT NULL COMMENT '验收人',
    verified_at         DATETIME     DEFAULT NULL COMMENT '验收时间',
    verification_result VARCHAR(20)  DEFAULT NULL COMMENT 'PASSED/FAILED',
    created_by          BIGINT       NOT NULL COMMENT '创建人',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                    ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_dormitory_maintenance_no (company_id, maintenance_no),
    KEY idx_gad_dormitory_maintenance_room (room_id, status),
    KEY idx_gad_dormitory_maintenance_building (company_id, building_id, status, reported_at),
    KEY idx_gad_dormitory_maintenance_assignee (assigned_to, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD宿舍维修申请';
-- ---------------------------------------------------------
-- 17. 宿舍维修材料与费用明细
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_dormitory_maintenance_line (
    id                  BIGINT       NOT NULL COMMENT '主键',
    maintenance_id      BIGINT       NOT NULL COMMENT '维修单ID',
    line_no             INT          NOT NULL COMMENT '行号',
    line_type           VARCHAR(20)  NOT NULL COMMENT 'MATERIAL/LABOR/SERVICE/OTHER',
    item_name           VARCHAR(255) NOT NULL COMMENT '项目名称',
    specification       VARCHAR(500) DEFAULT NULL COMMENT '规格说明',
    quantity            DECIMAL(18,4) NOT NULL DEFAULT 1 COMMENT '数量',
    unit_code           VARCHAR(32)  DEFAULT NULL COMMENT '单位',
    unit_price          DECIMAL(18,4) DEFAULT NULL COMMENT '单价',
    amount              DECIMAL(18,2) NOT NULL DEFAULT 0 COMMENT '金额',
    currency_code       VARCHAR(8)   DEFAULT NULL COMMENT '币种',
    supplier_id         BIGINT       DEFAULT NULL COMMENT '供应商模块ID',
    remark              VARCHAR(500) DEFAULT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_dormitory_maintenance_line (maintenance_id, line_no),
    KEY idx_gad_dormitory_maintenance_line_type (maintenance_id, line_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD宿舍维修费用明细';
-- ---------------------------------------------------------
-- 18. 宿舍卫生检查计划
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_dormitory_inspection_plan (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    plan_no             VARCHAR(64)  NOT NULL COMMENT '检查计划编号',
    plan_name           VARCHAR(255) NOT NULL COMMENT '计划名称',
    inspection_scope    VARCHAR(24)  NOT NULL COMMENT 'BUILDING/FLOOR/ROOM/ALL',
    building_id         BIGINT       DEFAULT NULL COMMENT '楼栋ID',
    floor_id            BIGINT       DEFAULT NULL COMMENT '楼层ID',
    room_id             BIGINT       DEFAULT NULL COMMENT '房间ID',
    inspection_type     VARCHAR(24)  NOT NULL DEFAULT 'HYGIENE'
                                    COMMENT 'HYGIENE/SAFETY/FACILITY/COMPREHENSIVE',
    frequency_type      VARCHAR(24)  NOT NULL DEFAULT 'MONTHLY'
                                    COMMENT 'DAILY/WEEKLY/MONTHLY/QUARTERLY/YEARLY/ONCE',
    planned_start_date  DATE         NOT NULL COMMENT '计划开始日期',
    planned_end_date    DATE         DEFAULT NULL COMMENT '计划结束日期',
    responsible_employee_id BIGINT   DEFAULT NULL COMMENT '责任员工HRM ID',
    status              VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE'
                                    COMMENT 'DRAFT/ACTIVE/SUSPENDED/CLOSED',
    remark              VARCHAR(1000) DEFAULT NULL,
    created_by          BIGINT       NOT NULL COMMENT '创建人',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                    ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_dormitory_inspection_plan (company_id, plan_no),
    KEY idx_gad_dormitory_inspection_plan_scope (company_id, inspection_scope, building_id, room_id),
    KEY idx_gad_dormitory_inspection_plan_status (company_id, status, planned_start_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD宿舍检查计划';
-- ---------------------------------------------------------
-- 19. 宿舍检查项目
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_dormitory_inspection_item (
    id                  BIGINT       NOT NULL COMMENT '主键',
    plan_id             BIGINT       NOT NULL COMMENT '检查计划ID',
    item_code           VARCHAR(64)  NOT NULL COMMENT '检查项目编码',
    item_name           VARCHAR(128) NOT NULL COMMENT '检查项目名称',
    item_category       VARCHAR(32)  NOT NULL COMMENT 'HYGIENE/SAFETY/FACILITY/ORDER/OTHER',
    check_description   VARCHAR(1000) DEFAULT NULL COMMENT '检查要求',
    scoring_enabled     TINYINT      NOT NULL DEFAULT 0 COMMENT '是否评分',
    max_score           DECIMAL(8,2) DEFAULT NULL COMMENT '最高分',
    required_flag       TINYINT      NOT NULL DEFAULT 1 COMMENT '是否必检',
    sort_order          INT          NOT NULL DEFAULT 0,
    status              VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                    ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_dormitory_inspection_item (plan_id, item_code),
    KEY idx_gad_dormitory_inspection_item_order (plan_id, sort_order)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD宿舍检查项目';
-- ---------------------------------------------------------
-- 20. 宿舍检查执行记录
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_dormitory_inspection (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    inspection_no       VARCHAR(64)  NOT NULL COMMENT '检查记录编号',
    plan_id             BIGINT       DEFAULT NULL COMMENT '检查计划ID',
    building_id         BIGINT       NOT NULL COMMENT '楼栋ID',
    floor_id            BIGINT       DEFAULT NULL COMMENT '楼层ID',
    room_id             BIGINT       DEFAULT NULL COMMENT '房间ID',
    inspection_type     VARCHAR(24)  NOT NULL COMMENT 'HYGIENE/SAFETY/FACILITY/COMPREHENSIVE',
    inspection_at       DATETIME     NOT NULL COMMENT '检查时间',
    inspector_employee_id BIGINT     NOT NULL COMMENT '检查人HRM ID',
    inspected_employee_id BIGINT    DEFAULT NULL COMMENT '被检查员工HRM ID',
    total_score         DECIMAL(8,2) DEFAULT NULL COMMENT '总分',
    inspection_result   VARCHAR(24)  NOT NULL DEFAULT 'PENDING'
                                    COMMENT 'PENDING/PASSED/FAILED/RECTIFICATION',
    overall_remark      VARCHAR(2000) DEFAULT NULL COMMENT '检查总体说明',
    verified_by         BIGINT       DEFAULT NULL COMMENT '复核人',
    verified_at         DATETIME     DEFAULT NULL COMMENT '复核时间',
    status              VARCHAR(20)  NOT NULL DEFAULT 'DRAFT'
                                    COMMENT 'DRAFT/COMPLETED/VERIFIED/CANCELLED',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                    ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_dormitory_inspection_no (company_id, inspection_no),
    KEY idx_gad_dormitory_inspection_room (room_id, inspection_at),
    KEY idx_gad_dormitory_inspection_plan (plan_id, inspection_at),
    KEY idx_gad_dormitory_inspection_result (company_id, inspection_result, inspection_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD宿舍检查执行记录';
-- ---------------------------------------------------------
-- 21. 宿舍检查结果明细
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_dormitory_inspection_result (
    id                  BIGINT       NOT NULL COMMENT '主键',
    inspection_id       BIGINT       NOT NULL COMMENT '检查记录ID',
    inspection_item_id  BIGINT       NOT NULL COMMENT '检查项目ID',
    item_name_snapshot  VARCHAR(128) NOT NULL COMMENT '检查项目名称快照',
    result_value        VARCHAR(32)  NOT NULL COMMENT 'PASS/FAIL/NA',
    score               DECIMAL(8,2) DEFAULT NULL COMMENT '评分',
    finding_description VARCHAR(2000) DEFAULT NULL COMMENT '问题描述',
    rectification_required TINYINT   NOT NULL DEFAULT 0 COMMENT '是否需要整改',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_dormitory_inspection_result (inspection_id, inspection_item_id),
    KEY idx_gad_dormitory_inspection_result_value (inspection_id, result_value)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD宿舍检查结果明细';
-- ---------------------------------------------------------
-- 22. 宿舍整改任务
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_dormitory_rectification (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    rectification_no    VARCHAR(64)  NOT NULL COMMENT '整改任务编号',
    inspection_id       BIGINT       NOT NULL COMMENT '来源检查记录ID',
    inspection_result_id BIGINT      DEFAULT NULL COMMENT '来源检查明细ID',
    building_id         BIGINT       NOT NULL COMMENT '楼栋ID',
    room_id             BIGINT       DEFAULT NULL COMMENT '房间ID',
    issue_description   VARCHAR(2000) NOT NULL COMMENT '问题描述',
    corrective_action   VARCHAR(2000) DEFAULT NULL COMMENT '整改要求',
    responsible_employee_id BIGINT   DEFAULT NULL COMMENT '整改责任员工HRM ID',
    due_date            DATE         DEFAULT NULL COMMENT '整改期限',
    completed_at        DATETIME     DEFAULT NULL COMMENT '完成时间',
    completion_note     VARCHAR(2000) DEFAULT NULL COMMENT '整改完成说明',
    verified_by         BIGINT       DEFAULT NULL COMMENT '验收人',
    verified_at         DATETIME     DEFAULT NULL COMMENT '验收时间',
    status              VARCHAR(24)  NOT NULL DEFAULT 'OPEN'
                                    COMMENT 'OPEN/IN_PROGRESS/COMPLETED/VERIFIED/OVERDUE/CANCELLED',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                    ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_dormitory_rectification_no (company_id, rectification_no),
    KEY idx_gad_dormitory_rectification_responsible (responsible_employee_id, status, due_date),
    KEY idx_gad_dormitory_rectification_inspection (inspection_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD宿舍整改任务';
