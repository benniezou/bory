package com.bory.gad.vehicle.operation.constants;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** 车辆计量记录常量（GAD-08 批次3B：gad_vehicle_meter_record）。 */
public final class VehicleMeterConstants {

    public static final String RECORD_TYPE_DEPARTURE = "DEPARTURE";

    public static final String RECORD_TYPE_RETURN = "RETURN";

    public static final String RECORD_TYPE_PERIODIC = "PERIODIC";

    public static final String RECORD_TYPE_MAINTENANCE = "MAINTENANCE";

    public static final String RECORD_TYPE_IMPORT = "IMPORT";

    public static final String RECORD_TYPE_CORRECTION = "CORRECTION";

    public static final List<String> RECORD_TYPES = Collections.unmodifiableList(Arrays.asList(
            RECORD_TYPE_DEPARTURE, RECORD_TYPE_RETURN, RECORD_TYPE_PERIODIC,
            RECORD_TYPE_MAINTENANCE, RECORD_TYPE_IMPORT, RECORD_TYPE_CORRECTION));

    public static final String SOURCE_MANUAL = "MANUAL";

    public static final String SOURCE_TRIP = "TRIP";

    public static final String SOURCE_DEVICE = "DEVICE";

    public static final String SOURCE_IMPORT = "IMPORT";

    public static final List<String> SOURCE_TYPES = Collections.unmodifiableList(Arrays.asList(
            SOURCE_MANUAL, SOURCE_TRIP, SOURCE_DEVICE, SOURCE_IMPORT));

    /** 确认状态审计标记（复核后写入状态日志的 to_status） */
    public static final String STATUS_CONFIRMED = "CONFIRMED";

    public static final String ACTION_CREATE = "CREATE";

    public static final String ACTION_CONFIRM = "CONFIRM";

    public static final String BIZ_METER = "GAD_VEHICLE_METER";

    public static final String NUMBER_METER = "GAD_VEHICLE_METER";

    private VehicleMeterConstants() {
    }
}
