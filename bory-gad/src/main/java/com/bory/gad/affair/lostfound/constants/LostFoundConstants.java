package com.bory.gad.affair.lostfound.constants;

import java.util.Arrays;
import java.util.List;

/** 失物招领记录/认领申请状态、类型与动作码（GAD-09.18 / 09.19）。 */
public final class LostFoundConstants {

    public static final String RECORD_TYPE_FOUND = "FOUND";

    public static final String RECORD_TYPE_LOST = "LOST";

    public static final List<String> RECORD_TYPES = Arrays.asList(RECORD_TYPE_FOUND, RECORD_TYPE_LOST);

    public static final String CATEGORY_DOCUMENT = "DOCUMENT";

    public static final String CATEGORY_ELECTRONIC = "ELECTRONIC";

    public static final String CATEGORY_PERSONAL_ITEM = "PERSONAL_ITEM";

    public static final String CATEGORY_KEY = "KEY";

    public static final String CATEGORY_OTHER = "OTHER";

    public static final List<String> ITEM_CATEGORIES = Arrays.asList(CATEGORY_DOCUMENT, CATEGORY_ELECTRONIC,
            CATEGORY_PERSONAL_ITEM, CATEGORY_KEY, CATEGORY_OTHER);

    public static final String ITEM_STATUS_REGISTERED = "REGISTERED";

    public static final String ITEM_STATUS_STORED = "STORED";

    public static final String ITEM_STATUS_CLAIM_PENDING = "CLAIM_PENDING";

    public static final String ITEM_STATUS_CLAIMED = "CLAIMED";

    public static final String ITEM_STATUS_RETURNED = "RETURNED";

    public static final String ITEM_STATUS_TRANSFERRED = "TRANSFERRED";

    public static final String ITEM_STATUS_DESTROYED = "DESTROYED";

    public static final String ITEM_STATUS_CLOSED = "CLOSED";

    /** 可执行关闭动作的终态集合。 */
    public static final List<String> CLOSABLE_ITEM_STATUSES = Arrays.asList(ITEM_STATUS_CLAIMED,
            ITEM_STATUS_RETURNED, ITEM_STATUS_TRANSFERRED, ITEM_STATUS_DESTROYED);

    public static final String CLAIM_STATUS_SUBMITTED = "SUBMITTED";

    public static final String CLAIM_STATUS_VERIFIED = "VERIFIED";

    public static final String CLAIM_STATUS_APPROVED = "APPROVED";

    public static final String CLAIM_STATUS_REJECTED = "REJECTED";

    public static final String CLAIM_STATUS_DELIVERED = "DELIVERED";

    public static final String CLAIM_STATUS_CANCELLED = "CANCELLED";

    /** 进行中的认领申请状态（占位失物记录，不允许重复提交）。 */
    public static final List<String> ACTIVE_CLAIM_STATUSES = Arrays.asList(CLAIM_STATUS_SUBMITTED,
            CLAIM_STATUS_VERIFIED, CLAIM_STATUS_APPROVED);

    public static final String REVIEW_PENDING = "PENDING";

    public static final String REVIEW_APPROVED = "APPROVED";

    public static final String REVIEW_REJECTED = "REJECTED";

    public static final String ACTION_CREATE = "CREATE";

    public static final String ACTION_UPDATE = "UPDATE";

    public static final String ACTION_STORE = "STORE";

    public static final String ACTION_TRANSFER = "TRANSFER";

    public static final String ACTION_DESTROY = "DESTROY";

    public static final String ACTION_CLOSE = "CLOSE";

    public static final String ACTION_SUBMIT = "SUBMIT";

    public static final String ACTION_VERIFY = "VERIFY";

    public static final String ACTION_APPROVE = "APPROVE";

    public static final String ACTION_REJECT = "REJECT";

    public static final String ACTION_DELIVER = "DELIVER";

    public static final String ACTION_CONFIRM = "CONFIRM";

    public static final String ACTION_CANCEL = "CANCEL";

    public static final String ACTION_CLAIM_SUBMIT = "CLAIM_SUBMIT";

    public static final String ACTION_CLAIM_REJECT = "CLAIM_REJECT";

    public static final String ACTION_CLAIM_DELIVER = "CLAIM_DELIVER";

    public static final String ACTION_CLAIM_CANCEL = "CLAIM_CANCEL";

    /** 失物记录业务类型（状态日志/幂等业务类型）。 */
    public static final String BIZ_RECORD = "GAD_LOST_FOUND";

    /** 失物认领业务类型（状态日志/审核留痕/幂等业务类型）。 */
    public static final String BIZ_CLAIM = "GAD_LOST_FOUND_CLAIM";

    /** 失物记录编号规则标识（sys_number_rule.rule_code = GAD_LOST_FOUND）。 */
    public static final String NUMBER_RECORD = "GAD_LOST_FOUND";

    /** 认领申请编号规则标识（sys_number_rule.rule_code = GAD_LOST_FOUND_CLAIM）。 */
    public static final String NUMBER_CLAIM = "GAD_LOST_FOUND_CLAIM";

    private LostFoundConstants() {
    }
}
