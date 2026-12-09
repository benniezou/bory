-- ============================================================================
-- QMS V1.0 质量管理 —— 字典种子（幂等：按 dict_type + dict_value 守卫）
-- 命名：qms_<域>_<项>，值域来源：QMS V1.0 数据库与业务设计说明。
-- 执行顺序：01 建表 → 02 字典 → 03 编号规则 → 04 菜单 → 05 旧品保菜单隐藏。
-- ============================================================================

-- 检验类型 (qms_inspection_type)
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT 'QMS检验类型', 'qms_inspection_type', '0', 'admin', NOW(), 'QMS V1.0 设计定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'qms_inspection_type');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time)
SELECT d.dict_sort, d.dict_label, d.dict_value, d.dict_type, '', d.list_class, d.is_default, '0', 'admin', NOW()
FROM (
    SELECT 1 dict_sort, '来料检验' dict_label, 'IQC' dict_value, 'qms_inspection_type' dict_type, 'primary' list_class, 'Y' is_default UNION ALL
    SELECT 2, '首件检验', 'FAI', 'qms_inspection_type', 'primary', 'N' UNION ALL
    SELECT 3, '制程巡检', 'IPQC', 'qms_inspection_type', 'primary', 'N' UNION ALL
    SELECT 4, '工序检验', 'OPQC', 'qms_inspection_type', 'primary', 'N' UNION ALL
    SELECT 5, '成品检验', 'FQC', 'qms_inspection_type', 'primary', 'N' UNION ALL
    SELECT 6, '出货检验', 'OQC', 'qms_inspection_type', 'primary', 'N'
) d
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data x WHERE x.dict_type = d.dict_type AND x.dict_value = d.dict_value);

-- 检验任务状态 (qms_task_status)
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT 'QMS检验任务状态', 'qms_task_status', '0', 'admin', NOW(), 'QMS V1.0 设计定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'qms_task_status');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time)
SELECT d.dict_sort, d.dict_label, d.dict_value, d.dict_type, '', d.list_class, d.is_default, '0', 'admin', NOW()
FROM (
    SELECT 1 dict_sort, '待检验' dict_label, 'PENDING' dict_value, 'qms_task_status' dict_type, 'warning' list_class, 'Y' is_default UNION ALL
    SELECT 2, '已分配', 'ASSIGNED', 'qms_task_status', 'primary', 'N' UNION ALL
    SELECT 3, '检验中', 'IN_PROGRESS', 'qms_task_status', 'primary', 'N' UNION ALL
    SELECT 4, '已完成', 'COMPLETED', 'qms_task_status', 'success', 'N' UNION ALL
    SELECT 5, '已取消', 'CANCELLED', 'qms_task_status', 'info', 'N'
) d
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data x WHERE x.dict_type = d.dict_type AND x.dict_value = d.dict_value);

-- 优先级 (qms_priority)
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT 'QMS优先级', 'qms_priority', '0', 'admin', NOW(), 'QMS V1.0 设计定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'qms_priority');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time)
SELECT d.dict_sort, d.dict_label, d.dict_value, d.dict_type, '', d.list_class, d.is_default, '0', 'admin', NOW()
FROM (
    SELECT 1 dict_sort, '低' dict_label, 'LOW' dict_value, 'qms_priority' dict_type, 'info' list_class, 'N' is_default UNION ALL
    SELECT 2, '普通', 'NORMAL', 'qms_priority', 'primary', 'Y' UNION ALL
    SELECT 3, '高', 'HIGH', 'qms_priority', 'warning', 'N' UNION ALL
    SELECT 4, '紧急', 'URGENT', 'qms_priority', 'danger', 'N'
) d
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data x WHERE x.dict_type = d.dict_type AND x.dict_value = d.dict_value);

-- 任务来源 (qms_source_type)
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT 'QMS任务来源', 'qms_source_type', '0', 'admin', NOW(), 'QMS V1.0 设计定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'qms_source_type');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time)
SELECT d.dict_sort, d.dict_label, d.dict_value, d.dict_type, '', d.list_class, d.is_default, '0', 'admin', NOW()
FROM (
    SELECT 1 dict_sort, '采购收货' dict_label, 'PO_RECEIPT' dict_value, 'qms_source_type' dict_type, 'primary' list_class, 'N' is_default UNION ALL
    SELECT 2, '生产工单', 'MO', 'qms_source_type', 'primary', 'N' UNION ALL
    SELECT 3, '生产工序', 'MO_OPERATION', 'qms_source_type', 'primary', 'N' UNION ALL
    SELECT 4, '销售发货', 'SHIPMENT', 'qms_source_type', 'primary', 'N' UNION ALL
    SELECT 5, '手工创建', 'MANUAL', 'qms_source_type', 'info', 'Y' UNION ALL
    SELECT 6, '巡检排程', 'PATROL', 'qms_source_type', 'warning', 'N'
) d
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data x WHERE x.dict_type = d.dict_type AND x.dict_value = d.dict_value);

