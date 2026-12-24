package com.bory.weaver.pojo.eb.res.datasetv2;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import com.bory.common.exception.ServiceException;

/**
 * E10 ebuilder 数据集 v2 统一返回包装（E1–E5 共用）。
 *
 * <p>结构：顶层 message.{code,msg} 为请求级状态；data.datajson.status 为业务操作结果；
 * 成功时返回 datas（E1 为总数数字、E5 为数据详情数组）或 dataIds
 * （E2/E3 为 List、E4 为逗号分隔 String）；失败时 data.datajson.message 给出业务异常信息。</p>
 *
 * <p>⚠️ E4 失败实例证明 message.code 仍为 "0"/msg 仍为 "success" 时业务可失败，
 * 因此业务成功必须以 data.datajson.status 为准，不能只看顶层 message.code。</p>
 */
public class E10FormDataResult implements Serializable
{
    private static final long serialVersionUID = 1L;

    private final JSONObject raw;

    public E10FormDataResult(JSONObject raw)
    {
        this.raw = raw;
    }

    public JSONObject getRaw()
    {
        return raw;
    }

    /** 顶层 message 对象（请求级状态） */
    public JSONObject getMessage()
    {
        return raw == null ? null : raw.getJSONObject("message");
    }

    public String getRequestCode()
    {
        JSONObject message = getMessage();
        return message == null ? null : message.getString("code");
    }

    public String getRequestMsg()
    {
        JSONObject message = getMessage();
        return message == null ? null : message.getString("msg");
    }

    /** data.datajson（业务结果） */
    public JSONObject getDataJson()
    {
        if (raw == null)
        {
            return null;
        }
        JSONObject data = raw.getJSONObject("data");
        return data == null ? null : data.getJSONObject("datajson");
    }

    /** 业务成功判定：data.datajson.status 为 true（兼容布尔与 "true" 字符串） */
    public boolean isSuccess()
    {
        JSONObject dataJson = getDataJson();
        if (dataJson == null)
        {
            return false;
        }
        Object status = dataJson.get("status");
        return Boolean.TRUE.equals(status) || "true".equalsIgnoreCase(String.valueOf(status));
    }

    public String getStatusText()
    {
        JSONObject dataJson = getDataJson();
        return dataJson == null ? null : String.valueOf(dataJson.get("status"));
    }

    /** 失败时的业务异常信息（data.datajson.message） */
    public String getErrorMessage()
    {
        JSONObject dataJson = getDataJson();
        return dataJson == null ? null : dataJson.getString("message");
    }

    /**
     * E5 数据详情列表（data.datajson.datas 为数组，每项含 mainTable 与 detailN）。
     * E1 的 datas 是数字，此处返回空列表；E1 应改用 {@link #getCount()}。
     */
    public List<JSONObject> getDataList()
    {
        List<JSONObject> list = new ArrayList<JSONObject>();
        JSONObject dataJson = getDataJson();
        Object value = dataJson == null ? null : dataJson.get("datas");
        if (value instanceof JSONArray)
        {
            for (Object item : (JSONArray) value)
            {
                if (item instanceof JSONObject)
                {
                    list.add((JSONObject) item);
                }
            }
        }
        else if (value instanceof List)
        {
            for (Object item : (List<?>) value)
            {
                if (item instanceof JSONObject)
                {
                    list.add((JSONObject) item);
                }
            }
        }
        return list;
    }

    /** E5 明细表数据：detail1/detail2… 对应明细表顺序，元素为 Map（dataKey → FieldValue） */
    public List<JSONObject> getDetailList(JSONObject data, int detailNo)
    {
        List<JSONObject> list = new ArrayList<JSONObject>();
        if (data == null)
        {
            return list;
        }
        Object value = data.get("detail" + detailNo);
        if (value instanceof JSONArray)
        {
            for (Object item : (JSONArray) value)
            {
                if (item instanceof JSONObject)
                {
                    list.add((JSONObject) item);
                }
            }
        }
        return list;
    }

    /** E5 按 dataKey 取字段值（mainTable 或明细表行均可；兼容单对象与数组两种 FieldValue 形态） */
    public List<E10FieldValue> getFieldValues(JSONObject container, String dataKey)
    {
        return container == null ? new ArrayList<E10FieldValue>()
                : E10FieldValue.parse(container.get(dataKey));
    }

    /** E1 数据总数（datas 示例为数字 12，文档标 String，两种都兼容；E5 的 datas 为数组时返回 null） */
    public Integer getCount()
    {
        JSONObject dataJson = getDataJson();
        if (dataJson == null || dataJson.get("datas") == null)
        {
            return null;
        }
        Object value = dataJson.get("datas");
        if (value instanceof Number)
        {
            return ((Number) value).intValue();
        }
        try
        {
            return Integer.valueOf(String.valueOf(value));
        }
        catch (NumberFormatException e)
        {
            return null;
        }
    }

    /** 原始 dataIds：E2/E3 为 List，E4 为逗号分隔 String */
    public Object getDataIds()
    {
        JSONObject dataJson = getDataJson();
        return dataJson == null ? null : dataJson.get("dataIds");
    }

    /** 统一成 id 字符串列表（兼容 List 与逗号分隔 String） */
    public List<String> getDataIdList()
    {
        List<String> ids = new ArrayList<String>();
        Object value = getDataIds();
        if (value instanceof JSONArray)
        {
            for (Object item : (JSONArray) value)
            {
                ids.add(String.valueOf(item));
            }
        }
        else if (value instanceof List)
        {
            for (Object item : (List<?>) value)
            {
                ids.add(String.valueOf(item));
            }
        }
        else if (value != null)
        {
            for (String part : String.valueOf(value).split(","))
            {
                if (!part.trim().isEmpty())
                {
                    ids.add(part.trim());
                }
            }
        }
        return ids;
    }

    /** 业务失败时抛出可读异常，供调用方显式使用 */
    public void requireSuccess(String apiName)
    {
        if (!isSuccess())
        {
            String message = getErrorMessage();
            throw new ServiceException(apiName + "失败：" + (message == null ? "E10 返回 status=false" : message));
        }
    }
}
