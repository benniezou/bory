-- 03_pm_sop_bridge_v1_ddl.sql（sql/pm，PM 交付物版本与 SOP 衔接增量 DDL，配合 04_pm_sop_bridge_seed.sql）
-- PM-SOP-BRIDGE / pm-spec §1.1–§1.4：pm_project_deliverable +9 列 + sop_version_id 1 列，
--   净新增 pm_task_sop_binding / pm_deliverable_version / pm_task_deliverable 三表（索引 §已定基线「衔接 4 表」PM 侧）。
-- 执行库：aerps（主库 mysql 容器，127.0.0.1:3306）。
--
-- 原因：AUDIT-002 §5.1/§5.2/§六 与【总体】F15 裁定的交付物权威二分（NATIVE/REFERENCE）、
--   版本行六态（A03 终态语义）、任务↔SOP 版本绑定与任务↔交付物四关系落库载体；
--   DDL 执行受「DDL 推迟至 CSR/ECN/NPD 结项三章后」基线约束（索引 §已定基线），本脚本仅入库蓝本。
-- 惯例：主键雪花 BIGINT；公共列按 sql/pm/01_pm_v1_ddl.sql 现行样式（create_by/create_time/
--   update_by/update_by_name/update_time/remark/version/is_deleted）；新表一律不加 company_id
--   （A01 D18 / A03 SM16）；「部分唯一」用生成列（照 pm_project_deliverable.active_flag 模式）。
-- 幂等：MySQL 不支持 ALTER TABLE ADD COLUMN IF NOT EXISTS，加列/加索引按 information_schema
--   守卫（PREPARE/EXECUTE），重复执行输出跳过行；建表 CREATE TABLE IF NOT EXISTS。
-- 回滚：DROP TABLE IF EXISTS pm_task_deliverable, pm_deliverable_version, pm_task_sop_binding;
--   ALTER TABLE pm_project_deliverable DROP COLUMN sop_version_id, DROP COLUMN sort_no,
--     DROP COLUMN product_id, DROP COLUMN accept_required, DROP COLUMN required_flag,
--     DROP COLUMN owner_dept_id, DROP COLUMN authority_version, DROP COLUMN authority_object_id,
--     DROP COLUMN authority_module, DROP COLUMN source_type;
--   （回滚前确认 bory-plm pm 版本行/绑定服务已下线，否则实体映射缺列 1054。）
-- 执行后：deploy/scripts/register-migration.sh sql/pm/03_pm_sop_bridge_v1_ddl.sql "PM 交付物版本与 SOP 衔接 DDL"。
-- 依赖提示：结项 EXIT 版本判据（pm_deliverable_version 接入 /pm/closure check 计算）在本 DDL
--   执行后方可在生产环境启用；执行前代码路径按「无版本行 → 存量交付状态兼容口径」降级。
--
-- @author bory @date 2026-12-27

SET NAMES utf8mb4;

-- ============ 1) pm_project_deliverable 增列（AUDIT-002 §5.1 九列 + 【总体】F15 sop_version_id） ============

SET @add_col := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
                      WHERE table_schema = DATABASE() AND table_name = 'pm_project_deliverable'
                        AND column_name = 'source_type'),
              'SELECT ''pm_project_deliverable.source_type 已存在，跳过加列'' AS skip_add_column',
              'ALTER TABLE `pm_project_deliverable` ADD COLUMN `source_type` varchar(16) NOT NULL DEFAULT ''NATIVE'' COMMENT ''成果权威归属(字典 erp_pm_deliverable_source_type：NATIVE PM原生文件/REFERENCE 权威在专业模块)'' AFTER `deliverable_type`')
);
PREPARE st FROM @add_col; EXECUTE st; DEALLOCATE PREPARE st;

