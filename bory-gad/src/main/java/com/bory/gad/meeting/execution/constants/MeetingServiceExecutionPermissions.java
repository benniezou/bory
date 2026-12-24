package com.bory.gad.meeting.execution.constants;

/** GAD-04 批次5D 会议服务执行记录权限码（与菜单 SQL 20261217_gad04_execution_menu.sql 一一对应，共 5 个）。 */
public final class MeetingServiceExecutionPermissions {

    private MeetingServiceExecutionPermissions() {
    }

    public static final String LIST = "gad:meeting:service-execution:list";
    public static final String QUERY = "gad:meeting:service-execution:query";
    public static final String ADD = "gad:meeting:service-execution:add";
    public static final String COMPLETE = "gad:meeting:service-execution:complete";
    public static final String ACCEPT = "gad:meeting:service-execution:accept";
}
