-- 01_sop_v1_ddl.sql（sql/sop，SOP-01 首批建表脚本，配合 02_sop_v1_seed.sql）
-- SOP-01 / BORY-SOP-001：SOP 标准中心（bory-sop）14 张 sop_ 表 DDL。
-- 执行库：aerps（主库 mysql 容器，127.0.0.1:3306，MySQL 9.7.4）。
--
-- 原因：《SOP 标准中心 + MES ESOP 可实施结构规格 V1.0》§3.1 字段级规格落地；
--   本批是 SOP 域第一组建表脚本入 VCS。结构一律按 AUDIT-01 / PM-68G / 索引.md 冻结基线：
--   sop_ 前缀、单有效版本指针、七态版本机、内容寻址快照、DMS 文件本体（索引基线 2/4/6）。
-- 惯例（规格 §1，PM-68B 修正后采用值）：
--   主键雪花 BIGINT（应用层 ASSIGN_ID，不用 AUTO_INCREMENT）；
--   审计 6 列 + remark：create_by/create_time/update_by/update_time/is_deleted/version，
--   时间一律 DATETIME(3)、禁止 DEFAULT CURRENT_TIMESTAMP(3)（应用层统一时区显式写入）；
--   快照禁 JSON 列 → LONGTEXT + snapshot_hash CHAR(64) + snapshot_schema_version；
--   sop_ 域不另加 del_flag，停用/废止一律 status 表达；
--   跨域引用（分类/DMS file/QMS/员工/工位）不建 FK，域内父行永不删除的关系建 FK RESTRICT；
--   三条不变量 I1/I3 用生成列+唯一索引落库（规格 §4.3），生成列不含 NOW()（确定性）；
--   单公司结构不新增 company_id（AUDIT-01 T-01）。
-- 幂等：全部 CREATE TABLE IF NOT EXISTS，重复执行空操作。
-- 回滚：DROP TABLE IF EXISTS <14 张 sop_ 表>（按下方 CREATE 逆序）。
-- 执行后：deploy/scripts/register-migration.sh sql/sop/01_sop_v1_ddl.sql "SOP-01 sop 表 DDL 入库"。
-- 执行前核验（规格 §14/§12 D8，本脚本不连库）：MySQL 9.7.4 临时库实跑 +
--   并发发布/区间重叠/驳回重提/未来生效/暂停恢复/重复发布 6 条事务用例。
--
-- @author bory @date 2026-12-27

SET NAMES utf8mb4;

