package com.bory.gad.base.config.constants;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * 行政服务配置常量（GAD-01.09 gad_service_config）。
 */
public final class ConfigConstants {

    private ConfigConstants() {
    }

    public static final String BIZ_TYPE = "GAD_SERVICE_CONFIG";

    public static final String TYPE_STRING = "STRING";

    public static final String TYPE_NUMBER = "NUMBER";

    public static final String TYPE_BOOLEAN = "BOOLEAN";

    public static final String TYPE_JSON = "JSON";

    public static final List<String> VALUE_TYPES = Collections.unmodifiableList(
            Arrays.asList(TYPE_STRING, TYPE_NUMBER, TYPE_BOOLEAN, TYPE_JSON));

    public static final String STATUS_ENABLED = "ENABLED";

    public static final String STATUS_DISABLED = "DISABLED";

    public static final String ACTION_CREATE = "CREATE";

    public static final String ACTION_UPDATE = "UPDATE";

    public static final String ACTION_ENABLE = "ENABLE";

    public static final String ACTION_DISABLE = "DISABLE";

    public static final String DEFAULT_CREATE_CHANGE_REASON = "新建配置";
}
