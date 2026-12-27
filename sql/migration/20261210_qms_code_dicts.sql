-- ============================================================================
-- 质量管理基础数据：编码规则 + 单位/检测方法字典
-- 1) sys_code_rule 新增 QMS_ITEM / QMS_PLAN / QMS_PATROL 三条规则，
--    检验项目、检验方案、巡检规则新增时编码留空由 IBusinessCodeService 发号
-- 2) qms_unit / qms_method 供检验项目「默认单位」「默认方法」下拉使用；
--    字典值与标签同文，库里存的就是显示文本，历史自由文本无需迁移
-- 3) 脚本可重复执行，重跑不产生重复行
-- ============================================================================

insert into sys_dict_type(dict_name, dict_type, status, create_by, create_time, remark)
select 'QMS计量单位', 'qms_unit', '0', 'admin', sysdate(), '检验项目默认单位下拉，前端可搜索并允许手工新增'
where not exists (select 1 from sys_dict_type where dict_type = 'qms_unit');

insert into sys_dict_type(dict_name, dict_type, status, create_by, create_time, remark)
select 'QMS检测方法', 'qms_method', '0', 'admin', sysdate(), '检验项目默认方法下拉，前端可搜索并允许手工新增'
where not exists (select 1 from sys_dict_type where dict_type = 'qms_method');

