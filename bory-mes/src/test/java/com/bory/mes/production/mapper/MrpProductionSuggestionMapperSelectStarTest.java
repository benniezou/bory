package com.bory.mes.production.mapper;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

/**
 * P4-015：MRP 生产建议按批次返回整批结果，固定建议列清单。
 */
class MrpProductionSuggestionMapperSelectStarTest
{
    private static final String XML = "src/main/resources/mapper/production/MrpProductionSuggestionMapper.xml";

    @Test
    void planRunQueryUsesExplicitColumns() throws IOException
    {
        String xml = Files.readString(Path.of(XML));
        Matcher matcher = Pattern.compile("<select\\s+id=\"selectByPlanRun\"[\\s\\S]*?</select>").matcher(xml);
        assertTrue(matcher.find(), "未找到语句 selectByPlanRun");
        String sql = matcher.group().toLowerCase();
        assertFalse(sql.matches("(?s).*select\\s+(\\w+\\.)?\\*.*"), "selectByPlanRun 不得使用 SELECT *");
        assertTrue(sql.contains("plan_run_id") && sql.contains("net_qty")
                && sql.contains("suggested_qty") && sql.contains("parent_suggestion_id"),
                "selectByPlanRun 列清单缺少建议关键列");
    }
}
