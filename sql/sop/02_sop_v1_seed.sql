-- 02_sop_v1_seed.sql（sql/sop，SOP-01 首批种子脚本，配合 01_sop_v1_ddl.sql）
-- SOP-01 / BORY-SOP-001：SOP 标准中心字典 / 菜单权限 / 编码中心规则 / DMS 业务类型 / 默认审核策略种子。
-- 执行库：aerps（主库 mysql 容器，127.0.0.1:3306）。
--
-- 原因：SOP 域状态机与枚举值域按规格 §3.1 全量入字典；§10 权限码全集合入菜单；
--   编号一律走编码中心 sys_number_rule（§11/惯例 §9，不用 sys_code_rule 旧池，规避码空间冲突；
--   仓内无现网转储可喂 check-code-rule-collisions.sh，本批不新增 sys_code_rule 规则，冲突体检不适用——
--   已在交付报告登记）。审核策略必须预置 policy_code='DEFAULT'（AUDIT-01 G3 纪律，缺行新分类 SOP 无法提交审核）。
-- 幂等：字典按 dict_type/(dict_type,dict_value) NOT EXISTS 防重；菜单按 perms NOT EXISTS 防重；
--   编码规则按 rule_code NOT EXISTS 防重；文件业务类型按 business_type NOT EXISTS 防重。
-- 回滚：
--   DELETE FROM sys_dict_data WHERE dict_type LIKE 'sop\_%';
--   DELETE FROM sys_dict_type WHERE dict_type LIKE 'sop\_%';
--   DELETE FROM sys_menu WHERE perms LIKE 'sop:%';  -- 含目录/菜单/按钮（按 perms 定位后连带删父目录见注释）
--   DELETE s FROM sys_number_rule_segment s JOIN sys_number_rule r ON r.id=s.rule_id WHERE r.business_type LIKE 'SOP\_%';
--   DELETE FROM sys_number_rule WHERE business_type LIKE 'SOP\_%';
--   DELETE FROM sys_file_attachment_type WHERE business_type IN ('SOP_VERSION','SOP_STANDARD');
--   DELETE FROM sys_file_business_type WHERE business_type IN ('SOP_VERSION','SOP_STANDARD');
--   DELETE FROM sop_review_policy WHERE policy_code='DEFAULT';
-- 执行后：deploy/scripts/register-migration.sh sql/sop/02_sop_v1_seed.sql "SOP-01 字典/菜单/编码/策略种子"。
--
-- @author bory @date 2026-12-27

SET NAMES utf8mb4;

-- ============ 1) sys_dict_type ============

