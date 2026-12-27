-- ============================================================================
-- 20261223_scm_17_supplier_portal.sql
-- BORY SCM G17 供应商门户身份映射与请求追踪域 DDL（2 张表）
--   1) scm_supplier_portal_identity      供应商门户身份绑定
--   2) scm_supplier_portal_request_log   供应商门户业务请求追踪
--
-- 口径依据：
--   - SCM-00.13.12.9.7.12.7 G17-G20 字段最终审计（G17 部分）
--   - 门户独立部署、独立账号体系，SCM 只维护外部身份与供应商主体映射
--   - 门户不直连 SCM 数据库，必须经受控 API 接入并验证身份与供应商归属
--   - portal_system + external_user_id 唯一；一个外部账号只绑定一个供应商主体
--   - 每次权限变更递增 permission_version；供应商暂停或终止合作时逐次校验
--   - 门户请求中的 supplier_id 不可信，必须从身份映射取得并落到请求日志
--   - 请求日志只保留摘要与业务引用，不保存完整敏感请求/响应正文
--   - MySQL 8.x/9.x、InnoDB、utf8mb4、utf8mb4_0900_ai_ci，不使用物理外键
--   - 主键 BIGINT Snowflake（应用生成），不使用自增
--   - 幂等：CREATE TABLE IF NOT EXISTS；重复执行跳过已存在表
--
-- 回滚（确认无业务数据后手工执行）：
--   DROP TABLE IF EXISTS scm_supplier_portal_request_log;
--   DROP TABLE IF EXISTS scm_supplier_portal_identity;
-- ============================================================================
SET NAMES utf8mb4;

-- ---------- 1) 供应商门户身份绑定 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_portal_identity` (
  `id` BIGINT NOT NULL COMMENT '主键ID，Snowflake',
  `portal_system` VARCHAR(32) NOT NULL COMMENT '门户系统编码',
  `external_user_id` VARCHAR(128) NOT NULL COMMENT '外部用户ID（不假定为数字）',
  `external_username` VARCHAR(128) DEFAULT NULL COMMENT '外部用户名快照',
  `supplier_id` BIGINT NOT NULL COMMENT '绑定供应商ID（scm_supplier.id）',
  `supplier_contact_id` BIGINT DEFAULT NULL COMMENT '对应供应商联系人ID',
  `identity_status` VARCHAR(24) NOT NULL COMMENT '身份状态：ACTIVE/DISABLED',
  `permission_version` BIGINT NOT NULL DEFAULT 1 COMMENT '权限版本，每次权限变更递增',
  `effective_at` DATETIME(3) NOT NULL COMMENT '生效时间',
  `expire_at` DATETIME(3) DEFAULT NULL COMMENT '失效时间',
  `last_login_at` DATETIME(3) DEFAULT NULL COMMENT '最近登录时间',
  `last_access_at` DATETIME(3) DEFAULT NULL COMMENT '最近访问时间',
  `bound_by` BIGINT DEFAULT NULL COMMENT '内部绑定操作人用户ID',
  `bound_at` DATETIME(3) NOT NULL COMMENT '绑定时间',
  `disabled_by` BIGINT DEFAULT NULL COMMENT '停用操作人用户ID',
  `disabled_at` DATETIME(3) DEFAULT NULL COMMENT '停用时间',
  `disabled_reason` VARCHAR(500) DEFAULT NULL COMMENT '停用原因',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) DEFAULT NULL COMMENT '更新时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_portal_identity` (`portal_system`, `external_user_id`),
  KEY `idx_portal_identity_supplier` (`supplier_id`, `identity_status`),
  KEY `idx_portal_identity_status` (`identity_status`, `updated_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商门户身份绑定';

-- ---------- 2) 供应商门户业务请求追踪 ----------
CREATE TABLE IF NOT EXISTS `scm_supplier_portal_request_log` (
  `id` BIGINT NOT NULL COMMENT '主键ID，Snowflake',
  `portal_system` VARCHAR(32) NOT NULL COMMENT '门户系统',
  `request_id` VARCHAR(128) NOT NULL COMMENT '请求唯一ID',
  `idempotency_key` VARCHAR(128) DEFAULT NULL COMMENT '幂等键',
  `external_user_id` VARCHAR(128) NOT NULL COMMENT '外部用户ID',
  `supplier_id` BIGINT NOT NULL COMMENT '身份解析后的供应商ID',
  `api_code` VARCHAR(128) NOT NULL COMMENT 'API标识',
  `business_type` VARCHAR(48) DEFAULT NULL COMMENT '业务类型',
  `business_id` VARCHAR(128) DEFAULT NULL COMMENT '业务对象ID',
  `request_digest` CHAR(64) DEFAULT NULL COMMENT '请求摘要（不保存原正文）',
  `response_digest` CHAR(64) DEFAULT NULL COMMENT '响应摘要',
  `request_status` VARCHAR(24) NOT NULL COMMENT '请求处理状态：PROCESSING/SUCCEEDED/FAILED',
  `error_code` VARCHAR(64) DEFAULT NULL COMMENT '错误代码',
  `started_at` DATETIME(3) NOT NULL COMMENT '请求开始时间',
  `completed_at` DATETIME(3) DEFAULT NULL COMMENT '完成时间',
  `duration_ms` BIGINT DEFAULT NULL COMMENT '请求耗时毫秒',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_portal_request_id` (`portal_system`, `request_id`),
  UNIQUE KEY `uk_portal_idempotency` (`portal_system`, `idempotency_key`),
  KEY `idx_portal_supplier` (`supplier_id`, `created_at`),
  KEY `idx_portal_request_status` (`request_status`, `created_at`),
  KEY `idx_portal_user` (`external_user_id`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='SCM供应商门户业务请求追踪';
