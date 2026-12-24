package com.bory.gad.report.governance.constants;

/** GAD-11 批次9C 报表访问授权权限码（与菜单 SQL 20261217_gad11_snapshot_governance_menu.sql 一一对应）。 */
public final class ReportPermissionPermissions {

    public static final String LIST = "gad:report:permission:list";
    public static final String QUERY = "gad:report:permission:query";
    public static final String GRANT = "gad:report:permission:grant";
    public static final String REVOKE = "gad:report:permission:revoke";

    private ReportPermissionPermissions() {
    }
}
