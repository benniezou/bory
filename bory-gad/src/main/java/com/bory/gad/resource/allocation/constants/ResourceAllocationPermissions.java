package com.bory.gad.resource.allocation.constants;

/**
 * 办公资源正式分配关系权限标识（与菜单 5715-5720 一一对应）。
 */
public final class ResourceAllocationPermissions {

    private ResourceAllocationPermissions() {
    }

    public static final String LIST = "gad:resource:allocation:list";
    public static final String QUERY = "gad:resource:allocation:query";
    public static final String END = "gad:resource:allocation:end";
    public static final String RECALL = "gad:resource:allocation:recall";
    public static final String EXPIRE = "gad:resource:allocation:expire";
    public static final String HISTORY = "gad:resource:allocation:history";
}
