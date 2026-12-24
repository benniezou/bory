package com.bory.gad.report.run.constants;

/** GAD-11 批次9B 报表运行结果文件权限码（与菜单 SQL 一一对应）。 */
public final class ReportRunFilePermissions {

    public static final String LIST = "gad:report:run-file:list";
    public static final String QUERY = "gad:report:run-file:query";
    public static final String ADD = "gad:report:run-file:add";
    public static final String INVALIDATE = "gad:report:run-file:invalidate";

    private ReportRunFilePermissions() {
    }
}
