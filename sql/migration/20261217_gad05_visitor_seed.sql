-- 20261217_gad05_visitor_seed.sql
-- GAD-05 访客管理种子：发号规则 11 条 + 号段 22 条 + 菜单页面 12 个 + 按钮权限 77 个 + admin 角色绑定
--
-- 口径：
--   · 编号形态 GAD-V?-XXXXXX（6 位流水，NEVER 重置 / GLOBAL 作用域 / EXPAND 溢出，与 GAD-02 一致）
--   · 访客编码 GAD-VS-{6位}（05.1 D02：gad_code_ledger 未落地，改用既有 sys_number_rule 引擎，
--     设计缺口登记见交付报告）
--   · 页面菜单挂在 GAD 根目录（menu_id=4653）下，order_num 21–32；
--     component 路径对应 bory-ui/src/views/gad/visitor/<page>/index
--   · menu_id 区间 4900–4999（4700–4899 已由 GAD-02 零星采购占用）
--   · 幂等：按 menu_id / perms / rule_code / segment 判存在，重复执行只跳过
-- 回滚（人工确认后执行，默认注释）：
--   DELETE FROM sys_role_menu WHERE menu_id BETWEEN 4900 AND 4999;
--   DELETE FROM sys_menu WHERE menu_id BETWEEN 4900 AND 4999;
--   DELETE s FROM sys_number_rule_segment s JOIN sys_number_rule r ON r.id = s.rule_id
--     WHERE r.rule_code LIKE 'GAD_VISITOR%' AND r.rule_code IN (
--       'GAD_VISITOR','GAD_VISITOR_APPOINTMENT','GAD_VISITOR_RECEPTION','GAD_VISITOR_CHECKIN',
--       'GAD_VISITOR_PASS','GAD_VISITOR_BELONGING','GAD_VISITOR_CHECKOUT','GAD_VISITOR_EXCEPTION',
--       'GAD_VISITOR_ACCESS_EVENT','GAD_VISITOR_IMPORT_BATCH','GAD_VISITOR_EXPORT_TASK');
--   DELETE FROM sys_number_rule WHERE rule_code LIKE 'GAD_VISITOR%';

SET NAMES utf8mb4;

-- ============================================================
-- 1) 发号规则（11 条）
-- ============================================================

INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT x.id, x.rule_code, x.rule_name, x.business_type, 1, 100, NULL,
       'NEVER', 'GLOBAL', NULL, 1, 1, 6,
       NULL, 'EXPAND', NULL, NULL, 1, x.remark,
       'admin', NOW(), 'admin', NOW(), '0'
FROM (
    SELECT 202612171600000010 AS id, 'GAD_VISITOR' AS rule_code, 'GAD访客编码' AS rule_name,
           'GAD_VISITOR' AS business_type, 'GAD-VS-XXXXXX（05.1 访客建档）' AS remark
    UNION ALL SELECT 202612171600000011, 'GAD_VISITOR_APPOINTMENT', 'GAD来访单号', 'GAD_VISITOR_APPOINTMENT', 'GAD-VA-XXXXXX（05.2 来访预约 / 05.3 来访申请）'
    UNION ALL SELECT 202612171600000012, 'GAD_VISITOR_RECEPTION', 'GAD接待单号', 'GAD_VISITOR_RECEPTION', 'GAD-VR-XXXXXX（05.8 接待安排）'
    UNION ALL SELECT 202612171600000013, 'GAD_VISITOR_CHECKIN', 'GAD到访登记编号', 'GAD_VISITOR_CHECKIN', 'GAD-VC-XXXXXX（05.6 入访登记）'
    UNION ALL SELECT 202612171600000014, 'GAD_VISITOR_PASS', 'GAD通行证编号', 'GAD_VISITOR_PASS', 'GAD-VP-XXXXXX（05.7 通行证）'
    UNION ALL SELECT 202612171600000015, 'GAD_VISITOR_BELONGING', 'GAD携带物品登记编号', 'GAD_VISITOR_BELONGING', 'GAD-VB-XXXXXX（05.9 物品登记）'
    UNION ALL SELECT 202612171600000016, 'GAD_VISITOR_CHECKOUT', 'GAD离厂登记编号', 'GAD_VISITOR_CHECKOUT', 'GAD-VO-XXXXXX（05.10 离厂登记）'
    UNION ALL SELECT 202612171600000017, 'GAD_VISITOR_EXCEPTION', 'GAD访客异常编号', 'GAD_VISITOR_EXCEPTION', 'GAD-VE-XXXXXX（05.11 异常事件）'
    UNION ALL SELECT 202612171600000018, 'GAD_VISITOR_ACCESS_EVENT', 'GAD访客通行事件编号', 'GAD_VISITOR_ACCESS_EVENT', 'GAD-VT-XXXXXX（05.7 通行事件）'
    UNION ALL SELECT 202612171600000019, 'GAD_VISITOR_IMPORT_BATCH', 'GAD访客导入批次号', 'GAD_VISITOR_IMPORT_BATCH', 'GAD-VM-XXXXXX（05.12 导入批次）'
    UNION ALL SELECT 202612171600000020, 'GAD_VISITOR_EXPORT_TASK', 'GAD访客导出任务编号', 'GAD_VISITOR_EXPORT_TASK', 'GAD-VQ-XXXXXX（05.12 导出任务）'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule r
                   WHERE r.rule_code = x.rule_code AND r.version = 1 AND r.del_flag = '0');

