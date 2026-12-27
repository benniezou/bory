-- ============================================================================
-- 20261223_scm_08_supplier_supply.sql
-- BORY SCM G08 供应商物料及供货资格域 DDL（8 张表）
--   1) scm_supplier_material                         供应商物料合作关系
--   2) scm_supplier_supply_qualification             供货资格主表
--   3) scm_supplier_supply_qualification_receive     供货资格当前接收地点
--   4) scm_supplier_supply_shipping                  供货资格当前发货地点
--   5) scm_supplier_supply_qualification_version     供货资格版本（快照、审核状态）
--   6) scm_supplier_supply_qualification_apply       供货资格申请
--   7) scm_supplier_supply_qualification_review      供货资格审核记录（只追加不覆盖）
--   8) scm_supplier_supply_scope_lock                供货范围并发控制记录（辅助表）
--
-- 口径依据：
--   - SCM-00.13.12.9.7.12.4 G07-G09 逐表字段最终审计（G08 部分）
--   - SCM-00.13.12.9.6.2/9.6.3：范围变更产生新版本重新审核，版本不覆盖，
--     审核只追加，当前版本指针切换仅在生效时
--   - 接收地点引用 BORY 企业地点档案（gad_site）；材料引用 material；
--     bory-scm 仅通过只读查询校验，不写入其他模块权威表
--   - MySQL 8.x/9.x、InnoDB、utf8mb4、utf8mb4_0900_ai_ci，不使用物理外键
--   - 主键 BIGINT Snowflake（应用生成），不使用自增
--   - 幂等：CREATE TABLE IF NOT EXISTS；重复执行跳过已存在表
--
-- 说明：
--   - 接收/发货明细按资格保留行，生效时仅切换 is_current/is_primary 与状态，
--     不物理删除，历史清单保存在 qualification_version.qualification_snapshot。
--   - scope_lock 为并发控制辅助表，按 supplier_id + material_id + source_id +
--     source_site_id 唯一，不承载业务主数据，不参与业务历史引用。
--
-- 回滚（确认无业务数据后手工执行）：
--   DROP TABLE IF EXISTS scm_supplier_supply_scope_lock;
--   DROP TABLE IF EXISTS scm_supplier_supply_qualification_review;
--   DROP TABLE IF EXISTS scm_supplier_supply_qualification_apply;
--   DROP TABLE IF EXISTS scm_supplier_supply_qualification_version;
--   DROP TABLE IF EXISTS scm_supplier_supply_shipping;
--   DROP TABLE IF EXISTS scm_supplier_supply_qualification_receive;
--   DROP TABLE IF EXISTS scm_supplier_supply_qualification;
--   DROP TABLE IF EXISTS scm_supplier_material;
-- ============================================================================
SET NAMES utf8mb4;

