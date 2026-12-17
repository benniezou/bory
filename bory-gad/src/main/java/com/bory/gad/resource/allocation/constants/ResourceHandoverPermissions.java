package com.bory.gad.resource.allocation.constants;

/**
 * 办公资源交接权限标识（与菜单 5725-5732 一一对应）。
 */
public final class ResourceHandoverPermissions {

    private ResourceHandoverPermissions() {
    }

    public static final String LIST = "gad:resource:handover:list";
    public static final String QUERY = "gad:resource:handover:query";
    public static final String ADD = "gad:resource:handover:add";
    public static final String EDIT = "gad:resource:handover:edit";
    public static final String SUBMIT = "gad:resource:handover:submit";
    public static final String CONFIRM = "gad:resource:handover:confirm";
    public static final String REJECT = "gad:resource:handover:reject";
    public static final String CANCEL = "gad:resource:handover:cancel";
}
