package com.bory.gad.purchase.constants;

import com.bory.common.exception.ServiceException;

import java.util.Arrays;
import java.util.List;

/** 物品档案状态与建档规则（GAD-02.1.1 冻结口径）。 */
public final class ItemRules {

    public static final String STATUS_DRAFT = "DRAFT";

    public static final String STATUS_PENDING_CONFIRM = "PENDING_CONFIRM";

    public static final String STATUS_ACTIVE = "ACTIVE";

    public static final String STATUS_SUSPENDED = "SUSPENDED";

    public static final String STATUS_CLOSED = "CLOSED";

    public static final List<String> ALL_STATUSES = Arrays.asList(STATUS_DRAFT, STATUS_PENDING_CONFIRM,
            STATUS_ACTIVE, STATUS_SUSPENDED, STATUS_CLOSED);

    public static final String CONFIRM_PENDING = "PENDING";

    public static final String CONFIRM_CONFIRMED = "CONFIRMED";

    public static final String CONFIRM_REJECTED = "REJECTED";

    /** 分类最大层级（02.1.1：最多五级） */
    public static final int MAX_CATEGORY_LEVEL = 5;

    public static final String NUMBER_BUSINESS_TYPE = "GAD_SUPPLY_ITEM";

    /** 行政计量单位字典编码（单位合法性以此为准，不复用 ERP 物料单位）。 */
    public static final String UNIT_DICT_CODE = "gad_supply_unit";

    public static final String CATEGORY_ROOT_CODE_PREFIX = "GAD-C";

    private ItemRules() {
    }

    public static void assertStatusTransition(String from, String to) {
        boolean allowed;
        if (STATUS_DRAFT.equals(from)) {
            allowed = STATUS_PENDING_CONFIRM.equals(to);
        } else if (STATUS_PENDING_CONFIRM.equals(from)) {
            allowed = STATUS_ACTIVE.equals(to) || STATUS_DRAFT.equals(to);
        } else if (STATUS_ACTIVE.equals(from)) {
            allowed = STATUS_SUSPENDED.equals(to) || STATUS_CLOSED.equals(to);
        } else if (STATUS_SUSPENDED.equals(from)) {
            allowed = STATUS_ACTIVE.equals(to) || STATUS_CLOSED.equals(to);
        } else {
            allowed = false;
        }
        if (!allowed) {
            throw new ServiceException("物品档案不允许从 " + from + " 变更为 " + to);
        }
    }
}