INSERT INTO `sys_dict_type` (`dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `remark`)
SELECT x.dict_name, x.dict_type, '0', 'admin', NOW(), x.remark
FROM (
    SELECT 'SOP版本状态(七态)' AS dict_name, 'sop_version_status' AS dict_type, '基线6：DRAFT/REVIEWING/SCHEDULED/EFFECTIVE/SUSPENDED/SUPERSEDED/RETIRED；驳回/通过非状态' AS remark
    UNION ALL SELECT 'SOP主档状态', 'sop_master_status', 'ACTIVE/DISABLED/ARCHIVED；只表达文件停用，与版本状态不得互推(X10)'
    UNION ALL SELECT 'SOP分类状态', 'sop_category_status', 'ENABLED/DISABLED'
    UNION ALL SELECT 'SOP风险等级', 'sop_risk_level', '审核策略解析输入'
    UNION ALL SELECT 'SOP步骤类型', 'sop_step_type', '编制侧8值；FE-05五类交互由step_type+三属性派生'
    UNION ALL SELECT 'SOP媒体类型', 'sop_media_kind', 'IMAGE/VIDEO/PDF'
    UNION ALL SELECT 'SOP媒体角色', 'sop_media_role', '封面/步骤图/视频/参考资料'
    UNION ALL SELECT 'SOP审核结论', 'sop_review_result', 'APPROVED/REJECTED/RETURNED；结论不是版本状态'
    UNION ALL SELECT 'SOP审核阶段', 'sop_review_stage_code', '值域由策略stage_code配置（CONTENT/SAFETY/DEPT/QA…），不写死（G3-1）'
    UNION ALL SELECT 'SOP策略状态', 'sop_policy_status', 'ENABLED/DISABLED；DEFAULT策略必须存在且ENABLED'
    UNION ALL SELECT 'SOP发布类型', 'sop_release_type', 'NORMAL/EMERGENCY/ROLLBACK'
    UNION ALL SELECT 'SOP发布状态', 'sop_release_status', '独立于版本生命周期(I3)；单阶段实现不出现FAILED(C10)'
    UNION ALL SELECT 'SOP阅读渠道', 'sop_read_channel', 'WORKSTATION/APP/PC'
    UNION ALL SELECT 'SOP签收状态', 'sop_ack_status', 'PENDING/ACKED/EXPIRED；永不删除只置过期(G08)'
    UNION ALL SELECT 'SOP签收过期原因', 'sop_ack_expire_reason', 'SUPERSEDED/SUSPENDED/RETIRED/MANUAL'
    UNION ALL SELECT 'SOP培训类型', 'sop_training_type', '业务枚举必扩，DB只限长度不进CHECK（PM-68B 四#5）'
    UNION ALL SELECT 'SOP培训来源', 'sop_train_source', 'INTERNAL/EXTERNAL'
    UNION ALL SELECT 'SOP培训结果', 'sop_training_result', 'PASS/FAIL；与签收互不写'
    UNION ALL SELECT 'SOP打印回收状态', 'sop_print_status', 'ISSUED/RECOVERED/LOST'
) x
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` d WHERE d.`dict_type` = x.dict_type);

-- ============ 2) sys_dict_data ============

