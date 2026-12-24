package com.bory.wecom.api;

/**
 * 一条企业微信服务端 API 的目录项。
 *
 * @param category 官方功能分类（嵌套类简名，如 {@code Oa}、{@code ExternalContact}）
 * @param name     常量名（SCREAMING_SNAKE，与官方 SDK 命名一致）
 * @param path     纯路径，以 {@code /cgi-bin/} 开头且不含查询串
 * @author bory
 */
public record WecomApiSpec(String category, String name, String path)
{
    public WecomApiSpec
    {
        if (path == null || !path.startsWith("/cgi-bin/") || path.indexOf('?') >= 0)
        {
            throw new IllegalArgumentException("非法的企业微信 API 路径: " + path);
        }
    }
}
