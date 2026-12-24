package com.bory.weaver.http;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.alibaba.fastjson2.JSON;
import com.bory.common.json.BoryJson;
import com.bory.weaver.pojo.dept.params.DeptSyncData;
import com.bory.weaver.pojo.dept.params.DeptSyncRequest;
import com.bory.weaver.pojo.eb.params.datasetv2.E10ConditionOperation;
import com.bory.weaver.pojo.eb.params.datasetv2.E10FormDatasetRequest;

import tools.jackson.databind.JsonNode;

/**
 * fastjson2迁移 B4-0：泛微请求体 wire 序列化的黄金夹具。
 *
 * <p>判据：对端（E10）按字节接收请求体，迁移前后必须等价。
 * Map 夹具（Eb 与 Esb 系列六处调用点的真实形状）断言与 {@code JSON.toJSONString}（fastjson2 默认，
 * 即原 {@code JSONObject.toJSONString} 路径）**逐字节相等**；POJO 夹具不断言字节——fastjson2
 * bean 字段序为字母序、Jackson 为声明序（B4-0 偏差登记），改断言树等价 + 契约键名
 * （{@code access_token} 双注解）+ null 跳过语义。</p>
 */
class E10WireJsonGoldenTest
{
    private String wire(Object value)
    {
        return BoryJson.wire().toJson(value);
    }

    private String legacy(Object value)
    {
        return JSON.toJSONString(value);
    }

    @Test
    void linkedHashMapIsByteExactWithFastjson2()
    {
        Map<String, Object> paramMap = new LinkedHashMap<>();
        paramMap.put("access_token", "TGT-abc");
        paramMap.put("userid", "1001");
        paramMap.put("disporder", 12);
        paramMap.put("longId", 1234567890123456789L);
        paramMap.put("flag", true);
        paramMap.put("skippedNull", null);
        Map<String, Object> nested = new LinkedHashMap<>();
        nested.put("k", "v");
        nested.put("n", null);
        paramMap.put("nested", nested);
        List<Object> list = new ArrayList<>();
        list.add("a");
        list.add(null);
        list.add(3);
        paramMap.put("list", list);

        assertEquals(legacy(paramMap), wire(paramMap), "Map 请求体字节漂移: " + wire(paramMap));
        assertFalse(wire(paramMap).contains("skippedNull"), "null 键必须省略（对齐 fastjson2 默认）");
    }

    @Test
    void hashMapIsByteExactWithFastjson2()
    {
        Map<String, Object> paramMap = new HashMap<>();
        paramMap.put("access_token", "TGT-abc");
        paramMap.put("objId", "88");
        paramMap.put("isReturnDetail", "0");
        paramMap.put("condition", null);

        assertEquals(legacy(paramMap), wire(paramMap), "HashMap 迭代序两侧一致，必须逐字节相等");
    }

    @Test
    void dateSerializedWithFastjson2Pattern()
    {
        Map<String, Object> paramMap = new LinkedHashMap<>();
        // 2026-12-25 08:30:15 本地时区
        paramMap.put("createdate", new Date(1766622615000L));

        assertEquals(legacy(paramMap), wire(paramMap),
                "java.util.Date 必须沿用 fastjson2 的 yyyy-MM-dd HH:mm:ss 形态");
        assertTrue(wire(paramMap).matches("\\{\"createdate\":\"\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2}\"}"),
                "日期形态非对端契约: " + wire(paramMap));
    }

    @Test
    void deptSyncRequestEmitsAccessTokenKeyAndTreeEqualsFastjson2()
    {
        DeptSyncRequest request = new DeptSyncRequest();
        request.setAccessToken("TGT-xyz");
        DeptSyncData data = new DeptSyncData();
        data.setName("生产部");
        data.setCode("SC");
        data.setDisporder(5);
        data.setParent(null);
        List<DeptSyncData> datas = new ArrayList<>();
        datas.add(data);
        request.setData(datas);

        String json = wire(request);
        assertTrue(json.contains("\"access_token\":\"TGT-xyz\""), "双注解未生效: " + json);
        assertFalse(json.contains("\"accessToken\""), "camelCase 泄漏到对端契约: " + json);
        assertFalse(json.contains("dataRule"), "null 字段必须省略");

        JsonNode legacyTree = BoryJson.wire().readTree(legacy(request));
        JsonNode wireTree = BoryJson.wire().readTree(json);
        assertEquals(legacyTree, wireTree, "POJO 树等价被破坏（字段序差异外）");
    }

    @Test
    void formDatasetRequestSkipsNullKeysInsideDatajson()
    {
        E10FormDatasetRequest request = new E10FormDatasetRequest();
        request.setAccessToken("TGT-xyz");
        request.setUserid("1001");
        E10ConditionOperation condition = new E10ConditionOperation();
        condition.setFieldNoFindIgnore("dept");
        condition.setIsReturnDetail(null);
        Map<String, Object> datajson = new LinkedHashMap<>();
        datajson.put("condition", condition);
        datajson.put("page", 1);
        request.setDatajson(datajson);

        String json = wire(request);
        assertFalse(json.contains("isReturnDetail"), "嵌套 POJO 的 null 字段必须跳过（E10ConditionOperation 契约）");
        assertEquals(BoryJson.wire().readTree(legacy(request)), BoryJson.wire().readTree(json));
    }
}
