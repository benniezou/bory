-- ============================================================
-- GAD-06 宿舍管理 批次6A：宿舍基础档案与公共历史建表（8 张表）
--   1. gad_dormitory_type             宿舍类型
--   2. gad_dormitory_building         宿舍楼栋
--   3. gad_dormitory_floor            宿舍楼层
--   4. gad_dormitory_room             宿舍房间
--   5. gad_dormitory_bed              宿舍床位
--   6. gad_dormitory_facility         宿舍设施档案
--   7. gad_dormitory_master_history   宿舍档案变更历史
--   8. gad_dormitory_business_history 宿舍业务状态及操作历史
--
-- 建表语句与 deploy/gad/02-DDL/原文/批次07-GAD-06宿舍管理.sql 保持一致（逐字摘录，未改动）。
-- 幂等：CREATE TABLE IF NOT EXISTS，可重复执行。
-- 回滚（仅回滚本批，注意先备份数据）：
--   DROP TABLE IF EXISTS gad_dormitory_business_history;
--   DROP TABLE IF EXISTS gad_dormitory_master_history;
--   DROP TABLE IF EXISTS gad_dormitory_facility;
--   DROP TABLE IF EXISTS gad_dormitory_bed;
--   DROP TABLE IF EXISTS gad_dormitory_room;
--   DROP TABLE IF EXISTS gad_dormitory_floor;
--   DROP TABLE IF EXISTS gad_dormitory_building;
--   DROP TABLE IF EXISTS gad_dormitory_type;
-- ============================================================

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS gad_dormitory_type (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    type_code           VARCHAR(64)  NOT NULL COMMENT '宿舍类型编码',
    type_name           VARCHAR(128) NOT NULL COMMENT '宿舍类型名称',
    type_description    VARCHAR(500) DEFAULT NULL COMMENT '类型说明',
    gender_policy       VARCHAR(20)  NOT NULL DEFAULT 'UNRESTRICTED'
                                    COMMENT 'MALE/FEMALE/UNRESTRICTED',
    default_capacity    INT          DEFAULT NULL COMMENT '默认房间容量',
    applicable_employee_type VARCHAR(32) DEFAULT NULL COMMENT '适用员工类型',
    status              VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE'
                                    COMMENT 'ACTIVE/INACTIVE',
    sort_order          INT          NOT NULL DEFAULT 0,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                    ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_dormitory_type (company_id, type_code),
    KEY idx_gad_dormitory_type_status (company_id, status, sort_order)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD宿舍类型';

CREATE TABLE IF NOT EXISTS gad_dormitory_building (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    building_code       VARCHAR(64)  NOT NULL COMMENT '楼栋编码',
    building_name       VARCHAR(128) NOT NULL COMMENT '楼栋名称',
    building_type       VARCHAR(24)  NOT NULL DEFAULT 'EMPLOYEE'
                                    COMMENT 'EMPLOYEE/STAFF/VISITOR/MIXED/OTHER',
    location_id         BIGINT       NOT NULL COMMENT '楼栋地点md_location.id',
    address_snapshot    VARCHAR(500) DEFAULT NULL COMMENT '地址快照',
    floor_count         INT          DEFAULT NULL COMMENT '楼层数',
    room_count          INT          NOT NULL DEFAULT 0 COMMENT '房间数量',
    bed_count           INT          NOT NULL DEFAULT 0 COMMENT '床位数量',
    manager_employee_id BIGINT       DEFAULT NULL COMMENT '宿舍管理员HRM员工ID',
    contact_mobile      VARCHAR(64)  DEFAULT NULL COMMENT '管理联系电话',
    opening_date        DATE         DEFAULT NULL COMMENT '启用日期',
    closing_date        DATE         DEFAULT NULL COMMENT '关闭日期',
    status              VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE'
                                    COMMENT 'DRAFT/ACTIVE/SUSPENDED/CLOSED',
    remark              VARCHAR(1000) DEFAULT NULL,
    created_by          BIGINT       NOT NULL COMMENT '创建人',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                    ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_dormitory_building (company_id, building_code),
    KEY idx_gad_dormitory_building_location (location_id),
    KEY idx_gad_dormitory_building_manager (manager_employee_id),
    KEY idx_gad_dormitory_building_status (company_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD宿舍楼栋';

CREATE TABLE IF NOT EXISTS gad_dormitory_floor (
    id                  BIGINT       NOT NULL COMMENT '主键',
    building_id         BIGINT       NOT NULL COMMENT '楼栋ID',
    floor_code          VARCHAR(32)  NOT NULL COMMENT '楼层编码',
    floor_name          VARCHAR(64)  NOT NULL COMMENT '楼层名称',
    floor_number        INT          NOT NULL COMMENT '楼层序号',
    room_count          INT          NOT NULL DEFAULT 0 COMMENT '房间数量',
    status              VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE'
                                    COMMENT 'ACTIVE/INACTIVE',
    remark              VARCHAR(500) DEFAULT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                    ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_dormitory_floor_code (building_id, floor_code),
    UNIQUE KEY uk_gad_dormitory_floor_number (building_id, floor_number),
    KEY idx_gad_dormitory_floor_status (building_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD宿舍楼层';

CREATE TABLE IF NOT EXISTS gad_dormitory_room (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    building_id         BIGINT       NOT NULL COMMENT '楼栋ID',
    floor_id            BIGINT       DEFAULT NULL COMMENT '楼层ID',
    room_code           VARCHAR(64)  NOT NULL COMMENT '房间编码',
    room_name           VARCHAR(128) DEFAULT NULL COMMENT '房间名称',
    room_type_id        BIGINT       DEFAULT NULL COMMENT '宿舍类型ID',
    location_id         BIGINT       DEFAULT NULL COMMENT '房间地点md_location.id',
    gender_policy       VARCHAR(20)  NOT NULL DEFAULT 'UNRESTRICTED'
                                    COMMENT 'MALE/FEMALE/UNRESTRICTED',
    capacity            INT          NOT NULL COMMENT '核定床位数',
    current_occupancy   INT          NOT NULL DEFAULT 0 COMMENT '当前入住人数',
    room_area           DECIMAL(10,2) DEFAULT NULL COMMENT '房间面积平方米',
    monthly_rent        DECIMAL(18,2) DEFAULT NULL COMMENT '月租标准',
    monthly_service_fee DECIMAL(18,2) DEFAULT NULL COMMENT '月服务费标准',
    facilities          JSON         DEFAULT NULL COMMENT '房间设施配置',
    manager_employee_id BIGINT       DEFAULT NULL COMMENT '房间责任人HRM员工ID',
    status              VARCHAR(24)  NOT NULL DEFAULT 'AVAILABLE'
                                    COMMENT 'AVAILABLE/FULL/MAINTENANCE/SUSPENDED/CLOSED',
    remark              VARCHAR(1000) DEFAULT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                    ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_dormitory_room (company_id, building_id, room_code),
    KEY idx_gad_dormitory_room_floor (floor_id, status),
    KEY idx_gad_dormitory_room_type (room_type_id, gender_policy),
    KEY idx_gad_dormitory_room_status (company_id, status, building_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD宿舍房间';

CREATE TABLE IF NOT EXISTS gad_dormitory_bed (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    building_id         BIGINT       NOT NULL COMMENT '楼栋ID',
    room_id             BIGINT       NOT NULL COMMENT '房间ID',
    bed_code            VARCHAR(64)  NOT NULL COMMENT '床位编码',
    bed_name            VARCHAR(128) DEFAULT NULL COMMENT '床位名称',
    bed_sequence        INT          NOT NULL COMMENT '床位序号',
    monthly_rent        DECIMAL(18,2) DEFAULT NULL COMMENT '床位月租',
    monthly_service_fee DECIMAL(18,2) DEFAULT NULL COMMENT '床位月服务费',
    status              VARCHAR(24)  NOT NULL DEFAULT 'AVAILABLE'
                                    COMMENT 'AVAILABLE/OCCUPIED/RESERVED/MAINTENANCE/SUSPENDED',
    remark              VARCHAR(500) DEFAULT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                    ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_dormitory_bed_code (company_id, bed_code),
    UNIQUE KEY uk_gad_dormitory_bed_sequence (room_id, bed_sequence),
    KEY idx_gad_dormitory_bed_status (company_id, room_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD宿舍床位';

CREATE TABLE IF NOT EXISTS gad_dormitory_facility (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    facility_code       VARCHAR(64)  NOT NULL COMMENT '设施编码',
    facility_name       VARCHAR(128) NOT NULL COMMENT '设施名称',
    facility_type       VARCHAR(32)  NOT NULL COMMENT 'FURNITURE/APPLIANCE/SAFETY/NETWORK/OTHER',
    building_id         BIGINT       DEFAULT NULL COMMENT '楼栋ID',
    room_id             BIGINT       DEFAULT NULL COMMENT '房间ID',
    location_id         BIGINT       DEFAULT NULL COMMENT '设施地点md_location.id',
    resource_id         BIGINT       DEFAULT NULL COMMENT '关联GAD-03办公资源ID',
    asset_id            BIGINT       DEFAULT NULL COMMENT '关联固定资产模块资产ID',
    quantity            DECIMAL(18,4) NOT NULL DEFAULT 1 COMMENT '数量',
    purchase_date       DATE         DEFAULT NULL COMMENT '购置日期',
    warranty_expiry     DATE         DEFAULT NULL COMMENT '保修截止日期',
    facility_status     VARCHAR(24)  NOT NULL DEFAULT 'NORMAL'
                                    COMMENT 'NORMAL/FAULTY/MAINTENANCE/RETIRED',
    remark              VARCHAR(1000) DEFAULT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                    ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_dormitory_facility (company_id, facility_code),
    KEY idx_gad_dormitory_facility_room (room_id, facility_status),
    KEY idx_gad_dormitory_facility_resource (resource_id),
    KEY idx_gad_dormitory_facility_asset (asset_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD宿舍设施档案';

CREATE TABLE IF NOT EXISTS gad_dormitory_master_history (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    object_type         VARCHAR(24)  NOT NULL COMMENT 'BUILDING/FLOOR/ROOM/BED/FACILITY',
    object_id           BIGINT       NOT NULL COMMENT '对象ID',
    change_type         VARCHAR(24)  NOT NULL COMMENT 'CREATE/UPDATE/STATUS_CHANGE/MOVE/CLOSE',
    before_snapshot     JSON         DEFAULT NULL COMMENT '变更前快照',
    after_snapshot      JSON         NOT NULL COMMENT '变更后快照',
    change_reason       VARCHAR(1000) DEFAULT NULL COMMENT '变更原因',
    operator_id         BIGINT       NOT NULL COMMENT '操作人',
    operated_at         DATETIME     NOT NULL COMMENT '操作时间',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_gad_dormitory_master_history (company_id, object_type, object_id, operated_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD宿舍档案变更历史';

CREATE TABLE IF NOT EXISTS gad_dormitory_business_history (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    business_type       VARCHAR(32)  NOT NULL COMMENT 'APPLICATION/ALLOCATION/TRANSFER/CHECKOUT/BILL/MAINTENANCE/INSPECTION',
    business_id         BIGINT       NOT NULL COMMENT '业务ID',
    change_type         VARCHAR(32)  NOT NULL COMMENT 'CREATE/UPDATE/STATUS_CHANGE/CONFIRM/CANCEL/COMPLETE',
    before_snapshot     JSON         DEFAULT NULL COMMENT '变更前快照',
    after_snapshot      JSON         NOT NULL COMMENT '变更后快照',
    change_reason       VARCHAR(1000) DEFAULT NULL COMMENT '变更原因',
    operator_id         BIGINT       NOT NULL COMMENT '操作人',
    operated_at         DATETIME     NOT NULL COMMENT '操作时间',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_gad_dormitory_business_history (company_id, business_type, business_id, operated_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD宿舍业务历史';
