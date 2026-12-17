package com.bory.gad.affair.seal.constants;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** 印章档案常量（GAD-09 批次2B：gad_seal）。 */
public final class SealConstants {

    public static final String TYPE_COMPANY = "COMPANY";

    public static final String TYPE_CONTRACT = "CONTRACT";

    public static final String TYPE_FINANCE = "FINANCE";

    public static final String TYPE_LEGAL = "LEGAL";

    public static final String TYPE_DEPARTMENT = "DEPARTMENT";

    public static final String TYPE_OTHER = "OTHER";

    public static final List<String> SEAL_TYPES = Collections.unmodifiableList(Arrays.asList(
            TYPE_COMPANY, TYPE_CONTRACT, TYPE_FINANCE, TYPE_LEGAL, TYPE_DEPARTMENT, TYPE_OTHER));

    public static final String STATUS_DRAFT = "DRAFT";

    public static final String STATUS_ACTIVE = "ACTIVE";

    public static final String STATUS_SUSPENDED = "SUSPENDED";

    public static final String STATUS_LOST = "LOST";

    public static final String STATUS_DESTROYED = "DESTROYED";

    public static final String STATUS_CLOSED = "CLOSED";

    public static final List<String> SEAL_STATUSES = Collections.unmodifiableList(Arrays.asList(
            STATUS_DRAFT, STATUS_ACTIVE, STATUS_SUSPENDED, STATUS_LOST, STATUS_DESTROYED, STATUS_CLOSED));

    /** 允许修改档案信息的状态 */
    public static final List<String> EDITABLE_STATUSES = Collections.unmodifiableList(Arrays.asList(
            STATUS_DRAFT, STATUS_ACTIVE, STATUS_SUSPENDED));

    /** 停用类终态：写入 disabled_date */
    public static final List<String> DISABLED_STATUSES = Collections.unmodifiableList(Arrays.asList(
            STATUS_DESTROYED, STATUS_CLOSED));

    public static final String ACTION_CREATE = "CREATE";

    public static final String ACTION_UPDATE = "UPDATE";

    public static final String ACTION_STATUS = "STATUS";

    public static final String BIZ_SEAL = "GAD_SEAL";

    private SealConstants() {
    }
}
