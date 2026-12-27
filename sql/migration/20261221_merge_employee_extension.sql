-- 20261221_merge_employee_extension.sql
-- 员工主档与扩展信息合并为一张表 hr_employee：
--   1) hr_employee 增加扩展列（education_level/graduate_school/major/address/
--      emergency_contact/emergency_phone/bank_account_encrypted/bank_name/extension_remark）；
--      因主档 remark 已承载员工基本信息备注，扩展备注列命名 extension_remark，接口仍对外映射 remark。
--   2) 从 hr_employee_extension 按 employee_id + company_id 回填存量扩展数据（仅未删除扩展行）。
--   3) 删除旧扩展表 hr_employee_extension（合并后后端扩展查询/保存直接读写 hr_employee 扩展列）。
-- 幂等：列存在性通过 information_schema 检查 + PREPARE/EXECUTE；回填前检查旧表是否存在；
--       DROP TABLE IF EXISTS 可重入。
-- 回滚（仅在确认无新增扩展数据写入且保留旧表备份时手工执行）：
--   ALTER TABLE hr_employee
--     DROP COLUMN extension_remark, DROP COLUMN bank_name, DROP COLUMN bank_account_encrypted,
--     DROP COLUMN emergency_phone, DROP COLUMN emergency_contact, DROP COLUMN address,
--     DROP COLUMN major, DROP COLUMN graduate_school, DROP COLUMN education_level;
--   并从迁移前备份恢复 hr_employee_extension。
SET NAMES utf8mb4;

-- ---------------------------------------------------------------------------
-- 1) hr_employee 扩展列（每列独立判存在，支持断点重跑）
-- ---------------------------------------------------------------------------
SET @c := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'hr_employee' AND column_name = 'education_level');
SET @s := IF(@c = 0,
    'ALTER TABLE hr_employee ADD COLUMN education_level varchar(30) DEFAULT NULL COMMENT ''学历（原 hr_employee_extension.education_level）'' AFTER remark',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'hr_employee' AND column_name = 'graduate_school');
SET @s := IF(@c = 0,
    'ALTER TABLE hr_employee ADD COLUMN graduate_school varchar(200) DEFAULT NULL COMMENT ''毕业院校（原 hr_employee_extension.graduate_school）'' AFTER education_level',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'hr_employee' AND column_name = 'major');
SET @s := IF(@c = 0,
    'ALTER TABLE hr_employee ADD COLUMN major varchar(100) DEFAULT NULL COMMENT ''专业（原 hr_employee_extension.major）'' AFTER graduate_school',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'hr_employee' AND column_name = 'address');
SET @s := IF(@c = 0,
    'ALTER TABLE hr_employee ADD COLUMN address varchar(500) DEFAULT NULL COMMENT ''住址（原 hr_employee_extension.address）'' AFTER major',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'hr_employee' AND column_name = 'emergency_contact');
SET @s := IF(@c = 0,
    'ALTER TABLE hr_employee ADD COLUMN emergency_contact varchar(100) DEFAULT NULL COMMENT ''紧急联系人（原 hr_employee_extension.emergency_contact）'' AFTER address',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'hr_employee' AND column_name = 'emergency_phone');
SET @s := IF(@c = 0,
    'ALTER TABLE hr_employee ADD COLUMN emergency_phone varchar(30) DEFAULT NULL COMMENT ''紧急联系电话（原 hr_employee_extension.emergency_phone）'' AFTER emergency_contact',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'hr_employee' AND column_name = 'bank_account_encrypted');
SET @s := IF(@c = 0,
    'ALTER TABLE hr_employee ADD COLUMN bank_account_encrypted varchar(512) DEFAULT NULL COMMENT ''银行账号（列名沿用加密升级点，V1 原样存储）'' AFTER emergency_phone',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'hr_employee' AND column_name = 'bank_name');
SET @s := IF(@c = 0,
    'ALTER TABLE hr_employee ADD COLUMN bank_name varchar(100) DEFAULT NULL COMMENT ''开户行（原 hr_employee_extension.bank_name）'' AFTER bank_account_encrypted',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'hr_employee' AND column_name = 'extension_remark');
SET @s := IF(@c = 0,
    'ALTER TABLE hr_employee ADD COLUMN extension_remark varchar(500) DEFAULT NULL COMMENT ''扩展信息备注（原 hr_employee_extension.remark；避开主档 remark）'' AFTER bank_name',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- ---------------------------------------------------------------------------
-- 2) 回填存量扩展数据（旧表存在时才执行，重跑安全）
-- ---------------------------------------------------------------------------
SET @ext_exists := (SELECT COUNT(*) FROM information_schema.tables
    WHERE table_schema = DATABASE() AND table_name = 'hr_employee_extension');
SET @s := IF(@ext_exists > 0,
    'UPDATE hr_employee e INNER JOIN hr_employee_extension x ON x.employee_id = e.id AND x.company_id = e.company_id AND x.del_flag = ''0'' SET e.education_level = x.education_level, e.graduate_school = x.graduate_school, e.major = x.major, e.address = x.address, e.emergency_contact = x.emergency_contact, e.emergency_phone = x.emergency_phone, e.bank_account_encrypted = x.bank_account_encrypted, e.bank_name = x.bank_name, e.extension_remark = x.remark',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- ---------------------------------------------------------------------------
-- 3) 删除旧扩展表（已登记历史 DDL 文件不改；此处完成物理合并）
-- ---------------------------------------------------------------------------
DROP TABLE IF EXISTS hr_employee_extension;
