-- ============================================================================
-- 20261223_scm_21_frontend_route_menu_skeleton.sql
-- BORY SCM 供应商前端路由菜单骨架
--   1) 新增顶层目录“供应链管理”(path=scm)，其下 8 个分组目录、46 个业务占位页面
--   2) 既有菜单 2137 供应商信息迁入 供应链管理/供应商档案，保留组件、权限与角色授权
--   3) 将既有 supplier:* F 权限按钮挂到对应业务页面（info/contact/bank 基础权限留在 2137）
--   4) 为已拥有 2137 的角色补齐顶层与分组目录授权，避免非管理员菜单树丢失供应商信息
--
-- 幂等：固定 menu_id 使用 WHERE NOT EXISTS；角色授权使用 INSERT IGNORE；UPDATE 重复执行结果一致
-- 注意：仅搭建路由/菜单骨架，不新增业务接口，也不写入角色对新占位页面的授权
--
-- 回滚（确认无业务授权引用后手工执行）：
--   UPDATE `sys_menu` SET `parent_id` = 2137
--     WHERE `menu_type` = 'F'
--       AND `parent_id` BETWEEN 202612231300000201 AND 202612231300000246;
--   UPDATE `sys_menu` SET `parent_id` = 2188, `order_num` = 1 WHERE `menu_id` = 2137;
--   DELETE FROM `sys_role_menu`
--     WHERE `menu_id` = 202612231300000001
--        OR `menu_id` BETWEEN 202612231300000101 AND 202612231300000108
--        OR `menu_id` BETWEEN 202612231300000201 AND 202612231300000246;
--   DELETE FROM `sys_menu`
--     WHERE `menu_id` = 202612231300000001
--        OR `menu_id` BETWEEN 202612231300000101 AND 202612231300000108
--        OR `menu_id` BETWEEN 202612231300000201 AND 202612231300000246;
-- ============================================================================
SET NAMES utf8mb4;

