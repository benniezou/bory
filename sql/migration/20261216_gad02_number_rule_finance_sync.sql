-- ============================================================
-- GAD-02 台账切片：补财务同步批次号池（gad_finance_sync_log.sync_batch_no）
--
-- 背景：`InvoiceServiceImpl/FinanceSyncServiceImpl` 落地时该列无发号规则，
--   代码退化为「FS + yyyyMMddHHmmss + 4 位随机段」自造批次号。
--   自造号在多线程/多实例下可能撞 `uk_gad_finance_sync_batch`
--   （company_id + sync_batch_no + sync_type），且无法与 GAD 其余单据号池
--   （GAD-IT/PR/PT/EP/RC/SI/AC/SO/SR/MC/DF/EX/QT/PC/TX）统一追溯。
--   本迁移补 GAD-FS 号池，代码侧同步改为走统一编码引擎。
--
-- 幂等：按 rule_code / 号段主键判存在。
-- 回滚（仅回滚本批）：
--   DELETE s FROM sys_number_rule_segment s JOIN sys_number_rule r ON r.id=s.rule_id
--     WHERE r.rule_code = 'GAD_FINANCE_SYNC';
--   DELETE FROM sys_number_rule WHERE rule_code = 'GAD_FINANCE_SYNC';
-- ============================================================

SET NAMES utf8mb4;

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
    SELECT 202612161600000016 AS id, 'GAD_FINANCE_SYNC' AS rule_code,
           'GAD财务同步批次号' AS rule_name, 'GAD_FINANCE_SYNC' AS business_type,
           'GAD-FS-XXXXXX（02.1.8 财务同步留痕）' AS remark
) x
WHERE NOT EXISTS (
    SELECT 1 FROM sys_number_rule r WHERE r.rule_code = x.rule_code
);

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value,
       x.segment_order, 1, x.remark, NOW()
FROM (
    SELECT 202612161600000205 AS id, 'GAD_FINANCE_SYNC' AS rule_code, 'fs_prefix' AS segment_code,
           '财务同步前缀' AS segment_name, 'FIXED' AS segment_type, 'GAD-FS' AS segment_value,
           1 AS segment_order, '固定前缀 GAD-FS' AS remark
    UNION ALL SELECT 202612161600000206, 'GAD_FINANCE_SYNC', 'fs_seq', '财务同步流水号',
           'SEQUENCE', NULL, 2, '6 位顺序号'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (
    SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id
);

SELECT (SELECT COUNT(*) FROM sys_number_rule
         WHERE rule_code = 'GAD_FINANCE_SYNC') AS rules_added,
       (SELECT COUNT(*) FROM sys_number_rule_segment s
         JOIN sys_number_rule r ON r.id = s.rule_id
         WHERE r.rule_code = 'GAD_FINANCE_SYNC') AS segments_added;
