-- ============================================================
-- GAD-08 车辆管理 批次3B（运营作业）：用车申请 / 申请审核 / 派车单 / 车辆任务 / 车辆行程 / 行程停靠点 / 计量记录 / 能源记录 建表（8 张表）
--   1. gad_vehicle_application         公务用车申请
--   2. gad_vehicle_application_review  用车申请审核记录
--   3. gad_vehicle_dispatch            车辆派车单
--   4. gad_vehicle_task                车辆任务
--   5. gad_vehicle_trip                车辆行程
--   6. gad_vehicle_trip_stop           车辆行程停靠点
--   7. gad_vehicle_meter_record        车辆计量记录（里程/运行小时）
--   8. gad_vehicle_energy_record       车辆能源补给记录
--
-- 建表语句与 deploy/gad/02-DDL/原文/批次09-GAD-08车辆管理.sql 保持一致（仅含批次3B的 8 张表；
-- 既有 gad_vehicle / gad_vehicle_category / gad_vehicle_status_history 及 3A 档案表不在本文件内）。
-- 幂等：CREATE TABLE IF NOT EXISTS，可重复执行。
-- 回滚（仅回滚本批，注意先备份数据）：
--   DROP TABLE IF EXISTS gad_vehicle_energy_record;
--   DROP TABLE IF EXISTS gad_vehicle_meter_record;
--   DROP TABLE IF EXISTS gad_vehicle_trip_stop;
--   DROP TABLE IF EXISTS gad_vehicle_trip;
--   DROP TABLE IF EXISTS gad_vehicle_task;
--   DROP TABLE IF EXISTS gad_vehicle_dispatch;
--   DROP TABLE IF EXISTS gad_vehicle_application_review;
--   DROP TABLE IF EXISTS gad_vehicle_application;
-- ============================================================

SET NAMES utf8mb4;