-- ---------- 1) 顶层目录、分组目录与占位页面 ----------
INSERT INTO `sys_menu`
    (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`,
     `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT x.`menu_id`,
       CASE x.`menu_id`
           WHEN 202612231300000001 THEN '供应链管理'
           WHEN 202612231300000101 THEN '供应商档案'
           WHEN 202612231300000102 THEN '准入与变更'
           WHEN 202612231300000103 THEN '资质与供货'
           WHEN 202612231300000104 THEN '风险与绩效'
           WHEN 202612231300000105 THEN '订单与交付'
           WHEN 202612231300000106 THEN '门户管理'
           WHEN 202612231300000107 THEN '异常通知'
           WHEN 202612231300000108 THEN '数据治理'
           WHEN 202612231300000201 THEN '供应商地点'
           WHEN 202612231300000202 THEN '生产来源'
           WHEN 202612231300000203 THEN '来源关系'
           WHEN 202612231300000204 THEN '生产地点'
           WHEN 202612231300000205 THEN '准入申请'
           WHEN 202612231300000206 THEN '准入规则'
           WHEN 202612231300000207 THEN '档案变更'
           WHEN 202612231300000208 THEN '银行账户变更'
           WHEN 202612231300000209 THEN '资质类型'
           WHEN 202612231300000210 THEN '资质规则'
           WHEN 202612231300000211 THEN '供应商资质'
           WHEN 202612231300000212 THEN '物料合作'
           WHEN 202612231300000213 THEN '供货资格'
           WHEN 202612231300000214 THEN '供货资格申请'
           WHEN 202612231300000215 THEN '风险规则'
           WHEN 202612231300000216 THEN '风险触发'
           WHEN 202612231300000217 THEN '风险评估'
           WHEN 202612231300000218 THEN '风险事件'
           WHEN 202612231300000219 THEN '供应商暂停'
           WHEN 202612231300000220 THEN '业务限制'
           WHEN 202612231300000221 THEN '采购影响'
           WHEN 202612231300000222 THEN '绩效规则'
           WHEN 202612231300000223 THEN '绩效评价'
           WHEN 202612231300000224 THEN '绩效调整'
           WHEN 202612231300000225 THEN '管理等级'
           WHEN 202612231300000226 THEN '管理标签'
           WHEN 202612231300000227 THEN '管理等级变更'
           WHEN 202612231300000228 THEN '采购策略'
           WHEN 202612231300000229 THEN '采购份额'
           WHEN 202612231300000230 THEN '改善计划'
           WHEN 202612231300000231 THEN '供应商订单'
           WHEN 202612231300000232 THEN '交付计划'
           WHEN 202612231300000233 THEN '送货预约'
           WHEN 202612231300000234 THEN '供应商ASN'
           WHEN 202612231300000235 THEN '质量协同'
           WHEN 202612231300000236 THEN '委外协同'
           WHEN 202612231300000237 THEN '门户身份'
           WHEN 202612231300000238 THEN '门户请求'
           WHEN 202612231300000239 THEN '异常规则'
           WHEN 202612231300000240 THEN '异常中心'
           WHEN 202612231300000241 THEN '业务通知'
           WHEN 202612231300000242 THEN '数据范围规则'
           WHEN 202612231300000243 THEN '对账任务'
           WHEN 202612231300000244 THEN '对账明细'
           WHEN 202612231300000245 THEN '状态转换日志'
           WHEN 202612231300000246 THEN '数据保留策略'
           ELSE CONCAT('SCM-', x.`menu_id`)
       END AS `menu_name`,
       x.`parent_id`, x.`order_num`, x.`path`, x.`component`, x.`query`, x.`route_name`,
       x.`is_frame`, x.`is_cache`, x.`menu_type`, x.`visible`, x.`status`, x.`perms`, x.`icon`,
       x.`create_by`, x.`create_time`
FROM (
    SELECT 202612231300000001 AS `menu_id`, 0 AS `parent_id`, 5 AS `order_num`, 'scm' AS `path`,
           NULL AS `component`, NULL AS `query`, '' AS `route_name`, 1 AS `is_frame`, 0 AS `is_cache`,
           'M' AS `menu_type`, '0' AS `visible`, '0' AS `status`, '' AS `perms`, 'shopping' AS `icon`,
           'admin' AS `create_by`, NOW() AS `create_time`
    UNION ALL SELECT 202612231300000101, 202612231300000001, 1, 'supplier', NULL, NULL, '', 1, 0, 'M', '0', '0', '', 'user', 'admin', NOW()
    UNION ALL SELECT 202612231300000102, 202612231300000001, 2, 'lifecycle', NULL, NULL, '', 1, 0, 'M', '0', '0', '', 'checkbox', 'admin', NOW()
    UNION ALL SELECT 202612231300000103, 202612231300000001, 3, 'capability', NULL, NULL, '', 1, 0, 'M', '0', '0', '', 'documentation', 'admin', NOW()
    UNION ALL SELECT 202612231300000104, 202612231300000001, 4, 'risk-performance', NULL, NULL, '', 1, 0, 'M', '0', '0', '', 'chart', 'admin', NOW()
    UNION ALL SELECT 202612231300000105, 202612231300000001, 5, 'collaboration', NULL, NULL, '', 1, 0, 'M', '0', '0', '', 'shopping', 'admin', NOW()
    UNION ALL SELECT 202612231300000106, 202612231300000001, 6, 'portal', NULL, NULL, '', 1, 0, 'M', '0', '0', '', 'people', 'admin', NOW()
    UNION ALL SELECT 202612231300000107, 202612231300000001, 7, 'exception', NULL, NULL, '', 1, 0, 'M', '0', '0', '', 'bell', 'admin', NOW()
    UNION ALL SELECT 202612231300000108, 202612231300000001, 8, 'governance', NULL, NULL, '', 1, 0, 'M', '0', '0', '', 'lock', 'admin', NOW()

    UNION ALL SELECT 202612231300000201, 202612231300000101, 2, 'site', 'scm/supplier/site/index', NULL, 'ScmSupplierSite', 1, 0, 'C', '0', '0', 'supplier:site:list', 'tree', 'admin', NOW()
    UNION ALL SELECT 202612231300000202, 202612231300000101, 3, 'source', 'scm/supplier/source/index', NULL, 'ScmSupplierSource', 1, 0, 'C', '0', '0', 'supplier:source:list', 'tree-table', 'admin', NOW()
    UNION ALL SELECT 202612231300000203, 202612231300000101, 4, 'source-rel', 'scm/supplier/source/rel/index', NULL, 'ScmSupplierSourceRel', 1, 0, 'C', '0', '0', 'supplier:source:rel:list', 'link', 'admin', NOW()
    UNION ALL SELECT 202612231300000204, 202612231300000101, 5, 'source-site', 'scm/supplier/source/site/index', NULL, 'ScmSupplierSourceSite', 1, 0, 'C', '0', '0', 'supplier:source:site:list', 'nested', 'admin', NOW()

    UNION ALL SELECT 202612231300000205, 202612231300000102, 1, 'admission', 'scm/supplier/admission/index', NULL, 'ScmSupplierAdmission', 1, 0, 'C', '0', '0', 'supplier:admission:list', 'form', 'admin', NOW()
    UNION ALL SELECT 202612231300000206, 202612231300000102, 2, 'admission-rule', 'scm/supplier/admission/rule/index', NULL, 'ScmSupplierAdmissionRule', 1, 0, 'C', '0', '0', 'supplier:admission:rule:list', 'edit', 'admin', NOW()
    UNION ALL SELECT 202612231300000207, 202612231300000102, 3, 'change', 'scm/supplier/change/index', NULL, 'ScmSupplierChange', 1, 0, 'C', '0', '0', 'supplier:change:list', 'edit', 'admin', NOW()
    UNION ALL SELECT 202612231300000208, 202612231300000102, 4, 'bank-change', 'scm/supplier/bank/index', NULL, 'ScmSupplierBank', 1, 0, 'C', '0', '0', 'supplier:bank:change:list', 'money', 'admin', NOW()

    UNION ALL SELECT 202612231300000209, 202612231300000103, 1, 'qualification-type', 'scm/supplier/qualification/type/index', NULL, 'ScmSupplierQualificationType', 1, 0, 'C', '0', '0', 'supplier:qualification:type:list', 'list', 'admin', NOW()
    UNION ALL SELECT 202612231300000210, 202612231300000103, 2, 'qualification-rule', 'scm/supplier/qualification/rule/index', NULL, 'ScmSupplierQualificationRule', 1, 0, 'C', '0', '0', 'supplier:qualification:rule:list', 'guide', 'admin', NOW()
    UNION ALL SELECT 202612231300000211, 202612231300000103, 3, 'qualification', 'scm/supplier/qualification/index', NULL, 'ScmSupplierQualification', 1, 0, 'C', '0', '0', 'supplier:qualification:list', 'documentation', 'admin', NOW()
    UNION ALL SELECT 202612231300000212, 202612231300000103, 4, 'material', 'scm/supplier/supply/material/index', NULL, 'ScmSupplierMaterial', 1, 0, 'C', '0', '0', 'supplier:material:list', 'shopping', 'admin', NOW()
    UNION ALL SELECT 202612231300000213, 202612231300000103, 5, 'supply', 'scm/supplier/supply/index', NULL, 'ScmSupplierSupply', 1, 0, 'C', '0', '0', 'supplier:supply:list', 'table', 'admin', NOW()
    UNION ALL SELECT 202612231300000214, 202612231300000103, 6, 'supply-apply', 'scm/supplier/supply/apply/index', NULL, 'ScmSupplierSupplyApply', 1, 0, 'C', '0', '0', 'supplier:supply:apply:list', 'form', 'admin', NOW()

    UNION ALL SELECT 202612231300000215, 202612231300000104, 1, 'risk-rule', 'scm/supplier/risk/rule/index', NULL, 'ScmSupplierRiskRule', 1, 0, 'C', '0', '0', 'supplier:risk:rule:list', 'bug', 'admin', NOW()
    UNION ALL SELECT 202612231300000216, 202612231300000104, 2, 'risk-trigger', 'scm/supplier/risk/trigger/index', NULL, 'ScmSupplierRiskTrigger', 1, 0, 'C', '0', '0', 'supplier:risk:trigger:list', 'bug', 'admin', NOW()
    UNION ALL SELECT 202612231300000217, 202612231300000104, 3, 'risk-assessment', 'scm/supplier/risk/assessment/index', NULL, 'ScmSupplierRiskAssessment', 1, 0, 'C', '0', '0', 'supplier:risk:assessment:list', 'bug', 'admin', NOW()
    UNION ALL SELECT 202612231300000218, 202612231300000104, 4, 'risk-event', 'scm/supplier/risk/event/index', NULL, 'ScmSupplierRiskEvent', 1, 0, 'C', '0', '0', 'supplier:risk:event:list', 'bug', 'admin', NOW()
    UNION ALL SELECT 202612231300000219, 202612231300000104, 5, 'risk-suspension', 'scm/supplier/risk/suspension/index', NULL, 'ScmSupplierRiskSuspension', 1, 0, 'C', '0', '0', 'supplier:risk:suspension:list', 'bug', 'admin', NOW()
    UNION ALL SELECT 202612231300000220, 202612231300000104, 6, 'risk-restriction', 'scm/supplier/risk/restriction/index', NULL, 'ScmSupplierRiskRestriction', 1, 0, 'C', '0', '0', 'supplier:risk:restriction:list', 'bug', 'admin', NOW()
    UNION ALL SELECT 202612231300000221, 202612231300000104, 7, 'risk-impact', 'scm/supplier/risk/impact/index', NULL, 'ScmSupplierRiskImpact', 1, 0, 'C', '0', '0', 'supplier:risk:impact:list', 'bug', 'admin', NOW()
    UNION ALL SELECT 202612231300000222, 202612231300000104, 8, 'performance-rule', 'scm/supplier/performance/rule/index', NULL, 'ScmSupplierPerformanceRule', 1, 0, 'C', '0', '0', 'supplier:performance:rule:list', 'rate', 'admin', NOW()
    UNION ALL SELECT 202612231300000223, 202612231300000104, 9, 'performance-assessment', 'scm/supplier/performance/assessment/index', NULL, 'ScmSupplierPerformanceAssessment', 1, 0, 'C', '0', '0', 'supplier:performance:assessment:list', 'chart', 'admin', NOW()
    UNION ALL SELECT 202612231300000224, 202612231300000104, 10, 'performance-adjustment', 'scm/supplier/performance/adjustment/index', NULL, 'ScmSupplierPerformanceAdjustment', 1, 0, 'C', '0', '0', 'supplier:performance:adjustment:list', 'edit', 'admin', NOW()
    UNION ALL SELECT 202612231300000225, 202612231300000104, 11, 'management-level', 'scm/supplier/management/level/index', NULL, 'ScmSupplierManagementLevel', 1, 0, 'C', '0', '0', 'supplier:management:level:list', 'rate', 'admin', NOW()
    UNION ALL SELECT 202612231300000226, 202612231300000104, 12, 'management-tag', 'scm/supplier/management/tag/index', NULL, 'ScmSupplierManagementTag', 1, 0, 'C', '0', '0', 'supplier:management:tag:list', 'star', 'admin', NOW()
    UNION ALL SELECT 202612231300000227, 202612231300000104, 13, 'management-change', 'scm/supplier/management/change/index', NULL, 'ScmSupplierManagementChange', 1, 0, 'C', '0', '0', 'supplier:management:change:list', 'edit', 'admin', NOW()
    UNION ALL SELECT 202612231300000228, 202612231300000104, 14, 'strategy', 'scm/supplier/strategy/index', NULL, 'ScmSupplierStrategy', 1, 0, 'C', '0', '0', 'supplier:strategy:list', 'guide', 'admin', NOW()
    UNION ALL SELECT 202612231300000229, 202612231300000104, 15, 'allocation', 'scm/supplier/allocation/index', NULL, 'ScmSupplierAllocation', 1, 0, 'C', '0', '0', 'supplier:allocation:policy:list', 'chart', 'admin', NOW()
    UNION ALL SELECT 202612231300000230, 202612231300000104, 16, 'improvement', 'scm/supplier/improvement/index', NULL, 'ScmSupplierImprovement', 1, 0, 'C', '0', '0', 'supplier:improvement:plan:list', 'edit', 'admin', NOW()

    UNION ALL SELECT 202612231300000231, 202612231300000105, 1, 'order', 'scm/supplier/order/index', NULL, 'ScmSupplierOrder', 1, 0, 'C', '0', '0', 'supplier:order:list', 'shopping', 'admin', NOW()
    UNION ALL SELECT 202612231300000232, 202612231300000105, 2, 'delivery-plan', 'scm/supplier/delivery/plan/index', NULL, 'ScmSupplierDeliveryPlan', 1, 0, 'C', '0', '0', 'supplier:delivery:list', 'date', 'admin', NOW()
    UNION ALL SELECT 202612231300000233, 202612231300000105, 3, 'delivery-appointment', 'scm/supplier/delivery/appointment/index', NULL, 'ScmSupplierDeliveryAppointment', 1, 0, 'C', '0', '0', 'supplier:delivery:list', 'date-range', 'admin', NOW()
    UNION ALL SELECT 202612231300000234, 202612231300000105, 4, 'asn', 'scm/supplier/delivery/asn/index', NULL, 'ScmSupplierAsn', 1, 0, 'C', '0', '0', 'supplier:delivery:list', 'documentation', 'admin', NOW()
    UNION ALL SELECT 202612231300000235, 202612231300000105, 5, 'quality', 'scm/supplier/quality/index', NULL, 'ScmSupplierQuality', 1, 0, 'C', '0', '0', 'supplier:quality:list', 'bug', 'admin', NOW()
    UNION ALL SELECT 202612231300000236, 202612231300000105, 6, 'outsourcing', 'scm/supplier/outsourcing/index', NULL, 'ScmSupplierOutsourcing', 1, 0, 'C', '0', '0', 'supplier:outsourcing:list', 'component', 'admin', NOW()

    UNION ALL SELECT 202612231300000237, 202612231300000106, 1, 'identity', 'scm/supplier/portal/identity/index', NULL, 'ScmSupplierPortalIdentity', 1, 0, 'C', '0', '0', 'supplier:portal:identity:list', 'people', 'admin', NOW()
    UNION ALL SELECT 202612231300000238, 202612231300000106, 2, 'request', 'scm/supplier/portal/request/index', NULL, 'ScmSupplierPortalRequest', 1, 0, 'C', '0', '0', 'supplier:portal:request:list', 'log', 'admin', NOW()

    UNION ALL SELECT 202612231300000239, 202612231300000107, 1, 'rule', 'scm/supplier/exception/rule/index', NULL, 'ScmSupplierExceptionRule', 1, 0, 'C', '0', '0', 'supplier:exception:rule:list', 'edit', 'admin', NOW()
    UNION ALL SELECT 202612231300000240, 202612231300000107, 2, 'center', 'scm/supplier/exception/index', NULL, 'ScmSupplierException', 1, 0, 'C', '0', '0', 'supplier:exception:list', 'bug', 'admin', NOW()
    UNION ALL SELECT 202612231300000241, 202612231300000107, 3, 'notification', 'scm/supplier/exception/notification/index', NULL, 'ScmSupplierNotification', 1, 0, 'C', '0', '0', 'supplier:notification:list', 'bell', 'admin', NOW()

    UNION ALL SELECT 202612231300000242, 202612231300000108, 1, 'data-scope', 'scm/supplier/governance/data-scope/index', NULL, 'ScmSupplierDataScope', 1, 0, 'C', '0', '0', 'supplier:datascope:rule:list', 'lock', 'admin', NOW()
    UNION ALL SELECT 202612231300000243, 202612231300000108, 2, 'reconciliation-task', 'scm/supplier/governance/reconciliation/task/index', NULL, 'ScmSupplierReconciliationTask', 1, 0, 'C', '0', '0', 'supplier:reconciliation:task:list', 'list', 'admin', NOW()
    UNION ALL SELECT 202612231300000244, 202612231300000108, 3, 'reconciliation-detail', 'scm/supplier/governance/reconciliation/detail/index', NULL, 'ScmSupplierReconciliationDetail', 1, 0, 'C', '0', '0', 'supplier:reconciliation:detail:list', 'table', 'admin', NOW()
    UNION ALL SELECT 202612231300000245, 202612231300000108, 4, 'state-log', 'scm/supplier/governance/state-log/index', NULL, 'ScmSupplierStateLog', 1, 0, 'C', '0', '0', 'supplier:statelog:list', 'log', 'admin', NOW()
    UNION ALL SELECT 202612231300000246, 202612231300000108, 5, 'retention', 'scm/supplier/governance/retention/index', NULL, 'ScmSupplierRetention', 1, 0, 'C', '0', '0', 'supplier:retention:list', 'time', 'admin', NOW()
) x
WHERE NOT EXISTS (SELECT 1 FROM `sys_menu` m WHERE m.`menu_id` = x.`menu_id`);

-- ---------- 2) 既有供应商信息菜单迁入供应链管理/供应商档案 ----------
UPDATE `sys_menu`
SET `parent_id` = 202612231300000101, `order_num` = 1
WHERE `menu_id` = 2137 AND `menu_type` = 'C';

