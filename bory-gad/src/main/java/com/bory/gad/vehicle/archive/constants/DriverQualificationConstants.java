package com.bory.gad.vehicle.archive.constants;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * 驾驶员及车辆操作人员资格证照常量（GAD-08 gad_vehicle_driver_qualification）。
 */
public final class DriverQualificationConstants {

    public static final String TYPE_DRIVING_LICENSE = "DRIVING_LICENSE";
    public static final String TYPE_FORKLIFT_CERT = "FORKLIFT_CERT";
    public static final String TYPE_OTHER = "OTHER";
    public static final List<String> QUALIFICATION_TYPES = Collections.unmodifiableList(Arrays.asList(
            TYPE_DRIVING_LICENSE, TYPE_FORKLIFT_CERT, TYPE_OTHER));

    public static final String STATUS_VALID = "VALID";
    public static final String STATUS_EXPIRED = "EXPIRED";
    public static final String STATUS_REVOKED = "REVOKED";
    public static final String STATUS_SUSPENDED = "SUSPENDED";
    public static final List<String> QUALIFICATION_STATUSES = Collections.unmodifiableList(Arrays.asList(
            STATUS_VALID, STATUS_EXPIRED, STATUS_REVOKED, STATUS_SUSPENDED));

    public static final String ACTION_CREATE = "CREATE";
    public static final String ACTION_UPDATE = "UPDATE";
    public static final String ACTION_STATUS = "STATUS";
    public static final String ACTION_VALIDATE = "VALIDATE";
    public static final String ACTION_EXPIRE = "EXPIRE";
    public static final String ACTION_REVOKE = "REVOKE";
    public static final String ACTION_SUSPEND = "SUSPEND";
    public static final String ACTION_VERIFY = "VERIFY";

    public static final String BIZ_TYPE = "VEHICLE_DRIVER_QUALIFICATION";

    private DriverQualificationConstants() {
    }
}
