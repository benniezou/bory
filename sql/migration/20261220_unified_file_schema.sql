-- 20261220_unified_file_schema.sql
-- BORY ERP 统一文件管理模块（ADM-01）数据库定稿：7 张表 + 业务类型/附件用途种子 + 字典种子。
-- 冲突盘点（执行前已核对 aerps 库）：
--   1) 库中不存在 sys_file* 表（information_schema.tables LIKE 'sys_file%' 计数为 0），
--      本脚本全部为新建，不覆盖既有对象；
--   2) 旧 GAD 附件关联表 gad_file_relation 不在本脚本处理范围，由 20261220_gad_file_relation_remove.sql 清理；
--   3) 通用上传登记表 sys_upload_file 保留（/common/upload 基础设施），与 sys_file* 无表级冲突。
-- 表结构：4 张核心表（与数据库设计 V1.0 DDL 一致）+ 业务类型配置 + 附件用途配置 + 分片上传会话（后端方案 V1.0 §3.2-3.4）。
-- 幂等：CREATE TABLE IF NOT EXISTS；种子行按唯一键 NOT EXISTS 判存在；可重复执行。
-- 执行库：主库 aerps。
-- 回滚（确认无业务数据引用时手工执行）：
--   DROP TABLE IF EXISTS sys_file_upload_session;
--   DROP TABLE IF EXISTS sys_file_attachment_type;
--   DROP TABLE IF EXISTS sys_file_business_type;
--   DROP TABLE IF EXISTS sys_file_operation_log;
--   DROP TABLE IF EXISTS sys_file_relation;
--   DROP TABLE IF EXISTS sys_file;
--   DROP TABLE IF EXISTS sys_file_blob;
--   DELETE FROM sys_dict_data WHERE dict_type IN ('sys_file_status','sys_file_category','sys_file_operation_type');
--   DELETE FROM sys_dict_type WHERE dict_type IN ('sys_file_status','sys_file_category','sys_file_operation_type');
SET NAMES utf8mb4;

