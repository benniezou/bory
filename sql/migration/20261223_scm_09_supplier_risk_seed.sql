-- ============================================================================
-- 20261223_scm_09_supplier_risk_seed.sql
-- BORY SCM G09 供应商风险管理域初始化数据
--   1) sys_number_rule 编码规则
--      - SCM_SUPPLIER_RISK_ASSESSMENT（5 片段，前缀 SCM-RA）
--      - SCM_SUPPLIER_RISK_EVENT（5 片段，前缀 SCM-RE）
--      - SCM_SUPPLIER_SUSPENSION（5 片段，前缀 SCM-SP）
--      - SCM_SUPPLIER_BUSINESS_RESTRICTION（5 片段，前缀 SCM-BR）
--      - SCM_SUPPLIER_PURCHASE_IMPACT（5 片段，前缀 SCM-PI）
--   2) 默认供应商风险评分规则（1 条规则 + 6 个维度指标）
--   3) 默认风险硬触发规则（5 条，版本 1，ACTIVE）
--   4) sys_menu 供应商风险权限按钮（37 项，默认不写 sys_role_menu）
--
-- 幂等：按固定主键 / 业务唯一键判存在，重复执行不产生重复行
-- 回滚（确认无业务引用后手工执行）：
--   DELETE FROM sys_number_rule_segment WHERE rule_id IN
--     (202612231100000021, 202612231100000022, 202612231100000023,
--      202612231100000024, 202612231100000025);
--   DELETE FROM sys_number_rule WHERE id IN
--     (202612231100000021, 202612231100000022, 202612231100000023,
--      202612231100000024, 202612231100000025);
--   DELETE FROM scm_supplier_risk_rule_item WHERE rule_id = 202612231200000001;
--   DELETE FROM scm_supplier_risk_rule WHERE id = 202612231200000001;
--   DELETE FROM scm_supplier_risk_hard_trigger_rule WHERE id IN
--     (202612231200001001, 202612231200001002, 202612231200001003,
--      202612231200001004, 202612231200001005);
--   DELETE FROM sys_role_menu WHERE menu_id IN (SELECT menu_id FROM sys_menu
--     WHERE perms LIKE 'supplier:risk:%');
--   DELETE FROM sys_menu WHERE perms LIKE 'supplier:risk:%';
-- ============================================================================
SET NAMES utf8mb4;

-- ---------- 1) 业务编码规则 ----------
INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT 202612231100000021, 'SCM_SUPPLIER_RISK_ASSESSMENT', 'SCM供应商风险评估编码', 'SCM_SUPPLIER_RISK_ASSESSMENT', 1, 100, NULL,
       'MONTHLY', 'GLOBAL', NULL, 1, 1, 6,
       NULL, 'EXPAND', NULL, NULL, 1, 'SCM-RA+yyyyMM+6位月流水（如 SCM-RA-202612-000001），后端生成不可修改',
       'admin', NOW(3), 'admin', NOW(3), '0'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule r WHERE r.rule_code = 'SCM_SUPPLIER_RISK_ASSESSMENT');

INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT 202612231100000022, 'SCM_SUPPLIER_RISK_EVENT', 'SCM供应商风险事件编码', 'SCM_SUPPLIER_RISK_EVENT', 1, 100, NULL,
       'MONTHLY', 'GLOBAL', NULL, 1, 1, 6,
       NULL, 'EXPAND', NULL, NULL, 1, 'SCM-RE+yyyyMM+6位月流水（如 SCM-RE-202612-000001），后端生成不可修改',
       'admin', NOW(3), 'admin', NOW(3), '0'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule r WHERE r.rule_code = 'SCM_SUPPLIER_RISK_EVENT');

INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT 202612231100000023, 'SCM_SUPPLIER_SUSPENSION', 'SCM供应商暂停编码', 'SCM_SUPPLIER_SUSPENSION', 1, 100, NULL,
       'MONTHLY', 'GLOBAL', NULL, 1, 1, 6,
       NULL, 'EXPAND', NULL, NULL, 1, 'SCM-SP+yyyyMM+6位月流水（如 SCM-SP-202612-000001），后端生成不可修改',
       'admin', NOW(3), 'admin', NOW(3), '0'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule r WHERE r.rule_code = 'SCM_SUPPLIER_SUSPENSION');

INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT 202612231100000024, 'SCM_SUPPLIER_BUSINESS_RESTRICTION', 'SCM供应商业务限制编码', 'SCM_SUPPLIER_BUSINESS_RESTRICTION', 1, 100, NULL,
       'MONTHLY', 'GLOBAL', NULL, 1, 1, 6,
       NULL, 'EXPAND', NULL, NULL, 1, 'SCM-BR+yyyyMM+6位月流水（如 SCM-BR-202612-000001），后端生成不可修改',
       'admin', NOW(3), 'admin', NOW(3), '0'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule r WHERE r.rule_code = 'SCM_SUPPLIER_BUSINESS_RESTRICTION');

INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT 202612231100000025, 'SCM_SUPPLIER_PURCHASE_IMPACT', 'SCM供应商采购影响编码', 'SCM_SUPPLIER_PURCHASE_IMPACT', 1, 100, NULL,
       'MONTHLY', 'GLOBAL', NULL, 1, 1, 6,
       NULL, 'EXPAND', NULL, NULL, 1, 'SCM-PI+yyyyMM+6位月流水（如 SCM-PI-202612-000001），后端生成不可修改',
       'admin', NOW(3), 'admin', NOW(3), '0'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule r WHERE r.rule_code = 'SCM_SUPPLIER_PURCHASE_IMPACT');

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     format_pattern, segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value,
       x.format_pattern, x.segment_order, 1, x.remark, NOW(3)
