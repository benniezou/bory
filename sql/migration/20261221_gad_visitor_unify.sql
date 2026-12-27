-- ============================================================================
-- 20261221_gad_visitor_unify.sql
-- 统一来访管理：
--   1) 来访主表 gad_visitor_appointment 承载 预约/申请/审核/入访/离访/通行 全生命周期，
--      来访人员子表 gad_visitor_appointment_guest 仅保留 visitor_id 引用访客档案 gad_visitor；
--   2) 物品 gad_visitor_belonging / 车辆 gad_visitor_vehicle 增加 appointment_id 作为来访单子表，
--      checkin_id 改为可空（兼容旧入访登记流程）；
--   3) 新增「来访管理」菜单（4912）及按钮权限，隐藏旧五页菜单（保留 status=0 与角色授权兼容）。
-- 备份：deploy/backups/aerps-20261221-210907.sql.gz（执行前已校验 729 张表）
-- ============================================================================
SET NAMES utf8mb4;

START TRANSACTION;

-- ---------------------------------------------------------------------------
-- A. 来访人员子表：仅保留访客档案引用，删除姓名/手机/单位/证件快照列
-- ---------------------------------------------------------------------------
DELETE FROM gad_visitor_appointment_guest
 WHERE visitor_id IS NULL OR visitor_id = 0;

ALTER TABLE gad_visitor_appointment_guest
  MODIFY COLUMN visitor_id bigint NOT NULL COMMENT '访客档案ID（gad_visitor.id）',
  DROP COLUMN guest_name,
  DROP COLUMN mobile,
  DROP COLUMN organization_name,
  DROP COLUMN identity_type,
  DROP COLUMN identity_hash;

-- ---------------------------------------------------------------------------
-- B. 来访主表：删除单访客快照列（改由子表+档案派生），补全入离访/通行生命周期列
-- ---------------------------------------------------------------------------
ALTER TABLE gad_visitor_appointment
  DROP INDEX idx_gad_visitor_appointment_visitor,
  DROP COLUMN visitor_id,
  DROP COLUMN visitor_name,
  DROP COLUMN visitor_mobile,
  DROP COLUMN visitor_org_name,
  DROP COLUMN visitor_count,
  ADD COLUMN visit_reason varchar(500) NULL COMMENT '来访事由' AFTER confirm_comment,
  ADD COLUMN receptionist_id bigint NULL COMMENT '接待人ID' AFTER visit_reason,
  ADD COLUMN actual_guest_count int NOT NULL DEFAULT 0 COMMENT '实际到访人数' AFTER receptionist_id,
  ADD COLUMN checkin_no varchar(64) NULL COMMENT '入访登记单号' AFTER actual_guest_count,
  ADD COLUMN checkin_at datetime NULL COMMENT '入访登记时间' AFTER checkin_no,
  ADD COLUMN checkin_method varchar(16) NULL COMMENT '入访登记方式：MANUAL/QR/CARD/DEVICE/OTHER' AFTER checkin_at,
  ADD COLUMN identity_verified tinyint NOT NULL DEFAULT 0 COMMENT '是否完成身份核验' AFTER checkin_method,
  ADD COLUMN verified_by bigint NULL COMMENT '身份核验人ID' AFTER identity_verified,
  ADD COLUMN verified_at datetime NULL COMMENT '身份核验时间' AFTER verified_by,
  ADD COLUMN checkout_no varchar(64) NULL COMMENT '离访登记单号' AFTER verified_at,
  ADD COLUMN checkout_at datetime NULL COMMENT '离访时间' AFTER checkout_no,
  ADD COLUMN checkout_gate_location_id bigint NULL COMMENT '离访门岗地点ID' AFTER checkout_at,
  ADD COLUMN checkout_method varchar(16) NULL COMMENT '离访方式：MANUAL/QR/CARD/DEVICE/OTHER' AFTER checkout_gate_location_id,
  ADD COLUMN pass_returned tinyint NOT NULL DEFAULT 0 COMMENT '通行证是否归还' AFTER checkout_method,
  ADD COLUMN belongings_checked tinyint NOT NULL DEFAULT 0 COMMENT '物品是否核对' AFTER pass_returned,
  ADD COLUMN vehicle_checked tinyint NOT NULL DEFAULT 0 COMMENT '车辆是否核对' AFTER belongings_checked,
  ADD COLUMN host_confirmed tinyint NOT NULL DEFAULT 0 COMMENT '被访人是否确认离访' AFTER vehicle_checked,
  ADD COLUMN checkout_operator_id bigint NULL COMMENT '离访操作人ID' AFTER host_confirmed,
  ADD COLUMN checkout_result varchar(24) NULL COMMENT '离访结果' AFTER checkout_operator_id,
  ADD COLUMN exception_note varchar(1000) NULL COMMENT '异常说明' AFTER checkout_result,
  ADD COLUMN pass_no varchar(64) NULL COMMENT '通行证编号' AFTER exception_note,
  ADD COLUMN pass_type varchar(24) NULL COMMENT '通行证类型' AFTER pass_no,
  ADD COLUMN pass_card_no varchar(64) NULL COMMENT '通行卡号' AFTER pass_type,
  ADD COLUMN pass_issued_at datetime NULL COMMENT '通行证发放时间' AFTER pass_card_no,
  ADD COLUMN pass_valid_from datetime NULL COMMENT '通行证生效时间' AFTER pass_issued_at,
  ADD COLUMN pass_valid_to datetime NULL COMMENT '通行证失效时间' AFTER pass_valid_from,
  ADD COLUMN pass_status varchar(16) NULL COMMENT '通行证状态：ISSUED/RETURNED/REVOKED/LOST/EXPIRED' AFTER pass_valid_to,
  ADD COLUMN pass_issued_by bigint NULL COMMENT '通行证发放人ID' AFTER pass_status,
  ADD COLUMN pass_returned_at datetime NULL COMMENT '通行证归还时间' AFTER pass_issued_by,
  ADD COLUMN pass_returned_by bigint NULL COMMENT '通行证归还操作人ID' AFTER pass_returned_at,
  ADD COLUMN pass_revoked_at datetime NULL COMMENT '通行证撤销时间' AFTER pass_returned_by,
  ADD COLUMN pass_revoked_by bigint NULL COMMENT '通行证撤销操作人ID' AFTER pass_revoked_at,
  ADD COLUMN pass_revoke_reason varchar(500) NULL COMMENT '通行证撤销/挂失原因' AFTER pass_revoked_by,
  ADD INDEX idx_gad_visitor_appointment_dept (host_dept_id, expected_arrival_at),
  ADD INDEX idx_gad_visitor_appointment_status (status, expected_arrival_at);

