package com.bory.gad.report.catalog.constants;

/** GAD-11 报表分类权限码（与菜单 SQL 20261217_gad11_catalog_menu.sql 一一对应，共 5 个）。 */
public final class ReportCategoryPermissions {

    public static final String LIST = "gad:report:category:list";
    public static final String QUERY = "gad:report:category:query";
    public static final String ADD = "gad:report:category:add";
    public static final String EDIT = "gad:report:category:edit";
    public static final String STATUS = "gad:report:category:status";

    private ReportCategoryPermissions() {
    }
}
