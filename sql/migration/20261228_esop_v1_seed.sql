-- 20261228_esop_v1_seed.sql（sql/migration，MES ESOP 首批种子，配合 20261228_esop_v1_ddl.sql）
-- MES-ESOP-01 / BORY-SOP-002：ESOP 字典（§3.2 值域 + §8 五态四态）、菜单权限全集合（§10.2/10.3/10.5/10.6）、
--   编码中心 ESOP 编号注册、sys_file_business_type ESOP 证据类型、mes_operation_master 种子说明。
-- 执行库：aerps（主库 mysql 容器，127.0.0.1:3306）。
--
-- 幂等：字典按 dict_type/(dict_type,dict_value) NOT EXISTS 防重；菜单按 perms NOT EXISTS 防重；
--   编码规则按 rule_code NOT EXISTS 防重；文件业务类型按 business_type NOT EXISTS 防重。
-- 回滚：
--   DELETE FROM sys_dict_data WHERE dict_type LIKE 'mes_esop_%' OR dict_type = 'mes_operation_status';
--   DELETE FROM sys_dict_type WHERE dict_type LIKE 'mes_esop_%' OR dict_type = 'mes_operation_status';
--   DELETE FROM sys_menu WHERE perms LIKE 'mes:esop:%';
--   DELETE s FROM sys_number_rule_segment s JOIN sys_number_rule r ON r.id=s.rule_id WHERE r.rule_code IN ('ESOP_RULE','ESOP_ISSUE');
--   DELETE FROM sys_number_rule WHERE rule_code IN ('ESOP_RULE','ESOP_ISSUE');
--   DELETE FROM sys_file_attachment_type WHERE business_type = 'ESOP_EVIDENCE';
--   DELETE FROM sys_file_business_type WHERE business_type = 'ESOP_EVIDENCE';
-- 执行后：deploy/scripts/register-migration.sh sql/migration/20261228_esop_v1_seed.sql "MES ESOP v1 字典/菜单/编码/文件类型种子"
--
-- 编号双体系说明（惯例 §9）：本批只走编码中心 sys_number_rule，不新增 sys_code_rule 规则，
--   码空间冲突体检（scripts/quality-gates/check-code-rule-collisions.sh）不适用；已在交付报告登记。
--
-- @author bory @date 2026-12-28

SET NAMES utf8mb4;

-- ============ 1) sys_dict_type ============

