-- GAD-02.1.1 物品建档补齐：快速新增来源、判重归一化键、变更留痕表
-- 依赖 20261216_gad02_procurement_flow.sql（gad_item 扩展列）
-- 全部语句可重复执行：加列用 information_schema 守卫，建表用 IF NOT EXISTS。

-- ---------------------------------------------------------------------------
-- 1. gad_item：快速新增与判重所需字段（02.1.1 §6.3 Q3 / §5 判重 / §10.3）
-- ---------------------------------------------------------------------------
SET @c := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'gad_item' AND column_name = 'created_from');
SET @s := IF(@c = 0,
    'ALTER TABLE gad_item ADD COLUMN created_from varchar(24) NOT NULL DEFAULT ''FORMAL'' COMMENT ''建档入口 FORMAL/PURCHASE_QUICK'' AFTER status',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'gad_item' AND column_name = 'source_bill_id');
SET @s := IF(@c = 0,
    'ALTER TABLE gad_item ADD COLUMN source_bill_id bigint NULL COMMENT ''快速新增来源单据ID（请购单）'' AFTER created_from',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'gad_item' AND column_name = 'superseded_by_item_id');
SET @s := IF(@c = 0,
    'ALTER TABLE gad_item ADD COLUMN superseded_by_item_id bigint NULL COMMENT ''确认时命中同物，指向存留物品（§10.4）'' AFTER source_bill_id',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'gad_item' AND column_name = 'name_normalized');
SET @s := IF(@c = 0,
    'ALTER TABLE gad_item ADD COLUMN name_normalized varchar(200) NOT NULL DEFAULT '''' COMMENT ''归一化名称，判重用'' AFTER source_bill_id',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'gad_item' AND column_name = 'spec_normalized');
SET @s := IF(@c = 0,
    'ALTER TABLE gad_item ADD COLUMN spec_normalized varchar(300) NOT NULL DEFAULT '''' COMMENT ''归一化规格，判重用；空规格存空串'' AFTER name_normalized',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'gad_item' AND column_name = 'stock_managed_changed_at');
SET @s := IF(@c = 0,
    'ALTER TABLE gad_item ADD COLUMN stock_managed_changed_at datetime(3) NULL COMMENT ''库存属性变更时间（§10.3）'' AFTER spec_normalized',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- 状态注释按 02.1.1 §10 冻结口径修正（原注释是 GAD-02.02 的 ACTIVE/DISABLED）
ALTER TABLE gad_item MODIFY COLUMN status varchar(20) NOT NULL
    COMMENT 'DRAFT/PENDING_CONFIRM/ACTIVE/SUSPENDED/CLOSED';

-- 判重三元组：归一化名称 + 叶子分类 + 归一化规格（§5.1，单位不进键）
SET @c := (SELECT COUNT(*) FROM information_schema.statistics
    WHERE table_schema = DATABASE() AND table_name = 'gad_item' AND index_name = 'uk_gad_item_duplicate');
SET @s := IF(@c = 0,
    'ALTER TABLE gad_item ADD UNIQUE KEY uk_gad_item_duplicate (company_id, category_id, name_normalized, spec_normalized, del_flag)',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.statistics
    WHERE table_schema = DATABASE() AND table_name = 'gad_item' AND index_name = 'idx_gad_item_source_bill');
SET @s := IF(@c = 0,
    'ALTER TABLE gad_item ADD KEY idx_gad_item_source_bill (source_bill_id)',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- ---------------------------------------------------------------------------
-- 2. gad_item_change_log：关键资料变更留痕（F4，只追加不覆盖）
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_item_change_log (
    id              bigint       NOT NULL COMMENT '主键，Snowflake ID',
    company_id      bigint       NOT NULL COMMENT '所属公司ID',
    item_id         bigint       NOT NULL COMMENT '物品ID',
    item_code       varchar(64)  NULL     COMMENT '物品编码快照',
    change_field    varchar(64)  NOT NULL COMMENT '变更字段（数据库列名）',
    before_value    varchar(500) NULL     COMMENT '变更前值',
    after_value     varchar(500) NULL     COMMENT '变更后值',
    change_reason   varchar(500) NULL     COMMENT '变更原因',
    operator_id     bigint       NOT NULL COMMENT '变更人',
    operator_name   varchar(64)  NULL     COMMENT '变更人名称快照',
    created_at      datetime(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '变更时间',
    PRIMARY KEY (id),
    KEY idx_gad_item_change_log_item (company_id, item_id, created_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = 'GAD 行政物品关键资料变更留痕（02.1.1 §9，只追加）';
