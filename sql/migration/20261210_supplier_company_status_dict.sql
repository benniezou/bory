-- ============================================================================
-- 供应商「企业登记状态」字典（supplier_company_status）
-- 1) 新建字典类型 + 七项字典数据：营业中(默认)/存续/在业/停业/清算/注销/吊销
-- 2) 前端供应商表单由自由输入改为字典下拉，新增默认「营业中」；
--    后端 SupplierServiceImpl 新增时未传该字段也落「营业中」
-- 字典值与标签同文（中文），与已有数据（存续）口径一致；脚本可重复执行，重跑不产生重复行
-- ============================================================================

insert into sys_dict_type(dict_name, dict_type, status, create_by, create_time, remark)
select '供应商企业登记状态', 'supplier_company_status', '0', 'admin', sysdate(),
       '供应商工商登记状态，表单下拉与回显共用，默认营业中'
where not exists (select 1 from sys_dict_type where dict_type = 'supplier_company_status');

insert into sys_dict_data(dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
select t.dict_sort, t.dict_label, t.dict_value, t.dict_type, t.list_class, t.is_default, t.status, t.create_by, sysdate(), t.remark
from (
    select 1 as dict_sort, '营业中' as dict_label, '营业中' as dict_value, 'supplier_company_status' as dict_type, 'success' as list_class, 'Y' as is_default, '0' as status, 'admin' as create_by, '默认值' as remark
    union all select 2, '存续', '存续', 'supplier_company_status', 'info', 'N', '0', 'admin', ''
    union all select 3, '在业', '在业', 'supplier_company_status', 'info', 'N', '0', 'admin', ''
    union all select 4, '停业', '停业', 'supplier_company_status', 'warning', 'N', '0', 'admin', ''
    union all select 5, '清算', '清算', 'supplier_company_status', 'warning', 'N', '0', 'admin', ''
    union all select 6, '注销', '注销', 'supplier_company_status', 'danger', 'N', '0', 'admin', ''
    union all select 7, '吊销', '吊销', 'supplier_company_status', 'danger', 'N', '0', 'admin', ''
) t
where not exists (select 1 from sys_dict_data where dict_type = 'supplier_company_status');