-- ---------- 3) 权限按钮挂接到对应业务页面 ----------
-- 供应商档案（info/contact/bank 基础权限保留在 2137）
UPDATE `sys_menu` SET `parent_id` = 202612231300000201
WHERE `menu_type` = 'F' AND `perms` LIKE 'supplier:site:%';

UPDATE `sys_menu` SET `parent_id` = 202612231300000202
WHERE `menu_type` = 'F' AND `perms` LIKE 'supplier:source:%'
  AND `perms` NOT LIKE 'supplier:source:rel:%' AND `perms` NOT LIKE 'supplier:source:site:%';

UPDATE `sys_menu` SET `parent_id` = 202612231300000203
WHERE `menu_type` = 'F' AND `perms` LIKE 'supplier:source:rel:%';

UPDATE `sys_menu` SET `parent_id` = 202612231300000204
WHERE `menu_type` = 'F' AND `perms` LIKE 'supplier:source:site:%';

-- 准入与变更
UPDATE `sys_menu` SET `parent_id` = 202612231300000205
WHERE `menu_type` = 'F' AND `perms` LIKE 'supplier:admission:%'
  AND `perms` NOT LIKE 'supplier:admission:rule:%';

UPDATE `sys_menu` SET `parent_id` = 202612231300000206
WHERE `menu_type` = 'F' AND `perms` LIKE 'supplier:admission:rule:%';

