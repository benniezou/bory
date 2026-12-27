-- ============================================================================
-- 20261221_site_six_domain_codes_and_cleanup.sql
-- 1) 清理业务表中引用已删除旧地点 ID 的数据（可空引用置空并清空同源快照，NOT NULL 引用删除孤儿行）
-- 2) 地点领域编码改为四位代码，六大领域系统根改名并新增公司地点：
--      公司地点 COMP (COMPANY)     TOP-COMP
--      办公地点 OFFC (OFFICE)      TOP-OFFC
--      仓库地点 WHSE (WAREHOUSE)   TOP-WHSE
--      值班地点 DUTY (DUTY)        TOP-DUTY
--      宿舍地点 DORM (DORMITORY)   TOP-DORM
--      生产地点 PROD (PRODUCTION)  TOP-PROD
-- 3) 同步 erp_site_domain 字典（6 项）与域字段注释
--
-- 备份：deploy/backups/20261221_old_site_refs_cleanup.sql.gz
-- 注意：inv_transaction 有不可变触发器，清理前临时移除、清理后原样恢复。
-- ============================================================================
SET NAMES utf8mb4;

-- ---------------------------------------------------------------------------
-- A. 业务表旧地点引用清理 + 地点领域四位编码改造（同一事务）
-- ---------------------------------------------------------------------------
START TRANSACTION;

-- A1. 可空引用列：置空旧地点 ID 及配套快照，保留业务单据
UPDATE eam_maintenance_material SET warehouse_id = NULL
 WHERE warehouse_id IS NOT NULL AND warehouse_id <> 0
   AND warehouse_id NOT IN (SELECT id FROM gad_site WHERE del_flag = '0');

UPDATE gad_admin_inspection_plan SET location_id = NULL
 WHERE location_id IS NOT NULL AND location_id <> 0
   AND location_id NOT IN (SELECT id FROM gad_site WHERE del_flag = '0');

UPDATE gad_admin_inspection_record SET location_id = NULL, location_snapshot = NULL
 WHERE location_id IS NOT NULL AND location_id <> 0
   AND location_id NOT IN (SELECT id FROM gad_site WHERE del_flag = '0');

UPDATE insp_plan_object SET object_location_id = NULL
 WHERE object_location_id IS NOT NULL AND object_location_id <> 0
   AND object_location_id NOT IN (SELECT id FROM gad_site WHERE del_flag = '0');

UPDATE insp_rectification SET object_location_id = NULL, object_location_name_snapshot = NULL
 WHERE object_location_id IS NOT NULL AND object_location_id <> 0
   AND object_location_id NOT IN (SELECT id FROM gad_site WHERE del_flag = '0');

UPDATE insp_task SET object_location_id = NULL
 WHERE object_location_id IS NOT NULL AND object_location_id <> 0
   AND object_location_id NOT IN (SELECT id FROM gad_site WHERE del_flag = '0');

UPDATE mes_trace_material SET warehouse_site_id = NULL
 WHERE warehouse_site_id IS NOT NULL AND warehouse_site_id <> 0
   AND warehouse_site_id NOT IN (SELECT id FROM gad_site WHERE del_flag = '0');

UPDATE mes_trace_output SET warehouse_site_id = NULL
 WHERE warehouse_site_id IS NOT NULL AND warehouse_site_id <> 0
   AND warehouse_site_id NOT IN (SELECT id FROM gad_site WHERE del_flag = '0');

UPDATE production_order SET workshop_site_id = NULL, workshop_site_code = NULL, workshop_site_name = NULL
 WHERE workshop_site_id IS NOT NULL AND workshop_site_id <> 0
   AND workshop_site_id NOT IN (SELECT id FROM gad_site WHERE del_flag = '0');

UPDATE production_order SET target_warehouse_site_id = NULL, target_warehouse_name = NULL
 WHERE target_warehouse_site_id IS NOT NULL AND target_warehouse_site_id <> 0
   AND target_warehouse_site_id NOT IN (SELECT id FROM gad_site WHERE del_flag = '0');

UPDATE production_order SET target_zone_site_id = NULL
 WHERE target_zone_site_id IS NOT NULL AND target_zone_site_id <> 0
   AND target_zone_site_id NOT IN (SELECT id FROM gad_site WHERE del_flag = '0');

UPDATE production_order SET target_location_site_id = NULL, target_location_code = NULL
 WHERE target_location_site_id IS NOT NULL AND target_location_site_id <> 0
   AND target_location_site_id NOT IN (SELECT id FROM gad_site WHERE del_flag = '0');

