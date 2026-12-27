-- ============================================================
-- 20261217_gad01_role_common_schema.sql
-- GAD-01 行政基础管理 批次1B：角色权限 + 公共基础表 表结构（5 张）
-- 来源：
--   * deploy/gad/02-DDL/原文/批次02-GAD-01行政基础管理.sql（§11 / §12 / §13 原文照抄）
--     - 角色权限：gad_role / gad_role_permission / gad_role_data_scope
--   * deploy/gad/02-DDL/原文/批次01-GAD公共基础表.sql（gad_file_relation / gad_operation_audit 原文照抄）
--     - 公共基础：gad_file_relation / gad_operation_audit
-- 说明：
--   * 全部 CREATE TABLE IF NOT EXISTS，可重复执行
--   * 不包含业务字典种子与主数据种子
--   * 角色三表为全局定义（无 company_id）；附件关系与操作审计按 company_id 隔离
-- 回滚（人工确认后执行，默认注释）：
--   DROP TABLE IF EXISTS gad_operation_audit, gad_file_relation,
--     gad_role_data_scope, gad_role_permission, gad_role;
-- ============================================================

SET NAMES utf8mb4;

-- ---------------------------------------------------------
-- 11. GAD业务角色
-- 角色来源与HRM岗位体系衔接；本表维护GAD侧角色定义
-- 不在GAD重复建立员工主档或岗位主档
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_role (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    role_code           VARCHAR(64)  NOT NULL COMMENT 'GAD角色编码',
    role_name           VARCHAR(128) NOT NULL COMMENT 'GAD角色名称',
    role_category       VARCHAR(32)  DEFAULT NULL COMMENT '角色类别',
    description         VARCHAR(500) DEFAULT NULL COMMENT '角色说明',
    source_type         VARCHAR(20)  NOT NULL DEFAULT 'GAD'
                                    COMMENT 'GAD/HRM_POSITION',
    source_id           BIGINT       DEFAULT NULL COMMENT '来源岗位ID',
    is_system           TINYINT      NOT NULL DEFAULT 0 COMMENT '是否系统预置角色',
    status              VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE'
                                    COMMENT 'ACTIVE/DISABLED',
    created_by          BIGINT       DEFAULT NULL COMMENT '创建人',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_by          BIGINT       DEFAULT NULL COMMENT '更新人',
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                    ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_role_code (role_code),
    KEY idx_gad_role_source (source_type, source_id),
    KEY idx_gad_role_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
  COMMENT='GAD业务角色';

-- ---------------------------------------------------------
-- 12. GAD角色权限
-- 权限编码格式：gad:<域>:<功能>:<动作>
-- 多角色权限按并集计算；是否允许访问仍须通过数据范围校验
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_role_permission (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    role_id             BIGINT       NOT NULL COMMENT 'GAD角色ID',
    permission_code     VARCHAR(160) NOT NULL COMMENT '权限编码',
    permission_name     VARCHAR(128) DEFAULT NULL COMMENT '权限名称',
    domain_code         VARCHAR(32)  NOT NULL COMMENT '业务域编码，如GAD-01',
    function_code       VARCHAR(64)  NOT NULL COMMENT '功能编码',
    action_code         VARCHAR(32)  NOT NULL COMMENT '动作编码',
    created_by          BIGINT       DEFAULT NULL COMMENT '授权人',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '授权时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_role_permission (role_id, permission_code),
    KEY idx_gad_role_permission_domain (domain_code, function_code, action_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
  COMMENT='GAD角色权限关系';

-- ---------------------------------------------------------
-- 13. GAD角色数据范围配置
-- L0集团/L1公司/L2工厂/L3部门/L4本人
-- 当前平台仅公司级通用实现；其他级别需由GAD服务层实现
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_role_data_scope (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    role_id             BIGINT       NOT NULL COMMENT 'GAD角色ID',
    domain_code         VARCHAR(32)  NOT NULL COMMENT '业务域编码',
    scope_level         VARCHAR(8)   NOT NULL COMMENT 'L0/L1/L2/L3/L4',
    scope_mode          VARCHAR(20)  NOT NULL DEFAULT 'ASSIGNED'
                                    COMMENT 'ALL/ASSIGNED/SELF',
    scope_config        JSON         DEFAULT NULL COMMENT '范围配置，保存授权对象标识',
    is_enabled          TINYINT      NOT NULL DEFAULT 1 COMMENT '是否启用',
    created_by          BIGINT       DEFAULT NULL COMMENT '配置人',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_by          BIGINT       DEFAULT NULL COMMENT '更新人',
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                    ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_role_data_scope (role_id, domain_code),
    KEY idx_gad_role_data_scope_level (domain_code, scope_level, is_enabled)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
  COMMENT='GAD角色数据范围配置';

-- ---------------------------------------------------------
-- 批次01-GAD公共基础表：GAD业务附件关联表
-- 同一业务对象同一文件同一版本唯一；解绑置 INACTIVE 保留记录
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS `gad_file_relation` (
    `id` BIGINT NOT NULL COMMENT 'Snowflake主键',
    `company_id` BIGINT NOT NULL COMMENT '公司ID',
    `business_domain` VARCHAR(40) NOT NULL
        COMMENT '业务域：GAD-01至GAD-11',
    `business_type` VARCHAR(80) NOT NULL COMMENT '业务对象类型',
    `business_id` BIGINT NOT NULL COMMENT '业务对象ID',
    `file_id` BIGINT NOT NULL COMMENT '统一文件服务文件ID',
    `file_category` VARCHAR(40) NOT NULL COMMENT '附件分类',
    `file_name` VARCHAR(255) NOT NULL COMMENT '原始文件名称',
    `file_extension` VARCHAR(30) DEFAULT NULL COMMENT '文件扩展名',
    `mime_type` VARCHAR(120) DEFAULT NULL COMMENT '文件MIME类型',
    `file_size` BIGINT DEFAULT NULL COMMENT '文件大小，字节',
    `file_version` INT NOT NULL DEFAULT 1 COMMENT '附件版本',
    `is_cover` TINYINT NOT NULL DEFAULT 0 COMMENT '是否封面：0否，1是',
    `relation_status` VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'
        COMMENT '关联状态：ACTIVE、INACTIVE',
    `created_by` BIGINT NOT NULL COMMENT '上传人',
    `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        COMMENT '关联时间',
    `updated_by` BIGINT DEFAULT NULL COMMENT '修改人',
    `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_gad_file_business_version`
        (`company_id`, `business_domain`, `business_type`,
         `business_id`, `file_id`, `file_version`),
    KEY `idx_gad_file_business`
        (`company_id`, `business_domain`, `business_type`, `business_id`),
    KEY `idx_gad_file_id`
        (`file_id`),
    KEY `idx_gad_file_category`
        (`company_id`, `file_category`)
) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
  COMMENT='GAD业务附件关联表';

-- ---------------------------------------------------------
-- 批次01-GAD公共基础表：GAD业务操作审计表
-- 跨业务域关键操作留痕，按公司隔离；operated_at 缺省取写入时刻
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS `gad_operation_audit` (
    `id` BIGINT NOT NULL COMMENT 'Snowflake主键',
    `company_id` BIGINT NOT NULL COMMENT '公司ID',
    `business_domain` VARCHAR(40) NOT NULL COMMENT '业务域',
    `business_type` VARCHAR(80) NOT NULL COMMENT '业务对象类型',
    `business_id` BIGINT NOT NULL COMMENT '业务对象ID',
    `action_code` VARCHAR(60) NOT NULL COMMENT '操作类型编码',
    `before_snapshot` JSON DEFAULT NULL COMMENT '操作前数据快照',
    `after_snapshot` JSON DEFAULT NULL COMMENT '操作后数据快照',
    `change_reason` VARCHAR(1000) DEFAULT NULL COMMENT '操作原因',
    `operator_id` BIGINT NOT NULL COMMENT '操作人ID',
    `operator_name` VARCHAR(100) DEFAULT NULL COMMENT '操作人名称快照',
    `source_request_id` VARCHAR(100) DEFAULT NULL COMMENT '请求追踪ID',
    `source_ip` VARCHAR(64) DEFAULT NULL COMMENT '操作来源IP',
    `operated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        COMMENT '操作时间',
    PRIMARY KEY (`id`),
    KEY `idx_gad_audit_business`
        (`company_id`, `business_domain`, `business_type`,
         `business_id`, `operated_at`),
    KEY `idx_gad_audit_operator`
        (`company_id`, `operator_id`, `operated_at`),
    KEY `idx_gad_audit_action`
        (`company_id`, `action_code`, `operated_at`),
    KEY `idx_gad_audit_request`
        (`source_request_id`)
) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
  COMMENT='GAD业务操作审计表';

SELECT COUNT(*) AS tables_present
FROM information_schema.tables
WHERE table_schema = DATABASE()
  AND table_name IN ('gad_role', 'gad_role_permission', 'gad_role_data_scope',
                     'gad_file_relation', 'gad_operation_audit');
