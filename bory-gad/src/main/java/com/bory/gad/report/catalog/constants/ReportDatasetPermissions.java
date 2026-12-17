package com.bory.gad.report.catalog.constants;

/** GAD-11 报表数据集权限码（与菜单 SQL 20261217_gad11_catalog_menu.sql 一一对应，共 5 个）。 */
public final class ReportDatasetPermissions {

    public static final String LIST = "gad:report:dataset:list";
    public static final String QUERY = "gad:report:dataset:query";
    public static final String ADD = "gad:report:dataset:add";
    public static final String EDIT = "gad:report:dataset:edit";
    public static final String STATUS = "gad:report:dataset:status";

    private ReportDatasetPermissions() {
    }
}
