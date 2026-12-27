-- ============================================================================
-- 20261222_crm_01_customer.sql
-- BORY CRM P1 DDL — CRM-01 客户管理（3 张表）
--   1) crm_customer          客户主档
--   2) crm_customer_contact  客户联系人
--   3) crm_customer_address  客户地址
--
-- 口径依据：CRM-01 详细设计与 DDL 复核 + CRM-09.3 字段与索引统一审计（最终口径）
--   - MySQL 8.x / InnoDB / utf8mb4 / utf8mb4_0900_ai_ci，不使用物理外键
--   - 主键 BIGINT Snowflake（后端生成）；业务编号 VARCHAR(48)（后端生成，不可回收）
--   - 金额/数量/单价 DECIMAL(20,6)，税率/比例 DECIMAL(9,6)，汇率 DECIMAL(20,10)，时间 DATETIME(3)
--   - 主表公共字段：id、company_id、create_by、create_time、update_by、update_time、del_flag、version（默认 1）
--   - 明细表公共字段：同主表但不含 version（由主单据控制并发修改）
--   - 编号唯一索引覆盖 (company_id, 编号)，软删除不豁免唯一；客户名称不建唯一索引
--   - 与现有 ERP 表并存（方案 A）：只新建 crm_* 表，不修改 customer*/sales_*/fm_ar_* 等现有表
--   - 幂等：CREATE TABLE IF NOT EXISTS
--
-- 口径裁定（相对早期文档）：
--   1) customer_code 保留原字段名（09.3 索引清单明确 company_id, customer_code）；
--      编号前缀 CRM-CU，格式如 CRM-CU-202612-000001。
--   2) 09.3 将客户状态收敛为 ACTIVE/INACTIVE 两态；CRM-01 原 BLACKLISTED 不再作为
--      customer_status 枚举值，黑名单/禁止交易语义由后续业务规则基于 INACTIVE +
--      status_reason（或另行确认布尔字段）实现。
--   3) department_id 统一改名 dept_id；management_company_id 统一改名 company_id。
--   4) 公共审计字段采用 create_by/create_time/update_by/update_time；version 默认 1。
--   5) 联系人、地址为明细表，按 09.3 统一携带 company_id + 公共审计字段（不含 version）；
--      联系人与地址通过 CRM-01 的 STORED 生成列保证“有效主要联系人/同类默认地址”唯一。
--
-- 执行说明：先在隔离库验证；生产库 aerps 需按 BORY SQL 迁移流程授权执行并登记。
-- 回滚（确认无业务数据后手工执行）：
--   DROP TABLE IF EXISTS crm_customer_address;
--   DROP TABLE IF EXISTS crm_customer_contact;
--   DROP TABLE IF EXISTS crm_customer;
-- ============================================================================
SET NAMES utf8mb4;

