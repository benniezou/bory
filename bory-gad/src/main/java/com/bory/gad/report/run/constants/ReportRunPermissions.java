package com.bory.gad.report.run.constants;

/** GAD-11 批次9B 报表运行记录权限码（与菜单 SQL 一一对应）。 */
public final class ReportRunPermissions {

    public static final String LIST = "gad:report:run:list";
    public static final String QUERY = "gad:report:run:query";
    public static final String ADD = "gad:report:run:add";
    public static final String START = "gad:report:run:start";
    public static final String COMPLETE = "gad:report:run:complete";
    public static final String FAIL = "gad:report:run:fail";
    public static final String CANCEL = "gad:report:run:cancel";

    private ReportRunPermissions() {
    }
}
