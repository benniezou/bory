package com.bory.weaver.pojo.eb.params.datasetv2;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * E2/E3 datas 动态结构构造辅助（字段名均来自 E10 文档示例，不凭经验构造）。
 *
 * <p>主表与明细表是动态 dataKey k-v 容器，因此用 Map 承载；本类只提供文档中出现过的
 * 键名：mainTable、detail+明细表顺序、classification、classificationExpire。</p>
 */
public final class E10FormDatas
{
    private E10FormDatas()
    {
    }

    /** 构造一个含主表的数据项 */
    public static Map<String, Object> item(Map<String, Object> mainTable)
    {
        Map<String, Object> item = new LinkedHashMap<String, Object>();
        item.put("mainTable", mainTable);
        return item;
    }

    /** 追加明细表（detail1 代表明细表1，detail2 代表明细表2） */
    public static Map<String, Object> withDetail(Map<String, Object> item, int order,
                                                 List<Map<String, Object>> rows)
    {
        item.put("detail" + order, rows);
        return item;
    }

    /** 追加密级字段（weaver-ebuilder-form 1.18.0，未传以当前操作人默认值处理） */
    public static Map<String, Object> withClassification(Map<String, Object> item,
                                                         Integer classification,
                                                         String classificationExpire)
    {
        if (classification != null)
        {
            item.put("classification", classification);
        }
        if (classificationExpire != null)
        {
            item.put("classificationExpire", classificationExpire);
        }
        return item;
    }

    /** 以 dataKey/value 交替参数构造主表或明细行 */
    public static Map<String, Object> kvs(Object... keyValues)
    {
        Map<String, Object> map = new LinkedHashMap<String, Object>();
        for (int i = 0; i + 1 < keyValues.length; i += 2)
        {
            map.put(String.valueOf(keyValues[i]), keyValues[i + 1]);
        }
        return map;
    }
}
