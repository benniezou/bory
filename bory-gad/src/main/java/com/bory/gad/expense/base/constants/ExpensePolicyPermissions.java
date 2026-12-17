package com.bory.gad.expense.base.constants;

/** GAD-10 批次8A 行政费用政策权限码（与菜单 SQL 20261217_gad10_base_bill_menu.sql 一一对应，共 6 个）。 */
public final class ExpensePolicyPermissions {

    public static final String LIST = "gad:expense:policy:list";
    public static final String QUERY = "gad:expense:policy:query";
    public static final String ADD = "gad:expense:policy:add";
    public static final String EDIT = "gad:expense:policy:edit";
    public static final String STATUS = "gad:expense:policy:status";
    public static final String VERSION = "gad:expense:policy:version";

    private ExpensePolicyPermissions() {
    }
}
