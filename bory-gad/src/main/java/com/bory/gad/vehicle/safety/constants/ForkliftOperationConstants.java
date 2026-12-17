package com.bory.gad.vehicle.safety.constants;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** 叉车操作运行记录常量（GAD-08 批次3C：gad_forklift_operation_record）。 */
public final class ForkliftOperationConstants {

    public static final String QUALIFICATION_FORKLIFT_CERT = "FORKLIFT_CERT";

    public static final String QUALIFICATION_STATUS_VALID = "VALID";

    public static final String STATUS_IN_PROGRESS = "IN_PROGRESS";

    public static final String STATUS_COMPLETED = "COMPLETED";

    public static final String STATUS_ABNORMAL = "ABNORMAL";

    public static final String STATUS_CANCELLED = "CANCELLED";

    public static final List<String> OPERATION_STATUSES = Collections.unmodifiableList(Arrays.asList(
            STATUS_IN_PROGRESS, STATUS_COMPLETED, STATUS_ABNORMAL, STATUS_CANCELLED));

    public static final String ACTION_CREATE = "CREATE";

    public static final String ACTION_COMPLETE = "COMPLETE";

    public static final String ACTION_ABNORMAL = "ABNORMAL";

    public static final String ACTION_CANCEL = "CANCEL";

    public static final String BIZ_FORKLIFT = "GAD_FORKLIFT_OPERATION";

    public static final String NUMBER_FORKLIFT = "GAD_FORKLIFT_OPERATION";

    /** gad_vehicle_business_history.business_type（历史类型清单无叉车运行，归入 OTHER） */
    public static final String HISTORY_BUSINESS_TYPE = "OTHER";

    private ForkliftOperationConstants() {
    }
}
