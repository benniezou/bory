-- ============================================================================
-- IT 设备档案：设备编号（自动生成）+「信息设备地点」用途 + 便携有线 MAC
-- 1) 编码规则 IT_DEVICE（IT-yyyyMM-NNNN，按月重置），四张 IT 档案表新增 device_code
--    asset_it_computer / asset_it_portable / asset_it_info_device / asset_server_info
-- 2) 现存有效行一次性回填连续编号，并把当月流水对齐到最大序号
-- 3) 字典 erp_site_usage 增加「信息设备地点」IT_EQUIPMENT（服务器机柜位置选择器）
-- 4) asset_it_portable 增加 wired_mac（便携设备可能存在有线网口）
-- 注意：device_code 允许 NULL（软删除行不再占号），唯一索引兜底防重号
-- ============================================================================

-- ---------- 1. 编码规则 ----------
insert into sys_code_rule(id, rule_code, rule_name, prefix, date_format, sequence_length, reset_type, status, create_time, update_time)
select 2128990000000000004, 'IT_DEVICE', 'IT设备编号', 'IT', 'yyyyMM', 4, 'MONTH', '0', sysdate(), sysdate()
where not exists (select 1 from sys_code_rule where rule_code = 'IT_DEVICE');

-- ---------- 2. 结构变更 ----------
alter table asset_it_computer
    add column device_code varchar(64) null comment '设备编号（编码规则 IT_DEVICE 自动生成）' after asset_id;

alter table asset_it_portable
    add column device_code varchar(64) null comment '设备编号（编码规则 IT_DEVICE 自动生成）' after asset_id;

alter table asset_it_info_device
    add column device_code varchar(64) null comment '设备编号（编码规则 IT_DEVICE 自动生成）' after asset_id;

alter table asset_server_info
    add column device_code varchar(64) null comment '设备编号（编码规则 IT_DEVICE 自动生成）' after asset_id;

alter table asset_it_portable
    add column wired_mac varchar(32) null comment '有线 MAC（便携设备如有有线网口）' after wifi_mac;

-- ---------- 3. 现存行回填 ----------
create temporary table tmp_it_device_seq as
select tbl, id, row_number() over (order by tbl_order, id) as rn
from (
    select 'asset_it_computer' as tbl, id, 1 as tbl_order from asset_it_computer
    union all
    select 'asset_it_portable', id, 2 from asset_it_portable
    union all
    select 'asset_server_info', id, 3 from asset_server_info
    union all
    select 'asset_it_info_device', id, 4 from asset_it_info_device
) t;

update asset_it_computer q
    join tmp_it_device_seq s on s.tbl = 'asset_it_computer' and s.id = q.id
set q.device_code = concat('IT-', date_format(sysdate(), '%Y%m'), '-', lpad(s.rn, 4, '0'));

update asset_it_portable q
    join tmp_it_device_seq s on s.tbl = 'asset_it_portable' and s.id = q.id
set q.device_code = concat('IT-', date_format(sysdate(), '%Y%m'), '-', lpad(s.rn, 4, '0'));

update asset_server_info q
    join tmp_it_device_seq s on s.tbl = 'asset_server_info' and s.id = q.id
set q.device_code = concat('IT-', date_format(sysdate(), '%Y%m'), '-', lpad(s.rn, 4, '0'));

update asset_it_info_device q
    join tmp_it_device_seq s on s.tbl = 'asset_it_info_device' and s.id = q.id
set q.device_code = concat('IT-', date_format(sysdate(), '%Y%m'), '-', lpad(s.rn, 4, '0'));

insert into sys_code_sequence(id, rule_code, period_key, current_value, update_time)
select 2128990000000000101, 'IT_DEVICE', date_format(sysdate(), '%Y%m'), coalesce(max(rn), 0), sysdate()
from tmp_it_device_seq s
where not exists (
    select 1 from sys_code_sequence where rule_code = 'IT_DEVICE' and period_key = date_format(sysdate(), '%Y%m')
);

drop temporary table tmp_it_device_seq;

-- ---------- 4. 唯一索引 ----------
alter table asset_it_computer add unique key uk_it_comp_device_code (device_code);
alter table asset_it_portable add unique key uk_it_port_device_code (device_code);
alter table asset_it_info_device add unique key uk_it_info_device_code (device_code);
alter table asset_server_info add unique key uk_server_device_code (device_code);

-- ---------- 5. 地点用途字典：信息设备地点 ----------
insert into sys_dict_data(dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
select 10, '信息设备地点', 'IT_EQUIPMENT', 'erp_site_usage', 'primary', 'N', '0', 'admin', sysdate(), '机房机柜等 IT 设备点位，服务器机柜位置选择器使用'
where not exists (select 1 from sys_dict_data where dict_type = 'erp_site_usage' and dict_value = 'IT_EQUIPMENT');
