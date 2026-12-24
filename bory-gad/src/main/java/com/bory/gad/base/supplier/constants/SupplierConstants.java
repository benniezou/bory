package com.bory.gad.base.supplier.constants;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** GAD 行政管理独立供应商主档常量。 */
public final class SupplierConstants {

    public static final String BIZ_SUPPLIER = "GAD_SUPPLIER";

    public static final String BIZ_CONTACT = "GAD_SUPPLIER_CONTACT";

    public static final String BIZ_BANK_ACCOUNT = "GAD_SUPPLIER_BANK_ACCOUNT";

    public static final String NUMBER_RULE_SUPPLIER = "GAD_SUPPLIER";

    public static final String STATUS_ACTIVE = "ACTIVE";

    public static final String STATUS_DISABLED = "DISABLED";

    public static final List<String> STATUSES = Collections.unmodifiableList(Arrays.asList(
            STATUS_ACTIVE, STATUS_DISABLED));

    public static final String ACTION_CREATE = "CREATE";

    public static final String ACTION_UPDATE = "UPDATE";

    public static final String ACTION_STATUS = "STATUS_CHANGE";

    public static final String ACTION_DELETE = "DELETE";

    public static final String ACTION_SET_DEFAULT = "SET_DEFAULT";

    public static final String STATUS_DELETED = "DELETED";

    public static final String DEFAULT_CURRENCY = "CNY";

    public static final String DEFAULT_COUNTRY = "ROC";

    public static final String DEFAULT_COMPANY_STATUS = "营业中";

    public static final int STATUS_REASON_MAX_LENGTH = 500;

    public static final int BANK_ACCOUNT_MAX_LENGTH = 64;

    public static final int MATERIAL_CATEGORY_MAX_ITEMS = 50;

    public static final int MATERIAL_CATEGORY_ITEM_MAX_LENGTH = 50;

    private SupplierConstants() {
    }
}
