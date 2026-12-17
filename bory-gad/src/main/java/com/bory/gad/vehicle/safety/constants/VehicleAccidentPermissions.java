package com.bory.gad.vehicle.safety.constants;

/** 车辆事故记录权限码（GAD-08 批次3C）。 */
public final class VehicleAccidentPermissions {

    public static final String LIST = "gad:vehicle:accident:list";

    public static final String QUERY = "gad:vehicle:accident:query";

    public static final String ADD = "gad:vehicle:accident:add";

    public static final String EDIT = "gad:vehicle:accident:edit";

    public static final String INVESTIGATE = "gad:vehicle:accident:investigate";

    public static final String PROCESS = "gad:vehicle:accident:process";

    public static final String RESOLVE = "gad:vehicle:accident:resolve";

    public static final String CLOSE = "gad:vehicle:accident:close";

    private VehicleAccidentPermissions() {
    }
}
