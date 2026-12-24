package com.bory.gad.vehicle.safety.constants;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** 车辆违章记录常量（GAD-08 批次3C：gad_vehicle_violation）。 */
public final class VehicleViolationConstants {

    public static final String RESPONSIBILITY_DRIVER = "DRIVER";

    public static final String RESPONSIBILITY_COMPANY = "COMPANY";

    public static final String RESPONSIBILITY_SHARED = "SHARED";

    public static final String RESPONSIBILITY_UNKNOWN = "UNKNOWN";

    public static final List<String> RESPONSIBILITY_TYPES = Collections.unmodifiableList(Arrays.asList(
            RESPONSIBILITY_DRIVER, RESPONSIBILITY_COMPANY, RESPONSIBILITY_SHARED, RESPONSIBILITY_UNKNOWN));

    public static final String STATUS_UNPROCESSED = "UNPROCESSED";

    public static final String STATUS_PROCESSING = "PROCESSING";

    public static final String STATUS_COMPLETED = "COMPLETED";

    public static final String STATUS_DISPUTED = "DISPUTED";

    public static final String STATUS_CANCELLED = "CANCELLED";

    public static final List<String> VIOLATION_STATUSES = Collections.unmodifiableList(Arrays.asList(
            STATUS_UNPROCESSED, STATUS_PROCESSING, STATUS_COMPLETED, STATUS_DISPUTED, STATUS_CANCELLED));

    /** 允许修改违章信息的非终态 */
    public static final List<String> EDITABLE_STATUSES = Collections.unmodifiableList(Arrays.asList(
            STATUS_UNPROCESSED, STATUS_DISPUTED));

    /** 允许发起处理的来源状态 */
    public static final List<String> HANDLE_FROM_STATUSES = Collections.unmodifiableList(Arrays.asList(
            STATUS_UNPROCESSED, STATUS_DISPUTED));

    /** 允许申诉的来源状态 */
    public static final List<String> DISPUTE_FROM_STATUSES = Collections.unmodifiableList(Arrays.asList(
            STATUS_UNPROCESSED, STATUS_PROCESSING));

    /** 允许取消的来源状态 */
    public static final List<String> CANCELLABLE_STATUSES = Collections.unmodifiableList(Arrays.asList(
            STATUS_UNPROCESSED, STATUS_PROCESSING, STATUS_DISPUTED));

    public static final String ACTION_CREATE = "CREATE";

    public static final String ACTION_UPDATE = "UPDATE";

    public static final String ACTION_HANDLE = "HANDLE";

    public static final String ACTION_DISPUTE = "DISPUTE";

    public static final String ACTION_COMPLETE = "COMPLETE";

    public static final String ACTION_CANCEL = "CANCEL";

    public static final String BIZ_VIOLATION = "GAD_VEHICLE_VIOLATION";

    public static final String NUMBER_VIOLATION = "GAD_VEHICLE_VIOLATION";

    /** gad_vehicle_business_history.business_type（历史类型清单无 VIOLATION，归入 OTHER） */
    public static final String HISTORY_BUSINESS_TYPE = "OTHER";

    private VehicleViolationConstants() {
    }
}
