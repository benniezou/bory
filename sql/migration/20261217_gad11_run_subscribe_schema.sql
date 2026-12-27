-- ============================================================
-- GAD-11 行政报表中心 批次9B：用户报表查询方案、报表运行记录、运行结果文件、导出任务、定时运行计划、报表订阅、订阅发送记录建表（7 张表）
--   1. gad_report_query_profile           GAD报表用户查询方案
--   2. gad_report_run                     GAD报表运行记录
--   3. gad_report_run_file                GAD报表运行结果文件
--   4. gad_report_export_task             GAD报表导出任务
--   5. gad_report_schedule                GAD报表定时运行计划
--   6. gad_report_subscription            GAD报表订阅
--   7. gad_report_subscription_delivery   GAD报表订阅发送记录
--
-- 建表语句与 deploy/gad/02-DDL/原文/批次12-GAD-11行政报表中心.sql 保持一致（逐字摘录，未改动）。
-- 幂等：CREATE TABLE IF NOT EXISTS，可重复执行。
-- 回滚（仅回滚本批，注意先备份数据）：
--   DROP TABLE IF EXISTS gad_report_subscription_delivery;
--   DROP TABLE IF EXISTS gad_report_subscription;
--   DROP TABLE IF EXISTS gad_report_schedule;
--   DROP TABLE IF EXISTS gad_report_export_task;
--   DROP TABLE IF EXISTS gad_report_run_file;
--   DROP TABLE IF EXISTS gad_report_run;
--   DROP TABLE IF EXISTS gad_report_query_profile;
-- ============================================================

SET NAMES utf8mb4;

