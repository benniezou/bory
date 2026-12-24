package com.bory.gad.resource.usage.constants;

/**
 * 资源检查权限标识（与菜单 5950-5954 保持一致）。
 */
public final class ResourceInspectionPermissions {

    private ResourceInspectionPermissions() {
    }

    public static final String LIST = "gad:resource:inspection:list";
    public static final String QUERY = "gad:resource:inspection:query";
    public static final String ADD = "gad:resource:inspection:add";
    public static final String EDIT = "gad:resource:inspection:edit";
    public static final String CANCEL = "gad:resource:inspection:cancel";
}
