-- ============================================================
-- GAD-03 办公资源管理 批次4A：分类配置建表（9 张表）
--   1. gad_resource_category               办公资源分类
--   2. gad_resource_category_version       分类版本及继承配置快照
--   3. gad_resource_attribute_template     分类属性模板
--   4. gad_resource_attribute_field        属性模板字段定义
--   5. gad_resource_category_template      分类与属性模板绑定
--   6. gad_resource_category_attribute     分类专属属性配置
--   7. gad_resource_category_rule          分类业务规则
--   8. gad_resource_category_rule_history  分类规则变更历史
--   9. gad_resource_category_lifecycle     分类生命周期记录
--
-- 建表语句与 deploy/gad/02-DDL/原文/批次04-GAD-03办公资源管理.sql 保持一致（逐字摘录，未改动）。
-- 幂等：CREATE TABLE IF NOT EXISTS，可重复执行。
-- 回滚（仅回滚本批，注意先备份数据）：
--   DROP TABLE IF EXISTS gad_resource_category_lifecycle;
--   DROP TABLE IF EXISTS gad_resource_category_rule_history;
--   DROP TABLE IF EXISTS gad_resource_category_rule;
--   DROP TABLE IF EXISTS gad_resource_category_attribute;
--   DROP TABLE IF EXISTS gad_resource_category_template;
--   DROP TABLE IF EXISTS gad_resource_attribute_field;
--   DROP TABLE IF EXISTS gad_resource_attribute_template;
--   DROP TABLE IF EXISTS gad_resource_category_version;
--   DROP TABLE IF EXISTS gad_resource_category;
-- ============================================================

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS gad_resource_category (
    id                  BIGINT       NOT NULL COMMENT '主键',
    parent_id           BIGINT       DEFAULT NULL COMMENT '父分类ID',
    category_code       VARCHAR(64)  NOT NULL COMMENT '全局分类编码',
    category_name       VARCHAR(128) NOT NULL COMMENT '分类名称',
    category_level      INT          NOT NULL DEFAULT 1 COMMENT '层级，最多五级',
    category_path       VARCHAR(1000) DEFAULT NULL COMMENT '分类路径',
    management_modes    JSON         NOT NULL COMMENT '允许形态：INDIVIDUAL/BATCH/SHARED',
    default_mode        VARCHAR(20)  DEFAULT NULL COMMENT '默认管理形态',
    description         VARCHAR(1000) DEFAULT NULL COMMENT '分类说明',
    scope_type          VARCHAR(16)  NOT NULL DEFAULT 'GROUP'
                                    COMMENT 'GROUP/COMPANY',
    company_id          BIGINT       DEFAULT NULL COMMENT '公司级分类所属公司',
    status              VARCHAR(20)  NOT NULL DEFAULT 'DRAFT'
                                    COMMENT 'DRAFT/ACTIVE/DISABLED',
    version_no          INT          NOT NULL DEFAULT 1 COMMENT '分类版本',
    sort_order          INT          NOT NULL DEFAULT 0 COMMENT '排序',
    created_by          BIGINT       DEFAULT NULL COMMENT '创建人',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by          BIGINT       DEFAULT NULL COMMENT '更新人',
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                    ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_resource_category_code (category_code),
    KEY idx_gad_resource_category_parent (parent_id, sort_order),
    KEY idx_gad_resource_category_scope (scope_type, company_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD办公资源分类';

CREATE TABLE IF NOT EXISTS gad_resource_category_version (
    id                  BIGINT       NOT NULL COMMENT '主键',
    category_id         BIGINT       NOT NULL COMMENT '分类ID',
    version_no          INT          NOT NULL COMMENT '版本号',
    parent_id           BIGINT       DEFAULT NULL COMMENT '父分类快照',
    category_path       VARCHAR(1000) DEFAULT NULL COMMENT '路径快照',
    config_snapshot     JSON         NOT NULL COMMENT '分类完整配置快照',
    change_reason       VARCHAR(1000) NOT NULL COMMENT '变更原因',
    operator_id         BIGINT       NOT NULL COMMENT '操作人',
    operated_at         DATETIME     NOT NULL COMMENT '操作时间',
    effective_at        DATETIME     DEFAULT NULL COMMENT '生效时间',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_resource_category_version (category_id, version_no),
    KEY idx_gad_resource_category_version_time (category_id, operated_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD办公资源分类版本';

CREATE TABLE IF NOT EXISTS gad_resource_attribute_template (
    id                  BIGINT       NOT NULL COMMENT '主键',
    template_code       VARCHAR(64)  NOT NULL COMMENT '模板编码，全局唯一',
    template_name       VARCHAR(128) NOT NULL COMMENT '模板名称',
    scope_type          VARCHAR(16)  NOT NULL DEFAULT 'GROUP'
                                    COMMENT 'GROUP/COMPANY',
    company_id          BIGINT       DEFAULT NULL COMMENT '公司ID',
    description         VARCHAR(500) DEFAULT NULL COMMENT '模板说明',
    status              VARCHAR(20)  NOT NULL DEFAULT 'DRAFT'
                                    COMMENT 'DRAFT/ACTIVE/DISABLED',
    version_no          INT          NOT NULL DEFAULT 1 COMMENT '版本',
    created_by          BIGINT       DEFAULT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by          BIGINT       DEFAULT NULL,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                    ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_resource_attribute_template_code (template_code),
    KEY idx_gad_resource_attribute_template_scope (scope_type, company_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD办公资源属性模板';

CREATE TABLE IF NOT EXISTS gad_resource_attribute_field (
    id                  BIGINT       NOT NULL COMMENT '主键',
    template_id         BIGINT       NOT NULL COMMENT '模板ID',
    field_code          VARCHAR(64)  NOT NULL COMMENT '属性编码，全局唯一',
    field_name          VARCHAR(128) NOT NULL COMMENT '属性名称',
    field_type          VARCHAR(24)  NOT NULL COMMENT 'TEXT/INTEGER/DECIMAL/DATE/DATETIME/BOOLEAN/ENUM/UNIT',
    unit_code           VARCHAR(32)  DEFAULT NULL COMMENT '单位编码',
    option_config       JSON         DEFAULT NULL COMMENT '枚举选项',
    validation_config   JSON         DEFAULT NULL COMMENT '长度/范围/精度/格式校验',
    default_value       VARCHAR(1000) DEFAULT NULL COMMENT '默认值',
    is_required        TINYINT      NOT NULL DEFAULT 0 COMMENT '是否必填',
    is_searchable      TINYINT      NOT NULL DEFAULT 0 COMMENT '是否可检索',
    is_visible         TINYINT      NOT NULL DEFAULT 1 COMMENT '是否显示',
    sort_order          INT          NOT NULL DEFAULT 0 COMMENT '显示顺序',
    status              VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE'
                                    COMMENT 'ACTIVE/DISABLED',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                    ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_resource_attribute_field_code (field_code),
    UNIQUE KEY uk_gad_resource_attribute_template_field (template_id, field_code),
    KEY idx_gad_resource_attribute_field_order (template_id, sort_order)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD办公资源属性字段';

CREATE TABLE IF NOT EXISTS gad_resource_category_template (
    id                  BIGINT       NOT NULL COMMENT '主键',
    category_id         BIGINT       NOT NULL COMMENT '分类ID',
    template_id         BIGINT       NOT NULL COMMENT '属性模板ID',
    binding_scope       VARCHAR(16)  NOT NULL DEFAULT 'DEFAULT'
                                    COMMENT 'MANDATORY/DEFAULT/COMPANY',
    sort_order          INT          NOT NULL DEFAULT 0 COMMENT '排序',
    effective_from      DATETIME     DEFAULT NULL COMMENT '生效时间',
    effective_to        DATETIME     DEFAULT NULL COMMENT '失效时间',
    status              VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_resource_category_template (category_id, template_id),
    KEY idx_gad_resource_category_template_status (category_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD资源分类属性模板绑定';

CREATE TABLE IF NOT EXISTS gad_resource_category_attribute (
    id                  BIGINT       NOT NULL COMMENT '主键',
    category_id         BIGINT       NOT NULL COMMENT '分类ID',
    field_code          VARCHAR(64)  NOT NULL COMMENT '属性编码',
    field_name          VARCHAR(128) NOT NULL COMMENT '属性名称',
    field_type          VARCHAR(24)  NOT NULL COMMENT '属性类型',
    is_required         TINYINT      NOT NULL DEFAULT 0 COMMENT '是否必填',
    is_visible          TINYINT      NOT NULL DEFAULT 1 COMMENT '是否显示',
    validation_config   JSON         DEFAULT NULL COMMENT '校验配置',
    default_value       VARCHAR(1000) DEFAULT NULL COMMENT '默认值',
    priority_level      VARCHAR(24)  NOT NULL DEFAULT 'CATEGORY'
                                    COMMENT '集团强制/集团默认/公司覆盖/分类专属',
    version_no          INT          NOT NULL DEFAULT 1,
    status              VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                    ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_resource_category_attribute (category_id, field_code),
    KEY idx_gad_resource_category_attribute_status (category_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD资源分类专属属性';

CREATE TABLE IF NOT EXISTS gad_resource_category_rule (
    id                  BIGINT       NOT NULL COMMENT '主键',
    category_id         BIGINT       NOT NULL COMMENT '资源分类ID',
    rule_type           VARCHAR(32)  NOT NULL COMMENT 'LIFECYCLE/ALLOCATION/BOOKING/LOAN/MAINTENANCE/INSPECTION/WARNING',
    rule_code           VARCHAR(64)  NOT NULL COMMENT '规则编码',
    rule_name           VARCHAR(128) NOT NULL COMMENT '规则名称',
    scope_type          VARCHAR(16)  NOT NULL DEFAULT 'GROUP'
                                    COMMENT 'GROUP/COMPANY/CATEGORY',
    company_id          BIGINT       DEFAULT NULL COMMENT '公司ID',
    priority_level      VARCHAR(24)  NOT NULL DEFAULT 'CATEGORY'
                                    COMMENT '集团强制/集团默认/公司覆盖/分类专属',
    rule_config         JSON         NOT NULL COMMENT '规则配置',
    version_no          INT          NOT NULL DEFAULT 1 COMMENT '规则版本',
    effective_from      DATETIME     DEFAULT NULL COMMENT '生效时间',
    effective_to        DATETIME     DEFAULT NULL COMMENT '失效时间',
    status              VARCHAR(20)  NOT NULL DEFAULT 'DRAFT'
                                    COMMENT 'DRAFT/ACTIVE/DISABLED',
    created_by          BIGINT       DEFAULT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by          BIGINT       DEFAULT NULL,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                    ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_resource_category_rule (category_id, rule_code, version_no),
    KEY idx_gad_resource_category_rule_type (rule_type, status, effective_from),
    KEY idx_gad_resource_category_rule_company (company_id, rule_type, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD办公资源分类业务规则';

CREATE TABLE IF NOT EXISTS gad_resource_category_rule_history (
    id                  BIGINT       NOT NULL COMMENT '主键',
    rule_id             BIGINT       NOT NULL COMMENT '规则ID',
    category_id         BIGINT       NOT NULL COMMENT '分类ID',
    version_no          INT          NOT NULL COMMENT '规则版本',
    before_config       JSON         DEFAULT NULL COMMENT '变更前规则',
    after_config        JSON         NOT NULL COMMENT '变更后规则',
    impact_snapshot     JSON         DEFAULT NULL COMMENT '影响范围分析',
    change_reason       VARCHAR(1000) NOT NULL COMMENT '变更原因',
    operator_id         BIGINT       NOT NULL COMMENT '提交人',
    operated_at         DATETIME     NOT NULL COMMENT '提交时间',
    reviewer_id         BIGINT       DEFAULT NULL COMMENT '人工审核人',
    reviewed_at         DATETIME     DEFAULT NULL COMMENT '审核时间',
    review_result       VARCHAR(20)  DEFAULT NULL COMMENT 'APPROVED/REJECTED',
    review_comment      VARCHAR(1000) DEFAULT NULL COMMENT '审核意见',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_resource_category_rule_history (rule_id, version_no),
    KEY idx_gad_resource_category_rule_history_category (category_id, operated_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD办公资源分类规则变更历史';

CREATE TABLE IF NOT EXISTS gad_resource_category_lifecycle (
    id                  BIGINT       NOT NULL COMMENT '主键',
    category_id         BIGINT       NOT NULL COMMENT '分类ID',
    version_no          INT          NOT NULL COMMENT '分类版本',
    action_type         VARCHAR(24)  NOT NULL COMMENT 'CREATE/ACTIVATE/DISABLE/REACTIVATE/ROLLBACK',
    before_status       VARCHAR(20)  DEFAULT NULL COMMENT '变更前状态',
    after_status        VARCHAR(20)  NOT NULL COMMENT '变更后状态',
    impact_snapshot     JSON         DEFAULT NULL COMMENT '资源及未完成业务影响检查',
    action_reason       VARCHAR(1000) NOT NULL COMMENT '操作原因',
    operator_id         BIGINT       NOT NULL COMMENT '操作人',
    reviewer_id         BIGINT       DEFAULT NULL COMMENT '人工审核人',
    reviewed_at         DATETIME     DEFAULT NULL COMMENT '审核时间',
    review_result       VARCHAR(20)  DEFAULT NULL COMMENT 'APPROVED/REJECTED',
    effective_at        DATETIME     DEFAULT NULL COMMENT '生效时间',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_gad_resource_category_lifecycle (category_id, version_no, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD办公资源分类生命周期记录';
