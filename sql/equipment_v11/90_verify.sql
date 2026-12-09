-- 设备管理 V1.1 · 90 校验
-- 用法：docker exec -i -e MYSQL_PWD=$PWD mysql mysql -uroot aerps -t < sql/equipment_v11/90_verify.sql
-- 期望：结论列全部 PASS；NOTE 行是登记项，不是缺陷。
-- 行数断言一律现跑（eam_equipment 在实时增长，任何写死的期望值都会假绿/假红）。

SELECT '01 两张新表齐备' AS `检查项`, 2 AS `期望`,
       COUNT(*) AS `实际`,
       IF(COUNT(*) = 2, 'PASS', 'FAIL') AS `结论`
  FROM information_schema.tables
 WHERE table_schema = DATABASE()
   AND table_name IN ('md_equipment', 'md_equipment_migration_map')
UNION ALL
SELECT '02 md 行数 = eam 行数', -1, x.c, IF(x.d = 0, 'PASS', 'FAIL')
  FROM (SELECT (SELECT COUNT(*) FROM md_equipment) - (SELECT COUNT(*) FROM eam_equipment) AS d,
               (SELECT COUNT(*) FROM eam_equipment) AS c) x
UNION ALL
SELECT '02 id 双向无缺失', 0, a.missing + b.ghost, IF(a.missing + b.ghost = 0, 'PASS', 'FAIL')
  FROM (SELECT COUNT(*) AS missing FROM eam_equipment e
         WHERE NOT EXISTS (SELECT 1 FROM md_equipment m WHERE m.id = e.id)) a,
       (SELECT COUNT(*) AS ghost FROM md_equipment m
         WHERE NOT EXISTS (SELECT 1 FROM eam_equipment e WHERE e.id = m.id)) b
UNION ALL
SELECT '02 equipment_code 逐行等值 equip_code', 0, c.diff, IF(c.diff = 0, 'PASS', 'FAIL')
  FROM (SELECT COUNT(*) AS diff FROM md_equipment m JOIN eam_equipment e ON e.id = m.id
         WHERE NOT (m.equipment_code <=> e.equip_code)) c
UNION ALL
SELECT '02 asset_id 逐行等值', 0, d.diff, IF(d.diff = 0, 'PASS', 'FAIL')
  FROM (SELECT COUNT(*) AS diff FROM md_equipment m JOIN eam_equipment e ON e.id = m.id
         WHERE NOT (m.asset_id <=> e.asset_id)) d
UNION ALL
SELECT '02 equipment_name 逐行等值 asset_name', 0, e2.diff, IF(e2.diff = 0, 'PASS', 'FAIL')
  FROM (SELECT COUNT(*) AS diff FROM md_equipment m JOIN eam_equipment e ON e.id = m.id
         WHERE NOT (m.equipment_name <=> e.asset_name)) e2
UNION ALL
SELECT '02 审计列 create_by/create_time 未被改写', 0, f.diff, IF(f.diff = 0, 'PASS', 'FAIL')
  FROM (SELECT COUNT(*) AS diff FROM md_equipment m JOIN eam_equipment e ON e.id = m.id
         WHERE NOT (m.create_by <=> e.create_by) OR NOT (m.create_time <=> e.create_time)) f
UNION ALL
SELECT '02 旧表无对应列时填的是 NULL（brand/车间/部门）', 0, g.nonnull, IF(g.nonnull = 0, 'PASS', 'FAIL')
  FROM (SELECT (SELECT COUNT(*) FROM md_equipment WHERE brand IS NOT NULL)
             + (SELECT COUNT(*) FROM md_equipment WHERE workshop_id IS NOT NULL)
             + (SELECT COUNT(*) FROM md_equipment WHERE department_id IS NOT NULL)
             + (SELECT COUNT(*) FROM md_equipment WHERE responsible_user_id IS NOT NULL)
             + (SELECT COUNT(*) FROM md_equipment WHERE install_date IS NOT NULL) AS nonnull) g
