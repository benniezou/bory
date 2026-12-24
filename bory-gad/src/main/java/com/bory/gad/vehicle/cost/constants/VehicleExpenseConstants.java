package com.bory.gad.vehicle.cost.constants;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** 车辆费用及归集交接常量（GAD-08 批次3C：gad_vehicle_expense / gad_vehicle_expense_sync_log）。 */
public final class VehicleExpenseConstants {

    public static final String TYPE_FUEL = "FUEL";

    public static final String TYPE_CHARGING = "CHARGING";

    public static final String TYPE_REPAIR = "REPAIR";

    public static final String TYPE_INSURANCE = "INSURANCE";

    public static final String TYPE_INSPECTION = "INSPECTION";

    public static final String TYPE_TOLL = "TOLL";

    public static final String TYPE_PARKING = "PARKING";

    public static final String TYPE_RENTAL = "RENTAL";

    public static final String TYPE_VIOLATION = "VIOLATION";

    public static final String TYPE_OTHER = "OTHER";

    public static final List<String> EXPENSE_TYPES = Collections.unmodifiableList(Arrays.asList(
            TYPE_FUEL, TYPE_CHARGING, TYPE_REPAIR, TYPE_INSURANCE, TYPE_INSPECTION,
            TYPE_TOLL, TYPE_PARKING, TYPE_RENTAL, TYPE_VIOLATION, TYPE_OTHER));

    public static final String SOURCE_ENERGY = "ENERGY";

    public static final String SOURCE_MAINTENANCE = "MAINTENANCE";

    public static final String SOURCE_INSURANCE = "INSURANCE";

    public static final String SOURCE_INSPECTION = "INSPECTION";

    public static final String SOURCE_MANUAL = "MANUAL";

    public static final String SOURCE_OTHER = "OTHER";

    public static final List<String> SOURCE_TYPES = Collections.unmodifiableList(Arrays.asList(
            SOURCE_ENERGY, SOURCE_MAINTENANCE, SOURCE_INSURANCE, SOURCE_INSPECTION,
            SOURCE_MANUAL, SOURCE_OTHER));

    public static final String STATUS_DRAFT = "DRAFT";

    public static final String STATUS_CONFIRMED = "CONFIRMED";

    public static final String STATUS_CANCELLED = "CANCELLED";

    public static final List<String> EXPENSE_STATUSES = Collections.unmodifiableList(Arrays.asList(
            STATUS_DRAFT, STATUS_CONFIRMED, STATUS_CANCELLED));

    public static final String COLLECT_PENDING = "PENDING";

    public static final String COLLECT_SYNCED = "SYNCED";

    public static final String COLLECT_FAILED = "FAILED";

    public static final String COLLECT_REVERSED = "REVERSED";

    public static final List<String> COLLECT_STATUSES = Collections.unmodifiableList(Arrays.asList(
            COLLECT_PENDING, COLLECT_SYNCED, COLLECT_FAILED, COLLECT_REVERSED));

    /** 取消已确认费用前允许的归集状态 */
    public static final List<String> CANCELLABLE_COLLECT_STATUSES = Collections.unmodifiableList(Arrays.asList(
            COLLECT_PENDING, COLLECT_FAILED));

    public static final String SYNC_SOURCE_VEHICLE_EXPENSE = "VEHICLE_EXPENSE";

    public static final String SYNC_TARGET_MODULE = "GAD-10";

    public static final String SYNC_STATUS_PENDING = "PENDING";

    public static final String SYNC_STATUS_SUCCESS = "SUCCESS";

    public static final String SYNC_STATUS_FAILED = "FAILED";

    public static final String SYNC_STATUS_REVERSED = "REVERSED";

    public static final List<String> SYNC_STATUSES = Collections.unmodifiableList(Arrays.asList(
            SYNC_STATUS_PENDING, SYNC_STATUS_SUCCESS, SYNC_STATUS_FAILED, SYNC_STATUS_REVERSED));

    /** 归集结果可登记状态 */
    public static final List<String> SYNC_MARKABLE_STATUSES = Collections.unmodifiableList(Arrays.asList(
            SYNC_STATUS_PENDING, SYNC_STATUS_FAILED));

    /** 允许登记的结果状态 */
    public static final List<String> SYNC_RESULT_STATUSES = Collections.unmodifiableList(Arrays.asList(
            SYNC_STATUS_SUCCESS, SYNC_STATUS_FAILED));

    public static final String SYNC_KEY_PREFIX = "VEHICLE_EXPENSE:";

    public static final String ACTION_CREATE = "CREATE";

    public static final String ACTION_UPDATE = "UPDATE";

    public static final String ACTION_CONFIRM = "CONFIRM";

    public static final String ACTION_CANCEL = "CANCEL";

    public static final String ACTION_SYNC_RESULT = "SYNC_RESULT";

    public static final String BIZ_EXPENSE = "GAD_VEHICLE_EXPENSE";

    public static final String NUMBER_EXPENSE = "GAD_VEHICLE_EXPENSE";

    /** gad_vehicle_business_history.business_type */
    public static final String HISTORY_BUSINESS_TYPE = "EXPENSE";

    private VehicleExpenseConstants() {
    }
}
