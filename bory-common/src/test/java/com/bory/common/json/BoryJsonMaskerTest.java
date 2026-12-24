package com.bory.common.json;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

/**
 * fastjson2迁移 B2：树形递归剔除必须等价覆盖 fastjson2 PropertyPreFilter 的语义——
 * bean 属性、嵌套 Map 键、行集数组元素内字段；输出规则与 BoryJson codec 一致。
 */
class BoryJsonMaskerTest
{
    static class Contact
    {
        private String supplierName = "昆山高晟";

        private String bankAccountNo = "6222021234567890123";

        public String getSupplierName()
        {
            return supplierName;
        }

        public String getBankAccountNo()
        {
            return bankAccountNo;
        }
    }

    @Test
    void 剔除bean属性且业务字段保留()
    {
        String json = BoryJsonMasker.toJsonMasked(new Contact(), "bankAccountNo");
        assertFalse(json.contains("6222021234567890123"));
        assertTrue(json.contains("昆山高晟"));
    }

    @Test
    void 递归覆盖嵌套Map键与行集元素()
    {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("bankAccountNo", "6222021234567890123");
        row.put("supplierName", "昆山高晟");
        Map<String, Object> page = new LinkedHashMap<>();
        page.put("total", 2);
        page.put("rows", List.of(row, new Contact()));
        page.put("bankAccountNo", "6222021234567890123");
        Map<String, Object> wrapper = new LinkedHashMap<>();
        wrapper.put("code", 200);
        wrapper.put("data", page);

        String json = BoryJsonMasker.toJsonMasked(wrapper, "bankAccountNo");

        assertFalse(json.contains("6222021234567890123"), "任一层级残留明文: " + json);
        assertTrue(json.contains("昆山高晟"), "剔除过宽吞掉业务字段: " + json);
        assertTrue(json.contains("\"total\":2"), "无关字段被连带删除: " + json);
    }

    @Test
    void 输出规则与codec一致_null省略且Long为字符串()
    {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("id", 1987654321098765432L);
        value.put("remark", null);
        assertEquals("{\"id\":\"1987654321098765432\"}", BoryJsonMasker.toJsonMasked(value));
        assertEquals(BoryJson.codec().toJson(value), BoryJsonMasker.toJsonMasked(value, "absent_field"));
    }

    @Test
    void null输入与空排除清单()
    {
        assertEquals("null", BoryJsonMasker.toJsonMasked(null));
        assertEquals("null", BoryJsonMasker.toJsonMasked(null, "bankAccountNo"));
    }
}
