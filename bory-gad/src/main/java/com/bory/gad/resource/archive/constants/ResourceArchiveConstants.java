package com.bory.gad.resource.archive.constants;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 办公资源档案、批次、转换常量（GAD-03 批次4B：10 张档案/批次/转换表）。
 */
public final class ResourceArchiveConstants {

    private ResourceArchiveConstants() {
    }

    /** 幂等业务类型 */
    public static final String BIZ_ARCHIVE = "GAD_RESOURCE_ARCHIVE";
    public static final String BIZ_CONVERSION = "GAD_RESOURCE_CONVERSION";

    /** 统一编码引擎规则编码 */
    public static final String NUMBER_RESOURCE = "GAD_RESOURCE";
    public static final String NUMBER_CONVERSION = "GAD_RESOURCE_CONVERSION";

    // ------------------------------------------------------------ 资源状态

    public static final String STATUS_DRAFT = "DRAFT";
    public static final String STATUS_AVAILABLE = "AVAILABLE";
    public static final String STATUS_PENDING_ASSIGNMENT = "PENDING_ASSIGNMENT";
    public static final String STATUS_IN_USE = "IN_USE";
    public static final String STATUS_BORROWED = "BORROWED";
    public static final String STATUS_MAINTENANCE = "MAINTENANCE";
    public static final String STATUS_FAULTY = "FAULTY";
    public static final String STATUS_SUSPENDED = "SUSPENDED";
    public static final String STATUS_SCRAPPED = "SCRAPPED";
    public static final String STATUS_CLOSED = "CLOSED";

    public static final List<String> RESOURCE_STATUSES = Collections.unmodifiableList(Arrays.asList(
            STATUS_DRAFT, STATUS_AVAILABLE, STATUS_PENDING_ASSIGNMENT, STATUS_IN_USE,
            STATUS_BORROWED, STATUS_MAINTENANCE, STATUS_FAULTY, STATUS_SUSPENDED,
            STATUS_SCRAPPED, STATUS_CLOSED));

    /** 终态：报废/关闭后不可再变更 */
    public static final List<String> TERMINAL_STATUSES = Collections.unmodifiableList(Arrays.asList(
            STATUS_SCRAPPED, STATUS_CLOSED));

    /** 手工状态接口禁止直接进入的状态（由分配/借用业务驱动） */
    public static final List<String> MANUAL_FORBIDDEN_TARGETS = Collections.unmodifiableList(Arrays.asList(
            STATUS_IN_USE, STATUS_BORROWED));

    /** 手工状态流转矩阵（不含 DRAFT，DRAFT 只能通过建档确认离开） */
    private static final Map<String, List<String>> MANUAL_TRANSITIONS;

    static {
        Map<String, List<String>> map = new LinkedHashMap<>();
        map.put(STATUS_AVAILABLE, Collections.unmodifiableList(Arrays.asList(
                STATUS_PENDING_ASSIGNMENT, STATUS_MAINTENANCE, STATUS_FAULTY,
                STATUS_SUSPENDED, STATUS_SCRAPPED, STATUS_CLOSED)));
        map.put(STATUS_PENDING_ASSIGNMENT, Collections.unmodifiableList(Arrays.asList(
                STATUS_AVAILABLE, STATUS_IN_USE, STATUS_SCRAPPED, STATUS_CLOSED)));
        map.put(STATUS_IN_USE, Collections.unmodifiableList(Arrays.asList(
                STATUS_AVAILABLE, STATUS_PENDING_ASSIGNMENT, STATUS_MAINTENANCE,
                STATUS_FAULTY, STATUS_SUSPENDED, STATUS_CLOSED)));
        map.put(STATUS_BORROWED, Collections.unmodifiableList(Arrays.asList(
                STATUS_AVAILABLE, STATUS_MAINTENANCE, STATUS_FAULTY, STATUS_SUSPENDED, STATUS_CLOSED)));
        map.put(STATUS_MAINTENANCE, Collections.unmodifiableList(Arrays.asList(
                STATUS_AVAILABLE, STATUS_PENDING_ASSIGNMENT, STATUS_FAULTY,
                STATUS_SUSPENDED, STATUS_SCRAPPED, STATUS_CLOSED)));
        map.put(STATUS_FAULTY, Collections.unmodifiableList(Arrays.asList(
                STATUS_AVAILABLE, STATUS_MAINTENANCE, STATUS_SUSPENDED, STATUS_SCRAPPED, STATUS_CLOSED)));
        map.put(STATUS_SUSPENDED, Collections.unmodifiableList(Arrays.asList(
                STATUS_AVAILABLE, STATUS_PENDING_ASSIGNMENT, STATUS_MAINTENANCE,
                STATUS_FAULTY, STATUS_SCRAPPED, STATUS_CLOSED)));
        MANUAL_TRANSITIONS = Collections.unmodifiableMap(map);
    }

