-- 20261216_gad_schema_and_dicts.sql
-- GAD 行政管理迁移落库：16 张表（字典 2 + 办公场所 2 + 服务商 9 + 车辆 3）与 2 组必需字典种子
-- 依据（只读参考，不修改 deploy/）：
--   * 字典 / 办公场所：deploy/gad/02-DDL/GAD-ALL-DDL-V2.3.sql（与当前 OfficeSite / OfficeSiteHistory 实体一致）
--   * 服务商 9 表：deploy/gad/02-DDL/GAD-SP-DDL-V1.0.sql §1 + §2
--       - 已将 §4 的 primary_guard 生成列与 uk_gad_sp_location_primary 直接整合进 gad_service_provider_location 建表
--       - 不执行 §3（旧主档迁移）、§4.2（分类表已含生成列，重复 ALTER 报 1060）、§5（业务分类种子待业务确认）
--   * 车辆 3 表：deploy/gad/02-DDL/GAD-08-第01批-车辆基础与驾驶员-定稿-V1.0.sql.superseded A1/A2/A4
--       - 与当前 VehicleCategory / Vehicle / VehicleStatusHistory 实体一致（V2.3 旧车辆定义与代码冲突，不采用）
-- 约定：
--   * 全部 CREATE TABLE IF NOT EXISTS，可重复执行
--   * 不删除、不修改既有 site / site_change_log / site_usage / asset_* / md_equipment* 表
--   * 字典种子按业务唯一键 NOT EXISTS 守卫；gad_place_usage 的 item_code 为本次确定的编码（设计文档只给中文标签）
--   * 执行后在本地 aerps 校验；回滚见文末注释（仅未投产环境使用）
SET NAMES utf8mb4;