-- ============ 1) 物理文件对象 ============
CREATE TABLE IF NOT EXISTS `sys_file_blob` (
    `id` BIGINT NOT NULL COMMENT '物理文件对象ID，Snowflake',
    `company_id` BIGINT NOT NULL COMMENT '所属公司ID',
    `storage_type` VARCHAR(20) NOT NULL DEFAULT 'LOCAL' COMMENT '存储类型：LOCAL/MINIO/OSS',
    `storage_bucket` VARCHAR(255) NOT NULL DEFAULT '' COMMENT '存储桶名称，本地存储为空',
    `storage_key` VARCHAR(500) NOT NULL COMMENT '存储对象相对路径或对象Key',
    `file_hash` CHAR(64) NOT NULL COMMENT '文件SHA-256，小写十六进制',
    `file_size` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '文件大小，字节',
    `blob_status` VARCHAR(20) NOT NULL DEFAULT 'ACTIVE' COMMENT '物理对象状态：ACTIVE/QUARANTINED/DELETING/DELETED',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_company_hash_size` (`company_id`, `file_hash`, `file_size`),
    UNIQUE KEY `uk_id_company` (`id`, `company_id`),
    KEY `idx_blob_status` (`company_id`, `blob_status`),
    KEY `idx_storage_location` (`storage_type`, `storage_bucket`(100), `storage_key`(150)),
    CONSTRAINT `chk_blob_storage_type` CHECK (`storage_type` IN ('LOCAL', 'MINIO', 'OSS')),
    CONSTRAINT `chk_blob_status` CHECK (`blob_status` IN ('ACTIVE', 'QUARANTINED', 'DELETING', 'DELETED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='统一文件物理存储对象表';

-- ============ 2) 文件元数据 ============
CREATE TABLE IF NOT EXISTS `sys_file` (
    `id` BIGINT NOT NULL COMMENT '文件ID，Snowflake',
    `company_id` BIGINT NOT NULL COMMENT '所属公司ID',
    `blob_id` BIGINT NOT NULL COMMENT '物理文件对象ID',
    `original_name` VARCHAR(512) NOT NULL COMMENT '原始文件名称',
    `file_ext` VARCHAR(32) NOT NULL DEFAULT '' COMMENT '文件扩展名，不带点',
    `content_type` VARCHAR(150) NOT NULL DEFAULT 'application/octet-stream' COMMENT 'MIME类型',
    `file_category` VARCHAR(30) NOT NULL DEFAULT 'OTHER' COMMENT '文件分类：IMAGE/DOCUMENT/PDF/SPREADSHEET/VIDEO/AUDIO/ARCHIVE/OTHER',
    `image_width` INT UNSIGNED DEFAULT NULL COMMENT '图片宽度，非图片为空',
    `image_height` INT UNSIGNED DEFAULT NULL COMMENT '图片高度，非图片为空',
    `file_status` VARCHAR(20) NOT NULL DEFAULT 'TEMPORARY' COMMENT 'TEMPORARY/ACTIVE/QUARANTINED/DELETING/DELETED',
    `upload_user_id` BIGINT NOT NULL COMMENT '上传人员ID',
    `upload_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '上传时间',
    `temp_expire_time` DATETIME DEFAULT NULL COMMENT '临时文件过期时间，正式文件为空',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_id_company` (`id`, `company_id`),
    KEY `idx_blob_id` (`blob_id`, `company_id`),
    KEY `idx_company_status_time` (`company_id`, `file_status`, `create_time`),
    KEY `idx_company_uploader_time` (`company_id`, `upload_user_id`, `upload_time`),
    KEY `idx_temp_cleanup` (`file_status`, `temp_expire_time`),
    CONSTRAINT `fk_file_blob_company` FOREIGN KEY (`blob_id`, `company_id`) REFERENCES `sys_file_blob` (`id`, `company_id`) ON UPDATE RESTRICT ON DELETE RESTRICT,
    CONSTRAINT `chk_file_category` CHECK (`file_category` IN ('IMAGE', 'DOCUMENT', 'PDF', 'SPREADSHEET', 'VIDEO', 'AUDIO', 'ARCHIVE', 'OTHER')),
    CONSTRAINT `chk_file_status` CHECK (`file_status` IN ('TEMPORARY', 'ACTIVE', 'QUARANTINED', 'DELETING', 'DELETED')),
    CONSTRAINT `chk_file_temp_expire` CHECK (
        (`file_status` = 'TEMPORARY' AND `temp_expire_time` IS NOT NULL)
        OR (`file_status` <> 'TEMPORARY' AND `temp_expire_time` IS NULL)
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='统一文件元数据表';

-- ============ 3) 业务文件绑定关系 ============
CREATE TABLE IF NOT EXISTS `sys_file_relation` (
    `id` BIGINT NOT NULL COMMENT '文件绑定关系ID，Snowflake',
    `company_id` BIGINT NOT NULL COMMENT '所属公司ID',
    `file_id` BIGINT NOT NULL COMMENT '文件ID',
    `business_type` VARCHAR(64) NOT NULL COMMENT '业务类型编码',
    `business_id` BIGINT NOT NULL COMMENT '业务记录ID，Snowflake',
    `attachment_type` VARCHAR(64) NOT NULL DEFAULT 'GENERAL' COMMENT '附件用途编码',
    `attachment_name` VARCHAR(255) DEFAULT NULL COMMENT '业务附件显示名称或说明',
    `sort_order` INT NOT NULL DEFAULT 0 COMMENT '附件排序，数值越小越靠前',
    `is_primary` TINYINT NOT NULL DEFAULT 0 COMMENT '是否主附件：0否，1是',
    `relation_status` VARCHAR(20) NOT NULL DEFAULT 'ACTIVE' COMMENT '绑定状态：ACTIVE/REMOVED',
    `create_by` BIGINT NOT NULL COMMENT '绑定操作人员ID',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '绑定时间',
    `remove_by` BIGINT DEFAULT NULL COMMENT '解绑操作人员ID',
    `remove_time` DATETIME DEFAULT NULL COMMENT '解绑时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_id_company` (`id`, `company_id`),
    KEY `idx_business_attachment` (`company_id`, `business_type`, `business_id`, `attachment_type`, `relation_status`, `sort_order`),
    KEY `idx_file_relation` (`file_id`, `company_id`, `relation_status`),
    KEY `idx_company_create_time` (`company_id`, `create_time`),
    CONSTRAINT `fk_relation_file_company` FOREIGN KEY (`file_id`, `company_id`) REFERENCES `sys_file` (`id`, `company_id`) ON UPDATE RESTRICT ON DELETE RESTRICT,
    CONSTRAINT `chk_relation_primary` CHECK (`is_primary` IN (0, 1)),
    CONSTRAINT `chk_relation_status` CHECK (`relation_status` IN ('ACTIVE', 'REMOVED')),
    CONSTRAINT `chk_relation_remove` CHECK (
        (`relation_status` = 'ACTIVE' AND `remove_by` IS NULL AND `remove_time` IS NULL)
        OR (`relation_status` = 'REMOVED' AND `remove_by` IS NOT NULL AND `remove_time` IS NOT NULL)
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='统一文件业务绑定关系表';

-- ============ 4) 文件操作审计日志 ============
CREATE TABLE IF NOT EXISTS `sys_file_operation_log` (
    `id` BIGINT NOT NULL COMMENT '日志ID，Snowflake',
    `company_id` BIGINT NOT NULL COMMENT '所属公司ID',
    `file_id` BIGINT DEFAULT NULL COMMENT '文件ID',
    `blob_id` BIGINT DEFAULT NULL COMMENT '物理文件对象ID',
    `relation_id` BIGINT DEFAULT NULL COMMENT '业务绑定关系ID',
    `operation_type` VARCHAR(30) NOT NULL COMMENT 'UPLOAD/BIND/UNBIND/PREVIEW/DOWNLOAD/DELETE/QUARANTINE/CLEANUP',
    `operation_result` VARCHAR(20) NOT NULL DEFAULT 'SUCCESS' COMMENT 'SUCCESS/FAILURE',
    `operator_id` BIGINT DEFAULT NULL COMMENT '操作人员ID，系统任务可为空',
    `request_id` VARCHAR(64) DEFAULT NULL COMMENT '请求追踪ID',
    `source_ip` VARCHAR(45) DEFAULT NULL COMMENT '操作来源IP，支持IPv4/IPv6',
    `user_agent` VARCHAR(512) DEFAULT NULL COMMENT '客户端标识',
    `failure_reason` VARCHAR(1000) DEFAULT NULL COMMENT '失败原因',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '操作时间',
    PRIMARY KEY (`id`),
    KEY `idx_company_file_time` (`company_id`, `file_id`, `create_time`),
    KEY `idx_company_operator_time` (`company_id`, `operator_id`, `create_time`),
    KEY `idx_company_operation_time` (`company_id`, `operation_type`, `create_time`),
    KEY `idx_request_id` (`request_id`),
    CONSTRAINT `chk_file_operation_type` CHECK (`operation_type` IN ('UPLOAD', 'BIND', 'UNBIND', 'PREVIEW', 'DOWNLOAD', 'DELETE', 'QUARANTINE', 'CLEANUP')),
    CONSTRAINT `chk_file_operation_result` CHECK (`operation_result` IN ('SUCCESS', 'FAILURE'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='统一文件操作审计日志表';

-- ============ 5) 文件业务类型配置表 ============
CREATE TABLE IF NOT EXISTS `sys_file_business_type` (
    `id` BIGINT NOT NULL COMMENT '配置ID，Snowflake',
    `business_type` VARCHAR(64) NOT NULL COMMENT '业务类型编码',
    `business_name` VARCHAR(128) NOT NULL COMMENT '业务名称',
    `module_code` VARCHAR(32) NOT NULL DEFAULT '' COMMENT '所属模块编码',
    `status` VARCHAR(20) NOT NULL DEFAULT 'ENABLED' COMMENT '状态：ENABLED/DISABLED',
    `max_file_count` INT NOT NULL DEFAULT 0 COMMENT '默认附件数量限制，0表示不限制',
    `max_file_size` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '默认单文件大小限制（字节），0表示沿用全局配置',
    `allow_file_category` VARCHAR(500) NOT NULL DEFAULT '' COMMENT '允许的文件分类，逗号分隔，空表示不限制',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_business_type` (`business_type`),
    CONSTRAINT `chk_business_type_status` CHECK (`status` IN ('ENABLED', 'DISABLED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='统一文件业务类型配置表';

-- ============ 6) 附件用途配置表 ============
CREATE TABLE IF NOT EXISTS `sys_file_attachment_type` (
    `id` BIGINT NOT NULL COMMENT '配置ID，Snowflake',
    `business_type` VARCHAR(64) NOT NULL COMMENT '业务类型编码',
    `attachment_type` VARCHAR(64) NOT NULL COMMENT '附件用途编码',
    `attachment_name` VARCHAR(128) NOT NULL COMMENT '附件用途名称',
    `status` VARCHAR(20) NOT NULL DEFAULT 'ENABLED' COMMENT '状态：ENABLED/DISABLED',
    `max_count` INT NOT NULL DEFAULT 10 COMMENT '该用途最大附件数量',
    `sort_order` INT NOT NULL DEFAULT 0 COMMENT '排序，数值越小越靠前',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_business_attachment` (`business_type`, `attachment_type`),
    CONSTRAINT `chk_attachment_type_status` CHECK (`status` IN ('ENABLED', 'DISABLED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='统一文件附件用途配置表';

-- ============ 7) 文件上传会话表（分片上传/断点续传预留） ============
CREATE TABLE IF NOT EXISTS `sys_file_upload_session` (
    `id` BIGINT NOT NULL COMMENT '上传会话ID，Snowflake',
    `company_id` BIGINT NOT NULL COMMENT '所属公司ID',
    `upload_user_id` BIGINT NOT NULL COMMENT '上传人员ID',
    `original_name` VARCHAR(512) NOT NULL COMMENT '原始文件名称',
    `total_size` BIGINT UNSIGNED NOT NULL COMMENT '文件总大小，字节',
    `file_hash` CHAR(64) NOT NULL COMMENT '客户端声明的整文件SHA-256，完成时服务端重算校验',
    `chunk_size` BIGINT UNSIGNED NOT NULL COMMENT '分片大小，字节',
    `total_chunks` INT UNSIGNED NOT NULL COMMENT '分片总数',
    `uploaded_chunks` INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '已上传分片数',
    `storage_temp_key` VARCHAR(500) NOT NULL DEFAULT '' COMMENT '分片临时存储前缀Key',
    `session_status` VARCHAR(20) NOT NULL DEFAULT 'INITIALIZED' COMMENT 'INITIALIZED/UPLOADING/COMPLETING/COMPLETED/FAILED/EXPIRED',
    `expire_time` DATETIME NOT NULL COMMENT '会话过期时间',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_session_user` (`company_id`, `upload_user_id`, `session_status`),
    KEY `idx_session_expire` (`session_status`, `expire_time`),
    CONSTRAINT `chk_session_status` CHECK (`session_status` IN ('INITIALIZED', 'UPLOADING', 'COMPLETING', 'COMPLETED', 'FAILED', 'EXPIRED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='统一文件上传会话表';

-- ============ 8) 业务类型 / 附件用途种子（仅注册已核实的业务模块：GAD 印章 V2.1） ============
INSERT INTO sys_file_business_type (id, business_type, business_name, module_code, status, max_file_count, max_file_size, allow_file_category)
SELECT 9000001, 'ADM_SEAL', '印章档案', 'ADM', 'ENABLED', 1, 0, 'IMAGE'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_file_business_type WHERE business_type = 'ADM_SEAL');

INSERT INTO sys_file_business_type (id, business_type, business_name, module_code, status, max_file_count, max_file_size, allow_file_category)
SELECT 9000002, 'ADM_SEAL_APPLICATION', '用印申请', 'ADM', 'ENABLED', 20, 0, 'IMAGE,PDF,DOCUMENT,SPREADSHEET'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_file_business_type WHERE business_type = 'ADM_SEAL_APPLICATION');

INSERT INTO sys_file_business_type (id, business_type, business_name, module_code, status, max_file_count, max_file_size, allow_file_category)
SELECT 9000003, 'ADM_SEAL_APPLICATION_DETAIL', '用印申请明细', 'ADM', 'ENABLED', 1, 0, 'IMAGE,PDF,DOCUMENT,SPREADSHEET'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_file_business_type WHERE business_type = 'ADM_SEAL_APPLICATION_DETAIL');

INSERT INTO sys_file_business_type (id, business_type, business_name, module_code, status, max_file_count, max_file_size, allow_file_category)
SELECT 9000004, 'ADM_SEAL_USAGE', '实际用印记录', 'ADM', 'ENABLED', 1, 0, 'IMAGE,PDF,DOCUMENT,SPREADSHEET'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_file_business_type WHERE business_type = 'ADM_SEAL_USAGE');

INSERT INTO sys_file_attachment_type (id, business_type, attachment_type, attachment_name, status, max_count, sort_order)
SELECT 9100001, 'ADM_SEAL', 'SEAL_PHOTO', '印章照片', 'ENABLED', 1, 1
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_file_attachment_type WHERE business_type = 'ADM_SEAL' AND attachment_type = 'SEAL_PHOTO');

INSERT INTO sys_file_attachment_type (id, business_type, attachment_type, attachment_name, status, max_count, sort_order)
SELECT 9100002, 'ADM_SEAL_APPLICATION', 'SEAL_APPLICATION_ATTACHMENT', '用印申请附件', 'ENABLED', 20, 1
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_file_attachment_type WHERE business_type = 'ADM_SEAL_APPLICATION' AND attachment_type = 'SEAL_APPLICATION_ATTACHMENT');

INSERT INTO sys_file_attachment_type (id, business_type, attachment_type, attachment_name, status, max_count, sort_order)
SELECT 9100003, 'ADM_SEAL_APPLICATION_DETAIL', 'SEAL_APPLICATION_DOCUMENT', '用印申请明细文件', 'ENABLED', 1, 1
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_file_attachment_type WHERE business_type = 'ADM_SEAL_APPLICATION_DETAIL' AND attachment_type = 'SEAL_APPLICATION_DOCUMENT');

INSERT INTO sys_file_attachment_type (id, business_type, attachment_type, attachment_name, status, max_count, sort_order)
SELECT 9100004, 'ADM_SEAL_USAGE', 'SEAL_USAGE_FILE', '实际用印文件', 'ENABLED', 1, 1
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_file_attachment_type WHERE business_type = 'ADM_SEAL_USAGE' AND attachment_type = 'SEAL_USAGE_FILE');

-- ============ 9) 字典种子 ============
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '文件状态', 'sys_file_status', '0', 'admin', sysdate(), '统一文件管理：文件状态'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'sys_file_status');
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '文件分类', 'sys_file_category', '0', 'admin', sysdate(), '统一文件管理：文件分类'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'sys_file_category');
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '文件操作类型', 'sys_file_operation_type', '0', 'admin', sysdate(), '统一文件管理：操作审计类型'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'sys_file_operation_type');

INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 1, '临时文件', 'TEMPORARY', 'sys_file_status', 'info', 'N', '0', 'admin', sysdate(), '统一文件管理'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'sys_file_status' AND dict_value = 'TEMPORARY');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 2, '正常文件', 'ACTIVE', 'sys_file_status', 'success', 'N', '0', 'admin', sysdate(), '统一文件管理'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'sys_file_status' AND dict_value = 'ACTIVE');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 3, '已隔离', 'QUARANTINED', 'sys_file_status', 'danger', 'N', '0', 'admin', sysdate(), '统一文件管理'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'sys_file_status' AND dict_value = 'QUARANTINED');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 4, '删除中', 'DELETING', 'sys_file_status', 'warning', 'N', '0', 'admin', sysdate(), '统一文件管理'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'sys_file_status' AND dict_value = 'DELETING');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 5, '已删除', 'DELETED', 'sys_file_status', 'info', 'N', '0', 'admin', sysdate(), '统一文件管理'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'sys_file_status' AND dict_value = 'DELETED');

INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 1, '图片', 'IMAGE', 'sys_file_category', 'primary', 'N', '0', 'admin', sysdate(), '统一文件管理'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'sys_file_category' AND dict_value = 'IMAGE');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 2, '文档', 'DOCUMENT', 'sys_file_category', 'primary', 'N', '0', 'admin', sysdate(), '统一文件管理'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'sys_file_category' AND dict_value = 'DOCUMENT');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 3, 'PDF', 'PDF', 'sys_file_category', 'danger', 'N', '0', 'admin', sysdate(), '统一文件管理'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'sys_file_category' AND dict_value = 'PDF');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 4, '表格', 'SPREADSHEET', 'sys_file_category', 'success', 'N', '0', 'admin', sysdate(), '统一文件管理'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'sys_file_category' AND dict_value = 'SPREADSHEET');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 5, '视频', 'VIDEO', 'sys_file_category', 'info', 'N', '0', 'admin', sysdate(), '统一文件管理'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'sys_file_category' AND dict_value = 'VIDEO');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 6, '音频', 'AUDIO', 'sys_file_category', 'info', 'N', '0', 'admin', sysdate(), '统一文件管理'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'sys_file_category' AND dict_value = 'AUDIO');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 7, '压缩包', 'ARCHIVE', 'sys_file_category', 'warning', 'N', '0', 'admin', sysdate(), '统一文件管理'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'sys_file_category' AND dict_value = 'ARCHIVE');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 8, '其他', 'OTHER', 'sys_file_category', 'info', 'N', '0', 'admin', sysdate(), '统一文件管理'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'sys_file_category' AND dict_value = 'OTHER');

INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 1, '上传', 'UPLOAD', 'sys_file_operation_type', 'primary', 'N', '0', 'admin', sysdate(), '统一文件管理'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'sys_file_operation_type' AND dict_value = 'UPLOAD');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 2, '绑定', 'BIND', 'sys_file_operation_type', 'success', 'N', '0', 'admin', sysdate(), '统一文件管理'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'sys_file_operation_type' AND dict_value = 'BIND');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 3, '解绑', 'UNBIND', 'sys_file_operation_type', 'warning', 'N', '0', 'admin', sysdate(), '统一文件管理'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'sys_file_operation_type' AND dict_value = 'UNBIND');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 4, '预览', 'PREVIEW', 'sys_file_operation_type', 'info', 'N', '0', 'admin', sysdate(), '统一文件管理'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'sys_file_operation_type' AND dict_value = 'PREVIEW');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 5, '下载', 'DOWNLOAD', 'sys_file_operation_type', 'info', 'N', '0', 'admin', sysdate(), '统一文件管理'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'sys_file_operation_type' AND dict_value = 'DOWNLOAD');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 6, '删除', 'DELETE', 'sys_file_operation_type', 'danger', 'N', '0', 'admin', sysdate(), '统一文件管理'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'sys_file_operation_type' AND dict_value = 'DELETE');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 7, '隔离', 'QUARANTINE', 'sys_file_operation_type', 'danger', 'N', '0', 'admin', sysdate(), '统一文件管理'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'sys_file_operation_type' AND dict_value = 'QUARANTINE');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 8, '清理', 'CLEANUP', 'sys_file_operation_type', 'info', 'N', '0', 'admin', sysdate(), '统一文件管理'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'sys_file_operation_type' AND dict_value = 'CLEANUP');
