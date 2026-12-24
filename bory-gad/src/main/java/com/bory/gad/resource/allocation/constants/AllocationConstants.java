package com.bory.gad.resource.allocation.constants;

import com.bory.gad.resource.archive.constants.ResourceArchiveConstants;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * 办公资源分配申请、正式分配、多部门共享、交接、回收与分配历史常量（GAD-03 批次4C1：8 张表）。
 */
public final class AllocationConstants {

    private AllocationConstants() {
    }

    /** 幂等业务类型 / 统一编码引擎规则编码 */
    public static final String BIZ_APPLICATION = "GAD_RESOURCE_ALLOCATION_APP";
    public static final String BIZ_ALLOCATION = "GAD_RESOURCE_ALLOCATION";
    public static final String BIZ_HANDOVER = "GAD_RESOURCE_HANDOVER";
    public static final String BIZ_RECOVERY = "GAD_RESOURCE_RECOVERY";

    public static final String NUMBER_APPLICATION = "GAD_RESOURCE_ALLOCATION_APP";
    public static final String NUMBER_ALLOCATION = "GAD_RESOURCE_ALLOCATION";
    public static final String NUMBER_HANDOVER = "GAD_RESOURCE_HANDOVER";
    public static final String NUMBER_RECOVERY = "GAD_RESOURCE_RECOVERY";

    // ------------------------------------------------------------ 申请类型 / 目标类型

    public static final String APPLICATION_TYPE_LONG_TERM = "LONG_TERM";
    public static final String APPLICATION_TYPE_TEMPORARY = "TEMPORARY";
    public static final List<String> APPLICATION_TYPES = Collections.unmodifiableList(Arrays.asList(
            APPLICATION_TYPE_LONG_TERM, APPLICATION_TYPE_TEMPORARY));

    public static final String TARGET_COMPANY = "COMPANY";
    public static final String TARGET_DEPARTMENT = "DEPARTMENT";
    public static final String TARGET_PERSON = "PERSON";
    public static final String TARGET_PUBLIC_AREA = "PUBLIC_AREA";
    public static final String TARGET_MULTI_DEPARTMENT = "MULTI_DEPARTMENT";
    public static final List<String> TARGET_TYPES = Collections.unmodifiableList(Arrays.asList(
            TARGET_COMPANY, TARGET_DEPARTMENT, TARGET_PERSON,
            TARGET_PUBLIC_AREA, TARGET_MULTI_DEPARTMENT));

    // ------------------------------------------------------------ 分配申请状态

    public static final String APP_STATUS_DRAFT = "DRAFT";
    public static final String APP_STATUS_SUBMITTED = "SUBMITTED";
    public static final String APP_STATUS_WITHDRAWN = "WITHDRAWN";
    public static final String APP_STATUS_APPROVED = "APPROVED";
    public static final String APP_STATUS_REJECTED = "REJECTED";
    public static final String APP_STATUS_RETURNED = "RETURNED";
    public static final String APP_STATUS_CONFIRMED = "CONFIRMED";
    public static final String APP_STATUS_CANCELLED = "CANCELLED";
    public static final List<String> APP_STATUSES = Collections.unmodifiableList(Arrays.asList(
            APP_STATUS_DRAFT, APP_STATUS_SUBMITTED, APP_STATUS_WITHDRAWN, APP_STATUS_APPROVED,
            APP_STATUS_REJECTED, APP_STATUS_RETURNED, APP_STATUS_CONFIRMED, APP_STATUS_CANCELLED));

    /** 允许修改的状态 */
    public static final List<String> APP_EDITABLE_STATUSES = Collections.unmodifiableList(Arrays.asList(
            APP_STATUS_DRAFT, APP_STATUS_RETURNED));

    /** 允许提交的状态 */
    public static final List<String> APP_SUBMITTABLE_STATUSES = Collections.unmodifiableList(Arrays.asList(
            APP_STATUS_DRAFT, APP_STATUS_RETURNED));

    /** 允许取消的状态 */
    public static final List<String> APP_CANCELLABLE_STATUSES = Collections.unmodifiableList(Arrays.asList(
            APP_STATUS_DRAFT, APP_STATUS_SUBMITTED, APP_STATUS_RETURNED,
            APP_STATUS_APPROVED, APP_STATUS_REJECTED));

    // ------------------------------------------------------------ 申请明细状态

    public static final String LINE_STATUS_PENDING = "PENDING";
    public static final String LINE_STATUS_APPROVED = "APPROVED";
    public static final String LINE_STATUS_REJECTED = "REJECTED";
    public static final String LINE_STATUS_ALLOCATED = "ALLOCATED";
    public static final String LINE_STATUS_CANCELLED = "CANCELLED";