-- ---------------------------------------------------------------------------
-- C. 物品 / 车辆改为来访单子表：appointment_id 可空（兼容旧 checkin_id 路径）
-- ---------------------------------------------------------------------------
ALTER TABLE gad_visitor_belonging
  ADD COLUMN appointment_id bigint NULL COMMENT '来访单ID（gad_visitor_appointment.id）' AFTER id,
  MODIFY COLUMN checkin_id bigint NULL COMMENT '入访登记ID（兼容旧流程，可空）',
  ADD INDEX idx_gad_visitor_belonging_appointment (appointment_id, entry_status);

ALTER TABLE gad_visitor_vehicle
  ADD COLUMN appointment_id bigint NULL COMMENT '来访单ID（gad_visitor_appointment.id）' AFTER id,
  MODIFY COLUMN checkin_id bigint NULL COMMENT '入访登记ID（兼容旧流程，可空）',
  ADD INDEX idx_gad_visitor_vehicle_appointment (appointment_id, vehicle_status);

COMMIT;

-- ---------------------------------------------------------------------------
-- D. 菜单与权限：新增统一来访管理页，隐藏旧五页 + 物品与车辆旧菜单
-- ---------------------------------------------------------------------------
START TRANSACTION;

UPDATE sys_menu SET visible = '1', update_by = 'migration', update_time = sysdate()
WHERE menu_id IN (4901, 4902, 4905, 4906, 4908, 4909);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT 4912, '来访管理', 7719, 2, 'visitor-visit', 'gad/visitor/visit/index', '', '',
       1, 0, 'C', '0', '0', 'gad:visitor:visit:list', '#', 'migration', sysdate(),
       '统一来访管理：预约/申请/入访/离访/通行及物品车辆子表'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 4912);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT t.menu_id, t.menu_name, 4912, t.order_num, '', NULL, '', '',
       1, 0, 'F', '0', '0', t.perms, '#', 'migration', sysdate(), t.remark
