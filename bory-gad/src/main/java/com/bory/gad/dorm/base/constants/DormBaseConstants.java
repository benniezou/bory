package com.bory.gad.dorm.base.constants;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * GAD-06 批次6A 宿舍基础档案与公共历史常量。
 *
 * <p>状态矩阵：
 * <ul>
 *   <li>楼栋：DRAFT→ACTIVE/CLOSED，ACTIVE↔SUSPENDED，ACTIVE/SUSPENDED→CLOSED，CLOSED 终态；</li>
 *   <li>房间：AVAILABLE↔MAINTENANCE/SUSPENDED、MAINTENANCE↔SUSPENDED、三者→CLOSED，CLOSED 终态；
 *       FULL 由入住人数自动维护，不允许人工设置/人工流转；</li>
 *   <li>床位：AVAILABLE↔MAINTENANCE/SUSPENDED，MAINTENANCE↔SUSPENDED；
 *       OCCUPIED/RESERVED 由入住业务维护，不允许人工设置/人工流转；</li>
 *   <li>设施：NORMAL/FAULTY/MAINTENANCE 互转，三者→RETIRED，RETIRED 终态；</li>
 *   <li>类型/楼层：ACTIVE↔INACTIVE。</li>
 * </ul>
 */
public final class DormBaseConstants {

    private DormBaseConstants() {
    }

    // ------------------------------------------------------------ 业务类型（gad_status_log.business_type）
    public static final String BIZ_TYPE = "GAD_DORM_TYPE";
    public static final String BIZ_BUILDING = "GAD_DORM_BUILDING";
    public static final String BIZ_FLOOR = "GAD_DORM_FLOOR";
    public static final String BIZ_ROOM = "GAD_DORM_ROOM";
    public static final String BIZ_BED = "GAD_DORM_BED";
    public static final String BIZ_FACILITY = "GAD_DORM_FACILITY";
    public static final String BIZ_MASTER_HISTORY = "GAD_DORM_MASTER_HISTORY";
    public static final String BIZ_BUSINESS_HISTORY = "GAD_DORM_BUSINESS_HISTORY";

    // ------------------------------------------------------------ 动作码
    public static final String ACTION_CREATE = "CREATE";
    public static final String ACTION_UPDATE = "UPDATE";
    public static final String ACTION_STATUS = "STATUS_CHANGE";

    // ------------------------------------------------------------ 档案变更历史枚举
    public static final String OBJECT_BUILDING = "BUILDING";
    public static final String OBJECT_FLOOR = "FLOOR";
    public static final String OBJECT_ROOM = "ROOM";
    public static final String OBJECT_BED = "BED";
    public static final String OBJECT_FACILITY = "FACILITY";
    public static final List<String> OBJECT_TYPES = List.of(
            OBJECT_BUILDING, OBJECT_FLOOR, OBJECT_ROOM, OBJECT_BED, OBJECT_FACILITY);

    public static final String CHANGE_CREATE = "CREATE";
    public static final String CHANGE_UPDATE = "UPDATE";
    public static final String CHANGE_STATUS = "STATUS_CHANGE";
    public static final String CHANGE_MOVE = "MOVE";
    public static final String CHANGE_CLOSE = "CLOSE";
    public static final List<String> MASTER_CHANGE_TYPES = List.of(
            CHANGE_CREATE, CHANGE_UPDATE, CHANGE_STATUS, CHANGE_MOVE, CHANGE_CLOSE);

    // ------------------------------------------------------------ 业务历史枚举
    public static final String BUSINESS_APPLICATION = "APPLICATION";
    public static final String BUSINESS_ALLOCATION = "ALLOCATION";
    public static final String BUSINESS_TRANSFER = "TRANSFER";
    public static final String BUSINESS_CHECKOUT = "CHECKOUT";
    public static final String BUSINESS_BILL = "BILL";
    public static final String BUSINESS_MAINTENANCE = "MAINTENANCE";
    public static final String BUSINESS_INSPECTION = "INSPECTION";
    public static final List<String> BUSINESS_TYPES = List.of(
            BUSINESS_APPLICATION, BUSINESS_ALLOCATION, BUSINESS_TRANSFER, BUSINESS_CHECKOUT,
            BUSINESS_BILL, BUSINESS_MAINTENANCE, BUSINESS_INSPECTION);

    public static final String BIZ_CHANGE_CREATE = "CREATE";
    public static final String BIZ_CHANGE_UPDATE = "UPDATE";
    public static final String BIZ_CHANGE_STATUS = "STATUS_CHANGE";
    public static final String BIZ_CHANGE_CONFIRM = "CONFIRM";
    public static final String BIZ_CHANGE_CANCEL = "CANCEL";
    public static final String BIZ_CHANGE_COMPLETE = "COMPLETE";
    public static final List<String> BUSINESS_CHANGE_TYPES = List.of(
            BIZ_CHANGE_CREATE, BIZ_CHANGE_UPDATE, BIZ_CHANGE_STATUS,
            BIZ_CHANGE_CONFIRM, BIZ_CHANGE_CANCEL, BIZ_CHANGE_COMPLETE);

