package com.bory.gad.vehicle.safety.constants;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** 车辆事故记录常量（GAD-08 批次3C：gad_vehicle_accident）。 */
public final class VehicleAccidentConstants {

    public static final String TYPE_COLLISION = "COLLISION";

    public static final String TYPE_PROPERTY_DAMAGE = "PROPERTY_DAMAGE";

    public static final String TYPE_INJURY = "INJURY";

    public static final String TYPE_OTHER = "OTHER";

    public static final List<String> ACCIDENT_TYPES = Collections.unmodifiableList(Arrays.asList(
            TYPE_COLLISION, TYPE_PROPERTY_DAMAGE, TYPE_INJURY, TYPE_OTHER));

    public static final String SEVERITY_MINOR = "MINOR";

    public static final String SEVERITY_MODERATE = "MODERATE";

    public static final String SEVERITY_MAJOR = "MAJOR";

    public static final String SEVERITY_CRITICAL = "CRITICAL";

    public static final List<String> SEVERITY_LEVELS = Collections.unmodifiableList(Arrays.asList(
            SEVERITY_MINOR, SEVERITY_MODERATE, SEVERITY_MAJOR, SEVERITY_CRITICAL));

    public static final String RESPONSIBILITY_DRIVER = "DRIVER";

    public static final String RESPONSIBILITY_COMPANY = "COMPANY";

    public static final String RESPONSIBILITY_SHARED = "SHARED";

    public static final String RESPONSIBILITY_THIRD_PARTY = "THIRD_PARTY";

    public static final String RESPONSIBILITY_UNKNOWN = "UNKNOWN";

    public static final List<String> RESPONSIBILITY_TYPES = Collections.unmodifiableList(Arrays.asList(
            RESPONSIBILITY_DRIVER, RESPONSIBILITY_COMPANY, RESPONSIBILITY_SHARED,
            RESPONSIBILITY_THIRD_PARTY, RESPONSIBILITY_UNKNOWN));

    public static final String STATUS_REPORTED = "REPORTED";

    public static final String STATUS_INVESTIGATING = "INVESTIGATING";

    public static final String STATUS_PROCESSING = "PROCESSING";

    public static final String STATUS_RESOLVED = "RESOLVED";

    public static final String STATUS_CLOSED = "CLOSED";

    public static final List<String> ACCIDENT_STATUSES = Collections.unmodifiableList(Arrays.asList(
            STATUS_REPORTED, STATUS_INVESTIGATING, STATUS_PROCESSING, STATUS_RESOLVED, STATUS_CLOSED));

    public static final String ACTION_CREATE = "CREATE";

    public static final String ACTION_UPDATE = "UPDATE";

    public static final String ACTION_INVESTIGATE = "INVESTIGATE";

    public static final String ACTION_PROCESS = "PROCESS";

    public static final String ACTION_RESOLVE = "RESOLVE";

    public static final String ACTION_CLOSE = "CLOSE";

    public static final String BIZ_ACCIDENT = "GAD_VEHICLE_ACCIDENT";

    public static final String NUMBER_ACCIDENT = "GAD_VEHICLE_ACCIDENT";

    /** gad_vehicle_business_history.business_type */
    public static final String HISTORY_BUSINESS_TYPE = "ACCIDENT";

    private VehicleAccidentConstants() {
    }
}
