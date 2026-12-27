-- ============================================================
-- GAD-11 行政报表中心 批次9A：报表分类、报表定义、版本历史、数据集、数据集字段、指标定义建表（6 张表）
--   1. gad_report_category             GAD报表分类
--   2. gad_report_definition           GAD报表定义
--   3. gad_report_definition_version   GAD报表定义版本历史
--   4. gad_report_dataset              GAD报表数据集
--   5. gad_report_dataset_field        GAD报表数据集字段
--   6. gad_report_metric               GAD报表指标定义
--
-- 建表语句与 deploy/gad/02-DDL/原文/批次12-GAD-11行政报表中心.sql 保持一致（逐字摘录，未改动）。
-- 幂等：CREATE TABLE IF NOT EXISTS，可重复执行。
-- 回滚（仅回滚本批，注意先备份数据）：
--   DROP TABLE IF EXISTS gad_report_metric;
--   DROP TABLE IF EXISTS gad_report_dataset_field;
--   DROP TABLE IF EXISTS gad_report_dataset;
--   DROP TABLE IF EXISTS gad_report_definition_version;
--   DROP TABLE IF EXISTS gad_report_definition;
--   DROP TABLE IF EXISTS gad_report_category;
-- ============================================================

SET NAMES utf8mb4;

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
