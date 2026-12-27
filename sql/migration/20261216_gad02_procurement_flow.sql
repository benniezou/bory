-- 20261216_gad02_procurement_flow.sql
-- GAD-02 行政零星采购：按冻结文档补齐流程表结构 + 发号规则 + 菜单权限
-- 来源（deploy/gad/01-设计文档，冻结口径）：
--   * GAD-02.1.1 物品建档（GAD-IT 编号、五级分类、非创建人确认、DRAFT/PENDING_CONFIRM/ACTIVE/SUSPENDED/CLOSED）
--   * GAD-02.1.2 供应商关联（PENDING/ACTIVE/SUSPENDED/TERMINATED、换算系数、报价历史）
--   * GAD-02.1.3 请购（GAD-PR、review_status × business_status 双状态、行数量链）
--   * GAD-02.1.4 任务分派（GAD-PT、task/item/assignee/change、锚定请购明细）
--   * GAD-02.1.5 采购执行（GAD-EP、DIRECT 三重授权、拆单规避核查、直购限额）
--   * GAD-02.1.6 到货登记与验收分离（GAD-RC、actual = qualified + unqualified、非本人复核）
--   * GAD-02.1.7 入库与直接交付（提交人与确认人分离）
--   * GAD-02.1.8 账务台账与月度结账（四类金额分列、发票去重、差异滚动、PROVISIONAL/FINAL/SUPERSEDED/CANCELLED）
--   * GAD-02.1.9 统计报表（PR-01~PR-10 固定目录、导出留痕、按币种分组排名）
--   * GAD-02.1.10 异常处理与业务关闭（GAD-EX、单主状态链 + reopen_count 动作化）
--   * GAD-02.5.3.1 全量状态转换总表（审核/业务/库存处理/关闭四维分立）
-- 前置：20261216_gad02_schema.sql（28 张第 03 批表，均为空表）
-- 幂等：新表 CREATE TABLE IF NOT EXISTS；加列/加索引按 information_schema 标记列守卫；
--       发号规则、菜单、角色授权 INSERT 带 NOT EXISTS 守卫。重复执行为 0 行空操作。
-- 回滚（人工确认后执行，默认注释）：
--   DROP TABLE IF EXISTS gad_exception_action, gad_report_export_log, gad_reconciliation_diff,
--     gad_month_close_snapshot, gad_month_close, gad_finance_sync_log, gad_invoice_register,
--     gad_arrival_item, gad_arrival, gad_direct_purchase_limit, gad_purchase_execution_item,
--     gad_purchase_execution, gad_purchase_task_change, gad_purchase_task_assignee,
--     gad_purchase_task_item, gad_purchase_task, gad_item_quotation, gad_status_log,
--     gad_review_record, gad_idempotency;
--   DELETE FROM sys_menu WHERE menu_id BETWEEN 4700 AND 4799;
--   DELETE FROM sys_role_menu WHERE menu_id BETWEEN 4700 AND 4799;
--   DELETE s FROM sys_number_rule_segment s JOIN sys_number_rule r ON r.id=s.rule_id
--     WHERE r.business_type LIKE 'GAD\_%';
--   DELETE FROM sys_number_rule WHERE business_type LIKE 'GAD\_%';

SET NAMES utf8mb4;

-- ============================================================
-- 1) 通用基础设施：幂等 / 审核留痕 / 状态流转日志
-- ============================================================

