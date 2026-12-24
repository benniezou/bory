package com.bory.gad.vehicle.archive.constants;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * 车辆驾驶员及操作人员档案常量（GAD-08 gad_vehicle_driver）。
 */
public final class VehicleDriverConstants {

    public static final String TYPE_DRIVER = "DRIVER";
    public static final String TYPE_FORKLIFT_OPERATOR = "FORKLIFT_OPERATOR";
    public static final String TYPE_BOTH = "BOTH";
    public static final List<String> DRIVER_TYPES = Collections.unmodifiableList(Arrays.asList(
            TYPE_DRIVER, TYPE_FORKLIFT_OPERATOR, TYPE_BOTH));

    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_SUSPENDED = "SUSPENDED";
    public static final String STATUS_INACTIVE = "INACTIVE";
    public static final List<String> DRIVER_STATUSES = Collections.unmodifiableList(Arrays.asList(
            STATUS_ACTIVE, STATUS_SUSPENDED, STATUS_INACTIVE));

    public static final String QUALIFICATION_PENDING = "PENDING";
    public static final String QUALIFICATION_QUALIFIED = "QUALIFIED";
    public static final String QUALIFICATION_EXPIRED = "EXPIRED";
    public static final String QUALIFICATION_UNQUALIFIED = "UNQUALIFIED";
    public static final List<String> QUALIFICATION_STATUSES = Collections.unmodifiableList(Arrays.asList(
            QUALIFICATION_PENDING, QUALIFICATION_QUALIFIED, QUALIFICATION_EXPIRED, QUALIFICATION_UNQUALIFIED));

    public static final String ACTION_CREATE = "CREATE";
    public static final String ACTION_UPDATE = "UPDATE";
    public static final String ACTION_STATUS = "STATUS";
    public static final String ACTION_ACTIVATE = "ACTIVATE";
    public static final String ACTION_SUSPEND = "SUSPEND";
    public static final String ACTION_DEACTIVATE = "DEACTIVATE";

    public static final String BIZ_TYPE = "VEHICLE_DRIVER";

    private VehicleDriverConstants() {
    }
}
