-- ============================================================================
-- 20261225_qms_task_ipqc_prefix.sql
-- N-219：QMS 检验任务（IPQC）编码前缀与 MES 生产巡检任务分离
--   背景：sys_code_rule 中两条启用规则共享同一码空间签名
--         (prefix='IPQC', date_format='yyyyMMdd', sequence_length=4, reset_type='DAY')：
--           PROD_INSP_TASK  → MES 生产巡检任务（保持 IPQC-yyyyMMdd-NNNN）
--           QMS_TASK_IPQC   → QMS 检验任务-IPQC（本次改为 QIPQC-yyyyMMdd-NNNN）
--         两者分别受 prod_insp_task.uk_prod_insp_task_no 与 qm_inspection_task.uk_qm_task_no
--         保护，各自唯一键无法跨表拦截同一编号字符串，存在静默重号混淆风险。
--   前置：sys_code_rule 存在 rule_code='QMS_TASK_IPQC' 且 prefix='IPQC' 的规则；
--         无 DDL 变更；Java 侧通过 QualityStatus.CodeRule.taskRule("IPQC")
--         动态拼出 QMS_TASK_IPQC，无需改代码。
--   内容：仅将 QMS_TASK_IPQC 的 prefix 由 'IPQC' 更新为 'QIPQC'。
--   口径：PROD_INSP_TASK 输出 IPQC-yyyyMMdd-NNNN；QMS_TASK_IPQC 输出
--         QIPQC-yyyyMMdd-NNNN（分隔符 '-' 由 BusinessCodeServiceImpl 拼接）。
--   影响：仅影响执行后新生成的 QMS 检验任务号；既有 qm_inspection_task.task_no
--         历史数据不回写；sys_code_sequence 以 rule_code 为键，计数不清零，
--         新前缀下续号不受影响。
--   幂等：WHERE 限定 prefix='IPQC'；重复执行第二次起 0 行变更，不刷新 update_time。
--   回滚：仅在新前缀尚未产生业务单号前可回滚：
--         UPDATE `sys_code_rule`
--         SET `prefix`='IPQC', `update_time`=NOW()
--         WHERE `rule_code`='QMS_TASK_IPQC' AND `prefix`='QIPQC';
--         若已生成 QIPQC- 开头的检验任务号，请保留新前缀避免历史混号。
--   注意：uk_code_rule 仅约束 rule_code，不阻止本次 prefix 更新；本脚本只处理
--         N-219 点名的一组。转储体检 G6 仍会报告 MP/MR/MPS 三组同签名冲突
--         （MOLD_MAINT_PLAN/MRP_PLAN、MOLD_REPAIR/MRP_RUN、
--           PMC_MPS_PLAN/MRP_PRODUCTION_SUGGESTION），非本脚本范围，另行裁定。
--         本脚本不在正式库 aerps 直接执行；发版窗口执行后再用
--         deploy/scripts/register-migration.sh 登记。
-- ============================================================================
SET NAMES utf8mb4;

UPDATE `sys_code_rule`
SET `prefix` = 'QIPQC', `update_time` = NOW()
WHERE `rule_code` = 'QMS_TASK_IPQC'
  AND `prefix` = 'IPQC';

-- 后置只读自校验（在隔离库或发版窗口手动执行，不修改数据）
-- 期望：QMS_TASK_IPQC prefix='QIPQC'、PROD_INSP_TASK prefix='IPQC'，两条 status='0'
-- SELECT id, rule_code, prefix, date_format, sequence_length, reset_type, status
-- FROM `sys_code_rule`
-- WHERE `rule_code` IN ('QMS_TASK_IPQC', 'PROD_INSP_TASK')
-- ORDER BY `rule_code`;
--
-- 期望：qms_ipqc_ready=1；qms_task_rule_found=1
-- SELECT
--   SUM(`rule_code`='QMS_TASK_IPQC' AND `prefix`='QIPQC' AND `status`='0') AS qms_ipqc_ready,
--   SUM(`rule_code`='QMS_TASK_IPQC') AS qms_task_rule_found
-- FROM `sys_code_rule`;
--
-- 期望：执行后仍存在 3 组启用规则重复签名（MP/MR/MPS 残余风险；IPQC 不再出现）
-- SELECT `prefix`, `date_format`, `sequence_length`, `reset_type`, COUNT(*) AS cnt
-- FROM `sys_code_rule`
-- WHERE `status` = '0'
-- GROUP BY `prefix`, `date_format`, `sequence_length`, `reset_type`
-- HAVING COUNT(*) > 1
-- ORDER BY `prefix`;
