package com.bory.gad.vehicle.operation.constants;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** 车辆能源补给记录常量（GAD-08 批次3B：gad_vehicle_energy_record）。 */
public final class VehicleEnergyConstants {

    public static final String ENERGY_GASOLINE = "GASOLINE";

    public static final String ENERGY_DIESEL = "DIESEL";

    public static final String ENERGY_ELECTRIC = "ELECTRIC";

    public static final String ENERGY_HYBRID = "HYBRID";

    public static final String ENERGY_LPG = "LPG";

    public static final String ENERGY_OTHER = "OTHER";

    public static final List<String> ENERGY_TYPES = Collections.unmodifiableList(Arrays.asList(
            ENERGY_GASOLINE, ENERGY_DIESEL, ENERGY_ELECTRIC, ENERGY_HYBRID, ENERGY_LPG, ENERGY_OTHER));

    public static final String SOURCE_MANUAL = "MANUAL";

    public static final String SOURCE_CARD = "CARD";

    public static final String SOURCE_API = "API";

    public static final String SOURCE_IMPORT = "IMPORT";

    public static final List<String> SOURCE_TYPES = Collections.unmodifiableList(Arrays.asList(
            SOURCE_MANUAL, SOURCE_CARD, SOURCE_API, SOURCE_IMPORT));

    public static final String STATUS_DRAFT = "DRAFT";

    public static final String STATUS_CONFIRMED = "CONFIRMED";

    public static final String STATUS_REVERSED = "REVERSED";

    public static final List<String> RECORD_STATUSES = Collections.unmodifiableList(Arrays.asList(
            STATUS_DRAFT, STATUS_CONFIRMED, STATUS_REVERSED));

    /** 新建时允许指定的状态：草稿 / 已确认 */
    public static final List<String> CREATABLE_STATUSES = Collections.unmodifiableList(Arrays.asList(
            STATUS_DRAFT, STATUS_CONFIRMED));

    public static final String ACTION_CREATE = "CREATE";

    public static final String ACTION_UPDATE = "UPDATE";

    public static final String ACTION_CONFIRM = "CONFIRM";

    public static final String ACTION_REVERSE = "REVERSE";

    public static final String BIZ_ENERGY = "GAD_VEHICLE_ENERGY";

    public static final String NUMBER_ENERGY = "GAD_VEHICLE_ENERGY";

    private VehicleEnergyConstants() {
    }
}
