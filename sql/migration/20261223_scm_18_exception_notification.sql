-- ============================================================================
-- 20261223_scm_18_exception_notification.sql
-- BORY SCM G18 供应链异常中心与业务通知域 DDL（7 张表）
--   1) scm_exception_rule         供应链异常规则（版本冻结）
--   2) scm_exception              供应链异常主表
--   3) scm_exception_assignment   异常责任分配
--   4) scm_exception_action       异常处理行动（只追加）
--   5) scm_exception_escalation   异常升级记录
--   6) scm_exception_relation     异常关联关系
--   7) scm_notification           供应链业务通知
--
-- 口径依据：
--   - SCM-00.13.12.9.7.12.7 G17-G20 字段最终审计（G18 部分）
--   - 异常规则按 rule_code + version_no 版本冻结，已生成异常固定规则版本与时限快照
--   - 同一来源事件同一规则幂等：source_system + source_event_id + rule_id
--   - rule_id 非空，人工异常也须有明确规则版本，不依赖 NULL 唯一键实现幂等
--   - 同一异常可分派多责任主体；行动只追加不删除；升级保留原严重程度
--   - 关联禁止自关联、重复及 CAUSED_BY 因果关系成环
--   - 业务通知只保存内容和业务引用，不重复建设消息投递与阅读状态
--   - MySQL 8.x/9.x、InnoDB、utf8mb4、utf8mb4_0900_ai_ci，不使用物理外键
--   - 主键 BIGINT Snowflake（应用生成），不使用自增
--   - 幂等：CREATE TABLE IF NOT EXISTS；重复执行跳过已存在表
--
-- 回滚（确认无业务数据后手工执行）：
--   DROP TABLE IF EXISTS scm_notification;
--   DROP TABLE IF EXISTS scm_exception_relation;
--   DROP TABLE IF EXISTS scm_exception_escalation;
--   DROP TABLE IF EXISTS scm_exception_action;
--   DROP TABLE IF EXISTS scm_exception_assignment;
--   DROP TABLE IF EXISTS scm_exception;
--   DROP TABLE IF EXISTS scm_exception_rule;
-- ============================================================================
SET NAMES utf8mb4;

