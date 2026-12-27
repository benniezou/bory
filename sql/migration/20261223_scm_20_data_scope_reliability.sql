-- ============================================================================
-- 20261223_scm_20_data_scope_reliability.sql
-- BORY SCM G20 数据权限、对账、状态审计及数据保留域 DDL（7 张表）
--   1) scm_data_scope_rule          数据范围规则（版本化）
--   2) scm_data_scope_rule_item     数据范围规则明细
--   3) scm_data_scope_assignment    数据范围授权关系（条件唯一，保留历史）
--   4) scm_reconciliation_task      供应链数据对账任务
--   5) scm_reconciliation_detail    供应链数据对账明细（按执行轮次独立）
--   6) scm_state_transition_log     状态转换日志（统一领域服务写入）
--   7) scm_data_retention_policy    数据保留策略（版本化，无自动删除能力）
--
-- 口径依据：
--   - SCM-00.13.12.9.7.12.7 G17-G20 字段最终审计（G20 部分）
--   - SCM 数据范围作为数据权限扩展模型，不重复建设 BORY RBAC 用户/角色/菜单
--   - 授权关系使用生成列 current_flag + 条件唯一键保证同一主体同一规则仅一条 ACTIVE，
--     撤销只更新状态并保留历史行，不物理删除
--   - 对账明细每次执行独立 execution_no，不覆盖不同轮次结果；对账只提出处理建议，
--     禁止 SCM 直接修改 PUR/WMS/QMS/MES/FMS 权威数据
--   - 状态转换日志只由统一领域状态转换服务写入，不开放任意插入接口
--   - 数据保留策略按业务类型分别配置，归档不等于删除，支持法律保留，不提供自动清理删除
--   - G19 不新增 SCM 表：文件/审计复用已核实公共 sys_file*/sys_oper_log，公共消息中心及
--     Outbox 能力未核实，不宣称已复用
--   - MySQL 8.x/9.x、InnoDB、utf8mb4、utf8mb4_0900_ai_ci，不使用物理外键
--   - 主键 BIGINT Snowflake（应用生成），不使用自增
--   - 幂等：CREATE TABLE IF NOT EXISTS；重复执行跳过已存在表
--
-- 回滚（确认无业务数据后手工执行）：
--   DROP TABLE IF EXISTS scm_data_retention_policy;
--   DROP TABLE IF EXISTS scm_state_transition_log;
--   DROP TABLE IF EXISTS scm_reconciliation_detail;
--   DROP TABLE IF EXISTS scm_reconciliation_task;
--   DROP TABLE IF EXISTS scm_data_scope_assignment;
--   DROP TABLE IF EXISTS scm_data_scope_rule_item;
--   DROP TABLE IF EXISTS scm_data_scope_rule;
-- ============================================================================
SET NAMES utf8mb4;