FROM (
    SELECT 202612231100002101 AS id, 'SCM_SUPPLIER_RISK_ASSESSMENT' AS rule_code, 'prefix' AS segment_code, '风险评估编码前缀' AS segment_name,
           'FIXED' AS segment_type, 'SCM-RA' AS segment_value,
           NULL AS format_pattern, 1 AS segment_order, '固定前缀 SCM-RA' AS remark
    UNION ALL SELECT 202612231100002102, 'SCM_SUPPLIER_RISK_ASSESSMENT', 'sep1', '分隔符', 'SEPARATOR', '-', NULL, 2, '分隔符 -'
    UNION ALL SELECT 202612231100002103, 'SCM_SUPPLIER_RISK_ASSESSMENT', 'date', '风险评估编码日期', 'DATE', NULL, 'yyyyMM', 3, '日期 yyyyMM'
    UNION ALL SELECT 202612231100002104, 'SCM_SUPPLIER_RISK_ASSESSMENT', 'sep2', '分隔符', 'SEPARATOR', '-', NULL, 4, '分隔符 -'
    UNION ALL SELECT 202612231100002105, 'SCM_SUPPLIER_RISK_ASSESSMENT', 'seq', '风险评估编码月流水', 'SEQUENCE', NULL, NULL, 5, '6 位月流水'
    UNION ALL SELECT 202612231100002201, 'SCM_SUPPLIER_RISK_EVENT', 'prefix', '风险事件编码前缀', 'FIXED', 'SCM-RE', NULL, 1, '固定前缀 SCM-RE'
    UNION ALL SELECT 202612231100002202, 'SCM_SUPPLIER_RISK_EVENT', 'sep1', '分隔符', 'SEPARATOR', '-', NULL, 2, '分隔符 -'
    UNION ALL SELECT 202612231100002203, 'SCM_SUPPLIER_RISK_EVENT', 'date', '风险事件编码日期', 'DATE', NULL, 'yyyyMM', 3, '日期 yyyyMM'
    UNION ALL SELECT 202612231100002204, 'SCM_SUPPLIER_RISK_EVENT', 'sep2', '分隔符', 'SEPARATOR', '-', NULL, 4, '分隔符 -'
    UNION ALL SELECT 202612231100002205, 'SCM_SUPPLIER_RISK_EVENT', 'seq', '风险事件编码月流水', 'SEQUENCE', NULL, NULL, 5, '6 位月流水'
    UNION ALL SELECT 202612231100002301, 'SCM_SUPPLIER_SUSPENSION', 'prefix', '供应商暂停编码前缀', 'FIXED', 'SCM-SP', NULL, 1, '固定前缀 SCM-SP'
    UNION ALL SELECT 202612231100002302, 'SCM_SUPPLIER_SUSPENSION', 'sep1', '分隔符', 'SEPARATOR', '-', NULL, 2, '分隔符 -'
    UNION ALL SELECT 202612231100002303, 'SCM_SUPPLIER_SUSPENSION', 'date', '供应商暂停编码日期', 'DATE', NULL, 'yyyyMM', 3, '日期 yyyyMM'
    UNION ALL SELECT 202612231100002304, 'SCM_SUPPLIER_SUSPENSION', 'sep2', '分隔符', 'SEPARATOR', '-', NULL, 4, '分隔符 -'
    UNION ALL SELECT 202612231100002305, 'SCM_SUPPLIER_SUSPENSION', 'seq', '供应商暂停编码月流水', 'SEQUENCE', NULL, NULL, 5, '6 位月流水'
    UNION ALL SELECT 202612231100002401, 'SCM_SUPPLIER_BUSINESS_RESTRICTION', 'prefix', '业务限制编码前缀', 'FIXED', 'SCM-BR', NULL, 1, '固定前缀 SCM-BR'
    UNION ALL SELECT 202612231100002402, 'SCM_SUPPLIER_BUSINESS_RESTRICTION', 'sep1', '分隔符', 'SEPARATOR', '-', NULL, 2, '分隔符 -'
    UNION ALL SELECT 202612231100002403, 'SCM_SUPPLIER_BUSINESS_RESTRICTION', 'date', '业务限制编码日期', 'DATE', NULL, 'yyyyMM', 3, '日期 yyyyMM'
    UNION ALL SELECT 202612231100002404, 'SCM_SUPPLIER_BUSINESS_RESTRICTION', 'sep2', '分隔符', 'SEPARATOR', '-', NULL, 4, '分隔符 -'
    UNION ALL SELECT 202612231100002405, 'SCM_SUPPLIER_BUSINESS_RESTRICTION', 'seq', '业务限制编码月流水', 'SEQUENCE', NULL, NULL, 5, '6 位月流水'
    UNION ALL SELECT 202612231100002501, 'SCM_SUPPLIER_PURCHASE_IMPACT', 'prefix', '采购影响编码前缀', 'FIXED', 'SCM-PI', NULL, 1, '固定前缀 SCM-PI'
    UNION ALL SELECT 202612231100002502, 'SCM_SUPPLIER_PURCHASE_IMPACT', 'sep1', '分隔符', 'SEPARATOR', '-', NULL, 2, '分隔符 -'
    UNION ALL SELECT 202612231100002503, 'SCM_SUPPLIER_PURCHASE_IMPACT', 'date', '采购影响编码日期', 'DATE', NULL, 'yyyyMM', 3, '日期 yyyyMM'
    UNION ALL SELECT 202612231100002504, 'SCM_SUPPLIER_PURCHASE_IMPACT', 'sep2', '分隔符', 'SEPARATOR', '-', NULL, 4, '分隔符 -'
    UNION ALL SELECT 202612231100002505, 'SCM_SUPPLIER_PURCHASE_IMPACT', 'seq', '采购影响编码月流水', 'SEQUENCE', NULL, NULL, 5, '6 位月流水'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id)
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_code = x.segment_code);

-- ---------- 2) 默认供应商风险评分规则 ----------
INSERT INTO `scm_supplier_risk_rule`
    (`id`, `rule_code`, `rule_name`, `version_no`, `assessment_scope`, `effective_at`, `expire_at`,
     `low_max_score`, `medium_max_score`, `high_max_score`, `critical_min_score`, `rule_status`, `created_at`)
SELECT 202612231200000001, 'SUPPLIER_DEFAULT_RISK_RULE', '供应商默认风险评分规则', 1, 'SUPPLIER',
       NOW(3), NULL, 24.00, 49.00, 74.00, 75.00, 'ACTIVE', NOW(3)
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `scm_supplier_risk_rule` r
                  WHERE r.`rule_code` = 'SUPPLIER_DEFAULT_RISK_RULE' AND r.`version_no` = 1);

INSERT INTO `scm_supplier_risk_rule_item`
    (`id`, `rule_id`, `dimension_code`, `metric_code`, `metric_name`, `weight`, `scoring_method`,
     `threshold_config`, `data_source`, `source_metric_code`, `missing_strategy`, `is_enabled`, `sort_order`)
