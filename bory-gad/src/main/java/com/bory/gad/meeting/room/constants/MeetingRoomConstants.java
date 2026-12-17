package com.bory.gad.meeting.room.constants;

import java.util.List;
import java.util.Map;
import java.util.Set;

/** GAD-04 批次5A 会议室档案与配置常量。 */
public final class MeetingRoomConstants {

    private MeetingRoomConstants() {
    }

    // ------------------------------------------------------------ 业务类型 / 幂等键
    public static final String BIZ_ROOM = "GAD_MEETING_ROOM";
    public static final String ROOM_NUMBER_BUSINESS_TYPE = "GAD_MEETING_ROOM";
    public static final String BIZ_CATEGORY = "GAD_MEETING_ROOM_CATEGORY";
    public static final String BIZ_CATEGORY_REL = "GAD_MEETING_ROOM_CATEGORY_REL";
    public static final String BIZ_LAYOUT = "GAD_MEETING_ROOM_LAYOUT";
    public static final String BIZ_RESOURCE = "GAD_MEETING_ROOM_RESOURCE";
    public static final String BIZ_OPENING = "GAD_MEETING_ROOM_OPENING";
    public static final String BIZ_CALENDAR = "GAD_MEETING_ROOM_CALENDAR";

    // ------------------------------------------------------------ 动作码
    public static final String ACTION_CREATE = "CREATE";
    public static final String ACTION_UPDATE = "UPDATE";
    public static final String ACTION_STATUS = "STATUS_CHANGE";
    public static final String ACTION_BIND = "BIND";
    public static final String ACTION_UNBIND = "UNBIND";
    public static final String ACTION_DELETE = "DELETE";

    // ------------------------------------------------------------ 枚举集合
    public static final List<String> ROOM_TYPES = List.of(
            "STANDARD", "TRAINING", "BOARDROOM", "VIDEO", "MULTIFUNCTION", "OTHER");
    public static final List<String> LAYOUT_TYPES = List.of(
            "THEATER", "CLASSROOM", "U_SHAPE", "BOARDROOM", "ROUND", "OTHER");
    public static final List<String> OPEN_STATUSES = List.of("OPEN", "CLOSED");
    public static final List<String> ROOM_STATUSES = List.of(
            "AVAILABLE", "MAINTENANCE", "SUSPENDED", "CLOSED");
    public static final List<String> RESOURCE_ROLES = List.of(
            "PROJECTOR", "DISPLAY", "VIDEO", "AUDIO", "MICROPHONE", "COMPUTER", "OTHER");
    public static final List<String> CALENDAR_TYPES = List.of("OPEN", "CLOSED");
    public static final List<String> CONFIG_STATUSES = List.of("ACTIVE", "DISABLED");
    public static final List<String> SCOPE_TYPES = List.of("GROUP", "COMPANY");

    public static final String SCOPE_GROUP = "GROUP";
    public static final String SCOPE_COMPANY = "COMPANY";

    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_DISABLED = "DISABLED";
    public static final String OPEN_STATUS_OPEN = "OPEN";
    public static final String OPEN_STATUS_CLOSED = "CLOSED";
    public static final String ROOM_STATUS_AVAILABLE = "AVAILABLE";
    public static final String ROOM_STATUS_MAINTENANCE = "MAINTENANCE";
    public static final String ROOM_STATUS_SUSPENDED = "SUSPENDED";
    public static final String ROOM_STATUS_CLOSED = "CLOSED";
    public static final String CALENDAR_TYPE_OPEN = "OPEN";
    public static final String CALENDAR_TYPE_CLOSED = "CLOSED";

    public static final String SOURCE_CREATE = "CREATE";
    public static final String SOURCE_ROOM_STATUS = "ROOM_STATUS";
    public static final String SOURCE_OPEN_STATUS = "OPEN_STATUS";

    public static final String DEFAULT_CREATE_REASON = "创建会议室";

    /** 会议室业务状态流转矩阵：CLOSED 为终态，其余状态可互相流转。 */
    private static final Map<String, Set<String>> ROOM_STATUS_TRANSITIONS = Map.of(
            ROOM_STATUS_AVAILABLE, Set.of(ROOM_STATUS_MAINTENANCE, ROOM_STATUS_SUSPENDED, ROOM_STATUS_CLOSED),
            ROOM_STATUS_MAINTENANCE, Set.of(ROOM_STATUS_AVAILABLE, ROOM_STATUS_SUSPENDED, ROOM_STATUS_CLOSED),
            ROOM_STATUS_SUSPENDED, Set.of(ROOM_STATUS_AVAILABLE, ROOM_STATUS_MAINTENANCE, ROOM_STATUS_CLOSED),
            ROOM_STATUS_CLOSED, Set.of());

    public static boolean canTransitRoomStatus(String from, String to) {
        if (from == null || to == null) {
            return false;
        }
        Set<String> allowed = ROOM_STATUS_TRANSITIONS.get(from);
        return allowed != null && allowed.contains(to);
    }

    // ------------------------------------------------------------ 长度与边界
    public static final int CODE_MAX_LEN = 64;
    public static final int NAME_MAX_LEN = 128;
    public static final int BUILDING_MAX_LEN = 128;
    public static final int FLOOR_MAX_LEN = 64;
    public static final int ROOM_DESC_MAX_LEN = 1000;
    public static final int CATEGORY_DESC_MAX_LEN = 500;
    public static final int LAYOUT_NAME_MAX_LEN = 128;
    public static final int REMARK_MAX_LEN = 500;
    public static final int CALENDAR_REASON_MAX_LEN = 500;
    public static final int CHANGE_REASON_MAX_LEN = 1000;
    public static final int SOURCE_TYPE_MAX_LEN = 32;
    public static final int STATUS_LOG_REASON_MAX_LEN = 500;
    public static final int MAX_CATEGORY_LEVEL = 5;
    public static final int MIN_CAPACITY = 1;
    public static final int WEEKDAY_MIN = 1;
    public static final int WEEKDAY_MAX = 7;
    public static final int DEFAULT_CAPACITY = 1;
}
