package com.bory.gad.dorm.fee.constants;

/** GAD-06 批次6D 宿舍费用账单明细权限码（与菜单 SQL 20261217_gad06_fee_menu.sql 一一对应，共 6 个）。 */
public final class DormBillLinePermissions {

    public static final String LIST = "gad:dorm:bill-line:list";
    public static final String QUERY = "gad:dorm:bill-line:query";
    public static final String ADD = "gad:dorm:bill-line:add";
    public static final String EDIT = "gad:dorm:bill-line:edit";
    public static final String DELETE = "gad:dorm:bill-line:delete";
    public static final String REPLACE = "gad:dorm:bill-line:replace";

    private DormBillLinePermissions() {
    }
}
