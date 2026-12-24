package com.bory.gad.report.catalog.constants;

/** GAD-11 报表版本历史权限码（与菜单 SQL 20261217_gad11_catalog_menu.sql 一一对应，共 2 个）。 */
public final class ReportDefinitionVersionPermissions {

    public static final String LIST = "gad:report:definition-version:list";
    public static final String QUERY = "gad:report:definition-version:query";

    private ReportDefinitionVersionPermissions() {
    }
}
