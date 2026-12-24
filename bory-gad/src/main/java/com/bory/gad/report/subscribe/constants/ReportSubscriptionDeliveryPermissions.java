package com.bory.gad.report.subscribe.constants;

/** GAD-11 批次9B 报表订阅发送记录权限码（与菜单 SQL 一一对应）。 */
public final class ReportSubscriptionDeliveryPermissions {

    public static final String LIST = "gad:report:subscription-delivery:list";
    public static final String QUERY = "gad:report:subscription-delivery:query";
    public static final String ADD = "gad:report:subscription-delivery:add";
    public static final String SEND = "gad:report:subscription-delivery:send";
    public static final String COMPLETE = "gad:report:subscription-delivery:complete";
    public static final String FAIL = "gad:report:subscription-delivery:fail";

    private ReportSubscriptionDeliveryPermissions() {
    }
}