    // ------------------------------------------------------------ 性别策略
    public static final String GENDER_MALE = "MALE";
    public static final String GENDER_FEMALE = "FEMALE";
    public static final String GENDER_UNRESTRICTED = "UNRESTRICTED";
    public static final List<String> GENDER_POLICIES = List.of(
            GENDER_MALE, GENDER_FEMALE, GENDER_UNRESTRICTED);

    // ------------------------------------------------------------ 状态枚举
    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_INACTIVE = "INACTIVE";
    public static final List<String> ACTIVE_INACTIVE_STATUSES = List.of(STATUS_ACTIVE, STATUS_INACTIVE);

    public static final String BUILDING_STATUS_DRAFT = "DRAFT";
    public static final String BUILDING_STATUS_ACTIVE = "ACTIVE";
    public static final String BUILDING_STATUS_SUSPENDED = "SUSPENDED";
    public static final String BUILDING_STATUS_CLOSED = "CLOSED";
    public static final List<String> BUILDING_STATUSES = List.of(
            BUILDING_STATUS_DRAFT, BUILDING_STATUS_ACTIVE,
            BUILDING_STATUS_SUSPENDED, BUILDING_STATUS_CLOSED);

    public static final String ROOM_STATUS_AVAILABLE = "AVAILABLE";
    public static final String ROOM_STATUS_FULL = "FULL";
    public static final String ROOM_STATUS_MAINTENANCE = "MAINTENANCE";
    public static final String ROOM_STATUS_SUSPENDED = "SUSPENDED";
    public static final String ROOM_STATUS_CLOSED = "CLOSED";
    public static final List<String> ROOM_STATUSES = List.of(
            ROOM_STATUS_AVAILABLE, ROOM_STATUS_FULL, ROOM_STATUS_MAINTENANCE,
            ROOM_STATUS_SUSPENDED, ROOM_STATUS_CLOSED);

    public static final String BED_STATUS_AVAILABLE = "AVAILABLE";
    public static final String BED_STATUS_OCCUPIED = "OCCUPIED";
    public static final String BED_STATUS_RESERVED = "RESERVED";
    public static final String BED_STATUS_MAINTENANCE = "MAINTENANCE";
    public static final String BED_STATUS_SUSPENDED = "SUSPENDED";
    public static final List<String> BED_STATUSES = List.of(
            BED_STATUS_AVAILABLE, BED_STATUS_OCCUPIED, BED_STATUS_RESERVED,
            BED_STATUS_MAINTENANCE, BED_STATUS_SUSPENDED);

    public static final String FACILITY_STATUS_NORMAL = "NORMAL";
    public static final String FACILITY_STATUS_FAULTY = "FAULTY";
    public static final String FACILITY_STATUS_MAINTENANCE = "MAINTENANCE";
    public static final String FACILITY_STATUS_RETIRED = "RETIRED";
    public static final List<String> FACILITY_STATUSES = List.of(
            FACILITY_STATUS_NORMAL, FACILITY_STATUS_FAULTY,
            FACILITY_STATUS_MAINTENANCE, FACILITY_STATUS_RETIRED);

    // ------------------------------------------------------------ 楼栋类型
    public static final String BUILDING_TYPE_EMPLOYEE = "EMPLOYEE";
    public static final String BUILDING_TYPE_STAFF = "STAFF";
    public static final String BUILDING_TYPE_VISITOR = "VISITOR";
    public static final String BUILDING_TYPE_MIXED = "MIXED";
    public static final String BUILDING_TYPE_OTHER = "OTHER";
    public static final List<String> BUILDING_TYPES = List.of(
            BUILDING_TYPE_EMPLOYEE, BUILDING_TYPE_STAFF, BUILDING_TYPE_VISITOR,
            BUILDING_TYPE_MIXED, BUILDING_TYPE_OTHER);

    // ------------------------------------------------------------ 设施类型
    public static final String FACILITY_TYPE_FURNITURE = "FURNITURE";
    public static final String FACILITY_TYPE_APPLIANCE = "APPLIANCE";
    public static final String FACILITY_TYPE_SAFETY = "SAFETY";
    public static final String FACILITY_TYPE_NETWORK = "NETWORK";
    public static final String FACILITY_TYPE_OTHER = "OTHER";
    public static final List<String> FACILITY_TYPES = List.of(
            FACILITY_TYPE_FURNITURE, FACILITY_TYPE_APPLIANCE, FACILITY_TYPE_SAFETY,
            FACILITY_TYPE_NETWORK, FACILITY_TYPE_OTHER);

    // ------------------------------------------------------------ 状态流转矩阵
    private static final Map<String, Set<String>> ACTIVE_INACTIVE_TRANSITIONS = Map.of(
            STATUS_ACTIVE, Set.of(STATUS_INACTIVE),
            STATUS_INACTIVE, Set.of(STATUS_ACTIVE));

