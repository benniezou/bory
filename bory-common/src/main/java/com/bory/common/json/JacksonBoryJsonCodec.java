package com.bory.common.json;

import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.DatabindException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * 基于 Jackson 3 的 {@link BoryJsonCodec} 实现。
 *
 * <p>读取与转换使用 Spring 管理的 mapper，与 Web 层规则一致；
 * 输出使用另一个只省略 null 字段的 mapper。</p>
 *
 * @author bory
 */
public final class JacksonBoryJsonCodec implements BoryJsonCodec
{
    private final JsonMapper reader;

    private final JsonMapper writer;

    /**
     * 构造编解码器。
     *
     * @param reader 读取与转换使用的 mapper
     * @param writer 输出使用的 mapper
     */
    public JacksonBoryJsonCodec(JsonMapper reader, JsonMapper writer)
    {
        this.reader = reader;
        this.writer = writer;
    }

    @Override
    public String toJson(Object value)
    {
        try
        {
            return writer.writeValueAsString(value);
        }
        catch (JacksonException e)
        {
            throw new BoryJsonException("serialize", value == null ? null : value.getClass(), null, e);
        }
    }

    @Override
    public <T> T fromJson(String json, Class<T> targetType)
    {
        if (isBlank(json))
        {
            return null;
        }
        try
        {
            return reader.readValue(json, targetType);
        }
        catch (JacksonException e)
        {
            throw new BoryJsonException("deserialize", targetType, pathOf(e), e);
        }
    }

    @Override
    public <T> T fromJson(String json, TypeReference<T> targetType)
    {
        if (isBlank(json))
        {
            return null;
        }
        try
        {
            return reader.readValue(json, targetType);
        }
        catch (JacksonException e)
        {
            throw new BoryJsonException("deserialize", null, pathOf(e), e);
        }
    }

    @Override
    public <T> T convert(Object source, Class<T> targetType)
    {
        try
        {
            return reader.convertValue(source, targetType);
        }
        catch (JacksonException | IllegalArgumentException e)
        {
            throw new BoryJsonException("convert", targetType, pathOf(e), e);
        }
    }

    @Override
    public <T> T convert(Object source, TypeReference<T> targetType)
    {
        try
        {
            return reader.convertValue(source, targetType);
        }
        catch (JacksonException | IllegalArgumentException e)
        {
            throw new BoryJsonException("convert", null, pathOf(e), e);
        }
    }

    @Override
    public JsonNode readTree(String json)
    {
        if (isBlank(json))
        {
            return null;
        }
        try
        {
            return reader.readTree(json);
        }
        catch (JacksonException e)
        {
            throw new BoryJsonException("deserialize", JsonNode.class, null, e);
        }
    }

    @Override
    public boolean isValid(String json)
    {
        if (isBlank(json))
        {
            return false;
        }
        try
        {
            reader.readTree(json);
            return true;
        }
        catch (JacksonException e)
        {
            return false;
        }
    }

    private static boolean isBlank(String text)
    {
        return text == null || text.isBlank();
    }

    private static String pathOf(Throwable cause)
    {
        if (cause instanceof DatabindException databindException)
        {
            return databindException.getPathReference();
        }
        return null;
    }
}
