package com.bory.fms.gl.mapper;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

/**
 * P4-015：总账余额报表按期间/年度返回大结果集，固定余额列与科目展示列。
 */
class GlBalanceMapperSelectStarTest
{
    private static final String XML = "src/main/resources/mapper/fms/gl/GlBalanceMapper.xml";

    @Test
    void reportQueriesUseExplicitColumns() throws IOException
    {
        String xml = Files.readString(Path.of(XML));
        for (String id : new String[] { "selectViewByPeriod", "selectViewByFiscalYear" })
        {
            String sql = statement(xml, id).toLowerCase();
            assertFalse(sql.contains("b.*"), id + " 不得使用 b.*");
            assertTrue(sql.contains("b.opening_debit") && sql.contains("b.ending_credit")
                    && sql.contains("subject_code") && sql.contains("period_name"),
                    id + " 列清单缺少余额或科目展示列");
        }
    }

    private String statement(String xml, String id)
    {
        Matcher matcher = Pattern.compile("<select\\s+id=\"" + id + "\"[\\s\\S]*?</select>").matcher(xml);
        assertTrue(matcher.find(), "未找到语句 " + id);
        return matcher.group();
    }
}
