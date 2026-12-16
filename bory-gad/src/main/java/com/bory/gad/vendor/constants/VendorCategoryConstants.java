package com.bory.gad.vendor.constants;

/**
 * 服务商分类的状态、归属与长度口径。
 *
 * <p>三个取值全部按真实 DDL，不按规格稿：
 * <ul>
 *   <li>没有 `status VARCHAR(20)` 列，只有 `enabled TINYINT`（1 启用 / 0 停用）；</li>
 *   <li>没有 `scope_type` 列，集团级就是 `company_id IS NULL`；</li>
 *   <li>没有 `deleted_flag TINYINT`，是 `del_flag CHAR(1)`（0 存在 / 2 删除）。</li>
 * </ul>
 * 规格稿的 `scope_type` / `status` / `deleted_flag` 三列在本库都不存在，
 * 照抄建表会多出三列、且 `enabled` 与 `status` 两套开关互相打架。
 *
 * <p>编码长度按 DDL 的 `VARCHAR(40)`，不是规格稿的 50：
 * 校验放 50 会让第 41 位在数据库层被截断或报 1406，错误发生在插入而不是校验。
 */
public final class VendorCategoryConstants {

    /** 启用。 */
    public static final Integer ENABLED = 1;

    /** 停用。 */
    public static final Integer DISABLED = 0;

    /** 归属：集团级（company_id 为 NULL）。 */
    public static final String SCOPE_GROUP = "GROUP";

    /** 归属：公司级。 */
    public static final String SCOPE_COMPANY = "COMPANY";

    /** 业务上限 5 级（DDL 只约束 >= 1，上限由应用层保证）。 */
    public static final int MAX_LEVEL = 5;

    public static final int CATEGORY_CODE_MAX_LENGTH = 40;

    public static final int CATEGORY_NAME_MAX_LENGTH = 100;

    public static final int CATEGORY_PATH_MAX_LENGTH = 1000;

    public static final int DESCRIPTION_MAX_LENGTH = 500;

    /** 路径分隔符：与分类编码一起构成 `/A/B/C`。 */
    public static final String PATH_SEPARATOR = "/";

    /** 分类历史操作码（与 gad_service_provider_category_history.operation_code 一致）。 */
    public static final String OPERATION_CREATE = "CREATE";

    public static final String OPERATION_UPDATE = "UPDATE";

    public static final String OPERATION_MOVE = "MOVE";

    public static final String OPERATION_ENABLE = "ENABLE";

    public static final String OPERATION_DISABLE = "DISABLE";

    public static final String OPERATION_DELETE = "DELETE";

    /** 分类历史单次最多返回条数。 */
    public static final int HISTORY_MAX_PAGE_SIZE = 100;

    /** 操作原因长度上限（history.reason 是 VARCHAR(500)）。 */
    public static final int REASON_MAX_LENGTH = 500;

    private VendorCategoryConstants() {
    }

    public static boolean isEnabled(Integer enabled) {
        return ENABLED.equals(enabled);
    }

    /** 归属：company_id 为空即集团级。 */
    public static String scopeOf(Long companyId) {
        return companyId == null ? SCOPE_GROUP : SCOPE_COMPANY;
    }

    public static String enabledDescription(Integer enabled) {
        return isEnabled(enabled) ? "启用" : "停用";
    }
}
