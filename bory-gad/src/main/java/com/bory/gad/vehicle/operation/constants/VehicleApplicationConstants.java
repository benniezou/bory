package com.bory.gad.vehicle.operation.constants;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** 公务用车申请常量（GAD-08 批次3B：gad_vehicle_application / gad_vehicle_application_review）。 */
public final class VehicleApplicationConstants {

    public static final String TYPE_OFFICIAL = "OFFICIAL";

    public static final String TYPE_LOGISTICS = "LOGISTICS";

    public static final String TYPE_PLANT = "PLANT";

    public static final String TYPE_OTHER = "OTHER";

    public static final List<String> APPLICATION_TYPES = Collections.unmodifiableList(Arrays.asList(
            TYPE_OFFICIAL, TYPE_LOGISTICS, TYPE_PLANT, TYPE_OTHER));

    public static final String STATUS_DRAFT = "DRAFT";

    public static final String STATUS_SUBMITTED = "SUBMITTED";

    public static final String STATUS_UNDER_REVIEW = "UNDER_REVIEW";

    public static final String STATUS_APPROVED = "APPROVED";

    public static final String STATUS_REJECTED = "REJECTED";

    public static final String STATUS_WITHDRAWN = "WITHDRAWN";

    public static final String STATUS_DISPATCHED = "DISPATCHED";

    public static final String STATUS_COMPLETED = "COMPLETED";

    public static final String STATUS_CANCELLED = "CANCELLED";

    public static final List<String> APPLICATION_STATUSES = Collections.unmodifiableList(Arrays.asList(
            STATUS_DRAFT, STATUS_SUBMITTED, STATUS_UNDER_REVIEW, STATUS_APPROVED, STATUS_REJECTED,
            STATUS_WITHDRAWN, STATUS_DISPATCHED, STATUS_COMPLETED, STATUS_CANCELLED));

    /** 可审核状态：已提交 / 审核中 */
    public static final List<String> REVIEWABLE_STATUSES = Collections.unmodifiableList(Arrays.asList(
            STATUS_SUBMITTED, STATUS_UNDER_REVIEW));

    /** 可撤回状态：仅申请人本人 */
    public static final List<String> WITHDRAWABLE_STATUSES = Collections.unmodifiableList(Arrays.asList(
            STATUS_SUBMITTED, STATUS_UNDER_REVIEW));

    /** 可取消状态：草稿 / 已提交 / 审核中 / 已通过（已派车后不可取消） */
    public static final List<String> CANCELLABLE_STATUSES = Collections.unmodifiableList(Arrays.asList(
            STATUS_DRAFT, STATUS_SUBMITTED, STATUS_UNDER_REVIEW, STATUS_APPROVED));

    public static final String REVIEW_PENDING = "PENDING";

    public static final String REVIEW_APPROVED = "APPROVED";

    public static final String REVIEW_REJECTED = "REJECTED";

    public static final String REVIEW_RETURNED = "RETURNED";

    /** 审核结论：通过 / 驳回 / 退回修改（退回后回到草稿可重新提交） */
    public static final List<String> REVIEW_RESULTS = Collections.unmodifiableList(Arrays.asList(
            REVIEW_APPROVED, REVIEW_REJECTED, REVIEW_RETURNED));

    public static final String ACTION_CREATE = "CREATE";

    public static final String ACTION_UPDATE = "UPDATE";

    public static final String ACTION_SUBMIT = "SUBMIT";

    public static final String ACTION_REVIEW = "REVIEW";

    public static final String ACTION_WITHDRAW = "WITHDRAW";

    public static final String ACTION_CANCEL = "CANCEL";

    public static final String ACTION_DISPATCH = "DISPATCH";

    public static final String ACTION_COMPLETE = "COMPLETE";

    public static final String ACTION_REVERT = "REVERT";

    public static final String BIZ_APPLICATION = "GAD_VEHICLE_APPLICATION";

    public static final String NUMBER_APPLICATION = "GAD_VEHICLE_APPLICATION";

    private VehicleApplicationConstants() {
    }
}
