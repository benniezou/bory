package com.bory.gad.resource.usage.constants;

/**
 * 资源异常权限标识（与菜单 5960-5967 保持一致）。
 */
public final class ResourceExceptionPermissions {

    private ResourceExceptionPermissions() {
    }

    public static final String LIST = "gad:resource:exception:list";
    public static final String QUERY = "gad:resource:exception:query";
    public static final String ADD = "gad:resource:exception:add";
    public static final String EDIT = "gad:resource:exception:edit";
    public static final String ASSIGN = "gad:resource:exception:assign";
    public static final String PROCESS = "gad:resource:exception:process";
    public static final String RESOLVE = "gad:resource:exception:resolve";
    public static final String VERIFY = "gad:resource:exception:verify";
}