INSERT INTO `sys_dict_data` (`dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `remark`)
SELECT x.dict_sort, x.dict_label, x.dict_value, x.dict_type, '', x.list_class, x.is_default, '0', 'admin', NOW(), x.remark
FROM (
    SELECT 1 AS dict_sort, '草稿' AS dict_label, 'DRAFT' AS dict_value, 'sop_version_status' AS dict_type, 'default' AS list_class, 'Y' AS is_default, '可编辑；唯一可原位改内容的状态' AS remark
    UNION ALL SELECT 2, '审核中', 'REVIEWING', 'sop_version_status', 'primary', 'N', '内容冻结，仅审核可写'
    UNION ALL SELECT 3, '待生效', 'SCHEDULED', 'sop_version_status', 'warning', 'N', '已发布未生效；不进主档当前有效指针(G2-1)'
    UNION ALL SELECT 4, '生效中', 'EFFECTIVE', 'sop_version_status', 'success', 'N', '当前有效；一码至多一个(I1)'
    UNION ALL SELECT 5, '已暂停', 'SUSPENDED', 'sop_version_status', 'danger', 'N', '紧急暂停；不动指针(T1边界2)'
    UNION ALL SELECT 6, '已顶替', 'SUPERSEDED', 'sop_version_status', 'info', 'N', '保留历史'
    UNION ALL SELECT 7, '已废止', 'RETIRED', 'sop_version_status', 'info', 'N', '不可回、不物理删'
    UNION ALL SELECT 1, '启用', 'ACTIVE', 'sop_master_status', 'success', 'Y', ''
    UNION ALL SELECT 2, '停用', 'DISABLED', 'sop_master_status', 'danger', 'N', '文件停用，不表达版本'
    UNION ALL SELECT 3, '归档', 'ARCHIVED', 'sop_master_status', 'info', 'N', ''
    UNION ALL SELECT 1, '启用', 'ENABLED', 'sop_category_status', 'success', 'Y', ''
    UNION ALL SELECT 2, '停用', 'DISABLED', 'sop_category_status', 'danger', 'N', ''
    UNION ALL SELECT 1, '高', 'HIGH', 'sop_risk_level', 'danger', 'N', '审核策略解析输入'
    UNION ALL SELECT 2, '中', 'MEDIUM', 'sop_risk_level', 'warning', 'N', ''
    UNION ALL SELECT 3, '低', 'LOW', 'sop_risk_level', 'success', 'N', ''
    UNION ALL SELECT 4, '常规', 'NORMAL', 'sop_risk_level', 'default', 'Y', 'DDL默认值'
    UNION ALL SELECT 1, '文字', 'TEXT', 'sop_step_type', 'default', 'Y', ''
    UNION ALL SELECT 2, '图片', 'IMAGE', 'sop_step_type', 'default', 'N', ''
    UNION ALL SELECT 3, '视频', 'VIDEO', 'sop_step_type', 'default', 'N', ''
    UNION ALL SELECT 4, '参数', 'PARAMETER', 'sop_step_type', 'primary', 'N', '参数判定闭区间L<=x<=U'
    UNION ALL SELECT 5, '检查清单', 'CHECKLIST', 'sop_step_type', 'default', 'N', ''
    UNION ALL SELECT 6, '警告', 'WARNING', 'sop_step_type', 'warning', 'N', '安全警告可独立成步'
    UNION ALL SELECT 7, '确认', 'CONFIRM', 'sop_step_type', 'default', 'N', ''
    UNION ALL SELECT 8, '质检引用', 'QMS_REFERENCE', 'sop_step_type', 'default', 'N', '只引用检验计划，不复制检验项'
    UNION ALL SELECT 1, '图片', 'IMAGE', 'sop_media_kind', 'default', 'N', ''
    UNION ALL SELECT 2, '视频', 'VIDEO', 'sop_media_kind', 'default', 'N', '可空可缺，图文可独立发布'
    UNION ALL SELECT 3, 'PDF', 'PDF', 'sop_media_kind', 'default', 'N', ''
    UNION ALL SELECT 1, '封面', 'COVER', 'sop_media_role', 'default', 'N', ''
    UNION ALL SELECT 2, '步骤图', 'STEP', 'sop_media_role', 'default', 'N', ''
    UNION ALL SELECT 3, '视频', 'VIDEO', 'sop_media_role', 'default', 'N', ''
    UNION ALL SELECT 4, '参考资料', 'REFERENCE', 'sop_media_role', 'default', 'N', ''
    UNION ALL SELECT 1, '通过', 'APPROVED', 'sop_review_result', 'success', 'N', ''
    UNION ALL SELECT 2, '驳回', 'REJECTED', 'sop_review_result', 'danger', 'N', '驳回→版本回DRAFT，非状态'
    UNION ALL SELECT 3, '退回', 'RETURNED', 'sop_review_result', 'warning', 'N', '退回→版本回DRAFT，意见必填'
    UNION ALL SELECT 4, '提交占位', 'SUBMITTED', 'sop_review_result', 'info', 'N', '提交时写入的流水占位行（review_order=0），非审核结论'
    UNION ALL SELECT 1, '内容审核', 'CONTENT', 'sop_review_stage_code', 'default', 'N', '默认策略阶段实例'
    UNION ALL SELECT 2, '安全审核', 'SAFETY', 'sop_review_stage_code', 'default', 'N', ''
    UNION ALL SELECT 3, '部门审核', 'DEPT', 'sop_review_stage_code', 'default', 'N', ''
    UNION ALL SELECT 4, '品质审核', 'QA', 'sop_review_stage_code', 'default', 'N', ''
    UNION ALL SELECT 1, '启用', 'ENABLED', 'sop_policy_status', 'success', 'Y', ''
    UNION ALL SELECT 2, '停用', 'DISABLED', 'sop_policy_status', 'danger', 'N', ''
    UNION ALL SELECT 1, '常规发布', 'NORMAL', 'sop_release_type', 'default', 'Y', ''
    UNION ALL SELECT 2, '紧急发布', 'EMERGENCY', 'sop_release_type', 'danger', 'N', ''
    UNION ALL SELECT 3, '回退发布', 'ROLLBACK', 'sop_release_type', 'warning', 'N', '回退=建新版本走审核发布，不把SUPERSEDED改回'
    UNION ALL SELECT 1, '准备中', 'PREPARING', 'sop_release_status', 'default', 'N', '两阶段发布预留'
    UNION ALL SELECT 2, '已发布', 'PUBLISHED', 'sop_release_status', 'success', 'Y', ''
    UNION ALL SELECT 3, '已取消', 'CANCELLED', 'sop_release_status', 'info', 'N', ''
    UNION ALL SELECT 4, '失败', 'FAILED', 'sop_release_status', 'danger', 'N', '仅PREPARING后失败；事务内失败回滚不留行'
    UNION ALL SELECT 1, '工位终端', 'WORKSTATION', 'sop_read_channel', 'default', 'Y', ''
    UNION ALL SELECT 2, '移动APP', 'APP', 'sop_read_channel', 'default', 'N', ''
    UNION ALL SELECT 3, 'PC', 'PC', 'sop_read_channel', 'default', 'N', ''
    UNION ALL SELECT 1, '待签收', 'PENDING', 'sop_ack_status', 'warning', 'Y', ''
    UNION ALL SELECT 2, '已签收', 'ACKED', 'sop_ack_status', 'success', 'N', ''
    UNION ALL SELECT 3, '已过期', 'EXPIRED', 'sop_ack_status', 'info', 'N', '永不删除只置过期'
    UNION ALL SELECT 1, '新版顶替', 'SUPERSEDED', 'sop_ack_expire_reason', 'default', 'N', ''
    UNION ALL SELECT 2, '版本暂停', 'SUSPENDED', 'sop_ack_expire_reason', 'default', 'N', ''
    UNION ALL SELECT 3, '版本废止', 'RETIRED', 'sop_ack_expire_reason', 'default', 'N', ''
    UNION ALL SELECT 4, '人工过期', 'MANUAL', 'sop_ack_expire_reason', 'default', 'N', ''
    UNION ALL SELECT 1, '首次培训', 'INITIAL', 'sop_training_type', 'default', 'N', ''
    UNION ALL SELECT 2, '变更培训', 'CHANGE', 'sop_training_type', 'default', 'N', ''
    UNION ALL SELECT 3, '复训', 'REFRESH', 'sop_training_type', 'default', 'N', ''
    UNION ALL SELECT 4, '在岗培训', 'ON_JOB', 'sop_training_type', 'default', 'N', ''
    UNION ALL SELECT 5, '复证', 'RECERT', 'sop_training_type', 'default', 'N', ''
    UNION ALL SELECT 6, '转岗培训', 'TRANSFER', 'sop_training_type', 'default', 'N', ''
    UNION ALL SELECT 7, '其他', 'OTHER', 'sop_training_type', 'default', 'N', ''
    UNION ALL SELECT 1, '内部', 'INTERNAL', 'sop_train_source', 'default', 'N', ''
    UNION ALL SELECT 2, '外部', 'EXTERNAL', 'sop_train_source', 'default', 'N', ''
    UNION ALL SELECT 1, '合格', 'PASS', 'sop_training_result', 'success', 'N', ''
    UNION ALL SELECT 2, '不合格', 'FAIL', 'sop_training_result', 'danger', 'N', ''
    UNION ALL SELECT 1, '已发放', 'ISSUED', 'sop_print_status', 'warning', 'Y', ''
    UNION ALL SELECT 2, '已回收', 'RECOVERED', 'sop_print_status', 'success', 'N', ''
    UNION ALL SELECT 3, '挂失', 'LOST', 'sop_print_status', 'danger', 'N', '本稿推荐补挂失态闭环制度'
) x
WHERE NOT EXISTS (
    SELECT 1 FROM `sys_dict_data` d WHERE d.`dict_type` = x.dict_type AND d.`dict_value` = x.dict_value
);

-- ============ 3) sys_menu：目录 + 页面 + 按钮（§10 权限全集合） ============
-- 菜单 ID 自增不占固定号段（惯例 §5），父节点按 perms/name 定位。

INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT 'SOP标准中心', 0, 46, 'sop', NULL, NULL, '', 1, 0, 'M', '0', '0', NULL, 'documentation', 'admin', NOW()
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_menu` m WHERE m.`menu_name` = 'SOP标准中心' AND m.`menu_type` = 'M' AND m.`parent_id` = 0);