insert into sys_dict_data(dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
select t.dict_sort, t.dict_label, t.dict_value, t.dict_type, t.list_class, t.is_default, t.status, t.create_by, sysdate(), t.remark
from (
    select 1 as dict_sort, '个' as dict_label, '个' as dict_value, 'qms_unit' as dict_type, 'primary' as list_class, 'N' as is_default, '0' as status, 'admin' as create_by, '计数单位' as remark
    union all select 2, '件', '件', 'qms_unit', 'primary', 'N', '0', 'admin', '计数单位'
    union all select 3, '台', '台', 'qms_unit', 'primary', 'N', '0', 'admin', '计数单位'
    union all select 4, '套', '套', 'qms_unit', 'primary', 'N', '0', 'admin', '计数单位'
    union all select 5, '只', '只', 'qms_unit', 'primary', 'N', '0', 'admin', '计数单位'
    union all select 6, '卷', '卷', 'qms_unit', 'primary', 'N', '0', 'admin', '计数单位'
    union all select 7, 'm', 'm', 'qms_unit', 'info', 'N', '0', 'admin', '长度单位'
    union all select 8, 'cm', 'cm', 'qms_unit', 'info', 'N', '0', 'admin', '长度单位'
    union all select 9, 'mm', 'mm', 'qms_unit', 'info', 'N', '0', 'admin', '长度单位'
    union all select 10, 'μm', 'μm', 'qms_unit', 'info', 'N', '0', 'admin', '长度单位'
    union all select 11, 'kg', 'kg', 'qms_unit', 'warning', 'N', '0', 'admin', '质量单位'
    union all select 12, 'g', 'g', 'qms_unit', 'warning', 'N', '0', 'admin', '质量单位'
    union all select 13, 'mg', 'mg', 'qms_unit', 'warning', 'N', '0', 'admin', '质量单位'
    union all select 14, 't', 't', 'qms_unit', 'warning', 'N', '0', 'admin', '质量单位'
    union all select 15, 'L', 'L', 'qms_unit', 'warning', 'N', '0', 'admin', '体积单位'
    union all select 16, 'mL', 'mL', 'qms_unit', 'warning', 'N', '0', 'admin', '体积单位'
    union all select 17, '%', '%', 'qms_unit', 'success', 'N', '0', 'admin', '比率单位'
    union all select 18, 'ppm', 'ppm', 'qms_unit', 'success', 'N', '0', 'admin', '比率单位'
    union all select 19, '℃', '℃', 'qms_unit', 'danger', 'N', '0', 'admin', '温度单位'
    union all select 20, 's', 's', 'qms_unit', 'info', 'N', '0', 'admin', '时间单位'
    union all select 21, 'min', 'min', 'qms_unit', 'info', 'N', '0', 'admin', '时间单位'
    union all select 22, 'h', 'h', 'qms_unit', 'info', 'N', '0', 'admin', '时间单位'
    union all select 23, 'V', 'V', 'qms_unit', 'info', 'N', '0', 'admin', '电学单位'
    union all select 24, 'A', 'A', 'qms_unit', 'info', 'N', '0', 'admin', '电学单位'
    union all select 25, 'Ω', 'Ω', 'qms_unit', 'info', 'N', '0', 'admin', '电学单位'
    union all select 26, 'W', 'W', 'qms_unit', 'info', 'N', '0', 'admin', '电学单位'
    union all select 27, 'N', 'N', 'qms_unit', 'info', 'N', '0', 'admin', '力学单位'
    union all select 28, 'MPa', 'MPa', 'qms_unit', 'info', 'N', '0', 'admin', '力学单位'
    union all select 29, 'bar', 'bar', 'qms_unit', 'info', 'N', '0', 'admin', '力学单位'
    union all select 30, 'dBA', 'dBA', 'qms_unit', 'info', 'N', '0', 'admin', '声学单位'
) t
where not exists (select 1 from sys_dict_data where dict_type = 'qms_unit');

insert into sys_dict_data(dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
select t.dict_sort, t.dict_label, t.dict_value, t.dict_type, t.list_class, t.is_default, t.status, t.create_by, sysdate(), t.remark
from (
    select 1 as dict_sort, '目测检查' as dict_label, '目测检查' as dict_value, 'qms_method' as dict_type, 'info' as list_class, 'N' as is_default, '0' as status, 'admin' as create_by, '外观检验方法' as remark
    union all select 2, '外观检验', '外观检验', 'qms_method', 'info', 'N', '0', 'admin', '外观检验方法'
    union all select 3, '卡尺测量', '卡尺测量', 'qms_method', 'primary', 'N', '0', 'admin', '尺寸测量'
    union all select 4, '千分尺测量', '千分尺测量', 'qms_method', 'primary', 'N', '0', 'admin', '尺寸测量'
    union all select 5, '塞规/塞尺测量', '塞规/塞尺测量', 'qms_method', 'primary', 'N', '0', 'admin', '尺寸测量'
    union all select 6, '高度规测量', '高度规测量', 'qms_method', 'primary', 'N', '0', 'admin', '尺寸测量'
    union all select 7, '三坐标测量', '三坐标测量', 'qms_method', 'primary', 'N', '0', 'admin', '尺寸测量'
    union all select 8, '二次元影像测量', '二次元影像测量', 'qms_method', 'primary', 'N', '0', 'admin', '尺寸测量'
    union all select 9, '粗糙度仪测量', '粗糙度仪测量', 'qms_method', 'primary', 'N', '0', 'admin', '表面测量'
    union all select 10, '硬度计测试', '硬度计测试', 'qms_method', 'warning', 'N', '0', 'admin', '材料性能'
    union all select 11, '拉力测试', '拉力测试', 'qms_method', 'warning', 'N', '0', 'admin', '材料性能'
    union all select 12, '光谱分析', '光谱分析', 'qms_method', 'warning', 'N', '0', 'admin', '材料性能'
    union all select 13, '金相分析', '金相分析', 'qms_method', 'warning', 'N', '0', 'admin', '材料性能'
    union all select 14, '盐雾试验', '盐雾试验', 'qms_method', 'warning', 'N', '0', 'admin', '环境试验'
    union all select 15, '色差仪测量', '色差仪测量', 'qms_method', 'success', 'N', '0', 'admin', '颜色检验'
    union all select 16, '万用表测量', '万用表测量', 'qms_method', 'success', 'N', '0', 'admin', '电气测试'
    union all select 17, '绝缘电阻测试', '绝缘电阻测试', 'qms_method', 'success', 'N', '0', 'admin', '电气测试'
    union all select 18, '耐压测试', '耐压测试', 'qms_method', 'success', 'N', '0', 'admin', '电气测试'
    union all select 19, '接地电阻测试', '接地电阻测试', 'qms_method', 'success', 'N', '0', 'admin', '电气测试'
    union all select 20, '功能测试', '功能测试', 'qms_method', 'success', 'N', '0', 'admin', '功能验证'
    union all select 21, '其他', '其他', 'qms_method', 'info', 'N', '0', 'admin', '其他方法'
) t
where not exists (select 1 from sys_dict_data where dict_type = 'qms_method');

-- 编码规则：与既有 QMS_* 规则同列风格（前缀 + 年月 + 4 位月流水）；
-- sys_code_rule.id 无自增，显式给雪花形态的固定 id
insert into sys_code_rule(id, rule_code, rule_name, prefix, date_format, sequence_length, reset_type, status, create_time, update_time)
select 2128990000000000001, 'QMS_ITEM', '检验项目编码', 'ITM', 'yyyyMM', 4, 'MONTH', '0', sysdate(), sysdate()
where not exists (select 1 from sys_code_rule where rule_code = 'QMS_ITEM');

insert into sys_code_rule(id, rule_code, rule_name, prefix, date_format, sequence_length, reset_type, status, create_time, update_time)
select 2128990000000000002, 'QMS_PLAN', '检验方案编码', 'IP', 'yyyyMM', 4, 'MONTH', '0', sysdate(), sysdate()
where not exists (select 1 from sys_code_rule where rule_code = 'QMS_PLAN');

insert into sys_code_rule(id, rule_code, rule_name, prefix, date_format, sequence_length, reset_type, status, create_time, update_time)
select 2128990000000000003, 'QMS_PATROL', '巡检规则编码', 'PTR', 'yyyyMM', 4, 'MONTH', '0', sysdate(), sysdate()
where not exists (select 1 from sys_code_rule where rule_code = 'QMS_PATROL');
