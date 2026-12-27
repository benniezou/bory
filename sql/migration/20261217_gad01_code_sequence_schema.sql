-- ============================================================
-- 20261217_gad01_code_sequence_schema.sql
-- GAD-01 行政基础管理 批次10：公共支撑剩余（编码流水）表结构
-- 来源：deploy/gad/02-DDL/原文/批次01-GAD公共基础表.sql（gad_code_sequence 原文照抄，未改一字）
-- 幂等说明：CREATE TABLE IF NOT EXISTS，可重复执行
-- 回滚（人工确认后执行，默认注释）：
--   DROP TABLE IF EXISTS gad_code_sequence;
-- ============================================================

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS `gad_code_sequence` (
    `id` BIGINT NOT NULL COMMENT 'Snowflake主键',
    `sequence_key` VARCHAR(80) NOT NULL COMMENT '流水类型编码',
    `sequence_scope` VARCHAR(40) NOT NULL DEFAULT 'GLOBAL'
        COMMENT '流水范围：GLOBAL或公司范围标识',
    `company_id` BIGINT DEFAULT NULL COMMENT '公司ID，集团级流水为空',
    `code_prefix` VARCHAR(40) NOT NULL COMMENT '编码前缀',
    `current_value` BIGINT NOT NULL DEFAULT 0 COMMENT '当前流水值',
    `step_value` INT NOT NULL DEFAULT 1 COMMENT '递增步长',
    `version_no` INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    `created_by` BIGINT DEFAULT NULL COMMENT '创建人',
    `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        COMMENT '创建时间',
    `updated_by` BIGINT DEFAULT NULL COMMENT '修改人',
    `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_gad_code_sequence_scope`
        (`sequence_key`, `sequence_scope`),
    KEY `idx_gad_code_sequence_company`
        (`company_id`)
) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
  COMMENT='GAD业务编码流水表';