INSERT INTO `sys_dict_type` (`dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `remark`)
SELECT x.dict_name, x.dict_type, '0', 'admin', NOW(), x.remark
FROM (
    SELECT 'ESOP规则状态' AS dict_name, 'mes_esop_rule_status' AS dict_type, '适用轴：DRAFT/ACTIVE/INACTIVE/STALE；STALE=SOP暂停废止事件联动或复检待办（行链不可变）' AS remark
    UNION ALL SELECT 'ESOP维度匹配模式', 'mes_esop_match_mode', '适用轴：EXACT/ANY；未知≠通配（上下文缺值EXACT不命中）'
    UNION ALL SELECT 'ESOP匹配请求模式', 'mes_esop_match_request_mode', '匹配轴：FORMAL/TEST/REPLAY（Z06三动作拆分；BI03统计排除TEST的载体）'
    UNION ALL SELECT 'ESOP匹配主记录状态', 'mes_esop_match_status', '匹配轴五态：SUCCESS/EMPTY/CONFLICT/INCOMPLETE_CONTEXT/ERROR；一次请求一次终态（8.2）'
    UNION ALL SELECT 'ESOP候选裁决状态', 'mes_esop_candidate_status', '裁决轴四态：SELECTED/VERSION_CONFLICT/MISSING/REJECTED + 正交标记（Q10/C12）'
    UNION ALL SELECT 'ESOP上下文来源', 'mes_esop_context_source', 'ORDER_DESIGN（订单design_snapshot只读，不回写）/MANUAL/REPLAY'
    UNION ALL SELECT 'ESOP执行主状态', 'mes_esop_exec_status', '执行轴四值：IN_PROGRESS/COMPLETED/ABORTED/SUSPENDED；任何态不回写产量'
    UNION ALL SELECT 'ESOP步骤进度轴', 'mes_esop_step_progress_status', '进度轴：PENDING/IN_PROGRESS/SUBMITTED；与结果轴两轴并存不合并（V01）'
    UNION ALL SELECT 'ESOP步骤结果轴', 'mes_esop_step_result_status', '结果轴五值：PASS/PARTIAL/WARN_ACK/FAIL/SKIPPED'
    UNION ALL SELECT 'ESOP参数判定结果', 'mes_esop_param_check_result', 'PASS/FAIL；判定闭区间L≤x≤U，与生效区间左闭右开两套语义（FE-G41）'
    UNION ALL SELECT 'ESOP证据来源', 'mes_esop_evidence_source', '证据轴四类：SITE_PHOTO/CHECK_IMAGE/MEASURE_REPORT/VIDEO'
    UNION ALL SELECT 'ESOP证据复核状态', 'mes_esop_evidence_review_status', 'PENDING/CONFIRMED/REJECTED（主管确认）'
    UNION ALL SELECT 'ESOP证据绑定状态', 'mes_esop_evidence_bind_status', 'BOUND/FAILED；绑定失败置FAILED不留TEMPORARY孤儿（A03-30）'
    UNION ALL SELECT 'ESOP缺陷类型', 'mes_esop_issue_type', '异常轴四值：CONTENT_ERROR/NOT_MATCH_REALITY/MISSING_STEP/UNCLEAR；跨域异常走登记层引用'
    UNION ALL SELECT 'ESOP缺陷主状态', 'mes_esop_issue_status', '主状态四态：OPEN/ACKED/FIXING/CLOSED（U02主+子两列）'
    UNION ALL SELECT 'ESOP缺陷子状态', 'mes_esop_issue_sub_status', '九态细化（业务枚举只进字典不进CHECK）'
    UNION ALL SELECT 'ESOP缺陷严重程度', 'mes_esop_issue_severity', '不得由严重程度推导处理权限/阻断范围（U08硬规则）'
    UNION ALL SELECT 'ESOP阻断级别', 'mes_esop_blocking_level', '一期只支持L1/L2步骤/作业级；L3/L4无载体（FE-G49/D27）'
    UNION ALL SELECT 'ESOP工序主档状态', 'mes_operation_status', 'ENABLED/DISABLED'
) x
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` t WHERE t.`dict_type` = x.dict_type);

-- ============ 2) sys_dict_data ============

