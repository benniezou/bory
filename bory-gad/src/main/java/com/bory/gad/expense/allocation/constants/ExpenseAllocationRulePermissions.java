package com.bory.gad.expense.allocation.constants;

/** GAD-10 批次8B 费用分摊规则权限码（与菜单 SQL 20261217_gad10_allocation_budget_menu.sql 一一对应，共 7 个）。 */
public final class ExpenseAllocationRulePermissions {

    public static final String LIST = "gad:expense:allocation-rule:list";
    public static final String QUERY = "gad:expense:allocation-rule:query";
    public static final String ADD = "gad:expense:allocation-rule:add";
    public static final String EDIT = "gad:expense:allocation-rule:edit";
    public static final String STATUS = "gad:expense:allocation-rule:status";
    public static final String VERSION = "gad:expense:allocation-rule:version";
    public static final String PREVIEW = "gad:expense:allocation-rule:preview";

    private ExpenseAllocationRulePermissions() {
    }
}