UPDATE `sys_menu` SET `parent_id` = 202612231300000207
WHERE `menu_type` = 'F' AND `perms` LIKE 'supplier:change:%';

UPDATE `sys_menu` SET `parent_id` = 202612231300000208
WHERE `menu_type` = 'F' AND (`perms` LIKE 'supplier:bank:account:%' OR `perms` LIKE 'supplier:bank:change:%');

-- 资质与供货
UPDATE `sys_menu` SET `parent_id` = 202612231300000209
WHERE `menu_type` = 'F' AND `perms` LIKE 'supplier:qualification:type:%';

UPDATE `sys_menu` SET `parent_id` = 202612231300000210
WHERE `menu_type` = 'F' AND `perms` LIKE 'supplier:qualification:rule:%';

UPDATE `sys_menu` SET `parent_id` = 202612231300000211
WHERE `menu_type` = 'F' AND `perms` LIKE 'supplier:qualification:%'
  AND `perms` NOT LIKE 'supplier:qualification:type:%'
  AND `perms` NOT LIKE 'supplier:qualification:rule:%';

UPDATE `sys_menu` SET `parent_id` = 202612231300000212
WHERE `menu_type` = 'F' AND `perms` LIKE 'supplier:material:%';

UPDATE `sys_menu` SET `parent_id` = 202612231300000213
WHERE `menu_type` = 'F' AND `perms` LIKE 'supplier:supply:%'
  AND `perms` NOT LIKE 'supplier:supply:apply:%';

