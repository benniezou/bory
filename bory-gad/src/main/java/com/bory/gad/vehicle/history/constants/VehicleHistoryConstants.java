package com.bory.gad.vehicle.history.constants;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** 车辆业务历史及审计快照常量（GAD-08 批次3C：gad_vehicle_business_history）。 */
public final class VehicleHistoryConstants {

    public static final String BUSINESS_VEHICLE = "VEHICLE";

    public static final String BUSINESS_APPLICATION = "APPLICATION";

    public static final String BUSINESS_DISPATCH = "DISPATCH";

    public static final String BUSINESS_TRIP = "TRIP";

    public static final String BUSINESS_MAINTENANCE = "MAINTENANCE";

    public static final String BUSINESS_EXPENSE = "EXPENSE";

    public static final String BUSINESS_ACCIDENT = "ACCIDENT";

    public static final String BUSINESS_OTHER = "OTHER";

    public static final List<String> BUSINESS_TYPES = Collections.unmodifiableList(Arrays.asList(
            BUSINESS_VEHICLE, BUSINESS_APPLICATION, BUSINESS_DISPATCH, BUSINESS_TRIP,
            BUSINESS_MAINTENANCE, BUSINESS_EXPENSE, BUSINESS_ACCIDENT, BUSINESS_OTHER));

    public static final String CHANGE_CREATE = "CREATE";

    public static final String CHANGE_UPDATE = "UPDATE";

    public static final String CHANGE_REVIEW = "REVIEW";

    public static final String CHANGE_CONFIRM = "CONFIRM";

    public static final String CHANGE_DEPART = "DEPART";

    public static final String CHANGE_RETURN = "RETURN";

    public static final String CHANGE_STATUS_CHANGE = "STATUS_CHANGE";

    public static final String CHANGE_CANCEL = "CANCEL";

    public static final String CHANGE_REVERSE = "REVERSE";

    public static final List<String> CHANGE_TYPES = Collections.unmodifiableList(Arrays.asList(
            CHANGE_CREATE, CHANGE_UPDATE, CHANGE_REVIEW, CHANGE_CONFIRM, CHANGE_DEPART,
            CHANGE_RETURN, CHANGE_STATUS_CHANGE, CHANGE_CANCEL, CHANGE_REVERSE));

    public static final String BIZ_HISTORY = "GAD_VEHICLE_HISTORY";

    private VehicleHistoryConstants() {
    }
}