-- 执行单状态 (qms_order_status)
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT 'QMS检验执行单状态', 'qms_order_status', '0', 'admin', NOW(), 'QMS V1.0 设计定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'qms_order_status');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time)
SELECT d.dict_sort, d.dict_label, d.dict_value, d.dict_type, '', d.list_class, d.is_default, '0', 'admin', NOW()
FROM (
    SELECT 1 dict_sort, '检验中' dict_label, 'IN_PROGRESS' dict_value, 'qms_order_status' dict_type, 'primary' list_class, 'Y' is_default UNION ALL
    SELECT 2, '已提交', 'SUBMITTED', 'qms_order_status', 'warning', 'N' UNION ALL
    SELECT 3, '已确认', 'CONFIRMED', 'qms_order_status', 'success', 'N' UNION ALL
    SELECT 4, '已取消', 'CANCELLED', 'qms_order_status', 'info', 'N'
) d
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data x WHERE x.dict_type = d.dict_type AND x.dict_value = d.dict_value);

-- 总判定 (qms_overall_result)
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT 'QMS检验总判定', 'qms_overall_result', '0', 'admin', NOW(), 'QMS V1.0 设计定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'qms_overall_result');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time)
SELECT d.dict_sort, d.dict_label, d.dict_value, d.dict_type, '', d.list_class, d.is_default, '0', 'admin', NOW()
FROM (
    SELECT 1 dict_sort, '待判定' dict_label, 'PENDING' dict_value, 'qms_overall_result' dict_type, 'info' list_class, 'Y' is_default UNION ALL
    SELECT 2, '合格', 'PASS', 'qms_overall_result', 'success', 'N' UNION ALL
    SELECT 3, '不合格', 'FAIL', 'qms_overall_result', 'danger', 'N' UNION ALL
    SELECT 4, '让步接收', 'CONCESSION', 'qms_overall_result', 'warning', 'N'
) d
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data x WHERE x.dict_type = d.dict_type AND x.dict_value = d.dict_value);

-- 单项判定 (qms_item_judgement)
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT 'QMS单项判定', 'qms_item_judgement', '0', 'admin', NOW(), 'QMS V1.0 设计定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'qms_item_judgement');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time)
SELECT d.dict_sort, d.dict_label, d.dict_value, d.dict_type, '', d.list_class, d.is_default, '0', 'admin', NOW()
FROM (
    SELECT 1 dict_sort, '合格' dict_label, 'PASS' dict_value, 'qms_item_judgement' dict_type, 'success' list_class, 'N' is_default UNION ALL
    SELECT 2, '不合格', 'FAIL', 'qms_item_judgement', 'danger', 'N' UNION ALL
    SELECT 3, '不适用', 'NA', 'qms_item_judgement', 'info', 'N' UNION ALL
    SELECT 4, '待判定', 'PENDING', 'qms_item_judgement', 'warning', 'Y'
) d
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data x WHERE x.dict_type = d.dict_type AND x.dict_value = d.dict_value);

-- 数据类型 (qms_data_type)
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT 'QMS检验数据类型', 'qms_data_type', '0', 'admin', NOW(), 'QMS V1.0 设计定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'qms_data_type');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time)
SELECT d.dict_sort, d.dict_label, d.dict_value, d.dict_type, '', d.list_class, d.is_default, '0', 'admin', NOW()
FROM (
    SELECT 1 dict_sort, '数值型' dict_label, 'NUMERIC' dict_value, 'qms_data_type' dict_type, 'primary' list_class, 'Y' is_default UNION ALL
    SELECT 2, '文本型', 'TEXT', 'qms_data_type', 'info', 'N' UNION ALL
    SELECT 3, '选择型', 'OPTION', 'qms_data_type', 'primary', 'N' UNION ALL
    SELECT 4, '是否型', 'BOOLEAN', 'qms_data_type', 'primary', 'N'
) d
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data x WHERE x.dict_type = d.dict_type AND x.dict_value = d.dict_value);

-- 判定方式 (qms_judgement_type)
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT 'QMS判定方式', 'qms_judgement_type', '0', 'admin', NOW(), 'QMS V1.0 设计定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'qms_judgement_type');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time)
SELECT d.dict_sort, d.dict_label, d.dict_value, d.dict_type, '', d.list_class, d.is_default, '0', 'admin', NOW()
FROM (
    SELECT 1 dict_sort, '范围判定' dict_label, 'RANGE' dict_value, 'qms_judgement_type' dict_type, 'primary' list_class, 'Y' is_default UNION ALL
    SELECT 2, '精确值判定', 'EXACT', 'qms_judgement_type', 'primary', 'N' UNION ALL
    SELECT 3, '选项判定', 'OPTIONS', 'qms_judgement_type', 'primary', 'N' UNION ALL
    SELECT 4, '文本判定', 'TEXT', 'qms_judgement_type', 'info', 'N' UNION ALL
    SELECT 5, '是否判定', 'BOOLEAN', 'qms_judgement_type', 'primary', 'N' UNION ALL
    SELECT 6, '人工判定', 'MANUAL', 'qms_judgement_type', 'warning', 'N'
) d
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data x WHERE x.dict_type = d.dict_type AND x.dict_value = d.dict_value);

