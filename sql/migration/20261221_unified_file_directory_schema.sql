-- 20261221_unified_file_directory_schema.sql
-- 统一文件管理（方案 C）：新增公司级文件目录树 sys_file_directory，sys_file / 上传会话关联目录。
-- 目录规则：
--   1) 每家公司独立目录树，directory_code 公司内唯一，禁止跨公司移动目录/文件；
--   2) 系统默认目录（SYSTEM）初始化生成，不允许普通用户删除；
--   3) 支持 SYSTEM（系统目录）/ BUSINESS（业务专属目录）/ CUSTOM（用户自定义目录）；
--   4) 非空目录（存在未删除子目录或未删除文件）不允许直接删除；删除目录仅为逻辑删除，不删除物理文件；
--   5) 已绑定业务的文件移动目录不改变 sys_file_relation；
--   6) 目录禁用后禁止上传新文件（由服务层校验目录及全部上级目录），历史文件仍可查询/下载；
--   7) 文件上传可指定 directory_id，未指定时进入公司默认根目录 SYS_ROOT。
-- 幂等：CREATE TABLE IF NOT EXISTS + information_schema 守卫动态 DDL + NOT EXISTS 种子。
-- 回滚（确认无目录业务数据后手工执行）：
--   ALTER TABLE sys_file DROP FOREIGN KEY fk_file_directory_company;
--   ALTER TABLE sys_file DROP INDEX idx_company_directory;
--   ALTER TABLE sys_file DROP COLUMN directory_id;
--   ALTER TABLE sys_file_upload_session DROP INDEX idx_company_directory;
--   ALTER TABLE sys_file_upload_session DROP COLUMN directory_id;
--   DROP TABLE IF EXISTS sys_file_directory;
SET NAMES utf8mb4;

-- ============ 1) 文件目录表 ============
CREATE TABLE IF NOT EXISTS `sys_file_directory` (
    `id` BIGINT NOT NULL COMMENT '目录ID，Snowflake',
    `company_id` BIGINT NOT NULL COMMENT '所属公司ID',
    `parent_id` BIGINT NOT NULL DEFAULT 0 COMMENT '父目录ID，根目录为0',
    `ancestors` VARCHAR(2000) NOT NULL DEFAULT '' COMMENT '祖级路径，逗号分隔，根节点为0',
    `directory_code` VARCHAR(64) NOT NULL COMMENT '目录编码，系统生成',
    `directory_name` VARCHAR(128) NOT NULL COMMENT '目录名称',
    `directory_type` VARCHAR(32) NOT NULL DEFAULT 'CUSTOM' COMMENT '目录类型：SYSTEM/BUSINESS/CUSTOM',
    `sort_order` INT NOT NULL DEFAULT 0 COMMENT '排序，数值越小越靠前',
    `status` VARCHAR(16) NOT NULL DEFAULT 'ENABLED' COMMENT '状态：ENABLED/DISABLED',
    `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
    `create_by` VARCHAR(64) DEFAULT NULL COMMENT '创建人',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_by` VARCHAR(64) DEFAULT NULL COMMENT '更新人',
    `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `del_flag` CHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志：0正常，2删除',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_company_code` (`company_id`, `directory_code`),
    UNIQUE KEY `uk_id_company` (`id`, `company_id`),
    KEY `idx_company_parent_del` (`company_id`, `parent_id`, `del_flag`),
    KEY `idx_company_type_status` (`company_id`, `directory_type`, `status`),
    CONSTRAINT `chk_directory_type` CHECK (`directory_type` IN ('SYSTEM', 'BUSINESS', 'CUSTOM')),
    CONSTRAINT `chk_directory_status` CHECK (`status` IN ('ENABLED', 'DISABLED')),
    CONSTRAINT `chk_directory_del_flag` CHECK (`del_flag` IN ('0', '2'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='统一文件目录表';

-- ============ 2) sys_file 增加 directory_id ============
SET @c := (SELECT COUNT(*) FROM information_schema.columns
           WHERE table_schema = DATABASE() AND table_name = 'sys_file' AND column_name = 'directory_id');
SET @s := IF(@c = 0,
    'ALTER TABLE sys_file ADD COLUMN directory_id BIGINT NULL COMMENT ''所属目录ID'' AFTER company_id',
    'SELECT 1');
PREPARE st FROM @s;
EXECUTE st;
DEALLOCATE PREPARE st;

-- ============ 3) sys_file_upload_session 增加 directory_id（分片会话保留所选目录） ============
SET @c := (SELECT COUNT(*) FROM information_schema.columns
           WHERE table_schema = DATABASE() AND table_name = 'sys_file_upload_session' AND column_name = 'directory_id');
SET @s := IF(@c = 0,
    'ALTER TABLE sys_file_upload_session ADD COLUMN directory_id BIGINT NULL COMMENT ''所属目录ID'' AFTER company_id',
    'SELECT 1');
PREPARE st FROM @s;
EXECUTE st;
DEALLOCATE PREPARE st;

-- ============ 4) 初始化各公司默认目录树（根：公司文件中心 + 7 个标准子目录） ============
INSERT INTO sys_file_directory
    (id, company_id, parent_id, ancestors, directory_code, directory_name, directory_type,
     sort_order, status, remark, create_by, create_time, update_by, update_time, del_flag)
