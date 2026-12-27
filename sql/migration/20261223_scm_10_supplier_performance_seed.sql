-- ============================================================================
-- 20261223_scm_10_supplier_performance_seed.sql
-- BORY SCM G10 供应商绩效管理域初始化数据
--   1) sys_number_rule 编码规则
--      - SCM_SUPPLIER_PERFORMANCE_ASSESSMENT（5 片段，前缀 SCM-PA）
--      - SCM_SUPPLIER_PERFORMANCE_ADJUSTMENT（5 片段，前缀 SCM-PADJ）
--   2) 默认供应商绩效评价规则（1 条规则 + 5 个维度指标，合计权重 1）
--   3) sys_menu 供应商绩效权限按钮（12 项，默认不写 sys_role_menu）
--
-- 幂等：按固定主键 / 业务唯一键判存在，重复执行不产生重复行
-- 回滚（确认无业务引用后手工执行）：
--   DELETE FROM sys_number_rule_segment WHERE rule_id IN
--     (202612231100000031, 202612231100000032);
--   DELETE FROM sys_number_rule WHERE id IN
--     (202612231100000031, 202612231100000032);
--   DELETE FROM scm_supplier_performance_rule_item WHERE rule_id = 202612231200002001;
--   DELETE FROM scm_supplier_performance_rule WHERE id = 202612231200002001;
--   DELETE FROM sys_role_menu WHERE menu_id IN (SELECT menu_id FROM sys_menu
--     WHERE perms LIKE 'supplier:performance:%');
--   DELETE FROM sys_menu WHERE perms LIKE 'supplier:performance:%';
-- ============================================================================
SET NAMES utf8mb4;

-- ---------- 1) 业务编码规则 ----------
INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT 202612231100000031, 'SCM_SUPPLIER_PERFORMANCE_ASSESSMENT', 'SCM供应商绩效评价编码', 'SCM_SUPPLIER_PERFORMANCE_ASSESSMENT', 1, 100, NULL,
       'MONTHLY', 'GLOBAL', NULL, 1, 1, 6,
       NULL, 'EXPAND', NULL, NULL, 1, 'SCM-PA+yyyyMM+6位月流水（如 SCM-PA-202612-000001），后端生成不可修改',
       'admin', NOW(3), 'admin', NOW(3), '0'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule r WHERE r.rule_code = 'SCM_SUPPLIER_PERFORMANCE_ASSESSMENT');

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     format_pattern, segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value,
       x.format_pattern, x.segment_order, 1, x.remark, NOW(3)
FROM (
    SELECT 202612231100003101 AS id, 'SCM_SUPPLIER_PERFORMANCE_ASSESSMENT' AS rule_code, 'prefix' AS segment_code, '绩效评价编码前缀' AS segment_name,
           'FIXED' AS segment_type, 'SCM-PA' AS segment_value,
           NULL AS format_pattern, 1 AS segment_order, '固定前缀 SCM-PA' AS remark
    UNION ALL SELECT 202612231100003102, 'SCM_SUPPLIER_PERFORMANCE_ASSESSMENT', 'sep1', '分隔符', 'SEPARATOR', '-', NULL, 2, '分隔符 -'
    UNION ALL SELECT 202612231100003103, 'SCM_SUPPLIER_PERFORMANCE_ASSESSMENT', 'date', '绩效评价编码日期', 'DATE', NULL, 'yyyyMM', 3, '日期 yyyyMM'
    UNION ALL SELECT 202612231100003104, 'SCM_SUPPLIER_PERFORMANCE_ASSESSMENT', 'sep2', '分隔符', 'SEPARATOR', '-', NULL, 4, '分隔符 -'
    UNION ALL SELECT 202612231100003105, 'SCM_SUPPLIER_PERFORMANCE_ASSESSMENT', 'seq', '绩效评价编码月流水', 'SEQUENCE', NULL, NULL, 5, '6 位月流水'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id)
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_code = x.segment_code);

INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT 202612231100000032, 'SCM_SUPPLIER_PERFORMANCE_ADJUSTMENT', 'SCM供应商绩效调整编码', 'SCM_SUPPLIER_PERFORMANCE_ADJUSTMENT', 1, 100, NULL,
       'MONTHLY', 'GLOBAL', NULL, 1, 1, 6,
       NULL, 'EXPAND', NULL, NULL, 1, 'SCM-PADJ+yyyyMM+6位月流水（如 SCM-PADJ-202612-000001），后端生成不可修改',
       'admin', NOW(3), 'admin', NOW(3), '0'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule r WHERE r.rule_code = 'SCM_SUPPLIER_PERFORMANCE_ADJUSTMENT');

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     format_pattern, segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value,
       x.format_pattern, x.segment_order, 1, x.remark, NOW(3)
FROM (
    SELECT 202612231100003201 AS id, 'SCM_SUPPLIER_PERFORMANCE_ADJUSTMENT' AS rule_code, 'prefix' AS segment_code, '绩效调整编码前缀' AS segment_name,
           'FIXED' AS segment_type, 'SCM-PADJ' AS segment_value,
           NULL AS format_pattern, 1 AS segment_order, '固定前缀 SCM-PADJ' AS remark
    UNION ALL SELECT 202612231100003202, 'SCM_SUPPLIER_PERFORMANCE_ADJUSTMENT', 'sep1', '分隔符', 'SEPARATOR', '-', NULL, 2, '分隔符 -'
    UNION ALL SELECT 202612231100003203, 'SCM_SUPPLIER_PERFORMANCE_ADJUSTMENT', 'date', '绩效调整编码日期', 'DATE', NULL, 'yyyyMM', 3, '日期 yyyyMM'
    UNION ALL SELECT 202612231100003204, 'SCM_SUPPLIER_PERFORMANCE_ADJUSTMENT', 'sep2', '分隔符', 'SEPARATOR', '-', NULL, 4, '分隔符 -'
    UNION ALL SELECT 202612231100003205, 'SCM_SUPPLIER_PERFORMANCE_ADJUSTMENT', 'seq', '绩效调整编码月流水', 'SEQUENCE', NULL, NULL, 5, '6 位月流水'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id)
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_code = x.segment_code);

-- ---------- 2) 默认供应商绩效评价规则 ----------
INSERT INTO `scm_supplier_performance_rule`
    (`id`, `rule_code`, `rule_name`, `version_no`, `assessment_scope`, `business_scope_code`,
     `assessment_cycle`, `minimum_completeness`, `allow_partial_assessment`, `effective_at`,
     `expire_at`, `rule_status`, `description`, `created_by`, `created_at`)
SELECT 202612231200002001, 'SUPPLIER_DEFAULT_PERFORMANCE_RULE', '供应商默认绩效评价规则', 1,
       'SUPPLIER', 'ALL', 'QUARTERLY', 0.8000, 0, NOW(3), NULL, 'ACTIVE',
       '默认季度绩效评价规则，五维度权重合计1，缺失指标需复核且不按零分扣减', 1, NOW(3)
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `scm_supplier_performance_rule` r
                  WHERE r.`rule_code` = 'SUPPLIER_DEFAULT_PERFORMANCE_RULE' AND r.`version_no` = 1);

INSERT INTO `scm_supplier_performance_rule_item`
    (`id`, `rule_id`, `dimension_code`, `metric_code`, `metric_name`, `metric_weight`,
     `scoring_method`, `target_value`, `warning_threshold`, `qualified_threshold`,
     `excellent_threshold`, `data_source`, `source_metric_code`, `missing_strategy`,
     `is_enabled`, `sort_order`, `created_at`)
SELECT x.id, r.id, x.dimension_code, x.metric_code, x.metric_name, x.metric_weight,
       x.scoring_method, x.target_value, x.warning_threshold, x.qualified_threshold,
       x.excellent_threshold, x.data_source, x.source_metric_code, x.missing_strategy,
       1, x.sort_order, NOW(3)
