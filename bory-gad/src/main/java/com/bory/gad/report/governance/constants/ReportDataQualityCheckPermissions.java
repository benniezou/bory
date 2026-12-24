package com.bory.gad.report.governance.constants;

/** GAD-11 批次9C 报表数据质量检查权限码（与菜单 SQL 20261217_gad11_snapshot_governance_menu.sql 一一对应）。 */
public final class ReportDataQualityCheckPermissions {

    public static final String LIST = "gad:report:data-quality-check:list";
    public static final String QUERY = "gad:report:data-quality-check:query";
    public static final String RECORD = "gad:report:data-quality-check:record";

    private ReportDataQualityCheckPermissions() {
    }
}
