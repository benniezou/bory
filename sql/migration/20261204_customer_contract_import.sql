-- ============================================================================
-- 客户合约导入与「禁止导入销售订单」标记
-- 1) customer_contract_line 增加 import_forbidden（0允许 1禁止），销售订单导入时硬拦截
-- 2) 新增配置项 sales.import.contract.mode，控制「无有效合约明细」时的处理策略
--    STRICT=直接拦截（默认）；WARN=仅提示放行；OFF=不校验合约
-- 3) 菜单：客户合约下增加「合约导入」按钮权限
-- 说明：同合约内重复料号由服务层校验，不建唯一键——历史数据可能已存在重复，
--       贸然加唯一键会导致迁移失败，且草稿行重建时物理删除已避开软删占键问题。
-- ============================================================================

alter table customer_contract_line
    add column import_forbidden char(1) not null default '0'
    comment '是否禁止导入销售订单（0允许 1禁止）' after is_tax_included;

insert into sys_config(config_name, config_key, config_value, config_type, create_by, create_time, remark)
values ('销售订单导入-无合约明细策略', 'sales.import.contract.mode', 'STRICT', 'N', 'admin', sysdate(),
        'STRICT=无有效合约明细直接拦截；WARN=仅提示不拦截；OFF=不校验合约');

insert into sys_menu(menu_id, menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
values (3168, '合约导入', 3161, 7, '', null, null, '', 1, 0, 'F', '0', '0', 'customer:contract:import', '#', 'admin', sysdate(), '按客户编码与物料料号导入客户合约');

insert into sys_menu(menu_id, menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
values (3169, '订单导入', 3151, 5, '', null, null, '', 1, 0, 'F', '0', '0', 'sales:order:import', '#', 'admin', sysdate(), '按客户与物料料号校验合约后导入销售订单');