-- =====================================================================
-- 一、GAD 业务字典（2 张）
-- =====================================================================
CREATE TABLE IF NOT EXISTS gad_dict_type (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    dict_code           VARCHAR(64)  NOT NULL COMMENT '字典类型编码，全局唯一',
    dict_name           VARCHAR(128) NOT NULL COMMENT '字典名称',
    dict_scope          VARCHAR(16)  NOT NULL DEFAULT 'GLOBAL' COMMENT 'GLOBAL/COMPANY',
    company_id          BIGINT       NOT NULL DEFAULT 0 COMMENT '公司ID，GLOBAL时为0',
    description         VARCHAR(500) DEFAULT NULL COMMENT '字典说明',
    status              VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE/DISABLED',
    version_no          INT          NOT NULL DEFAULT 1 COMMENT '字典版本',
    created_by          BIGINT       DEFAULT NULL COMMENT '创建人',
    created_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_by          BIGINT       DEFAULT NULL COMMENT '更新人',
    updated_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                                  ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_dict_type_code (dict_code),
    KEY idx_gad_dict_type_scope (dict_scope, company_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='GAD业务字典类型';

CREATE TABLE IF NOT EXISTS gad_dict_item (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    dict_type_id        BIGINT       NOT NULL COMMENT '字典类型ID',
    item_code           VARCHAR(64)  NOT NULL COMMENT '字典项编码',
    item_name           VARCHAR(128) NOT NULL COMMENT '字典项名称',
    parent_item_id      BIGINT       DEFAULT NULL COMMENT '父级字典项ID',
    sort_order          INT          NOT NULL DEFAULT 0 COMMENT '显示顺序',
    extra_value         VARCHAR(500) DEFAULT NULL COMMENT '扩展值',
    description         VARCHAR(500) DEFAULT NULL COMMENT '说明',
    is_default          TINYINT      NOT NULL DEFAULT 0 COMMENT '是否默认项',
    status              VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE/DISABLED',
    created_by          BIGINT       DEFAULT NULL COMMENT '创建人',
    created_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_by          BIGINT       DEFAULT NULL COMMENT '更新人',
    updated_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                                  ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_dict_item_code (dict_type_id, item_code),
    KEY idx_gad_dict_item_parent (dict_type_id, parent_item_id, sort_order),
    KEY idx_gad_dict_item_status (dict_type_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='GAD业务字典项';

-- =====================================================================
-- 二、办公场所档案（2 张）
-- =====================================================================
CREATE TABLE IF NOT EXISTS gad_office_site (
    id                  BIGINT        NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT        NOT NULL COMMENT '所属公司ID',
    location_id         BIGINT        DEFAULT NULL COMMENT '关联md_location.id',
    site_code           VARCHAR(64)   NOT NULL COMMENT '办公场所编码',
    site_name           VARCHAR(128)  NOT NULL COMMENT '办公场所名称',
    purpose_code        VARCHAR(64)   NOT NULL COMMENT '场所用途编码',
    site_type           VARCHAR(32)   DEFAULT NULL COMMENT '场所类型',
    address_detail      VARCHAR(500)  DEFAULT NULL COMMENT '详细地址',
    contact_employee_id BIGINT        DEFAULT NULL COMMENT '场所联系人，HRM员工ID',
    contact_phone       VARCHAR(32)   DEFAULT NULL COMMENT '联系电话',
    description         VARCHAR(1000) DEFAULT NULL COMMENT '场所说明',
    status              VARCHAR(20)   NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT/ACTIVE/SUSPENDED/CLOSED',
    effective_date      DATE          DEFAULT NULL COMMENT '生效日期',
    suspended_at        DATETIME(3)   DEFAULT NULL COMMENT '暂停时间',
    closed_at           DATETIME(3)   DEFAULT NULL COMMENT '关闭时间',
    status_reason       VARCHAR(500)  DEFAULT NULL COMMENT '状态变更原因',
    version_no          INT           NOT NULL DEFAULT 1 COMMENT '档案版本号',
    remark              VARCHAR(500)  DEFAULT NULL COMMENT '备注',
    created_by          BIGINT        DEFAULT NULL COMMENT '创建人',
    created_at          DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_by          BIGINT        DEFAULT NULL COMMENT '更新人',
    updated_at          DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                                    ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_office_site_code (company_id, site_code),
    UNIQUE KEY uk_gad_office_site_company_location_purpose (company_id, location_id, purpose_code),
    KEY idx_gad_office_site_company_status (company_id, status),
    KEY idx_gad_office_site_location (location_id),
    KEY idx_gad_office_site_contact (contact_employee_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='GAD办公场所档案';

CREATE TABLE IF NOT EXISTS gad_office_site_history (
    id                  BIGINT        NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT        NOT NULL COMMENT '所属公司ID',
    office_site_id      BIGINT        NOT NULL COMMENT '办公场所档案ID',
    change_no           VARCHAR(64)   NOT NULL COMMENT '变更单号',
    change_type         VARCHAR(32)   NOT NULL COMMENT '变更类型',
    before_snapshot     JSON          DEFAULT NULL COMMENT '变更前快照',
    after_snapshot      JSON          NOT NULL COMMENT '变更后快照',
    change_reason       VARCHAR(1000) NOT NULL COMMENT '变更原因',
    submitter_id        BIGINT        NOT NULL COMMENT '提交人',
    submitted_at        DATETIME(3)   NOT NULL COMMENT '提交时间',
    reviewer_id         BIGINT        DEFAULT NULL COMMENT '人工审核人',
    reviewed_at         DATETIME(3)   DEFAULT NULL COMMENT '审核时间',
    review_result       VARCHAR(20)   DEFAULT NULL COMMENT 'APPROVED/REJECTED',
    review_comment      VARCHAR(1000) DEFAULT NULL COMMENT '审核意见',
    effective_at        DATETIME(3)   DEFAULT NULL COMMENT '变更生效时间',
    created_at          DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '记录时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_office_site_history_change_no (company_id, change_no),
    KEY idx_gad_office_site_history_site (company_id, office_site_id, created_at),
    KEY idx_gad_office_site_history_reviewer (reviewer_id, review_result)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='GAD办公场所变更历史';

-- =====================================================================
-- 三、行政服务商（9 张，GAD-SP-DDL-V1.0 §1 + §2，location 整合 §4）
-- =====================================================================
CREATE TABLE IF NOT EXISTS gad_service_provider_category (
    id                  BIGINT          NOT NULL COMMENT 'Snowflake主键',
    company_id          BIGINT          NULL COMMENT '所属公司ID，NULL表示集团级分类',
    category_code       VARCHAR(40)     NOT NULL COMMENT '分类编码',
    category_name       VARCHAR(100)    NOT NULL COMMENT '分类名称',
    parent_id           BIGINT          NULL COMMENT '父分类ID',
    category_path       VARCHAR(1000)   NULL COMMENT '分类路径快照',
    category_level      INT             NOT NULL DEFAULT 1 COMMENT '分类层级',
    sort_order          INT             NOT NULL DEFAULT 0 COMMENT '排序号',
    enabled             TINYINT         NOT NULL DEFAULT 1 COMMENT '是否启用：1是，0否',
    description         VARCHAR(500)    NULL COMMENT '分类说明',
    version_no          INT             NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
    created_by          BIGINT          NOT NULL COMMENT '创建人ID',
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_by          BIGINT          NULL COMMENT '修改人ID',
    updated_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                                        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间',
    del_flag            CHAR(1)         NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
    scope_key           BIGINT          GENERATED ALWAYS AS (IFNULL(company_id, 0)) STORED
                                        COMMENT '分类范围唯一键（NULL归一为0）',
    parent_owner_key    BIGINT          GENERATED ALWAYS AS (IFNULL(parent_id, 0)) STORED
                                        COMMENT '同父唯一键（根节点归一为0）',
    name_key            VARCHAR(100)    GENERATED ALWAYS AS (LOWER(TRIM(category_name))) STORED
                                        COMMENT '名称归一列（大小写与首尾空格不敏感）',
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_sp_category_scope_code (scope_key, category_code),
    UNIQUE KEY uk_gad_sp_category_parent_name (scope_key, parent_owner_key, name_key),
    KEY idx_gad_sp_category_parent (parent_id, sort_order),
    KEY idx_gad_sp_category_company_enabled (company_id, enabled),
    CONSTRAINT chk_gad_sp_category_enabled CHECK (enabled IN (0, 1)),
    CONSTRAINT chk_gad_sp_category_del CHECK (del_flag IN ('0', '2')),
    CONSTRAINT chk_gad_sp_category_level CHECK (category_level >= 1)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='GAD行政服务商分类';

CREATE TABLE IF NOT EXISTS gad_service_provider (
    id                              BIGINT          NOT NULL COMMENT 'Snowflake主键',
    provider_no                     VARCHAR(40)     NOT NULL COMMENT '行政服务商编号',
    company_id                      BIGINT          NOT NULL COMMENT '所属公司ID',
    supplier_id                     BIGINT          NOT NULL COMMENT '供应商模块供应商ID',
    supplier_code_snapshot          VARCHAR(60)     NOT NULL COMMENT '供应商编号快照',
    supplier_name_snapshot          VARCHAR(200)    NOT NULL COMMENT '供应商名称快照',
    supplier_tax_no_snapshot        VARCHAR(100)    NULL COMMENT '供应商税号快照',
    supplier_contact_id             BIGINT          NULL COMMENT '供应商联系人ID',
    supplier_contact_name_snapshot  VARCHAR(100)    NULL COMMENT '主要联系人名称快照',
    supplier_contact_mobile_snapshot VARCHAR(50)    NULL COMMENT '主要联系人电话快照',
    provider_name                   VARCHAR(200)    NOT NULL COMMENT '行政服务商名称',
    category_id                     BIGINT          NOT NULL COMMENT '服务商分类ID',
    category_code_snapshot          VARCHAR(40)     NOT NULL COMMENT '分类编码快照',
    category_name_snapshot          VARCHAR(100)    NOT NULL COMMENT '分类名称快照',
    service_phone                   VARCHAR(50)     NULL COMMENT '服务电话',
    contact_email                   VARCHAR(120)    NULL COMMENT '联系邮箱',
    service_scope_description       VARCHAR(2000)   NULL COMMENT '服务范围说明',
    description                     VARCHAR(2000)   NULL COMMENT '档案说明',
    status                          VARCHAR(20)     NOT NULL DEFAULT 'DRAFT'
                                                    COMMENT '状态：DRAFT/ACTIVE/SUSPENDED/CLOSED',
    status_reason                   VARCHAR(1000)   NULL COMMENT '最近一次状态变更原因',
    status_changed_at               DATETIME(3)     NULL COMMENT '最近一次状态变更时间',
    version_no                      INT             NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
    created_by                      BIGINT          NOT NULL COMMENT '创建人ID',
    created_at                      DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_by                      BIGINT          NULL COMMENT '修改人ID',
    updated_at                      DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                                                    ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间',
    del_flag                        CHAR(1)         NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
    active_supplier_guard           TINYINT         GENERATED ALWAYS AS (
                                                        CASE
                                                            WHEN status <> 'CLOSED' AND del_flag = '0'
                                                            THEN 1
                                                            ELSE NULL
                                                        END
                                                    ) STORED COMMENT '未关闭供应商唯一性控制列',
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_sp_provider_no (provider_no),
    UNIQUE KEY uk_gad_sp_company_supplier_active (company_id, supplier_id, active_supplier_guard),
    KEY idx_gad_sp_company_status (company_id, status),
    KEY idx_gad_sp_supplier (supplier_id),
    KEY idx_gad_sp_category (category_id),
    KEY idx_gad_sp_name (company_id, provider_name),
    KEY idx_gad_sp_updated_at (updated_at),
    CONSTRAINT chk_gad_sp_status CHECK (status IN ('DRAFT', 'ACTIVE', 'SUSPENDED', 'CLOSED')),
    CONSTRAINT chk_gad_sp_del CHECK (del_flag IN ('0', '2')),
    CONSTRAINT chk_gad_sp_version CHECK (version_no >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='GAD行政服务商主档';

CREATE TABLE IF NOT EXISTS gad_service_provider_location (
    id                      BIGINT          NOT NULL COMMENT 'Snowflake主键',
    service_provider_id     BIGINT          NOT NULL COMMENT '行政服务商ID',
    location_id             BIGINT          NOT NULL COMMENT 'md_location地点ID',
    location_code_snapshot  VARCHAR(60)     NULL COMMENT '地点编码快照',
    location_name_snapshot  VARCHAR(200)    NOT NULL COMMENT '地点名称快照',
    location_path_snapshot  VARCHAR(1000)   NULL COMMENT '地点路径快照',
    is_primary              TINYINT         NOT NULL DEFAULT 0 COMMENT '是否主要服务地点',
    sort_order              INT             NOT NULL DEFAULT 0 COMMENT '排序号',
    created_by              BIGINT          NOT NULL COMMENT '创建人ID',
    created_at              DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    primary_guard           TINYINT         GENERATED ALWAYS AS (
                                                CASE WHEN is_primary = 1 THEN 1 ELSE NULL END
                                            ) STORED COMMENT '主要服务地点唯一控制列',
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_sp_location (service_provider_id, location_id),
    UNIQUE KEY uk_gad_sp_location_primary (service_provider_id, primary_guard),
    KEY idx_gad_sp_location_location (location_id),
    KEY idx_gad_sp_location_primary (service_provider_id, is_primary),
    CONSTRAINT chk_gad_sp_location_primary_flag CHECK (is_primary IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='GAD行政服务商服务区域关联';

CREATE TABLE IF NOT EXISTS gad_service_provider_attachment (
    id                      BIGINT          NOT NULL COMMENT 'Snowflake主键',
    service_provider_id     BIGINT          NOT NULL COMMENT '行政服务商ID',
    file_id                 BIGINT          NOT NULL COMMENT '公共文件服务文件ID',
    file_name_snapshot      VARCHAR(255)    NOT NULL COMMENT '文件名称快照',
    file_category           VARCHAR(40)     NOT NULL COMMENT '附件分类',
    file_description        VARCHAR(500)    NULL COMMENT '附件说明',
    sort_order              INT             NOT NULL DEFAULT 0 COMMENT '排序号',
    created_by              BIGINT          NOT NULL COMMENT '绑定人ID',
    created_at              DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '绑定时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_sp_attachment (service_provider_id, file_id),
    KEY idx_gad_sp_attachment_file (file_id),
    KEY idx_gad_sp_attachment_category (service_provider_id, file_category)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='GAD行政服务商附件关联';

CREATE TABLE IF NOT EXISTS gad_service_provider_history (
    id                      BIGINT          NOT NULL COMMENT 'Snowflake主键',
    service_provider_id     BIGINT          NOT NULL COMMENT '行政服务商ID',
    operation_type          VARCHAR(40)     NOT NULL COMMENT '操作类型',
    operation_code          VARCHAR(60)     NOT NULL COMMENT '操作编码',
    operation_description   VARCHAR(500)    NULL COMMENT '操作描述',
    before_snapshot         JSON            NULL COMMENT '操作前快照',
    after_snapshot          JSON            NULL COMMENT '操作后快照',
    request_id              VARCHAR(100)    NULL COMMENT '请求追踪ID',
    idempotency_key         VARCHAR(100)    NULL COMMENT '幂等键',
    operator_id             BIGINT          NOT NULL COMMENT '操作人ID',
    operator_name_snapshot  VARCHAR(100)    NULL COMMENT '操作人名称快照',
    operated_at             DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '操作时间',
    PRIMARY KEY (id),
    KEY idx_gad_sp_history_provider_time (service_provider_id, operated_at),
    KEY idx_gad_sp_history_operator_time (operator_id, operated_at),
    KEY idx_gad_sp_history_request (request_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='GAD行政服务商操作历史';

CREATE TABLE IF NOT EXISTS gad_service_provider_status_history (
    id                      BIGINT          NOT NULL COMMENT 'Snowflake主键',
    service_provider_id     BIGINT          NOT NULL COMMENT '行政服务商ID',
    from_status             VARCHAR(20)     NULL COMMENT '原状态，NULL表示新建',
    to_status               VARCHAR(20)     NOT NULL COMMENT '新状态',
    action_code             VARCHAR(40)     NOT NULL COMMENT '状态动作编码：ACTIVATE/SUSPEND/CLOSE',
    reason                  VARCHAR(1000)   NULL COMMENT '状态变更原因',
    before_version          INT             NOT NULL COMMENT '变更前版本',
    after_version           INT             NOT NULL COMMENT '变更后版本',
    idempotency_key         VARCHAR(100)    NOT NULL COMMENT '幂等键',
    request_id              VARCHAR(100)    NULL COMMENT '请求追踪ID',
    operator_id             BIGINT          NOT NULL COMMENT '操作人ID',
    operator_name_snapshot  VARCHAR(100)    NULL COMMENT '操作人名称快照',
    operated_at             DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '操作时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_sp_status_idempotency (idempotency_key),
    KEY idx_gad_sp_status_provider_time (service_provider_id, operated_at),
    KEY idx_gad_sp_status_operator_time (operator_id, operated_at),
    CONSTRAINT chk_gad_sp_status_history_from
        CHECK (from_status IS NULL OR from_status IN ('DRAFT', 'ACTIVE', 'SUSPENDED', 'CLOSED')),
    CONSTRAINT chk_gad_sp_status_history_to
        CHECK (to_status IN ('DRAFT', 'ACTIVE', 'SUSPENDED', 'CLOSED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='GAD行政服务商状态变更历史';

CREATE TABLE IF NOT EXISTS gad_service_provider_contract_ref (
    id                          BIGINT          NOT NULL COMMENT 'Snowflake主键',
    service_provider_id         BIGINT          NOT NULL COMMENT '行政服务商ID',
    contract_id                 BIGINT          NOT NULL COMMENT '合同所属模块合同ID',
    contract_no_snapshot        VARCHAR(60)     NOT NULL COMMENT '合同编号快照',
    contract_name_snapshot      VARCHAR(200)    NOT NULL COMMENT '合同名称快照',
    contract_status_snapshot    VARCHAR(30)     NULL COMMENT '合同状态快照',
    contract_start_date         DATE            NULL COMMENT '合同开始日期快照',
    contract_end_date           DATE            NULL COMMENT '合同结束日期快照',
    relation_status             VARCHAR(20)     NOT NULL DEFAULT 'ACTIVE' COMMENT '关联状态：ACTIVE/ENDED/REMOVED',
    snapshot_at                 DATETIME(3)     NOT NULL COMMENT '合同快照时间',
    created_by                  BIGINT          NOT NULL COMMENT '创建人ID',
    created_at                  DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_by                  BIGINT          NULL COMMENT '修改人ID',
    updated_at                  DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                                                ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_sp_contract (service_provider_id, contract_id),
    KEY idx_gad_sp_contract_id (contract_id),
    KEY idx_gad_sp_contract_status (service_provider_id, relation_status),
    KEY idx_gad_sp_contract_end_date (contract_end_date),
    CONSTRAINT chk_gad_sp_contract_relation_status
        CHECK (relation_status IN ('ACTIVE', 'ENDED', 'REMOVED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='GAD行政服务商合同关联引用';

CREATE TABLE IF NOT EXISTS gad_service_provider_idempotency (
    id                   BIGINT       NOT NULL COMMENT 'Snowflake主键',
    business_type        VARCHAR(60)  NOT NULL COMMENT '业务类型：CREATE/UPDATE/动作码',
    idempotency_key      VARCHAR(100) NOT NULL COMMENT '客户端幂等键',
    request_fingerprint  CHAR(64)     NOT NULL COMMENT '请求指纹（SHA-256 十六进制）',
    result_id            BIGINT       NULL COMMENT '上次成功执行产生的档案ID',
    created_at           DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_sp_idempotency (business_type, idempotency_key),
    KEY idx_gad_sp_idempotency_result (result_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='GAD行政服务商写操作幂等记录';

CREATE TABLE IF NOT EXISTS gad_service_provider_category_history (
    id                      BIGINT       NOT NULL COMMENT 'Snowflake主键',
    category_id             BIGINT       NOT NULL COMMENT '分类ID',
    operation_code          VARCHAR(40)  NOT NULL COMMENT '操作类型：CREATE/UPDATE/MOVE/ENABLE/DISABLE/DELETE',
    operation_description   VARCHAR(200) NULL COMMENT '操作说明',
    before_snapshot         JSON         NULL COMMENT '操作前白名单快照',
    after_snapshot          JSON         NULL COMMENT '操作后白名单快照',
    reason                  VARCHAR(500) NULL COMMENT '操作原因',
    operator_id             BIGINT       NOT NULL COMMENT '操作人ID',
    operator_name_snapshot  VARCHAR(100) NOT NULL COMMENT '操作人姓名快照',
    operated_at             DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '操作时间',
    PRIMARY KEY (id),
    KEY idx_gad_sp_category_history_time (category_id, operated_at, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='GAD行政服务商分类操作历史';

-- =====================================================================
-- 四、车辆（3 张，按 .superseded 定稿 DDL，与当前实体一致）
-- =====================================================================
CREATE TABLE IF NOT EXISTS gad_vehicle_category (
    id                        BIGINT        NOT NULL COMMENT '主键，Snowflake ID',
    company_id                BIGINT        NOT NULL COMMENT '所属公司ID',
    parent_id                 BIGINT        NOT NULL DEFAULT 0 COMMENT '父分类ID，顶级为0',
    category_code             VARCHAR(64)   NOT NULL COMMENT '车辆分类编码',
    category_name             VARCHAR(128)  NOT NULL COMMENT '车辆分类名称',
    vehicle_nature            VARCHAR(24)   NOT NULL COMMENT '车辆性质：PASSENGER/CARGO/SPECIAL/EQUIPMENT',
    vehicle_usage             VARCHAR(24)   NOT NULL COMMENT '车辆用途：OFFICIAL/LOGISTICS/PLANT/FORKLIFT/OTHER',
    require_driver            TINYINT       NOT NULL DEFAULT 1 COMMENT '是否必须配备驾驶员：1是 0否',
    track_mileage             TINYINT       NOT NULL DEFAULT 1 COMMENT '是否按里程计量：1是 0否',
    track_work_hours          TINYINT       NOT NULL DEFAULT 0 COMMENT '是否按运行工时计量：1是 0否',
    require_daily_check       TINYINT       NOT NULL DEFAULT 1 COMMENT '是否强制日常安全检查：1是 0否',
    default_maintenance_km    DECIMAL(12,2) DEFAULT NULL COMMENT '默认保养间隔里程（km）',
    default_maintenance_days  INT           DEFAULT NULL COMMENT '默认保养间隔天数',
    sort_order                INT           NOT NULL DEFAULT 0 COMMENT '排序号',
    status                    VARCHAR(20)   NOT NULL DEFAULT 'ACTIVE' COMMENT '状态：ACTIVE/DISABLED',
    remark                    VARCHAR(500)  DEFAULT NULL COMMENT '备注',
    version_no                INT           NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
    del_flag                  CHAR(1)       NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
    create_by                 BIGINT        DEFAULT NULL COMMENT '创建人ID（sys_user.id）',
    create_time               DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    update_by                 BIGINT        DEFAULT NULL COMMENT '更新人ID（sys_user.id）',
    update_time               DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                                            ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_vehicle_category_code (company_id, category_code),
    KEY idx_gad_vehicle_category_parent (company_id, parent_id, status),
    KEY idx_gad_vehicle_category_usage (company_id, vehicle_usage, status),
    CONSTRAINT ck_gad_vehicle_category_nature
        CHECK (vehicle_nature IN ('PASSENGER','CARGO','SPECIAL','EQUIPMENT')),
    CONSTRAINT ck_gad_vehicle_category_usage
        CHECK (vehicle_usage IN ('OFFICIAL','LOGISTICS','PLANT','FORKLIFT','OTHER')),
    CONSTRAINT ck_gad_vehicle_category_track
        CHECK (track_mileage = 1 OR track_work_hours = 1)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='GAD-08 车辆分类表';

CREATE TABLE IF NOT EXISTS gad_vehicle (
    id                     BIGINT        NOT NULL COMMENT '主键，Snowflake ID',
    company_id             BIGINT        NOT NULL COMMENT '所属公司ID',
    category_id            BIGINT        NOT NULL COMMENT '车辆分类ID（gad_vehicle_category.id）',
    factory_org_id         BIGINT        DEFAULT NULL COMMENT '所属工厂 hr_org.id',
    dept_id                BIGINT        DEFAULT NULL COMMENT '归属部门 hr_org.id',
    location_id            BIGINT        DEFAULT NULL COMMENT '常驻库位/场地 md_location.id',
    asset_id               BIGINT        DEFAULT NULL COMMENT '固定资产台账 ams_asset.id',
    vehicle_code           VARCHAR(64)   NOT NULL COMMENT '车辆管理编码',
    vehicle_name           VARCHAR(128)  NOT NULL COMMENT '车辆名称/型号摘要',
    plate_no               VARCHAR(32)   DEFAULT NULL COMMENT '车牌号；厂内车辆/叉车无牌时为空',
    vin                    VARCHAR(64)   DEFAULT NULL COMMENT '车架号 VIN',
    engine_no              VARCHAR(64)   DEFAULT NULL COMMENT '发动机号/电机号',
    brand_name             VARCHAR(64)   DEFAULT NULL COMMENT '品牌',
    model_name             VARCHAR(128)  DEFAULT NULL COMMENT '车型',
    fuel_type              VARCHAR(24)   NOT NULL DEFAULT 'GASOLINE' COMMENT '能源类型：GASOLINE/DIESEL/HYBRID/PURE_EV/LPG_CNG',
    seat_count             INT           NOT NULL DEFAULT 5 COMMENT '核定载客数',
    max_load_kg            DECIMAL(12,2) DEFAULT NULL COMMENT '核定载重（kg）',
    color                  VARCHAR(32)   DEFAULT NULL COMMENT '车身颜色',
    primary_driver_id      BIGINT        DEFAULT NULL COMMENT '主驾驾驶员ID',
    current_mileage_km     DECIMAL(14,2) NOT NULL DEFAULT 0.00 COMMENT '里程快照缓存',
    current_work_hours     DECIMAL(14,2) NOT NULL DEFAULT 0.00 COMMENT '工时快照缓存',
    last_meter_record_id   BIGINT        DEFAULT NULL COMMENT '产生上述缓存值的计量流水ID',
    etc_card_no            VARCHAR(64)   DEFAULT NULL COMMENT 'ETC卡号',
    fuel_card_no           VARCHAR(64)   DEFAULT NULL COMMENT '油卡/电卡号',
    vehicle_status         VARCHAR(16)   NOT NULL DEFAULT 'NORMAL' COMMENT '车辆主状态：NORMAL/LOCKED/SCRAPPED',
    remark                 VARCHAR(500)  DEFAULT NULL COMMENT '备注',
    version_no             INT           NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
    del_flag               CHAR(1)       NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
    create_by              BIGINT        DEFAULT NULL COMMENT '创建人ID（sys_user.id）',
    create_time            DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    update_by              BIGINT        DEFAULT NULL COMMENT '更新人ID（sys_user.id）',
    update_time            DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                                         ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_vehicle_plate (company_id, plate_no),
    UNIQUE KEY uk_gad_vehicle_code (company_id, vehicle_code),
    UNIQUE KEY uk_gad_vehicle_vin (company_id, vin),
    KEY idx_gad_vehicle_category (company_id, category_id, vehicle_status),
    KEY idx_gad_vehicle_factory (factory_org_id, vehicle_status),
    KEY idx_gad_vehicle_driver (primary_driver_id),
    KEY idx_gad_vehicle_location (location_id),
    CONSTRAINT ck_gad_vehicle_status CHECK (vehicle_status IN ('NORMAL','LOCKED','SCRAPPED')),
    CONSTRAINT ck_gad_vehicle_fuel CHECK (fuel_type IN ('GASOLINE','DIESEL','HYBRID','PURE_EV','LPG_CNG')),
    CONSTRAINT ck_gad_vehicle_meter CHECK (current_mileage_km >= 0 AND current_work_hours >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='GAD-08 车辆档案表';

CREATE TABLE IF NOT EXISTS gad_vehicle_status_history (
    id                  BIGINT        NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT        NOT NULL COMMENT '所属公司ID',
    vehicle_id          BIGINT        NOT NULL COMMENT '车辆ID（gad_vehicle.id）',
    from_status         VARCHAR(16)   DEFAULT NULL COMMENT '变更前状态；建档时为空',
    to_status           VARCHAR(16)   NOT NULL COMMENT '变更后状态',
    change_reason       VARCHAR(500)  NOT NULL COMMENT '状态变更原因（必填，不允许空串）',
    source_doc_type     VARCHAR(32)   DEFAULT NULL COMMENT '触发来源单据类型',
    source_doc_id       BIGINT        DEFAULT NULL COMMENT '触发来源单据ID',
    mileage_at_change   DECIMAL(14,2) DEFAULT NULL COMMENT '变更时里程（km）',
    operator_id         BIGINT        DEFAULT NULL COMMENT '操作人ID',
    operator_name       VARCHAR(64)   DEFAULT NULL COMMENT '操作人姓名快照',
    idempotency_key     VARCHAR(64)   NOT NULL COMMENT '幂等键，防重复写入',
    create_by           BIGINT        DEFAULT NULL COMMENT '创建人ID',
    changed_at          DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '变更发生时间（业务时间，兼作写入时间）',
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_vehicle_status_history_idem (idempotency_key),
    KEY idx_gad_vehicle_status_history_vehicle (vehicle_id, changed_at),
    KEY idx_gad_vehicle_status_history_source (source_doc_type, source_doc_id),
    CONSTRAINT ck_gad_vehicle_status_history_to CHECK (to_status IN ('NORMAL','LOCKED','SCRAPPED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='GAD-08 车辆状态历史表';

-- =====================================================================
-- 五、字典种子
-- =====================================================================
-- 5.1 办公场所用途 gad_place_usage（GAD-01.4.1.2 §2 六类）
INSERT INTO gad_dict_type (id, dict_code, dict_name, dict_scope, company_id, description,
                           status, version_no, created_by, created_at)
SELECT 2026121609000000001, 'gad_place_usage', '办公场所用途', 'GLOBAL', 0,
       '办公场所档案用途分类（GAD-01.4.1.2）', 'ACTIVE', 1, 1, CURRENT_TIMESTAMP(3)
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM gad_dict_type WHERE dict_code = 'gad_place_usage');

INSERT INTO gad_dict_item (id, dict_type_id, item_code, item_name, sort_order, status, created_by, created_at)
SELECT 2026121609000000101, t.id, 'ADMIN_OFFICE', '管理办公场所', 10, 'ACTIVE', 1, CURRENT_TIMESTAMP(3)
FROM gad_dict_type t
WHERE t.dict_code = 'gad_place_usage'
  AND NOT EXISTS (SELECT 1 FROM gad_dict_item i WHERE i.dict_type_id = t.id AND i.item_code = 'ADMIN_OFFICE');

INSERT INTO gad_dict_item (id, dict_type_id, item_code, item_name, sort_order, status, created_by, created_at)
SELECT 2026121609000000102, t.id, 'DEPT_OFFICE', '部门办公场所', 20, 'ACTIVE', 1, CURRENT_TIMESTAMP(3)
FROM gad_dict_type t
WHERE t.dict_code = 'gad_place_usage'
  AND NOT EXISTS (SELECT 1 FROM gad_dict_item i WHERE i.dict_type_id = t.id AND i.item_code = 'DEPT_OFFICE');

INSERT INTO gad_dict_item (id, dict_type_id, item_code, item_name, sort_order, status, created_by, created_at)
SELECT 2026121609000000103, t.id, 'PUBLIC_OFFICE', '公共办公场所', 30, 'ACTIVE', 1, CURRENT_TIMESTAMP(3)
FROM gad_dict_type t
WHERE t.dict_code = 'gad_place_usage'
  AND NOT EXISTS (SELECT 1 FROM gad_dict_item i WHERE i.dict_type_id = t.id AND i.item_code = 'PUBLIC_OFFICE');

INSERT INTO gad_dict_item (id, dict_type_id, item_code, item_name, sort_order, status, created_by, created_at)
SELECT 2026121609000000104, t.id, 'RECEPTION', '接待场所', 40, 'ACTIVE', 1, CURRENT_TIMESTAMP(3)
FROM gad_dict_type t
WHERE t.dict_code = 'gad_place_usage'
  AND NOT EXISTS (SELECT 1 FROM gad_dict_item i WHERE i.dict_type_id = t.id AND i.item_code = 'RECEPTION');

INSERT INTO gad_dict_item (id, dict_type_id, item_code, item_name, sort_order, status, created_by, created_at)
SELECT 2026121609000000105, t.id, 'AUXILIARY_OFFICE', '辅助办公场所', 50, 'ACTIVE', 1, CURRENT_TIMESTAMP(3)
FROM gad_dict_type t
WHERE t.dict_code = 'gad_place_usage'
  AND NOT EXISTS (SELECT 1 FROM gad_dict_item i WHERE i.dict_type_id = t.id AND i.item_code = 'AUXILIARY_OFFICE');

INSERT INTO gad_dict_item (id, dict_type_id, item_code, item_name, sort_order, status, created_by, created_at)
SELECT 2026121609000000106, t.id, 'OTHER', '其他场所', 60, 'ACTIVE', 1, CURRENT_TIMESTAMP(3)
FROM gad_dict_type t
WHERE t.dict_code = 'gad_place_usage'
  AND NOT EXISTS (SELECT 1 FROM gad_dict_item i WHERE i.dict_type_id = t.id AND i.item_code = 'OTHER');

-- 5.2 服务商附件分类 gad_provider_attachment_category（VendorConstants 字典编码，取值对齐设计报告）
INSERT INTO gad_dict_type (id, dict_code, dict_name, dict_scope, company_id, description,
                           status, version_no, created_by, created_at)
SELECT 2026121609000000002, 'gad_provider_attachment_category', '服务商附件分类', 'GLOBAL', 0,
       '行政服务商附件分类（LICENSE/QUALIFICATION/CONTRACT/OTHER）', 'ACTIVE', 1, 1, CURRENT_TIMESTAMP(3)
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM gad_dict_type WHERE dict_code = 'gad_provider_attachment_category');

INSERT INTO gad_dict_item (id, dict_type_id, item_code, item_name, sort_order, status, created_by, created_at)
SELECT 2026121609000000201, t.id, 'LICENSE', '证照文件', 10, 'ACTIVE', 1, CURRENT_TIMESTAMP(3)
FROM gad_dict_type t
WHERE t.dict_code = 'gad_provider_attachment_category'
  AND NOT EXISTS (SELECT 1 FROM gad_dict_item i WHERE i.dict_type_id = t.id AND i.item_code = 'LICENSE');

INSERT INTO gad_dict_item (id, dict_type_id, item_code, item_name, sort_order, status, created_by, created_at)
SELECT 2026121609000000202, t.id, 'QUALIFICATION', '资质证明', 20, 'ACTIVE', 1, CURRENT_TIMESTAMP(3)
FROM gad_dict_type t
WHERE t.dict_code = 'gad_provider_attachment_category'
  AND NOT EXISTS (SELECT 1 FROM gad_dict_item i WHERE i.dict_type_id = t.id AND i.item_code = 'QUALIFICATION');

INSERT INTO gad_dict_item (id, dict_type_id, item_code, item_name, sort_order, status, created_by, created_at)
SELECT 2026121609000000203, t.id, 'CONTRACT', '合同文件', 30, 'ACTIVE', 1, CURRENT_TIMESTAMP(3)
FROM gad_dict_type t
WHERE t.dict_code = 'gad_provider_attachment_category'
  AND NOT EXISTS (SELECT 1 FROM gad_dict_item i WHERE i.dict_type_id = t.id AND i.item_code = 'CONTRACT');

INSERT INTO gad_dict_item (id, dict_type_id, item_code, item_name, sort_order, status, created_by, created_at)
SELECT 2026121609000000204, t.id, 'OTHER', '其他附件', 40, 'ACTIVE', 1, CURRENT_TIMESTAMP(3)
FROM gad_dict_type t
WHERE t.dict_code = 'gad_provider_attachment_category'
  AND NOT EXISTS (SELECT 1 FROM gad_dict_item i WHERE i.dict_type_id = t.id AND i.item_code = 'OTHER');

-- 回滚（仅未投产环境，人工确认后逐条执行）：
-- DROP TABLE IF EXISTS gad_service_provider_category_history;
-- DROP TABLE IF EXISTS gad_service_provider_idempotency;
-- DROP TABLE IF EXISTS gad_service_provider_contract_ref;
-- DROP TABLE IF EXISTS gad_service_provider_status_history;
-- DROP TABLE IF EXISTS gad_service_provider_history;
-- DROP TABLE IF EXISTS gad_service_provider_attachment;
-- DROP TABLE IF EXISTS gad_service_provider_location;
-- DROP TABLE IF EXISTS gad_service_provider;
-- DROP TABLE IF EXISTS gad_service_provider_category;
-- DROP TABLE IF EXISTS gad_vehicle_status_history;
-- DROP TABLE IF EXISTS gad_vehicle;
-- DROP TABLE IF EXISTS gad_vehicle_category;
-- DROP TABLE IF EXISTS gad_office_site_history;
-- DROP TABLE IF EXISTS gad_office_site;
-- DROP TABLE IF EXISTS gad_dict_item;
-- DROP TABLE IF EXISTS gad_dict_type;
