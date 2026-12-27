-- ============================================================================
-- 20261218_site_v2_p1_dict_and_root_seed.sql
-- 地点基础档案 V2（五顶级领域）P1：字典种子 + 五个系统顶级领域根
--
-- 依赖：必须先执行 20261218_site_v2_p1_schema.sql（site.domain_code/location_type/
--       is_selectable/root_domain 等列与 uk_site_root_domain 唯一键已就绪）。
-- 范围：
--   1) 新增字典类型 erp_site_domain（地点领域）：OFFICE/WAREHOUSE/DUTY/DORMITORY/PRODUCTION；
--   2) 新增字典类型 erp_site_type（地点物理类型）：
--        BUILDING/FLOOR/AREA/ROOM/WORKSHOP/LINE/CELL/STATION/DOCK/UTILITY/WAREHOUSE/ZONE/BIN/OTHER；
--   3) 扩展现有 erp_site_usage（地点用途）：
--        * 修正历史误录字典项（dict_value='1'、dict_label='值班地点'）→ DUTY；
--        * 新增 MEETING（会议室）、TRAINING（培训室）、DORMITORY（宿舍）；
--        * 保留 WAREHOUSE/ZONE/BIN/PRODUCTION/EQUIPMENT/OFFICE/SAFETY/GENERAL/IT_EQUIPMENT 原值与语义不变。
--   4) 预置 5 个系统顶级领域根（parent_id=0，永久 ENABLED，is_selectable=0，primary_usage='SYSTEM'）：
--        TOP-OFFICE      顶级办公地点   domain_code=OFFICE
--        TOP-WAREHOUSE   顶级仓库地点   domain_code=WAREHOUSE
--        TOP-DUTY        顶级值班地点   domain_code=DUTY
--        TOP-DORMITORY   顶级宿舍地点   domain_code=DORMITORY
--        TOP-PRODUCTION  顶级生产地点   domain_code=PRODUCTION
--      * primary_usage='SYSTEM' 为系统保留值，不写入 erp_site_usage 业务字典（避免污染用途下拉框）；
--        顶级根由 P3/P4 代码按 is_selectable=0 + primary_usage='SYSTEM' 识别为不可编辑/移动/停用/删除。
--      * 旧 6 个根节点在 P2 重挂到这些顶级根下并回填 domain_code，本脚本不动旧节点。
--
-- 执行时机：建议与 P3/P4 代码发布同批执行；若需提前落库，新增 erp_site_usage 用途项可暂将 status 置 '1'，
--           待后端白名单/前端联动上线后再启用（当前脚本按正常种子 status='0'）。
-- 幂等：字典与顶级根均以 NOT EXISTS 守卫，重复执行不产生重复行；不修改既有业务节点。
-- 回滚（仅在五顶级根尚未被业务引用、确认放弃 V2 时手工执行）：
--   DELETE FROM site WHERE site_code IN ('TOP-OFFICE','TOP-WAREHOUSE','TOP-DUTY','TOP-DORMITORY','TOP-PRODUCTION')
--     AND parent_id = 0 AND del_flag = '0';
--   DELETE FROM sys_dict_data WHERE dict_type = 'erp_site_domain' AND dict_value IN ('OFFICE','WAREHOUSE','DUTY','DORMITORY','PRODUCTION');
--   DELETE FROM sys_dict_data WHERE dict_type = 'erp_site_type' AND dict_value IN ('BUILDING','FLOOR','AREA','ROOM','WORKSHOP','LINE','CELL','STATION','DOCK','UTILITY','WAREHOUSE','ZONE','BIN','OTHER');
--   DELETE FROM sys_dict_data WHERE dict_type = 'erp_site_usage' AND dict_value IN ('MEETING','TRAINING','DORMITORY');
--   UPDATE sys_dict_data SET dict_value = '1' WHERE dict_type = 'erp_site_usage' AND dict_value = 'DUTY' AND remark LIKE '值班地点（V2 P1%';
--   DELETE FROM sys_dict_type WHERE dict_type IN ('erp_site_domain','erp_site_type');
-- ============================================================================
SET NAMES utf8mb4;

