-- ============================================================================
-- 20261225_scm_22_supplier_legacy_map.sql
-- BORY SCM 新旧供应商主档映射（N-226-03，设计冻结见 1224/N-226-02_供应商映射表设计与字段字典.md）
--   1) scm_supplier_legacy_map           旧档唯一归属表（无逻辑删除列，行只换状态不删除）
--   2) scm_supplier_legacy_map_history   映射变更历史（仅追加）
--
-- 口径依据：
--   - N-226-01 基数核验：legacy supplier 408 行（正常 375 / 已删 33），16 组重名、
--     credit_code 404 行为空 ⟹ 允许 N:1 归并（独立映射表方案，用户 2026-12-25 拍板）
--   - 两侧主键均为 BIGINT Snowflake（legacy supplier.id / scm_supplier.id）
--   - MySQL 8.x/9.x、InnoDB、utf8mb4、utf8mb4_0900_ai_ci，不使用物理外键
--   - 映射表不设逻辑删除列 ⟹ UNIQUE(legacy_supplier_id) 与生成列模式无冲突
--   - CHECK 约束沿用 20261220_unified_file_schema.sql 命名先例
--   - 幂等：CREATE TABLE IF NOT EXISTS；重复执行跳过已存在表
--   - 可执行内容仅一条会话字符集语句（SET NAMES utf8mb4）与两条 CREATE TABLE，无 DML、无其它可执行语句
--   - 修订 2026-12-25 N-226-03 审查轮：P1-01 历史表 before_target 三值逻辑漏洞修复；
--     P1-02 新增 chk_scm_supplier_legacy_map_mapped_audit（MAPPED↔mapped_at/mapped_by 一致）；P2-01 头注语句清单补记
--   - 本文件零 DML：不含回填、不含默认映射行（存量登记属 N-226-06 发版窗口）
--
-- 回滚（确认无业务依赖后手工执行）：
--   DROP TABLE IF EXISTS scm_supplier_legacy_map_history;
--   DROP TABLE IF EXISTS scm_supplier_legacy_map;
-- ============================================================================
SET NAMES utf8mb4;

