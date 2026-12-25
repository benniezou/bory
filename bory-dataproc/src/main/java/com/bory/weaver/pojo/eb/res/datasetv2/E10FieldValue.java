package com.bory.weaver.pojo.eb.res.datasetv2;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

import tools.jackson.databind.JsonNode;

/**
 * E5 getDataById 返回的「表单数据返回字段值（FieldValue）」结构。
 *
 * <p>字段名全部取自 E10 接口文档《获取数据详情》的「表单数据返回字段值(FieldValue)说明」
 * 与返回示例，未凭经验构造字段。dataKey 由表单配置决定，客户端不硬编码任何 dataKey；
 * mainTable 与 detailN 内每个 dataKey 的值既可能是单个 FieldValue 对象（如 Text/NumberComponent），
 * 也可能是 FieldValue 数组（如 Employee/RadioBox/City），用 {@link #parse(JsonNode)} 统一处理。</p>
 *
 * <p>B4-4 起底层树为 Jackson {@link JsonNode}（原 fastjson2 JSONObject）。</p>
 */
public class E10FieldValue implements Serializable
{
    private static final long serialVersionUID = 1L;

    private final JsonNode raw;

    public E10FieldValue(JsonNode raw)
    {
        this.raw = raw;
    }

    public JsonNode getRaw()
    {
        return raw;
    }

    /** 字段 id（示例为超长数字，按字符串读取避免精度丢失） */
    public String getFieldId()
    {
        return text("fieldId");
    }

    /** 字段类型（如 Text、NumberComponent、Employee、RadioBox、City、Ebuilder…） */
    public String getFieldType()
    {
        return text("fieldType");
    }

    /** 主表/明细表标量字段值 */
    public String getFieldValue()
    {
        return text("fieldValue");
    }

    /** 富文本等字段的文本值（见示例 duoxwb1；文档说明表未列，按示例保留） */
    public String getFieldTextValue()
    {
        return text("fieldTextValue");
    }

    /** 选择框/浏览框类型字段的数据库存储值（多值逗号/分号分隔，原样保留） */
    public String getFieldOptionId()
    {
        return text("fieldOptionId");
    }

    /** 选择框/浏览框类型字段的回显值 */
    public String getFieldOptionName()
    {
        return text("fieldOptionName");
    }

    /** 人员/组织范围属性（见示例 EmployeeShare/EmployeeScope/EmployeeOrganization；文档说明表未列） */
    public String getAttribute()
    {
        return text("attribute");
    }

    /** 明细表行序号 */
    public Long getDataIndex()
    {
        if (raw == null)
        {
            return null;
        }
        JsonNode value = raw.get("dataIndex");
        return value == null || value.isNull() ? null : value.asLong();
    }

    /** 明细表 id（示例为超长数字，按字符串读取） */
    public String getSubFormId()
    {
        return text("subFormId");
    }

    /** 把某个 dataKey 对应的值（对象节点或数组节点）统一解析为 FieldValue 列表 */
    public static List<E10FieldValue> parse(JsonNode value)
    {
        List<E10FieldValue> values = new ArrayList<E10FieldValue>();
        if (value == null || value.isNull())
        {
            return values;
        }
        if (value.isArray())
        {
            for (JsonNode item : value)
            {
                if (item.isObject())
                {
                    values.add(new E10FieldValue(item));
                }
            }
        }
        else if (value.isObject())
        {
            values.add(new E10FieldValue(value));
        }
        return values;
    }

    /** 原 getString 语义：数字/布尔取字面文本，缺失或 null 返回 null */
    private String text(String key)
    {
        if (raw == null)
        {
            return null;
        }
        JsonNode value = raw.get(key);
        return value == null || value.isNull() ? null : value.asString();
    }
}
