package com.bory.gad.vehicle.archive.constants;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * 车辆证照档案常量（GAD-08 gad_vehicle_document）。
 */
public final class VehicleDocumentConstants {

    public static final String TYPE_REGISTRATION = "REGISTRATION";
    public static final String TYPE_PERMIT = "PERMIT";
    public static final String TYPE_OPERATION_CERT = "OPERATION_CERT";
    public static final String TYPE_OTHER = "OTHER";
    public static final List<String> DOCUMENT_TYPES = Collections.unmodifiableList(Arrays.asList(
            TYPE_REGISTRATION, TYPE_PERMIT, TYPE_OPERATION_CERT, TYPE_OTHER));

    public static final String STATUS_VALID = "VALID";
    public static final String STATUS_EXPIRED = "EXPIRED";
    public static final String STATUS_REVOKED = "REVOKED";
    public static final List<String> DOCUMENT_STATUSES = Collections.unmodifiableList(Arrays.asList(
            STATUS_VALID, STATUS_EXPIRED, STATUS_REVOKED));

    public static final String ACTION_CREATE = "CREATE";
    public static final String ACTION_UPDATE = "UPDATE";
    public static final String ACTION_STATUS = "STATUS";
    public static final String ACTION_VALIDATE = "VALIDATE";
    public static final String ACTION_EXPIRE = "EXPIRE";
    public static final String ACTION_REVOKE = "REVOKE";

    public static final String BIZ_TYPE = "VEHICLE_DOCUMENT";

    private VehicleDocumentConstants() {
    }
}
