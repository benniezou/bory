package com.bory.gad.report.catalog.constants;

import java.util.Set;

/** GAD-11 行政报表中心批次9A 公共常量。 */
public final class ReportCatalogConstants {

    public static final String BUSINESS_TYPE_CATEGORY = "GAD_REPORT_CATEGORY";
    public static final String BUSINESS_TYPE_DEFINITION = "GAD_REPORT_DEFINITION";
    public static final String BUSINESS_TYPE_DATASET = "GAD_REPORT_DATASET";
    public static final String BUSINESS_TYPE_DATASET_FIELD = "GAD_REPORT_DATASET_FIELD";
    public static final String BUSINESS_TYPE_METRIC = "GAD_REPORT_METRIC";

    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_INACTIVE = "INACTIVE";
    public static final String STATUS_DRAFT = "DRAFT";
    public static final String STATUS_ARCHIVED = "ARCHIVED";

    public static final String SCOPE_GROUP = "GROUP";
    public static final String SCOPE_COMPANY = "COMPANY";
    public static final Set<String> SCOPE_TYPES = Set.of(SCOPE_GROUP, SCOPE_COMPANY);

    public static final String ACTION_CREATE = "CREATE";
    public static final String ACTION_UPDATE = "UPDATE";
    public static final String ACTION_STATUS = "STATUS";
    public static final String ACTION_PUBLISH = "PUBLISH";
    public static final String ACTION_NEW_VERSION = "NEW_VERSION";

    public static final Set<String> BINARY_STATUSES = Set.of(STATUS_ACTIVE, STATUS_INACTIVE);
    public static final Set<String> REPORT_DEFINITION_STATUSES = Set.of(STATUS_DRAFT, STATUS_ACTIVE,
            STATUS_INACTIVE, STATUS_ARCHIVED);
    public static final Set<String> DATASET_STATUSES = Set.of(STATUS_DRAFT, STATUS_ACTIVE,
            STATUS_INACTIVE);

    public static final Set<String> REPORT_TYPES = Set.of("TABLE", "CHART", "DASHBOARD", "DETAIL", "MIXED");
    public static final Set<String> DATASET_TYPES = Set.of("VIEW", "AGGREGATE", "SNAPSHOT", "API");
    public static final Set<String> REFRESH_MODES = Set.of("REALTIME", "SCHEDULED", "MANUAL");
    public static final Set<String> FIELD_TYPES = Set.of("STRING", "INTEGER", "DECIMAL", "DATE", "DATETIME", "BOOLEAN");
    public static final Set<String> FIELD_ROLES = Set.of("DIMENSION", "MEASURE", "FILTER");
    public static final Set<String> AGGREGATION_TYPES = Set.of("SUM", "COUNT", "AVG", "MAX", "MIN", "NONE");
    public static final Set<String> METRIC_TYPES = Set.of("COUNT", "SUM", "AVG", "RATIO", "RATE", "DURATION");
    public static final Set<String> CURRENCY_MODES = Set.of("NONE", "ORIGINAL", "BASE");

    public static final int MAX_CATEGORY_DEPTH = 20;
    public static final int MAX_PRECISION_SCALE = 10;
    public static final int STATUS_LOG_REASON_MAX_LEN = 500;
    public static final int JSON_MAX_LEN = 20000;
    public static final int QUERY_TEMPLATE_MAX_LEN = 256;
    public static final int CATEGORY_PATH_MAX_LEN = 1000;

    private ReportCatalogConstants() {
    }
}
