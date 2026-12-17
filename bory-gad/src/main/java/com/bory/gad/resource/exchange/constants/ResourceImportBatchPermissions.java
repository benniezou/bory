package com.bory.gad.resource.exchange.constants;

/**
 * 资源导入批次权限码，与菜单 5755-5761 一一对应。
 */
public final class ResourceImportBatchPermissions {

    private ResourceImportBatchPermissions() {
    }

    public static final String LIST = "gad:resource:import:list";
    public static final String QUERY = "gad:resource:import:query";
    public static final String ADD = "gad:resource:import:add";
    public static final String PRECHECK = "gad:resource:import:precheck";
    public static final String CONFIRM = "gad:resource:import:confirm";
    public static final String CANCEL = "gad:resource:import:cancel";
    public static final String LINE = "gad:resource:import:line";
}
