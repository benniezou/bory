package com.bory.gad.vehicle.operation.constants;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** 车辆派车单常量（GAD-08 批次3B：gad_vehicle_dispatch）。 */
public final class VehicleDispatchConstants {

    public static final String TYPE_OFFICIAL = "OFFICIAL";

    public static final String TYPE_LOGISTICS = "LOGISTICS";

    public static final String TYPE_PLANT = "PLANT";

    public static final String TYPE_TASK = "TASK";

    public static final String TYPE_SELF_USE = "SELF_USE";

    public static final List<String> DISPATCH_TYPES = Collections.unmodifiableList(Arrays.asList(
            TYPE_OFFICIAL, TYPE_LOGISTICS, TYPE_PLANT, TYPE_TASK, TYPE_SELF_USE));

    public static final String SOURCE_APPLICATION = "APPLICATION";

    public static final String SOURCE_TASK = "TASK";

    public static final String SOURCE_SELF_REGISTER = "SELF_REGISTER";

    public static final String SOURCE_MANUAL = "MANUAL";

    public static final List<String> DISPATCH_SOURCES = Collections.unmodifiableList(Arrays.asList(
            SOURCE_APPLICATION, SOURCE_TASK, SOURCE_SELF_REGISTER, SOURCE_MANUAL));

    public static final String STATUS_DRAFT = "DRAFT";

    public static final String STATUS_CONFIRMED = "CONFIRMED";

    public static final String STATUS_IN_PROGRESS = "IN_PROGRESS";

    public static final String STATUS_RETURNED = "RETURNED";

    public static final String STATUS_COMPLETED = "COMPLETED";

    public static final String STATUS_CANCELLED = "CANCELLED";

    public static final List<String> DISPATCH_STATUSES = Collections.unmodifiableList(Arrays.asList(
            STATUS_DRAFT, STATUS_CONFIRMED, STATUS_IN_PROGRESS, STATUS_RETURNED,
            STATUS_COMPLETED, STATUS_CANCELLED));

    /** 占用车辆/驾驶员时段的有效状态（派车防重校验口径） */
    public static final List<String> ACTIVE_DISPATCH_STATUSES = Collections.unmodifiableList(Arrays.asList(
            STATUS_CONFIRMED, STATUS_IN_PROGRESS, STATUS_RETURNED));

    /** 已关闭状态：同一用车申请仅允许存在一条未关闭的派车单 */
    public static final List<String> CLOSED_DISPATCH_STATUSES = Collections.unmodifiableList(Arrays.asList(
            STATUS_CANCELLED, STATUS_COMPLETED));

    /** 可取消状态：草稿 / 已确认（已开始执行后不可取消） */
    public static final List<String> CANCELLABLE_STATUSES = Collections.unmodifiableList(Arrays.asList(
            STATUS_DRAFT, STATUS_CONFIRMED));

    public static final String ACTION_CREATE = "CREATE";

    public static final String ACTION_UPDATE = "UPDATE";

    public static final String ACTION_CONFIRM = "CONFIRM";

    public static final String ACTION_START = "START";

    public static final String ACTION_RETURN = "RETURN";

    public static final String ACTION_COMPLETE = "COMPLETE";

    public static final String ACTION_CANCEL = "CANCEL";

    public static final String BIZ_DISPATCH = "GAD_VEHICLE_DISPATCH";

    public static final String NUMBER_DISPATCH = "GAD_VEHICLE_DISPATCH";

    private VehicleDispatchConstants() {
    }
}
