package com.bory.gad.report.governance.constants;

/** GAD-11 批次9C 报表访问审计权限码（与菜单 SQL 20261217_gad11_snapshot_governance_menu.sql 一一对应）。 */
public final class ReportAccessAuditPermissions {

    public static final String LIST = "gad:report:access-audit:list";
    public static final String QUERY = "gad:report:access-audit:query";
    public static final String RECORD = "gad:report:access-audit:record";

    private ReportAccessAuditPermissions() {
    }
}
