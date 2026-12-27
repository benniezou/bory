-- ============================================================
-- GAD-03 办公资源管理 批次4C1：资源分配申请/正式分配/部门共享/交接/回收/分配历史建表（8 张表）
--   1. gad_resource_allocation_application   办公资源分配申请
--   2. gad_resource_allocation_application_line 办公资源分配申请明细
--   3. gad_resource_allocation               办公资源正式分配关系
--   4. gad_resource_allocation_department    办公资源多部门共享分配
--   5. gad_resource_handover                 办公资源交接单
--   6. gad_resource_handover_line            办公资源交接明细
--   7. gad_resource_recovery                 办公资源回收记录
--   8. gad_resource_allocation_history       办公资源分配历史
--
-- 建表语句与 deploy/gad/02-DDL/原文/批次04-GAD-03办公资源管理.sql 保持一致（逐字摘录，表 17-24）。
-- 幂等：CREATE TABLE IF NOT EXISTS，可重复执行。
-- 回滚（仅回滚本批，注意先备份数据）：
--   DROP TABLE IF EXISTS gad_resource_allocation_history;
--   DROP TABLE IF EXISTS gad_resource_recovery;
--   DROP TABLE IF EXISTS gad_resource_handover_line;
--   DROP TABLE IF EXISTS gad_resource_handover;
--   DROP TABLE IF EXISTS gad_resource_allocation_department;
--   DROP TABLE IF EXISTS gad_resource_allocation;
--   DROP TABLE IF EXISTS gad_resource_allocation_application_line;
--   DROP TABLE IF EXISTS gad_resource_allocation_application;
-- ============================================================

SET NAMES utf8mb4;

