-- ============================================================================
-- 20261223_scm_11_supplier_management_strategy_allocation.sql
-- BORY SCM G11 供应商管理等级、标签、采购策略及采购份额 DDL（10 张表）
--   1) scm_supplier_management_level                 供应商当前管理等级
--   2) scm_supplier_management_tag                   供应商管理标签字典
--   3) scm_supplier_management_tag_rel               供应商标签关联（保留有效期历史）
--   4) scm_supplier_management_level_change          供应商管理等级变更
--   5) scm_supplier_purchase_strategy                供应商采购策略主表
--   6) scm_supplier_purchase_strategy_version        采购策略版本
--   7) scm_supplier_purchase_strategy_scope          采购策略适用范围（按版本）
--   8) scm_supplier_purchase_allocation_policy       采购份额策略主表
--   9) scm_supplier_purchase_allocation_policy_version 采购份额策略版本
--  10) scm_supplier_purchase_allocation_item         采购份额分配明细
--
-- 口径依据：
--   - SCM-00.13.12.9.7.12.5 G10-G12 逐表字段最终审计（G11 部分，字段权威）
--   - 供应商管理等级与绩效等级完全分离；采购策略不等于必须采购
--   - 标签关系不覆盖历史，通过生成列实现同一供应商同一标签仅一条当前有效关系
--   - 采购策略范围冲突由服务层优先级解析，版本发布后不可修改
--   - 策略/份额版本快照保存完整结构及 SHA-256 摘要
--   - 份额发布事务内锁定版本并汇总校验，不绕过供货资格与采购许可
--   - 份额策略只定义分配策略，不写 PUR 正式采购订单
--   - MySQL 8.x/9.x、InnoDB、utf8mb4、utf8mb4_0900_ai_ci，不使用物理外键
--   - 主键 BIGINT Snowflake（应用生成），不使用自增
--   - 幂等：CREATE TABLE IF NOT EXISTS；重复执行跳过已存在表
--
-- 回滚（确认无业务数据后手工执行）：
--   DROP TABLE IF EXISTS scm_supplier_purchase_allocation_item;
--   DROP TABLE IF EXISTS scm_supplier_purchase_allocation_policy_version;
--   DROP TABLE IF EXISTS scm_supplier_purchase_allocation_policy;
--   DROP TABLE IF EXISTS scm_supplier_purchase_strategy_scope;
--   DROP TABLE IF EXISTS scm_supplier_purchase_strategy_version;
--   DROP TABLE IF EXISTS scm_supplier_purchase_strategy;
--   DROP TABLE IF EXISTS scm_supplier_management_level_change;
--   DROP TABLE IF EXISTS scm_supplier_management_tag_rel;
--   DROP TABLE IF EXISTS scm_supplier_management_tag;
--   DROP TABLE IF EXISTS scm_supplier_management_level;
-- ============================================================================
SET NAMES utf8mb4;