-- ---------------------------------------------------------------------------
-- 1) 字典类型：erp_site_domain / erp_site_type
-- ---------------------------------------------------------------------------
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '地点领域', 'erp_site_domain', '0', 'admin', sysdate(), '地点基础档案 V2 固定五顶级领域（OFFICE/WAREHOUSE/DUTY/DORMITORY/PRODUCTION）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_site_domain');

INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '地点物理类型', 'erp_site_type', '0', 'admin', sysdate(), '地点基础档案 V2 物理结构类型（楼宇/楼层/区域/房间/车间/产线/格口/工位/月台/公用设施/仓库/库区/库位/其他）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_site_type');

-- ---------------------------------------------------------------------------
-- 2) 字典数据：erp_site_domain（5 项）
-- ---------------------------------------------------------------------------
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT t.dict_sort, t.dict_label, t.dict_value, t.dict_type, t.list_class, 'N', '0', 'admin', sysdate(), t.remark
FROM (
    SELECT 1 AS dict_sort, '办公地点' AS dict_label, 'OFFICE' AS dict_value, 'erp_site_domain' AS dict_type, 'primary' AS list_class, '顶级办公地点对应领域' AS remark
    UNION ALL SELECT 2, '仓库地点', 'WAREHOUSE', 'erp_site_domain', 'success', '顶级仓库地点对应领域（仓库管理/库存/资产等使用）'
    UNION ALL SELECT 3, '值班地点', 'DUTY', 'erp_site_domain', 'warning', '顶级值班地点对应领域'
    UNION ALL SELECT 4, '宿舍地点', 'DORMITORY', 'erp_site_domain', 'info', '顶级宿舍地点对应领域'
    UNION ALL SELECT 5, '生产地点', 'PRODUCTION', 'erp_site_domain', 'danger', '顶级生产地点对应领域（生产管理使用）'
) t
WHERE NOT EXISTS (
    SELECT 1 FROM sys_dict_data d WHERE d.dict_type = t.dict_type AND d.dict_value = t.dict_value
);

-- ---------------------------------------------------------------------------
-- 3) 字典数据：erp_site_type（14 项）
-- ---------------------------------------------------------------------------
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT t.dict_sort, t.dict_label, t.dict_value, t.dict_type, t.list_class, 'N', '0', 'admin', sysdate(), t.remark
FROM (
    SELECT 1 AS dict_sort, '楼宇建筑' AS dict_label, 'BUILDING' AS dict_value, 'erp_site_type' AS dict_type, 'primary' AS list_class, '独立楼宇/建筑' AS remark
    UNION ALL SELECT 2, '楼层', 'FLOOR', 'erp_site_type', 'primary', '建筑内楼层'
    UNION ALL SELECT 3, '区域', 'AREA', 'erp_site_type', 'primary', '区域/片区'
    UNION ALL SELECT 4, '房间', 'ROOM', 'erp_site_type', 'primary', '房间/办公室/会议室等'
    UNION ALL SELECT 5, '车间', 'WORKSHOP', 'erp_site_type', 'primary', '生产车间'
    UNION ALL SELECT 6, '产线', 'LINE', 'erp_site_type', 'primary', '生产产线'
    UNION ALL SELECT 7, '格口单元', 'CELL', 'erp_site_type', 'primary', '格口/单元格'
    UNION ALL SELECT 8, '工位点位', 'STATION', 'erp_site_type', 'primary', '工位/设备点位/值班点位'
    UNION ALL SELECT 9, '装卸月台', 'DOCK', 'erp_site_type', 'primary', '装卸月台/码头'
    UNION ALL SELECT 10, '公用设施', 'UTILITY', 'erp_site_type', 'primary', '泵房/配电房/公用设施等'
    UNION ALL SELECT 11, '仓库', 'WAREHOUSE', 'erp_site_type', 'success', '仓库（兼容历史仓库类型）'
    UNION ALL SELECT 12, '库区', 'ZONE', 'erp_site_type', 'success', '库区（兼容历史库区类型）'
    UNION ALL SELECT 13, '库位', 'BIN', 'erp_site_type', 'success', '库位（兼容历史库位类型）'
    UNION ALL SELECT 14, '其他', 'OTHER', 'erp_site_type', 'info', '其他物理类型/系统根占位'
) t
WHERE NOT EXISTS (
    SELECT 1 FROM sys_dict_data d WHERE d.dict_type = t.dict_type AND d.dict_value = t.dict_value
);

