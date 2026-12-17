package com.bory.gad.expense.base.constants;

/** GAD-10 批次8A 行政费用预算期间权限码（与菜单 SQL 20261217_gad10_base_bill_menu.sql 一一对应，共 5 个）。 */
public final class ExpenseBudgetPeriodPermissions {

    public static final String LIST = "gad:expense:budget-period:list";
    public static final String QUERY = "gad:expense:budget-period:query";
    public static final String ADD = "gad:expense:budget-period:add";
    public static final String EDIT = "gad:expense:budget-period:edit";
    public static final String STATUS = "gad:expense:budget-period:status";

    private ExpenseBudgetPeriodPermissions() {
    }
}
