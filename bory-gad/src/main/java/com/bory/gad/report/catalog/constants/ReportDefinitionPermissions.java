package com.bory.gad.report.catalog.constants;

/** GAD-11 报表定义权限码（与菜单 SQL 20261217_gad11_catalog_menu.sql 一一对应，共 7 个）。 */
public final class ReportDefinitionPermissions {

    public static final String LIST = "gad:report:definition:list";
    public static final String QUERY = "gad:report:definition:query";
    public static final String ADD = "gad:report:definition:add";
    public static final String EDIT = "gad:report:definition:edit";
    public static final String PUBLISH = "gad:report:definition:publish";
    public static final String STATUS = "gad:report:definition:status";
    public static final String NEW_VERSION = "gad:report:definition:new-version";

    private ReportDefinitionPermissions() {
    }
}
