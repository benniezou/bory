package com.bory.gad.affair.service.constants;

/** 行政服务申请权限码（GAD-09.3 / 09.4 / 09.5）。 */
public final class ServiceRequestPermissions {

    public static final String LIST = "gad:affair:request:list";

    public static final String QUERY = "gad:affair:request:query";

    public static final String ADD = "gad:affair:request:add";

    public static final String EDIT = "gad:affair:request:edit";

    public static final String SUBMIT = "gad:affair:request:submit";

    public static final String REVIEW = "gad:affair:request:review";

    public static final String HANDLE = "gad:affair:request:handle";

    public static final String COMPLETE = "gad:affair:request:complete";

    public static final String CONFIRM = "gad:affair:request:confirm";

    public static final String REOPEN = "gad:affair:request:reopen";

    public static final String WITHDRAW = "gad:affair:request:withdraw";

    public static final String CANCEL = "gad:affair:request:cancel";

    public static final String EVALUATE = "gad:affair:request:evaluate";

    private ServiceRequestPermissions() {
    }
}
