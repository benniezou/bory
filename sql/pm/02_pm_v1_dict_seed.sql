-- 02_pm_v1_dict_seed.sql（sql/pm，Q120 入库脚本，配合 01_pm_v1_ddl.sql）
-- Q120 / BORY-12-0336：项目管理 V1.0 字典种子（sys_dict_type / sys_dict_data）入库补齐。
-- 执行库：aerps（主库 mysql 容器，127.0.0.1:3306）；本脚本为字典数据，不依赖 01 建表。
--
-- 原因：PmConstants（bory-plm com.bory.pm.constant）声明值域与本文件一致，但字典
--   dict_type LIKE 'erp_pm%' 共 70 类 / 290 值只存在于现网库，仓库无任何 sql/pm 脚本；
--   字典缺失时后端 requireDictValue 校验直接抛错，新环境无法交付 PM/PMC 模块。
-- 来源：现网 aerps 库 sys_dict_type / sys_dict_data 全量导出（2026-12-13），保留线上
--   dict_id / dict_code 主键；erp_pm_* 共 50 类 217 值（bory-plm），erp_pmc_* 共 20 类
--   73 值（bory-pmc，审计口径 dict_type LIKE 'erp_pm%' 同族，一并入库）。
--   erp_pm_* 值域已与 PmConstants 常量逐项核对一致。
-- 备份：执行前备份 sys_dict_type / sys_dict_data 两表。
-- 幂等：insert ... select ... where not exists，按业务唯一键（sys_dict_type.dict_type /
--   sys_dict_data.(dict_type, dict_value)）防重，重复执行 0 行；若目标环境同键行的
--   dict_id/dict_code 与线上不同，本脚本跳过该键不覆盖（保留环境既有行）。
-- 回滚：DELETE FROM sys_dict_data WHERE dict_type LIKE 'erp\_pm%';
--       DELETE FROM sys_dict_type WHERE dict_type LIKE 'erp\_pm%';
-- 执行后：deploy/scripts/register-migration.sh sql/pm/02_pm_v1_dict_seed.sql "Q120 erp_pm 字典种子入库"。
--
-- @author bory @date 2026-12-13

SET NAMES utf8mb4;

-- ============ 1) sys_dict_type：70 类 ============

INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197085, 'PMC预警严重程度', 'erp_pmc_alert_severity', '0', 'admin', '2026-12-08 16:17:26', '', NULL, '本轮定义' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pmc_alert_severity');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197086, 'PMC预警状态', 'erp_pmc_alert_status', '0', 'admin', '2026-12-08 16:17:26', '', NULL, 'PMC V1.0 设计定义' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pmc_alert_status');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197084, 'PMC预警类型', 'erp_pmc_alert_type', '0', 'admin', '2026-12-08 16:17:26', '', NULL, 'PMC V1.0 设计定义' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pmc_alert_type');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197088, 'PMC审核状态', 'erp_pmc_audit_status', '0', 'admin', '2026-12-08 16:17:26', '', NULL, 'PMC V1.0 设计定义' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pmc_audit_status');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197079, 'PMC日历日期类型', 'erp_pmc_calendar_day_type', '0', 'admin', '2026-12-08 16:17:26', '', NULL, 'PMC V1.0 设计定义' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pmc_calendar_day_type');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197087, 'PMC变更类型', 'erp_pmc_change_type', '0', 'admin', '2026-12-08 16:17:26', '', NULL, 'PMC V1.0 设计定义' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pmc_change_type');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197072, 'PMC需求行状态', 'erp_pmc_demand_line_status', '0', 'admin', '2026-12-08 16:17:26', '', NULL, 'PMC V1.0 设计定义' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pmc_demand_line_status');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197070, 'PMC需求来源', 'erp_pmc_demand_source', '0', 'admin', '2026-12-08 16:17:26', '', NULL, 'PMC V1.0 设计定义' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pmc_demand_source');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197071, 'PMC需求状态', 'erp_pmc_demand_status', '0', 'admin', '2026-12-08 16:17:26', '', NULL, 'PMC V1.0 设计定义' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pmc_demand_status');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197089, 'PMC变更生效状态', 'erp_pmc_effect_status', '0', 'admin', '2026-12-08 16:17:26', '', NULL, '本轮定义' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pmc_effect_status');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197082, 'PMC齐套检查状态', 'erp_pmc_kit_check_status', '0', 'admin', '2026-12-08 16:17:26', '', NULL, '本轮定义' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pmc_kit_check_status');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197080, 'PMC齐套检查类型', 'erp_pmc_kit_check_type', '0', 'admin', '2026-12-08 16:17:26', '', NULL, 'PMC V1.0 设计定义' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pmc_kit_check_type');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197083, 'PMC齐套行状态', 'erp_pmc_kit_line_status', '0', 'admin', '2026-12-08 16:17:26', '', NULL, 'PMC V1.0 设计定义' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pmc_kit_line_status');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197081, 'PMC齐套检查范围', 'erp_pmc_kit_scope', '0', 'admin', '2026-12-08 16:17:26', '', NULL, 'PMC V1.0 设计定义' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pmc_kit_scope');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197075, 'PMC MPS行状态', 'erp_pmc_mps_line_status', '0', 'admin', '2026-12-08 16:17:26', '', NULL, 'PMC V1.0 设计定义' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pmc_mps_line_status');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197073, 'PMC MPS期间类型', 'erp_pmc_mps_period_type', '0', 'admin', '2026-12-08 16:17:26', '', NULL, 'PMC V1.0 设计定义' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pmc_mps_period_type');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197074, 'PMC MPS计划状态', 'erp_pmc_mps_plan_status', '0', 'admin', '2026-12-08 16:17:26', '', NULL, 'PMC V1.0 设计定义' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pmc_mps_plan_status');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197076, 'PMC排程计划状态', 'erp_pmc_schedule_plan_status', '0', 'admin', '2026-12-08 16:17:26', '', NULL, 'PMC V1.0 设计定义' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pmc_schedule_plan_status');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197077, 'PMC排程任务状态', 'erp_pmc_schedule_task_status', '0', 'admin', '2026-12-08 16:17:26', '', NULL, 'PMC V1.0 设计定义' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pmc_schedule_task_status');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197078, 'PMC班次', 'erp_pmc_shift_code', '0', 'admin', '2026-12-08 16:17:26', '', NULL, '本轮定义：设计未给班次值域，默认只给白班，待业务确认' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pmc_shift_code');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197055, 'BOM关联状态', 'erp_pm_bom_relation_status', '0', 'admin', '2026-12-08 13:56:59', '', NULL, 'PM V1.0 默认值（待业务确认）' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pm_bom_relation_status');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197038, '预算调整状态', 'erp_pm_budget_change_status', '0', 'admin', '2026-12-08 13:56:59', '', NULL, 'PM V1.0 默认值（待业务确认）' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pm_budget_change_status');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197027, '预算状态', 'erp_pm_budget_status', '0', 'admin', '2026-12-08 13:56:59', '', NULL, 'PM V1.0 方案定义（字段字典·状态与枚举）' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pm_budget_status');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197043, '项目变更状态', 'erp_pm_change_status', '0', 'admin', '2026-12-08 13:56:59', '', NULL, 'PM V1.0 默认值（待业务确认）' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pm_change_status');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197042, '项目变更类型', 'erp_pm_change_type', '0', 'admin', '2026-12-08 13:56:59', '', NULL, 'PM V1.0 默认值（待业务确认）' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pm_change_type');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197022, '项目结项状态', 'erp_pm_closure_status', '0', 'admin', '2026-12-08 13:56:59', '', NULL, 'PM V1.0 方案定义（字段字典·状态与枚举）' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pm_closure_status');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197039, '成本类别', 'erp_pm_cost_category', '0', 'admin', '2026-12-08 13:56:59', '', NULL, 'PM V1.0 默认值（待业务确认）' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pm_cost_category');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197040, '成本来源类型', 'erp_pm_cost_source_type', '0', 'admin', '2026-12-08 13:56:59', '', NULL, 'PM V1.0 默认值（待业务确认）' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pm_cost_source_type');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197041, '成本审核状态', 'erp_pm_cost_status', '0', 'admin', '2026-12-08 13:56:59', '', NULL, 'PM V1.0 默认值（待业务确认）' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pm_cost_status');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197050, '客户反馈状态', 'erp_pm_customer_feedback_status', '0', 'admin', '2026-12-08 13:56:59', '', NULL, 'PM V1.0 默认值（待业务确认）' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pm_customer_feedback_status');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197045, '交付物审核状态', 'erp_pm_deliverable_review_status', '0', 'admin', '2026-12-08 13:56:59', '', NULL, 'PM V1.0 默认值（待业务确认）' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pm_deliverable_review_status');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197044, '交付物类型', 'erp_pm_deliverable_type', '0', 'admin', '2026-12-08 13:56:59', '', NULL, 'PM V1.0 默认值（待业务确认）' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pm_deliverable_type');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197029, '交付物交付状态', 'erp_pm_delivery_status', '0', 'admin', '2026-12-08 13:56:59', '', NULL, 'PM V1.0 方案定义（字段字典·状态与枚举）' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pm_delivery_status');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197068, '文件访问动作', 'erp_pm_file_access_action', '0', 'admin', '2026-12-08 13:56:59', '', NULL, 'PM V1.0 默认值（待业务确认）' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pm_file_access_action');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197069, '文件访问结果', 'erp_pm_file_access_result', '0', 'admin', '2026-12-08 13:57:00', '', NULL, 'PM V1.0 默认值（待业务确认）' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pm_file_access_result');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197059, '文件目录类型', 'erp_pm_file_folder_type', '0', 'admin', '2026-12-08 13:56:59', '', NULL, 'PM V1.0 默认值（待业务确认）' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pm_file_folder_type');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197062, '文件业务对象类型', 'erp_pm_file_object_type', '0', 'admin', '2026-12-08 13:56:59', '', NULL, 'PM V1.0 默认值（待业务确认）' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pm_file_object_type');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197063, '文件关系类型', 'erp_pm_file_relation_type', '0', 'admin', '2026-12-08 13:56:59', '', NULL, 'PM V1.0 默认值（待业务确认）' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pm_file_relation_type');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197061, '文件资源类型', 'erp_pm_file_resource_type', '0', 'admin', '2026-12-08 13:56:59', '', NULL, 'PM V1.0 默认值（待业务确认）' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pm_file_resource_type');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197057, '文件安全扫描状态', 'erp_pm_file_scan_status', '0', 'admin', '2026-12-08 13:56:59', '', NULL, 'PM V1.0 默认值（待业务确认）' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pm_file_scan_status');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197058, '文件状态', 'erp_pm_file_status', '0', 'admin', '2026-12-08 13:56:59', '', NULL, 'PM V1.0 默认值（待业务确认）' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pm_file_status');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197060, '文件授权对象类型', 'erp_pm_file_target_type', '0', 'admin', '2026-12-08 13:56:59', '', NULL, 'PM V1.0 默认值（待业务确认）' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pm_file_target_type');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197028, '阶段评审结果', 'erp_pm_gate_result', '0', 'admin', '2026-12-08 13:56:59', '', NULL, 'PM V1.0 方案定义（字段字典·状态与枚举）' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pm_gate_result');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197066, '阶段评审类型', 'erp_pm_gate_review_type', '0', 'admin', '2026-12-08 13:56:59', '', NULL, 'PM V1.0 默认值（待业务确认）' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pm_gate_review_type');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197048, '问题严重程度', 'erp_pm_issue_severity', '0', 'admin', '2026-12-08 13:56:59', '', NULL, 'PM V1.0 默认值（待业务确认）' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pm_issue_severity');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197047, '问题状态', 'erp_pm_issue_status', '0', 'admin', '2026-12-08 13:56:59', '', NULL, 'PM V1.0 默认值（待业务确认）' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pm_issue_status');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197046, '问题类型', 'erp_pm_issue_type', '0', 'admin', '2026-12-08 13:56:59', '', NULL, 'PM V1.0 默认值（待业务确认）' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pm_issue_type');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197037, '里程碑状态', 'erp_pm_milestone_status', '0', 'admin', '2026-12-08 13:56:59', '', NULL, 'PM V1.0 默认值（待业务确认）' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pm_milestone_status');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197034, '项目阶段状态', 'erp_pm_phase_status', '0', 'admin', '2026-12-08 13:56:59', '', NULL, 'PM V1.0 默认值（待业务确认）' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pm_phase_status');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197030, '项目/需求优先级', 'erp_pm_priority', '0', 'admin', '2026-12-08 13:56:59', '', NULL, 'PM V1.0 默认值（待业务确认）' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pm_priority');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197032, '项目成员角色', 'erp_pm_project_member_role', '0', 'admin', '2026-12-08 13:56:59', '', NULL, 'PM V1.0 默认值（待业务确认）' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pm_project_member_role');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197033, '项目成员状态', 'erp_pm_project_member_status', '0', 'admin', '2026-12-08 13:56:59', '', NULL, 'PM V1.0 默认值（待业务确认）' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pm_project_member_status');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197031, '项目来源', 'erp_pm_project_source', '0', 'admin', '2026-12-08 13:56:59', '', NULL, 'PM V1.0 默认值（待业务确认）' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pm_project_source');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197021, '项目状态', 'erp_pm_project_status', '0', 'admin', '2026-12-08 13:56:59', '', NULL, 'PM V1.0 方案定义（字段字典·状态与枚举）' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pm_project_status');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197090, '项目类型', 'erp_pm_project_type', '0', 'admin', '2026-12-09 00:45:09', NULL, NULL, 'PM V2 项目类型' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pm_project_type');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197049, '试制测试状态', 'erp_pm_prototype_test_status', '0', 'admin', '2026-12-08 13:56:59', '', NULL, 'PM V1.0 默认值（待业务确认）' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pm_prototype_test_status');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197056, '检验关联类型', 'erp_pm_qa_link_type', '0', 'admin', '2026-12-08 13:56:59', '', NULL, 'PM V1.0 默认值（待业务确认）' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pm_qa_link_type');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197067, '研发客户确认状态', 'erp_pm_rd_customer_approval', '0', 'admin', '2026-12-08 13:56:59', '', NULL, 'PM V1.0 默认值（待业务确认）' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pm_rd_customer_approval');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197053, '需求来源', 'erp_pm_requirement_source', '0', 'admin', '2026-12-08 13:56:59', '', NULL, 'PM V1.0 默认值（待业务确认）' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pm_requirement_source');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197052, '需求状态', 'erp_pm_requirement_status', '0', 'admin', '2026-12-08 13:56:59', '', NULL, 'PM V1.0 默认值（待业务确认）' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pm_requirement_status');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197051, '需求类型', 'erp_pm_requirement_type', '0', 'admin', '2026-12-08 13:56:59', '', NULL, 'PM V1.0 默认值（待业务确认）' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pm_requirement_type');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197054, '项目状态动作', 'erp_pm_status_action', '0', 'admin', '2026-12-08 13:56:59', '', NULL, 'PM V1.0 默认值（待业务确认）' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pm_status_action');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197036, '任务依赖类型', 'erp_pm_task_dependency_type', '0', 'admin', '2026-12-08 13:56:59', '', NULL, 'PM V1.0 默认值（待业务确认）' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pm_task_dependency_type');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197024, '任务成员角色', 'erp_pm_task_member_role', '0', 'admin', '2026-12-08 13:56:59', '', NULL, 'PM V1.0 方案定义（字段字典·状态与枚举）' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pm_task_member_role');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197025, '任务成员责任状态', 'erp_pm_task_member_status', '0', 'admin', '2026-12-08 13:56:59', '', NULL, 'PM V1.0 方案定义（字段字典·状态与枚举）' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pm_task_member_status');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197023, '任务状态', 'erp_pm_task_status', '0', 'admin', '2026-12-08 13:56:59', '', NULL, 'PM V1.0 方案定义（字段字典·状态与枚举）' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pm_task_status');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197035, '任务类型', 'erp_pm_task_type', '0', 'admin', '2026-12-08 13:56:59', '', NULL, 'PM V1.0 默认值（待业务确认）' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pm_task_type');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197065, '工时来源', 'erp_pm_worklog_source', '0', 'admin', '2026-12-08 13:56:59', '', NULL, 'PM V1.0 默认值（待业务确认）' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pm_worklog_source');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197026, '工时记录状态', 'erp_pm_worklog_status', '0', 'admin', '2026-12-08 13:56:59', '', NULL, 'PM V1.0 方案定义（字段字典·状态与枚举）' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pm_worklog_status');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197064, '工时类型', 'erp_pm_worklog_type', '0', 'admin', '2026-12-08 13:56:59', '', NULL, 'PM V1.0 默认值（待业务确认）' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'erp_pm_worklog_type');

