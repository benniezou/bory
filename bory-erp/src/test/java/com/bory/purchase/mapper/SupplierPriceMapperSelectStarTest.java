package com.bory.purchase.mapper;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

/**
 * P4-015：供应商价格高频取价语句固定列清单，新增列不自动进入接口契约。
 */
class SupplierPriceMapperSelectStarTest
{
    private static final String XML = "src/main/resources/mapper/purchase/SupplierPriceMapper.xml";

    @Test
    void priceQueriesUseExplicitColumns() throws IOException
    {
        String xml = Files.readString(Path.of(XML));
        for (String id : new String[] { "selectOverlappingPrices", "selectValidPrices" })
        {
            String sql = statement(xml, id).toLowerCase();
            assertFalse(sql.matches("(?s).*select\\s+(\\w+\\.)?\\*.*"), id + " 不得使用 SELECT *");
            assertTrue(sql.contains("supplier_material_id") && sql.contains("price_type")
                    && sql.contains("effective_date") && sql.contains("expiry_date"),
                    id + " 列清单缺少取价关键列");
        }
    }

    private String statement(String xml, String id)
    {
        Matcher matcher = Pattern.compile("<select\\s+id=\"" + id + "\"[\\s\\S]*?</select>").matcher(xml);
        assertTrue(matcher.find(), "未找到语句 " + id);
        return matcher.group();
    }
}
