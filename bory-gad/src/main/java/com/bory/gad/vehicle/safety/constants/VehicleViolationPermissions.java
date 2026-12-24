package com.bory.gad.vehicle.safety.constants;

/** 车辆违章记录权限码（GAD-08 批次3C）。 */
public final class VehicleViolationPermissions {

    public static final String LIST = "gad:vehicle:violation:list";

    public static final String QUERY = "gad:vehicle:violation:query";

    public static final String ADD = "gad:vehicle:violation:add";

    public static final String EDIT = "gad:vehicle:violation:edit";

    public static final String HANDLE = "gad:vehicle:violation:handle";

    public static final String DISPUTE = "gad:vehicle:violation:dispute";

    public static final String COMPLETE = "gad:vehicle:violation:complete";

    public static final String CANCEL = "gad:vehicle:violation:cancel";

    private VehicleViolationPermissions() {
    }
}