-- 方案状态 (qms_plan_status)
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT 'QMS方案状态', 'qms_plan_status', '0', 'admin', NOW(), 'QMS V1.0 设计定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'qms_plan_status');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time)
SELECT d.dict_sort, d.dict_label, d.dict_value, d.dict_type, '', d.list_class, d.is_default, '0', 'admin', NOW()
FROM (
    SELECT 1 dict_sort, '草稿' dict_label, 'DRAFT' dict_value, 'qms_plan_status' dict_type, 'info' list_class, 'Y' is_default UNION ALL
    SELECT 2, '已发布', 'PUBLISHED', 'qms_plan_status', 'success', 'N' UNION ALL
    SELECT 3, '已作废', 'OBSOLETE', 'qms_plan_status', 'danger', 'N'
) d
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data x WHERE x.dict_type = d.dict_type AND x.dict_value = d.dict_value);

-- 抽样模式 (qms_sampling_mode)
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT 'QMS抽样模式', 'qms_sampling_mode', '0', 'admin', NOW(), 'QMS V1.0 设计定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'qms_sampling_mode');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time)
SELECT d.dict_sort, d.dict_label, d.dict_value, d.dict_type, '', d.list_class, d.is_default, '0', 'admin', NOW()
FROM (
    SELECT 1 dict_sort, '全检' dict_label, 'FULL' dict_value, 'qms_sampling_mode' dict_type, 'primary' list_class, 'N' is_default UNION ALL
    SELECT 2, '固定样本', 'FIXED', 'qms_sampling_mode', 'primary', 'Y' UNION ALL
    SELECT 3, '百分比抽样', 'PERCENT', 'qms_sampling_mode', 'primary', 'N'
) d
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data x WHERE x.dict_type = d.dict_type AND x.dict_value = d.dict_value);

-- 不合格单状态 (qms_ncr_status)
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT 'QMS不合格单状态', 'qms_ncr_status', '0', 'admin', NOW(), 'QMS V1.0 设计定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'qms_ncr_status');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time)
SELECT d.dict_sort, d.dict_label, d.dict_value, d.dict_type, '', d.list_class, d.is_default, '0', 'admin', NOW()
FROM (
    SELECT 1 dict_sort, '待评审' dict_label, 'OPEN' dict_value, 'qms_ncr_status' dict_type, 'warning' list_class, 'Y' is_default UNION ALL
    SELECT 2, '评审中', 'REVIEWING', 'qms_ncr_status', 'primary', 'N' UNION ALL
    SELECT 3, '处置中', 'PROCESSING', 'qms_ncr_status', 'primary', 'N' UNION ALL
    SELECT 4, '验证中', 'VERIFYING', 'qms_ncr_status', 'warning', 'N' UNION ALL
    SELECT 5, '已关闭', 'CLOSED', 'qms_ncr_status', 'success', 'N' UNION ALL
    SELECT 6, '已取消', 'CANCELLED', 'qms_ncr_status', 'info', 'N'
) d
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data x WHERE x.dict_type = d.dict_type AND x.dict_value = d.dict_value);

-- 不合格来源 (qms_ncr_source)
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT 'QMS不合格来源', 'qms_ncr_source', '0', 'admin', NOW(), 'QMS V1.0 设计定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'qms_ncr_source');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time)
SELECT d.dict_sort, d.dict_label, d.dict_value, d.dict_type, '', d.list_class, d.is_default, '0', 'admin', NOW()
FROM (
    SELECT 1 dict_sort, '来料检验' dict_label, 'IQC' dict_value, 'qms_ncr_source' dict_type, 'primary' list_class, 'N' is_default UNION ALL
    SELECT 2, '首件检验', 'FAI', 'qms_ncr_source', 'primary', 'N' UNION ALL
    SELECT 3, '制程巡检', 'IPQC', 'qms_ncr_source', 'primary', 'N' UNION ALL
    SELECT 4, '工序检验', 'OPQC', 'qms_ncr_source', 'primary', 'N' UNION ALL
    SELECT 5, '成品检验', 'FQC', 'qms_ncr_source', 'primary', 'N' UNION ALL
    SELECT 6, '出货检验', 'OQC', 'qms_ncr_source', 'primary', 'N' UNION ALL
    SELECT 7, '客户投诉', 'CUSTOMER', 'qms_ncr_source', 'danger', 'N' UNION ALL
    SELECT 8, '手工登记', 'MANUAL', 'qms_ncr_source', 'info', 'Y'
) d
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data x WHERE x.dict_type = d.dict_type AND x.dict_value = d.dict_value);