UPDATE production_order_material SET issue_warehouse_site_id = NULL, issue_warehouse_name = NULL
 WHERE issue_warehouse_site_id IS NOT NULL AND issue_warehouse_site_id <> 0
   AND issue_warehouse_site_id NOT IN (SELECT id FROM gad_site WHERE del_flag = '0');

UPDATE production_work_report SET workstation_site_id = NULL, workstation_site_name = NULL
 WHERE workstation_site_id IS NOT NULL AND workstation_site_id <> 0
   AND workstation_site_id NOT IN (SELECT id FROM gad_site WHERE del_flag = '0');

UPDATE purchase_receipt_item SET warehouse_id = NULL, location_id = NULL
 WHERE (warehouse_id IS NOT NULL AND warehouse_id <> 0
        AND warehouse_id NOT IN (SELECT id FROM gad_site WHERE del_flag = '0'))
    OR (location_id IS NOT NULL AND location_id <> 0
        AND location_id NOT IN (SELECT id FROM gad_site WHERE del_flag = '0'));

-- A2. NOT NULL 引用列：删除引用旧地点的孤儿库存/外协仓记录
--     inv_transaction 因不可变触发器在 B 段单独处理
DELETE FROM inv_reservation
 WHERE warehouse_site_id NOT IN (SELECT id FROM gad_site WHERE del_flag = '0')
    OR zone_site_id NOT IN (SELECT id FROM gad_site WHERE del_flag = '0')
    OR location_site_id NOT IN (SELECT id FROM gad_site WHERE del_flag = '0');

DELETE FROM inv_balance
 WHERE warehouse_site_id NOT IN (SELECT id FROM gad_site WHERE del_flag = '0')
    OR zone_site_id NOT IN (SELECT id FROM gad_site WHERE del_flag = '0')
    OR location_site_id NOT IN (SELECT id FROM gad_site WHERE del_flag = '0');

DELETE FROM inv_issue_item
 WHERE zone_site_id NOT IN (SELECT id FROM gad_site WHERE del_flag = '0')
    OR location_site_id NOT IN (SELECT id FROM gad_site WHERE del_flag = '0');

DELETE FROM inv_issue
 WHERE warehouse_site_id NOT IN (SELECT id FROM gad_site WHERE del_flag = '0');

DELETE FROM inv_receipt_item
 WHERE zone_site_id NOT IN (SELECT id FROM gad_site WHERE del_flag = '0')
    OR location_site_id NOT IN (SELECT id FROM gad_site WHERE del_flag = '0');

DELETE FROM inv_receipt
 WHERE warehouse_site_id NOT IN (SELECT id FROM gad_site WHERE del_flag = '0');

DELETE FROM os_outside_warehouse
 WHERE warehouse_site_id NOT IN (SELECT id FROM gad_site WHERE del_flag = '0');

-- A3. 地点领域编码旧值 -> 四位代码（含非根节点，保留用户新增地点）
UPDATE gad_site SET domain_code = 'OFFC', update_by = 'migration', update_time = sysdate() WHERE domain_code = 'OFFICE';
UPDATE gad_site SET domain_code = 'WHSE', update_by = 'migration', update_time = sysdate() WHERE domain_code = 'WAREHOUSE';
UPDATE gad_site SET domain_code = 'DORM', update_by = 'migration', update_time = sysdate() WHERE domain_code = 'DORMITORY';
UPDATE gad_site SET domain_code = 'PROD', update_by = 'migration', update_time = sysdate() WHERE domain_code = 'PRODUCTION';

-- A4. 五个既有系统根改名、改编码、重排；并新增公司地点系统根
UPDATE gad_site SET site_code = 'TOP-OFFC', site_name = '办公地点', sort_order = 20, update_by = 'migration', update_time = sysdate()
 WHERE site_code = 'TOP-OFFICE' AND parent_id = 0 AND primary_usage = 'SYSTEM' AND del_flag = '0';

UPDATE gad_site SET site_code = 'TOP-WHSE', site_name = '仓库地点', sort_order = 30, update_by = 'migration', update_time = sysdate()
 WHERE site_code = 'TOP-WAREHOUSE' AND parent_id = 0 AND primary_usage = 'SYSTEM' AND del_flag = '0';

UPDATE gad_site SET site_name = '值班地点', sort_order = 40, update_by = 'migration', update_time = sysdate()
 WHERE site_code = 'TOP-DUTY' AND parent_id = 0 AND primary_usage = 'SYSTEM' AND del_flag = '0';

UPDATE gad_site SET site_code = 'TOP-DORM', site_name = '宿舍地点', sort_order = 50, update_by = 'migration', update_time = sysdate()
 WHERE site_code = 'TOP-DORMITORY' AND parent_id = 0 AND primary_usage = 'SYSTEM' AND del_flag = '0';

