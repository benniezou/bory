package com.bory.gad.affair.catalog.constants;

import java.util.Arrays;
import java.util.List;

/** 行政服务分类/项目/办理要求状态、渠道、要求类型与动作码（GAD-09.1 / GAD-09.2）。 */
public final class ServiceCatalogConstants {

    public static final String STATUS_ACTIVE = "ACTIVE";

    public static final String STATUS_INACTIVE = "INACTIVE";

    public static final List<String> ALL_STATUSES = Arrays.asList(STATUS_ACTIVE, STATUS_INACTIVE);

    public static final String CHANNEL_INTERNAL = "INTERNAL";

    public static final String CHANNEL_ONLINE = "ONLINE";

    public static final String CHANNEL_OFFLINE = "OFFLINE";

    public static final String CHANNEL_BOTH = "BOTH";

    public static final List<String> SERVICE_CHANNELS = Arrays.asList(CHANNEL_INTERNAL, CHANNEL_ONLINE,
            CHANNEL_OFFLINE, CHANNEL_BOTH);

    public static final String REQUIREMENT_MATERIAL = "MATERIAL";

    public static final String REQUIREMENT_INFORMATION = "INFORMATION";

    public static final String REQUIREMENT_CONDITION = "CONDITION";

    public static final String REQUIREMENT_OTHER = "OTHER";

    public static final List<String> REQUIREMENT_TYPES = Arrays.asList(REQUIREMENT_MATERIAL,
            REQUIREMENT_INFORMATION, REQUIREMENT_CONDITION, REQUIREMENT_OTHER);

    public static final String ACTION_CREATE = "CREATE";

    public static final String ACTION_UPDATE = "UPDATE";

    public static final String ACTION_ENABLE = "ENABLE";

    public static final String ACTION_DISABLE = "DISABLE";

    public static final String ACTION_REQUIREMENT_REPLACE = "REQUIREMENT_REPLACE";

    /** 服务分类业务类型（状态日志/幂等业务类型）。 */
    public static final String BIZ_CATEGORY = "GAD_SERVICE_CATEGORY";

    /** 服务项目业务类型（状态日志/幂等业务类型）。 */
    public static final String BIZ_ITEM = "GAD_SERVICE_ITEM";

    private ServiceCatalogConstants() {
    }
}
