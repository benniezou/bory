package com.bory.gad.canteen.base.constants;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * GAD-07 批次7A 员工餐厅基础档案、就餐资格与业务历史常量。
 *
 * <p>状态矩阵：
 * <ul>
 *   <li>餐厅：DRAFT→ACTIVE/CLOSED，ACTIVE↔SUSPENDED，ACTIVE/SUSPENDED→CLOSED，CLOSED 终态；</li>
 *   <li>区域/餐次/菜品分类/菜品：ACTIVE↔INACTIVE；</li>
 *   <li>菜单：DRAFT→PUBLISHED/CANCELLED，PUBLISHED→EXPIRED/CANCELLED，EXPIRED/CANCELLED 终态；</li>
 *   <li>菜单明细：PLANNED→AVAILABLE/CANCELLED，AVAILABLE→SOLD_OUT/CANCELLED，SOLD_OUT/CANCELLED 终态；</li>
 *   <li>供餐计划：PLANNED→READY→SERVING→COMPLETED，PLANNED/READY/SERVING→CANCELLED，COMPLETED/CANCELLED 终态；</li>
 *   <li>资格规则：DRAFT→ACTIVE/INACTIVE，ACTIVE↔INACTIVE；</li>
 *   <li>员工就餐资格：PENDING→REVOKED（ACTIVE 仅由确认动作触发），ACTIVE↔SUSPENDED，ACTIVE/SUSPENDED→EXPIRED/REVOKED，EXPIRED/REVOKED 终态。</li>
 * </ul>
 */
public final class CanteenBaseConstants {

    private CanteenBaseConstants() {
    }

    // ------------------------------------------------------------ 业务类型（gad_status_log.business_type）
    public static final String BIZ_CANTEEN = "GAD_CANTEEN";
    public static final String BIZ_AREA = "GAD_CANTEEN_AREA";
    public static final String BIZ_MEAL_PERIOD = "GAD_CANTEEN_MEAL_PERIOD";
    public static final String BIZ_DISH_CATEGORY = "GAD_CANTEEN_DISH_CATEGORY";
    public static final String BIZ_DISH = "GAD_CANTEEN_DISH";
    public static final String BIZ_MENU = "GAD_CANTEEN_MENU";
    public static final String BIZ_MENU_LINE = "GAD_CANTEEN_MENU_LINE";
    public static final String BIZ_SERVICE_PLAN = "GAD_CANTEEN_SERVICE_PLAN";
    public static final String BIZ_ELIGIBILITY_RULE = "GAD_CANTEEN_ELIGIBILITY_RULE";
    public static final String BIZ_EMPLOYEE_ELIGIBILITY = "GAD_CANTEEN_EMPLOYEE_ELIGIBILITY";
    public static final String BIZ_BUSINESS_HISTORY = "GAD_CANTEEN_BUSINESS_HISTORY";

    // ------------------------------------------------------------ 动作码
    public static final String ACTION_CREATE = "CREATE";
    public static final String ACTION_UPDATE = "UPDATE";
    public static final String ACTION_STATUS = "STATUS_CHANGE";
    public static final String ACTION_PUBLISH = "PUBLISH";
    public static final String ACTION_EXPIRE = "EXPIRE";
    public static final String ACTION_CANCEL = "CANCEL";
    public static final String ACTION_CONFIRM = "CONFIRM";
    public static final String ACTION_READY = "READY";
    public static final String ACTION_SERVE = "SERVE";
    public static final String ACTION_COMPLETE = "COMPLETE";

    // ------------------------------------------------------------ 业务历史枚举（gad_canteen_business_history）
    public static final String HISTORY_CANTEEN = "CANTEEN";
    public static final String HISTORY_MENU = "MENU";
    public static final String HISTORY_SERVICE_PLAN = "SERVICE_PLAN";
    public static final String HISTORY_ELIGIBILITY = "ELIGIBILITY";
    public static final String HISTORY_MEAL_RECORD = "MEAL_RECORD";
    public static final String HISTORY_EXPENSE = "EXPENSE";
    public static final List<String> HISTORY_BUSINESS_TYPES = List.of(
            HISTORY_CANTEEN, HISTORY_MENU, HISTORY_SERVICE_PLAN, HISTORY_ELIGIBILITY,
            HISTORY_MEAL_RECORD, HISTORY_EXPENSE);