SET @add_col := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
                      WHERE table_schema = DATABASE() AND table_name = 'pm_project_deliverable'
                        AND column_name = 'authority_module'),
              'SELECT ''pm_project_deliverable.authority_module 已存在，跳过加列'' AS skip_add_column',
              'ALTER TABLE `pm_project_deliverable` ADD COLUMN `authority_module` varchar(32) DEFAULT NULL COMMENT ''权威模块(REFERENCE 必填：PLM_DRAWING/MATERIAL_BOM/SOP/QMS_INSPECTION/EAM_ASSET/PM_REQUIREMENT/PM_PROTOTYPE)'' AFTER `source_type`')
);
PREPARE st FROM @add_col; EXECUTE st; DEALLOCATE PREPARE st;

SET @add_col := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
                      WHERE table_schema = DATABASE() AND table_name = 'pm_project_deliverable'
                        AND column_name = 'authority_object_id'),
              'SELECT ''pm_project_deliverable.authority_object_id 已存在，跳过加列'' AS skip_add_column',
              'ALTER TABLE `pm_project_deliverable` ADD COLUMN `authority_object_id` varchar(64) DEFAULT NULL COMMENT ''权威对象主键(REFERENCE 必填；字符串承载，跨模块统一)'' AFTER `authority_module`')
);
PREPARE st FROM @add_col; EXECUTE st; DEALLOCATE PREPARE st;

SET @add_col := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
                      WHERE table_schema = DATABASE() AND table_name = 'pm_project_deliverable'
                        AND column_name = 'authority_version'),
              'SELECT ''pm_project_deliverable.authority_version 已存在，跳过加列'' AS skip_add_column',
              'ALTER TABLE `pm_project_deliverable` ADD COLUMN `authority_version` varchar(32) DEFAULT NULL COMMENT ''引用的权威版本号快照(REFERENCE 必填)'' AFTER `authority_object_id`')
);
PREPARE st FROM @add_col; EXECUTE st; DEALLOCATE PREPARE st;

SET @add_col := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
                      WHERE table_schema = DATABASE() AND table_name = 'pm_project_deliverable'
                        AND column_name = 'owner_dept_id'),
              'SELECT ''pm_project_deliverable.owner_dept_id 已存在，跳过加列'' AS skip_add_column',
              'ALTER TABLE `pm_project_deliverable` ADD COLUMN `owner_dept_id` bigint DEFAULT NULL COMMENT ''交付物归口部门(A02 责任部门缺失最小落点)'' AFTER `owner_user_id`')
);
PREPARE st FROM @add_col; EXECUTE st; DEALLOCATE PREPARE st;

SET @add_col := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
                      WHERE table_schema = DATABASE() AND table_name = 'pm_project_deliverable'
                        AND column_name = 'required_flag'),
              'SELECT ''pm_project_deliverable.required_flag 已存在，跳过加列'' AS skip_add_column',
              'ALTER TABLE `pm_project_deliverable` ADD COLUMN `required_flag` tinyint NOT NULL DEFAULT 1 COMMENT ''必需性(结项 EXIT 机器判据第一条件，1必需/0可选)'' AFTER `owner_dept_id`')
);
PREPARE st FROM @add_col; EXECUTE st; DEALLOCATE PREPARE st;

SET @add_col := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
                      WHERE table_schema = DATABASE() AND table_name = 'pm_project_deliverable'
                        AND column_name = 'accept_required'),
              'SELECT ''pm_project_deliverable.accept_required 已存在，跳过加列'' AS skip_add_column',
              'ALTER TABLE `pm_project_deliverable` ADD COLUMN `accept_required` tinyint NOT NULL DEFAULT 1 COMMENT ''是否需验收(结项 EXIT 机器判据第二条件；required_flag=1 且 accept_required=1 时须存在 ACCEPTED 版本行)'' AFTER `required_flag`')
);
PREPARE st FROM @add_col; EXECUTE st; DEALLOCATE PREPARE st;

SET @add_col := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
                      WHERE table_schema = DATABASE() AND table_name = 'pm_project_deliverable'
                        AND column_name = 'product_id'),
              'SELECT ''pm_project_deliverable.product_id 已存在，跳过加列'' AS skip_add_column',
              'ALTER TABLE `pm_project_deliverable` ADD COLUMN `product_id` bigint DEFAULT NULL COMMENT ''关联产品(产出物→产品映射，AUDIT-002 九类表)'' AFTER `accept_required`')
);
PREPARE st FROM @add_col; EXECUTE st; DEALLOCATE PREPARE st;

