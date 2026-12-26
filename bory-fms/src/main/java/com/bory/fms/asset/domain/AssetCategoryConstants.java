package com.bory.fms.asset.domain;

import java.util.Set;

/**
 * 固定资产分类字典常量
 *
 * @author bory
 * @date 2026-12-04
 */
public final class AssetCategoryConstants
{
    /** 状态：启用 */
    public static final int STATUS_ENABLED = 1;

    /** 状态：停用 */
    public static final int STATUS_DISABLED = 0;

    /** 业务建议最大层级（数据库支持无限层级，超过需调整此常量并评估报表/路径长度） */
    public static final int MAX_LEVEL = 5;

    /** 分类默认折旧方法：第一版仅开放平均年限法 */
    public static final String DEFAULT_DEPRECIATION_METHOD = "STRAIGHT_LINE";

    /** 分类默认折旧起算规则：达到折旧条件后次月开始 */
    public static final String DEFAULT_START_RULE = "NEXT_MONTH";

    /** 第一版允许配置到分类上的折旧方法（其余方法作为预留枚举，不进入正式计算） */
    public static final Set<String> ALLOWED_DEPRECIATION_METHODS = Set.of(DEFAULT_DEPRECIATION_METHOD);

    /** 折旧起算规则全集 */
    public static final Set<String> ALLOWED_START_RULES = Set.of("NEXT_MONTH", "CURRENT_MONTH", "MANUAL");

    /** 分类编码格式：大写字母开头，允许大写字母/数字/下划线；至少 1 位（国标门类比编码只有 A/B/C/D 单字符） */
    public static final String CATEGORY_CODE_PATTERN = "^[A-Z][A-Z0-9_]{0,49}$";

    private AssetCategoryConstants()
    {
    }
}
