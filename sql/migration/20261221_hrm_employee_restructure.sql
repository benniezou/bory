-- 20261221_hrm_employee_restructure.sql
-- HRM 员工主档重构（统一人员主档 + 独立扩展表 + 全局工号序列 + 员工照片文件业务种子）：
--   1) 新建独立 hr_employee_extension（个人扩展资料、证件与安全字段、学历/联系/银行等原有扩展字段），
--      不含 company_id；employee_id 唯一并外键引用 hr_employee(id)；id_no_hmac 全局唯一。
--   2) 回填现有 hr_employee 上的证件/国籍/扩展列数据到 hr_employee_extension（兼容旧合并结构）。
--   3) hr_employee：employee_no 改名 code，去 company_id，移除已迁出扩展/证件列，
--      新增 natural_no/name_en/photo_attachment_id/owner_id，重建全局唯一索引与 CHECK。
--      employee_status 暂保留为过渡兼容列（子域校验/列表筛选仍读取，后续由 hr_employment 派生）。
--   4) hr_employee_no_sequence：唯一键 (company_id, number_type) 改为全局 (number_type)，移除 company_id。
--   5) 统一文件业务种子：HRM_EMPLOYEE / EMPLOYEE_PHOTO（员工照片，单张）。
-- 幂等：DDL/DML 均以 information_schema 检查或用 IF NOT EXISTS / NOT EXISTS，可重复执行。
-- 回滚：从迁移前备份（deploy/backups/aerps-*.sql.gz）恢复 hr_employee / hr_employee_extension /
--      hr_employee_no_sequence / sys_file_business_type / sys_file_attachment_type；
--      本脚本不做不可逆的物理删除（除表重建结构变更，旧数据在迁移前备份中保留）。
SET NAMES utf8mb4;

-- ---------------------------------------------------------------------------
-- 1) 新建独立员工扩展表 hr_employee_extension（无 company_id）
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS hr_employee_extension (
    id                       BIGINT        NOT NULL COMMENT '主键ID（Snowflake）',
    employee_id              BIGINT        NOT NULL COMMENT '员工ID（hr_employee.id）',

    id_type                  VARCHAR(20)   DEFAULT NULL COMMENT '证件类型',
    id_no_encrypted          VARCHAR(512)  DEFAULT NULL COMMENT '证件号码密文（V1 沿用列名原样存储）',
    id_no_hmac               CHAR(64)      DEFAULT NULL COMMENT '证件号HMAC-SHA256摘要（全局唯一防重）',
    id_expire_date           DATE          DEFAULT NULL COMMENT '证件有效期',
    nationality              VARCHAR(50)   DEFAULT NULL COMMENT '国籍',

    marital_status           VARCHAR(20)   DEFAULT NULL COMMENT '婚姻状态',
    lunar_birth_date         DATE          DEFAULT NULL COMMENT '阴历生日',
    ethnicity                VARCHAR(50)   DEFAULT NULL COMMENT '民族',
    political_status         VARCHAR(30)   DEFAULT NULL COMMENT '政治面貌',

    native_place             VARCHAR(200)  DEFAULT NULL COMMENT '籍贯',
    household_type           VARCHAR(20)   DEFAULT NULL COMMENT '户口性质',
    household_address        VARCHAR(500)  DEFAULT NULL COMMENT '户籍所在地',

    postal_code              VARCHAR(20)   DEFAULT NULL COMMENT '邮政编码',
    residence_postal_code    VARCHAR(20)   DEFAULT NULL COMMENT '现住址邮编',
    address                  VARCHAR(500)  DEFAULT NULL COMMENT '现住址',

    office_phone             VARCHAR(30)   DEFAULT NULL COMMENT '办公电话',
    home_phone               VARCHAR(30)   DEFAULT NULL COMMENT '住宅电话',

    enter_date               DATE          DEFAULT NULL COMMENT '入境日期',
    residence_expire_date    DATE          DEFAULT NULL COMMENT '居留证到期日',

    health_status            VARCHAR(50)   DEFAULT NULL COMMENT '健康状况（敏感信息）',
    disease_history          TEXT          DEFAULT NULL COMMENT '既往病史（敏感信息）',

    personality_traits       TEXT          DEFAULT NULL COMMENT '个性特征',
    character_test           VARCHAR(500)  DEFAULT NULL COMMENT '性格测评记录',
    interest                 TEXT          DEFAULT NULL COMMENT '兴趣爱好',
    hobbies                  TEXT          DEFAULT NULL COMMENT '兴趣爱好补充',

    education_level          VARCHAR(30)   DEFAULT NULL COMMENT '学历',
    graduate_school          VARCHAR(200)  DEFAULT NULL COMMENT '毕业院校',
    major                    VARCHAR(100)  DEFAULT NULL COMMENT '专业',
    emergency_contact        VARCHAR(100)  DEFAULT NULL COMMENT '紧急联系人',
    emergency_phone          VARCHAR(30)   DEFAULT NULL COMMENT '紧急联系电话',
    bank_account_encrypted   VARCHAR(512)  DEFAULT NULL COMMENT '银行账号（列名沿用加密升级点，V1 原样存储）',
    bank_name                VARCHAR(100)  DEFAULT NULL COMMENT '开户行',
    remark                   VARCHAR(500)  DEFAULT NULL COMMENT '扩展信息备注',

    create_by                BIGINT        DEFAULT NULL COMMENT '创建人用户ID',
    create_time              DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by                BIGINT        DEFAULT NULL COMMENT '修改人用户ID',
    update_time              DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP
                                         ON UPDATE CURRENT_TIMESTAMP COMMENT '修改时间',
    del_flag                 CHAR(1)       NOT NULL DEFAULT '0' COMMENT '逻辑删除：0正常/2删除',

    PRIMARY KEY (id),
    UNIQUE KEY uk_hr_employee_extension_employee (employee_id),
    UNIQUE KEY uk_hr_employee_extension_id_hmac (id_no_hmac),
    CONSTRAINT fk_hr_employee_extension_employee
        FOREIGN KEY (employee_id) REFERENCES hr_employee (id),
    CONSTRAINT ck_hr_employee_extension_del_flag
        CHECK (del_flag IN ('0', '2'))
) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COMMENT='HRM员工个人扩展资料表';