SET @add_col := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
                      WHERE table_schema = DATABASE() AND table_name = 'pm_project_deliverable'
                        AND column_name = 'sort_no'),
              'SELECT ''pm_project_deliverable.sort_no 已存在，跳过加列'' AS skip_add_column',
              'ALTER TABLE `pm_project_deliverable` ADD COLUMN `sort_no` int NOT NULL DEFAULT 0 COMMENT ''展示排序'' AFTER `product_id`')
);
PREPARE st FROM @add_col; EXECUTE st; DEALLOCATE PREPARE st;

SET @add_col := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
                      WHERE table_schema = DATABASE() AND table_name = 'pm_project_deliverable'
                        AND column_name = 'sop_version_id'),
              'SELECT ''pm_project_deliverable.sop_version_id 已存在，跳过加列'' AS skip_add_column',
              'ALTER TABLE `pm_project_deliverable` ADD COLUMN `sop_version_id` bigint DEFAULT NULL COMMENT ''成果为 SOP 时锁定的 SOP 版本行ID(锁版时机=基线冻结而非任务创建，PM-68A §91/【总体】F15 补记)'' AFTER `sort_no`')
);
PREPARE st FROM @add_col; EXECUTE st; DEALLOCATE PREPARE st;

-- 索引增量（pm-spec §1.1：文档未逐条规定，按实现惯例补）
SET @add_idx := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.statistics
                      WHERE table_schema = DATABASE() AND table_name = 'pm_project_deliverable'
                        AND index_name = 'idx_pm_project_deliverable_product'),
              'SELECT ''idx_pm_project_deliverable_product 已存在，跳过'' AS skip_add_index',
              'ALTER TABLE `pm_project_deliverable` ADD INDEX `idx_pm_project_deliverable_product` (`product_id`)')
);
PREPARE st FROM @add_idx; EXECUTE st; DEALLOCATE PREPARE st;

SET @add_idx := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.statistics
                      WHERE table_schema = DATABASE() AND table_name = 'pm_project_deliverable'
                        AND index_name = 'idx_pm_project_deliverable_sopver'),
              'SELECT ''idx_pm_project_deliverable_sopver 已存在，跳过'' AS skip_add_index',
              'ALTER TABLE `pm_project_deliverable` ADD INDEX `idx_pm_project_deliverable_sopver` (`sop_version_id`)')
);
PREPARE st FROM @add_idx; EXECUTE st; DEALLOCATE PREPARE st;

-- ============ 2) pm_task_sop_binding：任务↔SOP 版本绑定（pm-spec §1.2） ============

