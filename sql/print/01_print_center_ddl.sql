-- =====================================================
-- ERP 打印中心 V1.0 —— 表结构 + 编码规则初始化
-- Database: MySQL 8.0 / InnoDB / utf8mb4 / 雪花ID
-- 幂等：可重复执行（CREATE TABLE IF NOT EXISTS / NOT EXISTS 守卫）
-- =====================================================

-- 1. 打印模板（受控文件：草稿(0) → 已批准(1) → 已作废(2)，同一编码保留版本链）
CREATE TABLE IF NOT EXISTS `print_template`
(
    `id`              BIGINT        NOT NULL COMMENT '雪花ID',
    `template_code`   VARCHAR(64)   NOT NULL COMMENT '模板编码',
    `template_name`   VARCHAR(200)  NOT NULL COMMENT '模板名称',
    `biz_type`        VARCHAR(64)   NOT NULL COMMENT '业务类型（PURCHASE_ORDER/PRODUCTION_WO/SHIPMENT_NOTE/LABEL...）',
    `template_type`   CHAR(1)       NOT NULL DEFAULT 'H' COMMENT '模板类型：H=XHTML，D=DOCX',
    `paper_size`      VARCHAR(64)   DEFAULT NULL COMMENT '纸张规格描述，如 A4 纵向 / 54x74 标签纸',
    `width_mm`        DECIMAL(10, 2) DEFAULT NULL COMMENT '宽度(mm)',
    `height_mm`       DECIMAL(10, 2) DEFAULT NULL COMMENT '高度(mm)',
    `html_content`    LONGTEXT      DEFAULT NULL COMMENT '渲染用 XHTML 片段',
    `design_json`     LONGTEXT      DEFAULT NULL COMMENT '设计器画布快照(JSON，仅供二次编辑)',
    `version`         INT           NOT NULL DEFAULT 1 COMMENT '版本号（同编码自增）',
    `source_id`       BIGINT        DEFAULT NULL COMMENT '来源模板ID（升版指向被替代版本）',
    `stat`            CHAR(1)       NOT NULL DEFAULT '0' COMMENT '状态：0草稿 1已批准 2已作废',
    `effective_date`  DATE          DEFAULT NULL COMMENT '生效日期',
    `approved_by`     BIGINT        DEFAULT NULL COMMENT '批准人',
    `approve_time`    DATETIME      DEFAULT NULL COMMENT '批准时间',
    `del_flag`        TINYINT       NOT NULL DEFAULT 0 COMMENT '删除标志：0有效 2已删',
    `remark`          VARCHAR(500)  DEFAULT NULL COMMENT '备注',
    `create_by`       VARCHAR(64)   DEFAULT NULL COMMENT '创建人',
    `create_time`     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_by`       VARCHAR(64)   DEFAULT NULL COMMENT '修改人',
    `update_time`     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_print_template_code` (`template_code`, `version`),
    KEY `idx_print_template_biz` (`biz_type`, `stat`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='打印模板（受控文件版本链）';

-- 2. 打印机注册
CREATE TABLE IF NOT EXISTS `print_printer`
(
    `id`              BIGINT        NOT NULL COMMENT '雪花ID',
    `printer_code`    VARCHAR(64)   NOT NULL COMMENT '打印机编码',
    `printer_name`    VARCHAR(200)  NOT NULL COMMENT '打印机名称',
    `connection_type` VARCHAR(20)   NOT NULL DEFAULT 'LOCAL' COMMENT '连接类型：LOCAL本机/SHARE共享/NETWORK网络',
    `agent_code`      VARCHAR(64)   DEFAULT NULL COMMENT '所属打印代理编码',
    `printer_addr`    VARCHAR(255)  DEFAULT NULL COMMENT '打印机地址（本机打印机名/共享路径/IP:PORT）',
    `location`        VARCHAR(200)  DEFAULT NULL COMMENT '安装位置',
    `is_default`      CHAR(1)       NOT NULL DEFAULT '0' COMMENT '是否默认：0否 1是',
    `status`          CHAR(1)       NOT NULL DEFAULT '0' COMMENT '状态：0启用 1停用',
    `last_heartbeat`  DATETIME      DEFAULT NULL COMMENT '最近心跳时间',
    `del_flag`        TINYINT       NOT NULL DEFAULT 0 COMMENT '删除标志：0有效 2已删',
    `remark`          VARCHAR(500)  DEFAULT NULL COMMENT '备注',
    `create_by`       VARCHAR(64)   DEFAULT NULL COMMENT '创建人',
    `create_time`     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_by`       VARCHAR(64)   DEFAULT NULL COMMENT '修改人',
    `update_time`     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_print_printer_code` (`printer_code`),
    KEY `idx_print_printer_status` (`status`, `is_default`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='打印机注册';

-- 3. 打印任务
CREATE TABLE IF NOT EXISTS `print_job`
(
    `id`               BIGINT        NOT NULL COMMENT '雪花ID',
    `job_no`           VARCHAR(64)   NOT NULL COMMENT '打印任务号（编码中心 PRINT_JOB）',
    `template_id`      BIGINT        NOT NULL COMMENT '使用的模板ID',
    `template_code`    VARCHAR(64)   NOT NULL COMMENT '模板编码（快照）',
    `template_version` INT           NOT NULL COMMENT '模板版本（快照，按此版本复现）',
    `biz_type`         VARCHAR(64)   DEFAULT NULL COMMENT '业务类型',
    `biz_id`           BIGINT        DEFAULT NULL COMMENT '业务单据ID',
    `biz_no`           VARCHAR(100)  DEFAULT NULL COMMENT '业务单号',
    `params_json`      LONGTEXT      DEFAULT NULL COMMENT '渲染参数快照(JSON)',
    `copies`           INT           NOT NULL DEFAULT 1 COMMENT '打印份数',
    `printer_code`     VARCHAR(64)   DEFAULT NULL COMMENT '目标打印机编码',
    `agent_code`       VARCHAR(64)   DEFAULT NULL COMMENT '执行打印的代理编码',
    `status`           CHAR(1)       NOT NULL DEFAULT '0' COMMENT '状态：0待打印 1已发送 2成功 3失败 4已取消',
    `error_msg`        VARCHAR(500)  DEFAULT NULL COMMENT '失败信息',
    `print_by`         BIGINT        DEFAULT NULL COMMENT '发起人',
    `print_time`       DATETIME      DEFAULT NULL COMMENT '打印完成时间',
    `reprint_flag`     CHAR(1)       NOT NULL DEFAULT '0' COMMENT '是否重打：0否 1是',
    `origin_job_id`    BIGINT        DEFAULT NULL COMMENT '原任务ID（重打回指）',
    `pdf_path`         VARCHAR(500)  DEFAULT NULL COMMENT '归档PDF路径',
    `pdf_sha256`       CHAR(64)      DEFAULT NULL COMMENT '归档PDF SHA-256',
    `del_flag`         TINYINT       NOT NULL DEFAULT 0 COMMENT '删除标志：0有效 2已删',
    `remark`           VARCHAR(500)  DEFAULT NULL COMMENT '备注',
    `create_by`        VARCHAR(64)   DEFAULT NULL COMMENT '创建人',
    `create_time`      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_by`        VARCHAR(64)   DEFAULT NULL COMMENT '修改人',
    `update_time`      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_print_job_no` (`job_no`),
    KEY `idx_print_job_status` (`status`, `create_time`),
    KEY `idx_print_job_biz` (`biz_type`, `biz_id`),
    KEY `idx_print_job_template` (`template_code`, `template_version`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='打印任务';

-- 4. 编码规则：打印任务号（发号走 IBusinessCodeService.generate('PRINT_JOB')）
-- 固定 id 取独立号段：1000000000000000027 已被 ASSET_INFO 占用，复用会让守卫静默跳过
INSERT INTO `sys_code_rule` (`id`, `rule_code`, `rule_name`, `prefix`, `date_format`, `sequence_length`, `reset_type`, `status`, `create_time`, `update_time`)
SELECT 9100000000000000001, 'PRINT_JOB', '打印任务', 'PJ', 'yyyyMMdd', 4, 'DAY', '0', NOW(), NOW()
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_code_rule` WHERE `rule_code` = 'PRINT_JOB')
  AND NOT EXISTS (SELECT 1 FROM `sys_code_rule` WHERE `id` = 9100000000000000001);
