-- 设备管理 V1.1 · 90 校验
-- 用法：docker exec -i -e MYSQL_PWD=$PWD mysql mysql -uroot aerps -t < sql/equipment_v11/90_verify.sql
-- 期望：结论列全部 PASS；NOTE 行是登记项，不是缺陷。
-- 行数断言一律现跑（eam_equipment 在实时增长，任何写死的期望值都会假绿/假红）。
--
-- 尺子版本 r2（2026-12-09 第七轮 · 读取侧切换）。r1 的四条等值断言在切换前成立、切换后必红，
-- 因为 md_equipment 自 07 起是唯一读写落点、eam_equipment 停写，两表不再逐行一一对应：
--   「md 行数 = eam 行数」「id 双向无缺失」的 md→eam 方向、「映射表行数 = md 行数」
--   「04 TRANSPORT+AUXILIARY = 来源 B03+B05」→ 改为下界断言，差值本身即切换后新建档数。
-- 逐列等值类断言仍走 JOIN 交集，不受影响。r1 基线（切换前）实测：0 条 FAIL。
--
-- 尺子版本 r3（2026-12-09 第八轮 · 运行时取证时抓到一个丢值）：新增
--   「08 update_by_name 两侧逐行一致（差值=0）」+ 观测 N11。
--   这条不是补装饰：07 只做了 ADD COLUMN 没回填，旧表 `update_by_name` 的 3 行值
--   （`update_by='migration'` 留下的「超级管理员」）在新表是 0 行 —— 第七轮台账里
--   「丢写风险已由 07 消除」的说法因此被推翻，见 00_README 第八轮与遗留 #16。
--   r3 现跑：**27 PASS / 0 FAIL / 19 NOTE**；变异对照：把搬运值改一个字符 → 该条计 3（会红）。
--
-- 尺子版本 r4（2026-12-09 第九/十轮 · 第五阶段 IT 专业设备）。新增 6 条断言 + 2 条观测：
--   09 的 7 张 IT 主体表身份列/唯一键、equipment_id 悬空、asset_server_info 31 专业列、
--   两张配置历史表的挂点注释、10 的菜单 1+3+6。菜单断言不写死 menu_id（自增随库不同），
--   只按 3410 子树 + component/perms 判重。
--   r4 现跑：**33 PASS / 0 FAIL / 21 NOTE**（本库）。

SELECT '01 两张新表齐备' AS `检查项`, 2 AS `期望`,
       COUNT(*) AS `实际`,
       IF(COUNT(*) = 2, 'PASS', 'FAIL') AS `结论`
  FROM information_schema.tables
 WHERE table_schema = DATABASE()
   AND table_name IN ('md_equipment', 'md_equipment_migration_map')
UNION ALL
SELECT '02 md 行数 >= eam 行数（差值=切换后新建档）', -1, CONCAT(x.eam, ' <= ', x.md), IF(x.d >= 0, 'PASS', 'FAIL')
  FROM (SELECT (SELECT COUNT(*) FROM md_equipment) - (SELECT COUNT(*) FROM eam_equipment) AS d,
               (SELECT COUNT(*) FROM eam_equipment) AS eam,
               (SELECT COUNT(*) FROM md_equipment) AS md) x
UNION ALL
SELECT '02 eam 每行都在 md（迁移无丢失）', 0, a.missing, IF(a.missing = 0, 'PASS', 'FAIL')
  FROM (SELECT COUNT(*) AS missing FROM eam_equipment e
         WHERE NOT EXISTS (SELECT 1 FROM md_equipment m WHERE m.id = e.id)) a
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
SELECT '02 状态值都在字典 erp_eam_equipment_status 内（#13：字典为准）', 0, CONCAT(h.bad, '/', h.dictn), IF(h.bad = 0 AND h.dictn > 0, 'PASS', 'FAIL')
  FROM (SELECT (SELECT COUNT(*) FROM md_equipment
                 WHERE BINARY equipment_status NOT IN (SELECT BINARY dict_value FROM sys_dict_data
                                                        WHERE dict_type = 'erp_eam_equipment_status' AND status = '0')) AS bad,
               (SELECT COUNT(*) FROM sys_dict_data
                 WHERE dict_type = 'erp_eam_equipment_status' AND status = '0') AS dictn) h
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
SELECT '映射表行数 <= md 行数（差额=切换后新建档，无迁移映射）', -1, CONCAT(l.map, ' <= ', l.md), IF(l.map <= l.md, 'PASS', 'FAIL')
  FROM (SELECT (SELECT COUNT(*) FROM md_equipment_migration_map) AS map,
               (SELECT COUNT(*) FROM md_equipment) AS md) l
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
SELECT '04 TRANSPORT+AUXILIARY 行数 >= 来源 B03+B05 行数', r.src, r.migrated,
       IF(r.migrated >= r.src, 'PASS', 'FAIL')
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

