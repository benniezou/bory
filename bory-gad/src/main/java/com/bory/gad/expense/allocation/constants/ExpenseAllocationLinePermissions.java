package com.bory.gad.expense.allocation.constants;

/** GAD-10 批次8B 费用分摊明细权限码（与菜单 SQL 20261217_gad10_allocation_budget_menu.sql 一一对应，共 6 个）。 */
public final class ExpenseAllocationLinePermissions {

    public static final String LIST = "gad:expense:allocation-line:list";
    public static final String QUERY = "gad:expense:allocation-line:query";
    public static final String ADD = "gad:expense:allocation-line:add";
    public static final String EDIT = "gad:expense:allocation-line:edit";
    public static final String DELETE = "gad:expense:allocation-line:delete";
    public static final String REPLACE = "gad:expense:allocation-line:replace";

    private ExpenseAllocationLinePermissions() {
    }
}
