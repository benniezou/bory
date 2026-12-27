-- 设备管理 V1.1 · 07 台账读取侧切换所需的 4 列补齐 + 状态注释对齐
--
-- 这批只做两件事，**不动任何数据、不动任何既有列的形状**：
--   1. 给 md_equipment 追加 4 个可空列（workshop / line_name / responsible_person / update_by_name）。
--      前三列是设备台账页现有的**运营录入文本字段**（修改弹窗可编辑、列表有列、统计按车间分组）；
--      md_equipment 只有对应的 ID 列（workshop_id / production_line_id / responsible_user_id），
--      而**现网 aerps 库里没有任何车间/产线/工作中心/位置主数据表**（实测
--      information_schema 按 %workshop%/%production_line%/%workcenter%/%location% 名列不出业务表），
--      所以 ID 列没有可指向的对象。现网填充率也是 0（eam_equipment 与 md_equipment 两侧
--      workshop/line_name/responsible_* 全 0 行有值），既不迁移也不换算，先按原形状承载。
--      第四列 update_by_name 是**同族约定**：md_equipment 是设备家族里唯一没有它的表
--      （md_equipment_repair / _maintenance_task / _calibration_record / _inspection* 都有），
--      而台账详情抽屉展示「更新人」、报废联动监听器写的是姓名快照，不是登录名。
--      ⚠ 这四列是**过渡列**：主数据表建好、台账改成 ID 选择器后应随之下线，见 00_README 已知遗留 #14。
--      反过来说，eam_equipment 里那 4 个「资产来源快照列」（category_id / category_name / unit /
--      asset_value）**不加**——它们能由 md_equipment.asset_id JOIN asset_info 现算，
--      现网覆盖率 1040/1040，加列等于把资产侧改名变成两处要同步的副本。
--   2. 把 equipment_status 的列注释改成**现网实际在用的词表**（字典 erp_eam_equipment_status）。
--      01 建表按文档写了 IDLE/RUNNING/STOPPED/MAINTENANCE/REPAIR/SCRAPPED，但字典、Java 常量、
--      前端兜底表、统计 SQL 用的是 RUNNING/STANDBY/REPAIRING/MAINTENANCE/SCRAPPED；
--      现网 1041/1041 行两侧都是 RUNNING，两套词目前还没有实际分叉。
--      本批取「不改代码行为」的一侧（注释跟随现实），文档口径要不要反过来是裁定项 #13。
--      **DEFAULT 'IDLE' 不改**：MP 写入总带值，只有裸 SQL 插入会命中默认值，等 #13 定了再一起收。
--
-- MODIFY COLUMN 是整列重定义，必须逐字带上 NOT NULL 与 DEFAULT，否则静默变成可空（见 06 的变异取证）。
--
-- 幂等：ADD COLUMN 无 IF NOT EXISTS，重复执行报 1060 Duplicate column name 即停，不会改写既有列。
-- 执行方式（按既有约定不写 USE，库名给到命令行；漏库名会先 ERROR 1046 退出、库不被改动）：
--   docker exec -i -e MYSQL_PWD="$P" mysql mysql -uroot aerps -t < 07_md_equipment_ledger_bridge.sql

SET NAMES utf8mb4;

-- 尺子用「不含注释的形状指纹 + 位置<=33」：注释是本批唯一有意改动的元数据，
-- 把它排除后，前后两次取值必须逐值相同。对照实验（临时库按 01 原样建表 → 跑本脚本 → 比指纹）
-- 见 00_README 第七轮，两侧均为 67583180504 / 33 列。
SELECT '== 执行前：原始 33 列形状指纹（不含注释） ==' AS `seg`;
SELECT SUM(CRC32(CONCAT_WS('#', COLUMN_NAME, COLUMN_TYPE, IS_NULLABLE,
             IFNULL(COLUMN_DEFAULT, '~N'), EXTRA, ORDINAL_POSITION,
             IFNULL(COLLATION_NAME, '-')))) AS `形状指纹_无注释`,
       COUNT(*) AS `列数_应为33`
  FROM information_schema.COLUMNS
 WHERE TABLE_SCHEMA = 'aerps' AND TABLE_NAME = 'md_equipment' AND ORDINAL_POSITION <= 33;

SELECT '== 执行前：数据指纹（与 06 之后应逐值相同） ==' AS `seg`;
SELECT COUNT(*) AS `行数_应为1041`,
       SUM(CRC32(CONCAT_WS('#', id, company_id, equipment_code, equipment_name,
             equipment_type, IFNULL(equipment_category, '~'), equipment_status, management_source,
             IFNULL(CAST(asset_id AS CHAR), '~'), IFNULL(asset_code, '~'),
             IFNULL(serial_number, '~'), IFNULL(equipment_model, '~'),
             IFNULL(CAST(commission_date AS CHAR), '~'), is_deleted, version,
             IFNULL(create_by, '~'), IFNULL(update_by, '~'), IFNULL(remark, '~')))) AS `数据指纹`
  FROM md_equipment;

