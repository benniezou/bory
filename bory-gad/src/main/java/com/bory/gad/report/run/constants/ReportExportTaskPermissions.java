package com.bory.gad.report.run.constants;

/** GAD-11 批次9B 报表导出任务权限码（与菜单 SQL 一一对应）。 */
public final class ReportExportTaskPermissions {

    public static final String LIST = "gad:report:export-task:list";
    public static final String QUERY = "gad:report:export-task:query";
    public static final String ADD = "gad:report:export-task:add";
    public static final String START = "gad:report:export-task:start";
    public static final String COMPLETE = "gad:report:export-task:complete";
    public static final String FAIL = "gad:report:export-task:fail";
    public static final String CANCEL = "gad:report:export-task:cancel";
    public static final String EXPIRE = "gad:report:export-task:expire";

    private ReportExportTaskPermissions() {
    }
}
