package com.bory.gad.affair.history.constants;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * 行政事务业务历史与附件关联常量（GAD-09 批次2B：gad_admin_affair_history / gad_admin_affair_file）。
 */
public final class AffairHistoryConstants {

    public static final String BUSINESS_SERVICE = "SERVICE";

    public static final String BUSINESS_MAIL = "MAIL";

    public static final String BUSINESS_SEAL = "SEAL";

    public static final String BUSINESS_INSPECTION = "INSPECTION";

    public static final String BUSINESS_LOST_FOUND = "LOST_FOUND";

    public static final String BUSINESS_CLAIM = "CLAIM";

    public static final String BUSINESS_OTHER = "OTHER";

    public static final List<String> BUSINESS_TYPES = Collections.unmodifiableList(Arrays.asList(
            BUSINESS_SERVICE, BUSINESS_MAIL, BUSINESS_SEAL, BUSINESS_INSPECTION,
            BUSINESS_LOST_FOUND, BUSINESS_CLAIM, BUSINESS_OTHER));

    public static final String CHANGE_CREATE = "CREATE";

    public static final String CHANGE_UPDATE = "UPDATE";

    public static final String CHANGE_SUBMIT = "SUBMIT";

    public static final String CHANGE_REVIEW = "REVIEW";

    public static final String CHANGE_TRANSFER = "TRANSFER";

    public static final String CHANGE_CONFIRM = "CONFIRM";

    public static final String CHANGE_CANCEL = "CANCEL";

    public static final String CHANGE_CLOSE = "CLOSE";

    public static final List<String> CHANGE_TYPES = Collections.unmodifiableList(Arrays.asList(
            CHANGE_CREATE, CHANGE_UPDATE, CHANGE_SUBMIT, CHANGE_REVIEW,
            CHANGE_TRANSFER, CHANGE_CONFIRM, CHANGE_CANCEL, CHANGE_CLOSE));

    public static final String FILE_CATEGORY_APPLICATION = "APPLICATION";

    public static final String FILE_CATEGORY_PROOF = "PROOF";

    public static final String FILE_CATEGORY_PHOTO = "PHOTO";

    public static final String FILE_CATEGORY_REPORT = "REPORT";

    public static final String FILE_CATEGORY_CONTRACT = "CONTRACT";

    public static final String FILE_CATEGORY_OTHER = "OTHER";

    public static final List<String> FILE_CATEGORIES = Collections.unmodifiableList(Arrays.asList(
            FILE_CATEGORY_APPLICATION, FILE_CATEGORY_PROOF, FILE_CATEGORY_PHOTO,
            FILE_CATEGORY_REPORT, FILE_CATEGORY_CONTRACT, FILE_CATEGORY_OTHER));

    public static final String RELATION_ACTIVE = "ACTIVE";

    public static final String RELATION_INACTIVE = "INACTIVE";

    public static final String BIZ_HISTORY = "GAD_AFFAIR_HISTORY";

    public static final String BIZ_FILE = "GAD_AFFAIR_FILE";

    public static final String ACTION_BIND = "BIND";

    public static final String ACTION_REACTIVATE = "REACTIVATE";

    public static final String ACTION_UNBIND = "UNBIND";

    private AffairHistoryConstants() {
    }
}
