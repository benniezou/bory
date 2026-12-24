package com.bory.gad.affair.inspection.constants;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** 行政巡检常量（GAD-09 批次2B：巡检计划/项目/记录/结果明细/整改记录）。 */
public final class InspectionConstants {

    // ---------------- 巡检计划状态

    public static final String PLAN_STATUS_DRAFT = "DRAFT";

    public static final String PLAN_STATUS_ACTIVE = "ACTIVE";

    public static final String PLAN_STATUS_SUSPENDED = "SUSPENDED";

    public static final String PLAN_STATUS_CLOSED = "CLOSED";

    public static final List<String> PLAN_STATUSES = Collections.unmodifiableList(Arrays.asList(
            PLAN_STATUS_DRAFT, PLAN_STATUS_ACTIVE, PLAN_STATUS_SUSPENDED, PLAN_STATUS_CLOSED));

    /** 允许修改计划与维护项目的状态（CLOSED 拒绝） */
    public static final List<String> PLAN_EDITABLE_STATUSES = Collections.unmodifiableList(Arrays.asList(
            PLAN_STATUS_DRAFT, PLAN_STATUS_ACTIVE, PLAN_STATUS_SUSPENDED));

    // ---------------- 巡检类型

    public static final String TYPE_OFFICE_ENVIRONMENT = "OFFICE_ENVIRONMENT";

    public static final String TYPE_CLEANLINESS = "CLEANLINESS";

    public static final String TYPE_SAFETY = "SAFETY";

    public static final String TYPE_PUBLIC_AREA = "PUBLIC_AREA";

    public static final String TYPE_OTHER = "OTHER";

    public static final List<String> INSPECTION_TYPES = Collections.unmodifiableList(Arrays.asList(
            TYPE_OFFICE_ENVIRONMENT, TYPE_CLEANLINESS, TYPE_SAFETY, TYPE_PUBLIC_AREA, TYPE_OTHER));

    // ---------------- 巡检频次

    public static final String FREQUENCY_DAILY = "DAILY";

    public static final String FREQUENCY_WEEKLY = "WEEKLY";

    public static final String FREQUENCY_MONTHLY = "MONTHLY";

    public static final String FREQUENCY_QUARTERLY = "QUARTERLY";

    public static final String FREQUENCY_AD_HOC = "AD_HOC";

    public static final List<String> FREQUENCY_TYPES = Collections.unmodifiableList(Arrays.asList(
            FREQUENCY_DAILY, FREQUENCY_WEEKLY, FREQUENCY_MONTHLY, FREQUENCY_QUARTERLY, FREQUENCY_AD_HOC));

    // ---------------- 巡检项目

    public static final String RESULT_TYPE_PASS_FAIL = "PASS_FAIL";

    public static final String RESULT_TYPE_YES_NO = "YES_NO";

    public static final String RESULT_TYPE_NUMBER = "NUMBER";

    public static final String RESULT_TYPE_TEXT = "TEXT";

    public static final List<String> ITEM_RESULT_TYPES = Collections.unmodifiableList(Arrays.asList(
            RESULT_TYPE_PASS_FAIL, RESULT_TYPE_YES_NO, RESULT_TYPE_NUMBER, RESULT_TYPE_TEXT));

    public static final String SEVERITY_LOW = "LOW";

    public static final String SEVERITY_NORMAL = "NORMAL";

    public static final String SEVERITY_HIGH = "HIGH";

    public static final String SEVERITY_CRITICAL = "CRITICAL";

    public static final List<String> FAILURE_SEVERITIES = Collections.unmodifiableList(Arrays.asList(
            SEVERITY_LOW, SEVERITY_NORMAL, SEVERITY_HIGH, SEVERITY_CRITICAL));

    public static final String ITEM_STATUS_ACTIVE = "ACTIVE";

    public static final String ITEM_STATUS_INACTIVE = "INACTIVE";

    // ---------------- 巡检结果明细

    public static final String RESULT_STATUS_PASS = "PASS";

    public static final String RESULT_STATUS_FAIL = "FAIL";

    public static final String RESULT_STATUS_NOT_APPLICABLE = "NOT_APPLICABLE";