-- ---------- 1) 新旧主档映射表 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_legacy_map` (
    `id` BIGINT NOT NULL COMMENT '映射主键ID，Snowflake',
    `legacy_supplier_id` BIGINT NOT NULL COMMENT '旧供应商主档ID（supplier.id，雪花）',
    `scm_supplier_id` BIGINT NULL COMMENT 'SCM新供应商主档ID（scm_supplier.id），多旧行可指向同一新行，不建唯一索引',
    `mapping_status` VARCHAR(20) NOT NULL DEFAULT 'PENDING'
        COMMENT '映射状态：PENDING未核验/MAPPED已确认/LEGACY_ONLY继续旧档管理/RETIRED历史停用档',
    `mapping_reason` VARCHAR(30) NULL
        COMMENT '建立映射原因码：NAME_EXACT/CREDIT_CODE/MANUAL_REVIEW/SOFT_DELETED/MIGRATION_INIT（服务层枚举）',
    `confirm_note` VARCHAR(500) NULL COMMENT '核验说明（重名不等于同主体的判定依据记录处）',
    `mapped_at` DATETIME(3) NULL COMMENT '进入MAPPED的确认时间；离开MAPPED须清空（chk_mapped_audit）；LEGACY_ONLY确认说明记confirm_note',
    `mapped_by` BIGINT NULL COMMENT '进入MAPPED的确认人用户ID（项目口径BIGINT，JSON输出字符串）；非MAPPED须为空',
    `version` INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本号，换绑CAS防护',
    `created_by` BIGINT NOT NULL COMMENT '创建人用户ID',
    `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    `updated_by` BIGINT NULL COMMENT '修改人用户ID',
    `updated_at` DATETIME(3) NULL ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间',
    `remark` VARCHAR(500) NULL COMMENT '备注',

    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_scm_supplier_legacy_map_legacy_supplier_id` (`legacy_supplier_id`),
    KEY `idx_scm_supplier_legacy_map_scm` (`scm_supplier_id`),
    KEY `idx_scm_supplier_legacy_map_status_time` (`mapping_status`, `updated_at`),

    CONSTRAINT `chk_scm_supplier_legacy_map_status`
        CHECK (`mapping_status` IN ('PENDING', 'MAPPED', 'LEGACY_ONLY', 'RETIRED')),
    CONSTRAINT `chk_scm_supplier_legacy_map_target`
        CHECK ((`mapping_status` = 'MAPPED') = (`scm_supplier_id` IS NOT NULL)),
    CONSTRAINT `chk_scm_supplier_legacy_map_mapped_audit`
        CHECK
        (
            (`mapping_status` = 'MAPPED' AND `mapped_at` IS NOT NULL AND `mapped_by` IS NOT NULL)
            OR (`mapping_status` <> 'MAPPED' AND `mapped_at` IS NULL AND `mapped_by` IS NULL)
        )
)
ENGINE = InnoDB
DEFAULT CHARSET = utf8mb4
COLLATE = utf8mb4_0900_ai_ci
COMMENT = 'SCM新旧供应商主档映射（旧档唯一归属）';

-- ---------- 2) 映射变更历史表（仅追加） ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_legacy_map_history` (
    `id` BIGINT NOT NULL COMMENT '历史主键ID，Snowflake',
    `map_id` BIGINT NOT NULL COMMENT '被修改的映射行ID（scm_supplier_legacy_map.id，逻辑引用）',
    `legacy_supplier_id` BIGINT NOT NULL COMMENT '冗余旧档ID（免联查）',
    `before_mapping_status` VARCHAR(20) NULL COMMENT '变更前状态；NULL表示该映射行首次登记',
    `after_mapping_status` VARCHAR(20) NOT NULL COMMENT '变更后状态',
    `before_scm_supplier_id` BIGINT NULL COMMENT '变更前绑定的新档ID',
    `after_scm_supplier_id` BIGINT NULL COMMENT '变更后绑定的新档ID',
    `change_reason` VARCHAR(500) NOT NULL COMMENT '修正原因（必填，不得为空串）',
    `changed_by` BIGINT NOT NULL COMMENT '操作人用户ID',
    `changed_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '变更时间',

    PRIMARY KEY (`id`),
    KEY `idx_scm_supplier_legacy_map_hist_map` (`map_id`),
    KEY `idx_scm_supplier_legacy_map_hist_legacy_time` (`legacy_supplier_id`, `changed_at`),
    KEY `idx_scm_supplier_legacy_map_hist_scm_time` (`after_scm_supplier_id`, `changed_at`),

    CONSTRAINT `chk_scm_supplier_legacy_map_hist_before_status`
        CHECK
        (
            `before_mapping_status` IS NULL
            OR `before_mapping_status` IN ('PENDING', 'MAPPED', 'LEGACY_ONLY', 'RETIRED')
        ),
    CONSTRAINT `chk_scm_supplier_legacy_map_hist_after_status`
        CHECK (`after_mapping_status` IN ('PENDING', 'MAPPED', 'LEGACY_ONLY', 'RETIRED')),
    CONSTRAINT `chk_scm_supplier_legacy_map_hist_before_target`
        CHECK
        (
            (`before_mapping_status` IS NULL AND `before_scm_supplier_id` IS NULL)
            OR
            (
                `before_mapping_status` IS NOT NULL
                AND
                (
                    (`before_mapping_status` = 'MAPPED' AND `before_scm_supplier_id` IS NOT NULL)
                    OR (`before_mapping_status` IN ('PENDING', 'LEGACY_ONLY', 'RETIRED') AND `before_scm_supplier_id` IS NULL)
                )
            )
        ),
    CONSTRAINT `chk_scm_supplier_legacy_map_hist_after_target`
        CHECK
        (
            (`after_mapping_status` = 'MAPPED' AND `after_scm_supplier_id` IS NOT NULL)
            OR (`after_mapping_status` <> 'MAPPED' AND `after_scm_supplier_id` IS NULL)
        ),
    CONSTRAINT `chk_scm_supplier_legacy_map_hist_reason`
        CHECK (CHAR_LENGTH(TRIM(`change_reason`)) > 0)
)
ENGINE = InnoDB
DEFAULT CHARSET = utf8mb4
COLLATE = utf8mb4_0900_ai_ci
COMMENT = 'SCM新旧供应商主档映射变更历史（仅追加）';

-- ============================================================================
-- Review notes (not executable SQL):
-- A. No data backfill is included. The 375 active legacy rows require reviewed
--    matching decisions; duplicate names are not proof of legal-entity identity.
-- B. No default mapping rows are inserted. The new scm_supplier master had zero
--    business rows in the reviewed 2026-12-24 dump.
-- C. LEGACY_ONLY and RETIRED rows keep scm_supplier_id NULL by CHECK design.
-- D. Every service write must use optimistic CAS on (id, version), increment
--    version, and insert one history row in the same transaction.
-- E. MAPPING_PENDING / MAPPING_MISSING rollout behavior must follow N-226-02:
--    observe and warn first; retain the existing legacy business gate until
--    reviewed mapping coverage is sufficient. No silent fail-open behavior.
-- F. History immutability must be enforced by application permissions/service
--    design; the DDL alone cannot prohibit privileged UPDATE/DELETE statements.
-- ============================================================================
