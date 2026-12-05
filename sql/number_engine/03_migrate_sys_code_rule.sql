-- =====================================================================
-- 统一业务编码引擎 V1.0 —— 旧编码中心数据迁移
-- 来源：sys_code_rule / sys_code_sequence（旧引擎 IBusinessCodeService）
-- 目标：sys_number_rule / sys_number_rule_segment / sys_number_sequence
--
-- 迁移原则（与设计方案 §8.2/§8.3 一致）：
--   1. 保持编码文本格式不变：旧 prefix + "-" + 日期段 + "-" + 流水
--      （日期段为空时 prefix 与流水直连，如 B0001）；
--   2. 规则版本 = V1、启用、优先级 100、无条件（等价于旧行为）；
--   3. 流水按旧 sys_code_sequence 的「周期键」原样初始化，current_value 直接沿用；
--   4. 旧引擎重置周期是 NEVER/YEAR/MONTH/DAY，新引擎为 NEVER/YEARLY/MONTHLY/DAILY；
--   5. 旧规则若「日期格式粒度粗于重置周期」（如 ASSET_INFO: yyyyMM + DAY），
--      迁移时把重置周期降到日期粒度（DAY→MONTHLY），并把同期流水按最大值归并；
--      这是对旧引擎潜在跨日重号的修复，不改变已生成编码的文本格式。
--
-- 幂等：以 create_by = 'migration' 标记迁移生成的行，重复执行不会重复导入；
--       流水初始化按 (rule_id, sequence_key, period_key) 判重。
-- 执行前建议：停对应业务的单据创建，备份三张旧表。
-- =====================================================================

-- ---------------------------------------------------------------------
-- 0. 迁移前盘点：新旧规则数量与流水最大周期（人工核对用）
-- ---------------------------------------------------------------------
-- SELECT COUNT(*) AS old_rules FROM sys_code_rule;
-- SELECT rule_code, period_key, current_value FROM sys_code_sequence ORDER BY rule_code, period_key;
-- SELECT rule_code, prefix, date_format, sequence_length, reset_type FROM sys_code_rule ORDER BY rule_code;

-- ---------------------------------------------------------------------
-- 1. 规则头：一旧规则 → 一新规则版本（V1，启用）
-- ---------------------------------------------------------------------
INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length, sequence_max,
     overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT UUID_SHORT(),
       r.rule_code,
       r.rule_name,
       r.rule_code,                       -- 旧引擎规则标识即业务类型
       1,
       100,
       NULL,
       CASE
           WHEN r.reset_type = 'NEVER' THEN 'NEVER'
           WHEN r.date_format IS NULL OR r.date_format = '' THEN
               CASE r.reset_type
                   WHEN 'YEAR' THEN 'YEARLY'
                   WHEN 'MONTH' THEN 'MONTHLY'
                   WHEN 'DAY' THEN 'DAILY'
                   ELSE 'MONTHLY'
               END
           WHEN r.date_format LIKE '%dd%' THEN
               CASE r.reset_type WHEN 'YEAR' THEN 'YEARLY' WHEN 'MONTH' THEN 'MONTHLY' ELSE 'DAILY' END
           WHEN r.date_format LIKE '%MM%' THEN
               CASE r.reset_type WHEN 'YEAR' THEN 'YEARLY' ELSE 'MONTHLY' END
           WHEN r.date_format LIKE '%yy%' THEN 'YEARLY'
           ELSE 'NEVER'
       END,
       'GLOBAL',
       NULL,
       1,
       1,
       r.sequence_length,
       NULL,
       'ERROR',
       NULL,
       NULL,
       1,
       '由 sys_code_rule 迁移生成 V1（格式与旧引擎一致）',
       'migration', SYSDATE(), 'migration', SYSDATE(), '0'
FROM sys_code_rule r
WHERE NOT EXISTS (
    SELECT 1 FROM sys_number_rule nr
    WHERE nr.rule_code = r.rule_code AND nr.version = 1 AND nr.create_by = 'migration'
);

-- ---------------------------------------------------------------------
-- 2. 片段：FIXED 前缀（所有规则）
-- ---------------------------------------------------------------------
INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT UUID_SHORT(), nr.id, 'S1', '固定前缀', 'FIXED', r.prefix,
       NULL, NULL, NULL, 1, 1, NULL
FROM sys_number_rule nr
JOIN sys_code_rule r ON r.rule_code = nr.rule_code
WHERE nr.version = 1 AND nr.create_by = 'migration'
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = nr.id AND s.segment_code = 'S1');

-- ---------------------------------------------------------------------
-- 3. 片段：分隔符 + 日期 + 分隔符（仅日期段存在的规则）
--    日期格式为空且重置周期非 NEVER 时，旧引擎用周期键当日片段，这里等价还原
-- ---------------------------------------------------------------------
INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT UUID_SHORT(), nr.id, 'S2', '分隔符', 'SEPARATOR', '-',
       NULL, NULL, NULL, 2, 1, NULL
FROM sys_number_rule nr
JOIN sys_code_rule r ON r.rule_code = nr.rule_code
WHERE nr.version = 1 AND nr.create_by = 'migration'
  AND (r.date_format IS NOT NULL AND r.date_format <> '' OR r.reset_type <> 'NEVER')
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = nr.id AND s.segment_code = 'S2');

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT UUID_SHORT(), nr.id, 'S3', '日期段', 'DATE', NULL,
       NULL,
       CASE
           WHEN r.date_format IS NOT NULL AND r.date_format <> '' THEN r.date_format
           WHEN r.reset_type = 'DAY' THEN 'yyyyMMdd'
           WHEN r.reset_type = 'MONTH' THEN 'yyyyMM'
           ELSE 'yyyy'
       END,
       NULL, 3, 1, NULL