    public static final String HISTORY_CHANGE_CREATE = "CREATE";
    public static final String HISTORY_CHANGE_UPDATE = "UPDATE";
    public static final String HISTORY_CHANGE_CONFIRM = "CONFIRM";
    public static final String HISTORY_CHANGE_PUBLISH = "PUBLISH";
    public static final String HISTORY_CHANGE_CANCEL = "CANCEL";
    public static final String HISTORY_CHANGE_REVERSE = "REVERSE";
    public static final String HISTORY_CHANGE_STATUS = "STATUS_CHANGE";
    public static final List<String> HISTORY_CHANGE_TYPES = List.of(
            HISTORY_CHANGE_CREATE, HISTORY_CHANGE_UPDATE, HISTORY_CHANGE_CONFIRM,
            HISTORY_CHANGE_PUBLISH, HISTORY_CHANGE_CANCEL, HISTORY_CHANGE_REVERSE,
            HISTORY_CHANGE_STATUS);

    // ------------------------------------------------------------ 通用状态
    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_INACTIVE = "INACTIVE";
    public static final List<String> ACTIVE_INACTIVE_STATUSES = List.of(STATUS_ACTIVE, STATUS_INACTIVE);

    // ------------------------------------------------------------ 餐厅
    public static final String CANTEEN_STATUS_DRAFT = "DRAFT";
    public static final String CANTEEN_STATUS_ACTIVE = "ACTIVE";
    public static final String CANTEEN_STATUS_SUSPENDED = "SUSPENDED";
    public static final String CANTEEN_STATUS_CLOSED = "CLOSED";
    public static final List<String> CANTEEN_STATUSES = List.of(
            CANTEEN_STATUS_DRAFT, CANTEEN_STATUS_ACTIVE,
            CANTEEN_STATUS_SUSPENDED, CANTEEN_STATUS_CLOSED);

    public static final String SERVICE_MODE_DINE_IN = "DINE_IN";
    public static final String SERVICE_MODE_TAKEAWAY = "TAKEAWAY";
    public static final String SERVICE_MODE_BOTH = "BOTH";
    public static final List<String> SERVICE_MODES = List.of(
            SERVICE_MODE_DINE_IN, SERVICE_MODE_TAKEAWAY, SERVICE_MODE_BOTH);

    // ------------------------------------------------------------ 区域
    public static final String AREA_TYPE_DINING = "DINING";
    public static final String AREA_TYPE_TAKEAWAY = "TAKEAWAY";
    public static final String AREA_TYPE_PRIVATE = "PRIVATE";
    public static final String AREA_TYPE_OTHER = "OTHER";
    public static final List<String> AREA_TYPES = List.of(
            AREA_TYPE_DINING, AREA_TYPE_TAKEAWAY, AREA_TYPE_PRIVATE, AREA_TYPE_OTHER);

    // ------------------------------------------------------------ 餐次
    public static final String MEAL_TYPE_BREAKFAST = "BREAKFAST";
    public static final String MEAL_TYPE_LUNCH = "LUNCH";
    public static final String MEAL_TYPE_DINNER = "DINNER";
    public static final String MEAL_TYPE_NIGHT = "NIGHT";
    public static final String MEAL_TYPE_OTHER = "OTHER";
    public static final List<String> MEAL_TYPES = List.of(
            MEAL_TYPE_BREAKFAST, MEAL_TYPE_LUNCH, MEAL_TYPE_DINNER, MEAL_TYPE_NIGHT, MEAL_TYPE_OTHER);

