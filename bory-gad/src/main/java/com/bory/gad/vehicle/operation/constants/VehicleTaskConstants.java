package com.bory.gad.vehicle.operation.constants;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** 车辆任务常量（GAD-08 批次3B：gad_vehicle_task）。 */
public final class VehicleTaskConstants {

    public static final String TYPE_LOGISTICS = "LOGISTICS";

    public static final String TYPE_TRANSFER = "TRANSFER";

    public static final String TYPE_PRODUCTION_SUPPORT = "PRODUCTION_SUPPORT";

    public static final String TYPE_OTHER = "OTHER";

    public static final List<String> TASK_TYPES = Collections.unmodifiableList(Arrays.asList(
            TYPE_LOGISTICS, TYPE_TRANSFER, TYPE_PRODUCTION_SUPPORT, TYPE_OTHER));

    public static final String STATUS_REGISTERED = "REGISTERED";

    public static final String STATUS_ASSIGNED = "ASSIGNED";

    public static final String STATUS_IN_PROGRESS = "IN_PROGRESS";

    public static final String STATUS_COMPLETED = "COMPLETED";

    public static final String STATUS_CANCELLED = "CANCELLED";

    public static final List<String> TASK_STATUSES = Collections.unmodifiableList(Arrays.asList(
            STATUS_REGISTERED, STATUS_ASSIGNED, STATUS_IN_PROGRESS, STATUS_COMPLETED, STATUS_CANCELLED));

    /** 可取消状态：已登记 / 已指派 */
    public static final List<String> CANCELLABLE_STATUSES = Collections.unmodifiableList(Arrays.asList(
            STATUS_REGISTERED, STATUS_ASSIGNED));

    public static final String ACTION_CREATE = "CREATE";

    public static final String ACTION_UPDATE = "UPDATE";

    public static final String ACTION_ASSIGN = "ASSIGN";

    public static final String ACTION_START = "START";

    public static final String ACTION_COMPLETE = "COMPLETE";

    public static final String ACTION_CANCEL = "CANCEL";

    public static final String BIZ_TASK = "GAD_VEHICLE_TASK";

    public static final String NUMBER_TASK = "GAD_VEHICLE_TASK";

    private VehicleTaskConstants() {
    }
}