-- ---------------------------------------------------------------------------
-- 4) 扩展 erp_site_usage（地点用途）
-- ---------------------------------------------------------------------------
-- 4.1 修正历史误录项：dict_value='1'、dict_label='值班地点' -> DUTY（仅当 DUTY 尚不存在时迁移）
SET @duty_exists := (SELECT COUNT(*) FROM sys_dict_data WHERE dict_type = 'erp_site_usage' AND dict_value = 'DUTY');

UPDATE sys_dict_data
SET dict_value = 'DUTY',
    dict_sort = 9,
    list_class = 'primary',
    update_by = 'admin',
    update_time = sysdate(),
    remark = '值班地点（V2 P1 修正历史误录 dict_value=1）'
WHERE dict_type = 'erp_site_usage'
  AND dict_value = '1'
  AND dict_label = '值班地点'
  AND @duty_exists = 0;

-- 4.2 DUTY（若前一步迁移未命中则按缺失插入）
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 9, '值班地点', 'DUTY', 'erp_site_usage', 'primary', 'N', '0', 'admin', sysdate(), '地点 V2 P1 新增：值班用途'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_site_usage' AND dict_value = 'DUTY');

-- 4.3 新增 MEETING / TRAINING / DORMITORY
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 11, '会议室', 'MEETING', 'erp_site_usage', 'primary', 'N', '0', 'admin', sysdate(), '地点 V2 P1 新增：会议室用途'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_site_usage' AND dict_value = 'MEETING');

INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 12, '培训室', 'TRAINING', 'erp_site_usage', 'primary', 'N', '0', 'admin', sysdate(), '地点 V2 P1 新增：培训室用途'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_site_usage' AND dict_value = 'TRAINING');

INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 13, '宿舍', 'DORMITORY', 'erp_site_usage', 'info', 'N', '0', 'admin', sysdate(), '地点 V2 P1 新增：宿舍用途'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_site_usage' AND dict_value = 'DORMITORY');

-- ---------------------------------------------------------------------------
-- 5) 预置五个系统顶级领域根（parent_id=0，永久 ENABLED，不可选）
--    node_path 依赖自增 id：先以占位 '/0/0/' 插入，再回写 '/0/{id}/'。
--    primary_usage='SYSTEM' 为系统保留值，不进入 erp_site_usage 业务字典。
-- ---------------------------------------------------------------------------
INSERT INTO site (site_code, site_name, parent_id, node_path, node_level, sort_order, primary_usage,
                  domain_code, location_type, is_selectable, status, del_flag, remark, create_by, create_time)
SELECT 'TOP-OFFICE', '顶级办公地点', 0, '/0/0/', 1, 10, 'SYSTEM',
       'OFFICE', 'OTHER', 0, 'ENABLED', '0',
       '系统预置顶级领域根节点（地点 V2 P1），不可编辑/移动/停用/删除', 'migration', sysdate()
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM site WHERE site_code = 'TOP-OFFICE' AND del_flag = '0');
UPDATE site SET node_path = CONCAT('/0/', id, '/')
WHERE site_code = 'TOP-OFFICE' AND parent_id = 0 AND del_flag = '0' AND node_path = '/0/0/';

INSERT INTO site (site_code, site_name, parent_id, node_path, node_level, sort_order, primary_usage,
                  domain_code, location_type, is_selectable, status, del_flag, remark, create_by, create_time)
SELECT 'TOP-WAREHOUSE', '顶级仓库地点', 0, '/0/0/', 1, 20, 'SYSTEM',
       'WAREHOUSE', 'OTHER', 0, 'ENABLED', '0',
       '系统预置顶级领域根节点（地点 V2 P1），不可编辑/移动/停用/删除', 'migration', sysdate()
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM site WHERE site_code = 'TOP-WAREHOUSE' AND del_flag = '0');
UPDATE site SET node_path = CONCAT('/0/', id, '/')
WHERE site_code = 'TOP-WAREHOUSE' AND parent_id = 0 AND del_flag = '0' AND node_path = '/0/0/';