    // ------------------------------------------------------------ 菜品
    public static final String DISH_TYPE_NORMAL = "NORMAL";
    public static final String DISH_TYPE_VEGETARIAN = "VEGETARIAN";
    public static final String DISH_TYPE_HALAL = "HALAL";
    public static final String DISH_TYPE_DIET = "DIET";
    public static final String DISH_TYPE_OTHER = "OTHER";
    public static final List<String> DISH_TYPES = List.of(
            DISH_TYPE_NORMAL, DISH_TYPE_VEGETARIAN, DISH_TYPE_HALAL, DISH_TYPE_DIET, DISH_TYPE_OTHER);

    // ------------------------------------------------------------ 菜单
    public static final String MENU_TYPE_DAILY = "DAILY";
    public static final String MENU_TYPE_WEEKLY = "WEEKLY";
    public static final String MENU_TYPE_SPECIAL = "SPECIAL";
    public static final String MENU_TYPE_FESTIVAL = "FESTIVAL";
    public static final List<String> MENU_TYPES = List.of(
            MENU_TYPE_DAILY, MENU_TYPE_WEEKLY, MENU_TYPE_SPECIAL, MENU_TYPE_FESTIVAL);

    public static final String MENU_STATUS_DRAFT = "DRAFT";
    public static final String MENU_STATUS_PUBLISHED = "PUBLISHED";
    public static final String MENU_STATUS_EXPIRED = "EXPIRED";
    public static final String MENU_STATUS_CANCELLED = "CANCELLED";
    public static final List<String> MENU_STATUSES = List.of(
            MENU_STATUS_DRAFT, MENU_STATUS_PUBLISHED, MENU_STATUS_EXPIRED, MENU_STATUS_CANCELLED);

    // ------------------------------------------------------------ 菜单明细
    public static final String LINE_STATUS_PLANNED = "PLANNED";
    public static final String LINE_STATUS_AVAILABLE = "AVAILABLE";
    public static final String LINE_STATUS_SOLD_OUT = "SOLD_OUT";
    public static final String LINE_STATUS_CANCELLED = "CANCELLED";
    public static final List<String> LINE_STATUSES = List.of(
            LINE_STATUS_PLANNED, LINE_STATUS_AVAILABLE, LINE_STATUS_SOLD_OUT, LINE_STATUS_CANCELLED);

    // ------------------------------------------------------------ 供餐计划
    public static final String PLAN_STATUS_PLANNED = "PLANNED";
    public static final String PLAN_STATUS_READY = "READY";
    public static final String PLAN_STATUS_SERVING = "SERVING";
    public static final String PLAN_STATUS_COMPLETED = "COMPLETED";
    public static final String PLAN_STATUS_CANCELLED = "CANCELLED";
    public static final List<String> PLAN_STATUSES = List.of(
            PLAN_STATUS_PLANNED, PLAN_STATUS_READY, PLAN_STATUS_SERVING,
            PLAN_STATUS_COMPLETED, PLAN_STATUS_CANCELLED);

    // ------------------------------------------------------------ 资格规则
    public static final String RULE_STATUS_DRAFT = "DRAFT";
    public static final String RULE_STATUS_ACTIVE = "ACTIVE";
    public static final String RULE_STATUS_INACTIVE = "INACTIVE";
    public static final List<String> RULE_STATUSES = List.of(
            RULE_STATUS_DRAFT, RULE_STATUS_ACTIVE, RULE_STATUS_INACTIVE);

    // ------------------------------------------------------------ 员工就餐资格
    public static final String ELIGIBILITY_STATUS_PENDING = "PENDING";
    public static final String ELIGIBILITY_STATUS_ACTIVE = "ACTIVE";
    public static final String ELIGIBILITY_STATUS_SUSPENDED = "SUSPENDED";
    public static final String ELIGIBILITY_STATUS_EXPIRED = "EXPIRED";
    public static final String ELIGIBILITY_STATUS_REVOKED = "REVOKED";
    public static final List<String> ELIGIBILITY_STATUSES = List.of(
            ELIGIBILITY_STATUS_PENDING, ELIGIBILITY_STATUS_ACTIVE,
            ELIGIBILITY_STATUS_SUSPENDED, ELIGIBILITY_STATUS_EXPIRED,
            ELIGIBILITY_STATUS_REVOKED);

