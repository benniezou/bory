-- =====================================================
-- ERP 汇率管理模块 V1.0 —— 表结构 + 初始化数据
-- Database: MySQL 8.0 / InnoDB / utf8mb4 / 雪花ID
-- 本位币: CNY   汇率方向: 1 单位外币 = N 人民币
-- 幂等：可重复执行（CREATE TABLE IF NOT EXISTS / NOT EXISTS 守卫）
-- =====================================================

-- 1. 币种档案
CREATE TABLE IF NOT EXISTS `md_currency`
(
    `id`                 BIGINT        NOT NULL COMMENT '雪花ID',
    `currency_code`      VARCHAR(3)    NOT NULL COMMENT 'ISO币种编码',
    `currency_name`      VARCHAR(100)  NOT NULL COMMENT '英文名称',
    `currency_name_cn`   VARCHAR(100)  NOT NULL COMMENT '中文名称',
    `numeric_code`       VARCHAR(3)    DEFAULT NULL COMMENT 'ISO数字编码',
    `minor_unit`         TINYINT       NOT NULL DEFAULT 2 COMMENT '金额小数位',
    `currency_symbol`    VARCHAR(10)   DEFAULT NULL COMMENT '货币符号',
    `is_base_currency`   TINYINT       NOT NULL DEFAULT 0 COMMENT '是否本位币',
    `status`             TINYINT       NOT NULL DEFAULT 1 COMMENT '1启用0停用',
    `sort_order`         INT           NOT NULL DEFAULT 0 COMMENT '排序',
    `remark`             VARCHAR(500)  DEFAULT NULL COMMENT '备注',
    `create_by`          VARCHAR(64)   DEFAULT NULL COMMENT '创建人',
    `create_time`        DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_by`          VARCHAR(64)   DEFAULT NULL COMMENT '修改人',
    `update_time`        DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_currency_code` (`currency_code`),
    KEY `idx_currency_status` (`status`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='币种档案';

-- 2. 汇率API数据源配置（密钥只存引用，不落明文）
CREATE TABLE IF NOT EXISTS `md_exchange_rate_provider`
(
    `id`                  BIGINT        NOT NULL COMMENT '雪花ID',
    `provider_code`       VARCHAR(50)   NOT NULL COMMENT '数据源编码',
    `provider_name`       VARCHAR(100)  NOT NULL COMMENT '数据源名称',
    `api_base_url`        VARCHAR(500)  NOT NULL COMMENT 'API基础地址',
    `api_path`            VARCHAR(255)  DEFAULT NULL COMMENT '接口路径',
    `api_base_currency`   VARCHAR(3)    NOT NULL DEFAULT 'USD' COMMENT 'API基准币种',
    `auth_type`           VARCHAR(30)   DEFAULT 'NONE' COMMENT '认证类型',
    `credential_ref`      VARCHAR(255)  DEFAULT NULL COMMENT '密钥配置引用',
    `request_config`      JSON          DEFAULT NULL COMMENT '请求配置',
    `response_config`     JSON          DEFAULT NULL COMMENT '响应映射',
    `priority`            INT           NOT NULL DEFAULT 100 COMMENT '优先级',
    `timeout_seconds`     INT           NOT NULL DEFAULT 10 COMMENT '超时秒数',
    `enabled`             TINYINT       NOT NULL DEFAULT 1 COMMENT '启用状态',
    `create_time`         DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`         DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_provider_code` (`provider_code`),
    KEY `idx_provider_enabled` (`enabled`, `priority`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='汇率API数据源配置';

-- 3. 历史汇率档案（追加式存档，不覆盖；唯一键做幂等）
CREATE TABLE IF NOT EXISTS `md_exchange_rate`
(
    `id`                    BIGINT          NOT NULL COMMENT '雪花ID',
    `currency_code`         VARCHAR(3)      NOT NULL COMMENT '外币编码',
    `base_currency_code`    VARCHAR(3)      NOT NULL DEFAULT 'CNY' COMMENT '本位币',
    `rate_type`             VARCHAR(30)     NOT NULL DEFAULT 'DAILY' COMMENT '汇率类型',
    `exchange_rate`         DECIMAL(20,10)  NOT NULL COMMENT '标准人民币汇率(1外币=N人民币)',
    `effective_date`        DATE            NOT NULL COMMENT '生效日期(取API返回日期)',
    `provider_code`         VARCHAR(50)     NOT NULL COMMENT '数据源编码',
    `source_rate`           DECIMAL(30,15)  DEFAULT NULL COMMENT 'API原始汇率',
    `source_base_currency`  VARCHAR(3)      DEFAULT NULL COMMENT 'API原始基准币种',
    `fetched_at`            DATETIME        NOT NULL COMMENT 'API获取时间',
    `status`                TINYINT         NOT NULL DEFAULT 1 COMMENT '1有效0无效',
    `is_latest`             TINYINT         NOT NULL DEFAULT 0 COMMENT '是否最新记录',
    `remark`                VARCHAR(500)    DEFAULT NULL COMMENT '备注',
    `create_time`           DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_rate_snapshot` (`currency_code`, `base_currency_code`, `rate_type`, `effective_date`, `provider_code`),
    KEY `idx_rate_lookup` (`currency_code`, `base_currency_code`, `rate_type`, `status`, `effective_date`),
    KEY `idx_rate_latest` (`currency_code`, `rate_type`, `is_latest`),
    KEY `idx_rate_provider` (`provider_code`, `effective_date`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='历史汇率档案';

-- 4. 汇率同步批次
CREATE TABLE IF NOT EXISTS `md_exchange_rate_sync`
(
    `id`                    BIGINT          NOT NULL COMMENT '雪花ID',
    `batch_no`              VARCHAR(50)     NOT NULL COMMENT '同步批次号',
    `provider_code`         VARCHAR(50)     NOT NULL COMMENT '数据源编码',
    `base_currency_code`    VARCHAR(3)      NOT NULL DEFAULT 'CNY' COMMENT '标准基础币种',
    `rate_type`             VARCHAR(30)     NOT NULL DEFAULT 'DAILY' COMMENT '汇率类型',
    `sync_date`             DATE            NOT NULL COMMENT '同步日期',
    `start_time`            DATETIME        NOT NULL COMMENT '开始时间',
    `end_time`              DATETIME        DEFAULT NULL COMMENT '结束时间',
    `total_count`           INT             NOT NULL DEFAULT 0 COMMENT '总数量',
    `success_count`         INT             NOT NULL DEFAULT 0 COMMENT '成功数量',
    `failure_count`         INT             NOT NULL DEFAULT 0 COMMENT '失败数量',
    `sync_status`           VARCHAR(20)     NOT NULL DEFAULT 'RUNNING' COMMENT 'RUNNING/SUCCESS/PARTIAL/FAILED',
    `error_message`         VARCHAR(2000)   DEFAULT NULL COMMENT '错误信息',
    `create_time`           DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_batch_no` (`batch_no`),
    KEY `idx_sync_date` (`sync_date`, `sync_status`),
    KEY `idx_sync_provider` (`provider_code`, `sync_date`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='汇率同步批次';

-- 5. 汇率同步明细
CREATE TABLE IF NOT EXISTS `md_exchange_rate_sync_detail`
(
    `id`                    BIGINT          NOT NULL COMMENT '雪花ID',
    `sync_id`               BIGINT          NOT NULL COMMENT '同步批次ID',
    `currency_code`         VARCHAR(3)      NOT NULL COMMENT '币种',
    `source_rate`           DECIMAL(30,15)  DEFAULT NULL COMMENT '原始汇率',
    `normalized_rate`       DECIMAL(20,10)  DEFAULT NULL COMMENT '标准汇率',
    `effective_date`        DATE            DEFAULT NULL COMMENT '生效日期',
    `result_status`         VARCHAR(20)     NOT NULL COMMENT 'SUCCESS/FAILED/SKIPPED',
    `exchange_rate_id`      BIGINT          DEFAULT NULL COMMENT '汇率档案ID',
    `error_message`         VARCHAR(1000)   DEFAULT NULL COMMENT '失败原因',
    `create_time`           DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    KEY `idx_detail_sync` (`sync_id`),
    KEY `idx_detail_currency` (`currency_code`, `effective_date`),
    KEY `idx_detail_status` (`result_status`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='汇率同步明细';

-- =====================================================
-- 初始化：17 种常用贸易币种（CNY 为本位币）
-- =====================================================
INSERT INTO `md_currency`
(`id`, `currency_code`, `currency_name`, `currency_name_cn`, `numeric_code`, `minor_unit`, `currency_symbol`, `is_base_currency`, `status`, `sort_order`)
SELECT 100001, 'CNY', 'Chinese Yuan', '人民币', '156', 2, '¥', 1, 1, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `md_currency` WHERE `currency_code` = 'CNY');
INSERT INTO `md_currency`
(`id`, `currency_code`, `currency_name`, `currency_name_cn`, `numeric_code`, `minor_unit`, `currency_symbol`, `is_base_currency`, `status`, `sort_order`)
SELECT 100002, 'USD', 'US Dollar', '美元', '840', 2, '$', 0, 1, 2 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `md_currency` WHERE `currency_code` = 'USD');
INSERT INTO `md_currency`
(`id`, `currency_code`, `currency_name`, `currency_name_cn`, `numeric_code`, `minor_unit`, `currency_symbol`, `is_base_currency`, `status`, `sort_order`)
SELECT 100003, 'EUR', 'Euro', '欧元', '978', 2, '€', 0, 1, 3 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `md_currency` WHERE `currency_code` = 'EUR');
INSERT INTO `md_currency`
(`id`, `currency_code`, `currency_name`, `currency_name_cn`, `numeric_code`, `minor_unit`, `currency_symbol`, `is_base_currency`, `status`, `sort_order`)
SELECT 100004, 'JPY', 'Japanese Yen', '日元', '392', 0, '¥', 0, 1, 4 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `md_currency` WHERE `currency_code` = 'JPY');
INSERT INTO `md_currency`
(`id`, `currency_code`, `currency_name`, `currency_name_cn`, `numeric_code`, `minor_unit`, `currency_symbol`, `is_base_currency`, `status`, `sort_order`)
SELECT 100005, 'HKD', 'Hong Kong Dollar', '港币', '344', 2, 'HK$', 0, 1, 5 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `md_currency` WHERE `currency_code` = 'HKD');
INSERT INTO `md_currency`
(`id`, `currency_code`, `currency_name`, `currency_name_cn`, `numeric_code`, `minor_unit`, `currency_symbol`, `is_base_currency`, `status`, `sort_order`)
SELECT 100006, 'SGD', 'Singapore Dollar', '新加坡元', '702', 2, 'S$', 0, 1, 6 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `md_currency` WHERE `currency_code` = 'SGD');
INSERT INTO `md_currency`
(`id`, `currency_code`, `currency_name`, `currency_name_cn`, `numeric_code`, `minor_unit`, `currency_symbol`, `is_base_currency`, `status`, `sort_order`)
SELECT 100007, 'GBP', 'Pound Sterling', '英镑', '826', 2, '£', 0, 1, 7 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `md_currency` WHERE `currency_code` = 'GBP');
INSERT INTO `md_currency`
(`id`, `currency_code`, `currency_name`, `currency_name_cn`, `numeric_code`, `minor_unit`, `currency_symbol`, `is_base_currency`, `status`, `sort_order`)
SELECT 100008, 'AUD', 'Australian Dollar', '澳元', '036', 2, 'A$', 0, 1, 8 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `md_currency` WHERE `currency_code` = 'AUD');
INSERT INTO `md_currency`
(`id`, `currency_code`, `currency_name`, `currency_name_cn`, `numeric_code`, `minor_unit`, `currency_symbol`, `is_base_currency`, `status`, `sort_order`)
SELECT 100009, 'CAD', 'Canadian Dollar', '加元', '124', 2, 'C$', 0, 1, 9 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `md_currency` WHERE `currency_code` = 'CAD');
INSERT INTO `md_currency`
(`id`, `currency_code`, `currency_name`, `currency_name_cn`, `numeric_code`, `minor_unit`, `currency_symbol`, `is_base_currency`, `status`, `sort_order`)
SELECT 100010, 'CHF', 'Swiss Franc', '瑞士法郎', '756', 2, 'CHF', 0, 1, 10 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `md_currency` WHERE `currency_code` = 'CHF');
INSERT INTO `md_currency`
(`id`, `currency_code`, `currency_name`, `currency_name_cn`, `numeric_code`, `minor_unit`, `currency_symbol`, `is_base_currency`, `status`, `sort_order`)
SELECT 100011, 'KRW', 'South Korean Won', '韩元', '410', 0, '₩', 0, 1, 11 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `md_currency` WHERE `currency_code` = 'KRW');
INSERT INTO `md_currency`
(`id`, `currency_code`, `currency_name`, `currency_name_cn`, `numeric_code`, `minor_unit`, `currency_symbol`, `is_base_currency`, `status`, `sort_order`)
SELECT 100012, 'THB', 'Thai Baht', '泰铢', '764', 2, '฿', 0, 1, 12 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `md_currency` WHERE `currency_code` = 'THB');
INSERT INTO `md_currency`
(`id`, `currency_code`, `currency_name`, `currency_name_cn`, `numeric_code`, `minor_unit`, `currency_symbol`, `is_base_currency`, `status`, `sort_order`)
SELECT 100013, 'MYR', 'Malaysian Ringgit', '马来西亚林吉特', '458', 2, 'RM', 0, 1, 13 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `md_currency` WHERE `currency_code` = 'MYR');
INSERT INTO `md_currency`
(`id`, `currency_code`, `currency_name`, `currency_name_cn`, `numeric_code`, `minor_unit`, `currency_symbol`, `is_base_currency`, `status`, `sort_order`)
SELECT 100014, 'IDR', 'Indonesian Rupiah', '印尼盾', '360', 2, 'Rp', 0, 1, 14 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `md_currency` WHERE `currency_code` = 'IDR');
INSERT INTO `md_currency`
(`id`, `currency_code`, `currency_name`, `currency_name_cn`, `numeric_code`, `minor_unit`, `currency_symbol`, `is_base_currency`, `status`, `sort_order`)
SELECT 100015, 'VND', 'Vietnamese Dong', '越南盾', '704', 0, '₫', 0, 1, 15 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `md_currency` WHERE `currency_code` = 'VND');
INSERT INTO `md_currency`
(`id`, `currency_code`, `currency_name`, `currency_name_cn`, `numeric_code`, `minor_unit`, `currency_symbol`, `is_base_currency`, `status`, `sort_order`)
SELECT 100016, 'PHP', 'Philippine Peso', '菲律宾比索', '608', 2, '₱', 0, 1, 16 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `md_currency` WHERE `currency_code` = 'PHP');
INSERT INTO `md_currency`
(`id`, `currency_code`, `currency_name`, `currency_name_cn`, `numeric_code`, `minor_unit`, `currency_symbol`, `is_base_currency`, `status`, `sort_order`)
SELECT 100017, 'TWD', 'New Taiwan Dollar', '新台币', '901', 2, 'NT$', 0, 1, 17 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `md_currency` WHERE `currency_code` = 'TWD');

