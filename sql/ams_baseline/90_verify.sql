-- ============================================================================
-- 资产域基线自检（只读，不修改任何数据）
-- 用法：应用 01~05 之后，在目标库内执行
--   docker exec -i -e MYSQL_PWD=<pwd> mysql mysql -uroot aerps < sql/ams_baseline/90_verify.sql
-- 结论列语义：
--   PASS   与开发库 aerps 快照一致
--   FAIL   不一致，需排查
--   NOTE   不是断言，是把已知遗留状态如实显示出来，供人工判断
-- 期望值全部来自 2026-12-09 的开发库实测，见 00_README.md 的来源说明。
-- ============================================================================

SELECT t.检查项, t.期望, t.实际, IF(t.期望 = t.实际, 'PASS', 'FAIL') AS 结论
FROM (
    SELECT '01 资产域表数量(不含 IT 扩展)' AS 检查项, 45 AS 期望, CAST(COUNT(*) AS SIGNED) AS 实际
      FROM information_schema.tables
     WHERE table_schema = DATABASE()
       AND (table_name LIKE 'asset\_%' OR table_name LIKE 'eam\_%' OR table_name LIKE 'mold\_%')
       AND table_name NOT LIKE 'asset\_it\_%'
       AND table_name <> 'asset_place_bak_20261203'
    UNION ALL
    SELECT '02 页面+按钮行数(perms/component 直接命中)', 109, COUNT(*)
      FROM sys_menu
     WHERE perms LIKE 'asset:%' OR perms LIKE 'eam:%' OR perms LIKE 'tooling:%'
        OR component LIKE 'asset/%' OR component LIKE 'eam/%' OR component LIKE 'tooling/%'
    UNION ALL
    SELECT '02 四个根目录齐备(asset/md/tooling/eam)', 4, COUNT(*)
      FROM sys_menu
     WHERE parent_id = 0 AND path IN ('asset', 'md', 'tooling', 'eam')
    UNION ALL
    SELECT '02 页面数=18 且按钮数=91', 2, COUNT(*)
      FROM (SELECT menu_type FROM sys_menu
             WHERE perms LIKE 'asset:%' OR perms LIKE 'eam:%' OR perms LIKE 'tooling:%'
                OR component LIKE 'asset/%' OR component LIKE 'eam/%' OR component LIKE 'tooling/%'
             GROUP BY menu_type
            HAVING COUNT(*) = CASE menu_type WHEN 'C' THEN 18 WHEN 'F' THEN 91 END) x
    UNION ALL
    SELECT '02 菜单去重权限串', 109, COUNT(DISTINCT perms)
      FROM sys_menu
     WHERE (perms LIKE 'asset:%' OR perms LIKE 'eam:%' OR perms LIKE 'tooling:%'
            OR component LIKE 'asset/%' OR component LIKE 'eam/%' OR component LIKE 'tooling/%')
       AND perms IS NOT NULL AND perms <> ''
    UNION ALL
    SELECT '03 字典类型数', 37, COUNT(*)
      FROM sys_dict_type
     WHERE dict_type LIKE 'erp\_asset\_%' OR dict_type LIKE 'erp\_eam\_%'
        OR dict_type LIKE 'erp\_mold\_%' OR dict_type LIKE 'erp\_os\_mold\_%'
        OR dict_type LIKE 'eqp\_%'
    UNION ALL
    SELECT '03 字典数据条数', 126, COUNT(*)
      FROM sys_dict_data
     WHERE dict_type LIKE 'erp\_asset\_%' OR dict_type LIKE 'erp\_eam\_%'
        OR dict_type LIKE 'erp\_mold\_%' OR dict_type LIKE 'erp\_os\_mold\_%'
        OR dict_type LIKE 'eqp\_%'
    UNION ALL
    SELECT '04 资产域定时任务数', 3, COUNT(*)
      FROM sys_job
     WHERE invoke_target LIKE 'assetDepreciation%' OR invoke_target LIKE 'moldLifeWarning%'
    UNION ALL
    SELECT '04 折旧任务全部处于启用(104/105/107)', 0, COUNT(*)
      FROM sys_job
     WHERE (invoke_target LIKE 'assetDepreciation%' OR invoke_target LIKE 'moldLifeWarning%')
       AND status <> '0'
    UNION ALL
    SELECT '04 看门狗阈值配置行', 1, COUNT(*)
      FROM sys_config WHERE config_key = 'asset.depreciation.staleMinutes'
    UNION ALL
    SELECT '04 看门狗阈值取值(=代码回落 30)', 30, CAST(MAX(config_value) AS SIGNED)
      FROM sys_config WHERE config_key = 'asset.depreciation.staleMinutes'
    UNION ALL
    SELECT '05 现行编号规则 sys_code_rule', 13, COUNT(*)
      FROM sys_code_rule
     WHERE rule_code LIKE 'ASSET\_%' OR rule_code LIKE 'MOLD\_%' OR rule_code LIKE 'EAM\_%'
        OR rule_code = 'EQUIPMENT'
    UNION ALL
    SELECT '05 备用编号规则 sys_number_rule', 16, COUNT(*)
      FROM sys_number_rule
     WHERE del_flag = '0'
       AND (rule_code LIKE 'ASSET\_%' OR rule_code LIKE 'MOLD\_%' OR rule_code LIKE 'EAM\_%'
            OR rule_code = 'EQUIPMENT')
    UNION ALL
    SELECT '05 备用规则分段 sys_number_rule_segment', 76, COUNT(*)
      FROM sys_number_rule_segment s
      JOIN sys_number_rule r ON r.id = s.rule_id
     WHERE r.rule_code LIKE 'ASSET\_%' OR r.rule_code LIKE 'MOLD\_%' OR r.rule_code LIKE 'EAM\_%'
        OR r.rule_code = 'EQUIPMENT'
    UNION ALL
    SELECT '管制卡字段 asset_info 新增列', 8, COUNT(*)
      FROM information_schema.columns
     WHERE table_schema = DATABASE() AND table_name = 'asset_info'
       AND column_name IN ('alias_name','nameplate_no','tax_type','agent','responsible_person',
                           'mgmt_category','category_code','introduce_status')
) t;

