package com.bory.gad.vehicle.constants;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * GAD-08 车辆管理取值常量与校验集合。
 *
 * <p>这些取值与 DDL 中的 CHECK 约束**必须逐字一致**。CHECK 是最后一道闸，
 * 这里的集合是 Service 层的第一道闸 —— 两边不一致时以 DDL 为准，然后改这里。
 *
 * <p>对应 DDL 文件：02-DDL/GAD-08-第01批-车辆基础与驾驶员-定稿-V1.0.sql
 */
public final class VehicleConstants {

    private VehicleConstants() {
    }

    // ---------------------------------------------------------- 车辆分类

    /**
     * 车辆性质。四值。
     *
     * <p>注意：**不含 NEW_ENERGY**。新能源是能源类型（见 {@link #FUEL_TYPES}），
     * 不是车辆性质；原稿把两者合并成 vehicle_kind 一个字段，导致
     * 「这辆车是公务车还是厂内车」没有列能回答。
     */
    public static final String NATURE_PASSENGER = "PASSENGER";
    public static final String NATURE_CARGO = "CARGO";
    public static final String NATURE_SPECIAL = "SPECIAL";
    public static final String NATURE_EQUIPMENT = "EQUIPMENT";

    public static final Set<String> NATURES = Collections.unmodifiableSet(
            new LinkedHashSet<>(java.util.Arrays.asList(
                    NATURE_PASSENGER, NATURE_CARGO, NATURE_SPECIAL, NATURE_EQUIPMENT)));

    /**
     * 车辆用途。五值。
     *
     * <p>这是 GAD-08 三条业务流程的区分依据：08.06 公务用车 / 08.09 物流任务 / 08.10 厂内任务。
     * 车辆档案本身不存用途，一律从分类继承，避免双存。
     */
    public static final String USAGE_OFFICIAL = "OFFICIAL";
    public static final String USAGE_LOGISTICS = "LOGISTICS";
    public static final String USAGE_PLANT = "PLANT";
    public static final String USAGE_FORKLIFT = "FORKLIFT";
    public static final String USAGE_OTHER = "OTHER";

    public static final Set<String> USAGES = Collections.unmodifiableSet(
            new LinkedHashSet<>(java.util.Arrays.asList(
                    USAGE_OFFICIAL, USAGE_LOGISTICS, USAGE_PLANT, USAGE_FORKLIFT, USAGE_OTHER)));

    /** 分类状态。 */
    public static final String CATEGORY_ACTIVE = "ACTIVE";
    public static final String CATEGORY_DISABLED = "DISABLED";
    public static final Set<String> CATEGORY_STATUSES = Collections.unmodifiableSet(
            new LinkedHashSet<>(java.util.Arrays.asList(CATEGORY_ACTIVE, CATEGORY_DISABLED)));

    // ---------------------------------------------------------- 车辆档案

    /** 能源类型。五值。 */
    public static final Set<String> FUEL_TYPES = Collections.unmodifiableSet(
            new LinkedHashSet<>(java.util.Arrays.asList(
                    "GASOLINE", "DIESEL", "HYBRID", "PURE_EV", "LPG_CNG")));

    /**
     * 车辆主状态。只有三值。
     *
     * <p>原稿的 7 值里，RESERVED / IN_USE / MAINTENANCE / INSPECTION / IDLE 五个都是**派生**的：
     * 有未开始的派车单就是 RESERVED，有进行中的行程就是 IN_USE，以此类推。
     * 把它们存成列，等于给同一事实造了第 7 个副本，而且没有任何机制在
     * 「保险过期」「维修完成」时回写 —— 结果就是保险过期三个月，状态还是 IDLE，照常派车。
     *
     * <p>可用性一律由视图 {@code v_gad_vehicle_availability} 现算。
     */
    public static final String STATUS_NORMAL = "NORMAL";
    public static final String STATUS_LOCKED = "LOCKED";
    public static final String STATUS_SCRAPPED = "SCRAPPED";
    public static final Set<String> VEHICLE_STATUSES = Collections.unmodifiableSet(
            new LinkedHashSet<>(java.util.Arrays.asList(STATUS_NORMAL, STATUS_LOCKED, STATUS_SCRAPPED)));

    // ---------------------------------------------------------- 驾驶员

    public static final Set<String> DRIVER_TYPES = Collections.unmodifiableSet(
            new LinkedHashSet<>(java.util.Arrays.asList("FULL_TIME", "PART_TIME", "EXTERNAL")));

    /**
     * 驾驶员状态。四值。
     *
     * <p>RESIGNED 由 HRM 离职事件同步，不允许在 GAD 侧手工设置 —— 否则会出现
     * 「HRM 说已离职、GAD 说还在册」，派车时不知道该信谁。
     */
    public static final String DRIVER_ACTIVE = "ACTIVE";
    public static final String DRIVER_SUSPENDED = "SUSPENDED";
    public static final String DRIVER_RESIGNED = "RESIGNED";
    public static final String DRIVER_BLACKLISTED = "BLACKLISTED";
    public static final Set<String> DRIVER_STATUSES = Collections.unmodifiableSet(
            new LinkedHashSet<>(java.util.Arrays.asList(
                    DRIVER_ACTIVE, DRIVER_SUSPENDED, DRIVER_RESIGNED, DRIVER_BLACKLISTED)));

    // ---------------------------------------------------------- 驾驶资格

    public static final Set<String> QUAL_TYPES = Collections.unmodifiableSet(
            new LinkedHashSet<>(java.util.Arrays.asList(
                    "DRIVING_LICENSE", "FORKLIFT_CERT", "DANGEROUS_GOODS_CERT", "OTHER")));

    /**
     * 资格状态。只有两值。
     *
     * <p>原稿的 EXPIRING / EXPIRED 都是 expire_date 算出来的。存成列之后，
     * 「今天到期」这个事实要在每个自然日翻一遍全表才能保持正确 —— 没人会做这件事。
     * 一律由视图 {@code v_gad_driver_qualification_valid} 现算。
     */
    public static final String QUAL_ACTIVE = "ACTIVE";
    public static final String QUAL_REVOKED = "REVOKED";
    public static final Set<String> QUAL_STATUSES = Collections.unmodifiableSet(
            new LinkedHashSet<>(java.util.Arrays.asList(QUAL_ACTIVE, QUAL_REVOKED)));

    /** 资格变更类型。七值。 */
    public static final Set<String> QUAL_CHANGE_TYPES = Collections.unmodifiableSet(
            new LinkedHashSet<>(java.util.Arrays.asList(
                    "CREATE", "RENEW", "UPGRADE", "SUSPEND", "REVOKE", "EXPIRE", "REINSTATE")));

    // ---------------------------------------------------------- 车辆来源

    public static final Set<String> SOURCE_TYPES = Collections.unmodifiableSet(
            new LinkedHashSet<>(java.util.Arrays.asList(
                    "PURCHASE", "FINANCE_LEASE", "OPERATING_LEASE", "SHORT_RENT", "LOANED", "SELF_BUILT")));

    /** 证照临期提醒窗口（天）。仅用于查询口径，不落列。 */
    public static final int EXPIRING_WINDOW_DAYS = 30;
}