    public static List<String> allowedTransitions(String fromStatus) {
        List<String> allowed = MANUAL_TRANSITIONS.get(fromStatus);
        return allowed == null ? Collections.emptyList() : allowed;
    }

    // ------------------------------------------------------------ 管理形态

    public static final String MODE_INDIVIDUAL = "INDIVIDUAL";
    public static final String MODE_BATCH = "BATCH";
    public static final String MODE_SHARED = "SHARED";
    public static final List<String> MANAGEMENT_MODES = Collections.unmodifiableList(Arrays.asList(
            MODE_INDIVIDUAL, MODE_BATCH, MODE_SHARED));

    // ------------------------------------------------------------ 取得方式 / 来源类型

    public static final String ACQUISITION_PURCHASE = "PURCHASE";
    public static final String ACQUISITION_IMPORT = "IMPORT";
    public static final String ACQUISITION_TRANSFER = "TRANSFER";
    public static final String ACQUISITION_OTHER = "OTHER";
    public static final String DEFAULT_ACQUISITION_TYPE = ACQUISITION_OTHER;
    public static final List<String> ACQUISITION_TYPES = Collections.unmodifiableList(Arrays.asList(
            ACQUISITION_PURCHASE, ACQUISITION_IMPORT, ACQUISITION_TRANSFER, ACQUISITION_OTHER));

    public static final String SOURCE_PURCHASE = "PURCHASE";
    public static final String SOURCE_IMPORT = "IMPORT";
    public static final String SOURCE_COMPANY_TRANSFER = "COMPANY_TRANSFER";
    public static final String SOURCE_INTERNAL_TRANSFER = "INTERNAL_TRANSFER";
    public static final String SOURCE_OTHER = "OTHER";
    public static final List<String> SOURCE_TYPES = Collections.unmodifiableList(Arrays.asList(
            SOURCE_PURCHASE, SOURCE_IMPORT, SOURCE_COMPANY_TRANSFER, SOURCE_INTERNAL_TRANSFER, SOURCE_OTHER));

    // ------------------------------------------------------------ 归属

    public static final String OWNERSHIP_STATUS_UNASSIGNED = "UNASSIGNED";
    public static final String OWNERSHIP_STATUS_DEPARTMENT = "DEPARTMENT";
    public static final String OWNERSHIP_STATUS_PERSON = "PERSON";
    public static final String OWNERSHIP_STATUS_PUBLIC_AREA = "PUBLIC_AREA";
    public static final String OWNERSHIP_STATUS_ASSIGNED = "ASSIGNED";
    public static final List<String> OWNERSHIP_STATUSES = Collections.unmodifiableList(Arrays.asList(
            OWNERSHIP_STATUS_DEPARTMENT, OWNERSHIP_STATUS_PERSON,
            OWNERSHIP_STATUS_PUBLIC_AREA, OWNERSHIP_STATUS_UNASSIGNED));

    public static final String OWNER_COMPANY = "COMPANY";
    public static final String OWNER_DEPARTMENT = "DEPARTMENT";
    public static final String OWNER_PERSON = "PERSON";
    public static final String OWNER_PUBLIC_AREA = "PUBLIC_AREA";
    public static final String OWNER_UNASSIGNED = "UNASSIGNED";
    public static final List<String> OWNER_TYPES = Collections.unmodifiableList(Arrays.asList(
            OWNER_COMPANY, OWNER_DEPARTMENT, OWNER_PERSON, OWNER_PUBLIC_AREA, OWNER_UNASSIGNED));

    public static final String RELATION_MANAGEMENT = "MANAGEMENT";
    public static final String RELATION_USAGE = "USAGE";
    public static final List<String> RELATION_TYPES = Collections.unmodifiableList(Arrays.asList(
            RELATION_MANAGEMENT, RELATION_USAGE));

    // ------------------------------------------------------------ 地点

    public static final String LOCATION_ROLE_STORAGE = "STORAGE";
    public static final String LOCATION_ROLE_USAGE = "USAGE";
    public static final String LOCATION_ROLE_RESPONSIBILITY = "RESPONSIBILITY";
    public static final List<String> LOCATION_ROLES = Collections.unmodifiableList(Arrays.asList(
            LOCATION_ROLE_STORAGE, LOCATION_ROLE_USAGE, LOCATION_ROLE_RESPONSIBILITY));

    // ------------------------------------------------------------ 档案版本 / 状态历史