SET @sop_dir := (SELECT menu_id FROM `sys_menu` WHERE `menu_name` = 'SOP标准中心' AND `menu_type` = 'M' AND `parent_id` = 0 LIMIT 1);

INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT 'SOP标准档案', @sop_dir, 1, 'standard', 'sop/standard/index', NULL, '', 1, 0, 'C', '0', '0', 'sop:standard:list', 'form', 'admin', NOW()
FROM DUAL
WHERE @sop_dir IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` m WHERE m.`perms` = 'sop:standard:list');

SET @sop_std_menu := (SELECT menu_id FROM `sys_menu` WHERE `perms` = 'sop:standard:list' LIMIT 1);

INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT x.menu_name, @sop_std_menu, x.order_num, '', NULL, NULL, '', 1, 0, 'F', '0', '0', x.perms, '#', 'admin', NOW()
FROM (
    SELECT 'SOP查询' AS menu_name, 1 AS order_num, 'sop:standard:query' AS perms
    UNION ALL SELECT 'SOP新增', 2, 'sop:standard:add'
    UNION ALL SELECT 'SOP编辑', 3, 'sop:standard:edit'
    UNION ALL SELECT '提交审核', 4, 'sop:standard:submit'
    UNION ALL SELECT '审核(通过/驳回)', 5, 'sop:standard:approve'
    UNION ALL SELECT '发布(生效切换)', 6, 'sop:standard:publish'
    UNION ALL SELECT '暂停/恢复/废止', 7, 'sop:standard:withdraw'
    UNION ALL SELECT '版本历史/快照回放', 8, 'sop:standard:version'
) x
WHERE @sop_std_menu IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` m WHERE m.`perms` = x.perms);

