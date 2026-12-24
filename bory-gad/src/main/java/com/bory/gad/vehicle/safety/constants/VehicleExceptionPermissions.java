package com.bory.gad.vehicle.safety.constants;

/** 车辆异常登记权限码（GAD-08 批次3C）。 */
public final class VehicleExceptionPermissions {

    public static final String LIST = "gad:vehicle:exception:list";

    public static final String QUERY = "gad:vehicle:exception:query";

    public static final String ADD = "gad:vehicle:exception:add";

    public static final String EDIT = "gad:vehicle:exception:edit";

    public static final String PROCESS = "gad:vehicle:exception:process";

    public static final String RESOLVE = "gad:vehicle:exception:resolve";

    public static final String CLOSE = "gad:vehicle:exception:close";

    private VehicleExceptionPermissions() {
    }
}