INSERT INTO `sys_dict_data` (`dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `remark`)
SELECT x.dict_sort, x.dict_label, x.dict_value, x.dict_type, '', x.list_class, x.is_default, '0', 'admin', NOW(), x.remark
FROM (
    SELECT 1 AS dict_sort, '草稿' AS dict_label, 'DRAFT' AS dict_value, 'mes_esop_rule_status' AS dict_type, 'default' AS list_class, 'Y' AS is_default, '新建/换版新行的初始态；仅DRAFT可改条件字段' AS remark
    UNION ALL SELECT 2, '生效', 'ACTIVE', 'mes_esop_rule_status', 'success', 'N', '发布后进入；不可原位改业务字段（行链不可变）'
    UNION ALL SELECT 3, '停用', 'INACTIVE', 'mes_esop_rule_status', 'info', 'N', '手工停用（关区间写审计）'
    UNION ALL SELECT 4, '失联', 'STALE', 'mes_esop_rule_status', 'warning', 'N', 'SOP暂停/废止事件联动标记 + 复检待办（APPLICABILITY_STALE不自动失效）'
    UNION ALL SELECT 1, '精确', 'EXACT', 'mes_esop_match_mode', 'default', 'N', 'EXACT→值非空（CHECK成对）；未知≠通配'
    UNION ALL SELECT 2, '任意', 'ANY', 'mes_esop_match_mode', 'default', 'N', 'ANY→值为空；路线/系列/类别/指定模具一期恒ANY灰显'
    UNION ALL SELECT 1, '正式', 'FORMAL', 'mes_esop_match_request_mode', 'success', 'Y', '现场正式匹配（execute）'
    UNION ALL SELECT 2, '模拟', 'TEST', 'mes_esop_match_request_mode', 'warning', 'N', '管理端模拟（test，分权Z11）；BI03正式统计排除'
    UNION ALL SELECT 3, '回放', 'REPLAY', 'mes_esop_match_request_mode', 'default', 'N', '只读历史快照恒等回放，不重算（Z06）'
    UNION ALL SELECT 1, '命中成功', 'SUCCESS', 'mes_esop_match_status', 'success', 'N', '有选中候选'
    UNION ALL SELECT 2, '无命中', 'EMPTY', 'mes_esop_match_status', 'info', 'N', '含兜底后仍无；生成SOP缺失提示不阻断（OBSERVE）'
    UNION ALL SELECT 3, '版本冲突', 'CONFLICT', 'mes_esop_match_status', 'warning', 'N', '同SOP不同版本同时命中；首期OBSERVE两版本都留不选（Y02/M13/D13）'
    UNION ALL SELECT 4, '上下文不完整', 'INCOMPLETE_CONTEXT', 'mes_esop_match_status', 'danger', 'N', '仅必需维度缺失（product+operation+time+source）；路线/BOM/工位缺失不判（C25）'
    UNION ALL SELECT 5, '引擎异常', 'ERROR', 'mes_esop_match_status', 'danger', 'N', '留痕error_code/error_message'
    UNION ALL SELECT 1, '选中', 'SELECTED', 'mes_esop_candidate_status', 'success', 'N', '进入结果集'
    UNION ALL SELECT 2, '版本冲突', 'VERSION_CONFLICT', 'mes_esop_candidate_status', 'warning', 'N', '保留不选，可解释'
    UNION ALL SELECT 3, '缺失', 'MISSING', 'mes_esop_candidate_status', 'danger', 'N', '声明应命中却无版本可给；端口缺席/悬空引用同此语义（不阻断）'
    UNION ALL SELECT 4, '拒绝', 'REJECTED', 'mes_esop_candidate_status', 'info', 'N', '命中但有效性校验被拒（版本SUSPENDED/SUPERSEDED等非EFFECTIVE）'
    UNION ALL SELECT 1, '订单设计快照', 'ORDER_DESIGN', 'mes_esop_context_source', 'default', 'Y', '来源=production_order.design_snapshot，只读不回写（B4）'
    UNION ALL SELECT 2, '手工补录', 'MANUAL', 'mes_esop_context_source', 'default', 'N', '管理端模拟/补录'
    UNION ALL SELECT 3, '回放', 'REPLAY', 'mes_esop_context_source', 'default', 'N', '回放上下文取自既有match快照'
    UNION ALL SELECT 1, '进行中', 'IN_PROGRESS', 'mes_esop_exec_status', 'primary', 'Y', '默认态'
    UNION ALL SELECT 2, '已完成', 'COMPLETED', 'mes_esop_exec_status', 'success', 'N', 'CanFinish三门槛齐备才允许（8.6）'
    UNION ALL SELECT 3, '终止', 'ABORTED', 'mes_esop_exec_status', 'danger', 'N', '不回写产量'
    UNION ALL SELECT 4, '挂起', 'SUSPENDED', 'mes_esop_exec_status', 'warning', 'N', '被阻断/挂起；CanResume四条件恢复（8.6）'
    UNION ALL SELECT 1, '待执行', 'PENDING', 'mes_esop_step_progress_status', 'info', 'Y', ''
    UNION ALL SELECT 2, '执行中', 'IN_PROGRESS', 'mes_esop_step_progress_status', 'primary', 'N', ''
    UNION ALL SELECT 3, '已提交', 'SUBMITTED', 'mes_esop_step_progress_status', 'success', 'N', '重提追加detail行，进度轴可回拨（明细不覆盖）'
    UNION ALL SELECT 1, '合格', 'PASS', 'mes_esop_step_result_status', 'success', 'N', ''
    UNION ALL SELECT 2, '部分完成', 'PARTIAL', 'mes_esop_step_result_status', 'warning', 'N', ''
    UNION ALL SELECT 3, '告警放行', 'WARN_ACK', 'mes_esop_step_result_status', 'warning', 'N', '授权人/时间/原因留痕（V13/D23）'
    UNION ALL SELECT 4, '不合格', 'FAIL', 'mes_esop_step_result_status', 'danger', 'N', '阻断CanFinish'
    UNION ALL SELECT 5, '授权跳过', 'SKIPPED', 'mes_esop_step_result_status', 'info', 'N', '必带skip_reason；安全关键不得跳（G06/D22）'
    UNION ALL SELECT 1, '合格', 'PASS', 'mes_esop_param_check_result', 'success', 'N', '后端闭区间终判'
    UNION ALL SELECT 2, '不合格', 'FAIL', 'mes_esop_param_check_result', 'danger', 'N', ''
    UNION ALL SELECT 1, '现场照片', 'SITE_PHOTO', 'mes_esop_evidence_source', 'default', 'N', ''
    UNION ALL SELECT 2, '点检图', 'CHECK_IMAGE', 'mes_esop_evidence_source', 'default', 'N', ''
    UNION ALL SELECT 3, '测量报告', 'MEASURE_REPORT', 'mes_esop_evidence_source', 'default', 'N', ''
    UNION ALL SELECT 4, '视频', 'VIDEO', 'mes_esop_evidence_source', 'default', 'N', ''
    UNION ALL SELECT 1, '待复核', 'PENDING', 'mes_esop_evidence_review_status', 'warning', 'Y', ''
    UNION ALL SELECT 2, '已确认', 'CONFIRMED', 'mes_esop_evidence_review_status', 'success', 'N', ''
    UNION ALL SELECT 3, '已驳回', 'REJECTED', 'mes_esop_evidence_review_status', 'danger', 'N', ''
    UNION ALL SELECT 1, '已绑定', 'BOUND', 'mes_esop_evidence_bind_status', 'success', 'Y', '上传与绑定同一事务语义闭环'
    UNION ALL SELECT 2, '绑定失败', 'FAILED', 'mes_esop_evidence_bind_status', 'danger', 'N', '提示重采，绝不留TEMPORARY孤儿'
    UNION ALL SELECT 1, '内容错误', 'CONTENT_ERROR', 'mes_esop_issue_type', 'danger', 'N', 'SOP文件缺陷专表四类型'
    UNION ALL SELECT 2, '与实际不符', 'NOT_MATCH_REALITY', 'mes_esop_issue_type', 'warning', 'N', ''
    UNION ALL SELECT 3, '缺少步骤', 'MISSING_STEP', 'mes_esop_issue_type', 'warning', 'N', ''
    UNION ALL SELECT 4, '表述不清', 'UNCLEAR', 'mes_esop_issue_type', 'default', 'N', ''
    UNION ALL SELECT 1, '待受理', 'OPEN', 'mes_esop_issue_status', 'warning', 'Y', ''
    UNION ALL SELECT 2, '已受理', 'ACKED', 'mes_esop_issue_status', 'primary', 'N', ''
    UNION ALL SELECT 3, '处理中', 'FIXING', 'mes_esop_issue_status', 'default', 'N', ''
    UNION ALL SELECT 4, '已关闭', 'CLOSED', 'mes_esop_issue_status', 'success', 'N', '硬前置：fixed_version_id非空（U03）'
    UNION ALL SELECT 1, '已上报', 'REPORTED', 'mes_esop_issue_sub_status', 'default', 'Y', ''
    UNION ALL SELECT 2, '待分配', 'PENDING_ASSIGNMENT', 'mes_esop_issue_sub_status', 'warning', 'N', ''
    UNION ALL SELECT 3, '已分配', 'ASSIGNED', 'mes_esop_issue_sub_status', 'default', 'N', ''
    UNION ALL SELECT 4, '处理中', 'PROCESSING', 'mes_esop_issue_sub_status', 'default', 'N', ''
    UNION ALL SELECT 5, '待复核', 'PENDING_REVIEW', 'mes_esop_issue_sub_status', 'warning', 'N', ''
    UNION ALL SELECT 6, '已解决', 'RESOLVED', 'mes_esop_issue_sub_status', 'success', 'N', ''
    UNION ALL SELECT 7, '待恢复', 'PENDING_RESUME', 'mes_esop_issue_sub_status', 'warning', 'N', 'CanResume校验中'
    UNION ALL SELECT 8, '已驳回', 'REJECTED', 'mes_esop_issue_sub_status', 'danger', 'N', ''
    UNION ALL SELECT 9, '已重开', 'REOPENED', 'mes_esop_issue_sub_status', 'warning', 'N', '重开独立操作，reopen_count+1不修改原历史'
    UNION ALL SELECT 1, '高', 'HIGH', 'mes_esop_issue_severity', 'danger', 'N', '安全类默认；安全类缺失不得判豁免（8.4/§8硬规则）'
    UNION ALL SELECT 2, '中', 'MEDIUM', 'mes_esop_issue_severity', 'warning', 'Y', '规则默认生成'
    UNION ALL SELECT 3, '低', 'LOW', 'mes_esop_issue_severity', 'info', 'N', ''
    UNION ALL SELECT 1, '步骤级', 'L1', 'mes_esop_blocking_level', 'warning', 'N', ''
    UNION ALL SELECT 2, '作业级', 'L2', 'mes_esop_blocking_level', 'danger', 'N', ''
    UNION ALL SELECT 1, '启用', 'ENABLED', 'mes_operation_status', 'success', 'Y', ''
    UNION ALL SELECT 2, '停用', 'DISABLED', 'mes_operation_status', 'danger', 'N', ''
) x
WHERE NOT EXISTS (
    SELECT 1 FROM `sys_dict_data` d WHERE d.`dict_type` = x.dict_type AND d.`dict_value` = x.dict_value
);

-- ============ 3) sys_menu：目录 + 页面 + 按钮（§10.2/10.3/10.5/10.6 权限全集合） ============
-- 菜单 ID 自增不占固定号段（惯例 §5），父节点按 perms/name 定位。

INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT 'ESOP现场管理', 0, 47, 'mes-esop', NULL, NULL, '', 1, 0, 'M', '0', '0', NULL, 'guide', 'admin', NOW()
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_menu` m WHERE m.`menu_name` = 'ESOP现场管理' AND m.`menu_type` = 'M' AND m.`parent_id` = 0);

