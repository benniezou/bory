package com.bory.weaver.pojo.eb.res.datasetv2;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

import com.bory.common.exception.ServiceException;

import tools.jackson.databind.JsonNode;

/**
 * E10 ebuilder 数据集 v2 统一返回包装（E1–E5 共用）。
 *
 * <p>结构：顶层 message.{code,msg} 为请求级状态；data.datajson.status 为业务操作结果；
 * 成功时返回 datas（E1 为总数数字、E5 为数据详情数组）或 dataIds
 * （E2/E3 为 List、E4 为逗号分隔 String）；失败时 data.datajson.message 给出业务异常信息。</p>
 *
 * <p>⚠️ E4 失败实例证明 message.code 仍为 "0"/msg 仍为 "success" 时业务可失败，
 * 因此业务成功必须以 data.datajson.status 为准，不能只看顶层 message.code。</p>
 *
 * <p>B4-4 起底层树为 Jackson {@link JsonNode}（原 fastjson2 JSONObject，语义逐方法对齐）。</p>
 */
public class E10FormDataResult implements Serializable
{
    private static final long serialVersionUID = 1L;

    private final JsonNode raw;

    public E10FormDataResult(JsonNode raw)
    {
        this.raw = raw;
    }

    public JsonNode getRaw()
    {
        return raw;
    }

    /** 顶层 message 对象（请求级状态），缺失或 null 返回 null */
    public JsonNode getMessage()
    {
        return child(raw, "message");
    }

    public String getRequestCode()
    {
        JsonNode message = getMessage();
        return message == null ? null : text(message, "code");
    }

    public String getRequestMsg()
    {
        JsonNode message = getMessage();
        return message == null ? null : text(message, "msg");
    }

    /** data.datajson（业务结果） */
    public JsonNode getDataJson()
    {
        JsonNode data = child(raw, "data");
        return data == null ? null : child(data, "datajson");
    }

    /** 业务成功判定：data.datajson.status 为 true（兼容布尔与 "true" 字符串） */
    public boolean isSuccess()
    {
        JsonNode dataJson = getDataJson();
        if (dataJson == null)
        {
            return false;
        }
        JsonNode status = dataJson.get("status");
        if (status == null || status.isNull())
        {
            return false;
        }
        return status.isBoolean() ? status.asBoolean() : "true".equalsIgnoreCase(status.asString());
    }

    /** 业务状态文本：data.datajson.status 缺失或为 null 返回 null；其余节点返回字面文本 */
    public String getStatusText()
    {
        JsonNode dataJson = getDataJson();
        if (dataJson == null)
        {
            return null;
        }
        JsonNode status = dataJson.get("status");
        return status == null || status.isNull() ? null : status.asString();
    }

    /** 失败时的业务异常信息（data.datajson.message） */
    public String getErrorMessage()
    {
        JsonNode dataJson = getDataJson();
        return dataJson == null ? null : text(dataJson, "message");
    }

    /**
     * E5 数据详情列表（data.datajson.datas 为数组，每项含 mainTable 与 detailN）。
     * E1 的 datas 是数字，此处返回空列表；E1 应改用 {@link #getCount()}。
     */
    public List<JsonNode> getDataList()
    {
        List<JsonNode> list = new ArrayList<JsonNode>();
        JsonNode dataJson = getDataJson();
        JsonNode datas = dataJson == null ? null : dataJson.get("datas");
        if (datas != null && datas.isArray())
        {
            for (JsonNode item : datas)
            {
                if (item.isObject())
                {
                    list.add(item);
                }
            }
        }
        return list;
    }

    /** E5 明细表数据：detail1/detail2… 对应明细表顺序，元素为对象节点（dataKey → FieldValue） */
    public List<JsonNode> getDetailList(JsonNode data, int detailNo)
    {
        List<JsonNode> list = new ArrayList<JsonNode>();
        if (data == null)
        {
            return list;
        }
        JsonNode value = data.get("detail" + detailNo);
        if (value != null && value.isArray())
        {
            for (JsonNode item : value)
            {
                if (item.isObject())
                {
                    list.add(item);
                }
            }
        }
        return list;
    }

    /** E5 按 dataKey 取字段值（mainTable 或明细表行均可；兼容单对象与数组两种 FieldValue 形态） */
    public List<E10FieldValue> getFieldValues(JsonNode container, String dataKey)
    {
        return container == null ? new ArrayList<E10FieldValue>()
                : E10FieldValue.parse(container.get(dataKey));
    }

    /** E1 数据总数（datas 示例为数字 12，文档标 String，两种都兼容；E5 的 datas 为数组时返回 null） */
    public Integer getCount()
    {
        JsonNode dataJson = getDataJson();
        if (dataJson == null)
        {
            return null;
        }
        JsonNode value = dataJson.get("datas");
        if (value == null || value.isNull() || value.isArray())
        {
            return null;
        }
        if (value.isNumber())
        {
            return value.asInt();
        }
        try
        {
            return Integer.valueOf(value.asString());
        }
        catch (NumberFormatException e)
        {
            return null;
        }
    }

    /** 原始 dataIds：E2/E3 为数组节点，E4 为逗号分隔字符串节点；缺失或 null 返回 null */
    public JsonNode getDataIds()
    {
        JsonNode dataJson = getDataJson();
        return dataJson == null ? null : child(dataJson, "dataIds");
    }

    /** 统一成 id 字符串列表（兼容数组与逗号分隔 String） */
    public List<String> getDataIdList()
    {
        List<String> ids = new ArrayList<String>();
        JsonNode value = getDataIds();
        if (value == null)
        {
            return ids;
        }
        if (value.isArray())
        {
            for (JsonNode item : value)
            {
                ids.add(item.asString());
            }
        }
        else
        {
            for (String part : value.asString().split(","))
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

    /** 取子对象节点；缺失或 JSON null 返回 null（对齐原 fastjson2 getJSONObject 语义） */
    private static JsonNode child(JsonNode node, String key)
    {
        if (node == null)
        {
            return null;
        }
        JsonNode child = node.get(key);
        return child == null || child.isNull() ? null : child;
    }

    /** 取字符串值；缺失或 JSON null 返回 null；其余节点取字面文本（对齐原 getString 语义） */
    private static String text(JsonNode node, String key)
    {
        JsonNode child = node.get(key);
        return child == null || child.isNull() ? null : child.asString();
    }
}
