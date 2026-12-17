package com.bory.gad.resource.allocation.constants;

/**
 * 办公资源回收权限标识（与菜单 5740-5747 一一对应）。
 */
public final class ResourceRecoveryPermissions {

    private ResourceRecoveryPermissions() {
    }

    public static final String LIST = "gad:resource:recovery:list";
    public static final String QUERY = "gad:resource:recovery:query";
    public static final String ADD = "gad:resource:recovery:add";
    public static final String EDIT = "gad:resource:recovery:edit";
    public static final String SUBMIT = "gad:resource:recovery:submit";
    public static final String CONFIRM = "gad:resource:recovery:confirm";
    public static final String REJECT = "gad:resource:recovery:reject";
    public static final String CANCEL = "gad:resource:recovery:cancel";
}
