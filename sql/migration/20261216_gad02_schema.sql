-- 20261216_gad02_schema.sql
-- GAD-02 行政零星采购与办公用品库存表结构（28 张）
-- 来源：deploy/gad/02-DDL/GAD-ALL-DDL-V2.3.sql（GAD-02 / 第 03 批）
--   * 物品与供应商：gad_item_category / gad_item / gad_item_supplier
--   * 采购链：gad_purchase_request / _line / gad_purchase_order_link / gad_receipt / _line
--   * 库存链：gad_stock_inbound / _line / balance / transaction / issue / return / transfer /
--             count / freeze / scrap / period_close / period_snapshot / warning / reversal
--   * 异常：gad_business_exception
-- 说明：
--   * deploy/gad/03-代码 未包含 GAD-02 前后端实现，本次仅落数据库表结构，不生成菜单/权限
--   * 全部 CREATE TABLE IF NOT EXISTS，可重复执行
--   * 不包含业务字典种子与主数据种子
-- 回滚（人工确认后执行，默认注释）：
--   DROP TABLE IF EXISTS gad_stock_reversal, gad_business_exception, gad_stock_warning,
--     gad_stock_period_snapshot, gad_stock_period_close, gad_stock_scrap_line, gad_stock_scrap,
--     gad_stock_freeze, gad_stock_count_line, gad_stock_count, gad_stock_transfer_line,
--     gad_stock_transfer, gad_stock_return_line, gad_stock_return, gad_stock_issue_line,
--     gad_stock_issue, gad_stock_transaction, gad_stock_balance, gad_stock_inbound_line,
--     gad_stock_inbound, gad_receipt_line, gad_receipt, gad_purchase_order_link,
--     gad_purchase_request_line, gad_purchase_request, gad_item_supplier, gad_item,
--     gad_item_category;
SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS gad_item_category (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    parent_id           BIGINT       DEFAULT NULL COMMENT '父分类ID',
    category_code       VARCHAR(64)  NOT NULL COMMENT '分类编码，全局唯一',
    category_name       VARCHAR(128) NOT NULL COMMENT '分类名称',
    category_path       VARCHAR(1000) DEFAULT NULL COMMENT '分类路径快照',
    category_level      INT          NOT NULL DEFAULT 1 COMMENT '分类层级',
    sort_order          INT          NOT NULL DEFAULT 0 COMMENT '排序',
    description         VARCHAR(500) DEFAULT NULL COMMENT '分类说明',
    status              VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE'
                                    COMMENT 'ACTIVE/DISABLED',
    created_by          BIGINT       DEFAULT NULL COMMENT '创建人',
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_by          BIGINT       DEFAULT NULL COMMENT '更新人',
    updated_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                                    ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_item_category_code (category_code),
    KEY idx_gad_item_category_parent (parent_id, sort_order),
    KEY idx_gad_item_category_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD行政物品分类';

CREATE TABLE IF NOT EXISTS gad_item (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '所属公司ID',
    category_id         BIGINT       NOT NULL COMMENT '行政物品分类ID',
    item_code           VARCHAR(64)  NOT NULL COMMENT '行政物品编码',
    item_name           VARCHAR(200) NOT NULL COMMENT '行政物品名称',
    specification       VARCHAR(300) DEFAULT NULL COMMENT '规格型号',
    brand               VARCHAR(100) DEFAULT NULL COMMENT '品牌',
    unit_code           VARCHAR(32)  NOT NULL COMMENT '计量单位编码',
    item_type           VARCHAR(32)  NOT NULL DEFAULT 'CONSUMABLE'
                                    COMMENT 'CONSUMABLE/DURABLE/OTHER',
    inventory_control   TINYINT      NOT NULL DEFAULT 1 COMMENT '是否库存管理',
    lot_control         TINYINT      NOT NULL DEFAULT 0 COMMENT '是否批次管理',
    quality_control     TINYINT      NOT NULL DEFAULT 0 COMMENT '是否需要质量验收',
    min_stock_qty       DECIMAL(20,6) DEFAULT NULL COMMENT '最低库存',
    max_stock_qty       DECIMAL(20,6) DEFAULT NULL COMMENT '最高库存',
    safety_stock_qty    DECIMAL(20,6) DEFAULT NULL COMMENT '安全库存',
    default_price       DECIMAL(20,6) DEFAULT NULL COMMENT '参考单价',
    currency_code       CHAR(3)      DEFAULT NULL COMMENT '参考币种',
    description         VARCHAR(1000) DEFAULT NULL COMMENT '物品说明',
    status              VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE'
                                    COMMENT 'ACTIVE/DISABLED',
    version_no          INT          NOT NULL DEFAULT 1 COMMENT '档案版本',
    created_by          BIGINT       DEFAULT NULL COMMENT '创建人',
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_by          BIGINT       DEFAULT NULL COMMENT '更新人',
    updated_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                                    ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_item_company_code (company_id, item_code),
    KEY idx_gad_item_category (company_id, category_id, status),
    KEY idx_gad_item_name (company_id, item_name),
    KEY idx_gad_item_status (company_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD行政物品档案';

CREATE TABLE IF NOT EXISTS gad_item_supplier (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '所属公司ID',
    item_id             BIGINT       NOT NULL COMMENT '行政物品ID',
    supplier_id         BIGINT       NOT NULL COMMENT '供应商模块供应商ID',
    supplier_item_code  VARCHAR(100) DEFAULT NULL COMMENT '供应商物品编码',
    supplier_item_name  VARCHAR(200) DEFAULT NULL COMMENT '供应商物品名称',
    quoted_price        DECIMAL(20,6) DEFAULT NULL COMMENT '参考报价',
    currency_code       CHAR(3)      DEFAULT NULL COMMENT '报价币种',
    lead_time_days      INT          DEFAULT NULL COMMENT '参考交期天数',
    is_preferred        TINYINT      NOT NULL DEFAULT 0 COMMENT '是否优选供应商',
    status              VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE'
                                    COMMENT 'ACTIVE/DISABLED',
    effective_from      DATE         DEFAULT NULL COMMENT '生效日期',
    effective_to        DATE         DEFAULT NULL COMMENT '失效日期',
    created_by          BIGINT       DEFAULT NULL COMMENT '创建人',
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_by          BIGINT       DEFAULT NULL COMMENT '更新人',
    updated_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                                    ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_item_supplier (company_id, item_id, supplier_id),
    KEY idx_gad_item_supplier_supplier (supplier_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD行政物品供应商关联';

CREATE TABLE IF NOT EXISTS gad_purchase_request (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '申请公司ID',
    request_no          VARCHAR(64)  NOT NULL COMMENT '采购申请单号',
    request_date        DATE         NOT NULL COMMENT '申请日期',
    applicant_id        BIGINT       NOT NULL COMMENT '申请人ID',
    applicant_dept_id   BIGINT       DEFAULT NULL COMMENT '申请部门ID',
    request_reason      VARCHAR(1000) NOT NULL COMMENT '采购原因',
    required_date       DATE         DEFAULT NULL COMMENT '期望到货日期',
    priority            VARCHAR(20)  NOT NULL DEFAULT 'NORMAL'
                                    COMMENT 'LOW/NORMAL/HIGH/URGENT',
    estimated_amount    DECIMAL(20,6) DEFAULT NULL COMMENT '预估金额',
    currency_code       CHAR(3)      DEFAULT NULL COMMENT '币种',
    status              VARCHAR(24)  NOT NULL DEFAULT 'DRAFT'
                                    COMMENT 'DRAFT/SUBMITTED/APPROVED/REJECTED/RETURNED/CANCELLED/ORDERING/PARTIAL_RECEIVED/COMPLETED',
    submitted_by        BIGINT       DEFAULT NULL COMMENT '提交人',
    submitted_at        DATETIME(3)     DEFAULT NULL COMMENT '提交时间',
    reviewer_id         BIGINT       DEFAULT NULL COMMENT '人工审核人',
    reviewed_at         DATETIME(3)     DEFAULT NULL COMMENT '审核时间',
    review_result       VARCHAR(20)  DEFAULT NULL COMMENT 'APPROVED/REJECTED/RETURNED',
    review_comment      VARCHAR(1000) DEFAULT NULL COMMENT '审核意见',
    cancelled_by        BIGINT       DEFAULT NULL COMMENT '取消人',
    cancelled_at        DATETIME(3)     DEFAULT NULL COMMENT '取消时间',
    cancel_reason       VARCHAR(500) DEFAULT NULL COMMENT '取消原因',
    remark              VARCHAR(500) DEFAULT NULL COMMENT '备注',
    created_by          BIGINT       DEFAULT NULL COMMENT '创建人',
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_by          BIGINT       DEFAULT NULL COMMENT '更新人',
    updated_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                                    ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_purchase_request_no (company_id, request_no),
    KEY idx_gad_purchase_request_status (company_id, status, request_date),
    KEY idx_gad_purchase_request_applicant (applicant_id, request_date),
    KEY idx_gad_purchase_request_dept (company_id, applicant_dept_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD行政采购申请单';

CREATE TABLE IF NOT EXISTS gad_purchase_request_line (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    request_id          BIGINT       NOT NULL COMMENT '采购申请单ID',
    line_no             INT          NOT NULL COMMENT '行号',
    item_id             BIGINT       NOT NULL COMMENT '行政物品ID',
    item_code_snapshot  VARCHAR(64)  NOT NULL COMMENT '物品编码快照',
    item_name_snapshot  VARCHAR(200) NOT NULL COMMENT '物品名称快照',
    specification_snapshot VARCHAR(300) DEFAULT NULL COMMENT '规格快照',
    unit_code           VARCHAR(32)  NOT NULL COMMENT '单位快照',
    requested_qty       DECIMAL(20,6) NOT NULL COMMENT '申请数量',
    approved_qty        DECIMAL(20,6) DEFAULT NULL COMMENT '批准数量',
    estimated_price     DECIMAL(20,6) DEFAULT NULL COMMENT '预估单价',
    estimated_amount    DECIMAL(20,6) DEFAULT NULL COMMENT '预估金额',
    preferred_supplier_id BIGINT     DEFAULT NULL COMMENT '建议供应商ID',
    purchase_order_ref  VARCHAR(64)  DEFAULT NULL COMMENT '采购模块订单号引用',
    purchase_order_id   BIGINT       DEFAULT NULL COMMENT '采购模块订单ID引用',
    ordered_qty         DECIMAL(20,6) NOT NULL DEFAULT 0 COMMENT '已下单数量快照',
    received_qty        DECIMAL(20,6) NOT NULL DEFAULT 0 COMMENT '已验收数量',
    delivered_qty       DECIMAL(20,6) NOT NULL DEFAULT 0 COMMENT '直接交付数量',
    line_status         VARCHAR(24)  NOT NULL DEFAULT 'PENDING'
                                    COMMENT 'PENDING/ORDERED/PARTIAL/COMPLETED/CANCELLED',
    remark              VARCHAR(500) DEFAULT NULL COMMENT '备注',
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                                    ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_purchase_request_line (request_id, line_no),
    KEY idx_gad_purchase_request_line_item (item_id),
    KEY idx_gad_purchase_request_line_order (purchase_order_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD行政采购申请明细';

CREATE TABLE IF NOT EXISTS gad_purchase_order_link (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '所属公司ID',
    request_id          BIGINT       NOT NULL COMMENT 'GAD采购申请单ID',
    request_line_id     BIGINT       NOT NULL COMMENT 'GAD采购申请明细ID',
    purchase_order_id   BIGINT       NOT NULL COMMENT '采购模块订单ID',
    purchase_order_no   VARCHAR(64)  NOT NULL COMMENT '采购订单号快照',
    purchase_order_line_id BIGINT    DEFAULT NULL COMMENT '采购订单明细ID',
    supplier_id         BIGINT       DEFAULT NULL COMMENT '供应商模块供应商ID',
    ordered_qty         DECIMAL(20,6) NOT NULL COMMENT '订单数量',
    order_status        VARCHAR(24)  DEFAULT NULL COMMENT '采购模块订单状态快照',
    source_event_id     VARCHAR(100) DEFAULT NULL COMMENT '来源事件标识',
    linked_at           DATETIME(3)     NOT NULL COMMENT '关联时间',
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_purchase_order_link_line
        (request_line_id, purchase_order_id, purchase_order_line_id),
    KEY idx_gad_purchase_order_link_order (purchase_order_id, purchase_order_no),
    KEY idx_gad_purchase_order_link_request (company_id, request_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD采购申请与采购订单关联';

CREATE TABLE IF NOT EXISTS gad_receipt (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '所属公司ID',
    receipt_no          VARCHAR(64)  NOT NULL COMMENT '验收单号',
    receipt_date        DATETIME(3)     NOT NULL COMMENT '到货日期',
    source_type         VARCHAR(24)  NOT NULL COMMENT 'PURCHASE/TRANSFER/OTHER',
    purchase_order_id   BIGINT       DEFAULT NULL COMMENT '采购模块订单ID',
    purchase_order_no   VARCHAR(64)  DEFAULT NULL COMMENT '采购订单号快照',
    supplier_id         BIGINT       DEFAULT NULL COMMENT '供应商模块供应商ID',
    receiver_id         BIGINT       NOT NULL COMMENT '收货人',
    receiver_dept_id    BIGINT       DEFAULT NULL COMMENT '收货部门',
    receipt_type        VARCHAR(24)  NOT NULL DEFAULT 'WAREHOUSE'
                                    COMMENT 'WAREHOUSE/DIRECT_DELIVERY/MIXED',
    status              VARCHAR(24)  NOT NULL DEFAULT 'DRAFT'
                                    COMMENT 'DRAFT/SUBMITTED/ACCEPTED/REJECTED/CANCELLED',
    submitted_by        BIGINT       DEFAULT NULL COMMENT '提交人',
    submitted_at        DATETIME(3)     DEFAULT NULL COMMENT '提交时间',
    inspector_id        BIGINT       DEFAULT NULL COMMENT '验收人',
    inspected_at        DATETIME(3)     DEFAULT NULL COMMENT '验收时间',
    review_result       VARCHAR(20)  DEFAULT NULL COMMENT 'ACCEPTED/REJECTED/PARTIAL',
    review_comment      VARCHAR(1000) DEFAULT NULL COMMENT '验收意见',
    total_qty           DECIMAL(20,6) NOT NULL DEFAULT 0 COMMENT '到货总数量',
    accepted_qty        DECIMAL(20,6) NOT NULL DEFAULT 0 COMMENT '合格数量',
    rejected_qty        DECIMAL(20,6) NOT NULL DEFAULT 0 COMMENT '不合格数量',
    remark              VARCHAR(500) DEFAULT NULL COMMENT '备注',
    created_by          BIGINT       DEFAULT NULL COMMENT '创建人',
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_by          BIGINT       DEFAULT NULL COMMENT '更新人',
    updated_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                                    ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_receipt_no (company_id, receipt_no),
    KEY idx_gad_receipt_order (purchase_order_id),
    KEY idx_gad_receipt_status (company_id, status, receipt_date),
    KEY idx_gad_receipt_supplier (supplier_id, receipt_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD行政物品到货验收单';

CREATE TABLE IF NOT EXISTS gad_receipt_line (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    receipt_id          BIGINT       NOT NULL COMMENT '验收单ID',
    line_no             INT          NOT NULL COMMENT '行号',
    request_line_id     BIGINT       DEFAULT NULL COMMENT '采购申请明细ID',
    purchase_order_line_id BIGINT    DEFAULT NULL COMMENT '采购订单明细ID',
    item_id             BIGINT       NOT NULL COMMENT '行政物品ID',
    item_code_snapshot  VARCHAR(64)  NOT NULL COMMENT '物品编码快照',
    item_name_snapshot  VARCHAR(200) NOT NULL COMMENT '物品名称快照',
    unit_code           VARCHAR(32)  NOT NULL COMMENT '单位快照',
    ordered_qty         DECIMAL(20,6) DEFAULT NULL COMMENT '订单数量',
    received_qty        DECIMAL(20,6) NOT NULL COMMENT '实收数量',
    accepted_qty        DECIMAL(20,6) NOT NULL DEFAULT 0 COMMENT '合格数量',
    rejected_qty        DECIMAL(20,6) NOT NULL DEFAULT 0 COMMENT '不合格数量',
    inventory_qty       DECIMAL(20,6) NOT NULL DEFAULT 0 COMMENT '入库数量',
    direct_delivery_qty DECIMAL(20,6) NOT NULL DEFAULT 0 COMMENT '直接交付数量',
    unit_price          DECIMAL(20,6) DEFAULT NULL COMMENT '验收单价',
    amount              DECIMAL(20,6) DEFAULT NULL COMMENT '验收金额',
    lot_no              VARCHAR(100) NOT NULL DEFAULT '' COMMENT '批次号，无批次时为空字符串',
    quality_result      VARCHAR(20)  DEFAULT NULL COMMENT 'QUALIFIED/UNQUALIFIED/WAIVED',
    disposition         VARCHAR(24)  NOT NULL DEFAULT 'WAREHOUSE'
                                    COMMENT 'WAREHOUSE/DIRECT_DELIVERY/REJECTED',
    target_location_id  BIGINT       DEFAULT NULL COMMENT '目标md_location地点ID',
    delivery_employee_id BIGINT      DEFAULT NULL COMMENT '直接交付接收员工ID',
    delivery_dept_id    BIGINT       DEFAULT NULL COMMENT '直接交付部门ID',
    remark              VARCHAR(500) DEFAULT NULL COMMENT '备注',
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_receipt_line (receipt_id, line_no),
    KEY idx_gad_receipt_line_item (item_id),
    KEY idx_gad_receipt_line_request (request_line_id),
    KEY idx_gad_receipt_line_order (purchase_order_line_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD行政物品验收明细';

CREATE TABLE IF NOT EXISTS gad_stock_inbound (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '所属公司ID',
    inbound_no          VARCHAR(64)  NOT NULL COMMENT '入库单号',
    receipt_id          BIGINT       NOT NULL COMMENT '来源验收单ID',
    inbound_date        DATETIME(3)     NOT NULL COMMENT '入库时间',
    status              VARCHAR(24)  NOT NULL DEFAULT 'DRAFT'
                                    COMMENT 'DRAFT/CONFIRMED/CANCELLED/REVERSED',
    operator_id         BIGINT       NOT NULL COMMENT '入库操作人',
    confirmed_by        BIGINT       DEFAULT NULL COMMENT '确认人',
    confirmed_at        DATETIME(3)     DEFAULT NULL COMMENT '确认时间',
    total_qty           DECIMAL(20,6) NOT NULL DEFAULT 0 COMMENT '入库总数量',
    remark              VARCHAR(500) DEFAULT NULL COMMENT '备注',
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_stock_inbound_no (company_id, inbound_no),
    UNIQUE KEY uk_gad_stock_inbound_receipt (company_id, receipt_id),
    KEY idx_gad_stock_inbound_date (company_id, inbound_date, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD行政物品入库单';

CREATE TABLE IF NOT EXISTS gad_stock_inbound_line (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    inbound_id          BIGINT       NOT NULL COMMENT '入库单ID',
    receipt_line_id     BIGINT       NOT NULL COMMENT '验收明细ID',
    line_no             INT          NOT NULL COMMENT '行号',
    item_id             BIGINT       NOT NULL COMMENT '行政物品ID',
    location_id         BIGINT       DEFAULT NULL COMMENT '库存地点md_location.id',
    lot_no              VARCHAR(100) NOT NULL DEFAULT '' COMMENT '批次号',
    inbound_qty         DECIMAL(20,6) NOT NULL COMMENT '入库数量',
    unit_code           VARCHAR(32)  NOT NULL COMMENT '单位快照',
    unit_cost           DECIMAL(20,6) DEFAULT NULL COMMENT '单位成本',
    amount              DECIMAL(20,6) DEFAULT NULL COMMENT '入库金额',
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_stock_inbound_line (inbound_id, line_no),
    UNIQUE KEY uk_gad_stock_inbound_receipt_line (receipt_line_id),
    KEY idx_gad_stock_inbound_line_stock (item_id, location_id, lot_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD行政物品入库明细';

CREATE TABLE IF NOT EXISTS gad_stock_balance (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '所属公司ID',
    item_id             BIGINT       NOT NULL COMMENT '行政物品ID',
    location_id         BIGINT       DEFAULT NULL COMMENT '库存地点md_location.id',
    lot_no              VARCHAR(100) NOT NULL DEFAULT '' COMMENT '批次号',
    unit_code           VARCHAR(32)  NOT NULL COMMENT '计量单位',
    on_hand_qty         DECIMAL(20,6) NOT NULL DEFAULT 0 COMMENT '现存数量',
    reserved_qty        DECIMAL(20,6) NOT NULL DEFAULT 0 COMMENT '预留数量',
    frozen_qty          DECIMAL(20,6) NOT NULL DEFAULT 0 COMMENT '冻结数量',
    available_qty       DECIMAL(20,6) NOT NULL DEFAULT 0 COMMENT '可用数量',
    average_unit_cost   DECIMAL(20,6) DEFAULT NULL COMMENT '移动平均单位成本',
    inventory_amount    DECIMAL(20,6) NOT NULL DEFAULT 0 COMMENT '库存金额',
    version_no          BIGINT       NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    last_transaction_at DATETIME(3)     DEFAULT NULL COMMENT '最后库存变动时间',
    updated_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                                    ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_stock_balance_dimension
        (company_id, item_id, location_id, lot_no),
    KEY idx_gad_stock_balance_item (company_id, item_id),
    KEY idx_gad_stock_balance_location (company_id, location_id),
    KEY idx_gad_stock_balance_available (company_id, available_qty)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD行政库存余额';

CREATE TABLE IF NOT EXISTS gad_stock_transaction (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '所属公司ID',
    transaction_no      VARCHAR(64)  NOT NULL COMMENT '库存流水编号',
    transaction_type    VARCHAR(32)  NOT NULL COMMENT 'INBOUND/ISSUE/RETURN/TRANSFER_IN/TRANSFER_OUT/COUNT_GAIN/COUNT_LOSS/SCRAP/REVERSAL/ADJUSTMENT',
    business_type       VARCHAR(32)  NOT NULL COMMENT '来源业务类型',
    business_id         BIGINT       NOT NULL COMMENT '来源业务ID',
    business_line_id    BIGINT       DEFAULT NULL COMMENT '来源业务明细ID',
    item_id             BIGINT       NOT NULL COMMENT '行政物品ID',
    location_id         BIGINT       DEFAULT NULL COMMENT '库存地点md_location.id',
    lot_no              VARCHAR(100) NOT NULL DEFAULT '' COMMENT '批次号',
    direction           VARCHAR(8)   NOT NULL COMMENT 'IN/OUT',
    quantity            DECIMAL(20,6) NOT NULL COMMENT '变动数量，正数',
    unit_code           VARCHAR(32)  NOT NULL COMMENT '单位快照',
    unit_cost           DECIMAL(20,6) DEFAULT NULL COMMENT '单位成本',
    amount              DECIMAL(20,6) DEFAULT NULL COMMENT '变动金额',
    balance_before      DECIMAL(20,6) DEFAULT NULL COMMENT '变动前数量',
    balance_after       DECIMAL(20,6) DEFAULT NULL COMMENT '变动后数量',
    reversal_of_id      BIGINT       DEFAULT NULL COMMENT '被冲销流水ID',
    idempotency_key     VARCHAR(128) NOT NULL COMMENT '业务幂等标识',
    transaction_at      DATETIME(3)     NOT NULL COMMENT '业务发生时间',
    operator_id         BIGINT       NOT NULL COMMENT '操作人',
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_stock_transaction_no (company_id, transaction_no),
    UNIQUE KEY uk_gad_stock_transaction_idempotency (company_id, idempotency_key),
    KEY idx_gad_stock_transaction_stock
        (company_id, item_id, location_id, lot_no, transaction_at),
    KEY idx_gad_stock_transaction_business
        (company_id, business_type, business_id, business_line_id),
    KEY idx_gad_stock_transaction_reversal (reversal_of_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD行政库存流水';

CREATE TABLE IF NOT EXISTS gad_stock_issue (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '所属公司ID',
    issue_no            VARCHAR(64)  NOT NULL COMMENT '领用单号',
    issue_date          DATETIME(3)     NOT NULL COMMENT '领用日期',
    issue_type          VARCHAR(24)  NOT NULL DEFAULT 'DEPARTMENT'
                                    COMMENT 'DEPARTMENT/PERSONAL/PUBLIC_AREA/OTHER',
    applicant_id        BIGINT       NOT NULL COMMENT '申请人',
    applicant_dept_id   BIGINT       DEFAULT NULL COMMENT '申请部门',
    recipient_id        BIGINT       DEFAULT NULL COMMENT '实际领用人',
    recipient_dept_id   BIGINT       DEFAULT NULL COMMENT '实际领用部门',
    target_location_id  BIGINT       DEFAULT NULL COMMENT '使用地点md_location.id',
    purpose             VARCHAR(1000) NOT NULL COMMENT '领用用途',
    status              VARCHAR(24)  NOT NULL DEFAULT 'DRAFT'
                                    COMMENT 'DRAFT/SUBMITTED/APPROVED/REJECTED/ISSUED/CANCELLED/REVERSED',
    submitted_by        BIGINT       DEFAULT NULL COMMENT '提交人',
    submitted_at        DATETIME(3)     DEFAULT NULL COMMENT '提交时间',
    reviewer_id         BIGINT       DEFAULT NULL COMMENT '人工审核人',
    reviewed_at         DATETIME(3)     DEFAULT NULL COMMENT '审核时间',
    review_result       VARCHAR(20)  DEFAULT NULL COMMENT 'APPROVED/REJECTED/RETURNED',
    review_comment      VARCHAR(1000) DEFAULT NULL COMMENT '审核意见',
    issued_by           BIGINT       DEFAULT NULL COMMENT '发放人',
    issued_at           DATETIME(3)     DEFAULT NULL COMMENT '发放时间',
    cancelled_by        BIGINT       DEFAULT NULL COMMENT '取消人',
    cancelled_at        DATETIME(3)     DEFAULT NULL COMMENT '取消时间',
    cancel_reason       VARCHAR(500) DEFAULT NULL COMMENT '取消原因',
    remark              VARCHAR(500) DEFAULT NULL COMMENT '备注',
    created_by          BIGINT       DEFAULT NULL COMMENT '创建人',
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_by          BIGINT       DEFAULT NULL COMMENT '更新人',
    updated_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                                    ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_stock_issue_no (company_id, issue_no),
    KEY idx_gad_stock_issue_status (company_id, status, issue_date),
    KEY idx_gad_stock_issue_applicant (applicant_id, issue_date),
    KEY idx_gad_stock_issue_recipient (recipient_id, issue_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD行政物品领用单';

CREATE TABLE IF NOT EXISTS gad_stock_issue_line (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    issue_id            BIGINT       NOT NULL COMMENT '领用单ID',
    line_no             INT          NOT NULL COMMENT '行号',
    item_id             BIGINT       NOT NULL COMMENT '行政物品ID',
    item_code_snapshot  VARCHAR(64)  NOT NULL COMMENT '物品编码快照',
    item_name_snapshot  VARCHAR(200) NOT NULL COMMENT '物品名称快照',
    location_id         BIGINT       DEFAULT NULL COMMENT '出库地点md_location.id',
    lot_no              VARCHAR(100) NOT NULL DEFAULT '' COMMENT '批次号',
    unit_code           VARCHAR(32)  NOT NULL COMMENT '单位快照',
    requested_qty       DECIMAL(20,6) NOT NULL COMMENT '申请数量',
    approved_qty        DECIMAL(20,6) DEFAULT NULL COMMENT '批准数量',
    issued_qty          DECIMAL(20,6) NOT NULL DEFAULT 0 COMMENT '实际发放数量',
    returned_qty        DECIMAL(20,6) NOT NULL DEFAULT 0 COMMENT '已退回数量',
    unit_cost           DECIMAL(20,6) DEFAULT NULL COMMENT '出库成本快照',
    line_status         VARCHAR(24)  NOT NULL DEFAULT 'PENDING'
                                    COMMENT 'PENDING/ISSUED/PARTIAL/CLOSED/CANCELLED',
    remark              VARCHAR(500) DEFAULT NULL COMMENT '备注',
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                                    ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_stock_issue_line (issue_id, line_no),
    KEY idx_gad_stock_issue_line_item (item_id, location_id, lot_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD行政物品领用明细';

CREATE TABLE IF NOT EXISTS gad_stock_return (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '所属公司ID',
    return_no           VARCHAR(64)  NOT NULL COMMENT '退库单号',
    return_date         DATETIME(3)     NOT NULL COMMENT '退库日期',
    issue_id            BIGINT       NOT NULL COMMENT '原领用单ID',
    returner_id         BIGINT       NOT NULL COMMENT '退回人',
    return_reason       VARCHAR(1000) NOT NULL COMMENT '退库原因',
    status              VARCHAR(24)  NOT NULL DEFAULT 'DRAFT'
                                    COMMENT 'DRAFT/SUBMITTED/CONFIRMED/REJECTED/CANCELLED/REVERSED',
    reviewer_id         BIGINT       DEFAULT NULL COMMENT '验收/审核人',
    reviewed_at         DATETIME(3)     DEFAULT NULL COMMENT '审核时间',
    review_result       VARCHAR(20)  DEFAULT NULL COMMENT 'ACCEPTED/REJECTED/PARTIAL',
    review_comment      VARCHAR(1000) DEFAULT NULL COMMENT '审核意见',
    confirmed_by        BIGINT       DEFAULT NULL COMMENT '确认入库人',
    confirmed_at        DATETIME(3)     DEFAULT NULL COMMENT '确认时间',
    remark              VARCHAR(500) DEFAULT NULL COMMENT '备注',
    created_by          BIGINT       DEFAULT NULL COMMENT '创建人',
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_stock_return_no (company_id, return_no),
    KEY idx_gad_stock_return_issue (issue_id),
    KEY idx_gad_stock_return_status (company_id, status, return_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD行政物品退库单';

CREATE TABLE IF NOT EXISTS gad_stock_return_line (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    return_id           BIGINT       NOT NULL COMMENT '退库单ID',
    line_no             INT          NOT NULL COMMENT '行号',
    issue_line_id       BIGINT       NOT NULL COMMENT '原领用明细ID',
    item_id             BIGINT       NOT NULL COMMENT '行政物品ID',
    location_id         BIGINT       NOT NULL COMMENT '退回库存地点',
    lot_no              VARCHAR(100) NOT NULL DEFAULT '' COMMENT '批次号',
    unit_code           VARCHAR(32)  NOT NULL COMMENT '单位快照',
    returned_qty        DECIMAL(20,6) NOT NULL COMMENT '申请退回数量',
    accepted_qty        DECIMAL(20,6) NOT NULL DEFAULT 0 COMMENT '验收合格数量',
    rejected_qty        DECIMAL(20,6) NOT NULL DEFAULT 0 COMMENT '拒收数量',
    quality_condition   VARCHAR(24)  DEFAULT NULL COMMENT 'GOOD/DAMAGED/OPENED/OTHER',
    remark              VARCHAR(500) DEFAULT NULL COMMENT '备注',
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_stock_return_line (return_id, line_no),
    KEY idx_gad_stock_return_issue_line (issue_line_id),
    KEY idx_gad_stock_return_item (item_id, location_id, lot_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD行政物品退库明细';

CREATE TABLE IF NOT EXISTS gad_stock_transfer (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '所属公司ID',
    transfer_no         VARCHAR(64)  NOT NULL COMMENT '调拨单号',
    transfer_date       DATETIME(3)     NOT NULL COMMENT '调拨日期',
    source_location_id  BIGINT       DEFAULT NULL COMMENT '调出地点md_location.id',
    target_location_id  BIGINT       DEFAULT NULL COMMENT '调入地点md_location.id',
    applicant_id        BIGINT       NOT NULL COMMENT '申请人',
    transfer_reason     VARCHAR(1000) NOT NULL COMMENT '调拨原因',
    status              VARCHAR(24)  NOT NULL DEFAULT 'DRAFT'
                                    COMMENT 'DRAFT/SUBMITTED/APPROVED/REJECTED/IN_TRANSIT/COMPLETED/CANCELLED/REVERSED',
    submitted_at        DATETIME(3)     DEFAULT NULL COMMENT '提交时间',
    reviewer_id         BIGINT       DEFAULT NULL COMMENT '人工审核人',
    reviewed_at         DATETIME(3)     DEFAULT NULL COMMENT '审核时间',
    review_result       VARCHAR(20)  DEFAULT NULL COMMENT 'APPROVED/REJECTED',
    review_comment      VARCHAR(1000) DEFAULT NULL COMMENT '审核意见',
    shipped_by          BIGINT       DEFAULT NULL COMMENT '调出确认人',
    shipped_at          DATETIME(3)     DEFAULT NULL COMMENT '调出确认时间',
    received_by         BIGINT       DEFAULT NULL COMMENT '调入确认人',
    received_at         DATETIME(3)     DEFAULT NULL COMMENT '调入确认时间',
    remark              VARCHAR(500) DEFAULT NULL COMMENT '备注',
    created_by          BIGINT       DEFAULT NULL COMMENT '创建人',
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_by          BIGINT       DEFAULT NULL COMMENT '更新人',
    updated_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                                    ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_stock_transfer_no (company_id, transfer_no),
    KEY idx_gad_stock_transfer_status (company_id, status, transfer_date),
    KEY idx_gad_stock_transfer_location (source_location_id, target_location_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD行政库存调拨单';

CREATE TABLE IF NOT EXISTS gad_stock_transfer_line (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    transfer_id         BIGINT       NOT NULL COMMENT '调拨单ID',
    line_no             INT          NOT NULL COMMENT '行号',
    item_id             BIGINT       NOT NULL COMMENT '行政物品ID',
    lot_no              VARCHAR(100) NOT NULL DEFAULT '' COMMENT '批次号',
    unit_code           VARCHAR(32)  NOT NULL COMMENT '单位快照',
    transfer_qty        DECIMAL(20,6) NOT NULL COMMENT '计划调拨数量',
    shipped_qty         DECIMAL(20,6) NOT NULL DEFAULT 0 COMMENT '实际调出数量',
    received_qty        DECIMAL(20,6) NOT NULL DEFAULT 0 COMMENT '实际调入数量',
    unit_cost           DECIMAL(20,6) DEFAULT NULL COMMENT '成本快照',
    line_status         VARCHAR(24)  NOT NULL DEFAULT 'PENDING'
                                    COMMENT 'PENDING/SHIPPED/PARTIAL/RECEIVED/CANCELLED',
    remark              VARCHAR(500) DEFAULT NULL COMMENT '备注',
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                                    ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_stock_transfer_line (transfer_id, line_no),
    KEY idx_gad_stock_transfer_line_item (item_id, lot_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD行政库存调拨明细';

CREATE TABLE IF NOT EXISTS gad_stock_count (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '所属公司ID',
    count_no            VARCHAR(64)  NOT NULL COMMENT '盘点单号',
    count_type          VARCHAR(24)  NOT NULL COMMENT 'PERIODIC/TEMPORARY/SPOT',
    count_scope         VARCHAR(24)  NOT NULL DEFAULT 'LOCATION'
                                    COMMENT 'COMPANY/LOCATION/CATEGORY/ITEM',
    location_id         BIGINT       DEFAULT NULL COMMENT '盘点地点',
    category_id         BIGINT       DEFAULT NULL COMMENT '盘点分类',
    planned_at          DATETIME(3)     NOT NULL COMMENT '计划盘点时间',
    snapshot_at         DATETIME(3)     DEFAULT NULL COMMENT '库存冻结快照时间',
    status              VARCHAR(24)  NOT NULL DEFAULT 'DRAFT'
                                    COMMENT 'DRAFT/RELEASED/COUNTING/SUBMITTED/APPROVED/REJECTED/POSTED/CANCELLED',
    freeze_stock        TINYINT      NOT NULL DEFAULT 1 COMMENT '盘点期间是否冻结范围内库存',
    owner_id            BIGINT       DEFAULT NULL COMMENT '盘点负责人',
    submitted_by        BIGINT       DEFAULT NULL COMMENT '盘点提交人',
    submitted_at        DATETIME(3)     DEFAULT NULL COMMENT '提交时间',
    reviewer_id         BIGINT       DEFAULT NULL COMMENT '人工审核人',
    reviewed_at         DATETIME(3)     DEFAULT NULL COMMENT '审核时间',
    review_result       VARCHAR(20)  DEFAULT NULL COMMENT 'APPROVED/REJECTED',
    review_comment      VARCHAR(1000) DEFAULT NULL COMMENT '审核意见',
    posted_at           DATETIME(3)     DEFAULT NULL COMMENT '差异过账时间',
    remark              VARCHAR(500) DEFAULT NULL COMMENT '备注',
    created_by          BIGINT       DEFAULT NULL COMMENT '创建人',
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                                    ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_stock_count_no (company_id, count_no),
    KEY idx_gad_stock_count_status (company_id, status, planned_at),
    KEY idx_gad_stock_count_location (company_id, location_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD行政库存盘点单';

CREATE TABLE IF NOT EXISTS gad_stock_count_line (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    count_id            BIGINT       NOT NULL COMMENT '盘点单ID',
    line_no             INT          NOT NULL COMMENT '行号',
    item_id             BIGINT       NOT NULL COMMENT '行政物品ID',
    location_id         BIGINT       NOT NULL COMMENT '库存地点',
    lot_no              VARCHAR(100) NOT NULL DEFAULT '' COMMENT '批次号',
    unit_code           VARCHAR(32)  NOT NULL COMMENT '单位快照',
    book_qty            DECIMAL(20,6) NOT NULL COMMENT '盘点快照账面数量',
    counted_qty         DECIMAL(20,6) DEFAULT NULL COMMENT '实盘数量',
    difference_qty      DECIMAL(20,6) DEFAULT NULL COMMENT '盘点差异数量',
    difference_reason  VARCHAR(1000) DEFAULT NULL COMMENT '差异原因',
    counter_id          BIGINT       DEFAULT NULL COMMENT '盘点人',
    counted_at          DATETIME(3)     DEFAULT NULL COMMENT '实盘时间',
    recount_qty         DECIMAL(20,6) DEFAULT NULL COMMENT '复盘数量',
    recounter_id        BIGINT       DEFAULT NULL COMMENT '复盘人',
    recounted_at        DATETIME(3)     DEFAULT NULL COMMENT '复盘时间',
    line_status         VARCHAR(24)  NOT NULL DEFAULT 'PENDING'
                                    COMMENT 'PENDING/COUNTED/RECOUNTED/CONFIRMED/POSTED',
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                                    ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_stock_count_line (count_id, line_no),
    KEY idx_gad_stock_count_line_item (item_id, location_id, lot_no),
    KEY idx_gad_stock_count_line_status (count_id, line_status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD行政库存盘点明细';

CREATE TABLE IF NOT EXISTS gad_stock_freeze (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '所属公司ID',
    freeze_no           VARCHAR(64)  NOT NULL COMMENT '冻结记录编号',
    item_id             BIGINT       NOT NULL COMMENT '行政物品ID',
    location_id         BIGINT       NOT NULL COMMENT '库存地点',
    lot_no              VARCHAR(100) NOT NULL DEFAULT '' COMMENT '批次号',
    freeze_qty          DECIMAL(20,6) NOT NULL COMMENT '冻结数量',
    source_type         VARCHAR(32)  NOT NULL COMMENT 'COUNT/QUALITY/EXCEPTION/MANUAL/OTHER',
    source_business_id  BIGINT       DEFAULT NULL COMMENT '来源业务ID',
    freeze_reason       VARCHAR(1000) NOT NULL COMMENT '冻结原因',
    status              VARCHAR(20)  NOT NULL DEFAULT 'FROZEN'
                                    COMMENT 'FROZEN/RELEASED/CANCELLED',
    frozen_by           BIGINT       NOT NULL COMMENT '冻结操作人',
    frozen_at           DATETIME(3)     NOT NULL COMMENT '冻结时间',
    released_by         BIGINT       DEFAULT NULL COMMENT '解冻操作人',
    released_at         DATETIME(3)     DEFAULT NULL COMMENT '解冻时间',
    release_reason      VARCHAR(1000) DEFAULT NULL COMMENT '解冻原因',
    reviewer_id         BIGINT       DEFAULT NULL COMMENT '独立复核人',
    reviewed_at         DATETIME(3)     DEFAULT NULL COMMENT '复核时间',
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_stock_freeze_no (company_id, freeze_no),
    KEY idx_gad_stock_freeze_dimension (company_id, item_id, location_id, lot_no, status),
    KEY idx_gad_stock_freeze_source (source_type, source_business_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD行政库存冻结记录';

CREATE TABLE IF NOT EXISTS gad_stock_scrap (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '所属公司ID',
    scrap_no            VARCHAR(64)  NOT NULL COMMENT '报废单号',
    scrap_date          DATETIME(3)     NOT NULL COMMENT '报废申请日期',
    applicant_id        BIGINT       NOT NULL COMMENT '申请人',
    scrap_reason        VARCHAR(1000) NOT NULL COMMENT '报废原因',
    disposal_method     VARCHAR(32)  DEFAULT NULL COMMENT 'DISCARD/RECYCLE/OTHER',
    status              VARCHAR(24)  NOT NULL DEFAULT 'DRAFT'
                                    COMMENT 'DRAFT/SUBMITTED/APPROVED/REJECTED/POSTED/CANCELLED/REVERSED',
    submitted_at        DATETIME(3)     DEFAULT NULL COMMENT '提交时间',
    reviewer_id         BIGINT       DEFAULT NULL COMMENT '人工审核人',
    reviewed_at         DATETIME(3)     DEFAULT NULL COMMENT '审核时间',
    review_result       VARCHAR(20)  DEFAULT NULL COMMENT 'APPROVED/REJECTED',
    review_comment      VARCHAR(1000) DEFAULT NULL COMMENT '审核意见',
    confirmed_by        BIGINT       DEFAULT NULL COMMENT '报废确认人',
    confirmed_at        DATETIME(3)     DEFAULT NULL COMMENT '报废确认时间',
    remark              VARCHAR(500) DEFAULT NULL COMMENT '备注',
    created_by          BIGINT       DEFAULT NULL COMMENT '创建人',
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_stock_scrap_no (company_id, scrap_no),
    KEY idx_gad_stock_scrap_status (company_id, status, scrap_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD行政物品报废单';

CREATE TABLE IF NOT EXISTS gad_stock_scrap_line (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    scrap_id            BIGINT       NOT NULL COMMENT '报废单ID',
    line_no             INT          NOT NULL COMMENT '行号',
    item_id             BIGINT       NOT NULL COMMENT '行政物品ID',
    location_id         BIGINT       NOT NULL COMMENT '库存地点',
    lot_no              VARCHAR(100) NOT NULL DEFAULT '' COMMENT '批次号',
    unit_code           VARCHAR(32)  NOT NULL COMMENT '单位快照',
    scrap_qty           DECIMAL(20,6) NOT NULL COMMENT '报废数量',
    unit_cost           DECIMAL(20,6) DEFAULT NULL COMMENT '成本快照',
    scrap_amount        DECIMAL(20,6) DEFAULT NULL COMMENT '报废金额',
    reason_detail       VARCHAR(1000) DEFAULT NULL COMMENT '明细报废说明',
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_stock_scrap_line (scrap_id, line_no),
    KEY idx_gad_stock_scrap_line_stock (item_id, location_id, lot_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD行政物品报废明细';

CREATE TABLE IF NOT EXISTS gad_stock_period_close (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '所属公司ID',
    period_code         CHAR(7)      NOT NULL COMMENT '会计期间，YYYY-MM',
    close_version       INT          NOT NULL DEFAULT 1 COMMENT '月结版本',
    status              VARCHAR(20)  NOT NULL DEFAULT 'OPEN'
                                    COMMENT 'OPEN/CHECKING/CLOSED/REOPENED',
    total_item_count    INT          NOT NULL DEFAULT 0 COMMENT '物品数量',
    total_stock_qty     DECIMAL(20,6) NOT NULL DEFAULT 0 COMMENT '库存总数量',
    total_stock_amount  DECIMAL(20,6) NOT NULL DEFAULT 0 COMMENT '库存总金额',
    transaction_cutoff  DATETIME(3)     DEFAULT NULL COMMENT '流水截止时间',
    closed_by           BIGINT       DEFAULT NULL COMMENT '关账人',
    closed_at           DATETIME(3)     DEFAULT NULL COMMENT '关账时间',
    reopened_by         BIGINT       DEFAULT NULL COMMENT '重新打开人',
    reopened_at         DATETIME(3)     DEFAULT NULL COMMENT '重新打开时间',
    reopen_reason       VARCHAR(1000) DEFAULT NULL COMMENT '重新打开原因',
    check_result        JSON         DEFAULT NULL COMMENT '月结校验结果',
    remark              VARCHAR(500) DEFAULT NULL COMMENT '备注',
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_stock_period_close
        (company_id, period_code, close_version),
    KEY idx_gad_stock_period_close_status (company_id, status, period_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD行政库存月结记录';

CREATE TABLE IF NOT EXISTS gad_stock_period_snapshot (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    close_id            BIGINT       NOT NULL COMMENT '月结记录ID',
    company_id          BIGINT       NOT NULL COMMENT '所属公司ID',
    period_code         CHAR(7)      NOT NULL COMMENT '会计期间',
    item_id             BIGINT       NOT NULL COMMENT '行政物品ID',
    location_id         BIGINT       NOT NULL COMMENT '库存地点',
    lot_no              VARCHAR(100) NOT NULL DEFAULT '' COMMENT '批次号',
    unit_code           VARCHAR(32)  NOT NULL COMMENT '单位快照',
    opening_qty         DECIMAL(20,6) NOT NULL DEFAULT 0 COMMENT '期初数量',
    inbound_qty         DECIMAL(20,6) NOT NULL DEFAULT 0 COMMENT '本期入库数量',
    return_qty          DECIMAL(20,6) NOT NULL DEFAULT 0 COMMENT '本期退库数量',
    issue_qty           DECIMAL(20,6) NOT NULL DEFAULT 0 COMMENT '本期领用数量',
    transfer_in_qty     DECIMAL(20,6) NOT NULL DEFAULT 0 COMMENT '调入数量',
    transfer_out_qty    DECIMAL(20,6) NOT NULL DEFAULT 0 COMMENT '调出数量',
    scrap_qty           DECIMAL(20,6) NOT NULL DEFAULT 0 COMMENT '报废数量',
    adjustment_qty      DECIMAL(20,6) NOT NULL DEFAULT 0 COMMENT '盘点调整数量',
    closing_qty         DECIMAL(20,6) NOT NULL DEFAULT 0 COMMENT '期末数量',
    unit_cost           DECIMAL(20,6) DEFAULT NULL COMMENT '期末单位成本',
    closing_amount      DECIMAL(20,6) NOT NULL DEFAULT 0 COMMENT '期末金额',
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_stock_period_snapshot
        (close_id, item_id, location_id, lot_no),
    KEY idx_gad_stock_period_snapshot_item
        (company_id, period_code, item_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD行政库存月结余额快照';

CREATE TABLE IF NOT EXISTS gad_stock_warning (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '所属公司ID',
    warning_no          VARCHAR(64)  NOT NULL COMMENT '预警编号',
    item_id             BIGINT       NOT NULL COMMENT '行政物品ID',
    location_id         BIGINT       DEFAULT NULL COMMENT '库存地点',
    warning_type        VARCHAR(32)  NOT NULL COMMENT 'LOW_STOCK/OUT_OF_STOCK/OVER_STOCK/OTHER',
    warning_level       VARCHAR(16)  NOT NULL DEFAULT 'MEDIUM'
                                    COMMENT 'LOW/MEDIUM/HIGH/CRITICAL',
    current_qty         DECIMAL(20,6) DEFAULT NULL COMMENT '触发时库存数量',
    threshold_qty       DECIMAL(20,6) DEFAULT NULL COMMENT '触发阈值',
    suggested_qty       DECIMAL(20,6) DEFAULT NULL COMMENT '建议补货数量',
    status              VARCHAR(20)  NOT NULL DEFAULT 'OPEN'
                                    COMMENT 'OPEN/ACKNOWLEDGED/PROCESSING/CLOSED/IGNORED',
    triggered_at        DATETIME(3)     NOT NULL COMMENT '触发时间',
    acknowledged_by     BIGINT       DEFAULT NULL COMMENT '确认人',
    acknowledged_at     DATETIME(3)     DEFAULT NULL COMMENT '确认时间',
    handled_by          BIGINT       DEFAULT NULL COMMENT '处理人',
    handled_at          DATETIME(3)     DEFAULT NULL COMMENT '处理时间',
    handling_result     VARCHAR(1000) DEFAULT NULL COMMENT '处理结果',
    related_request_id  BIGINT       DEFAULT NULL COMMENT '关联采购申请ID',
    closed_at           DATETIME(3)     DEFAULT NULL COMMENT '关闭时间',
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_stock_warning_no (company_id, warning_no),
    KEY idx_gad_stock_warning_status (company_id, status, warning_level, triggered_at),
    KEY idx_gad_stock_warning_item (company_id, item_id, location_id, triggered_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD行政库存预警记录';

CREATE TABLE IF NOT EXISTS gad_business_exception (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '所属公司ID',
    exception_no        VARCHAR(64)  NOT NULL COMMENT '异常编号',
    domain_code         VARCHAR(32)  NOT NULL DEFAULT 'GAD-02' COMMENT '业务域',
    exception_type      VARCHAR(48)  NOT NULL COMMENT '异常类型',
    severity            VARCHAR(16)  NOT NULL DEFAULT 'MEDIUM'
                                    COMMENT 'LOW/MEDIUM/HIGH/CRITICAL',
    source_type         VARCHAR(48)  NOT NULL COMMENT '来源业务类型',
    source_id           BIGINT       NOT NULL COMMENT '来源业务ID',
    source_line_id      BIGINT       DEFAULT NULL COMMENT '来源业务明细ID',
    exception_title     VARCHAR(200) NOT NULL COMMENT '异常标题',
    exception_detail    TEXT         DEFAULT NULL COMMENT '异常详情',
    evidence_snapshot   JSON         DEFAULT NULL COMMENT '异常证据快照',
    status              VARCHAR(24)  NOT NULL DEFAULT 'OPEN'
                                    COMMENT 'OPEN/ASSIGNED/PROCESSING/RESOLVED/CLOSED/REOPENED',
    assigned_to         BIGINT       DEFAULT NULL COMMENT '处理责任人',
    assigned_at         DATETIME(3)     DEFAULT NULL COMMENT '分派时间',
    resolution          VARCHAR(2000) DEFAULT NULL COMMENT '处理方案',
    resolved_by         BIGINT       DEFAULT NULL COMMENT '解决人',
    resolved_at         DATETIME(3)     DEFAULT NULL COMMENT '解决时间',
    verified_by         BIGINT       DEFAULT NULL COMMENT '复核人',
    verified_at         DATETIME(3)     DEFAULT NULL COMMENT '复核时间',
    closed_by           BIGINT       DEFAULT NULL COMMENT '关闭人',
    closed_at           DATETIME(3)     DEFAULT NULL COMMENT '关闭时间',
    created_by          BIGINT       DEFAULT NULL COMMENT '登记人',
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                                    ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_business_exception_no (company_id, exception_no),
    KEY idx_gad_business_exception_status
        (company_id, status, severity, created_at),
    KEY idx_gad_business_exception_source
        (company_id, source_type, source_id, source_line_id),
    KEY idx_gad_business_exception_assignee (assigned_to, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD办公用品业务异常记录';

CREATE TABLE IF NOT EXISTS gad_stock_reversal (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '所属公司ID',
    reversal_no         VARCHAR(64)  NOT NULL COMMENT '冲销单号',
    original_type       VARCHAR(32)  NOT NULL COMMENT '原业务类型',
    original_business_id BIGINT     NOT NULL COMMENT '原业务ID',
    original_line_id    BIGINT       DEFAULT NULL COMMENT '原业务明细ID',
    original_transaction_id BIGINT  NOT NULL COMMENT '原库存流水ID',
    reversal_reason     VARCHAR(1000) NOT NULL COMMENT '冲销原因',
    reversal_type       VARCHAR(24)  NOT NULL DEFAULT 'FULL'
                                    COMMENT 'FULL/PARTIAL',
    reversal_qty        DECIMAL(20,6) NOT NULL COMMENT '冲销数量',
    status              VARCHAR(20)  NOT NULL DEFAULT 'DRAFT'
                                    COMMENT 'DRAFT/SUBMITTED/APPROVED/POSTED/REJECTED/CANCELLED',
    applicant_id        BIGINT       NOT NULL COMMENT '申请人',
    reviewer_id         BIGINT       DEFAULT NULL COMMENT '独立审核人',
    reviewed_at         DATETIME(3)     DEFAULT NULL COMMENT '审核时间',
    review_result       VARCHAR(20)  DEFAULT NULL COMMENT 'APPROVED/REJECTED',
    posted_at           DATETIME(3)     DEFAULT NULL COMMENT '冲销过账时间',
    reversal_transaction_id BIGINT  DEFAULT NULL COMMENT '生成的反向流水ID',
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_stock_reversal_no (company_id, reversal_no),
    UNIQUE KEY uk_gad_stock_reversal_original
        (original_transaction_id, reversal_no),
    KEY idx_gad_stock_reversal_original_business
        (company_id, original_type, original_business_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD行政库存业务冲销记录';
