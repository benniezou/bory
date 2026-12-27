-- ============================================================================
-- 20261223_scm_11_supplier_management_strategy_allocation_seed.sql
-- BORY SCM G11 供应商管理等级、标签、采购策略及采购份额初始化数据
--   1) sys_number_rule 编码规则
--      - SCM_SUPPLIER_MANAGEMENT_LEVEL_CHANGE（5 片段，前缀 SCM-MLC）
--      - SCM_SUPPLIER_PURCHASE_STRATEGY（5 片段，前缀 SCM-PS）
--      - SCM_SUPPLIER_PURCHASE_ALLOCATION_POLICY（5 片段，前缀 SCM-PAP）
--   2) 默认供应商管理标签（6 条，ACTIVE）
--   3) sys_menu 管理等级/标签/采购策略/采购份额权限按钮（27 项，默认不写 sys_role_menu）
--
-- 幂等：按固定主键 / 业务唯一键判存在，重复执行不产生重复行
-- 回滚（确认无业务引用后手工执行）：
--   DELETE FROM sys_number_rule_segment WHERE rule_id IN
--     (202612231100000033, 202612231100000034, 202612231100000035);
--   DELETE FROM sys_number_rule WHERE id IN
--     (202612231100000033, 202612231100000034, 202612231100000035);
--   DELETE FROM scm_supplier_management_tag WHERE id IN
--     (202612231200003001, 202612231200003002, 202612231200003003,
--      202612231200003004, 202612231200003005, 202612231200003006);
--   DELETE FROM sys_role_menu WHERE menu_id IN (SELECT menu_id FROM sys_menu
--     WHERE perms LIKE 'supplier:management:%' OR perms LIKE 'supplier:strategy:%'
--       OR perms LIKE 'supplier:allocation:%');
--   DELETE FROM sys_menu WHERE perms LIKE 'supplier:management:%'
--     OR perms LIKE 'supplier:strategy:%' OR perms LIKE 'supplier:allocation:%';
-- ============================================================================
SET NAMES utf8mb4;

-- ---------- 1) 业务编码规则 ----------
INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT 202612231100000033, 'SCM_SUPPLIER_MANAGEMENT_LEVEL_CHANGE', 'SCM供应商管理等级变更编码', 'SCM_SUPPLIER_MANAGEMENT_LEVEL_CHANGE', 1, 100, NULL,
       'MONTHLY', 'GLOBAL', NULL, 1, 1, 6,
       NULL, 'EXPAND', NULL, NULL, 1, 'SCM-MLC+yyyyMM+6位月流水（如 SCM-MLC-202612-000001），后端生成不可修改',
       'admin', NOW(3), 'admin', NOW(3), '0'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule r WHERE r.rule_code = 'SCM_SUPPLIER_MANAGEMENT_LEVEL_CHANGE');

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     format_pattern, segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value,
       x.format_pattern, x.segment_order, 1, x.remark, NOW(3)
FROM (
    SELECT 202612231100003301 AS id, 'SCM_SUPPLIER_MANAGEMENT_LEVEL_CHANGE' AS rule_code, 'prefix' AS segment_code, '管理等级变更编码前缀' AS segment_name,
           'FIXED' AS segment_type, 'SCM-MLC' AS segment_value,
           NULL AS format_pattern, 1 AS segment_order, '固定前缀 SCM-MLC' AS remark
    UNION ALL SELECT 202612231100003302, 'SCM_SUPPLIER_MANAGEMENT_LEVEL_CHANGE', 'sep1', '分隔符', 'SEPARATOR', '-', NULL, 2, '分隔符 -'
    UNION ALL SELECT 202612231100003303, 'SCM_SUPPLIER_MANAGEMENT_LEVEL_CHANGE', 'date', '管理等级变更编码日期', 'DATE', NULL, 'yyyyMM', 3, '日期 yyyyMM'
    UNION ALL SELECT 202612231100003304, 'SCM_SUPPLIER_MANAGEMENT_LEVEL_CHANGE', 'sep2', '分隔符', 'SEPARATOR', '-', NULL, 4, '分隔符 -'
    UNION ALL SELECT 202612231100003305, 'SCM_SUPPLIER_MANAGEMENT_LEVEL_CHANGE', 'seq', '管理等级变更编码月流水', 'SEQUENCE', NULL, NULL, 5, '6 位月流水'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id)
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_code = x.segment_code);

INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT 202612231100000034, 'SCM_SUPPLIER_PURCHASE_STRATEGY', 'SCM供应商采购策略编码', 'SCM_SUPPLIER_PURCHASE_STRATEGY', 1, 100, NULL,
       'MONTHLY', 'GLOBAL', NULL, 1, 1, 6,
       NULL, 'EXPAND', NULL, NULL, 1, 'SCM-PS+yyyyMM+6位月流水（如 SCM-PS-202612-000001），后端生成不可修改',
       'admin', NOW(3), 'admin', NOW(3), '0'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule r WHERE r.rule_code = 'SCM_SUPPLIER_PURCHASE_STRATEGY');

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     format_pattern, segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value,
       x.format_pattern, x.segment_order, 1, x.remark, NOW(3)
FROM (
    SELECT 202612231100003401 AS id, 'SCM_SUPPLIER_PURCHASE_STRATEGY' AS rule_code, 'prefix' AS segment_code, '采购策略编码前缀' AS segment_name,
           'FIXED' AS segment_type, 'SCM-PS' AS segment_value,
           NULL AS format_pattern, 1 AS segment_order, '固定前缀 SCM-PS' AS remark
    UNION ALL SELECT 202612231100003402, 'SCM_SUPPLIER_PURCHASE_STRATEGY', 'sep1', '分隔符', 'SEPARATOR', '-', NULL, 2, '分隔符 -'
    UNION ALL SELECT 202612231100003403, 'SCM_SUPPLIER_PURCHASE_STRATEGY', 'date', '采购策略编码日期', 'DATE', NULL, 'yyyyMM', 3, '日期 yyyyMM'
    UNION ALL SELECT 202612231100003404, 'SCM_SUPPLIER_PURCHASE_STRATEGY', 'sep2', '分隔符', 'SEPARATOR', '-', NULL, 4, '分隔符 -'
    UNION ALL SELECT 202612231100003405, 'SCM_SUPPLIER_PURCHASE_STRATEGY', 'seq', '采购策略编码月流水', 'SEQUENCE', NULL, NULL, 5, '6 位月流水'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id)
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_code = x.segment_code);

INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT 202612231100000035, 'SCM_SUPPLIER_PURCHASE_ALLOCATION_POLICY', 'SCM供应商采购份额策略编码', 'SCM_SUPPLIER_PURCHASE_ALLOCATION_POLICY', 1, 100, NULL,
       'MONTHLY', 'GLOBAL', NULL, 1, 1, 6,
       NULL, 'EXPAND', NULL, NULL, 1, 'SCM-PAP+yyyyMM+6位月流水（如 SCM-PAP-202612-000001），后端生成不可修改',
       'admin', NOW(3), 'admin', NOW(3), '0'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule r WHERE r.rule_code = 'SCM_SUPPLIER_PURCHASE_ALLOCATION_POLICY');

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     format_pattern, segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value,
       x.format_pattern, x.segment_order, 1, x.remark, NOW(3)
FROM (
    SELECT 202612231100003501 AS id, 'SCM_SUPPLIER_PURCHASE_ALLOCATION_POLICY' AS rule_code, 'prefix' AS segment_code, '采购份额策略编码前缀' AS segment_name,
           'FIXED' AS segment_type, 'SCM-PAP' AS segment_value,
           NULL AS format_pattern, 1 AS segment_order, '固定前缀 SCM-PAP' AS remark
    UNION ALL SELECT 202612231100003502, 'SCM_SUPPLIER_PURCHASE_ALLOCATION_POLICY', 'sep1', '分隔符', 'SEPARATOR', '-', NULL, 2, '分隔符 -'
    UNION ALL SELECT 202612231100003503, 'SCM_SUPPLIER_PURCHASE_ALLOCATION_POLICY', 'date', '采购份额策略编码日期', 'DATE', NULL, 'yyyyMM', 3, '日期 yyyyMM'
    UNION ALL SELECT 202612231100003504, 'SCM_SUPPLIER_PURCHASE_ALLOCATION_POLICY', 'sep2', '分隔符', 'SEPARATOR', '-', NULL, 4, '分隔符 -'
    UNION ALL SELECT 202612231100003505, 'SCM_SUPPLIER_PURCHASE_ALLOCATION_POLICY', 'seq', '采购份额策略编码月流水', 'SEQUENCE', NULL, NULL, 5, '6 位月流水'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id)
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_code = x.segment_code);

