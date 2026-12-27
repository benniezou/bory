-- ============================================================
-- GAD-04 会议管理 批次5D：会议服务申请与执行管理建表（5 张表）
--   1. gad_meeting_service_request        会议服务申请
--   2. gad_meeting_service_request_line   会议服务申请明细
--   3. gad_meeting_service_execution      会议服务执行记录
--   4. gad_meeting_execution_log          会议执行日志
--   5. gad_meeting_exception              会议现场异常
--
-- 建表语句与 deploy/gad/02-DDL/原文/批次05-GAD-04会议管理.sql 保持一致（逐字摘录第 548-678 行，未改动）。
-- 幂等：CREATE TABLE IF NOT EXISTS，可重复执行。
-- 回滚（仅回滚本批，注意先备份数据）：
--   DROP TABLE IF EXISTS gad_meeting_exception;
--   DROP TABLE IF EXISTS gad_meeting_execution_log;
--   DROP TABLE IF EXISTS gad_meeting_service_execution;
--   DROP TABLE IF EXISTS gad_meeting_service_request_line;
--   DROP TABLE IF EXISTS gad_meeting_service_request;
-- ============================================================

SET NAMES utf8mb4;

-- ---------------------------------------------------------
-- 22. 会议服务申请
-- 茶水、餐饮、设备、现场支持等
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_meeting_service_request (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    service_no          VARCHAR(64)  NOT NULL COMMENT '服务申请单号',
    meeting_id          BIGINT       NOT NULL COMMENT '会议ID',
    service_type        VARCHAR(32)  NOT NULL COMMENT 'EQUIPMENT/REFRESHMENT/CATERING/ROOM_SETUP/ONSITE_SUPPORT/OTHER',
    requested_by        BIGINT       NOT NULL COMMENT '申请人',
    required_at         DATETIME     NOT NULL COMMENT '要求完成时间',
    service_location_id BIGINT      DEFAULT NULL COMMENT '服务地点md_location.id',
    service_description VARCHAR(2000) DEFAULT NULL COMMENT '服务要求',
    estimated_cost      DECIMAL(18,2) DEFAULT NULL COMMENT '预计费用',
    currency_code       VARCHAR(8)   DEFAULT NULL COMMENT '币种',
    status              VARCHAR(24)  NOT NULL DEFAULT 'DRAFT'
                                    COMMENT 'DRAFT/SUBMITTED/CONFIRMED/PROCESSING/COMPLETED/REJECTED/CANCELLED',
    assigned_to         BIGINT       DEFAULT NULL COMMENT '执行责任人',
    confirmed_by        BIGINT       DEFAULT NULL COMMENT '确认人',
    confirmed_at        DATETIME     DEFAULT NULL COMMENT '确认时间',
    completed_at        DATETIME     DEFAULT NULL COMMENT '完成时间',
    result_description  VARCHAR(2000) DEFAULT NULL COMMENT '执行结果',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                    ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_meeting_service_no (company_id, service_no),
    KEY idx_gad_meeting_service_meeting (meeting_id, service_type),
    KEY idx_gad_meeting_service_status (company_id, status, required_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD会议服务申请';

-- ---------------------------------------------------------
-- 23. 会议服务申请明细
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_meeting_service_request_line (
    id                  BIGINT       NOT NULL COMMENT '主键',
    request_id          BIGINT       NOT NULL COMMENT '服务申请ID',
    line_no             INT          NOT NULL COMMENT '行号',
    item_type           VARCHAR(24)  NOT NULL COMMENT 'RESOURCE/CONSUMABLE/FOOD/SERVICE/OTHER',
    resource_id         BIGINT       DEFAULT NULL COMMENT 'GAD-03资源ID',
    item_name           VARCHAR(200) NOT NULL COMMENT '项目名称',
    specification       VARCHAR(500) DEFAULT NULL COMMENT '规格要求',
    quantity            DECIMAL(18,4) NOT NULL DEFAULT 1 COMMENT '数量',
    unit_code           VARCHAR(32)  DEFAULT NULL COMMENT '单位',
    estimated_unit_price DECIMAL(18,4) DEFAULT NULL COMMENT '预计单价',
    actual_amount       DECIMAL(18,2) DEFAULT NULL COMMENT '实际金额',
    remark              VARCHAR(500) DEFAULT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_meeting_service_request_line (request_id, line_no),
    KEY idx_gad_meeting_service_line_resource (resource_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD会议服务申请明细';

-- ---------------------------------------------------------
-- 24. 会议服务执行记录
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_meeting_service_execution (
    id                  BIGINT       NOT NULL COMMENT '主键',
    request_id          BIGINT       NOT NULL COMMENT '服务申请ID',
    execution_no        VARCHAR(64)  NOT NULL COMMENT '执行记录编号',
    executor_id         BIGINT       NOT NULL COMMENT '执行人',
    started_at          DATETIME     DEFAULT NULL COMMENT '开始时间',
    completed_at        DATETIME     DEFAULT NULL COMMENT '完成时间',
    execution_result    VARCHAR(2000) DEFAULT NULL COMMENT '执行结果',
    acceptance_status   VARCHAR(20)  DEFAULT NULL COMMENT 'PENDING/ACCEPTED/REJECTED',
    accepted_by         BIGINT       DEFAULT NULL COMMENT '验收人',
    accepted_at         DATETIME     DEFAULT NULL COMMENT '验收时间',
    actual_cost         DECIMAL(18,2) DEFAULT NULL COMMENT '实际费用',
    currency_code       VARCHAR(8)   DEFAULT NULL COMMENT '币种',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_meeting_service_execution_no (execution_no),
    KEY idx_gad_meeting_service_execution_request (request_id, completed_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD会议服务执行记录';

-- ---------------------------------------------------------
-- 25. 会议执行日志
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_meeting_execution_log (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    meeting_id          BIGINT       NOT NULL COMMENT '会议ID',
    action_type         VARCHAR(32)  NOT NULL COMMENT 'START/PAUSE/RESUME/END/POSTPONE/CANCEL/EXTEND/EXCEPTION',
    action_at           DATETIME     NOT NULL COMMENT '操作时间',
    before_status       VARCHAR(24)  DEFAULT NULL COMMENT '变更前状态',
    after_status        VARCHAR(24)  DEFAULT NULL COMMENT '变更后状态',
    operator_id         BIGINT       NOT NULL COMMENT '操作人',
    reason              VARCHAR(1000) DEFAULT NULL COMMENT '原因',
    actual_start_at     DATETIME     DEFAULT NULL COMMENT '实际开始时间',
    actual_end_at       DATETIME     DEFAULT NULL COMMENT '实际结束时间',
    extension_minutes   INT          DEFAULT NULL COMMENT '延期分钟数',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_gad_meeting_execution_log (company_id, meeting_id, action_at),
    KEY idx_gad_meeting_execution_action (action_type, action_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD会议执行日志';

-- ---------------------------------------------------------
-- 26. 会议现场异常
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_meeting_exception (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    exception_no        VARCHAR(64)  NOT NULL COMMENT '异常编号',
    meeting_id          BIGINT       NOT NULL COMMENT '会议ID',
    exception_type      VARCHAR(32)  NOT NULL COMMENT 'ROOM/EQUIPMENT/ATTENDEE/NETWORK/SERVICE/SAFETY/OTHER',
    severity            VARCHAR(16)  NOT NULL DEFAULT 'MEDIUM'
                                    COMMENT 'LOW/MEDIUM/HIGH/CRITICAL',
    description         VARCHAR(2000) NOT NULL COMMENT '异常描述',
    occurred_at         DATETIME     NOT NULL COMMENT '发生时间',
    reported_by         BIGINT       NOT NULL COMMENT '报告人',
    assigned_to         BIGINT       DEFAULT NULL COMMENT '处理责任人',
    status              VARCHAR(24)  NOT NULL DEFAULT 'OPEN'
                                    COMMENT 'OPEN/PROCESSING/RESOLVED/CLOSED',
    resolution          VARCHAR(2000) DEFAULT NULL COMMENT '处理结果',
    resolved_by         BIGINT       DEFAULT NULL COMMENT '解决人',
    resolved_at         DATETIME     DEFAULT NULL COMMENT '解决时间',
    verified_by         BIGINT       DEFAULT NULL COMMENT '复核人',
    verified_at         DATETIME     DEFAULT NULL COMMENT '复核时间',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_meeting_exception_no (company_id, exception_no),
    KEY idx_gad_meeting_exception_meeting (meeting_id, status),
    KEY idx_gad_meeting_exception_company (company_id, status, severity, occurred_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD会议现场异常';
