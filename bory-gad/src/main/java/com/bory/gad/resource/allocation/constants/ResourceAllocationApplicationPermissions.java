package com.bory.gad.resource.allocation.constants;

/**
 * 办公资源分配申请权限标识（与菜单 5700-5708 一一对应）。
 */
public final class ResourceAllocationApplicationPermissions {

    private ResourceAllocationApplicationPermissions() {
    }

    public static final String LIST = "gad:resource:alloc-app:list";
    public static final String QUERY = "gad:resource:alloc-app:query";
    public static final String ADD = "gad:resource:alloc-app:add";
    public static final String EDIT = "gad:resource:alloc-app:edit";
    public static final String SUBMIT = "gad:resource:alloc-app:submit";
    public static final String REVIEW = "gad:resource:alloc-app:review";
    public static final String CONFIRM = "gad:resource:alloc-app:confirm";
    public static final String WITHDRAW = "gad:resource:alloc-app:withdraw";
    public static final String CANCEL = "gad:resource:alloc-app:cancel";
}