    // ------------------------------------------------------------ 审核结果

    public static final String REVIEW_APPROVED = "APPROVED";
    public static final String REVIEW_REJECTED = "REJECTED";
    public static final String REVIEW_RETURNED = "RETURNED";
    public static final List<String> REVIEW_RESULTS = Collections.unmodifiableList(Arrays.asList(
            REVIEW_APPROVED, REVIEW_REJECTED, REVIEW_RETURNED));

    public static final String REVIEW_ACTION_APPROVE = "APPROVE";
    public static final String REVIEW_ACTION_REJECT = "REJECT";
    public static final String REVIEW_ACTION_RETURN = "RETURN";

    // ------------------------------------------------------------ 正式分配状态

    public static final String ALLOCATION_STATUS_PENDING = "PENDING";
    public static final String ALLOCATION_STATUS_ACTIVE = "ACTIVE";
    public static final String ALLOCATION_STATUS_EXPIRED = "EXPIRED";
    public static final String ALLOCATION_STATUS_RECALLED = "RECALLED";
    public static final String ALLOCATION_STATUS_CLOSED = "CLOSED";
    public static final List<String> ALLOCATION_STATUSES = Collections.unmodifiableList(Arrays.asList(
            ALLOCATION_STATUS_PENDING, ALLOCATION_STATUS_ACTIVE, ALLOCATION_STATUS_EXPIRED,
            ALLOCATION_STATUS_RECALLED, ALLOCATION_STATUS_CLOSED));

    /** 多部门共享关系状态（gad_resource_allocation_department.status） */
    public static final String DEPT_STATUS_ACTIVE = "ACTIVE";
    public static final String DEPT_STATUS_INACTIVE = "INACTIVE";

    // ------------------------------------------------------------ 交接

    public static final String HANDOVER_TYPE_PERSON_CHANGE = "PERSON_CHANGE";
    public static final String HANDOVER_TYPE_DEPT_CHANGE = "DEPT_CHANGE";
    public static final String HANDOVER_TYPE_RESPONSIBILITY_CHANGE = "RESPONSIBILITY_CHANGE";
    public static final String HANDOVER_TYPE_RETURN = "RETURN";
    public static final List<String> HANDOVER_TYPES = Collections.unmodifiableList(Arrays.asList(
            HANDOVER_TYPE_PERSON_CHANGE, HANDOVER_TYPE_DEPT_CHANGE,
            HANDOVER_TYPE_RESPONSIBILITY_CHANGE, HANDOVER_TYPE_RETURN));

    public static final String HANDOVER_STATUS_DRAFT = "DRAFT";
    public static final String HANDOVER_STATUS_SUBMITTED = "SUBMITTED";
    public static final String HANDOVER_STATUS_CONFIRMED = "CONFIRMED";
    public static final String HANDOVER_STATUS_REJECTED = "REJECTED";
    public static final String HANDOVER_STATUS_CANCELLED = "CANCELLED";
    public static final List<String> HANDOVER_STATUSES = Collections.unmodifiableList(Arrays.asList(
            HANDOVER_STATUS_DRAFT, HANDOVER_STATUS_SUBMITTED, HANDOVER_STATUS_CONFIRMED,
            HANDOVER_STATUS_REJECTED, HANDOVER_STATUS_CANCELLED));
    public static final List<String> HANDOVER_CANCELLABLE_STATUSES = Collections.unmodifiableList(Arrays.asList(
            HANDOVER_STATUS_DRAFT, HANDOVER_STATUS_SUBMITTED));

    // ------------------------------------------------------------ 回收

    public static final String RECOVERY_TYPE_VOLUNTARY = "VOLUNTARY";
    public static final String RECOVERY_TYPE_EXPIRED = "EXPIRED";
    public static final String RECOVERY_TYPE_REASSIGN = "REASSIGN";
    public static final String RECOVERY_TYPE_EMPLOYEE_EXIT = "EMPLOYEE_EXIT";
    public static final String RECOVERY_TYPE_OTHER = "OTHER";
    public static final List<String> RECOVERY_TYPES = Collections.unmodifiableList(Arrays.asList(
            RECOVERY_TYPE_VOLUNTARY, RECOVERY_TYPE_EXPIRED, RECOVERY_TYPE_REASSIGN,
            RECOVERY_TYPE_EMPLOYEE_EXIT, RECOVERY_TYPE_OTHER));