CREATE TABLE IF NOT EXISTS gad_idempotency (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    business_type       VARCHAR(64)  NOT NULL COMMENT '业务类型（含动作，如 GAD_PR_SUBMIT）',
    idempotency_key     VARCHAR(100) NOT NULL COMMENT '客户端幂等键（Idempotency-Key 请求头）',
    request_fingerprint CHAR(64)     NOT NULL COMMENT '请求内容 SHA-256，识别同键不同内容',
    result_id           BIGINT       DEFAULT NULL COMMENT '首次成功产生的业务主键',
    company_id          BIGINT       DEFAULT NULL COMMENT '所属公司ID',
    created_by          BIGINT       DEFAULT NULL COMMENT '操作人',
    created_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_idempotency (business_type, idempotency_key),
    KEY idx_gad_idempotency_result (result_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD写操作幂等记录（与业务事务同生同灭，不做逻辑删除）';

CREATE TABLE IF NOT EXISTS gad_review_record (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '所属公司ID',
    business_type       VARCHAR(48)  NOT NULL COMMENT 'PURCHASE_REQUEST/PURCHASE_TASK/PURCHASE_EXECUTION/ACCEPTANCE/SUPPLY_ITEM/STOCK_INBOUND/STOCK_ISSUE/MONTH_CLOSE/EXCEPTION',
    business_id         BIGINT       NOT NULL COMMENT '业务对象ID',
    business_no         VARCHAR(64)  DEFAULT NULL COMMENT '业务单号快照',
    action              VARCHAR(24)  NOT NULL COMMENT 'SUBMIT/WITHDRAW/APPROVE/REJECT/RETURN/CONFIRM/CANCEL/CLOSE/REOPEN',
    from_status         VARCHAR(24)  DEFAULT NULL COMMENT '审核前状态',
    to_status           VARCHAR(24)  DEFAULT NULL COMMENT '审核后状态',
    reviewer_id         BIGINT       NOT NULL COMMENT '审核/确认人',
    reviewer_name       VARCHAR(64)  DEFAULT NULL COMMENT '审核人登录名快照',
    review_opinion      VARCHAR(1000) DEFAULT NULL COMMENT '审核意见（驳回/退回必填）',
    change_type         VARCHAR(24)  DEFAULT NULL COMMENT '变更复核类型：BASIC/DEMAND/COST/OTHER，NULL=非变更复核',
    attachment_refs     JSON         DEFAULT NULL COMMENT '附件引用（fileId 列表）',
    created_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    KEY idx_gad_review_target (business_type, business_id, created_at),
    KEY idx_gad_review_company (company_id, business_type, created_at),
    KEY idx_gad_review_reviewer (reviewer_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD审核/确认留痕（只追加，不放行即写）';

CREATE TABLE IF NOT EXISTS gad_status_log (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '所属公司ID',
    business_type       VARCHAR(48)  NOT NULL COMMENT '业务类型',
    business_id         BIGINT       NOT NULL COMMENT '业务对象ID',
    status_dimension    VARCHAR(24)  NOT NULL DEFAULT 'BUSINESS' COMMENT '状态维度：REVIEW/BUSINESS/STOCK_PROCESS/CLOSE',
    from_status         VARCHAR(24)  DEFAULT NULL COMMENT '变更前状态，首次为 NULL',
    to_status           VARCHAR(24)  NOT NULL COMMENT '变更后状态',
    action_code         VARCHAR(48)  NOT NULL COMMENT '触发动作码',
    operator_id         BIGINT       NOT NULL COMMENT '操作人',
    operator_name       VARCHAR(64)  DEFAULT NULL COMMENT '操作人登录名快照',
    reason              VARCHAR(500) DEFAULT NULL COMMENT '变更原因',
    extra_json          JSON         DEFAULT NULL COMMENT '联动效果快照（数量推进/关联单号）',
    created_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    KEY idx_gad_status_log_target (business_type, business_id, created_at),
    KEY idx_gad_status_log_company (company_id, business_type, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD状态流转日志（每次转换一条，只追加）';

-- ============================================================
-- 2) 物品档案与供应商关联（GAD-02.1.1 / GAD-02.1.2）
-- ============================================================

-- 2.1 分类：补逻辑删除与乐观锁（层级≤5 在服务层校验）
SET @c := (SELECT COUNT(*) FROM information_schema.columns
           WHERE table_schema = DATABASE() AND table_name = 'gad_item_category' AND column_name = 'del_flag');
SET @s := IF(@c = 0,
  'ALTER TABLE gad_item_category ADD COLUMN del_flag char(1) NOT NULL DEFAULT ''0'' COMMENT ''删除标志(0存在 2删除)'', ADD COLUMN version_no int NOT NULL DEFAULT 0 COMMENT ''乐观锁版本''',
  'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- 2.2 物品：状态链改五态 + 提交/确认字段 + 单位与快照
SET @c := (SELECT COUNT(*) FROM information_schema.columns
           WHERE table_schema = DATABASE() AND table_name = 'gad_item' AND column_name = 'confirm_status');
SET @s := IF(@c = 0,
  'ALTER TABLE gad_item
     ADD COLUMN purchase_unit_code varchar(32) NULL COMMENT ''采购单位编码'' AFTER unit_code,
     ADD COLUMN stock_unit_code varchar(32) NULL COMMENT ''库存单位编码'' AFTER purchase_unit_code,
     ADD COLUMN purchase_conversion decimal(18,6) NULL COMMENT ''1采购单位=?库存单位，>0'' AFTER stock_unit_code,
     ADD COLUMN alias_names varchar(500) NULL COMMENT ''别名，逗号分隔'' AFTER item_name,
     ADD COLUMN category_name_snapshot varchar(128) NULL COMMENT ''分类名称快照'' AFTER category_id,
     ADD COLUMN usage_scene varchar(500) NULL COMMENT ''适用场景'' AFTER description,
     ADD COLUMN confirm_status varchar(24) NOT NULL DEFAULT ''CONFIRMED'' COMMENT ''PENDING/CONFIRMED/REJECTED'' AFTER status,
     ADD COLUMN submitted_by bigint NULL COMMENT ''提交确认人'' AFTER confirm_status,
     ADD COLUMN submitted_at datetime(3) NULL COMMENT ''提交时间'' AFTER submitted_by,
     ADD COLUMN confirmed_by bigint NULL COMMENT ''确认人，必须不等于创建人'' AFTER submitted_at,
     ADD COLUMN confirmed_at datetime(3) NULL COMMENT ''确认时间'' AFTER confirmed_by,
     ADD COLUMN confirm_remark varchar(500) NULL COMMENT ''确认/驳回意见'' AFTER confirmed_at,
     ADD COLUMN suspend_reason varchar(500) NULL COMMENT ''停用/关闭原因'' AFTER confirm_remark,
     ADD COLUMN del_flag char(1) NOT NULL DEFAULT ''0'' COMMENT ''删除标志(0存在 2删除)'' AFTER suspend_reason,
     ADD UNIQUE KEY uk_gad_item_code (company_id, item_code, del_flag)',
  'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- 2.3 物品供应商关联：换算系数 + 四态 + 合同价
SET @c := (SELECT COUNT(*) FROM information_schema.columns
           WHERE table_schema = DATABASE() AND table_name = 'gad_item_supplier' AND column_name = 'item_qty_per_supplier_unit');
SET @s := IF(@c = 0,
  'ALTER TABLE gad_item_supplier
     ADD COLUMN item_qty_per_supplier_unit decimal(18,6) NOT NULL DEFAULT 1.000000 COMMENT ''1供应商单位=?物品库存单位，必须>0'' AFTER quoted_price,
     ADD COLUMN supplier_unit_code varchar(32) NULL COMMENT ''供应商计价单位'' AFTER item_qty_per_supplier_unit,
     ADD COLUMN contract_price decimal(20,6) NULL COMMENT ''合同/协议价'' AFTER supplier_unit_code,
     ADD COLUMN tax_rate decimal(8,4) NULL COMMENT ''税率百分比，如 13.0000'' AFTER contract_price,
     ADD COLUMN price_type varchar(24) NULL COMMENT ''CONTRACT/QUOTE/HISTORY'' AFTER tax_rate,
     ADD COLUMN source_quotation_id bigint NULL COMMENT ''来源报价ID'' AFTER price_type,
     ADD COLUMN is_default tinyint NOT NULL DEFAULT 0 COMMENT ''是否默认供应商'' AFTER source_quotation_id,
     ADD COLUMN terminated_at datetime(3) NULL COMMENT ''终止时间'' AFTER is_default,
     ADD COLUMN terminate_reason varchar(500) NULL COMMENT ''终止原因'' AFTER terminated_at,
     ADD COLUMN remark varchar(500) NULL COMMENT ''备注'' AFTER terminate_reason',
  'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- 2.4 报价历史
CREATE TABLE IF NOT EXISTS gad_item_quotation (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '所属公司ID',
    quotation_no        VARCHAR(64)  NOT NULL COMMENT '报价编号（业务侧录入或 GAD-QT 流水）',
    item_id             BIGINT       NOT NULL COMMENT '行政物品ID',
    item_code_snapshot  VARCHAR(64)  NOT NULL COMMENT '物品编码快照',
    supplier_id         BIGINT       NOT NULL COMMENT '供应商ID',
    supplier_name_snapshot VARCHAR(200) DEFAULT NULL COMMENT '供应商名称快照',
    unit_code           VARCHAR(32)  DEFAULT NULL COMMENT '计价单位',
    quoted_price        DECIMAL(20,6) NOT NULL COMMENT '报价单价',
    currency_code       CHAR(3)      NOT NULL DEFAULT 'CNY' COMMENT '币种',
    min_order_qty       DECIMAL(20,6) DEFAULT NULL COMMENT '起订量',
    tax_rate            DECIMAL(8,4) DEFAULT NULL COMMENT '税率百分比',
    lead_time_days      INT          DEFAULT NULL COMMENT '交期天数',
    valid_from          DATE         DEFAULT NULL COMMENT '报价生效日',
    valid_to            DATE         DEFAULT NULL COMMENT '报价失效日',
    source_type         VARCHAR(24)  NOT NULL DEFAULT 'MANUAL' COMMENT 'MANUAL/HISTORY/IMPORT/QUOTE_DOC',
    attachment_refs     JSON         DEFAULT NULL COMMENT '报价单附件引用',
    remark              VARCHAR(500) DEFAULT NULL COMMENT '备注',
    created_by          BIGINT       DEFAULT NULL COMMENT '登记人',
    created_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_by          BIGINT       DEFAULT NULL COMMENT '更新人',
    updated_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    version_no          INT          NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    del_flag            CHAR(1)      NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_quotation_no (company_id, quotation_no, del_flag),
    KEY idx_gad_quotation_item (item_id, valid_to, del_flag),
    KEY idx_gad_quotation_supplier (supplier_id, item_id, quoted_price)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD行政物品报价历史';

-- ============================================================
-- 3) 请购（GAD-02.1.3）：双状态 + 行数量链
-- ============================================================

SET @c := (SELECT COUNT(*) FROM information_schema.columns
           WHERE table_schema = DATABASE() AND table_name = 'gad_purchase_request' AND column_name = 'review_status');
SET @s := IF(@c = 0,
  'ALTER TABLE gad_purchase_request
     ADD COLUMN demand_type varchar(24) NOT NULL DEFAULT ''DEMAND'' COMMENT ''BASIC 备库/DEMAND 需求/COST 费用，变更需重审'' AFTER priority,
     ADD COLUMN delivery_location_id bigint NULL COMMENT ''收货地点md_location.id'' AFTER required_date,
     ADD COLUMN delivery_address_snapshot varchar(500) NULL COMMENT ''收货地址快照'' AFTER delivery_location_id,
     ADD COLUMN receiver_name varchar(64) NULL COMMENT ''收货联系人'' AFTER delivery_address_snapshot,
     ADD COLUMN receiver_phone varchar(32) NULL COMMENT ''联系电话（展示脱敏）'' AFTER receiver_name,
     ADD COLUMN attachment_refs json NULL COMMENT ''附件引用（fileId 列表）'' AFTER receiver_phone,
     ADD COLUMN budget_state varchar(24) NOT NULL DEFAULT ''NOT_CHECKED'' COMMENT ''NOT_CHECKED/CHECKED_PASS/CHECKED_FAIL/BUDGET_MISSING'' AFTER attachment_refs,
     ADD COLUMN budget_ref varchar(128) NULL COMMENT ''预算引用'' AFTER budget_state,
     ADD COLUMN cost_center_id bigint NULL COMMENT ''成本中心ID'' AFTER budget_ref,
     ADD COLUMN project_ref varchar(128) NULL COMMENT ''项目引用'' AFTER cost_center_id,
     ADD COLUMN review_status varchar(24) NOT NULL DEFAULT ''DRAFT'' COMMENT ''审核维度：DRAFT/SUBMITTED/APPROVED/REJECTED/RETURNED/WITHDRAWN'' AFTER status,
     ADD COLUMN change_count int NOT NULL DEFAULT 0 COMMENT ''变更次数'' AFTER review_status,
     ADD COLUMN last_change_type varchar(24) NULL COMMENT ''最近需重审的变更类型'' AFTER change_count,
     ADD COLUMN closed_flag char(1) NOT NULL DEFAULT ''0'' COMMENT ''关闭标志：0未关闭 2已关闭（关闭是受控维度）'' AFTER last_change_type,
     ADD COLUMN closed_by bigint NULL COMMENT ''关闭人'' AFTER closed_flag,
     ADD COLUMN closed_at datetime(3) NULL COMMENT ''关闭时间'' AFTER closed_by,
     ADD COLUMN close_reason varchar(500) NULL COMMENT ''关闭原因'' AFTER closed_at,
     ADD COLUMN del_flag char(1) NOT NULL DEFAULT ''0'' COMMENT ''删除标志(0存在 2删除)'' AFTER close_reason,
     ADD COLUMN version_no int NOT NULL DEFAULT 0 COMMENT ''乐观锁版本'' AFTER del_flag',
  'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
           WHERE table_schema = DATABASE() AND table_name = 'gad_purchase_request_line' AND column_name = 'assigned_qty');
SET @s := IF(@c = 0,
  'ALTER TABLE gad_purchase_request_line
     ADD COLUMN category_id bigint NULL COMMENT ''物品分类ID快照'' AFTER item_name_snapshot,
     ADD COLUMN category_name_snapshot varchar(128) NULL COMMENT ''分类名称快照'' AFTER category_id,
     ADD COLUMN item_type_snapshot varchar(32) NULL COMMENT ''物品类型快照'' AFTER category_name_snapshot,
     ADD COLUMN inventory_control_snapshot tinyint NOT NULL DEFAULT 1 COMMENT ''是否库存管理快照'' AFTER item_type_snapshot,
     ADD COLUMN quality_control_snapshot tinyint NOT NULL DEFAULT 0 COMMENT ''是否需质量验收快照'' AFTER inventory_control_snapshot,
     ADD COLUMN need_review char(1) NOT NULL DEFAULT ''0'' COMMENT ''验收是否需非本人复核'' AFTER quality_control_snapshot,
     ADD COLUMN line_type varchar(24) NOT NULL DEFAULT ''STOCK'' COMMENT ''STOCK/DELIVERY/NON_STOCK'' AFTER need_review,
     ADD COLUMN stock_unit_code varchar(32) NULL COMMENT ''库存单位'' AFTER line_type,
     ADD COLUMN conversion_factor decimal(18,6) NOT NULL DEFAULT 1.000000 COMMENT ''采购单位→库存单位系数'' AFTER stock_unit_code,
     ADD COLUMN assigned_qty decimal(20,6) NOT NULL DEFAULT 0.000000 COMMENT ''已分派数量'' AFTER approved_qty,
     ADD COLUMN purchased_qty decimal(20,6) NOT NULL DEFAULT 0.000000 COMMENT ''已采购数量（仅已确认执行）'' AFTER assigned_qty,
     ADD COLUMN stocked_qty decimal(20,6) NOT NULL DEFAULT 0.000000 COMMENT ''已入库数量'' AFTER received_qty,
     ADD COLUMN cancelled_qty decimal(20,6) NOT NULL DEFAULT 0.000000 COMMENT ''已取消数量'' AFTER stocked_qty,
     ADD COLUMN tax_rate decimal(8,4) NULL COMMENT ''税率百分比'' AFTER cancelled_qty,
     ADD COLUMN delivery_progress varchar(24) NOT NULL DEFAULT ''NONE'' COMMENT ''派生进度：NONE/PARTIAL/FULL'' AFTER line_status',
  'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- ============================================================
-- 4) 采购任务（GAD-02.1.4）
-- ============================================================

CREATE TABLE IF NOT EXISTS gad_purchase_task (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '所属公司ID',
    task_no             VARCHAR(64)  NOT NULL COMMENT '任务编号 GAD-PT-XXXXXX',
    task_title          VARCHAR(200) NOT NULL COMMENT '任务标题',
    request_id          BIGINT       NOT NULL COMMENT '来源请购单ID',
    request_no_snapshot VARCHAR(64)  NOT NULL COMMENT '请购单号快照',
    applicant_id        BIGINT       NOT NULL COMMENT '请购申请人ID快照',
    applicant_dept_id   BIGINT       DEFAULT NULL COMMENT '申请部门ID快照',
    owner_user_id       BIGINT       NOT NULL COMMENT '主办执行人（唯一）',
    status              VARCHAR(24)  NOT NULL DEFAULT 'DRAFT' COMMENT '业务状态：DRAFT/ASSIGNED/IN_PROGRESS/PARTIAL_COMPLETED/COMPLETED/CLOSED/CANCELLED',
    accept_status       VARCHAR(24)  NOT NULL DEFAULT 'PENDING' COMMENT '验收维度：PENDING/PARTIAL/ACCEPTED/REJECTED',
    confirm_status      VARCHAR(24)  NOT NULL DEFAULT 'NOT_CHECKED' COMMENT '结果确认维度：NOT_CHECKED/PENDING/CONFIRMED/REJECTED',
    demand_type         VARCHAR(24)  NOT NULL DEFAULT 'DEMAND' COMMENT '需求类型快照：BASIC/DEMAND/COST',
    budget_amount       DECIMAL(20,6) DEFAULT NULL COMMENT '预算金额',
    currency_code       CHAR(3)      DEFAULT NULL COMMENT '币种',
    planned_start_date  DATE         DEFAULT NULL COMMENT '计划开始日',
    planned_finish_date DATE         DEFAULT NULL COMMENT '计划完成日',
    delivery_location_id BIGINT      DEFAULT NULL COMMENT '收货地点ID快照',
    delivery_address_snapshot VARCHAR(500) DEFAULT NULL COMMENT '收货地址快照',
    attachment_refs     JSON         DEFAULT NULL COMMENT '附件引用',
    assign_remark       VARCHAR(1000) DEFAULT NULL COMMENT '分派说明',
    assigned_by         BIGINT       DEFAULT NULL COMMENT '分派人',
    assigned_at         DATETIME(3)  DEFAULT NULL COMMENT '分派时间',
    completed_by        BIGINT       DEFAULT NULL COMMENT '完成提交人',
    completed_at        DATETIME(3)  DEFAULT NULL COMMENT '完成时间',
    closed_flag         CHAR(1)      NOT NULL DEFAULT '0' COMMENT '关闭标志：0未关闭 2已关闭',
    closed_by           BIGINT       DEFAULT NULL COMMENT '关闭人',
    closed_at           DATETIME(3)  DEFAULT NULL COMMENT '关闭时间',
    close_reason        VARCHAR(500) DEFAULT NULL COMMENT '关闭原因',
    remark              VARCHAR(500) DEFAULT NULL COMMENT '备注',
    created_by          BIGINT       DEFAULT NULL COMMENT '创建人',
    created_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_by          BIGINT       DEFAULT NULL COMMENT '更新人',
    updated_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    version_no          INT          NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    del_flag            CHAR(1)      NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_task_no (company_id, task_no, del_flag),
    KEY idx_gad_task_request (request_id, del_flag),
    KEY idx_gad_task_owner (company_id, owner_user_id, status),
    KEY idx_gad_task_status (company_id, status, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD采购任务单';

CREATE TABLE IF NOT EXISTS gad_purchase_task_item (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '所属公司ID',
    task_id             BIGINT       NOT NULL COMMENT '采购任务ID',
    request_line_id     BIGINT       NOT NULL COMMENT '请购明细ID（强制锚定）',
    item_id             BIGINT       NOT NULL COMMENT '行政物品ID',
    item_code_snapshot  VARCHAR(64)  NOT NULL COMMENT '物品编码快照',
    item_name_snapshot  VARCHAR(200) NOT NULL COMMENT '物品名称快照',
    specification_snapshot VARCHAR(300) DEFAULT NULL COMMENT '规格快照',
    unit_code           VARCHAR(32)  NOT NULL COMMENT '采购单位快照',
    stock_unit_code     VARCHAR(32)  DEFAULT NULL COMMENT '库存单位快照',
    conversion_factor   DECIMAL(18,6) NOT NULL DEFAULT 1.000000 COMMENT '采购单位→库存单位系数',
    requested_qty       DECIMAL(20,6) NOT NULL COMMENT '请购数量快照',
    assigned_qty        DECIMAL(20,6) NOT NULL COMMENT '本次分派数量（采购单位）',
    line_status         VARCHAR(24)  NOT NULL DEFAULT 'ASSIGNED' COMMENT 'ASSIGNED/CHANGED/CANCELLED',
    cancel_reason       VARCHAR(500) DEFAULT NULL COMMENT '取消原因',
    remark              VARCHAR(500) DEFAULT NULL COMMENT '备注',
    created_by          BIGINT       DEFAULT NULL COMMENT '创建人',
    created_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_by          BIGINT       DEFAULT NULL COMMENT '更新人',
    updated_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    del_flag            CHAR(1)      NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_task_item_anchor (request_line_id, task_id),
    KEY idx_gad_task_item_task (task_id, del_flag),
    KEY idx_gad_task_item_item (item_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD采购任务明细（锚定请购明细，一任务一行）';

CREATE TABLE IF NOT EXISTS gad_purchase_task_assignee (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '所属公司ID',
    task_id             BIGINT       NOT NULL COMMENT '采购任务ID',
    user_id             BIGINT       NOT NULL COMMENT '参与人用户ID',
    user_name_snapshot  VARCHAR(64)  DEFAULT NULL COMMENT '登录名快照',
    nick_name_snapshot  VARCHAR(64)  DEFAULT NULL COMMENT '显示名快照',
    participant_role    VARCHAR(24)  NOT NULL DEFAULT 'COLLABORATOR' COMMENT 'OWNER 主办/COLLABORATOR 协办',
    assigned_by         BIGINT       NOT NULL COMMENT '分派人',
    assigned_at         DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    revoked_at          DATETIME(3)  DEFAULT NULL COMMENT '撤销时间',
    del_flag            CHAR(1)      NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_task_assignee (task_id, user_id, participant_role, del_flag),
    KEY idx_gad_task_assignee_user (company_id, user_id, del_flag)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD采购任务参与人（一主办多协办）';

CREATE TABLE IF NOT EXISTS gad_purchase_task_change (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '所属公司ID',
    task_id             BIGINT       NOT NULL COMMENT '采购任务ID',
    request_line_id     BIGINT       DEFAULT NULL COMMENT '受影响请购明细ID',
    change_type         VARCHAR(24)  NOT NULL COMMENT 'QTY/ITEM/SUPPLIER/DATE/OTHER',
    before_json         JSON         DEFAULT NULL COMMENT '变更前快照',
    after_json          JSON         DEFAULT NULL COMMENT '变更后快照',
    change_reason       VARCHAR(1000) NOT NULL COMMENT '变更原因',
    review_status       VARCHAR(24)  NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/APPROVED/REJECTED',
    changed_by          BIGINT       NOT NULL COMMENT '变更申请人',
    changed_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    reviewed_by         BIGINT       DEFAULT NULL COMMENT '变更复核人',
    reviewed_at         DATETIME(3)  DEFAULT NULL COMMENT '复核时间',
    review_opinion      VARCHAR(1000) DEFAULT NULL COMMENT '复核意见',
    del_flag            CHAR(1)      NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
    PRIMARY KEY (id),
    KEY idx_gad_task_change_task (task_id, review_status),
    KEY idx_gad_task_change_company (company_id, changed_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD采购任务变更留痕';

-- ============================================================
-- 5) 采购执行（GAD-02.1.5）
-- ============================================================

CREATE TABLE IF NOT EXISTS gad_purchase_execution (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '所属公司ID',
    execution_no        VARCHAR(64)  NOT NULL COMMENT '执行单号 GAD-EP-XXXXXX',
    task_id             BIGINT       NOT NULL COMMENT '采购任务ID',
    task_no_snapshot    VARCHAR(64)  NOT NULL COMMENT '任务编号快照',
    request_id          BIGINT       NOT NULL COMMENT '请购单ID',
    execution_type      VARCHAR(24)  NOT NULL COMMENT 'DIRECT 直接采购/AGREEMENT 协议采购/ORDER 转采购订单',
    authorization_basis VARCHAR(24)  DEFAULT NULL COMMENT 'DIRECT 授权依据：ROLE_LIMIT/CATEGORY_LIMIT/AMOUNT_LIMIT/CONTRACT',
    supplier_id         BIGINT       NOT NULL COMMENT '供应商ID',
    supplier_name_snapshot VARCHAR(200) DEFAULT NULL COMMENT '供应商名称快照',
    executor_id         BIGINT       NOT NULL COMMENT '采购人（执行人）',
    purchase_date       DATE         NOT NULL COMMENT '采购日期',
    amount              DECIMAL(20,6) NOT NULL COMMENT '执行金额（含税，采购单位口径）',
    tax_amount          DECIMAL(20,6) DEFAULT NULL COMMENT '税额',
    currency_code       CHAR(3)      NOT NULL DEFAULT 'CNY' COMMENT '币种',
    status              VARCHAR(24)  NOT NULL DEFAULT 'DRAFT' COMMENT '业务状态：DRAFT/SUBMITTED/CONFIRMED/CANCELLED/REVERSED',
    po_sync_status      VARCHAR(24)  NOT NULL DEFAULT 'NOT_APPLICABLE' COMMENT '订单同步维度：NOT_APPLICABLE/PENDING/SYNCED/FAILED',
    po_ref_no           VARCHAR(64)  DEFAULT NULL COMMENT '关联采购订单号',
    confirmed_by        BIGINT       DEFAULT NULL COMMENT '确认人',
    confirmed_at        DATETIME(3)  DEFAULT NULL COMMENT '确认时间',
    reject_reason       VARCHAR(500) DEFAULT NULL COMMENT '退回原因',
    reversal_of_id      BIGINT       DEFAULT NULL COMMENT '冲销来源执行单ID',
    reverse_reason      VARCHAR(500) DEFAULT NULL COMMENT '冲销原因',
    split_check_note    VARCHAR(500) DEFAULT NULL COMMENT '拆单规避核查结论',
    attachment_refs     JSON         DEFAULT NULL COMMENT '凭证附件引用',
    remark              VARCHAR(500) DEFAULT NULL COMMENT '备注',
    created_by          BIGINT       DEFAULT NULL COMMENT '创建人',
    created_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_by          BIGINT       DEFAULT NULL COMMENT '更新人',
    updated_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    version_no          INT          NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    del_flag            CHAR(1)      NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_execution_no (company_id, execution_no, del_flag),
    KEY idx_gad_execution_task (task_id, status),
    KEY idx_gad_execution_request (request_id, del_flag),
    KEY idx_gad_execution_supplier (company_id, supplier_id, purchase_date),
    KEY idx_gad_execution_executor (company_id, executor_id, purchase_date),
    KEY idx_gad_execution_reversal (reversal_of_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD采购执行记录';

CREATE TABLE IF NOT EXISTS gad_purchase_execution_item (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '所属公司ID',
    execution_id        BIGINT       NOT NULL COMMENT '执行单ID',
    task_item_id        BIGINT       DEFAULT NULL COMMENT '任务明细ID',
    request_line_id     BIGINT       NOT NULL COMMENT '请购明细ID（强制锚定）',
    item_id             BIGINT       NOT NULL COMMENT '行政物品ID',
    item_code_snapshot  VARCHAR(64)  NOT NULL COMMENT '物品编码快照',
    item_name_snapshot  VARCHAR(200) NOT NULL COMMENT '物品名称快照',
    specification_snapshot VARCHAR(300) DEFAULT NULL COMMENT '规格快照',
    unit_code           VARCHAR(32)  NOT NULL COMMENT '采购单位快照',
    stock_unit_code     VARCHAR(32)  DEFAULT NULL COMMENT '库存单位快照',
    conversion_factor   DECIMAL(18,6) NOT NULL DEFAULT 1.000000 COMMENT '采购单位→库存单位系数',
    purchased_qty       DECIMAL(20,6) NOT NULL COMMENT '采购数量（采购单位）',
    stock_qty           DECIMAL(20,6) NOT NULL DEFAULT 0.000000 COMMENT '折算库存单位数量',
    unit_price          DECIMAL(20,6) NOT NULL COMMENT '采购单价（采购单位口径）',
    amount              DECIMAL(20,6) NOT NULL COMMENT '行金额',
    currency_code       CHAR(3)      NOT NULL DEFAULT 'CNY' COMMENT '币种',
    supplier_item_code  VARCHAR(100) DEFAULT NULL COMMENT '供应商物品编码',
    line_type           VARCHAR(24)  NOT NULL DEFAULT 'STOCK' COMMENT 'STOCK/DELIVERY/NON_STOCK',
    remark              VARCHAR(500) DEFAULT NULL COMMENT '备注',
    created_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    del_flag            CHAR(1)      NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
    PRIMARY KEY (id),
    KEY idx_gad_execution_item_exec (execution_id, del_flag),
    KEY idx_gad_execution_item_line (request_line_id, del_flag),
    KEY idx_gad_execution_item_item (company_id, item_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD采购执行明细';

CREATE TABLE IF NOT EXISTS gad_direct_purchase_limit (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '所属公司ID',
    limit_name          VARCHAR(200) NOT NULL COMMENT '限额名称',
    role_key            VARCHAR(64)  NOT NULL COMMENT '授权角色标识（三重约束之一）',
    category_id         BIGINT       DEFAULT NULL COMMENT '适用物品分类ID，NULL=全部分类',
    max_single_amount   DECIMAL(20,6) NOT NULL COMMENT '单笔直接采购上限',
    max_monthly_amount  DECIMAL(20,6) DEFAULT NULL COMMENT '同一执行人月度累计上限',
    max_supplier_daily_amount DECIMAL(20,6) DEFAULT NULL COMMENT '同一供应商+分类 30 日累计上限',
    currency_code       CHAR(3)      NOT NULL DEFAULT 'CNY' COMMENT '币种',
    effective_from      DATE         NOT NULL COMMENT '生效日',
    effective_to        DATE         DEFAULT NULL COMMENT '失效日',
    status              VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE/DISABLED',
    reason              VARCHAR(1000) DEFAULT NULL COMMENT '授权依据说明',
    created_by          BIGINT       DEFAULT NULL COMMENT '创建人',
    created_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_by          BIGINT       DEFAULT NULL COMMENT '更新人',
    updated_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    version_no          INT          NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    del_flag            CHAR(1)      NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_direct_limit (company_id, role_key, category_id, del_flag),
    KEY idx_gad_direct_limit_status (company_id, status, effective_from)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD直接采购授权限额（授权配置，非审批引擎）';

-- ============================================================
-- 6) 到货登记与验收分离（GAD-02.1.6）
--    gad_arrival = 到货事实；gad_receipt = 验收事实（原第 03 批混用，现显式拆开）
-- ============================================================

CREATE TABLE IF NOT EXISTS gad_arrival (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '所属公司ID',
    arrival_no          VARCHAR(64)  NOT NULL COMMENT '到货登记号 GAD-RC-XXXXXX',
    arrival_date        DATETIME(3)  NOT NULL COMMENT '实际到货时间',
    task_id             BIGINT       NOT NULL COMMENT '采购任务ID',
    execution_id        BIGINT       NOT NULL COMMENT '采购执行单ID',
    request_id          BIGINT       NOT NULL COMMENT '请购单ID',
    supplier_id         BIGINT       DEFAULT NULL COMMENT '供应商ID快照',
    supplier_name_snapshot VARCHAR(200) DEFAULT NULL COMMENT '供应商名称快照',
    receiver_id         BIGINT       NOT NULL COMMENT '收货登记人',
    receiver_dept_id    BIGINT       DEFAULT NULL COMMENT '收货部门ID',
    delivery_location_id BIGINT      DEFAULT NULL COMMENT '收货地点md_location.id',
    delivery_address_snapshot VARCHAR(500) DEFAULT NULL COMMENT '收货地址快照',
    status              VARCHAR(24)  NOT NULL DEFAULT 'REGISTERED' COMMENT 'REGISTERED/PARTIAL_ACCEPTED/ACCEPTED/REJECTED/CANCELLED',
    arrived_qty_total   DECIMAL(20,6) NOT NULL DEFAULT 0.000000 COMMENT '到货总数量（采购单位）',
    attachment_refs     JSON         DEFAULT NULL COMMENT '照片/送货单附件引用',
    remark              VARCHAR(500) DEFAULT NULL COMMENT '备注',
    created_by          BIGINT       DEFAULT NULL COMMENT '创建人',
    created_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_by          BIGINT       DEFAULT NULL COMMENT '更新人',
    updated_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    version_no          INT          NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    del_flag            CHAR(1)      NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_arrival_no (company_id, arrival_no, del_flag),
    KEY idx_gad_arrival_task (task_id, del_flag),
    KEY idx_gad_arrival_execution (execution_id, del_flag),
    KEY idx_gad_arrival_company (company_id, status, arrival_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD到货登记（与验收为两个独立事实）';

CREATE TABLE IF NOT EXISTS gad_arrival_item (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '所属公司ID',
    arrival_id          BIGINT       NOT NULL COMMENT '到货登记ID',
    arrival_line_no     INT          NOT NULL COMMENT '到货行号',
    execution_item_id   BIGINT       DEFAULT NULL COMMENT '采购执行明细ID',
    request_line_id     BIGINT       NOT NULL COMMENT '请购明细ID',
    item_id             BIGINT       NOT NULL COMMENT '行政物品ID',
    item_code_snapshot  VARCHAR(64)  NOT NULL COMMENT '物品编码快照',
    item_name_snapshot  VARCHAR(200) NOT NULL COMMENT '物品名称快照',
    unit_code           VARCHAR(32)  NOT NULL COMMENT '采购单位快照',
    arrived_qty         DECIMAL(20,6) NOT NULL COMMENT '到货数量',
    accepted_qty        DECIMAL(20,6) NOT NULL DEFAULT 0.000000 COMMENT '累计已验收合格数量',
    unaccepted_qty      DECIMAL(20,6) NOT NULL DEFAULT 0.000000 COMMENT '累计已验收不合格数量',
    lot_no              VARCHAR(100) NOT NULL DEFAULT '' COMMENT '批次号，无批次为空串',
    created_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    del_flag            CHAR(1)      NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_arrival_line (arrival_id, arrival_line_no),
    KEY idx_gad_arrival_item_line (request_line_id, del_flag),
    KEY idx_gad_arrival_item_item (company_id, item_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD到货登记明细';

-- 验收单：与到货/执行/任务显式挂接，补复核与数量口径
SET @c := (SELECT COUNT(*) FROM information_schema.columns
           WHERE table_schema = DATABASE() AND table_name = 'gad_receipt' AND column_name = 'arrival_id');
SET @s := IF(@c = 0,
  'ALTER TABLE gad_receipt
     ADD COLUMN arrival_id bigint NULL COMMENT ''来源到货登记ID'' AFTER receipt_type,
     ADD COLUMN task_id bigint NULL COMMENT ''采购任务ID'' AFTER arrival_id,
     ADD COLUMN execution_id bigint NULL COMMENT ''采购执行单ID'' AFTER task_id,
     ADD COLUMN request_id bigint NULL COMMENT ''请购单ID'' AFTER execution_id,
     ADD COLUMN need_review char(1) NOT NULL DEFAULT ''0'' COMMENT ''是否需非本人复核'' AFTER request_id,
     ADD COLUMN reviewer_confirm_id bigint NULL COMMENT ''复核人（need_review=1 时不得等于验收人）'' AFTER need_review,
     ADD COLUMN reviewer_confirm_at datetime(3) NULL COMMENT ''复核时间'' AFTER reviewer_confirm_id,
     ADD COLUMN inbound_status varchar(24) NOT NULL DEFAULT ''NOT_INBOUND'' COMMENT ''入库维度：NOT_INBOUND/PARTIAL/COMPLETED'' AFTER review_comment,
     ADD COLUMN closed_flag char(1) NOT NULL DEFAULT ''0'' COMMENT ''关闭标志'' AFTER inbound_status,
     ADD COLUMN del_flag char(1) NOT NULL DEFAULT ''0'' COMMENT ''删除标志(0存在 2删除)'' AFTER closed_flag,
     ADD COLUMN version_no int NOT NULL DEFAULT 0 COMMENT ''乐观锁版本'' AFTER del_flag,
     ADD KEY idx_gad_receipt_execution (execution_id, del_flag),
     ADD KEY idx_gad_receipt_task (task_id, del_flag)',
  'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
           WHERE table_schema = DATABASE() AND table_name = 'gad_receipt_line' AND column_name = 'execution_item_id');
SET @s := IF(@c = 0,
  'ALTER TABLE gad_receipt_line
     ADD COLUMN arrival_item_id bigint NULL COMMENT ''到货登记明细ID'' AFTER request_line_id,
     ADD COLUMN execution_item_id bigint NULL COMMENT ''采购执行明细ID'' AFTER arrival_item_id,
     ADD COLUMN task_id bigint NULL COMMENT ''采购任务ID'' AFTER execution_item_id,
     ADD COLUMN qualified_qty decimal(20,6) NOT NULL DEFAULT 0.000000 COMMENT ''合格数量（actual=qualified+unqualified）'' AFTER rejected_qty,
     ADD COLUMN unqualified_qty decimal(20,6) NOT NULL DEFAULT 0.000000 COMMENT ''不合格数量'' AFTER qualified_qty,
     ADD COLUMN excess_qty decimal(20,6) NOT NULL DEFAULT 0.000000 COMMENT ''超量数量，不计入已采购'' AFTER unqualified_qty,
     ADD COLUMN return_type varchar(24) NOT NULL DEFAULT ''NONE'' COMMENT ''NONE/ACCEPTANCE_RETURN/STOCK_RETURN'' AFTER excess_qty,
     ADD COLUMN line_status varchar(24) NOT NULL DEFAULT ''ACCEPTED'' COMMENT ''PENDING/ACCEPTED/REJECTED/PARTIAL/CANCELLED'' AFTER return_type',
  'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- ============================================================
-- 7) 库存作业衔接（GAD-02.1.7 / GAD-02.2.x）
-- ============================================================

SET @c := (SELECT COUNT(*) FROM information_schema.columns
           WHERE table_schema = DATABASE() AND table_name = 'gad_stock_inbound' AND column_name = 'acceptance_id');
SET @s := IF(@c = 0,
  'ALTER TABLE gad_stock_inbound
     ADD COLUMN acceptance_id bigint NULL COMMENT ''验收单ID（=receipt.id，冗余便于检索）'' AFTER receipt_id,
     ADD COLUMN task_id bigint NULL COMMENT ''采购任务ID'' AFTER acceptance_id,
     ADD COLUMN request_id bigint NULL COMMENT ''请购单ID'' AFTER task_id,
     ADD COLUMN review_status varchar(24) NOT NULL DEFAULT ''NOT_REQUIRED'' COMMENT ''复核维度：NOT_REQUIRED/PENDING/APPROVED/REJECTED'' AFTER request_id,
     ADD COLUMN reviewer_id bigint NULL COMMENT ''复核人'' AFTER review_status,
     ADD COLUMN reviewed_at datetime(3) NULL COMMENT ''复核时间'' AFTER reviewer_id,
     ADD COLUMN del_flag char(1) NOT NULL DEFAULT ''0'' COMMENT ''删除标志(0存在 2删除)'' AFTER reviewed_at,
     ADD COLUMN version_no int NOT NULL DEFAULT 0 COMMENT ''乐观锁版本'' AFTER del_flag,
     ADD KEY idx_gad_stock_inbound_receipt (receipt_id, status)',
  'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
           WHERE table_schema = DATABASE() AND table_name = 'gad_stock_inbound_line' AND column_name = 'request_line_id');
SET @s := IF(@c = 0,
  'ALTER TABLE gad_stock_inbound_line
     ADD COLUMN request_line_id bigint NULL COMMENT ''请购明细ID'' AFTER receipt_line_id,
     ADD COLUMN stock_unit_code varchar(32) NULL COMMENT ''库存单位'' AFTER request_line_id,
     ADD COLUMN conversion_factor decimal(18,6) NOT NULL DEFAULT 1.000000 COMMENT ''验收单位→库存单位系数'' AFTER stock_unit_code',
  'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
           WHERE table_schema = DATABASE() AND table_name = 'gad_stock_return' AND column_name = 'return_type');
SET @s := IF(@c = 0,
  'ALTER TABLE gad_stock_return
     ADD COLUMN return_type varchar(24) NOT NULL DEFAULT ''STOCK_RETURN'' COMMENT ''STOCK_RETURN 领用退库 / ACCEPTANCE_RETURN 验收不合格退回，语义不得混用'' AFTER return_reason,
     ADD COLUMN acceptance_line_id bigint NULL COMMENT ''验收明细ID（ACCEPTANCE_RETURN 必填）'' AFTER return_type,
     ADD COLUMN del_flag char(1) NOT NULL DEFAULT ''0'' COMMENT ''删除标志(0存在 2删除)'' AFTER return_type',
  'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- ============================================================
-- 8) 账务台账与月度结账（GAD-02.1.8）
--    四类金额分列：采购发生 / 验收 / 发票 / 付款；台账不落实体表，用视图投影
-- ============================================================

CREATE TABLE IF NOT EXISTS gad_invoice_register (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '所属公司ID',
    supplier_id         BIGINT       NOT NULL COMMENT '供应商ID',
    supplier_name_snapshot VARCHAR(200) DEFAULT NULL COMMENT '供应商名称快照',
    invoice_no          VARCHAR(64)  NOT NULL COMMENT '发票号码',
    invoice_code        VARCHAR(64)  DEFAULT NULL COMMENT '发票代码',
    invoice_date        DATE         NOT NULL COMMENT '开票日期',
    invoice_type        VARCHAR(24)  NOT NULL DEFAULT 'VAT_SPECIAL' COMMENT 'VAT_SPECIAL/VAT_COMMON/OTHER',
    amount              DECIMAL(20,6) NOT NULL COMMENT '价税合计',
    tax_amount          DECIMAL(20,6) DEFAULT NULL COMMENT '税额',
    tax_rate            DECIMAL(8,4) DEFAULT NULL COMMENT '税率百分比',
    currency_code       CHAR(3)      NOT NULL DEFAULT 'CNY' COMMENT '币种',
    execution_refs      JSON         DEFAULT NULL COMMENT '关联执行单ID列表',
    request_refs        JSON         DEFAULT NULL COMMENT '关联请购单ID列表',
    is_duplicate        TINYINT      NOT NULL DEFAULT 0 COMMENT '查重命中标记：同供应商+号码+日期已存在',
    duplicate_of_id     BIGINT       DEFAULT NULL COMMENT '疑似重复的来源发票ID',
    attachment_refs     JSON         DEFAULT NULL COMMENT '发票影像附件引用',
    register_channel    VARCHAR(24)  NOT NULL DEFAULT 'MANUAL' COMMENT 'MANUAL/FMS_SYNC',
    sync_batch_no       VARCHAR(64)  DEFAULT NULL COMMENT '财务同步批次号',
    remark              VARCHAR(500) DEFAULT NULL COMMENT '备注',
    created_by          BIGINT       DEFAULT NULL COMMENT '登记人',
    created_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_by          BIGINT       DEFAULT NULL COMMENT '更新人',
    updated_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    version_no          INT          NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    del_flag            CHAR(1)      NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_invoice_dedupe (supplier_id, invoice_no, invoice_date, del_flag),
    KEY idx_gad_invoice_company (company_id, invoice_date, del_flag),
    KEY idx_gad_invoice_sync (sync_batch_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD发票登记（去重键=供应商+号码+开票日期）';

CREATE TABLE IF NOT EXISTS gad_finance_sync_log (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '所属公司ID',
    sync_batch_no       VARCHAR(64)  NOT NULL COMMENT '同步批次号',
    target_system       VARCHAR(32)  NOT NULL DEFAULT 'FMS' COMMENT '目标系统',
    sync_type           VARCHAR(32)  NOT NULL COMMENT 'INVOICE/PAYMENT/PAYABLE/LEDGER',
    period_key          VARCHAR(16)  DEFAULT NULL COMMENT '归属期间 yyyyMM',
    request_payload     JSON         DEFAULT NULL COMMENT '请求摘要（不含凭据）',
    row_count           INT          NOT NULL DEFAULT 0 COMMENT '回传行数',
    status              VARCHAR(24)  NOT NULL COMMENT 'SUCCESS/PARTIAL/FAILED/MISSING',
    error_message       VARCHAR(1000) DEFAULT NULL COMMENT '失败原因',
    missing_fields      JSON         DEFAULT NULL COMMENT '缺失字段清单：付款数据缺失要显示缺失，不得记 0',
    data_as_of          DATETIME(3)  DEFAULT NULL COMMENT '财务数据截止时间',
    synced_by           BIGINT       DEFAULT NULL COMMENT '触发人，定时任务写 NULL 并在 remark 标注',
    synced_at           DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    remark              VARCHAR(500) DEFAULT NULL COMMENT '备注',
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_finance_sync_batch (company_id, sync_batch_no, sync_type),
    KEY idx_gad_finance_sync_period (company_id, period_key, sync_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD财务数据同步日志';

CREATE TABLE IF NOT EXISTS gad_month_close (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '所属公司ID',
    close_no            VARCHAR(64)  NOT NULL COMMENT '结账批次号 GAD-MC-XXXXXX',
    period_key          VARCHAR(16)  NOT NULL COMMENT '结账期间 yyyyMM',
    batch_type          VARCHAR(24)  NOT NULL DEFAULT 'PROVISIONAL' COMMENT 'PROVISIONAL 预结账/FINAL 正式结账',
    status              VARCHAR(24)  NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT/SUBMITTED/REVIEWED/REJECTED/SUPERSEDED/CANCELLED/REOPENED 中的可控子集',
    close_state         VARCHAR(24)  NOT NULL DEFAULT 'OPEN' COMMENT '批次生命周期：PROVISIONAL/FINAL/SUPERSEDED/CANCELLED',
    procurement_amount  DECIMAL(20,6) NOT NULL DEFAULT 0.000000 COMMENT '采购发生净额（含冲销负数，不再单独减退货）',
    acceptance_amount   DECIMAL(20,6) NOT NULL DEFAULT 0.000000 COMMENT '本月验收净额（合格金额-ACCEPTANCE_RETURN）',
    invoice_amount      DECIMAL(20,6) NOT NULL DEFAULT 0.000000 COMMENT '本月发票金额',
    payment_amount      DECIMAL(20,6) DEFAULT NULL COMMENT '本月付款金额，财务未回传时为 NULL（缺失≠0）',
    diff_amount         DECIMAL(20,6) DEFAULT NULL COMMENT '四类金额差异合计',
    currency_code       CHAR(3)      NOT NULL DEFAULT 'CNY' COMMENT '主币种',
    data_missing_flags  JSON         DEFAULT NULL COMMENT '缺失口径清单',
    data_as_of          DATETIME(3)  DEFAULT NULL COMMENT '数据截止时间',
    submitted_by        BIGINT       DEFAULT NULL COMMENT '提交人',
    submitted_at        DATETIME(3)  DEFAULT NULL COMMENT '提交时间',
    reviewed_by         BIGINT       DEFAULT NULL COMMENT '复核人（不得等于提交人）',
    reviewed_at         DATETIME(3)  DEFAULT NULL COMMENT '复核时间',
    review_opinion      VARCHAR(1000) DEFAULT NULL COMMENT '复核意见',
    reopened_by         BIGINT       DEFAULT NULL COMMENT '重开人',
    reopened_at         DATETIME(3)  DEFAULT NULL COMMENT '重开时间',
    reopen_reason       VARCHAR(1000) DEFAULT NULL COMMENT '重开原因',
    superseded_by_id    BIGINT       DEFAULT NULL COMMENT '被哪个批次取代',
    version_no          INT          NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    del_flag            CHAR(1)      NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
    remark              VARCHAR(500) DEFAULT NULL COMMENT '备注',
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_month_close_no (company_id, close_no, del_flag),
    KEY idx_gad_month_close_period (company_id, period_key, close_state)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD月度结账批次';

CREATE TABLE IF NOT EXISTS gad_month_close_snapshot (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '所属公司ID',
    close_id            BIGINT       NOT NULL COMMENT '结账批次ID',
    period_key          VARCHAR(16)  NOT NULL COMMENT '期间 yyyyMM',
    snapshot_type       VARCHAR(32)  NOT NULL COMMENT 'LEDGER_SUMMARY/DIMENSION/SUPPLIER/ITEM/CATEGORY',
    dimension_json      JSON         DEFAULT NULL COMMENT '维度组合（供应商/分类/物品/币种）',
    procurement_amount  DECIMAL(20,6) NOT NULL DEFAULT 0.000000 COMMENT '采购发生净额',
    acceptance_amount   DECIMAL(20,6) NOT NULL DEFAULT 0.000000 COMMENT '验收净额',
    invoice_amount      DECIMAL(20,6) NOT NULL DEFAULT 0.000000 COMMENT '发票金额',
    payment_amount      DECIMAL(20,6) DEFAULT NULL COMMENT '付款金额，缺失为 NULL',
    row_count           INT          NOT NULL DEFAULT 0 COMMENT '快照行数',
    created_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    KEY idx_gad_close_snapshot (close_id, snapshot_type),
    KEY idx_gad_close_snapshot_period (company_id, period_key, snapshot_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD月度结账快照';

CREATE TABLE IF NOT EXISTS gad_reconciliation_diff (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '所属公司ID',
    diff_no             VARCHAR(64)  NOT NULL COMMENT '差异编号 GAD-DF-XXXXXX',
    period_key          VARCHAR(16)  NOT NULL COMMENT '首次发现期间 yyyyMM',
    current_period_key  VARCHAR(16)  NOT NULL COMMENT '当前滚动期间 yyyyMM',
    diff_type           VARCHAR(32)  NOT NULL COMMENT 'PROCUREMENT_VS_ACCEPTANCE/ACCEPTANCE_VS_INVOICE/INVOICE_VS_PAYMENT/EXECUTION_MISSING',
    dimension_json      JSON         DEFAULT NULL COMMENT '维度（供应商/分类/物品/单据）',
    source_business_type VARCHAR(48) DEFAULT NULL COMMENT '来源业务类型',
    source_business_id  BIGINT       DEFAULT NULL COMMENT '来源业务ID',
    left_amount         DECIMAL(20,6) NOT NULL DEFAULT 0.000000 COMMENT 'GAD 侧金额',
    right_amount        DECIMAL(20,6) DEFAULT NULL COMMENT '财务侧金额，缺失为 NULL',
    diff_amount         DECIMAL(20,6) NOT NULL DEFAULT 0.000000 COMMENT '差异金额（绝对值口径由 diff_type 决定）',
    currency_code       CHAR(3)      NOT NULL DEFAULT 'CNY' COMMENT '币种',
    status              VARCHAR(24)  NOT NULL DEFAULT 'OPEN' COMMENT 'OPEN/CARRY_FORWARD/PROCESSING/CLOSED/ESCALATED',
    carry_periods       INT          NOT NULL DEFAULT 0 COMMENT '已滚动期数，≥3 触发升级',
    handler_id          BIGINT       DEFAULT NULL COMMENT '处理责任人',
    escalated_at        DATETIME(3)  DEFAULT NULL COMMENT '升级时间',
    close_reason        VARCHAR(1000) DEFAULT NULL COMMENT '关闭原因',
    closed_by           BIGINT       DEFAULT NULL COMMENT '关闭人',
    closed_at           DATETIME(3)  DEFAULT NULL COMMENT '关闭时间',
    created_by          BIGINT       DEFAULT NULL COMMENT '创建人',
    created_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_by          BIGINT       DEFAULT NULL COMMENT '更新人',
    updated_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    version_no          INT          NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    del_flag            CHAR(1)      NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_diff_no (company_id, diff_no, del_flag),
    KEY idx_gad_diff_status (company_id, status, current_period_key),
    KEY idx_gad_diff_source (source_business_type, source_business_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD对账差异（跨期滚动，超阈值阻断结账）';

-- 采购台账视图：四类金额分列，不落物理表（02.1.8 裁决）
CREATE OR REPLACE VIEW v_gad_purchase_ledger AS
SELECT c.company_id                                   AS company_id,
       c.request_id                                   AS request_id,
       c.id                                           AS execution_id,
       c.execution_no                                 AS execution_no,
       c.task_id                                      AS task_id,
       c.supplier_id                                  AS supplier_id,
       c.supplier_name_snapshot                       AS supplier_name_snapshot,
       c.executor_id                                  AS executor_id,
       c.purchase_date                                AS purchase_date,
       DATE_FORMAT(c.purchase_date, '%Y%m')            AS period_key,
       c.currency_code                                AS currency_code,
       c.amount                                       AS procurement_amount,
       CAST(NULL AS DECIMAL(20, 6))                   AS acceptance_amount,
       CAST(NULL AS DECIMAL(20, 6))                   AS invoice_amount,
       CAST(NULL AS DECIMAL(20, 6))                   AS payment_amount,
       'CONFIRMED'                                    AS amount_basis,
       c.execution_type                               AS execution_type,
       c.po_ref_no                                    AS po_ref_no
  FROM gad_purchase_execution c
 WHERE c.del_flag = '0'
   AND c.status IN ('CONFIRMED', 'REVERSED');

-- ============================================================
-- 9) 报表导出留痕（GAD-02.1.9）
-- ============================================================

CREATE TABLE IF NOT EXISTS gad_report_export_log (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '所属公司ID',
    report_code         VARCHAR(32)  NOT NULL COMMENT '报表编号：PR-01~PR-10 固定，新增自 PR-11',
    report_name         VARCHAR(200) NOT NULL COMMENT '报表名称快照',
    exporter_id         BIGINT       NOT NULL COMMENT '导出人',
    exporter_name       VARCHAR(64)  DEFAULT NULL COMMENT '导出人登录名快照',
    export_time         DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    filter_json         JSON         DEFAULT NULL COMMENT '筛选条件快照',
    scope_snapshot      JSON         DEFAULT NULL COMMENT '数据范围快照（公司/部门）',
    data_basis          VARCHAR(24)  NOT NULL DEFAULT 'REALTIME' COMMENT 'REALTIME/SNAPSHOT/PROVISIONAL',
    period_key          VARCHAR(16)  DEFAULT NULL COMMENT '统计期间',
    row_count           INT          NOT NULL DEFAULT 0 COMMENT '导出行数',
    file_id             BIGINT       DEFAULT NULL COMMENT '导出文件ID',
    file_name           VARCHAR(255) DEFAULT NULL COMMENT '导出文件名',
    PRIMARY KEY (id),
    KEY idx_gad_export_report (company_id, report_code, export_time),
    KEY idx_gad_export_exporter (exporter_id, export_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD报表导出留痕';

-- ============================================================
-- 10) 异常处理与业务关闭（GAD-02.1.10）
-- ============================================================

SET @c := (SELECT COUNT(*) FROM information_schema.columns
           WHERE table_schema = DATABASE() AND table_name = 'gad_business_exception' AND column_name = 'reopen_count');
SET @s := IF(@c = 0,
  'ALTER TABLE gad_business_exception
     ADD COLUMN org_id bigint NULL COMMENT ''处理组织/部门ID'' AFTER assigned_to,
     ADD COLUMN due_date date NULL COMMENT ''处理期限'' AFTER severity,
     ADD COLUMN overdue_days int NOT NULL DEFAULT 0 COMMENT ''超期天数，由查询时点计算落库'' AFTER due_date,
     ADD COLUMN escalation_level int NOT NULL DEFAULT 0 COMMENT ''升级层级，定时任务只升级不改业务状态'' AFTER overdue_days,
     ADD COLUMN escalated_at datetime(3) NULL COMMENT ''升级时间'' AFTER escalation_level,
     ADD COLUMN resolution_type varchar(32) NULL COMMENT ''解决方式：CORRECTED/REVERSED/WAIVED/CLOSED_WITH_NOTE/OTHER'' AFTER resolution,
     ADD COLUMN attachment_refs json NULL COMMENT ''附件引用'' AFTER resolution_type,
     ADD COLUMN reopen_count int NOT NULL DEFAULT 0 COMMENT ''重开次数（重开是动作，不设 REOPENED 常驻状态）'' AFTER attachment_refs,
     ADD COLUMN updated_by bigint NULL COMMENT ''更新人'' AFTER reopen_count,
     ADD COLUMN del_flag char(1) NOT NULL DEFAULT ''0'' COMMENT ''删除标志(0存在 2删除)'' AFTER updated_by,
     ADD COLUMN version_no int NOT NULL DEFAULT 0 COMMENT ''乐观锁版本'' AFTER del_flag,
     ADD KEY idx_gad_exception_status (company_id, status, due_date)',
  'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

CREATE TABLE IF NOT EXISTS gad_exception_action (
    id                  BIGINT       NOT NULL COMMENT '主键，Snowflake ID',
    company_id          BIGINT       NOT NULL COMMENT '所属公司ID',
    exception_id        BIGINT       NOT NULL COMMENT '异常ID',
    action_code         VARCHAR(32)  NOT NULL COMMENT 'ASSIGN/PROCESS/RESOLVE/SUBMIT_REVIEW/REVIEW_APPROVE/REVIEW_REJECT/CLOSE/REOPEN/ESCALATE',
    from_status         VARCHAR(24)  DEFAULT NULL COMMENT '变更前主状态',
    to_status           VARCHAR(24)  DEFAULT NULL COMMENT '变更后主状态',
    action_note         VARCHAR(1000) DEFAULT NULL COMMENT '动作说明（驳回/重开必填）',
    attachment_refs     JSON         DEFAULT NULL COMMENT '附件引用',
    operator_id         BIGINT       NOT NULL COMMENT '操作人',
    operator_name       VARCHAR(64)  DEFAULT NULL COMMENT '操作人登录名快照',
    created_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    KEY idx_gad_exception_action (exception_id, created_at),
    KEY idx_gad_exception_action_company (company_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD异常处理动作留痕（只追加）';

-- ============================================================
-- 11) 统一编码引擎规则（sys_number_rule，业务侧调 BusinessNumberService.generate）
--     编号形态：GAD-IT-000001 / GAD-PR-000001 / GAD-PT-… / GAD-EP-… / GAD-RC-…
--               GAD-SI-… / GAD-MC-… / GAD-DF-… / GAD-EX-…
-- ============================================================

INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT x.id, x.rule_code, x.rule_name, x.business_type, 1, 100, NULL,
       'NEVER', 'GLOBAL', NULL, 1, 1, 6,
       NULL, 'EXPAND', NULL, NULL, 1, x.remark,
       'admin', NOW(), 'admin', NOW(), '0'
FROM (
    SELECT 202612161600000001 AS id, 'GAD_SUPPLY_ITEM' AS rule_code, 'GAD行政物品编码' AS rule_name,
           'GAD_SUPPLY_ITEM' AS business_type, 'GAD-IT-XXXXXX（02.1.1 物品建档）' AS remark
    UNION ALL SELECT 202612161600000002, 'GAD_PURCHASE_REQUEST', 'GAD请购单号', 'GAD_PURCHASE_REQUEST', 'GAD-PR-XXXXXX（02.1.3 请购）'
    UNION ALL SELECT 202612161600000003, 'GAD_PURCHASE_TASK', 'GAD采购任务号', 'GAD_PURCHASE_TASK', 'GAD-PT-XXXXXX（02.1.4 任务分派）'
    UNION ALL SELECT 202612161600000004, 'GAD_PURCHASE_EXECUTION', 'GAD采购执行号', 'GAD_PURCHASE_EXECUTION', 'GAD-EP-XXXXXX（02.1.5 采购执行）'
    UNION ALL SELECT 202612161600000005, 'GAD_ARRIVAL', 'GAD到货登记号', 'GAD_ARRIVAL', 'GAD-RC-XXXXXX（02.1.6 到货登记）'
    UNION ALL SELECT 202612161600000006, 'GAD_STOCK_INBOUND', 'GAD入库单号', 'GAD_STOCK_INBOUND', 'GAD-SI-XXXXXX（02.1.7 库存入库）'
    UNION ALL SELECT 202612161600000007, 'GAD_MONTH_CLOSE', 'GAD月度结账批次号', 'GAD_MONTH_CLOSE', 'GAD-MC-XXXXXX（02.1.8 月度结账）'
    UNION ALL SELECT 202612161600000008, 'GAD_RECONCILIATION_DIFF', 'GAD对账差异编号', 'GAD_RECONCILIATION_DIFF', 'GAD-DF-XXXXXX（02.1.8 对账差异）'
    UNION ALL SELECT 202612161600000009, 'GAD_EXCEPTION', 'GAD异常编号', 'GAD_EXCEPTION', 'GAD-EX-XXXXXX（02.1.10 异常处理）'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule r
                   WHERE r.rule_code = x.rule_code AND r.version = 1 AND r.del_flag = '0');

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value, source_field,
     format_pattern, mapping_config, segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value, NULL,
       x.format_pattern, NULL, x.segment_order, 1, NULL, NOW()
FROM (
    SELECT 202612161600000101 AS id, 'GAD_SUPPLY_ITEM' AS rule_code, 'item_prefix' AS segment_code,
           '固定前缀' AS segment_name, 'FIXED' AS segment_type, 'GAD-IT' AS segment_value,
           NULL AS format_pattern, 1 AS segment_order
    UNION ALL SELECT 202612161600000102, 'GAD_SUPPLY_ITEM', 'item_seq', '流水号', 'SEQUENCE', NULL, NULL, 2
    UNION ALL SELECT 202612161600000111, 'GAD_PURCHASE_REQUEST', 'pr_prefix', '固定前缀', 'FIXED', 'GAD-PR', NULL, 1
    UNION ALL SELECT 202612161600000112, 'GAD_PURCHASE_REQUEST', 'pr_seq', '流水号', 'SEQUENCE', NULL, NULL, 2
    UNION ALL SELECT 202612161600000121, 'GAD_PURCHASE_TASK', 'pt_prefix', '固定前缀', 'FIXED', 'GAD-PT', NULL, 1
    UNION ALL SELECT 202612161600000122, 'GAD_PURCHASE_TASK', 'pt_seq', '流水号', 'SEQUENCE', NULL, NULL, 2
    UNION ALL SELECT 202612161600000131, 'GAD_PURCHASE_EXECUTION', 'ep_prefix', '固定前缀', 'FIXED', 'GAD-EP', NULL, 1
    UNION ALL SELECT 202612161600000132, 'GAD_PURCHASE_EXECUTION', 'ep_seq', '流水号', 'SEQUENCE', NULL, NULL, 2
    UNION ALL SELECT 202612161600000141, 'GAD_ARRIVAL', 'rc_prefix', '固定前缀', 'FIXED', 'GAD-RC', NULL, 1
    UNION ALL SELECT 202612161600000142, 'GAD_ARRIVAL', 'rc_seq', '流水号', 'SEQUENCE', NULL, NULL, 2
    UNION ALL SELECT 202612161600000151, 'GAD_STOCK_INBOUND', 'si_prefix', '固定前缀', 'FIXED', 'GAD-SI', NULL, 1
    UNION ALL SELECT 202612161600000152, 'GAD_STOCK_INBOUND', 'si_seq', '流水号', 'SEQUENCE', NULL, NULL, 2
    UNION ALL SELECT 202612161600000161, 'GAD_MONTH_CLOSE', 'mc_prefix', '固定前缀', 'FIXED', 'GAD-MC', NULL, 1
    UNION ALL SELECT 202612161600000162, 'GAD_MONTH_CLOSE', 'mc_seq', '流水号', 'SEQUENCE', NULL, NULL, 2
    UNION ALL SELECT 202612161600000171, 'GAD_RECONCILIATION_DIFF', 'df_prefix', '固定前缀', 'FIXED', 'GAD-DF', NULL, 1
    UNION ALL SELECT 202612161600000172, 'GAD_RECONCILIATION_DIFF', 'df_seq', '流水号', 'SEQUENCE', NULL, NULL, 2
    UNION ALL SELECT 202612161600000181, 'GAD_EXCEPTION', 'ex_prefix', '固定前缀', 'FIXED', 'GAD-EX', NULL, 1
    UNION ALL SELECT 202612161600000182, 'GAD_EXCEPTION', 'ex_seq', '流水号', 'SEQUENCE', NULL, NULL, 2
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code AND r.version = 1 AND r.del_flag = '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s
                   WHERE s.rule_id = r.id AND s.segment_code = x.segment_code);

-- ============================================================
-- 12) 菜单与权限：行政管理(4653) 下新增「零星采购」页面 + 按钮权限
--     组件路径对应 bory-ui/src/views/gad/purchase/**
-- ============================================================

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, 4653, x.order_num, x.path, x.component, '', '',
       1, 0, 'C', '0', '0', x.perms, '#', 'admin', NOW(), x.remark
FROM (
    SELECT 4700 AS menu_id, '采购看板' AS menu_name, 5 AS order_num, 'purchase-dashboard' AS path,
           'gad/purchase/dashboard/index' AS component, 'gad:supply:dashboard:view' AS perms,
           'GAD-02 零星采购看板' AS remark
    UNION ALL SELECT 4701, '采购物品档案', 6, 'purchase-item', 'gad/purchase/item/index', 'gad:supply:item:list', 'GAD-02.1.1'
    UNION ALL SELECT 4702, '物品分类', 7, 'purchase-item-category', 'gad/purchase/item-category/index', 'gad:supply:category:list', 'GAD-02.1.1'
    UNION ALL SELECT 4703, '物品供应商关联', 8, 'purchase-supplier', 'gad/purchase/supplier/index', 'gad:supply:supplier:list', 'GAD-02.1.2'
    UNION ALL SELECT 4704, '零星采购请购', 9, 'purchase-requisition', 'gad/purchase/requisition/index', 'gad:supply:requisition:list', 'GAD-02.1.3'
    UNION ALL SELECT 4705, '采购任务分派', 10, 'purchase-task', 'gad/purchase/task/index', 'gad:supply:task:list', 'GAD-02.1.4'
    UNION ALL SELECT 4706, '采购执行', 11, 'purchase-execution', 'gad/purchase/execution/index', 'gad:supply:execution:list', 'GAD-02.1.5'
    UNION ALL SELECT 4707, '到货登记', 12, 'purchase-arrival', 'gad/purchase/arrival/index', 'gad:supply:arrival:list', 'GAD-02.1.6'
    UNION ALL SELECT 4708, '采购验收', 13, 'purchase-acceptance', 'gad/purchase/acceptance/index', 'gad:supply:acceptance:list', 'GAD-02.1.6'
    UNION ALL SELECT 4709, '库存作业', 14, 'purchase-stock', 'gad/purchase/stock/index', 'gad:supply:stock:list', 'GAD-02.1.7'
    UNION ALL SELECT 4710, '退库与返还', 15, 'purchase-return', 'gad/purchase/return/index', 'gad:supply:return:list', 'GAD-02.2.3'
    UNION ALL SELECT 4711, '采购账务台账', 16, 'purchase-ledger', 'gad/purchase/ledger/index', 'gad:supply:ledger:list', 'GAD-02.1.8'
    UNION ALL SELECT 4712, '月度结账', 17, 'purchase-month-close', 'gad/purchase/month-close/index', 'gad:supply:close:list', 'GAD-02.1.8'
    UNION ALL SELECT 4713, '采购统计报表', 18, 'purchase-report', 'gad/purchase/report/index', 'gad:supply:report:list', 'GAD-02.1.9'
    UNION ALL SELECT 4714, '异常与业务关闭', 19, 'purchase-exception', 'gad/purchase/exception/index', 'gad:supply:exception:list', 'GAD-02.1.10'
    UNION ALL SELECT 4715, '直接采购限额', 20, 'purchase-direct-limit', 'gad/purchase/direct-limit/index', 'gad:supply:limit:list', 'GAD-02.1.5 授权配置'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, x.parent_id, x.order_num, '', NULL, NULL, '',
       1, 0, 'F', '0', '0', x.perms, '#', 'admin', NOW(), 'GAD-02 零星采购'
FROM (
    SELECT 4721 AS menu_id, '物品查询' AS menu_name, 4701 AS parent_id, 1 AS order_num, 'gad:supply:item:query' AS perms
    UNION ALL SELECT 4722, '物品新增', 4701, 2, 'gad:supply:item:add'
    UNION ALL SELECT 4723, '物品修改', 4701, 3, 'gad:supply:item:edit'
    UNION ALL SELECT 4724, '物品提交确认', 4701, 4, 'gad:supply:item:submit'
    UNION ALL SELECT 4725, '物品确认/驳回', 4701, 5, 'gad:supply:item:confirm'
    UNION ALL SELECT 4726, '物品停用/启用', 4701, 6, 'gad:supply:item:suspend'
    UNION ALL SELECT 4727, '物品关闭', 4701, 7, 'gad:supply:item:close'
    UNION ALL SELECT 4728, '物品删除', 4701, 8, 'gad:supply:item:remove'
    UNION ALL SELECT 4731, '分类查询', 4702, 1, 'gad:supply:category:query'
    UNION ALL SELECT 4732, '分类新增', 4702, 2, 'gad:supply:category:add'
    UNION ALL SELECT 4733, '分类修改', 4702, 3, 'gad:supply:category:edit'
    UNION ALL SELECT 4734, '分类启停', 4702, 4, 'gad:supply:category:enable'
    UNION ALL SELECT 4735, '分类删除', 4702, 5, 'gad:supply:category:remove'
    UNION ALL SELECT 4741, '关联查询', 4703, 1, 'gad:supply:supplier:query'
    UNION ALL SELECT 4742, '关联新增', 4703, 2, 'gad:supply:supplier:add'
    UNION ALL SELECT 4743, '关联修改', 4703, 3, 'gad:supply:supplier:edit'
    UNION ALL SELECT 4744, '关联终止/启停', 4703, 4, 'gad:supply:supplier:terminate'
    UNION ALL SELECT 4745, '报价登记', 4703, 5, 'gad:supply:supplier:quotation'
    UNION ALL SELECT 4751, '请购查询', 4704, 1, 'gad:supply:requisition:query'
    UNION ALL SELECT 4752, '请购新增', 4704, 2, 'gad:supply:requisition:add'
    UNION ALL SELECT 4753, '请购修改', 4704, 3, 'gad:supply:requisition:edit'
    UNION ALL SELECT 4754, '请购提交', 4704, 4, 'gad:supply:requisition:submit'
    UNION ALL SELECT 4755, '请购撤回', 4704, 5, 'gad:supply:requisition:withdraw'
    UNION ALL SELECT 4756, '请购审核', 4704, 6, 'gad:supply:requisition:review'
    UNION ALL SELECT 4757, '请购变更', 4704, 7, 'gad:supply:requisition:change'
    UNION ALL SELECT 4758, '请购关闭', 4704, 8, 'gad:supply:requisition:close'
    UNION ALL SELECT 4759, '请购取消', 4704, 9, 'gad:supply:requisition:cancel'
    UNION ALL SELECT 4761, '任务查询', 4705, 1, 'gad:supply:task:query'
    UNION ALL SELECT 4762, '任务分派', 4705, 2, 'gad:supply:task:assign'
    UNION ALL SELECT 4763, '任务修改', 4705, 3, 'gad:supply:task:edit'
    UNION ALL SELECT 4764, '任务变更申请', 4705, 4, 'gad:supply:task:change'
    UNION ALL SELECT 4765, '任务完成提交', 4705, 5, 'gad:supply:task:complete'
    UNION ALL SELECT 4766, '任务结果确认', 4705, 6, 'gad:supply:task:confirm'
    UNION ALL SELECT 4767, '任务关闭', 4705, 7, 'gad:supply:task:close'
    UNION ALL SELECT 4771, '执行查询', 4706, 1, 'gad:supply:execution:query'
    UNION ALL SELECT 4772, '执行登记', 4706, 2, 'gad:supply:execution:add'
    UNION ALL SELECT 4773, '执行修改', 4706, 3, 'gad:supply:execution:edit'
    UNION ALL SELECT 4774, '执行确认', 4706, 4, 'gad:supply:execution:confirm'
    UNION ALL SELECT 4775, '执行取消', 4706, 5, 'gad:supply:execution:cancel'
    UNION ALL SELECT 4776, '执行冲销', 4706, 6, 'gad:supply:execution:reverse'
    UNION ALL SELECT 4781, '到货查询', 4707, 1, 'gad:supply:arrival:query'
    UNION ALL SELECT 4782, '到货登记', 4707, 2, 'gad:supply:arrival:add'
    UNION ALL SELECT 4783, '到货修改', 4707, 3, 'gad:supply:arrival:edit'
    UNION ALL SELECT 4784, '到货取消', 4707, 4, 'gad:supply:arrival:cancel'
    UNION ALL SELECT 4786, '验收查询', 4708, 1, 'gad:supply:acceptance:query'
    UNION ALL SELECT 4787, '验收登记', 4708, 2, 'gad:supply:acceptance:add'
    UNION ALL SELECT 4788, '验收提交', 4708, 3, 'gad:supply:acceptance:submit'
    UNION ALL SELECT 4789, '验收复核', 4708, 4, 'gad:supply:acceptance:review'
    UNION ALL SELECT 4790, '验收转入库', 4708, 5, 'gad:supply:acceptance:inbound'
    UNION ALL SELECT 4791, '库存查询', 4709, 1, 'gad:supply:stock:query'
    UNION ALL SELECT 4792, '入库提交', 4709, 2, 'gad:supply:stock:inbound'
    UNION ALL SELECT 4793, '入库确认', 4709, 3, 'gad:supply:stock:confirm'
    UNION ALL SELECT 4794, '领用出库', 4709, 4, 'gad:supply:stock:issue'
    UNION ALL SELECT 4795, '库存调整', 4709, 5, 'gad:supply:stock:adjust'
    UNION ALL SELECT 4796, '退库查询', 4710, 1, 'gad:supply:return:query'
    UNION ALL SELECT 4797, '退库登记', 4710, 2, 'gad:supply:return:add'
    UNION ALL SELECT 4798, '退库确认', 4710, 3, 'gad:supply:return:confirm'
    UNION ALL SELECT 4799, '台账查询', 4711, 1, 'gad:supply:ledger:query'
    UNION ALL SELECT 4801, '发票登记', 4711, 2, 'gad:supply:ledger:invoice'
    UNION ALL SELECT 4802, '财务同步', 4711, 3, 'gad:supply:ledger:sync'
    UNION ALL SELECT 4803, '对账与差异', 4711, 4, 'gad:supply:ledger:reconcile'
    UNION ALL SELECT 4804, '差异关闭', 4711, 5, 'gad:supply:ledger:diff:close'
    UNION ALL SELECT 4806, '结账提交', 4712, 1, 'gad:supply:close:submit'
    UNION ALL SELECT 4807, '结账复核', 4712, 2, 'gad:supply:close:review'
    UNION ALL SELECT 4808, '结账重开', 4712, 3, 'gad:supply:close:reopen'
    UNION ALL SELECT 4811, '报表查询', 4713, 1, 'gad:supply:report:query'
    UNION ALL SELECT 4812, '报表导出', 4713, 2, 'gad:supply:report:export'
    UNION ALL SELECT 4813, '异常查询', 4714, 1, 'gad:supply:exception:query'
    UNION ALL SELECT 4814, '异常登记', 4714, 2, 'gad:supply:exception:add'
    UNION ALL SELECT 4815, '异常分派', 4714, 3, 'gad:supply:exception:assign'
    UNION ALL SELECT 4816, '异常处理/解决', 4714, 4, 'gad:supply:exception:resolve'
    UNION ALL SELECT 4817, '异常复核', 4714, 5, 'gad:supply:exception:review'
    UNION ALL SELECT 4818, '异常关闭', 4714, 6, 'gad:supply:exception:close'
    UNION ALL SELECT 4819, '异常重开', 4714, 7, 'gad:supply:exception:reopen'
    UNION ALL SELECT 4821, '看板查询', 4700, 1, 'gad:supply:dashboard:query'
    UNION ALL SELECT 4822, '限额查询', 4715, 1, 'gad:supply:limit:query'
    UNION ALL SELECT 4823, '限额新增', 4715, 2, 'gad:supply:limit:add'
    UNION ALL SELECT 4824, '限额修改', 4715, 3, 'gad:supply:limit:edit'
    UNION ALL SELECT 4825, '限额启停', 4715, 4, 'gad:supply:limit:enable'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.menu_id BETWEEN 4700 AND 4899
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm
                   WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);
