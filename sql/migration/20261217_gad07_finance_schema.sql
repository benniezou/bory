-- ============================================================
-- GAD-07 员工餐厅 批次7C：餐厅日常费用、费用归集交接、营业日统计快照建表（3 张表）
--   1. gad_canteen_expense           GAD餐厅日常费用登记
--   2. gad_canteen_expense_sync_log  GAD餐厅费用归集交接记录
--   3. gad_canteen_daily_statistics  GAD餐厅营业日统计快照
--
-- 建表语句与 deploy/gad/02-DDL/原文/批次08-GAD-07员工餐厅.sql 保持一致（逐字摘录，未改动）。
-- 幂等：CREATE TABLE IF NOT EXISTS，可重复执行。
-- 回滚（仅回滚本批，注意先备份数据）：
--   DROP TABLE IF EXISTS gad_canteen_daily_statistics;
--   DROP TABLE IF EXISTS gad_canteen_expense_sync_log;
--   DROP TABLE IF EXISTS gad_canteen_expense;
-- 说明：uk_gad_canteen_daily_statistics 含可空列 meal_period_id，MySQL 下 NULL 不参与唯一性判定，
--       全天快照（meal_period_id IS NULL）的幂等由应用层 NULL 安全查询 + 事务内 CAS 保证，
--       并发重复插入由服务层转译为业务冲突提示；如需数据库层强约束，可后续统一改用生成列或非空哨兵值。
-- ============================================================

SET NAMES utf8mb4;

-- ---------------------------------------------------------
-- 18. 餐厅日常费用登记
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_canteen_expense (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    expense_no          VARCHAR(64)  NOT NULL COMMENT '费用编号',
    canteen_id          BIGINT       NOT NULL COMMENT '餐厅ID',
    expense_type        VARCHAR(32)  NOT NULL COMMENT 'UTILITY/CLEANING/EQUIPMENT/SERVICE/OTHER',
    expense_date        DATE         NOT NULL COMMENT '费用发生日期',
    expense_description VARCHAR(1000) NOT NULL COMMENT '费用说明',
    supplier_id         BIGINT       DEFAULT NULL COMMENT '供应商模块供应商ID',
    quantity            DECIMAL(18,4) DEFAULT NULL COMMENT '数量',
    unit_price          DECIMAL(18,4) DEFAULT NULL COMMENT '单价',
    expense_amount      DECIMAL(18,2) NOT NULL COMMENT '费用金额',
    currency_code       VARCHAR(8)   NOT NULL COMMENT '币种',
    status              VARCHAR(20)  NOT NULL DEFAULT 'DRAFT'
                                    COMMENT 'DRAFT/CONFIRMED/CANCELLED',
    confirmed_by        BIGINT       DEFAULT NULL COMMENT '确认人',
    confirmed_at        DATETIME     DEFAULT NULL COMMENT '确认时间',
    gad10_collect_status VARCHAR(20) NOT NULL DEFAULT 'PENDING'
                                    COMMENT 'PENDING/SYNCED/FAILED/REVERSED',
    gad10_expense_id    BIGINT       DEFAULT NULL COMMENT 'GAD-10费用记录ID',
    gad10_synced_at     DATETIME     DEFAULT NULL COMMENT '归集时间',
    remark              VARCHAR(1000) DEFAULT NULL,
    created_by          BIGINT       NOT NULL COMMENT '创建人',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                    ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_canteen_expense_no (company_id, expense_no),
    KEY idx_gad_canteen_expense_date (company_id, canteen_id, expense_date),
    KEY idx_gad_canteen_expense_collect (company_id, gad10_collect_status, expense_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD餐厅日常费用登记';
-- ---------------------------------------------------------
-- 19. 餐厅费用归集交接记录
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_canteen_expense_sync_log (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    source_type         VARCHAR(24)  NOT NULL COMMENT 'CANTEEN_EXPENSE/MEAL_SUBSIDY/OTHER',
    source_id           BIGINT       NOT NULL COMMENT '来源费用记录ID',
    sync_key            VARCHAR(128) NOT NULL COMMENT '归集幂等键',
    target_module       VARCHAR(32)  NOT NULL DEFAULT 'GAD-10',
    target_record_id    BIGINT       DEFAULT NULL COMMENT 'GAD-10目标费用记录ID',
    payload_snapshot    JSON         NOT NULL COMMENT '归集数据快照',
    sync_status         VARCHAR(20)  NOT NULL DEFAULT 'PENDING'
                                    COMMENT 'PENDING/SUCCESS/FAILED/REVERSED',
    attempt_count       INT          NOT NULL DEFAULT 0 COMMENT '尝试次数',
    last_attempt_at     DATETIME     DEFAULT NULL COMMENT '最近尝试时间',
    result_message      VARCHAR(2000) DEFAULT NULL COMMENT '处理结果',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                    ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_canteen_expense_sync_key (company_id, sync_key),
    KEY idx_gad_canteen_expense_sync_source (source_type, source_id),
    KEY idx_gad_canteen_expense_sync_status (company_id, sync_status, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD餐厅费用归集交接记录';
-- ---------------------------------------------------------
-- 20. 餐厅营业日统计快照
-- ---------------------------------------------------------
CREATE TABLE IF NOT EXISTS gad_canteen_daily_statistics (
    id                  BIGINT       NOT NULL COMMENT '主键',
    company_id          BIGINT       NOT NULL COMMENT '公司ID',
    canteen_id          BIGINT       NOT NULL COMMENT '餐厅ID',
    statistics_date     DATE         NOT NULL COMMENT '统计日期',
    meal_period_id      BIGINT       DEFAULT NULL COMMENT '餐次ID，NULL表示全天',
    eligible_count      INT          NOT NULL DEFAULT 0 COMMENT '符合就餐资格人数',
    actual_diner_count  INT          NOT NULL DEFAULT 0 COMMENT '实际就餐人数',
    meal_quantity       DECIMAL(18,4) NOT NULL DEFAULT 0 COMMENT '就餐总份数',
    gross_amount        DECIMAL(18,2) NOT NULL DEFAULT 0 COMMENT '消费总额',
    subsidy_amount      DECIMAL(18,2) NOT NULL DEFAULT 0 COMMENT '补贴总额',
    payable_amount      DECIMAL(18,2) NOT NULL DEFAULT 0 COMMENT '个人应付总额',
    currency_code       VARCHAR(8)   DEFAULT NULL COMMENT '币种',
    generated_at        DATETIME     NOT NULL COMMENT '生成时间',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_canteen_daily_statistics (company_id, canteen_id, statistics_date, meal_period_id),
    KEY idx_gad_canteen_daily_statistics_date (company_id, statistics_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci COMMENT='GAD餐厅营业日统计快照';