    public static final String RECOVERY_STATUS_DRAFT = "DRAFT";
    public static final String RECOVERY_STATUS_SUBMITTED = "SUBMITTED";
    public static final String RECOVERY_STATUS_CONFIRMED = "CONFIRMED";
    public static final String RECOVERY_STATUS_REJECTED = "REJECTED";
    public static final String RECOVERY_STATUS_CANCELLED = "CANCELLED";
    public static final List<String> RECOVERY_STATUSES = Collections.unmodifiableList(Arrays.asList(
            RECOVERY_STATUS_DRAFT, RECOVERY_STATUS_SUBMITTED, RECOVERY_STATUS_CONFIRMED,
            RECOVERY_STATUS_REJECTED, RECOVERY_STATUS_CANCELLED));
    public static final List<String> RECOVERY_CANCELLABLE_STATUSES = Collections.unmodifiableList(Arrays.asList(
            RECOVERY_STATUS_DRAFT, RECOVERY_STATUS_SUBMITTED));

    // ------------------------------------------------------------ 分配历史

    public static final String CHANGE_TYPE_ALLOCATE = "ALLOCATE";
    public static final String CHANGE_TYPE_CHANGE = "CHANGE";
    public static final String CHANGE_TYPE_TRANSFER = "TRANSFER";
    public static final String CHANGE_TYPE_RECALL = "RECALL";
    public static final String CHANGE_TYPE_EXPIRE = "EXPIRE";
    public static final String CHANGE_TYPE_CLOSE = "CLOSE";
    public static final List<String> CHANGE_TYPES = Collections.unmodifiableList(Arrays.asList(
            CHANGE_TYPE_ALLOCATE, CHANGE_TYPE_CHANGE, CHANGE_TYPE_TRANSFER,
            CHANGE_TYPE_RECALL, CHANGE_TYPE_EXPIRE, CHANGE_TYPE_CLOSE));

    public static final String SOURCE_TYPE_APPLICATION = "ALLOCATION_APPLICATION";
    public static final String SOURCE_TYPE_ALLOCATION = "ALLOCATION";
    public static final String SOURCE_TYPE_HANDOVER = "HANDOVER";
    public static final String SOURCE_TYPE_RECOVERY = "RECOVERY";

    // ------------------------------------------------------------ 资源分配状态 / 动作码

    public static final String ASSIGNMENT_ALLOCATED = "ALLOCATED";
    public static final String ASSIGNMENT_UNASSIGNED = "UNASSIGNED";

    /** 分配回写资源档案使用的状态（与 4B 档案状态一致） */
    public static final String RESOURCE_STATUS_IN_USE = ResourceArchiveConstants.STATUS_IN_USE;
    public static final String RESOURCE_STATUS_AVAILABLE = ResourceArchiveConstants.STATUS_AVAILABLE;
    public static final String OWNERSHIP_STATUS_UNASSIGNED = ResourceArchiveConstants.OWNERSHIP_STATUS_UNASSIGNED;

    public static final String ACTION_CREATE = "CREATE";
    public static final String ACTION_UPDATE = "UPDATE";
    public static final String ACTION_SUBMIT = "SUBMIT";
    public static final String ACTION_REVIEW = "REVIEW";
    public static final String ACTION_CONFIRM = "CONFIRM";
    public static final String ACTION_WITHDRAW = "WITHDRAW";
    public static final String ACTION_CANCEL = "CANCEL";
    public static final String ACTION_END = "END";
    public static final String ACTION_RECALL = "RECALL";
    public static final String ACTION_EXPIRE = "EXPIRE";
    public static final String ACTION_REJECT = "REJECT";

    /** 不允许发起分配/交接/回收的资源状态 */
    public static final List<String> RESOURCE_BLOCKED_STATUSES = Collections.unmodifiableList(Arrays.asList(
            ResourceArchiveConstants.STATUS_DRAFT,
            ResourceArchiveConstants.STATUS_SCRAPPED,
            ResourceArchiveConstants.STATUS_CLOSED));

    // ------------------------------------------------------------ 默认文案 / 上限

    public static final String DEFAULT_ALLOCATE_REASON = "分配确认";
    public static final String DEFAULT_CONFIRM_REASON = "交接确认";
    public static final String DEFAULT_RECOVERY_CONFIRM_REASON = "回收确认";

    public static final int CODE_MAX_LEN = 64;
    public static final int PURPOSE_MAX_LEN = 1000;
    public static final int REASON_MAX_LEN = 1000;
    public static final int REVIEW_COMMENT_MAX_LEN = 1000;
    public static final int REMARK_MAX_LEN = 500;
    public static final int CONDITION_MAX_LEN = 1000;
    public static final int STATUS_REASON_MAX_LEN = 500;
}
