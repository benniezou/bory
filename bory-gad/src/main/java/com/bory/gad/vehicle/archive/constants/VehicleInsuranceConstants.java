package com.bory.gad.vehicle.archive.constants;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * 车辆保险记录常量（GAD-08 gad_vehicle_insurance）。
 */
public final class VehicleInsuranceConstants {

    public static final String TYPE_COMPULSORY = "COMPULSORY";
    public static final String TYPE_COMMERCIAL = "COMMERCIAL";
    public static final String TYPE_THIRD_PARTY = "THIRD_PARTY";
    public static final String TYPE_OTHER = "OTHER";
    public static final List<String> INSURANCE_TYPES = Collections.unmodifiableList(Arrays.asList(
            TYPE_COMPULSORY, TYPE_COMMERCIAL, TYPE_THIRD_PARTY, TYPE_OTHER));

    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_EXPIRED = "EXPIRED";
    public static final String STATUS_CANCELLED = "CANCELLED";
    public static final List<String> INSURANCE_STATUSES = Collections.unmodifiableList(Arrays.asList(
            STATUS_ACTIVE, STATUS_EXPIRED, STATUS_CANCELLED));

    public static final String ACTION_CREATE = "CREATE";
    public static final String ACTION_UPDATE = "UPDATE";
    public static final String ACTION_CANCEL = "CANCEL";

    public static final String BIZ_TYPE = "VEHICLE_INSURANCE";

    private VehicleInsuranceConstants() {
    }
}