-- ---------------------------------------------------------
-- 7. 用户报表查询方案
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_report_query_profile (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    user_id             BIGINT       NOT NULL COMMENT '用户ID',
    report_id           BIGINT       NOT NULL COMMENT '报表ID',
    profile_code        VARCHAR(64)  NOT NULL COMMENT '方案编码',
    profile_name        VARCHAR(128) NOT NULL COMMENT '方案名称',
    is_default          TINYINT      NOT NULL DEFAULT 0 COMMENT '是否默认方案',
    filter_config       JSON         DEFAULT NULL COMMENT '筛选条件',
    column_config       JSON         DEFAULT NULL COMMENT '显示字段配置',
    sort_config         JSON         DEFAULT NULL COMMENT '排序配置',
    group_config        JSON         DEFAULT NULL COMMENT '分组配置',
    chart_config        JSON         DEFAULT NULL COMMENT '图表配置',
    visibility          VARCHAR(20)  NOT NULL DEFAULT 'PRIVATE'
                                    COMMENT 'PRIVATE/SHARED',
    profile_status      VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_report_query_profile (company_id, user_id, report_id, profile_code),
    KEY idx_gad_report_query_profile_default (company_id, user_id, report_id, is_default)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD报表用户查询方案';
-- ---------------------------------------------------------
-- 8. 报表运行记录
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_report_run (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '执行公司ID',
    run_no              VARCHAR(64)  NOT NULL COMMENT '运行编号',
    report_id           BIGINT       NOT NULL COMMENT '报表ID',
    report_version      INT          NOT NULL COMMENT '报表版本快照',
    dataset_id          BIGINT       DEFAULT NULL COMMENT '数据集ID',
    execution_type      VARCHAR(24)  NOT NULL COMMENT 'MANUAL/SCHEDULED/SUBSCRIPTION',
    query_parameters    JSON         DEFAULT NULL COMMENT '查询参数快照',
    data_scope_snapshot JSON         DEFAULT NULL COMMENT '数据权限范围快照',
    currency_view       VARCHAR(24)  DEFAULT NULL COMMENT 'ORIGINAL/BASE/MIXED',
    base_currency_code  CHAR(3)      DEFAULT NULL COMMENT '折算本位币',
    exchange_rate_date  DATE         DEFAULT NULL COMMENT '汇率日期',
    execution_status    VARCHAR(24)  NOT NULL DEFAULT 'PENDING'
                                    COMMENT 'PENDING/RUNNING/SUCCESS/FAILED/CANCELLED',
    result_count        BIGINT       DEFAULT NULL COMMENT '结果行数',
    execution_duration_ms BIGINT     DEFAULT NULL COMMENT '执行耗时毫秒',
    error_message       VARCHAR(2000) DEFAULT NULL,
    executed_by         BIGINT       NOT NULL COMMENT '执行用户',
    started_at          DATETIME     DEFAULT NULL,
    completed_at        DATETIME     DEFAULT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_report_run_no (company_id, run_no),
    KEY idx_gad_report_run_report (company_id, report_id, created_at),
    KEY idx_gad_report_run_status (company_id, execution_status, created_at),
    KEY idx_gad_report_run_user (company_id, executed_by, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD报表运行记录';
-- ---------------------------------------------------------
-- 9. 报表运行结果文件
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_report_run_file (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    report_run_id       BIGINT       NOT NULL COMMENT '报表运行ID',
    file_relation_id    BIGINT       NOT NULL COMMENT '公共附件关系ID',
    file_type           VARCHAR(24)  NOT NULL COMMENT 'EXCEL/PDF/CSV/IMAGE/OTHER',
    file_name           VARCHAR(255) NOT NULL COMMENT '文件名称',
    file_size           BIGINT       DEFAULT NULL COMMENT '文件大小',
    file_status         VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    expires_at          DATETIME     DEFAULT NULL COMMENT '下载有效期',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_report_run_file (report_run_id, file_relation_id),
    KEY idx_gad_report_run_file_expire (company_id, expires_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD报表运行结果文件';
-- ---------------------------------------------------------
-- 10. 报表导出任务
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_report_export_task (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    export_no           VARCHAR(64)  NOT NULL COMMENT '导出任务编号',
    report_id           BIGINT       NOT NULL COMMENT '报表ID',
    report_run_id       BIGINT       DEFAULT NULL COMMENT '报表运行记录ID',
    export_format       VARCHAR(16)  NOT NULL COMMENT 'XLSX/CSV/PDF',
    export_parameters   JSON         DEFAULT NULL COMMENT '导出参数快照',
    field_snapshot      JSON         DEFAULT NULL COMMENT '导出字段快照',
    permission_snapshot JSON         DEFAULT NULL COMMENT '导出权限快照',
    masking_applied     TINYINT      NOT NULL DEFAULT 1 COMMENT '是否应用脱敏',
    task_status         VARCHAR(24)  NOT NULL DEFAULT 'PENDING'
                                    COMMENT 'PENDING/RUNNING/SUCCESS/FAILED/CANCELLED/EXPIRED',
    file_relation_id    BIGINT       DEFAULT NULL COMMENT '导出文件公共附件关系ID',
    file_name           VARCHAR(255) DEFAULT NULL COMMENT '导出文件名',
    file_size           BIGINT       DEFAULT NULL COMMENT '文件大小',
    expires_at          DATETIME     DEFAULT NULL COMMENT '文件过期时间',
    error_message       VARCHAR(2000) DEFAULT NULL,
    requested_by        BIGINT       NOT NULL COMMENT '申请人',
    requested_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at        DATETIME     DEFAULT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_report_export_no (company_id, export_no),
    KEY idx_gad_report_export_status (company_id, task_status, requested_at),
    KEY idx_gad_report_export_user (company_id, requested_by, requested_at),
    KEY idx_gad_report_export_expire (company_id, expires_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD报表导出任务';
-- ---------------------------------------------------------
-- 11. 报表定时运行计划
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_report_schedule (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    schedule_code       VARCHAR(64)  NOT NULL COMMENT '计划编码',
    schedule_name       VARCHAR(128) NOT NULL COMMENT '计划名称',
    report_id           BIGINT       NOT NULL COMMENT '报表ID',
    schedule_type       VARCHAR(24)  NOT NULL COMMENT 'DAILY/WEEKLY/MONTHLY/QUARTERLY/YEARLY/CRON',
    schedule_expression VARCHAR(128) DEFAULT NULL COMMENT '定时表达式',
    timezone_code       VARCHAR(64)  NOT NULL DEFAULT 'Asia/Shanghai' COMMENT '时区',
    parameter_config    JSON         DEFAULT NULL COMMENT '运行参数',
    export_format       VARCHAR(16)  DEFAULT NULL COMMENT '导出格式',
    schedule_status     VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE/PAUSED/INACTIVE',
    next_run_at         DATETIME     DEFAULT NULL COMMENT '下次执行时间',
    last_run_at         DATETIME     DEFAULT NULL COMMENT '上次执行时间',
    created_by          BIGINT       NOT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_report_schedule (company_id, schedule_code),
    KEY idx_gad_report_schedule_next (schedule_status, next_run_at),
    KEY idx_gad_report_schedule_report (company_id, report_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD报表定时运行计划';
-- ---------------------------------------------------------
-- 12. 报表订阅
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_report_subscription (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    subscription_no     VARCHAR(64)  NOT NULL COMMENT '订阅编号',
    report_id           BIGINT       NOT NULL COMMENT '报表ID',
    subscriber_user_id  BIGINT       NOT NULL COMMENT '订阅用户ID',
    subscription_name   VARCHAR(128) DEFAULT NULL COMMENT '订阅名称',
    schedule_type       VARCHAR(24)  NOT NULL COMMENT 'DAILY/WEEKLY/MONTHLY/QUARTERLY',
    delivery_channel    VARCHAR(24)  NOT NULL COMMENT 'IN_APP/EMAIL/OTHER',
    export_format       VARCHAR(16)  DEFAULT NULL COMMENT '导出格式',
    parameter_config    JSON         DEFAULT NULL COMMENT '订阅查询参数',
    subscription_status VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE'
                                    COMMENT 'ACTIVE/PAUSED/CANCELLED',
    next_delivery_at    DATETIME     DEFAULT NULL COMMENT '下次发送时间',
    last_delivery_at    DATETIME     DEFAULT NULL COMMENT '上次发送时间',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_report_subscription (company_id, subscription_no),
    KEY idx_gad_report_subscription_user (company_id, subscriber_user_id, subscription_status),
    KEY idx_gad_report_subscription_next (subscription_status, next_delivery_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD报表订阅';
-- ---------------------------------------------------------
-- 13. 报表订阅发送记录
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_report_subscription_delivery (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    subscription_id     BIGINT       NOT NULL COMMENT '订阅ID',
    report_run_id       BIGINT       DEFAULT NULL COMMENT '报表运行ID',
    delivery_no         VARCHAR(64)  NOT NULL COMMENT '发送编号',
    delivery_channel    VARCHAR(24)  NOT NULL COMMENT 'IN_APP/EMAIL/OTHER',
    recipient_snapshot  VARCHAR(1000) NOT NULL COMMENT '接收对象快照',
    delivery_status     VARCHAR(24)  NOT NULL DEFAULT 'PENDING'
                                    COMMENT 'PENDING/SENDING/SUCCESS/FAILED',
    error_message       VARCHAR(2000) DEFAULT NULL,
    sent_at             DATETIME     DEFAULT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_report_subscription_delivery (company_id, delivery_no),
    KEY idx_gad_report_subscription_delivery (subscription_id, created_at),
    KEY idx_gad_report_subscription_delivery_status (company_id, delivery_status, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD报表订阅发送记录';