UNION ALL
SELECT '02 状态枚举无旧值残留（STANDBY/REPAIRING）', 0, h.bad, IF(h.bad = 0, 'PASS', 'FAIL')
  FROM (SELECT COUNT(*) AS bad FROM md_equipment
         WHERE equipment_status NOT IN ('IDLE','RUNNING','STOPPED','MAINTENANCE','REPAIR','SCRAPPED')) h
UNION ALL
SELECT '02 建档来源全为 ASSET_IMPORT（现网无手工建档）', 0, i.bad, IF(i.bad = 0, 'PASS', 'FAIL')
  FROM (SELECT COUNT(*) AS bad FROM md_equipment WHERE management_source <> 'ASSET_IMPORT') i
UNION ALL
SELECT '02 有效设备内 asset_id 无重复（唯一键生效）', 0, j.dup, IF(j.dup = 0, 'PASS', 'FAIL')
  FROM (SELECT COUNT(*) AS dup FROM (SELECT asset_id FROM md_equipment
          WHERE is_deleted = 0 AND asset_id IS NOT NULL GROUP BY asset_id HAVING COUNT(*) > 1) t) j
UNION ALL
SELECT '02 有效设备内 equipment_code 公司内无重复', 0, k.dup, IF(k.dup = 0, 'PASS', 'FAIL')
  FROM (SELECT COUNT(*) AS dup FROM (SELECT company_id, equipment_code FROM md_equipment
          WHERE is_deleted = 0 GROUP BY company_id, equipment_code HAVING COUNT(*) > 1) t) k
UNION ALL
SELECT '映射表行数 = md 行数', -1, l.c, IF(l.d = 0, 'PASS', 'FAIL')
  FROM (SELECT (SELECT COUNT(*) FROM md_equipment_migration_map)
             - (SELECT COUNT(*) FROM md_equipment) AS d,
             (SELECT COUNT(*) FROM md_equipment) AS c) l
UNION ALL
SELECT '映射表 equipment_id 全部命中 md', 0, m.orphan, IF(m.orphan = 0, 'PASS', 'FAIL')
  FROM (SELECT COUNT(*) AS orphan FROM md_equipment_migration_map x
         WHERE NOT EXISTS (SELECT 1 FROM md_equipment mm WHERE mm.id = x.equipment_id)) m
UNION ALL
SELECT 'md.asset_id 在 asset_info 中不存在（悬空引用）', 0, n.bad, IF(n.bad = 0, 'PASS', 'FAIL')
  FROM (SELECT COUNT(*) AS bad FROM md_equipment d
         WHERE d.asset_id IS NOT NULL
           AND NOT EXISTS (SELECT 1 FROM asset_info a WHERE a.id = d.asset_id)) n
UNION ALL
SELECT '04 equipment_type 值域合法（10 值枚举）', 0, p.bad, IF(p.bad = 0, 'PASS', 'FAIL')
  FROM (SELECT COUNT(*) AS bad FROM md_equipment WHERE equipment_type NOT IN
         ('PRODUCTION','COMPUTER','SERVER','NETWORK','SURVEILLANCE','INSPECTION',
          'OFFICE','TRANSPORT','AUXILIARY','OTHER')) p
UNION ALL
SELECT '04 类型逐行等于按分类前缀重算值', 0, q.diff, IF(q.diff = 0, 'PASS', 'FAIL')
  FROM (SELECT COUNT(*) AS diff FROM md_equipment m
         WHERE NOT (m.equipment_type <=> (
             CASE
                 WHEN m.equipment_category LIKE 'B010101%'                     THEN 'SERVER'
                 WHEN m.equipment_category LIKE 'B01%'                         THEN 'COMPUTER'
                 WHEN m.equipment_category LIKE 'B02%'                         THEN 'OFFICE'
                 WHEN m.equipment_category LIKE 'B06%'                         THEN 'NETWORK'
                 WHEN m.equipment_category LIKE 'B07%'                         THEN 'SURVEILLANCE'
                 WHEN m.equipment_category LIKE 'B08%' OR m.equipment_category LIKE 'B09%'
                                                                              THEN 'INSPECTION'
                 WHEN m.equipment_category LIKE 'B03%'                         THEN 'TRANSPORT'
                 WHEN m.equipment_category LIKE 'B05%'                         THEN 'AUXILIARY'
                 WHEN m.equipment_category LIKE 'B04%' OR m.equipment_category LIKE 'B10%'
                      OR m.equipment_category LIKE 'B11%'                      THEN 'PRODUCTION'
                 ELSE 'OTHER' END))) q
