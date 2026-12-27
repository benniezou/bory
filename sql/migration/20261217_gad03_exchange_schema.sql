-- ============================================================
-- GAD-03 办公资源管理 批次4C2：资源导入/导出/个人查询方案建表（4 张表）
--   1. gad_resource_import_batch     办公资源导入批次
--   2. gad_resource_import_line      办公资源导入明细
--   3. gad_resource_export_task      办公资源导出任务
--   4. gad_resource_query_profile    办公资源个人查询方案
--
-- 建表语句与 deploy/gad/02-DDL/原文/批次04-GAD-03办公资源管理.sql 保持一致（逐字摘录，未作修订）。
-- 幂等：CREATE TABLE IF NOT EXISTS，可重复执行。
-- 回滚（仅回滚本批，注意先备份数据）：
--   DROP TABLE IF EXISTS gad_resource_query_profile;
--   DROP TABLE IF EXISTS gad_resource_export_task;
--   DROP TABLE IF EXISTS gad_resource_import_line;
--   DROP TABLE IF EXISTS gad_resource_import_batch;
-- ============================================================

SET NAMES utf8mb4;

-- ---------------------------------------------------------
-- 34. 资源导入批次
-- 预检与正式建档分离，禁止上传后直接写入正式档案
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_resource_import_batch (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    batch_no            VARCHAR(64)  NOT NULL COMMENT '导入批次号',
    import_type         VARCHAR(24)  NOT NULL COMMENT 'INDIVIDUAL/BATCH/SHARED',
    file_name           VARCHAR(255) NOT NULL COMMENT '原始文件名',
    file_relation_id    BIGINT       DEFAULT NULL COMMENT '第01批公共附件关系ID',
    file_hash           VARCHAR(128) DEFAULT NULL COMMENT '文件摘要',
    total_rows          INT          NOT NULL DEFAULT 0 COMMENT '总行数',
    valid_rows          INT          NOT NULL DEFAULT 0 COMMENT '有效行数',
    error_rows          INT          NOT NULL DEFAULT 0 COMMENT '错误行数',
    success_rows        INT          NOT NULL DEFAULT 0 COMMENT '成功建档行数',
    status              VARCHAR(24)  NOT NULL DEFAULT 'UPLOADED'
                                    COMMENT 'UPLOADED/PRECHECKING/ERROR/READY/CONFIRMED/IMPORTING/COMPLETED/FAILED/CANCELLED',
    precheck_at         DATETIME     DEFAULT NULL COMMENT '预检时间',
    confirmed_by        BIGINT       DEFAULT NULL COMMENT '人工确认人',
    confirmed_at        DATETIME     DEFAULT NULL COMMENT '确认时间',
    completed_at        DATETIME     DEFAULT NULL COMMENT '完成时间',
    operator_id         BIGINT       NOT NULL COMMENT '操作人',
    error_report_file_id BIGINT      DEFAULT NULL COMMENT '错误报告附件ID',
    reconciliation_result JSON      DEFAULT NULL COMMENT '导入核对结果',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_resource_import_batch_no (company_id, batch_no),
    KEY idx_gad_resource_import_status (company_id, status, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD办公资源导入批次';

-- ---------------------------------------------------------
-- 35. 资源导入明细
-- 每条明细使用独立幂等标识，支持安全重试
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_resource_import_line (
    id                  BIGINT       NOT NULL COMMENT '主键',
    batch_id            BIGINT       NOT NULL COMMENT '导入批次ID',
    row_no              INT          NOT NULL COMMENT 'Excel行号',
    idempotency_key     VARCHAR(128) NOT NULL COMMENT '明细幂等标识',
    original_record_key VARCHAR(128) DEFAULT NULL COMMENT '原系统记录标识',
    raw_data            JSON         NOT NULL COMMENT '原始导入数据',
    normalized_data     JSON         DEFAULT NULL COMMENT '标准化数据',
    validation_result   JSON         DEFAULT NULL COMMENT '校验结果',
    error_message       TEXT         DEFAULT NULL COMMENT '错误信息',
    duplicate_resource_id BIGINT     DEFAULT NULL COMMENT '重复资源ID',
    created_resource_id BIGINT       DEFAULT NULL COMMENT '生成资源ID',
    status              VARCHAR(24)  NOT NULL DEFAULT 'PENDING'
                                    COMMENT 'PENDING/VALID/INVALID/DUPLICATE/CONFIRMED/IMPORTED/FAILED',
    imported_at         DATETIME     DEFAULT NULL COMMENT '导入时间',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_resource_import_line (batch_id, row_no),
    UNIQUE KEY uk_gad_resource_import_idempotency (batch_id, idempotency_key),
    KEY idx_gad_resource_import_line_status (batch_id, status),
    KEY idx_gad_resource_import_line_resource (created_resource_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD办公资源导入明细';

-- ---------------------------------------------------------
-- 36. 资源导出任务
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_resource_export_task (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    export_no           VARCHAR(64)  NOT NULL COMMENT '导出任务编号',
    export_type         VARCHAR(24)  NOT NULL COMMENT 'RESOURCE/HISTORY/ATTACHMENT_LIST',
    query_snapshot      JSON         NOT NULL COMMENT '查询条件快照',
    field_config        JSON         NOT NULL COMMENT '导出字段配置',
    permission_snapshot JSON         NOT NULL COMMENT '授权范围快照',
    mask_config         JSON         DEFAULT NULL COMMENT '脱敏配置',
    status              VARCHAR(20)  NOT NULL DEFAULT 'PENDING'
                                    COMMENT 'PENDING/PROCESSING/COMPLETED/FAILED/EXPIRED',
    operator_id         BIGINT       NOT NULL COMMENT '申请人',
    requested_at        DATETIME     NOT NULL COMMENT '申请时间',
    completed_at        DATETIME     DEFAULT NULL COMMENT '完成时间',
    file_relation_id    BIGINT       DEFAULT NULL COMMENT '导出文件附件关系ID',
    expire_at           DATETIME     DEFAULT NULL COMMENT '下载有效期',
    total_rows          INT          DEFAULT NULL COMMENT '导出记录数',
    error_message       VARCHAR(1000) DEFAULT NULL COMMENT '失败原因',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_resource_export_no (company_id, export_no),
    KEY idx_gad_resource_export_status (company_id, status, requested_at),
    KEY idx_gad_resource_export_operator (operator_id, requested_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD办公资源导出任务';

-- ---------------------------------------------------------
-- 37. 资源个人查询方案
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_resource_query_profile (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    employee_id         BIGINT       NOT NULL COMMENT '所属员工',
    profile_code        VARCHAR(64)  NOT NULL COMMENT '方案编码',
    profile_name        VARCHAR(128) NOT NULL COMMENT '方案名称',
    query_config        JSON         NOT NULL COMMENT '查询条件配置',
    column_config       JSON         DEFAULT NULL COMMENT '显示列配置',
    sort_config         JSON         DEFAULT NULL COMMENT '排序配置',
    is_default          TINYINT      NOT NULL DEFAULT 0 COMMENT '是否默认方案',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                    ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_resource_query_profile (company_id, employee_id, profile_code),
    KEY idx_gad_resource_query_profile_default (employee_id, is_default)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD办公资源个人查询方案';
