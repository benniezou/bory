package com.bory.gad.resource.usage.constants;

/**
 * 资源借用权限标识（与菜单 5920-5929 保持一致）。
 */
public final class ResourceLoanPermissions {

    private ResourceLoanPermissions() {
    }

    public static final String LIST = "gad:resource:loan:list";
    public static final String QUERY = "gad:resource:loan:query";
    public static final String ADD = "gad:resource:loan:add";
    public static final String EDIT = "gad:resource:loan:edit";
    public static final String SUBMIT = "gad:resource:loan:submit";
    public static final String CONFIRM = "gad:resource:loan:confirm";
    public static final String REJECT = "gad:resource:loan:reject";
    public static final String RETURN = "gad:resource:loan:return";
    public static final String OVERDUE = "gad:resource:loan:overdue";
    public static final String CANCEL = "gad:resource:loan:cancel";
}
