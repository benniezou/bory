package com.bory.gad.vehicle.operation.constants;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** 车辆行程常量（GAD-08 批次3B：gad_vehicle_trip / gad_vehicle_trip_stop）。 */
public final class VehicleTripConstants {

    public static final String TYPE_OFFICIAL = "OFFICIAL";

    public static final String TYPE_LOGISTICS = "LOGISTICS";

    public static final String TYPE_PLANT = "PLANT";

    public static final String TYPE_FORKLIFT = "FORKLIFT";

    public static final String TYPE_SELF_USE = "SELF_USE";

    public static final List<String> TRIP_TYPES = Collections.unmodifiableList(Arrays.asList(
            TYPE_OFFICIAL, TYPE_LOGISTICS, TYPE_PLANT, TYPE_FORKLIFT, TYPE_SELF_USE));

    public static final String STATUS_PREPARED = "PREPARED";

    public static final String STATUS_DEPARTED = "DEPARTED";

    public static final String STATUS_RETURNED = "RETURNED";

    public static final String STATUS_COMPLETED = "COMPLETED";

    public static final String STATUS_CANCELLED = "CANCELLED";

    public static final String STATUS_ABNORMAL = "ABNORMAL";

    public static final List<String> TRIP_STATUSES = Collections.unmodifiableList(Arrays.asList(
            STATUS_PREPARED, STATUS_DEPARTED, STATUS_RETURNED, STATUS_COMPLETED,
            STATUS_CANCELLED, STATUS_ABNORMAL));

    /** 可维护停靠点的状态：准备 / 已出发 */
    public static final List<String> STOPS_EDITABLE_STATUSES = Collections.unmodifiableList(Arrays.asList(
            STATUS_PREPARED, STATUS_DEPARTED));

    public static final String STOP_START = "START";

    public static final String STOP_DESTINATION = "DESTINATION";

    public static final String STOP_LOADING = "LOADING";

    public static final String STOP_UNLOADING = "UNLOADING";

    public static final String STOP_STOP = "STOP";

    public static final String STOP_OTHER = "OTHER";

    public static final List<String> STOP_TYPES = Collections.unmodifiableList(Arrays.asList(
            STOP_START, STOP_DESTINATION, STOP_LOADING, STOP_UNLOADING, STOP_STOP, STOP_OTHER));

    public static final String ACTION_CREATE = "CREATE";

    public static final String ACTION_UPDATE = "UPDATE";

    public static final String ACTION_STOP = "STOP";

    public static final String ACTION_DEPART = "DEPART";

    public static final String ACTION_RETURN = "RETURN";

    public static final String ACTION_COMPLETE = "COMPLETE";

    public static final String ACTION_CANCEL = "CANCEL";

    public static final String BIZ_TRIP = "GAD_VEHICLE_TRIP";

    public static final String NUMBER_TRIP = "GAD_VEHICLE_TRIP";

    private VehicleTripConstants() {
    }
}