SELECT 980000000000000000 + c.company_id * 100 + 1, c.company_id, 0, '0',
       'SYS_ROOT', '公司文件中心', 'SYSTEM', 1, 'ENABLED', '系统默认公司文件根目录',
       'migration', NOW(), 'migration', NOW(), '0'
FROM (
    SELECT 1 AS company_id
    UNION
    SELECT company_id FROM sys_file
    UNION
    SELECT company_id FROM sys_file_upload_session
) c
WHERE NOT EXISTS (
    SELECT 1 FROM sys_file_directory d
    WHERE d.company_id = c.company_id AND d.directory_code = 'SYS_ROOT'
);

INSERT INTO sys_file_directory
    (id, company_id, parent_id, ancestors, directory_code, directory_name, directory_type,
     sort_order, status, remark, create_by, create_time, update_by, update_time, del_flag)
SELECT 980000000000000000 + d.company_id * 100 + t.seq, d.company_id, d.id, CONCAT('0,', d.id),
       t.code, t.name, t.type, t.sort, 'ENABLED', t.remark,
       'migration', NOW(), 'migration', NOW(), '0'
FROM sys_file_directory d
JOIN (
    SELECT 2 AS seq, 'SYS_BASE_ARCHIVE' AS code, '基础档案' AS name, 'SYSTEM' AS type, 2 AS sort, '基础档案资料归档' AS remark
    UNION ALL SELECT 3, 'SYS_HR', '人力资源', 'BUSINESS', 3, '人力资源业务归档'
    UNION ALL SELECT 4, 'SYS_ADMIN', '行政管理', 'BUSINESS', 4, '行政管理业务归档'
    UNION ALL SELECT 5, 'SYS_PURCHASE', '采购管理', 'BUSINESS', 5, '采购管理业务归档'
    UNION ALL SELECT 6, 'SYS_PRODUCTION', '生产管理', 'BUSINESS', 6, '生产管理业务归档'
    UNION ALL SELECT 7, 'SYS_QUALITY', '质量管理', 'BUSINESS', 7, '质量管理业务归档'
    UNION ALL SELECT 8, 'SYS_TEMP', '临时文件', 'SYSTEM', 8, '临时及未分类文件'
) t
WHERE d.directory_code = 'SYS_ROOT'
  AND d.del_flag = '0'
  AND NOT EXISTS (
      SELECT 1 FROM sys_file_directory x
      WHERE x.company_id = d.company_id AND x.directory_code = t.code
  );

-- ============ 5) 回填历史文件目录为公司默认根目录 ============
UPDATE sys_file f
JOIN sys_file_directory d
  ON d.company_id = f.company_id AND d.directory_code = 'SYS_ROOT' AND d.del_flag = '0'