-- =====================================================
-- 初始化：汇率数据源（Frankfurter 公开汇率，ECB 数据，无需密钥）
-- 注意：官方旧域名 api.frankfurter.app 已 301 迁移至 api.frankfurter.dev/v1，
-- 此处直接使用新域名；旧 URL 由 Provider 的重定向跟随兜底。
-- =====================================================
INSERT INTO `md_exchange_rate_provider`
(`id`, `provider_code`, `provider_name`, `api_base_url`, `api_path`, `api_base_currency`,
 `auth_type`, `credential_ref`, `request_config`, `response_config`, `priority`, `timeout_seconds`, `enabled`)
SELECT 100101, 'FRANKFURTER', 'Frankfurter 公开汇率(ECB)', 'https://api.frankfurter.dev', '/v1/latest', 'USD',
       'NONE', NULL,
       '{"fromParam":"from","toParam":"to","amountParam":"amount"}',
       '{"baseField":"base","dateField":"date","ratesField":"rates"}',
       100, 10, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `md_exchange_rate_provider` WHERE `provider_code` = 'FRANKFURTER');

-- =====================================================
-- 字典：汇率类型 erp_exchange_rate_type
-- =====================================================
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `remark`)
SELECT 2127564569875197020, '汇率类型', 'erp_exchange_rate_type', '0', 'admin', NOW(), '汇率类型：DAILY/PERIOD_END/MONTH_AVG'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_exchange_rate_type');

INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `remark`)
SELECT 2127564569875197162, 1, '每日交易汇率', 'DAILY', 'erp_exchange_rate_type', '', 'primary', 'Y', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_exchange_rate_type' AND `dict_value` = 'DAILY');

INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `remark`)
SELECT 2127564569875197163, 2, '月末汇率', 'PERIOD_END', 'erp_exchange_rate_type', '', 'warning', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_exchange_rate_type' AND `dict_value` = 'PERIOD_END');

INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `remark`)
SELECT 2127564569875197164, 3, '月平均汇率', 'MONTH_AVG', 'erp_exchange_rate_type', '', 'info', 'N', '0', 'admin', NOW(), NULL
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_exchange_rate_type' AND `dict_value` = 'MONTH_AVG');
