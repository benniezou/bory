-- ============================================================
-- GAD-08 车辆管理 批次3A：车辆合同 / 驾驶员 / 资格证照 / 车辆证照 / 保险 / 年检 / 日常检查 菜单与权限种子
--   父目录：4653（行政管理）
--   页面（7）：车辆合同 / 驾驶员档案 / 驾驶员资格证照 / 车辆证照 / 车辆保险 / 车辆年检 / 车辆日常检查
--   按钮（28）：与 VehicleContractPermissions / VehicleDriverPermissions / DriverQualificationPermissions /
--               VehicleDocumentPermissions / VehicleInsurancePermissions / VehicleInspectionPermissions /
--               VehicleCheckPermissions 常量一一对应（合计 35 个权限码，含页面 list 权限）
--     * 车辆合同：5300-5305（contract:list 为页面权限；query/add/edit/activate/terminate）
--     * 驾驶员档案：5310-5314（driver:list 为页面权限；query/add/edit/status）
--     * 驾驶员资格证照：5315-5320（qualification:list 为页面权限；query/add/edit/status/verify）
--     * 车辆证照：5321-5325（document:list 为页面权限；query/add/edit/status）
--     * 车辆保险：5326-5330（insurance:list 为页面权限；query/add/edit/cancel）
--     * 车辆年检：5331-5334（inspection:list 为页面权限；query/add/rectify）
--     * 车辆日常检查：5335-5338（check:list 为页面权限；query/add/confirm）
--   菜单 ID 段：5300-5338
--
-- 幂等：按 menu_id 与 perms 双键 NOT EXISTS 守卫，可重复执行。
-- 回滚：
--   DELETE FROM sys_role_menu WHERE menu_id BETWEEN 5300 AND 5338;
--   DELETE FROM sys_menu WHERE menu_id BETWEEN 5300 AND 5338;
-- ============================================================

SET NAMES utf8mb4;

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, 4653, x.order_num, x.path, x.component, '', '',
       1, 0, 'C', '0', '0', x.perms, '#', 'admin', NOW(), x.remark
