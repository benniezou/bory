-- 20261213_q054_material_attr_extension.sql
-- Q054 / BORY-12-0127：物料扩展属性承载模型（material_attr_def 定义表 + material_attr_value 取值表）。
-- 执行库：aerps（主库 mysql 容器，127.0.0.1:3306；脚本不写死库名，以 DATABASE() 为作用域）。
-- 备份：新建表无需数据备份；回滚窗口内若已产生业务数据，按回滚段先逻辑备份再删表
--       （mysqldump aerps material_attr_def material_attr_value | gzip > backups/20261213_q054_material_attr.sql.gz）。
-- 原因（前提句实测复核，基线 12670f2）：material.material_type 为 char(2) NOT NULL DEFAULT '1'，
--       注释与实体/服务/Excel VO 校验面均锁死四值（1原材料 2半成品 3产成品 4辅料，
--       MaterialServiceImpl.java:577-581），业务需要的扩展属性（环保等级、表面处理、品牌等）
--       在 aerps 内无任何 attr/ext/custom/field 承载表——本单落最小通用方案：
--       定义表等价自定义字段注册，取值表 (material_id, attr_code) 一行一值，服务层写守卫收口。
--       扩展属性的字段清单属产品决策，本脚本不预置任何定义行，仅提供承载模型。
-- 幂等：CREATE TABLE IF NOT EXISTS；菜单按钮权限 NOT EXISTS 守卫，可安全重放。
-- 执行前必须：DDL/DML 评审 + 生产执行前审批（runbooks/ddl-review-checklist.md）；
--       执行后按既有纪律用 deploy/scripts/register-migration.sh 登记 sys_schema_migration 账本。
-- 回滚：
--   DROP TABLE IF EXISTS material_attr_value;
--   DROP TABLE IF EXISTS material_attr_def;
--   DELETE FROM sys_menu WHERE perms LIKE 'material:attr:%';
-- 验证：文末只读 SELECT——[V1]/[V2] 两表存在且 uk 就位；[V3] material 主档零改动（列数不变）；
--       [V4] perms LIKE 'material:attr:%' 应恰有 5 行按钮。

-- ============================================================
-- 1) 扩展属性定义表（自定义字段注册处）
-- ============================================================
CREATE TABLE IF NOT EXISTS `material_attr_def` (
  `id` bigint NOT NULL COMMENT '主键（雪花ID）',
  `attr_code` varchar(64) NOT NULL COMMENT '属性编码（全局唯一，字母开头，仅字母/数字/下划线，创建后不可变更）',
  `attr_name` varchar(128) NOT NULL COMMENT '属性名称',
  `attr_type` char(1) NOT NULL DEFAULT '1' COMMENT '取值类型（1文本 2数值 3日期yyyy-MM-dd 4字典）',
  `dict_type` varchar(100) DEFAULT NULL COMMENT '字典类型（attr_type=4 时必填，对应 sys_dict_type.dict_type）',
  `status` char(1) NOT NULL DEFAULT '0' COMMENT '状态（0启用 1停用，停用仅挡新写取值）',
  `del_flag` char(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_attr_code` (`attr_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='物料扩展属性定义表（Q054/BORY-12-0127）';

-- ============================================================
-- 2) 扩展属性取值表（一物料一属性一行）
-- ============================================================
CREATE TABLE IF NOT EXISTS `material_attr_value` (
  `id` bigint NOT NULL COMMENT '主键（雪花ID）',
  `material_id` bigint NOT NULL COMMENT '关联物料主表ID（material.id）',
  `attr_code` varchar(64) NOT NULL COMMENT '属性编码（material_attr_def.attr_code）',
  `attr_value` varchar(512) DEFAULT NULL COMMENT '属性值（按定义类型校验：文本/数值/日期/字典值）',
  `del_flag` char(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_mat_attr` (`material_id`,`attr_code`),
  KEY `idx_attr_code` (`attr_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='物料扩展属性取值表（Q054/BORY-12-0127）';

-- ============================================================
-- 3) 按钮权限登记（挂在「物料档案」目录菜单 perms='material:info:list' 之下，沿用 Q052/Q053 口径）
-- ============================================================
INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '扩展属性查询', m.`menu_id`, 9, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'material:attr:list', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'material:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`parent_id` = m.`menu_id` AND x.`perms` = 'material:attr:list')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '扩展属性详情', m.`menu_id`, 10, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'material:attr:query', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'material:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`parent_id` = m.`menu_id` AND x.`perms` = 'material:attr:query')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '属性定义新增', m.`menu_id`, 11, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'material:attr:add', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'material:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`parent_id` = m.`menu_id` AND x.`perms` = 'material:attr:add')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '属性维护', m.`menu_id`, 12, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'material:attr:edit', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'material:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`parent_id` = m.`menu_id` AND x.`perms` = 'material:attr:edit')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '属性定义删除', m.`menu_id`, 13, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'material:attr:remove', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'material:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`parent_id` = m.`menu_id` AND x.`perms` = 'material:attr:remove')
LIMIT 1;

-- ============================================================
-- 后置只读校验
-- ============================================================
-- [V1] 两表存在
SELECT TABLE_NAME, TABLE_COMMENT FROM information_schema.TABLES
 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME IN ('material_attr_def','material_attr_value');
-- [V2] 唯一键就位：uk_attr_code / uk_mat_attr 各 1 组
SELECT TABLE_NAME, INDEX_NAME, GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX) AS cols
  FROM information_schema.STATISTICS
 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME IN ('material_attr_def','material_attr_value')
   AND NON_UNIQUE = 0
 GROUP BY TABLE_NAME, INDEX_NAME;
-- [V3] material 主档未被本单改动（material_type 仍为 char(2) 四值口径，扩展走新表）
SELECT COLUMN_TYPE, COLUMN_COMMENT FROM information_schema.COLUMNS
 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'material' AND COLUMN_NAME = 'material_type';
-- [V4] 按钮权限恰 5 行
SELECT menu_id, menu_name, perms FROM sys_menu WHERE perms LIKE 'material:attr:%' ORDER BY perms;
