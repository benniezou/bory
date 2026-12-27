-- ============================================================
-- GAD-03 办公资源管理 批次4B：资源档案/批次/转换建表（10 张表）
--   1. gad_resource                       办公资源主档
--   2. gad_resource_batch                 批量资源数量及批次扩展
--   3. gad_resource_attribute_value       资源动态属性值
--   4. gad_resource_version               资源档案版本历史
--   5. gad_resource_status_history        资源状态历史
--   6. gad_resource_source                资源来源取得记录
--   7. gad_resource_location_history      资源地点历史
--   8. gad_resource_ownership             资源归属及责任关系历史
--   9. gad_resource_conversion            资源管理形态转换单
--  10. gad_resource_conversion_line       资源形态转换明细
--
-- 建表语句与 deploy/gad/02-DDL/原文/批次04-GAD-03办公资源管理.sql 保持一致（逐字摘录，仅 1 处必要修订）。
-- 修订说明：gad_resource.resource_code 原文 NOT NULL，但设计注记 04.6 明确资源编码在正式建档确认后才发放，
--   DRAFT 草稿态无编码；故迁移脚本将其改为 DEFAULT NULL（保留唯一索引，MySQL 唯一索引允许多个 NULL）。
-- 幂等：CREATE TABLE IF NOT EXISTS，可重复执行。
-- 回滚（仅回滚本批，注意先备份数据）：
--   DROP TABLE IF EXISTS gad_resource_conversion_line;
--   DROP TABLE IF EXISTS gad_resource_conversion;
--   DROP TABLE IF EXISTS gad_resource_ownership;
--   DROP TABLE IF EXISTS gad_resource_location_history;
--   DROP TABLE IF EXISTS gad_resource_source;
--   DROP TABLE IF EXISTS gad_resource_status_history;
--   DROP TABLE IF EXISTS gad_resource_version;
--   DROP TABLE IF EXISTS gad_resource_attribute_value;
--   DROP TABLE IF EXISTS gad_resource_batch;
--   DROP TABLE IF EXISTS gad_resource;
-- ============================================================

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS gad_resource (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '所属公司ID',
    category_id         BIGINT       NOT NULL COMMENT '资源分类ID',
    resource_code       VARCHAR(64)  DEFAULT NULL COMMENT '资源永久编码GAD-RS-000001（建档确认时发放，草稿态为NULL）',
    resource_name       VARCHAR(200) NOT NULL COMMENT '资源名称',
    management_mode     VARCHAR(20)  NOT NULL COMMENT 'INDIVIDUAL/BATCH/SHARED',
    brand               VARCHAR(100) DEFAULT NULL COMMENT '品牌',
    model               VARCHAR(128) DEFAULT NULL COMMENT '型号',
    specification       VARCHAR(500) DEFAULT NULL COMMENT '规格',
    serial_no           VARCHAR(128) DEFAULT NULL COMMENT '出厂序列号',
    asset_card_id       BIGINT       DEFAULT NULL COMMENT '资产模块固定资产卡片ID',
    asset_card_no       VARCHAR(64)  DEFAULT NULL COMMENT '资产卡片编号快照',
    acquisition_type    VARCHAR(32)  NOT NULL COMMENT 'PURCHASE/IMPORT/TRANSFER/OTHER',
    acquisition_date    DATE         DEFAULT NULL COMMENT '取得日期',
    warranty_start      DATE         DEFAULT NULL COMMENT '保修开始日期',
    warranty_end        DATE         DEFAULT NULL COMMENT '保修结束日期',
    useful_life_months  INT          DEFAULT NULL COMMENT '预计使用期限（月）',
    quantity            DECIMAL(18,4) NOT NULL DEFAULT 1 COMMENT '批量资源数量',
    unit_code           VARCHAR(32)  DEFAULT NULL COMMENT '数量单位',
    status              VARCHAR(24)  NOT NULL DEFAULT 'DRAFT'
                                    COMMENT 'DRAFT/AVAILABLE/PENDING_ASSIGNMENT/IN_USE/BORROWED/MAINTENANCE/FAULTY/SUSPENDED/SCRAPPED/CLOSED',
    assignment_status   VARCHAR(24)  DEFAULT NULL COMMENT '分配状态独立管理',
    current_location_id BIGINT       DEFAULT NULL COMMENT '当前存放地点md_location.id',
    current_use_location_id BIGINT  DEFAULT NULL COMMENT '当前使用地点md_location.id',
    manager_dept_id     BIGINT       NOT NULL COMMENT '管理责任部门/单位ID',
    manager_employee_id BIGINT       DEFAULT NULL COMMENT '管理责任人ID',
    ownership_status    VARCHAR(24)  NOT NULL DEFAULT 'UNASSIGNED'
                                    COMMENT 'DEPARTMENT/PERSON/PUBLIC_AREA/UNASSIGNED',
    source_batch_id     BIGINT       DEFAULT NULL COMMENT '来源批次/导入批次ID',
    version_no          INT          NOT NULL DEFAULT 1 COMMENT '档案版本',
    description         VARCHAR(2000) DEFAULT NULL COMMENT '资源说明',
    remark              VARCHAR(500) DEFAULT NULL COMMENT '备注',
    created_by          BIGINT       DEFAULT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by          BIGINT       DEFAULT NULL,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                    ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_resource_code (resource_code),
    KEY idx_gad_resource_company_category (company_id, category_id, status),
    KEY idx_gad_resource_company_mode (company_id, management_mode, status),
    KEY idx_gad_resource_location (company_id, current_location_id),
    KEY idx_gad_resource_manager (company_id, manager_dept_id, manager_employee_id),
    KEY idx_gad_resource_asset (asset_card_id),
    KEY idx_gad_resource_serial (company_id, serial_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD办公资源主档';

-- ---------------------------------------------------------
-- 8. 批量资源数量及批次扩展
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_resource_batch (
    id                  BIGINT       NOT NULL COMMENT '主键',
    resource_id         BIGINT       NOT NULL COMMENT '资源主档ID',
    batch_no            VARCHAR(64)  NOT NULL COMMENT '批次号',
    total_qty           DECIMAL(18,4) NOT NULL COMMENT '批次总数量',
    available_qty       DECIMAL(18,4) NOT NULL DEFAULT 0 COMMENT '可用数量',
    assigned_qty        DECIMAL(18,4) NOT NULL DEFAULT 0 COMMENT '已分配数量',
    borrowed_qty        DECIMAL(18,4) NOT NULL DEFAULT 0 COMMENT '借出数量',
    maintenance_qty     DECIMAL(18,4) NOT NULL DEFAULT 0 COMMENT '维护数量',
    scrapped_qty        DECIMAL(18,4) NOT NULL DEFAULT 0 COMMENT '报废数量',
    unit_code           VARCHAR(32)  NOT NULL COMMENT '数量单位',
    version_no          BIGINT       NOT NULL DEFAULT 0 COMMENT '并发版本',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                    ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_resource_batch_no (resource_id, batch_no),
    KEY idx_gad_resource_batch_resource (resource_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD办公资源批量管理扩展';

-- ---------------------------------------------------------
-- 9. 资源动态属性值
-- 不按分类创建物理表，使用受控属性值模型
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_resource_attribute_value (
    id                  BIGINT       NOT NULL COMMENT '主键',
    resource_id         BIGINT       NOT NULL COMMENT '资源ID',
    field_code          VARCHAR(64)  NOT NULL COMMENT '属性编码',
    field_type          VARCHAR(24)  NOT NULL COMMENT '属性类型',
    value_text          TEXT         DEFAULT NULL COMMENT '文本值',
    value_number        DECIMAL(24,8) DEFAULT NULL COMMENT '数字值',
    value_date          DATE         DEFAULT NULL COMMENT '日期值',
    value_datetime      DATETIME     DEFAULT NULL COMMENT '日期时间值',
    value_boolean       TINYINT      DEFAULT NULL COMMENT '布尔值',
    value_json          JSON         DEFAULT NULL COMMENT '枚举/单位数值等结构值',
    definition_snapshot JSON         DEFAULT NULL COMMENT '属性定义快照',
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                    ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_resource_attribute_value (resource_id, field_code),
    KEY idx_gad_resource_attribute_value_code (field_code),
    KEY idx_gad_resource_attribute_value_number (field_code, value_number)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD办公资源动态属性值';

-- ---------------------------------------------------------
-- 10. 资源档案版本历史
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_resource_version (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    resource_id         BIGINT       NOT NULL COMMENT '资源ID',
    version_no          INT          NOT NULL COMMENT '版本号',
    before_snapshot     JSON         DEFAULT NULL COMMENT '变更前快照',
    after_snapshot      JSON         NOT NULL COMMENT '变更后快照',
    change_reason       VARCHAR(1000) NOT NULL COMMENT '变更原因',
    change_type         VARCHAR(32)  NOT NULL COMMENT 'CREATE/UPDATE/TRANSFER/CONVERT/CORRECTION',
    submitter_id        BIGINT       NOT NULL COMMENT '提交人',
    submitted_at        DATETIME     NOT NULL COMMENT '提交时间',
    reviewer_id         BIGINT       DEFAULT NULL COMMENT '人工审核人',
    reviewed_at         DATETIME     DEFAULT NULL COMMENT '审核时间',
    review_result       VARCHAR(20)  DEFAULT NULL COMMENT 'APPROVED/REJECTED',
    review_comment      VARCHAR(1000) DEFAULT NULL COMMENT '审核意见',
    effective_at        DATETIME     DEFAULT NULL COMMENT '生效时间',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_resource_version (resource_id, version_no),
    KEY idx_gad_resource_version_company (company_id, resource_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD办公资源档案版本历史';

-- ---------------------------------------------------------
-- 11. 资源状态历史
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_resource_status_history (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    resource_id         BIGINT       NOT NULL COMMENT '资源ID',
    before_status       VARCHAR(24)  DEFAULT NULL COMMENT '原状态',
    after_status        VARCHAR(24)  NOT NULL COMMENT '新状态',
    change_reason       VARCHAR(1000) NOT NULL COMMENT '变更原因',
    source_type         VARCHAR(32)  NOT NULL COMMENT '来源业务类型',
    source_id           BIGINT       DEFAULT NULL COMMENT '来源业务ID',
    rule_version        INT          DEFAULT NULL COMMENT '适用生命周期规则版本',
    operator_id         BIGINT       NOT NULL COMMENT '操作人',
    operated_at         DATETIME     NOT NULL COMMENT '操作时间',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_gad_resource_status_history (company_id, resource_id, operated_at),
    KEY idx_gad_resource_status_source (source_type, source_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD办公资源状态历史';

-- ---------------------------------------------------------
-- 12. 资源来源取得记录
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_resource_source (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    resource_id         BIGINT       NOT NULL COMMENT '资源ID',
    source_type         VARCHAR(32)  NOT NULL COMMENT 'PURCHASE/IMPORT/COMPANY_TRANSFER/INTERNAL_TRANSFER/OTHER',
    source_business_id  BIGINT       DEFAULT NULL COMMENT '来源业务ID',
    source_line_id      BIGINT       DEFAULT NULL COMMENT '来源业务明细ID',
    source_document_no  VARCHAR(64)  DEFAULT NULL COMMENT '来源单据编号',
    supplier_id         BIGINT       DEFAULT NULL COMMENT '供应商模块ID',
    source_system       VARCHAR(64)  DEFAULT NULL COMMENT '原系统',
    source_record_key   VARCHAR(128) DEFAULT NULL COMMENT '原系统记录标识',
    original_qty        DECIMAL(18,4) DEFAULT NULL COMMENT '取得数量',
    acquisition_price   DECIMAL(18,4) DEFAULT NULL COMMENT '取得单价',
    currency_code       VARCHAR(8)   DEFAULT NULL COMMENT '币种',
    source_snapshot     JSON         DEFAULT NULL COMMENT '取得时来源快照',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_gad_resource_source_resource (company_id, resource_id),
    KEY idx_gad_resource_source_business (source_type, source_business_id, source_line_id),
    KEY idx_gad_resource_source_original (source_system, source_record_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD办公资源来源记录';

-- ---------------------------------------------------------
-- 13. 资源地点历史
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_resource_location_history (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    resource_id         BIGINT       NOT NULL COMMENT '资源ID',
    location_role       VARCHAR(24)  NOT NULL COMMENT 'STORAGE/USAGE/RESPONSIBILITY',
    before_location_id  BIGINT       DEFAULT NULL COMMENT '原md_location.id',
    after_location_id   BIGINT       NOT NULL COMMENT '新md_location.id',
    change_reason       VARCHAR(1000) NOT NULL COMMENT '变更原因',
    operator_id         BIGINT       NOT NULL COMMENT '提交人',
    confirmer_id        BIGINT       DEFAULT NULL COMMENT '确认人',
    confirmed_at        DATETIME     DEFAULT NULL COMMENT '确认时间',
    effective_at        DATETIME     NOT NULL COMMENT '生效时间',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_gad_resource_location_history (company_id, resource_id, effective_at),
    KEY idx_gad_resource_location_target (after_location_id, effective_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD办公资源地点历史';

-- ---------------------------------------------------------
-- 14. 资源归属及责任关系历史
-- 管理责任与实际使用归属分开记录
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_resource_ownership (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    resource_id         BIGINT       NOT NULL COMMENT '资源ID',
    relation_type       VARCHAR(24)  NOT NULL COMMENT 'MANAGEMENT/USAGE',
    owner_type          VARCHAR(24)  NOT NULL COMMENT 'COMPANY/DEPARTMENT/PERSON/PUBLIC_AREA/UNASSIGNED',
    owner_id            BIGINT       DEFAULT NULL COMMENT '归属对象ID',
    dept_id             BIGINT       DEFAULT NULL COMMENT '部门ID',
    employee_id         BIGINT       DEFAULT NULL COMMENT '员工ID',
    location_id         BIGINT       DEFAULT NULL COMMENT '公共区域md_location.id',
    valid_from          DATETIME     NOT NULL COMMENT '关系生效时间',
    valid_to            DATETIME     DEFAULT NULL COMMENT '关系结束时间',
    is_current          TINYINT      NOT NULL DEFAULT 1 COMMENT '是否当前关系',
    change_reason       VARCHAR(1000) DEFAULT NULL COMMENT '变更原因',
    source_type         VARCHAR(32)  DEFAULT NULL COMMENT '来源业务类型',
    source_id           BIGINT       DEFAULT NULL COMMENT '来源业务ID',
    confirmed_by        BIGINT       DEFAULT NULL COMMENT '确认人',
    confirmed_at        DATETIME     DEFAULT NULL COMMENT '确认时间',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_gad_resource_ownership_current
        (company_id, resource_id, relation_type, is_current),
    KEY idx_gad_resource_ownership_owner
        (owner_type, owner_id, valid_from, valid_to),
    KEY idx_gad_resource_ownership_employee (employee_id, is_current)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD办公资源归属责任关系';

-- ---------------------------------------------------------
-- 15. 资源档案形态转换记录
-- 批量转逐件、共享设施形态转换等
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_resource_conversion (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    conversion_no       VARCHAR(64)  NOT NULL COMMENT '转换单号',
    source_resource_id  BIGINT       NOT NULL COMMENT '原资源档案ID',
    source_mode         VARCHAR(20)  NOT NULL COMMENT '原管理形态',
    target_mode         VARCHAR(20)  NOT NULL COMMENT '目标管理形态',
    source_qty          DECIMAL(18,4) DEFAULT NULL COMMENT '转换来源数量',
    target_qty          DECIMAL(18,4) DEFAULT NULL COMMENT '转换目标数量',
    conversion_reason   VARCHAR(1000) NOT NULL COMMENT '转换原因',
    status              VARCHAR(24)  NOT NULL DEFAULT 'DRAFT'
                                    COMMENT 'DRAFT/SUBMITTED/APPROVED/REJECTED/COMPLETED/CANCELLED',
    applicant_id        BIGINT       NOT NULL COMMENT '申请人',
    reviewer_id         BIGINT       DEFAULT NULL COMMENT '人工审核人',
    reviewed_at         DATETIME     DEFAULT NULL COMMENT '审核时间',
    review_result       VARCHAR(20)  DEFAULT NULL COMMENT 'APPROVED/REJECTED',
    completed_at        DATETIME     DEFAULT NULL COMMENT '完成时间',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_resource_conversion_no (company_id, conversion_no),
    KEY idx_gad_resource_conversion_source (source_resource_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD办公资源管理形态转换单';

-- ---------------------------------------------------------
-- 16. 资源形态转换明细
-- 记录批量来源与新逐件资源编码关联
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_resource_conversion_line (
    id                  BIGINT       NOT NULL COMMENT '主键',
    conversion_id       BIGINT       NOT NULL COMMENT '转换单ID',
    line_no             INT          NOT NULL COMMENT '行号',
    source_resource_id  BIGINT       NOT NULL COMMENT '原资源ID',
    target_resource_id  BIGINT       DEFAULT NULL COMMENT '转换后资源ID',
    converted_qty       DECIMAL(18,4) NOT NULL COMMENT '转换数量',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_resource_conversion_line (conversion_id, line_no),
    KEY idx_gad_resource_conversion_target (target_resource_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD办公资源形态转换明细';
