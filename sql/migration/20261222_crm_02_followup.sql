-- ============================================================================
-- 20261222_crm_02_followup.sql
-- BORY CRM P1 DDL — CRM-02 客户跟进管理（4 张表）
--   1) crm_followup_plan              跟进计划（主表）
--   2) crm_customer_activity           客户活动记录（主表）
--   3) crm_customer_activity_contact   活动参与联系人（明细表）
--   4) crm_customer_activity_employee  活动参与内部员工（明细表）
--
-- 口径依据：CRM-02 详细设计与 DDL 复核 + CRM-09.3 字段与索引统一审计（最终口径）
--   - 主表公共字段：id、company_id、create_by、create_time、update_by、update_time、del_flag、version（默认 1）
--   - 明细表公共字段：id、company_id、create_by、create_time、update_by、update_time、del_flag（无 version）
--   - 编号唯一索引覆盖 (company_id, 编号)，软删除不豁免唯一
--   - 活动与跟进计划为一对多：plan 不保存完成活动 ID，由 crm_customer_activity.followup_plan_id 引用
--   - 幂等：CREATE TABLE IF NOT EXISTS
--
-- 口径裁定（相对早期文档）：
--   1) plan_code 改名 plan_no（CRM-FP，格式如 CRM-FP-202612-000001）；
--      activity_code 改名 activity_no（09.3 未列活动编号前缀，前缀由 P2 数据字典确认，字段先保留）。
--   2) department_id 统一改名 dept_id；公共审计字段统一为 create_by/create_time/update_by/update_time。
--   3) 明细表（活动联系人、活动员工）补齐 company_id + 公共审计字段（不含 version）；
--      09.3 原表清单未单列这两张表，按 CRM-02 实际业务需要纳入 P1（合计 33 张业务表）。
--   4) 主表 version 默认值按 09.3 统一为 1。
--
-- 执行说明：先在隔离库验证；生产库 aerps 需按 BORY SQL 迁移流程授权执行并登记。
-- 回滚（确认无业务数据后手工执行）：
--   DROP TABLE IF EXISTS crm_customer_activity_employee;
--   DROP TABLE IF EXISTS crm_customer_activity_contact;
--   DROP TABLE IF EXISTS crm_customer_activity;
--   DROP TABLE IF EXISTS crm_followup_plan;
-- ============================================================================
SET NAMES utf8mb4;

