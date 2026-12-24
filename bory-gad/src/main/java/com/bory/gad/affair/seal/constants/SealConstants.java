package com.bory.gad.affair.seal.constants;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** ADM-09 V2.1 印章档案常量。 */
public final class SealConstants {

    public static final String BIZ_SEAL = "GAD_SEAL";

    public static final String NUMBER_RULE_SEAL = "GAD_SEAL";

    public static final String STATUS_ACTIVE = "ACTIVE";

    public static final String STATUS_DISABLED = "DISABLED";

    public static final String STATUS_LOST = "LOST";

    public static final String STATUS_REVOKED = "REVOKED";

    public static final List<String> STATUSES = Collections.unmodifiableList(Arrays.asList(
            STATUS_ACTIVE, STATUS_DISABLED, STATUS_LOST, STATUS_REVOKED));

    public static final Set<String> TYPES = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(
            "COMPANY", "CONTRACT", "FINANCE", "LEGAL", "PERSONNEL", "DEPARTMENT", "OTHER")));

    public static final String ACTION_CREATE = "CREATE";

    public static final String ACTION_UPDATE = "UPDATE";

    public static final String ACTION_STATUS = "STATUS_CHANGE";

    private SealConstants() {
    }
}
