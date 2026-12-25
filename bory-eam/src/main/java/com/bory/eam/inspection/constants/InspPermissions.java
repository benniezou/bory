package com.bory.eam.inspection.constants;

/** 统一巡检引擎权限码（ADM 巡检/EAM 点检/EAM 保养，独立于旧 affair inspection 权限）。 */
public final class InspPermissions {

    public static final String LIBRARY_LIST = "gad:insp:library:list";
    public static final String LIBRARY_EDIT = "gad:insp:library:edit";

    public static final String PLAN_LIST = "gad:insp:plan:list";
    public static final String PLAN_EDIT = "gad:insp:plan:edit";
    public static final String PLAN_GENERATE = "gad:insp:plan:generate";

    public static final String TASK_LIST = "gad:insp:task:list";
    public static final String TASK_QUERY = "gad:insp:task:query";
    public static final String TASK_EXECUTE = "gad:insp:task:execute";
    public static final String TASK_ACCEPT = "gad:insp:task:accept";

    public static final String RECORD_LIST = "gad:insp:record:list";
    public static final String RECORD_QUERY = "gad:insp:record:query";

    public static final String RECTIFICATION_LIST = "gad:insp:rectification:list";
    public static final String RECTIFICATION_QUERY = "gad:insp:rectification:query";
    public static final String RECTIFICATION_ASSIGN = "gad:insp:rectification:assign";
    public static final String RECTIFICATION_HANDLE = "gad:insp:rectification:handle";
    public static final String RECTIFICATION_SUBMIT = "gad:insp:rectification:submit";
    public static final String RECTIFICATION_REVIEW = "gad:insp:rectification:review";
    public static final String RECTIFICATION_CANCEL = "gad:insp:rectification:cancel";

    public static final String MAINT_LIST = "gad:eam:maint:list";
    public static final String MAINT_QUERY = "gad:eam:maint:query";
    public static final String MAINT_EDIT = "gad:eam:maint:edit";
    public static final String MAINT_GENERATE = "gad:eam:maint:generate";
    public static final String MAINT_EXECUTE = "gad:eam:maint:execute";
    public static final String MAINT_ACCEPT = "gad:eam:maint:accept";

    private InspPermissions() {
    }
}
