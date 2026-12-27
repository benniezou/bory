-- 04_pm_sop_bridge_seed.sql（sql/pm，PM 交付物版本与 SOP 衔接增量种子，配合 03_pm_sop_bridge_v1_ddl.sql）
-- PM-SOP-BRIDGE / pm-spec §1.1、§2.2、§2.3、§8.2、§8.3、§9 C7：
--   字典 deliverable_source_type（NATIVE/REFERENCE）、deliverable_type 扩至 A03 十类、
--   deliverable_submit_status 六态、delivery_status 并入 WAIVED/HANDOVER 新值；
--   新增权限码菜单种子（交付物版本 submit/accept/waive/handover、任务SOP绑定 bind/query、
--   阶段门有条件通过单独授权 pm:gate:conditional）。
-- 执行库：aerps（主库 mysql 容器，127.0.0.1:3306）。
-- 幂等：字典按 dict_type / (dict_type, dict_value) NOT EXISTS 防重（照 02_pm_v1_dict_seed.sql 模式）；
--   菜单按 perms NOT EXISTS 防重、父节点以既有 perms='pm:deliverable:list'/'pm:task:list'/'pm:project:edit'
--   的菜单行定位（20261222_plm_menu_cleanup 后 C 菜单为 3933 项目交付物 / 3913 项目任务 / 3901 项目列表），
--   菜单 ID 自增不占固定号段。
-- 回滚：DELETE FROM sys_dict_data WHERE dict_type IN ('erp_pm_deliverable_source_type',
--         'erp_pm_deliverable_submit_status') OR (dict_type='erp_pm_deliverable_type' AND dict_value IN
--         ('DESIGN','BOM','SOP','TRANSFER')) OR (dict_type='erp_pm_delivery_status' AND dict_value IN
--         ('WAIVED','HANDOVER'));
--       DELETE FROM sys_dict_type WHERE dict_type IN ('erp_pm_deliverable_source_type','erp_pm_deliverable_submit_status');
--       DELETE FROM sys_menu WHERE perms IN ('pm:deliverable:submit','pm:deliverable:accept',
--         'pm:deliverable:waive','pm:deliverable:handover','pm:task:sop:bind','pm:task:sop:query','pm:gate:conditional');
-- 执行后：deploy/scripts/register-migration.sh sql/pm/04_pm_sop_bridge_seed.sql "PM 交付物版本与 SOP 衔接种子"。
--
-- @author bory @date 2026-12-27

SET NAMES utf8mb4;

-- ============ 1) sys_dict_type ============

INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875200001, '交付物来源归属', 'erp_pm_deliverable_source_type', '0', 'admin', NOW(), '', NULL, 'AUDIT-002 §5.1 成果权威归属二分' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pm_deliverable_source_type');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875200002, '交付物版本状态', 'erp_pm_deliverable_submit_status', '0', 'admin', NOW(), '', NULL, 'A03 六态终值语义(pm-spec §2.2)；SUPERSEDED 派生展示不落库(PM-G53)' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pm_deliverable_submit_status');

-- ============ 2) sys_dict_data：deliverable_source_type 二分 ============

INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875200101, 1, 'PM原生文件', 'NATIVE', 'erp_pm_deliverable_source_type', '', 'primary', 'Y', '0', 'admin', NOW(), '', NULL, '存 file_id+file_version_id+content_hash；authority_* 全空(校验②)' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_deliverable_source_type' AND `dict_value` = 'NATIVE');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875200102, 2, '专业模块权威引用', 'REFERENCE', 'erp_pm_deliverable_source_type', '', 'warning', 'N', '0', 'admin', NOW(), '', NULL, 'authority 三项齐且 file_id 空(校验③)；禁存附件副本' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_deliverable_source_type' AND `dict_value` = 'REFERENCE');

-- ============ 3) sys_dict_data：deliverable_type 扩至 A03 十类（§9 C7） ============
-- 既有六类 DOCUMENT/DRAWING/SAMPLE/REPORT/SOFTWARE/OTHER 已在 02_pm_v1_dict_seed.sql 收录，
-- 本批补 DESIGN/BOM/SOP/TRANSFER 四类达成十类；OTHER 保留为存量归并兜底值。
-- 九类→十类归并注记（AUDIT-002 九类产出物表）：图纸→DRAWING、BOM→BOM、SOP→SOP、
-- QMS 检验记录→REPORT、EAM 资产履历→TRANSFER、PM 需求→DESIGN、样机→SAMPLE、
-- 文档→DOCUMENT、软件→SOFTWARE。

INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875200111, 7, '方案设计', 'DESIGN', 'erp_pm_deliverable_type', '', 'primary', 'N', '0', 'admin', NOW(), '', NULL, 'A03 十类之一；九类表 PM需求类归并至此' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_deliverable_type' AND `dict_value` = 'DESIGN');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875200112, 8, 'BOM 清单', 'BOM', 'erp_pm_deliverable_type', '', 'success', 'N', '0', 'admin', NOW(), '', NULL, 'A03 十类之一；REFERENCE 权威模块 MATERIAL_BOM' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_deliverable_type' AND `dict_value` = 'BOM');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875200113, 9, '作业标准书', 'SOP', 'erp_pm_deliverable_type', '', 'info', 'N', '0', 'admin', NOW(), '', NULL, 'A03 十类之一；REFERENCE 权威模块 SOP，锁版走 sop_version_id(基线冻结时机)' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_deliverable_type' AND `dict_value` = 'SOP');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875200114, 10, '移交资料', 'TRANSFER', 'erp_pm_deliverable_type', '', 'warning', 'N', '0', 'admin', NOW(), '', NULL, 'A03 十类之一(DESIGN…TRANSFER 序列终值)；九类表 EAM资产履历归并至此' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_deliverable_type' AND `dict_value` = 'TRANSFER');

