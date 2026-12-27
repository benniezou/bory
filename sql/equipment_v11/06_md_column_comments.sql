-- 设备管理 V1.1 · 06 补 03 漏改的 7 条「父指针」列注释
--
-- 范围：只改 `aerps` 里 7 个列的 COMMENT。**不动类型、不动可空性、不动默认值、不动任何数据。**
--
-- 为什么会有这一版：第六轮把「旧表名还可能藏在哪」扫到实例级（`information_schema` 的
--   视图 / 例程 / 触发器 / 表注释 / 列注释 五条通道），`aerps` 里剩下的唯一旧名引用就是这 7 条注释。
--   `03` 当时只重解释了 5 条「设备ID」注释（`md_equipment_*` 指向 `md_equipment.id` 的那几条），
--   漏掉了指向**被改名的父表**的注释，改名后它们指向的表已经不存在，属于会误导后来人的悬空文本。
--
-- 明确不算本次残留的两类（写在这里，免得下一轮重复排查）：
--   1. `borys` 库里 6 条同形注释（`asset_camera_snapshot.inspection_record_id` 等）——
--      `borys` 有**自己的** `asset_inspection_record` / `asset_inspection_record_detail` /
--      `asset_inspection_template` / `asset_inspection_template_item` /
--      `asset_equipment_inspection_binding` / `asset_camera_snapshot`（现查存在、各 0 行），
--      注释指向的是它自己库里的同名表，语义正确，**不动**。
--   2. 跨库对象引用：现查实例上视图 101 个，其中 **100 个属于 MySQL 自带的 `sys` 库**、
--      用户视图只有 `borys` 一个（定义里不含这 10 个名字）；例程 49 个**全部属于 `sys`**；
--      事件 0 个；触发器 8 个（全在 site/customer/inv 的 append-only 表上，对照谓词命中 6 条、
--      旧名命中 0 条）⇒ **没有任何视图 / 存储过程 / 事件 / 触发器引用被改名的 10 张表**。
--
-- 执行方式（本脚本按既有约定不写 USE，必须把库名给到命令行）：
--   docker exec -i -e MYSQL_PWD="$P" mysql mysql -uroot aerps -t < 06_md_column_comments.sql
--   漏给库名会在第一条 ALTER 就 ERROR 1046 No database selected 退出、库不会被改动（实测过）。
-- 安全性论证（不是「注释而已」就跳过）：`MODIFY COLUMN` 会按书写内容**整列重定义**，
--   漏写 `NOT NULL` 就会把列悄悄变成可空。这 7 列现查全部是裸 `bigint`、`EXTRA` 空、无默认值、
--   无字符集/排序规则（见 00_README 第六轮的元数据实表），所以下面每条都按实取的可空性写全。
--   执行前后各取一次「列形状指纹」`SUM(CRC32(CONCAT_WS('#', COLUMN_TYPE, IS_NULLABLE,
--   IFNULL(COLUMN_DEFAULT,'~N'), EXTRA, IFNULL(COLLATION_NAME,'-'), ORDINAL_POSITION)))`，
--   指纹必须逐列相同；这把尺子的鉴别力用「故意漏掉 `NOT NULL`」的变异验证过（见 00_README 第六轮）。

SET NAMES utf8mb4;

-- ---------------------------------------------------------------------------
-- 改前：列形状指纹 + 注释原文（跑完 06 后用同一条查询对撞，指纹必须不变）
-- ---------------------------------------------------------------------------
SELECT COUNT(*) AS `参与指纹的列数`,
       SUM(CRC32(CONCAT_WS('#', COLUMN_TYPE, IS_NULLABLE, IFNULL(COLUMN_DEFAULT,'~N'),
                           EXTRA, IFNULL(COLLATION_NAME,'-'), ORDINAL_POSITION))) AS `列形状指纹`,
       SUM(CRC32(CONCAT_WS('#', COLUMN_NAME, COLUMN_COMMENT))) AS `注释指纹`
  FROM information_schema.COLUMNS
 WHERE TABLE_SCHEMA = 'aerps'
   AND (TABLE_NAME, COLUMN_NAME) IN (
        ('asset_camera_snapshot','inspection_record_id'),
        ('asset_inspection_record_detail','record_id'),
        ('asset_inspection_template_item','item_id'),
        ('asset_inspection_template_item','template_id'),
        ('md_equipment_inspection','template_id'),
        ('md_equipment_inspection_binding','template_id'),
        ('md_equipment_repair_part','repair_id'));

-- ---------------------------------------------------------------------------
-- 7 条改名后悬空的父指针注释。措辞一字不动，只替换括号里的表名。
-- ---------------------------------------------------------------------------
-- 摄像头快照 → 点检记录（父表已改名）
ALTER TABLE asset_camera_snapshot
    MODIFY COLUMN inspection_record_id bigint NULL COMMENT '关联点检记录ID(md_equipment_inspection.id)';

