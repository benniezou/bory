-- ============================================================================
-- 资产「操作系统/虚拟化平台」字典（erp_asset_os_type）
-- 1) 电脑档案 os_version、服务器 operating_system 与 os_hypervisor 三处共用本字典
-- 2) 前端下拉可搜索并允许手工新增（allow-create），历史自由文本不被字典值覆盖
-- 3) 字典值与标签同文：库里存的就是系统名字符串，无需迁移既有数据
-- 注意：erp_os_* 前缀属委外模块，不可复用；脚本可重复执行，重跑不产生重复行
-- ============================================================================

insert into sys_dict_type(dict_name, dict_type, status, create_by, create_time, remark)
select '资产操作系统', 'erp_asset_os_type', '0', 'admin', sysdate(),
       '电脑/便携/服务器的操作系统与虚拟化平台共用，前端下拉可搜索并允许手工新增'
where not exists (select 1 from sys_dict_type where dict_type = 'erp_asset_os_type');

insert into sys_dict_data(dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
select t.dict_sort, t.dict_label, t.dict_value, t.dict_type, t.list_class, t.is_default, t.status, t.create_by, sysdate(), t.remark
from (
    select 1 as dict_sort, 'Windows 10' as dict_label, 'Windows 10' as dict_value, 'erp_asset_os_type' as dict_type, 'primary' as list_class, 'N' as is_default, '0' as status, 'admin' as create_by, '桌面操作系统' as remark
    union all select 2, 'Windows 11', 'Windows 11', 'erp_asset_os_type', 'primary', 'N', '0', 'admin', '桌面操作系统'
    union all select 3, 'Windows Server 2016', 'Windows Server 2016', 'erp_asset_os_type', 'primary', 'N', '0', 'admin', '服务器操作系统'
    union all select 4, 'Windows Server 2019', 'Windows Server 2019', 'erp_asset_os_type', 'primary', 'N', '0', 'admin', '服务器操作系统'
    union all select 5, 'Windows Server 2022', 'Windows Server 2022', 'erp_asset_os_type', 'primary', 'N', '0', 'admin', '服务器操作系统'
    union all select 6, 'Ubuntu 22.04', 'Ubuntu 22.04', 'erp_asset_os_type', 'success', 'N', '0', 'admin', '服务器操作系统'
    union all select 7, 'CentOS 7', 'CentOS 7', 'erp_asset_os_type', 'success', 'N', '0', 'admin', '服务器操作系统'
    union all select 8, 'Rocky Linux 9', 'Rocky Linux 9', 'erp_asset_os_type', 'success', 'N', '0', 'admin', '服务器操作系统'
    union all select 9, '银河麒麟 V10', '银河麒麟 V10', 'erp_asset_os_type', 'warning', 'N', '0', 'admin', '国产操作系统'
    union all select 10, '统信 UOS 20', '统信 UOS 20', 'erp_asset_os_type', 'warning', 'N', '0', 'admin', '国产操作系统'
    union all select 11, 'macOS 14', 'macOS 14', 'erp_asset_os_type', 'info', 'N', '0', 'admin', '桌面操作系统'
    union all select 12, 'VMware ESXi 8.0', 'VMware ESXi 8.0', 'erp_asset_os_type', 'info', 'N', '0', 'admin', '虚拟化平台'
    union all select 13, 'Hyper-V', 'Hyper-V', 'erp_asset_os_type', 'info', 'N', '0', 'admin', '虚拟化平台'
    union all select 14, 'KVM', 'KVM', 'erp_asset_os_type', 'info', 'N', '0', 'admin', '虚拟化平台'
    union all select 15, '华为 FusionCompute', '华为 FusionCompute', 'erp_asset_os_type', 'info', 'N', '0', 'admin', '虚拟化平台'
) t
where not exists (select 1 from sys_dict_data where dict_type = 'erp_asset_os_type');