-- 处置方式 (qms_disposition_type)
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT 'QMS处置方式', 'qms_disposition_type', '0', 'admin', NOW(), 'QMS V1.0 设计定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'qms_disposition_type');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time)
SELECT d.dict_sort, d.dict_label, d.dict_value, d.dict_type, '', d.list_class, d.is_default, '0', 'admin', NOW()
FROM (
    SELECT 1 dict_sort, '退货' dict_label, 'RETURN' dict_value, 'qms_disposition_type' dict_type, 'primary' list_class, 'N' is_default UNION ALL
    SELECT 2, '返工', 'REWORK', 'qms_disposition_type', 'warning', 'N' UNION ALL
    SELECT 3, '返修', 'REPAIR', 'qms_disposition_type', 'warning', 'N' UNION ALL
    SELECT 4, '报废', 'SCRAP', 'qms_disposition_type', 'danger', 'N' UNION ALL
    SELECT 5, '让步接收', 'USE_AS_IS', 'qms_disposition_type', 'warning', 'N' UNION ALL
    SELECT 6, '全检分选', 'SORTING', 'qms_disposition_type', 'primary', 'N'
) d
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data x WHERE x.dict_type = d.dict_type AND x.dict_value = d.dict_value);

-- 处置决定状态 (qms_disposition_status)
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT 'QMS处置决定状态', 'qms_disposition_status', '0', 'admin', NOW(), 'QMS V1.0 设计定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'qms_disposition_status');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time)
SELECT d.dict_sort, d.dict_label, d.dict_value, d.dict_type, '', d.list_class, d.is_default, '0', 'admin', NOW()
FROM (
    SELECT 1 dict_sort, '待审批' dict_label, 'PENDING' dict_value, 'qms_disposition_status' dict_type, 'warning' list_class, 'Y' is_default UNION ALL
    SELECT 2, '已批准', 'APPROVED', 'qms_disposition_status', 'success', 'N' UNION ALL
    SELECT 3, '已驳回', 'REJECTED', 'qms_disposition_status', 'danger', 'N' UNION ALL
    SELECT 4, '执行中', 'EXECUTING', 'qms_disposition_status', 'primary', 'N' UNION ALL
    SELECT 5, '已完成', 'COMPLETED', 'qms_disposition_status', 'success', 'N' UNION ALL
    SELECT 6, '已取消', 'CANCELLED', 'qms_disposition_status', 'info', 'N'
) d
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data x WHERE x.dict_type = d.dict_type AND x.dict_value = d.dict_value);

-- 处置执行状态 (qms_ncr_action_status)
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT 'QMS处置执行状态', 'qms_ncr_action_status', '0', 'admin', NOW(), 'QMS V1.0 设计定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'qms_ncr_action_status');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time)
SELECT d.dict_sort, d.dict_label, d.dict_value, d.dict_type, '', d.list_class, d.is_default, '0', 'admin', NOW()
FROM (
    SELECT 1 dict_sort, '待处理' dict_label, 'PENDING' dict_value, 'qms_ncr_action_status' dict_type, 'warning' list_class, 'Y' is_default UNION ALL
    SELECT 2, '执行中', 'IN_PROGRESS', 'qms_ncr_action_status', 'primary', 'N' UNION ALL
    SELECT 3, '待验证', 'WAIT_VERIFY', 'qms_ncr_action_status', 'warning', 'N' UNION ALL
    SELECT 4, '已完成', 'COMPLETED', 'qms_ncr_action_status', 'success', 'N' UNION ALL
    SELECT 5, '执行失败', 'FAILED', 'qms_ncr_action_status', 'danger', 'N' UNION ALL
    SELECT 6, '已取消', 'CANCELLED', 'qms_ncr_action_status', 'info', 'N'
) d
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data x WHERE x.dict_type = d.dict_type AND x.dict_value = d.dict_value);

-- 冻结状态 (qms_hold_status)
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT 'QMS冻结状态', 'qms_hold_status', '0', 'admin', NOW(), 'QMS V1.0 设计定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'qms_hold_status');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time)
SELECT d.dict_sort, d.dict_label, d.dict_value, d.dict_type, '', d.list_class, d.is_default, '0', 'admin', NOW()
FROM (
    SELECT 1 dict_sort, '冻结中' dict_label, 'HELD' dict_value, 'qms_hold_status' dict_type, 'danger' list_class, 'Y' is_default UNION ALL
    SELECT 2, '部分释放', 'PARTIAL_RELEASE', 'qms_hold_status', 'warning', 'N' UNION ALL
    SELECT 3, '已放行', 'RELEASED', 'qms_hold_status', 'success', 'N' UNION ALL
    SELECT 4, '已取消', 'CANCELLED', 'qms_hold_status', 'info', 'N'
) d
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data x WHERE x.dict_type = d.dict_type AND x.dict_value = d.dict_value);

