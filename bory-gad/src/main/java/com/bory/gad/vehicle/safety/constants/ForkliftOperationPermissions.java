package com.bory.gad.vehicle.safety.constants;

/** 叉车操作运行记录权限码（GAD-08 批次3C）。 */
public final class ForkliftOperationPermissions {

    public static final String LIST = "gad:vehicle:forklift:list";

    public static final String QUERY = "gad:vehicle:forklift:query";

    public static final String ADD = "gad:vehicle:forklift:add";

    public static final String COMPLETE = "gad:vehicle:forklift:complete";

    public static final String ABNORMAL = "gad:vehicle:forklift:abnormal";

    public static final String CANCEL = "gad:vehicle:forklift:cancel";

    private ForkliftOperationPermissions() {
    }
}