-- ---------------------------------------------------------------------------
-- 2) 回填旧 hr_employee 合并扩展列/证件/国籍 → hr_employee_extension
--    仅当旧列仍存在时执行（首次执行后旧列将被删除，重跑自动跳过）
-- ---------------------------------------------------------------------------
SET @legacy_cols := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'hr_employee'
      AND column_name = 'id_no_encrypted');
SET @legacy_ext := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'hr_employee'
      AND column_name = 'extension_remark');

SET @s := IF(@legacy_cols > 0,
    'INSERT INTO hr_employee_extension (id, employee_id, id_type, id_no_encrypted, id_no_hmac, nationality, education_level, graduate_school, major, address, emergency_contact, emergency_phone, bank_account_encrypted, bank_name, remark, create_by, create_time, update_by, update_time, del_flag)
     SELECT e.id, e.id, e.id_type, e.id_no_encrypted, e.id_no_hmac, e.nationality, e.education_level, e.graduate_school, e.major, e.address, e.emergency_contact, e.emergency_phone, e.bank_account_encrypted, e.bank_name, e.extension_remark, e.create_by, e.create_time, e.update_by, e.update_time, ''0''
     FROM hr_employee e
     WHERE e.del_flag = ''0''
       AND NOT EXISTS (SELECT 1 FROM hr_employee_extension x WHERE x.employee_id = e.id)
       AND (e.id_type IS NOT NULL OR e.id_no_encrypted IS NOT NULL OR e.id_no_hmac IS NOT NULL
            OR e.nationality IS NOT NULL OR e.education_level IS NOT NULL OR e.graduate_school IS NOT NULL
            OR e.major IS NOT NULL OR e.address IS NOT NULL OR e.emergency_contact IS NOT NULL
            OR e.emergency_phone IS NOT NULL OR e.bank_account_encrypted IS NOT NULL
            OR e.bank_name IS NOT NULL OR e.extension_remark IS NOT NULL)',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- 若旧 hr_employee 仅有部分旧列（异常断点环境），补一次仅证件/国籍的回填（仍以未迁移员工为准）
SET @s := IF(@legacy_cols > 0 AND @legacy_ext = 0,
    'INSERT INTO hr_employee_extension (id, employee_id, id_type, id_no_encrypted, id_no_hmac, nationality, create_by, create_time, update_by, update_time, del_flag)
     SELECT e.id, e.id, e.id_type, e.id_no_encrypted, e.id_no_hmac, e.nationality, e.create_by, e.create_time, e.update_by, e.update_time, ''0''
     FROM hr_employee e
     WHERE e.del_flag = ''0''
       AND NOT EXISTS (SELECT 1 FROM hr_employee_extension x WHERE x.employee_id = e.id)
       AND (e.id_type IS NOT NULL OR e.id_no_encrypted IS NOT NULL OR e.id_no_hmac IS NOT NULL OR e.nationality IS NOT NULL)',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- ---------------------------------------------------------------------------
-- 3) hr_employee 结构调整
-- ---------------------------------------------------------------------------
-- 3.1 employee_no → code（两列并存时先复制再做非空修正）
SET @old_no := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'hr_employee' AND column_name = 'employee_no');
SET @new_code := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'hr_employee' AND column_name = 'code');
SET @s := IF(@old_no > 0 AND @new_code = 0,
    'ALTER TABLE hr_employee CHANGE COLUMN employee_no code VARCHAR(32) NOT NULL COMMENT ''员工工号（全局唯一，系统自动生成）''',
    IF(@old_no > 0 AND @new_code > 0,
       'UPDATE hr_employee SET code = employee_no WHERE (code IS NULL OR code = '''') AND employee_no IS NOT NULL',
       'SELECT 1'));
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @new_code := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'hr_employee' AND column_name = 'code');
SET @s := IF(@new_code > 0,
    'ALTER TABLE hr_employee MODIFY COLUMN code VARCHAR(32) NOT NULL COMMENT ''员工工号（全局唯一，系统自动生成）''',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- 3.2 新增主档字段
SET @c := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'hr_employee' AND column_name = 'natural_no');
SET @s := IF(@c = 0,
    'ALTER TABLE hr_employee ADD COLUMN natural_no VARCHAR(64) DEFAULT NULL COMMENT ''自然编号（旧系统迁移对账键，全局唯一）'' AFTER code',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'hr_employee' AND column_name = 'name_en');
SET @s := IF(@c = 0,
    'ALTER TABLE hr_employee ADD COLUMN name_en VARCHAR(100) DEFAULT NULL COMMENT ''英文姓名'' AFTER employee_name',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'hr_employee' AND column_name = 'photo_attachment_id');
SET @s := IF(@c = 0,
    'ALTER TABLE hr_employee ADD COLUMN photo_attachment_id BIGINT DEFAULT NULL COMMENT ''员工照片附件ID（sys_file.id）'' AFTER email',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'hr_employee' AND column_name = 'owner_id');
SET @s := IF(@c = 0,
    'ALTER TABLE hr_employee ADD COLUMN owner_id BIGINT DEFAULT NULL COMMENT ''档案所有者用户ID'' AFTER photo_attachment_id',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- 3.3 列宽与注释对齐（可重复执行）
SET @s := IF((SELECT COUNT(*) FROM information_schema.columns
              WHERE table_schema = DATABASE() AND table_name = 'hr_employee' AND column_name = 'gender') > 0,
    'ALTER TABLE hr_employee MODIFY COLUMN gender VARCHAR(20) DEFAULT NULL COMMENT ''性别''',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @s := IF((SELECT COUNT(*) FROM information_schema.columns
              WHERE table_schema = DATABASE() AND table_name = 'hr_employee' AND column_name = 'remark') > 0,
    'ALTER TABLE hr_employee MODIFY COLUMN remark VARCHAR(1000) DEFAULT NULL COMMENT ''备注''',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @s := IF((SELECT COUNT(*) FROM information_schema.columns
              WHERE table_schema = DATABASE() AND table_name = 'hr_employee' AND column_name = 'employee_status') > 0,
    'ALTER TABLE hr_employee MODIFY COLUMN employee_status VARCHAR(20) NOT NULL DEFAULT ''ACTIVE'' COMMENT ''员工状态（过渡兼容列，后续由 hr_employment 派生）''',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @s := IF((SELECT COUNT(*) FROM information_schema.columns
              WHERE table_schema = DATABASE() AND table_name = 'hr_employee' AND column_name = 'person_category') > 0,
    'ALTER TABLE hr_employee MODIFY COLUMN person_category VARCHAR(20) NOT NULL DEFAULT ''EMPLOYEE'' COMMENT ''人员类别：EMPLOYEE正式员工/LABOR劳务人员''',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- 3.4 删除旧索引（含 company_id 的旧索引必须先移除）
SET @c := (SELECT COUNT(*) FROM information_schema.statistics
    WHERE table_schema = DATABASE() AND table_name = 'hr_employee' AND index_name = 'uk_employee_no');
SET @s := IF(@c > 0, 'ALTER TABLE hr_employee DROP INDEX uk_employee_no', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.statistics
    WHERE table_schema = DATABASE() AND table_name = 'hr_employee' AND index_name = 'uk_employee_id_hmac');
SET @s := IF(@c > 0, 'ALTER TABLE hr_employee DROP INDEX uk_employee_id_hmac', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.statistics
    WHERE table_schema = DATABASE() AND table_name = 'hr_employee' AND index_name = 'idx_employee_category');
SET @s := IF(@c > 0, 'ALTER TABLE hr_employee DROP INDEX idx_employee_category', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.statistics
    WHERE table_schema = DATABASE() AND table_name = 'hr_employee' AND index_name = 'idx_employee_mobile');
SET @s := IF(@c > 0, 'ALTER TABLE hr_employee DROP INDEX idx_employee_mobile', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.statistics
    WHERE table_schema = DATABASE() AND table_name = 'hr_employee' AND index_name = 'idx_employee_status');
SET @s := IF(@c > 0, 'ALTER TABLE hr_employee DROP INDEX idx_employee_status', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- 3.5 移除已迁出 / 废弃的旧列
SET @c := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'hr_employee' AND column_name = 'employee_no');
SET @s := IF(@c > 0, 'ALTER TABLE hr_employee DROP COLUMN employee_no', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'hr_employee' AND column_name = 'company_id');
SET @s := IF(@c > 0, 'ALTER TABLE hr_employee DROP COLUMN company_id', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'hr_employee' AND column_name = 'id_type');
SET @s := IF(@c > 0, 'ALTER TABLE hr_employee DROP COLUMN id_type', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'hr_employee' AND column_name = 'id_no_encrypted');
SET @s := IF(@c > 0, 'ALTER TABLE hr_employee DROP COLUMN id_no_encrypted', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'hr_employee' AND column_name = 'id_no_hmac');
SET @s := IF(@c > 0, 'ALTER TABLE hr_employee DROP COLUMN id_no_hmac', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'hr_employee' AND column_name = 'nationality');
SET @s := IF(@c > 0, 'ALTER TABLE hr_employee DROP COLUMN nationality', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'hr_employee' AND column_name = 'education_level');
SET @s := IF(@c > 0, 'ALTER TABLE hr_employee DROP COLUMN education_level', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'hr_employee' AND column_name = 'graduate_school');
SET @s := IF(@c > 0, 'ALTER TABLE hr_employee DROP COLUMN graduate_school', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'hr_employee' AND column_name = 'major');
SET @s := IF(@c > 0, 'ALTER TABLE hr_employee DROP COLUMN major', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'hr_employee' AND column_name = 'address');
SET @s := IF(@c > 0, 'ALTER TABLE hr_employee DROP COLUMN address', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'hr_employee' AND column_name = 'emergency_contact');
SET @s := IF(@c > 0, 'ALTER TABLE hr_employee DROP COLUMN emergency_contact', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'hr_employee' AND column_name = 'emergency_phone');
SET @s := IF(@c > 0, 'ALTER TABLE hr_employee DROP COLUMN emergency_phone', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'hr_employee' AND column_name = 'bank_account_encrypted');
SET @s := IF(@c > 0, 'ALTER TABLE hr_employee DROP COLUMN bank_account_encrypted', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'hr_employee' AND column_name = 'bank_name');
SET @s := IF(@c > 0, 'ALTER TABLE hr_employee DROP COLUMN bank_name', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'hr_employee' AND column_name = 'extension_remark');
SET @s := IF(@c > 0, 'ALTER TABLE hr_employee DROP COLUMN extension_remark', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- 3.6 重建索引（全局唯一工号 / 自然编号 / 查询索引）
SET @c := (SELECT COUNT(*) FROM information_schema.statistics
    WHERE table_schema = DATABASE() AND table_name = 'hr_employee' AND index_name = 'uk_hr_employee_code');
SET @s := IF(@c = 0, 'ALTER TABLE hr_employee ADD UNIQUE KEY uk_hr_employee_code (code)', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.statistics
    WHERE table_schema = DATABASE() AND table_name = 'hr_employee' AND index_name = 'uk_hr_employee_natural_no');
SET @s := IF(@c = 0, 'ALTER TABLE hr_employee ADD UNIQUE KEY uk_hr_employee_natural_no (natural_no)', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.statistics
    WHERE table_schema = DATABASE() AND table_name = 'hr_employee' AND index_name = 'idx_hr_employee_name');
SET @s := IF(@c = 0, 'ALTER TABLE hr_employee ADD KEY idx_hr_employee_name (employee_name)', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.statistics
    WHERE table_schema = DATABASE() AND table_name = 'hr_employee' AND index_name = 'idx_hr_employee_mobile');
SET @s := IF(@c = 0, 'ALTER TABLE hr_employee ADD KEY idx_hr_employee_mobile (mobile)', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.statistics
    WHERE table_schema = DATABASE() AND table_name = 'hr_employee' AND index_name = 'idx_hr_employee_category');
SET @s := IF(@c = 0, 'ALTER TABLE hr_employee ADD KEY idx_hr_employee_category (person_category)', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.statistics
    WHERE table_schema = DATABASE() AND table_name = 'hr_employee' AND index_name = 'idx_hr_employee_status');
SET @s := IF(@c = 0, 'ALTER TABLE hr_employee ADD KEY idx_hr_employee_status (employee_status)', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- 3.7 约束：替换旧类别 CHECK，新增 del_flag CHECK
SET @c := (SELECT COUNT(*) FROM information_schema.table_constraints
    WHERE table_schema = DATABASE() AND table_name = 'hr_employee'
      AND constraint_name = 'ck_employee_category' AND constraint_type = 'CHECK');
SET @s := IF(@c > 0, 'ALTER TABLE hr_employee DROP CHECK ck_employee_category', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.table_constraints
    WHERE table_schema = DATABASE() AND table_name = 'hr_employee'
      AND constraint_name = 'ck_hr_employee_category' AND constraint_type = 'CHECK');
SET @s := IF(@c = 0,
    'ALTER TABLE hr_employee ADD CONSTRAINT ck_hr_employee_category CHECK (person_category IN (''EMPLOYEE'', ''LABOR''))',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.table_constraints
    WHERE table_schema = DATABASE() AND table_name = 'hr_employee'
      AND constraint_name = 'ck_hr_employee_del_flag' AND constraint_type = 'CHECK');
SET @s := IF(@c = 0,
    'ALTER TABLE hr_employee ADD CONSTRAINT ck_hr_employee_del_flag CHECK (del_flag IN (''0'', ''2''))',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @s := IF((SELECT COUNT(*) FROM information_schema.columns
              WHERE table_schema = DATABASE() AND table_name = 'hr_employee' AND column_name = 'employee_status') > 0,
    'ALTER TABLE hr_employee COMMENT = ''HRM员工统一身份主档''',
    'ALTER TABLE hr_employee COMMENT = ''HRM员工统一身份主档''');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- ---------------------------------------------------------------------------
-- 4) 全局化工号序列 hr_employee_no_sequence：唯一键 (company_id, number_type) → (number_type)
--    先建新唯一键再删 company_id，若存在跨公司重复 number_type 将在建键时报错（fail closed）
-- ---------------------------------------------------------------------------
SET @c := (SELECT COUNT(*) FROM information_schema.statistics
    WHERE table_schema = DATABASE() AND table_name = 'hr_employee_no_sequence'
      AND index_name = 'uk_employee_sequence' AND column_name = 'company_id');
SET @s := IF(@c > 0, 'ALTER TABLE hr_employee_no_sequence DROP INDEX uk_employee_sequence', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.statistics
    WHERE table_schema = DATABASE() AND table_name = 'hr_employee_no_sequence' AND index_name = 'uk_employee_sequence');
SET @s := IF(@c = 0, 'ALTER TABLE hr_employee_no_sequence ADD UNIQUE KEY uk_employee_sequence (number_type)', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'hr_employee_no_sequence' AND column_name = 'company_id');
SET @s := IF(@c > 0, 'ALTER TABLE hr_employee_no_sequence DROP COLUMN company_id', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- ---------------------------------------------------------------------------
-- 5) 统一文件业务种子：HRM_EMPLOYEE / EMPLOYEE_PHOTO
-- ---------------------------------------------------------------------------
INSERT INTO sys_file_business_type
    (id, business_type, business_name, module_code, status, max_file_count, max_file_size, allow_file_category)
SELECT 9000005, 'HRM_EMPLOYEE', '员工主档', 'HRM', 'ENABLED', 1, 0, 'IMAGE'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_file_business_type WHERE business_type = 'HRM_EMPLOYEE')
  AND NOT EXISTS (SELECT 1 FROM sys_file_business_type WHERE id = 9000005);

INSERT INTO sys_file_attachment_type
    (id, business_type, attachment_type, attachment_name, status, max_count, sort_order)
SELECT 9100005, 'HRM_EMPLOYEE', 'EMPLOYEE_PHOTO', '员工照片', 'ENABLED', 1, 1
FROM DUAL
WHERE NOT EXISTS (
    SELECT 1 FROM sys_file_attachment_type
    WHERE business_type = 'HRM_EMPLOYEE' AND attachment_type = 'EMPLOYEE_PHOTO'
)
  AND NOT EXISTS (SELECT 1 FROM sys_file_attachment_type WHERE id = 9100005);