UPDATE `sys_menu` SET `parent_id` = 202612231300000214
WHERE `menu_type` = 'F' AND `perms` LIKE 'supplier:supply:apply:%';

-- 风险与绩效
UPDATE `sys_menu` SET `parent_id` = 202612231300000215
WHERE `menu_type` = 'F' AND `perms` LIKE 'supplier:risk:rule:%';

UPDATE `sys_menu` SET `parent_id` = 202612231300000216
WHERE `menu_type` = 'F' AND `perms` LIKE 'supplier:risk:trigger:%';

UPDATE `sys_menu` SET `parent_id` = 202612231300000217
WHERE `menu_type` = 'F' AND `perms` LIKE 'supplier:risk:assessment:%';

UPDATE `sys_menu` SET `parent_id` = 202612231300000218
WHERE `menu_type` = 'F' AND `perms` LIKE 'supplier:risk:event:%';

UPDATE `sys_menu` SET `parent_id` = 202612231300000219
WHERE `menu_type` = 'F' AND `perms` LIKE 'supplier:risk:suspension:%';

UPDATE `sys_menu` SET `parent_id` = 202612231300000220
WHERE `menu_type` = 'F'
  AND (`perms` LIKE 'supplier:risk:restriction:%' OR `perms` = 'supplier:risk:permission:check');

