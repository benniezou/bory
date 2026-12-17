package com.bory.gad.resource.category.constants;

import java.util.List;

/**
 * 办公资源分类配置常量：适用范围、分类状态、管理形态、生命周期动作与通用校验上限。
 */
public final class ResourceCategoryConstants {

    private ResourceCategoryConstants() {
    }

    public static final String SCOPE_GROUP = "GROUP";
    public static final String SCOPE_COMPANY = "COMPANY";
    public static final List<String> SCOPE_TYPES = List.of(SCOPE_GROUP, SCOPE_COMPANY);

    public static final String STATUS_DRAFT = "DRAFT";
    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_DISABLED = "DISABLED";
    public static final List<String> CATEGORY_STATUSES = List.of(STATUS_DRAFT, STATUS_ACTIVE, STATUS_DISABLED);

    public static final String MODE_INDIVIDUAL = "INDIVIDUAL";
    public static final String MODE_BATCH = "BATCH";
    public static final String MODE_SHARED = "SHARED";
    public static final List<String> MANAGEMENT_MODES = List.of(MODE_INDIVIDUAL, MODE_BATCH, MODE_SHARED);

    public static final String ACTION_CREATE = "CREATE";
    public static final String ACTION_UPDATE = "UPDATE";
    public static final String ACTION_ACTIVATE = "ACTIVATE";
    public static final String ACTION_DISABLE = "DISABLE";
    public static final String ACTION_REACTIVATE = "REACTIVATE";
    public static final String ACTION_ROLLBACK = "ROLLBACK";

    public static final String BIZ_CATEGORY = "GAD_RESOURCE_CATEGORY";

    public static final int MAX_LEVEL = 5;
    public static final String PATH_SEPARATOR = "/";
    public static final int CODE_MAX_LEN = 64;
    public static final int NAME_MAX_LEN = 128;
    public static final int PATH_MAX_LEN = 1000;
    public static final int DESCRIPTION_MAX_LEN = 1000;
    public static final int REASON_MAX_LEN = 1000;
    public static final String DEFAULT_CREATE_REASON = "创建分类";
    public static final String DEFAULT_UPDATE_REASON = "修改分类配置";
}