ALTER TABLE md_equipment
    ADD COLUMN workshop varchar(100) NULL COMMENT '所属车间（台账运营录入文本；车间主数据表建成前的过渡列，见 00_README #14）';
ALTER TABLE md_equipment
    ADD COLUMN line_name varchar(100) NULL COMMENT '产线/工位（台账运营录入文本；产线主数据表建成前的过渡列）';
ALTER TABLE md_equipment
    ADD COLUMN responsible_person varchar(64) NULL COMMENT '责任人姓名（台账运营录入文本；设备责任人主数据接入前的过渡列）';
ALTER TABLE md_equipment
    ADD COLUMN update_by_name varchar(64) NULL COMMENT '更新人姓名快照（同族 md_equipment_* 约定，供台账详情展示）';
ALTER TABLE md_equipment
    MODIFY COLUMN equipment_status varchar(32) NOT NULL DEFAULT 'IDLE'
        COMMENT '状态：以字典 erp_eam_equipment_status 为准 RUNNING/STANDBY/REPAIRING/MAINTENANCE/SCRAPPED（文档口径 IDLE/REPAIR/STOPPED 待裁定，见 00_README #13）';

SELECT '== 执行后：原始 33 列形状指纹（必须与执行前逐值相同） ==' AS `seg`;
SELECT SUM(CRC32(CONCAT_WS('#', COLUMN_NAME, COLUMN_TYPE, IS_NULLABLE,
             IFNULL(COLUMN_DEFAULT, '~N'), EXTRA, ORDINAL_POSITION,
             IFNULL(COLLATION_NAME, '-')))) AS `形状指纹_无注释`,
       COUNT(*) AS `列数_应为33`
  FROM information_schema.COLUMNS
 WHERE TABLE_SCHEMA = 'aerps' AND TABLE_NAME = 'md_equipment' AND ORDINAL_POSITION <= 33;

SELECT '== 执行后：新增 4 列的形状 ==' AS `seg`;
SELECT COLUMN_NAME AS `列`, ORDINAL_POSITION AS `位`, COLUMN_TYPE AS `类型`, IS_NULLABLE AS `可空`,
       IFNULL(COLUMN_DEFAULT, '<NULL>') AS `默认`, EXTRA AS `EXTRA`
  FROM information_schema.COLUMNS
 WHERE TABLE_SCHEMA = 'aerps' AND TABLE_NAME = 'md_equipment'
   AND COLUMN_NAME IN ('workshop', 'line_name', 'responsible_person', 'update_by_name')
 ORDER BY ORDINAL_POSITION;

SELECT '== 执行后：equipment_status 只改了注释（类型/可空/默认/位置必须原样） ==' AS `seg`;
SELECT COLUMN_TYPE AS `类型`, IS_NULLABLE AS `可空`, IFNULL(COLUMN_DEFAULT, '<NULL>') AS `默认`,
       EXTRA AS `EXTRA`, ORDINAL_POSITION AS `位`, COLUMN_COMMENT AS `注释`
  FROM information_schema.COLUMNS
 WHERE TABLE_SCHEMA = 'aerps' AND TABLE_NAME = 'md_equipment' AND COLUMN_NAME = 'equipment_status';

SELECT '== 执行后：数据指纹（必须与执行前逐值相同，ADD NULL 列不改数据） ==' AS `seg`;
SELECT COUNT(*) AS `行数_应为1041`,
       SUM(CRC32(CONCAT_WS('#', id, company_id, equipment_code, equipment_name,
             equipment_type, IFNULL(equipment_category, '~'), equipment_status, management_source,
             IFNULL(CAST(asset_id AS CHAR), '~'), IFNULL(asset_code, '~'),
             IFNULL(serial_number, '~'), IFNULL(equipment_model, '~'),
             IFNULL(CAST(commission_date AS CHAR), '~'), is_deleted, version,
             IFNULL(create_by, '~'), IFNULL(update_by, '~'), IFNULL(remark, '~')))) AS `数据指纹`
  FROM md_equipment;

SELECT '== 断言：新列全 NULL（没有被默认值灌进数据） ==' AS `seg`;
SELECT COUNT(*) AS `非空行数_应为0` FROM md_equipment
 WHERE workshop IS NOT NULL OR line_name IS NOT NULL
    OR responsible_person IS NOT NULL OR update_by_name IS NOT NULL;

SELECT '== 断言：切换后台账读取形状可用（JOIN 覆盖率仍是 1040/1040） ==' AS `seg`;
SELECT COUNT(*) AS `md未删`,
       SUM(a.unit IS NOT NULL AND a.unit <> '') AS `可取unit`,
       SUM(a.original_value IS NOT NULL) AS `可取原值`,
       SUM(a.category_name IS NOT NULL AND a.category_name <> '') AS `可取分类名`,
       SUM(a.id IS NOT NULL AND CAST(IFNULL(a.asset_code, '~') AS BINARY) = CAST(IFNULL(m.asset_code, '~') AS BINARY)) AS `资产编号快照一致`
  FROM md_equipment m LEFT JOIN asset_info a ON a.id = m.asset_id WHERE m.is_deleted = 0;
