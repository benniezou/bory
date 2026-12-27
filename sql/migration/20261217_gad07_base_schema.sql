-- ============================================================
-- GAD-07 员工餐厅 批次7A：餐厅基础档案、资格、供餐计划与业务历史建表（11 张表）
--   1. gad_canteen                        员工餐厅基础档案
--   2. gad_canteen_area                   餐厅区域
--   3. gad_canteen_meal_period            餐厅餐次定义
--   4. gad_canteen_dish_category          菜品分类
--   5. gad_canteen_dish                   菜品档案
--   6. gad_canteen_menu                   餐厅菜单
--   7. gad_canteen_menu_line              菜单明细
--   8. gad_canteen_service_plan           供餐计划
--   9. gad_canteen_eligibility_rule       员工就餐资格规则
--  10. gad_canteen_employee_eligibility   员工就餐资格
--  11. gad_canteen_business_history       餐厅业务历史
--
-- 建表语句与 deploy/gad/02-DDL/原文/批次08-GAD-07员工餐厅.sql 保持一致（逐字摘录，未改动）。
-- 幂等：CREATE TABLE IF NOT EXISTS，可重复执行。
-- 回滚（仅回滚本批，注意先备份数据）：
--   DROP TABLE IF EXISTS gad_canteen_business_history;
--   DROP TABLE IF EXISTS gad_canteen_employee_eligibility;
--   DROP TABLE IF EXISTS gad_canteen_eligibility_rule;
--   DROP TABLE IF EXISTS gad_canteen_service_plan;
--   DROP TABLE IF EXISTS gad_canteen_menu_line;
--   DROP TABLE IF EXISTS gad_canteen_menu;
--   DROP TABLE IF EXISTS gad_canteen_dish;
--   DROP TABLE IF EXISTS gad_canteen_dish_category;
--   DROP TABLE IF EXISTS gad_canteen_meal_period;
--   DROP TABLE IF EXISTS gad_canteen_area;
--   DROP TABLE IF EXISTS gad_canteen;
-- ============================================================

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS gad_canteen (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    canteen_code        VARCHAR(64)  NOT NULL COMMENT '餐厅编码',
    canteen_name        VARCHAR(128) NOT NULL COMMENT '餐厅名称',
    location_id         BIGINT       NOT NULL COMMENT '餐厅地点md_location.id',
    address_snapshot    VARCHAR(500) DEFAULT NULL COMMENT '地址快照',
    contact_person      VARCHAR(128) DEFAULT NULL COMMENT '联系人',
    contact_mobile      VARCHAR(64)  DEFAULT NULL COMMENT '联系电话',
    capacity            INT          DEFAULT NULL COMMENT '最大就餐容量',
    service_mode        VARCHAR(24)  NOT NULL DEFAULT 'DINE_IN'
                                    COMMENT 'DINE_IN/TAKEAWAY/BOTH',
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
    UNIQUE KEY uk_gad_canteen_code (company_id, canteen_code),
    KEY idx_gad_canteen_location (location_id),
    KEY idx_gad_canteen_status (company_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD员工餐厅档案';

CREATE TABLE IF NOT EXISTS gad_canteen_area (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    canteen_id          BIGINT       NOT NULL COMMENT '餐厅ID',
    area_code           VARCHAR(64)  NOT NULL COMMENT '区域编码',
    area_name           VARCHAR(128) NOT NULL COMMENT '区域名称',
    area_type           VARCHAR(24)  NOT NULL DEFAULT 'DINING'
                                    COMMENT 'DINING/TAKEAWAY/PRIVATE/OTHER',
    location_id         BIGINT       DEFAULT NULL COMMENT '区域地点md_location.id',
    seating_capacity    INT          NOT NULL DEFAULT 0 COMMENT '座位容量',
    status              VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE'
                                    COMMENT 'ACTIVE/INACTIVE',
    remark              VARCHAR(500) DEFAULT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                    ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_canteen_area (canteen_id, area_code),
    KEY idx_gad_canteen_area_status (company_id, canteen_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD餐厅区域';

CREATE TABLE IF NOT EXISTS gad_canteen_meal_period (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    canteen_id          BIGINT       NOT NULL COMMENT '餐厅ID',
    meal_code           VARCHAR(32)  NOT NULL COMMENT '餐次编码',
    meal_name           VARCHAR(64)  NOT NULL COMMENT '餐次名称',
    meal_type           VARCHAR(24)  NOT NULL COMMENT 'BREAKFAST/LUNCH/DINNER/NIGHT/OTHER',
    service_start_time  TIME         NOT NULL COMMENT '供餐开始时间',
    service_end_time    TIME         NOT NULL COMMENT '供餐结束时间',
    booking_required    TINYINT      NOT NULL DEFAULT 0 COMMENT '是否需要提前预约',
    booking_cutoff_minutes INT       NOT NULL DEFAULT 0 COMMENT '预约截止提前分钟数',
    default_price       DECIMAL(18,2) DEFAULT NULL COMMENT '默认餐价',
    currency_code       VARCHAR(8)   DEFAULT NULL COMMENT '币种',
    status              VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE'
                                    COMMENT 'ACTIVE/INACTIVE',
    sort_order          INT          NOT NULL DEFAULT 0,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                    ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_canteen_meal_code (canteen_id, meal_code),
    KEY idx_gad_canteen_meal_period (company_id, canteen_id, status, sort_order)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD餐厅餐次定义';

CREATE TABLE IF NOT EXISTS gad_canteen_dish_category (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    category_code       VARCHAR(64)  NOT NULL COMMENT '分类编码',
    category_name       VARCHAR(128) NOT NULL COMMENT '分类名称',
    parent_id           BIGINT       DEFAULT NULL COMMENT '上级分类ID',
    category_path       VARCHAR(1000) DEFAULT NULL COMMENT '分类路径',
    sort_order          INT          NOT NULL DEFAULT 0,
    status              VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE'
                                    COMMENT 'ACTIVE/INACTIVE',
    remark              VARCHAR(500) DEFAULT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                    ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_canteen_dish_category (company_id, category_code),
    KEY idx_gad_canteen_dish_category_parent (company_id, parent_id, sort_order)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD餐厅菜品分类';

CREATE TABLE IF NOT EXISTS gad_canteen_dish (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    dish_code           VARCHAR(64)  NOT NULL COMMENT '菜品编码',
    dish_name           VARCHAR(128) NOT NULL COMMENT '菜品名称',
    category_id         BIGINT       DEFAULT NULL COMMENT '菜品分类ID',
    dish_type           VARCHAR(24)  NOT NULL DEFAULT 'NORMAL'
                                    COMMENT 'NORMAL/VEGETARIAN/HALAL/DIET/OTHER',
    specification       VARCHAR(255) DEFAULT NULL COMMENT '规格',
    unit_code           VARCHAR(32)  DEFAULT NULL COMMENT '计量单位',
    standard_price      DECIMAL(18,2) DEFAULT NULL COMMENT '标准售价',
    cost_reference      DECIMAL(18,2) DEFAULT NULL COMMENT '参考成本',
    currency_code       VARCHAR(8)   DEFAULT NULL COMMENT '币种',
    allergen_info       VARCHAR(1000) DEFAULT NULL COMMENT '过敏原提示',
    nutrition_info      JSON         DEFAULT NULL COMMENT '营养信息',
    image_file_relation_id BIGINT    DEFAULT NULL COMMENT '菜品图片附件关系ID',
    status              VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE'
                                    COMMENT 'ACTIVE/INACTIVE',
    remark              VARCHAR(1000) DEFAULT NULL,
    created_by          BIGINT       NOT NULL COMMENT '创建人',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                    ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_canteen_dish_code (company_id, dish_code),
    KEY idx_gad_canteen_dish_category (category_id, status),
    KEY idx_gad_canteen_dish_name (company_id, dish_name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD餐厅菜品档案';

CREATE TABLE IF NOT EXISTS gad_canteen_menu (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    canteen_id          BIGINT       NOT NULL COMMENT '餐厅ID',
    menu_code           VARCHAR(64)  NOT NULL COMMENT '菜单编码',
    menu_name           VARCHAR(128) NOT NULL COMMENT '菜单名称',
    menu_type           VARCHAR(24)  NOT NULL DEFAULT 'DAILY'
                                    COMMENT 'DAILY/WEEKLY/SPECIAL/FESTIVAL',
    effective_from      DATE         NOT NULL COMMENT '生效开始日期',
    effective_to        DATE         DEFAULT NULL COMMENT '生效结束日期',
    status              VARCHAR(20)  NOT NULL DEFAULT 'DRAFT'
                                    COMMENT 'DRAFT/PUBLISHED/EXPIRED/CANCELLED',
    published_by        BIGINT       DEFAULT NULL COMMENT '发布人',
    published_at        DATETIME     DEFAULT NULL COMMENT '发布时间',
    remark              VARCHAR(1000) DEFAULT NULL,
    created_by          BIGINT       NOT NULL COMMENT '创建人',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                    ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_canteen_menu (company_id, menu_code),
    KEY idx_gad_canteen_menu_period (canteen_id, effective_from, effective_to, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD餐厅菜单';

CREATE TABLE IF NOT EXISTS gad_canteen_menu_line (
    id                  BIGINT       NOT NULL COMMENT '主键',
    menu_id             BIGINT       NOT NULL COMMENT '菜单ID',
    canteen_id          BIGINT       NOT NULL COMMENT '餐厅ID',
    meal_period_id      BIGINT       NOT NULL COMMENT '餐次ID',
    dish_id             BIGINT       NOT NULL COMMENT '菜品ID',
    service_date        DATE         NOT NULL COMMENT '供餐日期',
    planned_quantity    DECIMAL(18,4) DEFAULT NULL COMMENT '计划供应数量',
    sale_price          DECIMAL(18,2) DEFAULT NULL COMMENT '销售价格快照',
    currency_code       VARCHAR(8)   DEFAULT NULL COMMENT '币种',
    available_quantity  DECIMAL(18,4) DEFAULT NULL COMMENT '可供应数量',
    sold_quantity       DECIMAL(18,4) NOT NULL DEFAULT 0 COMMENT '已售/已供应数量',
    line_status         VARCHAR(20)  NOT NULL DEFAULT 'PLANNED'
                                    COMMENT 'PLANNED/AVAILABLE/SOLD_OUT/CANCELLED',
    sort_order          INT          NOT NULL DEFAULT 0,
    remark              VARCHAR(500) DEFAULT NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                    ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_canteen_menu_line (menu_id, meal_period_id, service_date, dish_id),
    KEY idx_gad_canteen_menu_line_date (canteen_id, service_date, meal_period_id, line_status),
    KEY idx_gad_canteen_menu_line_dish (dish_id, service_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD餐厅菜单明细';

CREATE TABLE IF NOT EXISTS gad_canteen_service_plan (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    canteen_id          BIGINT       NOT NULL COMMENT '餐厅ID',
    plan_no             VARCHAR(64)  NOT NULL COMMENT '供餐计划编号',
    plan_name           VARCHAR(128) NOT NULL COMMENT '计划名称',
    service_date        DATE         NOT NULL COMMENT '供餐日期',
    meal_period_id      BIGINT       NOT NULL COMMENT '餐次ID',
    menu_id             BIGINT       DEFAULT NULL COMMENT '菜单ID',
    expected_people     INT          DEFAULT NULL COMMENT '预计就餐人数',
    planned_portions    DECIMAL(18,4) DEFAULT NULL COMMENT '计划供餐份数',
    actual_portions     DECIMAL(18,4) NOT NULL DEFAULT 0 COMMENT '实际供餐份数',
    service_status      VARCHAR(24)  NOT NULL DEFAULT 'PLANNED'
                                    COMMENT 'PLANNED/READY/SERVING/COMPLETED/CANCELLED',
    confirmed_by        BIGINT       DEFAULT NULL COMMENT '供餐确认人',
    confirmed_at        DATETIME     DEFAULT NULL COMMENT '确认时间',
    completed_at        DATETIME     DEFAULT NULL COMMENT '完成时间',
    remark              VARCHAR(1000) DEFAULT NULL,
    created_by          BIGINT       NOT NULL COMMENT '创建人',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                    ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_canteen_service_plan (company_id, plan_no),
    UNIQUE KEY uk_gad_canteen_service_plan_period (canteen_id, service_date, meal_period_id),
    KEY idx_gad_canteen_service_plan_status (company_id, service_date, service_status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD餐厅供餐计划';

CREATE TABLE IF NOT EXISTS gad_canteen_eligibility_rule (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    rule_code           VARCHAR(64)  NOT NULL COMMENT '资格规则编码',
    rule_name           VARCHAR(128) NOT NULL COMMENT '资格规则名称',
    employee_type      VARCHAR(32)  DEFAULT NULL COMMENT '适用员工类型',
    department_id       BIGINT       DEFAULT NULL COMMENT '适用部门ID',
    meal_period_id      BIGINT       DEFAULT NULL COMMENT '适用餐次ID',
    canteen_id          BIGINT       DEFAULT NULL COMMENT '适用餐厅ID',
    daily_limit         INT          DEFAULT NULL COMMENT '每日就餐次数上限',
    effective_from      DATE         NOT NULL COMMENT '生效日期',
    effective_to        DATE         DEFAULT NULL COMMENT '失效日期',
    status              VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE'
                                    COMMENT 'DRAFT/ACTIVE/INACTIVE',
    remark              VARCHAR(1000) DEFAULT NULL,
    created_by          BIGINT       NOT NULL COMMENT '创建人',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                    ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_canteen_eligibility_rule (company_id, rule_code),
    KEY idx_gad_canteen_eligibility_scope (company_id, employee_type, department_id, status),
    KEY idx_gad_canteen_eligibility_period (effective_from, effective_to)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD员工就餐资格规则';

CREATE TABLE IF NOT EXISTS gad_canteen_employee_eligibility (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    employee_id         BIGINT       NOT NULL COMMENT 'HRM员工ID',
    employee_name       VARCHAR(128) NOT NULL COMMENT '员工姓名快照',
    department_id       BIGINT       DEFAULT NULL COMMENT '部门ID快照',
    department_name     VARCHAR(128) DEFAULT NULL COMMENT '部门名称快照',
    eligibility_rule_id BIGINT       DEFAULT NULL COMMENT '资格规则ID',
    canteen_id          BIGINT       DEFAULT NULL COMMENT '指定餐厅ID，空表示适用范围内',
    meal_period_id      BIGINT       DEFAULT NULL COMMENT '指定餐次ID，空表示全部适用餐次',
    valid_from          DATE         NOT NULL COMMENT '资格开始日期',
    valid_to            DATE         DEFAULT NULL COMMENT '资格结束日期',
    eligibility_status  VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE'
                                    COMMENT 'PENDING/ACTIVE/SUSPENDED/EXPIRED/REVOKED',
    source_type         VARCHAR(24)  NOT NULL DEFAULT 'MANUAL'
                                    COMMENT 'MANUAL/HR_EVENT/IMPORT',
    source_reference    VARCHAR(128) DEFAULT NULL COMMENT '来源业务标识',
    confirmed_by        BIGINT       DEFAULT NULL COMMENT '确认人',
    confirmed_at        DATETIME     DEFAULT NULL COMMENT '确认时间',
    created_by          BIGINT       NOT NULL COMMENT '创建人',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                    ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_gad_canteen_eligibility_employee (company_id, employee_id, eligibility_status),
    KEY idx_gad_canteen_eligibility_period (company_id, valid_from, valid_to),
    KEY idx_gad_canteen_eligibility_canteen (canteen_id, meal_period_id, eligibility_status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD员工就餐资格记录';

CREATE TABLE IF NOT EXISTS gad_canteen_business_history (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    business_type       VARCHAR(32)  NOT NULL COMMENT 'CANTEEN/MENU/SERVICE_PLAN/ELIGIBILITY/MEAL_RECORD/EXPENSE',
    business_id         BIGINT       NOT NULL COMMENT '业务对象ID',
    change_type         VARCHAR(32)  NOT NULL COMMENT 'CREATE/UPDATE/CONFIRM/PUBLISH/CANCEL/REVERSE/STATUS_CHANGE',
    before_snapshot     JSON         DEFAULT NULL COMMENT '变更前快照',
    after_snapshot      JSON         NOT NULL COMMENT '变更后快照',
    change_reason       VARCHAR(1000) DEFAULT NULL COMMENT '变更原因',
    operator_id         BIGINT       NOT NULL COMMENT '操作人',
    operated_at         DATETIME     NOT NULL COMMENT '操作时间',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_gad_canteen_business_history (company_id, business_type, business_id, operated_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD餐厅业务变更历史';
