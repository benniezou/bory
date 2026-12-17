package com.bory.gad.dorm.fee.constants;

/** GAD-06 批次6D 宿舍费用账单权限码（与菜单 SQL 20261217_gad06_fee_menu.sql 一一对应，共 8 个）。 */
public final class DormBillPermissions {

    public static final String LIST = "gad:dorm:bill:list";
    public static final String QUERY = "gad:dorm:bill:query";
    public static final String ADD = "gad:dorm:bill:add";
    public static final String EDIT = "gad:dorm:bill:edit";
    public static final String CONFIRM = "gad:dorm:bill:confirm";
    public static final String ISSUE = "gad:dorm:bill:issue";
    public static final String PAYMENT = "gad:dorm:bill:payment";
    public static final String VOID = "gad:dorm:bill:void";

    private DormBillPermissions() {
    }
}
