-- 20261213_q096_mo_lifecycle.sql
-- Q096 / BORY-12-0175：生产工单生命周期补全（暂停/恢复/关闭）字典与按钮权限登记。
-- 执行库：aerps（主库 mysql 容器，127.0.0.1:3306）。
--
-- 备份（执行前必做，沿用 backups/ 目录惯例）：
--   mysqldump --single-transaction aerps sys_dict_data sys_menu \
--     | gzip > backups/20261213_q096_pre_tables.sql.gz
--
-- 原因：审计确认「工单服务/控制器无 pause/resume/close，状态字典 erp_mo_status 6 态
--   无暂停/关闭，已领料/已报工后作废被拦截、改量改期无合法路径」（phase8/out/
--   ISSUE-8.5-01_production_issues.md 8.5-17）。代码侧已补 PAUSED/CLOSED 状态与
--   pause/resume/close 三个端点（关闭前校验未完结报工/质量冻结/在途采购建议），
--   本脚本只补字典两行与三个按钮权限；不写 sys_role_menu（默认不授予，admin 通配可用）。
--   已下达改量/改期走受控变更单属 Q086（与 BORY-12-0163 联合设计）另单落地，本脚本不含。
--
-- 幂等：字典 INSERT 按 (dict_type, dict_value) NOT EXISTS 守卫；
--   菜单 INSERT 按 perms NOT EXISTS 守卫，重复执行为 0 行空操作。
-- 回滚：
--   DELETE FROM aerps.sys_dict_data
--     WHERE dict_type = 'erp_mo_status' AND dict_value IN ('PAUSED','CLOSED');
--   DELETE FROM aerps.sys_menu
--     WHERE perms IN ('production:order:pause','production:order:resume','production:order:close');
--   （回滚代码分支需同步移除新端点，避免按钮残留指向 404 接口。）
-- 执行后：按既有纪律用 deploy/scripts/register-migration.sh 登记 sys_schema_migration 账本。

SET NAMES utf8mb4;

-- ============================================================
-- 1) 工单状态字典补两行：PAUSED（sort 7）/ CLOSED（sort 8）
--    不动既有 6 行；dict_code 为自增列不显式给值
-- ============================================================
INSERT INTO sys_dict_data
    (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT t.dict_sort, t.dict_label, t.dict_value, t.dict_type, t.list_class, t.is_default, t.status,
       t.create_by, NOW(), t.remark
FROM (
    SELECT 7 AS dict_sort, '已暂停' AS dict_label, 'PAUSED' AS dict_value, 'erp_mo_status' AS dict_type,
           'warning' AS list_class, 'N' AS is_default, '0' AS status, 'admin' AS create_by,
           'Q096 工单暂停：保留预占与齐套状态，恢复时按实况回到 RELEASED/IN_PROGRESS/PARTIAL_COMPLETED' AS remark
    UNION ALL
    SELECT 8, '已关闭', 'CLOSED', 'erp_mo_status', 'info', 'N', '0', 'admin',
           'Q096 工单关闭（终态）：关闭前校验未完结报工/质量冻结/在途采购建议，通过后释放残留预占'
) t
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data d
                   WHERE d.dict_type = t.dict_type AND d.dict_value = t.dict_value);

-- ============================================================
-- 2) 按钮权限登记（父节点以 perms='production:order:list' 的菜单定位；NOT EXISTS 幂等）
-- ============================================================
INSERT INTO `sys_menu`
    (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,
     `menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '工单暂停', m.`menu_id`, 11, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'production:order:pause', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'production:order:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'production:order:pause')
LIMIT 1;

INSERT INTO `sys_menu`
    (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,
     `menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '工单恢复', m.`menu_id`, 12, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'production:order:resume', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'production:order:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'production:order:resume')
LIMIT 1;

INSERT INTO `sys_menu`
    (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,
     `menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '工单关闭', m.`menu_id`, 13, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'production:order:close', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'production:order:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'production:order:close')
LIMIT 1;

-- ============================================================
-- 3) 落库后自证（只读）
-- ============================================================
-- [V1] 应返回 8 行（原 6 + PAUSED/CLOSED），且 PAUSED=7、CLOSED=8
-- SELECT dict_sort, dict_label, dict_value FROM sys_dict_data
--  WHERE dict_type = 'erp_mo_status' ORDER BY dict_sort;
-- [V2] 应返回 13 行（原 10 + pause/resume/close），且三个新按钮挂在同一下发父菜单下
-- SELECT menu_id, menu_name, parent_id, menu_type, order_num, perms FROM sys_menu
--  WHERE perms LIKE 'production:order:%' ORDER BY menu_id;
-- [V3] 父菜单缺失时为 0 行（脚本 0 行插入静默跳过，需先补齐 production:order:list 菜单）：
-- SELECT menu_id FROM sys_menu WHERE perms = 'production:order:list' AND menu_type = 'C';
