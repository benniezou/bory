package com.bory.gad.vendor.constants;

/**
 * 服务商分类权限码（唯一出处）。
 *
 * <p>前缀沿用仓库口径 `gad:base:provider-category:*`。规格稿的
 * `gad:service-provider-category:*` 属于另一套命名，同一模块两种前缀
 * 会让菜单表要么重复配、要么漏配。
 *
 * <p>`GROUP` 位单独一个：**公司分类管理权限不会自动推出集团分类管理权限**。
 * 集团分类对公司是「只读可用」，能改它等于改所有公司的字典。
 */
public final class VendorCategoryPermissions {

    public static final String QUERY = "gad:base:provider-category:query";

    public static final String ADD = "gad:base:provider-category:add";

    public static final String EDIT = "gad:base:provider-category:edit";

    public static final String ENABLE = "gad:base:provider-category:enable";

    public static final String DISABLE = "gad:base:provider-category:disable";

    public static final String DELETE = "gad:base:provider-category:delete";

    public static final String GROUP_MANAGE = "gad:base:provider-category:group";

    private VendorCategoryPermissions() {
    }
}
