-- ============================================================
-- GAD-06 宿舍管理 批次6B：住宿申请、人工确认、入住分配、住宿人员关系历史、
-- 入住交接、调宿、退宿（共 8 张表）
-- 表 DDL 逐字复制自 deploy/gad/02-DDL/原文/批次07-GAD-06宿舍管理.sql
-- ============================================================

SET NAMES utf8mb4;

-- ---------------------------------------------------------
-- 8. 住宿申请
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_dormitory_application (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    application_no      VARCHAR(64)  NOT NULL COMMENT '住宿申请编号',
    employee_id         BIGINT       NOT NULL COMMENT '申请员工HRM ID',
    employee_name      VARCHAR(128) NOT NULL COMMENT '申请时员工姓名快照',
    department_id       BIGINT       DEFAULT NULL COMMENT '申请时部门ID',
    department_name     VARCHAR(128) DEFAULT NULL COMMENT '申请时部门名称快照',
    employee_type       VARCHAR(32)  DEFAULT NULL COMMENT '员工类型快照',
    gender              VARCHAR(16)  DEFAULT NULL COMMENT '性别快照',
    application_type    VARCHAR(24)  NOT NULL DEFAULT 'NEW'
                                    COMMENT 'NEW/RENEW/CHANGE',
    requested_building_id BIGINT     DEFAULT NULL COMMENT '意向楼栋ID',
    requested_room_type_id BIGINT   DEFAULT NULL COMMENT '意向房型ID',
    requested_checkin_date DATE      NOT NULL COMMENT '期望入住日期',
    requested_checkout_date DATE    DEFAULT NULL COMMENT '预计退宿日期',
    application_reason  VARCHAR(1000) DEFAULT NULL COMMENT '申请原因',
    emergency_contact   VARCHAR(128) DEFAULT NULL COMMENT '紧急联系人',
    emergency_mobile    VARCHAR(64)  DEFAULT NULL COMMENT '紧急联系电话',
    status              VARCHAR(24)  NOT NULL DEFAULT 'DRAFT'
                                    COMMENT 'DRAFT/SUBMITTED/CONFIRMED/REJECTED/CANCELLED/ALLOCATED',
    submitted_at        DATETIME     DEFAULT NULL COMMENT '提交时间',
    confirmed_by        BIGINT       DEFAULT NULL COMMENT '人工确认人',
    confirmed_at        DATETIME     DEFAULT NULL COMMENT '确认时间',
    confirm_result      VARCHAR(20)  DEFAULT NULL COMMENT 'APPROVED/REJECTED/RETURNED',
    confirm_comment     VARCHAR(1000) DEFAULT NULL COMMENT '确认意见',
    created_by          BIGINT       NOT NULL COMMENT '申请创建人',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                    ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_dormitory_application_no (company_id, application_no),
    KEY idx_gad_dormitory_application_employee (employee_id, status),
    KEY idx_gad_dormitory_application_status (company_id, status, requested_checkin_date),
    KEY idx_gad_dormitory_application_building (requested_building_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD住宿申请';
-- ---------------------------------------------------------
-- 9. 住宿申请确认历史
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_dormitory_application_review (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    application_id      BIGINT       NOT NULL COMMENT '住宿申请ID',
    review_result       VARCHAR(20)  NOT NULL COMMENT 'APPROVED/REJECTED/RETURNED',
    reviewer_id         BIGINT       NOT NULL COMMENT '确认人',
    review_comment      VARCHAR(1000) DEFAULT NULL COMMENT '确认意见',
    reviewed_at         DATETIME     NOT NULL COMMENT '确认时间',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_gad_dormitory_application_review (company_id, application_id, reviewed_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD住宿申请人工确认历史';
-- ---------------------------------------------------------
-- 10. 入住分配单
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_dormitory_allocation (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    allocation_no       VARCHAR(64)  NOT NULL COMMENT '入住分配单号',
    application_id      BIGINT       DEFAULT NULL COMMENT '来源住宿申请ID',
    employee_id         BIGINT       NOT NULL COMMENT '员工HRM ID',
    employee_name       VARCHAR(128) NOT NULL COMMENT '员工姓名快照',
    department_id       BIGINT       DEFAULT NULL COMMENT '部门ID快照',
    building_id         BIGINT       NOT NULL COMMENT '楼栋ID',
    room_id             BIGINT       NOT NULL COMMENT '房间ID',
    bed_id              BIGINT       NOT NULL COMMENT '床位ID',
    planned_checkin_date DATE        NOT NULL COMMENT '计划入住日期',
    planned_checkout_date DATE       DEFAULT NULL COMMENT '计划退宿日期',
    actual_checkin_at   DATETIME     DEFAULT NULL COMMENT '实际入住时间',
    actual_checkout_at DATETIME     DEFAULT NULL COMMENT '实际退宿时间',
    allocation_type     VARCHAR(20)  NOT NULL DEFAULT 'NORMAL'
                                    COMMENT 'NORMAL/TEMPORARY/EMERGENCY',
    rent_amount         DECIMAL(18,2) DEFAULT NULL COMMENT '月租标准快照',
    service_fee_amount  DECIMAL(18,2) DEFAULT NULL COMMENT '月服务费快照',
    currency_code       VARCHAR(8)   DEFAULT NULL COMMENT '币种',
    status              VARCHAR(24)  NOT NULL DEFAULT 'RESERVED'
                                    COMMENT 'RESERVED/CHECKED_IN/CHECKED_OUT/CANCELLED/TERMINATED',
    allocated_by        BIGINT       NOT NULL COMMENT '分配操作人',
    allocated_at        DATETIME     NOT NULL COMMENT '分配时间',
    confirmed_by        BIGINT       DEFAULT NULL COMMENT '入住确认人',
    confirmed_at        DATETIME     DEFAULT NULL COMMENT '入住确认时间',
    remark              VARCHAR(1000) DEFAULT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                    ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_dormitory_allocation_no (company_id, allocation_no),
    KEY idx_gad_dormitory_allocation_employee (employee_id, status),
    KEY idx_gad_dormitory_allocation_bed (bed_id, status, planned_checkin_date, planned_checkout_date),
    KEY idx_gad_dormitory_allocation_room (room_id, status),
    KEY idx_gad_dormitory_allocation_application (application_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD住宿入住分配单';
-- ---------------------------------------------------------
-- 11. 入住人员关系历史
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_dormitory_resident_history (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    allocation_id       BIGINT       NOT NULL COMMENT '入住分配ID',
    employee_id         BIGINT       NOT NULL COMMENT '员工HRM ID',
    building_id         BIGINT       NOT NULL COMMENT '楼栋ID',
    room_id             BIGINT       NOT NULL COMMENT '房间ID',
    bed_id              BIGINT       NOT NULL COMMENT '床位ID',
    relation_type       VARCHAR(24)  NOT NULL COMMENT 'CHECK_IN/TRANSFER/CHECK_OUT/REASSIGN',
    effective_from      DATETIME     NOT NULL COMMENT '关系生效时间',
    effective_to        DATETIME     DEFAULT NULL COMMENT '关系结束时间',
    change_reason       VARCHAR(1000) DEFAULT NULL COMMENT '变更原因',
    operator_id         BIGINT       NOT NULL COMMENT '操作人',
    operated_at         DATETIME     NOT NULL COMMENT '操作时间',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_gad_dormitory_resident_employee (company_id, employee_id, effective_from),
    KEY idx_gad_dormitory_resident_bed (bed_id, effective_from, effective_to),
    KEY idx_gad_dormitory_resident_allocation (allocation_id, effective_from)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD住宿人员关系历史';
-- ---------------------------------------------------------
-- 12. 入住交接记录
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_dormitory_checkin_handover (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    handover_no         VARCHAR(64)  NOT NULL COMMENT '入住交接单号',
    allocation_id       BIGINT       NOT NULL COMMENT '入住分配ID',
    employee_id         BIGINT       NOT NULL COMMENT '入住员工HRM ID',
    handover_at         DATETIME     NOT NULL COMMENT '交接时间',
    key_count           INT          NOT NULL DEFAULT 0 COMMENT '钥匙数量',
    card_count          INT          NOT NULL DEFAULT 0 COMMENT '门禁卡数量',
    facility_snapshot   JSON         DEFAULT NULL COMMENT '交付设施快照',
    room_condition      VARCHAR(2000) DEFAULT NULL COMMENT '房间状况',
    employee_confirmed  TINYINT      NOT NULL DEFAULT 0 COMMENT '员工确认',
    employee_confirmed_at DATETIME  DEFAULT NULL COMMENT '员工确认时间',
    handed_over_by      BIGINT       NOT NULL COMMENT '交接人',
    received_by         BIGINT       DEFAULT NULL COMMENT '接收确认人',
    remark              VARCHAR(1000) DEFAULT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_dormitory_handover_no (company_id, handover_no),
    KEY idx_gad_dormitory_handover_allocation (allocation_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD宿舍入住交接记录';
-- ---------------------------------------------------------
-- 13. 调宿申请
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_dormitory_transfer (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    transfer_no         VARCHAR(64)  NOT NULL COMMENT '调宿单号',
    allocation_id       BIGINT       NOT NULL COMMENT '当前入住分配ID',
    employee_id         BIGINT       NOT NULL COMMENT '员工HRM ID',
    source_building_id  BIGINT       NOT NULL COMMENT '原楼栋ID',
    source_room_id      BIGINT       NOT NULL COMMENT '原房间ID',
    source_bed_id       BIGINT       NOT NULL COMMENT '原床位ID',
    target_building_id  BIGINT       NOT NULL COMMENT '目标楼栋ID',
    target_room_id      BIGINT       NOT NULL COMMENT '目标房间ID',
    target_bed_id       BIGINT       NOT NULL COMMENT '目标床位ID',
    planned_transfer_at DATETIME     NOT NULL COMMENT '计划调宿时间',
    transfer_reason     VARCHAR(1000) NOT NULL COMMENT '调宿原因',
    status              VARCHAR(24)  NOT NULL DEFAULT 'DRAFT'
                                    COMMENT 'DRAFT/SUBMITTED/CONFIRMED/REJECTED/CANCELLED/COMPLETED',
    confirmed_by        BIGINT       DEFAULT NULL COMMENT '人工确认人',
    confirmed_at        DATETIME     DEFAULT NULL COMMENT '确认时间',
    confirm_result      VARCHAR(20)  DEFAULT NULL COMMENT 'APPROVED/REJECTED/RETURNED',
    confirm_comment     VARCHAR(1000) DEFAULT NULL COMMENT '确认意见',
    completed_at        DATETIME     DEFAULT NULL COMMENT '调宿完成时间',
    created_by          BIGINT       NOT NULL COMMENT '申请人',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                    ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_dormitory_transfer_no (company_id, transfer_no),
    KEY idx_gad_dormitory_transfer_employee (employee_id, status),
    KEY idx_gad_dormitory_transfer_source (source_bed_id, status),
    KEY idx_gad_dormitory_transfer_target (target_bed_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD宿舍调宿申请';
-- ---------------------------------------------------------
-- 14. 退宿申请
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_dormitory_checkout_application (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    checkout_no         VARCHAR(64)  NOT NULL COMMENT '退宿申请单号',
    allocation_id       BIGINT       NOT NULL COMMENT '入住分配ID',
    employee_id         BIGINT       NOT NULL COMMENT '员工HRM ID',
    planned_checkout_at DATETIME     NOT NULL COMMENT '计划退宿时间',
    checkout_reason     VARCHAR(1000) DEFAULT NULL COMMENT '退宿原因',
    key_returned        TINYINT      NOT NULL DEFAULT 0 COMMENT '钥匙是否归还',
    card_returned       TINYINT      NOT NULL DEFAULT 0 COMMENT '门禁卡是否归还',
    belongings_removed  TINYINT      NOT NULL DEFAULT 0 COMMENT '个人物品是否清空',
    room_inspection_status VARCHAR(20) NOT NULL DEFAULT 'PENDING'
                                    COMMENT 'PENDING/PASSED/FAILED/WAIVED',
    damage_description  VARCHAR(2000) DEFAULT NULL COMMENT '损坏情况',
    deduction_amount    DECIMAL(18,2) NOT NULL DEFAULT 0 COMMENT '拟扣款金额',
    status              VARCHAR(24)  NOT NULL DEFAULT 'DRAFT'
                                    COMMENT 'DRAFT/SUBMITTED/CONFIRMED/REJECTED/CANCELLED/COMPLETED',
    confirmed_by        BIGINT       DEFAULT NULL COMMENT '确认人',
    confirmed_at        DATETIME     DEFAULT NULL COMMENT '确认时间',
    confirm_comment     VARCHAR(1000) DEFAULT NULL COMMENT '确认意见',
    actual_checkout_at  DATETIME     DEFAULT NULL COMMENT '实际退宿时间',
    created_by          BIGINT       NOT NULL COMMENT '申请人',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                    ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_dormitory_checkout_no (company_id, checkout_no),
    KEY idx_gad_dormitory_checkout_allocation (allocation_id, status),
    KEY idx_gad_dormitory_checkout_employee (employee_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD宿舍退宿申请';
-- ---------------------------------------------------------
-- 15. 退宿物品核对明细
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_dormitory_checkout_item (
    id                  BIGINT       NOT NULL COMMENT '主键',
    checkout_application_id BIGINT   NOT NULL COMMENT '退宿申请ID',
    item_type           VARCHAR(24)  NOT NULL COMMENT 'KEY/CARD/FURNITURE/APPLIANCE/OTHER',
    item_name           VARCHAR(128) NOT NULL COMMENT '物品名称',
    expected_quantity   DECIMAL(18,4) NOT NULL DEFAULT 0 COMMENT '应归还数量',
    actual_quantity     DECIMAL(18,4) NOT NULL DEFAULT 0 COMMENT '实归还数量',
    item_condition      VARCHAR(24)  DEFAULT NULL COMMENT 'NORMAL/DAMAGED/LOST/NOT_APPLICABLE',
    deduction_amount   DECIMAL(18,2) NOT NULL DEFAULT 0 COMMENT '扣款金额',
    inspection_note     VARCHAR(1000) DEFAULT NULL COMMENT '核对说明',
    checked_by          BIGINT       DEFAULT NULL COMMENT '核对人',
    checked_at          DATETIME     DEFAULT NULL COMMENT '核对时间',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_gad_dormitory_checkout_item (checkout_application_id, item_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD宿舍退宿物品核对明细';
