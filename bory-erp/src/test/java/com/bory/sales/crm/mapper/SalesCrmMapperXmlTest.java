package com.bory.sales.crm.mapper;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

/**
 * 有效合约行选项契约：baseUnitId 来自物料主档，避免接口字段恒空导致下单单位回填缺失。
 */
class SalesCrmMapperXmlTest
{
    private static final String XML = "src/main/resources/mapper/sales/SalesCrmMapper.xml";

    @Test
    void selectActiveLineOptionsProvidesBaseUnitIdFromMaterial() throws IOException
    {
        String sql = statement(Files.readString(Path.of(XML)), "selectActiveLineOptions")
                .replaceAll("\\s+", " ")
                .toLowerCase();

        assertTrue(sql.contains("left join material m on m.id = i.product_id and m.del_flag = '0'"),
                "应关联有效物料主档补齐基本单位");
        assertTrue(sql.contains("m.base_unit_id as baseunitid"), "应返回 baseUnitId");
        assertTrue(sql.contains("i.unit_code as baseuom"), "应保留合约行单位编码 baseUom");
    }

    private String statement(String xml, String id)
    {
        Matcher matcher = Pattern.compile("<select\\s+id=\"" + id + "\"[\\s\\S]*?</select>").matcher(xml);
        assertTrue(matcher.find(), "未找到语句 " + id);
        return matcher.group();
    }
}
