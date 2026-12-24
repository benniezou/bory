package com.bory.gad.report.snapshot.constants;

/** GAD-11 批次9C 统计快照明细权限码（与菜单 SQL 20261217_gad11_snapshot_governance_menu.sql 一一对应）。 */
public final class ReportSnapshotDataPermissions {

    public static final String LIST = "gad:report:snapshot-data:list";
    public static final String QUERY = "gad:report:snapshot-data:query";
    public static final String APPEND = "gad:report:snapshot-data:append";

    private ReportSnapshotDataPermissions() {
    }
}
