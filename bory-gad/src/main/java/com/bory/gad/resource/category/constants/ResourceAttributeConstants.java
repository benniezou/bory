package com.bory.gad.resource.category.constants;

import java.util.List;

/**
 * 办公资源属性配置常量：模板状态、字段类型、绑定范围、优先级与幂等业务类型。
 */
public final class ResourceAttributeConstants {

    private ResourceAttributeConstants() {
    }

    public static final String SCOPE_GROUP = "GROUP";
    public static final String SCOPE_COMPANY = "COMPANY";
    public static final List<String> SCOPE_TYPES = List.of(SCOPE_GROUP, SCOPE_COMPANY);

    public static final String TEMPLATE_STATUS_DRAFT = "DRAFT";
    public static final String TEMPLATE_STATUS_ACTIVE = "ACTIVE";
    public static final String TEMPLATE_STATUS_DISABLED = "DISABLED";
    public static final List<String> TEMPLATE_STATUSES = List.of(
            TEMPLATE_STATUS_DRAFT, TEMPLATE_STATUS_ACTIVE, TEMPLATE_STATUS_DISABLED);

    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_DISABLED = "DISABLED";
    public static final List<String> ACTIVE_STATUSES = List.of(STATUS_ACTIVE, STATUS_DISABLED);

    public static final String FIELD_TYPE_TEXT = "TEXT";
    public static final String FIELD_TYPE_INTEGER = "INTEGER";
    public static final String FIELD_TYPE_DECIMAL = "DECIMAL";
    public static final String FIELD_TYPE_DATE = "DATE";
    public static final String FIELD_TYPE_DATETIME = "DATETIME";
    public static final String FIELD_TYPE_BOOLEAN = "BOOLEAN";
    public static final String FIELD_TYPE_ENUM = "ENUM";
    public static final String FIELD_TYPE_UNIT = "UNIT";
    public static final List<String> FIELD_TYPES = List.of(
            FIELD_TYPE_TEXT, FIELD_TYPE_INTEGER, FIELD_TYPE_DECIMAL, FIELD_TYPE_DATE,
            FIELD_TYPE_DATETIME, FIELD_TYPE_BOOLEAN, FIELD_TYPE_ENUM, FIELD_TYPE_UNIT);

    public static final String BINDING_SCOPE_MANDATORY = "MANDATORY";
    public static final String BINDING_SCOPE_DEFAULT = "DEFAULT";
    public static final String BINDING_SCOPE_COMPANY = "COMPANY";
    public static final List<String> BINDING_SCOPES = List.of(
            BINDING_SCOPE_MANDATORY, BINDING_SCOPE_DEFAULT, BINDING_SCOPE_COMPANY);
    public static final String DEFAULT_BINDING_SCOPE = BINDING_SCOPE_DEFAULT;

    public static final String PRIORITY_GROUP_MANDATORY = "GROUP_MANDATORY";
    public static final String PRIORITY_GROUP_DEFAULT = "GROUP_DEFAULT";
    public static final String PRIORITY_COMPANY_OVERRIDE = "COMPANY_OVERRIDE";
    public static final String PRIORITY_CATEGORY_EXTRA = "CATEGORY_EXTRA";
    public static final String PRIORITY_CATEGORY = "CATEGORY";
    public static final String DEFAULT_PRIORITY = PRIORITY_CATEGORY;
    public static final List<String> PRIORITY_LEVELS = List.of(
            PRIORITY_GROUP_MANDATORY, PRIORITY_GROUP_DEFAULT, PRIORITY_COMPANY_OVERRIDE,
            PRIORITY_CATEGORY_EXTRA, PRIORITY_CATEGORY);

    public static final String ACTION_CREATE = "CREATE";
    public static final String ACTION_UPDATE = "UPDATE";
    public static final String ACTION_STATUS = "STATUS";
    public static final String ACTION_ACTIVATE = "ACTIVATE";
    public static final String ACTION_DISABLE = "DISABLE";
    public static final String ACTION_REACTIVATE = "REACTIVATE";

    public static final String BIZ_TEMPLATE = "GAD_RESOURCE_ATTR_TEMPLATE";
    public static final String BIZ_FIELD = "GAD_RESOURCE_ATTR_FIELD";
    public static final String BIZ_CATEGORY_TEMPLATE = "GAD_RESOURCE_CAT_TEMPLATE";
    public static final String BIZ_CATEGORY_ATTRIBUTE = "GAD_RESOURCE_CAT_ATTRIBUTE";

    public static final int CODE_MAX_LEN = 64;
    public static final int NAME_MAX_LEN = 128;
    public static final int DESCRIPTION_MAX_LEN = 500;
    public static final int UNIT_MAX_LEN = 32;
    public static final int DEFAULT_VALUE_MAX_LEN = 1000;
    public static final int REASON_MAX_LEN = 1000;
}