UNION ALL
SELECT '04 TRANSPORT+AUXILIARY 行数 = 来源 B03+B05 行数', r.src, r.migrated,
       IF(r.src = r.migrated, 'PASS', 'FAIL')
  FROM (SELECT (SELECT COUNT(*) FROM eam_equipment
                 WHERE category_code LIKE 'B03%' OR category_code LIKE 'B05%') AS src,
               (SELECT COUNT(*) FROM md_equipment
                 WHERE equipment_type IN ('TRANSPORT','AUXILIARY')) AS migrated) r
UNION ALL
SELECT '04 两处列注释已改口', 2, s.hit, IF(s.hit = 2, 'PASS', 'FAIL')
  FROM (SELECT (SELECT COUNT(*) FROM information_schema.columns
                 WHERE table_schema = DATABASE() AND table_name = 'md_equipment'
                   AND column_name = 'equipment_type'
                   AND COLUMN_COMMENT LIKE '%TRANSPORT%AUXILIARY%')
             + (SELECT COUNT(*) FROM information_schema.columns
                 WHERE table_schema = DATABASE() AND table_name = 'eam_equipment'
                   AND column_name = 'equip_code'
                   AND COLUMN_COMMENT LIKE '%EQP-%') AS hit) s;

SELECT '05 asset_code 列与普通索引已就位' AS `检查项`, 2 AS `期望`, s.hit AS `实际`,
       IF(s.hit = 2, 'PASS', 'FAIL') AS `结论`
  FROM (SELECT (SELECT COUNT(*) FROM information_schema.columns
                 WHERE table_schema = DATABASE() AND table_name = 'md_equipment'
                   AND column_name = 'asset_code')
             + (SELECT COUNT(*) FROM information_schema.statistics
                 WHERE table_schema = DATABASE() AND table_name = 'md_equipment'
                   AND index_name = 'idx_equipment_asset_code') AS hit) s
UNION ALL
-- 跨排序规则：asset_info=utf8mb4_0900_ai_ci，md_equipment=utf8mb4_unicode_ci，
-- 直接比字符串会 ERROR 1267，故一律 BINARY。
SELECT '05 asset_code 逐行等于来源资产编号（BINARY 比）', 0,
       (SELECT COUNT(*) FROM md_equipment m JOIN asset_info a ON a.id = m.asset_id
         WHERE NOT (BINARY m.asset_code <=> BINARY a.asset_code)),
       IF((SELECT COUNT(*) FROM md_equipment m JOIN asset_info a ON a.id = m.asset_id
            WHERE NOT (BINARY m.asset_code <=> BINARY a.asset_code)) = 0, 'PASS', 'FAIL')
UNION ALL
SELECT '05 asset_code 非空数 = asset_id 非空数',
       (SELECT COUNT(*) FROM md_equipment WHERE asset_id IS NOT NULL),
       (SELECT COUNT(*) FROM md_equipment WHERE asset_code IS NOT NULL),
       IF((SELECT COUNT(*) FROM md_equipment WHERE asset_id IS NOT NULL)
        = (SELECT COUNT(*) FROM md_equipment WHERE asset_code IS NOT NULL), 'PASS', 'FAIL')
UNION ALL
SELECT '05 补录没把 update_time 刷成执行时刻', 0,
       (SELECT COUNT(*) FROM md_equipment m JOIN eam_equipment e ON e.id = m.id
         WHERE NOT (m.update_time <=> e.update_time)
           AND m.equipment_type NOT IN ('TRANSPORT','AUXILIARY')),
       IF((SELECT COUNT(*) FROM md_equipment m JOIN eam_equipment e ON e.id = m.id
            WHERE NOT (m.update_time <=> e.update_time)
              AND m.equipment_type NOT IN ('TRANSPORT','AUXILIARY')) = 0, 'PASS', 'FAIL');

