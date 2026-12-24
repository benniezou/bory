package com.bory.gad.report.catalog.constants;

/** GAD-11 数据集字段权限码（与菜单 SQL 20261217_gad11_catalog_menu.sql 一一对应，共 5 个）。 */
public final class ReportDatasetFieldPermissions {

    public static final String LIST = "gad:report:dataset-field:list";
    public static final String QUERY = "gad:report:dataset-field:query";
    public static final String ADD = "gad:report:dataset-field:add";
    public static final String EDIT = "gad:report:dataset-field:edit";
    public static final String STATUS = "gad:report:dataset-field:status";

    private ReportDatasetFieldPermissions() {
    }
}