UPDATE gad_site SET site_code = 'TOP-PROD', site_name = '生产地点', sort_order = 60, update_by = 'migration', update_time = sysdate()
 WHERE site_code = 'TOP-PRODUCTION' AND parent_id = 0 AND primary_usage = 'SYSTEM' AND del_flag = '0';

INSERT INTO gad_site (site_code, site_name, parent_id, node_path, node_level, domain_code, location_type,
                      is_selectable, sort_order, primary_usage, status, del_flag, remark, create_by, create_time)
SELECT 'TOP-COMP', '公司地点', 0, '/0/0/', 1, 'COMP', 'OTHER',
       0, 10, 'SYSTEM', 'ENABLED', '0',
       '系统预置顶级领域根节点（地点 V2 六领域），不可编辑/移动/停用/删除', 'migration', sysdate()
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM gad_site WHERE site_code = 'TOP-COMP' AND del_flag = '0');

UPDATE gad_site SET node_path = CONCAT('/0/', id, '/')
 WHERE site_code = 'TOP-COMP' AND parent_id = 0 AND del_flag = '0' AND node_path = '/0/0/';

-- A5. erp_site_domain 字典改为六大四位代码
UPDATE sys_dict_data
SET dict_value = 'OFFC', dict_sort = 2, remark = '顶级办公地点对应领域（词源 OFFICE）', update_by = 'migration', update_time = sysdate()
WHERE dict_type = 'erp_site_domain' AND dict_value = 'OFFICE';

UPDATE sys_dict_data
SET dict_value = 'WHSE', dict_sort = 3, remark = '顶级仓库地点对应领域（词源 WAREHOUSE）', update_by = 'migration', update_time = sysdate()
WHERE dict_type = 'erp_site_domain' AND dict_value = 'WAREHOUSE';

UPDATE sys_dict_data
SET dict_sort = 4, remark = '顶级值班地点对应领域（词源 DUTY）', update_by = 'migration', update_time = sysdate()
WHERE dict_type = 'erp_site_domain' AND dict_value = 'DUTY';

UPDATE sys_dict_data
SET dict_value = 'DORM', dict_sort = 5, remark = '顶级宿舍地点对应领域（词源 DORMITORY）', update_by = 'migration', update_time = sysdate()
WHERE dict_type = 'erp_site_domain' AND dict_value = 'DORMITORY';

UPDATE sys_dict_data
SET dict_value = 'PROD', dict_sort = 6, remark = '顶级生产地点对应领域（词源 PRODUCTION）', update_by = 'migration', update_time = sysdate()
WHERE dict_type = 'erp_site_domain' AND dict_value = 'PRODUCTION';

INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 1, '公司地点', 'COMP', 'erp_site_domain', 'primary', 'N', '0', 'migration', sysdate(),
       '顶级公司地点对应领域（词源 COMPANY）：公司主体所在地，如注册地、总部、法人办公地址'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_site_domain' AND dict_value = 'COMP');

UPDATE sys_dict_type
SET remark = '地点基础档案 V2 固定六顶级领域（COMP/OFFC/WHSE/DUTY/DORM/PROD）'
WHERE dict_type = 'erp_site_domain';

COMMIT;

-- ---------------------------------------------------------------------------
-- B. inv_transaction 不可变触发器：临时移除 -> 清理旧地点流水 -> 原样恢复
-- ---------------------------------------------------------------------------
DROP TRIGGER IF EXISTS trg_inv_tx_prevent_delete;
DROP TRIGGER IF EXISTS trg_inv_tx_prevent_update;

DELETE FROM inv_transaction
 WHERE warehouse_site_id NOT IN (SELECT id FROM gad_site WHERE del_flag = '0')
    OR zone_site_id NOT IN (SELECT id FROM gad_site WHERE del_flag = '0')
    OR location_site_id NOT IN (SELECT id FROM gad_site WHERE del_flag = '0');

CREATE TRIGGER trg_inv_tx_prevent_delete BEFORE DELETE ON inv_transaction FOR EACH ROW
SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'inv_transaction is immutable and cannot be deleted';

CREATE TRIGGER trg_inv_tx_prevent_update BEFORE UPDATE ON inv_transaction FOR EACH ROW
SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'inv_transaction is immutable and cannot be updated';

-- ---------------------------------------------------------------------------
-- C. 领域字段注释与旧字段注释同步
-- ---------------------------------------------------------------------------
ALTER TABLE gad_site
  MODIFY COLUMN domain_code varchar(32) NOT NULL COMMENT '所属顶级领域：COMP/OFFC/WHSE/DUTY/DORM/PROD，由顶级领域根继承';
