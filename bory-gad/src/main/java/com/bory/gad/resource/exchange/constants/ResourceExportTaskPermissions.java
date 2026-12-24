package com.bory.gad.resource.exchange.constants;

/**
 * 资源导出任务权限码，与菜单 5770-5775 一一对应。
 */
public final class ResourceExportTaskPermissions {

    private ResourceExportTaskPermissions() {
    }

    public static final String LIST = "gad:resource:export:list";
    public static final String QUERY = "gad:resource:export:query";
    public static final String ADD = "gad:resource:export:add";
    public static final String COMPLETE = "gad:resource:export:complete";
    public static final String FAIL = "gad:resource:export:fail";
    public static final String EXPIRE = "gad:resource:export:expire";
}
