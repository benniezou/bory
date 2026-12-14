package com.bory.system.mapper;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

/**
 * P4-016：自定义 UPDATE 绕过 MetaObjectHandler，需在 SQL 内维护 update_time。
 * 登录轨迹（updateLoginInfo）只记录登录信息，不修改业务更新时间。
 */
class SysMapperUpdateTimeTest
{
    private static final Path MAPPER_DIR = Path.of("src/main/resources/mapper/system");

    @Test
    void businessUpdatesMaintainUpdateTime() throws IOException
    {
        Map<String, String> statements = new LinkedHashMap<>();
        statements.put("SysCodeSequenceMapper.xml", "updateSequenceValue");
        statements.put("SysDeptMapper.xml", "updateDeptChildren");
        statements.put("SysDeptMapper.xml", "updateDeptStatusNormal");
        statements.put("SysDeptMapper.xml", "updateDeptSort");
        statements.put("SysDictDataMapper.xml", "updateDictDataType");
        statements.put("SysMenuMapper.xml", "updateMenuSort");

        for (Map.Entry<String, String> entry : statements.entrySet())
        {
            String sql = getStatement(entry.getKey(), entry.getValue());
            assertTrue(sql.replaceAll("\\s+", " ").contains("update_time = sysdate()"),
                    entry.getValue() + " 必须维护 update_time");
        }
    }

    @Test
    void loginTrackingDoesNotTouchUpdateTime() throws IOException
    {
        String sql = getStatement("SysUserMapper.xml", "updateLoginInfo");
        assertFalse(sql.replaceAll("\\s+", " ").contains("update_time"),
                "updateLoginInfo 仅更新登录轨迹，不应污染业务更新时间");
    }

    private String getStatement(String file, String id) throws IOException
    {
        String xml = Files.readString(MAPPER_DIR.resolve(file));
        Matcher matcher = Pattern.compile("<update\\s+id=\"" + id + "\"[\\s\\S]*?</update>").matcher(xml);
        assertTrue(matcher.find(), file + " 未找到语句 " + id);
        return matcher.group();
    }
}