-- ---------- 1) 数据范围规则 ----------
CREATE TABLE IF NOT EXISTS `scm_data_scope_rule` (
  `id` BIGINT NOT NULL COMMENT '主键ID，Snowflake',
  `rule_code` VARCHAR(48) NOT NULL COMMENT '规则编码',
  `rule_name` VARCHAR(128) NOT NULL COMMENT '规则名称',
  `business_domain` VARCHAR(32) NOT NULL COMMENT '业务域',
  `resource_type` VARCHAR(48) NOT NULL COMMENT '数据资源类型',
  `scope_mode` VARCHAR(24) NOT NULL COMMENT '数据范围模式：ALL/ASSIGNED/DEPARTMENT/DEPARTMENT_AND_CHILDREN/SUPPLIER/CUSTOM',
  `rule_status` VARCHAR(24) NOT NULL COMMENT '规则状态：ACTIVE/INACTIVE',
  `rule_version` INT NOT NULL COMMENT '规则版本',
  `effective_at` DATETIME(3) NOT NULL COMMENT '生效时间',
  `expire_at` DATETIME(3) DEFAULT NULL COMMENT '失效时间',
  `description` VARCHAR(500) DEFAULT NULL COMMENT '规则说明',
  `created_by` BIGINT NOT NULL COMMENT '创建人用户ID',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_data_scope_rule_version` (`rule_code`, `rule_version`),
  KEY `idx_data_scope_rule_domain` (`business_domain`, `resource_type`, `rule_status`),
  KEY `idx_data_scope_rule_status` (`rule_status`, `effective_at`, `expire_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM数据范围规则';

-- ---------- 2) 数据范围规则明细 ----------
CREATE TABLE IF NOT EXISTS `scm_data_scope_rule_item` (
  `id` BIGINT NOT NULL COMMENT '主键ID，Snowflake',
  `rule_id` BIGINT NOT NULL COMMENT '数据范围规则ID',
  `scope_type` VARCHAR(32) NOT NULL COMMENT '范围类型',
  `scope_value` VARCHAR(128) NOT NULL COMMENT '范围值',
  `include_exclude` VARCHAR(16) NOT NULL COMMENT 'INCLUDE包含/EXCLUDE排除',
  `priority` INT NOT NULL COMMENT '优先级（数值越小优先）',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_data_scope_rule_item` (`rule_id`, `scope_type`, `scope_value`, `include_exclude`),
  KEY `idx_data_scope_rule_item_priority` (`rule_id`, `priority`),
  KEY `idx_data_scope_rule_item_scope` (`scope_type`, `scope_value`, `rule_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM数据范围规则明细';

-- ---------- 3) 数据范围授权关系 ----------
CREATE TABLE IF NOT EXISTS `scm_data_scope_assignment` (
  `id` BIGINT NOT NULL COMMENT '主键ID，Snowflake',
  `rule_id` BIGINT NOT NULL COMMENT '数据范围规则ID',
  `principal_type` VARCHAR(24) NOT NULL COMMENT '授权主体类型：USER/ROLE/DEPARTMENT/PORTAL_IDENTITY',
  `principal_id` VARCHAR(128) NOT NULL COMMENT '用户、角色、部门或外部身份标识',
  `assignment_status` VARCHAR(24) NOT NULL COMMENT '授权状态：ACTIVE/REVOKED',
  `effective_at` DATETIME(3) NOT NULL COMMENT '生效时间',
  `expire_at` DATETIME(3) DEFAULT NULL COMMENT '失效时间',
  `assigned_by` BIGINT NOT NULL COMMENT '授权人用户ID',
  `assigned_at` DATETIME(3) NOT NULL COMMENT '授权时间',
  `revoked_by` BIGINT DEFAULT NULL COMMENT '撤销人用户ID',
  `revoked_at` DATETIME(3) DEFAULT NULL COMMENT '撤销时间',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `current_flag` TINYINT GENERATED ALWAYS AS (CASE WHEN `assignment_status` = 'ACTIVE' THEN 1 ELSE NULL END) STORED COMMENT '当前生效标记：仅ACTIVE为1，历史撤销为NULL',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_data_scope_assignment_active` (`principal_type`, `principal_id`, `rule_id`, `current_flag`),
  KEY `idx_data_scope_assignment_principal` (`principal_type`, `principal_id`, `assignment_status`),
  KEY `idx_data_scope_assignment_rule` (`rule_id`, `assignment_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM数据范围授权关系';

-- ---------- 4) 供应链数据对账任务 ----------
CREATE TABLE IF NOT EXISTS `scm_reconciliation_task` (
  `id` BIGINT NOT NULL COMMENT '主键ID，Snowflake',
  `task_code` VARCHAR(48) NOT NULL COMMENT '对账任务编号，后端统一生成',
  `task_name` VARCHAR(128) NOT NULL COMMENT '对账任务名称',
  `reconciliation_type` VARCHAR(32) NOT NULL COMMENT '对账类型',
  `source_system` VARCHAR(32) NOT NULL COMMENT '来源系统',
  `target_system` VARCHAR(32) NOT NULL COMMENT '目标系统',
  `business_domain` VARCHAR(32) NOT NULL COMMENT '业务域',
  `execution_mode` VARCHAR(24) NOT NULL COMMENT '执行方式：MANUAL/SCHEDULED/EVENT_TRIGGERED',
  `schedule_expression` VARCHAR(128) DEFAULT NULL COMMENT '调度表达式',
  `comparison_rule` JSON NOT NULL COMMENT '对账规则（版本冻结）',
  `rule_version` INT NOT NULL COMMENT '规则版本',
  `task_status` VARCHAR(24) NOT NULL COMMENT '任务状态：ACTIVE/INACTIVE',
  `last_execution_at` DATETIME(3) DEFAULT NULL COMMENT '最近执行时间',
  `next_execution_at` DATETIME(3) DEFAULT NULL COMMENT '下次执行时间',
  `created_by` BIGINT NOT NULL COMMENT '创建人用户ID',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) DEFAULT NULL COMMENT '更新时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_reconciliation_task_code` (`task_code`),
  KEY `idx_reconciliation_task_status` (`task_status`, `next_execution_at`),
  KEY `idx_reconciliation_task_type` (`reconciliation_type`, `task_status`),
  KEY `idx_reconciliation_task_source` (`source_system`, `last_execution_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应链数据对账任务';

-- ---------- 5) 供应链数据对账明细 ----------
CREATE TABLE IF NOT EXISTS `scm_reconciliation_detail` (
  `id` BIGINT NOT NULL COMMENT '主键ID，Snowflake',
  `task_id` BIGINT NOT NULL COMMENT '对账任务ID',
  `execution_no` INT NOT NULL COMMENT '执行轮次',
  `detail_key` VARCHAR(128) NOT NULL COMMENT '对账对象标识',
  `business_type` VARCHAR(48) NOT NULL COMMENT '业务类型',
  `business_id` VARCHAR(128) NOT NULL COMMENT '业务对象ID',
  `source_system` VARCHAR(32) NOT NULL COMMENT '来源系统',
  `source_reference_id` VARCHAR(128) NOT NULL COMMENT '来源记录ID',
  `target_system` VARCHAR(32) NOT NULL COMMENT '目标系统',
  `target_reference_id` VARCHAR(128) DEFAULT NULL COMMENT '目标记录ID',
  `comparison_status` VARCHAR(24) NOT NULL COMMENT '对账结果：MATCH/SOURCE_MISSING/TARGET_MISSING/DATA_DIFFERENT/VERSION_CONFLICT/PROCESSING_ERROR',
  `source_digest` CHAR(64) DEFAULT NULL COMMENT '来源摘要',
  `target_digest` CHAR(64) DEFAULT NULL COMMENT '目标摘要',
  `difference_summary` JSON DEFAULT NULL COMMENT '差异摘要',
  `processing_status` VARCHAR(24) NOT NULL COMMENT '处理状态：NONE/OPEN/RESOLVED/IGNORED',
  `resolution_type` VARCHAR(32) DEFAULT NULL COMMENT '处理方式：RETRY_SYNC/REBUILD_SNAPSHOT/SOURCE_CORRECTION/MANUAL_CONFIRM/IGNORE_WITH_REASON',
  `resolution_remark` VARCHAR(1000) DEFAULT NULL COMMENT '处理说明',
  `resolved_by` BIGINT DEFAULT NULL COMMENT '处理人用户ID',
  `resolved_at` DATETIME(3) DEFAULT NULL COMMENT '处理时间',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_reconciliation_detail_round` (`task_id`, `execution_no`, `detail_key`),
  KEY `idx_reconciliation_detail_result` (`task_id`, `execution_no`, `comparison_status`),
  KEY `idx_reconciliation_detail_source` (`source_system`, `source_reference_id`),
  KEY `idx_reconciliation_detail_target` (`target_system`, `target_reference_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应链数据对账明细';

-- ---------- 6) 状态转换日志 ----------
CREATE TABLE IF NOT EXISTS `scm_state_transition_log` (
  `id` BIGINT NOT NULL COMMENT '主键ID，Snowflake',
  `aggregate_type` VARCHAR(48) NOT NULL COMMENT '业务对象类型',
  `aggregate_id` BIGINT NOT NULL COMMENT '业务对象ID',
  `transition_no` INT NOT NULL COMMENT '转换序号（同业务对象内递增）',
  `previous_status` VARCHAR(32) DEFAULT NULL COMMENT '原状态',
  `new_status` VARCHAR(32) NOT NULL COMMENT '新状态',
  `transition_event` VARCHAR(64) NOT NULL COMMENT '转换事件',
  `operator_type` VARCHAR(24) NOT NULL COMMENT '操作人类型：INTERNAL/SUPPLIER/THIRD_PARTY/SYSTEM',
  `operator_id` VARCHAR(128) NOT NULL COMMENT '操作人标识',
  `transition_reason` VARCHAR(1000) DEFAULT NULL COMMENT '转换原因',
  `source_system` VARCHAR(32) DEFAULT NULL COMMENT '来源系统',
  `source_event_id` VARCHAR(128) DEFAULT NULL COMMENT '来源事件ID',
  `occurred_at` DATETIME(3) NOT NULL COMMENT '业务发生时间',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '日志写入时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_state_transition_aggregate` (`aggregate_type`, `aggregate_id`, `transition_no`),
  KEY `idx_state_transition_aggregate_time` (`aggregate_type`, `aggregate_id`, `occurred_at`),
  KEY `idx_state_transition_operator` (`operator_id`, `occurred_at`),
  KEY `idx_state_transition_status` (`aggregate_type`, `new_status`, `occurred_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM状态转换日志';

-- ---------- 7) 数据保留策略 ----------
CREATE TABLE IF NOT EXISTS `scm_data_retention_policy` (
  `id` BIGINT NOT NULL COMMENT '主键ID，Snowflake',
  `policy_code` VARCHAR(48) NOT NULL COMMENT '策略编码',
  `policy_name` VARCHAR(128) NOT NULL COMMENT '策略名称',
  `business_domain` VARCHAR(32) NOT NULL COMMENT '业务域',
  `resource_type` VARCHAR(48) NOT NULL COMMENT '数据类型',
  `retention_type` VARCHAR(24) NOT NULL COMMENT '保留方式：PERMANENT/FIXED_DAYS/CONDITIONAL',
  `retention_days` INT DEFAULT NULL COMMENT '保留天数（按业务类型配置，不设统一年限）',
  `archive_enabled` TINYINT NOT NULL DEFAULT 0 COMMENT '是否归档：0否1是（归档不等于删除）',
  `delete_enabled` TINYINT NOT NULL DEFAULT 0 COMMENT '是否允许删除：0否1是',
  `legal_hold_enabled` TINYINT NOT NULL DEFAULT 0 COMMENT '是否支持法律保留：0否1是',
  `policy_version` INT NOT NULL COMMENT '策略版本',
  `policy_status` VARCHAR(24) NOT NULL COMMENT '策略状态：ACTIVE/INACTIVE',
  `effective_at` DATETIME(3) NOT NULL COMMENT '生效时间',
  `expire_at` DATETIME(3) DEFAULT NULL COMMENT '失效时间',
  `description` VARCHAR(1000) DEFAULT NULL COMMENT '策略说明',
  `created_by` BIGINT NOT NULL COMMENT '创建人用户ID',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_data_retention_policy_version` (`policy_code`, `policy_version`),
  KEY `idx_data_retention_policy_status` (`policy_status`, `effective_at`, `expire_at`),
  KEY `idx_data_retention_policy_resource` (`business_domain`, `resource_type`, `policy_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM数据保留策略';
