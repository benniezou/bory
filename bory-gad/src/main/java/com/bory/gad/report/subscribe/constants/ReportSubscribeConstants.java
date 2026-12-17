package com.bory.gad.report.subscribe.constants;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * GAD-11 行政报表中心批次9B 报表订阅域常量与状态机：报表订阅、订阅发送记录。
 *
 * <p>状态矩阵：
 * <ul>
 *   <li>报表订阅：ACTIVE↔PAUSED、ACTIVE/PAUSED→CANCELLED，CANCELLED 终态；</li>
 *   <li>订阅发送记录：PENDING→SENDING→SUCCESS/FAILED，FAILED→SENDING（重试），SUCCESS 终态。</li>
 * </ul>
 * 12.7 第7条：订阅接收对象必须在每次实际发送时重新验证授权，不能只在创建订阅时检查。
 */
public final class ReportSubscribeConstants {

    private ReportSubscribeConstants() {
    }

    // ------------------------------------------------------------ 业务类型（gad_status_log.business_type / 幂等业务类型）
    public static final String BIZ_SUBSCRIPTION = "GAD_REPORT_SUBSCRIPTION";
    public static final String BIZ_SUBSCRIPTION_DELIVERY = "GAD_REPORT_SUBSCRIPTION_DELIVERY";

    // ------------------------------------------------------------ 发号业务类型（sys_number_rule.rule_code）
    public static final String NUMBER_SUBSCRIPTION = "GAD_REPORT_SUBSCRIPTION";
    public static final String NUMBER_SUBSCRIPTION_DELIVERY = "GAD_REPORT_SUBSCRIPTION_DELIVERY";

    // ------------------------------------------------------------ 动作码
    public static final String ACTION_CREATE = "CREATE";
    public static final String ACTION_UPDATE = "UPDATE";
    public static final String ACTION_STATUS = "STATUS";
    public static final String ACTION_SEND = "SEND";
    public static final String ACTION_COMPLETE = "COMPLETE";
    public static final String ACTION_FAIL = "FAIL";

    // ------------------------------------------------------------ 订阅枚举
    public static final String SCHEDULE_TYPE_DAILY = "DAILY";
    public static final String SCHEDULE_TYPE_WEEKLY = "WEEKLY";
    public static final String SCHEDULE_TYPE_MONTHLY = "MONTHLY";
    public static final String SCHEDULE_TYPE_QUARTERLY = "QUARTERLY";
    public static final List<String> SUBSCRIPTION_SCHEDULE_TYPES = List.of(
            SCHEDULE_TYPE_DAILY, SCHEDULE_TYPE_WEEKLY, SCHEDULE_TYPE_MONTHLY,
            SCHEDULE_TYPE_QUARTERLY);
    public static final Set<String> SUBSCRIPTION_SCHEDULE_TYPE_SET = Set.copyOf(
            SUBSCRIPTION_SCHEDULE_TYPES);

    public static final String CHANNEL_IN_APP = "IN_APP";
    public static final String CHANNEL_EMAIL = "EMAIL";
    public static final String CHANNEL_OTHER = "OTHER";
    public static final Set<String> DELIVERY_CHANNELS = Set.of(CHANNEL_IN_APP, CHANNEL_EMAIL,
            CHANNEL_OTHER);

    public static final Set<String> EXPORT_FORMATS = Set.of("XLSX", "CSV", "PDF");

    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_PAUSED = "PAUSED";
    public static final String STATUS_CANCELLED = "CANCELLED";
    public static final Set<String> SUBSCRIPTION_STATUSES = Set.of(STATUS_ACTIVE, STATUS_PAUSED,
            STATUS_CANCELLED);
    public static final List<String> SUBSCRIPTION_MUTABLE_STATUSES = List.of(STATUS_ACTIVE,
            STATUS_PAUSED);

    private static final Map<String, Set<String>> SUBSCRIPTION_TRANSITIONS = Map.of(
            STATUS_ACTIVE, Set.of(STATUS_PAUSED, STATUS_CANCELLED),
            STATUS_PAUSED, Set.of(STATUS_ACTIVE, STATUS_CANCELLED),
            STATUS_CANCELLED, Set.of());

    public static boolean canSubscriptionTransit(String from, String to) {
        return allowed(SUBSCRIPTION_TRANSITIONS, from, to);
    }

    // ------------------------------------------------------------ 发送记录枚举
    public static final String DELIVERY_STATUS_PENDING = "PENDING";
    public static final String DELIVERY_STATUS_SENDING = "SENDING";
    public static final String DELIVERY_STATUS_SUCCESS = "SUCCESS";
    public static final String DELIVERY_STATUS_FAILED = "FAILED";
    public static final Set<String> DELIVERY_STATUSES = Set.of(DELIVERY_STATUS_PENDING,
            DELIVERY_STATUS_SENDING, DELIVERY_STATUS_SUCCESS, DELIVERY_STATUS_FAILED);

    private static final Map<String, Set<String>> DELIVERY_TRANSITIONS = Map.of(
            DELIVERY_STATUS_PENDING, Set.of(DELIVERY_STATUS_SENDING),
            DELIVERY_STATUS_SENDING, Set.of(DELIVERY_STATUS_SUCCESS, DELIVERY_STATUS_FAILED),
            DELIVERY_STATUS_FAILED, Set.of(DELIVERY_STATUS_SENDING),
            DELIVERY_STATUS_SUCCESS, Set.of());

    public static boolean canDeliveryTransit(String from, String to) {
        return allowed(DELIVERY_TRANSITIONS, from, to);
    }

    /** 允许发起发送的状态：PENDING / FAILED（失败重试）。 */
    public static boolean isDeliverySendable(String status) {
        return DELIVERY_STATUS_PENDING.equals(status) || DELIVERY_STATUS_FAILED.equals(status);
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
    public static final int RECIPIENT_MAX_LEN = 1000;
    public static final int JSON_MAX_LEN = 20000;
    public static final int ERROR_MESSAGE_MAX_LEN = 2000;
    public static final int REASON_MAX_LEN = 1000;
    public static final int STATUS_LOG_REASON_MAX_LEN = 500;

    public static final String DEFAULT_SUBSCRIPTION_CREATE_REASON = "新增报表订阅";
    public static final String DEFAULT_SUBSCRIPTION_UPDATE_REASON = "修改报表订阅";
    public static final String DEFAULT_SUBSCRIPTION_STATUS_REASON = "变更报表订阅状态";
    public static final String DEFAULT_DELIVERY_CREATE_REASON = "创建报表订阅发送记录";
    public static final String DEFAULT_DELIVERY_SEND_REASON = "发送报表订阅";
    public static final String DEFAULT_DELIVERY_COMPLETE_REASON = "完成报表订阅发送";
    public static final String DEFAULT_DELIVERY_FAIL_REASON = "报表订阅发送失败";
}