    public static final String SOURCE_MANUAL = "MANUAL";
    public static final String SOURCE_HR_EVENT = "HR_EVENT";
    public static final String SOURCE_IMPORT = "IMPORT";
    public static final List<String> SOURCE_TYPES = List.of(
            SOURCE_MANUAL, SOURCE_HR_EVENT, SOURCE_IMPORT);

    // ------------------------------------------------------------ 状态流转矩阵
    private static final Map<String, Set<String>> ACTIVE_INACTIVE_TRANSITIONS = Map.of(
            STATUS_ACTIVE, Set.of(STATUS_INACTIVE),
            STATUS_INACTIVE, Set.of(STATUS_ACTIVE));

    private static final Map<String, Set<String>> CANTEEN_STATUS_TRANSITIONS = Map.of(
            CANTEEN_STATUS_DRAFT, Set.of(CANTEEN_STATUS_ACTIVE, CANTEEN_STATUS_CLOSED),
            CANTEEN_STATUS_ACTIVE, Set.of(CANTEEN_STATUS_SUSPENDED, CANTEEN_STATUS_CLOSED),
            CANTEEN_STATUS_SUSPENDED, Set.of(CANTEEN_STATUS_ACTIVE, CANTEEN_STATUS_CLOSED),
            CANTEEN_STATUS_CLOSED, Set.of());

    private static final Map<String, Set<String>> MENU_STATUS_TRANSITIONS = Map.of(
            MENU_STATUS_DRAFT, Set.of(MENU_STATUS_PUBLISHED, MENU_STATUS_CANCELLED),
            MENU_STATUS_PUBLISHED, Set.of(MENU_STATUS_EXPIRED, MENU_STATUS_CANCELLED),
            MENU_STATUS_EXPIRED, Set.of(),
            MENU_STATUS_CANCELLED, Set.of());

    private static final Map<String, Set<String>> LINE_STATUS_TRANSITIONS = Map.of(
            LINE_STATUS_PLANNED, Set.of(LINE_STATUS_AVAILABLE, LINE_STATUS_CANCELLED),
            LINE_STATUS_AVAILABLE, Set.of(LINE_STATUS_SOLD_OUT, LINE_STATUS_CANCELLED),
            LINE_STATUS_SOLD_OUT, Set.of(),
            LINE_STATUS_CANCELLED, Set.of());

    private static final Map<String, Set<String>> PLAN_STATUS_TRANSITIONS = Map.of(
            PLAN_STATUS_PLANNED, Set.of(PLAN_STATUS_READY, PLAN_STATUS_CANCELLED),
            PLAN_STATUS_READY, Set.of(PLAN_STATUS_SERVING, PLAN_STATUS_CANCELLED),
            PLAN_STATUS_SERVING, Set.of(PLAN_STATUS_COMPLETED, PLAN_STATUS_CANCELLED),
            PLAN_STATUS_COMPLETED, Set.of(),
            PLAN_STATUS_CANCELLED, Set.of());

    private static final Map<String, Set<String>> RULE_STATUS_TRANSITIONS = Map.of(
            RULE_STATUS_DRAFT, Set.of(RULE_STATUS_ACTIVE, RULE_STATUS_INACTIVE),
            RULE_STATUS_ACTIVE, Set.of(RULE_STATUS_INACTIVE),
            RULE_STATUS_INACTIVE, Set.of(RULE_STATUS_ACTIVE));

