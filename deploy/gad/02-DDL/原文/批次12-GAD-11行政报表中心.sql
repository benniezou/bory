-- =========================================================
-- BORY GAD-11 行政报表中心
-- 第12批：报表目录、指标、数据集、查询方案、
--         报表运行、导出、定时任务、订阅、快照及审计
-- MySQL 8.0+
-- =========================================================
-- ---------------------------------------------------------
-- 1. 行政报表分类
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_report_category (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       DEFAULT NULL COMMENT '公司ID，NULL表示集团公共分类',
    category_code       VARCHAR(64)  NOT NULL COMMENT '分类编码',
    category_name       VARCHAR(128) NOT NULL COMMENT '分类名称',
    parent_id           BIGINT       DEFAULT NULL COMMENT '父分类ID',
    category_path       VARCHAR(1000) DEFAULT NULL COMMENT '分类路径',
    category_level      INT          NOT NULL DEFAULT 1 COMMENT '分类层级',
    sort_order          INT          NOT NULL DEFAULT 0 COMMENT '排序',
    status              VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE/INACTIVE',
    remark              VARCHAR(1000) DEFAULT NULL,
    created_by          BIGINT       NOT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by          BIGINT       DEFAULT NULL,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_report_category (company_id, category_code),
    KEY idx_gad_report_category_parent (company_id, parent_id, sort_order)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD报表分类';
-- ---------------------------------------------------------
-- 2. 行政报表定义
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_report_definition (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       DEFAULT NULL COMMENT '公司ID，NULL表示集团级报表',
    report_code         VARCHAR(64)  NOT NULL COMMENT '报表编码',
    report_name         VARCHAR(128) NOT NULL COMMENT '报表名称',
    category_id         BIGINT       NOT NULL COMMENT '报表分类ID',
    report_type         VARCHAR(24)  NOT NULL COMMENT 'TABLE/CHART/DASHBOARD/DETAIL/MIXED',
    report_domain       VARCHAR(32)  NOT NULL COMMENT '业务域GAD-01至GAD-11',
    report_description  VARCHAR(2000) DEFAULT NULL COMMENT '报表说明',
    dataset_id          BIGINT       DEFAULT NULL COMMENT '默认数据集ID',
    report_config       JSON         DEFAULT NULL COMMENT '报表布局及展示配置',
    default_parameters  JSON         DEFAULT NULL COMMENT '默认参数配置',
    default_sort_config JSON         DEFAULT NULL COMMENT '默认排序配置',
    permission_code     VARCHAR(128) DEFAULT NULL COMMENT '报表访问权限编码',
    version             INT          NOT NULL DEFAULT 1 COMMENT '报表版本',
    report_status       VARCHAR(20)  NOT NULL DEFAULT 'DRAFT'
                                    COMMENT 'DRAFT/ACTIVE/INACTIVE/ARCHIVED',
    published_by        BIGINT       DEFAULT NULL COMMENT '发布人',
    published_at        DATETIME     DEFAULT NULL COMMENT '发布时间',
    created_by          BIGINT       NOT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by          BIGINT       DEFAULT NULL,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_report_definition (company_id, report_code),
    KEY idx_gad_report_definition_category (company_id, category_id, report_status),
    KEY idx_gad_report_definition_domain (report_domain, report_status),
    KEY idx_gad_report_definition_dataset (dataset_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD报表定义';
-- ---------------------------------------------------------
-- 3. 报表版本历史
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_report_definition_version (
    id                  BIGINT       NOT NULL COMMENT '主键',
    report_id           BIGINT       NOT NULL COMMENT '报表定义ID',
    version_no          INT          NOT NULL COMMENT '版本号',
    report_config       JSON         NOT NULL COMMENT '报表配置快照',
    parameter_config    JSON         DEFAULT NULL COMMENT '参数配置快照',
    dataset_id          BIGINT       DEFAULT NULL COMMENT '数据集ID快照',
    change_reason       VARCHAR(1000) DEFAULT NULL COMMENT '版本变更原因',
    published_by        BIGINT       DEFAULT NULL COMMENT '发布人',
    published_at        DATETIME     DEFAULT NULL COMMENT '发布时间',
    created_by          BIGINT       NOT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_report_definition_version (report_id, version_no),
    KEY idx_gad_report_definition_version_date (report_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD报表定义版本历史';
-- ---------------------------------------------------------
-- 4. 报表数据集
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_report_dataset (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       DEFAULT NULL COMMENT '公司ID，NULL表示集团公共数据集',
    dataset_code        VARCHAR(64)  NOT NULL COMMENT '数据集编码',
    dataset_name        VARCHAR(128) NOT NULL COMMENT '数据集名称',
    source_domain       VARCHAR(32)  NOT NULL COMMENT '数据来源业务域',
    dataset_type        VARCHAR(24)  NOT NULL COMMENT 'VIEW/AGGREGATE/SNAPSHOT/API',
    query_template      LONGTEXT     DEFAULT NULL COMMENT '受控查询模板标识或表达式',
    field_config        JSON         NOT NULL COMMENT '字段白名单配置',
    filter_config       JSON         DEFAULT NULL COMMENT '允许筛选条件配置',
    permission_config   JSON         DEFAULT NULL COMMENT '数据权限策略配置',
    refresh_mode        VARCHAR(20)  NOT NULL DEFAULT 'REALTIME'
                                    COMMENT 'REALTIME/SCHEDULED/MANUAL',
    dataset_version     INT          NOT NULL DEFAULT 1 COMMENT '数据集版本',
    dataset_status      VARCHAR(20)  NOT NULL DEFAULT 'DRAFT'
                                    COMMENT 'DRAFT/ACTIVE/INACTIVE',
    created_by          BIGINT       NOT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_report_dataset (company_id, dataset_code),
    KEY idx_gad_report_dataset_domain (source_domain, dataset_status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD报表数据集';
-- ---------------------------------------------------------
-- 5. 报表数据集字段
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_report_dataset_field (
    id                  BIGINT       NOT NULL COMMENT '主键',
    dataset_id          BIGINT       NOT NULL COMMENT '数据集ID',
    field_code          VARCHAR(64)  NOT NULL COMMENT '字段编码',
    field_name          VARCHAR(128) NOT NULL COMMENT '字段名称',
    source_field        VARCHAR(128) DEFAULT NULL COMMENT '来源字段标识',
    field_type          VARCHAR(24)  NOT NULL COMMENT 'STRING/INTEGER/DECIMAL/DATE/DATETIME/BOOLEAN',
    field_role          VARCHAR(24)  NOT NULL DEFAULT 'DIMENSION'
                                    COMMENT 'DIMENSION/MEASURE/FILTER',
    aggregation_type    VARCHAR(24)  DEFAULT NULL COMMENT 'SUM/COUNT/AVG/MAX/MIN/NONE',
    is_filterable       TINYINT      NOT NULL DEFAULT 0 COMMENT '是否可筛选',
    is_sortable         TINYINT      NOT NULL DEFAULT 0 COMMENT '是否可排序',
    is_exportable       TINYINT      NOT NULL DEFAULT 1 COMMENT '是否可导出',
    is_sensitive        TINYINT      NOT NULL DEFAULT 0 COMMENT '是否敏感字段',
    mask_rule           VARCHAR(32)  DEFAULT NULL COMMENT '脱敏规则',
    sort_order          INT          NOT NULL DEFAULT 0,
    field_status        VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_report_dataset_field (dataset_id, field_code),
    KEY idx_gad_report_dataset_field_order (dataset_id, sort_order)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD报表数据集字段';
-- ---------------------------------------------------------
-- 6. 报表指标定义
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_report_metric (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       DEFAULT NULL COMMENT '公司ID，NULL表示集团指标',
    metric_code         VARCHAR(64)  NOT NULL COMMENT '指标编码',
    metric_name         VARCHAR(128) NOT NULL COMMENT '指标名称',
    metric_domain       VARCHAR(32)  NOT NULL COMMENT '业务域',
    metric_type         VARCHAR(24)  NOT NULL COMMENT 'COUNT/SUM/AVG/RATIO/RATE/DURATION',
    dataset_id          BIGINT       NOT NULL COMMENT '数据集ID',
    expression_config   JSON         NOT NULL COMMENT '受控指标表达式配置',
    unit_name           VARCHAR(32)  DEFAULT NULL COMMENT '指标单位',
    precision_scale     INT          NOT NULL DEFAULT 2 COMMENT '展示精度',
    currency_mode       VARCHAR(24)  DEFAULT NULL COMMENT 'NONE/ORIGINAL/BASE',
    metric_description  VARCHAR(1000) DEFAULT NULL,
    metric_version      INT          NOT NULL DEFAULT 1,
    metric_status       VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    created_by          BIGINT       NOT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_report_metric (company_id, metric_code),
    KEY idx_gad_report_metric_domain (metric_domain, metric_status),
    KEY idx_gad_report_metric_dataset (dataset_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD报表指标定义';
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
-- ---------------------------------------------------------
-- 14. 行政报表统计快照批次
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_report_snapshot_batch (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       DEFAULT NULL COMMENT '公司ID，NULL表示集团汇总',
    snapshot_no         VARCHAR(64)  NOT NULL COMMENT '快照批次编号',
    snapshot_domain     VARCHAR(32)  NOT NULL COMMENT '业务域',
    snapshot_type       VARCHAR(24)  NOT NULL COMMENT 'DAILY/MONTHLY/QUARTERLY/YEARLY/MANUAL',
    period_code         VARCHAR(32)  NOT NULL COMMENT '统计期间',
    data_cutoff_at      DATETIME     NOT NULL COMMENT '数据截止时间',
    currency_view       VARCHAR(24)  NOT NULL DEFAULT 'ORIGINAL'
                                    COMMENT 'ORIGINAL/BASE',
    base_currency_code  CHAR(3)      DEFAULT NULL COMMENT '折算本位币',
    exchange_rate_date  DATE         DEFAULT NULL COMMENT '财务汇率日期',
    snapshot_status     VARCHAR(24)  NOT NULL DEFAULT 'GENERATING'
                                    COMMENT 'GENERATING/SUCCESS/FAILED/SUPERSEDED',
    record_count        BIGINT       NOT NULL DEFAULT 0 COMMENT '快照记录数',
    error_message       VARCHAR(2000) DEFAULT NULL,
    generated_by        BIGINT       DEFAULT NULL COMMENT '生成用户或系统账号',
    generated_at        DATETIME     DEFAULT NULL COMMENT '生成时间',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_report_snapshot_no (company_id, snapshot_no),
    KEY idx_gad_report_snapshot_period (snapshot_domain, period_code, snapshot_type),
    KEY idx_gad_report_snapshot_status (company_id, snapshot_status, generated_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD行政报表统计快照批次';
-- ---------------------------------------------------------
-- 15. 行政报表统计快照明细
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_report_snapshot_data (
    id                  BIGINT       NOT NULL COMMENT '主键',
    snapshot_batch_id   BIGINT       NOT NULL COMMENT '快照批次ID',
    company_id          BIGINT       NOT NULL COMMENT '统计公司ID',
    dimension_key       VARCHAR(255) NOT NULL COMMENT '维度组合键',
    dimension_snapshot  JSON         NOT NULL COMMENT '维度数据快照',
    metric_snapshot     JSON         NOT NULL COMMENT '指标数值快照',
    currency_code       CHAR(3)      DEFAULT NULL COMMENT '原币币种',
    original_amount     DECIMAL(20,6) DEFAULT NULL COMMENT '原币金额',
    base_currency_code  CHAR(3)      DEFAULT NULL COMMENT '本位币',
    base_amount         DECIMAL(20,6) DEFAULT NULL COMMENT '本位币金额',
    exchange_rate       DECIMAL(20,10) DEFAULT NULL COMMENT '汇率快照',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_report_snapshot_data (snapshot_batch_id, company_id, dimension_key),
    KEY idx_gad_report_snapshot_data_company (snapshot_batch_id, company_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD行政报表统计快照明细';
-- ---------------------------------------------------------
-- 16. 集团报表汇总批次
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_report_group_summary_batch (
    id                  BIGINT       NOT NULL COMMENT '主键',
    summary_no          VARCHAR(64)  NOT NULL COMMENT '集团汇总编号',
    report_id           BIGINT       NOT NULL COMMENT '报表ID',
    period_code         VARCHAR(32)  NOT NULL COMMENT '统计期间',
    summary_mode        VARCHAR(24)  NOT NULL COMMENT 'ORIGINAL_CURRENCY/BASE_CURRENCY',
    base_currency_code  CHAR(3)      DEFAULT NULL COMMENT '折算本位币',
    exchange_rate_date  DATE         DEFAULT NULL COMMENT '汇率日期',
    company_count       INT          NOT NULL DEFAULT 0 COMMENT '公司数量',
    summary_status      VARCHAR(24)  NOT NULL DEFAULT 'GENERATING'
                                    COMMENT 'GENERATING/SUCCESS/FAILED',
    generated_by        BIGINT       NOT NULL,
    generated_at        DATETIME     DEFAULT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_report_group_summary_no (summary_no),
    KEY idx_gad_report_group_summary_period (report_id, period_code, summary_mode)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD集团报表汇总批次';
-- ---------------------------------------------------------
-- 17. 集团报表汇总明细
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_report_group_summary_line (
    id                  BIGINT       NOT NULL COMMENT '主键',
    summary_batch_id    BIGINT       NOT NULL COMMENT '集团汇总批次ID',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    currency_code       CHAR(3)      NOT NULL COMMENT '原币币种',
    metric_snapshot     JSON         NOT NULL COMMENT '指标快照',
    original_amount     DECIMAL(20,6) DEFAULT NULL COMMENT '原币金额',
    base_currency_code  CHAR(3)      DEFAULT NULL COMMENT '本位币',
    base_amount         DECIMAL(20,6) DEFAULT NULL COMMENT '折算金额',
    exchange_rate       DECIMAL(20,10) DEFAULT NULL COMMENT '汇率快照',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_report_group_summary_line (summary_batch_id, company_id, currency_code),
    KEY idx_gad_report_group_summary_line_company (company_id, summary_batch_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD集团报表汇总明细';
-- ---------------------------------------------------------
-- 18. 报表授权配置
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_report_permission (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       DEFAULT NULL COMMENT '公司ID，NULL表示集团级',
    report_id           BIGINT       NOT NULL COMMENT '报表ID',
    principal_type      VARCHAR(24)  NOT NULL COMMENT 'USER/ROLE/DEPARTMENT',
    principal_id        BIGINT       NOT NULL COMMENT '用户/角色/部门ID',
    permission_type     VARCHAR(24)  NOT NULL COMMENT 'VIEW/EXPORT/CONFIGURE/SHARE',
    data_scope_type     VARCHAR(24)  NOT NULL DEFAULT 'INHERIT'
                                    COMMENT 'INHERIT/COMPANY/GROUP/DEPARTMENT/SELF',
    permission_status   VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    effective_from      DATETIME     DEFAULT NULL COMMENT '生效时间',
    effective_to        DATETIME     DEFAULT NULL COMMENT '失效时间',
    granted_by          BIGINT       NOT NULL COMMENT '授权人',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_report_permission (company_id, report_id, principal_type, principal_id, permission_type),
    KEY idx_gad_report_permission_principal (principal_type, principal_id, permission_status),
    KEY idx_gad_report_permission_report (report_id, permission_status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD报表访问授权';
-- ---------------------------------------------------------
-- 19. 报表访问审计
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_report_access_audit (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       DEFAULT NULL COMMENT '访问公司ID',
    user_id             BIGINT       NOT NULL COMMENT '访问用户ID',
    report_id           BIGINT       DEFAULT NULL COMMENT '报表ID',
    report_run_id       BIGINT       DEFAULT NULL COMMENT '运行记录ID',
    access_type         VARCHAR(24)  NOT NULL COMMENT 'VIEW/QUERY/EXPORT/SHARE/DOWNLOAD',
    access_result       VARCHAR(20)  NOT NULL COMMENT 'SUCCESS/DENIED/FAILED',
    data_scope_snapshot JSON         DEFAULT NULL COMMENT '数据范围快照',
    parameter_summary   JSON         DEFAULT NULL COMMENT '查询参数摘要',
    client_ip           VARCHAR(64)  DEFAULT NULL COMMENT '客户端IP',
    user_agent          VARCHAR(500) DEFAULT NULL COMMENT '客户端信息',
    failure_reason      VARCHAR(1000) DEFAULT NULL COMMENT '失败原因',
    accessed_at         DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_gad_report_access_user (company_id, user_id, accessed_at),
    KEY idx_gad_report_access_report (report_id, accessed_at),
    KEY idx_gad_report_access_type (access_type, access_result, accessed_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD报表访问审计';
-- ---------------------------------------------------------
-- 20. 报表数据质量检查记录
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_report_data_quality_check (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       DEFAULT NULL COMMENT '公司ID',
    check_no            VARCHAR(64)  NOT NULL COMMENT '检查编号',
    source_domain       VARCHAR(32)  NOT NULL COMMENT '数据来源业务域',
    dataset_id          BIGINT       DEFAULT NULL COMMENT '数据集ID',
    check_type          VARCHAR(32)  NOT NULL COMMENT 'COMPLETENESS/CONSISTENCY/DUPLICATE/AMOUNT/REFERENCE',
    check_description  VARCHAR(2000) NOT NULL COMMENT '检查内容',
    expected_value      VARCHAR(500) DEFAULT NULL COMMENT '预期值',
    actual_value        VARCHAR(500) DEFAULT NULL COMMENT '实际值',
    affected_count      BIGINT       NOT NULL DEFAULT 0 COMMENT '影响记录数',
    check_result        VARCHAR(20)  NOT NULL COMMENT 'PASS/WARNING/FAILED',
    check_details       JSON         DEFAULT NULL COMMENT '异常详情',
    checked_at          DATETIME     NOT NULL COMMENT '检查时间',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_report_quality_check (company_id, check_no),
    KEY idx_gad_report_quality_domain (source_domain, check_result, checked_at),
    KEY idx_gad_report_quality_dataset (dataset_id, checked_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD报表数据质量检查记录';