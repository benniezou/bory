package com.bory.dataproc.outbound.exec;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Map;

/**
 * 确定性 JSON 序列化器 —— HMAC 能不能过，取决于这个类而不是签名算法。
 *
 * <p>根因：签名发生在拦截器阶段，而 JSON 序列化发生在消息转换器里、拦截器之后。
 * 只要签名时用的是 {@code body.toString()}（{@code {key=val}}），真正发出去的是
 * {@code {"key":"val"}}，对端必然验签失败，而且只在联调时才暴露。
 * 正确做法只有一条：<b>先序列化成字节，再在字节上签名，然后把同一份字节发出去</b>。
 *
 * <p>这个 mapper 只给签名/落库快照用，<b>不要</b>注册到全局 ObjectMapper：
 * Map 排序会改变所有对外接口的 JSON 形态。
 *
 * <p>Jackson 3（Spring Boot 4 默认）：包名 {@code tools.jackson.*}；
 * {@code WRITE_DATES_AS_TIMESTAMPS} 在 3.x 已删除（默认就是 ISO-8601），不要照抄 2.x 配置。
 *
 * @author bory
 */
public final class CanonicalJson
{
    private static final TypeReference<Map<String, String>> STRING_MAP = new TypeReference<>() {};
    private static final TypeReference<Map<String, Object>> OBJECT_MAP = new TypeReference<>() {};

    private final JsonMapper mapper;

    public CanonicalJson()
    {
        this.mapper = JsonMapper.builder()
                .configure(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS, true)
                .configure(SerializationFeature.INDENT_OUTPUT, false)
                .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)
                .build();
    }

    /** 序列化成「将要发送的那份字节」。String / byte[] 视为调用方已定稿的原文，不再二次包裹 */
    public byte[] toBytes(Object body)
    {
        if (body == null)
        {
            return new byte[0];
        }
        if (body instanceof byte[] raw)
        {
            return raw;
        }
        if (body instanceof String s)
        {
            return s.getBytes(StandardCharsets.UTF_8);
        }
        return mapper.writeValueAsBytes(body);
    }

    public String toJson(Object value)
    {
        return value == null ? null : new String(toBytes(value), StandardCharsets.UTF_8);
    }

    /** 签名与对账的基准：发送字节的 sha256 */
    public String toSha256Hex(Object body)
    {
        return sha256Hex(toBytes(body));
    }

    /** 解析失败必须抛出去：静默返回空 Map 等于发出一个没有签名、没有参数的请求 */
    public Map<String, String> toStringMap(String json)
    {
        if (json == null || json.isBlank())
        {
            return Map.of();
        }
        return mapper.readValue(json, STRING_MAP);
    }

    public Map<String, Object> toObjectMap(String json)
    {
        if (json == null || json.isBlank())
        {
            return null;
        }
        return mapper.readValue(json, OBJECT_MAP);
    }

    public static String sha256Hex(byte[] bytes)
    {
        try
        {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(bytes));
        }
        catch (Exception e)
        {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }
}
