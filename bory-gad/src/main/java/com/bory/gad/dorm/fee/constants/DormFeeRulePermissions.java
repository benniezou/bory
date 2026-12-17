package com.bory.gad.dorm.fee.constants;

/** GAD-06 批次6D 宿舍收费标准权限码（与菜单 SQL 20261217_gad06_fee_menu.sql 一一对应，共 5 个）。 */
public final class DormFeeRulePermissions {

    public static final String LIST = "gad:dorm:fee-rule:list";
    public static final String QUERY = "gad:dorm:fee-rule:query";
    public static final String ADD = "gad:dorm:fee-rule:add";
    public static final String EDIT = "gad:dorm:fee-rule:edit";
    public static final String STATUS = "gad:dorm:fee-rule:status";

    private DormFeeRulePermissions() {
    }
}