    public static final List<String> RESULT_STATUSES = Collections.unmodifiableList(Arrays.asList(
            RESULT_STATUS_PASS, RESULT_STATUS_FAIL, RESULT_STATUS_NOT_APPLICABLE));

    // ---------------- 巡检记录

    public static final String RECORD_STATUS_DRAFT = "DRAFT";

    public static final String RECORD_STATUS_COMPLETED = "COMPLETED";

    public static final String RECORD_STATUS_CANCELLED = "CANCELLED";

    public static final List<String> RECORD_STATUSES = Collections.unmodifiableList(Arrays.asList(
            RECORD_STATUS_DRAFT, RECORD_STATUS_COMPLETED, RECORD_STATUS_CANCELLED));

    public static final String INSPECTION_RESULT_PASS = "PASS";

    public static final String INSPECTION_RESULT_FAIL = "FAIL";

    public static final String INSPECTION_RESULT_CONDITIONAL = "CONDITIONAL";

    public static final List<String> INSPECTION_RESULTS = Collections.unmodifiableList(Arrays.asList(
            INSPECTION_RESULT_PASS, INSPECTION_RESULT_FAIL, INSPECTION_RESULT_CONDITIONAL));

    // ---------------- 整改记录

    public static final String RECTIFICATION_OPEN = "OPEN";

    public static final String RECTIFICATION_PROCESSING = "PROCESSING";

    public static final String RECTIFICATION_WAITING_RECHECK = "WAITING_RECHECK";

    public static final String RECTIFICATION_COMPLETED = "COMPLETED";

    public static final String RECTIFICATION_CANCELLED = "CANCELLED";

    public static final List<String> RECTIFICATION_STATUSES = Collections.unmodifiableList(Arrays.asList(
            RECTIFICATION_OPEN, RECTIFICATION_PROCESSING, RECTIFICATION_WAITING_RECHECK,
            RECTIFICATION_COMPLETED, RECTIFICATION_CANCELLED));

    /** 进行中的整改状态（逾期判定口径） */
    public static final List<String> RECTIFICATION_ACTIVE_STATUSES = Collections.unmodifiableList(Arrays.asList(
            RECTIFICATION_OPEN, RECTIFICATION_PROCESSING, RECTIFICATION_WAITING_RECHECK));

    /** 允许取消的整改状态 */
    public static final List<String> RECTIFICATION_CANCELLABLE_STATUSES = Collections.unmodifiableList(Arrays.asList(
            RECTIFICATION_OPEN, RECTIFICATION_PROCESSING, RECTIFICATION_WAITING_RECHECK));

    public static final String RECHECK_PASS = "PASS";

    public static final String RECHECK_FAIL = "FAIL";

    public static final List<String> RECHECK_RESULTS = Collections.unmodifiableList(Arrays.asList(
            RECHECK_PASS, RECHECK_FAIL));

    // ---------------- 动作编码

    public static final String ACTION_CREATE = "CREATE";

    public static final String ACTION_UPDATE = "UPDATE";

    public static final String ACTION_STATUS = "STATUS";

    public static final String ACTION_ITEM_REPLACE = "ITEM_REPLACE";

    public static final String ACTION_COMPLETE = "COMPLETE";

    public static final String ACTION_CONFIRM = "CONFIRM";

    public static final String ACTION_CANCEL = "CANCEL";

    public static final String ACTION_PROCESS = "PROCESS";

    public static final String ACTION_RECHECK = "RECHECK";

    // ---------------- 业务类型与编号规则代码

    public static final String BIZ_PLAN = "GAD_INSPECTION_PLAN";

    public static final String BIZ_RECORD = "GAD_INSPECTION_RECORD";

    public static final String BIZ_RECTIFICATION = "GAD_INSPECTION_RECTIFICATION";

    public static final String NUMBER_PLAN = "GAD_INSPECTION_PLAN";

    public static final String NUMBER_ITEM = "GAD_INSPECTION_ITEM";

    public static final String NUMBER_RECORD = "GAD_INSPECTION_RECORD";

    public static final String NUMBER_RECTIFICATION = "GAD_INSPECTION_RECTIFICATION";

    private InspectionConstants() {
    }
}