    private static final Map<String, Set<String>> BUILDING_STATUS_TRANSITIONS = Map.of(
            BUILDING_STATUS_DRAFT, Set.of(BUILDING_STATUS_ACTIVE, BUILDING_STATUS_CLOSED),
            BUILDING_STATUS_ACTIVE, Set.of(BUILDING_STATUS_SUSPENDED, BUILDING_STATUS_CLOSED),
            BUILDING_STATUS_SUSPENDED, Set.of(BUILDING_STATUS_ACTIVE, BUILDING_STATUS_CLOSED),
            BUILDING_STATUS_CLOSED, Set.of());

    private static final Map<String, Set<String>> ROOM_STATUS_TRANSITIONS = Map.of(
            ROOM_STATUS_AVAILABLE, Set.of(ROOM_STATUS_MAINTENANCE, ROOM_STATUS_SUSPENDED, ROOM_STATUS_CLOSED),
            ROOM_STATUS_MAINTENANCE, Set.of(ROOM_STATUS_AVAILABLE, ROOM_STATUS_SUSPENDED, ROOM_STATUS_CLOSED),
            ROOM_STATUS_SUSPENDED, Set.of(ROOM_STATUS_AVAILABLE, ROOM_STATUS_MAINTENANCE, ROOM_STATUS_CLOSED),
            ROOM_STATUS_CLOSED, Set.of());

    private static final Map<String, Set<String>> BED_STATUS_TRANSITIONS = Map.of(
            BED_STATUS_AVAILABLE, Set.of(BED_STATUS_MAINTENANCE, BED_STATUS_SUSPENDED),
            BED_STATUS_MAINTENANCE, Set.of(BED_STATUS_AVAILABLE, BED_STATUS_SUSPENDED),
            BED_STATUS_SUSPENDED, Set.of(BED_STATUS_AVAILABLE, BED_STATUS_MAINTENANCE),
            BED_STATUS_OCCUPIED, Set.of(),
            BED_STATUS_RESERVED, Set.of());

    private static final Map<String, Set<String>> FACILITY_STATUS_TRANSITIONS = Map.of(
            FACILITY_STATUS_NORMAL, Set.of(FACILITY_STATUS_FAULTY, FACILITY_STATUS_MAINTENANCE,
                    FACILITY_STATUS_RETIRED),
            FACILITY_STATUS_FAULTY, Set.of(FACILITY_STATUS_NORMAL, FACILITY_STATUS_MAINTENANCE,
                    FACILITY_STATUS_RETIRED),
            FACILITY_STATUS_MAINTENANCE, Set.of(FACILITY_STATUS_NORMAL, FACILITY_STATUS_FAULTY,
                    FACILITY_STATUS_RETIRED),
            FACILITY_STATUS_RETIRED, Set.of());

    public static boolean canTransitActiveInactive(String from, String to) {
        return allowed(ACTIVE_INACTIVE_TRANSITIONS, from, to);
    }

    public static boolean canTransitBuildingStatus(String from, String to) {
        return allowed(BUILDING_STATUS_TRANSITIONS, from, to);
    }

    public static boolean canTransitRoomStatus(String from, String to) {
        return allowed(ROOM_STATUS_TRANSITIONS, from, to);
    }

    public static boolean canTransitBedStatus(String from, String to) {
        return allowed(BED_STATUS_TRANSITIONS, from, to);
    }

    public static boolean canTransitFacilityStatus(String from, String to) {
        return allowed(FACILITY_STATUS_TRANSITIONS, from, to);
    }

    private static boolean allowed(Map<String, Set<String>> matrix, String from, String to) {
        if (from == null || to == null) {
            return false;
        }
        Set<String> targets = matrix.get(from);
        return targets != null && targets.contains(to);
    }

    // ------------------------------------------------------------ 长度与边界
    public static final int CODE_MAX_LEN = 64;
    public static final int NAME_MAX_LEN = 128;
    public static final int TYPE_DESC_MAX_LEN = 500;
    public static final int EMPLOYEE_TYPE_MAX_LEN = 32;
    public static final int ADDRESS_MAX_LEN = 500;
    public static final int CONTACT_MAX_LEN = 64;
    public static final int FLOOR_CODE_MAX_LEN = 32;
    public static final int FLOOR_NAME_MAX_LEN = 64;
    public static final int BUILDING_REMARK_MAX_LEN = 1000;
    public static final int FLOOR_REMARK_MAX_LEN = 500;
    public static final int ROOM_REMARK_MAX_LEN = 1000;
    public static final int BED_REMARK_MAX_LEN = 500;
    public static final int FACILITY_REMARK_MAX_LEN = 1000;
    public static final int CHANGE_REASON_MAX_LEN = 1000;
    public static final int STATUS_LOG_REASON_MAX_LEN = 500;
    public static final int SNAPSHOT_MAX_LEN = 60000;
    public static final int MIN_CAPACITY = 1;
    public static final long DEFAULT_PAGE_SIZE = 10L;
    public static final long MAX_PAGE_SIZE = 200L;

    // ------------------------------------------------------------ 默认原因
    public static final String DEFAULT_CREATE_REASON = "创建宿舍基础档案";
    public static final String DEFAULT_UPDATE_REASON = "修改宿舍基础档案";
    public static final String DEFAULT_STATUS_REASON = "状态变更";
}
