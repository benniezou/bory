package com.bory.eam.inspection.constants;

/** 统一巡检引擎权限码（ADM 巡检/EAM 点检/EAM 保养，独立于旧 affair inspection 权限）。 */
public final class InspPermissions {

    public static final String LIBRARY_LIST = "eam:insp:library:list";
    public static final String LIBRARY_EDIT = "eam:insp:library:edit";

    public static final String PLAN_LIST = "eam:insp:plan:list";
    public static final String PLAN_EDIT = "eam:insp:plan:edit";
    public static final String PLAN_GENERATE = "eam:insp:plan:generate";

    public static final String TASK_LIST = "eam:insp:task:list";
    public static final String TASK_QUERY = "eam:insp:task:query";
    public static final String TASK_EXECUTE = "eam:insp:task:execute";
    public static final String TASK_ACCEPT = "eam:insp:task:accept";

    public static final String RECORD_LIST = "eam:insp:record:list";
    public static final String RECORD_QUERY = "eam:insp:record:query";

    public static final String RECTIFICATION_LIST = "eam:insp:rectification:list";
    public static final String RECTIFICATION_QUERY = "eam:insp:rectification:query";
    public static final String RECTIFICATION_ASSIGN = "eam:insp:rectification:assign";
    public static final String RECTIFICATION_HANDLE = "eam:insp:rectification:handle";
    public static final String RECTIFICATION_SUBMIT = "eam:insp:rectification:submit";
    public static final String RECTIFICATION_REVIEW = "eam:insp:rectification:review";
    public static final String RECTIFICATION_CANCEL = "eam:insp:rectification:cancel";

    public static final String MAINT_LIST = "eam:maint:list";
    public static final String MAINT_QUERY = "eam:maint:query";
    public static final String MAINT_EDIT = "eam:maint:edit";
    public static final String MAINT_GENERATE = "eam:maint:generate";
    public static final String MAINT_EXECUTE = "eam:maint:execute";
    public static final String MAINT_ACCEPT = "eam:maint:accept";

    private InspPermissions() {
    }
}
