-- 20261213_q119_pm_file_scan_perm.sql
-- Q119 / BORY-12-0335 PLM 项目文件扫描回写与授权撤销审计整改（权限种子 + 审计列）。
-- 执行库：aerps（主库 mysql 容器，127.0.0.1:3306）。
-- 备份：执行前备份 sys_menu 与 pm_file_permission（沿用 backups/ 目录惯例，如
--       mysqldump aerps sys_menu | gzip > backups/20261213_q119_sys_menu.sql.gz；
--       mysqldump aerps pm_file_permission | gzip > backups/20261213_q119_pm_file_permission.sql.gz）。
-- 原因：1) 扫描回写端点 POST /pm/file/{id}/scan-result 原与上传共用 pm:file:upload，
--          代码已改为独立权限码 pm:file:scan（仅扫描器专用账号/内部服务角色持有），
--          需登记该按钮权限并把 pm:file:scan 从普通业务角色剥离、只授扫描专用角色；
--       2) revokePermission 需"撤销留审计"，pm_file_permission 增加 revoked_by/revoked_at
--          撤销人回填列（撤销为逻辑删除 is_deleted=2，行保留）；
--       3) pm_file_access_log 新增动作码 SCAN（扫描回写审计），字典存在时补种子。
-- 幂等：加列按 information_schema 守卫（MySQL 不支持 ADD COLUMN IF NOT EXISTS，
--       沿用 20261212_purchase_snapshot_backfill 的 PREPARE 惯例）；菜单/字典插入均 NOT EXISTS 守卫，可安全重放。
-- 前置：pm_file_permission / sys_menu 已存在（2026-12 实测 pm_file_* 表存在且 0 行）。
-- 回滚：ALTER TABLE pm_file_permission DROP COLUMN revoked_by, DROP COLUMN revoked_at;
--       DELETE FROM sys_menu WHERE perms = 'pm:file:scan';
--       DELETE FROM sys_dict_data WHERE dict_type = 'erp_pm_file_access_action' AND dict_value = 'SCAN';
-- 执行后必须（授权侧，不在本脚本做）：审计 sys_role_menu 中持有 pm:file:upload 的角色，
--       确保无人顺带持有 pm:file:scan；仅给扫描器内部账号所属角色挂 pm:file:scan。

-- 1) pm_file_permission 撤销审计列
SET @add_col := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
                      WHERE table_schema = DATABASE() AND table_name = 'pm_file_permission'
                        AND column_name = 'revoked_by'),
              'SELECT ''pm_file_permission.revoked_by 已存在，跳过加列'' AS skip_add_column',
              'ALTER TABLE `pm_file_permission` ADD COLUMN `revoked_by` bigint DEFAULT NULL COMMENT ''撤销人（撤销时服务端回填，配合逻辑删除留审计）'' AFTER `expires_at`')
);
PREPARE st FROM @add_col; EXECUTE st; DEALLOCATE PREPARE st;

SET @add_col := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
                      WHERE table_schema = DATABASE() AND table_name = 'pm_file_permission'
                        AND column_name = 'revoked_at'),
              'SELECT ''pm_file_permission.revoked_at 已存在，跳过加列'' AS skip_add_column',
              'ALTER TABLE `pm_file_permission` ADD COLUMN `revoked_at` datetime DEFAULT NULL COMMENT ''撤销时间（撤销时服务端回填）'' AFTER `revoked_by`')
);
PREPARE st FROM @add_col; EXECUTE st; DEALLOCATE PREPARE st;

-- 2) 扫描回写独立按钮权限 pm:file:scan
--    父节点以 perms='pm:file:upload' 同域的目录/菜单类（menu_type='C'）菜单定位，
--    优先挂 'pm:file:list'（文件列表页）；若 aerps 实测父菜单 perms 不同，0 行插入并按注释改锚点重放。
INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '安全扫描回写', m.`menu_id`, 9, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:file:scan', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'pm:file:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'pm:file:scan')
LIMIT 1;

-- 3) 访问动作字典补 SCAN（仅当字典类型已存在）
INSERT INTO sys_dict_data(dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT (SELECT IFNULL(MAX(d.dict_sort), 0) + 1 FROM sys_dict_data d WHERE d.dict_type = 'erp_pm_file_access_action'),
       '扫描回写', 'SCAN', 'erp_pm_file_access_action', 'warning', 'N', '0', 'admin', sysdate(), '扫描结果回写动作（Q119）'
FROM dual
WHERE EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_pm_file_access_action')
  AND NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_pm_file_access_action' AND dict_value = 'SCAN');

-- 只读后置校验
SELECT menu_id, menu_name, parent_id, perms FROM sys_menu WHERE perms = 'pm:file:scan';
SELECT column_name, column_type, is_nullable FROM information_schema.columns
 WHERE table_schema = DATABASE() AND table_name = 'pm_file_permission' AND column_name IN ('revoked_by','revoked_at');
SELECT dict_value, dict_label FROM sys_dict_data WHERE dict_type = 'erp_pm_file_access_action';
-- 权限交叉检查：列出同时持 pm:file:upload 与 pm:file:scan 的角色（应为空，扫描专用角色除外时人工确认）
SELECT rm.role_id, GROUP_CONCAT(m.perms) AS perms
FROM sys_role_menu rm
JOIN sys_menu m ON m.menu_id = rm.menu_id AND m.perms IN ('pm:file:upload','pm:file:scan')
GROUP BY rm.role_id
HAVING COUNT(DISTINCT m.perms) = 2;
