package com.bory.gad.vehicle.archive.constants;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * 车辆日常安全检查记录常量（GAD-08 gad_vehicle_check_record）。
 */
public final class VehicleCheckConstants {

    public static final String TYPE_PRE_USE = "PRE_USE";
    public static final String TYPE_DAILY = "DAILY";
    public static final String TYPE_PERIODIC = "PERIODIC";
    public static final String TYPE_RETURN = "RETURN";
    public static final String TYPE_OTHER = "OTHER";
    public static final List<String> CHECK_TYPES = Collections.unmodifiableList(Arrays.asList(
            TYPE_PRE_USE, TYPE_DAILY, TYPE_PERIODIC, TYPE_RETURN, TYPE_OTHER));

    public static final String RESULT_PASS = "PASS";
    public static final String RESULT_FAIL = "FAIL";
    public static final String RESULT_CONDITIONAL = "CONDITIONAL";
    public static final List<String> CHECK_RESULTS = Collections.unmodifiableList(Arrays.asList(
            RESULT_PASS, RESULT_FAIL, RESULT_CONDITIONAL));

    public static final int RESTRICTED_NO = 0;
    public static final int RESTRICTED_YES = 1;

    public static final String ACTION_CREATE = "CREATE";
    public static final String ACTION_CONFIRM = "CONFIRM";

    public static final String NUMBER_BIZ = "GAD_VEHICLE_CHECK";
    public static final String BIZ_TYPE = "VEHICLE_CHECK";

    private VehicleCheckConstants() {
    }
}