FROM sys_number_rule nr
JOIN sys_code_rule r ON r.rule_code = nr.rule_code
WHERE nr.version = 1 AND nr.create_by = 'migration'
  AND (r.date_format IS NOT NULL AND r.date_format <> '' OR r.reset_type <> 'NEVER')
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = nr.id AND s.segment_code = 'S3');

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT UUID_SHORT(), nr.id, 'S4', '分隔符', 'SEPARATOR', '-',
       NULL, NULL, NULL, 4, 1, NULL
FROM sys_number_rule nr
JOIN sys_code_rule r ON r.rule_code = nr.rule_code
WHERE nr.version = 1 AND nr.create_by = 'migration'
  AND (r.date_format IS NOT NULL AND r.date_format <> '' OR r.reset_type <> 'NEVER')
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = nr.id AND s.segment_code = 'S4');

-- ---------------------------------------------------------------------
-- 4. 片段：流水号（日期段存在时排第 5，否则第 2，与旧 buildCode 一致）
-- ---------------------------------------------------------------------
INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT UUID_SHORT(), nr.id, 'S9', '流水号', 'SEQUENCE', NULL,
       NULL, NULL, NULL,
       CASE WHEN (r.date_format IS NOT NULL AND r.date_format <> '' OR r.reset_type <> 'NEVER') THEN 5 ELSE 2 END,
       1, NULL
FROM sys_number_rule nr
JOIN sys_code_rule r ON r.rule_code = nr.rule_code
WHERE nr.version = 1 AND nr.create_by = 'migration'
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = nr.id AND s.segment_code = 'S9');

-- ---------------------------------------------------------------------
-- 5. 流水初始化：旧周期键 → 新周期键
--    DAILY 原样；MONTHLY 取前 6 位（兼容旧 yyyyMMdd 的降级归并）；
--    YEARLY 取前 4 位；NEVER 为 ALL。
--    同周期多行取 MAX(current_value)，只前进不倒退。
-- ---------------------------------------------------------------------
DROP TEMPORARY TABLE IF EXISTS tmp_number_seq_migrate;

CREATE TEMPORARY TABLE tmp_number_seq_migrate AS
SELECT nr.id AS rule_id,
       CASE nr.reset_type
           WHEN 'MONTHLY' THEN LEFT(sc.period_key, 6)
           WHEN 'YEARLY' THEN LEFT(sc.period_key, 4)
           WHEN 'DAILY' THEN sc.period_key
           ELSE 'ALL'
       END AS period_key,
       MAX(sc.current_value) AS current_value
FROM sys_code_sequence sc
JOIN sys_number_rule nr ON nr.rule_code = sc.rule_code AND nr.version = 1 AND nr.create_by = 'migration'
GROUP BY nr.id, nr.reset_type,
         CASE nr.reset_type
             WHEN 'MONTHLY' THEN LEFT(sc.period_key, 6)
             WHEN 'YEARLY' THEN LEFT(sc.period_key, 4)
             WHEN 'DAILY' THEN sc.period_key
             ELSE 'ALL'
         END;

INSERT INTO sys_number_sequence (id, rule_id, sequence_key, period_key, current_value, version)
SELECT UUID_SHORT(), t.rule_id, 'GLOBAL', t.period_key, t.current_value, 0
FROM tmp_number_seq_migrate t
WHERE t.current_value IS NOT NULL
  AND NOT EXISTS (
      SELECT 1 FROM sys_number_sequence ns
      WHERE ns.rule_id = t.rule_id
        AND ns.sequence_key = 'GLOBAL'
        AND ns.period_key = t.period_key
  );

DROP TEMPORARY TABLE IF EXISTS tmp_number_seq_migrate;

-- ---------------------------------------------------------------------
-- 6. 迁移后核对：新规则数 = 旧规则数；抽样检查生成格式
-- ---------------------------------------------------------------------
-- SELECT COUNT(*) AS migrated_rules FROM sys_number_rule WHERE create_by = 'migration';
-- SELECT nr.rule_code, nr.reset_type, nr.sequence_length,
--        GROUP_CONCAT(CONCAT(s.segment_type, ':', IFNULL(s.segment_value, s.format_pattern))
--                     ORDER BY s.segment_order SEPARATOR ' | ') AS segments
-- FROM sys_number_rule nr
-- LEFT JOIN sys_number_rule_segment s ON s.rule_id = nr.id
-- WHERE nr.create_by = 'migration'
-- GROUP BY nr.id, nr.rule_code, nr.reset_type, nr.sequence_length
-- ORDER BY nr.rule_code;
-- SELECT rule_id, sequence_key, period_key, current_value FROM sys_number_sequence ORDER BY rule_id, period_key;

-- ---------------------------------------------------------------------
-- 7. 常见问题的修正建议（人工确认后执行）
-- ---------------------------------------------------------------------
-- 7.1 旧引擎「日期粒度粗于重置周期」的规则（如 Z: yyyyMM + DAY）已在第 1 步
--     自动降级为 MONTHLY，流水按同期最大值归并，历史重号风险不回溯修复。
-- 7.2 若某业务希望按公司/工厂隔离流水，复制规则为新版本后把 sequence_scope 改为
--     COMPANY/SITE（或 CUSTOM + scope_fields），并按新范围重新初始化 sys_number_sequence。
-- 7.3 迁移完成后旧表保持只读观察一个版本周期，确认新引擎取号正常后再下线旧接口。
