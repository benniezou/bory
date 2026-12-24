package com.bory.gad.resource.usage.constants;

/**
 * 资源维护权限标识（与菜单 5935-5944 保持一致）。
 */
public final class ResourceMaintenancePermissions {

    private ResourceMaintenancePermissions() {
    }

    public static final String LIST = "gad:resource:maintenance:list";
    public static final String QUERY = "gad:resource:maintenance:query";
    public static final String ADD = "gad:resource:maintenance:add";
    public static final String EDIT = "gad:resource:maintenance:edit";
    public static final String LINE = "gad:resource:maintenance:line";
    public static final String PLAN = "gad:resource:maintenance:plan";
    public static final String START = "gad:resource:maintenance:start";
    public static final String FINISH = "gad:resource:maintenance:finish";
    public static final String ACCEPT = "gad:resource:maintenance:accept";
    public static final String CANCEL = "gad:resource:maintenance:cancel";
}
