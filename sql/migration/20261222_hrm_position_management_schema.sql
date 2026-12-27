-- 20261222_hrm_position_management_schema.sql
-- HRM 岗位管理重构：岗位主表改造 + 职务类别/职务/职等 + 岗位上下级关系 + 组织归属索引
-- 执行库：aerps（本机 Docker mysql 容器）
-- 幂等：CREATE TABLE IF NOT EXISTS；列/索引通过 information_schema 判断后动态执行；
--   历史上下级关系按 uk_position_relation 键 NOT EXISTS 守卫。
-- 回滚（人工确认后执行，默认注释）：
--   DROP TABLE IF EXISTS hr_position_relation, hr_job_grade, hr_job, hr_job_category;
--   如需回退 hr_position 旧列请从迁移前备份恢复（旧布尔标志无文本语义，不做逆向猜测）。
SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS hr_job_category (
    id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    category_code VARCHAR(32) NOT NULL,
    category_name VARCHAR(100) NOT NULL,
    sort_order INT NOT NULL DEFAULT 0,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    remark VARCHAR(500) DEFAULT NULL,
    create_by BIGINT DEFAULT NULL,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by BIGINT DEFAULT NULL,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    del_flag CHAR(1) NOT NULL DEFAULT '0',
    PRIMARY KEY (id),
    UNIQUE KEY uk_job_category (company_id, category_code),
    KEY idx_job_category_sort (company_id, sort_order)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='HRM职务类别';

CREATE TABLE IF NOT EXISTS hr_job (
    id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    job_code VARCHAR(32) NOT NULL,
    job_name VARCHAR(100) NOT NULL,
    job_category_id BIGINT NOT NULL,
    sort_order INT NOT NULL DEFAULT 0,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    remark VARCHAR(500) DEFAULT NULL,
    create_by BIGINT DEFAULT NULL,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by BIGINT DEFAULT NULL,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    del_flag CHAR(1) NOT NULL DEFAULT '0',
    PRIMARY KEY (id),
    UNIQUE KEY uk_job (company_id, job_code),
    KEY idx_job_category (company_id, job_category_id),
    KEY idx_job_sort (company_id, sort_order)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='HRM职务';

CREATE TABLE IF NOT EXISTS hr_job_grade (
    id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    grade_code VARCHAR(32) NOT NULL,
    grade_name VARCHAR(100) NOT NULL,
    grade_rank INT NOT NULL DEFAULT 0,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    remark VARCHAR(500) DEFAULT NULL,
    create_by BIGINT DEFAULT NULL,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by BIGINT DEFAULT NULL,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    del_flag CHAR(1) NOT NULL DEFAULT '0',
    PRIMARY KEY (id),
    UNIQUE KEY uk_job_grade (company_id, grade_code),
    KEY idx_job_grade_rank (company_id, grade_rank)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='HRM职等';

CREATE TABLE IF NOT EXISTS hr_position_relation (
    id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    parent_position_id BIGINT NOT NULL,
    child_position_id BIGINT NOT NULL,
    relation_type VARCHAR(30) NOT NULL DEFAULT 'REPORT_TO',
    effective_start_date DATE NOT NULL,
    effective_end_date DATE DEFAULT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    remark VARCHAR(500) DEFAULT NULL,
    create_by BIGINT DEFAULT NULL,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by BIGINT DEFAULT NULL,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    del_flag CHAR(1) NOT NULL DEFAULT '0',
    PRIMARY KEY (id),
    UNIQUE KEY uk_position_relation (parent_position_id, child_position_id, relation_type, effective_start_date),
    KEY idx_position_relation_parent (company_id, parent_position_id, status),
    KEY idx_position_relation_child (company_id, child_position_id, status),
    CONSTRAINT ck_position_relation_not_self CHECK (parent_position_id <> child_position_id),
    CONSTRAINT ck_position_relation_period CHECK (effective_end_date IS NULL OR effective_end_date >= effective_start_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='HRM岗位上下级关系';

-- hr_position 新增列
SET @col := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'hr_position' AND COLUMN_NAME = 'position_full_name');
SET @s := IF(@col = 0, 'ALTER TABLE hr_position ADD COLUMN position_full_name VARCHAR(200) DEFAULT NULL COMMENT ''岗位全称'' AFTER position_name', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @col := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'hr_position' AND COLUMN_NAME = 'sort_order');
SET @s := IF(@col = 0, 'ALTER TABLE hr_position ADD COLUMN sort_order INT NOT NULL DEFAULT 0 COMMENT ''显示顺序'' AFTER position_full_name', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @col := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'hr_position' AND COLUMN_NAME = 'job_category_id');
SET @s := IF(@col = 0, 'ALTER TABLE hr_position ADD COLUMN job_category_id BIGINT DEFAULT NULL COMMENT ''职务类别ID'' AFTER job_level_id', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @col := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'hr_position' AND COLUMN_NAME = 'job_id');
SET @s := IF(@col = 0, 'ALTER TABLE hr_position ADD COLUMN job_id BIGINT DEFAULT NULL COMMENT ''职务ID'' AFTER job_category_id', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @col := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'hr_position' AND COLUMN_NAME = 'job_grade_id');
SET @s := IF(@col = 0, 'ALTER TABLE hr_position ADD COLUMN job_grade_id BIGINT DEFAULT NULL COMMENT ''职等ID'' AFTER job_id', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- qualification_required 改文本并清空旧布尔标志（仅首次类型变更时清理）
SET @need_qual := (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'hr_position' AND COLUMN_NAME = 'qualification_required'
      AND (DATA_TYPE <> 'varchar' OR CHARACTER_MAXIMUM_LENGTH < 1000 OR IS_NULLABLE <> 'YES'));
SET @s := IF(@need_qual > 0, 'ALTER TABLE hr_position MODIFY COLUMN qualification_required VARCHAR(1000) DEFAULT NULL COMMENT ''任职资格''', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;
SET @s := IF(@need_qual > 0, 'UPDATE hr_position SET qualification_required = NULL WHERE qualification_required IN (''0'', ''1'', '''')', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- 历史 parent_position_id 回填到 hr_position_relation（以子岗位 id 作为新关系 id，一子仅一旧父，新表为空不冲突）
SET @legacy_parent := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'hr_position' AND COLUMN_NAME = 'parent_position_id');
SET @s := IF(@legacy_parent > 0,
    'INSERT INTO hr_position_relation (id, company_id, parent_position_id, child_position_id, relation_type, effective_start_date, effective_end_date, status, remark, create_by, create_time, update_by, update_time, del_flag)
     SELECT p.id, p.company_id, p.parent_position_id, p.id, ''REPORT_TO'', DATE(COALESCE(p.create_time, NOW())), NULL, ''ACTIVE'', ''历史岗位上级关系迁移'', p.create_by, COALESCE(p.create_time, NOW()), p.update_by, COALESCE(p.update_time, p.create_time, NOW()), ''0''
     FROM hr_position p
     JOIN hr_position parent ON parent.id = p.parent_position_id AND parent.company_id = p.company_id AND parent.del_flag = ''0''
     WHERE p.parent_position_id IS NOT NULL AND p.parent_position_id <> p.id AND p.del_flag = ''0''
       AND NOT EXISTS (
         SELECT 1 FROM hr_position_relation r
         WHERE r.parent_position_id = p.parent_position_id AND r.child_position_id = p.id
           AND r.relation_type = ''REPORT_TO'' AND r.effective_start_date = DATE(COALESCE(p.create_time, NOW()))
       )',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- 删除旧列与旧索引
SET @idx := (SELECT COUNT(*) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'hr_position' AND INDEX_NAME = 'idx_position_parent');
SET @s := IF(@idx > 0, 'ALTER TABLE hr_position DROP INDEX idx_position_parent', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @col := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'hr_position' AND COLUMN_NAME = 'position_category');
SET @s := IF(@col > 0, 'ALTER TABLE hr_position DROP COLUMN position_category', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @col := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'hr_position' AND COLUMN_NAME = 'parent_position_id');
SET @s := IF(@col > 0, 'ALTER TABLE hr_position DROP COLUMN parent_position_id', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- 新索引
SET @idx := (SELECT COUNT(*) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'hr_position' AND INDEX_NAME = 'idx_position_category');
SET @s := IF(@idx = 0, 'ALTER TABLE hr_position ADD INDEX idx_position_category (company_id, job_category_id)', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @idx := (SELECT COUNT(*) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'hr_position' AND INDEX_NAME = 'idx_position_job');
SET @s := IF(@idx = 0, 'ALTER TABLE hr_position ADD INDEX idx_position_job (company_id, job_id)', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @idx := (SELECT COUNT(*) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'hr_position' AND INDEX_NAME = 'idx_position_grade');
SET @s := IF(@idx = 0, 'ALTER TABLE hr_position ADD INDEX idx_position_grade (company_id, job_grade_id)', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @idx := (SELECT COUNT(*) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'hr_position' AND INDEX_NAME = 'idx_position_status');
SET @s := IF(@idx = 0, 'ALTER TABLE hr_position ADD INDEX idx_position_status (company_id, status)', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @idx := (SELECT COUNT(*) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'hr_org_position' AND INDEX_NAME = 'idx_org_position_position');
SET @s := IF(@idx = 0, 'ALTER TABLE hr_org_position ADD INDEX idx_org_position_position (company_id, position_id, status)', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- 后置核对
SELECT 'hr_job_category' AS tbl, COUNT(*) AS cnt FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'hr_job_category'
UNION ALL SELECT 'hr_job', COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'hr_job'
UNION ALL SELECT 'hr_job_grade', COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'hr_job_grade'
UNION ALL SELECT 'hr_position_relation', COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'hr_position_relation'
UNION ALL SELECT 'legacy_parent_col_left', COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'hr_position' AND COLUMN_NAME IN ('parent_position_id', 'position_category');
