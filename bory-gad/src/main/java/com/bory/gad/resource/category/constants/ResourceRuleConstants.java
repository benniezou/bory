package com.bory.gad.resource.category.constants;

import java.util.List;

/**
 * 办公资源分类业务规则常量：规则类型、适用范围、状态流转、历史审核结果与幂等业务类型。
 */
public final class ResourceRuleConstants {

    private ResourceRuleConstants() {
    }

    public static final String RULE_TYPE_LIFECYCLE = "LIFECYCLE";
    public static final String RULE_TYPE_ALLOCATION = "ALLOCATION";
    public static final String RULE_TYPE_BOOKING = "BOOKING";
    public static final String RULE_TYPE_LOAN = "LOAN";
    public static final String RULE_TYPE_MAINTENANCE = "MAINTENANCE";
    public static final String RULE_TYPE_INSPECTION = "INSPECTION";
    public static final String RULE_TYPE_WARNING = "WARNING";
    public static final List<String> RULE_TYPES = List.of(
            RULE_TYPE_LIFECYCLE, RULE_TYPE_ALLOCATION, RULE_TYPE_BOOKING, RULE_TYPE_LOAN,
            RULE_TYPE_MAINTENANCE, RULE_TYPE_INSPECTION, RULE_TYPE_WARNING);

    public static final String SCOPE_GROUP = "GROUP";
    public static final String SCOPE_COMPANY = "COMPANY";
    public static final String SCOPE_CATEGORY = "CATEGORY";
    public static final List<String> SCOPE_TYPES = List.of(SCOPE_GROUP, SCOPE_COMPANY, SCOPE_CATEGORY);

    public static final String STATUS_DRAFT = "DRAFT";
    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_DISABLED = "DISABLED";
    public static final List<String> RULE_STATUSES = List.of(STATUS_DRAFT, STATUS_ACTIVE, STATUS_DISABLED);

    public static final String REVIEW_APPROVED = "APPROVED";
    public static final String REVIEW_REJECTED = "REJECTED";

    public static final String ACTION_CREATE = "CREATE";
    public static final String ACTION_UPDATE = "UPDATE";
    public static final String ACTION_ACTIVATE = "ACTIVATE";
    public static final String ACTION_DISABLE = "DISABLE";
    public static final String ACTION_REACTIVATE = "REACTIVATE";

    public static final String BIZ_RULE = "GAD_RESOURCE_CAT_RULE";

    public static final String DEFAULT_PRIORITY = "CATEGORY";
    public static final String DEFAULT_CREATE_REASON = "创建规则";

    public static final int CODE_MAX_LEN = 64;
    public static final int NAME_MAX_LEN = 128;
    public static final int REASON_MAX_LEN = 1000;
}
