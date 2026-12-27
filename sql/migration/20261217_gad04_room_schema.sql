-- ============================================================
-- GAD-04 会议管理 批次5A：会议室档案与配置建表（9 张表）
--   1. gad_meeting_room                 会议室档案
--   2. gad_meeting_room_category        会议室分类
--   3. gad_meeting_room_category_rel    会议室分类关联
--   4. gad_meeting_room_layout          会议室座位布局
--   5. gad_meeting_room_resource        会议室关联办公资源
--   6. gad_meeting_room_opening         会议室开放时段
--   7. gad_meeting_room_calendar        会议室特殊开放/关闭日期
--   8. gad_meeting_room_status_history  会议室状态历史
--   9. gad_meeting_room_version         会议室档案版本
--
-- 建表语句与 deploy/gad/02-DDL/原文/批次05-GAD-04会议管理.sql 保持一致（逐字摘录，未改动）。
-- 幂等：CREATE TABLE IF NOT EXISTS，可重复执行。
-- 回滚（仅回滚本批，注意先备份数据）：
--   DROP TABLE IF EXISTS gad_meeting_room_version;
--   DROP TABLE IF EXISTS gad_meeting_room_status_history;
--   DROP TABLE IF EXISTS gad_meeting_room_calendar;
--   DROP TABLE IF EXISTS gad_meeting_room_opening;
--   DROP TABLE IF EXISTS gad_meeting_room_resource;
--   DROP TABLE IF EXISTS gad_meeting_room_layout;
--   DROP TABLE IF EXISTS gad_meeting_room_category_rel;
--   DROP TABLE IF EXISTS gad_meeting_room_category;
--   DROP TABLE IF EXISTS gad_meeting_room;
-- ============================================================

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS gad_meeting_room (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '所属公司ID',
    room_code           VARCHAR(64)  NOT NULL COMMENT '会议室编码',
    room_name           VARCHAR(128) NOT NULL COMMENT '会议室名称',
    room_type           VARCHAR(32)  NOT NULL COMMENT 'STANDARD/TRAINING/BOARDROOM/VIDEO/MULTIFUNCTION/OTHER',
    location_id         BIGINT       NOT NULL COMMENT 'md_location地点ID',
    building_name       VARCHAR(128) DEFAULT NULL COMMENT '建筑名称快照',
    floor_name          VARCHAR(64)  DEFAULT NULL COMMENT '楼层名称快照',
    room_area           DECIMAL(12,2) DEFAULT NULL COMMENT '面积',
    capacity            INT          NOT NULL DEFAULT 1 COMMENT '标准容纳人数',
    max_capacity        INT          DEFAULT NULL COMMENT '最大容纳人数',
    layout_type         VARCHAR(32)  DEFAULT NULL COMMENT 'THEATER/CLASSROOM/U_SHAPE/BOARDROOM/ROUND/OTHER',
    open_status         VARCHAR(20)  NOT NULL DEFAULT 'OPEN'
                                    COMMENT 'OPEN/CLOSED',
    room_status         VARCHAR(24)  NOT NULL DEFAULT 'AVAILABLE'
                                    COMMENT 'AVAILABLE/MAINTENANCE/SUSPENDED/CLOSED',
    manager_dept_id     BIGINT       DEFAULT NULL COMMENT '管理部门ID',
    manager_employee_id BIGINT      DEFAULT NULL COMMENT '管理责任人ID',
    description         VARCHAR(1000) DEFAULT NULL COMMENT '会议室说明',
    version_no          INT          NOT NULL DEFAULT 1 COMMENT '档案版本',
    created_by          BIGINT       DEFAULT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by          BIGINT       DEFAULT NULL,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                    ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_meeting_room_code (company_id, room_code),
    KEY idx_gad_meeting_room_location (company_id, location_id),
    KEY idx_gad_meeting_room_status (company_id, room_status, open_status),
    KEY idx_gad_meeting_room_capacity (company_id, capacity, room_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD会议室档案';

CREATE TABLE IF NOT EXISTS gad_meeting_room_category (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       DEFAULT NULL COMMENT '公司ID，NULL表示集团级',
    category_code       VARCHAR(64)  NOT NULL COMMENT '分类编码',
    category_name       VARCHAR(128) NOT NULL COMMENT '分类名称',
    parent_id           BIGINT       DEFAULT NULL COMMENT '父分类ID',
    category_level      INT          NOT NULL DEFAULT 1 COMMENT '分类层级',
    description         VARCHAR(500) DEFAULT NULL COMMENT '分类说明',
    status              VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    sort_order          INT          NOT NULL DEFAULT 0,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                    ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_meeting_room_category (company_id, category_code),
    KEY idx_gad_meeting_room_category_parent (parent_id, sort_order)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD会议室分类';

CREATE TABLE IF NOT EXISTS gad_meeting_room_category_rel (
    id                  BIGINT       NOT NULL COMMENT '主键',
    room_id             BIGINT       NOT NULL COMMENT '会议室ID',
    category_id         BIGINT       NOT NULL COMMENT '分类ID',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_meeting_room_category_rel (room_id, category_id),
    KEY idx_gad_meeting_room_category_rel_category (category_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD会议室分类关联';

CREATE TABLE IF NOT EXISTS gad_meeting_room_layout (
    id                  BIGINT       NOT NULL COMMENT '主键',
    room_id             BIGINT       NOT NULL COMMENT '会议室ID',
    layout_code         VARCHAR(64)  NOT NULL COMMENT '布局编码',
    layout_name         VARCHAR(128) NOT NULL COMMENT '布局名称',
    layout_type         VARCHAR(32)  NOT NULL COMMENT 'THEATER/CLASSROOM/U_SHAPE/BOARDROOM/ROUND/OTHER',
    seat_count          INT          NOT NULL COMMENT '该布局座位数',
    layout_config       JSON         DEFAULT NULL COMMENT '座位及区域布局配置',
    is_default          TINYINT      NOT NULL DEFAULT 0 COMMENT '是否默认布局',
    status              VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                    ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_meeting_room_layout (room_id, layout_code),
    KEY idx_gad_meeting_room_layout_default (room_id, is_default, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD会议室座位布局';

CREATE TABLE IF NOT EXISTS gad_meeting_room_resource (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    room_id             BIGINT       NOT NULL COMMENT '会议室ID',
    resource_id         BIGINT       NOT NULL COMMENT 'GAD-03办公资源ID',
    resource_role       VARCHAR(32)  NOT NULL COMMENT 'PROJECTOR/DISPLAY/VIDEO/AUDIO/MICROPHONE/COMPUTER/OTHER',
    quantity            DECIMAL(12,2) NOT NULL DEFAULT 1 COMMENT '配置数量',
    is_required         TINYINT      NOT NULL DEFAULT 0 COMMENT '是否会议必需设备',
    is_permanent        TINYINT      NOT NULL DEFAULT 1 COMMENT '是否固定配置',
    valid_from          DATETIME     DEFAULT NULL COMMENT '配置生效时间',
    valid_to            DATETIME     DEFAULT NULL COMMENT '配置失效时间',
    status              VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    remark              VARCHAR(500) DEFAULT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_meeting_room_resource (room_id, resource_id),
    KEY idx_gad_meeting_room_resource_company (company_id, room_id, status),
    KEY idx_gad_meeting_room_resource_asset (resource_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD会议室办公资源配置';

CREATE TABLE IF NOT EXISTS gad_meeting_room_opening (
    id                  BIGINT       NOT NULL COMMENT '主键',
    room_id             BIGINT       NOT NULL COMMENT '会议室ID',
    weekday             TINYINT      NOT NULL COMMENT '星期：1-7',
    start_time          TIME         NOT NULL COMMENT '开放开始时间',
    end_time            TIME         NOT NULL COMMENT '开放结束时间',
    effective_from      DATE         DEFAULT NULL COMMENT '规则生效日期',
    effective_to        DATE         DEFAULT NULL COMMENT '规则失效日期',
    is_open             TINYINT      NOT NULL DEFAULT 1 COMMENT '是否开放',
    remark              VARCHAR(500) DEFAULT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_gad_meeting_room_opening (room_id, weekday, effective_from, effective_to)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD会议室常规开放时段';

CREATE TABLE IF NOT EXISTS gad_meeting_room_calendar (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    room_id             BIGINT       NOT NULL COMMENT '会议室ID',
    calendar_date       DATE         NOT NULL COMMENT '日期',
    calendar_type       VARCHAR(20)  NOT NULL COMMENT 'OPEN/CLOSED',
    start_time          TIME         DEFAULT NULL COMMENT '特殊开放开始时间',
    end_time            TIME         DEFAULT NULL COMMENT '特殊开放结束时间',
    reason              VARCHAR(500) DEFAULT NULL COMMENT '原因',
    created_by          BIGINT       DEFAULT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_meeting_room_calendar (room_id, calendar_date, start_time),
    KEY idx_gad_meeting_room_calendar_company (company_id, calendar_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD会议室特殊开放日历';

CREATE TABLE IF NOT EXISTS gad_meeting_room_status_history (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    room_id             BIGINT       NOT NULL COMMENT '会议室ID',
    before_status       VARCHAR(24)  DEFAULT NULL COMMENT '原状态',
    after_status        VARCHAR(24)  NOT NULL COMMENT '新状态',
    reason              VARCHAR(1000) NOT NULL COMMENT '状态变更原因',
    source_type         VARCHAR(32)  DEFAULT NULL COMMENT '来源业务类型',
    source_id           BIGINT       DEFAULT NULL COMMENT '来源业务ID',
    operator_id         BIGINT       NOT NULL COMMENT '操作人',
    operated_at         DATETIME     NOT NULL COMMENT '操作时间',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_gad_meeting_room_status_history (company_id, room_id, operated_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD会议室状态历史';

CREATE TABLE IF NOT EXISTS gad_meeting_room_version (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    room_id             BIGINT       NOT NULL COMMENT '会议室ID',
    version_no          INT          NOT NULL COMMENT '版本号',
    before_snapshot     JSON         DEFAULT NULL COMMENT '变更前快照',
    after_snapshot      JSON         NOT NULL COMMENT '变更后快照',
    change_reason       VARCHAR(1000) NOT NULL COMMENT '变更原因',
    operator_id         BIGINT       NOT NULL COMMENT '操作人',
    operated_at         DATETIME     NOT NULL COMMENT '操作时间',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_meeting_room_version (room_id, version_no),
    KEY idx_gad_meeting_room_version_company (company_id, room_id, operated_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD会议室档案版本历史';