-- 受控打印发放/回收（§10 唯一打印权限串，PM-68B 八：0 新增权限串）
INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT '受控打印', @sop_dir, 2, 'print', 'sop/print/index', NULL, '', 1, 0, 'C', '0', '0', 'sop:print:issue', 'printer', 'admin', NOW()
FROM DUAL
WHERE @sop_dir IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` m WHERE m.`perms` = 'sop:print:issue');

-- 员工侧动作：阅读上报 + 版本签收（C19：sop:read:ack 保留为员工侧动作码）
INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`)
SELECT 'SOP阅读签收', @sop_dir, 3, 'read', 'sop/read/index', NULL, '', 1, 0, 'C', '0', '0', 'sop:read:ack', 'checkbox', 'admin', NOW()
FROM DUAL
WHERE @sop_dir IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` m WHERE m.`perms` = 'sop:read:ack');

-- ============ 4) 编码中心 sys_number_rule（§11：编号双体系取编码中心，不新增 sys_code_rule） ============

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
    SELECT 202612271000000001 AS id, 'SOP_MASTER' AS rule_code, 'SOP主档编号' AS rule_name,
           'SOP_MASTER' AS business_type, 'SOP-XXXXXX（规格§1 编号：sop_code，创建后不可改）' AS remark
    UNION ALL SELECT 202612271000000002, 'SOP_RELEASE', 'SOP发布编号', 'SOP_RELEASE',
           'SOP-REL-XXXXXX（G1-5 发布事件编号）'
    UNION ALL SELECT 202612271000000003, 'SOP_PRINT', 'SOP打印批次号', 'SOP_PRINT',
           'SOP-PRT-XXXXXX（受控打印发放 print_no）'
    UNION ALL SELECT 202612271000000004, 'SOP_TRAINING', 'SOP培训记录编号', 'SOP_TRAINING',
           'SOP-TR-XXXXXX（PM-68B 四#2 新增规则类型）'
) x
WHERE NOT EXISTS (SELECT 1 FROM `sys_number_rule` r WHERE r.`rule_code` = x.rule_code);

INSERT INTO `sys_number_rule_segment`
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value,
       x.segment_order, 1, x.remark, NOW()
FROM (
    SELECT 202612271000000101 AS id, 'SOP_MASTER' AS rule_code, 'master_prefix' AS segment_code,
           'SOP前缀' AS segment_name, 'FIXED' AS segment_type, 'SOP-' AS segment_value, 1 AS segment_order,
           '固定前缀 SOP-' AS remark
    UNION ALL SELECT 202612271000000102, 'SOP_MASTER', 'master_seq', 'SOP顺序号', 'SEQUENCE', NULL, 2, '6位顺序号'
    UNION ALL SELECT 202612271000000103, 'SOP_RELEASE', 'release_prefix', '发布前缀', 'FIXED', 'SOP-REL-', 1, '固定前缀 SOP-REL-'
    UNION ALL SELECT 202612271000000104, 'SOP_RELEASE', 'release_seq', '发布顺序号', 'SEQUENCE', NULL, 2, '6位顺序号'
    UNION ALL SELECT 202612271000000105, 'SOP_PRINT', 'print_prefix', '打印前缀', 'FIXED', 'SOP-PRT-', 1, '固定前缀 SOP-PRT-'
    UNION ALL SELECT 202612271000000106, 'SOP_PRINT', 'print_seq', '打印顺序号', 'SEQUENCE', NULL, 2, '6位顺序号'
    UNION ALL SELECT 202612271000000107, 'SOP_TRAINING', 'training_prefix', '培训前缀', 'FIXED', 'SOP-TR-', 1, '固定前缀 SOP-TR-'
    UNION ALL SELECT 202612271000000108, 'SOP_TRAINING', 'training_seq', '培训顺序号', 'SEQUENCE', NULL, 2, '6位顺序号'
) x
JOIN `sys_number_rule` r ON r.`rule_code` = x.rule_code
WHERE NOT EXISTS (SELECT 1 FROM `sys_number_rule_segment` s WHERE s.`id` = x.id);

-- version_no（V1.0/V2.0 人读编号）为「同 sop 内递增序号」语义，非全局码空间，
-- 编码中心全 SEQUENCE 无法表达 V{主}.{次} 语义：采用值=应用层按 version_seq 渲染
-- "V{seq}.0"（保证同 sop 内唯一与人读稳定），编码中心不建规则；此为决策点自裁（见交付报告）。

-- ============ 5) DMS 文件业务类型种子（SOP 媒体/附件本体走 DMS，索引基线 2） ============

INSERT INTO `sys_file_business_type`
    (id, business_type, business_name, module_code, status, max_file_count, max_file_size, allow_file_category)
SELECT x.id, x.business_type, x.business_name, 'SOP', 'ENABLED', 0, 0, 'IMAGE,VIDEO,DOCUMENT'
FROM (
    SELECT 9000101 AS id, 'SOP_VERSION' AS business_type, 'SOP版本资料(媒体/步骤附件)' AS business_name
    UNION ALL SELECT 9000102, 'SOP_STANDARD', 'SOP主档附件(参考资料/受控文本)'
) x
WHERE NOT EXISTS (SELECT 1 FROM `sys_file_business_type` t WHERE t.`business_type` = x.business_type)
  AND NOT EXISTS (SELECT 1 FROM `sys_file_business_type` t WHERE t.`id` = x.id);

INSERT INTO `sys_file_attachment_type`
    (id, business_type, attachment_type, attachment_name, status, max_count, sort_order)
SELECT x.id, x.business_type, x.attachment_type, x.attachment_name, 'ENABLED', 0, x.sort_order
FROM (
    SELECT 9100101 AS id, 'SOP_VERSION' AS business_type, 'MEDIA' AS attachment_type, '版本正式资料' AS attachment_name, 1 AS sort_order
    UNION ALL SELECT 9100102, 'SOP_VERSION', 'EVIDENCE', '审核/发布留痕附件', 2
    UNION ALL SELECT 9100103, 'SOP_STANDARD', 'REFERENCE', '主档参考附件', 1
) x
WHERE NOT EXISTS (
    SELECT 1 FROM `sys_file_attachment_type` a
    WHERE a.`business_type` = x.business_type AND a.`attachment_type` = x.attachment_type
)
AND NOT EXISTS (SELECT 1 FROM `sys_file_attachment_type` a WHERE a.`id` = x.id);

-- ============ 6) 审核策略 DEFAULT 兜底行（G3 纪律：必须存在 policy_code='DEFAULT' 且 ENABLED） ============

INSERT INTO `sop_review_policy`
    (id, policy_code, policy_name, category_id, risk_level, stage_count, status, effective_time,
     create_by, create_time, update_by, update_time, remark, is_deleted, version)
SELECT 202612272000000001, 'DEFAULT', '默认两级审核策略(内容→部门)', NULL, NULL, 2, 'ENABLED', NULL,
       'admin', NOW(), 'admin', NOW(),
       '三层解析兜底（AUDIT-01 5.2 约束1）：分类×风险→分类通配→DEFAULT；缺行则新分类SOP无法提交审核', 0, 0
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sop_review_policy` p WHERE p.`policy_code` = 'DEFAULT');

