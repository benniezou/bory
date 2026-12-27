-- 20261220_gad_supplier_schema.sql
-- GAD 行政管理 - 独立供应商主档（不复用 ERP supplier/supplier_contact/supplier_bank_account）：
--   1) gad_supplier：供应商主档（编码系统生成，ACTIVE/DISABLED，逻辑删除 0/2）；
--   2) gad_supplier_contact：供应商联系人（手机/邮箱列表默认脱敏，明文需独立权限并落审计）；
--   3) gad_supplier_bank_account：供应商银行账户（仅存 AES-256-GCM 密文 + 末四位 + HMAC 指纹）。
-- 幂等：所有 CREATE TABLE 使用 IF NOT EXISTS，可重复执行。
-- 回滚：
--   DROP TABLE IF EXISTS gad_supplier_contact;
--   DROP TABLE IF EXISTS gad_supplier_bank_account;
--   DROP TABLE IF EXISTS gad_supplier;
SET NAMES utf8mb4;

-- ============ 1) 供应商主档 ============
CREATE TABLE IF NOT EXISTS gad_supplier (
    id                            BIGINT        NOT NULL COMMENT '主键（Snowflake）',
    supplier_code                 VARCHAR(32)   NOT NULL COMMENT '供应商编码（系统按 GAD_SUPPLIER 规则生成，不可修改）',
    supplier_name                 VARCHAR(200)  NOT NULL COMMENT '供应商全称（未删除唯一）',
    short_name                    VARCHAR(100)  DEFAULT NULL COMMENT '供应商简称',
    supplier_type                 VARCHAR(30)   DEFAULT NULL COMMENT '供应商类型（字典 supplier_type）',
    supplier_level                VARCHAR(20)   DEFAULT NULL COMMENT '供应商等级',
    credit_code                   VARCHAR(18)   DEFAULT NULL COMMENT '统一社会信用代码（未删除唯一）',
    company_status                VARCHAR(30)   DEFAULT '营业中' COMMENT '企业登记状态',
    established_date              DATE          DEFAULT NULL COMMENT '成立日期',
    registered_capital            DECIMAL(18,2) DEFAULT NULL COMMENT '注册资本',
    registered_capital_currency   CHAR(3)       NOT NULL DEFAULT 'CNY' COMMENT '注册资本币种',
    reg_address                   VARCHAR(500)  DEFAULT NULL COMMENT '注册地址',
    office_address                VARCHAR(500)  DEFAULT NULL COMMENT '办公/经营地址',
    website                       VARCHAR(255)  DEFAULT NULL COMMENT '官方网站',
    zip_code                      VARCHAR(12)   DEFAULT NULL COMMENT '邮政编码',
    country_code                  CHAR(3)       NOT NULL DEFAULT 'ROC' COMMENT '国家/地区（字典 supplier_region）',
    taxpayer_id                   VARCHAR(30)   DEFAULT NULL COMMENT '纳税人识别号',
    taxpayer_type                 VARCHAR(30)   DEFAULT NULL COMMENT '纳税人类型',
    settlement_currency           CHAR(3)       NOT NULL DEFAULT 'CNY' COMMENT '结算币种',
    payment_terms                 VARCHAR(100)  DEFAULT NULL COMMENT '付款条件（字典 supplier_payment_terms）',
    freight_pay                   VARCHAR(10)   DEFAULT NULL COMMENT '运费支付方式（字典 supplier_freight_pay）',
    transport_mode                VARCHAR(10)   DEFAULT NULL COMMENT '运输方式（字典 supplier_transport）',
    trade_terms                   VARCHAR(20)   DEFAULT NULL COMMENT '贸易条款',
    material_categories           JSON          NULL COMMENT '供应物料类别（JSON 字符串数组）',
    core_products_desc            TEXT          NULL COMMENT '主要产品/服务描述',
    delivery_lead_time            INT           DEFAULT NULL COMMENT '交货周期（天）',
    status                        VARCHAR(20)   NOT NULL DEFAULT 'ACTIVE' COMMENT '状态：ACTIVE 启用 / DISABLED 停用',
    remark                        VARCHAR(1000) DEFAULT NULL COMMENT '备注',
    created_by                    BIGINT        DEFAULT NULL COMMENT '创建人ID',
    created_at                    DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_by                    BIGINT        DEFAULT NULL COMMENT '最后修改人ID',
    updated_at                    DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '最后修改时间',
    del_flag                      CHAR(1)       NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
    active_credit_code            VARCHAR(18)   GENERATED ALWAYS AS (
        CASE WHEN del_flag = '0' AND credit_code IS NOT NULL AND credit_code <> '' THEN credit_code ELSE NULL END
    ) STORED COMMENT '未删除信用代码唯一键（逻辑删除后可复用）',
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_supplier_code (supplier_code),
    UNIQUE KEY uk_gad_supplier_credit_code (active_credit_code),
    KEY idx_gad_supplier_name (supplier_name),
    KEY idx_gad_supplier_short_name (short_name),
    KEY idx_gad_supplier_type (supplier_type),
    KEY idx_gad_supplier_level (supplier_level),
    KEY idx_gad_supplier_status (status),
    KEY idx_gad_supplier_del_flag (del_flag),
    KEY idx_gad_supplier_created_at (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='GAD 供应商主档';

-- ============ 2) 供应商联系人 ============
CREATE TABLE IF NOT EXISTS gad_supplier_contact (
    id                           BIGINT       NOT NULL COMMENT '主键（Snowflake）',
    supplier_id                  BIGINT       NOT NULL COMMENT '供应商ID（gad_supplier.id）',
    contact_name                 VARCHAR(80)  NOT NULL COMMENT '联系人姓名',
    contact_position             VARCHAR(80)  DEFAULT NULL COMMENT '联系人职务',
    contact_role                 VARCHAR(30)  DEFAULT NULL COMMENT '联系人角色（PURCHASE/QUALITY/FINANCE/SALES/GENERAL/OTHER）',
    department_name              VARCHAR(100) DEFAULT NULL COMMENT '所属部门',
    phone                        VARCHAR(30)  DEFAULT NULL COMMENT '固定电话',
    mobile                       VARCHAR(30)  DEFAULT NULL COMMENT '手机号（默认脱敏展示）',
    email                        VARCHAR(120) DEFAULT NULL COMMENT '邮箱（默认脱敏展示）',
    fax                          VARCHAR(30)  DEFAULT NULL COMMENT '传真',
    is_primary                   TINYINT      NOT NULL DEFAULT 0 COMMENT '是否主要联系人（1是 0否）',
    contact_status               VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE' COMMENT '状态：ACTIVE 启用 / DISABLED 停用',
    remark                       VARCHAR(500) DEFAULT NULL COMMENT '备注',
    created_by                   BIGINT       DEFAULT NULL COMMENT '创建人ID',
    created_at                   DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_by                   BIGINT       DEFAULT NULL COMMENT '最后修改人ID',
    updated_at                   DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '最后修改时间',
    del_flag                     CHAR(1)      NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
    active_primary_supplier_id   BIGINT       GENERATED ALWAYS AS (
        CASE WHEN del_flag = '0' AND contact_status = 'ACTIVE' AND is_primary = 1 THEN supplier_id ELSE NULL END
    ) STORED COMMENT '同供应商仅允许一个启用的主要联系人',
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_supplier_contact_primary (active_primary_supplier_id),
    KEY idx_gad_supplier_contact_supplier (supplier_id, del_flag),
    KEY idx_gad_supplier_contact_name (contact_name),
    KEY idx_gad_supplier_contact_mobile (mobile)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='GAD 供应商联系人';

-- ============ 3) 供应商银行账户 ============
CREATE TABLE IF NOT EXISTS gad_supplier_bank_account (
    id                           BIGINT        NOT NULL COMMENT '主键（Snowflake）',
    supplier_id                  BIGINT        NOT NULL COMMENT '供应商ID（gad_supplier.id）',
    account_name                 VARCHAR(200)  NOT NULL COMMENT '账户名称',
    bank_name                    VARCHAR(150)  NOT NULL COMMENT '开户银行',
    bank_branch                  VARCHAR(150)  DEFAULT NULL COMMENT '开户支行',
    bank_account_ciphertext      VARBINARY(512) NOT NULL COMMENT '银行账号密文（AES-256-GCM，不存明文）',
    bank_account_last4           CHAR(4)       DEFAULT NULL COMMENT '银行账号末四位（仅用于页面识别）',
    bank_account_hash            CHAR(64)      NOT NULL COMMENT '银行账号 HMAC-SHA256 指纹（重复校验）',
    bank_code                    VARCHAR(20)   DEFAULT NULL COMMENT '银行联行号/行别代码',
    currency                     CHAR(3)       NOT NULL DEFAULT 'CNY' COMMENT '币种',
    is_default                   TINYINT       NOT NULL DEFAULT 0 COMMENT '是否默认结算账户（1是 0否）',
    account_status               VARCHAR(20)   NOT NULL DEFAULT 'ACTIVE' COMMENT '状态：ACTIVE 启用 / DISABLED 停用',
    remark                       VARCHAR(500)  DEFAULT NULL COMMENT '备注',
    created_by                   BIGINT        DEFAULT NULL COMMENT '创建人ID',
    created_at                   DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_by                   BIGINT        DEFAULT NULL COMMENT '最后修改人ID',
    updated_at                   DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '最后修改时间',
    del_flag                     CHAR(1)       NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
    active_default_supplier_id   BIGINT        GENERATED ALWAYS AS (
        CASE WHEN del_flag = '0' AND account_status = 'ACTIVE' AND is_default = 1 THEN supplier_id ELSE NULL END
    ) STORED COMMENT '同供应商仅允许一个启用的默认账户',
    active_bank_account_hash     CHAR(64)      GENERATED ALWAYS AS (
        CASE WHEN del_flag = '0' THEN bank_account_hash ELSE NULL END
    ) STORED COMMENT '未删除账号指纹（同供应商重复校验）',
    PRIMARY KEY (id),
    UNIQUE KEY uk_gad_supplier_bank_default (active_default_supplier_id),
    UNIQUE KEY uk_gad_supplier_bank_hash (supplier_id, active_bank_account_hash),
    KEY idx_gad_supplier_bank_supplier (supplier_id, del_flag)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='GAD 供应商银行账户';

-- ============ 4) 后置校验（只读） ============
SELECT table_name
FROM information_schema.tables
WHERE table_schema = DATABASE()
  AND table_name IN ('gad_supplier', 'gad_supplier_contact', 'gad_supplier_bank_account')
ORDER BY table_name;
