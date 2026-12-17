package com.bory.gad.affair.seal.constants;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** 用印申请与实际用印记录常量（GAD-09 批次2B：gad_seal_application / gad_seal_usage_record）。 */
public final class SealApplicationConstants {

    public static final String STATUS_DRAFT = "DRAFT";

    public static final String STATUS_SUBMITTED = "SUBMITTED";

    public static final String STATUS_APPROVED = "APPROVED";

    public static final String STATUS_REJECTED = "REJECTED";

    public static final String STATUS_RETURNED = "RETURNED";

    public static final String STATUS_USED = "USED";

    public static final String STATUS_CANCELLED = "CANCELLED";

    public static final List<String> APPLICATION_STATUSES = Collections.unmodifiableList(Arrays.asList(
            STATUS_DRAFT, STATUS_SUBMITTED, STATUS_APPROVED, STATUS_REJECTED,
            STATUS_RETURNED, STATUS_USED, STATUS_CANCELLED));

    /** 允许修改申请内容的状态 */
    public static final List<String> EDITABLE_STATUSES = Collections.unmodifiableList(Arrays.asList(
            STATUS_DRAFT, STATUS_RETURNED));

    /** 允许提交的状态 */
    public static final List<String> SUBMITTABLE_STATUSES = Collections.unmodifiableList(Arrays.asList(
            STATUS_DRAFT, STATUS_RETURNED));

    /** 允许取消的状态 */
    public static final List<String> CANCELLABLE_STATUSES = Collections.unmodifiableList(Arrays.asList(
            STATUS_DRAFT, STATUS_SUBMITTED, STATUS_APPROVED, STATUS_RETURNED));

    public static final String DECISION_APPROVED = "APPROVED";

    public static final String DECISION_REJECTED = "REJECTED";

    public static final String DECISION_RETURNED = "RETURNED";

    public static final List<String> REVIEW_DECISIONS = Collections.unmodifiableList(Arrays.asList(
            DECISION_APPROVED, DECISION_REJECTED, DECISION_RETURNED));

    public static final String DOCUMENT_TYPE_CONTRACT = "CONTRACT";

    public static final String DOCUMENT_TYPE_AGREEMENT = "AGREEMENT";

    public static final String DOCUMENT_TYPE_LETTER = "LETTER";

    public static final String DOCUMENT_TYPE_CERTIFICATE = "CERTIFICATE";

    public static final String DOCUMENT_TYPE_OTHER = "OTHER";

    public static final List<String> DOCUMENT_TYPES = Collections.unmodifiableList(Arrays.asList(
            DOCUMENT_TYPE_CONTRACT, DOCUMENT_TYPE_AGREEMENT, DOCUMENT_TYPE_LETTER,
            DOCUMENT_TYPE_CERTIFICATE, DOCUMENT_TYPE_OTHER));

    public static final String USAGE_RESULT_COMPLETED = "COMPLETED";

    public static final String USAGE_RESULT_VOID = "VOID";

    public static final String USAGE_RESULT_ABNORMAL = "ABNORMAL";

    public static final List<String> USAGE_RESULTS = Collections.unmodifiableList(Arrays.asList(
            USAGE_RESULT_COMPLETED, USAGE_RESULT_VOID, USAGE_RESULT_ABNORMAL));

    public static final String ACTION_CREATE = "CREATE";

    public static final String ACTION_UPDATE = "UPDATE";

    public static final String ACTION_SUBMIT = "SUBMIT";

    public static final String ACTION_REVIEW = "REVIEW";

    public static final String ACTION_CONFIRM = "CONFIRM";

    public static final String ACTION_CANCEL = "CANCEL";

    public static final String ACTION_USE = "USE";

    public static final String BIZ_APPLICATION = "GAD_SEAL_APPLICATION";

    public static final String BIZ_USAGE = "GAD_SEAL_USAGE";

    public static final String NUMBER_APPLICATION = "GAD_SEAL_APPLICATION";

    public static final String NUMBER_USAGE = "GAD_SEAL_USAGE";

    private SealApplicationConstants() {
    }
}