-- 切换前两侧（eam / md）这三个文本列填充率都是 0；07 之后 md 是唯一写入落点，
-- 此数 = 台账里已录入的运营字段行数（旧表恒为 0，量它没有信息量）。
SELECT 'N4 md_equipment 运营文本列已录入行数（workshop/line_name/responsible_person）' AS `检查项`,
       (SELECT COUNT(*) FROM md_equipment WHERE is_deleted = 0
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

-- ---------- r2 · 07 读取侧切换 ----------
-- 切换把「台账读写」整体搬到 md_equipment。以下三条是切换的落地前提，缺一条即红：
--   桥接列没跑 07（台账读写运营字段直接 1054）、旧词表列被重新加回（两套列并存、写入分叉）、
--   状态列注释改回文档口径（#13 的裁定现场丢失）。
SELECT '07 桥接列齐备（workshop/line_name/responsible_person/update_by_name）' AS `检查项`,
       4 AS `期望`, y.hit AS `实际`, IF(y.hit = 4, 'PASS', 'FAIL') AS `结论`
  FROM (SELECT COUNT(*) AS hit FROM information_schema.columns
         WHERE table_schema = DATABASE() AND table_name = 'md_equipment'
           AND column_name IN ('workshop','line_name','responsible_person','update_by_name')) y
UNION ALL
SELECT '07 旧词表列未在 md 复活（eam 口径列名应为 0）', 0, z.hit, IF(z.hit = 0, 'PASS', 'FAIL')
  FROM (SELECT COUNT(*) AS hit FROM information_schema.columns
         WHERE table_schema = DATABASE() AND table_name = 'md_equipment'
           AND column_name IN ('equip_code','asset_name','serial_no','model_spec',
                               'category_id','category_name','unit','asset_value')) z
UNION ALL
SELECT '07 状态列注释已指向字典（#13 落库）', 1, w.hit, IF(w.hit = 1, 'PASS', 'FAIL')
  FROM (SELECT COUNT(*) AS hit FROM information_schema.columns
         WHERE table_schema = DATABASE() AND table_name = 'md_equipment'
           AND column_name = 'equipment_status'
           AND COLUMN_COMMENT LIKE '%erp_eam_equipment_status%') w;

-- N9/N10 是切换的观测项，不是门禁：现网 md 独有行数仍为 0（应用未重启，尚无 EQP- 建档），
-- 重启并跑一次引入后 EQP- 前缀数应 >0；eam 最后写入时间应停在切换前的 2026-12-09 09:41:57。
SELECT 'N9 md 独有行数 / 其中 EQP- 前缀 / 建档来源分布' AS `检查项`,
       CONCAT(v.only, ' / ', IFNULL(v.eqp, 0), ' / ', IFNULL(v.srcs, '无')) AS `实际`,
       'NOTE' AS `结论`
  FROM (SELECT COUNT(*) AS only,
               SUM(v.equipment_code LIKE 'EQP-%') AS eqp,
               GROUP_CONCAT(DISTINCT v.management_source ORDER BY v.management_source) AS srcs
          FROM md_equipment v
         WHERE NOT EXISTS (SELECT 1 FROM eam_equipment e WHERE e.id = v.id)) v;

SELECT 'N10 两表最后写入时间（eam 停写证据）' AS `检查项`,
       CONCAT('md=', IFNULL(DATE_FORMAT((SELECT MAX(update_time) FROM md_equipment),'%Y-%m-%d %H:%i:%s'),'无'),
              ' / eam=', IFNULL(DATE_FORMAT((SELECT MAX(update_time) FROM eam_equipment),'%Y-%m-%d %H:%i:%s'),'无'),
              ' / md 总行=', (SELECT COUNT(*) FROM md_equipment),
              ' / eam 总行=', (SELECT COUNT(*) FROM eam_equipment)) AS `实际`,
       'NOTE' AS `结论`;

-- ---------- r3 · 08 update_by_name 带过来 ----------
-- 第八轮实测：07 只做了 ADD COLUMN、没有回填，`eam_equipment.update_by_name` 有
-- 3 行值（其中 2 行 is_deleted=0）而 `md_equipment` 侧 0 行 ⇒ 旧表按 #12 退场时会永久丢。
-- 这条断言把「搬运已完成且逐行一致」钉住；同批还钉住「搬运没把 update_time 刷成执行时刻」
-- （见上面 05 段那条，它是本次改脚本时真正变红过一次的那条 —— 显式 `update_time = update_time` 才压得住 ON UPDATE CURRENT_TIMESTAMP(3)）。
-- 前提：eam_equipment 仍在（#12 未执行）；旧表退场时这条与 05 段的同类断言一起摘掉。
SELECT '08 update_by_name 两侧逐行一致（差值=0）' AS `检查项`,
       0 AS `期望`, u.diff AS `实际`, IF(u.diff = 0, 'PASS', 'FAIL') AS `结论`
  FROM (SELECT COUNT(*) AS diff FROM md_equipment m JOIN eam_equipment e ON e.id = m.id
         WHERE NOT (BINARY IFNULL(e.update_by_name,'') <=> BINARY IFNULL(m.update_by_name,''))) u;

SELECT 'N11 update_by_name 填充数（旧表 / 新表）' AS `检查项`,
       CONCAT('eam=', (SELECT COUNT(*) FROM eam_equipment WHERE update_by_name IS NOT NULL AND update_by_name <> ''),
              ' / md=', (SELECT COUNT(*) FROM md_equipment WHERE update_by_name IS NOT NULL AND update_by_name <> '')) AS `实际`,
       'NOTE' AS `结论`;

-- ---------- r4 · 第五阶段 IT 专业设备（09 身份链 / 10 菜单） ----------
-- 身份链断在哪一环都不会报错：列缺 → 1054 只在写路径炸；唯一键缺 → 同一设备可挂两台服务器；
-- equipment_id 悬空 → 档案与设备身份静默分叉。这三类都必须由尺子自己抓。
SELECT '09 IT 身份列齐备（7 张主体表 equipment_id + active_flag）' AS `检查项`,
       14 AS `期望`, x.hit AS `实际`, IF(x.hit = 14, 'PASS', 'FAIL') AS `结论`
  FROM (SELECT COUNT(*) AS hit FROM information_schema.columns
         WHERE table_schema = DATABASE()
           AND ((table_name = 'asset_it_computer'   AND COLUMN_NAME IN ('equipment_id','active_equipment_flag'))
             OR (table_name = 'asset_it_portable'   AND COLUMN_NAME IN ('equipment_id','active_equipment_flag'))
             OR (table_name = 'asset_it_server'     AND COLUMN_NAME IN ('equipment_id','active_equipment_flag'))
             OR (table_name = 'asset_it_info_device' AND COLUMN_NAME IN ('equipment_id','active_equipment_flag'))
             OR (table_name = 'asset_server_info'   AND COLUMN_NAME IN ('equipment_id','active_equipment_flag'))
             OR (table_name = 'asset_surveillance_device' AND COLUMN_NAME IN ('equipment_id','active_equipment_flag'))
             OR (table_name = 'asset_camera_info'   AND COLUMN_NAME IN ('equipment_id','active_equipment_flag')))) x
UNION ALL
SELECT '09 有效身份唯一键齐备（7 个，equipment_id+active_flag）', 7, y.hit,
       IF(y.hit = 7, 'PASS', 'FAIL')
  FROM (SELECT COUNT(*) AS hit FROM information_schema.statistics
         WHERE table_schema = DATABASE() AND non_unique = 0
           AND index_name IN ('uk_it_comp_equipment_active','uk_it_port_equipment_active',
                              'uk_it_srv_equipment_active','uk_it_info_equipment_active',
                              'uk_server_equipment_active','uk_surv_dev_equipment_active',
                              'uk_camera_equipment_active')
           AND seq_in_index = 1) y
UNION ALL
SELECT '09 equipment_id 非空行全部命中 md_equipment（悬空=0）', 0, z.orphan,
       IF(z.orphan = 0, 'PASS', 'FAIL')
  FROM (SELECT
          (SELECT COUNT(*) FROM asset_it_computer c
            WHERE c.equipment_id IS NOT NULL
              AND NOT EXISTS (SELECT 1 FROM md_equipment m WHERE m.id = c.equipment_id))
        + (SELECT COUNT(*) FROM asset_it_portable p
            WHERE p.equipment_id IS NOT NULL
              AND NOT EXISTS (SELECT 1 FROM md_equipment m WHERE m.id = p.equipment_id))
        + (SELECT COUNT(*) FROM asset_it_server s
            WHERE s.equipment_id IS NOT NULL
              AND NOT EXISTS (SELECT 1 FROM md_equipment m WHERE m.id = s.equipment_id))
        + (SELECT COUNT(*) FROM asset_it_info_device i
            WHERE i.equipment_id IS NOT NULL
              AND NOT EXISTS (SELECT 1 FROM md_equipment m WHERE m.id = i.equipment_id))
        + (SELECT COUNT(*) FROM asset_server_info v
            WHERE v.equipment_id IS NOT NULL
              AND NOT EXISTS (SELECT 1 FROM md_equipment m WHERE m.id = v.equipment_id))
        + (SELECT COUNT(*) FROM asset_surveillance_device d
            WHERE d.equipment_id IS NOT NULL
              AND NOT EXISTS (SELECT 1 FROM md_equipment m WHERE m.id = d.equipment_id))
        + (SELECT COUNT(*) FROM asset_camera_info k
            WHERE k.equipment_id IS NOT NULL
              AND NOT EXISTS (SELECT 1 FROM md_equipment m WHERE m.id = k.equipment_id)) AS orphan) z
UNION ALL
SELECT '09 asset_server_info 合并口径专业列齐备（31 列）', 31, w.hit,
       IF(w.hit = 31, 'PASS', 'FAIL')
  FROM (SELECT COUNT(*) AS hit FROM information_schema.columns
         WHERE table_schema = DATABASE() AND table_name = 'asset_server_info'
           AND COLUMN_NAME IN ('form_factor','rack_units','chassis_no','cabinet_asset_id','cabinet_no',
                               'start_u','end_u','business_system','env_type','criticality_level',
                               'sa_owner_id','sa_owner_name','app_owner_id','app_owner_name',
                               'backup_owner_name','cpu_sockets','cpu_total_cores','memory_gb',
                               'memory_detail','storage_raid_config','network_config','power_config',
                               'business_ip','oob_mgmt_ip','oob_mgmt_url','os_hypervisor',
                               'monitor_agent_status','warranty_level','key_spare_parts','run_status',
                               'host_server_id')) w
UNION ALL
SELECT '09 配置历史两处挂点注释已改口', 2, vh.hit, IF(vh.hit = 2, 'PASS', 'FAIL')
  FROM (SELECT (SELECT COUNT(*) FROM information_schema.columns
                 WHERE table_schema = DATABASE() AND table_name = 'asset_computer_config_history'
                   AND column_name = 'computer_id'
                   AND COLUMN_COMMENT LIKE '%asset_it_computer%')
             + (SELECT COUNT(*) FROM information_schema.columns
                 WHERE table_schema = DATABASE() AND table_name = 'asset_server_config_history'
                   AND column_name = 'server_id'
                   AND COLUMN_COMMENT LIKE '%asset_server_info%') AS hit) vh
UNION ALL
SELECT '10 IT 菜单子树齐备（目录1 + 页面3 + 按钮6）', '1/3/6',
       CONCAT(m.n, '/', p.n, '/', b.n),
       IF(m.n = 1 AND p.n = 3 AND b.n = 6, 'PASS', 'FAIL')
  FROM (SELECT COUNT(*) AS n FROM sys_menu WHERE parent_id = 3410 AND path = 'it' AND menu_type = 'M') m,
       (SELECT COUNT(*) AS n FROM sys_menu WHERE menu_type = 'C' AND component IN
           ('asset/it/computer/index','asset/it/portable/index','asset/it/server/index')) p,
       (SELECT COUNT(*) AS n FROM sys_menu WHERE menu_type = 'F'
          AND perms IN ('asset:it:import','asset:it:edit')
          AND parent_id IN (SELECT menu_id FROM sys_menu WHERE component IN
              ('asset/it/computer/index','asset/it/portable/index','asset/it/server/index'))) b;

SELECT 'N12 IT 各主体表 equipment_id 填充数（导入/建档后应 >0）' AS `检查项`,
       CONCAT('comp=', (SELECT COUNT(*) FROM asset_it_computer WHERE equipment_id IS NOT NULL),
              ' port=', (SELECT COUNT(*) FROM asset_it_portable WHERE equipment_id IS NOT NULL),
              ' srv=', (SELECT COUNT(*) FROM asset_it_server WHERE equipment_id IS NOT NULL),
              ' info=', (SELECT COUNT(*) FROM asset_it_info_device WHERE equipment_id IS NOT NULL),
              ' server=', (SELECT COUNT(*) FROM asset_server_info WHERE equipment_id IS NOT NULL),
              ' surv=', (SELECT COUNT(*) FROM asset_surveillance_device WHERE equipment_id IS NOT NULL),
              ' cam=', (SELECT COUNT(*) FROM asset_camera_info WHERE equipment_id IS NOT NULL)) AS `实际`,
       'NOTE' AS `结论`;

SELECT 'N13 IT 菜单 id 区间与可见性' AS `检查项`,
       CONCAT('ids=', IFNULL(MIN(menu_id),'无'), '..', IFNULL(MAX(menu_id),'无'),
              ' / visible=0行数=', SUM(visible = '0'), ' / status=0行数=', SUM(status = '0')) AS `实际`,
       'NOTE' AS `结论`
  FROM sys_menu
 WHERE parent_id = 3410 OR menu_id IN (SELECT menu_id FROM sys_menu WHERE parent_id = 3410)
    OR parent_id IN (SELECT menu_id FROM sys_menu WHERE component IN
       ('asset/it/computer/index','asset/it/portable/index','asset/it/server/index'));
