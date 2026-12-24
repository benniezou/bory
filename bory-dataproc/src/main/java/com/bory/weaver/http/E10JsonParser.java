package com.bory.weaver.http;

import com.alibaba.fastjson2.JSONException;
import com.alibaba.fastjson2.JSONObject;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;

/**
 * E10 HTTP 响应统一 JSON 判据：空响应、非法 JSON、null body 均按调用失败抛出 ServiceException。
 */
public final class E10JsonParser
{
    private E10JsonParser()
    {
    }

    public static JSONObject parseE10Json(String resJson, String apiName)
    {
        if (StringUtils.isBlank(resJson))
        {
            throw new ServiceException(apiName + "调用失败：无响应或返回为空");
        }
        JSONObject body;
        try
        {
            body = JSONObject.parseObject(resJson);
        }
        catch (JSONException e)
        {
            throw new ServiceException(apiName + "调用失败：返回不是合法 JSON", e);
        }
        if (body == null)
        {
            throw new ServiceException(apiName + "调用失败：返回不是合法 JSON 对象");
        }
        return body;
    }
}