INSERT INTO site (site_code, site_name, parent_id, node_path, node_level, sort_order, primary_usage,
                  domain_code, location_type, is_selectable, status, del_flag, remark, create_by, create_time)
SELECT 'TOP-DUTY', '顶级值班地点', 0, '/0/0/', 1, 30, 'SYSTEM',
       'DUTY', 'OTHER', 0, 'ENABLED', '0',
       '系统预置顶级领域根节点（地点 V2 P1），不可编辑/移动/停用/删除', 'migration', sysdate()
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM site WHERE site_code = 'TOP-DUTY' AND del_flag = '0');
UPDATE site SET node_path = CONCAT('/0/', id, '/')
WHERE site_code = 'TOP-DUTY' AND parent_id = 0 AND del_flag = '0' AND node_path = '/0/0/';

INSERT INTO site (site_code, site_name, parent_id, node_path, node_level, sort_order, primary_usage,
                  domain_code, location_type, is_selectable, status, del_flag, remark, create_by, create_time)
SELECT 'TOP-DORMITORY', '顶级宿舍地点', 0, '/0/0/', 1, 40, 'SYSTEM',
       'DORMITORY', 'OTHER', 0, 'ENABLED', '0',
       '系统预置顶级领域根节点（地点 V2 P1），不可编辑/移动/停用/删除', 'migration', sysdate()
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM site WHERE site_code = 'TOP-DORMITORY' AND del_flag = '0');
UPDATE site SET node_path = CONCAT('/0/', id, '/')
WHERE site_code = 'TOP-DORMITORY' AND parent_id = 0 AND del_flag = '0' AND node_path = '/0/0/';

INSERT INTO site (site_code, site_name, parent_id, node_path, node_level, sort_order, primary_usage,
                  domain_code, location_type, is_selectable, status, del_flag, remark, create_by, create_time)
SELECT 'TOP-PRODUCTION', '顶级生产地点', 0, '/0/0/', 1, 50, 'SYSTEM',
       'PRODUCTION', 'OTHER', 0, 'ENABLED', '0',
       '系统预置顶级领域根节点（地点 V2 P1），不可编辑/移动/停用/删除', 'migration', sysdate()
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM site WHERE site_code = 'TOP-PRODUCTION' AND del_flag = '0');
UPDATE site SET node_path = CONCAT('/0/', id, '/')
WHERE site_code = 'TOP-PRODUCTION' AND parent_id = 0 AND del_flag = '0' AND node_path = '/0/0/';

-- ---------------------------------------------------------------------------
-- 6) 种子结果确认（只读）
-- ---------------------------------------------------------------------------
SELECT 'erp_site_domain' AS dict_type, COUNT(*) AS rows_cnt FROM sys_dict_data WHERE dict_type = 'erp_site_domain'
UNION ALL SELECT 'erp_site_type', COUNT(*) FROM sys_dict_data WHERE dict_type = 'erp_site_type'
UNION ALL SELECT 'erp_site_usage', COUNT(*) FROM sys_dict_data WHERE dict_type = 'erp_site_usage';

SELECT site_code, site_name, domain_code, location_type, is_selectable, primary_usage, node_path, status
FROM site
WHERE site_code IN ('TOP-OFFICE', 'TOP-WAREHOUSE', 'TOP-DUTY', 'TOP-DORMITORY', 'TOP-PRODUCTION')
  AND del_flag = '0'
ORDER BY sort_order;

SELECT dict_type, dict_sort, dict_label, dict_value, status
FROM sys_dict_data
WHERE dict_type = 'erp_site_usage'
  AND dict_value IN ('WAREHOUSE', 'ZONE', 'BIN', 'PRODUCTION', 'EQUIPMENT', 'OFFICE', 'SAFETY', 'GENERAL', 'IT_EQUIPMENT', 'DUTY', 'MEETING', 'TRAINING', 'DORMITORY')
ORDER BY dict_sort, dict_code;

-- 异常残留检查：预期 0（原 dict_value='1' 的值班地点字典项已归一为 DUTY）
SELECT COUNT(*) AS legacy_bad_usage_dict_rows
FROM sys_dict_data
WHERE dict_type = 'erp_site_usage' AND dict_value = '1';