SELECT 'N8 设备编号≠资产编号的行数（新建档走 EQP- 后应 >0，现网仍 0）' AS `检查项`,
       (SELECT COUNT(*) FROM md_equipment
         WHERE asset_code IS NOT NULL AND BINARY asset_code <> BINARY equipment_code) AS `实际`,
       'NOTE' AS `结论`;

SELECT 'N1 生成列形状（STORED，与现库 VIRTUAL 约定的差异登记）' AS `检查项`,
       GROUP_CONCAT(CONCAT(COLUMN_NAME, '=',EXTRA) ORDER BY COLUMN_NAME) AS `实际`,
       'NOTE' AS `结论`
  FROM information_schema.columns
 WHERE table_schema = DATABASE() AND table_name = 'md_equipment'
   AND EXTRA LIKE '%GENERATED%';

SELECT CONCAT('N2 equipment_type 分布 #', r.equipment_type) AS `检查项`,
       r.c AS `实际`, 'NOTE' AS `结论`
  FROM (SELECT equipment_type, COUNT(*) AS c FROM md_equipment GROUP BY equipment_type) r
 ORDER BY r.c DESC;

SELECT 'N3 残留 OTHER 行数（来源里未匹配任何分类前缀的行，现网应为 0）' AS `检查项`,
       CONCAT((SELECT COUNT(*) FROM md_equipment WHERE equipment_type = 'OTHER'),
              ' / 来源未匹配=',
              (SELECT COUNT(*) FROM eam_equipment WHERE category_code NOT LIKE 'B0%'
                 AND category_code NOT LIKE 'B1%')) AS `实际`,
       'NOTE' AS `结论`;

SELECT 'N4 eam_equipment 文本列是否仍全空（workshop/line_name/responsible_person）' AS `检查项`,
       (SELECT COUNT(*) FROM eam_equipment WHERE is_deleted = 0
          AND (NULLIF(workshop,'') IS NOT NULL OR NULLIF(line_name,'') IS NOT NULL
               OR NULLIF(responsible_person,'') IS NOT NULL)) AS `实际`,
       'NOTE' AS `结论`;

SELECT 'N5 asset_info.introduce_status=1 的行数（与 1038 行错配同源，未修）' AS `检查项`,
       (SELECT COUNT(*) FROM asset_info WHERE introduce_status = 1) AS `实际`,
       'NOTE' AS `结论`;

SELECT 'N6 md 与其余候选来源表的 id 交集（保留旧 ID 的前提，>0 即须改用新雪花）' AS `检查项`,
       (SELECT COUNT(*) FROM md_equipment d
         WHERE EXISTS (SELECT 1 FROM asset_computer_info x WHERE x.id = d.id)
            OR EXISTS (SELECT 1 FROM asset_server_info y WHERE y.id = d.id)
            OR EXISTS (SELECT 1 FROM asset_equipment_info z WHERE z.id = d.id)) AS `实际`,
       'NOTE' AS `结论`;

-- 只报存在性，不取行数：本仓库跑内存 JobStore，且裸引用 QRTZ_TRIGGERS 会让
--   未导入 Quartz 表的新库（如基线库、临时库）在此报错，门禁红得没有信息量。
-- 实例数是进程侧事实，会随开发机重启变化（2026-12-09 实测：1 个应用 JVM，:8080；
--   同日早前为 jar 实例 + devtools 两个）→ 执行 03 前用 `ps | grep com.bory.BoryApplication` 现查。
SELECT 'N7 停机前置计量（应用实例数须现场 ps 核，SQL 看不到进程）' AS `检查项`,
       CONCAT('sys_job 启用数=',
              (SELECT COUNT(*) FROM sys_job WHERE status = '0'),
              ' / QRTZ_TRIGGERS 表=',
              IF(EXISTS(SELECT 1 FROM information_schema.tables
                         WHERE table_schema = DATABASE() AND table_name = 'QRTZ_TRIGGERS'),
                '存在(内存 JobStore 不参与调度)', '不存在')) AS `实际`,
       'NOTE' AS `结论`;
