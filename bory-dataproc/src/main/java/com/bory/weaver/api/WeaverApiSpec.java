package com.bory.weaver.api;

/**
 * 一条泛微服务端 API 的目录项。
 *
 * @param category  模块分类（{@link WeaverApiPaths} 嵌套类简名：{@code SsoOAuth2}、{@code Hrm}、{@code Ebuilder}）
 * @param name      常量名（SCREAMING_SNAKE）
 * @param path      纯路径，以 {@code /} 开头，不含查询串与 {@code %s} 占位符
 * @param prefixKind 所属前缀体系
 * @param queryHint 被剥离的查询参数提示，无则空串
 * @author bory
 */
public record WeaverApiSpec(String category, String name, String path,
                            WeaverApiPaths.PrefixKind prefixKind, String queryHint)
{
    public WeaverApiSpec
    {
        if (path == null || !path.startsWith("/") || path.indexOf('?') >= 0
                || path.contains("%") || path.contains(" ") || path.contains("//"))
        {
            throw new IllegalArgumentException("非法的泛微 API 路径: " + path);
        }
        if (category == null || name == null || prefixKind == null)
        {
            throw new IllegalArgumentException("目录项字段不完整: " + path);
        }
        if (!prefixKind.equals(WeaverApiPaths.prefixKindOf(path)))
        {
            throw new IllegalArgumentException("前缀体系与路径不匹配: " + path);
        }
        queryHint = queryHint == null ? "" : queryHint;
    }

    /** 目录层 E10 风格归一路径（见 {@link WeaverApiPaths#e10Absolute(String)}，非官方接口）。 */
    public String e10AbsolutePath()
    {
        return WeaverApiPaths.e10Absolute(path);
    }

    /** 是否已有 E10 官方文档支撑；目录内 16 条均为 true，未知路径返回 false。 */
    public boolean e10Documented()
    {
        return WeaverApiPaths.isE10Documented(path);
    }

    /** 该路径固化的 HTTP method（按代码真实调用反查，见 {@link WeaverApiPaths#methodOf(String)}）。 */
    public WeaverApiPaths.HttpMethod method()
    {
        return WeaverApiPaths.methodOf(path);
    }
}
