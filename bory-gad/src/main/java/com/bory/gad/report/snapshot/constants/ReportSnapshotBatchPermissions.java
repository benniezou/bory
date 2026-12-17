package com.bory.gad.report.snapshot.constants;

/** GAD-11 批次9C 统计快照批次权限码（与菜单 SQL 20261217_gad11_snapshot_governance_menu.sql 一一对应）。 */
public final class ReportSnapshotBatchPermissions {

    public static final String LIST = "gad:report:snapshot-batch:list";
    public static final String QUERY = "gad:report:snapshot-batch:query";
    public static final String ADD = "gad:report:snapshot-batch:add";
    public static final String COMPLETE = "gad:report:snapshot-batch:complete";
    public static final String FAIL = "gad:report:snapshot-batch:fail";

    private ReportSnapshotBatchPermissions() {
    }
}