SET @esop_dir := (SELECT menu_id FROM `sys_menu` WHERE `menu_name` = 'ESOP现场管理' AND `menu_type` = 'M' AND `parent_id` = 0 LIMIT 1);

-- 3.1 适用规则配置页（§10.2 九接口 × 八权限；test/execute 分权在匹配页）
INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT 'ESOP适用规则', @esop_dir, 1, 'rule', 'mes/esop/rule/index', NULL, '', 1, 0, 'C', '0', '0', 'mes:esop:rule:list', 'form', 'admin', NOW()
FROM DUAL
WHERE @esop_dir IS NOT NULL AND NOT EXISTS (SELECT 1 FROM `sys_menu` m WHERE m.`perms` = 'mes:esop:rule:list');

SET @esop_rule_menu := (SELECT menu_id FROM `sys_menu` WHERE `perms` = 'mes:esop:rule:list' LIMIT 1);

INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT x.menu_name, @esop_rule_menu, x.order_num, '', NULL, NULL, '', 1, 0, 'F', '0', '0', x.perms, '#', 'admin', NOW()
FROM (
    SELECT '规则查询/历史命中' AS menu_name, 1 AS order_num, 'mes:esop:rule:query' AS perms
    UNION ALL SELECT '规则新增', 2, 'mes:esop:rule:add'
    UNION ALL SELECT '规则编辑(仅DRAFT)', 3, 'mes:esop:rule:edit'
    UNION ALL SELECT '冲突预检', 4, 'mes:esop:rule:check'
    UNION ALL SELECT '规则发布(关旧建新)', 5, 'mes:esop:rule:publish'
    UNION ALL SELECT '规则停用', 6, 'mes:esop:rule:disable'
    UNION ALL SELECT '行链版本', 7, 'mes:esop:rule:version'
) x
WHERE @esop_rule_menu IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` m WHERE m.`perms` = x.perms);

-- 3.2 匹配与追溯页（§10.3；test 与 execute 必须两个权限 Z11/FE-G21）
INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT 'ESOP匹配追溯', @esop_dir, 2, 'match', 'mes/esop/match/index', NULL, '', 1, 0, 'C', '0', '0', 'mes:esop:match:query', 'search', 'admin', NOW()
FROM DUAL
WHERE @esop_dir IS NOT NULL AND NOT EXISTS (SELECT 1 FROM `sys_menu` m WHERE m.`perms` = 'mes:esop:match:query');

SET @esop_match_menu := (SELECT menu_id FROM `sys_menu` WHERE `perms` = 'mes:esop:match:query' LIMIT 1);

INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT x.menu_name, @esop_match_menu, x.order_num, '', NULL, NULL, '', 1, 0, 'F', '0', '0', x.perms, '#', 'admin', NOW()
FROM (
    SELECT '匹配模拟(TEST)' AS menu_name, 1 AS order_num, 'mes:esop:match:test' AS perms
    UNION ALL SELECT '正式匹配(EXECUTE)', 2, 'mes:esop:match:execute'
    UNION ALL SELECT '匹配历史', 3, 'mes:esop:match:history'
    UNION ALL SELECT '历史回放(只读)', 4, 'mes:esop:match:replay'
) x
WHERE @esop_match_menu IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` m WHERE m.`perms` = x.perms);

