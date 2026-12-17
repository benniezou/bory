package com.bory.gad.vehicle.cost.constants;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** 车辆维修保养常量（GAD-08 批次3C：gad_vehicle_maintenance / gad_vehicle_maintenance_line）。 */
public final class VehicleMaintenanceConstants {

    public static final String TYPE_REPAIR = "REPAIR";

    public static final String TYPE_PREVENTIVE = "PREVENTIVE";

    public static final String TYPE_EMERGENCY = "EMERGENCY";

    public static final String TYPE_OVERHAUL = "OVERHAUL";

    public static final String TYPE_OTHER = "OTHER";

    public static final List<String> MAINTENANCE_TYPES = Collections.unmodifiableList(Arrays.asList(
            TYPE_REPAIR, TYPE_PREVENTIVE, TYPE_EMERGENCY, TYPE_OVERHAUL, TYPE_OTHER));

    public static final String SOURCE_MANUAL = "MANUAL";

    public static final String SOURCE_CHECK = "CHECK";

    public static final String SOURCE_FAULT = "FAULT";

    public static final String SOURCE_PLAN = "PLAN";

    public static final List<String> MAINTENANCE_SOURCES = Collections.unmodifiableList(Arrays.asList(
            SOURCE_MANUAL, SOURCE_CHECK, SOURCE_FAULT, SOURCE_PLAN));

    public static final String STATUS_REGISTERED = "REGISTERED";

    public static final String STATUS_CONFIRMED = "CONFIRMED";

    public static final String STATUS_IN_PROGRESS = "IN_PROGRESS";

    public static final String STATUS_WAITING_ACCEPTANCE = "WAITING_ACCEPTANCE";

    public static final String STATUS_COMPLETED = "COMPLETED";

    public static final String STATUS_CANCELLED = "CANCELLED";

    public static final List<String> MAINTENANCE_STATUSES = Collections.unmodifiableList(Arrays.asList(
            STATUS_REGISTERED, STATUS_CONFIRMED, STATUS_IN_PROGRESS,
            STATUS_WAITING_ACCEPTANCE, STATUS_COMPLETED, STATUS_CANCELLED));

    /** 允许修改维修单信息的非终态 */
    public static final List<String> EDITABLE_STATUSES = Collections.unmodifiableList(Arrays.asList(
            STATUS_REGISTERED, STATUS_CONFIRMED));

    /** 允许维护明细的状态 */
    public static final List<String> LINE_EDITABLE_STATUSES = Collections.unmodifiableList(Arrays.asList(
            STATUS_REGISTERED, STATUS_CONFIRMED));

    /** 允许取消的状态 */
    public static final List<String> CANCELLABLE_STATUSES = Collections.unmodifiableList(Arrays.asList(
            STATUS_REGISTERED, STATUS_CONFIRMED, STATUS_IN_PROGRESS));

    public static final String ITEM_REPAIR = "REPAIR";

    public static final String ITEM_PART = "PART";

    public static final String ITEM_LABOR = "LABOR";

    public static final String ITEM_INSPECTION = "INSPECTION";

    public static final String ITEM_OTHER = "OTHER";

    public static final List<String> LINE_ITEM_TYPES = Collections.unmodifiableList(Arrays.asList(
            ITEM_REPAIR, ITEM_PART, ITEM_LABOR, ITEM_INSPECTION, ITEM_OTHER));

    public static final String ACTION_CREATE = "CREATE";

    public static final String ACTION_UPDATE = "UPDATE";

    public static final String ACTION_LINE_UPDATE = "LINE_UPDATE";

    public static final String ACTION_CONFIRM = "CONFIRM";

    public static final String ACTION_START = "START";

    public static final String ACTION_FINISH = "FINISH";

    public static final String ACTION_ACCEPT = "ACCEPT";

    public static final String ACTION_CANCEL = "CANCEL";

    public static final String BIZ_MAINTENANCE = "GAD_VEHICLE_MAINTENANCE";

    public static final String NUMBER_MAINTENANCE = "GAD_VEHICLE_MAINTENANCE";

    /** gad_vehicle_business_history.business_type */
    public static final String HISTORY_BUSINESS_TYPE = "MAINTENANCE";

    private VehicleMaintenanceConstants() {
    }
}
