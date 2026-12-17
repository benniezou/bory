package com.bory.gad.report.catalog.constants;

/** GAD-11 报表指标权限码（与菜单 SQL 20261217_gad11_catalog_menu.sql 一一对应，共 5 个）。 */
public final class ReportMetricPermissions {

    public static final String LIST = "gad:report:metric:list";
    public static final String QUERY = "gad:report:metric:query";
    public static final String ADD = "gad:report:metric:add";
    public static final String EDIT = "gad:report:metric:edit";
    public static final String STATUS = "gad:report:metric:status";

    private ReportMetricPermissions() {
    }
}
