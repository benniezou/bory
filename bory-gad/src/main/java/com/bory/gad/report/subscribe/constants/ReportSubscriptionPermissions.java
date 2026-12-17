package com.bory.gad.report.subscribe.constants;

/** GAD-11 批次9B 报表订阅权限码（与菜单 SQL 一一对应）。 */
public final class ReportSubscriptionPermissions {

    public static final String LIST = "gad:report:subscription:list";
    public static final String QUERY = "gad:report:subscription:query";
    public static final String ADD = "gad:report:subscription:add";
    public static final String EDIT = "gad:report:subscription:edit";
    public static final String STATUS = "gad:report:subscription:status";

    private ReportSubscriptionPermissions() {
    }
}
