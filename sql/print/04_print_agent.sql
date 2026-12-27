-- =====================================================
-- Q111 / BORY-12-0325 —— 打印代理注册（一机一令，可吊销）
-- Database: aerps / MySQL 8.0 / InnoDB / utf8mb4 / 雪花ID
-- 背景：/print/agent/** 原以 application.yml 单一 agent-token 常量比对放行，
--       agentCode 由请求方自报且不与令牌绑定。本表落地"注册发号 + 摘要存储 +
--       吊销状态位 + agentCode-令牌绑定"，令牌明文不落配置文件与库内。
-- 幂等：CREATE TABLE IF NOT EXISTS / NOT EXISTS 守卫，可重复执行。
-- 执行前必须：1) DDL 评审（runbooks/ddl-review-checklist.md）；2) 备份：
--   mysqldump --single-transaction aerps print_agent（首跑无表可跳过）；
-- 3) 经审批后执行；4) register-migration.sh 登记账本。
-- 回滚：通道行为由 bory.print.agent-enabled（代码内显式开关，默认 false）控制，
--   回滚应用配置即可关闭通道；表可保留（无外键、无其他模块引用），
--   如需彻底回滚：DROP TABLE IF EXISTS `print_agent`;
--   菜单回滚：DELETE FROM sys_menu WHERE perms LIKE 'print:agent:%';
-- =====================================================

-- 1. 打印代理注册表
CREATE TABLE IF NOT EXISTS `print_agent`
(
    `id`               BIGINT       NOT NULL COMMENT '雪花ID',
    `agent_code`       VARCHAR(64)  NOT NULL COMMENT '代理编码（与 print_printer.agent_code 对应，注册后不可改）',
    `agent_name`       VARCHAR(200) NOT NULL COMMENT '代理名称（车间机位描述）',
    `token_hash`       CHAR(64)     NOT NULL COMMENT '当前令牌 SHA-256 摘要（hex）；明文只在注册/重置响应一次性下发',
    `token_issue_time` DATETIME     NOT NULL COMMENT '当前令牌签发时间',
    `status`           CHAR(1)      NOT NULL DEFAULT '0' COMMENT '状态：0正常 1已吊销（吊销后通道请求 403）',
    `last_active_time` DATETIME     DEFAULT NULL COMMENT '最近一次代理鉴权通过时间',
    `del_flag`         TINYINT      NOT NULL DEFAULT 0 COMMENT '删除标志：0有效 2已删',
    `remark`           VARCHAR(500) DEFAULT NULL COMMENT '备注',
    `create_by`        VARCHAR(64)  DEFAULT NULL COMMENT '创建人',
    `create_time`      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_by`        VARCHAR(64)  DEFAULT NULL COMMENT '修改人',
    `update_time`      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_print_agent_code` (`agent_code`),
    KEY `idx_print_agent_status` (`status`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='打印代理注册（一机一令，可吊销）';

-- 2. 菜单：打印代理（挂一级目录「打印中心」下，幂等口径同 02_print_center_menu.sql）
SET @print_dir_id = (SELECT `menu_id` FROM `sys_menu` WHERE `parent_id` = 0 AND `path` = 'print' LIMIT 1);

INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT '打印代理', @print_dir_id, 4, 'agent', 'print/agent/index', NULL, 'PrintAgent', 1, 0, 'C', '0', '0', 'print:agent:list', 'server', 'admin', NOW()
FROM DUAL WHERE @print_dir_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `parent_id` = @print_dir_id AND `path` = 'agent');

SET @agent_menu_id = (SELECT `menu_id` FROM `sys_menu` WHERE `parent_id` = @print_dir_id AND `path` = 'agent' LIMIT 1);

-- 3. 按钮权限
INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT '代理查询', @agent_menu_id, 1, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'print:agent:query', '#', 'admin', NOW()
FROM DUAL WHERE @agent_menu_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `parent_id` = @agent_menu_id AND `perms` = 'print:agent:query');

INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT '代理注册', @agent_menu_id, 2, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'print:agent:add', '#', 'admin', NOW()
FROM DUAL WHERE @agent_menu_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `parent_id` = @agent_menu_id AND `perms` = 'print:agent:add');

INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT '代理编辑', @agent_menu_id, 3, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'print:agent:edit', '#', 'admin', NOW()
FROM DUAL WHERE @agent_menu_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `parent_id` = @agent_menu_id AND `perms` = 'print:agent:edit');

INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT '令牌重置/吊销', @agent_menu_id, 4, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'print:agent:reset', '#', 'admin', NOW()
FROM DUAL WHERE @agent_menu_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `parent_id` = @agent_menu_id AND `perms` = 'print:agent:reset');

INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT '代理删除', @agent_menu_id, 5, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'print:agent:remove', '#', 'admin', NOW()
FROM DUAL WHERE @agent_menu_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `parent_id` = @agent_menu_id AND `perms` = 'print:agent:remove');
