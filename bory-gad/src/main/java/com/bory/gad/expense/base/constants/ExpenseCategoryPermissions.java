package com.bory.gad.expense.base.constants;

/** GAD-10 批次8A 行政费用分类权限码（与菜单 SQL 20261217_gad10_base_bill_menu.sql 一一对应，共 5 个）。 */
public final class ExpenseCategoryPermissions {

    public static final String LIST = "gad:expense:category:list";
    public static final String QUERY = "gad:expense:category:query";
    public static final String ADD = "gad:expense:category:add";
    public static final String EDIT = "gad:expense:category:edit";
    public static final String STATUS = "gad:expense:category:status";

    private ExpenseCategoryPermissions() {
    }
}
