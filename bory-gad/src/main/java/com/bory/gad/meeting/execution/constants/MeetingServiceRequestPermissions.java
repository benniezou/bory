package com.bory.gad.meeting.execution.constants;

/** GAD-04 批次5D 会议服务申请权限码（与菜单 SQL 20261217_gad04_execution_menu.sql 一一对应，共 11 个）。 */
public final class MeetingServiceRequestPermissions {

    private MeetingServiceRequestPermissions() {
    }

    public static final String LIST = "gad:meeting:service-request:list";
    public static final String QUERY = "gad:meeting:service-request:query";
    public static final String ADD = "gad:meeting:service-request:add";
    public static final String EDIT = "gad:meeting:service-request:edit";
    public static final String SUBMIT = "gad:meeting:service-request:submit";
    public static final String CONFIRM = "gad:meeting:service-request:confirm";
    public static final String REJECT = "gad:meeting:service-request:reject";
    public static final String ASSIGN = "gad:meeting:service-request:assign";
    public static final String PROCESS = "gad:meeting:service-request:process";
    public static final String COMPLETE = "gad:meeting:service-request:complete";
    public static final String CANCEL = "gad:meeting:service-request:cancel";
}
