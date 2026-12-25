package com.bory.eam.inspection.constants;

import java.util.List;
import java.util.Set;

/** 统一巡检/点检/EAM保养引擎冻结常量（与 20261220 DDL 字典口径一致）。 */
public final class InspConstants {

    public static final String DOMAIN_ADM = "ADM";
    public static final String DOMAIN_EAM = "EAM";
    public static final Set<String> DOMAINS = Set.of(DOMAIN_ADM, DOMAIN_EAM);

    public static final String OBJECT_LOCATION = "LOCATION";
    public static final String OBJECT_EQUIPMENT = "EQUIPMENT";
    public static final Set<String> OBJECT_TYPES = Set.of(OBJECT_LOCATION, OBJECT_EQUIPMENT);

    public static final String USAGE_INSPECTION = "INSPECTION";
    public static final String USAGE_SPECIAL = "SPECIAL";
    public static final String USAGE_MAINTENANCE = "MAINTENANCE";
    public static final Set<String> ITEM_USAGES = Set.of(USAGE_INSPECTION, USAGE_SPECIAL, USAGE_MAINTENANCE);

    public static final String DATA_TYPE_BOOLEAN = "BOOLEAN";
    public static final String DATA_TYPE_NUMBER = "NUMBER";
    public static final String DATA_TYPE_SINGLE_SELECT = "SINGLE_SELECT";
    public static final String DATA_TYPE_MULTI_SELECT = "MULTI_SELECT";
    public static final String DATA_TYPE_TEXT = "TEXT";
    public static final String DATA_TYPE_DATE = "DATE";
    public static final String DATA_TYPE_DATETIME = "DATETIME";
    public static final String DATA_TYPE_FILE = "FILE";
    public static final Set<String> DATA_TYPES = Set.of(DATA_TYPE_BOOLEAN, DATA_TYPE_NUMBER, DATA_TYPE_SINGLE_SELECT,
            DATA_TYPE_MULTI_SELECT, DATA_TYPE_TEXT, DATA_TYPE_DATE, DATA_TYPE_DATETIME, DATA_TYPE_FILE);

    public static final String SOURCE_MANUAL = "MANUAL";
    public static final String SOURCE_API = "API";
    public static final String SOURCE_SYSTEM = "SYSTEM";
    public static final Set<String> DATA_SOURCES = Set.of(SOURCE_MANUAL, SOURCE_API, SOURCE_SYSTEM);

    public static final String COLLECTION_READ_ONLY = "READ_ONLY";
    public static final String COLLECTION_EDITABLE = "EDITABLE";
    public static final Set<String> COLLECTION_STRATEGIES = Set.of(COLLECTION_READ_ONLY, COLLECTION_EDITABLE);

    public static final String LEVEL_LOW = "LOW";
    public static final String LEVEL_MEDIUM = "MEDIUM";
    public static final String LEVEL_HIGH = "HIGH";
    public static final Set<String> LEVELS = Set.of(LEVEL_LOW, LEVEL_MEDIUM, LEVEL_HIGH);

    public static final String RULE_OPTION = "OPTION";
    public static final String RULE_NUMBER = "NUMBER";
    public static final String RULE_EXPRESSION = "EXPRESSION";
    public static final Set<String> RULE_TYPES = Set.of(RULE_OPTION, RULE_NUMBER, RULE_EXPRESSION);

    public static final String CONFIG_TEMPLATE = "TEMPLATE";
    public static final String CONFIG_OBJECT = "OBJECT";
    public static final String CONFIG_CUSTOM = "CUSTOM";
    public static final Set<String> CONFIG_SOURCES = Set.of(CONFIG_TEMPLATE, CONFIG_OBJECT, CONFIG_CUSTOM);

    public static final String ACTION_ADD = "ADD";
    public static final String ACTION_OVERRIDE = "OVERRIDE";
    public static final String ACTION_REMOVE = "REMOVE";
    public static final Set<String> CONFIG_ACTIONS = Set.of(ACTION_ADD, ACTION_OVERRIDE, ACTION_REMOVE);

    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_INACTIVE = "INACTIVE";

