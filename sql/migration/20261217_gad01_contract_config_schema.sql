-- ============================================================
-- 20261217_gad01_contract_config_schema.sql
-- GAD-01 行政基础管理 批次1A：行政合同档案 + 行政服务配置 表结构（4 张）
-- 来源：deploy/gad/02-DDL/原文/批次02-GAD-01行政基础管理.sql（§5 / §6 / §9 / §10 原文照抄）
--   * 行政合同：gad_contract / gad_contract_version
--   * 服务配置：gad_service_config / gad_service_config_history
-- 说明：
--   * 全部 CREATE TABLE IF NOT EXISTS，可重复执行
--   * 不包含业务字典种子与主数据种子
-- 回滚（人工确认后执行，默认注释）：
--   DROP TABLE IF EXISTS gad_contract_version, gad_contract,
--     gad_service_config_history, gad_service_config;
-- ============================================================

SET NAMES utf8mb4;

-- ---------------------------------------------------------
-- 5. 行政合同档案
-- 合同档案关联服务商；财务付款及凭证由财务模块处理
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_contract (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '所属公司ID',
    contract_code       VARCHAR(64)  NOT NULL COMMENT '合同编号',
    contract_name       VARCHAR(200) NOT NULL COMMENT '合同名称',
    contract_type       VARCHAR(64)  NOT NULL COMMENT '合同类型编码',
    provider_id         BIGINT       DEFAULT NULL COMMENT '行政服务商ID',
    supplier_id         BIGINT       DEFAULT NULL COMMENT '供应商模块供应商ID',
    sign_date           DATE         DEFAULT NULL COMMENT '签订日期',
    start_date          DATE         NOT NULL COMMENT '合同开始日期',
    end_date            DATE         NOT NULL COMMENT '合同结束日期',
    currency_code       VARCHAR(8)   DEFAULT NULL COMMENT '币种编码',
    contract_amount     DECIMAL(18,2) DEFAULT NULL COMMENT '合同金额',
    tax_rate            DECIMAL(8,4) DEFAULT NULL COMMENT '税率',
    responsible_dept_id BIGINT       DEFAULT NULL COMMENT '责任部门ID',
    responsible_user_id BIGINT       DEFAULT NULL COMMENT '合同责任人',
    renewal_flag        TINYINT      NOT NULL DEFAULT 0 COMMENT '是否允许续约',
    reminder_days       INT          DEFAULT NULL COMMENT '到期提前提醒天数',
    status              VARCHAR(20)  NOT NULL DEFAULT 'DRAFT'
                                    COMMENT 'DRAFT/ACTIVE/EXPIRED/TERMINATED/CLOSED',
    contract_summary    VARCHAR(2000) DEFAULT NULL COMMENT '合同摘要',
    termination_reason  VARCHAR(1000) DEFAULT NULL COMMENT '终止原因',
    terminated_at       DATETIME     DEFAULT NULL COMMENT '终止时间',
    remark              VARCHAR(500) DEFAULT NULL COMMENT '备注',
    created_by          BIGINT       DEFAULT NULL COMMENT '创建人',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_by          BIGINT       DEFAULT NULL COMMENT '更新人',
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                    ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_contract_company_code (company_id, contract_code),
    KEY idx_gad_contract_provider (company_id, provider_id),
    KEY idx_gad_contract_supplier (supplier_id),
    KEY idx_gad_contract_status_date (company_id, status, end_date),
    KEY idx_gad_contract_responsible (responsible_dept_id, responsible_user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
  COMMENT='GAD行政合同档案';

-- ---------------------------------------------------------
-- 6. 行政合同版本/变更记录
-- 合同正文及附件通过公共文件关系表关联
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_contract_version (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '所属公司ID',
    contract_id         BIGINT       NOT NULL COMMENT '合同档案ID',
    version_no          INT          NOT NULL COMMENT '版本序号',
    change_type         VARCHAR(32)  NOT NULL COMMENT 'CREATE/AMEND/RENEW/TERMINATE',
    before_snapshot     JSON         DEFAULT NULL COMMENT '变更前快照',
    after_snapshot      JSON         NOT NULL COMMENT '变更后快照',
    change_reason       VARCHAR(1000) NOT NULL COMMENT '变更原因',
    submitter_id        BIGINT       NOT NULL COMMENT '提交人',
    submitted_at        DATETIME     NOT NULL COMMENT '提交时间',
    reviewer_id         BIGINT       DEFAULT NULL COMMENT '人工审核人',
    reviewed_at         DATETIME     DEFAULT NULL COMMENT '审核时间',
    review_result       VARCHAR(20)  DEFAULT NULL COMMENT 'APPROVED/REJECTED',
    review_comment      VARCHAR(1000) DEFAULT NULL COMMENT '审核意见',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_contract_version (contract_id, version_no),
    KEY idx_gad_contract_version_company (company_id, contract_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
  COMMENT='GAD行政合同版本记录';

-- ---------------------------------------------------------
-- 9. GAD业务服务配置
-- 配置按公司隔离；配置变更保留版本
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_service_config (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '所属公司ID',
    config_group        VARCHAR(64)  NOT NULL COMMENT '配置分组',
    config_key          VARCHAR(128) NOT NULL COMMENT '配置键',
    config_name         VARCHAR(128) NOT NULL COMMENT '配置名称',
    config_value        JSON         DEFAULT NULL COMMENT '配置值',
    value_type          VARCHAR(20)  NOT NULL DEFAULT 'JSON'
                                    COMMENT 'STRING/NUMBER/BOOLEAN/JSON',
    description         VARCHAR(500) DEFAULT NULL COMMENT '配置说明',
    is_enabled          TINYINT      NOT NULL DEFAULT 1 COMMENT '是否启用',
    version_no          INT          NOT NULL DEFAULT 1 COMMENT '配置版本',
    effective_at        DATETIME     DEFAULT NULL COMMENT '生效时间',
    created_by          BIGINT       DEFAULT NULL COMMENT '创建人',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_by          BIGINT       DEFAULT NULL COMMENT '更新人',
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                    ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_service_config (company_id, config_group, config_key),
    KEY idx_gad_service_config_enabled (company_id, is_enabled)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
  COMMENT='GAD公司级业务服务配置';

-- ---------------------------------------------------------
-- 10. GAD业务服务配置版本历史
-- 变更记录追加保存，不能覆盖已生效历史版本
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_service_config_history (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '所属公司ID',
    config_id           BIGINT       NOT NULL COMMENT '配置ID',
    version_no          INT          NOT NULL COMMENT '配置版本号',
    before_value        JSON         DEFAULT NULL COMMENT '变更前配置',
    after_value         JSON         NOT NULL COMMENT '变更后配置',
    change_reason       VARCHAR(1000) NOT NULL COMMENT '变更原因',
    operator_id         BIGINT       NOT NULL COMMENT '操作人',
    operated_at         DATETIME     NOT NULL COMMENT '操作时间',
    reviewer_id         BIGINT       DEFAULT NULL COMMENT '人工审核人',
    reviewed_at         DATETIME     DEFAULT NULL COMMENT '审核时间',
    review_result       VARCHAR(20)  DEFAULT NULL COMMENT 'APPROVED/REJECTED',
    review_comment      VARCHAR(1000) DEFAULT NULL COMMENT '审核意见',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_service_config_history (config_id, version_no),
    KEY idx_gad_service_config_history_company (company_id, config_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
  COMMENT='GAD业务服务配置变更历史';

SELECT COUNT(*) AS tables_present
FROM information_schema.tables
WHERE table_schema = DATABASE()
  AND table_name IN ('gad_contract', 'gad_contract_version',
                     'gad_service_config', 'gad_service_config_history');