-- ---------- 1) 跟进计划 ----------
CREATE TABLE IF NOT EXISTS `crm_followup_plan` (
  `id` BIGINT NOT NULL COMMENT '跟进计划主键ID，Snowflake',
  `plan_no` VARCHAR(48) NOT NULL COMMENT '跟进计划编号（CRM-FP，后端生成，前端只读）',

  `company_id` BIGINT NOT NULL COMMENT 'CRM业务归属公司ID',
  `dept_id` BIGINT DEFAULT NULL COMMENT '负责部门ID',
  `owner_employee_id` BIGINT NOT NULL COMMENT '责任员工ID',

  `customer_id` BIGINT NOT NULL COMMENT '客户ID（crm_customer.id）',
  `contact_id` BIGINT DEFAULT NULL COMMENT '计划联系的客户联系人ID（crm_customer_contact.id）',

  `source_activity_id` BIGINT DEFAULT NULL COMMENT '来源客户活动ID（crm_customer_activity.id）',

  `plan_type` VARCHAR(24) NOT NULL
    COMMENT '计划类型：VISIT/CALL/MEETING/EMAIL/ONLINE/OTHER',

  `plan_title` VARCHAR(200) NOT NULL COMMENT '计划标题',

  `planned_start_at` DATETIME(3) NOT NULL COMMENT '计划开始时间',
  `planned_end_at` DATETIME(3) DEFAULT NULL COMMENT '计划结束时间',

  `remind_enabled` TINYINT(1) NOT NULL DEFAULT 1 COMMENT '是否启用提醒：0否，1是',
  `remind_at` DATETIME(3) DEFAULT NULL COMMENT '提醒时间',

  `priority` VARCHAR(16) NOT NULL DEFAULT 'NORMAL'
    COMMENT '优先级：LOW/NORMAL/HIGH/URGENT',

  `plan_content` TEXT COMMENT '计划内容',

  `plan_status` VARCHAR(20) NOT NULL DEFAULT 'PENDING'
    COMMENT '计划状态：PENDING/IN_PROGRESS/COMPLETED/CANCELLED',

  `started_at` DATETIME(3) DEFAULT NULL COMMENT '实际开始处理时间',
  `completed_at` DATETIME(3) DEFAULT NULL COMMENT '完成时间',

  `cancelled_at` DATETIME(3) DEFAULT NULL COMMENT '取消时间',
  `cancel_reason` VARCHAR(500) DEFAULT NULL COMMENT '取消原因',

  `remarks` VARCHAR(1000) DEFAULT NULL COMMENT '备注',

  `create_by` BIGINT DEFAULT NULL COMMENT '创建人用户ID',
  `create_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新人用户ID',
  `update_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
    ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `del_flag` CHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志：0正常，2删除',
  `version` INT NOT NULL DEFAULT 1 COMMENT '乐观锁版本号',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_company_plan_no` (`company_id`, `plan_no`),
  KEY `idx_crm_plan_owner_time` (`company_id`, `owner_employee_id`, `plan_status`, `planned_start_at`),
  KEY `idx_crm_plan_dept` (`company_id`, `dept_id`, `plan_status`, `planned_start_at`),
  KEY `idx_crm_plan_customer_time` (`customer_id`, `planned_start_at`),
  KEY `idx_crm_plan_contact` (`contact_id`),
  KEY `idx_crm_plan_source_activity` (`source_activity_id`),
  KEY `idx_crm_plan_reminder` (`remind_enabled`, `remind_at`, `plan_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='CRM客户跟进计划';

-- ---------- 2) 客户活动记录 ----------
CREATE TABLE IF NOT EXISTS `crm_customer_activity` (
  `id` BIGINT NOT NULL COMMENT '客户活动主键ID，Snowflake',
  `activity_no` VARCHAR(48) NOT NULL COMMENT '活动记录编号（后端生成，前端只读，不可回收）',

  `company_id` BIGINT NOT NULL COMMENT 'CRM业务归属公司ID',
  `dept_id` BIGINT DEFAULT NULL COMMENT '负责部门ID',
  `owner_employee_id` BIGINT NOT NULL COMMENT '活动负责人ID',

  `customer_id` BIGINT NOT NULL COMMENT '客户ID（crm_customer.id）',

  `followup_plan_id` BIGINT DEFAULT NULL COMMENT '关联跟进计划ID（crm_followup_plan.id）',

  `activity_type` VARCHAR(24) NOT NULL
    COMMENT '活动类型：VISIT/CALL/MEETING/EMAIL/ONLINE/OTHER',
  `activity_direction` VARCHAR(16) DEFAULT NULL
    COMMENT '活动方向：OUTBOUND/INBOUND',

  `subject` VARCHAR(200) NOT NULL COMMENT '活动主题',

  `activity_start_at` DATETIME(3) NOT NULL COMMENT '活动开始时间',
  `activity_end_at` DATETIME(3) DEFAULT NULL COMMENT '活动结束时间',

  `duration_minutes` INT DEFAULT NULL COMMENT '活动时长（分钟）',

  `activity_location` VARCHAR(255) DEFAULT NULL COMMENT '活动地点',

  `activity_content` TEXT NOT NULL COMMENT '沟通或拜访内容',
  `activity_result` TEXT COMMENT '活动结果',

  `next_action` VARCHAR(500) DEFAULT NULL COMMENT '后续行动',
  `next_followup_at` DATETIME(3) DEFAULT NULL COMMENT '建议下次跟进时间',

  `activity_status` VARCHAR(16) NOT NULL DEFAULT 'NORMAL'
    COMMENT '活动状态：NORMAL/VOIDED',
  `void_reason` VARCHAR(500) DEFAULT NULL COMMENT '作废原因',

  `create_by` BIGINT DEFAULT NULL COMMENT '创建人用户ID',
  `create_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新人用户ID',
  `update_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
    ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `del_flag` CHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志：0正常，2删除',
  `version` INT NOT NULL DEFAULT 1 COMMENT '乐观锁版本号',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_company_activity_no` (`company_id`, `activity_no`),
  KEY `idx_crm_activity_customer_time` (`company_id`, `customer_id`, `activity_start_at`),
  KEY `idx_crm_activity_owner_time` (`company_id`, `owner_employee_id`, `activity_start_at`),
  KEY `idx_crm_activity_plan` (`followup_plan_id`, `activity_start_at`),
  KEY `idx_crm_activity_type_time` (`activity_type`, `activity_start_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='CRM客户活动记录';

-- ---------- 3) 活动参与联系人（明细表） ----------
CREATE TABLE IF NOT EXISTS `crm_customer_activity_contact` (
  `id` BIGINT NOT NULL COMMENT '活动联系人关系主键ID，Snowflake',
  `company_id` BIGINT NOT NULL COMMENT 'CRM业务归属公司ID（与活动主表一致）',
  `activity_id` BIGINT NOT NULL COMMENT '客户活动ID（crm_customer_activity.id）',
  `contact_id` BIGINT NOT NULL COMMENT '客户联系人ID（crm_customer_contact.id）',

  `participant_role` VARCHAR(24) NOT NULL DEFAULT 'ATTENDEE'
    COMMENT '参与角色：PRIMARY/ATTENDEE/DECISION/TECHNICAL/OTHER',
  `is_primary` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否主要联系人：0否，1是',

  `create_by` BIGINT DEFAULT NULL COMMENT '创建人用户ID',
  `create_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新人用户ID',
  `update_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
    ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `del_flag` CHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志：0正常，2删除',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_crm_activity_contact` (`activity_id`, `contact_id`),
  KEY `idx_crm_activity_contact_contact` (`contact_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='CRM客户活动参与联系人';

-- ---------- 4) 活动参与内部员工（明细表） ----------
CREATE TABLE IF NOT EXISTS `crm_customer_activity_employee` (
  `id` BIGINT NOT NULL COMMENT '活动员工关系主键ID，Snowflake',
  `company_id` BIGINT NOT NULL COMMENT 'CRM业务归属公司ID（与活动主表一致）',
  `activity_id` BIGINT NOT NULL COMMENT '客户活动ID（crm_customer_activity.id）',
  `employee_id` BIGINT NOT NULL COMMENT '参与员工ID',

  `participant_role` VARCHAR(24) NOT NULL DEFAULT 'ATTENDEE'
    COMMENT '参与角色：OWNER/ATTENDEE/ASSISTANT/OTHER',

  `create_by` BIGINT DEFAULT NULL COMMENT '创建人用户ID',
  `create_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新人用户ID',
  `update_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
    ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `del_flag` CHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志：0正常，2删除',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_crm_activity_employee` (`activity_id`, `employee_id`),
  KEY `idx_crm_activity_employee_employee` (`employee_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='CRM客户活动参与内部员工';
