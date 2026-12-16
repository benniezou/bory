package com.bory.gad.site.office.constants;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * GAD-01 办公场所档案常量。
 *
 * <p>权限码采用设计文档 GAD-01.4.1.2 §8 的冻结口径：gad:base:place:list/query/add/edit/disable/close。
 * 不再使用早期草案里的 gad:gad01:office-location:*。
 */
public final class OfficeSiteConstants {

    public static final String STATUS_DRAFT = "DRAFT";
    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_SUSPENDED = "SUSPENDED";
    public static final String STATUS_CLOSED = "CLOSED";

    public static final String ACTION_EDIT = "EDIT";
    public static final String ACTION_ACTIVATE = "ACTIVATE";
    public static final String ACTION_SUSPEND = "SUSPEND";
    public static final String ACTION_CLOSE = "CLOSE";

    public static final String CHANGE_CREATED = "CREATED";
    public static final String CHANGE_UPDATED = "UPDATED";
    public static final String CHANGE_ACTIVATED = "ACTIVATED";
    public static final String CHANGE_SUSPENDED = "SUSPENDED";
    public static final String CHANGE_CLOSED = "CLOSED";

    /** 用途字典编码。字典项由 GAD-01 字典数据维护，不在代码里硬编码六类用途。 */
    public static final String DICT_PLACE_USAGE = "gad_place_usage";

    public static final Set<String> ALL_STATUSES = Collections.unmodifiableSet(
            new LinkedHashSet<String>(Arrays.asList(
                    STATUS_DRAFT, STATUS_ACTIVE, STATUS_SUSPENDED, STATUS_CLOSED)));

    private OfficeSiteConstants() {
    }

    public static boolean canUpdate(String status) {
        return STATUS_DRAFT.equals(status)
                || STATUS_ACTIVE.equals(status)
                || STATUS_SUSPENDED.equals(status);
    }

    public static boolean canActivate(String status) {
        return STATUS_DRAFT.equals(status) || STATUS_SUSPENDED.equals(status);
    }

    public static boolean canSuspend(String status) {
        return STATUS_ACTIVE.equals(status);
    }

    public static boolean canClose(String status) {
        return STATUS_ACTIVE.equals(status) || STATUS_SUSPENDED.equals(status);
    }
}
