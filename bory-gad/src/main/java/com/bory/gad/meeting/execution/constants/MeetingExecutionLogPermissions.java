package com.bory.gad.meeting.execution.constants;

/** GAD-04 批次5D 会议执行日志权限码（与菜单 SQL 20261217_gad04_execution_menu.sql 一一对应，共 11 个）。 */
public final class MeetingExecutionLogPermissions {

    private MeetingExecutionLogPermissions() {
    }

    public static final String LIST = "gad:meeting:execution-log:list";
    public static final String QUERY = "gad:meeting:execution-log:query";
    public static final String START = "gad:meeting:execution-log:start";
    public static final String PAUSE = "gad:meeting:execution-log:pause";
    public static final String RESUME = "gad:meeting:execution-log:resume";
    public static final String END = "gad:meeting:execution-log:end";
    public static final String POSTPONE = "gad:meeting:execution-log:postpone";
    public static final String CANCEL = "gad:meeting:execution-log:cancel";
    public static final String EXTEND = "gad:meeting:execution-log:extend";
    public static final String EXCEPTION = "gad:meeting:execution-log:exception";
    public static final String RECORD = "gad:meeting:execution-log:record";
}
