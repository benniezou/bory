-- =============================================================================
-- 统一业务编码引擎（Business Number Engine）V1.0 —— 高级版
-- 四张核心表：规则主表 / 规则片段表 / 流水号状态表 / 编码生成日志
-- 字符集 utf8mb4；主键雪花 ID 由应用侧（MyBatis-Plus ASSIGN_ID）生成
-- =============================================================================

CREATE TABLE IF NOT EXISTS sys_number_rule
(
    id                  BIGINT         NOT NULL COMMENT '主键，雪花ID',

    rule_code           VARCHAR(64)    NOT NULL COMMENT '规则唯一标识',
    rule_name           VARCHAR(100)   NOT NULL COMMENT '规则名称',

    business_type       VARCHAR(64)    NOT NULL COMMENT '业务类型，如 PURCHASE_ORDER',

    version             INT            NOT NULL DEFAULT 1 COMMENT '规则版本',
    priority            INT            NOT NULL DEFAULT 100 COMMENT '匹配优先级，数字越小优先级越高',

    condition_config    JSON           NULL COMMENT '业务条件配置JSON，空=无条件匹配',

    reset_type          VARCHAR(20)    NOT NULL DEFAULT 'MONTHLY'
                                      COMMENT '重置周期 NEVER/DAILY/MONTHLY/YEARLY',
    sequence_scope      VARCHAR(20)    NOT NULL DEFAULT 'GLOBAL'
                                      COMMENT '流水范围 GLOBAL/COMPANY/SITE/CATEGORY/CUSTOM',
    scope_fields        JSON           NULL COMMENT '自定义流水范围字段 {"fields":["companyCode"]}',

    sequence_start      BIGINT         NOT NULL DEFAULT 1 COMMENT '流水起始值（首个分配值）',
    sequence_step       INT            NOT NULL DEFAULT 1 COMMENT '流水递增步长',
    sequence_length     INT            NOT NULL DEFAULT 4 COMMENT '流水号最小显示长度（不足补零）',
    sequence_max        BIGINT         NULL COMMENT '流水号最大值，NULL 表示不限制',
    overflow_policy     VARCHAR(20)    NOT NULL DEFAULT 'ERROR'
                                      COMMENT '超长/超限处理 ERROR=报错 EXPAND=不补零直接扩展位',

    effective_time      DATETIME       NULL COMMENT '生效时间，NULL=立即生效',
    expire_time         DATETIME       NULL COMMENT '失效时间，NULL=长期有效',

    status              TINYINT        NOT NULL DEFAULT 0 COMMENT '0草稿 1启用 2停用',

    remark              VARCHAR(500)   NULL COMMENT '备注',
    create_by           VARCHAR(64)    NULL COMMENT '创建人',
    create_time         DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by           VARCHAR(64)    NULL COMMENT '修改人',
    update_time         DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP
                                      ON UPDATE CURRENT_TIMESTAMP COMMENT '修改时间',
    del_flag            CHAR(1)        NOT NULL DEFAULT '0' COMMENT '删除标记 0存在 2删除',

    PRIMARY KEY (id),
    UNIQUE KEY uk_rule_version (rule_code, version),
    KEY idx_business_status (business_type, status, priority),
    KEY idx_effective_time (effective_time, expire_time)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_general_ci
  COMMENT ='统一业务编码规则主表';

CREATE TABLE IF NOT EXISTS sys_number_rule_segment
(
    id                  BIGINT         NOT NULL COMMENT '主键，雪花ID',
    rule_id             BIGINT         NOT NULL COMMENT '编码规则ID（sys_number_rule.id）',

    segment_code        VARCHAR(64)    NOT NULL COMMENT '片段标识（规则内唯一）',
    segment_name        VARCHAR(100)   NOT NULL COMMENT '片段名称',

    segment_type        VARCHAR(30)    NOT NULL COMMENT '片段类型 FIXED/DATE/COMPANY/SITE/DEPARTMENT/FIELD/CATEGORY/MAPPING/SEQUENCE/SEPARATOR',

    segment_value       VARCHAR(200)   NULL COMMENT '固定文本或配置值（FIXED 文本 / SEPARATOR 分隔符）',
    source_field        VARCHAR(100)   NULL COMMENT '业务字段标识（FIELD/COMPANY/SITE/DEPARTMENT/CATEGORY/MAPPING）',
    format_pattern      VARCHAR(100)   NULL COMMENT '格式化表达式（DATE 日期格式 / SEQUENCE 保留）',
    mapping_config      JSON           NULL COMMENT '映射配置 {"RAW":"RAW","EQUIPMENT":"EQP"}',

    segment_order       INT            NOT NULL COMMENT '排列顺序（从 1 开始，决定拼接次序）',
    enabled             TINYINT        NOT NULL DEFAULT 1 COMMENT '是否启用 1启用 0停用',

    remark              VARCHAR(500)   NULL COMMENT '备注',
    create_time         DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',

    PRIMARY KEY (id),
    UNIQUE KEY uk_rule_segment (rule_id, segment_code),
    KEY idx_rule_order (rule_id, segment_order)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_general_ci
  COMMENT ='统一业务编码规则片段表';

CREATE TABLE IF NOT EXISTS sys_number_sequence
(
    id                  BIGINT         NOT NULL COMMENT '主键，雪花ID',
    rule_id             BIGINT         NOT NULL COMMENT '规则版本ID（sys_number_rule.id）',

    sequence_key        VARCHAR(200)   NOT NULL COMMENT '流水号范围唯一标识（GLOBAL 或 FIELD=value|... 规范化串）',
    period_key          VARCHAR(30)    NOT NULL DEFAULT 'ALL' COMMENT '周期标识 ALL/yyyy/yyyyMM/yyyyMMdd',

    current_value       BIGINT         NOT NULL COMMENT '当前已分配的流水值',

    version             BIGINT         NOT NULL DEFAULT 0 COMMENT '版本号（每次递增 +1）',
    create_time         DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time         DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP
                                      ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',

    PRIMARY KEY (id),
    UNIQUE KEY uk_rule_sequence_period (rule_id, sequence_key, period_key)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_general_ci
  COMMENT ='统一业务编码流水号状态表';

CREATE TABLE IF NOT EXISTS sys_number_log
(
    id                  BIGINT         NOT NULL COMMENT '主键，雪花ID',
    rule_id             BIGINT         NOT NULL COMMENT '使用的规则版本ID',

    rule_code           VARCHAR(64)    NOT NULL COMMENT '规则标识',
    rule_version        INT            NOT NULL COMMENT '规则版本',
    business_type       VARCHAR(64)    NOT NULL COMMENT '业务类型',

    business_id         BIGINT         NULL COMMENT '业务数据雪花ID（取号时业务尚未落库可为空）',
    business_code       VARCHAR(150)   NOT NULL COMMENT '生成的业务编码',

    sequence_value      BIGINT         NULL COMMENT '本次分配的流水号',
    sequence_key        VARCHAR(200)   NULL COMMENT '流水范围',
    period_key          VARCHAR(30)    NULL COMMENT '流水周期',

    context_snapshot    JSON           NULL COMMENT '生成时业务上下文快照',
    create_time         DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '生成时间',

    PRIMARY KEY (id),
    UNIQUE KEY uk_business_code (business_type, business_code),
    KEY idx_rule_time (rule_id, create_time),
    KEY idx_business_id (business_type, business_id),
    KEY idx_code (business_code)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_general_ci
  COMMENT ='统一业务编码生成日志';