FROM (
    SELECT 8000 AS menu_id, '来访查询' AS menu_name, 1 AS order_num, 'gad:visitor:visit:query' AS perms, '统一来访单详情查询' AS remark
    UNION ALL SELECT 8001, '来访新增', 2, 'gad:visitor:visit:add', '来访预约/申请新增'
    UNION ALL SELECT 8002, '来访修改', 3, 'gad:visitor:visit:edit', '草稿修改'
    UNION ALL SELECT 8003, '来访提交', 4, 'gad:visitor:visit:submit', '提交待审核'
    UNION ALL SELECT 8004, '来访取消', 5, 'gad:visitor:visit:cancel', '取消来访'
    UNION ALL SELECT 8005, '来访变更', 6, 'gad:visitor:visit:change', '已确认/待审核来访变更'
    UNION ALL SELECT 8006, '来访审核', 7, 'gad:visitor:visit:confirm', '通过/驳回/退回'
    UNION ALL SELECT 8007, '入访登记', 8, 'gad:visitor:visit:checkin', '入访登记/确认入厂/拒绝/异常'
    UNION ALL SELECT 8008, '离访登记', 9, 'gad:visitor:visit:checkout', '离访登记与核对'
    UNION ALL SELECT 8009, '通行证管理', 10, 'gad:visitor:visit:pass', '通行证发放/归还/撤销/挂失/延期'
    UNION ALL SELECT 8010, '物品管理', 11, 'gad:visitor:visit:belonging', '来访物品登记/放行/核对'
    UNION ALL SELECT 8011, '车辆管理', 12, 'gad:visitor:visit:vehicle', '来访车辆登记/入场/离场/停车'
    UNION ALL SELECT 8012, '快速新增访客', 13, 'gad:visitor:visit:visitor:add', '来访单内快速新建访客档案'
) t
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m WHERE m.menu_id = t.menu_id);

-- 角色授权：原持有任一访客权限的角色 + 超级管理员角色，幂等补齐新菜单权限
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, m.menu_id
FROM sys_role r
JOIN sys_menu m ON m.menu_id IN (4912, 8000, 8001, 8002, 8003, 8004, 8005, 8006, 8007, 8008, 8009, 8010, 8011, 8012)
WHERE (
        r.role_id = 1
        OR EXISTS (
            SELECT 1 FROM sys_role_menu rm
            JOIN sys_menu oldm ON oldm.menu_id = rm.menu_id
            WHERE rm.role_id = r.role_id
              AND oldm.perms IN (
                  'gad:visitor:appointment:list', 'gad:visitor:application:list',
                  'gad:visitor:checkin:list', 'gad:visitor:checkout:list',
                  'gad:visitor:pass:list', 'gad:visitor:belonging:list', 'gad:visitor:vehicle:query'
              )
        )
      )
  AND NOT EXISTS (
      SELECT 1 FROM sys_role_menu x WHERE x.role_id = r.role_id AND x.menu_id = m.menu_id
  );

COMMIT;

-- ---------------------------------------------------------------------------
-- E. 只读校验
-- ---------------------------------------------------------------------------
SELECT 'unify_menu' AS check_item, COUNT(*) AS cnt
FROM sys_menu WHERE menu_id = 4912 OR parent_id = 4912;
SELECT 'old_menus_hidden' AS check_item, COUNT(*) AS cnt
FROM sys_menu WHERE menu_id IN (4901, 4902, 4905, 4906, 4908, 4909) AND visible = '1';
SELECT 'guest_columns' AS check_item, COUNT(*) AS cnt
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_visitor_appointment_guest'
  AND COLUMN_NAME IN ('guest_name', 'mobile', 'organization_name', 'identity_type', 'identity_hash');
SELECT 'appointment_lifecycle_cols' AS check_item, COUNT(*) AS cnt
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_visitor_appointment'
  AND COLUMN_NAME IN ('checkin_no', 'checkout_no', 'pass_no', 'pass_status');
SELECT 'belonging_vehicle_appointment_cols' AS check_item, COUNT(*) AS cnt
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = DATABASE()
  AND COLUMN_NAME = 'appointment_id'
  AND TABLE_NAME IN ('gad_visitor_belonging', 'gad_visitor_vehicle');
SELECT 'role1_new_menus' AS check_item, COUNT(*) AS cnt
FROM sys_role_menu WHERE role_id = 1 AND menu_id IN (4912, 8000, 8001, 8002, 8003, 8004, 8005, 8006, 8007, 8008, 8009, 8010, 8011, 8012);