-- 3.3 执行与证据页（§10.5）
INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT 'ESOP执行证据', @esop_dir, 3, 'execution', 'mes/esop/execution/index', NULL, '', 1, 0, 'C', '0', '0', 'mes:esop:execution:list', 'list', 'admin', NOW()
FROM DUAL
WHERE @esop_dir IS NOT NULL AND NOT EXISTS (SELECT 1 FROM `sys_menu` m WHERE m.`perms` = 'mes:esop:execution:list');

SET @esop_exec_menu := (SELECT menu_id FROM `sys_menu` WHERE `perms` = 'mes:esop:execution:list' LIMIT 1);

INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT x.menu_name, @esop_exec_menu, x.order_num, '', NULL, NULL, '', 1, 0, 'F', '0', '0', x.perms, '#', 'admin', NOW()
FROM (
    SELECT '执行创建/提交' AS menu_name, 1 AS order_num, 'mes:esop:execution:submit' AS perms
    UNION ALL SELECT 'WARN_ACK/SKIP授权(专业归口)', 2, 'mes:esop:execution:ack-authorize'
    UNION ALL SELECT '证据上传关联', 3, 'mes:esop:evidence:upload'
    UNION ALL SELECT '证据复核/作废', 4, 'mes:esop:evidence:review'
) x
WHERE @esop_exec_menu IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` m WHERE m.`perms` = x.perms);

-- 3.4 异常处理中心页（§10.6 七权限；resume 与 close 必须分权）
INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT 'ESOP异常中心', @esop_dir, 4, 'exception', 'mes/esop/exception/index', NULL, '', 1, 0, 'C', '0', '0', 'mes:esop:exception:list', 'warning', 'admin', NOW()
FROM DUAL
WHERE @esop_dir IS NOT NULL AND NOT EXISTS (SELECT 1 FROM `sys_menu` m WHERE m.`perms` = 'mes:esop:exception:list');

SET @esop_issue_menu := (SELECT menu_id FROM `sys_menu` WHERE `perms` = 'mes:esop:exception:list' LIMIT 1);

INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT x.menu_name, @esop_issue_menu, x.order_num, '', NULL, NULL, '', 1, 0, 'F', '0', '0', x.perms, '#', 'admin', NOW()
FROM (
    SELECT '异常登记(SOP缺陷)', 1 AS order_num, 'mes:esop:exception:add' AS perms
    UNION ALL SELECT '分派/改派', 2, 'mes:esop:exception:assign'
    UNION ALL SELECT '处理/重开', 3, 'mes:esop:exception:process'
    UNION ALL SELECT '复核', 4, 'mes:esop:exception:review'
    UNION ALL SELECT '恢复放行(resume-check)', 5, 'mes:esop:exception:resume'
    UNION ALL SELECT '关闭(挂整改新版本)', 6, 'mes:esop:exception:close'
) x
WHERE @esop_issue_menu IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` m WHERE m.`perms` = x.perms);

