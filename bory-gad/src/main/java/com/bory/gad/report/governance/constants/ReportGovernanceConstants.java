package com.bory.gad.report.governance.constants;

import java.util.Map;
import java.util.Set;

/**
 * GAD-11 行政报表中心批次9C 报表治理域常量与状态机：
 * 报表授权配置、报表访问审计、报表数据质量检查记录。
 *
 * <p>12.7 第4/5/6条：
 * <ul>
 *   <li>报表访问权限与数据范围分离：授权记录权限类型（VIEW/EXPORT/CONFIGURE/SHARE）与独立的数据范围（INHERIT/COMPANY/GROUP/DEPARTMENT/SELF）；</li>
 *   <li>访问审计只追加不修改，记录成功/拒绝/失败及数据范围快照；</li>
 *   <li>数据质量检查仅记录源域与异常类型，不回写源业务数据。</li>
 * </ul>
 */
public final class ReportGovernanceConstants {

    private ReportGovernanceConstants() {
    }

    // ------------------------------------------------------------ 业务类型
    public static final String BIZ_PERMISSION = "GAD_REPORT_PERMISSION";
    public static final String BIZ_ACCESS_AUDIT = "GAD_REPORT_ACCESS_AUDIT";
    public static final String BIZ_DATA_QUALITY_CHECK = "GAD_REPORT_DATA_QUALITY_CHECK";

    // ------------------------------------------------------------ 发号业务类型
    public static final String NUMBER_QUALITY_CHECK = "GAD_REPORT_QUALITY_CHECK";

    // ------------------------------------------------------------ 动作码
    public static final String ACTION_GRANT = "GRANT";
    public static final String ACTION_REVOKE = "REVOKE";
    public static final String ACTION_RECORD = "RECORD";

    // ------------------------------------------------------------ 授权主体类型
    public static final String PRINCIPAL_TYPE_USER = "USER";
    public static final String PRINCIPAL_TYPE_ROLE = "ROLE";
    public static final String PRINCIPAL_TYPE_DEPARTMENT = "DEPARTMENT";
    public static final Set<String> PRINCIPAL_TYPES = Set.of(PRINCIPAL_TYPE_USER,
            PRINCIPAL_TYPE_ROLE, PRINCIPAL_TYPE_DEPARTMENT);

    // ------------------------------------------------------------ 权限类型（报表访问权限）
    public static final String PERMISSION_TYPE_VIEW = "VIEW";
    public static final String PERMISSION_TYPE_EXPORT = "EXPORT";
    public static final String PERMISSION_TYPE_CONFIGURE = "CONFIGURE";
    public static final String PERMISSION_TYPE_SHARE = "SHARE";
    public static final Set<String> PERMISSION_TYPES = Set.of(PERMISSION_TYPE_VIEW,
            PERMISSION_TYPE_EXPORT, PERMISSION_TYPE_CONFIGURE, PERMISSION_TYPE_SHARE);

    // ------------------------------------------------------------ 数据范围类型（数据权限，与访问权限分离）
    public static final String DATA_SCOPE_INHERIT = "INHERIT";
    public static final String DATA_SCOPE_COMPANY = "COMPANY";
    public static final String DATA_SCOPE_GROUP = "GROUP";
    public static final String DATA_SCOPE_DEPARTMENT = "DEPARTMENT";
    public static final String DATA_SCOPE_SELF = "SELF";
    public static final Set<String> DATA_SCOPE_TYPES = Set.of(DATA_SCOPE_INHERIT,
            DATA_SCOPE_COMPANY, DATA_SCOPE_GROUP, DATA_SCOPE_DEPARTMENT, DATA_SCOPE_SELF);

    // ------------------------------------------------------------ 授权状态
    public static final String PERMISSION_STATUS_ACTIVE = "ACTIVE";
    public static final String PERMISSION_STATUS_INACTIVE = "INACTIVE";
    public static final Set<String> PERMISSION_STATUSES = Set.of(PERMISSION_STATUS_ACTIVE,
            PERMISSION_STATUS_INACTIVE);