FROM (
    SELECT 202612231200002101 AS id, 'QUALITY' AS dimension_code, 'QUALITY_PASS_RATE' AS metric_code,
           '来料批次合格率' AS metric_name, CAST(0.300000 AS DECIMAL(12,6)) AS metric_weight,
           'RATIO' AS scoring_method, CAST(0.98000000 AS DECIMAL(20,8)) AS target_value,
           CAST(0.85000000 AS DECIMAL(20,8)) AS warning_threshold,
           CAST(0.92000000 AS DECIMAL(20,8)) AS qualified_threshold,
           CAST(0.97000000 AS DECIMAL(20,8)) AS excellent_threshold,
           'QMS' AS data_source, 'QMS_LOT_PASS_RATE' AS source_metric_code,
           'REVIEW_REQUIRED' AS missing_strategy, 1 AS sort_order
    UNION ALL SELECT 202612231200002102, 'DELIVERY', 'ON_TIME_DELIVERY_RATE', '准时交付率',
           CAST(0.300000 AS DECIMAL(12,6)), 'RATIO', CAST(0.95000000 AS DECIMAL(20,8)),
           CAST(0.85000000 AS DECIMAL(20,8)), CAST(0.90000000 AS DECIMAL(20,8)),
           CAST(0.95000000 AS DECIMAL(20,8)), 'WMS', 'WMS_ON_TIME_DELIVERY_RATE',
           'REVIEW_REQUIRED', 2
    UNION ALL SELECT 202612231200002103, 'COST', 'PRICE_COMPETITIVENESS_SCORE', '价格竞争力评分',
           CAST(0.200000 AS DECIMAL(12,6)), 'SCORE', CAST(85.00000000 AS DECIMAL(20,8)),
           CAST(60.00000000 AS DECIMAL(20,8)), CAST(75.00000000 AS DECIMAL(20,8)),
           CAST(90.00000000 AS DECIMAL(20,8)), 'PUR', 'PUR_PRICE_COMPETITIVENESS',
           'REVIEW_REQUIRED', 3
    UNION ALL SELECT 202612231200002104, 'SERVICE', 'SERVICE_RESPONSE_SCORE', '服务响应评分',
           CAST(0.100000 AS DECIMAL(12,6)), 'SCORE', CAST(85.00000000 AS DECIMAL(20,8)),
           CAST(60.00000000 AS DECIMAL(20,8)), CAST(75.00000000 AS DECIMAL(20,8)),
           CAST(90.00000000 AS DECIMAL(20,8)), 'SCM', 'SCM_SERVICE_RESPONSE_SCORE',
           'REVIEW_REQUIRED', 4
    UNION ALL SELECT 202612231200002105, 'COOPERATION', 'COOPERATION_COMPLETION_RATE', '协作事项完成率',
           CAST(0.100000 AS DECIMAL(12,6)), 'RATIO', CAST(0.95000000 AS DECIMAL(20,8)),
           CAST(0.80000000 AS DECIMAL(20,8)), CAST(0.88000000 AS DECIMAL(20,8)),
           CAST(0.95000000 AS DECIMAL(20,8)), 'SCM', 'SCM_COOPERATION_COMPLETION_RATE',
           'REVIEW_REQUIRED', 5
) x
JOIN `scm_supplier_performance_rule` r ON r.`id` = 202612231200002001
WHERE NOT EXISTS (SELECT 1 FROM `scm_supplier_performance_rule_item` i WHERE i.`id` = x.id)
  AND NOT EXISTS (SELECT 1 FROM `scm_supplier_performance_rule_item` i
                  WHERE i.`rule_id` = r.id AND i.`metric_code` = x.metric_code);

-- ---------- 3) 供应商绩效权限按钮 ----------
INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '绩效规则列表', m.`menu_id`, 139, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:performance:rule:list', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:performance:rule:list')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '绩效规则查询', m.`menu_id`, 140, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:performance:rule:query', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:performance:rule:query')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '绩效规则新增', m.`menu_id`, 141, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:performance:rule:add', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:performance:rule:add')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '绩效规则启用', m.`menu_id`, 142, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:performance:rule:activate', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:performance:rule:activate')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '绩效评价列表', m.`menu_id`, 143, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:performance:assessment:list', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:performance:assessment:list')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '绩效评价查询', m.`menu_id`, 144, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:performance:assessment:query', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:performance:assessment:query')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '绩效评价新增', m.`menu_id`, 145, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:performance:assessment:add', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:performance:assessment:add')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '绩效评价确认', m.`menu_id`, 146, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:performance:assessment:confirm', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:performance:assessment:confirm')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '绩效评价作废', m.`menu_id`, 147, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:performance:assessment:void', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:performance:assessment:void')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '绩效调整列表', m.`menu_id`, 148, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:performance:adjustment:list', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:performance:adjustment:list')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '绩效调整新增', m.`menu_id`, 149, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:performance:adjustment:add', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:performance:adjustment:add')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '绩效调整审核', m.`menu_id`, 150, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:performance:adjustment:review', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:performance:adjustment:review')
LIMIT 1;
