package com.bory.gad.resource.exchange.constants;

/**
 * 资源查询方案权限码，与菜单 5785-5790 一一对应。
 */
public final class ResourceQueryProfilePermissions {

    private ResourceQueryProfilePermissions() {
    }

    public static final String LIST = "gad:resource:query-profile:list";
    public static final String QUERY = "gad:resource:query-profile:query";
    public static final String ADD = "gad:resource:query-profile:add";
    public static final String EDIT = "gad:resource:query-profile:edit";
    public static final String DELETE = "gad:resource:query-profile:delete";
    public static final String DEFAULT = "gad:resource:query-profile:default";
}
