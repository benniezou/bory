-- ============================================================================
-- 20261223_sys_role_positions_seed.sql
-- BORY 岗位角色种子（22 个），幂等
--
-- 一、用途
--   新增 22 个岗位角色：会计、出纳、财务主管、业务员、业务主管、研发主管、研发、生管、
--   采购、人事主管、人事、iqc、oqc、pqc、品质主管、产品巡检员、仓管、仓库主管、
--   资材主管、信息工程师、出口关务、进口关务。
--   role_sort 5~26 按上述顺序排列。不写 sys_role_menu，菜单权限由后台角色管理按需配置。
--
-- 二、幂等策略
--   按 role_name / role_key（del_flag='0'）NOT EXISTS 守卫，配合生成列唯一索引
--   uk_gd_sys_role_role_name / uk_gd_sys_role_role_key，可重复执行不产生重复行。
--
-- 三、字段口径
--   data_scope='1'（全部数据权限，同 dev/ops）、menu_check_strictly=1、
--   dept_check_strictly=1、status='0'（正常）、del_flag='0'、create_by='admin'、
--   remark 同 role_name（同既有 admin 行惯例）。
--
-- 四、回滚（人工确认后执行，默认不执行；须先确认 sys_user_role / sys_role_menu 无引用）
--   DELETE FROM sys_role
--   WHERE del_flag = '0' AND role_key IN (
--     'accountant','cashier','finance_manager','salesperson','sales_manager',
--     'rd_manager','rd','pmc','buyer','hr_manager','hr',
--     'iqc','oqc','pqc','qa_manager','product_inspector',
--     'warehouse_keeper','warehouse_manager','material_manager',
--     'it_engineer','export_customs','import_customs');
-- ============================================================================
SET NAMES utf8mb4;

INSERT INTO sys_role
  (role_name, role_key, role_sort, data_scope, menu_check_strictly, dept_check_strictly,
   status, del_flag, create_by, create_time, remark)
SELECT t.role_name, t.role_key, t.role_sort, '1', 1, 1,
       '0', '0', 'admin', NOW(), t.role_name
FROM (
  SELECT '会计'       AS role_name, 'accountant'        AS role_key,  5 AS role_sort
  UNION ALL SELECT '出纳',       'cashier',           6
  UNION ALL SELECT '财务主管',   'finance_manager',   7
  UNION ALL SELECT '业务员',     'salesperson',       8
  UNION ALL SELECT '业务主管',   'sales_manager',     9
  UNION ALL SELECT '研发主管',   'rd_manager',       10
  UNION ALL SELECT '研发',       'rd',               11
  UNION ALL SELECT '生管',       'pmc',              12
  UNION ALL SELECT '采购',       'buyer',            13
  UNION ALL SELECT '人事主管',   'hr_manager',       14
  UNION ALL SELECT '人事',       'hr',               15
  UNION ALL SELECT 'iqc',        'iqc',              16
  UNION ALL SELECT 'oqc',        'oqc',              17
  UNION ALL SELECT 'pqc',        'pqc',              18
  UNION ALL SELECT '品质主管',   'qa_manager',       19
  UNION ALL SELECT '产品巡检员', 'product_inspector', 20
  UNION ALL SELECT '仓管',       'warehouse_keeper', 21
  UNION ALL SELECT '仓库主管',   'warehouse_manager', 22
  UNION ALL SELECT '资材主管',   'material_manager', 23
  UNION ALL SELECT '信息工程师', 'it_engineer',      24
  UNION ALL SELECT '出口关务',   'export_customs',   25
  UNION ALL SELECT '进口关务',   'import_customs',   26
) t
WHERE NOT EXISTS (
  SELECT 1 FROM sys_role r
  WHERE r.del_flag = '0'
    AND (r.role_name = t.role_name OR r.role_key = t.role_key)
);

-- 后置校验（只读）
SELECT 'sys_role_total' AS chk, COUNT(*) AS cnt FROM sys_role WHERE del_flag = '0';

SELECT role_id, role_name, role_key, role_sort, data_scope, status, del_flag
FROM sys_role
WHERE del_flag = '0'
ORDER BY role_sort, role_id;