UPDATE `sys_menu` SET `parent_id` = 202612231300000221
WHERE `menu_type` = 'F' AND `perms` LIKE 'supplier:risk:impact:%';

UPDATE `sys_menu` SET `parent_id` = 202612231300000222
WHERE `menu_type` = 'F' AND `perms` LIKE 'supplier:performance:rule:%';

UPDATE `sys_menu` SET `parent_id` = 202612231300000223
WHERE `menu_type` = 'F' AND `perms` LIKE 'supplier:performance:assessment:%';

UPDATE `sys_menu` SET `parent_id` = 202612231300000224
WHERE `menu_type` = 'F' AND `perms` LIKE 'supplier:performance:adjustment:%';

UPDATE `sys_menu` SET `parent_id` = 202612231300000225
WHERE `menu_type` = 'F' AND `perms` LIKE 'supplier:management:level:%';

UPDATE `sys_menu` SET `parent_id` = 202612231300000226
WHERE `menu_type` = 'F' AND `perms` LIKE 'supplier:management:tag:%';

UPDATE `sys_menu` SET `parent_id` = 202612231300000227
WHERE `menu_type` = 'F' AND `perms` LIKE 'supplier:management:change:%';

UPDATE `sys_menu` SET `parent_id` = 202612231300000228
WHERE `menu_type` = 'F' AND `perms` LIKE 'supplier:strategy:%';