-- ---------- 2) 默认供应商管理标签 ----------
INSERT INTO `scm_supplier_management_tag`
    (`id`, `tag_code`, `tag_name`, `tag_category`, `description`, `status`, `sort_order`, `created_at`)
SELECT x.id, x.tag_code, x.tag_name, 'MANAGEMENT', x.description, 'ACTIVE', x.sort_order, NOW(3)
FROM (
    SELECT 202612231200003001 AS id, 'ALTERNATIVE' AS tag_code, '备选供应商' AS tag_name,
           '可作为备选来源的供应商' AS description, 1 AS sort_order
    UNION ALL SELECT 202612231200003002, 'OBSERVATION', '观察供应商', '需持续观察表现的供应商', 2
    UNION ALL SELECT 202612231200003003, 'SPECIAL_SUPPORT', '重点扶持', '需要重点扶持与培育的供应商', 3
    UNION ALL SELECT 202612231200003004, 'SINGLE_SOURCE', '单一来源', '当前为单一来源的供应商', 4
    UNION ALL SELECT 202612231200003005, 'STRATEGIC_PROJECT', '战略项目', '参与战略项目的供应商', 5
    UNION ALL SELECT 202612231200003006, 'HIGH_DEPENDENCY', '高依赖供应商', '供应依赖度较高的供应商', 6
) x
WHERE NOT EXISTS (SELECT 1 FROM `scm_supplier_management_tag` t WHERE t.`tag_code` = x.tag_code)
  AND NOT EXISTS (SELECT 1 FROM `scm_supplier_management_tag` t WHERE t.`id` = x.id);

-- ---------- 3) 管理与采购策略权限按钮 ----------
INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '管理等级列表', m.`menu_id`, 151, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:management:level:list', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:management:level:list')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '管理等级查询', m.`menu_id`, 152, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:management:level:query', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:management:level:query')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '管理标签列表', m.`menu_id`, 153, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:management:tag:list', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:management:tag:list')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '管理标签新增', m.`menu_id`, 154, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:management:tag:add', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:management:tag:add')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '供应商标签分配', m.`menu_id`, 155, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:management:tag:assign', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:management:tag:assign')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '标签关系列表', m.`menu_id`, 156, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:management:tag:relation:list', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:management:tag:relation:list')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '标签关系结束', m.`menu_id`, 157, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:management:tag:relation:end', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:management:tag:relation:end')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '管理等级变更列表', m.`menu_id`, 158, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:management:change:list', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:management:change:list')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '管理等级变更查询', m.`menu_id`, 159, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:management:change:query', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:management:change:query')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '管理等级变更新增', m.`menu_id`, 160, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:management:change:add', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:management:change:add')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '管理等级变更审批', m.`menu_id`, 161, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:management:change:approve', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:management:change:approve')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '管理等级变更驳回', m.`menu_id`, 162, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:management:change:reject', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:management:change:reject')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '采购策略列表', m.`menu_id`, 163, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:strategy:list', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:strategy:list')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '采购策略查询', m.`menu_id`, 164, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:strategy:query', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:strategy:query')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '采购策略新增', m.`menu_id`, 165, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:strategy:add', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:strategy:add')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '采购策略版本列表', m.`menu_id`, 166, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:strategy:version:list', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:strategy:version:list')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '采购策略版本查询', m.`menu_id`, 167, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:strategy:version:query', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:strategy:version:query')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '采购策略版本新增', m.`menu_id`, 168, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:strategy:version:add', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:strategy:version:add')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '采购策略版本发布', m.`menu_id`, 169, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:strategy:version:publish', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:strategy:version:publish')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '采购策略解析', m.`menu_id`, 170, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:strategy:resolve', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:strategy:resolve')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '份额策略列表', m.`menu_id`, 171, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:allocation:policy:list', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:allocation:policy:list')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '份额策略查询', m.`menu_id`, 172, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:allocation:policy:query', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:allocation:policy:query')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '份额策略新增', m.`menu_id`, 173, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:allocation:policy:add', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:allocation:policy:add')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '份额策略版本列表', m.`menu_id`, 174, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:allocation:version:list', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:allocation:version:list')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '份额策略版本查询', m.`menu_id`, 175, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:allocation:version:query', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:allocation:version:query')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '份额策略版本新增', m.`menu_id`, 176, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:allocation:version:add', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:allocation:version:add')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '份额策略版本发布', m.`menu_id`, 177, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:allocation:version:publish', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:allocation:version:publish')
LIMIT 1;