-- 角色↔权限码映射另行核定（FE-01 §七补注：权限审计区分机制层与配置层），本批不写 sys_role_menu。

-- ============ 4) 编码中心 sys_number_rule（§1：applicability_code/issue_no 走编码中心，不在应用拼串） ============
-- 注册 ESOP_RULE（规则编号）与 ESOP_ISSUE（缺陷单号）两池。
-- 说明：mes_esop_match.request_key 由调用方生成（8.8），不走编码中心；
--   「匹配批次」如需展示号，可在二期于 match 表加 batch_no 列再注册号池——一期不建（避免无载体编号）。
--   pm_task_sop_binding 的绑定编号属 bory-plm/PM 产出物域（§9.1），由 PM 侧代理注册，本批不越界。

INSERT INTO `sys_number_rule`
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT x.id, x.rule_code, x.rule_name, x.business_type, 1, 100, NULL,
       'NEVER', 'GLOBAL', NULL, 1, 1, 6,
       NULL, 'EXPAND', NULL, NULL, 1, x.remark,
       'admin', NOW(), 'admin', NOW(), '0'
FROM (
    SELECT 202612281000000001 AS id, 'ESOP_RULE' AS rule_code, 'ESOP适用规则编号' AS rule_name,
           'ESOP_RULE' AS business_type, 'ESOP-RULE-XXXXXX（mes_esop_applicability.applicability_code，行链共用一码）' AS remark
    UNION ALL SELECT 202612281000000002, 'ESOP_ISSUE', 'ESOP缺陷单号', 'ESOP_ISSUE',
           'ESOP-ISSUE-XXXXXX（mes_esop_issue.issue_no）'
) x
WHERE NOT EXISTS (SELECT 1 FROM `sys_number_rule` r WHERE r.`rule_code` = x.rule_code);