UPDATE `sys_menu` SET `parent_id` = 202612231300000229
WHERE `menu_type` = 'F' AND `perms` LIKE 'supplier:allocation:%';

UPDATE `sys_menu` SET `parent_id` = 202612231300000230
WHERE `menu_type` = 'F' AND `perms` LIKE 'supplier:improvement:%';

-- 订单与交付
UPDATE `sys_menu` SET `parent_id` = 202612231300000231
WHERE `menu_type` = 'F' AND `perms` LIKE 'supplier:order:%';

UPDATE `sys_menu` SET `parent_id` = 202612231300000232
WHERE `menu_type` = 'F' AND (`perms` IN ('supplier:delivery:list', 'supplier:delivery:query')
  OR `perms` LIKE 'supplier:delivery:plan:%');

UPDATE `sys_menu` SET `parent_id` = 202612231300000233
WHERE `menu_type` = 'F' AND (`perms` LIKE 'supplier:delivery:appointment:%'
  OR `perms` LIKE 'supplier:delivery:resource:%');

UPDATE `sys_menu` SET `parent_id` = 202612231300000234
WHERE `menu_type` = 'F' AND (`perms` LIKE 'supplier:delivery:asn:%'
  OR `perms` LIKE 'supplier:delivery:receipt:%');

UPDATE `sys_menu` SET `parent_id` = 202612231300000235
WHERE `menu_type` = 'F' AND `perms` LIKE 'supplier:quality:%';

