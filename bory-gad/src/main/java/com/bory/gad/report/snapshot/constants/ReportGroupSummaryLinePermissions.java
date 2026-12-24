package com.bory.gad.report.snapshot.constants;

/** GAD-11 批次9C 集团汇总明细权限码（与菜单 SQL 20261217_gad11_snapshot_governance_menu.sql 一一对应）。 */
public final class ReportGroupSummaryLinePermissions {

    public static final String LIST = "gad:report:group-summary-line:list";
    public static final String QUERY = "gad:report:group-summary-line:query";
    public static final String APPEND = "gad:report:group-summary-line:append";

    private ReportGroupSummaryLinePermissions() {
    }
}
