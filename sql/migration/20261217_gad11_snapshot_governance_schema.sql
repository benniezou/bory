-- ============================================================
-- GAD-11 行政报表中心 批次9C：行政报表统计快照批次、统计快照明细、集团报表汇总批次、集团汇总明细、
-- 报表授权配置、报表访问审计、报表数据质量检查记录建表（7 张表）
--   1. gad_report_snapshot_batch        GAD行政报表统计快照批次
--   2. gad_report_snapshot_data         GAD行政报表统计快照明细
--   3. gad_report_group_summary_batch   GAD集团报表汇总批次
--   4. gad_report_group_summary_line    GAD集团报表汇总明细
--   5. gad_report_permission            GAD报表访问授权
--   6. gad_report_access_audit          GAD报表访问审计
--   7. gad_report_data_quality_check    GAD报表数据质量检查记录
--
-- 建表语句与 deploy/gad/02-DDL/原文/批次12-GAD-11行政报表中心.sql 保持一致（逐字摘录，未改动）。
-- 幂等：CREATE TABLE IF NOT EXISTS，可重复执行。
-- 回滚（仅回滚本批，注意先备份数据）：
--   DROP TABLE IF EXISTS gad_report_data_quality_check;
--   DROP TABLE IF EXISTS gad_report_access_audit;
--   DROP TABLE IF EXISTS gad_report_permission;
--   DROP TABLE IF EXISTS gad_report_group_summary_line;
--   DROP TABLE IF EXISTS gad_report_group_summary_batch;
--   DROP TABLE IF EXISTS gad_report_snapshot_data;
--   DROP TABLE IF EXISTS gad_report_snapshot_batch;
-- ============================================================

SET NAMES utf8mb4;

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
