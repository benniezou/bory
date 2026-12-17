package com.bory.gad.meeting.execution.constants;

/** GAD-04 批次5D 会议现场异常权限码（与菜单 SQL 20261217_gad04_execution_menu.sql 一一对应，共 7 个）。 */
public final class MeetingExceptionPermissions {

    private MeetingExceptionPermissions() {
    }

    public static final String LIST = "gad:meeting:exception:list";
    public static final String QUERY = "gad:meeting:exception:query";
    public static final String ADD = "gad:meeting:exception:add";
    public static final String EDIT = "gad:meeting:exception:edit";
    public static final String ASSIGN = "gad:meeting:exception:assign";
    public static final String RESOLVE = "gad:meeting:exception:resolve";
    public static final String VERIFY = "gad:meeting:exception:verify";
}