INSERT INTO `sys_number_rule_segment`
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value,
       x.segment_order, 1, x.remark, NOW()
FROM (
    SELECT 202612281000000101 AS id, 'ESOP_RULE' AS rule_code, 'rule_prefix' AS segment_code,
           '规则前缀' AS segment_name, 'FIXED' AS segment_type, 'ESOP-RULE' AS segment_value, 1 AS segment_order,
           '固定前缀 ESOP-RULE' AS remark
    UNION ALL SELECT 202612281000000102, 'ESOP_RULE', 'rule_seq', '规则顺序号',
           'SEQUENCE', NULL, 2, '6位顺序号'
    UNION ALL SELECT 202612281000000103, 'ESOP_ISSUE', 'issue_prefix', '缺陷前缀',
           'FIXED', 'ESOP-ISSUE', 1, '固定前缀 ESOP-ISSUE'
    UNION ALL SELECT 202612281000000104, 'ESOP_ISSUE', 'issue_seq', '缺陷顺序号',
           'SEQUENCE', NULL, 2, '6位顺序号'
) x
JOIN `sys_number_rule` r ON r.`rule_code` = x.rule_code
WHERE NOT EXISTS (SELECT 1 FROM `sys_number_rule_segment` s WHERE s.`id` = x.id);

-- ============ 5) DMS 统一文件业务类型（ESOP 证据） ============
-- business_type=ESOP_EVIDENCE：execution/evidence 上传证据经 POST /api/common/v1/files/bind 绑定，
--   落 sys_file_relation；FileBusinessHandler 注册在 bory-mes 内实现
--   （com.bory.mes.production.config.MesEsopFileBusinessHandlerConfig，照 crm/gad 模式）——
--   该实现产生源码边 bory-mes -> bory-dms，已登记 /tmp/bory-sop-dev/ratchet-needs.md，
--   待棘轮基线维护者把 ("bory-mes", Set.of(..., "bory-dms")) 加入 ALLOWED_BUSINESS_EDGES 并补基线条数。
-- id 段位说明：9000101-9000103 已被 sop 种子占用、9000104+ 为 CRM，本批取 9000201/9100201 避让。

