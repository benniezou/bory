package com.bory.gad.resource.exchange.constants;

import java.util.List;

/**
 * GAD-03.4 资源导入导出与查询方案常量：业务类型、发号规则、状态、动作与长度上限。
 */
public final class ExchangeConstants {

    private ExchangeConstants() {
    }

    public static final String BIZ_IMPORT = "GAD_RESOURCE_IMPORT";
    public static final String BIZ_EXPORT = "GAD_RESOURCE_EXPORT";
    public static final String BIZ_QUERY_PROFILE = "GAD_RESOURCE_QUERY_PROFILE";

    public static final String NUMBER_IMPORT = "GAD_RESOURCE_IMPORT";
    public static final String NUMBER_EXPORT = "GAD_RESOURCE_EXPORT";
    public static final String NUMBER_RESOURCE = "GAD_RESOURCE";

    // 导入批次状态
    public static final String IMPORT_STATUS_UPLOADED = "UPLOADED";
    public static final String IMPORT_STATUS_PRECHECKING = "PRECHECKING";
    public static final String IMPORT_STATUS_ERROR = "ERROR";
    public static final String IMPORT_STATUS_READY = "READY";
    public static final String IMPORT_STATUS_CONFIRMED = "CONFIRMED";
    public static final String IMPORT_STATUS_IMPORTING = "IMPORTING";
    public static final String IMPORT_STATUS_COMPLETED = "COMPLETED";
    public static final String IMPORT_STATUS_FAILED = "FAILED";
    public static final String IMPORT_STATUS_CANCELLED = "CANCELLED";
    public static final List<String> IMPORT_STATUSES = List.of(
            IMPORT_STATUS_UPLOADED, IMPORT_STATUS_PRECHECKING, IMPORT_STATUS_ERROR,
            IMPORT_STATUS_READY, IMPORT_STATUS_CONFIRMED, IMPORT_STATUS_IMPORTING,
            IMPORT_STATUS_COMPLETED, IMPORT_STATUS_FAILED, IMPORT_STATUS_CANCELLED);
    public static final List<String> IMPORT_PRECHECKABLE_STATUSES = List.of(
            IMPORT_STATUS_UPLOADED, IMPORT_STATUS_ERROR);
    public static final List<String> IMPORT_LINES_EDITABLE_STATUSES = List.of(
            IMPORT_STATUS_UPLOADED, IMPORT_STATUS_ERROR);
    public static final List<String> IMPORT_CANCELLABLE_STATUSES = List.of(
            IMPORT_STATUS_UPLOADED, IMPORT_STATUS_ERROR, IMPORT_STATUS_READY, IMPORT_STATUS_CONFIRMED);

    // 导入明细状态
    public static final String LINE_STATUS_PENDING = "PENDING";
    public static final String LINE_STATUS_VALID = "VALID";
    public static final String LINE_STATUS_INVALID = "INVALID";
    public static final String LINE_STATUS_DUPLICATE = "DUPLICATE";
    public static final String LINE_STATUS_CONFIRMED = "CONFIRMED";
    public static final String LINE_STATUS_IMPORTED = "IMPORTED";
    public static final String LINE_STATUS_FAILED = "FAILED";
    public static final List<String> LINE_STATUSES = List.of(
            LINE_STATUS_PENDING, LINE_STATUS_VALID, LINE_STATUS_INVALID,
            LINE_STATUS_DUPLICATE, LINE_STATUS_CONFIRMED, LINE_STATUS_IMPORTED, LINE_STATUS_FAILED);

    // 导入类型
    public static final String IMPORT_TYPE_INDIVIDUAL = "INDIVIDUAL";
    public static final String IMPORT_TYPE_BATCH = "BATCH";
    public static final String IMPORT_TYPE_SHARED = "SHARED";
    public static final List<String> IMPORT_TYPES = List.of(
            IMPORT_TYPE_INDIVIDUAL, IMPORT_TYPE_BATCH, IMPORT_TYPE_SHARED);

    // 导出类型
    public static final String EXPORT_TYPE_RESOURCE = "RESOURCE";
    public static final String EXPORT_TYPE_HISTORY = "HISTORY";
    public static final String EXPORT_TYPE_ATTACHMENT_LIST = "ATTACHMENT_LIST";
    public static final List<String> EXPORT_TYPES = List.of(
            EXPORT_TYPE_RESOURCE, EXPORT_TYPE_HISTORY, EXPORT_TYPE_ATTACHMENT_LIST);

    // 导出任务状态
    public static final String EXPORT_STATUS_PENDING = "PENDING";
    public static final String EXPORT_STATUS_PROCESSING = "PROCESSING";
    public static final String EXPORT_STATUS_COMPLETED = "COMPLETED";
    public static final String EXPORT_STATUS_FAILED = "FAILED";
    public static final String EXPORT_STATUS_EXPIRED = "EXPIRED";
    public static final List<String> EXPORT_STATUSES = List.of(
            EXPORT_STATUS_PENDING, EXPORT_STATUS_PROCESSING, EXPORT_STATUS_COMPLETED,
            EXPORT_STATUS_FAILED, EXPORT_STATUS_EXPIRED);
    public static final List<String> EXPORT_COMPLETABLE_STATUSES = List.of(
            EXPORT_STATUS_PENDING, EXPORT_STATUS_PROCESSING);
    public static final List<String> EXPORT_FAILABLE_STATUSES = List.of(
            EXPORT_STATUS_PENDING, EXPORT_STATUS_PROCESSING);
    public static final List<String> EXPORT_EXPIRABLE_STATUSES = List.of(
            EXPORT_STATUS_PENDING, EXPORT_STATUS_PROCESSING, EXPORT_STATUS_COMPLETED);

    // 审计动作
    public static final String ACTION_CREATE = "CREATE";
    public static final String ACTION_UPDATE = "UPDATE";
    public static final String ACTION_REPLACE_LINES = "REPLACE_LINES";
    public static final String ACTION_PRECHECK = "PRECHECK";
    public static final String ACTION_CONFIRM = "CONFIRM";
    public static final String ACTION_CANCEL = "CANCEL";
    public static final String ACTION_COMPLETE = "COMPLETE";
    public static final String ACTION_FAIL = "FAIL";
    public static final String ACTION_EXPIRE = "EXPIRE";
    public static final String ACTION_DELETE = "DELETE";
    public static final String ACTION_SET_DEFAULT = "SET_DEFAULT";

    // 导入建档来源与原因
    public static final String SOURCE_TYPE_IMPORT = "IMPORT";
    public static final String IMPORT_REASON = "导入建档";
    public static final String DUPLICATE_MESSAGE = "重复资源";

    // 长度上限
    public static final int FILE_NAME_MAX_LEN = 255;
    public static final int FILE_HASH_MAX_LEN = 128;
    public static final int LINE_KEY_MAX_LEN = 128;
    public static final int ORIGINAL_RECORD_KEY_MAX_LEN = 128;
    public static final int ERROR_MESSAGE_MAX_LEN = 1000;
    public static final int PROFILE_CODE_MAX_LEN = 64;
    public static final int PROFILE_NAME_MAX_LEN = 128;
    public static final int REASON_MAX_LEN = 1000;
    public static final int AUDIT_REASON_MAX_LEN = 500;
}
