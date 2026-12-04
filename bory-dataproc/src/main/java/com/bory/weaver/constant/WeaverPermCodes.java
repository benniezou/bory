package com.bory.weaver.constant;

/**
 * 系统集成域权限码。
 *
 * <p>格式 {@code weaver:实体:动作}，动作为 list|query|add|edit|remove。
 * 控制器里的 {@code @PreAuthorize("@ss.hasPermi('…')")} 一律写字面量，不用本类拼接——
 * 权限覆盖检查是对源码文本做正则提取，拼常量会提出 0 个端点。本类只给菜单种子与前端引用对照。</p>
 *
 * @author bory
 */
public final class WeaverPermCodes
{
    private WeaverPermCodes() { }

    /** 泛微接口令牌登记 */
    public static final String API_TOKEN_LIST = "weaver:apiToken:list";
    public static final String API_TOKEN_QUERY = "weaver:apiToken:query";
    public static final String API_TOKEN_ADD = "weaver:apiToken:add";
    public static final String API_TOKEN_EDIT = "weaver:apiToken:edit";
    public static final String API_TOKEN_REMOVE = "weaver:apiToken:remove";
}
