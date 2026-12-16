package com.bory.gad.vendor.constants;

import com.bory.common.exception.ServiceException;

/**
 * 服务商分类的规则校验与路径计算（无状态工具）。
 *
 * <p><b>category_path 用 ID 拼，不用编码拼</b>：编码只在「同一归属范围内」唯一，
 * 两家公司的 `CLEAN` 会拼出同一个 `/CLEAN`，前缀查询立刻跨公司串数据。
 * 用 ID 拼的 `/1001/1002` 全局唯一，而且编码改名不需要级联改后代路径。
 *
 * <p>层级上限 5 级：DDL 只约束 `category_level >= 1`，
 * 上限只能靠应用层——写成 CHECK 会让「调整上限」变成一次 DDL 变更。
 */
public final class VendorCategoryRules {

    private VendorCategoryRules() {
    }

    /**
     * 归属校验：集团级不能带公司，公司级必须带公司。
     *
     * @param scope     GROUP / COMPANY
     * @param companyId 公司 ID，集团级必须为 null
     */
    public static void validateScope(String scope, Long companyId) {
        if (!VendorCategoryConstants.SCOPE_GROUP.equals(scope)
                && !VendorCategoryConstants.SCOPE_COMPANY.equals(scope)) {
            throw new ServiceException("分类归属只能是 GROUP 或 COMPANY");
        }
        if (VendorCategoryConstants.SCOPE_GROUP.equals(scope) && companyId != null) {
            throw new ServiceException("集团级分类不能指定公司");
        }
        if (VendorCategoryConstants.SCOPE_COMPANY.equals(scope)
                && (companyId == null || companyId <= 0L)) {
            throw new ServiceException("公司级分类必须指定公司");
        }
    }

    public static void validateLevel(int level) {
        if (level < 1 || level > VendorCategoryConstants.MAX_LEVEL) {
            throw new ServiceException("分类层级必须在 1 至 "
                    + VendorCategoryConstants.MAX_LEVEL + " 级之间");
        }
    }

    public static void validateCode(String code) {
        if (code == null || code.trim().isEmpty()) {
            throw new ServiceException("分类编码不能为空");
        }
        if (code.trim().length() > VendorCategoryConstants.CATEGORY_CODE_MAX_LENGTH) {
            throw new ServiceException("分类编码超长，最多 "
                    + VendorCategoryConstants.CATEGORY_CODE_MAX_LENGTH + " 字符");
        }
    }

    public static void validateName(String name) {
        if (name == null || name.trim().isEmpty()) {
            throw new ServiceException("分类名称不能为空");
        }
        if (name.trim().length() > VendorCategoryConstants.CATEGORY_NAME_MAX_LENGTH) {
            throw new ServiceException("分类名称超长，最多 "
                    + VendorCategoryConstants.CATEGORY_NAME_MAX_LENGTH + " 字符");
        }
    }

    /** 根节点路径：`/{id}`。 */
    public static String buildRootPath(Long id) {
        requireId(id);
        return VendorCategoryConstants.PATH_SEPARATOR + id;
    }

    /** 子节点路径：`{parentPath}/{id}`。 */
    public static String buildChildPath(String parentPath, Long id) {
        requireId(id);
        if (parentPath == null || parentPath.isEmpty()) {
            throw new ServiceException("父分类路径为空，拒绝生成子分类路径");
        }
        String path = parentPath + VendorCategoryConstants.PATH_SEPARATOR + id;
        if (path.length() > VendorCategoryConstants.CATEGORY_PATH_MAX_LENGTH) {
            throw new ServiceException("分类路径超长，已经超过 "
                    + VendorCategoryConstants.CATEGORY_PATH_MAX_LENGTH + " 字符");
        }
        return path;
    }

    /** 路径段数即层级。 */
    public static int levelOfPath(String path) {
        if (path == null || path.isEmpty()) {
            throw new ServiceException("分类路径为空，无法计算层级");
        }
        int level = 0;
        for (String segment : path.split(VendorCategoryConstants.PATH_SEPARATOR)) {
            if (!segment.isEmpty()) {
                level++;
            }
        }
        return level;
    }

    /**
     * 是否同一节点或其后代。
     *
     * <p>移动校验用：把 A 挂到 A 的后代下面会形成环，之后任何递归都会栈溢出。
     * 用字符串前缀比对时**必须补分隔符**，否则 `/1/10` 会被判成 `/1/1` 的后代。
     */
    public static boolean isSameOrDescendant(String path, String ancestorPath) {
        if (path == null || ancestorPath == null) {
            return false;
        }
        return path.equals(ancestorPath)
                || path.startsWith(ancestorPath + VendorCategoryConstants.PATH_SEPARATOR);
    }

    /**
     * 移动子树时的路径重写：把 `oldPrefix` 换成 `newPrefix`。
     *
     * @return 自身或后代的新路径；不匹配时返回 null（调用方跳过）
     */
    public static String rewritePath(String path, String oldPrefix, String newPrefix) {
        if (path == null || oldPrefix == null || newPrefix == null) {
            return null;
        }
        if (!isSameOrDescendant(path, oldPrefix)) {
            return null;
        }
        String rewritten = newPrefix + path.substring(oldPrefix.length());
        if (rewritten.length() > VendorCategoryConstants.CATEGORY_PATH_MAX_LENGTH) {
            throw new ServiceException("移动后路径超长，超过 "
                    + VendorCategoryConstants.CATEGORY_PATH_MAX_LENGTH + " 字符");
        }
        return rewritten;
    }

    /**
     * 移动校验：目标父节点不能是自己或自己的后代，且移动后最深后代不能超过 5 级。
     *
     * @param movingPath      被移动节点的当前路径
     * @param targetParentPath 目标父节点路径（移到根传 null）
     * @param subtreeMaxLevel 被移动子树内最深的层级（没有子节点时等于自身层级）
     */
    public static void validateMove(String movingPath, String targetParentPath, int subtreeMaxLevel) {
        if (targetParentPath != null && isSameOrDescendant(targetParentPath, movingPath)) {
            throw new ServiceException("不能把分类移动到自身或自己的子分类下");
        }
        int targetLevel = targetParentPath == null
                ? 1 : levelOfPath(targetParentPath) + 1;
        int movingLevel = levelOfPath(movingPath);
        int levelDiff = targetLevel - movingLevel;
        int newMaxLevel = subtreeMaxLevel + levelDiff;
        if (newMaxLevel > VendorCategoryConstants.MAX_LEVEL) {
            throw new ServiceException("移动后最深层级为 " + newMaxLevel
                    + " 级，超过上限 " + VendorCategoryConstants.MAX_LEVEL + " 级");
        }
    }

    private static void requireId(Long id) {
        if (id == null || id <= 0L) {
            throw new ServiceException("分类ID不合法");
        }
    }
}