INSERT INTO `sys_file_business_type`
    (id, business_type, business_name, module_code, status, max_file_count, max_file_size, allow_file_category)
SELECT x.id, x.business_type, x.business_name, 'MES', 'ENABLED', 0, 0, 'IMAGE,VIDEO,DOCUMENT'
FROM (
    SELECT 9000201 AS id, 'ESOP_EVIDENCE' AS business_type, 'ESOP现场证据(照片/点检图/测量报告/视频)' AS business_name
) x
WHERE NOT EXISTS (SELECT 1 FROM `sys_file_business_type` t WHERE t.`business_type` = x.business_type)
  AND NOT EXISTS (SELECT 1 FROM `sys_file_business_type` t WHERE t.`id` = x.id);

INSERT INTO `sys_file_attachment_type`
    (id, business_type, attachment_type, attachment_name, status, max_count, sort_order)
SELECT x.id, x.business_type, x.attachment_type, x.attachment_name, 'ENABLED', 0, x.sort_order
FROM (
    SELECT 9100201 AS id, 'ESOP_EVIDENCE' AS business_type, 'EVIDENCE' AS attachment_type, '现场证据' AS attachment_name, 1 AS sort_order
) x
WHERE NOT EXISTS (
    SELECT 1 FROM `sys_file_attachment_type` a
    WHERE a.`business_type` = x.business_type AND a.`attachment_type` = x.attachment_type
);

-- ============ 6) mes_operation_master 种子说明（G10/D8，§11 采用值） ============
-- 残留 mes_routing_operation 共 14 行【不复活为权威主数据】：该表随 42 张 routing 归档链失效，
--   其 seq/name 组合未做归一化核对，直接 INSERT...SELECT 迁移会把归档口径灌进新锚点。
-- 纪律：由工艺员按 §3.3「20-40 条上线」人工核对现网报工 operation_name 分布后逐条导入；
--   导入模板（人工核对后手工执行，不在本脚本自动跑）：
-- INSERT INTO mes_operation_master
--     (id, op_code, op_name, normalized_name, status, create_by, create_time, update_by, update_time)
-- SELECT <雪花id>, CONCAT('OP-', LPAD(ROW_NUMBER() OVER (ORDER BY t.name), 4, '0')), t.name,
--        LOWER(REGEXP_REPLACE(t.name, '[[:space:]]+', '')), 'ENABLED', 'admin', NOW(3), 'admin', NOW(3)
-- FROM (SELECT DISTINCT operation_name AS name FROM production_work_report
--        WHERE operation_name IS NOT NULL AND operation_name <> '') t;

-- 只读后置校验（人工核对，不连库执行）：
--   SELECT COUNT(*) FROM sys_dict_type WHERE dict_type LIKE 'mes\_esop\_%' OR dict_type='mes_operation_status';  -- 期望 19
--   SELECT COUNT(*) FROM sys_dict_data WHERE dict_type LIKE 'mes\_esop\_%' OR dict_type='mes_operation_status';  -- 期望 63
--   SELECT COUNT(*) FROM sys_menu WHERE perms LIKE 'mes:esop:%';                    -- 期望 22（1目录+4页面+17按钮）
--   SELECT COUNT(*) FROM sys_number_rule WHERE rule_code IN ('ESOP_RULE','ESOP_ISSUE');  -- 期望 2
--   SELECT COUNT(*) FROM sys_file_business_type WHERE business_type='ESOP_EVIDENCE';      -- 期望 1