-- ============================================================
-- 2) 号段（22 条 = 11 条规则 × [FIXED 前缀 + SEQUENCE 流水]）
-- ============================================================

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value,
       x.segment_order, 1, x.remark, NOW()
FROM (
    SELECT 202612171600000191 AS id, 'GAD_VISITOR' AS rule_code, 'vs_prefix' AS segment_code,
           '固定前缀' AS segment_name, 'FIXED' AS segment_type, 'GAD-VS' AS segment_value,
           1 AS segment_order, '访客编码前缀 GAD-VS' AS remark
    UNION ALL SELECT 202612171600000192, 'GAD_VISITOR', 'vs_seq', '流水号', 'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000193, 'GAD_VISITOR_APPOINTMENT', 'va_prefix', '固定前缀', 'FIXED', 'GAD-VA', 1, '来访单号前缀 GAD-VA'
    UNION ALL SELECT 202612171600000194, 'GAD_VISITOR_APPOINTMENT', 'va_seq', '流水号', 'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000195, 'GAD_VISITOR_RECEPTION', 'vr_prefix', '固定前缀', 'FIXED', 'GAD-VR', 1, '接待单号前缀 GAD-VR'
    UNION ALL SELECT 202612171600000196, 'GAD_VISITOR_RECEPTION', 'vr_seq', '流水号', 'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000197, 'GAD_VISITOR_CHECKIN', 'vc_prefix', '固定前缀', 'FIXED', 'GAD-VC', 1, '到访登记编号前缀 GAD-VC'
    UNION ALL SELECT 202612171600000198, 'GAD_VISITOR_CHECKIN', 'vc_seq', '流水号', 'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000199, 'GAD_VISITOR_PASS', 'vp_prefix', '固定前缀', 'FIXED', 'GAD-VP', 1, '通行证编号前缀 GAD-VP'
    UNION ALL SELECT 202612171600000200, 'GAD_VISITOR_PASS', 'vp_seq', '流水号', 'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000201, 'GAD_VISITOR_BELONGING', 'vb_prefix', '固定前缀', 'FIXED', 'GAD-VB', 1, '物品登记编号前缀 GAD-VB'
    UNION ALL SELECT 202612171600000202, 'GAD_VISITOR_BELONGING', 'vb_seq', '流水号', 'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000203, 'GAD_VISITOR_CHECKOUT', 'vo_prefix', '固定前缀', 'FIXED', 'GAD-VO', 1, '离厂登记编号前缀 GAD-VO'
    UNION ALL SELECT 202612171600000204, 'GAD_VISITOR_CHECKOUT', 'vo_seq', '流水号', 'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000205, 'GAD_VISITOR_EXCEPTION', 've_prefix', '固定前缀', 'FIXED', 'GAD-VE', 1, '异常事件编号前缀 GAD-VE'
    UNION ALL SELECT 202612171600000206, 'GAD_VISITOR_EXCEPTION', 've_seq', '流水号', 'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000207, 'GAD_VISITOR_ACCESS_EVENT', 'vt_prefix', '固定前缀', 'FIXED', 'GAD-VT', 1, '通行事件编号前缀 GAD-VT'
    UNION ALL SELECT 202612171600000208, 'GAD_VISITOR_ACCESS_EVENT', 'vt_seq', '流水号', 'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000209, 'GAD_VISITOR_IMPORT_BATCH', 'vm_prefix', '固定前缀', 'FIXED', 'GAD-VM', 1, '导入批次号前缀 GAD-VM'
    UNION ALL SELECT 202612171600000210, 'GAD_VISITOR_IMPORT_BATCH', 'vm_seq', '流水号', 'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000211, 'GAD_VISITOR_EXPORT_TASK', 'vq_prefix', '固定前缀', 'FIXED', 'GAD-VQ', 1, '导出任务号前缀 GAD-VQ'
    UNION ALL SELECT 202612171600000212, 'GAD_VISITOR_EXPORT_TASK', 'vq_seq', '流水号', 'SEQUENCE', NULL, 2, '6 位顺序号'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code AND r.version = 1 AND r.del_flag = '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s
                   WHERE s.rule_id = r.id AND s.segment_code = x.segment_code);