-- ---------- 1) 客户主档 ----------
CREATE TABLE IF NOT EXISTS `crm_customer` (
  `id` BIGINT NOT NULL COMMENT '客户主键ID，Snowflake',
  `customer_code` VARCHAR(48) NOT NULL COMMENT '客户编号（CRM-CU，后端生成，前端只读）',
  `customer_name` VARCHAR(200) NOT NULL COMMENT '客户正式名称',
  `customer_short_name` VARCHAR(100) DEFAULT NULL COMMENT '客户简称',

  `customer_type` VARCHAR(32) NOT NULL DEFAULT 'ENTERPRISE'
    COMMENT '客户类型：ENTERPRISE/INDIVIDUAL/GOVERNMENT/OTHER',
  `customer_source` VARCHAR(32) DEFAULT NULL COMMENT '客户来源字典编码',
  `customer_category` VARCHAR(32) DEFAULT NULL COMMENT '客户分类字典编码',
  `customer_level` VARCHAR(32) DEFAULT NULL COMMENT '客户等级字典编码',
  `industry_code` VARCHAR(32) DEFAULT NULL COMMENT '行业分类编码',

  `parent_customer_id` BIGINT DEFAULT NULL COMMENT '上级集团客户ID（crm_customer.id）',

  `country_code` VARCHAR(8) DEFAULT NULL COMMENT '国家或地区代码',
  `website` VARCHAR(255) DEFAULT NULL COMMENT '官方网站',
  `main_phone` VARCHAR(40) DEFAULT NULL COMMENT '主要联系电话',
  `main_email` VARCHAR(160) DEFAULT NULL COMMENT '公共邮箱',

  `taxpayer_no` VARCHAR(64) DEFAULT NULL COMMENT '税务识别号',
  `registration_no` VARCHAR(64) DEFAULT NULL COMMENT '工商注册编号',
  `legal_representative` VARCHAR(100) DEFAULT NULL COMMENT '法定代表人',

  `company_id` BIGINT NOT NULL COMMENT 'CRM业务归属公司ID（不是客户所属法人主体）',
  `dept_id` BIGINT DEFAULT NULL COMMENT '客户负责部门ID',
  `owner_employee_id` BIGINT DEFAULT NULL COMMENT '客户负责人员工ID',

  `credit_limit` DECIMAL(20,6) DEFAULT NULL COMMENT '参考信用额度（非财务授信权威数据）',
  `credit_currency_code` VARCHAR(12) DEFAULT NULL COMMENT '信用额度币种',
  `payment_term_code` VARCHAR(32) DEFAULT NULL COMMENT '默认付款条件编码',

  `customer_status` VARCHAR(24) NOT NULL DEFAULT 'ACTIVE'
    COMMENT '客户状态：ACTIVE/INACTIVE',
  `status_changed_at` DATETIME(3) DEFAULT NULL COMMENT '最近状态变更时间',
  `status_reason` VARCHAR(500) DEFAULT NULL COMMENT '状态变更原因',

  `is_key_customer` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否重点客户：0否，1是',

  `first_business_date` DATE DEFAULT NULL COMMENT '首次正式业务日期',
  `last_activity_at` DATETIME(3) DEFAULT NULL COMMENT '最近活动时间',

  `remarks` VARCHAR(1000) DEFAULT NULL COMMENT '备注',

  `create_by` BIGINT DEFAULT NULL COMMENT '创建人用户ID',
  `create_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新人用户ID',
  `update_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
    ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `del_flag` CHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志：0正常，2删除',
  `version` INT NOT NULL DEFAULT 1 COMMENT '乐观锁版本号',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_company_customer_code` (`company_id`, `customer_code`),
  KEY `idx_crm_customer_name` (`company_id`, `customer_name`),
  KEY `idx_crm_customer_owner` (`company_id`, `owner_employee_id`),
  KEY `idx_crm_customer_status` (`company_id`, `customer_status`, `create_time`),
  KEY `idx_crm_customer_parent` (`parent_customer_id`),
  KEY `idx_crm_customer_category` (`company_id`, `customer_category`, `customer_level`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='CRM客户主档';

-- ---------- 2) 客户联系人 ----------
CREATE TABLE IF NOT EXISTS `crm_customer_contact` (
  `id` BIGINT NOT NULL COMMENT '联系人主键ID，Snowflake',
  `company_id` BIGINT NOT NULL COMMENT 'CRM业务归属公司ID（与客户主档一致）',
  `customer_id` BIGINT NOT NULL COMMENT '所属客户ID（crm_customer.id）',

  `contact_name` VARCHAR(100) NOT NULL COMMENT '联系人姓名',
  `department_name` VARCHAR(100) DEFAULT NULL COMMENT '客户方部门',
  `position_name` VARCHAR(100) DEFAULT NULL COMMENT '客户方职务',

  `mobile` VARCHAR(40) DEFAULT NULL COMMENT '手机号码',
  `telephone` VARCHAR(40) DEFAULT NULL COMMENT '办公电话',
  `email` VARCHAR(160) DEFAULT NULL COMMENT '电子邮箱',
  `wechat_or_messaging` VARCHAR(100) DEFAULT NULL COMMENT '即时通讯账号',

  `decision_role` VARCHAR(32) DEFAULT NULL
    COMMENT '联系人角色：DECISION/TECHNICAL/PURCHASING/FINANCE/USER/OTHER',
  `preferred_contact_method` VARCHAR(24) DEFAULT NULL
    COMMENT '首选联系方式：PHONE/EMAIL/WECHAT/OTHER',

  `is_primary` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否主要联系人：0否，1是',
  `contact_status` VARCHAR(16) NOT NULL DEFAULT 'ACTIVE'
    COMMENT '联系人状态：ACTIVE/INACTIVE',

  `remarks` VARCHAR(1000) DEFAULT NULL COMMENT '备注',

  `create_by` BIGINT DEFAULT NULL COMMENT '创建人用户ID',
  `create_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新人用户ID',
  `update_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
    ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `del_flag` CHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志：0正常，2删除',

  `primary_customer_id` BIGINT
    GENERATED ALWAYS AS (
      CASE
        WHEN `del_flag` = '0'
         AND `contact_status` = 'ACTIVE'
         AND `is_primary` = 1
        THEN `customer_id`
        ELSE NULL
      END
    ) STORED COMMENT '有效主要联系人唯一约束辅助字段（非业务字段）',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_crm_contact_primary` (`primary_customer_id`),
  KEY `idx_crm_contact_customer` (`customer_id`, `contact_status`, `del_flag`),
  KEY `idx_crm_contact_name` (`customer_id`, `contact_name`),
  KEY `idx_crm_contact_mobile` (`mobile`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='CRM客户联系人';

-- ---------- 3) 客户地址 ----------
CREATE TABLE IF NOT EXISTS `crm_customer_address` (
  `id` BIGINT NOT NULL COMMENT '客户地址主键ID，Snowflake',
  `company_id` BIGINT NOT NULL COMMENT 'CRM业务归属公司ID（与客户主档一致）',
  `customer_id` BIGINT NOT NULL COMMENT '所属客户ID（crm_customer.id）',

  `address_name` VARCHAR(100) NOT NULL COMMENT '地址名称',
  `address_type` VARCHAR(24) NOT NULL
    COMMENT '地址类型：REGISTERED/OFFICE/SHIPPING/BILLING/FACTORY/OTHER',

  `country_code` VARCHAR(8) DEFAULT NULL COMMENT '国家或地区代码',
  `province` VARCHAR(80) DEFAULT NULL COMMENT '省或州',
  `city` VARCHAR(80) DEFAULT NULL COMMENT '城市',
  `district` VARCHAR(80) DEFAULT NULL COMMENT '区或县',
  `postal_code` VARCHAR(24) DEFAULT NULL COMMENT '邮政编码',
  `address_line` VARCHAR(500) NOT NULL COMMENT '详细地址',

  `contact_name` VARCHAR(100) DEFAULT NULL COMMENT '地址联系人',
  `contact_phone` VARCHAR(40) DEFAULT NULL COMMENT '地址联系电话',

  `is_default` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否该类型默认地址：0否，1是',
  `address_status` VARCHAR(16) NOT NULL DEFAULT 'ACTIVE'
    COMMENT '地址状态：ACTIVE/INACTIVE',

  `remarks` VARCHAR(500) DEFAULT NULL COMMENT '备注',

  `create_by` BIGINT DEFAULT NULL COMMENT '创建人用户ID',
  `create_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新人用户ID',
  `update_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
    ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `del_flag` CHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志：0正常，2删除',

  `default_customer_id` BIGINT
    GENERATED ALWAYS AS (
      CASE
        WHEN `del_flag` = '0'
         AND `address_status` = 'ACTIVE'
         AND `is_default` = 1
        THEN `customer_id`
        ELSE NULL
      END
    ) STORED COMMENT '默认地址唯一约束辅助字段（客户ID）',
  `default_address_type` VARCHAR(24)
    GENERATED ALWAYS AS (
      CASE
        WHEN `del_flag` = '0'
         AND `address_status` = 'ACTIVE'
         AND `is_default` = 1
        THEN `address_type`
        ELSE NULL
      END
    ) STORED COMMENT '默认地址唯一约束辅助字段（地址类型）',

  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_crm_address_default` (`default_customer_id`, `default_address_type`),
  KEY `idx_crm_address_customer` (`customer_id`, `address_type`, `address_status`, `del_flag`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='CRM客户地址';
