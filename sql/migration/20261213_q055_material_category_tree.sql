-- 20261213_q055_material_category_tree.sql
-- Q055 / BORY-12-0128：物料分类树形层级承载 + 未分类治理技术端点（bory-md）。
-- 执行库：aerps（主库 mysql 容器，127.0.0.1:3306；脚本不写死库名，以 DATABASE() 为作用域）。
-- 备份：新建表无需数据备份；回滚窗口内若已产生层级配置，按回滚段先逻辑备份再删表
--       （mysqldump aerps material_category | gzip > backups/20261213_q055_material_category.sql.gz）。
-- 原因（前提句实测复核，基线 0e38f9e）：分类仅字典值无树形层级——material.category_id 存
--       字典 erp_material_category 的 dict_code（Material.java:55-58），读取面只有平铺下拉
--       （MaterialServiceImpl.java:210-227 selectCategoryOptions），写侧守卫只校验「字典启用项」
--       （MaterialServiceImpl.java:572-584 assertCategoryValid）；sys_dict_data 无父级/层级列
--       （bory-common SysDictData.java 字段面），仓库内无任何分类层级表（全库 grep 无 material_category）。
--       未分类 = category_id 落 0 占位（MaterialServiceImpl.java:88-89、426-427），
--       统计与管控维度缺失：系统内既无「未分类多少」的出数端点，也无归类治理入口。
--       39% 未分类占比为台账对 aerps 现库的观测值，本脚本不代跑生产数（文末 [V5] 只读复核）。
-- 方案边界：分类存在性仍以字典为准，新表只承载层级（节点键 dict_code，物化路径 node_path
--       形如 /0/101/205/，惯例对齐地点档案 site.node_path）；具体业务分类清单与层级归属属
--       产品决策，本脚本不预置任何层级行，仅提供承载模型 + 端点 + 写侧守卫（服务层收口）。
-- 幂等：CREATE TABLE IF NOT EXISTS；菜单按钮权限 NOT EXISTS 守卫，可安全重放。
-- 执行前必须：DDL/DML 评审 + 生产执行前审批（runbooks/ddl-review-checklist.md）；
--       执行后按既有纪律用 deploy/scripts/register-migration.sh 登记 sys_schema_migration 账本。
-- 回滚：
--   DROP TABLE IF EXISTS material_category;
--   DELETE FROM sys_menu WHERE perms LIKE 'material:category:%';
-- 验证：文末只读 SELECT——[V1] 表存在；[V2] uk_dict_code / idx_node_path 就位；
--       [V3] material.category_id 语义不变（仍是字典 dict_code，本单不改主档）；
--       [V4] perms LIKE 'material:category:%' 应恰有 4 行按钮；[V5] 未分类占比现数复核。

-- ============================================================
-- 1) 物料分类层级表（字典分类之上的树形承载，零预置行）
-- ============================================================
CREATE TABLE IF NOT EXISTS `material_category` (
  `id` bigint NOT NULL COMMENT '主键（雪花ID）',
  `dict_code` bigint NOT NULL COMMENT '分类节点键（sys_dict_data.dict_code，字典 erp_material_category；即 material.category_id）',
  `parent_id` bigint NOT NULL DEFAULT 0 COMMENT '父节点 dict_code，根为 0',
  `node_path` varchar(255) NOT NULL COMMENT '物化路径，形如 /0/101/205/（路径段为 dict_code）',
  `node_level` int NOT NULL DEFAULT 1 COMMENT '树层级，从 1 开始，服务层封顶 4 级',
  `sort_order` int NOT NULL DEFAULT 0 COMMENT '同级排序号',
  `status` char(1) NOT NULL DEFAULT '0' COMMENT '状态（0启用 1停用，停用节点禁止挂入子级）',
  `del_flag` char(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除，删除仅回收层级不动字典）',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注（层级维护说明）',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_dict_code` (`dict_code`),
  KEY `idx_parent_id` (`parent_id`),
  KEY `idx_node_path` (`node_path`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='物料分类层级表（Q055/BORY-12-0128）';

-- ============================================================
-- 2) 按钮权限登记（挂在「物料档案」目录菜单 perms='material:info:list' 之下，沿用 Q052/Q053/Q054 口径）
-- ============================================================
INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '分类层级查询', m.`menu_id`, 14, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'material:category:list', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'material:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`parent_id` = m.`menu_id` AND x.`perms` = 'material:category:list')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '分类层级维护', m.`menu_id`, 15, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'material:category:edit', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'material:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`parent_id` = m.`menu_id` AND x.`perms` = 'material:category:edit')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '分类层级移除', m.`menu_id`, 16, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'material:category:remove', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'material:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`parent_id` = m.`menu_id` AND x.`perms` = 'material:category:remove')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '物料批量归类', m.`menu_id`, 17, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'material:category:assign', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'material:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`parent_id` = m.`menu_id` AND x.`perms` = 'material:category:assign')
LIMIT 1;

-- ============================================================
-- 后置只读校验
-- ============================================================
-- [V1] 表存在
SELECT TABLE_NAME, TABLE_COMMENT FROM information_schema.TABLES
 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'material_category';
-- [V2] 唯一键与索引就位：uk_dict_code 唯一；idx_parent_id / idx_node_path 普通
SELECT TABLE_NAME, INDEX_NAME, NON_UNIQUE, GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX) AS cols
  FROM information_schema.STATISTICS
 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'material_category'
 GROUP BY TABLE_NAME, INDEX_NAME, NON_UNIQUE;
-- [V3] material 主档未被本单改动（category_id 仍为 bigint 存字典 dict_code，0=未分类）
SELECT COLUMN_TYPE, IS_NULLABLE, COLUMN_DEFAULT, COLUMN_COMMENT FROM information_schema.COLUMNS
 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'material' AND COLUMN_NAME = 'category_id';
-- [V4] 按钮权限恰 4 行
SELECT menu_id, menu_name, perms FROM sys_menu WHERE perms LIKE 'material:category:%' ORDER BY perms;
-- [V5] 未分类占比现数复核（台账口径 39%，供治理收口比对；有效物料 del_flag='0'）
SELECT COUNT(*) AS total_materials,
       SUM(CASE WHEN category_id = 0 OR category_id IS NULL THEN 1 ELSE 0 END) AS unclassified,
       ROUND(100 * SUM(CASE WHEN category_id = 0 OR category_id IS NULL THEN 1 ELSE 0 END) / COUNT(*), 1) AS unclassified_pct
  FROM material WHERE del_flag = '0';
