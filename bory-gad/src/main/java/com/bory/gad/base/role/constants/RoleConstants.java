package com.bory.gad.base.role.constants;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * GAD-01 行政角色、权限与数据范围常量（gad_role / gad_role_permission / gad_role_data_scope）。
 *
 * <p>角色为全局定义（表无 company_id），来源与 HRM 岗位体系衔接；数据范围分级 L0 集团 / L1 公司 /
 * L2 工厂 / L3 部门 / L4 本人，范围模式 ALL 全部 / ASSIGNED 指定对象 / SELF 仅本人。
 */
public final class RoleConstants {

    private RoleConstants() {
    }

    /** 业务类型 / 审计 business_type / 幂等 business_type。 */
    public static final String BIZ_TYPE = "GAD_ROLE";

    public static final String STATUS_ACTIVE = "ACTIVE";

    public static final String STATUS_DISABLED = "DISABLED";

    public static final String SOURCE_GAD = "GAD";

    public static final String SOURCE_HRM_POSITION = "HRM_POSITION";

    public static final List<String> SOURCE_TYPES = Collections.unmodifiableList(
            Arrays.asList(SOURCE_GAD, SOURCE_HRM_POSITION));

    public static final String SCOPE_LEVEL_L0 = "L0";

    public static final String SCOPE_LEVEL_L1 = "L1";

    public static final String SCOPE_LEVEL_L2 = "L2";

    public static final String SCOPE_LEVEL_L3 = "L3";

    public static final String SCOPE_LEVEL_L4 = "L4";

    public static final List<String> SCOPE_LEVELS = Collections.unmodifiableList(
            Arrays.asList(SCOPE_LEVEL_L0, SCOPE_LEVEL_L1, SCOPE_LEVEL_L2, SCOPE_LEVEL_L3, SCOPE_LEVEL_L4));

    public static final String SCOPE_MODE_ALL = "ALL";

    public static final String SCOPE_MODE_ASSIGNED = "ASSIGNED";

    public static final String SCOPE_MODE_SELF = "SELF";

    public static final List<String> SCOPE_MODES = Collections.unmodifiableList(
            Arrays.asList(SCOPE_MODE_ALL, SCOPE_MODE_ASSIGNED, SCOPE_MODE_SELF));

    public static final String ACTION_CREATE = "CREATE";

    public static final String ACTION_EDIT = "EDIT";

    public static final String ACTION_ENABLE = "ENABLE";

    public static final String ACTION_DISABLE = "DISABLE";

    public static final String ACTION_ASSIGN_PERMISSION = "ASSIGN_PERMISSION";

    public static final String ACTION_SET_DATA_SCOPE = "SET_DATA_SCOPE";
}