-- 冻结范围 (qms_hold_scope)
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT 'QMS冻结范围', 'qms_hold_scope', '0', 'admin', NOW(), 'QMS V1.0 设计定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'qms_hold_scope');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time)
SELECT d.dict_sort, d.dict_label, d.dict_value, d.dict_type, '', d.list_class, d.is_default, '0', 'admin', NOW()
FROM (
    SELECT 1 dict_sort, '整批冻结' dict_label, 'LOT' dict_value, 'qms_hold_scope' dict_type, 'danger' list_class, 'Y' is_default UNION ALL
    SELECT 2, '不合格数量', 'DEFECT_QTY', 'qms_hold_scope', 'warning', 'N' UNION ALL
    SELECT 3, '指定数量', 'SELECTED_QTY', 'qms_hold_scope', 'warning', 'N'
) d
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data x WHERE x.dict_type = d.dict_type AND x.dict_value = d.dict_value);

-- 冻结事件类型 (qms_hold_event_type)
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT 'QMS冻结事件类型', 'qms_hold_event_type', '0', 'admin', NOW(), 'QMS V1.0 设计定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'qms_hold_event_type');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time)
SELECT d.dict_sort, d.dict_label, d.dict_value, d.dict_type, '', d.list_class, d.is_default, '0', 'admin', NOW()
FROM (
    SELECT 1 dict_sort, '冻结' dict_label, 'HOLD' dict_value, 'qms_hold_event_type' dict_type, 'danger' list_class, 'Y' is_default UNION ALL
    SELECT 2, '释放', 'RELEASE', 'qms_hold_event_type', 'success', 'N' UNION ALL
    SELECT 3, '调整', 'ADJUST', 'qms_hold_event_type', 'warning', 'N' UNION ALL
    SELECT 4, '取消', 'CANCEL', 'qms_hold_event_type', 'info', 'N'
) d
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data x WHERE x.dict_type = d.dict_type AND x.dict_value = d.dict_value);

-- CAPA状态 (qms_capa_status)
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT 'QMS CAPA状态', 'qms_capa_status', '0', 'admin', NOW(), 'QMS V1.0 设计定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'qms_capa_status');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time)
SELECT d.dict_sort, d.dict_label, d.dict_value, d.dict_type, '', d.list_class, d.is_default, '0', 'admin', NOW()
FROM (
    SELECT 1 dict_sort, '待处理' dict_label, 'OPEN' dict_value, 'qms_capa_status' dict_type, 'warning' list_class, 'Y' is_default UNION ALL
    SELECT 2, '原因分析中', 'ANALYZING', 'qms_capa_status', 'primary', 'N' UNION ALL
    SELECT 3, '措施执行中', 'ACTION', 'qms_capa_status', 'primary', 'N' UNION ALL
    SELECT 4, '效果验证中', 'VERIFYING', 'qms_capa_status', 'warning', 'N' UNION ALL
    SELECT 5, '已关闭', 'CLOSED', 'qms_capa_status', 'success', 'N' UNION ALL
    SELECT 6, '已取消', 'CANCELLED', 'qms_capa_status', 'info', 'N'
) d
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data x WHERE x.dict_type = d.dict_type AND x.dict_value = d.dict_value);

-- CAPA类型 (qms_capa_type)
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT 'QMS CAPA类型', 'qms_capa_type', '0', 'admin', NOW(), 'QMS V1.0 设计定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'qms_capa_type');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time)
SELECT d.dict_sort, d.dict_label, d.dict_value, d.dict_type, '', d.list_class, d.is_default, '0', 'admin', NOW()
FROM (
    SELECT 1 dict_sort, '纠正措施' dict_label, 'CORRECTIVE' dict_value, 'qms_capa_type' dict_type, 'primary' list_class, 'N' is_default UNION ALL
    SELECT 2, '预防措施', 'PREVENTIVE', 'qms_capa_type', 'primary', 'N' UNION ALL
    SELECT 3, '纠正与预防', 'BOTH', 'qms_capa_type', 'primary', 'Y'
) d
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data x WHERE x.dict_type = d.dict_type AND x.dict_value = d.dict_value);

-- CAPA来源 (qms_capa_source)
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT 'QMS CAPA来源', 'qms_capa_source', '0', 'admin', NOW(), 'QMS V1.0 设计定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'qms_capa_source');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time)
SELECT d.dict_sort, d.dict_label, d.dict_value, d.dict_type, '', d.list_class, d.is_default, '0', 'admin', NOW()
FROM (
    SELECT 1 dict_sort, '不合格单' dict_label, 'NCR' dict_value, 'qms_capa_source' dict_type, 'primary' list_class, 'N' is_default UNION ALL
    SELECT 2, '供应商问题', 'SUPPLIER', 'qms_capa_source', 'warning', 'N' UNION ALL
    SELECT 3, '制程问题', 'PROCESS', 'qms_capa_source', 'primary', 'N' UNION ALL
    SELECT 4, '客户投诉', 'CUSTOMER', 'qms_capa_source', 'danger', 'N' UNION ALL
    SELECT 5, '审核发现', 'AUDIT', 'qms_capa_source', 'info', 'N' UNION ALL
    SELECT 6, '手工创建', 'MANUAL', 'qms_capa_source', 'info', 'Y'
) d
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data x WHERE x.dict_type = d.dict_type AND x.dict_value = d.dict_value);