-- 点检记录明细（本表未在 03 的改名清单内，见已知遗留 #12）→ 父表已改名
ALTER TABLE asset_inspection_record_detail
    MODIFY COLUMN record_id bigint NOT NULL COMMENT '点检记录主表ID(md_equipment_inspection.id)';

-- 点检模板明细（同上，未改名）→ 两个父表都已改名
ALTER TABLE asset_inspection_template_item
    MODIFY COLUMN item_id bigint NOT NULL COMMENT '点检项目ID(md_equipment_inspection_item.id)';
ALTER TABLE asset_inspection_template_item
    MODIFY COLUMN template_id bigint NOT NULL COMMENT '点检模板ID(md_equipment_inspection_template.id)';

-- 已改名表自己身上的注释
ALTER TABLE md_equipment_inspection
    MODIFY COLUMN template_id bigint NOT NULL COMMENT '使用的点检模板ID(md_equipment_inspection_template.id)';
ALTER TABLE md_equipment_inspection_binding
    MODIFY COLUMN template_id bigint NOT NULL COMMENT '点检模板ID(md_equipment_inspection_template.id)';
ALTER TABLE md_equipment_repair_part
    MODIFY COLUMN repair_id bigint NOT NULL COMMENT '维修工单ID（md_equipment_repair.id）';

-- ---------------------------------------------------------------------------
-- 改后校验（三条都必须成立）
--   ① 列形状指纹与改前**逐位相同**（漏写 NOT NULL 会立刻让它变）
--   ② aerps 里注释含 10 个旧表名的列 = **0**
--   ③ 新注释里出现的每个 `<表名>.id` 都指向真实存在的表（防替换造出不存在的表名）
-- ---------------------------------------------------------------------------
SELECT COUNT(*) AS `参与指纹的列数`,
       SUM(CRC32(CONCAT_WS('#', COLUMN_TYPE, IS_NULLABLE, IFNULL(COLUMN_DEFAULT,'~N'),
                           EXTRA, IFNULL(COLLATION_NAME,'-'), ORDINAL_POSITION))) AS `列形状指纹`,
       SUM(CRC32(CONCAT_WS('#', COLUMN_NAME, COLUMN_COMMENT))) AS `注释指纹`
  FROM information_schema.COLUMNS
 WHERE TABLE_SCHEMA = 'aerps'
   AND (TABLE_NAME, COLUMN_NAME) IN (
        ('asset_camera_snapshot','inspection_record_id'),
        ('asset_inspection_record_detail','record_id'),
        ('asset_inspection_template_item','item_id'),
        ('asset_inspection_template_item','template_id'),
        ('md_equipment_inspection','template_id'),
        ('md_equipment_inspection_binding','template_id'),
        ('md_equipment_repair_part','repair_id'));

SELECT CONCAT('② aerps 注释里残留旧表名的列数=', COUNT(*), '（期望 0）') AS `断言`
  FROM information_schema.COLUMNS
 WHERE TABLE_SCHEMA='aerps'
   AND CAST(COLUMN_COMMENT AS BINARY) REGEXP CAST('asset_repair_record|asset_repair_part|asset_inspection_record|asset_inspection_template|asset_inspection_item|asset_equipment_inspection_binding|eam_maintenance_task|eam_calibration_record|qm_patrol_rule|qm_patrol_schedule' AS BINARY);

-- ③ 把新注释里所有形如 `xxx_yyy.id` 的表名抠出来，逐个回 information_schema 验存在性。
--    期望：列出的 4 个目标表都存在（missing = 0）。
SELECT CONCAT('③ 注释指向的不存在表数=',
       (SELECT COUNT(*) FROM (
          SELECT DISTINCT REGEXP_SUBSTR(COLUMN_COMMENT, '[a-z][a-z0-9_]+\\.id') AS ref
            FROM information_schema.COLUMNS
           WHERE TABLE_SCHEMA='aerps'
             AND COLUMN_COMMENT REGEXP 'md_equipment_[a-z_]+\\.id'
       ) r WHERE REPLACE(r.ref,'.id','') NOT IN (
          SELECT table_name FROM information_schema.tables WHERE table_schema='aerps'))) AS `断言`;

SELECT CONCAT(TABLE_SCHEMA,'.',TABLE_NAME,'.',COLUMN_NAME,'  =>  ',COLUMN_COMMENT) AS `改后注释`
  FROM information_schema.COLUMNS
 WHERE TABLE_SCHEMA = 'aerps'
   AND (TABLE_NAME, COLUMN_NAME) IN (
        ('asset_camera_snapshot','inspection_record_id'),
        ('asset_inspection_record_detail','record_id'),
        ('asset_inspection_template_item','item_id'),
        ('asset_inspection_template_item','template_id'),
        ('md_equipment_inspection','template_id'),
        ('md_equipment_inspection_binding','template_id'),
        ('md_equipment_repair_part','repair_id'))
 ORDER BY 1;
