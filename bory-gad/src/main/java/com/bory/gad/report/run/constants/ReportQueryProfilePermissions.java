package com.bory.gad.report.run.constants;

/** GAD-11 批次9B 用户报表查询方案权限码（与菜单 SQL 一一对应）。 */
public final class ReportQueryProfilePermissions {

    public static final String LIST = "gad:report:query-profile:list";
    public static final String QUERY = "gad:report:query-profile:query";
    public static final String ADD = "gad:report:query-profile:add";
    public static final String EDIT = "gad:report:query-profile:edit";
    public static final String DEFAULT = "gad:report:query-profile:default";
    public static final String STATUS = "gad:report:query-profile:status";

    private ReportQueryProfilePermissions() {
    }
}