FROM (
    SELECT 5300 AS menu_id, '车辆合同' AS menu_name, 50 AS order_num,
           'vehicle-contract' AS path, 'gad/vehicle/contract/index' AS component,
           'gad:vehicle:contract:list' AS perms, 'GAD-08.3 车辆租赁/外包合同' AS remark
    UNION ALL SELECT 5310, '驾驶员档案', 51, 'vehicle-driver', 'gad/vehicle/driver/index',
           'gad:vehicle:driver:list', 'GAD-08.5 驾驶员/操作人员档案'
    UNION ALL SELECT 5315, '驾驶员资格证照', 52, 'driver-qualification', 'gad/vehicle/qualification/index',
           'gad:vehicle:qualification:list', 'GAD-08.6 驾驶/操作资格证照'
    UNION ALL SELECT 5321, '车辆证照', 53, 'vehicle-document', 'gad/vehicle/document/index',
           'gad:vehicle:document:list', 'GAD-08.7 车辆证照及其他档案'
    UNION ALL SELECT 5326, '车辆保险', 54, 'vehicle-insurance', 'gad/vehicle/insurance/index',
           'gad:vehicle:insurance:list', 'GAD-08.8 车辆保险记录'
    UNION ALL SELECT 5331, '车辆年检', 55, 'vehicle-inspection', 'gad/vehicle/inspection/index',
           'gad:vehicle:inspection:list', 'GAD-08.9 车辆年检/定期检验记录'
    UNION ALL SELECT 5335, '车辆日常检查', 56, 'vehicle-check', 'gad/vehicle/check/index',
           'gad:vehicle:check:list', 'GAD-08.10 车辆日常安全检查记录'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, x.parent_id, x.order_num, '', NULL, NULL, '',
       1, 0, 'F', '0', '0', x.perms, '#', 'admin', NOW(), 'GAD-08 车辆管理'
FROM (
    SELECT 5301 AS menu_id, '车辆合同查询' AS menu_name, 5300 AS parent_id, 1 AS order_num, 'gad:vehicle:contract:query' AS perms
    UNION ALL SELECT 5302, '车辆合同新增', 5300, 2, 'gad:vehicle:contract:add'
    UNION ALL SELECT 5303, '车辆合同修改', 5300, 3, 'gad:vehicle:contract:edit'
    UNION ALL SELECT 5304, '车辆合同生效', 5300, 4, 'gad:vehicle:contract:activate'
    UNION ALL SELECT 5305, '车辆合同终止', 5300, 5, 'gad:vehicle:contract:terminate'
    UNION ALL SELECT 5311, '驾驶员档案查询', 5310, 1, 'gad:vehicle:driver:query'
    UNION ALL SELECT 5312, '驾驶员档案新增', 5310, 2, 'gad:vehicle:driver:add'
    UNION ALL SELECT 5313, '驾驶员档案修改', 5310, 3, 'gad:vehicle:driver:edit'
    UNION ALL SELECT 5314, '驾驶员档案状态变更', 5310, 4, 'gad:vehicle:driver:status'
    UNION ALL SELECT 5316, '资格证照查询', 5315, 1, 'gad:vehicle:qualification:query'
    UNION ALL SELECT 5317, '资格证照新增', 5315, 2, 'gad:vehicle:qualification:add'
    UNION ALL SELECT 5318, '资格证照修改', 5315, 3, 'gad:vehicle:qualification:edit'
    UNION ALL SELECT 5319, '资格证照状态变更', 5315, 4, 'gad:vehicle:qualification:status'
    UNION ALL SELECT 5320, '资格证照核验', 5315, 5, 'gad:vehicle:qualification:verify'
    UNION ALL SELECT 5322, '车辆证照查询', 5321, 1, 'gad:vehicle:document:query'
    UNION ALL SELECT 5323, '车辆证照新增', 5321, 2, 'gad:vehicle:document:add'
    UNION ALL SELECT 5324, '车辆证照修改', 5321, 3, 'gad:vehicle:document:edit'
    UNION ALL SELECT 5325, '车辆证照状态变更', 5321, 4, 'gad:vehicle:document:status'
    UNION ALL SELECT 5327, '车辆保险查询', 5326, 1, 'gad:vehicle:insurance:query'
    UNION ALL SELECT 5328, '车辆保险新增', 5326, 2, 'gad:vehicle:insurance:add'
    UNION ALL SELECT 5329, '车辆保险修改', 5326, 3, 'gad:vehicle:insurance:edit'
    UNION ALL SELECT 5330, '车辆保险取消', 5326, 4, 'gad:vehicle:insurance:cancel'
    UNION ALL SELECT 5332, '车辆年检查询', 5331, 1, 'gad:vehicle:inspection:query'
    UNION ALL SELECT 5333, '车辆年检登记', 5331, 2, 'gad:vehicle:inspection:add'
    UNION ALL SELECT 5334, '车辆年检整改', 5331, 3, 'gad:vehicle:inspection:rectify'
    UNION ALL SELECT 5336, '车辆检查查询', 5335, 1, 'gad:vehicle:check:query'
    UNION ALL SELECT 5337, '车辆检查登记', 5335, 2, 'gad:vehicle:check:add'
    UNION ALL SELECT 5338, '车辆检查复核', 5335, 3, 'gad:vehicle:check:confirm'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.menu_id BETWEEN 5300 AND 5338
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm
                   WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);

SELECT (SELECT COUNT(*) FROM sys_menu WHERE menu_id BETWEEN 5300 AND 5338) AS menus_added,
       (SELECT COUNT(*) FROM sys_role_menu WHERE role_id = 1 AND menu_id BETWEEN 5300 AND 5338) AS grants_added;