-- ============ 4) sys_dict_data：版本状态六态（A03 字面，冲突 C4 采用值） ============

INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875200121, 1, '草稿', 'DRAFT', 'erp_pm_deliverable_submit_status', '', 'info', 'Y', '0', 'admin', NOW(), '', NULL, '可作工作参考，不得作正式验收依据(A03 §十三准入矩阵)' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_deliverable_submit_status' AND `dict_value` = 'DRAFT');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875200122, 2, '已提交', 'SUBMITTED', 'erp_pm_deliverable_submit_status', '', 'primary', 'N', '0', 'admin', NOW(), '', NULL, '可用于预览，不允许作为阶段门/结项依据' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_deliverable_submit_status' AND `dict_value` = 'SUBMITTED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875200123, 3, '评审中', 'UNDER_REVIEW', 'erp_pm_deliverable_submit_status', '', 'warning', 'N', '0', 'admin', NOW(), '', NULL, '可用于评审准备，不作为最终通过依据(AUDIT-002 旧字面 REVIEWING，取 A03 值)' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_deliverable_submit_status' AND `dict_value` = 'UNDER_REVIEW');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875200124, 4, '已验收', 'ACCEPTED', 'erp_pm_deliverable_submit_status', '', 'success', 'N', '0', 'admin', NOW(), '', NULL, '允许正式验收/结项依据(需确认当前有效性)；content_hash 禁改(校验④)；被替代为派生展示' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_deliverable_submit_status' AND `dict_value` = 'ACCEPTED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875200125, 5, '已驳回', 'REJECTED', 'erp_pm_deliverable_submit_status', '', 'danger', 'N', '0', 'admin', NOW(), '', NULL, '仅供历史追溯' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_deliverable_submit_status' AND `dict_value` = 'REJECTED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875200126, 6, '已撤回', 'WITHDRAWN', 'erp_pm_deliverable_submit_status', '', 'info', 'N', '0', 'admin', NOW(), '', NULL, '仅供历史追溯(AUDIT-002 旧字面 OBSOLETE，取 A03 值；作废语义由主档 OBSOLETE 承载)' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_deliverable_submit_status' AND `dict_value` = 'WITHDRAWN');

-- ============ 5) sys_dict_data：delivery_status 并入 WAIVED/HANDOVER（§2.3 PM-G56，不新增第三状态字段） ============

INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875200131, 6, '已豁免', 'WAIVED', 'erp_pm_delivery_status', '', 'info', 'N', '0', 'admin', NOW(), '', NULL, '经批准豁免(PM-T40)，≠作废/取消；豁免必须留原因且经 pm:deliverable:waive 授权' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_delivery_status' AND `dict_value` = 'WAIVED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875200132, 7, '已移交', 'HANDOVER', 'erp_pm_delivery_status', '', 'success', 'N', '0', 'admin', NOW(), '', NULL, '移交完成(不变量二：HANDOVER 后版本 frozen_flag=1，禁再提交新版)' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_delivery_status' AND `dict_value` = 'HANDOVER');

-- ============ 6) sys_menu：交付物版本按钮权限（挂 C 菜单 pm:deliverable:list 之下） ============

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '交付物版本提交', m.`menu_id`, 8, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:deliverable:submit', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'pm:deliverable:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'pm:deliverable:submit')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '交付物版本验收', m.`menu_id`, 9, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:deliverable:accept', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'pm:deliverable:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'pm:deliverable:accept')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '交付物豁免', m.`menu_id`, 10, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:deliverable:waive', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'pm:deliverable:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'pm:deliverable:waive')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '交付物移交', m.`menu_id`, 11, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:deliverable:handover', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'pm:deliverable:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'pm:deliverable:handover')
LIMIT 1;

-- ============ 7) sys_menu：任务-SOP 绑定按钮权限（挂 C 菜单 pm:task:list 之下） ============

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '任务SOP绑定', m.`menu_id`, 10, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:task:sop:bind', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'pm:task:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'pm:task:sop:bind')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '任务SOP绑定查询', m.`menu_id`, 11, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:task:sop:query', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'pm:task:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'pm:task:sop:query')
LIMIT 1;

-- ============ 8) sys_menu：阶段门有条件通过单独授权（挂项目列表 C 菜单之下） ============
-- worst-wins P0 修复（pm-spec §5）：CONDITIONAL_PASS 提交在校验落地前视为高风险操作，
-- 需 pm:gate:conditional 单独授权（不复用 pm:project:edit）。

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '阶段门有条件通过', f.`parent_id`, 9, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:gate:conditional', '#', 'admin', NOW()
FROM `sys_menu` f
WHERE f.`perms` = 'pm:project:edit' AND f.`menu_type` = 'F'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'pm:gate:conditional')
ORDER BY f.`menu_id`
LIMIT 1;

-- 只读后置校验：字典与权限码登记齐备。
SELECT dict_type, COUNT(*) AS cnt FROM sys_dict_data
 WHERE dict_type IN ('erp_pm_deliverable_source_type','erp_pm_deliverable_submit_status','erp_pm_delivery_status')
 GROUP BY dict_type;
SELECT menu_id, menu_name, parent_id, perms FROM sys_menu
 WHERE perms IN ('pm:deliverable:submit','pm:deliverable:accept','pm:deliverable:waive',
                 'pm:deliverable:handover','pm:task:sop:bind','pm:task:sop:query','pm:gate:conditional');