    public static final String TEMPLATE_DRAFT = "DRAFT";
    public static final String TEMPLATE_ACTIVE = "ACTIVE";

    public static final String FORM_STYLE_STANDARD = "STANDARD";
    public static final String FORM_STYLE_CHECKLIST = "CHECKLIST";
    public static final Set<String> FORM_STYLES = Set.of(FORM_STYLE_STANDARD, FORM_STYLE_CHECKLIST);

    public static final String OVERDUE_KEEP_OPEN = "KEEP_OPEN";
    public static final String OVERDUE_CANCEL_ON_OVERDUE = "CANCEL_ON_OVERDUE";
    /** V1.0 首期仅允许 KEEP_OPEN；CANCEL_ON_OVERDUE 仅保留用于历史任务处理与兼容判断。 */
    public static final Set<String> OVERDUE_POLICIES = Set.of(OVERDUE_KEEP_OPEN);

    public static final String INTERVAL_DAY = "DAY";
    public static final String INTERVAL_HOUR = "HOUR";
    public static final Set<String> INTERVAL_UNITS = Set.of(INTERVAL_DAY, INTERVAL_HOUR);

    public static final int GRACE_MIN_MINUTES = 1;
    public static final int GRACE_DEFAULT_MINUTES = 120;
    public static final int GRACE_MAX_MINUTES = 10080;

    public static final String PLAN_DRAFT = "DRAFT";
    public static final String PLAN_ACTIVE = "ACTIVE";
    public static final String PLAN_SUSPENDED = "SUSPENDED";
    public static final String PLAN_CLOSED = "CLOSED";
    public static final Set<String> PLAN_STATUSES = Set.of(PLAN_DRAFT, PLAN_ACTIVE, PLAN_SUSPENDED, PLAN_CLOSED);

    public static final String SCHEDULE_MODE_CALENDAR = "CALENDAR";
    public static final String SCHEDULE_MODE_MANUAL = "MANUAL";
    public static final Set<String> SCHEDULE_TYPES = Set.of("DAILY", "WEEKLY", "MONTHLY", "INTERVAL", "ONCE");

    public static final String TASK_PENDING = "PENDING";
    public static final String TASK_IN_PROGRESS = "IN_PROGRESS";
    public static final String TASK_PENDING_ACCEPTANCE = "PENDING_ACCEPTANCE";
    public static final String TASK_COMPLETED = "COMPLETED";
    public static final String TASK_CANCELLED = "CANCELLED";
    public static final Set<String> TASK_STATUSES = Set.of(TASK_PENDING, TASK_IN_PROGRESS,
            TASK_PENDING_ACCEPTANCE, TASK_COMPLETED, TASK_CANCELLED);
    public static final List<String> TASK_OPEN_STATUSES = List.of(TASK_PENDING, TASK_IN_PROGRESS);

    public static final String ITEM_PENDING = "PENDING";
    public static final String ITEM_COMPLETED = "COMPLETED";
    public static final String ITEM_FAILED = "FAILED";
    public static final String ITEM_NA = "NOT_APPLICABLE";
    public static final Set<String> ITEM_STATUSES = Set.of(ITEM_PENDING, ITEM_COMPLETED, ITEM_FAILED, ITEM_NA);

    public static final String RESULT_PASS = "PASS";
    public static final String RESULT_FAIL = "FAIL";
    public static final String RESULT_NA = "NOT_APPLICABLE";
    public static final Set<String> RESULT_STATUSES = Set.of(RESULT_PASS, RESULT_FAIL, RESULT_NA);

    public static final String RECORD_PASS = "PASS";
    public static final String RECORD_FAIL = "FAIL";
    public static final String RECORD_CONDITIONAL = "CONDITIONAL";
    public static final Set<String> RECORD_RESULTS = Set.of(RECORD_PASS, RECORD_FAIL, RECORD_CONDITIONAL);