    private static final Map<String, Set<String>> PERMISSION_TRANSITIONS = Map.of(
            PERMISSION_STATUS_ACTIVE, Set.of(PERMISSION_STATUS_INACTIVE),
            PERMISSION_STATUS_INACTIVE, Set.of(PERMISSION_STATUS_ACTIVE));

    public static boolean canPermissionTransit(String from, String to) {
        return allowed(PERMISSION_TRANSITIONS, from, to);
    }

    // ------------------------------------------------------------ 访问类型
    public static final String ACCESS_TYPE_VIEW = "VIEW";
    public static final String ACCESS_TYPE_QUERY = "QUERY";
    public static final String ACCESS_TYPE_EXPORT = "EXPORT";
    public static final String ACCESS_TYPE_SHARE = "SHARE";
    public static final String ACCESS_TYPE_DOWNLOAD = "DOWNLOAD";
    public static final Set<String> ACCESS_TYPES = Set.of(ACCESS_TYPE_VIEW, ACCESS_TYPE_QUERY,
            ACCESS_TYPE_EXPORT, ACCESS_TYPE_SHARE, ACCESS_TYPE_DOWNLOAD);

    // ------------------------------------------------------------ 访问结果
    public static final String ACCESS_RESULT_SUCCESS = "SUCCESS";
    public static final String ACCESS_RESULT_DENIED = "DENIED";
    public static final String ACCESS_RESULT_FAILED = "FAILED";
    public static final Set<String> ACCESS_RESULTS = Set.of(ACCESS_RESULT_SUCCESS,
            ACCESS_RESULT_DENIED, ACCESS_RESULT_FAILED);

    // ------------------------------------------------------------ 数据质量检查类型
    public static final String CHECK_TYPE_COMPLETENESS = "COMPLETENESS";
    public static final String CHECK_TYPE_CONSISTENCY = "CONSISTENCY";
    public static final String CHECK_TYPE_DUPLICATE = "DUPLICATE";
    public static final String CHECK_TYPE_AMOUNT = "AMOUNT";
    public static final String CHECK_TYPE_REFERENCE = "REFERENCE";
    public static final Set<String> CHECK_TYPES = Set.of(CHECK_TYPE_COMPLETENESS,
            CHECK_TYPE_CONSISTENCY, CHECK_TYPE_DUPLICATE, CHECK_TYPE_AMOUNT,
            CHECK_TYPE_REFERENCE);

    // ------------------------------------------------------------ 数据质量检查结果
    public static final String CHECK_RESULT_PASS = "PASS";
    public static final String CHECK_RESULT_WARNING = "WARNING";
    public static final String CHECK_RESULT_FAILED = "FAILED";
    public static final Set<String> CHECK_RESULTS = Set.of(CHECK_RESULT_PASS,
            CHECK_RESULT_WARNING, CHECK_RESULT_FAILED);

    // ------------------------------------------------------------ 长度与边界
    public static final int SOURCE_DOMAIN_MAX_LEN = 32;
    public static final int CHECK_DESCRIPTION_MAX_LEN = 2000;
    public static final int CHECK_VALUE_MAX_LEN = 500;
    public static final int JSON_MAX_LEN = 20000;
    public static final int CLIENT_IP_MAX_LEN = 64;
    public static final int USER_AGENT_MAX_LEN = 500;
    public static final int FAILURE_REASON_MAX_LEN = 1000;
    public static final int REASON_MAX_LEN = 1000;
    public static final int STATUS_LOG_REASON_MAX_LEN = 500;

    public static final String DEFAULT_PERMISSION_GRANT_REASON = "授予报表访问授权";
    public static final String DEFAULT_PERMISSION_REVOKE_REASON = "撤销报表访问授权";
    public static final String DEFAULT_ACCESS_AUDIT_REASON = "记录报表访问审计";
    public static final String DEFAULT_QUALITY_CHECK_REASON = "记录报表数据质量检查";

    private static boolean allowed(Map<String, Set<String>> matrix, String from, String to) {
        if (from == null || to == null) {
            return false;
        }
        Set<String> targets = matrix.get(from);
        return targets != null && targets.contains(to);
    }
}
