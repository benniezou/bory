-- =====================================================================
-- BE-03.2.1.3 冒烟测试建库脚本（仅测试环境）
--   - 只建 hr_shift 一张表：它是 hr_shift_segment 等表的父表，自身无外键，
--     可以独立建；同时它同时具备 Snowflake 主键、BIGINT 审计列、del_flag、
--     STORED 生成列、3 条 CHECK，是七项冒烟的最小充分样本。
--   - 不建其余 10 张：冒烟不验业务关系，建多了只会让失败原因变模糊。
--   - 前置：MySQL >= 8.0.16（否则 CHECK 被静默忽略），utf8mb4_0900_as_cs 需 8.0+
-- 执行：mysql -h127.0.0.1 -uroot -p < V0__smoke_hr_shift.sql
--      （或由 scripts/quality-gates/hrm-smoke.sh 在 docker 内自动执行）
-- =====================================================================

CREATE DATABASE IF NOT EXISTS `bory_hrm_smoke`
    DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

USE `bory_hrm_smoke`;

DROP TABLE IF EXISTS `hr_shift`;

CREATE TABLE `hr_shift` (
  `id`            BIGINT        NOT NULL COMMENT '主键（Snowflake）',
  `company_id`    BIGINT        NOT NULL COMMENT '所属公司ID',
  `shift_code`    VARCHAR(64)   COLLATE utf8mb4_0900_as_cs NOT NULL COMMENT '班次编码，跨版本同码',
  `shift_name`    VARCHAR(128)  NOT NULL COMMENT '班次名称',
  `version_no`    INT           NOT NULL DEFAULT 1 COMMENT '版本号，从1递增',
  `status`        VARCHAR(20)   COLLATE utf8mb4_0900_as_cs NOT NULL DEFAULT 'DRAFT' COMMENT '状态：DRAFT/ACTIVE/SUPERSEDED',
  `active_shift_code` VARCHAR(64) COLLATE utf8mb4_0900_as_cs
      GENERATED ALWAYS AS (IF(`status` = 'ACTIVE' AND `del_flag` = '0', `shift_code`, NULL)) STORED
      COMMENT '生成列：仅 ACTIVE 且未删除时取 shift_code，用于约束"同码只有一个生效版本"',
  `remark`        VARCHAR(500)  DEFAULT NULL COMMENT '备注',
  `create_by`     BIGINT        DEFAULT NULL COMMENT '创建人',
  `create_time`   DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by`     BIGINT        DEFAULT NULL COMMENT '修改人',
  `update_time`   DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间',
  `del_flag`      CHAR(1)       NOT NULL DEFAULT '0' COMMENT '逻辑删除：0正常，2删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_att_shift_code_version` (`company_id`, `shift_code`, `version_no`),
  UNIQUE KEY `uk_att_shift_active_code`  (`company_id`, `active_shift_code`),
  UNIQUE KEY `uk_att_shift_id_company`   (`id`, `company_id`),
  KEY        `idx_att_shift_status`      (`company_id`, `status`),
  CONSTRAINT `chk_att_shift_status`     CHECK (`status` IN ('DRAFT', 'ACTIVE', 'SUPERSEDED')),
  CONSTRAINT `chk_att_shift_version_no` CHECK (`version_no` >= 1),
  CONSTRAINT `chk_att_shift_del_flag`   CHECK (`del_flag` IN ('0', '2'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '班次版本主表';