-- ============================================================
-- 3) 页面菜单（12 个，parent_id=4653 行政管理；order_num 21–32）
-- ============================================================

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, 4653, x.order_num, x.path, x.component, '', '',
       1, 0, 'C', '0', '0', x.perms, '#', 'admin', NOW(), x.remark
FROM (
    SELECT 4900 AS menu_id, '访客档案' AS menu_name, 21 AS order_num, 'visitor-profile' AS path,
           'gad/visitor/profile/index' AS component, 'gad:visitor:profile:list' AS perms,
           'GAD-05.1 访客档案管理' AS remark
    UNION ALL SELECT 4901, '来访预约', 22, 'visitor-appointment', 'gad/visitor/appointment/index', 'gad:visitor:appointment:list', 'GAD-05.2 来访预约'
    UNION ALL SELECT 4902, '来访申请', 23, 'visitor-application', 'gad/visitor/application/index', 'gad:visitor:application:list', 'GAD-05.3 来访申请'
    UNION ALL SELECT 4903, '来访审核', 24, 'visitor-review', 'gad/visitor/review/index', 'gad:visitor:review:list', 'GAD-05.4 来访审核与确认'
    UNION ALL SELECT 4904, '身份核验', 25, 'visitor-verification', 'gad/visitor/verification/index', 'gad:visitor:verification:list', 'GAD-05.5 身份核验'
    UNION ALL SELECT 4905, '入访登记', 26, 'visitor-checkin', 'gad/visitor/checkin/index', 'gad:visitor:checkin:list', 'GAD-05.6 入访登记'
    UNION ALL SELECT 4906, '通行管理', 27, 'visitor-pass', 'gad/visitor/pass/index', 'gad:visitor:pass:list', 'GAD-05.7 通行管理'
    UNION ALL SELECT 4907, '接待安排', 28, 'visitor-reception', 'gad/visitor/reception/index', 'gad:visitor:reception:list', 'GAD-05.8 接待安排'
    UNION ALL SELECT 4908, '物品与车辆', 29, 'visitor-belonging', 'gad/visitor/belongings/index', 'gad:visitor:belonging:list', 'GAD-05.9 物品与车辆'
    UNION ALL SELECT 4909, '离访管理', 30, 'visitor-checkout', 'gad/visitor/checkout/index', 'gad:visitor:checkout:list', 'GAD-05.10 离访管理'
    UNION ALL SELECT 4910, '异常与限制名单', 31, 'visitor-exception', 'gad/visitor/exception/index', 'gad:visitor:exception:list', 'GAD-05.11 异常及限制名单'
    UNION ALL SELECT 4911, '访客统计', 32, 'visitor-stats', 'gad/visitor/stats/index', 'gad:visitor:stats:view', 'GAD-05.12 统计'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

-- ============================================================
-- 4) 按钮权限（77 个，menu_id 4920–4996，菜单类型 F）
-- ============================================================

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, x.parent_id, x.order_num, '', NULL, NULL, '',
       1, 0, 'F', '0', '0', x.perms, '#', 'admin', NOW(), 'GAD-05 访客管理'