    public static final String RECT_PENDING = "PENDING";
    public static final String RECT_IN_PROGRESS = "IN_PROGRESS";
    public static final String RECT_PENDING_REVIEW = "PENDING_REVIEW";
    public static final String RECT_CLOSED = "CLOSED";
    public static final String RECT_CANCELLED = "CANCELLED";
    public static final Set<String> RECT_STATUSES = Set.of(RECT_PENDING, RECT_IN_PROGRESS,
            RECT_PENDING_REVIEW, RECT_CLOSED, RECT_CANCELLED);

    public static final String REVIEW_PASS = "PASS";
    public static final String REVIEW_FAIL = "FAIL";

    public static final String SOURCE_TYPE_INSPECTION = "INSPECTION";
    public static final String SOURCE_TYPE_MAINTENANCE = "MAINTENANCE";
    public static final Set<String> RECT_SOURCE_TYPES = Set.of(SOURCE_TYPE_INSPECTION, SOURCE_TYPE_MAINTENANCE);

    public static final String GENERATION_SUCCESS = "SUCCESS";
    public static final String GENERATION_SKIPPED = "SKIPPED";
    public static final String GENERATION_FAILED = "FAILED";

    public static final String MAINT_TYPE_ROUTINE = "ROUTINE";
    public static final String MAINT_TYPE_PREVENTIVE = "PREVENTIVE";
    public static final String MAINT_TYPE_OVERHAUL = "OVERHAUL";
    public static final Set<String> MAINT_TYPES = Set.of(MAINT_TYPE_ROUTINE, MAINT_TYPE_PREVENTIVE, MAINT_TYPE_OVERHAUL);

    public static final String TRIGGER_CALENDAR = "CALENDAR";
    public static final String TRIGGER_RUN_HOURS = "RUN_HOURS";
    public static final String TRIGGER_PRODUCTION_QTY = "PRODUCTION_QTY";
    public static final String TRIGGER_COMBINED = "COMBINED";
    public static final String TRIGGER_MANUAL = "MANUAL";
    public static final Set<String> TRIGGER_MODES = Set.of(TRIGGER_CALENDAR, TRIGGER_RUN_HOURS,
            TRIGGER_PRODUCTION_QTY, TRIGGER_COMBINED, TRIGGER_MANUAL);

    public static final String OPERATION_TYPES = "CHECK,CLEAN,LUBRICATE,REPLACE,ADJUST,TEST,OTHER";
    public static final Set<String> OPERATION_TYPE_SET = Set.of(OPERATION_TYPES.split(","));

    public static final String FILE_RESULT = "RESULT";
    public static final String FILE_RECTIFICATION = "RECTIFICATION";
    public static final String FILE_REVIEW = "REVIEW";
    public static final String FILE_BEFORE = "BEFORE";
    public static final String FILE_AFTER = "AFTER";
    public static final String FILE_OTHER = "OTHER";

    public static final String NUMBER_TEMPLATE = "INSP_TEMPLATE_CODE";
    public static final String NUMBER_ITEM = "INSP_ITEM_CODE";
    public static final String NUMBER_PLAN = "INSP_PLAN_CODE";
    public static final String NUMBER_TASK = "INSP_TASK_CODE";
    public static final String NUMBER_RECTIFICATION = "INSP_RECTIFICATION_CODE";
    public static final String NUMBER_MAINT_STANDARD = "EAM_MAINTENANCE_STANDARD_CODE";
    public static final String NUMBER_MAINT_PLAN = "EAM_MAINTENANCE_PLAN_CODE";
    public static final String NUMBER_MAINT_TASK = "EAM_MAINTENANCE_TASK_CODE";

    public static final String DEFAULT_SLOT = "DEFAULT";
    public static final String WAIT_FOR_ACCEPTANCE = "WAIT_ACCEPTANCE";

    private InspConstants() {
    }
}