CREATE TABLE IF NOT EXISTS `pm_task_sop_binding` (
  `id` bigint NOT NULL COMMENT '主键(雪花)',
  `task_id` bigint NOT NULL COMMENT '项目任务ID(pm_project_task.id)',
  `sop_id` bigint NOT NULL COMMENT 'SOP 主档ID(bory-sop，模块尚未建立，PM 侧仅存ID与绑定表)',
  `sop_version_id` bigint DEFAULT NULL COMMENT '锁定的 SOP 版本行ID；基线冻结时写入，冻结前可空(PM-68A §91)',
  `binding_purpose` varchar(32) NOT NULL COMMENT '绑定用途(V0.1 沿用字段，如 EXECUTE/REFERENCE)',
  `required_flag` tinyint NOT NULL DEFAULT 1 COMMENT '是否必须执行前确认(1是/0否)',
  `ack_required` tinyint NOT NULL DEFAULT 0 COMMENT '是否需要执行人确认 ack(1是/0否)',
  `binding_reason` varchar(500) DEFAULT NULL COMMENT '绑定原因',
  `binding_status` varchar(16) NOT NULL DEFAULT 'ACTIVE' COMMENT '绑定状态：ACTIVE有效/RELEASED已释放/SUPERSEDED已换版；ACTIVE→SUPERSEDED 换版必须留痕，不允许静默改 sop_version_id',
  `frozen_at` datetime(3) DEFAULT NULL COMMENT '基线冻结时间(冻结动作写本列+frozen_by，PM-68 校验⑬)',
  `frozen_by` varchar(64) DEFAULT NULL COMMENT '冻结操作人账号',
  `create_by` varchar(64) DEFAULT NULL COMMENT '创建者(本库口径存账号字符串)',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT NULL COMMENT '更新者(本库口径存账号字符串)',
  `update_by_name` varchar(64) DEFAULT NULL COMMENT '更新者姓名',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注(实体继承 BaseEntity，缺列会 1054)',
  `version` int NOT NULL DEFAULT '0' COMMENT '乐观锁版本号(@Version 生效；0 行更新由 OptimisticLockUtils.checkUpdated 转冲突)',
  `is_deleted` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志(0存在 2删除)',
  `active_flag` tinyint GENERATED ALWAYS AS (if((`is_deleted` = 0),1,NULL)) STORED COMMENT '活行标志(有效=1 删除=NULL，仅供活行唯一键，实体不得声明)',
  `active_binding_key` varchar(64) GENERATED ALWAYS AS (if((`binding_status` = 'ACTIVE'),concat(`task_id`,'#',`sop_id`),NULL)) STORED COMMENT '有效期内唯一键(task_id#sop_id，仅 ACTIVE 行取值，实体不得声明)',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_pm_task_sop_binding_active_key` (`active_binding_key`),
  KEY `idx_pm_task_sop_binding_task_id` (`task_id`),
  KEY `idx_pm_task_sop_binding_sop_id` (`sop_id`),
  KEY `idx_pm_task_sop_binding_sop_version_id` (`sop_version_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='项目任务与SOP版本绑定表(基线冻结锁版，换版 SUPERSEDED 留痕)';

-- ============ 3) pm_deliverable_version：交付物版本行（pm-spec §1.3） ============

