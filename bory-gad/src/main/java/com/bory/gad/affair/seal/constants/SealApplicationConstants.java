package com.bory.gad.affair.seal.constants;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** ADM-09 V2.1 用印申请/文件明细/实际用印/状态历史常量。 */
public final class SealApplicationConstants {

    public static final String BIZ_APPLICATION = "GAD_SEAL_APPLICATION";

    public static final String BIZ_USAGE = "GAD_SEAL_USAGE";

    public static final String NUMBER_RULE_APPLICATION = "GAD_SEAL_APPLICATION";

    public static final String NUMBER_RULE_USAGE = "GAD_SEAL_USAGE";

    public static final String APP_DRAFT = "DRAFT";

    public static final String APP_PENDING_USE = "PENDING_USE";

    public static final String APP_IN_USE = "IN_USE";

    public static final String APP_COMPLETED = "COMPLETED";

    public static final String APP_CANCELLED = "CANCELLED";

    public static final List<String> APP_STATUSES = Collections.unmodifiableList(Arrays.asList(
            APP_DRAFT, APP_PENDING_USE, APP_IN_USE, APP_COMPLETED, APP_CANCELLED));

    public static final List<String> APP_EDITABLE_STATUSES = Collections.unmodifiableList(Arrays.asList(APP_DRAFT));

    public static final List<String> APP_CANCELLABLE_STATUSES = Collections.unmodifiableList(Arrays.asList(
            APP_DRAFT, APP_PENDING_USE, APP_IN_USE));

    public static final String TERM_YEAR = "YEAR";

    public static final String TERM_MONTH = "MONTH";

    public static final String TERM_DAY = "DAY";

    public static final Set<String> TERM_UNITS = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(
            TERM_YEAR, TERM_MONTH, TERM_DAY)));

    public static final String USAGE_PENDING = "PENDING";

    public static final String USAGE_IN_PROGRESS = "IN_PROGRESS";

    public static final String USAGE_COMPLETED = "COMPLETED";

    public static final String USAGE_CANCELLED = "CANCELLED";

    public static final List<String> USAGE_STATUSES = Collections.unmodifiableList(Arrays.asList(
            USAGE_PENDING, USAGE_IN_PROGRESS, USAGE_COMPLETED, USAGE_CANCELLED));

    public static final String RESULT_SUCCESS = "SUCCESS";

    public static final String RESULT_INCOMPLETE = "INCOMPLETE";

    public static final String RESULT_FAILED = "FAILED";

    public static final String RESULT_OTHER = "OTHER";

    public static final Set<String> USAGE_RESULTS = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(
            RESULT_SUCCESS, RESULT_INCOMPLETE, RESULT_FAILED, RESULT_OTHER)));

    public static final String ACTION_CREATE = "CREATE";

    public static final String ACTION_UPDATE = "UPDATE";

    public static final String ACTION_REGISTER = "REGISTER";

    public static final String ACTION_START_USE = "START_USE";

    public static final String ACTION_COMPLETE_USE = "COMPLETE_USE";

    public static final String ACTION_CANCEL = "CANCEL";

    public static final String ACTION_EXPIRY_OVERRIDE = "EXPIRY_OVERRIDE";

    public static final String ACTION_DETAIL_CREATE = "DETAIL_CREATE";

    public static final String ACTION_DETAIL_UPDATE = "DETAIL_UPDATE";

    public static final String ACTION_DETAIL_DELETE = "DETAIL_DELETE";

    public static final String DIM_BUSINESS = "BUSINESS";

    public static final String DIM_FIELD_CHANGE = "FIELD_CHANGE";

    public static final String FILE_BIZ_SEAL = "ADM_SEAL";

    public static final String FILE_BIZ_APPLICATION = "ADM_SEAL_APPLICATION";

    public static final String FILE_BIZ_APPLICATION_DETAIL = "ADM_SEAL_APPLICATION_DETAIL";

    public static final String FILE_BIZ_USAGE = "ADM_SEAL_USAGE";

    public static final String ATTACH_SEAL_PHOTO = "SEAL_PHOTO";

    public static final String ATTACH_SEAL_APPLICATION_ATTACHMENT = "SEAL_APPLICATION_ATTACHMENT";

    public static final String ATTACH_SEAL_APPLICATION_DOCUMENT = "SEAL_APPLICATION_DOCUMENT";

    public static final String ATTACH_SEAL_USAGE_FILE = "SEAL_USAGE_FILE";

    public static final String FILE_CATEGORY_IMAGE = "IMAGE";

    public static final String FILE_CATEGORY_DOCUMENT = "DOCUMENT";

    public static final String COMPANY_KEY_CURRENT = "CURRENT";

    public static final String COMPANY_NAME_CURRENT = "当前公司";

    private SealApplicationConstants() {
    }
}