-- ---------- 1) 供应商物料合作关系 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_material` (
  `id` BIGINT NOT NULL COMMENT '物料合作主键ID，Snowflake',
  `supplier_material_code` VARCHAR(48) NOT NULL COMMENT '供应商物料合作编码，后端统一生成，全局唯一',
  `supplier_id` BIGINT NOT NULL COMMENT '供应商ID（scm_supplier.id）',
  `material_id` BIGINT NOT NULL COMMENT '物料ID（material.id，只读引用）',
  `cooperation_type` VARCHAR(32) NOT NULL COMMENT '合作类型：SUPPLY/OUTSOURCING/AGENT/OTHER',
  `cooperation_status` VARCHAR(24) NOT NULL DEFAULT 'PENDING'
    COMMENT '合作状态：PENDING/ACTIVE/SUSPENDED/TERMINATED',
  `first_cooperation_at` DATETIME(3) DEFAULT NULL COMMENT '首次合作时间',
  `last_cooperation_at` DATETIME(3) DEFAULT NULL COMMENT '最近合作时间',
  `remark` VARCHAR(1000) DEFAULT NULL COMMENT '备注',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) DEFAULT NULL COMMENT '修改时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_supplier_material_code` (`supplier_material_code`),
  UNIQUE KEY `uk_supplier_material` (`supplier_id`, `material_id`),
  KEY `idx_supplier_material_status` (`supplier_id`, `cooperation_status`),
  KEY `idx_material_supplier` (`material_id`, `cooperation_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商物料合作关系';

-- ---------- 2) 供货资格主表 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_supply_qualification` (
  `id` BIGINT NOT NULL COMMENT '供货资格主键ID，Snowflake',
  `qualification_code` VARCHAR(48) NOT NULL COMMENT '供货资格编码，后端统一生成，全局唯一',
  `supplier_id` BIGINT NOT NULL COMMENT '供应商ID（scm_supplier.id）',
  `supplier_material_id` BIGINT NOT NULL COMMENT '供应商物料合作关系ID（scm_supplier_material.id）',
  `material_id` BIGINT NOT NULL COMMENT '物料ID（material.id）',
  `source_id` BIGINT NOT NULL COMMENT '生产来源主体ID（scm_supplier_source.id）',
  `source_rel_id` BIGINT NOT NULL COMMENT '供应商与生产来源关系ID（scm_supplier_source_relation.id）',
  `source_rel_version_no` INT NOT NULL COMMENT '申请时生产来源关系版本号',
  `source_site_id` BIGINT NOT NULL COMMENT '生产地点ID（scm_supplier_source_site.id）',
  `receive_scope_type` VARCHAR(16) NOT NULL COMMENT '接收范围类型：ALL/SPECIFIED',
  `qualification_status` VARCHAR(24) NOT NULL DEFAULT 'DRAFT'
    COMMENT '供货资格状态：DRAFT/PENDING_REVIEW/APPROVED/SUSPENDED/EXPIRED/REJECTED/WITHDRAWN/TERMINATED',
  `current_version_id` BIGINT DEFAULT NULL COMMENT '当前有效版本ID（scm_supplier_supply_qualification_version.id）',
  `version` INT NOT NULL DEFAULT 1 COMMENT '乐观版本号',
  `approved_at` DATETIME(3) DEFAULT NULL COMMENT '当前版本批准时间',
  `expire_at` DATETIME(3) DEFAULT NULL COMMENT '当前版本失效时间',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) DEFAULT NULL COMMENT '修改时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_supply_qualification_code` (`qualification_code`),
  KEY `idx_supply_qualification_supplier` (`supplier_id`, `qualification_status`),
  KEY `idx_supply_qualification_material` (`material_id`, `qualification_status`),
  KEY `idx_supply_qualification_source` (`source_id`, `source_site_id`, `qualification_status`),
  KEY `idx_supply_qualification_receive` (`receive_scope_type`, `qualification_status`),
  KEY `idx_supply_qualification_scope`
    (`supplier_id`, `material_id`, `source_id`, `source_site_id`, `qualification_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商供货资格';

-- ---------- 3) 供货资格当前接收地点 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_supply_qualification_receive` (
  `id` BIGINT NOT NULL COMMENT '接收地点记录主键ID，Snowflake',
  `supply_qualification_id` BIGINT NOT NULL COMMENT '供货资格ID（scm_supplier_supply_qualification.id）',
  `receive_location_id` BIGINT NOT NULL COMMENT '接收地点ID（gad_site.id，只读引用）',
  `is_current` TINYINT NOT NULL DEFAULT 1 COMMENT '是否当前有效：0否 1是',
  `effective_at` DATETIME(3) NOT NULL COMMENT '生效时间',
  `expire_at` DATETIME(3) DEFAULT NULL COMMENT '失效时间',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_qualification_receive` (`supply_qualification_id`, `receive_location_id`),
  KEY `idx_receive_location` (`receive_location_id`, `supply_qualification_id`),
  KEY `idx_receive_current` (`supply_qualification_id`, `is_current`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供货资格当前接收地点';

-- ---------- 4) 供货资格当前发货地点 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_supply_shipping` (
  `id` BIGINT NOT NULL COMMENT '发货地点记录主键ID，Snowflake',
  `supply_qualification_id` BIGINT NOT NULL COMMENT '供货资格ID（scm_supplier_supply_qualification.id）',
  `supplier_site_id` BIGINT NOT NULL COMMENT '发货地点ID（scm_supplier_site.id）',
  `shipping_status` VARCHAR(24) NOT NULL DEFAULT 'ACTIVE' COMMENT '发货资格状态：ACTIVE/INACTIVE',
  `is_primary` TINYINT NOT NULL DEFAULT 0 COMMENT '是否主要发货地点：0否 1是',
  `effective_at` DATETIME(3) NOT NULL COMMENT '生效时间',
  `expire_at` DATETIME(3) DEFAULT NULL COMMENT '失效时间',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_qualification_shipping` (`supply_qualification_id`, `supplier_site_id`),
  KEY `idx_shipping_site` (`supplier_site_id`, `supply_qualification_id`),
  KEY `idx_shipping_status` (`supply_qualification_id`, `shipping_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供货资格当前发货地点';

-- ---------- 5) 供货资格版本 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_supply_qualification_version` (
  `id` BIGINT NOT NULL COMMENT '供货资格版本主键ID，Snowflake',
  `supply_qualification_id` BIGINT NOT NULL COMMENT '供货资格ID（scm_supplier_supply_qualification.id）',
  `version_no` INT NOT NULL COMMENT '版本号（同一供货资格自增）',
  `supplier_id` BIGINT NOT NULL COMMENT '供应商ID（版本快照字段）',
  `material_id` BIGINT NOT NULL COMMENT '物料ID（版本快照字段）',
  `source_id` BIGINT NOT NULL COMMENT '生产来源主体ID（版本快照字段）',
  `source_rel_id` BIGINT NOT NULL COMMENT '生产来源关系ID（版本快照字段）',
  `source_rel_version_no` INT NOT NULL COMMENT '生产来源关系版本号（版本快照字段）',
  `source_site_id` BIGINT NOT NULL COMMENT '生产地点ID（版本快照字段）',
  `receive_scope_type` VARCHAR(16) NOT NULL COMMENT '接收范围类型：ALL/SPECIFIED',
  `qualification_snapshot` LONGTEXT NOT NULL COMMENT '供货资格版本完整快照（含接收地点、发货地点）',
  `snapshot_schema_version` INT NOT NULL DEFAULT 1 COMMENT '快照结构版本',
  `snapshot_digest` VARCHAR(64) NOT NULL COMMENT '快照摘要（SHA-256）',
  `review_status` VARCHAR(24) NOT NULL DEFAULT 'DRAFT'
    COMMENT '审核状态：DRAFT/SUBMITTED/UNDER_REVIEW/APPROVED/REJECTED/RETURNED',
  `version_status` VARCHAR(24) NOT NULL DEFAULT 'PENDING'
    COMMENT '版本状态：PENDING/ACTIVE/SUPERSEDED/EXPIRED/REVOKED',
  `effective_at` DATETIME(3) DEFAULT NULL COMMENT '版本生效时间',
  `expire_at` DATETIME(3) DEFAULT NULL COMMENT '版本失效时间',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_supply_qualification_version` (`supply_qualification_id`, `version_no`),
  KEY `idx_supply_version_status` (`supply_qualification_id`, `version_status`),
  KEY `idx_supply_version_effective` (`version_status`, `effective_at`, `expire_at`),
  KEY `idx_supply_version_source` (`source_id`, `source_site_id`, `material_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供货资格版本';

-- ---------- 6) 供货资格申请 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_supply_qualification_apply` (
  `id` BIGINT NOT NULL COMMENT '供货资格申请主键ID，Snowflake',
  `apply_code` VARCHAR(48) NOT NULL COMMENT '供货资格申请编码，后端统一生成，全局唯一',
  `supply_qualification_id` BIGINT NOT NULL COMMENT '供货资格ID（scm_supplier_supply_qualification.id）',
  `supplier_id` BIGINT NOT NULL COMMENT '供应商ID',
  `supplier_material_id` BIGINT NOT NULL COMMENT '供应商物料合作关系ID',
  `material_id` BIGINT NOT NULL COMMENT '物料ID',
  `source_id` BIGINT NOT NULL COMMENT '生产来源主体ID',
  `source_rel_id` BIGINT NOT NULL COMMENT '生产来源关系ID',
  `source_site_id` BIGINT NOT NULL COMMENT '生产地点ID',
  `apply_type` VARCHAR(16) NOT NULL COMMENT '申请类型：NEW/CHANGE/RENEW/RESTORE',
  `proposed_version_id` BIGINT NOT NULL
    COMMENT '申请对应的供货资格版本ID（scm_supplier_supply_qualification_version.id）',
  `apply_status` VARCHAR(24) NOT NULL DEFAULT 'DRAFT'
    COMMENT '申请状态：DRAFT/SUBMITTED/UNDER_REVIEW/RETURNED/APPROVED/REJECTED/CANCELLED/APPLIED',
  `applicant_id` BIGINT NOT NULL COMMENT '申请人ID（系统用户ID）',
  `apply_reason` VARCHAR(1000) NOT NULL COMMENT '申请原因',
  `submitted_at` DATETIME(3) DEFAULT NULL COMMENT '提交时间',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_supply_apply_code` (`apply_code`),
  KEY `idx_supply_apply_supplier` (`supplier_id`, `apply_status`, `created_at`),
  KEY `idx_supply_apply_qualification` (`supply_qualification_id`, `apply_status`),
  KEY `idx_supply_apply_scope`
    (`supplier_id`, `material_id`, `source_id`, `source_site_id`, `apply_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供货资格申请';

-- ---------- 7) 供货资格审核记录 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_supply_qualification_review` (
  `id` BIGINT NOT NULL COMMENT '审核记录主键ID，Snowflake',
  `apply_id` BIGINT NOT NULL COMMENT '供货资格申请ID（scm_supplier_supply_qualification_apply.id）',
  `qualification_version_id` BIGINT NOT NULL
    COMMENT '供货资格版本ID（scm_supplier_supply_qualification_version.id）',
  `review_round` INT NOT NULL COMMENT '审核轮次（同一申请自增）',
  `reviewer_id` BIGINT NOT NULL COMMENT '审核人ID（系统用户ID）',
  `review_result` VARCHAR(24) NOT NULL COMMENT '审核结果：APPROVED/REJECTED/RETURNED',
  `review_comment` VARCHAR(1000) DEFAULT NULL COMMENT '审核意见',
  `reviewed_at` DATETIME(3) NOT NULL COMMENT '审核时间',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_supply_review_round` (`apply_id`, `review_round`),
  KEY `idx_supply_review_result` (`review_result`, `created_at`),
  KEY `idx_supply_reviewer` (`reviewer_id`, `reviewed_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供货资格审核记录';

-- ---------- 8) 供货范围并发控制记录 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_supply_scope_lock` (
  `id` BIGINT NOT NULL COMMENT '控制记录主键ID，Snowflake',
  `supplier_id` BIGINT NOT NULL COMMENT '供应商ID',
  `material_id` BIGINT NOT NULL COMMENT '物料ID',
  `source_id` BIGINT NOT NULL COMMENT '生产来源主体ID',
  `source_site_id` BIGINT NOT NULL COMMENT '生产地点ID',
  `scope_key` VARCHAR(128) NOT NULL COMMENT '当前占用范围键（ALL 或 LOC:id1,id2...）',
  `active_qualification_id` BIGINT DEFAULT NULL COMMENT '当前占用该范围的有效供货资格ID',
  `version` INT NOT NULL DEFAULT 0 COMMENT '范围变更序号',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '修改时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_supply_scope_lock` (`supplier_id`, `material_id`, `source_id`, `source_site_id`),
  KEY `idx_scope_lock_qualification` (`active_qualification_id`),
  KEY `idx_scope_lock_source` (`source_id`, `source_site_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供货范围并发控制记录';
