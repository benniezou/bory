-- 设备管理 V1.1 · 05 给 md_equipment 补一列来源资产编号（用户 2026-12-09「md_equipment增加一列设备编号」）
--
-- 落档解释：`equipment_code` 已经是设备编号（新建档 = EQUIPMENT 规则出的 EQP-yyyyMM-00001），
--   缺的是**资产编号**那一列 —— 裁定③ 改口后，新建档设备的 `equipment_code` 不再等于资产编号，
--   台账按资产编号就搜不到了（见 00_README 已知遗留 #7）。所以本脚本加的是只读冗余列
--   `asset_code`，取值 `asset_info.asset_code`，不新建第二套编号体系。
--
-- 为什么不上唯一键（实测 aerps 逐名核对）：1041 行的 asset_code 去重后 **1040 个值**，
--   差的那 1 个是 `B010102-202612-0604` 出现两次 —— 两条都挂 **同一个 asset_id=2128902999439921153**，
--   其中 `id=102195224448599670` 是 `is_deleted=1` 的历史行、`id=2130478021147455489` 有效。
--   也就是说：重复只发生在「已删除行 vs 有效行」之间，正是生成列唯一键
--   `uk_equipment_asset_active(active_asset_id)` 刻意放过的形状（删除行的 active_asset_id 是 NULL）。
--   直接 `UNIQUE(asset_code)` 会让 02 的迁移在这一点上撞 1062 中止，而它并没有多带来任何约束
--   —— 有效行之间的唯一性已经由那条生成列键守着。所以这里只给普通索引，服务前缀检索。
--
-- 三条硬约定（与 02 同）：保留旧 ID / 不改写既有值 / 可重放。
--   加列与加索引都按 information_schema 守卫，重放是空操作；补录只填 `asset_code IS NULL` 的行。
--   补录语句显式把 update_time 赋回原值：这是机器搬运不是人工编辑，否则 1041 行的
--   「最后修改时间」会被 `ON UPDATE CURRENT_TIMESTAMP(3)` 刷成执行时刻，与 02 保留审计字段的口径冲突。

-- 1) 加列
SET @add_col := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
                      WHERE table_schema = DATABASE() AND table_name = 'md_equipment'
                        AND column_name = 'asset_code'),
              'SELECT ''asset_code 列已存在，跳过加列'' AS skip_add_column',
              'ALTER TABLE md_equipment ADD COLUMN asset_code VARCHAR(64) NULL COMMENT ''来源固定资产编号快照（只读冗余，供台账按资产编号检索；新建档的设备编号是 EQP- 口径，与它不同）'' AFTER asset_id')
);
PREPARE st FROM @add_col; EXECUTE st; DEALLOCATE PREPARE st;

-- 2) 加索引（普通索引，不唯一）
SET @add_idx := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.statistics
                      WHERE table_schema = DATABASE() AND table_name = 'md_equipment'
                        AND index_name = 'idx_equipment_asset_code'),
              'SELECT ''idx_equipment_asset_code 已存在，跳过加索引'' AS skip_add_index',
              'ALTER TABLE md_equipment ADD KEY idx_equipment_asset_code (asset_code)')
);
PREPARE st FROM @add_idx; EXECUTE st; DEALLOCATE PREPARE st;

-- 3) 补录：只填 NULL，绝不覆盖已有值；来源资产已删除的行留 NULL（现网实测 0 行）
UPDATE md_equipment m
    JOIN asset_info a ON a.id = m.asset_id
   SET m.asset_code = a.asset_code,
       m.update_time = m.update_time
 WHERE m.asset_code IS NULL;

-- 4) 落库后自证：三行读数，缺一行或数字不符就别往下走
SELECT CONCAT('rows=', COUNT(*),
              ' asset_code非空=', SUM(asset_code IS NOT NULL),
              ' 与设备编号不同的行=', SUM(BINARY asset_code <> BINARY equipment_code)) AS `05 终态`
FROM md_equipment;

-- 只比「04 未碰过」的行：现网有 186 行的 update_time 是 04 补录类型时刷的，混进来会让这条自证恒红。
SELECT CONCAT('update_time 被 05 刷新的行数（应为 0）=', COUNT(*)) AS `05 审计字段未被刷`
FROM md_equipment m JOIN eam_equipment e ON e.id = m.id
WHERE NOT (m.update_time <=> e.update_time)
  AND m.equipment_type NOT IN ('TRANSPORT','AUXILIARY');