-- CAPA措施类型 (qms_capa_action_type)
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT 'QMS CAPA措施类型', 'qms_capa_action_type', '0', 'admin', NOW(), 'QMS V1.0 设计定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'qms_capa_action_type');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time)
SELECT d.dict_sort, d.dict_label, d.dict_value, d.dict_type, '', d.list_class, d.is_default, '0', 'admin', NOW()
FROM (
    SELECT 1 dict_sort, '遏制措施' dict_label, 'CONTAINMENT' dict_value, 'qms_capa_action_type' dict_type, 'warning' list_class, 'N' is_default UNION ALL
    SELECT 2, '纠正措施', 'CORRECTIVE', 'qms_capa_action_type', 'primary', 'Y' UNION ALL
    SELECT 3, '预防措施', 'PREVENTIVE', 'qms_capa_action_type', 'primary', 'N'
) d
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data x WHERE x.dict_type = d.dict_type AND x.dict_value = d.dict_value);

-- CAPA措施状态 (qms_capa_action_status)
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT 'QMS CAPA措施状态', 'qms_capa_action_status', '0', 'admin', NOW(), 'QMS V1.0 设计定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'qms_capa_action_status');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time)
SELECT d.dict_sort, d.dict_label, d.dict_value, d.dict_type, '', d.list_class, d.is_default, '0', 'admin', NOW()
FROM (
    SELECT 1 dict_sort, '待开始' dict_label, 'PENDING' dict_value, 'qms_capa_action_status' dict_type, 'info' list_class, 'Y' is_default UNION ALL
    SELECT 2, '进行中', 'IN_PROGRESS', 'qms_capa_action_status', 'primary', 'N' UNION ALL
    SELECT 3, '已完成', 'COMPLETED', 'qms_capa_action_status', 'success', 'N' UNION ALL
    SELECT 4, '已逾期', 'OVERDUE', 'qms_capa_action_status', 'danger', 'N' UNION ALL
    SELECT 5, '已取消', 'CANCELLED', 'qms_capa_action_status', 'info', 'N'
) d
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data x WHERE x.dict_type = d.dict_type AND x.dict_value = d.dict_value);

-- 验证结果 (qms_verify_result)
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT 'QMS验证结果', 'qms_verify_result', '0', 'admin', NOW(), 'QMS V1.0 设计定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'qms_verify_result');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time)
SELECT d.dict_sort, d.dict_label, d.dict_value, d.dict_type, '', d.list_class, d.is_default, '0', 'admin', NOW()
FROM (
    SELECT 1 dict_sort, '通过' dict_label, 'PASS' dict_value, 'qms_verify_result' dict_type, 'success' list_class, 'N' is_default UNION ALL
    SELECT 2, '不通过', 'FAIL', 'qms_verify_result', 'danger', 'N' UNION ALL
    SELECT 3, '待验证', 'PENDING', 'qms_verify_result', 'info', 'Y'
) d
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data x WHERE x.dict_type = d.dict_type AND x.dict_value = d.dict_value);

-- 缺陷等级 (qms_defect_level)
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT 'QMS缺陷等级', 'qms_defect_level', '0', 'admin', NOW(), 'QMS V1.0 设计定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'qms_defect_level');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time)
SELECT d.dict_sort, d.dict_label, d.dict_value, d.dict_type, '', d.list_class, d.is_default, '0', 'admin', NOW()
FROM (
    SELECT 1 dict_sort, '致命' dict_label, 'CRITICAL' dict_value, 'qms_defect_level' dict_type, 'danger' list_class, 'N' is_default UNION ALL
    SELECT 2, '严重', 'MAJOR', 'qms_defect_level', 'warning', 'Y' UNION ALL
    SELECT 3, '轻微', 'MINOR', 'qms_defect_level', 'info', 'N'
) d
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data x WHERE x.dict_type = d.dict_type AND x.dict_value = d.dict_value);

-- 巡检锚点 (qms_patrol_anchor)
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT 'QMS巡检锚点', 'qms_patrol_anchor', '0', 'admin', NOW(), 'QMS V1.0 设计定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'qms_patrol_anchor');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time)
SELECT d.dict_sort, d.dict_label, d.dict_value, d.dict_type, '', d.list_class, d.is_default, '0', 'admin', NOW()
FROM (
    SELECT 1 dict_sort, '生产开始' dict_label, 'PRODUCTION_START' dict_value, 'qms_patrol_anchor' dict_type, 'primary' list_class, 'Y' is_default UNION ALL
    SELECT 2, '班次开始', 'SHIFT_START', 'qms_patrol_anchor', 'primary', 'N' UNION ALL
    SELECT 3, '手工开始', 'MANUAL_START', 'qms_patrol_anchor', 'info', 'N'
) d
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data x WHERE x.dict_type = d.dict_type AND x.dict_value = d.dict_value);

