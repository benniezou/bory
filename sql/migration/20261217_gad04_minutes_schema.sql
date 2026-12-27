-- ============================================================
-- GAD-04 会议管理 批次5E：会议纪要 / 会议决议 / 会议费用管理建表（7 张表）
--  27. gad_meeting_minutes               会议纪要
--  28. gad_meeting_minutes_version       会议纪要版本历史
--  29. gad_meeting_resolution            会议决议事项
--  30. gad_meeting_resolution_tracking   会议决议跟踪记录
--  31. gad_meeting_expense               会议费用登记
--  32. gad_meeting_expense_line          会议费用归集明细（COMMENT='GAD会议费用明细'）
--  33. gad_meeting_expense_sync_log      会议费用归集发送记录（COMMENT='GAD会议费用归集交接记录'）
--
-- 建表语句与 deploy/gad/02-DDL/原文/批次05-GAD-04会议管理.sql 保持一致（逐字摘录，未改动列/索引/约束）。
-- 幂等：CREATE TABLE IF NOT EXISTS，可重复执行。
-- 回滚（仅回滚本批，注意先备份数据）：
--   DROP TABLE IF EXISTS gad_meeting_expense_sync_log;
--   DROP TABLE IF EXISTS gad_meeting_expense_line;
--   DROP TABLE IF EXISTS gad_meeting_expense;
--   DROP TABLE IF EXISTS gad_meeting_resolution_tracking;
--   DROP TABLE IF EXISTS gad_meeting_resolution;
--   DROP TABLE IF EXISTS gad_meeting_minutes_version;
--   DROP TABLE IF EXISTS gad_meeting_minutes;
-- ============================================================

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS gad_meeting_minutes (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    minutes_no          VARCHAR(64)  NOT NULL COMMENT '纪要编号',
    meeting_id          BIGINT       NOT NULL COMMENT '会议ID',
    minutes_title       VARCHAR(255) NOT NULL COMMENT '纪要标题',
    minutes_content     LONGTEXT     DEFAULT NULL COMMENT '纪要正文',
    recorder_id         BIGINT       NOT NULL COMMENT '记录人',
    recorded_at         DATETIME     DEFAULT NULL COMMENT '记录时间',
    version_no          INT          NOT NULL DEFAULT 1 COMMENT '纪要版本',
    status              VARCHAR(20)  NOT NULL DEFAULT 'DRAFT'
                                    COMMENT 'DRAFT/CONFIRMED/PUBLISHED/ARCHIVED',
    confirmed_by        BIGINT       DEFAULT NULL COMMENT '确认人',
    confirmed_at        DATETIME     DEFAULT NULL COMMENT '确认时间',
    published_at        DATETIME     DEFAULT NULL COMMENT '发布时间',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                    ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_meeting_minutes_no (company_id, minutes_no),
    KEY idx_gad_meeting_minutes_meeting (meeting_id, version_no),
    KEY idx_gad_meeting_minutes_status (company_id, status, recorded_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD会议纪要';

-- ---------------------------------------------------------
-- 28. 会议纪要版本历史
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_meeting_minutes_version (
    id                  BIGINT       NOT NULL COMMENT '主键',
    minutes_id          BIGINT       NOT NULL COMMENT '纪要ID',
    version_no          INT          NOT NULL COMMENT '版本号',
    content_snapshot    LONGTEXT     NOT NULL COMMENT '纪要内容快照',
    change_reason       VARCHAR(1000) DEFAULT NULL COMMENT '修改原因',
    operator_id         BIGINT       NOT NULL COMMENT '修改人',
    operated_at         DATETIME     NOT NULL COMMENT '修改时间',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_meeting_minutes_version (minutes_id, version_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD会议纪要版本历史';

-- ---------------------------------------------------------
-- 29. 会议决议事项
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_meeting_resolution (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    resolution_no       VARCHAR(64)  NOT NULL COMMENT '决议编号',
    meeting_id          BIGINT       NOT NULL COMMENT '会议ID',
    minutes_id          BIGINT       DEFAULT NULL COMMENT '来源纪要ID',
    resolution_title    VARCHAR(255) NOT NULL COMMENT '决议标题',
    resolution_content  TEXT         NOT NULL COMMENT '决议内容',
    responsible_employee_id BIGINT   DEFAULT NULL COMMENT '责任员工HRM ID',
    responsible_dept_id BIGINT       DEFAULT NULL COMMENT '责任部门ID',
    planned_start_date  DATE         DEFAULT NULL COMMENT '计划开始日期',
    due_date            DATE         DEFAULT NULL COMMENT '要求完成日期',
    priority            VARCHAR(16)  NOT NULL DEFAULT 'NORMAL'
                                    COMMENT 'LOW/NORMAL/HIGH/URGENT',
    status              VARCHAR(24)  NOT NULL DEFAULT 'OPEN'
                                    COMMENT 'OPEN/IN_PROGRESS/COMPLETED/OVERDUE/CANCELLED',
    progress_percent    DECIMAL(5,2) NOT NULL DEFAULT 0 COMMENT '完成百分比',
    completion_note     VARCHAR(2000) DEFAULT NULL COMMENT '完成说明',
    completed_at        DATETIME     DEFAULT NULL COMMENT '完成时间',
    confirmed_by        BIGINT       DEFAULT NULL COMMENT '完成确认人',
    confirmed_at        DATETIME     DEFAULT NULL COMMENT '完成确认时间',
    created_by          BIGINT       NOT NULL COMMENT '建立人',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                    ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_meeting_resolution_no (company_id, resolution_no),
    KEY idx_gad_meeting_resolution_meeting (meeting_id, status),
    KEY idx_gad_meeting_resolution_responsible (responsible_employee_id, status, due_date),
    KEY idx_gad_meeting_resolution_dept (company_id, responsible_dept_id, status, due_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD会议决议事项';

-- ---------------------------------------------------------
-- 30. 会议决议跟踪记录
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_meeting_resolution_tracking (
    id                  BIGINT       NOT NULL COMMENT '主键',
    resolution_id       BIGINT       NOT NULL COMMENT '决议ID',
    progress_percent    DECIMAL(5,2) NOT NULL COMMENT '本次进度',
    progress_note       VARCHAR(2000) NOT NULL COMMENT '进度说明',
    issue_description   VARCHAR(2000) DEFAULT NULL COMMENT '遇到的问题',
    next_action         VARCHAR(2000) DEFAULT NULL COMMENT '下一步行动',
    operator_id         BIGINT       NOT NULL COMMENT '更新人',
    operated_at         DATETIME     NOT NULL COMMENT '更新时间',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_gad_meeting_resolution_tracking (resolution_id, operated_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD会议决议跟踪记录';

-- ---------------------------------------------------------
-- 31. 会议费用登记
-- 费用由GAD-04登记，GAD-10统一归集
-- 不直接在本表生成财务凭证或付款
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_meeting_expense (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    expense_no          VARCHAR(64)  NOT NULL COMMENT '费用登记编号',
    meeting_id          BIGINT       NOT NULL COMMENT '会议ID',
    expense_type        VARCHAR(32)  NOT NULL COMMENT 'VENUE/CATERING/TRANSPORT/EQUIPMENT/SUPPLIES/SERVICE/OTHER',
    expense_date        DATE         NOT NULL COMMENT '费用发生日期',
    expense_description VARCHAR(1000) DEFAULT NULL COMMENT '费用说明',
    supplier_id         BIGINT       DEFAULT NULL COMMENT '供应商模块ID',
    quantity            DECIMAL(18,4) DEFAULT NULL COMMENT '数量',
    unit_price          DECIMAL(18,4) DEFAULT NULL COMMENT '单价',
    amount              DECIMAL(18,2) NOT NULL COMMENT '费用金额',
    tax_amount          DECIMAL(18,2) DEFAULT NULL COMMENT '税额',
    currency_code       VARCHAR(8)   NOT NULL COMMENT '币种',
    exchange_rate       DECIMAL(18,8) DEFAULT NULL COMMENT '汇率快照',
    base_currency_amount DECIMAL(18,2) DEFAULT NULL COMMENT '本位币金额快照',
    cost_center_id      BIGINT       DEFAULT NULL COMMENT '成本中心引用ID',
    expense_category_id BIGINT       DEFAULT NULL COMMENT '费用类别引用ID',
    registration_status VARCHAR(20)  NOT NULL DEFAULT 'DRAFT'
                                    COMMENT 'DRAFT/SUBMITTED/CONFIRMED/REJECTED/CANCELLED',
    registered_by       BIGINT       NOT NULL COMMENT '登记人',
    registered_at       DATETIME     DEFAULT NULL COMMENT '登记时间',
    confirmed_by        BIGINT       DEFAULT NULL COMMENT '人工确认人',
    confirmed_at        DATETIME     DEFAULT NULL COMMENT '确认时间',
    gad10_collect_status VARCHAR(20) NOT NULL DEFAULT 'PENDING'
                                    COMMENT 'PENDING/SYNCED/FAILED/REVERSED',
    gad10_expense_id    BIGINT       DEFAULT NULL COMMENT 'GAD-10费用记录ID',
    gad10_synced_at     DATETIME     DEFAULT NULL COMMENT '归集时间',
    remark              VARCHAR(500) DEFAULT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                    ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_meeting_expense_no (company_id, expense_no),
    KEY idx_gad_meeting_expense_meeting (meeting_id, expense_date),
    KEY idx_gad_meeting_expense_collect (company_id, gad10_collect_status, expense_date),
    KEY idx_gad_meeting_expense_supplier (supplier_id, expense_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD会议费用登记';

-- ---------------------------------------------------------
-- 32. 会议费用归集明细
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_meeting_expense_line (
    id                  BIGINT       NOT NULL COMMENT '主键',
    expense_id          BIGINT       NOT NULL COMMENT '会议费用ID',
    line_no             INT          NOT NULL COMMENT '行号',
    expense_item        VARCHAR(200) NOT NULL COMMENT '费用项目',
    expense_description VARCHAR(1000) DEFAULT NULL COMMENT '项目说明',
    quantity            DECIMAL(18,4) DEFAULT NULL COMMENT '数量',
    unit_code           VARCHAR(32)  DEFAULT NULL COMMENT '单位',
    unit_price          DECIMAL(18,4) DEFAULT NULL COMMENT '单价',
    amount              DECIMAL(18,2) NOT NULL COMMENT '金额',
    tax_amount          DECIMAL(18,2) DEFAULT NULL COMMENT '税额',
    currency_code       VARCHAR(8)   NOT NULL COMMENT '币种',
    source_service_line_id BIGINT    DEFAULT NULL COMMENT '会议服务明细ID',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_meeting_expense_line (expense_id, line_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD会议费用明细';

-- ---------------------------------------------------------
-- 33. 会议费用归集发送记录
-- 用于GAD-04到GAD-10的可靠数据交接
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_meeting_expense_sync_log (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    expense_id          BIGINT       NOT NULL COMMENT '会议费用ID',
    sync_key            VARCHAR(128) NOT NULL COMMENT '幂等交接键',
    target_module       VARCHAR(32)  NOT NULL DEFAULT 'GAD-10',
    target_record_id    BIGINT       DEFAULT NULL COMMENT '目标费用记录ID',
    payload_snapshot    JSON         NOT NULL COMMENT '发送数据快照',
    sync_status         VARCHAR(20)  NOT NULL DEFAULT 'PENDING'
                                    COMMENT 'PENDING/SUCCESS/FAILED/REVERSED',
    attempt_count       INT          NOT NULL DEFAULT 0 COMMENT '尝试次数',
    last_attempt_at     DATETIME     DEFAULT NULL COMMENT '最近尝试时间',
    result_message      VARCHAR(2000) DEFAULT NULL COMMENT '处理结果',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                    ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_meeting_expense_sync_key (company_id, sync_key),
    KEY idx_gad_meeting_expense_sync_status (company_id, sync_status, created_at),
    KEY idx_gad_meeting_expense_sync_expense (expense_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD会议费用归集交接记录';