SELECT x.id, r.id, x.dimension_code, x.metric_code, x.metric_name, x.weight, x.scoring_method,
       NULL, x.data_source, NULL, x.missing_strategy, 1, x.sort_order
FROM (
    SELECT 202612231200000101 AS id, 'COMPLIANCE' AS dimension_code, 'COMPLIANCE_SCORE' AS metric_code,
           '合规评分' AS metric_name, CAST(0.2000 AS DECIMAL(10,4)) AS weight, 'SCORE' AS scoring_method,
           'QMS' AS data_source, 'REVIEW_REQUIRED' AS missing_strategy, 1 AS sort_order
    UNION ALL SELECT 202612231200000102, 'QUALITY', 'QUALITY_SCORE', '质量表现评分', CAST(0.2500 AS DECIMAL(10,4)), 'SCORE', 'QMS', 'REVIEW_REQUIRED', 2
    UNION ALL SELECT 202612231200000103, 'DELIVERY', 'DELIVERY_SCORE', '交付表现评分', CAST(0.2000 AS DECIMAL(10,4)), 'SCORE', 'WMS', 'REVIEW_REQUIRED', 3
    UNION ALL SELECT 202612231200000104, 'FINANCIAL', 'FINANCIAL_SCORE', '财务风险评分', CAST(0.1500 AS DECIMAL(10,4)), 'SCORE', 'FMS', 'REVIEW_REQUIRED', 4
    UNION ALL SELECT 202612231200000105, 'OPERATION', 'OPERATION_SCORE', '运营协同评分', CAST(0.1000 AS DECIMAL(10,4)), 'SCORE', 'PUR', 'REVIEW_REQUIRED', 5
    UNION ALL SELECT 202612231200000106, 'CONTINUITY', 'CONTINUITY_SCORE', '供应连续性评分', CAST(0.1000 AS DECIMAL(10,4)), 'SCORE', 'SCM', 'REVIEW_REQUIRED', 6
) x
JOIN `scm_supplier_risk_rule` r ON r.`id` = 202612231200000001
WHERE NOT EXISTS (SELECT 1 FROM `scm_supplier_risk_rule_item` i WHERE i.`id` = x.id)
  AND NOT EXISTS (SELECT 1 FROM `scm_supplier_risk_rule_item` i
                  WHERE i.`rule_id` = r.id AND i.`dimension_code` = x.dimension_code
                    AND i.`metric_code` = x.metric_code);

-- ---------- 3) 默认风险硬触发规则 ----------
INSERT INTO `scm_supplier_risk_hard_trigger_rule`
    (`id`, `trigger_code`, `trigger_name`, `target_type`, `event_type`, `trigger_condition`,
     `triggered_level`, `action_code`, `emergency_flag`, `approval_required`, `rule_status`,
     `version_no`, `created_at`)
SELECT x.id, x.trigger_code, x.trigger_name, 'ANY', x.event_type, '{"eventLevels":["CRITICAL"]}',
       'CRITICAL', x.action_code, x.emergency_flag, 1, 'ACTIVE', 1, NOW(3)
FROM (
    SELECT 202612231200001001 AS id, 'SUBJECT_ILLEGAL_REVOKED' AS trigger_code,
           '主体被吊销' AS trigger_name, 'SUBJECT_ILLEGAL_REVOKED' AS event_type,
           'BLOCK_NEW_PURCHASE' AS action_code, 1 AS emergency_flag
    UNION ALL SELECT 202612231200001002, 'FRAUD_MAJOR_INTEGRITY', '重大失信及欺诈', 'FRAUD_MAJOR_INTEGRITY', 'BLOCK_NEW_PURCHASE', 1
    UNION ALL SELECT 202612231200001003, 'MAJOR_QUALITY_ACCIDENT', '重大质量事故', 'MAJOR_QUALITY_ACCIDENT', 'REVIEW_REQUIRED', 0
    UNION ALL SELECT 202612231200001004, 'KEY_CERTIFICATION_REVOKED', '关键资质证书被撤销', 'KEY_CERTIFICATION_REVOKED', 'REVIEW_REQUIRED', 0
    UNION ALL SELECT 202612231200001005, 'KEY_SITE_STOPPED', '关键生产地点停产', 'KEY_SITE_STOPPED', 'REVIEW_REQUIRED', 0
) x
WHERE NOT EXISTS (SELECT 1 FROM `scm_supplier_risk_hard_trigger_rule` t
                  WHERE t.`trigger_code` = x.trigger_code AND t.`version_no` = 1);

