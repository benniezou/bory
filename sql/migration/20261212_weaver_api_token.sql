-- 20261212_weaver_api_token.sql
-- 3.1 审查整改（DB-3.1-001 / E302）：weaver_api_token 在 aerps 缺失，
-- bory-dataproc 的 WeaverApiToken 实体（继承 WeaverBaseEntity）已在代码与菜单中上线。
-- 结构来源：borys.weaver_api_token（存量库同构表）逐列核对 WeaverApiToken/WeaverBaseEntity 字段，
-- 差异处理：gmt_create/gmt_modified 更名为 create_time/update_time，以匹配 WeaverBaseEntity 的显式列映射。
-- 执行前必须：1) DDL 评审（runbooks/ddl-review-checklist.md）；2) 隔离实例语法验证；
-- 3) 经审批后执行；4) register-migration.sh 登记账本。
-- 注意：本表沿用 weaver 域既定口径（is_deleted tinyint 0/1、del_flag char(1) 冻结规范例外需架构确认）。

CREATE TABLE IF NOT EXISTS `weaver_api_token` (
  `id` bigint NOT NULL COMMENT '主键（雪花ID，JSON 以字符串输出）',
  `company_id` bigint NOT NULL DEFAULT '0' COMMENT '公司ID：法人主体维度，用于跨厂数据隔离与汇总',
  `factory_id` bigint NOT NULL DEFAULT '0' COMMENT '工厂ID：业务数据的归属维度',
  `plant_code` varchar(16) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '工厂编码：对外报表与对账用的编码快照，不参与关联',
  `code` varchar(140) COLLATE utf8mb4_general_ci NOT NULL COMMENT '租户唯一标识：由 corp_code:app_key 服务端派生拼合，不可手改；活行唯一键参与列',
  `name` varchar(64) COLLATE utf8mb4_general_ci NOT NULL COMMENT '企业名称',
  `corp_code` varchar(64) COLLATE utf8mb4_general_ci NOT NULL COMMENT '企业唯一标识：泛微OA侧企业标识快照，不关联本系统任何表',
  `corp_url` varchar(200) COLLATE utf8mb4_general_ci NOT NULL COMMENT '企业OA地址：带端口的完整host',
  `app_key` varchar(64) COLLATE utf8mb4_general_ci NOT NULL COMMENT '应用标识：泛微OA侧应用标识快照',
  `app_secret` varbinary(512) DEFAULT NULL COMMENT 'AppSecret：字典口径「本片直通，TokenCrypto留口」，本轮原样登记，不做加密存储改造',
  `access_token` varbinary(1024) DEFAULT NULL COMMENT 'accessToken：字典口径直通，本轮只做登记与展示，不做刷新',
  `refresh_token` varchar(300) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT 'refreshToken：源实现即明文，口径不变',
  `grant_type` varchar(20) COLLATE utf8mb4_general_ci NOT NULL COMMENT '授权类型，字典 WEAVER_GRANT_TYPE（取值清单字典未给，本轮按自由文本登记）',
  `expires_time` datetime(3) DEFAULT NULL COMMENT '绝对过期时间',
  `refresh_threshold` datetime(3) DEFAULT NULL COMMENT '建议刷新阈值：本轮不做刷新逻辑，仅登记与展示',
  `last_refresh_at` datetime(3) DEFAULT NULL COMMENT '最近成功刷新时间',
  `refresh_count` int NOT NULL DEFAULT '0' COMMENT '累计刷新次数（字典给 int unsigned 先例，本轮按硬约束建 INT）',
  `error_msg` varchar(500) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '最近一次失败原因',
  `status` char(1) COLLATE utf8mb4_general_ci NOT NULL DEFAULT '0' COMMENT '状态：0有效 1禁用 2异常（源 1/0/-1 映射），字典 WEAVER_TOKEN_STATUS',
  `remark` varchar(500) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '备注',
  `create_by` bigint DEFAULT NULL COMMENT '创建人ID',
  `create_name` varchar(64) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '创建人姓名（快照）',
  `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_by` bigint DEFAULT NULL COMMENT '更新人ID',
  `update_name` varchar(64) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '更新人姓名（快照）',
  `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `is_deleted` tinyint NOT NULL DEFAULT '0' COMMENT '软删除：0=有效，1=已删除',
  `active_flag` tinyint GENERATED ALWAYS AS (if((`is_deleted` = 0),1,NULL)) STORED COMMENT '活行标记，仅供活行唯一约束使用',
  `version` int NOT NULL DEFAULT '0' COMMENT '乐观锁版本号',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_weaver_api_token_code` (`code`,`active_flag`),
  KEY `idx_weaver_api_token_corp` (`corp_code`),
  KEY `idx_weaver_api_token_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='泛微接口令牌登记';