-- ---------------------------------------------------------------------------
-- 以下为 NOTE 段：如实呈现，不做通过与否判定
-- ---------------------------------------------------------------------------

-- N1 代码要求但无菜单载体的权限 = 33（camera/computer/computerRepair/equipment/it/server/surveillance）
--    复现方式见 00_README.md「权限覆盖缺口」；库里无法自行算出，故此处只列已入库的可查部分。
SELECT 'N1 asset:it:* 菜单载体数(期望 0)' AS 检查项, COUNT(*) AS 实际, 'NOTE' AS 结论
  FROM sys_menu WHERE perms LIKE 'asset:it:%';

-- N2 排序规则三分：01~05 建的 45 张表为 23 unicode_ci / 20 0900_ai_ci / 2 general_ci
--    （general_ci 只有 asset_category 与 asset_category_depreciation）。sql/asset/08 的
--    4 张 IT 扩展表都是 unicode_ci，重放后本查询会显示 27/20/2。新建库会继承该分裂，
--    asset_info.category_code 与 asset_category.category_code 直接 JOIN 报 ERROR 1267。
SELECT CONCAT('N2 表默认排序规则 ', table_collation) AS 检查项, COUNT(*) AS 实际, 'NOTE' AS 结论
  FROM information_schema.tables
 WHERE table_schema = DATABASE()
   AND (table_name LIKE 'asset\_%' OR table_name LIKE 'eam\_%' OR table_name LIKE 'mold\_%')
   AND table_name <> 'asset_place_bak_20261203'
 GROUP BY table_collation;

-- N3 IT 档案扩展层：本目录 01~05 不含它，需另跑 sql/asset/08_asset_it_extension.sql。
--    开发库已重放 08，故此处实测为 4；只跑 01~05 的新库为 0（此时删除资产、
--    详情页「IT 扩展」页签会因 ERROR 1146 失败，见 01 的头注 3）。
SELECT 'N3 asset_it_* 实存表数(01~05=0 / 追加08=4)' AS 检查项, c.cnt AS 实际,
       IF(c.cnt IN (0, 4), 'NOTE', 'FAIL') AS 结论
  FROM (SELECT COUNT(*) cnt FROM information_schema.tables
         WHERE table_schema = DATABASE()
           AND table_name IN ('asset_it_computer','asset_it_portable','asset_it_server','asset_it_info_device')) c;

-- N4 Java 零引用的三张模具工单表
SELECT 'N4 mold_*_order/plan 表是否存在(期望 1/1/1)' AS 检查项,
       GROUP_CONCAT(table_name ORDER BY table_name) AS 实际, 'NOTE' AS 结论
  FROM information_schema.tables
 WHERE table_schema = DATABASE()
   AND table_name IN ('mold_maintenance_order','mold_maintenance_plan','mold_repair_order');

-- N5 任务的启用状态与 cron（三条 2026-12-09 起均为 status=0 启用）
SELECT CONCAT('N5 ', invoke_target, ' status=', status) AS 检查项, cron_expression AS 实际, 'NOTE' AS 结论
  FROM sys_job
 WHERE invoke_target LIKE 'assetDepreciation%' OR invoke_target LIKE 'moldLifeWarning%'
 ORDER BY invoke_target;

-- N6 QRTZ_TRIGGERS 是否随库存在。本仓库 ScheduleConfig 整类被注释掉，跑的是内存 JobStore，
--    基线 01~05 不建 QRTZ_*（这里应为 0），开发库因历史导入有表但 0 行。
--    真正要记的是：**启用/暂停任务必须重启应用或走 /monitor/job/changeStatus，改库不生效**。
SELECT 'N6 QRTZ_TRIGGERS 表存在(基线库=0, 开发库=1)' AS 检查项, COUNT(*) AS 实际, 'NOTE' AS 结论
  FROM information_schema.tables
 WHERE table_schema = DATABASE() AND table_name = 'QRTZ_TRIGGERS';