FROM (
    -- 05.1 访客档案（4900）
    SELECT 4920 AS menu_id, '档案查询' AS menu_name, 4900 AS parent_id, 1 AS order_num, 'gad:visitor:profile:query' AS perms
    UNION ALL SELECT 4921, '档案编辑', 4900, 2, 'gad:visitor:profile:edit'
    UNION ALL SELECT 4922, '档案合并', 4900, 3, 'gad:visitor:profile:merge'
    UNION ALL SELECT 4923, '档案删除（误建）', 4900, 4, 'gad:visitor:profile:remove'
    UNION ALL SELECT 4924, '证件记录查看', 4900, 5, 'gad:visitor:identity:view'
    UNION ALL SELECT 4925, '证件明文查看', 4900, 6, 'gad:visitor:identity:reveal'
    UNION ALL SELECT 4926, '资质管理', 4900, 7, 'gad:visitor:qualification:manage'
    UNION ALL SELECT 4927, '单位联系人管理', 4900, 8, 'gad:visitor:contact:manage'
    UNION ALL SELECT 4928, '访客分类管理', 4900, 9, 'gad:visitor:category:manage'
    UNION ALL SELECT 4929, '敏感资料访问日志', 4900, 10, 'gad:visitor:dataaccess:list'
    UNION ALL SELECT 4930, '历史台账导入', 4900, 11, 'gad:visitor:import:manage'
    UNION ALL SELECT 4931, '脱敏导出', 4900, 12, 'gad:visitor:export:manage'
    -- 05.2 来访预约（4901）
    UNION ALL SELECT 4932, '预约查询', 4901, 1, 'gad:visitor:appointment:query'
    UNION ALL SELECT 4933, '预约新增', 4901, 2, 'gad:visitor:appointment:add'
    UNION ALL SELECT 4934, '预约修改', 4901, 3, 'gad:visitor:appointment:edit'
    UNION ALL SELECT 4935, '预约提交', 4901, 4, 'gad:visitor:appointment:submit'
    UNION ALL SELECT 4936, '预约取消', 4901, 5, 'gad:visitor:appointment:cancel'
    UNION ALL SELECT 4937, '预约变更', 4901, 6, 'gad:visitor:appointment:change'
    -- 05.3 来访申请（4902）
    UNION ALL SELECT 4938, '申请查询', 4902, 1, 'gad:visitor:application:query'
    UNION ALL SELECT 4939, '申请新增（含临时来访）', 4902, 2, 'gad:visitor:application:add'
    UNION ALL SELECT 4940, '申请修改', 4902, 3, 'gad:visitor:application:edit'
    UNION ALL SELECT 4941, '申请提交', 4902, 4, 'gad:visitor:application:submit'
    UNION ALL SELECT 4942, '申请取消', 4902, 5, 'gad:visitor:application:cancel'
    UNION ALL SELECT 4943, '被访人确认', 4902, 6, 'gad:visitor:application:confirm'
    -- 05.4 来访审核（4903）
    UNION ALL SELECT 4944, '审核查询', 4903, 1, 'gad:visitor:review:query'
    UNION ALL SELECT 4945, '审核通过', 4903, 2, 'gad:visitor:review:confirm'
    UNION ALL SELECT 4946, '审核驳回', 4903, 3, 'gad:visitor:review:reject'
    UNION ALL SELECT 4947, '审核退回', 4903, 4, 'gad:visitor:review:return'
    -- 05.5 身份核验（4904）
    UNION ALL SELECT 4948, '核验查询', 4904, 1, 'gad:visitor:verification:query'
    UNION ALL SELECT 4949, '身份匹配', 4904, 2, 'gad:visitor:verification:match'
    UNION ALL SELECT 4950, '核验建档', 4904, 3, 'gad:visitor:verification:verify'
    -- 05.6 入访登记（4905）
    UNION ALL SELECT 4951, '入访查询', 4905, 1, 'gad:visitor:checkin:query'
    UNION ALL SELECT 4952, '入访登记', 4905, 2, 'gad:visitor:checkin:add'
    UNION ALL SELECT 4953, '入访修改', 4905, 3, 'gad:visitor:checkin:edit'
    UNION ALL SELECT 4954, '确认入厂', 4905, 4, 'gad:visitor:checkin:enter'
    UNION ALL SELECT 4955, '拒绝入厂', 4905, 5, 'gad:visitor:checkin:reject'
    UNION ALL SELECT 4956, '标记异常', 4905, 6, 'gad:visitor:checkin:abnormal'
    -- 05.7 通行管理（4906）
    UNION ALL SELECT 4957, '通行证查询', 4906, 1, 'gad:visitor:pass:query'
    UNION ALL SELECT 4958, '通行证发放', 4906, 2, 'gad:visitor:pass:issue'
    UNION ALL SELECT 4959, '通行证归还', 4906, 3, 'gad:visitor:pass:return'
    UNION ALL SELECT 4960, '通行证撤销', 4906, 4, 'gad:visitor:pass:revoke'
    UNION ALL SELECT 4961, '通行证延期', 4906, 5, 'gad:visitor:pass:extend'
    UNION ALL SELECT 4962, '通行证挂失', 4906, 6, 'gad:visitor:pass:lost'
    UNION ALL SELECT 4963, '通行事件查询', 4906, 7, 'gad:visitor:access:query'
    UNION ALL SELECT 4964, '通行事件登记', 4906, 8, 'gad:visitor:access:report'
    -- 05.8 接待安排（4907）
    UNION ALL SELECT 4965, '接待查询', 4907, 1, 'gad:visitor:reception:query'
    UNION ALL SELECT 4966, '接待新增', 4907, 2, 'gad:visitor:reception:add'
    UNION ALL SELECT 4967, '接待修改', 4907, 3, 'gad:visitor:reception:edit'
    UNION ALL SELECT 4968, '接待开始', 4907, 4, 'gad:visitor:reception:start'
    UNION ALL SELECT 4969, '接待完成', 4907, 5, 'gad:visitor:reception:complete'
    UNION ALL SELECT 4970, '接待取消', 4907, 6, 'gad:visitor:reception:cancel'
    -- 05.9 物品与车辆（4908）
    UNION ALL SELECT 4971, '物品查询', 4908, 1, 'gad:visitor:belonging:query'
    UNION ALL SELECT 4972, '物品登记', 4908, 2, 'gad:visitor:belonging:add'
    UNION ALL SELECT 4973, '物品放行确认', 4908, 3, 'gad:visitor:belonging:approve'
    UNION ALL SELECT 4974, '物品出入核对', 4908, 4, 'gad:visitor:belonging:check'
    UNION ALL SELECT 4975, '车辆查询', 4908, 5, 'gad:visitor:vehicle:query'
    UNION ALL SELECT 4976, '车辆登记', 4908, 6, 'gad:visitor:vehicle:add'
    UNION ALL SELECT 4977, '车辆入场', 4908, 7, 'gad:visitor:vehicle:entry'
    UNION ALL SELECT 4978, '车辆离场', 4908, 8, 'gad:visitor:vehicle:exit'
    UNION ALL SELECT 4979, '停车登记', 4908, 9, 'gad:visitor:vehicle:parking'
    -- 05.10 离访管理（4909）
    UNION ALL SELECT 4980, '离访查询', 4909, 1, 'gad:visitor:checkout:query'
    UNION ALL SELECT 4981, '离厂登记', 4909, 2, 'gad:visitor:checkout:add'
    UNION ALL SELECT 4982, '核实离访', 4909, 3, 'gad:visitor:checkout:verify'
    UNION ALL SELECT 4983, '延期查询', 4909, 4, 'gad:visitor:extension:query'
    UNION ALL SELECT 4984, '延期申请', 4909, 5, 'gad:visitor:extension:add'
    UNION ALL SELECT 4985, '延期确认', 4909, 6, 'gad:visitor:extension:approve'
    -- 05.11 异常及限制名单（4910）
    UNION ALL SELECT 4986, '异常查询', 4910, 1, 'gad:visitor:exception:query'
    UNION ALL SELECT 4987, '异常登记', 4910, 2, 'gad:visitor:exception:add'
    UNION ALL SELECT 4988, '异常处理', 4910, 3, 'gad:visitor:exception:process'
    UNION ALL SELECT 4989, '异常解决', 4910, 4, 'gad:visitor:exception:resolve'
    UNION ALL SELECT 4990, '异常复核关闭', 4910, 5, 'gad:visitor:exception:verify'
    UNION ALL SELECT 4991, '限制名单查询', 4910, 6, 'gad:visitor:restriction:query'
    UNION ALL SELECT 4992, '限制名单新增', 4910, 7, 'gad:visitor:restriction:add'
    UNION ALL SELECT 4993, '限制名单复核通过', 4910, 8, 'gad:visitor:restriction:confirm'
    UNION ALL SELECT 4994, '限制名单复核驳回', 4910, 9, 'gad:visitor:restriction:reject'
    UNION ALL SELECT 4995, '限制名单解除', 4910, 10, 'gad:visitor:restriction:revoke'
    UNION ALL SELECT 4996, '限制名单期限变更', 4910, 11, 'gad:visitor:restriction:extend'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

-- ============================================================
-- 5) admin 角色授权（role_key='admin' 可见全部 GAD-05 菜单）
-- ============================================================

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, m.menu_id
FROM sys_role r
JOIN sys_menu m ON m.menu_id BETWEEN 4900 AND 4999
WHERE r.role_key = 'admin'
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm
                   WHERE rm.role_id = r.role_id AND rm.menu_id = m.menu_id);

-- ============================================================
-- 6) 自校验（期望 rules=11 / segments=22 / menus=89）
-- ============================================================

SELECT (SELECT COUNT(*) FROM sys_number_rule
         WHERE rule_code LIKE 'GAD_VISITOR%' AND version = 1 AND del_flag = '0') AS rules_added,
       (SELECT COUNT(*) FROM sys_number_rule_segment s
         JOIN sys_number_rule r ON r.id = s.rule_id
         WHERE r.rule_code LIKE 'GAD_VISITOR%' AND r.version = 1 AND r.del_flag = '0') AS segments_added,
       (SELECT COUNT(*) FROM sys_menu WHERE menu_id BETWEEN 4900 AND 4999) AS menus_added;