-- ---------------------------------------------------------
-- 17. 办公资源分配申请
-- 已冻结的申请范围：逐件/批量、公司/部门/个人/公共区域/多部门共享
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_resource_allocation_application (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    application_no      VARCHAR(64)  NOT NULL COMMENT '分配申请单号，全局唯一',
    application_type    VARCHAR(24)  NOT NULL COMMENT 'LONG_TERM/TEMPORARY',
    applicant_id        BIGINT       NOT NULL COMMENT '申请人',
    applicant_dept_id   BIGINT       DEFAULT NULL COMMENT '申请部门',
    target_type         VARCHAR(24)  NOT NULL COMMENT 'COMPANY/DEPARTMENT/PERSON/PUBLIC_AREA/MULTI_DEPARTMENT',
    target_dept_id      BIGINT       DEFAULT NULL COMMENT '目标部门',
    target_employee_id  BIGINT       DEFAULT NULL COMMENT '目标员工',
    target_location_id  BIGINT       DEFAULT NULL COMMENT '公共区域md_location.id',
    purpose             VARCHAR(1000) NOT NULL COMMENT '分配用途',
    expected_start_at   DATETIME     NOT NULL COMMENT '预计开始时间',
    expected_end_at     DATETIME     DEFAULT NULL COMMENT '预计结束时间',
    status              VARCHAR(24)  NOT NULL DEFAULT 'DRAFT'
                                    COMMENT 'DRAFT/SUBMITTED/WITHDRAWN/APPROVED/REJECTED/RETURNED/CONFIRMED/CANCELLED',
    submitted_at        DATETIME     DEFAULT NULL COMMENT '提交时间',
    reviewer_id         BIGINT       DEFAULT NULL COMMENT '审核人',
    reviewed_at         DATETIME     DEFAULT NULL COMMENT '审核时间',
    review_result       VARCHAR(20)  DEFAULT NULL COMMENT 'APPROVED/REJECTED/RETURNED',
    review_comment      VARCHAR(1000) DEFAULT NULL COMMENT '审核意见',
    confirmed_at        DATETIME     DEFAULT NULL COMMENT '分配确认时间',
    remark              VARCHAR(500) DEFAULT NULL COMMENT '备注',
    created_by          BIGINT       DEFAULT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by          BIGINT       DEFAULT NULL,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                    ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_resource_allocation_application_no (application_no),
    KEY idx_gad_resource_allocation_application_status
        (company_id, status, expected_start_at),
    KEY idx_gad_resource_allocation_application_applicant
        (applicant_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD办公资源分配申请';

-- ---------------------------------------------------------
-- 18. 分配申请明细
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_resource_allocation_application_line (
    id                  BIGINT       NOT NULL COMMENT '主键',
    application_id      BIGINT       NOT NULL COMMENT '分配申请ID',
    line_no             INT          NOT NULL COMMENT '行号',
    resource_id         BIGINT       NOT NULL COMMENT '资源档案ID',
    management_mode     VARCHAR(20)  NOT NULL COMMENT 'INDIVIDUAL/BATCH/SHARED',
    requested_qty       DECIMAL(18,4) NOT NULL DEFAULT 1 COMMENT '申请数量',
    approved_qty        DECIMAL(18,4) DEFAULT NULL COMMENT '批准数量',
    resource_code_snapshot VARCHAR(64) DEFAULT NULL COMMENT '资源编码快照',
    resource_name_snapshot VARCHAR(200) DEFAULT NULL COMMENT '资源名称快照',
    category_id         BIGINT       DEFAULT NULL COMMENT '分类ID快照',
    current_status_snapshot VARCHAR(24) DEFAULT NULL COMMENT '申请时资源状态',
    current_location_snapshot BIGINT DEFAULT NULL COMMENT '申请时地点',
    line_status         VARCHAR(24)  NOT NULL DEFAULT 'PENDING'
                                    COMMENT 'PENDING/APPROVED/REJECTED/ALLOCATED/CANCELLED',
    remark              VARCHAR(500) DEFAULT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_resource_allocation_application_line
        (application_id, line_no),
    KEY idx_gad_resource_allocation_application_resource (resource_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD办公资源分配申请明细';

-- ---------------------------------------------------------
-- 19. 办公资源正式分配关系
-- 管理责任与使用归属分离；允许多个使用部门
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_resource_allocation (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    allocation_no       VARCHAR(64)  NOT NULL COMMENT '分配单号',
    resource_id         BIGINT       NOT NULL COMMENT '资源ID',
    application_id      BIGINT       DEFAULT NULL COMMENT '来源申请ID',
    application_line_id BIGINT       DEFAULT NULL COMMENT '来源申请明细ID',
    allocation_type     VARCHAR(24)  NOT NULL COMMENT 'LONG_TERM/TEMPORARY',
    target_type         VARCHAR(24)  NOT NULL COMMENT 'COMPANY/DEPARTMENT/PERSON/PUBLIC_AREA/MULTI_DEPARTMENT',
    target_dept_id      BIGINT       DEFAULT NULL COMMENT '使用部门ID',
    target_employee_id  BIGINT       DEFAULT NULL COMMENT '使用员工ID',
    target_location_id  BIGINT       DEFAULT NULL COMMENT '公共区域地点ID',
    allocated_qty       DECIMAL(18,4) NOT NULL DEFAULT 1 COMMENT '分配数量',
    valid_from          DATETIME     NOT NULL COMMENT '生效时间',
    valid_to            DATETIME     DEFAULT NULL COMMENT '结束时间',
    status              VARCHAR(24)  NOT NULL DEFAULT 'ACTIVE'
                                    COMMENT 'PENDING/ACTIVE/EXPIRED/RECALLED/CLOSED',
    manager_dept_id     BIGINT       NOT NULL COMMENT '管理责任部门ID',
    manager_employee_id BIGINT       DEFAULT NULL COMMENT '管理责任人ID',
    confirmed_by        BIGINT       DEFAULT NULL COMMENT '交付确认人',
    confirmed_at        DATETIME     DEFAULT NULL COMMENT '交付确认时间',
    ended_by            BIGINT       DEFAULT NULL COMMENT '结束操作人',
    ended_at            DATETIME     DEFAULT NULL COMMENT '结束时间',
    end_reason          VARCHAR(1000) DEFAULT NULL COMMENT '结束原因',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_resource_allocation_no (company_id, allocation_no),
    KEY idx_gad_resource_allocation_resource (company_id, resource_id, status),
    KEY idx_gad_resource_allocation_dept (company_id, target_dept_id, status),
    KEY idx_gad_resource_allocation_employee (target_employee_id, status),
    KEY idx_gad_resource_allocation_period (valid_from, valid_to)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD办公资源正式分配关系';

-- ---------------------------------------------------------
-- 20. 多部门共享分配关系
-- 一个资源可关联多个使用部门，不强制唯一实际使用部门
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_resource_allocation_department (
    id                  BIGINT       NOT NULL COMMENT '主键',
    allocation_id       BIGINT       NOT NULL COMMENT '正式分配关系ID',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    dept_id             BIGINT       NOT NULL COMMENT '使用部门ID',
    usage_scope         VARCHAR(500) DEFAULT NULL COMMENT '使用范围说明',
    valid_from          DATETIME     NOT NULL COMMENT '生效时间',
    valid_to            DATETIME     DEFAULT NULL COMMENT '结束时间',
    status              VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_resource_allocation_department (allocation_id, dept_id),
    KEY idx_gad_resource_allocation_department_dept (company_id, dept_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD办公资源多部门共享关系';

-- ---------------------------------------------------------
-- 21. 办公资源交接单
-- 记录交出人、接收人、资源状态和确认时间
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_resource_handover (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    handover_no         VARCHAR(64)  NOT NULL COMMENT '交接单号',
    handover_type       VARCHAR(24)  NOT NULL COMMENT 'PERSON_CHANGE/DEPT_CHANGE/RESPONSIBILITY_CHANGE/RETURN',
    handover_date       DATETIME     NOT NULL COMMENT '交接日期',
    from_employee_id    BIGINT       DEFAULT NULL COMMENT '交出员工',
    to_employee_id      BIGINT       DEFAULT NULL COMMENT '接收员工',
    from_dept_id        BIGINT       DEFAULT NULL COMMENT '交出部门',
    to_dept_id          BIGINT       DEFAULT NULL COMMENT '接收部门',
    reason              VARCHAR(1000) NOT NULL COMMENT '交接原因',
    status              VARCHAR(24)  NOT NULL DEFAULT 'DRAFT'
                                    COMMENT 'DRAFT/SUBMITTED/CONFIRMED/REJECTED/CANCELLED',
    submitted_by        BIGINT       DEFAULT NULL COMMENT '提交人',
    submitted_at        DATETIME     DEFAULT NULL COMMENT '提交时间',
    confirmed_by        BIGINT       DEFAULT NULL COMMENT '接收确认人',
    confirmed_at        DATETIME     DEFAULT NULL COMMENT '确认时间',
    remark              VARCHAR(500) DEFAULT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_resource_handover_no (company_id, handover_no),
    KEY idx_gad_resource_handover_status (company_id, status, handover_date),
    KEY idx_gad_resource_handover_employee (from_employee_id, to_employee_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD办公资源交接单';

-- ---------------------------------------------------------
-- 22. 资源交接明细
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_resource_handover_line (
    id                  BIGINT       NOT NULL COMMENT '主键',
    handover_id         BIGINT       NOT NULL COMMENT '交接单ID',
    line_no             INT          NOT NULL COMMENT '行号',
    resource_id         BIGINT       NOT NULL COMMENT '资源ID',
    allocation_id       BIGINT       DEFAULT NULL COMMENT '原分配关系ID',
    handover_qty        DECIMAL(18,4) NOT NULL DEFAULT 1 COMMENT '交接数量',
    before_status       VARCHAR(24)  DEFAULT NULL COMMENT '交接前状态',
    after_status        VARCHAR(24)  DEFAULT NULL COMMENT '交接后状态',
    condition_note      VARCHAR(1000) DEFAULT NULL COMMENT '资源状况说明',
    receiver_confirmed  TINYINT      NOT NULL DEFAULT 0 COMMENT '接收人是否确认',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_resource_handover_line (handover_id, line_no),
    KEY idx_gad_resource_handover_line_resource (resource_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD办公资源交接明细';

-- ---------------------------------------------------------
-- 23. 资源回收记录
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_resource_recovery (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    recovery_no         VARCHAR(64)  NOT NULL COMMENT '回收单号',
    resource_id         BIGINT       NOT NULL COMMENT '资源ID',
    allocation_id       BIGINT       DEFAULT NULL COMMENT '原分配关系ID',
    recovery_type       VARCHAR(24)  NOT NULL COMMENT 'VOLUNTARY/EXPIRED/REASSIGN/EMPLOYEE_EXIT/OTHER',
    recovery_reason     VARCHAR(1000) NOT NULL COMMENT '回收原因',
    recovery_location_id BIGINT      DEFAULT NULL COMMENT '回收存放地点',
    resource_condition  VARCHAR(1000) DEFAULT NULL COMMENT '回收时资源状态说明',
    status              VARCHAR(24)  NOT NULL DEFAULT 'DRAFT'
                                    COMMENT 'DRAFT/SUBMITTED/CONFIRMED/REJECTED/CANCELLED',
    recovered_by        BIGINT       DEFAULT NULL COMMENT '回收操作人',
    recovered_at        DATETIME     DEFAULT NULL COMMENT '回收时间',
    confirmed_by        BIGINT       DEFAULT NULL COMMENT '确认人',
    confirmed_at        DATETIME     DEFAULT NULL COMMENT '确认时间',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_resource_recovery_no (company_id, recovery_no),
    KEY idx_gad_resource_recovery_resource (company_id, resource_id, status),
    KEY idx_gad_resource_recovery_allocation (allocation_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD办公资源回收记录';

-- ---------------------------------------------------------
-- 24. 资源分配历史快照
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_resource_allocation_history (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    resource_id         BIGINT       NOT NULL COMMENT '资源ID',
    allocation_id       BIGINT       DEFAULT NULL COMMENT '分配关系ID',
    change_type         VARCHAR(32)  NOT NULL COMMENT 'ALLOCATE/CHANGE/TRANSFER/RECALL/EXPIRE/CLOSE',
    before_snapshot     JSON         DEFAULT NULL COMMENT '变更前快照',
    after_snapshot      JSON         NOT NULL COMMENT '变更后快照',
    change_reason       VARCHAR(1000) NOT NULL COMMENT '变更原因',
    source_type         VARCHAR(32)  DEFAULT NULL COMMENT '来源业务类型',
    source_id           BIGINT       DEFAULT NULL COMMENT '来源业务ID',
    operator_id         BIGINT       NOT NULL COMMENT '操作人',
    operated_at         DATETIME     NOT NULL COMMENT '操作时间',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_gad_resource_allocation_history (company_id, resource_id, operated_at),
    KEY idx_gad_resource_allocation_history_source (source_type, source_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD办公资源分配历史';

