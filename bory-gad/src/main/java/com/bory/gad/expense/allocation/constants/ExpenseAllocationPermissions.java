package com.bory.gad.expense.allocation.constants;

/** GAD-10 批次8B 费用分摊单权限码（与菜单 SQL 20261217_gad10_allocation_budget_menu.sql 一一对应，共 8 个）。 */
public final class ExpenseAllocationPermissions {

    public static final String LIST = "gad:expense:allocation:list";
    public static final String QUERY = "gad:expense:allocation:query";
    public static final String ADD = "gad:expense:allocation:add";
    public static final String EDIT = "gad:expense:allocation:edit";
    public static final String CONFIRM = "gad:expense:allocation:confirm";
    public static final String CANCEL = "gad:expense:allocation:cancel";
    public static final String VALIDATE = "gad:expense:allocation:validate";
    public static final String RECALC = "gad:expense:allocation:recalc";

    private ExpenseAllocationPermissions() {
    }
}