-- ---------------------------------------------------------
-- 11. 公务用车申请
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_vehicle_application (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '申请公司ID',
    site_id             BIGINT       NOT NULL COMMENT '申请工厂/站点ID',
    application_no      VARCHAR(64)  NOT NULL COMMENT '申请单号',
    applicant_id        BIGINT       NOT NULL COMMENT '申请人HRM员工ID',
    applicant_name      VARCHAR(128) NOT NULL COMMENT '申请人姓名快照',
    department_id       BIGINT       DEFAULT NULL COMMENT '申请部门ID',
    department_name     VARCHAR(128) DEFAULT NULL COMMENT '部门名称快照',
    contact_mobile      VARCHAR(64)  DEFAULT NULL COMMENT '联系电话',
    application_type    VARCHAR(24)  NOT NULL DEFAULT 'OFFICIAL'
                                    COMMENT 'OFFICIAL/LOGISTICS/PLANT/OTHER',
    travel_purpose      VARCHAR(1000) NOT NULL COMMENT '用车事由',
    passenger_count     INT          NOT NULL DEFAULT 1 COMMENT '乘车人数',
    departure_location_id BIGINT    DEFAULT NULL COMMENT '出发地点md_location.id',
    departure_address   VARCHAR(500) DEFAULT NULL COMMENT '出发地点快照',
    destination_location_id BIGINT  DEFAULT NULL COMMENT '目的地点md_location.id',
    destination_address VARCHAR(500) DEFAULT NULL COMMENT '目的地快照',
    planned_departure_at DATETIME    NOT NULL COMMENT '计划出发时间',
    planned_return_at   DATETIME     DEFAULT NULL COMMENT '计划返回时间',
    vehicle_category_id BIGINT       DEFAULT NULL COMMENT '期望车辆分类',
    assigned_vehicle_id BIGINT       DEFAULT NULL COMMENT '指定车辆ID，派车后填写',
    assigned_driver_id  BIGINT       DEFAULT NULL COMMENT '指定驾驶员ID，派车后填写',
    application_status  VARCHAR(24)  NOT NULL DEFAULT 'DRAFT'
                                    COMMENT 'DRAFT/SUBMITTED/UNDER_REVIEW/APPROVED/REJECTED/WITHDRAWN/DISPATCHED/COMPLETED/CANCELLED',
    review_level        TINYINT      NOT NULL DEFAULT 0 COMMENT '已完成审核级别',
    review_result       VARCHAR(24)  DEFAULT NULL COMMENT 'PENDING/APPROVED/REJECTED/RETURNED',
    review_comment      VARCHAR(1000) DEFAULT NULL COMMENT '审核意见',
    reviewed_by         BIGINT       DEFAULT NULL COMMENT '最近审核人',
    reviewed_at         DATETIME     DEFAULT NULL COMMENT '最近审核时间',
    submitted_at        DATETIME     DEFAULT NULL COMMENT '提交时间',
    remark              VARCHAR(2000) DEFAULT NULL,
    version             INT          NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    created_by          BIGINT       NOT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by          BIGINT       DEFAULT NULL,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_vehicle_application_no (company_id, application_no),
    KEY idx_gad_vehicle_application_applicant (company_id, applicant_id, application_status),
    KEY idx_gad_vehicle_application_time (company_id, site_id, planned_departure_at, planned_return_at),
    KEY idx_gad_vehicle_application_status (company_id, application_status, submitted_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD公务用车申请';
-- ---------------------------------------------------------
-- 12. 用车申请审核记录
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_vehicle_application_review (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    application_id      BIGINT       NOT NULL COMMENT '用车申请ID',
    review_level        TINYINT      NOT NULL COMMENT '审核级别',
    reviewer_id         BIGINT       NOT NULL COMMENT '审核人',
    reviewer_name       VARCHAR(128) DEFAULT NULL COMMENT '审核人姓名快照',
    review_result       VARCHAR(24)  NOT NULL COMMENT 'APPROVED/REJECTED/RETURNED',
    review_comment      VARCHAR(1000) DEFAULT NULL COMMENT '审核意见',
    reviewed_at         DATETIME     NOT NULL COMMENT '审核时间',
    review_snapshot     JSON         DEFAULT NULL COMMENT '审核时业务数据快照',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_vehicle_application_review (application_id, review_level),
    KEY idx_gad_vehicle_application_reviewer (company_id, reviewer_id, reviewed_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD公务用车申请审核记录';
-- ---------------------------------------------------------
-- 13. 车辆派车单
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_vehicle_dispatch (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    site_id             BIGINT       NOT NULL COMMENT '工厂/站点ID',
    dispatch_no         VARCHAR(64)  NOT NULL COMMENT '派车单号',
    application_id      BIGINT       DEFAULT NULL COMMENT '关联公务用车申请ID',
    vehicle_id          BIGINT       NOT NULL COMMENT '派出车辆ID',
    driver_id           BIGINT       DEFAULT NULL COMMENT '驾驶员/操作人员ID',
    dispatch_type       VARCHAR(24)  NOT NULL COMMENT 'OFFICIAL/LOGISTICS/PLANT/TASK/SELF_USE',
    dispatch_source     VARCHAR(24)  NOT NULL COMMENT 'APPLICATION/TASK/SELF_REGISTER/MANUAL',
    dispatch_date       DATE         NOT NULL COMMENT '派车日期',
    planned_departure_at DATETIME    DEFAULT NULL COMMENT '计划出发时间',
    planned_return_at   DATETIME     DEFAULT NULL COMMENT '计划返回时间',
    start_location_id   BIGINT       DEFAULT NULL COMMENT '出发地点md_location.id',
    destination_location_id BIGINT  DEFAULT NULL COMMENT '目的地点md_location.id',
    dispatch_purpose    VARCHAR(1000) DEFAULT NULL COMMENT '派车用途',
    passenger_snapshot  JSON         DEFAULT NULL COMMENT '乘车人员快照',
    dispatch_status     VARCHAR(24)  NOT NULL DEFAULT 'DRAFT'
                                    COMMENT 'DRAFT/CONFIRMED/IN_PROGRESS/RETURNED/COMPLETED/CANCELLED',
    confirmed_by        BIGINT       DEFAULT NULL COMMENT '派车确认人',
    confirmed_at        DATETIME     DEFAULT NULL COMMENT '派车确认时间',
    remark              VARCHAR(1000) DEFAULT NULL,
    version             INT          NOT NULL DEFAULT 0,
    created_by          BIGINT       NOT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_vehicle_dispatch_no (company_id, dispatch_no),
    KEY idx_gad_vehicle_dispatch_vehicle (vehicle_id, dispatch_status, planned_departure_at),
    KEY idx_gad_vehicle_dispatch_driver (driver_id, dispatch_status, planned_departure_at),
    KEY idx_gad_vehicle_dispatch_application (application_id),
    KEY idx_gad_vehicle_dispatch_site_date (company_id, site_id, dispatch_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD车辆派车单';
-- ---------------------------------------------------------
-- 14. 车辆任务登记
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_vehicle_task (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    site_id             BIGINT       NOT NULL COMMENT '工厂/站点ID',
    task_no             VARCHAR(64)  NOT NULL COMMENT '车辆任务编号',
    task_type           VARCHAR(24)  NOT NULL COMMENT 'LOGISTICS/TRANSFER/PRODUCTION_SUPPORT/OTHER',
    task_name           VARCHAR(128) NOT NULL COMMENT '任务名称',
    task_description    VARCHAR(2000) DEFAULT NULL COMMENT '任务说明',
    vehicle_id          BIGINT       DEFAULT NULL COMMENT '指定车辆ID',
    driver_id           BIGINT       DEFAULT NULL COMMENT '指定驾驶员/操作人员ID',
    requested_by        BIGINT       NOT NULL COMMENT '任务发起人',
    requested_at        DATETIME     NOT NULL COMMENT '任务发起时间',
    planned_start_at    DATETIME     DEFAULT NULL COMMENT '计划开始时间',
    planned_end_at      DATETIME     DEFAULT NULL COMMENT '计划结束时间',
    start_location_id   BIGINT       DEFAULT NULL COMMENT '起点md_location.id',
    end_location_id     BIGINT       DEFAULT NULL COMMENT '终点md_location.id',
    task_status         VARCHAR(24)  NOT NULL DEFAULT 'REGISTERED'
                                    COMMENT 'REGISTERED/ASSIGNED/IN_PROGRESS/COMPLETED/CANCELLED',
    confirmed_by        BIGINT       DEFAULT NULL COMMENT '任务确认人',
    confirmed_at        DATETIME     DEFAULT NULL COMMENT '确认时间',
    remark              VARCHAR(1000) DEFAULT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_vehicle_task_no (company_id, task_no),
    KEY idx_gad_vehicle_task_vehicle (vehicle_id, task_status, planned_start_at),
    KEY idx_gad_vehicle_task_driver (driver_id, task_status, planned_start_at),
    KEY idx_gad_vehicle_task_site (company_id, site_id, task_status, planned_start_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD物流及厂内车辆任务登记';
-- ---------------------------------------------------------
-- 15. 车辆出车/收车行程记录
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_vehicle_trip (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    site_id             BIGINT       NOT NULL COMMENT '工厂/站点ID',
    trip_no             VARCHAR(64)  NOT NULL COMMENT '行程编号',
    dispatch_id         BIGINT       DEFAULT NULL COMMENT '派车单ID',
    task_id             BIGINT       DEFAULT NULL COMMENT '车辆任务ID',
    application_id      BIGINT       DEFAULT NULL COMMENT '用车申请ID',
    vehicle_id          BIGINT       NOT NULL COMMENT '车辆ID',
    driver_id           BIGINT       DEFAULT NULL COMMENT '驾驶员/操作人员ID',
    trip_type           VARCHAR(24)  NOT NULL COMMENT 'OFFICIAL/LOGISTICS/PLANT/FORKLIFT/SELF_USE',
    trip_status         VARCHAR(24)  NOT NULL DEFAULT 'PREPARED'
                                    COMMENT 'PREPARED/DEPARTED/RETURNED/COMPLETED/CANCELLED/ABNORMAL',
    planned_departure_at DATETIME    DEFAULT NULL COMMENT '计划出发时间',
    actual_departure_at DATETIME     DEFAULT NULL COMMENT '实际出发时间',
    actual_return_at    DATETIME     DEFAULT NULL COMMENT '实际返回时间',
    departure_location_id BIGINT    DEFAULT NULL COMMENT '出发地点md_location.id',
    return_location_id  BIGINT       DEFAULT NULL COMMENT '返回地点md_location.id',
    departure_mileage   DECIMAL(18,2) DEFAULT NULL COMMENT '出车里程',
    return_mileage      DECIMAL(18,2) DEFAULT NULL COMMENT '收车里程',
    mileage_distance    DECIMAL(18,2) DEFAULT NULL COMMENT '本次行驶里程',
    departure_operating_hours DECIMAL(18,2) DEFAULT NULL COMMENT '出车运行小时',
    return_operating_hours DECIMAL(18,2) DEFAULT NULL COMMENT '收车运行小时',
    operating_hours_used DECIMAL(18,2) DEFAULT NULL COMMENT '本次运行小时',
    departure_operator  BIGINT       DEFAULT NULL COMMENT '出车登记人',
    return_operator     BIGINT       DEFAULT NULL COMMENT '收车登记人',
    departure_remark    VARCHAR(1000) DEFAULT NULL COMMENT '出车备注',
    return_remark       VARCHAR(1000) DEFAULT NULL COMMENT '收车备注',
    abnormal_flag       TINYINT      NOT NULL DEFAULT 0 COMMENT '是否存在异常',
    abnormal_description VARCHAR(2000) DEFAULT NULL COMMENT '异常说明',
    version             INT          NOT NULL DEFAULT 0,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_vehicle_trip_no (company_id, trip_no),
    KEY idx_gad_vehicle_trip_vehicle (vehicle_id, actual_departure_at),
    KEY idx_gad_vehicle_trip_driver (driver_id, actual_departure_at),
    KEY idx_gad_vehicle_trip_dispatch (dispatch_id),
    KEY idx_gad_vehicle_trip_task (task_id),
    KEY idx_gad_vehicle_trip_status (company_id, site_id, trip_status, actual_departure_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD车辆出车收车行程记录';
-- ---------------------------------------------------------
-- 16. 行程路线及停靠点
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_vehicle_trip_stop (
    id                  BIGINT       NOT NULL COMMENT '主键',
    trip_id             BIGINT       NOT NULL COMMENT '行程ID',
    stop_sequence       INT          NOT NULL COMMENT '停靠顺序',
    stop_type           VARCHAR(24)  NOT NULL COMMENT 'START/DESTINATION/LOADING/UNLOADING/STOP/OTHER',
    location_id         BIGINT       DEFAULT NULL COMMENT '地点md_location.id',
    address_snapshot    VARCHAR(500) DEFAULT NULL COMMENT '地点地址快照',
    planned_arrival_at  DATETIME     DEFAULT NULL COMMENT '计划到达时间',
    actual_arrival_at   DATETIME     DEFAULT NULL COMMENT '实际到达时间',
    planned_departure_at DATETIME    DEFAULT NULL COMMENT '计划离开时间',
    actual_departure_at DATETIME     DEFAULT NULL COMMENT '实际离开时间',
    stop_description    VARCHAR(1000) DEFAULT NULL COMMENT '停靠说明',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_vehicle_trip_stop (trip_id, stop_sequence),
    KEY idx_gad_vehicle_trip_stop_location (location_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD车辆行程停靠点';
-- ---------------------------------------------------------
-- 17. 车辆里程及运行小时记录
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_vehicle_meter_record (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    site_id             BIGINT       NOT NULL COMMENT '工厂/站点ID',
    vehicle_id          BIGINT       NOT NULL COMMENT '车辆ID',
    trip_id             BIGINT       DEFAULT NULL COMMENT '关联行程ID',
    record_no           VARCHAR(64)  NOT NULL COMMENT '计量记录编号',
    record_type         VARCHAR(24)  NOT NULL COMMENT 'DEPARTURE/RETURN/PERIODIC/MAINTENANCE/IMPORT/CORRECTION',
    recorded_at         DATETIME     NOT NULL COMMENT '记录时间',
    mileage_value       DECIMAL(18,2) DEFAULT NULL COMMENT '累计里程读数',
    operating_hours_value DECIMAL(18,2) DEFAULT NULL COMMENT '累计运行小时读数',
    mileage_delta       DECIMAL(18,2) DEFAULT NULL COMMENT '本次里程增量',
    operating_hours_delta DECIMAL(18,2) DEFAULT NULL COMMENT '本次运行小时增量',
    source_type         VARCHAR(24)  NOT NULL COMMENT 'MANUAL/TRIP/DEVICE/IMPORT',
    source_reference    VARCHAR(128) DEFAULT NULL COMMENT '来源标识',
    correction_reason   VARCHAR(1000) DEFAULT NULL COMMENT '修正原因',
    recorded_by         BIGINT       NOT NULL COMMENT '登记人',
    confirmed_by        BIGINT       DEFAULT NULL COMMENT '复核人',
    confirmed_at        DATETIME     DEFAULT NULL COMMENT '复核时间',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_vehicle_meter_record_no (company_id, record_no),
    KEY idx_gad_vehicle_meter_vehicle (vehicle_id, recorded_at),
    KEY idx_gad_vehicle_meter_trip (trip_id),
    KEY idx_gad_vehicle_meter_source (company_id, source_type, source_reference)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD车辆里程及运行小时计量记录';
-- ---------------------------------------------------------
-- 18. 车辆能源补给记录（加油/充电等）
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_vehicle_energy_record (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    site_id             BIGINT       NOT NULL COMMENT '工厂/站点ID',
    vehicle_id          BIGINT       NOT NULL COMMENT '车辆ID',
    energy_record_no    VARCHAR(64)  NOT NULL COMMENT '能源记录编号',
    energy_type         VARCHAR(24)  NOT NULL COMMENT 'GASOLINE/DIESEL/ELECTRIC/HYBRID/LPG/OTHER',
    supply_at           DATETIME     NOT NULL COMMENT '加油/充电时间',
    supplier_id         BIGINT       DEFAULT NULL COMMENT '供应商模块供应商ID',
    supplier_name       VARCHAR(128) DEFAULT NULL COMMENT '供应商名称快照',
    quantity            DECIMAL(18,4) NOT NULL COMMENT '补给数量',
    unit_code           VARCHAR(16)  DEFAULT NULL COMMENT '单位',
    unit_price          DECIMAL(18,4) DEFAULT NULL COMMENT '单价',
    total_amount        DECIMAL(18,2) NOT NULL COMMENT '总金额',
    currency_code       VARCHAR(8)   NOT NULL COMMENT '币种',
    mileage_reading     DECIMAL(18,2) DEFAULT NULL COMMENT '补给时累计里程',
    operating_hours     DECIMAL(18,2) DEFAULT NULL COMMENT '补给时累计运行小时',
    energy_card_no      VARCHAR(64)  DEFAULT NULL COMMENT '油卡/能源卡号',
    external_transaction_no VARCHAR(128) DEFAULT NULL COMMENT '外部交易流水号',
    source_type         VARCHAR(24)  NOT NULL DEFAULT 'MANUAL' COMMENT 'MANUAL/CARD/API/IMPORT',
    record_status       VARCHAR(20)  NOT NULL DEFAULT 'CONFIRMED' COMMENT 'DRAFT/CONFIRMED/REVERSED',
    remark              VARCHAR(1000) DEFAULT NULL,
    recorded_by         BIGINT       NOT NULL COMMENT '登记人',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_vehicle_energy_no (company_id, energy_record_no),
    UNIQUE KEY uk_gad_vehicle_energy_external (company_id, source_type, external_transaction_no),
    KEY idx_gad_vehicle_energy_vehicle (vehicle_id, supply_at),
    KEY idx_gad_vehicle_energy_site_date (company_id, site_id, supply_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD车辆能源补给记录';

SELECT COUNT(*) AS tables_created
FROM information_schema.tables
WHERE table_schema = DATABASE()
  AND table_name IN (
      'gad_vehicle_application',
      'gad_vehicle_application_review',
      'gad_vehicle_dispatch',
      'gad_vehicle_task',
      'gad_vehicle_trip',
      'gad_vehicle_trip_stop',
      'gad_vehicle_meter_record',
      'gad_vehicle_energy_record'
  );
