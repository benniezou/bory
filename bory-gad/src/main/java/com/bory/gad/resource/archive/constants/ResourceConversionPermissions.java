package com.bory.gad.resource.archive.constants;

/**
 * 办公资源形态转换权限标识（与菜单 5670-5677 一一对应）。
 */
public final class ResourceConversionPermissions {

    private ResourceConversionPermissions() {
    }

    public static final String LIST = "gad:resource:conversion:list";
    public static final String QUERY = "gad:resource:conversion:query";
    public static final String ADD = "gad:resource:conversion:add";
    public static final String EDIT = "gad:resource:conversion:edit";
    public static final String SUBMIT = "gad:resource:conversion:submit";
    public static final String REVIEW = "gad:resource:conversion:review";
    public static final String COMPLETE = "gad:resource:conversion:complete";
    public static final String CANCEL = "gad:resource:conversion:cancel";
}
