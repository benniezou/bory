-- ============================================================
-- GAD-04 会议管理 批次5C：正式会议、会议室关联、参会人员、会议通知与参会人员变更历史建表（5 张表）
--   1. gad_meeting                   正式会议主档
--   2. gad_meeting_room_rel          会议会议室关联
--   3. gad_meeting_attendee          会议参会人员
--   4. gad_meeting_notification      会议通知记录
--   5. gad_meeting_attendee_history  会议参会人员变更历史
--
-- 建表语句与 deploy/gad/02-DDL/原文/批次05-GAD-04会议管理.sql 保持一致（逐字摘录第 398-547 行，未改动）。
-- 幂等：CREATE TABLE IF NOT EXISTS，可重复执行。
-- 回滚（仅回滚本批，注意先备份数据）：
--   DROP TABLE IF EXISTS gad_meeting_attendee_history;
--   DROP TABLE IF EXISTS gad_meeting_notification;
--   DROP TABLE IF EXISTS gad_meeting_attendee;
--   DROP TABLE IF EXISTS gad_meeting_room_rel;
--   DROP TABLE IF EXISTS gad_meeting;
-- ============================================================

SET NAMES utf8mb4;

-- ---------------------------------------------------------
-- 17. 正式会议主档
-- 会议申请或预约安排确认后形成正式会议记录
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_meeting (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '所属公司ID',
    meeting_no          VARCHAR(64)  NOT NULL COMMENT '会议编号',
    application_id      BIGINT       DEFAULT NULL COMMENT '来源申请ID',
    booking_id          BIGINT       DEFAULT NULL COMMENT '来源预约ID',
    arrangement_id      BIGINT       DEFAULT NULL COMMENT '来源安排ID',
    meeting_subject     VARCHAR(255) NOT NULL COMMENT '会议主题',
    meeting_type        VARCHAR(32)  NOT NULL COMMENT 'DAILY/MANAGEMENT/PROJECT/SPECIAL/TRAINING/OTHER',
    meeting_mode        VARCHAR(20)  NOT NULL COMMENT 'ONLINE/OFFLINE/HYBRID',
    organizer_id        BIGINT       NOT NULL COMMENT '组织人HRM员工ID',
    organizer_dept_id   BIGINT       DEFAULT NULL COMMENT '组织部门ID',
    host_employee_id    BIGINT       DEFAULT NULL COMMENT '主持人HRM员工ID',
    secretary_employee_id BIGINT    DEFAULT NULL COMMENT '会议秘书HRM员工ID',
    planned_start_at    DATETIME     NOT NULL COMMENT '计划开始时间',
    planned_end_at      DATETIME     NOT NULL COMMENT '计划结束时间',
    actual_start_at     DATETIME     DEFAULT NULL COMMENT '实际开始时间',
    actual_end_at       DATETIME     DEFAULT NULL COMMENT '实际结束时间',
    online_platform     VARCHAR(128) DEFAULT NULL COMMENT '线上平台',
    online_meeting_url  VARCHAR(1000) DEFAULT NULL COMMENT '线上会议地址',
    meeting_password    VARCHAR(255) DEFAULT NULL COMMENT '会议密码或受控凭据引用',
    agenda              JSON         DEFAULT NULL COMMENT '会议议程',
    attendee_count      INT          DEFAULT NULL COMMENT '预计参会人数',
    actual_attendee_count INT        DEFAULT NULL COMMENT '实际参会人数',
    status              VARCHAR(24)  NOT NULL DEFAULT 'PLANNED'
                                    COMMENT 'PLANNED/READY/IN_PROGRESS/PAUSED/COMPLETED/POSTPONED/CANCELLED',
    postpone_reason     VARCHAR(1000) DEFAULT NULL COMMENT '延期原因',
    cancel_reason       VARCHAR(1000) DEFAULT NULL COMMENT '取消原因',
    data_version        INT          NOT NULL DEFAULT 1 COMMENT '业务版本',
    remark              VARCHAR(1000) DEFAULT NULL,
    created_by          BIGINT       DEFAULT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by          BIGINT       DEFAULT NULL,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                    ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_meeting_no (company_id, meeting_no),
    KEY idx_gad_meeting_company_status (company_id, status, planned_start_at),
    KEY idx_gad_meeting_organizer (organizer_id, planned_start_at),
    KEY idx_gad_meeting_application (application_id),
    KEY idx_gad_meeting_booking (booking_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD正式会议主档';

-- ---------------------------------------------------------
-- 18. 正式会议与会议室关联
-- 一场会议可使用多个会议室
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_meeting_room_rel (
    id                  BIGINT       NOT NULL COMMENT '主键',
    meeting_id          BIGINT       NOT NULL COMMENT '会议ID',
    room_id             BIGINT       NOT NULL COMMENT '会议室ID',
    layout_id           BIGINT       DEFAULT NULL COMMENT '布局ID',
    usage_type          VARCHAR(24)  NOT NULL DEFAULT 'MAIN'
                                    COMMENT 'MAIN/BRANCH/WAITING/OTHER',
    start_at            DATETIME     NOT NULL COMMENT '使用开始时间',
    end_at              DATETIME     NOT NULL COMMENT '使用结束时间',
    room_name_snapshot  VARCHAR(128) DEFAULT NULL COMMENT '会议室名称快照',
    location_snapshot   BIGINT       DEFAULT NULL COMMENT '地点快照',
    capacity_snapshot   INT          DEFAULT NULL COMMENT '容量快照',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_meeting_room_rel (meeting_id, room_id, start_at),
    KEY idx_gad_meeting_room_rel_room_period (room_id, start_at, end_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD会议会议室关联';

-- ---------------------------------------------------------
-- 19. 会议参会人员
-- 内部人员引用HRM，外部人员可关联GAD-05访客
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_meeting_attendee (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    meeting_id          BIGINT       NOT NULL COMMENT '会议ID',
    attendee_type       VARCHAR(20)  NOT NULL COMMENT 'INTERNAL/EXTERNAL',
    employee_id         BIGINT       DEFAULT NULL COMMENT '内部员工HRM ID',
    visitor_id          BIGINT       DEFAULT NULL COMMENT '外部访客GAD-05 ID',
    attendee_name       VARCHAR(128) NOT NULL COMMENT '参会人姓名快照',
    dept_id             BIGINT       DEFAULT NULL COMMENT '部门ID快照',
    mobile              VARCHAR(32)  DEFAULT NULL COMMENT '联系方式',
    email               VARCHAR(128) DEFAULT NULL COMMENT '邮箱',
    attendee_role       VARCHAR(24)  NOT NULL DEFAULT 'ATTENDEE'
                                    COMMENT 'HOST/CHAIRMAN/ATTENDEE/OBSERVER/RECORDER',
    is_required         TINYINT      NOT NULL DEFAULT 1 COMMENT '是否必须参会',
    invitation_status   VARCHAR(20)  NOT NULL DEFAULT 'PENDING'
                                    COMMENT 'PENDING/INVITED/ACCEPTED/DECLINED/CANCELLED',
    attendance_status   VARCHAR(20)  NOT NULL DEFAULT 'NOT_CHECKED'
                                    COMMENT 'NOT_CHECKED/PRESENT/LATE/ABSENT/LEAVE',
    check_in_at         DATETIME     DEFAULT NULL COMMENT '签到时间',
    check_out_at        DATETIME     DEFAULT NULL COMMENT '签退时间',
    remark              VARCHAR(500) DEFAULT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                    ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_gad_meeting_attendee_meeting (company_id, meeting_id, attendee_type),
    KEY idx_gad_meeting_attendee_employee (employee_id, meeting_id),
    KEY idx_gad_meeting_attendee_visitor (visitor_id, meeting_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD会议参会人员';

-- ---------------------------------------------------------
-- 20. 会议邀请及通知记录
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_meeting_notification (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    meeting_id          BIGINT       NOT NULL COMMENT '会议ID',
    attendee_id         BIGINT       DEFAULT NULL COMMENT '参会人员记录ID',
    recipient_type      VARCHAR(20)  NOT NULL COMMENT 'EMPLOYEE/VISITOR/OTHER',
    recipient_id        BIGINT       DEFAULT NULL COMMENT '接收对象ID',
    recipient_name      VARCHAR(128) NOT NULL COMMENT '接收人姓名',
    notification_type   VARCHAR(24)  NOT NULL COMMENT 'INVITATION/CHANGE/CANCEL/REMINDER',
    channel             VARCHAR(24)  NOT NULL COMMENT 'SYSTEM/EMAIL/SMS/OTHER',
    content_snapshot    TEXT         DEFAULT NULL COMMENT '通知内容快照',
    send_status         VARCHAR(20)  NOT NULL DEFAULT 'PENDING'
                                    COMMENT 'PENDING/SENT/FAILED/CANCELLED',
    sent_at             DATETIME     DEFAULT NULL COMMENT '发送时间',
    failure_reason      VARCHAR(1000) DEFAULT NULL COMMENT '失败原因',
    created_by          BIGINT       DEFAULT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_gad_meeting_notification_meeting (meeting_id, notification_type),
    KEY idx_gad_meeting_notification_status (company_id, send_status, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD会议通知记录';

-- ---------------------------------------------------------
-- 21. 会议参会人员变更历史
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_meeting_attendee_history (
    id                  BIGINT       NOT NULL COMMENT '主键',
    meeting_id          BIGINT       NOT NULL COMMENT '会议ID',
    attendee_id         BIGINT       NOT NULL COMMENT '参会人员ID',
    change_type         VARCHAR(24)  NOT NULL COMMENT 'ADD/REMOVE/ROLE_CHANGE/STATUS_CHANGE',
    before_snapshot     JSON         DEFAULT NULL COMMENT '变更前',
    after_snapshot      JSON         NOT NULL COMMENT '变更后',
    change_reason       VARCHAR(1000) DEFAULT NULL COMMENT '变更原因',
    operator_id         BIGINT       NOT NULL COMMENT '操作人',
    operated_at         DATETIME     NOT NULL COMMENT '操作时间',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_gad_meeting_attendee_history (meeting_id, attendee_id, operated_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD会议参会人员变更历史';
