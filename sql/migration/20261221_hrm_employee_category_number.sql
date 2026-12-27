-- 20261221_hrm_employee_category_number.sql
-- 员工管理人员类别与分类工号规则：
--   1) hr_employee.person_category 放开为 EMPLOYEE(正式工) / LABOR(劳务工) / CONTRACT(合约工) / MOM(宝妈)。
--   2) hr_employee_no_sequence 新增 number_period（yyyyMM，员工类别按月重置；EMPLOYMENT 空串不分期），
--      唯一键 uk_employee_sequence 由 (number_type) 改为 (number_type, number_period)。
--   3) 旧序列行（number_period=''）迁移到当月：前缀 EMPLOYEE→'' / LABOR→L / CONTRACT→H / MOM→X，
--      位宽 3，current_value 归零；已有历史工号（如 E000001）不改写，新工号从 202612001 起。
-- 幂等：DDL 以 information_schema 检查，DML 仅匹配 number_period='' 的旧行，可重复执行。
-- 回滚（需先停写并发号，恢复旧结构）：
--   ALTER TABLE hr_employee_no_sequence DROP INDEX uk_employee_sequence;
--   ALTER TABLE hr_employee_no_sequence ADD UNIQUE KEY uk_employee_sequence (number_type);
--   UPDATE hr_employee_no_sequence SET number_prefix='E', number_width=6 WHERE number_type='EMPLOYEE';
--   ALTER TABLE hr_employee_no_sequence DROP COLUMN number_period;
--   ALTER TABLE hr_employee DROP CHECK ck_hr_employee_category;
--   ALTER TABLE hr_employee ADD CONSTRAINT ck_hr_employee_category CHECK (person_category IN ('EMPLOYEE','LABOR'));
--   已按新规则生成的工号需人工评估是否保留。
SET NAMES utf8mb4;

-- ---------------------------------------------------------------------------
-- 1) 人员类别 CHECK 放开四类
-- ---------------------------------------------------------------------------
SET @c := (SELECT COUNT(*) FROM information_schema.table_constraints
    WHERE table_schema = DATABASE() AND table_name = 'hr_employee'
      AND constraint_name = 'ck_hr_employee_category' AND constraint_type = 'CHECK');
SET @s := IF(@c > 0, 'ALTER TABLE hr_employee DROP CHECK ck_hr_employee_category', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.table_constraints
    WHERE table_schema = DATABASE() AND table_name = 'hr_employee'
      AND constraint_name = 'ck_hr_employee_category' AND constraint_type = 'CHECK');
SET @s := IF(@c = 0,
    'ALTER TABLE hr_employee ADD CONSTRAINT ck_hr_employee_category CHECK (person_category IN (''EMPLOYEE'', ''LABOR'', ''CONTRACT'', ''MOM''))',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- ---------------------------------------------------------------------------
-- 2) 工号序列新增流水期间 number_period
-- ---------------------------------------------------------------------------
SET @c := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'hr_employee_no_sequence' AND column_name = 'number_period');
SET @s := IF(@c = 0,
    'ALTER TABLE hr_employee_no_sequence ADD COLUMN number_period VARCHAR(6) NOT NULL DEFAULT '''' COMMENT ''流水期间 yyyyMM（按月重置；空串不分期）'' AFTER number_type',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

ALTER TABLE hr_employee_no_sequence ALTER COLUMN number_width SET DEFAULT 3;

-- ---------------------------------------------------------------------------
-- 3) 旧序列行迁移到当月（仅匹配 number_period = ''，重跑自动跳过）
-- ---------------------------------------------------------------------------
UPDATE hr_employee_no_sequence
SET number_period = DATE_FORMAT(CURDATE(), '%Y%m'),
    number_prefix = CASE number_type
        WHEN 'EMPLOYEE' THEN ''
        WHEN 'LABOR' THEN 'L'
        WHEN 'CONTRACT' THEN 'H'
        WHEN 'MOM' THEN 'X'
        ELSE number_prefix
    END,
    number_width = 3,
    current_value = 0
WHERE number_type IN ('EMPLOYEE', 'LABOR', 'CONTRACT', 'MOM')
  AND number_period = '';

-- ---------------------------------------------------------------------------
-- 4) 唯一键由 (number_type) 改为 (number_type, number_period)
-- ---------------------------------------------------------------------------
SET @idx := (SELECT COUNT(*) FROM information_schema.statistics
    WHERE table_schema = DATABASE() AND table_name = 'hr_employee_no_sequence'
      AND index_name = 'uk_employee_sequence' AND seq_in_index = 1);
SET @has_period := (SELECT COUNT(*) FROM information_schema.statistics
    WHERE table_schema = DATABASE() AND table_name = 'hr_employee_no_sequence'
      AND index_name = 'uk_employee_sequence' AND column_name = 'number_period');
SET @s := IF(@idx > 0 AND @has_period = 0,
    'ALTER TABLE hr_employee_no_sequence DROP INDEX uk_employee_sequence', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @idx := (SELECT COUNT(*) FROM information_schema.statistics
    WHERE table_schema = DATABASE() AND table_name = 'hr_employee_no_sequence'
      AND index_name = 'uk_employee_sequence');
SET @s := IF(@idx = 0,
    'ALTER TABLE hr_employee_no_sequence ADD UNIQUE KEY uk_employee_sequence (number_type, number_period)', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- ---------------------------------------------------------------------------
-- 5) 执行后核对
-- ---------------------------------------------------------------------------
SELECT number_type, number_period, number_prefix, current_value, number_width, status
FROM hr_employee_no_sequence
ORDER BY number_type, number_period;