-- ---------- 1) 供应商管理等级 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_management_level` (
  `id` BIGINT NOT NULL COMMENT '管理等级主键ID，Snowflake',
  `supplier_id` BIGINT NOT NULL COMMENT '供应商ID（scm_supplier.id）',
  `management_level_code` VARCHAR(24) NOT NULL
    COMMENT '当前管理等级：STRATEGIC/KEY/NORMAL',
  `recommended_level_code` VARCHAR(24) DEFAULT NULL COMMENT '系统推荐等级',
  `recommendation_reason` VARCHAR(1000) DEFAULT NULL COMMENT '推荐原因',
  `previous_level_code` VARCHAR(24) DEFAULT NULL COMMENT '变更前管理等级',
  `level_change_id` BIGINT DEFAULT NULL COMMENT '最近变更记录ID',
  `effective_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '生效时间',
  `expire_at` DATETIME(3) DEFAULT NULL COMMENT '失效时间',
  `updated_by` BIGINT NOT NULL COMMENT '确认/更新人用户ID',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '更新时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_management_level_supplier` (`supplier_id`),
  KEY `idx_management_level_code` (`management_level_code`, `updated_at`),
  KEY `idx_management_level_change` (`level_change_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商管理等级';

-- ---------- 2) 供应商管理标签字典 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_management_tag` (
  `id` BIGINT NOT NULL COMMENT '标签主键ID，Snowflake',
  `tag_code` VARCHAR(48) NOT NULL COMMENT '标签编码',
  `tag_name` VARCHAR(128) NOT NULL COMMENT '标签名称',
  `tag_category` VARCHAR(32) NOT NULL COMMENT '标签分类',
  `description` VARCHAR(500) DEFAULT NULL COMMENT '标签说明',
  `status` VARCHAR(24) NOT NULL DEFAULT 'ACTIVE' COMMENT '状态：ACTIVE/INACTIVE',
  `sort_order` INT NOT NULL DEFAULT 1 COMMENT '排序号',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_management_tag_code` (`tag_code`),
  KEY `idx_management_tag_category` (`tag_category`, `status`, `sort_order`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商管理标签字典';

-- ---------- 3) 供应商标签关联 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_management_tag_rel` (
  `id` BIGINT NOT NULL COMMENT '标签关系主键ID，Snowflake',
  `supplier_id` BIGINT NOT NULL COMMENT '供应商ID',
  `tag_id` BIGINT NOT NULL COMMENT '标签ID（scm_supplier_management_tag.id）',
  `effective_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '生效时间',
  `expire_at` DATETIME(3) DEFAULT NULL COMMENT '失效时间',
  `is_current` TINYINT NOT NULL DEFAULT 1 COMMENT '是否当前有效：1是0否',
  `source_type` VARCHAR(32) NOT NULL DEFAULT 'MANUAL'
    COMMENT '来源类型：MANUAL/PERFORMANCE_ASSESSMENT/RISK_EVENT/IMPROVEMENT_PLAN/SYSTEM',
  `source_id` BIGINT DEFAULT NULL COMMENT '来源记录ID',
  `assigned_by` BIGINT NOT NULL COMMENT '操作人用户ID',
  `assigned_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '添加时间',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `current_supplier_id` BIGINT GENERATED ALWAYS AS (
    CASE WHEN `is_current` = 1 THEN `supplier_id` ELSE NULL END
  ) STORED COMMENT '当前有效关系供应商ID（生成列）',
  `current_tag_id` BIGINT GENERATED ALWAYS AS (
    CASE WHEN `is_current` = 1 THEN `tag_id` ELSE NULL END
  ) STORED COMMENT '当前有效关系标签ID（生成列）',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_tag_rel_current` (`current_supplier_id`, `current_tag_id`),
  KEY `idx_tag_rel_supplier` (`supplier_id`, `is_current`, `effective_at`),
  KEY `idx_tag_rel_tag` (`tag_id`, `is_current`),
  KEY `idx_tag_rel_source` (`source_type`, `source_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商标签关联';

-- ---------- 4) 供应商管理等级变更 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_management_level_change` (
  `id` BIGINT NOT NULL COMMENT '等级变更主键ID，Snowflake',
  `change_code` VARCHAR(48) NOT NULL COMMENT '变更编号，后端统一生成',
  `supplier_id` BIGINT NOT NULL COMMENT '供应商ID',
  `previous_level_code` VARCHAR(24) DEFAULT NULL COMMENT '原管理等级',
  `recommended_level_code` VARCHAR(24) DEFAULT NULL COMMENT '系统推荐等级',
  `proposed_level_code` VARCHAR(24) NOT NULL COMMENT '拟调整管理等级：STRATEGIC/KEY/NORMAL',
  `performance_assessment_id` BIGINT DEFAULT NULL COMMENT '参考绩效评价ID',
  `risk_assessment_id` BIGINT DEFAULT NULL COMMENT '参考风险评估ID',
  `change_reason` VARCHAR(1000) NOT NULL COMMENT '变更原因',
  `change_status` VARCHAR(24) NOT NULL DEFAULT 'PENDING_APPROVAL'
    COMMENT '变更状态：PENDING_APPROVAL/EFFECTIVE/REJECTED/CANCELLED',
  `approval_required` TINYINT NOT NULL DEFAULT 0 COMMENT '是否需要审批：1是0否',
  `applicant_id` BIGINT NOT NULL COMMENT '申请人用户ID',
  `reviewed_by` BIGINT DEFAULT NULL COMMENT '审核人用户ID',
  `reviewed_at` DATETIME(3) DEFAULT NULL COMMENT '审核时间',
  `effective_at` DATETIME(3) DEFAULT NULL COMMENT '生效时间',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_management_change_code` (`change_code`),
  KEY `idx_management_change_supplier` (`supplier_id`, `change_status`, `created_at`),
  KEY `idx_management_change_status` (`change_status`, `created_at`),
  KEY `idx_management_change_perf` (`performance_assessment_id`),
  KEY `idx_management_change_risk` (`risk_assessment_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商管理等级变更';

-- ---------- 5) 供应商采购策略主表 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_purchase_strategy` (
  `id` BIGINT NOT NULL COMMENT '采购策略主键ID，Snowflake',
  `strategy_code` VARCHAR(48) NOT NULL COMMENT '策略编码，后端统一生成',
  `strategy_name` VARCHAR(128) NOT NULL COMMENT '策略名称',
  `supplier_id` BIGINT DEFAULT NULL COMMENT '供应商ID（空表示通用策略）',
  `strategy_type` VARCHAR(24) NOT NULL
    COMMENT '策略类型：NORMAL/PREFERRED/MONITORED/RESTRICTED/BLOCKED',
  `strategy_status` VARCHAR(24) NOT NULL DEFAULT 'DRAFT'
    COMMENT '策略状态：DRAFT/ACTIVE/DISABLED',
  `current_version_id` BIGINT DEFAULT NULL COMMENT '当前生效策略版本ID',
  `priority` INT NOT NULL DEFAULT 0 COMMENT '策略优先级（数值越大越优先）',
  `description` VARCHAR(1000) DEFAULT NULL COMMENT '策略说明',
  `created_by` BIGINT NOT NULL COMMENT '创建人用户ID',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) DEFAULT NULL COMMENT '修改时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_purchase_strategy_code` (`strategy_code`),
  KEY `idx_purchase_strategy_supplier` (`supplier_id`, `strategy_status`),
  KEY `idx_purchase_strategy_status` (`strategy_status`, `strategy_type`, `priority`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商采购策略主表';

-- ---------- 6) 采购策略版本 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_purchase_strategy_version` (
  `id` BIGINT NOT NULL COMMENT '策略版本主键ID，Snowflake',
  `strategy_id` BIGINT NOT NULL COMMENT '策略ID（scm_supplier_purchase_strategy.id）',
  `version_no` INT NOT NULL DEFAULT 1 COMMENT '版本号',
  `strategy_type` VARCHAR(24) NOT NULL COMMENT '策略类型',
  `priority` INT NOT NULL DEFAULT 0 COMMENT '策略优先级',
  `strategy_snapshot` LONGTEXT NOT NULL COMMENT '策略完整快照JSON',
  `snapshot_schema_version` INT NOT NULL DEFAULT 1 COMMENT '快照结构版本',
  `snapshot_digest` CHAR(64) NOT NULL COMMENT '快照摘要（SHA-256）',
  `version_status` VARCHAR(24) NOT NULL DEFAULT 'DRAFT'
    COMMENT '版本状态：DRAFT/ACTIVE/SUPERSEDED/EXPIRED',
  `effective_at` DATETIME(3) DEFAULT NULL COMMENT '生效时间',
  `expire_at` DATETIME(3) DEFAULT NULL COMMENT '失效时间',
  `approved_by` BIGINT DEFAULT NULL COMMENT '发布/审批人用户ID',
  `approved_at` DATETIME(3) DEFAULT NULL COMMENT '发布/审批时间',
  `created_by` BIGINT NOT NULL COMMENT '创建人用户ID',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_purchase_strategy_version` (`strategy_id`, `version_no`),
  KEY `idx_purchase_strategy_version_status` (`strategy_id`, `version_status`),
  KEY `idx_purchase_strategy_version_effective` (`version_status`, `effective_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商采购策略版本';

-- ---------- 7) 采购策略适用范围 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_purchase_strategy_scope` (
  `id` BIGINT NOT NULL COMMENT '策略范围主键ID，Snowflake',
  `strategy_id` BIGINT NOT NULL COMMENT '策略ID',
  `strategy_version_id` BIGINT NOT NULL COMMENT '策略版本ID（必须指向具体版本）',
  `target_type` VARCHAR(32) NOT NULL
    COMMENT '适用对象：ALL/SUPPLIER/MATERIAL/MATERIAL_CATEGORY/SOURCE/SOURCE_SITE/RECEIVE_LOCATION/BUSINESS_TYPE',
  `target_id` BIGINT DEFAULT NULL COMMENT '适用对象ID',
  `material_id` BIGINT DEFAULT NULL COMMENT '物料ID',
  `material_category_id` BIGINT DEFAULT NULL COMMENT '物料分类ID',
  `source_id` BIGINT DEFAULT NULL COMMENT '生产来源ID',
  `source_site_id` BIGINT DEFAULT NULL COMMENT '生产地点ID',
  `receive_location_id` BIGINT DEFAULT NULL COMMENT '接收地点ID',
  `business_scope_code` VARCHAR(48) DEFAULT NULL COMMENT '业务范围编码',
  `scope_mode` VARCHAR(16) NOT NULL DEFAULT 'INCLUDE' COMMENT '范围模式：INCLUDE/EXCLUDE',
  `priority` INT NOT NULL DEFAULT 0 COMMENT '范围优先级',
  `scope_key` VARCHAR(128) NOT NULL COMMENT '范围规范键（服务层构建，用于版本内去重）',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_strategy_scope_key` (`strategy_version_id`, `scope_key`),
  KEY `idx_strategy_scope_version` (`strategy_version_id`, `scope_mode`),
  KEY `idx_strategy_scope_strategy` (`strategy_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商采购策略适用范围';

-- ---------- 8) 采购份额策略主表 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_purchase_allocation_policy` (
  `id` BIGINT NOT NULL COMMENT '份额策略主键ID，Snowflake',
  `policy_code` VARCHAR(48) NOT NULL COMMENT '份额策略编码，后端统一生成',
  `policy_name` VARCHAR(128) NOT NULL COMMENT '策略名称',
  `allocation_scope` VARCHAR(32) NOT NULL
    COMMENT '分配范围：ALL/SUPPLIER/MATERIAL/MATERIAL_CATEGORY/SUPPLIER_MATERIAL/SOURCE_SITE/RECEIVE_LOCATION/BUSINESS_TYPE',
  `allocation_method` VARCHAR(24) NOT NULL COMMENT '分配方式：PERCENTAGE/QUANTITY/AMOUNT',
  `allocation_status` VARCHAR(24) NOT NULL DEFAULT 'DRAFT'
    COMMENT '状态：DRAFT/ACTIVE/DISABLED',
  `current_version_id` BIGINT DEFAULT NULL COMMENT '当前生效版本ID',
  `effective_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '生效时间',
  `expire_at` DATETIME(3) DEFAULT NULL COMMENT '失效时间',
  `description` VARCHAR(1000) DEFAULT NULL COMMENT '说明',
  `created_by` BIGINT NOT NULL COMMENT '创建人用户ID',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_allocation_policy_code` (`policy_code`),
  KEY `idx_allocation_policy_status` (`allocation_status`, `allocation_method`, `allocation_scope`),
  KEY `idx_allocation_policy_effective` (`effective_at`, `expire_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商采购份额策略主表';

-- ---------- 9) 采购份额策略版本 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_purchase_allocation_policy_version` (
  `id` BIGINT NOT NULL COMMENT '份额版本主键ID，Snowflake',
  `policy_id` BIGINT NOT NULL COMMENT '份额策略ID',
  `version_no` INT NOT NULL DEFAULT 1 COMMENT '版本号',
  `allocation_method` VARCHAR(24) NOT NULL COMMENT '分配方式：PERCENTAGE/QUANTITY/AMOUNT',
  `allocation_scope` VARCHAR(32) NOT NULL COMMENT '分配范围',
  `allocation_snapshot` LONGTEXT NOT NULL COMMENT '分配策略快照JSON',
  `snapshot_schema_version` INT NOT NULL DEFAULT 1 COMMENT '快照结构版本',
  `snapshot_digest` CHAR(64) NOT NULL COMMENT '快照摘要（SHA-256）',
  `version_status` VARCHAR(24) NOT NULL DEFAULT 'DRAFT'
    COMMENT '版本状态：DRAFT/ACTIVE/SUPERSEDED/EXPIRED',
  `effective_at` DATETIME(3) DEFAULT NULL COMMENT '生效时间',
  `expire_at` DATETIME(3) DEFAULT NULL COMMENT '失效时间',
  `approved_by` BIGINT DEFAULT NULL COMMENT '发布/审批人用户ID',
  `approved_at` DATETIME(3) DEFAULT NULL COMMENT '发布/审批时间',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_allocation_version` (`policy_id`, `version_no`),
  KEY `idx_allocation_version_status` (`policy_id`, `version_status`),
  KEY `idx_allocation_version_effective` (`version_status`, `effective_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商采购份额策略版本';

-- ---------- 10) 采购份额分配明细 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_purchase_allocation_item` (
  `id` BIGINT NOT NULL COMMENT '份额明细主键ID，Snowflake',
  `policy_version_id` BIGINT NOT NULL COMMENT '份额版本ID',
  `scope_type` VARCHAR(32) NOT NULL
    COMMENT '份额范围类型：ALL/SUPPLIER/MATERIAL/MATERIAL_CATEGORY/SUPPLIER_MATERIAL/SOURCE_SITE/RECEIVE_LOCATION/BUSINESS_TYPE',
  `supplier_id` BIGINT NOT NULL COMMENT '参与分配供应商ID',
  `material_id` BIGINT DEFAULT NULL COMMENT '物料ID',
  `material_category_id` BIGINT DEFAULT NULL COMMENT '物料分类ID',
  `supply_qualification_id` BIGINT DEFAULT NULL COMMENT '供货资格ID',
  `source_id` BIGINT DEFAULT NULL COMMENT '生产来源ID',
  `source_site_id` BIGINT DEFAULT NULL COMMENT '生产地点ID',
  `receive_location_id` BIGINT DEFAULT NULL COMMENT '接收地点ID',
  `business_scope_code` VARCHAR(48) DEFAULT NULL COMMENT '业务范围编码',
  `scope_key` VARCHAR(128) NOT NULL COMMENT '份额范围规范键（服务层构建，用于版本内去重）',
  `target_percentage` DECIMAL(12,6) DEFAULT NULL COMMENT '目标百分比份额',
  `minimum_percentage` DECIMAL(12,6) DEFAULT NULL COMMENT '最低百分比份额',
  `maximum_percentage` DECIMAL(12,6) DEFAULT NULL COMMENT '最高百分比份额',
  `target_quantity` DECIMAL(20,6) DEFAULT NULL COMMENT '目标数量份额',
  `target_amount` DECIMAL(20,6) DEFAULT NULL COMMENT '目标金额份额',
  `priority` INT NOT NULL DEFAULT 0 COMMENT '分配优先级',
  `item_status` VARCHAR(24) NOT NULL DEFAULT 'DRAFT'
    COMMENT '明细状态：DRAFT/ACTIVE/INACTIVE',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_allocation_item_scope` (`policy_version_id`, `supplier_id`, `scope_key`),
  KEY `idx_allocation_item_version` (`policy_version_id`, `item_status`),
  KEY `idx_allocation_item_supplier` (`supplier_id`, `item_status`),
  KEY `idx_allocation_item_qualification` (`supply_qualification_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商采购份额分配明细';
