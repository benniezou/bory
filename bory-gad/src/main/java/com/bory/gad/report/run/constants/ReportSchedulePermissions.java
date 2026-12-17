package com.bory.gad.report.run.constants;

/** GAD-11 批次9B 报表定时运行计划权限码（与菜单 SQL 一一对应）。 */
public final class ReportSchedulePermissions {

    public static final String LIST = "gad:report:schedule:list";
    public static final String QUERY = "gad:report:schedule:query";
    public static final String ADD = "gad:report:schedule:add";
    public static final String EDIT = "gad:report:schedule:edit";
    public static final String STATUS = "gad:report:schedule:status";

    private ReportSchedulePermissions() {
    }
}