-- ---------------- sop_category ----------------
CREATE TABLE IF NOT EXISTS `sop_category` (
  `id` bigint NOT NULL COMMENT '主键（雪花ID）',
  `category_code` varchar(64) NOT NULL COMMENT '分类编码，uk',
  `category_name` varchar(128) NOT NULL COMMENT '分类名称（同父同名应用层防护）',
  `parent_id` bigint DEFAULT NULL COMMENT '父分类ID；顶级为空；自引用不建FK（归档常态）',
  `tree_path` varchar(512) NOT NULL DEFAULT '/' COMMENT '物化路径 /1/5/9/，子树查询 LIKE 前缀',
  `sort_no` int NOT NULL DEFAULT 0 COMMENT '同级排序',
  `status` varchar(16) NOT NULL DEFAULT 'ENABLED' COMMENT '状态：ENABLED/DISABLED（字典 sop_category_status）',
  `create_by` varchar(64) DEFAULT NULL COMMENT '创建者',
  `create_time` datetime(3) DEFAULT NULL COMMENT '创建时间（应用层显式写入，禁库默认值）',
  `update_by` varchar(64) DEFAULT NULL COMMENT '更新者',
  `update_time` datetime(3) DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `is_deleted` tinyint NOT NULL DEFAULT 0 COMMENT '删除标志(0存在 2删除) @TableLogic',
  `version` int NOT NULL DEFAULT 0 COMMENT '乐观锁版本号 @Version',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_sop_category_code` (`category_code`),
  KEY `idx_sop_category_parent` (`parent_id`),
  KEY `idx_sop_category_tree_path` (`tree_path`(191))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='SOP分类目录表（层级建议<=4：技术→设计/工艺→冲压/焊接）';

-- ---------------- sop_master ----------------
CREATE TABLE IF NOT EXISTS `sop_master` (
  `id` bigint NOT NULL COMMENT '主键（雪花ID）',
  `sop_code` varchar(64) NOT NULL COMMENT 'SOP编号，编码中心 SOP_MASTER 生成，创建后不可改',
  `sop_name` varchar(200) NOT NULL COMMENT 'SOP名称',
  `category_id` bigint NOT NULL COMMENT '分类ID；跨表不建FK，应用校验存在且ENABLED',
  `owner_dept_id` bigint DEFAULT NULL COMMENT '归属部门ID',
  `owner_user_id` bigint NOT NULL COMMENT '责任人用户ID',
  `risk_level` varchar(16) NOT NULL DEFAULT 'NORMAL' COMMENT '风险等级：HIGH/MEDIUM/LOW/NORMAL（审核策略解析输入，字典 sop_risk_level）',
  `safety_flag` tinyint NOT NULL DEFAULT 0 COMMENT '安全类指导：现场常驻高亮强制展示（首期OBSERVE）',
  `key_process_flag` tinyint NOT NULL DEFAULT 0 COMMENT '关键工序标记',
  `status` varchar(16) NOT NULL DEFAULT 'ACTIVE' COMMENT '主档状态：ACTIVE/DISABLED/ARCHIVED；只表达文件停用，与版本状态不得互推（X10）',
  `current_effective_version_id` bigint DEFAULT NULL COMMENT '当前有效版本唯一指针（latest指针已裁撤）；展示口径，权威以 sop_version 状态+区间为准',
  `create_by` varchar(64) DEFAULT NULL COMMENT '创建者',
  `create_time` datetime(3) DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT NULL COMMENT '更新者',
  `update_time` datetime(3) DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `is_deleted` tinyint NOT NULL DEFAULT 0 COMMENT '删除标志(0存在 2删除) @TableLogic',
  `version` int NOT NULL DEFAULT 0 COMMENT '乐观锁版本号 @Version',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_sop_master_code` (`sop_code`),
  KEY `idx_sop_master_category` (`category_id`),
  KEY `idx_sop_master_owner` (`owner_user_id`),
  KEY `idx_sop_master_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='SOP主档表（发布/规则生效变更以本行 SELECT...FOR UPDATE 串行化锚点）';

-- ---------------- sop_version ----------------
CREATE TABLE IF NOT EXISTS `sop_version` (
  `id` bigint NOT NULL COMMENT '主键（雪花ID）',
  `sop_id` bigint NOT NULL COMMENT '主档ID，FK→sop_master(id) RESTRICT（域内父行永不删；不建组合FK防1822）',
  `version_seq` int NOT NULL COMMENT '同sop内递增序号，uk(sop_id,version_seq)',
  `version_no` varchar(32) NOT NULL COMMENT '人读编号（V1.0/V2.0），编码中心 SOP_VERSION',
  `version_status` varchar(16) NOT NULL DEFAULT 'DRAFT' COMMENT '版本状态（七态基线）：DRAFT/REVIEWING/SCHEDULED/EFFECTIVE/SUSPENDED/SUPERSEDED/RETIRED；驳回/审核通过是审核结论不是状态（X01）',
  `effective_time` datetime(3) DEFAULT NULL COMMENT '生效时刻（含）；提交审核前必填',
  `expire_time` datetime(3) DEFAULT NULL COMMENT '失效时刻（不含，左闭右开）；空=无预设结束',
  `source_version_id` bigint DEFAULT NULL COMMENT '正常修订的来源版本',
  `rollback_from_version_id` bigint DEFAULT NULL COMMENT '回退内容依据的历史版本；与source拆分不混用，仅溯源不参与匹配',
  `superseded_by_version_id` bigint DEFAULT NULL COMMENT '被哪个新版本顶替',
  `change_reason` varchar(500) DEFAULT NULL COMMENT '变更原因；发布前必填',
  `submitted_by` bigint DEFAULT NULL COMMENT '提交审核人（进入REVIEWING时写）',
  `submitted_time` datetime(3) DEFAULT NULL COMMENT '提交审核时间',
  `approved_time` datetime(3) DEFAULT NULL COMMENT '末轮审核通过时间',
  `published_time` datetime(3) DEFAULT NULL COMMENT '发布事务提交时间',
  `suspended_by` bigint DEFAULT NULL COMMENT '暂停操作人',
  `suspended_time` datetime(3) DEFAULT NULL COMMENT '暂停时间',
  `suspend_reason` varchar(500) DEFAULT NULL COMMENT '暂停原因（必填）；内容错误类暂停禁止恢复须新版本（G07双情形）',
  `snapshot_id` bigint DEFAULT NULL COMMENT '内容寻址快照→sop_content_snapshot(id)；引用非内联（G2-2）',
  `content_hash` char(64) DEFAULT NULL COMMENT 'canonical内容哈希（发布时点断言）',
  `snapshot_schema_version` varchar(32) DEFAULT NULL COMMENT '快照结构版本（content_snapshot_schema 同义列已裁撤，定稿保留本列）',
  `snapshot_hash` char(64) DEFAULT NULL COMMENT '行内轻量快照摘要哈希（四段：基础/内容/资料/适用）',
  `snapshot_time` datetime(3) DEFAULT NULL COMMENT '快照生成时间',
  `active_effective_sop_id` bigint GENERATED ALWAYS AS (IF(`version_status` = 'EFFECTIVE', `sop_id`, NULL)) STORED COMMENT '不变量I1生成列：一码至多一个EFFECTIVE（确定性，不含时间；时间判定由T2翻状态兑现）',
  `create_by` varchar(64) DEFAULT NULL COMMENT '创建者',
  `create_time` datetime(3) DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT NULL COMMENT '更新者',
  `update_time` datetime(3) DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `is_deleted` tinyint NOT NULL DEFAULT 0 COMMENT '删除标志(0存在 2删除) @TableLogic',
  `version` int NOT NULL DEFAULT 0 COMMENT '乐观锁版本号 @Version（布尔 version_lock 已裁撤）',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_sop_version_seq` (`sop_id`,`version_seq`),
  UNIQUE KEY `uk_sop_version_active_effective` (`active_effective_sop_id`),
  KEY `idx_sop_version_interval` (`sop_id`,`version_status`,`effective_time`,`expire_time`),
  CONSTRAINT `fk_sop_version_master` FOREIGN KEY (`sop_id`) REFERENCES `sop_master` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `chk_sop_version_status` CHECK (`version_status` IN ('DRAFT','REVIEWING','SCHEDULED','EFFECTIVE','SUSPENDED','SUPERSEDED','RETIRED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='SOP版本表（七态状态机；I2区间不相交由应用层求交+主档行锁保证）';

-- ---------------- sop_step ----------------
CREATE TABLE IF NOT EXISTS `sop_step` (
  `id` bigint NOT NULL COMMENT '主键（雪花ID）',
  `version_id` bigint NOT NULL COMMENT '版本ID，FK→sop_version(id) RESTRICT；不冗余sop_id（S2）',
  `step_group` varchar(64) DEFAULT NULL COMMENT '工步分组，现场分页',
  `step_no` int NOT NULL COMMENT '组内顺序，uk(version_id,step_no)；发布后顺序入canonical快照',
  `step_title` varchar(200) NOT NULL COMMENT '步骤名称',
  `step_type` varchar(32) NOT NULL DEFAULT 'TEXT' COMMENT '编制侧8值：TEXT/IMAGE/VIDEO/PARAMETER/CHECKLIST/WARNING/CONFIRM/QMS_REFERENCE（FE-05五类交互由step_type+三属性派生，不另建枚举）',
  `content_text` longtext COMMENT '文字说明/操作要求',
  `warning_text` varchar(1000) DEFAULT NULL COMMENT '注意事项/安全警告（WARNING型亦可独立成步）',
  `must_read` tinyint NOT NULL DEFAULT 0 COMMENT '必读（三属性拆分1）',
  `confirm_required` tinyint NOT NULL DEFAULT 0 COMMENT '需员工确认（拆分2）',
  `evidence_required` tinyint NOT NULL DEFAULT 0 COMMENT '需证据（拆分3；证据步骤须完成DMS绑定才算完成）',
  `safety_critical_flag` tinyint NOT NULL DEFAULT 0 COMMENT '安全关键：不得配纯READ、不可跳过、未解除异常阻断CanFinish（G06）',
  `param_code` varchar(64) DEFAULT NULL COMMENT '参数编码（PARAMETER型必填组）',
  `param_name` varchar(128) DEFAULT NULL COMMENT '参数名称',
  `lower_limit` decimal(18,6) DEFAULT NULL COMMENT '参数下限；判定 L<=x<=U 闭区间（与生效区间左闭右开两套语义，FE-G41）',
  `upper_limit` decimal(18,6) DEFAULT NULL COMMENT '参数上限（闭区间判定）',
  `unit` varchar(32) DEFAULT NULL COMMENT '单位（随版本快照存，前端不换算）',
  `precision_scale` int DEFAULT NULL COMMENT '小数精度（录入约束用，判定用原值）',
  `tolerance` varchar(64) DEFAULT NULL COMMENT '允许误差（显式配置不隐含）',
  `qms_plan_id` bigint DEFAULT NULL COMMENT 'QMS_REFERENCE型：只引用检验计划ID，不复制检验项不建单（跨域不建FK）',
  `qms_plan_version` varchar(32) DEFAULT NULL COMMENT '引用时点QMS计划版本',
  `create_by` varchar(64) DEFAULT NULL COMMENT '创建者',
  `create_time` datetime(3) DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT NULL COMMENT '更新者',
  `update_time` datetime(3) DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `is_deleted` tinyint NOT NULL DEFAULT 0 COMMENT '删除标志(0存在 2删除) @TableLogic',
  `version` int NOT NULL DEFAULT 0 COMMENT '乐观锁版本号 @Version',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_sop_step_version_no` (`version_id`,`step_no`),
  KEY `idx_sop_step_type` (`step_type`),
  CONSTRAINT `fk_sop_step_version` FOREIGN KEY (`version_id`) REFERENCES `sop_version` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `chk_sop_step_param_range` CHECK (`step_type` <> 'PARAMETER' OR `lower_limit` IS NULL OR `upper_limit` IS NULL OR `upper_limit` >= `lower_limit`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='SOP步骤表（发布后终态列不可原位改）';

-- ---------------- sop_media ----------------
CREATE TABLE IF NOT EXISTS `sop_media` (
  `id` bigint NOT NULL COMMENT '主键（雪花ID）',
  `version_id` bigint NOT NULL COMMENT '版本ID，FK→sop_version(id) RESTRICT；不冗余sop_id',
  `file_id` bigint NOT NULL COMMENT 'DMS唯一文件本体（跨域不建FK；历史版本引用文件不得物理失效）',
  `file_version_id` bigint DEFAULT NULL COMMENT 'DMS文件版本断言（发布时点）',
  `file_hash` char(64) DEFAULT NULL COMMENT '发布时点文件哈希断言；CHAR(64)与DMS侧对齐',
  `media_kind` varchar(16) NOT NULL COMMENT '媒体类型：IMAGE/VIDEO/PDF（字典 sop_media_kind；图文可独立发布）',
  `media_role` varchar(32) DEFAULT NULL COMMENT '用途角色：封面/步骤图/视频/参考资料（字典 sop_media_role）',
  `sort_no` int NOT NULL DEFAULT 0 COMMENT '显示顺序，uk(version_id,sort_no)；入canonical快照',
  `title` varchar(200) DEFAULT NULL COMMENT '显示名',
  `related_step_id` bigint DEFAULT NULL COMMENT '关联步骤ID（一步可多图/文件；域内引用，应用校验）',
  `uploaded_by` bigint NOT NULL COMMENT '上传人（角色=工程师）',
  `create_by` varchar(64) DEFAULT NULL COMMENT '创建者',
  `create_time` datetime(3) DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT NULL COMMENT '更新者',
  `update_time` datetime(3) DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `is_deleted` tinyint NOT NULL DEFAULT 0 COMMENT '删除标志(0存在 2删除) @TableLogic',
  `version` int NOT NULL DEFAULT 0 COMMENT '乐观锁版本号 @Version',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_sop_media_version_sort` (`version_id`,`sort_no`),
  KEY `idx_sop_media_file` (`file_id`),
  KEY `idx_sop_media_step` (`related_step_id`),
  CONSTRAINT `fk_sop_media_version` FOREIGN KEY (`version_id`) REFERENCES `sop_version` (`id`) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='SOP版本正式资料表（文件本体一律走DMS，不另建存储体系）';

-- ---------------- sop_review ----------------
CREATE TABLE IF NOT EXISTS `sop_review` (
  `id` bigint NOT NULL COMMENT '主键（雪花ID）',
  `version_id` bigint NOT NULL COMMENT '版本ID，FK→sop_version(id) RESTRICT',
  `review_round` int NOT NULL DEFAULT 1 COMMENT '轮次（驳回重提+1，依据snapshot_id留存不丢）',
  `review_stage` varchar(32) NOT NULL COMMENT '阶段，值域由策略stage_code配置（CONTENT/SAFETY/DEPT/QA…），不写死在版本表（G3-1）',
  `review_order` int NOT NULL DEFAULT 1 COMMENT '阶段内顺序',
  `reviewer_id` bigint NOT NULL COMMENT '审核人；≠提交人（同人不同阶段也不行）',
  `reviewer_role` varchar(64) DEFAULT NULL COMMENT '审核时角色快照',
  `review_result` varchar(16) NOT NULL COMMENT '审核结论：APPROVED/REJECTED/RETURNED（结论不是版本状态）',
  `review_comment` varchar(1000) DEFAULT NULL COMMENT '意见留档（驳回/退回必填）',
  `review_time` datetime(3) NOT NULL COMMENT '审核时间',
  `snapshot_id` bigint NOT NULL COMMENT '本次审核依据快照→sop_content_snapshot(id)（内容寻址复用）',
  `review_snapshot_hash` char(64) NOT NULL COMMENT '断言被审内容与提交快照一致；不一致→结论失效',
  `policy_id` bigint DEFAULT NULL COMMENT '本次解析出的策略',
  `policy_snapshot` longtext COMMENT '策略快照JSON串（policy_id+阶段序列）；提交时必填，事后改策略不影响在审文件；禁JSON列型',
  `create_by` varchar(64) DEFAULT NULL COMMENT '创建者',
  `create_time` datetime(3) DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT NULL COMMENT '更新者（追加式表：恒等于create_*，列必须存在）',
  `update_time` datetime(3) DEFAULT NULL COMMENT '更新时间（追加式表：恒等于create_*）',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `is_deleted` tinyint NOT NULL DEFAULT 0 COMMENT '删除标志(0存在 2删除) @TableLogic（业务上永不删除结论行）',
  `version` int NOT NULL DEFAULT 0 COMMENT '乐观锁版本号 @Version',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_sop_review_dedup` (`version_id`,`review_round`,`review_stage`,`reviewer_id`),
  KEY `idx_sop_review_reviewer` (`reviewer_id`,`review_time`),
  CONSTRAINT `fk_sop_review_version` FOREIGN KEY (`version_id`) REFERENCES `sop_version` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `chk_sop_review_result` CHECK (`review_result` IN ('APPROVED','REJECTED','RETURNED','SUBMITTED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='SOP审核记录表（全程追加，永不UPDATE结论行）';

-- ---------------- sop_review_policy ----------------
CREATE TABLE IF NOT EXISTS `sop_review_policy` (
  `id` bigint NOT NULL COMMENT '主键（雪花ID）',
  `policy_code` varchar(64) NOT NULL COMMENT '策略编码，uk；保留字 DEFAULT 为兜底策略（必须预置，G3纪律）',
  `policy_name` varchar(128) NOT NULL COMMENT '策略名称',
  `category_id` bigint DEFAULT NULL COMMENT '分类ID；空=分类通配',
  `risk_level` varchar(16) DEFAULT NULL COMMENT '风险等级；空=风险通配',
  `stage_count` int NOT NULL COMMENT '阶段数（与stage子表行数一致性应用校验）',
  `status` varchar(16) NOT NULL DEFAULT 'ENABLED' COMMENT '状态：ENABLED/DISABLED',
  `effective_time` datetime(3) DEFAULT NULL COMMENT '策略生效时间',
  `category_key` bigint GENERATED ALWAYS AS (IFNULL(`category_id`, 0)) STORED COMMENT '活行唯一辅助生成列：分类键（0=通配）',
  `risk_key` varchar(16) GENERATED ALWAYS AS (IFNULL(`risk_level`, '')) STORED COMMENT '活行唯一辅助生成列：风险键（空串=通配）',
  `active_flag` tinyint GENERATED ALWAYS AS (IF(`is_deleted` = 0, 1, NULL)) STORED COMMENT '活行标记生成列（照pm active_flag惯例）',
  `create_by` varchar(64) DEFAULT NULL COMMENT '创建者',
  `create_time` datetime(3) DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT NULL COMMENT '更新者',
  `update_time` datetime(3) DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `is_deleted` tinyint NOT NULL DEFAULT 0 COMMENT '删除标志(0存在 2删除) @TableLogic',
  `version` int NOT NULL DEFAULT 0 COMMENT '乐观锁版本号 @Version',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_sop_policy_code` (`policy_code`),
  UNIQUE KEY `uk_sop_policy_live_combination` (`category_key`,`risk_key`,`active_flag`),
  KEY `idx_sop_policy_category` (`category_id`),
  CONSTRAINT `chk_sop_policy_status` CHECK (`status` IN ('ENABLED','DISABLED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='SOP审核策略表（三层解析：组织/分类×风险→分类通配→DEFAULT）';

-- ---------------- sop_review_policy_stage ----------------
CREATE TABLE IF NOT EXISTS `sop_review_policy_stage` (
  `id` bigint NOT NULL COMMENT '主键（雪花ID）',
  `policy_id` bigint NOT NULL COMMENT '策略ID，FK→sop_review_policy(id) RESTRICT',
  `stage_no` int NOT NULL COMMENT '阶段序号，uk(policy_id,stage_no)，按序推进',
  `stage_code` varchar(32) NOT NULL COMMENT '阶段编码：CONTENT/SAFETY/DEPT/QA…（业务枚举只限长度不进CHECK，值走字典）',
  `stage_name` varchar(128) DEFAULT NULL COMMENT '阶段显示名',
  `reviewer_role` varchar(64) DEFAULT NULL COMMENT '审核角色兜底（配置哪类人可审）',
  `reviewer_user_id` bigint DEFAULT NULL COMMENT '指定审核人；可空=角色兜底',
  `must_all_pass` tinyint NOT NULL DEFAULT 1 COMMENT '全票通过',
  `allow_skip` tinyint NOT NULL DEFAULT 0 COMMENT '允许无人跳过该阶段（跳过也记录留痕）',
  `create_by` varchar(64) DEFAULT NULL COMMENT '创建者',
  `create_time` datetime(3) DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT NULL COMMENT '更新者',
  `update_time` datetime(3) DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `is_deleted` tinyint NOT NULL DEFAULT 0 COMMENT '删除标志(0存在 2删除) @TableLogic',
  `version` int NOT NULL DEFAULT 0 COMMENT '乐观锁版本号 @Version',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_sop_policy_stage` (`policy_id`,`stage_no`),
  CONSTRAINT `fk_sop_policy_stage_policy` FOREIGN KEY (`policy_id`) REFERENCES `sop_review_policy` (`id`) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='SOP审核策略阶段表';

-- ---------------- sop_release ----------------
CREATE TABLE IF NOT EXISTS `sop_release` (
  `id` bigint NOT NULL COMMENT '主键（雪花ID）',
  `release_code` varchar(64) NOT NULL COMMENT '发布编号，编码中心 SOP_RELEASE，uk',
  `version_id` bigint NOT NULL COMMENT '版本ID；uk(version_id)：一版一次正式发布+重复点击幂等挡（命中返回已发布）',
  `release_type` varchar(16) NOT NULL DEFAULT 'NORMAL' COMMENT '发布类型：NORMAL/EMERGENCY/ROLLBACK',
  `release_status` varchar(16) NOT NULL DEFAULT 'PUBLISHED' COMMENT '发布状态：PREPARING/PUBLISHED/CANCELLED/FAILED；独立于版本生命周期（I3）；单阶段实现不出现FAILED（C10）',
  `previous_version_id` bigint DEFAULT NULL COMMENT '被本次发布顶替的旧版本ID',
  `snapshot_id` bigint NOT NULL COMMENT '发布快照→sop_content_snapshot(id)（内容寻址，不内联大JSON）',
  `content_hash` char(64) NOT NULL COMMENT '内容双哈希之一',
  `rule_snapshot_hash` char(64) DEFAULT NULL COMMENT '发布时点规则集合哈希（只存哈希不内联）',
  `effective_time` datetime(3) NOT NULL COMMENT '本次发布生效区间起点副本（审计回放）',
  `expire_time` datetime(3) DEFAULT NULL COMMENT '本次发布失效时刻副本（不含）',
  `request_key` varchar(64) DEFAULT NULL COMMENT '幂等键 uk（重试/断网补传，与ESOP request_key同口径）',
  `published_by` bigint NOT NULL COMMENT '发布人',
  `published_time` datetime(3) NOT NULL COMMENT '发布时间',
  `cancel_by` bigint DEFAULT NULL COMMENT '取消操作人',
  `cancel_time` datetime(3) DEFAULT NULL COMMENT '取消时间',
  `cancel_reason` varchar(500) DEFAULT NULL COMMENT '取消原因',
  `fail_reason` varchar(500) DEFAULT NULL COMMENT '失败原因（仅两阶段PREPARING后；事务内失败回滚不留本行写sys_oper_log）',
  `create_by` varchar(64) DEFAULT NULL COMMENT '创建者',
  `create_time` datetime(3) DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT NULL COMMENT '更新者（追加式表：恒等于create_*）',
  `update_time` datetime(3) DEFAULT NULL COMMENT '更新时间（追加式表：恒等于create_*）',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `is_deleted` tinyint NOT NULL DEFAULT 0 COMMENT '删除标志(0存在 2删除) @TableLogic',
  `version` int NOT NULL DEFAULT 0 COMMENT '乐观锁版本号 @Version',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_sop_release_code` (`release_code`),
  UNIQUE KEY `uk_sop_release_version` (`version_id`),
  UNIQUE KEY `uk_sop_release_request_key` (`request_key`),
  KEY `idx_sop_release_published` (`published_time`),
  KEY `idx_sop_release_previous` (`previous_version_id`),
  CONSTRAINT `fk_sop_release_version` FOREIGN KEY (`version_id`) REFERENCES `sop_version` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `chk_sop_release_status` CHECK (`release_status` IN ('PREPARING','PUBLISHED','CANCELLED','FAILED')),
  CONSTRAINT `chk_sop_release_type` CHECK (`release_type` IN ('NORMAL','EMERGENCY','ROLLBACK'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='SOP发布记录表（追加式；不冗余sop_id由version JOIN）';

-- ---------------- sop_content_snapshot ----------------
CREATE TABLE IF NOT EXISTS `sop_content_snapshot` (
  `id` bigint NOT NULL COMMENT '主键（雪花ID）',
  `content_hash` char(64) NOT NULL COMMENT 'sha256(canonical序列化)：步骤按step_no、媒体按sort_no、字段字典序；uk内容寻址',
  `content` longtext NOT NULL COMMENT '四段式快照JSON串：基础（编号/名称/版本）+内容（步骤/参数/安全说明）+资料（文件ID/名/哈希/版本/显示顺序）+（ESOP侧适用段由rule_snapshot承担）；禁JSON列型；雪花ID存字符串',
  `snapshot_schema_version` varchar(32) NOT NULL COMMENT '快照结构版本',
  `byte_size` int DEFAULT NULL COMMENT '体积（100KB-1MB量级监控）',
  `generated_by` varchar(32) NOT NULL COMMENT '生成来源：SUBMIT/REVIEW/PUBLISH（复用来源标记）',
  `create_by` varchar(64) DEFAULT NULL COMMENT '创建者',
  `create_time` datetime(3) DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT NULL COMMENT '更新者（追加式表：恒等于create_*）',
  `update_time` datetime(3) DEFAULT NULL COMMENT '更新时间（追加式表：恒等于create_*）',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `is_deleted` tinyint NOT NULL DEFAULT 0 COMMENT '删除标志(0存在 2删除) @TableLogic',
  `version` int NOT NULL DEFAULT 0 COMMENT '乐观锁版本号 @Version',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_sop_snapshot_hash` (`content_hash`),
  CONSTRAINT `chk_sop_snapshot_hash_format` CHECK (`content_hash` REGEXP '^[0-9A-Fa-f]{64}$')
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='SOP内容寻址快照表（两张1:1快照表已合并；审核/发布/版本共用同一行）';

-- ---------------- sop_read_record ----------------
CREATE TABLE IF NOT EXISTS `sop_read_record` (
  `id` bigint NOT NULL COMMENT '主键（雪花ID）',
  `employee_id` bigint NOT NULL COMMENT '员工ID（查看动作服务端解析身份，W04真缺口落点；员工级查看必填）',
  `sop_id` bigint NOT NULL COMMENT 'SOP主档ID（反查用引用列，跨域不建FK）',
  `sop_version_id` bigint NOT NULL COMMENT '查看的具体版本ID（取匹配快照）',
  `read_date` date NOT NULL COMMENT '聚合日（日聚合防写放大，FE-G35/G09：焦点切换不等于签收、不逐次写）',
  `first_view_at` datetime(3) NOT NULL COMMENT '当日首末次时刻',
  `last_view_at` datetime(3) NOT NULL COMMENT '当日末次时刻',
  `view_count` int NOT NULL DEFAULT 1 COMMENT '当日查看次数（UPSERT累加）',
  `channel` varchar(16) NOT NULL DEFAULT 'WORKSTATION' COMMENT '渠道：WORKSTATION/APP/PC',
  `workstation_site_id` bigint DEFAULT NULL COMMENT '工位/设备维度（设备级浏览须terminal维度非空，与员工级两键分离，FE-G30/D15）',
  `mo_id` bigint DEFAULT NULL COMMENT '触发匹配的工单ID（报工上下文，可空引用列）',
  `operation_seq` int DEFAULT NULL COMMENT '触发匹配的工序序号（可空）',
  `create_by` varchar(64) DEFAULT NULL COMMENT '创建者',
  `create_time` datetime(3) DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT NULL COMMENT '更新者',
  `update_time` datetime(3) DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `is_deleted` tinyint NOT NULL DEFAULT 0 COMMENT '删除标志(0存在 2删除) @TableLogic',
  `version` int NOT NULL DEFAULT 0 COMMENT '乐观锁版本号 @Version',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_sop_read_daily` (`employee_id`,`sop_version_id`,`read_date`),
  KEY `idx_sop_read_sop` (`sop_id`),
  KEY `idx_sop_read_device_agg` (`workstation_site_id`,`sop_version_id`,`read_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='SOP查看事实表（按员工×版本×日聚合；铁律三四表分离之查看层）';

-- ---------------- sop_read_ack ----------------
CREATE TABLE IF NOT EXISTS `sop_read_ack` (
  `id` bigint NOT NULL COMMENT '主键（雪花ID）',
  `employee_id` bigint NOT NULL COMMENT '员工ID（认人）',
  `sop_id` bigint NOT NULL COMMENT '主档ID（签收列表高频按sop查的冗余便利列，非组合FK用途）',
  `sop_version_id` bigint NOT NULL COMMENT '签收绑定版本ID；新版发布→旧版签收需重做',
  `ack_status` varchar(16) NOT NULL DEFAULT 'PENDING' COMMENT '签收状态：PENDING/ACKED/EXPIRED（永不删除只置过期，G08）',
  `acked_time` datetime(3) DEFAULT NULL COMMENT '签收时间',
  `expired_at` datetime(3) DEFAULT NULL COMMENT '过期时间（异步分批置位，不进T1）',
  `expire_reason` varchar(32) DEFAULT NULL COMMENT '过期原因：SUPERSEDED/SUSPENDED/RETIRED/MANUAL',
  `channel` varchar(16) DEFAULT NULL COMMENT '签收渠道',
  `create_by` varchar(64) DEFAULT NULL COMMENT '创建者',
  `create_time` datetime(3) DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT NULL COMMENT '更新者',
  `update_time` datetime(3) DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `is_deleted` tinyint NOT NULL DEFAULT 0 COMMENT '删除标志(0存在 2删除) @TableLogic（业务上永不删除）',
  `version` int NOT NULL DEFAULT 0 COMMENT '乐观锁版本号 @Version',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_sop_ack_emp_version` (`employee_id`,`sop_version_id`),
  KEY `idx_sop_ack_version_status` (`sop_version_id`,`ack_status`),
  CONSTRAINT `chk_sop_ack_status` CHECK (`ack_status` IN ('PENDING','ACKED','EXPIRED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='SOP版本签收表（铁律三四表分离之签收层；查询口径兜底防签收率虚高）';

-- ---------------- sop_training_record ----------------
CREATE TABLE IF NOT EXISTS `sop_training_record` (
  `id` bigint NOT NULL COMMENT '主键（雪花ID）',
  `training_record_code` varchar(64) NOT NULL COMMENT '培训记录编号，编码中心 SOP_TRAINING，uk',
  `employee_id` bigint NOT NULL COMMENT '受训员工ID（跨域引用不建FK）',
  `sop_version_id` bigint NOT NULL COMMENT '培训版本ID，单列FK→sop_version(id) RESTRICT（组合FK已裁删S2）',
  `train_round` int NOT NULL DEFAULT 1 COMMENT '培训轮次，uk(employee_id,sop_version_id,train_round)',
  `train_source` varchar(16) DEFAULT NULL COMMENT '来源：INTERNAL/EXTERNAL（字典）',
  `trainer_id` bigint DEFAULT NULL COMMENT '讲师ID',
  `training_type` varchar(32) NOT NULL COMMENT '培训类型：INITIAL/CHANGE/REFRESH/ON_JOB/RECERT/TRANSFER/OTHER（业务枚举只限长度不进CHECK，值走字典 sop_training_type）',
  `source_business_type` varchar(32) DEFAULT NULL COMMENT '来源单据类型（字典放宽，未来EAM保养/QMS检验培训）',
  `source_business_id` bigint DEFAULT NULL COMMENT '来源单据ID',
  `training_time` datetime(3) NOT NULL COMMENT '培训时间；应用校验 recorded_time>=training_time（补录不得早于培训）',
  `valid_until` datetime(3) DEFAULT NULL COMMENT '有效期；资格权威在prod_employee_skill，到点由定时任务更新资格，本表不判资格',
  `assessment_score` decimal(5,2) DEFAULT NULL COMMENT '考核成绩（百分制，CHECK 0-100；非百分制在注释写清量表）',
  `training_result` varchar(16) NOT NULL COMMENT '培训结果：PASS/FAIL；与sop_read_ack互不写（看板两本账合并口径）',
  `conclusion` varchar(500) DEFAULT NULL COMMENT '考核结论',
  `evidence_type` varchar(16) DEFAULT NULL COMMENT '证据类型（本体走DMS；三列同空同非空CHECK）',
  `evidence_ref` varchar(255) DEFAULT NULL COMMENT '证据引用',
  `evidence_hash` char(64) DEFAULT NULL COMMENT '证据哈希',
  `recorded_by` bigint NOT NULL COMMENT '登记人（业务语义列：代录培训≠create_by，两列并存）',
  `recorded_time` datetime(3) NOT NULL COMMENT '登记时间（业务语义列）',
  `sop_content_hash` char(64) NOT NULL COMMENT '训练时点内容断言；与version.content_hash一致性应用层校验',
  `create_by` varchar(64) DEFAULT NULL COMMENT '创建者',
  `create_time` datetime(3) DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT NULL COMMENT '更新者',
  `update_time` datetime(3) DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `is_deleted` tinyint NOT NULL DEFAULT 0 COMMENT '删除标志(0存在 2删除) @TableLogic',
  `version` int NOT NULL DEFAULT 0 COMMENT '乐观锁版本号 @Version',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_sop_training_emp_version_round` (`employee_id`,`sop_version_id`,`train_round`),
  UNIQUE KEY `uk_sop_training_code` (`training_record_code`),
  KEY `idx_sop_training_emp_valid` (`employee_id`,`valid_until`),
  CONSTRAINT `fk_sop_training_version` FOREIGN KEY (`sop_version_id`) REFERENCES `sop_version` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `chk_sop_training_valid_until` CHECK (`valid_until` IS NULL OR `valid_until` >= `training_time`),
  CONSTRAINT `chk_sop_training_score` CHECK (`assessment_score` IS NULL OR (`assessment_score` BETWEEN 0 AND 100)),
  CONSTRAINT `chk_sop_training_evidence_together` CHECK ((`evidence_type` IS NULL AND `evidence_ref` IS NULL AND `evidence_hash` IS NULL) OR (`evidence_type` IS NOT NULL AND `evidence_ref` IS NOT NULL AND `evidence_hash` IS NOT NULL)),
  CONSTRAINT `chk_sop_training_content_hash` CHECK (`sop_content_hash` REGEXP '^[0-9A-Fa-f]{64}$')
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='SOP培训事实表（铁律三四表分离之培训层；不判资格）';

-- ---------------- sop_print_issue ----------------
CREATE TABLE IF NOT EXISTS `sop_print_issue` (
  `id` bigint NOT NULL COMMENT '主键（雪花ID）',
  `print_no` varchar(64) NOT NULL COMMENT '打印批次号，编码中心 SOP_PRINT；uk(print_no,copy_no)',
  `sop_version_id` bigint NOT NULL COMMENT '打印的版本ID，域内FK RESTRICT',
  `copy_no` varchar(32) NOT NULL COMMENT '份号',
  `watermark_text` varchar(200) NOT NULL COMMENT '水印文本（份号+领用人+时间）',
  `issued_to` bigint NOT NULL COMMENT '领用人ID',
  `issued_at` datetime(3) NOT NULL COMMENT '发放时间',
  `issued_by` bigint NOT NULL COMMENT '发放操作人',
  `recovered_by` bigint DEFAULT NULL COMMENT '回收人ID',
  `recovered_at` datetime(3) DEFAULT NULL COMMENT '回收时间',
  `recover_status` varchar(16) NOT NULL DEFAULT 'ISSUED' COMMENT '状态：ISSUED/RECOVERED/LOST（挂失态闭环制度）',
  `print_job_id` bigint DEFAULT NULL COMMENT '挂接bory-print打印任务ID（跨模块引用列不建FK）',
  `create_by` varchar(64) DEFAULT NULL COMMENT '创建者',
  `create_time` datetime(3) DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT NULL COMMENT '更新者',
  `update_time` datetime(3) DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `is_deleted` tinyint NOT NULL DEFAULT 0 COMMENT '删除标志(0存在 2删除) @TableLogic',
  `version` int NOT NULL DEFAULT 0 COMMENT '乐观锁版本号 @Version',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_sop_print_copy` (`print_no`,`copy_no`),
  KEY `idx_sop_print_version` (`sop_version_id`),
  KEY `idx_sop_print_issued_to` (`issued_to`),
  CONSTRAINT `fk_sop_print_version` FOREIGN KEY (`sop_version_id`) REFERENCES `sop_version` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `chk_sop_print_status` CHECK (`recover_status` IN ('ISSUED','RECOVERED','LOST'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='SOP受控打印发放/回收台账（权限复用 sop:print:issue，0新增权限串）';
