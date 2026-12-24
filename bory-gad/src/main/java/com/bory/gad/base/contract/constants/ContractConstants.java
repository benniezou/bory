package com.bory.gad.base.contract.constants;

import java.util.Arrays;
import java.util.List;

/** 行政合同状态、变更类型与动作码（GAD-01.04 行政服务合同）。 */
public final class ContractConstants {

    public static final String STATUS_DRAFT = "DRAFT";

    public static final String STATUS_PENDING = "PENDING";

    public static final String STATUS_ACTIVE = "ACTIVE";

    public static final String STATUS_REJECTED = "REJECTED";

    public static final String STATUS_EXPIRED = "EXPIRED";

    public static final String STATUS_TERMINATED = "TERMINATED";

    public static final String STATUS_CLOSED = "CLOSED";

    public static final List<String> ALL_STATUSES = Arrays.asList(STATUS_DRAFT, STATUS_PENDING,
            STATUS_ACTIVE, STATUS_REJECTED, STATUS_EXPIRED, STATUS_TERMINATED, STATUS_CLOSED);

    /** 同一服务商同一合同类型下占用有效期间的状态（期间重叠校验口径）。 */
    public static final List<String> OCCUPYING_STATUSES = Arrays.asList(STATUS_PENDING, STATUS_ACTIVE);

    public static final String CHANGE_CREATE = "CREATE";

    public static final String CHANGE_AMEND = "AMEND";

    public static final String CHANGE_TERMINATE = "TERMINATE";

    public static final String REVIEW_APPROVED = "APPROVED";

    public static final String REVIEW_REJECTED = "REJECTED";

    public static final String ACTION_VIEW = "VIEW";

    public static final String ACTION_CREATE = "CREATE";

    public static final String ACTION_EDIT = "EDIT";

    public static final String ACTION_SUBMIT = "SUBMIT";

    public static final String ACTION_APPROVE = "APPROVE";

    public static final String ACTION_REJECT = "REJECT";

    public static final String ACTION_TERMINATE = "TERMINATE";

    public static final String ACTION_CLOSE = "CLOSE";

    /** 业务类型 / 编码规则标识（对应 sys_number_rule.rule_code = GAD_CONTRACT）。 */
    public static final String BIZ_TYPE = "GAD_CONTRACT";

    public static final String NUMBER_BIZ = "GAD_CONTRACT";

    /** 到期提醒默认窗口天数。 */
    public static final int DEFAULT_EXPIRING_DAYS = 30;

    private ContractConstants() {
    }
}
