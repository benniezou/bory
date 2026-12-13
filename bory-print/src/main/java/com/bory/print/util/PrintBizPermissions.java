package com.bory.print.util;

import java.util.Map;

/**
 * 业务打印来源单据读权限映射（P4-054 / D-054）
 * <p>
 * bizType 与来源单据查询权限的对应关系集中登记；未登记的 bizType（通用/标签类打印）
 * 不做来源单据校验。新增业务打印接入时必须在此登记对应 query 权限。
 * </p>
 *
 * @author bory
 */
public final class PrintBizPermissions
{
    private static final Map<String, String> QUERY_PERMISSIONS = Map.of(
            "PURCHASE_ORDER", "purchase:order:query");

    private PrintBizPermissions()
    {
    }

    /**
     * 取业务类型对应的来源单据查询权限
     *
     * @param bizType 业务类型
     * @return 权限串；未登记返回 null
     */
    public static String queryPermission(String bizType)
    {
        return bizType == null ? null : QUERY_PERMISSIONS.get(bizType);
    }
}