-- ---------- 1) 供应链异常规则 ----------
CREATE TABLE IF NOT EXISTS `scm_exception_rule` (
  `id` BIGINT NOT NULL COMMENT '主键ID，Snowflake',
  `rule_code` VARCHAR(48) NOT NULL COMMENT '规则编码',
  `rule_name` VARCHAR(128) NOT NULL COMMENT '规则名称',
  `version_no` INT NOT NULL COMMENT '规则版本',
  `exception_type` VARCHAR(32) NOT NULL COMMENT '异常类型',
  `trigger_event_code` VARCHAR(64) NOT NULL COMMENT '触发事件',
  `severity` VARCHAR(24) NOT NULL COMMENT '默认严重程度',
  `response_deadline_minutes` INT DEFAULT NULL COMMENT '处理时限分钟',
  `escalation_enabled` TINYINT NOT NULL DEFAULT 0 COMMENT '是否启用升级：0否1是',
  `escalation_rule` JSON DEFAULT NULL COMMENT '升级规则快照',
  `notification_template_code` VARCHAR(64) DEFAULT NULL COMMENT '通知模板编码',
  `rule_status` VARCHAR(24) NOT NULL COMMENT '规则状态：ACTIVE/INACTIVE',
  `effective_at` DATETIME(3) NOT NULL COMMENT '生效时间',
  `expire_at` DATETIME(3) DEFAULT NULL COMMENT '失效时间',
  `created_by` BIGINT NOT NULL COMMENT '创建人用户ID',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_exception_rule_version` (`rule_code`, `version_no`),
  KEY `idx_exception_rule_type_status` (`exception_type`, `rule_status`),
  KEY `idx_exception_rule_status_severity` (`rule_status`, `severity`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应链异常规则';

-- ---------- 2) 供应链异常主表 ----------
CREATE TABLE IF NOT EXISTS `scm_exception` (
  `id` BIGINT NOT NULL COMMENT '主键ID，Snowflake',
  `exception_code` VARCHAR(48) NOT NULL COMMENT '异常编号，后端统一生成',
  `rule_id` BIGINT NOT NULL COMMENT '异常规则ID',
  `rule_version_no` INT NOT NULL COMMENT '规则版本',
  `source_system` VARCHAR(32) NOT NULL COMMENT '来源系统',
  `source_event_id` VARCHAR(128) NOT NULL COMMENT '来源事件ID',
  `source_event_version` VARCHAR(64) DEFAULT NULL COMMENT '来源事件版本',
  `exception_type` VARCHAR(32) NOT NULL COMMENT '异常类型',
  `severity` VARCHAR(24) NOT NULL COMMENT '严重程度',
  `supplier_id` BIGINT DEFAULT NULL COMMENT '供应商ID',
  `business_type` VARCHAR(48) DEFAULT NULL COMMENT '业务类型',
  `business_id` VARCHAR(128) DEFAULT NULL COMMENT '业务对象ID',
  `exception_title` VARCHAR(200) NOT NULL COMMENT '异常标题',
  `exception_description` VARCHAR(2000) DEFAULT NULL COMMENT '异常描述',
  `exception_status` VARCHAR(24) NOT NULL COMMENT '异常状态',
  `occurred_at` DATETIME(3) NOT NULL COMMENT '发生时间',
  `detected_at` DATETIME(3) NOT NULL COMMENT '发现时间',
  `response_deadline_at` DATETIME(3) DEFAULT NULL COMMENT '处理截止时间',
  `closed_at` DATETIME(3) DEFAULT NULL COMMENT '关闭时间',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_exception_code` (`exception_code`),
  UNIQUE KEY `uk_exception_source_event` (`source_system`, `source_event_id`, `rule_id`),
  KEY `idx_exception_supplier_status` (`supplier_id`, `exception_status`, `occurred_at`),
  KEY `idx_exception_status_severity` (`exception_status`, `severity`, `created_at`),
  KEY `idx_exception_type_status` (`exception_type`, `exception_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应链异常主表';

-- ---------- 3) 异常责任分配 ----------
CREATE TABLE IF NOT EXISTS `scm_exception_assignment` (
  `id` BIGINT NOT NULL COMMENT '主键ID，Snowflake',
  `exception_id` BIGINT NOT NULL COMMENT '异常ID',
  `assignment_round` INT NOT NULL COMMENT '分配轮次',
  `assignee_type` VARCHAR(24) NOT NULL COMMENT '责任人类型：INTERNAL/SUPPLIER/THIRD_PARTY',
  `assignee_id` VARCHAR(128) NOT NULL COMMENT '责任人标识',
  `assignment_role` VARCHAR(32) NOT NULL COMMENT '处理角色',
  `assigned_by` BIGINT NOT NULL COMMENT '分配人用户ID',
  `assigned_at` DATETIME(3) NOT NULL COMMENT '分配时间',
  `accepted_at` DATETIME(3) DEFAULT NULL COMMENT '接收时间',
  `completed_at` DATETIME(3) DEFAULT NULL COMMENT '完成时间',
  `assignment_status` VARCHAR(24) NOT NULL COMMENT '分配状态：ASSIGNED/ACCEPTED/COMPLETED/CANCELLED',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '说明',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_exception_assignment` (`exception_id`, `assignment_round`, `assignee_id`),
  KEY `idx_exception_assignment_assignee` (`assignee_id`, `assignment_status`),
  KEY `idx_exception_assignment_status` (`exception_id`, `assignment_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM异常责任分配';

-- ---------- 4) 异常处理行动 ----------
CREATE TABLE IF NOT EXISTS `scm_exception_action` (
  `id` BIGINT NOT NULL COMMENT '主键ID，Snowflake',
  `exception_id` BIGINT NOT NULL COMMENT '异常ID',
  `action_no` INT NOT NULL COMMENT '行动序号（同异常内递增）',
  `action_type` VARCHAR(32) NOT NULL COMMENT '行动类型',
  `action_title` VARCHAR(200) NOT NULL COMMENT '行动标题',
  `action_description` VARCHAR(2000) DEFAULT NULL COMMENT '行动内容',
  `operator_type` VARCHAR(24) NOT NULL COMMENT '操作人类型：INTERNAL/SUPPLIER/THIRD_PARTY/SYSTEM',
  `operator_id` VARCHAR(128) NOT NULL COMMENT '操作人标识',
  `action_result` VARCHAR(2000) DEFAULT NULL COMMENT '处理结果',
  `evidence_file_id` BIGINT DEFAULT NULL COMMENT '证据文件ID（统一文件管理）',
  `occurred_at` DATETIME(3) NOT NULL COMMENT '操作时间',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_exception_action_no` (`exception_id`, `action_no`),
  KEY `idx_exception_action_time` (`exception_id`, `occurred_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM异常处理行动';

-- ---------- 5) 异常升级记录 ----------
CREATE TABLE IF NOT EXISTS `scm_exception_escalation` (
  `id` BIGINT NOT NULL COMMENT '主键ID，Snowflake',
  `exception_id` BIGINT NOT NULL COMMENT '异常ID',
  `escalation_round` INT NOT NULL COMMENT '升级轮次',
  `previous_severity` VARCHAR(24) NOT NULL COMMENT '原严重程度',
  `new_severity` VARCHAR(24) NOT NULL COMMENT '新严重程度',
  `escalation_reason` VARCHAR(1000) NOT NULL COMMENT '升级原因',
  `escalation_type` VARCHAR(24) NOT NULL COMMENT '升级方式：TIMEOUT/MANUAL/SEVERITY_UPGRADE',
  `escalated_by` BIGINT DEFAULT NULL COMMENT '操作人用户ID',
  `escalated_at` DATETIME(3) NOT NULL COMMENT '升级时间',
  `notification_status` VARCHAR(24) NOT NULL COMMENT '通知状态：PENDING/SENT/FAILED/CANCELLED',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_exception_escalation_round` (`exception_id`, `escalation_round`),
  KEY `idx_exception_escalation_time` (`exception_id`, `escalated_at`),
  KEY `idx_exception_escalation_notify` (`notification_status`, `escalated_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM异常升级记录';

-- ---------- 6) 异常关联关系 ----------
CREATE TABLE IF NOT EXISTS `scm_exception_relation` (
  `id` BIGINT NOT NULL COMMENT '主键ID，Snowflake',
  `exception_id` BIGINT NOT NULL COMMENT '当前异常ID',
  `related_exception_id` BIGINT NOT NULL COMMENT '关联异常ID',
  `relation_type` VARCHAR(32) NOT NULL COMMENT '关系类型：RELATED/CAUSED_BY/DUPLICATE/FOLLOW_UP',
  `created_by` BIGINT NOT NULL COMMENT '创建人用户ID',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '说明',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_exception_relation` (`exception_id`, `related_exception_id`, `relation_type`),
  KEY `idx_exception_relation_related` (`related_exception_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM异常关联关系';

-- ---------- 7) 供应链业务通知 ----------
CREATE TABLE IF NOT EXISTS `scm_notification` (
  `id` BIGINT NOT NULL COMMENT '主键ID，Snowflake',
  `notification_code` VARCHAR(48) NOT NULL COMMENT '通知编号，后端统一生成',
  `notification_type` VARCHAR(32) NOT NULL COMMENT '通知类型',
  `business_type` VARCHAR(48) DEFAULT NULL COMMENT '业务类型',
  `business_id` VARCHAR(128) DEFAULT NULL COMMENT '业务ID',
  `supplier_id` BIGINT DEFAULT NULL COMMENT '供应商ID',
  `title` VARCHAR(200) NOT NULL COMMENT '通知标题',
  `content` VARCHAR(3000) DEFAULT NULL COMMENT '通知内容',
  `template_code` VARCHAR(64) DEFAULT NULL COMMENT '通知模板编码',
  `priority` VARCHAR(24) NOT NULL COMMENT '通知优先级：LOW/NORMAL/HIGH/URGENT',
  `notification_status` VARCHAR(24) NOT NULL COMMENT '通知状态：PENDING/PUBLISHED/CANCELLED',
  `scheduled_at` DATETIME(3) DEFAULT NULL COMMENT '计划发送时间',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_notification_code` (`notification_code`),
  KEY `idx_notification_supplier` (`supplier_id`, `notification_status`, `created_at`),
  KEY `idx_notification_business` (`business_type`, `business_id`, `created_at`),
  KEY `idx_notification_status` (`notification_status`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应链业务通知';