    public static final String CHANGE_TYPE_CREATE = "CREATE";
    public static final String CHANGE_TYPE_UPDATE = "UPDATE";
    public static final String CHANGE_TYPE_TRANSFER = "TRANSFER";
    public static final String CHANGE_TYPE_CONVERT = "CONVERT";
    public static final String CHANGE_TYPE_CORRECTION = "CORRECTION";

    public static final String SOURCE_TYPE_CONFIRM = "CONFIRM";
    public static final String SOURCE_TYPE_STATUS = "STATUS_CHANGE";
    public static final String SOURCE_TYPE_LOCATION = "LOCATION";
    public static final String SOURCE_TYPE_OWNERSHIP = "OWNERSHIP";
    public static final String SOURCE_TYPE_CONVERSION = "CONVERSION";

    // ------------------------------------------------------------ 动作码

    public static final String ACTION_CREATE = "CREATE";
    public static final String ACTION_UPDATE = "UPDATE";
    public static final String ACTION_CONFIRM = "CONFIRM";
    public static final String ACTION_STATUS = "STATUS";
    public static final String ACTION_LOCATION = "LOCATION";
    public static final String ACTION_OWNERSHIP = "OWNERSHIP";
    public static final String ACTION_SUBMIT = "SUBMIT";
    public static final String ACTION_REVIEW = "REVIEW";
    public static final String ACTION_COMPLETE = "COMPLETE";
    public static final String ACTION_CANCEL = "CANCEL";

    // ------------------------------------------------------------ 形态转换

    public static final String CONVERSION_STATUS_DRAFT = "DRAFT";
    public static final String CONVERSION_STATUS_SUBMITTED = "SUBMITTED";
    public static final String CONVERSION_STATUS_APPROVED = "APPROVED";
    public static final String CONVERSION_STATUS_REJECTED = "REJECTED";
    public static final String CONVERSION_STATUS_COMPLETED = "COMPLETED";
    public static final String CONVERSION_STATUS_CANCELLED = "CANCELLED";
    public static final List<String> CONVERSION_STATUSES = Collections.unmodifiableList(Arrays.asList(
            CONVERSION_STATUS_DRAFT, CONVERSION_STATUS_SUBMITTED, CONVERSION_STATUS_APPROVED,
            CONVERSION_STATUS_REJECTED, CONVERSION_STATUS_COMPLETED, CONVERSION_STATUS_CANCELLED));
    public static final List<String> CONVERSION_CANCELLABLE_STATUSES = Collections.unmodifiableList(Arrays.asList(
            CONVERSION_STATUS_DRAFT, CONVERSION_STATUS_SUBMITTED, CONVERSION_STATUS_APPROVED));

    public static final String DECISION_APPROVE = "APPROVE";
    public static final String DECISION_REJECT = "REJECT";
    public static final String DECISION_APPROVED = "APPROVED";
    public static final String DECISION_REJECTED = "REJECTED";

    // ------------------------------------------------------------ 默认原因 / 上限

    public static final String DEFAULT_CREATE_REASON = "创建资源档案";
    public static final String DEFAULT_CONFIRM_REASON = "建档确认";
    public static final String DEFAULT_CONVERTED_REASON = "转换生成";
    public static final String DEFAULT_OWNERSHIP_REASON_UNASSIGNED = "解除归属";

    public static final int CODE_MAX_LEN = 64;
    public static final int NAME_MAX_LEN = 200;
    public static final int BRAND_MAX_LEN = 100;
    public static final int MODEL_MAX_LEN = 128;
    public static final int SPECIFICATION_MAX_LEN = 500;
    public static final int SERIAL_MAX_LEN = 128;
    public static final int ASSET_CARD_NO_MAX_LEN = 64;
    public static final int UNIT_MAX_LEN = 32;
    public static final int DESCRIPTION_MAX_LEN = 2000;
    public static final int REMARK_MAX_LEN = 500;
    public static final int REASON_MAX_LEN = 1000;
    public static final int FIELD_CODE_MAX_LEN = 64;
    public static final int DOCUMENT_NO_MAX_LEN = 64;
    public static final int SYSTEM_MAX_LEN = 64;
    public static final int RECORD_KEY_MAX_LEN = 128;
    public static final int CURRENCY_MAX_LEN = 8;
    public static final int BATCH_NO_MAX_LEN = 64;
    public static final int CONVERSION_NO_MAX_LEN = 64;
    public static final int SOURCE_TYPE_MAX_LEN = 32;

    /** 单次逐件转换允许生成的目标资源数量上限 */
    public static final int MAX_CONVERT_TARGETS = 1000;
}