CREATE TABLE IF NOT EXISTS `pm_deliverable_version` (
  `id` bigint NOT NULL COMMENT '主键(雪花)',
  `deliverable_id` bigint NOT NULL COMMENT '交付物主档ID(pm_project_deliverable.id)',
  `version_no` varchar(32) NOT NULL COMMENT '双轨编号：人读版次(V0.1/V1.0…)，系统序号由主键与创建时间承载',
  `source_type` varchar(16) NOT NULL COMMENT '成果权威归属(冗余自主档，仅作一致性校验不改变主档语义，AUDIT-002 §5.2)',
  `file_id` bigint DEFAULT NULL COMMENT 'DMS 文件ID(NATIVE 必填；REFERENCE 禁存)',
  `file_version_id` bigint DEFAULT NULL COMMENT 'DMS 文件版本ID(NATIVE 必填；依赖 sys_file_version，该表属 DMS 侧同批补齐项)',
  `content_hash` varchar(64) DEFAULT NULL COMMENT '文件内容哈希(NATIVE 必填；ACCEPTED 后禁改，AUDIT-002 §十校验④)',
  `authority_object_id` varchar(64) DEFAULT NULL COMMENT '权威对象主键(REFERENCE 必填)',
  `authority_version` varchar(32) DEFAULT NULL COMMENT '引用的权威版本号快照(REFERENCE 必填)',
  `submit_status` varchar(20) NOT NULL DEFAULT 'DRAFT' COMMENT '版本状态(字典 erp_pm_deliverable_submit_status)：DRAFT/SUBMITTED/UNDER_REVIEW/ACCEPTED/REJECTED/WITHDRAWN；SUPERSEDED 派生展示不落库(A03 PM-G53)',
  `submitted_by` varchar(64) DEFAULT NULL COMMENT '提交人账号',
  `submitted_at` datetime(3) DEFAULT NULL COMMENT '提交时间',
  `review_result` varchar(20) DEFAULT NULL COMMENT '评审结论(ACCEPT/REJECT，对齐 SM06 命名纪律)',
  `review_opinion` varchar(1000) DEFAULT NULL COMMENT '评审意见',
  `reviewer_user_id` bigint DEFAULT NULL COMMENT '评审人用户ID',
  `reviewed_at` datetime(3) DEFAULT NULL COMMENT '评审时间',
  `frozen_flag` tinyint NOT NULL DEFAULT '0' COMMENT '冻结标志(主档 HANDOVER 后置1，禁再提交新版，总体不变量二)',
  `frozen_at` datetime(3) DEFAULT NULL COMMENT '冻结时间',
  `create_by` varchar(64) DEFAULT NULL COMMENT '创建者(本库口径存账号字符串)',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT NULL COMMENT '更新者(本库口径存账号字符串)',
  `update_by_name` varchar(64) DEFAULT NULL COMMENT '更新者姓名',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注(实体继承 BaseEntity，缺列会 1054)',
  `version` int NOT NULL DEFAULT '0' COMMENT '乐观锁版本号(@Version 生效；0 行更新由 OptimisticLockUtils.checkUpdated 转冲突)',
  `is_deleted` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志(0存在 2删除)',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_pm_deliverable_version_dlv_ver` (`deliverable_id`,`version_no`) COMMENT '同成果同版本号唯一(AUDIT-002 §十校验①)',
  KEY `idx_pm_deliverable_version_deliverable_id` (`deliverable_id`),
  KEY `idx_pm_deliverable_version_file_id` (`file_id`),
  KEY `idx_pm_deliverable_version_submit_status` (`submit_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='项目交付物版本行表(六态状态机，EXIT 机器判据载体)';

-- ============ 4) pm_task_deliverable：任务↔交付物关系（pm-spec §1.4） ============

CREATE TABLE IF NOT EXISTS `pm_task_deliverable` (
  `id` bigint NOT NULL COMMENT '主键(雪花)',
  `task_id` bigint NOT NULL COMMENT '项目任务ID(pm_project_task.id)',
  `deliverable_id` bigint NOT NULL COMMENT '交付物主档ID(pm_project_deliverable.id)',
  `relation_type` varchar(16) NOT NULL COMMENT '关系类型(A03 §8.1 四值)：PRODUCES生产/CONTRIBUTES贡献/USES消费引用/VERIFIES验证',
  `primary_flag` tinyint NOT NULL DEFAULT '0' COMMENT '进度归属主关系标志(防一条交付物被多任务重复计入完成进度，A03 完成规则④)',
  `linked_by` varchar(64) NOT NULL COMMENT '关联建立人账号',
  `linked_at` datetime(3) NOT NULL COMMENT '关联建立时间',
  `create_by` varchar(64) DEFAULT NULL COMMENT '创建者(本库口径存账号字符串)',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT NULL COMMENT '更新者(本库口径存账号字符串)',
  `update_by_name` varchar(64) DEFAULT NULL COMMENT '更新者姓名',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注(实体继承 BaseEntity，缺列会 1054)',
  `version` int NOT NULL DEFAULT '0' COMMENT '乐观锁版本号(@Version 生效；0 行更新由 OptimisticLockUtils.checkUpdated 转冲突)',
  `is_deleted` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志(0存在 2删除)',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_pm_task_deliverable_task_dlv` (`task_id`,`deliverable_id`) COMMENT '一期两列唯一(AUDIT-002 §六；并存两种关系需求出现时扩三列，pm-spec §9 C6)',
  KEY `idx_pm_task_deliverable_deliverable_id` (`deliverable_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='项目任务与交付物关系表(四关系+primary_flag 防重复计进度)';

-- 只读后置校验：pm_project_deliverable 应新增 10 列 + 2 索引；三张新表存在。
SELECT column_name FROM information_schema.columns
 WHERE table_schema = DATABASE() AND table_name = 'pm_project_deliverable'
   AND column_name IN ('source_type','authority_module','authority_object_id','authority_version',
                       'owner_dept_id','required_flag','accept_required','product_id','sort_no','sop_version_id')
 ORDER BY column_name;
SELECT table_name FROM information_schema.tables
 WHERE table_schema = DATABASE()
   AND table_name IN ('pm_task_sop_binding','pm_deliverable_version','pm_task_deliverable');
