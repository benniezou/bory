package com.bory.gad.report.snapshot.constants;

/** GAD-11 批次9C 集团报表汇总批次权限码（与菜单 SQL 20261217_gad11_snapshot_governance_menu.sql 一一对应）。 */
public final class ReportGroupSummaryBatchPermissions {

    public static final String LIST = "gad:report:group-summary-batch:list";
    public static final String QUERY = "gad:report:group-summary-batch:query";
    public static final String ADD = "gad:report:group-summary-batch:add";
    public static final String COMPLETE = "gad:report:group-summary-batch:complete";
    public static final String FAIL = "gad:report:group-summary-batch:fail";

    private ReportGroupSummaryBatchPermissions() {
    }
}
