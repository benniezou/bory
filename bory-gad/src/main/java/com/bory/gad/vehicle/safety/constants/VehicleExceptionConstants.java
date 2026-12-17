package com.bory.gad.vehicle.safety.constants;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** 车辆异常及故障登记常量（GAD-08 批次3C：gad_vehicle_exception）。 */
public final class VehicleExceptionConstants {

    public static final String TYPE_FAULT = "FAULT";

    public static final String TYPE_DAMAGE = "DAMAGE";

    public static final String TYPE_SAFETY = "SAFETY";

    public static final String TYPE_OPERATION = "OPERATION";

    public static final String TYPE_OTHER = "OTHER";

    public static final List<String> EXCEPTION_TYPES = Collections.unmodifiableList(Arrays.asList(
            TYPE_FAULT, TYPE_DAMAGE, TYPE_SAFETY, TYPE_OPERATION, TYPE_OTHER));

    public static final String SEVERITY_LOW = "LOW";

    public static final String SEVERITY_NORMAL = "NORMAL";

    public static final String SEVERITY_HIGH = "HIGH";

    public static final String SEVERITY_CRITICAL = "CRITICAL";

    public static final List<String> SEVERITY_LEVELS = Collections.unmodifiableList(Arrays.asList(
            SEVERITY_LOW, SEVERITY_NORMAL, SEVERITY_HIGH, SEVERITY_CRITICAL));

    public static final String STATUS_OPEN = "OPEN";

    public static final String STATUS_PROCESSING = "PROCESSING";

    public static final String STATUS_RESOLVED = "RESOLVED";

    public static final String STATUS_CLOSED = "CLOSED";

    public static final List<String> EXCEPTION_STATUSES = Collections.unmodifiableList(Arrays.asList(
            STATUS_OPEN, STATUS_PROCESSING, STATUS_RESOLVED, STATUS_CLOSED));

    public static final String ACTION_CREATE = "CREATE";

    public static final String ACTION_UPDATE = "UPDATE";

    public static final String ACTION_PROCESS = "PROCESS";

    public static final String ACTION_RESOLVE = "RESOLVE";

    public static final String ACTION_CLOSE = "CLOSE";

    public static final String BIZ_EXCEPTION = "GAD_VEHICLE_EXCEPTION";

    public static final String NUMBER_EXCEPTION = "GAD_VEHICLE_EXCEPTION";

    /** gad_vehicle_business_history.business_type（历史类型清单无 EXCEPTION，归入 OTHER） */
    public static final String HISTORY_BUSINESS_TYPE = "OTHER";

    private VehicleExceptionConstants() {
    }
}
