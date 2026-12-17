package com.bory.gad.vehicle.archive.constants;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * 车辆租赁及外包合同常量（GAD-08 gad_vehicle_contract）。
 */
public final class VehicleContractConstants {

    public static final String TYPE_LEASE = "LEASE";
    public static final String TYPE_OUTSOURCE = "OUTSOURCE";
    public static final String TYPE_OTHER = "OTHER";
    public static final List<String> CONTRACT_TYPES = Collections.unmodifiableList(Arrays.asList(
            TYPE_LEASE, TYPE_OUTSOURCE, TYPE_OTHER));

    public static final String STATUS_DRAFT = "DRAFT";
    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_EXPIRED = "EXPIRED";
    public static final String STATUS_TERMINATED = "TERMINATED";
    public static final List<String> CONTRACT_STATUSES = Collections.unmodifiableList(Arrays.asList(
            STATUS_DRAFT, STATUS_ACTIVE, STATUS_EXPIRED, STATUS_TERMINATED));

    public static final String SETTLEMENT_MONTHLY = "MONTHLY";
    public static final String SETTLEMENT_DAILY = "DAILY";
    public static final String SETTLEMENT_TRIP = "TRIP";
    public static final String SETTLEMENT_FIXED = "FIXED";
    public static final String SETTLEMENT_OTHER = "OTHER";
    public static final List<String> SETTLEMENT_METHODS = Collections.unmodifiableList(Arrays.asList(
            SETTLEMENT_MONTHLY, SETTLEMENT_DAILY, SETTLEMENT_TRIP, SETTLEMENT_FIXED, SETTLEMENT_OTHER));

    public static final String ACTION_CREATE = "CREATE";
    public static final String ACTION_UPDATE = "UPDATE";
    public static final String ACTION_ACTIVATE = "ACTIVATE";
    public static final String ACTION_TERMINATE = "TERMINATE";

    public static final String BIZ_TYPE = "VEHICLE_CONTRACT";

    private VehicleContractConstants() {
    }
}
