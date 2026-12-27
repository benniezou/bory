-- ============================================================
-- 20261217_gad01_idempotency_record_schema.sql
-- GAD-01 行政基础管理 批次10：公共支撑剩余（业务幂等控制）表结构
-- 来源：deploy/gad/02-DDL/原文/批次01-GAD公共基础表.sql（gad_idempotency_record 原文照抄，未改一字）
-- 幂等说明：CREATE TABLE IF NOT EXISTS，可重复执行
-- 回滚（人工确认后执行，默认注释）：
--   DROP TABLE IF EXISTS gad_idempotency_record;
-- ============================================================

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS `gad_idempotency_record` (
    `id` BIGINT NOT NULL COMMENT 'Snowflake主键',
    `company_id` BIGINT NOT NULL COMMENT '公司ID',
    `idempotency_key` VARCHAR(128) NOT NULL COMMENT '幂等请求键',
    `business_domain` VARCHAR(40) NOT NULL COMMENT '业务域',
    `business_type` VARCHAR(80) NOT NULL COMMENT '业务对象类型',
    `action_code` VARCHAR(60) NOT NULL COMMENT '业务动作编码',
    `request_digest` CHAR(64) NOT NULL COMMENT '请求内容SHA-256摘要',
    `process_status` VARCHAR(24) NOT NULL DEFAULT 'PROCESSING'
        COMMENT '处理状态：PROCESSING、SUCCESS、FAILED',
    `business_id` BIGINT DEFAULT NULL COMMENT '关联业务ID',
    `response_snapshot` JSON DEFAULT NULL COMMENT '原始处理结果快照',
    `error_code` VARCHAR(80) DEFAULT NULL COMMENT '错误编码',
    `error_message` VARCHAR(1000) DEFAULT NULL COMMENT '错误信息',
    `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        COMMENT '创建时间',
    `completed_at` DATETIME(3) DEFAULT NULL COMMENT '完成时间',
    `expires_at` DATETIME(3) DEFAULT NULL COMMENT '允许清理时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_gad_idempotency_company_key`
        (`company_id`, `idempotency_key`),
    KEY `idx_gad_idempotency_business`
        (`company_id`, `business_domain`, `business_type`, `business_id`),
    KEY `idx_gad_idempotency_status`
        (`company_id`, `process_status`, `created_at`),
    KEY `idx_gad_idempotency_expire`
        (`expires_at`)
) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
  COMMENT='GAD业务幂等控制表';