INSERT INTO `sop_review_policy_stage`
    (id, policy_id, stage_no, stage_code, stage_name, reviewer_role, reviewer_user_id,
     must_all_pass, allow_skip, create_by, create_time, update_by, update_time, remark, is_deleted, version)
SELECT x.id, p.id, x.stage_no, x.stage_code, x.stage_name, x.reviewer_role, NULL,
       1, 0, 'admin', NOW(), 'admin', NOW(), x.remark, 0, 0
FROM (
    SELECT 202612272000000101 AS id, 1 AS stage_no, 'CONTENT' AS stage_code, '内容审核' AS stage_name,
           'SOP_ENGINEER' AS reviewer_role, '默认策略阶段1（两阶段仅是DEFAULT策略的一个实例，C11）' AS remark
    UNION ALL SELECT 202612272000000102, 2, 'DEPT', '部门审核', 'SOP_OWNER_LEAD', '默认策略阶段2（末轮）'
) x
JOIN `sop_review_policy` p ON p.`policy_code` = 'DEFAULT'
WHERE NOT EXISTS (SELECT 1 FROM `sop_review_policy_stage` s WHERE s.`id` = x.id);

-- 只读后置校验（人工核对，不连库执行）：
--   SELECT COUNT(*) FROM sys_dict_type WHERE dict_type LIKE 'sop\_%';            -- 期望 19
--   SELECT COUNT(*) FROM sys_dict_data WHERE dict_type LIKE 'sop\_%';            -- 期望 60
--   SELECT COUNT(*) FROM sys_menu WHERE perms LIKE 'sop:%';                      -- 期望 11（1目录+3菜单+7按钮…按实际列）
--   SELECT COUNT(*) FROM sys_number_rule WHERE business_type LIKE 'SOP\_%';      -- 期望 4
--   SELECT COUNT(*) FROM sop_review_policy WHERE policy_code='DEFAULT' AND status='ENABLED';  -- 期望 1