-- 巡检排程状态 (qms_patrol_status)
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT 'QMS巡检排程状态', 'qms_patrol_status', '0', 'admin', NOW(), 'QMS V1.0 设计定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'qms_patrol_status');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time)
SELECT d.dict_sort, d.dict_label, d.dict_value, d.dict_type, '', d.list_class, d.is_default, '0', 'admin', NOW()
FROM (
    SELECT 1 dict_sort, '待执行' dict_label, 'PENDING' dict_value, 'qms_patrol_status' dict_type, 'warning' list_class, 'Y' is_default UNION ALL
    SELECT 2, '已生成任务', 'GENERATED', 'qms_patrol_status', 'primary', 'N' UNION ALL
    SELECT 3, '已完成', 'COMPLETED', 'qms_patrol_status', 'success', 'N' UNION ALL
    SELECT 4, '已跳过', 'SKIPPED', 'qms_patrol_status', 'info', 'N' UNION ALL
    SELECT 5, '已逾期', 'OVERDUE', 'qms_patrol_status', 'danger', 'N'
) d
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data x WHERE x.dict_type = d.dict_type AND x.dict_value = d.dict_value);

-- 责任方 (qms_responsible_type)
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT 'QMS责任方', 'qms_responsible_type', '0', 'admin', NOW(), 'QMS V1.0 设计定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'qms_responsible_type');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time)
SELECT d.dict_sort, d.dict_label, d.dict_value, d.dict_type, '', d.list_class, d.is_default, '0', 'admin', NOW()
FROM (
    SELECT 1 dict_sort, '供应商' dict_label, 'SUPPLIER' dict_value, 'qms_responsible_type' dict_type, 'primary' list_class, 'N' is_default UNION ALL
    SELECT 2, '生产', 'PRODUCTION', 'qms_responsible_type', 'warning', 'N' UNION ALL
    SELECT 3, '工程', 'ENGINEERING', 'qms_responsible_type', 'info', 'N' UNION ALL
    SELECT 4, '仓库', 'WAREHOUSE', 'qms_responsible_type', 'info', 'N' UNION ALL
    SELECT 5, '其他', 'OTHER', 'qms_responsible_type', 'info', 'Y'
) d
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data x WHERE x.dict_type = d.dict_type AND x.dict_value = d.dict_value);

-- 追溯关系类型 (qms_trace_link_type)
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT 'QMS追溯关系类型', 'qms_trace_link_type', '0', 'admin', NOW(), 'QMS V1.0 设计定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'qms_trace_link_type');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time)
SELECT d.dict_sort, d.dict_label, d.dict_value, d.dict_type, '', d.list_class, d.is_default, '0', 'admin', NOW()
FROM (
    SELECT 1 dict_sort, '来源' dict_label, 'SOURCE' dict_value, 'qms_trace_link_type' dict_type, 'primary' list_class, 'Y' is_default UNION ALL
    SELECT 2, '消耗', 'CONSUME', 'qms_trace_link_type', 'primary', 'N' UNION ALL
    SELECT 3, '产出', 'PRODUCE', 'qms_trace_link_type', 'success', 'N' UNION ALL
    SELECT 4, '发运', 'SHIP', 'qms_trace_link_type', 'primary', 'N' UNION ALL
    SELECT 5, '退货', 'RETURN', 'qms_trace_link_type', 'warning', 'N' UNION ALL
    SELECT 6, '返工', 'REWORK', 'qms_trace_link_type', 'warning', 'N' UNION ALL
    SELECT 7, '相关', 'RELATED', 'qms_trace_link_type', 'info', 'N'
) d
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data x WHERE x.dict_type = d.dict_type AND x.dict_value = d.dict_value);

-- 适用范围类型 (qms_scope_type)
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT 'QMS适用范围类型', 'qms_scope_type', '0', 'admin', NOW(), 'QMS V1.0 设计定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'qms_scope_type');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time)
SELECT d.dict_sort, d.dict_label, d.dict_value, d.dict_type, '', d.list_class, d.is_default, '0', 'admin', NOW()
FROM (
    SELECT 1 dict_sort, '物料' dict_label, 'MATERIAL' dict_value, 'qms_scope_type' dict_type, 'primary' list_class, 'Y' is_default UNION ALL
    SELECT 2, '产品', 'PRODUCT', 'qms_scope_type', 'primary', 'N' UNION ALL
    SELECT 3, '工序', 'PROCESS', 'qms_scope_type', 'primary', 'N' UNION ALL
    SELECT 4, '供应商', 'SUPPLIER', 'qms_scope_type', 'primary', 'N' UNION ALL
    SELECT 5, '客户', 'CUSTOMER', 'qms_scope_type', 'primary', 'N' UNION ALL
    SELECT 6, '设备', 'EQUIPMENT', 'qms_scope_type', 'info', 'N'
) d
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data x WHERE x.dict_type = d.dict_type AND x.dict_value = d.dict_value);

