-- ============================================================
-- GAD-08 车辆管理 批次3C：成本 / 安全 / 业务历史 9 张新表 DDL
--   来源：deploy/gad/02-DDL/原文/批次09-GAD-08车辆管理.sql（原文逐字拷贝）
--   19. gad_vehicle_maintenance        车辆维修保养单
--   20. gad_vehicle_maintenance_line   维修保养项目明细
--   21. gad_vehicle_expense            车辆费用登记
--   22. gad_vehicle_expense_sync_log   车辆费用归集交接记录
--   23. gad_vehicle_violation          车辆违章记录
--   24. gad_vehicle_accident           车辆事故记录
--   25. gad_vehicle_exception          车辆异常及故障登记
--   26. gad_forklift_operation_record  叉车操作运行记录
--   27. gad_vehicle_business_history   车辆业务历史及审计快照
--
-- 幂等：均使用 CREATE TABLE IF NOT EXISTS，可重复执行。
-- 回滚（仅回滚本批 9 张表）：
--   DROP TABLE IF EXISTS gad_vehicle_business_history;
--   DROP TABLE IF EXISTS gad_forklift_operation_record;
--   DROP TABLE IF EXISTS gad_vehicle_exception;
--   DROP TABLE IF EXISTS gad_vehicle_accident;
--   DROP TABLE IF EXISTS gad_vehicle_violation;
--   DROP TABLE IF EXISTS gad_vehicle_expense_sync_log;
--   DROP TABLE IF EXISTS gad_vehicle_expense;
--   DROP TABLE IF EXISTS gad_vehicle_maintenance_line;
--   DROP TABLE IF EXISTS gad_vehicle_maintenance;
-- ============================================================

SET NAMES utf8mb4;

