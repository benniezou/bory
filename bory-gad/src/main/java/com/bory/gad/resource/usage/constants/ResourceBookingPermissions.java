package com.bory.gad.resource.usage.constants;

/**
 * 资源共享预约权限标识（与菜单 5900-5910 保持一致）。
 */
public final class ResourceBookingPermissions {

    private ResourceBookingPermissions() {
    }

    public static final String LIST = "gad:resource:booking:list";
    public static final String QUERY = "gad:resource:booking:query";
    public static final String ADD = "gad:resource:booking:add";
    public static final String EDIT = "gad:resource:booking:edit";
    public static final String SUBMIT = "gad:resource:booking:submit";
    public static final String CONFIRM = "gad:resource:booking:confirm";
    public static final String REJECT = "gad:resource:booking:reject";
    public static final String CHECKIN = "gad:resource:booking:checkin";
    public static final String CHECKOUT = "gad:resource:booking:checkout";
    public static final String CANCEL = "gad:resource:booking:cancel";
    public static final String NOSHOW = "gad:resource:booking:noshow";
}
