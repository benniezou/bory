package com.bory.gad.vehicle.archive.constants;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * 车辆年检及定期检验记录常量（GAD-08 gad_vehicle_inspection）。
 */
public final class VehicleInspectionConstants {

    public static final String TYPE_ANNUAL = "ANNUAL";
    public static final String TYPE_SAFETY = "SAFETY";
    public static final String TYPE_EMISSION = "EMISSION";
    public static final String TYPE_SPECIAL = "SPECIAL";
    public static final String TYPE_OTHER = "OTHER";
    public static final List<String> INSPECTION_TYPES = Collections.unmodifiableList(Arrays.asList(
            TYPE_ANNUAL, TYPE_SAFETY, TYPE_EMISSION, TYPE_SPECIAL, TYPE_OTHER));

    public static final String RESULT_PASS = "PASS";
    public static final String RESULT_FAIL = "FAIL";
    public static final String RESULT_CONDITIONAL = "CONDITIONAL";
    public static final List<String> INSPECTION_RESULTS = Collections.unmodifiableList(Arrays.asList(
            RESULT_PASS, RESULT_FAIL, RESULT_CONDITIONAL));

    public static final String RECTIFICATION_NOT_REQUIRED = "NOT_REQUIRED";
    public static final String RECTIFICATION_PENDING = "PENDING";
    public static final String RECTIFICATION_COMPLETED = "COMPLETED";
    public static final List<String> RECTIFICATION_STATUSES = Collections.unmodifiableList(Arrays.asList(
            RECTIFICATION_NOT_REQUIRED, RECTIFICATION_PENDING, RECTIFICATION_COMPLETED));

    public static final String ACTION_CREATE = "CREATE";
    public static final String ACTION_RECTIFY = "RECTIFY";

    public static final String BIZ_TYPE = "VEHICLE_INSPECTION";

    private VehicleInspectionConstants() {
    }
}