    private static final Map<String, Set<String>> ELIGIBILITY_STATUS_TRANSITIONS = Map.of(
            ELIGIBILITY_STATUS_PENDING, Set.of(ELIGIBILITY_STATUS_REVOKED),
            ELIGIBILITY_STATUS_ACTIVE, Set.of(ELIGIBILITY_STATUS_SUSPENDED,
                    ELIGIBILITY_STATUS_EXPIRED, ELIGIBILITY_STATUS_REVOKED),
            ELIGIBILITY_STATUS_SUSPENDED, Set.of(ELIGIBILITY_STATUS_ACTIVE,
                    ELIGIBILITY_STATUS_EXPIRED, ELIGIBILITY_STATUS_REVOKED),
            ELIGIBILITY_STATUS_EXPIRED, Set.of(),
            ELIGIBILITY_STATUS_REVOKED, Set.of());

    public static boolean canTransitActiveInactive(String from, String to) {
        return allowed(ACTIVE_INACTIVE_TRANSITIONS, from, to);
    }

    public static boolean canTransitCanteenStatus(String from, String to) {
        return allowed(CANTEEN_STATUS_TRANSITIONS, from, to);
    }

    public static boolean canTransitMenuStatus(String from, String to) {
        return allowed(MENU_STATUS_TRANSITIONS, from, to);
    }

    public static boolean canTransitLineStatus(String from, String to) {
        return allowed(LINE_STATUS_TRANSITIONS, from, to);
    }

    public static boolean canTransitPlanStatus(String from, String to) {
        return allowed(PLAN_STATUS_TRANSITIONS, from, to);
    }

    public static boolean canTransitRuleStatus(String from, String to) {
        return allowed(RULE_STATUS_TRANSITIONS, from, to);
    }

    public static boolean canTransitEligibilityStatus(String from, String to) {
        return allowed(ELIGIBILITY_STATUS_TRANSITIONS, from, to);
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
    public static final int MEAL_CODE_MAX_LEN = 32;
    public static final int MEAL_NAME_MAX_LEN = 64;
    public static final int ADDRESS_MAX_LEN = 500;
    public static final int CONTACT_PERSON_MAX_LEN = 128;
    public static final int CONTACT_MOBILE_MAX_LEN = 64;
    public static final int REMARK_LONG_MAX_LEN = 1000;
    public static final int REMARK_SHORT_MAX_LEN = 500;
    public static final int SPECIFICATION_MAX_LEN = 255;
    public static final int UNIT_CODE_MAX_LEN = 32;
    public static final int CURRENCY_CODE_MAX_LEN = 8;
    public static final int ALLERGEN_MAX_LEN = 1000;
    public static final int EMPLOYEE_TYPE_MAX_LEN = 32;
    public static final int EMPLOYEE_NAME_MAX_LEN = 128;
    public static final int DEPARTMENT_NAME_MAX_LEN = 128;
    public static final int SOURCE_REFERENCE_MAX_LEN = 128;
    public static final int CATEGORY_PATH_MAX_LEN = 1000;
    public static final int CATEGORY_DEPTH_MAX = 64;
    public static final int REASON_MAX_LEN = 1000;
    public static final int STATUS_LOG_REASON_MAX_LEN = 500;
    public static final int SNAPSHOT_MAX_LEN = 60000;
    public static final long DEFAULT_PAGE_SIZE = 10L;
    public static final long MAX_PAGE_SIZE = 200L;

    // ------------------------------------------------------------ 默认原因
    public static final String DEFAULT_CREATE_REASON = "创建员工餐厅基础档案";
    public static final String DEFAULT_UPDATE_REASON = "修改员工餐厅基础档案";
    public static final String DEFAULT_STATUS_REASON = "状态变更";
    public static final String DEFAULT_MENU_PUBLISH_REASON = "发布菜单";
    public static final String DEFAULT_MENU_EXPIRE_REASON = "菜单到期失效";
    public static final String DEFAULT_PLAN_READY_REASON = "确认供餐计划";
    public static final String DEFAULT_PLAN_SERVE_REASON = "开始供餐";
    public static final String DEFAULT_PLAN_COMPLETE_REASON = "完成供餐";
    public static final String DEFAULT_ELIGIBILITY_CONFIRM_REASON = "确认员工就餐资格";
}