-- ---------- 4) 供应商风险权限按钮 ----------
INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '风险规则列表', m.`menu_id`, 102, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:risk:rule:list', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:risk:rule:list')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '风险规则查询', m.`menu_id`, 103, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:risk:rule:query', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:risk:rule:query')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '风险规则新增', m.`menu_id`, 104, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:risk:rule:add', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:risk:rule:add')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '风险规则启用', m.`menu_id`, 105, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:risk:rule:activate', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:risk:rule:activate')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '风险硬触发列表', m.`menu_id`, 106, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:risk:trigger:list', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:risk:trigger:list')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '风险硬触发新增', m.`menu_id`, 107, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:risk:trigger:add', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:risk:trigger:add')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '风险硬触发启用', m.`menu_id`, 108, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:risk:trigger:activate', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:risk:trigger:activate')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '风险评估列表', m.`menu_id`, 109, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:risk:assessment:list', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:risk:assessment:list')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '风险评估查询', m.`menu_id`, 110, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:risk:assessment:query', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:risk:assessment:query')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '风险评估新增', m.`menu_id`, 111, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:risk:assessment:add', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:risk:assessment:add')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '风险评估确认', m.`menu_id`, 112, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:risk:assessment:confirm', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:risk:assessment:confirm')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '风险事件列表', m.`menu_id`, 113, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:risk:event:list', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:risk:event:list')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '风险事件查询', m.`menu_id`, 114, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:risk:event:query', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:risk:event:query')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '风险事件登记', m.`menu_id`, 115, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:risk:event:add', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:risk:event:add')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '风险事件处理', m.`menu_id`, 116, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:risk:event:action', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:risk:event:action')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '风险事件状态变更', m.`menu_id`, 117, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:risk:event:status', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:risk:event:status')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '供应商暂停列表', m.`menu_id`, 118, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:risk:suspension:list', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:risk:suspension:list')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '供应商暂停查询', m.`menu_id`, 119, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:risk:suspension:query', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:risk:suspension:query')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '供应商暂停新增', m.`menu_id`, 120, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:risk:suspension:add', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:risk:suspension:add')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '供应商暂停审批', m.`menu_id`, 121, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:risk:suspension:approve', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:risk:suspension:approve')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '供应商暂停驳回', m.`menu_id`, 122, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:risk:suspension:reject', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:risk:suspension:reject')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '供应商暂停取消', m.`menu_id`, 123, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:risk:suspension:cancel', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:risk:suspension:cancel')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '供应商恢复申请', m.`menu_id`, 124, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:risk:suspension:restore:request', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:risk:suspension:restore:request')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '供应商恢复审批', m.`menu_id`, 125, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:risk:suspension:restore:approve', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:risk:suspension:restore:approve')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '业务限制列表', m.`menu_id`, 126, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:risk:restriction:list', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:risk:restriction:list')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '业务限制查询', m.`menu_id`, 127, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:risk:restriction:query', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:risk:restriction:query')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '业务限制新增', m.`menu_id`, 128, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:risk:restriction:add', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:risk:restriction:add')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '业务限制启用', m.`menu_id`, 129, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:risk:restriction:activate', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:risk:restriction:activate')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '业务限制申请解除', m.`menu_id`, 130, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:risk:restriction:release:request', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:risk:restriction:release:request')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '业务限制解除', m.`menu_id`, 131, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:risk:restriction:release', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:risk:restriction:release')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '业务限制取消', m.`menu_id`, 132, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:risk:restriction:cancel', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:risk:restriction:cancel')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '业务限制过期', m.`menu_id`, 133, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:risk:restriction:expire', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:risk:restriction:expire')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '采购影响列表', m.`menu_id`, 134, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:risk:impact:list', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:risk:impact:list')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '采购影响查询', m.`menu_id`, 135, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:risk:impact:query', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:risk:impact:query')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '采购影响新增', m.`menu_id`, 136, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:risk:impact:add', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:risk:impact:add')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '采购影响处置', m.`menu_id`, 137, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:risk:impact:decision', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:risk:impact:decision')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '采购权限校验', m.`menu_id`, 138, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:risk:permission:check', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:risk:permission:check')
LIMIT 1;