-- ---------------------------------------------------------
-- 19. 车辆维修保养单
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_vehicle_maintenance (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    site_id             BIGINT       NOT NULL COMMENT '工厂/站点ID',
    maintenance_no      VARCHAR(64)  NOT NULL COMMENT '维修保养单号',
    vehicle_id          BIGINT       NOT NULL COMMENT '车辆ID',
    maintenance_type    VARCHAR(24)  NOT NULL COMMENT 'REPAIR/PREVENTIVE/EMERGENCY/OVERHAUL/OTHER',
    maintenance_source  VARCHAR(24)  NOT NULL DEFAULT 'MANUAL' COMMENT 'MANUAL/CHECK/FAULT/PLAN',
    source_record_id    BIGINT       DEFAULT NULL COMMENT '来源检查或异常记录ID',
    maintenance_title   VARCHAR(128) NOT NULL COMMENT '维修保养主题',
    problem_description VARCHAR(2000) DEFAULT NULL COMMENT '故障/维护说明',
    maintenance_vendor_id BIGINT     DEFAULT NULL COMMENT '供应商模块供应商ID',
    maintenance_vendor_name VARCHAR(128) DEFAULT NULL COMMENT '维修服务商快照',
    planned_start_at    DATETIME     DEFAULT NULL COMMENT '计划开始时间',
    actual_start_at     DATETIME     DEFAULT NULL COMMENT '实际开始时间',
    actual_end_at       DATETIME     DEFAULT NULL COMMENT '实际完成时间',
    mileage_reading     DECIMAL(18,2) DEFAULT NULL COMMENT '维修时里程',
    operating_hours     DECIMAL(18,2) DEFAULT NULL COMMENT '维修时运行小时',
    maintenance_amount  DECIMAL(18,2) DEFAULT NULL COMMENT '维修保养金额',
    currency_code       VARCHAR(8)   DEFAULT NULL COMMENT '币种',
    maintenance_status  VARCHAR(24)  NOT NULL DEFAULT 'REGISTERED'
                                    COMMENT 'REGISTERED/CONFIRMED/IN_PROGRESS/WAITING_ACCEPTANCE/COMPLETED/CANCELLED',
    vehicle_unavailable TINYINT      NOT NULL DEFAULT 1 COMMENT '维修期间是否停用车辆',
    accepted_by         BIGINT       DEFAULT NULL COMMENT '验收人',
    accepted_at         DATETIME     DEFAULT NULL COMMENT '验收时间',
    remark              VARCHAR(2000) DEFAULT NULL,
    created_by          BIGINT       NOT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_vehicle_maintenance_no (company_id, maintenance_no),
    KEY idx_gad_vehicle_maintenance_vehicle (vehicle_id, maintenance_status),
    KEY idx_gad_vehicle_maintenance_date (company_id, site_id, planned_start_at),
    KEY idx_gad_vehicle_maintenance_source (maintenance_source, source_record_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD车辆维修保养单';
-- ---------------------------------------------------------
-- 20. 维修保养项目明细
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_vehicle_maintenance_line (
    id                  BIGINT       NOT NULL COMMENT '主键',
    maintenance_id      BIGINT       NOT NULL COMMENT '维修保养单ID',
    line_no             INT          NOT NULL COMMENT '行号',
    item_type           VARCHAR(24)  NOT NULL COMMENT 'REPAIR/PART/LABOR/INSPECTION/OTHER',
    item_name           VARCHAR(128) NOT NULL COMMENT '项目名称',
    item_description    VARCHAR(1000) DEFAULT NULL COMMENT '项目说明',
    quantity            DECIMAL(18,4) NOT NULL DEFAULT 1 COMMENT '数量',
    unit_code           VARCHAR(16)  DEFAULT NULL COMMENT '单位',
    unit_price          DECIMAL(18,4) DEFAULT NULL COMMENT '单价',
    line_amount         DECIMAL(18,2) DEFAULT NULL COMMENT '金额',
    result_description  VARCHAR(1000) DEFAULT NULL COMMENT '处理结果',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_vehicle_maintenance_line (maintenance_id, line_no),
    KEY idx_gad_vehicle_maintenance_line_type (maintenance_id, item_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD车辆维修保养项目明细';
-- ---------------------------------------------------------
-- 21. 车辆费用登记
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_vehicle_expense (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    site_id             BIGINT       NOT NULL COMMENT '工厂/站点ID',
    expense_no          VARCHAR(64)  NOT NULL COMMENT '车辆费用编号',
    vehicle_id          BIGINT       NOT NULL COMMENT '车辆ID',
    trip_id             BIGINT       DEFAULT NULL COMMENT '关联行程ID',
    expense_type        VARCHAR(32)  NOT NULL COMMENT 'FUEL/CHARGING/REPAIR/INSURANCE/INSPECTION/TOLL/PARKING/RENTAL/VIOLATION/OTHER',
    expense_date        DATE         NOT NULL COMMENT '费用发生日期',
    expense_description VARCHAR(1000) NOT NULL COMMENT '费用说明',
    supplier_id         BIGINT       DEFAULT NULL COMMENT '供应商模块供应商ID',
    source_type         VARCHAR(32)  DEFAULT NULL COMMENT 'ENERGY/MAINTENANCE/INSURANCE/INSPECTION/MANUAL/OTHER',
    source_id           BIGINT       DEFAULT NULL COMMENT '来源业务ID',
    amount              DECIMAL(18,2) NOT NULL COMMENT '费用金额',
    tax_amount          DECIMAL(18,2) DEFAULT NULL COMMENT '税额',
    currency_code       VARCHAR(8)   NOT NULL COMMENT '币种',
    cost_department_id  BIGINT       DEFAULT NULL COMMENT '费用承担部门',
    status              VARCHAR(20)  NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT/CONFIRMED/CANCELLED',
    gad10_collect_status VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/SYNCED/FAILED/REVERSED',
    gad10_expense_id    BIGINT       DEFAULT NULL COMMENT 'GAD-10费用记录ID',
    confirmed_by        BIGINT       DEFAULT NULL COMMENT '确认人',
    confirmed_at        DATETIME     DEFAULT NULL COMMENT '确认时间',
    remark              VARCHAR(1000) DEFAULT NULL,
    created_by          BIGINT       NOT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_vehicle_expense_no (company_id, expense_no),
    KEY idx_gad_vehicle_expense_vehicle (vehicle_id, expense_date),
    KEY idx_gad_vehicle_expense_type (company_id, expense_type, expense_date),
    KEY idx_gad_vehicle_expense_collect (company_id, gad10_collect_status, expense_date),
    KEY idx_gad_vehicle_expense_source (source_type, source_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD车辆费用登记';
-- ---------------------------------------------------------
-- 22. 车辆费用归集交接记录
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_vehicle_expense_sync_log (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    source_type         VARCHAR(32)  NOT NULL COMMENT 'VEHICLE_EXPENSE/OTHER',
    source_id           BIGINT       NOT NULL COMMENT '来源费用记录ID',
    sync_key            VARCHAR(128) NOT NULL COMMENT '归集幂等键',
    target_module       VARCHAR(32)  NOT NULL DEFAULT 'GAD-10',
    target_record_id    BIGINT       DEFAULT NULL COMMENT 'GAD-10目标费用记录ID',
    payload_snapshot    JSON         NOT NULL COMMENT '归集数据快照',
    sync_status         VARCHAR(20)  NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/SUCCESS/FAILED/REVERSED',
    attempt_count       INT          NOT NULL DEFAULT 0,
    last_attempt_at     DATETIME     DEFAULT NULL,
    result_message      VARCHAR(2000) DEFAULT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_vehicle_expense_sync (company_id, sync_key),
    KEY idx_gad_vehicle_expense_sync_source (source_type, source_id),
    KEY idx_gad_vehicle_expense_sync_status (company_id, sync_status, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD车辆费用归集交接记录';
-- ---------------------------------------------------------
-- 23. 车辆违章记录
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_vehicle_violation (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    site_id             BIGINT       NOT NULL COMMENT '工厂/站点ID',
    violation_no        VARCHAR(64)  NOT NULL COMMENT '违章记录编号',
    vehicle_id          BIGINT       NOT NULL COMMENT '车辆ID',
    driver_id           BIGINT       DEFAULT NULL COMMENT '驾驶员/操作人员ID',
    trip_id             BIGINT       DEFAULT NULL COMMENT '关联行程ID',
    violation_at        DATETIME     NOT NULL COMMENT '违章发生时间',
    violation_location  VARCHAR(500) DEFAULT NULL COMMENT '违章地点',
    violation_type      VARCHAR(64)  NOT NULL COMMENT '违章类型',
    violation_description VARCHAR(2000) DEFAULT NULL COMMENT '违章说明',
    penalty_amount      DECIMAL(18,2) DEFAULT NULL COMMENT '罚款金额',
    currency_code       VARCHAR(8)   DEFAULT NULL COMMENT '币种',
    penalty_points      INT          DEFAULT NULL COMMENT '扣分',
    responsibility_type VARCHAR(24)  DEFAULT NULL COMMENT 'DRIVER/COMPANY/SHARED/UNKNOWN',
    handling_status     VARCHAR(24)  NOT NULL DEFAULT 'UNPROCESSED'
                                    COMMENT 'UNPROCESSED/PROCESSING/COMPLETED/DISPUTED/CANCELLED',
    handled_by          BIGINT       DEFAULT NULL COMMENT '处理人',
    handled_at          DATETIME     DEFAULT NULL COMMENT '处理时间',
    expense_id          BIGINT       DEFAULT NULL COMMENT '关联车辆费用ID',
    file_relation_id    BIGINT       DEFAULT NULL COMMENT '违章凭证附件关系ID',
    remark              VARCHAR(1000) DEFAULT NULL,
    created_by          BIGINT       NOT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_vehicle_violation_no (company_id, violation_no),
    KEY idx_gad_vehicle_violation_vehicle (vehicle_id, violation_at),
    KEY idx_gad_vehicle_violation_driver (driver_id, violation_at),
    KEY idx_gad_vehicle_violation_status (company_id, handling_status, violation_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD车辆违章记录';
-- ---------------------------------------------------------
-- 24. 车辆事故记录
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_vehicle_accident (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    site_id             BIGINT       NOT NULL COMMENT '工厂/站点ID',
    accident_no         VARCHAR(64)  NOT NULL COMMENT '事故编号',
    vehicle_id          BIGINT       NOT NULL COMMENT '车辆ID',
    driver_id           BIGINT       DEFAULT NULL COMMENT '驾驶员/操作人员ID',
    trip_id             BIGINT       DEFAULT NULL COMMENT '关联行程ID',
    accident_at         DATETIME     NOT NULL COMMENT '事故发生时间',
    accident_location   VARCHAR(500) DEFAULT NULL COMMENT '事故地点',
    accident_type       VARCHAR(32)  NOT NULL COMMENT 'COLLISION/PROPERTY_DAMAGE/INJURY/OTHER',
    severity_level      VARCHAR(20)  NOT NULL DEFAULT 'MINOR' COMMENT 'MINOR/MODERATE/MAJOR/CRITICAL',
    accident_description VARCHAR(3000) NOT NULL COMMENT '事故经过及说明',
    injury_description  VARCHAR(2000) DEFAULT NULL COMMENT '人员伤害情况',
    property_loss_amount DECIMAL(18,2) DEFAULT NULL COMMENT '财产损失估算金额',
    currency_code       VARCHAR(8)   DEFAULT NULL COMMENT '币种',
    responsibility_type VARCHAR(24)  DEFAULT NULL COMMENT 'DRIVER/COMPANY/SHARED/THIRD_PARTY/UNKNOWN',
    handling_status     VARCHAR(24)  NOT NULL DEFAULT 'REPORTED'
                                    COMMENT 'REPORTED/INVESTIGATING/PROCESSING/RESOLVED/CLOSED',
    investigation_result VARCHAR(3000) DEFAULT NULL COMMENT '调查结论',
    corrective_action   VARCHAR(2000) DEFAULT NULL COMMENT '整改措施',
    handled_by          BIGINT       DEFAULT NULL COMMENT '处理责任人',
    closed_at           DATETIME     DEFAULT NULL COMMENT '结案时间',
    file_relation_id    BIGINT       DEFAULT NULL COMMENT '事故资料附件关系ID',
    remark              VARCHAR(1000) DEFAULT NULL,
    reported_by         BIGINT       NOT NULL COMMENT '报告人',
    reported_at         DATETIME     NOT NULL COMMENT '报告时间',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_vehicle_accident_no (company_id, accident_no),
    KEY idx_gad_vehicle_accident_vehicle (vehicle_id, accident_at),
    KEY idx_gad_vehicle_accident_driver (driver_id, accident_at),
    KEY idx_gad_vehicle_accident_status (company_id, handling_status, accident_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD车辆事故记录';
-- ---------------------------------------------------------
-- 25. 车辆异常及故障登记
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_vehicle_exception (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    site_id             BIGINT       NOT NULL COMMENT '工厂/站点ID',
    exception_no        VARCHAR(64)  NOT NULL COMMENT '异常编号',
    vehicle_id          BIGINT       NOT NULL COMMENT '车辆ID',
    trip_id             BIGINT       DEFAULT NULL COMMENT '关联行程ID',
    check_record_id     BIGINT       DEFAULT NULL COMMENT '关联检查记录ID',
    exception_type      VARCHAR(32)  NOT NULL COMMENT 'FAULT/DAMAGE/SAFETY/OPERATION/OTHER',
    severity_level      VARCHAR(20)  NOT NULL DEFAULT 'NORMAL' COMMENT 'LOW/NORMAL/HIGH/CRITICAL',
    exception_at        DATETIME     NOT NULL COMMENT '发生时间',
    exception_description VARCHAR(2000) NOT NULL COMMENT '异常描述',
    stop_vehicle        TINYINT      NOT NULL DEFAULT 0 COMMENT '是否要求停用车辆',
    handling_status     VARCHAR(24)  NOT NULL DEFAULT 'OPEN' COMMENT 'OPEN/PROCESSING/RESOLVED/CLOSED',
    maintenance_id      BIGINT       DEFAULT NULL COMMENT '关联维修保养单ID',
    responsible_id      BIGINT       DEFAULT NULL COMMENT '处理责任人',
    resolved_at         DATETIME     DEFAULT NULL COMMENT '解决时间',
    resolution          VARCHAR(2000) DEFAULT NULL COMMENT '处理结果',
    reported_by         BIGINT       NOT NULL COMMENT '报告人',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_vehicle_exception_no (company_id, exception_no),
    KEY idx_gad_vehicle_exception_vehicle (vehicle_id, exception_at),
    KEY idx_gad_vehicle_exception_status (company_id, handling_status, severity_level),
    KEY idx_gad_vehicle_exception_maintenance (maintenance_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD车辆异常及故障登记';
-- ---------------------------------------------------------
-- 26. 叉车操作运行记录
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_forklift_operation_record (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    site_id             BIGINT       NOT NULL COMMENT '工厂/站点ID',
    operation_no        VARCHAR(64)  NOT NULL COMMENT '叉车运行记录编号',
    vehicle_id          BIGINT       NOT NULL COMMENT '叉车车辆ID',
    operator_driver_id  BIGINT       NOT NULL COMMENT '叉车操作人员档案ID',
    task_id             BIGINT       DEFAULT NULL COMMENT '关联车辆任务ID',
    operation_date      DATE         NOT NULL COMMENT '运行日期',
    start_at            DATETIME     NOT NULL COMMENT '开始时间',
    end_at              DATETIME     DEFAULT NULL COMMENT '结束时间',
    start_operating_hours DECIMAL(18,2) NOT NULL COMMENT '开始累计运行小时',
    end_operating_hours DECIMAL(18,2) DEFAULT NULL COMMENT '结束累计运行小时',
    operating_hours_used DECIMAL(18,2) DEFAULT NULL COMMENT '本次运行小时',
    work_location_id    BIGINT       DEFAULT NULL COMMENT '作业地点md_location.id',
    work_description    VARCHAR(1000) DEFAULT NULL COMMENT '作业内容',
    operation_status    VARCHAR(20)  NOT NULL DEFAULT 'IN_PROGRESS' COMMENT 'IN_PROGRESS/COMPLETED/CANCELLED/ABNORMAL',
    abnormal_flag       TINYINT      NOT NULL DEFAULT 0 COMMENT '是否异常',
    abnormal_description VARCHAR(1000) DEFAULT NULL COMMENT '异常说明',
    recorded_by         BIGINT       NOT NULL COMMENT '登记人',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_forklift_operation_no (company_id, operation_no),
    KEY idx_gad_forklift_operation_vehicle (vehicle_id, operation_date),
    KEY idx_gad_forklift_operation_operator (operator_driver_id, operation_date),
    KEY idx_gad_forklift_operation_task (task_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD叉车操作运行记录';
-- ---------------------------------------------------------
-- 27. 车辆业务历史及审计快照
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_vehicle_business_history (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    business_type       VARCHAR(32)  NOT NULL COMMENT 'VEHICLE/APPLICATION/DISPATCH/TRIP/MAINTENANCE/EXPENSE/ACCIDENT/OTHER',
    business_id         BIGINT       NOT NULL COMMENT '业务对象ID',
    change_type         VARCHAR(32)  NOT NULL COMMENT 'CREATE/UPDATE/REVIEW/CONFIRM/DEPART/RETURN/STATUS_CHANGE/CANCEL/REVERSE',
    before_snapshot     JSON         DEFAULT NULL COMMENT '变更前快照',
    after_snapshot      JSON         NOT NULL COMMENT '变更后快照',
    change_reason       VARCHAR(1000) DEFAULT NULL COMMENT '变更原因',
    operator_id         BIGINT       NOT NULL COMMENT '操作人',
    operated_at         DATETIME     NOT NULL COMMENT '操作时间',
    PRIMARY KEY (id),
    KEY idx_gad_vehicle_business_history (company_id, business_type, business_id, operated_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD车辆业务历史及审计快照';
