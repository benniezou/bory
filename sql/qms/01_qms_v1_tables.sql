-- ============================================================================
-- QMS V1.0 - Manufacturing Quality Management System
-- Source: QMS_V1.0_品质管理系统数据库与业务设计说明 § 数据库结构（qms_v1_0_schema.sql）
-- Database: MySQL 8.0.16+ (InnoDB / utf8mb4)
-- Primary key: Snowflake BIGINT; serialize all IDs as JSON strings.
-- Important: IDs referencing other ERP modules are logical references. No cross-
-- module physical foreign keys are created. Validate references in application.
-- Published inspection plans/sampling plans are immutable; create a new version.
-- ============================================================================

SET NAMES utf8mb4;

-- 01. Inspection item master -------------------------------------------------
CREATE TABLE IF NOT EXISTS qm_inspection_item (
    id                  BIGINT          NOT NULL COMMENT '主键，Snowflake ID',
    item_code           VARCHAR(64)     NOT NULL COMMENT '检验项目编码',
    item_name           VARCHAR(150)    NOT NULL COMMENT '检验项目名称',
    item_category       VARCHAR(50)     NULL COMMENT '项目分类：尺寸/外观/性能/包装/文件/工艺等',
    data_type           VARCHAR(20)     NOT NULL COMMENT '数据类型：NUMERIC/TEXT/OPTION/BOOLEAN',
    default_method      VARCHAR(100)    NULL COMMENT '默认检验方法',
    default_unit        VARCHAR(30)     NULL COMMENT '默认计量单位',
    description         VARCHAR(500)    NULL COMMENT '项目说明',
    enabled             TINYINT         NOT NULL DEFAULT 1 COMMENT '是否启用：1是0否',
    sort_no             INT             NOT NULL DEFAULT 0 COMMENT '排序号',
    created_by          BIGINT          NULL COMMENT '创建人ID',
    created_at          DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_by          BIGINT          NULL COMMENT '更新人ID',
    updated_at          DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_qm_item_code (item_code),
    KEY idx_qm_item_category (item_category, enabled)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='质量检验项目主数据';

-- 02. Defect code master ----------------------------------------------------
CREATE TABLE IF NOT EXISTS qm_defect_code (
    id                  BIGINT          NOT NULL COMMENT '主键，Snowflake ID',
    defect_code         VARCHAR(64)     NOT NULL COMMENT '缺陷代码',
    defect_name         VARCHAR(150)    NOT NULL COMMENT '缺陷名称',
    defect_category     VARCHAR(50)     NULL COMMENT '缺陷类别',
    defect_level        VARCHAR(20)     NOT NULL DEFAULT 'MINOR' COMMENT '缺陷等级：CRITICAL/MAJOR/MINOR',
    description         VARCHAR(500)    NULL COMMENT '缺陷说明',
    enabled             TINYINT         NOT NULL DEFAULT 1 COMMENT '是否启用：1是0否',
    created_by          BIGINT          NULL COMMENT '创建人ID',
    created_at          DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_by          BIGINT          NULL COMMENT '更新人ID',
    updated_at          DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_qm_defect_code (defect_code),
    KEY idx_qm_defect_category_level (defect_category, defect_level, enabled)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='质量缺陷代码';

-- 03. Sampling plan header --------------------------------------------------
CREATE TABLE IF NOT EXISTS qm_sampling_plan (
    id                  BIGINT          NOT NULL COMMENT '主键，Snowflake ID',
    sampling_code       VARCHAR(64)     NOT NULL COMMENT '抽样方案编码（同一编码可有多个版本）',
    sampling_name       VARCHAR(150)    NOT NULL COMMENT '抽样方案名称',
    version_no          INT             NOT NULL COMMENT '版本号，从1开始递增',
    sampling_basis      VARCHAR(50)     NULL COMMENT '抽样依据/标准说明',
    description         VARCHAR(500)    NULL COMMENT '方案说明',
    status              VARCHAR(20)     NOT NULL DEFAULT 'DRAFT' COMMENT '状态：DRAFT/PUBLISHED/OBSOLETE',
    effective_from      DATETIME        NULL COMMENT '生效时间',
    effective_to        DATETIME        NULL COMMENT '失效时间',
    published_by        BIGINT          NULL COMMENT '发布人ID',
    published_at        DATETIME        NULL COMMENT '发布时间',
    created_by          BIGINT          NULL COMMENT '创建人ID',
    created_at          DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_by          BIGINT          NULL COMMENT '更新人ID',
    updated_at          DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_qm_sampling_version (sampling_code, version_no),
    KEY idx_qm_sampling_status (status, effective_from, effective_to)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='自定义抽样方案版本主表';

-- 04. Sampling rules (lot-size bands are configured by user) ---------------
CREATE TABLE IF NOT EXISTS qm_sampling_rule (
    id                  BIGINT          NOT NULL COMMENT '主键，Snowflake ID',
    sampling_plan_id    BIGINT          NOT NULL COMMENT '抽样方案版本ID',
    rule_no             VARCHAR(32)     NOT NULL COMMENT '规则序号',
    lot_qty_min         DECIMAL(18,6)   NOT NULL COMMENT '批量下限，含本值',
    lot_qty_max         DECIMAL(18,6)   NULL COMMENT '批量上限，含本值；NULL表示无上限',
    sample_size_mode    VARCHAR(20)     NOT NULL COMMENT '样本量模式：FULL/FIXED/PERCENT',
    sample_size_value   DECIMAL(12,4)   NULL COMMENT 'FIXED为固定样本数；PERCENT为百分比；FULL时为空',
    min_sample_qty      INT             NOT NULL DEFAULT 1 COMMENT '最小样本数（百分比计算后取值下限）',
    max_sample_qty      INT             NULL COMMENT '最大样本数，NULL表示不限制；不得超过批量',
    accept_qty          INT             NOT NULL DEFAULT 0 COMMENT '允收缺陷数Ac',
    reject_qty          INT             NOT NULL DEFAULT 1 COMMENT '拒收缺陷数Re',
    aql_level           VARCHAR(20)     NULL COMMENT '可选AQL标识，仅作方案说明/统计，不代替自定义Ac/Re',
    rule_remark         VARCHAR(500)    NULL COMMENT '规则说明',
    sort_no             INT             NOT NULL DEFAULT 0 COMMENT '排序号',
    created_by          BIGINT          NULL COMMENT '创建人ID',
    created_at          DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_qm_sampling_rule_no (sampling_plan_id, rule_no),
    KEY idx_qm_sampling_rule_range (sampling_plan_id, lot_qty_min, lot_qty_max),
    KEY idx_qm_sampling_rule_plan (sampling_plan_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='自定义抽样规则明细（批量区间及Ac/Re）';

-- 05. Inspection plan version header ---------------------------------------
CREATE TABLE IF NOT EXISTS qm_inspection_plan (
    id                  BIGINT          NOT NULL COMMENT '主键，Snowflake ID；一个ID代表一个方案版本',
    plan_code           VARCHAR(64)     NOT NULL COMMENT '检验方案族编码',
    plan_name           VARCHAR(150)    NOT NULL COMMENT '检验方案名称',
    version_no          INT             NOT NULL COMMENT '版本号，从1开始递增',
    inspection_type     VARCHAR(20)     NOT NULL COMMENT '检验类型：IQC/FAI/IPQC/OPQC/FQC/OQC',
    trigger_mode        VARCHAR(20)     NOT NULL DEFAULT 'AUTO' COMMENT '触发方式：MANUAL/AUTO/EVENT/TIMER',
    description         VARCHAR(500)    NULL COMMENT '方案说明',
    status              VARCHAR(20)     NOT NULL DEFAULT 'DRAFT' COMMENT '状态：DRAFT/PUBLISHED/OBSOLETE',
    effective_from      DATETIME        NULL COMMENT '生效时间',
    effective_to        DATETIME        NULL COMMENT '失效时间',
    published_by        BIGINT          NULL COMMENT '发布人ID',
    published_at        DATETIME        NULL COMMENT '发布时间',
    created_by          BIGINT          NULL COMMENT '创建人ID',
    created_at          DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_by          BIGINT          NULL COMMENT '更新人ID',
    updated_at          DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_qm_inspection_plan_version (plan_code, version_no),
    KEY idx_qm_inspection_plan_type_status (inspection_type, status, effective_from, effective_to)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='检验方案版本主表';

-- 06. Inspection plan applicability scopes ----------------------------------
CREATE TABLE IF NOT EXISTS qm_inspection_plan_scope (
    id                  BIGINT          NOT NULL COMMENT '主键，Snowflake ID',
    plan_id             BIGINT          NOT NULL COMMENT '检验方案版本ID',
    scope_type          VARCHAR(30)     NOT NULL COMMENT '适用对象：MATERIAL/PRODUCT/PROCESS/SUPPLIER/CUSTOMER/EQUIPMENT',
    scope_ref_id        BIGINT          NOT NULL DEFAULT 0 COMMENT '适用对象ID；0表示该类型全部对象',
    priority_no         INT             NOT NULL DEFAULT 100 COMMENT '匹配优先级，数字越小优先级越高',
    created_at          DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_qm_plan_scope (plan_id, scope_type, scope_ref_id),
    KEY idx_qm_plan_scope_match (scope_type, scope_ref_id, priority_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='检验方案适用范围';

-- 07. Inspection plan item standards ---------------------------------------
CREATE TABLE IF NOT EXISTS qm_inspection_plan_item (
    id                      BIGINT          NOT NULL COMMENT '主键，Snowflake ID',
    plan_id                 BIGINT          NOT NULL COMMENT '检验方案版本ID',
    inspection_item_id      BIGINT          NOT NULL COMMENT '检验项目主数据ID',
    item_code_snapshot      VARCHAR(64)     NOT NULL COMMENT '检验项目编码快照',
    item_name_snapshot      VARCHAR(150)    NOT NULL COMMENT '检验项目名称快照',
    data_type               VARCHAR(20)     NOT NULL COMMENT '结果数据类型：NUMERIC/TEXT/OPTION/BOOLEAN',
    judgement_type          VARCHAR(20)     NOT NULL COMMENT '判定方式：RANGE/EXACT/OPTIONS/TEXT/BOOLEAN/MANUAL',
    standard_text           VARCHAR(1000)   NULL COMMENT '检验标准/文字要求快照',
    target_value            DECIMAL(18,6)   NULL COMMENT '目标值',
    lower_limit             DECIMAL(18,6)   NULL COMMENT '下限',
    upper_limit             DECIMAL(18,6)   NULL COMMENT '上限',
    tolerance_minus         DECIMAL(18,6)   NULL COMMENT '负公差',
    tolerance_plus          DECIMAL(18,6)   NULL COMMENT '正公差',
    option_values_json      JSON            NULL COMMENT '选项值及合格选项配置',
    unit_code               VARCHAR(30)     NULL COMMENT '计量单位',
    inspection_method      VARCHAR(200)    NULL COMMENT '检验方法',
    instrument_required     TINYINT         NOT NULL DEFAULT 0 COMMENT '是否要求检验设备/量具',
    sampling_plan_id        BIGINT          NULL COMMENT '该项目使用的抽样方案版本ID；为空时使用任务默认全检策略',
    required_flag           TINYINT         NOT NULL DEFAULT 1 COMMENT '是否必检：1是0否',
    allow_na                TINYINT         NOT NULL DEFAULT 0 COMMENT '是否允许不适用NA',
    sort_no                 INT             NOT NULL DEFAULT 0 COMMENT '检验项目顺序',
    created_by              BIGINT          NULL COMMENT '创建人ID',
    created_at              DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_qm_plan_item (plan_id, inspection_item_id),
    KEY idx_qm_plan_item_sampling (sampling_plan_id),
    KEY idx_qm_plan_item_item (inspection_item_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='检验方案项目及标准';

-- 08. Time-interval patrol rule ---------------------------------------------
CREATE TABLE IF NOT EXISTS qm_patrol_rule (
    id                      BIGINT          NOT NULL COMMENT '主键，Snowflake ID',
    rule_code               VARCHAR(64)     NOT NULL COMMENT '巡检规则编码',
    rule_name               VARCHAR(150)    NOT NULL COMMENT '巡检规则名称',
    inspection_plan_id      BIGINT          NOT NULL COMMENT '关联IPQC/OPQC检验方案版本ID',
    interval_minutes        INT             NOT NULL COMMENT '巡检间隔分钟数，必须大于0',
    anchor_type             VARCHAR(20)     NOT NULL DEFAULT 'PRODUCTION_START' COMMENT '排程锚点：PRODUCTION_START/SHIFT_START/MANUAL_START',
    first_due_offset_min    INT             NOT NULL DEFAULT 0 COMMENT '首次巡检相对锚点偏移分钟数',
    grace_minutes           INT             NOT NULL DEFAULT 0 COMMENT '允许延迟分钟数',
    production_line_id      BIGINT          NULL COMMENT '生产线ID，逻辑关联生产模块',
    work_center_id          BIGINT          NULL COMMENT '工作中心ID',
    process_id              BIGINT          NULL COMMENT '工序ID',
    equipment_id            BIGINT          NULL COMMENT '设备ID',
    product_id              BIGINT          NULL COMMENT '产品物料ID',
    enabled                 TINYINT         NOT NULL DEFAULT 1 COMMENT '是否启用：1是0否',
    effective_from          DATETIME        NULL COMMENT '规则生效时间',
    effective_to            DATETIME        NULL COMMENT '规则失效时间',
    created_by              BIGINT          NULL COMMENT '创建人ID',
    created_at              DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_by              BIGINT          NULL COMMENT '更新人ID',
    updated_at              DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_qm_patrol_rule_code (rule_code),
    KEY idx_qm_patrol_rule_enabled (enabled, effective_from, effective_to),
    KEY idx_qm_patrol_rule_scope (production_line_id, work_center_id, process_id, equipment_id, product_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='生产定时巡检规则';

-- 09. Generated patrol schedule occurrences --------------------------------
CREATE TABLE IF NOT EXISTS qm_patrol_schedule (
    id                      BIGINT          NOT NULL COMMENT '主键，Snowflake ID',
    schedule_key            VARCHAR(160)    NOT NULL COMMENT '幂等排程键：规则+生产对象+计划时间',
    patrol_rule_id          BIGINT          NOT NULL COMMENT '巡检规则ID',
    production_order_id     BIGINT          NULL COMMENT '生产工单ID，逻辑关联生产模块',
    production_operation_id BIGINT          NULL COMMENT '生产工序任务ID',
    equipment_id            BIGINT          NULL COMMENT '设备ID',
    scheduled_at            DATETIME        NOT NULL COMMENT '计划巡检时间',
    due_at                  DATETIME        NOT NULL COMMENT '最迟完成时间',
    schedule_status         VARCHAR(20)     NOT NULL DEFAULT 'PENDING' COMMENT '状态：PENDING/GENERATED/COMPLETED/SKIPPED/OVERDUE',
    inspection_task_id      BIGINT          NULL COMMENT '生成的检验任务ID',
    generated_at            DATETIME        NULL COMMENT '任务生成时间',
    completed_at            DATETIME        NULL COMMENT '完成时间',
    skip_reason             VARCHAR(500)    NULL COMMENT '跳过原因',
    created_at              DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at              DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_qm_patrol_schedule_key (schedule_key),
    KEY idx_qm_patrol_schedule_due (schedule_status, due_at),
    KEY idx_qm_patrol_schedule_order (production_order_id, scheduled_at),
    KEY idx_qm_patrol_schedule_task (inspection_task_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='定时巡检排程实例';

-- 10. Inspection task -------------------------------------------------------
CREATE TABLE IF NOT EXISTS qm_inspection_task (
    id                      BIGINT          NOT NULL COMMENT '主键，Snowflake ID',
    task_no                 VARCHAR(64)     NOT NULL COMMENT '检验任务单号',
    inspection_type         VARCHAR(20)     NOT NULL COMMENT '检验类型：IQC/FAI/IPQC/OPQC/FQC/OQC',
    source_type             VARCHAR(40)     NOT NULL COMMENT '来源类型：PO_RECEIPT/MO/MO_OPERATION/SHIPMENT/MANUAL/PATROL',
    source_id               BIGINT          NULL COMMENT '来源业务主表ID',
    source_line_id          BIGINT          NULL COMMENT '来源业务明细ID',
    source_no_snapshot      VARCHAR(64)     NULL COMMENT '来源业务单号快照',
    company_id              BIGINT          NULL COMMENT '公司ID，逻辑关联组织档案',
    site_id                 BIGINT          NULL COMMENT '场所/工厂ID，逻辑关联场所档案',
    material_id             BIGINT          NULL COMMENT '物料/产品ID，逻辑关联物料档案',
    material_code_snapshot VARCHAR(64)     NULL COMMENT '物料编码快照',
    material_name_snapshot VARCHAR(200)    NULL COMMENT '物料名称快照',
    supplier_id             BIGINT          NULL COMMENT '供应商ID，逻辑关联供应商档案',
    production_order_id     BIGINT          NULL COMMENT '生产工单ID',
    production_operation_id BIGINT          NULL COMMENT '生产工序任务ID',
    equipment_id            BIGINT          NULL COMMENT '设备ID',
    warehouse_id            BIGINT          NULL COMMENT '仓库ID',
    location_id             BIGINT          NULL COMMENT '库位ID',
    batch_no                VARCHAR(100)    NULL COMMENT '物料/产品批次号',
    lot_qty                 DECIMAL(18,6)   NOT NULL DEFAULT 0 COMMENT '待检批量',
    inspection_plan_id      BIGINT          NOT NULL COMMENT '检验方案版本ID',
    patrol_schedule_id      BIGINT          NULL COMMENT '巡检排程实例ID',
    priority                VARCHAR(20)     NOT NULL DEFAULT 'NORMAL' COMMENT '优先级：LOW/NORMAL/HIGH/URGENT',
    task_status             VARCHAR(20)     NOT NULL DEFAULT 'PENDING' COMMENT '状态：PENDING/ASSIGNED/IN_PROGRESS/COMPLETED/CANCELLED',
    planned_at              DATETIME        NULL COMMENT '计划检验时间',
    due_at                  DATETIME        NULL COMMENT '要求完成时间',
    assigned_to             BIGINT          NULL COMMENT '主检验人ID',
    assigned_at             DATETIME        NULL COMMENT '分配时间',
    auto_hold_on_fail       TINYINT         NOT NULL DEFAULT 1 COMMENT '不合格是否自动冻结：1是0否；V1.0默认1',
    latest_order_id         BIGINT          NULL COMMENT '最近一次检验执行单ID',
    completed_at            DATETIME        NULL COMMENT '任务完成时间',
    cancel_reason           VARCHAR(500)    NULL COMMENT '取消原因',
    created_by              BIGINT          NULL COMMENT '创建人ID',
    created_at              DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_by              BIGINT          NULL COMMENT '更新人ID',
    updated_at              DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_qm_task_no (task_no),
    KEY idx_qm_task_status_due (task_status, due_at),
    KEY idx_qm_task_source (source_type, source_id, source_line_id),
    KEY idx_qm_task_batch (material_id, batch_no),
    KEY idx_qm_task_supplier (supplier_id, created_at),
    KEY idx_qm_task_production (production_order_id, production_operation_id),
    KEY idx_qm_task_plan (inspection_plan_id),
    KEY idx_qm_task_patrol (patrol_schedule_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='质量检验任务';

-- 11. Inspection task item snapshot -----------------------------------------
CREATE TABLE IF NOT EXISTS qm_inspection_task_item (
    id                      BIGINT          NOT NULL COMMENT '主键，Snowflake ID',
    task_id                 BIGINT          NOT NULL COMMENT '检验任务ID',
    plan_item_id            BIGINT          NULL COMMENT '来源检验方案项目ID',
    inspection_item_id      BIGINT          NOT NULL COMMENT '检验项目主数据ID',
    item_code_snapshot      VARCHAR(64)     NOT NULL COMMENT '项目编码快照',
    item_name_snapshot      VARCHAR(150)    NOT NULL COMMENT '项目名称快照',
    data_type               VARCHAR(20)     NOT NULL COMMENT '结果数据类型',
    judgement_type          VARCHAR(20)     NOT NULL COMMENT '判定方式',
    standard_text           VARCHAR(1000)   NULL COMMENT '检验标准快照',
    target_value            DECIMAL(18,6)   NULL COMMENT '目标值快照',
    lower_limit             DECIMAL(18,6)   NULL COMMENT '下限快照',
    upper_limit             DECIMAL(18,6)   NULL COMMENT '上限快照',
    tolerance_minus         DECIMAL(18,6)   NULL COMMENT '负公差快照',
    tolerance_plus          DECIMAL(18,6)   NULL COMMENT '正公差快照',
    option_values_json      JSON            NULL COMMENT '选项及合格选项快照',
    unit_code               VARCHAR(30)     NULL COMMENT '单位快照',
    inspection_method      VARCHAR(200)    NULL COMMENT '检验方法快照',
    sampling_plan_id        BIGINT          NULL COMMENT '抽样方案版本ID',
    sampling_rule_id        BIGINT          NULL COMMENT '匹配到的抽样规则ID',
    sampling_mode_snapshot  VARCHAR(20)     NOT NULL DEFAULT 'FULL' COMMENT '抽样模式快照：FULL/FIXED/PERCENT',
    sample_qty              INT             NOT NULL DEFAULT 0 COMMENT '本任务计算后的样本数',
    accept_qty              INT             NOT NULL DEFAULT 0 COMMENT '允收数Ac快照',
    reject_qty              INT             NOT NULL DEFAULT 1 COMMENT '拒收数Re快照',
    sampling_snapshot_json  JSON            NULL COMMENT '抽样规则完整快照',
    required_flag           TINYINT         NOT NULL DEFAULT 1 COMMENT '是否必检',
    allow_na                TINYINT         NOT NULL DEFAULT 0 COMMENT '是否允许NA',
    sort_no                 INT             NOT NULL DEFAULT 0 COMMENT '排序号',
    created_at              DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_qm_task_item (task_id, inspection_item_id),
    KEY idx_qm_task_item_sampling (sampling_plan_id, sampling_rule_id),
    KEY idx_qm_task_item_item (inspection_item_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='检验任务项目及标准/抽样快照';

-- 12. Inspection execution order; one task may have multiple attempts -------
CREATE TABLE IF NOT EXISTS qm_inspection_order (
    id                      BIGINT          NOT NULL COMMENT '主键，Snowflake ID',
    inspection_no           VARCHAR(64)     NOT NULL COMMENT '检验执行单号',
    task_id                 BIGINT          NOT NULL COMMENT '检验任务ID',
    attempt_no              INT             NOT NULL DEFAULT 1 COMMENT '执行次数/复检轮次',
    reinspection_of_order_id BIGINT         NULL COMMENT '被复检的上一次检验单ID',
    order_status            VARCHAR(20)     NOT NULL DEFAULT 'IN_PROGRESS' COMMENT '状态：IN_PROGRESS/SUBMITTED/CONFIRMED/CANCELLED',
    overall_result          VARCHAR(20)     NOT NULL DEFAULT 'PENDING' COMMENT '总判定：PENDING/PASS/FAIL/CONCESSION',
    inspected_qty           DECIMAL(18,6)   NOT NULL DEFAULT 0 COMMENT '实际检验数量',
    sampled_qty             INT             NOT NULL DEFAULT 0 COMMENT '实际抽样数量',
    pass_qty                DECIMAL(18,6)   NOT NULL DEFAULT 0 COMMENT '合格数量',
    fail_qty                DECIMAL(18,6)   NOT NULL DEFAULT 0 COMMENT '不合格数量',
    inspector_id            BIGINT          NOT NULL COMMENT '检验人ID',
    inspected_at            DATETIME        NULL COMMENT '检验执行时间',
    submitted_at            DATETIME        NULL COMMENT '提交时间',
    confirmed_by            BIGINT          NULL COMMENT '质量确认人ID',
    confirmed_at            DATETIME        NULL COMMENT '质量确认时间',
    conclusion              VARCHAR(1000)   NULL COMMENT '检验结论',
    reinspection_reason     VARCHAR(500)    NULL COMMENT '复检原因',
    created_at              DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at              DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_qm_inspection_no (inspection_no),
    UNIQUE KEY uk_qm_task_attempt (task_id, attempt_no),
    KEY idx_qm_order_task (task_id, order_status),
    KEY idx_qm_order_result (overall_result, confirmed_at),
    KEY idx_qm_order_inspector (inspector_id, inspected_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='检验执行单/复检轮次';

-- 13. Inspection results: one row per task item and sample sequence ---------
CREATE TABLE IF NOT EXISTS qm_inspection_result (
    id                      BIGINT          NOT NULL COMMENT '主键，Snowflake ID',
    inspection_order_id     BIGINT          NOT NULL COMMENT '检验执行单ID',
    task_item_id            BIGINT          NOT NULL COMMENT '检验任务项目快照ID',
    sample_no               INT             NOT NULL DEFAULT 1 COMMENT '样本序号',
    result_numeric          DECIMAL(18,6)   NULL COMMENT '数值型测量结果',
    result_text             VARCHAR(2000)   NULL COMMENT '文本型测量结果',
    result_option           VARCHAR(200)    NULL COMMENT '选择型结果代码/值',
    result_boolean          TINYINT         NULL COMMENT '布尔型结果：1是0否',
    judgement               VARCHAR(16)     NOT NULL COMMENT '单项判定：PASS/FAIL/NA/PENDING',
    measured_by             BIGINT          NOT NULL COMMENT '测量/检验人员ID',
    measured_at             DATETIME        NOT NULL COMMENT '测量时间',
    equipment_id            BIGINT          NULL COMMENT '检验设备/量具ID，逻辑关联设备模块',
    calibration_record_id   BIGINT          NULL COMMENT '校准记录ID，逻辑关联设备模块',
    remark                  VARCHAR(1000)   NULL COMMENT '结果备注',
    created_at              DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_qm_result_sample (inspection_order_id, task_item_id, sample_no),
    KEY idx_qm_result_task_item (task_item_id, judgement),
    KEY idx_qm_result_equipment (equipment_id, measured_at),
    KEY idx_qm_result_calibration (calibration_record_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='检验测量结果明细';

-- 14. Defects found during inspection ---------------------------------------
CREATE TABLE IF NOT EXISTS qm_inspection_defect (
    id                      BIGINT          NOT NULL COMMENT '主键，Snowflake ID',
    inspection_order_id     BIGINT          NOT NULL COMMENT '检验执行单ID',
    task_item_id            BIGINT          NOT NULL COMMENT '检验任务项目ID',
    inspection_result_id    BIGINT          NULL COMMENT '对应测量结果ID；汇总型缺陷可为空',
    defect_code_id          BIGINT          NOT NULL COMMENT '缺陷代码ID',
    defect_code_snapshot    VARCHAR(64)     NOT NULL COMMENT '缺陷代码快照',
    defect_name_snapshot    VARCHAR(150)    NOT NULL COMMENT '缺陷名称快照',
    defect_level            VARCHAR(20)     NOT NULL COMMENT '缺陷等级：CRITICAL/MAJOR/MINOR',
    defect_qty              DECIMAL(18,6)   NOT NULL DEFAULT 1 COMMENT '缺陷数量/发生次数',
    description             VARCHAR(1000)   NULL COMMENT '缺陷描述',
    created_by              BIGINT          NULL COMMENT '记录人ID',
    created_at              DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_qm_defect_order (inspection_order_id, defect_level),
    KEY idx_qm_defect_code (defect_code_id, created_at),
    KEY idx_qm_defect_result (inspection_result_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='检验发现的缺陷明细';

-- 15. Nonconformance report (NCR) -------------------------------------------
CREATE TABLE IF NOT EXISTS qm_nonconformance (
    id                      BIGINT          NOT NULL COMMENT '主键，Snowflake ID',
    ncr_no                  VARCHAR(64)     NOT NULL COMMENT '不合格单号',
    source_type             VARCHAR(20)     NOT NULL COMMENT '来源：IQC/FAI/IPQC/OPQC/FQC/OQC/CUSTOMER/MANUAL',
    source_task_id          BIGINT          NULL COMMENT '来源检验任务ID',
    source_order_id         BIGINT          NULL COMMENT '来源检验执行单ID',
    company_id              BIGINT          NULL COMMENT '公司ID',
    site_id                 BIGINT          NULL COMMENT '场所/工厂ID',
    material_id             BIGINT          NULL COMMENT '物料/产品ID',
    material_code_snapshot VARCHAR(64)     NULL COMMENT '物料编码快照',
    material_name_snapshot VARCHAR(200)    NULL COMMENT '物料名称快照',
    supplier_id             BIGINT          NULL COMMENT '供应商ID',
    production_order_id     BIGINT          NULL COMMENT '生产工单ID',
    batch_no                VARCHAR(100)    NULL COMMENT '不合格批次号',
    affected_qty            DECIMAL(18,6)   NOT NULL DEFAULT 0 COMMENT '受影响数量',
    defect_qty              DECIMAL(18,6)   NOT NULL DEFAULT 0 COMMENT '不合格数量',
    defect_level            VARCHAR(20)     NOT NULL DEFAULT 'MAJOR' COMMENT '最高缺陷等级',
    defect_description      VARCHAR(2000)   NOT NULL COMMENT '不合格描述',
    root_cause_category     VARCHAR(50)     NULL COMMENT '初步原因分类',
    responsible_type        VARCHAR(30)     NULL COMMENT '责任方：SUPPLIER/PRODUCTION/ENGINEERING/WAREHOUSE/OTHER',
    responsible_id          BIGINT          NULL COMMENT '责任部门/责任对象ID',
    hold_required           TINYINT         NOT NULL DEFAULT 1 COMMENT '是否需要冻结；V1.0质量异常默认1',
    ncr_status              VARCHAR(20)     NOT NULL DEFAULT 'OPEN' COMMENT '状态：OPEN/REVIEWING/PROCESSING/VERIFYING/CLOSED/CANCELLED',
    reported_by             BIGINT          NOT NULL COMMENT '报告人ID',
    reported_at             DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '报告时间',
    closed_by               BIGINT          NULL COMMENT '关闭人ID',
    closed_at               DATETIME        NULL COMMENT '关闭时间',
    created_at              DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at              DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_qm_ncr_no (ncr_no),
    KEY idx_qm_ncr_status (ncr_status, reported_at),
    KEY idx_qm_ncr_source (source_type, source_order_id),
    KEY idx_qm_ncr_batch (material_id, batch_no),
    KEY idx_qm_ncr_supplier (supplier_id, reported_at),
    KEY idx_qm_ncr_production (production_order_id, reported_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='不合格品报告/NCR';

-- 16. NCR disposition decisions; supports split quantities -----------------
CREATE TABLE IF NOT EXISTS qm_nonconformance_disposition (
    id                      BIGINT          NOT NULL COMMENT '主键，Snowflake ID',
    ncr_id                  BIGINT          NOT NULL COMMENT '不合格单ID',
    disposition_type        VARCHAR(20)     NOT NULL COMMENT '处理方式：RETURN/REWORK/REPAIR/SCRAP/USE_AS_IS/SORTING',
    disposition_qty         DECIMAL(18,6)   NOT NULL COMMENT '本处理方案涉及数量',
    decision_reason         VARCHAR(1000)   NULL COMMENT '处理理由',
    decision_status         VARCHAR(20)     NOT NULL DEFAULT 'PENDING' COMMENT '状态：PENDING/APPROVED/REJECTED/EXECUTING/COMPLETED/CANCELLED',
    requested_by            BIGINT          NOT NULL COMMENT '申请人ID',
    requested_at            DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '申请时间',
    approved_by             BIGINT          NULL COMMENT '质量授权审批人ID',
    approved_at             DATETIME        NULL COMMENT '审批时间',
    approval_remark         VARCHAR(1000)   NULL COMMENT '审批意见',
    created_at              DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at              DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_qm_disposition_ncr (ncr_id, decision_status),
    KEY idx_qm_disposition_type (disposition_type, decision_status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='不合格评审及处置决定';

-- 17. Disposition execution actions ----------------------------------------
CREATE TABLE IF NOT EXISTS qm_nonconformance_action (
    id                      BIGINT          NOT NULL COMMENT '主键，Snowflake ID',
    disposition_id          BIGINT          NOT NULL COMMENT '处置决定ID',
    action_no               VARCHAR(64)     NOT NULL COMMENT '处置执行记录号',
    action_status           VARCHAR(20)     NOT NULL DEFAULT 'PENDING' COMMENT '状态：PENDING/IN_PROGRESS/WAIT_VERIFY/COMPLETED/FAILED/CANCELLED',
    handled_qty             DECIMAL(18,6)   NOT NULL DEFAULT 0 COMMENT '已处理数量',
    good_qty                DECIMAL(18,6)   NOT NULL DEFAULT 0 COMMENT '处理后合格数量',
    bad_qty                 DECIMAL(18,6)   NOT NULL DEFAULT 0 COMMENT '处理后仍不合格数量',
    related_rework_order_id BIGINT          NULL COMMENT '关联返工工单ID',
    related_return_doc_id   BIGINT          NULL COMMENT '关联采购退货单ID',
    related_scrap_doc_id    BIGINT          NULL COMMENT '关联报废单ID',
    verification_order_id   BIGINT          NULL COMMENT '复检检验单ID',
    action_result           VARCHAR(1000)   NULL COMMENT '执行结果说明',
    handled_by              BIGINT          NULL COMMENT '处理人ID',
    handled_at              DATETIME        NULL COMMENT '处理完成时间',
    created_at              DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at              DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_qm_ncr_action_no (action_no),
    KEY idx_qm_ncr_action_disposition (disposition_id, action_status),
    KEY idx_qm_ncr_action_verify (verification_order_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='不合格处置执行记录';

-- 18. Quality hold records; quality authorization required for release ------
CREATE TABLE IF NOT EXISTS qm_quality_hold (
    id                      BIGINT          NOT NULL COMMENT '主键，Snowflake ID',
    hold_no                 VARCHAR(64)     NOT NULL COMMENT '质量冻结单号',
    ncr_id                  BIGINT          NOT NULL COMMENT '来源不合格单ID',
    hold_scope              VARCHAR(20)     NOT NULL DEFAULT 'LOT' COMMENT '冻结范围：LOT/DEFECT_QTY/SELECTED_QTY',
    inventory_ref_type      VARCHAR(30)     NOT NULL COMMENT '库存对象类型：RECEIPT_LINE/INVENTORY_LOT/WIP_LOT/FINISHED_LOT/OTHER',
    inventory_ref_id        BIGINT          NULL COMMENT '库存批次/收货明细/在制批次等业务记录ID',
    material_id             BIGINT          NULL COMMENT '物料/产品ID',
    batch_no                VARCHAR(100)    NULL COMMENT '批次号',
    warehouse_id            BIGINT          NULL COMMENT '仓库ID',
    location_id             BIGINT          NULL COMMENT '库位ID',
    hold_qty                DECIMAL(18,6)   NOT NULL COMMENT '冻结数量',
    released_qty            DECIMAL(18,6)   NOT NULL DEFAULT 0 COMMENT '已授权释放数量',
    hold_status             VARCHAR(20)     NOT NULL DEFAULT 'HELD' COMMENT '状态：HELD/PARTIAL_RELEASE/RELEASED/CANCELLED',
    hold_reason             VARCHAR(1000)   NOT NULL COMMENT '冻结原因',
    held_by                 BIGINT          NOT NULL COMMENT '冻结发起人ID/系统账号ID',
    held_at                 DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '冻结时间',
    last_release_by         BIGINT          NULL COMMENT '最近释放授权人ID',
    last_release_at         DATETIME        NULL COMMENT '最近释放时间',
    created_at              DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at              DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_qm_hold_no (hold_no),
    KEY idx_qm_hold_ncr (ncr_id, hold_status),
    KEY idx_qm_hold_inventory (inventory_ref_type, inventory_ref_id, hold_status),
    KEY idx_qm_hold_batch (material_id, batch_no, hold_status),
    KEY idx_qm_hold_warehouse (warehouse_id, location_id, hold_status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='质量冻结控制记录';

-- 19. Quality hold event audit; RELEASE requires quality authorization ------
CREATE TABLE IF NOT EXISTS qm_quality_hold_event (
    id                      BIGINT          NOT NULL COMMENT '主键，Snowflake ID',
    hold_id                 BIGINT          NOT NULL COMMENT '质量冻结记录ID',
    event_no                VARCHAR(64)     NOT NULL COMMENT '冻结事件编号/幂等键',
    event_type              VARCHAR(20)     NOT NULL COMMENT '事件类型：HOLD/RELEASE/ADJUST/CANCEL',
    event_qty               DECIMAL(18,6)   NOT NULL COMMENT '本次变更数量',
    before_held_qty         DECIMAL(18,6)   NOT NULL COMMENT '变更前冻结数量',
    after_held_qty          DECIMAL(18,6)   NOT NULL COMMENT '变更后冻结数量',
    reason                  VARCHAR(1000)   NOT NULL COMMENT '变更原因',
    operator_id             BIGINT          NOT NULL COMMENT '操作人ID',
    authorized_by           BIGINT          NULL COMMENT '质量授权人ID；RELEASE必须有值',
    authorized_at           DATETIME        NULL COMMENT '授权时间',
    source_event_key        VARCHAR(128)    NULL COMMENT '来源系统事件幂等键',
    created_at              DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_qm_hold_event_no (event_no),
    KEY idx_qm_hold_event_hold (hold_id, created_at),
    KEY idx_qm_hold_event_auth (authorized_by, authorized_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='质量冻结/释放审计事件';

-- 20. CAPA header -----------------------------------------------------------
CREATE TABLE IF NOT EXISTS qm_capa (
    id                      BIGINT          NOT NULL COMMENT '主键，Snowflake ID',
    capa_no                 VARCHAR(64)     NOT NULL COMMENT 'CAPA编号',
    capa_type               VARCHAR(20)     NOT NULL COMMENT '类型：CORRECTIVE/PREVENTIVE/BOTH',
    source_type             VARCHAR(30)     NOT NULL COMMENT '来源：NCR/SUPPLIER/PROCESS/CUSTOMER/AUDIT/MANUAL',
    source_id               BIGINT          NULL COMMENT '来源业务ID，例如NCR ID',
    ncr_id                  BIGINT          NULL COMMENT '关联不合格单ID',
    title                   VARCHAR(200)    NOT NULL COMMENT '问题标题',
    problem_description     TEXT            NOT NULL COMMENT '问题描述',
    root_cause_method       VARCHAR(30)     NULL COMMENT '原因分析方法：5WHY/FISHBONE/OTHER',
    root_cause_description  TEXT            NULL COMMENT '根本原因分析',
    responsible_dept_id     BIGINT          NULL COMMENT '责任部门ID',
    owner_id                BIGINT          NOT NULL COMMENT '改善负责人ID',
    priority                VARCHAR(20)     NOT NULL DEFAULT 'NORMAL' COMMENT '优先级：LOW/NORMAL/HIGH/URGENT',
    capa_status             VARCHAR(20)     NOT NULL DEFAULT 'OPEN' COMMENT '状态：OPEN/ANALYZING/ACTION/VERIFYING/CLOSED/CANCELLED',
    target_date             DATE            NULL COMMENT '要求完成日期',
    closed_at               DATETIME        NULL COMMENT '关闭时间',
    closed_by               BIGINT          NULL COMMENT '关闭人ID',
    created_by              BIGINT          NOT NULL COMMENT '创建人ID',
    created_at              DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_by              BIGINT          NULL COMMENT '更新人ID',
    updated_at              DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_qm_capa_no (capa_no),
    KEY idx_qm_capa_status_date (capa_status, target_date),
    KEY idx_qm_capa_source (source_type, source_id),
    KEY idx_qm_capa_ncr (ncr_id),
    KEY idx_qm_capa_owner (owner_id, capa_status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='纠正和预防措施CAPA主表';

-- 21. CAPA actions ----------------------------------------------------------
CREATE TABLE IF NOT EXISTS qm_capa_action (
    id                      BIGINT          NOT NULL COMMENT '主键，Snowflake ID',
    capa_id                 BIGINT          NOT NULL COMMENT 'CAPA主表ID',
    action_type             VARCHAR(20)     NOT NULL COMMENT '措施类型：CONTAINMENT/CORRECTIVE/PREVENTIVE',
    action_description      TEXT            NOT NULL COMMENT '措施内容',
    owner_id                BIGINT          NOT NULL COMMENT '措施负责人ID',
    planned_date            DATE            NULL COMMENT '计划完成日期',
    actual_completed_at     DATETIME        NULL COMMENT '实际完成时间',
    action_status           VARCHAR(20)     NOT NULL DEFAULT 'PENDING' COMMENT '状态：PENDING/IN_PROGRESS/COMPLETED/OVERDUE/CANCELLED',
    completion_evidence     TEXT            NULL COMMENT '完成证据说明',
    created_by              BIGINT          NULL COMMENT '创建人ID',
    created_at              DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at              DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_qm_capa_action (capa_id, action_status),
    KEY idx_qm_capa_action_owner (owner_id, planned_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='CAPA纠正预防措施明细';

-- 22. CAPA effectiveness verification --------------------------------------
CREATE TABLE IF NOT EXISTS qm_capa_verification (
    id                      BIGINT          NOT NULL COMMENT '主键，Snowflake ID',
    capa_id                 BIGINT          NOT NULL COMMENT 'CAPA主表ID',
    verification_no         VARCHAR(64)     NOT NULL COMMENT '验证记录编号',
    verification_method     VARCHAR(200)    NOT NULL COMMENT '验证方法',
    verification_criteria   VARCHAR(1000)   NOT NULL COMMENT '验证通过标准',
    verification_result     VARCHAR(20)     NOT NULL COMMENT '结果：PASS/FAIL/PENDING',
    verification_comment   TEXT            NULL COMMENT '验证说明',
    verified_by             BIGINT          NOT NULL COMMENT '验证人ID',
    verified_at             DATETIME        NOT NULL COMMENT '验证时间',
    next_review_date        DATE            NULL COMMENT '后续复查日期',
    created_at              DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_qm_capa_verify_no (verification_no),
    KEY idx_qm_capa_verify (capa_id, verified_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='CAPA效果验证记录';

-- 23. Cross-business quality trace links ------------------------------------
CREATE TABLE IF NOT EXISTS qm_quality_trace_link (
    id                      BIGINT          NOT NULL COMMENT '主键，Snowflake ID',
    link_type               VARCHAR(30)     NOT NULL COMMENT '关系类型：SOURCE/CONSUME/PRODUCE/SHIP/RETURN/REWORK/RELATED',
    from_business_type      VARCHAR(40)     NOT NULL COMMENT '起点业务类型',
    from_business_id        BIGINT          NOT NULL COMMENT '起点业务ID',
    to_business_type        VARCHAR(40)     NOT NULL COMMENT '终点业务类型',
    to_business_id          BIGINT          NOT NULL COMMENT '终点业务ID',
    material_id             BIGINT          NULL COMMENT '物料/产品ID',
    batch_no                VARCHAR(100)    NULL COMMENT '批次号',
    relation_qty            DECIMAL(18,6)   NULL COMMENT '关联数量',
    created_at              DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_qm_trace_link (link_type, from_business_type, from_business_id, to_business_type, to_business_id),
    KEY idx_qm_trace_from (from_business_type, from_business_id),
    KEY idx_qm_trace_to (to_business_type, to_business_id),
    KEY idx_qm_trace_batch (material_id, batch_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='质量跨业务批次追溯关系';

-- 24. Generic business status audit -----------------------------------------
CREATE TABLE IF NOT EXISTS qm_status_log (
    id                      BIGINT          NOT NULL COMMENT '主键，Snowflake ID',
    business_type           VARCHAR(40)     NOT NULL COMMENT '业务类型：TASK/INSPECTION_ORDER/NCR/HOLD/CAPA等',
    business_id             BIGINT          NOT NULL COMMENT '业务记录ID',
    from_status             VARCHAR(30)     NULL COMMENT '原状态',
    to_status               VARCHAR(30)     NOT NULL COMMENT '新状态',
    change_reason           VARCHAR(1000)   NULL COMMENT '状态变更原因',
    operator_id             BIGINT          NOT NULL COMMENT '操作人ID/系统账号ID',
    operated_at             DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '操作时间',
    request_id              VARCHAR(64)     NULL COMMENT '请求追踪ID',
    PRIMARY KEY (id),
    KEY idx_qm_status_log_biz (business_type, business_id, operated_at),
    KEY idx_qm_status_log_operator (operator_id, operated_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='质量业务状态变更审计日志';

-- 25. Transactional integration outbox -------------------------------------
CREATE TABLE IF NOT EXISTS qm_integration_outbox (
    id                      BIGINT          NOT NULL COMMENT '主键，Snowflake ID',
    event_key               VARCHAR(128)    NOT NULL COMMENT '全局事件幂等键',
    event_type              VARCHAR(60)     NOT NULL COMMENT '事件类型：QUALITY_HOLD/QUALITY_RELEASE/INSPECTION_RESULT等',
    aggregate_type          VARCHAR(40)     NOT NULL COMMENT '聚合业务类型',
    aggregate_id            BIGINT          NOT NULL COMMENT '聚合业务ID',
    target_system           VARCHAR(40)     NOT NULL DEFAULT 'ERP' COMMENT '目标系统/模块',
    payload_json            JSON            NOT NULL COMMENT '事件内容JSON，ID必须按字符串序列化',
    publish_status          VARCHAR(20)     NOT NULL DEFAULT 'PENDING' COMMENT '状态：PENDING/PROCESSING/SUCCESS/FAILED',
    retry_count             INT             NOT NULL DEFAULT 0 COMMENT '重试次数',
    next_retry_at           DATETIME        NULL COMMENT '下次重试时间',
    published_at            DATETIME        NULL COMMENT '成功发布时间',
    last_error              VARCHAR(2000)   NULL COMMENT '最近一次失败信息',
    created_at              DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at              DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_qm_outbox_event_key (event_key),
    KEY idx_qm_outbox_dispatch (publish_status, next_retry_at, created_at),
    KEY idx_qm_outbox_aggregate (aggregate_type, aggregate_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='QMS与ERP跨模块事务事件发件箱';

-- 26. File-center attachment references ------------------------------------
CREATE TABLE IF NOT EXISTS qm_attachment (
    id                      BIGINT          NOT NULL COMMENT '主键，Snowflake ID',
    owner_type              VARCHAR(40)     NOT NULL COMMENT '所属业务类型：INSPECTION_ORDER/NCR/CAPA/HOLD等',
    owner_id                BIGINT          NOT NULL COMMENT '所属业务ID',
    file_id                 BIGINT          NOT NULL COMMENT '文件中心文件ID，逻辑关联文件中心',
    file_name_snapshot      VARCHAR(255)    NOT NULL COMMENT '文件名称快照',
    file_extension          VARCHAR(20)     NULL COMMENT '文件扩展名',
    file_size               BIGINT          NULL COMMENT '文件大小（字节）',
    attachment_category     VARCHAR(30)     NULL COMMENT '附件分类：PHOTO/REPORT/VIDEO/OTHER',
    uploaded_by             BIGINT          NOT NULL COMMENT '上传人ID',
    uploaded_at             DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '上传时间',
    PRIMARY KEY (id),
    KEY idx_qm_attachment_owner (owner_type, owner_id),
    KEY idx_qm_attachment_file (file_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='QMS附件与文件中心关联';

-- ============================================================================
-- End of QMS V1.0 schema. Dictionary and relationship definitions are supplied
-- in the companion workbook. Validate table/field references against your
-- actual ERP schema before running in a production database.
-- ============================================================================