-- 库存对象类型 (qms_inventory_ref_type)
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT 'QMS库存对象类型', 'qms_inventory_ref_type', '0', 'admin', NOW(), 'QMS V1.0 设计定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'qms_inventory_ref_type');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time)
SELECT d.dict_sort, d.dict_label, d.dict_value, d.dict_type, '', d.list_class, d.is_default, '0', 'admin', NOW()
FROM (
    SELECT 1 dict_sort, '收货明细' dict_label, 'RECEIPT_LINE' dict_value, 'qms_inventory_ref_type' dict_type, 'primary' list_class, 'Y' is_default UNION ALL
    SELECT 2, '库存批次', 'INVENTORY_LOT', 'qms_inventory_ref_type', 'primary', 'N' UNION ALL
    SELECT 3, '在制批次', 'WIP_LOT', 'qms_inventory_ref_type', 'primary', 'N' UNION ALL
    SELECT 4, '成品批次', 'FINISHED_LOT', 'qms_inventory_ref_type', 'primary', 'N' UNION ALL
    SELECT 5, '其他', 'OTHER', 'qms_inventory_ref_type', 'info', 'N'
) d
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data x WHERE x.dict_type = d.dict_type AND x.dict_value = d.dict_value);

-- 发件箱状态 (qms_outbox_status)
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT 'QMS发件箱状态', 'qms_outbox_status', '0', 'admin', NOW(), 'QMS V1.0 设计定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'qms_outbox_status');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time)
SELECT d.dict_sort, d.dict_label, d.dict_value, d.dict_type, '', d.list_class, d.is_default, '0', 'admin', NOW()
FROM (
    SELECT 1 dict_sort, '待发布' dict_label, 'PENDING' dict_value, 'qms_outbox_status' dict_type, 'warning' list_class, 'Y' is_default UNION ALL
    SELECT 2, '处理中', 'PROCESSING', 'qms_outbox_status', 'primary', 'N' UNION ALL
    SELECT 3, '成功', 'SUCCESS', 'qms_outbox_status', 'success', 'N' UNION ALL
    SELECT 4, '失败', 'FAILED', 'qms_outbox_status', 'danger', 'N'
) d
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data x WHERE x.dict_type = d.dict_type AND x.dict_value = d.dict_value);

-- 附件分类 (qms_attachment_category)
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT 'QMS附件分类', 'qms_attachment_category', '0', 'admin', NOW(), 'QMS V1.0 设计定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'qms_attachment_category');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time)
SELECT d.dict_sort, d.dict_label, d.dict_value, d.dict_type, '', d.list_class, d.is_default, '0', 'admin', NOW()
FROM (
    SELECT 1 dict_sort, '照片' dict_label, 'PHOTO' dict_value, 'qms_attachment_category' dict_type, 'primary' list_class, 'Y' is_default UNION ALL
    SELECT 2, '报告', 'REPORT', 'qms_attachment_category', 'info', 'N' UNION ALL
    SELECT 3, '视频', 'VIDEO', 'qms_attachment_category', 'info', 'N' UNION ALL
    SELECT 4, '其他', 'OTHER', 'qms_attachment_category', 'info', 'N'
) d
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data x WHERE x.dict_type = d.dict_type AND x.dict_value = d.dict_value);

-- 原因分析方法 (qms_root_cause_method)
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT 'QMS原因分析方法', 'qms_root_cause_method', '0', 'admin', NOW(), 'QMS V1.0 设计定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'qms_root_cause_method');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time)
SELECT d.dict_sort, d.dict_label, d.dict_value, d.dict_type, '', d.list_class, d.is_default, '0', 'admin', NOW()
FROM (
    SELECT 1 dict_sort, '5Why分析' dict_label, '5WHY' dict_value, 'qms_root_cause_method' dict_type, 'primary' list_class, 'N' is_default UNION ALL
    SELECT 2, '鱼骨图', 'FISHBONE', 'qms_root_cause_method', 'primary', 'Y' UNION ALL
    SELECT 3, '其他', 'OTHER', 'qms_root_cause_method', 'info', 'N'
) d
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data x WHERE x.dict_type = d.dict_type AND x.dict_value = d.dict_value);

-- 触发方式 (qms_trigger_mode)
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT 'QMS触发方式', 'qms_trigger_mode', '0', 'admin', NOW(), 'QMS V1.0 设计定义'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'qms_trigger_mode');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time)
SELECT d.dict_sort, d.dict_label, d.dict_value, d.dict_type, '', d.list_class, d.is_default, '0', 'admin', NOW()
FROM (
    SELECT 1 dict_sort, '手工创建' dict_label, 'MANUAL' dict_value, 'qms_trigger_mode' dict_type, 'info' list_class, 'N' is_default UNION ALL
    SELECT 2, '自动触发', 'AUTO', 'qms_trigger_mode', 'primary', 'Y' UNION ALL
    SELECT 3, '事件触发', 'EVENT', 'qms_trigger_mode', 'primary', 'N' UNION ALL
    SELECT 4, '定时触发', 'TIMER', 'qms_trigger_mode', 'primary', 'N'
) d
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data x WHERE x.dict_type = d.dict_type AND x.dict_value = d.dict_value);
