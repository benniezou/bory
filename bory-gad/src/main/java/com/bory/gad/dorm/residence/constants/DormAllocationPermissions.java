package com.bory.gad.dorm.residence.constants;

/** GAD-06 批次6B 入住分配权限码。 */
public final class DormAllocationPermissions {

    public static final String LIST = "gad:dorm:allocation:list";
    public static final String QUERY = "gad:dorm:allocation:query";
    public static final String ADD = "gad:dorm:allocation:add";
    public static final String CANCEL = "gad:dorm:allocation:cancel";
    public static final String CHECKIN = "gad:dorm:allocation:checkin";
    public static final String TERMINATE = "gad:dorm:allocation:terminate";

    private DormAllocationPermissions() {
    }
}