UPDATE `sys_menu` SET `parent_id` = 202612231300000236
WHERE `menu_type` = 'F' AND `perms` LIKE 'supplier:outsourcing:%';

-- 门户管理
UPDATE `sys_menu` SET `parent_id` = 202612231300000237
WHERE `menu_type` = 'F' AND `perms` LIKE 'supplier:portal:identity:%';

UPDATE `sys_menu` SET `parent_id` = 202612231300000238
WHERE `menu_type` = 'F' AND `perms` LIKE 'supplier:portal:request:%';

-- 异常通知
UPDATE `sys_menu` SET `parent_id` = 202612231300000239
WHERE `menu_type` = 'F' AND `perms` LIKE 'supplier:exception:rule:%';

UPDATE `sys_menu` SET `parent_id` = 202612231300000240
WHERE `menu_type` = 'F' AND `perms` LIKE 'supplier:exception:%'
  AND `perms` NOT LIKE 'supplier:exception:rule:%';

UPDATE `sys_menu` SET `parent_id` = 202612231300000241
WHERE `menu_type` = 'F' AND `perms` LIKE 'supplier:notification:%';

-- 数据治理
UPDATE `sys_menu` SET `parent_id` = 202612231300000242
WHERE `menu_type` = 'F' AND `perms` LIKE 'supplier:datascope:%';

UPDATE `sys_menu` SET `parent_id` = 202612231300000243
WHERE `menu_type` = 'F' AND (`perms` LIKE 'supplier:reconciliation:task:%'
  OR `perms` = 'supplier:reconciliation:execute');

UPDATE `sys_menu` SET `parent_id` = 202612231300000244
WHERE `menu_type` = 'F' AND (`perms` LIKE 'supplier:reconciliation:detail:%'
  OR `perms` = 'supplier:reconciliation:resolve');

UPDATE `sys_menu` SET `parent_id` = 202612231300000245
WHERE `menu_type` = 'F' AND `perms` LIKE 'supplier:statelog:%';

UPDATE `sys_menu` SET `parent_id` = 202612231300000246
WHERE `menu_type` = 'F' AND `perms` LIKE 'supplier:retention:%';

-- ---------- 4) 为已拥有供应商信息菜单的角色补齐新顶层与分组目录授权 ----------
INSERT IGNORE INTO `sys_role_menu` (`role_id`, `menu_id`)
SELECT DISTINCT rm.`role_id`, 202612231300000001
FROM `sys_role_menu` rm
WHERE rm.`menu_id` = 2137;

INSERT IGNORE INTO `sys_role_menu` (`role_id`, `menu_id`)
SELECT DISTINCT rm.`role_id`, 202612231300000101
FROM `sys_role_menu` rm
WHERE rm.`menu_id` = 2137;