-- ============ 2) sys_dict_data：290 值（按 dict_type / dict_sort 有序） ============
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197432, 1, '高', 'HIGH', 'erp_pmc_alert_severity', '', 'danger', 'N', '0', 'admin', '2026-12-08 16:17:26', '', NULL, '本轮定义' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_alert_severity' AND `dict_value` = 'HIGH');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197433, 2, '中', 'MEDIUM', 'erp_pmc_alert_severity', '', 'warning', 'Y', '0', 'admin', '2026-12-08 16:17:26', '', NULL, '本轮定义' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_alert_severity' AND `dict_value` = 'MEDIUM');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197434, 3, '低', 'LOW', 'erp_pmc_alert_severity', '', 'info', 'N', '0', 'admin', '2026-12-08 16:17:26', '', NULL, '本轮定义' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_alert_severity' AND `dict_value` = 'LOW');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197435, 1, '待处理', 'OPEN', 'erp_pmc_alert_status', '', 'danger', 'Y', '0', 'admin', '2026-12-08 16:17:26', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_alert_status' AND `dict_value` = 'OPEN');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197436, 2, '已确认', 'ACKED', 'erp_pmc_alert_status', '', 'warning', 'N', '0', 'admin', '2026-12-08 16:17:26', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_alert_status' AND `dict_value` = 'ACKED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197437, 3, '已关闭', 'CLOSED', 'erp_pmc_alert_status', '', 'success', 'N', '0', 'admin', '2026-12-08 16:17:26', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_alert_status' AND `dict_value` = 'CLOSED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197428, 1, '缺料', 'SHORTAGE', 'erp_pmc_alert_type', '', 'danger', 'Y', '0', 'admin', '2026-12-08 16:17:26', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_alert_type' AND `dict_value` = 'SHORTAGE');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197429, 2, '延期', 'DELAY', 'erp_pmc_alert_type', '', 'warning', 'N', '0', 'admin', '2026-12-08 16:17:26', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_alert_type' AND `dict_value` = 'DELAY');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197430, 3, '产能超限', 'CAPACITY', 'erp_pmc_alert_type', '', 'warning', 'N', '0', 'admin', '2026-12-08 16:17:26', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_alert_type' AND `dict_value` = 'CAPACITY');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197431, 4, '数量偏差', 'QTY', 'erp_pmc_alert_type', '', 'info', 'N', '0', 'admin', '2026-12-08 16:17:26', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_alert_type' AND `dict_value` = 'QTY');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197443, 1, '草稿', 'DRAFT', 'erp_pmc_audit_status', '', 'info', 'Y', '0', 'admin', '2026-12-08 16:17:26', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_audit_status' AND `dict_value` = 'DRAFT');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197444, 2, '待审核', 'PENDING', 'erp_pmc_audit_status', '', 'warning', 'N', '0', 'admin', '2026-12-08 16:17:26', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_audit_status' AND `dict_value` = 'PENDING');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197445, 3, '已审核', 'APPROVED', 'erp_pmc_audit_status', '', 'success', 'N', '0', 'admin', '2026-12-08 16:17:26', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_audit_status' AND `dict_value` = 'APPROVED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197446, 4, '已驳回', 'REJECTED', 'erp_pmc_audit_status', '', 'danger', 'N', '0', 'admin', '2026-12-08 16:17:26', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_audit_status' AND `dict_value` = 'REJECTED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197415, 1, '工作日', 'WORK', 'erp_pmc_calendar_day_type', '', 'success', 'Y', '0', 'admin', '2026-12-08 16:17:26', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_calendar_day_type' AND `dict_value` = 'WORK');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197416, 2, '休息日', 'REST', 'erp_pmc_calendar_day_type', '', 'info', 'N', '0', 'admin', '2026-12-08 16:17:26', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_calendar_day_type' AND `dict_value` = 'REST');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197417, 3, '节假日', 'HOLIDAY', 'erp_pmc_calendar_day_type', '', 'danger', 'N', '0', 'admin', '2026-12-08 16:17:26', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_calendar_day_type' AND `dict_value` = 'HOLIDAY');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197438, 1, 'MPS计划变更', 'MPS', 'erp_pmc_change_type', '', 'primary', 'Y', '0', 'admin', '2026-12-08 16:17:26', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_change_type' AND `dict_value` = 'MPS');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197439, 2, '排程变更', 'SCHEDULE', 'erp_pmc_change_type', '', 'warning', 'N', '0', 'admin', '2026-12-08 16:17:26', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_change_type' AND `dict_value` = 'SCHEDULE');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197440, 3, '数量变更', 'QTY', 'erp_pmc_change_type', '', 'info', 'N', '0', 'admin', '2026-12-08 16:17:26', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_change_type' AND `dict_value` = 'QTY');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197441, 4, '交期变更', 'DATE', 'erp_pmc_change_type', '', 'info', 'N', '0', 'admin', '2026-12-08 16:17:26', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_change_type' AND `dict_value` = 'DATE');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197442, 5, '取消', 'CANCEL', 'erp_pmc_change_type', '', 'danger', 'N', '0', 'admin', '2026-12-08 16:17:26', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_change_type' AND `dict_value` = 'CANCEL');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197387, 1, '待计划', 'OPEN', 'erp_pmc_demand_line_status', '', 'warning', 'Y', '0', 'admin', '2026-12-08 16:17:26', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_demand_line_status' AND `dict_value` = 'OPEN');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197388, 2, '部分排产', 'PARTIAL', 'erp_pmc_demand_line_status', '', 'primary', 'N', '0', 'admin', '2026-12-08 16:17:26', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_demand_line_status' AND `dict_value` = 'PARTIAL');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197389, 3, '已排产', 'PLANNED', 'erp_pmc_demand_line_status', '', 'success', 'N', '0', 'admin', '2026-12-08 16:17:26', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_demand_line_status' AND `dict_value` = 'PLANNED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197390, 4, '已关闭', 'CLOSED', 'erp_pmc_demand_line_status', '', 'info', 'N', '0', 'admin', '2026-12-08 16:17:26', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_demand_line_status' AND `dict_value` = 'CLOSED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197377, 1, '销售订单', 'SALES_ORDER', 'erp_pmc_demand_source', '', 'primary', 'Y', '0', 'admin', '2026-12-08 16:17:26', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_demand_source' AND `dict_value` = 'SALES_ORDER');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197378, 2, '项目', 'PROJECT', 'erp_pmc_demand_source', '', 'success', 'N', '0', 'admin', '2026-12-08 16:17:26', 'admin', '2026-12-08 16:21:13', NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_demand_source' AND `dict_value` = 'PROJECT');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197379, 3, '手工录入', 'MANUAL', 'erp_pmc_demand_source', '', 'info', 'N', '0', 'admin', '2026-12-08 16:17:26', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_demand_source' AND `dict_value` = 'MANUAL');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197380, 4, '销售预测', 'FORECAST', 'erp_pmc_demand_source', '', 'warning', 'N', '0', 'admin', '2026-12-08 16:17:26', '', NULL, '本轮定义' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_demand_source' AND `dict_value` = 'FORECAST');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197381, 1, '草稿', 'DRAFT', 'erp_pmc_demand_status', '', 'info', 'Y', '0', 'admin', '2026-12-08 16:17:26', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_demand_status' AND `dict_value` = 'DRAFT');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197382, 2, '待计划', 'OPEN', 'erp_pmc_demand_status', '', 'warning', 'N', '0', 'admin', '2026-12-08 16:17:26', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_demand_status' AND `dict_value` = 'OPEN');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197383, 3, '计划中', 'PLANNING', 'erp_pmc_demand_status', '', 'primary', 'N', '0', 'admin', '2026-12-08 16:17:26', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_demand_status' AND `dict_value` = 'PLANNING');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197384, 4, '已排产', 'PLANNED', 'erp_pmc_demand_status', '', 'success', 'N', '0', 'admin', '2026-12-08 16:17:26', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_demand_status' AND `dict_value` = 'PLANNED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197385, 5, '已关闭', 'CLOSED', 'erp_pmc_demand_status', '', 'info', 'N', '0', 'admin', '2026-12-08 16:17:26', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_demand_status' AND `dict_value` = 'CLOSED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197386, 6, '已取消', 'CANCELLED', 'erp_pmc_demand_status', '', 'danger', 'N', '0', 'admin', '2026-12-08 16:17:26', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_demand_status' AND `dict_value` = 'CANCELLED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197447, 1, '待生效', 'PENDING', 'erp_pmc_effect_status', '', 'info', 'Y', '0', 'admin', '2026-12-08 16:17:26', '', NULL, '本轮定义' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_effect_status' AND `dict_value` = 'PENDING');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197448, 2, '已生效', 'APPLIED', 'erp_pmc_effect_status', '', 'success', 'N', '0', 'admin', '2026-12-08 16:17:26', '', NULL, '本轮定义' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_effect_status' AND `dict_value` = 'APPLIED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197449, 3, '生效失败', 'FAILED', 'erp_pmc_effect_status', '', 'danger', 'N', '0', 'admin', '2026-12-08 16:17:26', '', NULL, '本轮定义' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_effect_status' AND `dict_value` = 'FAILED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197423, 1, '检查中', 'RUNNING', 'erp_pmc_kit_check_status', '', 'warning', 'N', '0', 'admin', '2026-12-08 16:17:26', '', NULL, '本轮定义' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_kit_check_status' AND `dict_value` = 'RUNNING');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197424, 2, '已完成', 'COMPLETED', 'erp_pmc_kit_check_status', '', 'success', 'Y', '0', 'admin', '2026-12-08 16:17:26', '', NULL, '本轮定义' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_kit_check_status' AND `dict_value` = 'COMPLETED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197425, 3, '失败', 'FAILED', 'erp_pmc_kit_check_status', '', 'danger', 'N', '0', 'admin', '2026-12-08 16:17:26', '', NULL, '本轮定义' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_kit_check_status' AND `dict_value` = 'FAILED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197418, 1, '模拟齐套', 'SIMULATION', 'erp_pmc_kit_check_type', '', 'primary', 'Y', '0', 'admin', '2026-12-08 16:17:26', '', NULL, '不锁料' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_kit_check_type' AND `dict_value` = 'SIMULATION');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197419, 2, '下达复核', 'RELEASE', 'erp_pmc_kit_check_type', '', 'warning', 'N', '0', 'admin', '2026-12-08 16:17:26', '', NULL, '本轮定义' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_kit_check_type' AND `dict_value` = 'RELEASE');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197426, 1, '可齐套', 'KITTING', 'erp_pmc_kit_line_status', '', 'success', 'Y', '0', 'admin', '2026-12-08 16:17:26', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_kit_line_status' AND `dict_value` = 'KITTING');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197427, 2, '缺料', 'SHORTAGE', 'erp_pmc_kit_line_status', '', 'danger', 'N', '0', 'admin', '2026-12-08 16:17:26', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_kit_line_status' AND `dict_value` = 'SHORTAGE');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197420, 1, '全部待下达工单', 'ALL', 'erp_pmc_kit_scope', '', 'primary', 'Y', '0', 'admin', '2026-12-08 16:17:26', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_kit_scope' AND `dict_value` = 'ALL');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197421, 2, '按车间', 'SITE', 'erp_pmc_kit_scope', '', 'info', 'N', '0', 'admin', '2026-12-08 16:17:26', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_kit_scope' AND `dict_value` = 'SITE');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197422, 3, '按排程计划', 'SCHEDULE', 'erp_pmc_kit_scope', '', 'info', 'N', '0', 'admin', '2026-12-08 16:17:26', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_kit_scope' AND `dict_value` = 'SCHEDULE');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197398, 1, '草稿', 'DRAFT', 'erp_pmc_mps_line_status', '', 'info', 'Y', '0', 'admin', '2026-12-08 16:17:26', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_mps_line_status' AND `dict_value` = 'DRAFT');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197399, 2, '已审核', 'APPROVED', 'erp_pmc_mps_line_status', '', 'primary', 'N', '0', 'admin', '2026-12-08 16:17:26', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_mps_line_status' AND `dict_value` = 'APPROVED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197400, 3, '已排程', 'SCHEDULED', 'erp_pmc_mps_line_status', '', 'warning', 'N', '0', 'admin', '2026-12-08 16:17:26', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_mps_line_status' AND `dict_value` = 'SCHEDULED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197401, 4, '已建工单', 'ORDERED', 'erp_pmc_mps_line_status', '', 'success', 'N', '0', 'admin', '2026-12-08 16:17:26', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_mps_line_status' AND `dict_value` = 'ORDERED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197402, 5, '已关闭', 'CLOSED', 'erp_pmc_mps_line_status', '', 'info', 'N', '0', 'admin', '2026-12-08 16:17:26', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_mps_line_status' AND `dict_value` = 'CLOSED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197391, 1, '按周', 'WEEK', 'erp_pmc_mps_period_type', '', 'info', 'N', '0', 'admin', '2026-12-08 16:17:26', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_mps_period_type' AND `dict_value` = 'WEEK');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197392, 2, '按月', 'MONTH', 'erp_pmc_mps_period_type', '', 'primary', 'Y', '0', 'admin', '2026-12-08 16:17:26', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_mps_period_type' AND `dict_value` = 'MONTH');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197393, 1, '草稿', 'DRAFT', 'erp_pmc_mps_plan_status', '', 'info', 'Y', '0', 'admin', '2026-12-08 16:17:26', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_mps_plan_status' AND `dict_value` = 'DRAFT');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197394, 2, '已审核', 'APPROVED', 'erp_pmc_mps_plan_status', '', 'primary', 'N', '0', 'admin', '2026-12-08 16:17:26', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_mps_plan_status' AND `dict_value` = 'APPROVED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197395, 3, '已下达', 'RELEASED', 'erp_pmc_mps_plan_status', '', 'success', 'N', '0', 'admin', '2026-12-08 16:17:26', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_mps_plan_status' AND `dict_value` = 'RELEASED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197396, 4, '已关闭', 'CLOSED', 'erp_pmc_mps_plan_status', '', 'info', 'N', '0', 'admin', '2026-12-08 16:17:26', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_mps_plan_status' AND `dict_value` = 'CLOSED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197397, 5, '已取消', 'CANCELLED', 'erp_pmc_mps_plan_status', '', 'danger', 'N', '0', 'admin', '2026-12-08 16:17:26', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_mps_plan_status' AND `dict_value` = 'CANCELLED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197403, 1, '草稿', 'DRAFT', 'erp_pmc_schedule_plan_status', '', 'info', 'Y', '0', 'admin', '2026-12-08 16:17:26', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_schedule_plan_status' AND `dict_value` = 'DRAFT');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197404, 2, '已发布', 'PUBLISHED', 'erp_pmc_schedule_plan_status', '', 'success', 'N', '0', 'admin', '2026-12-08 16:17:26', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_schedule_plan_status' AND `dict_value` = 'PUBLISHED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197405, 3, '已关闭', 'CLOSED', 'erp_pmc_schedule_plan_status', '', 'info', 'N', '0', 'admin', '2026-12-08 16:17:26', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_schedule_plan_status' AND `dict_value` = 'CLOSED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197406, 1, '待建单', 'PENDING', 'erp_pmc_schedule_task_status', '', 'info', 'Y', '0', 'admin', '2026-12-08 16:17:26', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_schedule_task_status' AND `dict_value` = 'PENDING');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197407, 2, '已建单', 'ORDERED', 'erp_pmc_schedule_task_status', '', 'primary', 'N', '0', 'admin', '2026-12-08 16:17:26', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_schedule_task_status' AND `dict_value` = 'ORDERED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197408, 3, '已下达', 'RELEASED', 'erp_pmc_schedule_task_status', '', 'warning', 'N', '0', 'admin', '2026-12-08 16:17:26', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_schedule_task_status' AND `dict_value` = 'RELEASED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197409, 4, '进行中', 'IN_PROGRESS', 'erp_pmc_schedule_task_status', '', 'primary', 'N', '0', 'admin', '2026-12-08 16:17:26', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_schedule_task_status' AND `dict_value` = 'IN_PROGRESS');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197410, 5, '已完工', 'COMPLETED', 'erp_pmc_schedule_task_status', '', 'success', 'N', '0', 'admin', '2026-12-08 16:17:26', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_schedule_task_status' AND `dict_value` = 'COMPLETED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197411, 6, '已取消', 'CANCELLED', 'erp_pmc_schedule_task_status', '', 'danger', 'N', '0', 'admin', '2026-12-08 16:17:26', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_schedule_task_status' AND `dict_value` = 'CANCELLED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197412, 1, '白班', 'DAY', 'erp_pmc_shift_code', '', 'primary', 'Y', '0', 'admin', '2026-12-08 16:17:26', '', NULL, '本轮定义' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_shift_code' AND `dict_value` = 'DAY');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197413, 2, '中班', 'MID', 'erp_pmc_shift_code', '', 'info', 'N', '0', 'admin', '2026-12-08 16:17:26', '', NULL, '本轮定义' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_shift_code' AND `dict_value` = 'MID');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197414, 3, '夜班', 'NIGHT', 'erp_pmc_shift_code', '', 'info', 'N', '0', 'admin', '2026-12-08 16:17:26', '', NULL, '本轮定义' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pmc_shift_code' AND `dict_value` = 'NIGHT');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197318, 1, '生效', 'ACTIVE', 'erp_pm_bom_relation_status', '', 'primary', 'Y', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_bom_relation_status' AND `dict_value` = 'ACTIVE');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197319, 2, '已替换', 'REPLACED', 'erp_pm_bom_relation_status', '', 'info', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_bom_relation_status' AND `dict_value` = 'REPLACED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197320, 3, '已发布', 'RELEASED', 'erp_pm_bom_relation_status', '', 'success', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_bom_relation_status' AND `dict_value` = 'RELEASED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197321, 4, '已作废', 'OBSOLETE', 'erp_pm_bom_relation_status', '', 'danger', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_bom_relation_status' AND `dict_value` = 'OBSOLETE');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197234, 1, '草稿', 'DRAFT', 'erp_pm_budget_change_status', '', 'info', 'Y', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_budget_change_status' AND `dict_value` = 'DRAFT');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197235, 2, '已提交', 'SUBMITTED', 'erp_pm_budget_change_status', '', 'warning', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_budget_change_status' AND `dict_value` = 'SUBMITTED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197236, 3, '已确认', 'CONFIRMED', 'erp_pm_budget_change_status', '', 'success', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_budget_change_status' AND `dict_value` = 'CONFIRMED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197237, 4, '已驳回', 'REJECTED', 'erp_pm_budget_change_status', '', 'danger', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_budget_change_status' AND `dict_value` = 'REJECTED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197238, 5, '已取消', 'CANCELLED', 'erp_pm_budget_change_status', '', 'danger', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_budget_change_status' AND `dict_value` = 'CANCELLED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197188, 1, '草稿', 'DRAFT', 'erp_pm_budget_status', '', 'info', 'Y', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_budget_status' AND `dict_value` = 'DRAFT');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197189, 2, '生效', 'ACTIVE', 'erp_pm_budget_status', '', 'primary', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_budget_status' AND `dict_value` = 'ACTIVE');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197190, 3, '冻结', 'FROZEN', 'erp_pm_budget_status', '', 'warning', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_budget_status' AND `dict_value` = 'FROZEN');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197191, 4, '已关闭', 'CLOSED', 'erp_pm_budget_status', '', 'success', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_budget_status' AND `dict_value` = 'CLOSED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197257, 1, '草稿', 'DRAFT', 'erp_pm_change_status', '', 'info', 'Y', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_change_status' AND `dict_value` = 'DRAFT');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197258, 2, '已提交', 'SUBMITTED', 'erp_pm_change_status', '', 'warning', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_change_status' AND `dict_value` = 'SUBMITTED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197259, 3, '已批准', 'APPROVED', 'erp_pm_change_status', '', 'success', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_change_status' AND `dict_value` = 'APPROVED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197260, 4, '已驳回', 'REJECTED', 'erp_pm_change_status', '', 'danger', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_change_status' AND `dict_value` = 'REJECTED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197261, 5, '已取消', 'CANCELLED', 'erp_pm_change_status', '', 'danger', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_change_status' AND `dict_value` = 'CANCELLED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197252, 1, '范围', 'SCOPE', 'erp_pm_change_type', '', 'primary', 'Y', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_change_type' AND `dict_value` = 'SCOPE');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197253, 2, '进度', 'SCHEDULE', 'erp_pm_change_type', '', 'warning', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_change_type' AND `dict_value` = 'SCHEDULE');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197254, 3, '成本', 'COST', 'erp_pm_change_type', '', 'primary', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_change_type' AND `dict_value` = 'COST');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197255, 4, '技术', 'TECHNICAL', 'erp_pm_change_type', '', 'info', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_change_type' AND `dict_value` = 'TECHNICAL');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197256, 5, '其他', 'OTHER', 'erp_pm_change_type', '', 'info', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_change_type' AND `dict_value` = 'OTHER');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197170, 1, '未开始', 'NOT_STARTED', 'erp_pm_closure_status', '', 'info', 'Y', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_closure_status' AND `dict_value` = 'NOT_STARTED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197171, 2, '检查中', 'CHECKING', 'erp_pm_closure_status', '', 'warning', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_closure_status' AND `dict_value` = 'CHECKING');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197172, 3, '检查通过待关闭', 'READY', 'erp_pm_closure_status', '', 'primary', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_closure_status' AND `dict_value` = 'READY');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197173, 4, '已关闭', 'CLOSED', 'erp_pm_closure_status', '', 'success', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_closure_status' AND `dict_value` = 'CLOSED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197174, 5, '检查未通过', 'REJECTED', 'erp_pm_closure_status', '', 'danger', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_closure_status' AND `dict_value` = 'REJECTED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197239, 1, '人工', 'LABOR', 'erp_pm_cost_category', '', 'primary', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_cost_category' AND `dict_value` = 'LABOR');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197240, 2, '材料', 'MATERIAL', 'erp_pm_cost_category', '', 'primary', 'Y', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_cost_category' AND `dict_value` = 'MATERIAL');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197241, 3, '设备', 'EQUIPMENT', 'erp_pm_cost_category', '', 'info', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_cost_category' AND `dict_value` = 'EQUIPMENT');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197242, 4, '外协', 'OUTSOURCE', 'erp_pm_cost_category', '', 'warning', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_cost_category' AND `dict_value` = 'OUTSOURCE');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197243, 5, '差旅', 'TRAVEL', 'erp_pm_cost_category', '', 'info', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_cost_category' AND `dict_value` = 'TRAVEL');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197244, 6, '其他', 'OTHER', 'erp_pm_cost_category', '', 'info', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_cost_category' AND `dict_value` = 'OTHER');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197245, 1, '手工录入', 'MANUAL', 'erp_pm_cost_source_type', '', 'info', 'Y', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_cost_source_type' AND `dict_value` = 'MANUAL');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197246, 2, '采购', 'PURCHASE', 'erp_pm_cost_source_type', '', 'primary', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_cost_source_type' AND `dict_value` = 'PURCHASE');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197247, 3, '工时折算', 'WORKLOG', 'erp_pm_cost_source_type', '', 'info', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_cost_source_type' AND `dict_value` = 'WORKLOG');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197248, 4, '导入', 'IMPORT', 'erp_pm_cost_source_type', '', 'warning', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_cost_source_type' AND `dict_value` = 'IMPORT');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197249, 1, '草稿', 'DRAFT', 'erp_pm_cost_status', '', 'info', 'Y', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_cost_status' AND `dict_value` = 'DRAFT');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197250, 2, '已确认', 'CONFIRMED', 'erp_pm_cost_status', '', 'success', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_cost_status' AND `dict_value` = 'CONFIRMED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197251, 3, '已作废', 'VOID', 'erp_pm_cost_status', '', 'danger', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_cost_status' AND `dict_value` = 'VOID');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197290, 1, '待反馈', 'PENDING', 'erp_pm_customer_feedback_status', '', 'info', 'Y', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_customer_feedback_status' AND `dict_value` = 'PENDING');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197291, 2, '已反馈', 'RECEIVED', 'erp_pm_customer_feedback_status', '', 'primary', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_customer_feedback_status' AND `dict_value` = 'RECEIVED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197292, 3, '已确认', 'APPROVED', 'erp_pm_customer_feedback_status', '', 'success', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_customer_feedback_status' AND `dict_value` = 'APPROVED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197293, 4, '已否决', 'REJECTED', 'erp_pm_customer_feedback_status', '', 'danger', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_customer_feedback_status' AND `dict_value` = 'REJECTED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197268, 1, '待审核', 'PENDING', 'erp_pm_deliverable_review_status', '', 'info', 'Y', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_deliverable_review_status' AND `dict_value` = 'PENDING');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197269, 2, '已通过', 'APPROVED', 'erp_pm_deliverable_review_status', '', 'success', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_deliverable_review_status' AND `dict_value` = 'APPROVED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197270, 3, '已驳回', 'REJECTED', 'erp_pm_deliverable_review_status', '', 'danger', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_deliverable_review_status' AND `dict_value` = 'REJECTED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197262, 1, '文档', 'DOCUMENT', 'erp_pm_deliverable_type', '', 'info', 'Y', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_deliverable_type' AND `dict_value` = 'DOCUMENT');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197263, 2, '图纸', 'DRAWING', 'erp_pm_deliverable_type', '', 'primary', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_deliverable_type' AND `dict_value` = 'DRAWING');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197264, 3, '样品', 'SAMPLE', 'erp_pm_deliverable_type', '', 'warning', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_deliverable_type' AND `dict_value` = 'SAMPLE');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197265, 4, '报告', 'REPORT', 'erp_pm_deliverable_type', '', 'info', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_deliverable_type' AND `dict_value` = 'REPORT');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197266, 5, '软件', 'SOFTWARE', 'erp_pm_deliverable_type', '', 'primary', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_deliverable_type' AND `dict_value` = 'SOFTWARE');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197267, 6, '其他', 'OTHER', 'erp_pm_deliverable_type', '', 'info', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_deliverable_type' AND `dict_value` = 'OTHER');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197195, 1, '已计划', 'PLANNED', 'erp_pm_delivery_status', '', 'info', 'Y', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_delivery_status' AND `dict_value` = 'PLANNED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197196, 2, '审核中', 'IN_REVIEW', 'erp_pm_delivery_status', '', 'warning', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_delivery_status' AND `dict_value` = 'IN_REVIEW');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197197, 3, '已验收', 'ACCEPTED', 'erp_pm_delivery_status', '', 'primary', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_delivery_status' AND `dict_value` = 'ACCEPTED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197198, 4, '已交付', 'DELIVERED', 'erp_pm_delivery_status', '', 'success', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_delivery_status' AND `dict_value` = 'DELIVERED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197199, 5, '已驳回', 'REJECTED', 'erp_pm_delivery_status', '', 'danger', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_delivery_status' AND `dict_value` = 'REJECTED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197368, 1, '下载', 'DOWNLOAD', 'erp_pm_file_access_action', '', 'primary', 'Y', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_file_access_action' AND `dict_value` = 'DOWNLOAD');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197369, 2, '预览', 'PREVIEW', 'erp_pm_file_access_action', '', 'info', 'N', '0', 'admin', '2026-12-08 13:57:00', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_file_access_action' AND `dict_value` = 'PREVIEW');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197370, 3, '上传', 'UPLOAD', 'erp_pm_file_access_action', '', 'primary', 'N', '0', 'admin', '2026-12-08 13:57:00', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_file_access_action' AND `dict_value` = 'UPLOAD');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197371, 4, '删除', 'DELETE', 'erp_pm_file_access_action', '', 'danger', 'N', '0', 'admin', '2026-12-08 13:57:00', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_file_access_action' AND `dict_value` = 'DELETE');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197372, 5, '分享', 'SHARE', 'erp_pm_file_access_action', '', 'warning', 'N', '0', 'admin', '2026-12-08 13:57:00', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_file_access_action' AND `dict_value` = 'SHARE');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2128000000000000314, 6, '扫描回写', 'SCAN', 'erp_pm_file_access_action', NULL, 'warning', 'N', '0', 'admin', '2026-12-12 22:35:56', '', NULL, '扫描结果回写动作（Q119）' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_file_access_action' AND `dict_value` = 'SCAN');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197373, 1, '成功', 'SUCCESS', 'erp_pm_file_access_result', '', 'success', 'Y', '0', 'admin', '2026-12-08 13:57:00', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_file_access_result' AND `dict_value` = 'SUCCESS');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197374, 2, '拒绝', 'DENIED', 'erp_pm_file_access_result', '', 'danger', 'N', '0', 'admin', '2026-12-08 13:57:00', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_file_access_result' AND `dict_value` = 'DENIED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197375, 3, '不存在', 'NOT_FOUND', 'erp_pm_file_access_result', '', 'warning', 'N', '0', 'admin', '2026-12-08 13:57:00', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_file_access_result' AND `dict_value` = 'NOT_FOUND');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197376, 4, '异常', 'ERROR', 'erp_pm_file_access_result', '', 'danger', 'N', '0', 'admin', '2026-12-08 13:57:00', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_file_access_result' AND `dict_value` = 'ERROR');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197335, 1, '项目目录', 'PROJECT', 'erp_pm_file_folder_type', '', 'primary', 'Y', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_file_folder_type' AND `dict_value` = 'PROJECT');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197336, 2, '任务目录', 'TASK', 'erp_pm_file_folder_type', '', 'info', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_file_folder_type' AND `dict_value` = 'TASK');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197337, 3, '交付目录', 'DELIVERABLE', 'erp_pm_file_folder_type', '', 'success', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_file_folder_type' AND `dict_value` = 'DELIVERABLE');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197338, 4, '临时目录', 'TEMP', 'erp_pm_file_folder_type', '', 'warning', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_file_folder_type' AND `dict_value` = 'TEMP');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197345, 1, '项目', 'PROJECT', 'erp_pm_file_object_type', '', 'primary', 'Y', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_file_object_type' AND `dict_value` = 'PROJECT');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197346, 2, '任务', 'TASK', 'erp_pm_file_object_type', '', 'info', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_file_object_type' AND `dict_value` = 'TASK');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197347, 3, '交付物', 'DELIVERABLE', 'erp_pm_file_object_type', '', 'success', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_file_object_type' AND `dict_value` = 'DELIVERABLE');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197348, 4, '需求', 'REQUIREMENT', 'erp_pm_file_object_type', '', 'info', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_file_object_type' AND `dict_value` = 'REQUIREMENT');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197349, 5, '试品', 'PROTOTYPE', 'erp_pm_file_object_type', '', 'info', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_file_object_type' AND `dict_value` = 'PROTOTYPE');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197350, 6, '问题', 'ISSUE', 'erp_pm_file_object_type', '', 'warning', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_file_object_type' AND `dict_value` = 'ISSUE');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197351, 7, '变更', 'CHANGE', 'erp_pm_file_object_type', '', 'warning', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_file_object_type' AND `dict_value` = 'CHANGE');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197352, 8, '其他', 'OTHER', 'erp_pm_file_object_type', '', 'info', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_file_object_type' AND `dict_value` = 'OTHER');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197353, 1, '附件', 'ATTACHMENT', 'erp_pm_file_relation_type', '', 'primary', 'Y', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_file_relation_type' AND `dict_value` = 'ATTACHMENT');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197354, 2, '参考', 'REFERENCE', 'erp_pm_file_relation_type', '', 'info', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_file_relation_type' AND `dict_value` = 'REFERENCE');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197355, 3, '交付件', 'DELIVERABLE', 'erp_pm_file_relation_type', '', 'success', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_file_relation_type' AND `dict_value` = 'DELIVERABLE');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197342, 1, '目录', 'FOLDER', 'erp_pm_file_resource_type', '', 'info', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_file_resource_type' AND `dict_value` = 'FOLDER');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197343, 2, '文件', 'FILE', 'erp_pm_file_resource_type', '', 'primary', 'Y', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_file_resource_type' AND `dict_value` = 'FILE');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197344, 3, '版本', 'VERSION', 'erp_pm_file_resource_type', '', 'info', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_file_resource_type' AND `dict_value` = 'VERSION');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197326, 1, '待扫描', 'PENDING', 'erp_pm_file_scan_status', '', 'warning', 'Y', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_file_scan_status' AND `dict_value` = 'PENDING');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197327, 2, '扫描通过', 'CLEAN', 'erp_pm_file_scan_status', '', 'success', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_file_scan_status' AND `dict_value` = 'CLEAN');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197328, 3, '发现威胁', 'INFECTED', 'erp_pm_file_scan_status', '', 'danger', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_file_scan_status' AND `dict_value` = 'INFECTED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197329, 4, '扫描异常', 'ERROR', 'erp_pm_file_scan_status', '', 'danger', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_file_scan_status' AND `dict_value` = 'ERROR');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197330, 5, '已跳过', 'SKIPPED', 'erp_pm_file_scan_status', '', 'info', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_file_scan_status' AND `dict_value` = 'SKIPPED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197331, 1, '已上传', 'UPLOADED', 'erp_pm_file_status', '', 'info', 'Y', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_file_status' AND `dict_value` = 'UPLOADED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197332, 2, '可用', 'AVAILABLE', 'erp_pm_file_status', '', 'success', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_file_status' AND `dict_value` = 'AVAILABLE');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197333, 3, '已锁定', 'LOCKED', 'erp_pm_file_status', '', 'warning', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_file_status' AND `dict_value` = 'LOCKED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197334, 4, '已归档', 'ARCHIVED', 'erp_pm_file_status', '', 'info', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_file_status' AND `dict_value` = 'ARCHIVED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197339, 1, '用户', 'USER', 'erp_pm_file_target_type', '', 'primary', 'Y', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_file_target_type' AND `dict_value` = 'USER');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197340, 2, '角色', 'ROLE', 'erp_pm_file_target_type', '', 'info', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_file_target_type' AND `dict_value` = 'ROLE');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197341, 3, '部门', 'DEPT', 'erp_pm_file_target_type', '', 'warning', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_file_target_type' AND `dict_value` = 'DEPT');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197192, 1, '通过', 'PASS', 'erp_pm_gate_result', '', 'success', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_gate_result' AND `dict_value` = 'PASS');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197193, 2, '有条件通过', 'CONDITIONAL_PASS', 'erp_pm_gate_result', '', 'warning', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_gate_result' AND `dict_value` = 'CONDITIONAL_PASS');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197194, 3, '不通过', 'FAIL', 'erp_pm_gate_result', '', 'danger', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_gate_result' AND `dict_value` = 'FAIL');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197362, 1, '进入阶段', 'ENTRY', 'erp_pm_gate_review_type', '', 'primary', 'Y', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_gate_review_type' AND `dict_value` = 'ENTRY');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197363, 2, '退出阶段', 'EXIT', 'erp_pm_gate_review_type', '', 'info', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_gate_review_type' AND `dict_value` = 'EXIT');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197364, 3, '专项', 'ADHOC', 'erp_pm_gate_review_type', '', 'warning', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_gate_review_type' AND `dict_value` = 'ADHOC');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197282, 1, '低', 'LOW', 'erp_pm_issue_severity', '', 'info', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_issue_severity' AND `dict_value` = 'LOW');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197283, 2, '中', 'MEDIUM', 'erp_pm_issue_severity', '', 'primary', 'Y', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_issue_severity' AND `dict_value` = 'MEDIUM');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197284, 3, '高', 'HIGH', 'erp_pm_issue_severity', '', 'warning', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_issue_severity' AND `dict_value` = 'HIGH');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197285, 4, '严重', 'CRITICAL', 'erp_pm_issue_severity', '', 'danger', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_issue_severity' AND `dict_value` = 'CRITICAL');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197277, 1, '待处理', 'OPEN', 'erp_pm_issue_status', '', 'danger', 'Y', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_issue_status' AND `dict_value` = 'OPEN');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197278, 2, '处理中', 'IN_PROGRESS', 'erp_pm_issue_status', '', 'primary', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_issue_status' AND `dict_value` = 'IN_PROGRESS');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197279, 3, '已解决', 'RESOLVED', 'erp_pm_issue_status', '', 'success', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_issue_status' AND `dict_value` = 'RESOLVED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197280, 4, '已关闭', 'CLOSED', 'erp_pm_issue_status', '', 'info', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_issue_status' AND `dict_value` = 'CLOSED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197281, 5, '已取消', 'CANCELLED', 'erp_pm_issue_status', '', 'info', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_issue_status' AND `dict_value` = 'CANCELLED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197271, 1, '技术', 'TECHNICAL', 'erp_pm_issue_type', '', 'primary', 'Y', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_issue_type' AND `dict_value` = 'TECHNICAL');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197272, 2, '品质', 'QUALITY', 'erp_pm_issue_type', '', 'warning', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_issue_type' AND `dict_value` = 'QUALITY');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197273, 3, '进度', 'SCHEDULE', 'erp_pm_issue_type', '', 'info', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_issue_type' AND `dict_value` = 'SCHEDULE');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197274, 4, '资源', 'RESOURCE', 'erp_pm_issue_type', '', 'info', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_issue_type' AND `dict_value` = 'RESOURCE');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197275, 5, '供应', 'SUPPLY', 'erp_pm_issue_type', '', 'warning', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_issue_type' AND `dict_value` = 'SUPPLY');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197276, 6, '其他', 'OTHER', 'erp_pm_issue_type', '', 'info', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_issue_type' AND `dict_value` = 'OTHER');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197230, 1, '待达成', 'PENDING', 'erp_pm_milestone_status', '', 'info', 'Y', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_milestone_status' AND `dict_value` = 'PENDING');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197231, 2, '已达成', 'ACHIEVED', 'erp_pm_milestone_status', '', 'success', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_milestone_status' AND `dict_value` = 'ACHIEVED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197232, 3, '已逾期', 'MISSED', 'erp_pm_milestone_status', '', 'warning', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_milestone_status' AND `dict_value` = 'MISSED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197233, 4, '已取消', 'CANCELLED', 'erp_pm_milestone_status', '', 'danger', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_milestone_status' AND `dict_value` = 'CANCELLED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197216, 1, '未开始', 'NOT_STARTED', 'erp_pm_phase_status', '', 'info', 'Y', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_phase_status' AND `dict_value` = 'NOT_STARTED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197217, 2, '进行中', 'IN_PROGRESS', 'erp_pm_phase_status', '', 'primary', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_phase_status' AND `dict_value` = 'IN_PROGRESS');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197218, 3, '已完成', 'COMPLETED', 'erp_pm_phase_status', '', 'success', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_phase_status' AND `dict_value` = 'COMPLETED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197219, 4, '已取消', 'CANCELLED', 'erp_pm_phase_status', '', 'danger', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_phase_status' AND `dict_value` = 'CANCELLED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197200, 1, '低', 'LOW', 'erp_pm_priority', '', 'info', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_priority' AND `dict_value` = 'LOW');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197201, 2, '普通', 'NORMAL', 'erp_pm_priority', '', 'primary', 'Y', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_priority' AND `dict_value` = 'NORMAL');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197202, 3, '高', 'HIGH', 'erp_pm_priority', '', 'warning', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_priority' AND `dict_value` = 'HIGH');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197203, 4, '紧急', 'URGENT', 'erp_pm_priority', '', 'danger', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_priority' AND `dict_value` = 'URGENT');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197207, 1, '项目经理', 'PM', 'erp_pm_project_member_role', '', 'primary', 'Y', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_project_member_role' AND `dict_value` = 'PM');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197208, 2, '工程师', 'ENGINEER', 'erp_pm_project_member_role', '', 'info', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_project_member_role' AND `dict_value` = 'ENGINEER');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197209, 3, '品质', 'QA', 'erp_pm_project_member_role', '', 'warning', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_project_member_role' AND `dict_value` = 'QA');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197210, 4, '采购', 'PURCHASER', 'erp_pm_project_member_role', '', 'info', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_project_member_role' AND `dict_value` = 'PURCHASER');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197211, 5, '财务', 'FINANCE', 'erp_pm_project_member_role', '', 'info', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_project_member_role' AND `dict_value` = 'FINANCE');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197212, 6, '其他', 'OTHER', 'erp_pm_project_member_role', '', 'info', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_project_member_role' AND `dict_value` = 'OTHER');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197213, 1, '在岗', 'ACTIVE', 'erp_pm_project_member_status', '', 'primary', 'Y', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_project_member_status' AND `dict_value` = 'ACTIVE');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197214, 2, '暂停', 'SUSPENDED', 'erp_pm_project_member_status', '', 'warning', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_project_member_status' AND `dict_value` = 'SUSPENDED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197215, 3, '已退出', 'LEFT', 'erp_pm_project_member_status', '', 'danger', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_project_member_status' AND `dict_value` = 'LEFT');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197204, 1, '客户项目', 'CUSTOMER', 'erp_pm_project_source', '', 'primary', 'Y', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_project_source' AND `dict_value` = 'CUSTOMER');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197205, 2, '内部项目', 'INTERNAL', 'erp_pm_project_source', '', 'info', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_project_source' AND `dict_value` = 'INTERNAL');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197206, 3, '研发项目', 'RD', 'erp_pm_project_source', '', 'warning', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_project_source' AND `dict_value` = 'RD');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197165, 1, '草稿', 'DRAFT', 'erp_pm_project_status', '', 'info', 'Y', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_project_status' AND `dict_value` = 'DRAFT');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197166, 2, '进行中', 'ACTIVE', 'erp_pm_project_status', '', 'primary', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_project_status' AND `dict_value` = 'ACTIVE');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197167, 3, '暂停', 'ON_HOLD', 'erp_pm_project_status', '', 'warning', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_project_status' AND `dict_value` = 'ON_HOLD');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197168, 4, '已结项', 'CLOSED', 'erp_pm_project_status', '', 'success', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_project_status' AND `dict_value` = 'CLOSED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197169, 5, '已取消', 'CANCELLED', 'erp_pm_project_status', '', 'danger', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_project_status' AND `dict_value` = 'CANCELLED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197450, 1, '通用项目', 'GENERAL', 'erp_pm_project_type', '', 'primary', 'Y', '0', 'admin', '2026-12-09 00:45:09', NULL, NULL, '默认项目类型' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_project_type' AND `dict_value` = 'GENERAL');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197451, 2, '研发项目', 'RD', 'erp_pm_project_type', '', 'success', 'N', '0', 'admin', '2026-12-09 00:45:09', NULL, NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_project_type' AND `dict_value` = 'RD');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197452, 3, '客户定制', 'CUSTOM', 'erp_pm_project_type', '', 'warning', 'N', '0', 'admin', '2026-12-09 00:45:09', NULL, NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_project_type' AND `dict_value` = 'CUSTOM');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197453, 4, '内部改善', 'IMPROVE', 'erp_pm_project_type', '', 'info', 'N', '0', 'admin', '2026-12-09 00:45:09', NULL, NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_project_type' AND `dict_value` = 'IMPROVE');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197286, 1, '待测试', 'PENDING', 'erp_pm_prototype_test_status', '', 'info', 'Y', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_prototype_test_status' AND `dict_value` = 'PENDING');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197287, 2, '测试中', 'TESTING', 'erp_pm_prototype_test_status', '', 'primary', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_prototype_test_status' AND `dict_value` = 'TESTING');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197288, 3, '通过', 'PASSED', 'erp_pm_prototype_test_status', '', 'success', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_prototype_test_status' AND `dict_value` = 'PASSED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197289, 4, '不通过', 'FAILED', 'erp_pm_prototype_test_status', '', 'danger', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_prototype_test_status' AND `dict_value` = 'FAILED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197322, 1, '来料检验', 'IQC', 'erp_pm_qa_link_type', '', 'primary', 'Y', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_qa_link_type' AND `dict_value` = 'IQC');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197323, 2, '过程检验', 'IPQC', 'erp_pm_qa_link_type', '', 'info', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_qa_link_type' AND `dict_value` = 'IPQC');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197324, 3, '终检', 'FQC', 'erp_pm_qa_link_type', '', 'warning', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_qa_link_type' AND `dict_value` = 'FQC');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197325, 4, '出货检验', 'OQC', 'erp_pm_qa_link_type', '', 'primary', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_qa_link_type' AND `dict_value` = 'OQC');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197365, 1, '待确认', 'PENDING', 'erp_pm_rd_customer_approval', '', 'info', 'Y', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_rd_customer_approval' AND `dict_value` = 'PENDING');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197366, 2, '已确认', 'APPROVED', 'erp_pm_rd_customer_approval', '', 'success', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_rd_customer_approval' AND `dict_value` = 'APPROVED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197367, 3, '已否决', 'REJECTED', 'erp_pm_rd_customer_approval', '', 'danger', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_rd_customer_approval' AND `dict_value` = 'REJECTED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197305, 1, '客户', 'CUSTOMER', 'erp_pm_requirement_source', '', 'primary', 'Y', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_requirement_source' AND `dict_value` = 'CUSTOMER');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197306, 2, '销售', 'SALES', 'erp_pm_requirement_source', '', 'info', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_requirement_source' AND `dict_value` = 'SALES');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197307, 3, '内部', 'INTERNAL', 'erp_pm_requirement_source', '', 'info', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_requirement_source' AND `dict_value` = 'INTERNAL');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197308, 4, '售后', 'AFTERSALES', 'erp_pm_requirement_source', '', 'warning', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_requirement_source' AND `dict_value` = 'AFTERSALES');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197299, 1, '草稿', 'DRAFT', 'erp_pm_requirement_status', '', 'info', 'Y', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_requirement_status' AND `dict_value` = 'DRAFT');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197300, 2, '已确认', 'CONFIRMED', 'erp_pm_requirement_status', '', 'primary', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_requirement_status' AND `dict_value` = 'CONFIRMED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197301, 3, '开发中', 'IN_DEV', 'erp_pm_requirement_status', '', 'warning', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_requirement_status' AND `dict_value` = 'IN_DEV');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197302, 4, '已验证', 'VERIFIED', 'erp_pm_requirement_status', '', 'success', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_requirement_status' AND `dict_value` = 'VERIFIED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197303, 5, '已关闭', 'CLOSED', 'erp_pm_requirement_status', '', 'info', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_requirement_status' AND `dict_value` = 'CLOSED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197304, 6, '已取消', 'CANCELLED', 'erp_pm_requirement_status', '', 'danger', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_requirement_status' AND `dict_value` = 'CANCELLED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197294, 1, '功能', 'FUNCTIONAL', 'erp_pm_requirement_type', '', 'primary', 'Y', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_requirement_type' AND `dict_value` = 'FUNCTIONAL');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197295, 2, '性能', 'PERFORMANCE', 'erp_pm_requirement_type', '', 'warning', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_requirement_type' AND `dict_value` = 'PERFORMANCE');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197296, 3, '外观', 'APPEARANCE', 'erp_pm_requirement_type', '', 'info', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_requirement_type' AND `dict_value` = 'APPEARANCE');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197297, 4, '包装', 'PACKAGING', 'erp_pm_requirement_type', '', 'info', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_requirement_type' AND `dict_value` = 'PACKAGING');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197298, 5, '其他', 'OTHER', 'erp_pm_requirement_type', '', 'info', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_requirement_type' AND `dict_value` = 'OTHER');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197309, 1, '创建', 'CREATE', 'erp_pm_status_action', '', 'info', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_status_action' AND `dict_value` = 'CREATE');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197310, 2, '编辑', 'UPDATE', 'erp_pm_status_action', '', 'info', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_status_action' AND `dict_value` = 'UPDATE');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197311, 3, '提交', 'SUBMIT', 'erp_pm_status_action', '', 'primary', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_status_action' AND `dict_value` = 'SUBMIT');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197312, 4, '启动', 'START', 'erp_pm_status_action', '', 'primary', 'Y', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_status_action' AND `dict_value` = 'START');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197313, 5, '暂停', 'PAUSE', 'erp_pm_status_action', '', 'warning', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_status_action' AND `dict_value` = 'PAUSE');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197314, 6, '恢复', 'RESUME', 'erp_pm_status_action', '', 'primary', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_status_action' AND `dict_value` = 'RESUME');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197315, 7, '结项', 'CLOSE', 'erp_pm_status_action', '', 'success', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_status_action' AND `dict_value` = 'CLOSE');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197316, 8, '重开', 'REOPEN', 'erp_pm_status_action', '', 'warning', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_status_action' AND `dict_value` = 'REOPEN');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197317, 9, '取消', 'CANCEL', 'erp_pm_status_action', '', 'danger', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_status_action' AND `dict_value` = 'CANCEL');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197226, 1, '完成-开始', 'FS', 'erp_pm_task_dependency_type', '', 'primary', 'Y', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_task_dependency_type' AND `dict_value` = 'FS');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197227, 2, '开始-开始', 'SS', 'erp_pm_task_dependency_type', '', 'info', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_task_dependency_type' AND `dict_value` = 'SS');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197228, 3, '完成-完成', 'FF', 'erp_pm_task_dependency_type', '', 'info', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_task_dependency_type' AND `dict_value` = 'FF');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197229, 4, '开始-完成', 'SF', 'erp_pm_task_dependency_type', '', 'warning', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_task_dependency_type' AND `dict_value` = 'SF');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197180, 1, '共同责任人', 'RESPONSIBLE', 'erp_pm_task_member_role', '', 'primary', 'Y', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_task_member_role' AND `dict_value` = 'RESPONSIBLE');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197181, 2, '协作人', 'COLLABORATOR', 'erp_pm_task_member_role', '', 'info', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_task_member_role' AND `dict_value` = 'COLLABORATOR');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197182, 1, '进行中', 'ACTIVE', 'erp_pm_task_member_status', '', 'info', 'Y', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_task_member_status' AND `dict_value` = 'ACTIVE');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197183, 2, '已完成', 'COMPLETED', 'erp_pm_task_member_status', '', 'success', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_task_member_status' AND `dict_value` = 'COMPLETED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197184, 3, '已退出', 'WITHDRAWN', 'erp_pm_task_member_status', '', 'danger', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_task_member_status' AND `dict_value` = 'WITHDRAWN');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197175, 1, '待开始', 'TODO', 'erp_pm_task_status', '', 'info', 'Y', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_task_status' AND `dict_value` = 'TODO');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197176, 2, '进行中', 'IN_PROGRESS', 'erp_pm_task_status', '', 'primary', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_task_status' AND `dict_value` = 'IN_PROGRESS');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197177, 3, '阻塞', 'BLOCKED', 'erp_pm_task_status', '', 'warning', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_task_status' AND `dict_value` = 'BLOCKED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197178, 4, '已完成', 'COMPLETED', 'erp_pm_task_status', '', 'success', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_task_status' AND `dict_value` = 'COMPLETED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197179, 5, '已取消', 'CANCELLED', 'erp_pm_task_status', '', 'danger', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_task_status' AND `dict_value` = 'CANCELLED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197220, 1, '普通', 'NORMAL', 'erp_pm_task_type', '', 'info', 'Y', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_task_type' AND `dict_value` = 'NORMAL');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197221, 2, '研发', 'RD', 'erp_pm_task_type', '', 'primary', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_task_type' AND `dict_value` = 'RD');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197222, 3, '试制', 'PROTOTYPE', 'erp_pm_task_type', '', 'warning', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_task_type' AND `dict_value` = 'PROTOTYPE');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197223, 4, '测试', 'TEST', 'erp_pm_task_type', '', 'primary', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_task_type' AND `dict_value` = 'TEST');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197224, 5, '采购', 'PURCHASE', 'erp_pm_task_type', '', 'info', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_task_type' AND `dict_value` = 'PURCHASE');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197225, 6, '其他', 'OTHER', 'erp_pm_task_type', '', 'info', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_task_type' AND `dict_value` = 'OTHER');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197359, 1, '手工录入', 'MANUAL', 'erp_pm_worklog_source', '', 'info', 'Y', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_worklog_source' AND `dict_value` = 'MANUAL');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197360, 2, '计时', 'TIMER', 'erp_pm_worklog_source', '', 'primary', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_worklog_source' AND `dict_value` = 'TIMER');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197361, 3, '导入', 'IMPORT', 'erp_pm_worklog_source', '', 'warning', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_worklog_source' AND `dict_value` = 'IMPORT');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197185, 1, '草稿', 'DRAFT', 'erp_pm_worklog_status', '', 'info', 'Y', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_worklog_status' AND `dict_value` = 'DRAFT');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197186, 2, '已确认', 'CONFIRMED', 'erp_pm_worklog_status', '', 'success', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_worklog_status' AND `dict_value` = 'CONFIRMED');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197187, 3, '已冲销', 'VOID', 'erp_pm_worklog_status', '', 'danger', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_worklog_status' AND `dict_value` = 'VOID');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197356, 1, '正常', 'NORMAL', 'erp_pm_worklog_type', '', 'primary', 'Y', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_worklog_type' AND `dict_value` = 'NORMAL');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197357, 2, '加班', 'OVERTIME', 'erp_pm_worklog_type', '', 'warning', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_worklog_type' AND `dict_value` = 'OVERTIME');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`)
SELECT 2127564569875197358, 3, '返工', 'REWORK', 'erp_pm_worklog_type', '', 'danger', 'N', '0', 'admin', '2026-12-08 13:56:59', '', NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data` WHERE `dict_type` = 'erp_pm_worklog_type' AND `dict_value` = 'REWORK');
