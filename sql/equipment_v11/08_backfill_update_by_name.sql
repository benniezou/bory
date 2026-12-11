-- =============================================================================
-- 08_backfill_update_by_name.sql
-- 目的：把 eam_equipment.update_by_name 的既有值原样带到 md_equipment。
--
-- 为什么会有这一步（2026-12-09 第八轮实测发现）：
--   07_md_equipment_ledger_bridge.sql 只做了 4 条 ADD COLUMN，**没有回填**。
--   当时判断「旧表这几列也没值，回填可省」，实测只对了一半：
--     workshop / line_name / responsible_person 两侧填充都是 0（判断成立）
--     update_by_name：**旧表 3 行有值（其中 2 行有效）、新表 0 行**（判断不成立）
--   这 3 行的值是 `update_by='migration'` 那批早期迁移留下的「超级管理员」，
--   属既有事实的搬运，不是新造的操作记录（见 ams_baseline 的同类约定）。
--   eam_equipment 一旦按遗留 #12 退场，这 3 行就永久丢失，所以要在退场前带过来。
--
-- 范围：只动 md_equipment.update_by_name 这一列，只写旧表非空且新表为空的那些行。
-- 幂等：条件里要求 `IFNULL(m.update_by_name,'') = ''`，重复执行第二次影响 0 行。
-- 不覆盖：若新表该列已被业务写入（有人真改过设备），条件不成立 ⇒ 保留新值。
-- 回滚：本批前新表该列 1041 行全 NULL（脚本末尾的「执行前指纹」即证据），
--       要回滚只需 `UPDATE md_equipment SET update_by_name = NULL WHERE update_by_name = '超级管理员';`
-- =============================================================================

-- 守卫 0：新表若还没有这列（07 未执行），直接停在这里，不要让 MySQL 报 1054 后继续
SELECT IF(
    (SELECT COUNT(*) FROM information_schema.COLUMNS
      WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'md_equipment'
        AND COLUMN_NAME = 'update_by_name') = 1,
    '08 守卫: 列存在，继续',
    '08 守卫失败: md_equipment.update_by_name 不存在，请先执行 07'
) AS `guard`;

-- 执行前指纹（列形状 + 数据 + 该列填充数）
SELECT COUNT(*) AS `rows_all`,
       SUM(CRC32(CONCAT_WS('|', `id`, `equipment_code`,
                           IFNULL(`update_by_name`, '<NULL>'), `is_deleted`))) AS `data_fp`,
       SUM(`update_by_name` IS NOT NULL AND `update_by_name` <> '') AS `upd_name_filled`
FROM `md_equipment`;

-- 搬运：按 id 对齐旧表（含软删行，保持与旧表逐行一致）
--
-- **`m.update_time = m.update_time` 不是废话**：`md_equipment.update_time` 带
-- `ON UPDATE CURRENT_TIMESTAMP(3)`（`information_schema.COLUMNS.EXTRA` 现查），
-- 只写 `update_by_name` 会把这 3 行的「最后修改时间」刷成脚本执行时刻。
-- 第一版就是这么写的，`90_verify.sql` 的
-- 「05 补录没把 update_time 刷成执行时刻」当场由 PASS 变红（0 → 3），
-- 显式自赋值才能让 MySQL 跳过自动更新（同批已用 `update_time = e.update_time` 复原过现网）。
UPDATE `md_equipment` m
JOIN `eam_equipment` e ON e.`id` = m.`id`
SET m.`update_by_name` = e.`update_by_name`,
    m.`update_time` = m.`update_time`
WHERE e.`update_by_name` IS NOT NULL
  AND e.`update_by_name` <> ''
  AND BINARY IFNULL(m.`update_by_name`, '') = '';

SELECT '08 搬运完成' AS `step`;

-- 执行后指纹：预期 rows_all 与 data_fp 变化仅来自该列，upd_name_filled = 旧表填充数
SELECT COUNT(*) AS `rows_all`,
       SUM(CRC32(CONCAT_WS('|', `id`, `equipment_code`,
                           IFNULL(`update_by_name`, '<NULL>'), `is_deleted`))) AS `data_fp`,
       SUM(`update_by_name` IS NOT NULL AND `update_by_name` <> '') AS `upd_name_filled`,
       -- 时间戳未被刷动（与 90_verify 同一谓词）：必须等于「旧表该列非空」的行数之外全 0
       (SELECT COUNT(*) FROM `md_equipment` x JOIN `eam_equipment` y ON y.`id` = x.`id`
         WHERE NOT (x.`update_time` <=> y.`update_time`)
           AND x.`equipment_type` NOT IN ('TRANSPORT','AUXILIARY')) AS `update_time_stamped`
FROM `md_equipment`;

-- 逐行对撞：两表该列不一致的行数必须为 0（阳性对照见文件末尾注释）
SELECT COUNT(*) AS `still_diff`
FROM `md_equipment` m
JOIN `eam_equipment` e ON e.`id` = m.`id`
WHERE BINARY IFNULL(e.`update_by_name`, '') <> BINARY IFNULL(m.`update_by_name`, '');

-- 其它三列复核（本批不写，用来证明「只有 update_by_name 需要补」）
SELECT SUM(BINARY IFNULL(e.`workshop`, '') <> BINARY IFNULL(m.`workshop`, '')) AS `ws_diff`,
       SUM(BINARY IFNULL(e.`line_name`, '') <> BINARY IFNULL(m.`line_name`, '')) AS `line_diff`,
       SUM(BINARY IFNULL(e.`responsible_person`, '') <> BINARY IFNULL(m.`responsible_person`, '')) AS `resp_diff`
FROM `md_equipment` m
JOIN `eam_equipment` e ON e.`id` = m.`id`;

-- 幂等自证：再跑一次搬运语句，执行后指纹必须与第一次完全相同
UPDATE `md_equipment` m
JOIN `eam_equipment` e ON e.`id` = m.`id`
SET m.`update_by_name` = e.`update_by_name`,
    m.`update_time` = m.`update_time`
WHERE e.`update_by_name` IS NOT NULL
  AND e.`update_by_name` <> ''
  AND BINARY IFNULL(m.`update_by_name`, '') = '';

SELECT COUNT(*) AS `rows_all`,
       SUM(CRC32(CONCAT_WS('|', `id`, `equipment_code`,
                           IFNULL(`update_by_name`, '<NULL>'), `is_deleted`))) AS `data_fp`,
       SUM(`update_by_name` IS NOT NULL AND `update_by_name` <> '') AS `upd_name_filled`,
       (SELECT COUNT(*) FROM `md_equipment` x JOIN `eam_equipment` y ON y.`id` = x.`id`
         WHERE NOT (x.`update_time` <=> y.`update_time`)
           AND x.`equipment_type` NOT IN ('TRANSPORT','AUXILIARY')) AS `update_time_stamped`
FROM `md_equipment`;

-- 变异对照（**不要解开注释执行**，只是记录这一轮是怎么确认指纹有鉴别力的）：
--   A) 把 CONCAT_WS 里去掉 `id` → 只比列值，「改了 3 行」与「删了旧行插了新行」分不开，
--      所以正式脚本必须带 id（见记忆 feedback-prove-upsert-by-digest-and-narrowed-view）。
--   B) 把 WHERE 里的 `AND BINARY IFNULL(m.update_by_name,'') = ''` 去掉后，
--      先手动 `UPDATE md_equipment SET update_by_name='张三' WHERE id=102195224448599672;`
--      再跑脚本 —— 若条件有效，该行必须仍是「张三」；实测保留（见 00_README 第八轮）。
