package com.bory.weaver.http;

import com.bory.common.exception.ServiceException;
import com.bory.common.json.BoryJson;
import com.bory.common.json.BoryJsonException;
import com.bory.common.utils.StringUtils;

import tools.jackson.databind.JsonNode;

/**
 * E10 HTTP 响应统一 JSON 判据：空响应、非法 JSON、null body 均按调用失败抛出 ServiceException。
 *
 * <p>B4-4 起解析走 {@code BoryJson.wire()}（fastjson2→Jackson3），非法 JSON 的 cause 为
 * {@link BoryJsonException}（其 cause 保留原始流解析异常）。</p>
 */
public final class E10JsonParser
{
    private E10JsonParser()
    {
    }

    public static JsonNode parseE10Json(String resJson, String apiName)
    {
        if (StringUtils.isBlank(resJson))
        {
            throw new ServiceException(apiName + "调用失败：无响应或返回为空");
        }
        JsonNode body;
        try
        {
            body = BoryJson.wire().readTree(resJson);
        }
        catch (BoryJsonException e)
        {
            throw new ServiceException(apiName + "调用失败：返回不是合法 JSON", e);
        }
        if (body == null || !body.isObject())
        {
            throw new ServiceException(apiName + "调用失败：返回不是合法 JSON 对象");
        }
        return body;
    }

    /** 判据通过后整包转换为业务类型（等价原 parseE10Json(...).toJavaObject(type)） */
    public static <T> T parseE10Json(String resJson, String apiName, Class<T> type)
    {
        return BoryJson.wire().convert(parseE10Json(resJson, apiName), type);
    }
}