SET f.directory_id = d.id
WHERE f.directory_id IS NULL;

-- 兜底：若存在未知公司历史文件仍未回填，先为该文件所属公司创建根目录，再回填
INSERT INTO sys_file_directory
    (id, company_id, parent_id, ancestors, directory_code, directory_name, directory_type,
     sort_order, status, remark, create_by, create_time, update_by, update_time, del_flag)
SELECT 980000000000000000 + f.company_id * 100 + 1, f.company_id, 0, '0',
       'SYS_ROOT', '公司文件中心', 'SYSTEM', 1, 'ENABLED', '系统默认公司文件根目录',
       'migration', NOW(), 'migration', NOW(), '0'
FROM sys_file f
WHERE f.directory_id IS NULL
  AND NOT EXISTS (
      SELECT 1 FROM sys_file_directory d
      WHERE d.company_id = f.company_id AND d.directory_code = 'SYS_ROOT'
  )
GROUP BY f.company_id;

UPDATE sys_file f
JOIN sys_file_directory d
  ON d.company_id = f.company_id AND d.directory_code = 'SYS_ROOT' AND d.del_flag = '0'
SET f.directory_id = d.id
WHERE f.directory_id IS NULL;

-- ============ 6) sys_file.directory_id 非空 + 索引 + 公司一致复合外键 ============
SET @c := (SELECT COUNT(*) FROM information_schema.columns
           WHERE table_schema = DATABASE() AND table_name = 'sys_file'
             AND column_name = 'directory_id' AND is_nullable = 'YES');
SET @s := IF(@c > 0,
    'ALTER TABLE sys_file MODIFY COLUMN directory_id BIGINT NOT NULL COMMENT ''所属目录ID''',
    'SELECT 1');
PREPARE st FROM @s;
EXECUTE st;
DEALLOCATE PREPARE st;

SET @i := (SELECT COUNT(*) FROM information_schema.statistics
           WHERE table_schema = DATABASE() AND table_name = 'sys_file' AND index_name = 'idx_company_directory');
SET @s := IF(@i = 0,
    'ALTER TABLE sys_file ADD KEY idx_company_directory (company_id, directory_id)',
    'SELECT 1');
PREPARE st FROM @s;
EXECUTE st;
DEALLOCATE PREPARE st;

SET @fk := (SELECT COUNT(*) FROM information_schema.table_constraints
            WHERE table_schema = DATABASE() AND table_name = 'sys_file'
              AND constraint_name = 'fk_file_directory_company' AND constraint_type = 'FOREIGN KEY');
SET @s := IF(@fk = 0,
    'ALTER TABLE sys_file ADD CONSTRAINT fk_file_directory_company FOREIGN KEY (directory_id, company_id) REFERENCES sys_file_directory (id, company_id) ON UPDATE RESTRICT ON DELETE RESTRICT',
    'SELECT 1');
PREPARE st FROM @s;
EXECUTE st;
DEALLOCATE PREPARE st;

SET @i := (SELECT COUNT(*) FROM information_schema.statistics
           WHERE table_schema = DATABASE() AND table_name = 'sys_file_upload_session' AND index_name = 'idx_company_directory');
SET @s := IF(@i = 0,
    'ALTER TABLE sys_file_upload_session ADD KEY idx_company_directory (company_id, directory_id)',
    'SELECT 1');
PREPARE st FROM @s;
EXECUTE st;
DEALLOCATE PREPARE st;

-- 后置校验（只读）
SELECT COUNT(*) AS directory_table_cnt
FROM information_schema.tables
WHERE table_schema = DATABASE() AND table_name = 'sys_file_directory';

SELECT COUNT(*) AS file_directory_column_cnt
FROM information_schema.columns
WHERE table_schema = DATABASE() AND table_name = 'sys_file' AND column_name = 'directory_id';

SELECT company_id, directory_code, directory_name, directory_type, status, del_flag
FROM sys_file_directory
WHERE del_flag = '0'
ORDER BY company_id, sort_order, id;
