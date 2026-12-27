-- ============================================================
-- GAD-04 会议管理 批次5B：会议预约、会议申请与安排建表（7 张表）
--   1. gad_meeting_booking           会议预约
--   2. gad_meeting_booking_room      预约会议室明细
--   3. gad_meeting_application       会议申请
--   4. gad_meeting_application_room  会议申请会议室需求
--   5. gad_meeting_arrangement       会议安排主记录
--   6. gad_meeting_arrangement_room  会议安排会议室明细
--   7. gad_meeting_review_history    会议申请及安排审核历史
--
-- 建表语句与 deploy/gad/02-DDL/原文/批次05-GAD-04会议管理.sql 保持一致（逐字摘录，未改动）。
-- 幂等：CREATE TABLE IF NOT EXISTS，可重复执行。
-- 回滚（仅回滚本批，注意先备份数据）：
--   DROP TABLE IF EXISTS gad_meeting_review_history;
--   DROP TABLE IF EXISTS gad_meeting_arrangement_room;
--   DROP TABLE IF EXISTS gad_meeting_arrangement;
--   DROP TABLE IF EXISTS gad_meeting_application_room;
--   DROP TABLE IF EXISTS gad_meeting_application;
--   DROP TABLE IF EXISTS gad_meeting_booking_room;
--   DROP TABLE IF EXISTS gad_meeting_booking;
-- ============================================================

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS gad_meeting_booking (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    booking_no          VARCHAR(64)  NOT NULL COMMENT '预约单号',
    booking_type        VARCHAR(24)  NOT NULL COMMENT 'FIXED/TEMPORARY',
    applicant_id        BIGINT       NOT NULL COMMENT '预约人',
    applicant_dept_id   BIGINT       DEFAULT NULL COMMENT '申请部门',
    meeting_subject     VARCHAR(255) NOT NULL COMMENT '会议主题',
    meeting_type        VARCHAR(32)  DEFAULT NULL COMMENT '会议类型',
    meeting_mode        VARCHAR(20)  NOT NULL DEFAULT 'OFFLINE'
                                    COMMENT 'ONLINE/OFFLINE/HYBRID',
    expected_attendee_count INT      DEFAULT NULL COMMENT '预计参会人数',
    start_at            DATETIME     NOT NULL COMMENT '预约开始时间',
    end_at              DATETIME     NOT NULL COMMENT '预约结束时间',
    recurrence_type     VARCHAR(20)  NOT NULL DEFAULT 'NONE'
                                    COMMENT 'NONE/DAILY/WEEKLY/MONTHLY',
    recurrence_config   JSON         DEFAULT NULL COMMENT '周期预约规则',
    status              VARCHAR(24)  NOT NULL DEFAULT 'DRAFT'
                                    COMMENT 'DRAFT/SUBMITTED/CONFIRMED/REJECTED/CANCELLED/COMPLETED',
    submitted_at        DATETIME     DEFAULT NULL COMMENT '提交时间',
    reviewer_id         BIGINT       DEFAULT NULL COMMENT '人工审核人',
    reviewed_at         DATETIME     DEFAULT NULL COMMENT '审核时间',
    review_result       VARCHAR(20)  DEFAULT NULL COMMENT 'APPROVED/REJECTED/RETURNED',
    review_comment      VARCHAR(1000) DEFAULT NULL COMMENT '审核意见',
    confirmed_at        DATETIME     DEFAULT NULL COMMENT '预约确认时间',
    cancel_reason       VARCHAR(1000) DEFAULT NULL COMMENT '取消原因',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                    ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_meeting_booking_no (company_id, booking_no),
    KEY idx_gad_meeting_booking_applicant (applicant_id, start_at),
    KEY idx_gad_meeting_booking_company_status (company_id, status, start_at),
    KEY idx_gad_meeting_booking_period (start_at, end_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD会议室预约';

CREATE TABLE IF NOT EXISTS gad_meeting_booking_room (
    id                  BIGINT       NOT NULL COMMENT '主键',
    booking_id          BIGINT       NOT NULL COMMENT '预约ID',
    room_id             BIGINT       NOT NULL COMMENT '会议室ID',
    layout_id           BIGINT       DEFAULT NULL COMMENT '会议室布局ID',
    expected_capacity   INT          DEFAULT NULL COMMENT '预计使用容量',
    start_at            DATETIME     NOT NULL COMMENT '使用开始时间',
    end_at              DATETIME     NOT NULL COMMENT '使用结束时间',
    status              VARCHAR(24)  NOT NULL DEFAULT 'PENDING'
                                    COMMENT 'PENDING/CONFIRMED/REJECTED/CANCELLED',
    conflict_snapshot   JSON         DEFAULT NULL COMMENT '预约冲突检查快照',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_meeting_booking_room_period (booking_id, room_id, start_at),
    KEY idx_gad_meeting_booking_room_conflict (room_id, start_at, end_at, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD会议预约会议室明细';

CREATE TABLE IF NOT EXISTS gad_meeting_application (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    application_no      VARCHAR(64)  NOT NULL COMMENT '会议申请单号',
    meeting_subject     VARCHAR(255) NOT NULL COMMENT '会议主题',
    meeting_type        VARCHAR(32)  NOT NULL COMMENT 'DAILY/MANAGEMENT/PROJECT/SPECIAL/TRAINING/OTHER',
    meeting_mode        VARCHAR(20)  NOT NULL COMMENT 'ONLINE/OFFLINE/HYBRID',
    organizer_id        BIGINT       NOT NULL COMMENT '会议组织人',
    organizer_dept_id   BIGINT       DEFAULT NULL COMMENT '组织部门',
    expected_start_at   DATETIME     NOT NULL COMMENT '预计开始时间',
    expected_end_at     DATETIME     NOT NULL COMMENT '预计结束时间',
    expected_attendee_count INT      DEFAULT NULL COMMENT '预计参会人数',
    meeting_purpose     TEXT         DEFAULT NULL COMMENT '会议目的',
    agenda              JSON         DEFAULT NULL COMMENT '会议议程',
    online_platform     VARCHAR(128) DEFAULT NULL COMMENT '线上会议平台',
    online_meeting_url  VARCHAR(1000) DEFAULT NULL COMMENT '线上会议链接',
    status              VARCHAR(24)  NOT NULL DEFAULT 'DRAFT'
                                    COMMENT 'DRAFT/SUBMITTED/APPROVED/REJECTED/RETURNED/ARRANGED/CANCELLED',
    submitted_at        DATETIME     DEFAULT NULL COMMENT '提交时间',
    reviewer_id         BIGINT       DEFAULT NULL COMMENT '人工审核人',
    reviewed_at         DATETIME     DEFAULT NULL COMMENT '审核时间',
    review_result       VARCHAR(20)  DEFAULT NULL COMMENT 'APPROVED/REJECTED/RETURNED',
    review_comment      VARCHAR(1000) DEFAULT NULL COMMENT '审核意见',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                    ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_meeting_application_no (company_id, application_no),
    KEY idx_gad_meeting_application_organizer (organizer_id, expected_start_at),
    KEY idx_gad_meeting_application_status (company_id, status, expected_start_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD会议申请';

CREATE TABLE IF NOT EXISTS gad_meeting_application_room (
    id                  BIGINT       NOT NULL COMMENT '主键',
    application_id      BIGINT       NOT NULL COMMENT '会议申请ID',
    room_id             BIGINT       DEFAULT NULL COMMENT '指定会议室ID，可为空表示待安排',
    location_id         BIGINT       DEFAULT NULL COMMENT '期望地点md_location.id',
    required_capacity   INT          DEFAULT NULL COMMENT '最低容量要求',
    required_layout     VARCHAR(32)  DEFAULT NULL COMMENT '期望布局',
    required_equipment  JSON         DEFAULT NULL COMMENT '设备需求',
    start_at            DATETIME     NOT NULL COMMENT '需求开始时间',
    end_at              DATETIME     NOT NULL COMMENT '需求结束时间',
    remark              VARCHAR(500) DEFAULT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_gad_meeting_application_room (application_id),
    KEY idx_gad_meeting_application_room_id (room_id, start_at, end_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD会议申请会议室需求';

CREATE TABLE IF NOT EXISTS gad_meeting_arrangement (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    arrangement_no      VARCHAR(64)  NOT NULL COMMENT '安排单号',
    application_id      BIGINT       DEFAULT NULL COMMENT '来源会议申请ID',
    booking_id          BIGINT       DEFAULT NULL COMMENT '来源预约ID',
    arrangement_type    VARCHAR(24)  NOT NULL COMMENT 'APPLICATION/BOOKING/ADJUSTMENT',
    arranged_by         BIGINT       NOT NULL COMMENT '安排操作人',
    arranged_at         DATETIME     NOT NULL COMMENT '安排时间',
    confirm_status      VARCHAR(20)  NOT NULL DEFAULT 'PENDING'
                                    COMMENT 'PENDING/CONFIRMED/REJECTED',
    confirmed_by        BIGINT       DEFAULT NULL COMMENT '安排确认人',
    confirmed_at        DATETIME     DEFAULT NULL COMMENT '确认时间',
    remark              VARCHAR(1000) DEFAULT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_meeting_arrangement_no (company_id, arrangement_no),
    KEY idx_gad_meeting_arrangement_application (application_id),
    KEY idx_gad_meeting_arrangement_booking (booking_id),
    KEY idx_gad_meeting_arrangement_status (company_id, confirm_status, arranged_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD会议安排';

CREATE TABLE IF NOT EXISTS gad_meeting_arrangement_room (
    id                  BIGINT       NOT NULL COMMENT '主键',
    arrangement_id      BIGINT       NOT NULL COMMENT '安排主记录ID',
    room_id             BIGINT       NOT NULL COMMENT '会议室ID',
    layout_id           BIGINT       DEFAULT NULL COMMENT '布局ID',
    start_at            DATETIME     NOT NULL COMMENT '安排开始时间',
    end_at              DATETIME     NOT NULL COMMENT '安排结束时间',
    capacity_snapshot   INT          DEFAULT NULL COMMENT '容量快照',
    location_snapshot   BIGINT       DEFAULT NULL COMMENT '地点快照',
    room_status_snapshot VARCHAR(24) DEFAULT NULL COMMENT '安排时会议室状态',
    status              VARCHAR(20)  NOT NULL DEFAULT 'ARRANGED'
                                    COMMENT 'ARRANGED/CONFIRMED/CANCELLED',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_meeting_arrangement_room (arrangement_id, room_id, start_at),
    KEY idx_gad_meeting_arrangement_room_conflict (room_id, start_at, end_at, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD会议安排会议室明细';

CREATE TABLE IF NOT EXISTS gad_meeting_review_history (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    business_type       VARCHAR(24)  NOT NULL COMMENT 'APPLICATION/BOOKING/ARRANGEMENT',
    business_id         BIGINT       NOT NULL COMMENT '业务主表ID',
    review_sequence     INT          NOT NULL DEFAULT 1 COMMENT '审核序号',
    review_result       VARCHAR(20)  NOT NULL COMMENT 'APPROVED/REJECTED/RETURNED',
    reviewer_id         BIGINT       NOT NULL COMMENT '审核人',
    review_comment      VARCHAR(1000) DEFAULT NULL COMMENT '审核意见',
    reviewed_at         DATETIME     NOT NULL COMMENT '审核时间',
    attachment_relation_id BIGINT    DEFAULT NULL COMMENT '审核附件关系ID',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_gad_meeting_review_business (company_id, business_type, business_id, reviewed_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD会议人工审核历史';
