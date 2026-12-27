package com.bory.sop;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;

/**
 * I1/I2/I3 的 schema 与 SQL 形状断言（不连库）：
 * I1 生成列唯一索引、I2 左闭右开区间求交谓词、I3 状态 UPDATE 必须带源状态守卫。
 */
class SopSqlInvariantsTest
{
    private static String ddl() throws IOException
    {
        for (String p : new String[]{"../sql/sop/01_sop_v1_ddl.sql", "sql/sop/01_sop_v1_ddl.sql"})
        {
            Path path = Path.of(p);
            if (Files.exists(path))
            {
                return Files.readString(path, StandardCharsets.UTF_8);
            }
        }
        throw new IOException("找不到 01_sop_v1_ddl.sql（工作目录: " + Path.of("").toAbsolutePath() + "）");
    }

    private static String mapperXml(String name) throws IOException
    {
        try (InputStream in = SopSqlInvariantsTest.class.getClassLoader()
                .getResourceAsStream("mapper/sop/" + name))
        {
            assertNotNull(in, "mapper XML 缺失: " + name);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test
    void i1GeneratedColumnUniqueIndexPresent() throws IOException
    {
        String sql = ddl();
        // I1：一个 sop 至多一个 EFFECTIVE——生成列仅在 EFFECTIVE 时取 sop_id，唯一索引兜底
        assertTrue(sql.contains("`active_effective_sop_id`"));
        assertTrue(sql.contains("GENERATED ALWAYS AS"));
        assertTrue(sql.contains("UNIQUE KEY `uk_sop_version_active_effective`"));
        String section = sql.substring(sql.indexOf("CREATE TABLE IF NOT EXISTS `sop_version`"),
                sql.indexOf("-- ---------------- sop_step"));
        assertTrue(section.contains("`version_status` = 'EFFECTIVE'"),
                "生成列表达式必须按 version_status='EFFECTIVE' 取值");
    }

    @Test
    void i2IntervalIntersectionPredicates() throws IOException
    {
        String xml = mapperXml("SopVersionMapper.xml");
        // 左闭右开 [effective, expire)：effective < 对方expire 且 对方effective > expire
        assertTrue(xml.contains("effective_time &lt; IFNULL(#{expire}"),
                "I2 左闭右开求交缺少 effective < IFNULL(expire) 谓词");
        assertTrue(xml.contains("IFNULL(expire_time, '9999-12-31 23:59:59.999') &gt; #{effective}"),
                "I2 求交缺少镜像谓词");
        assertTrue(xml.contains("version_status IN ('SCHEDULED', 'EFFECTIVE')"));
    }

    @Test
    void i3StatusUpdatesAlwaysGuarded() throws IOException
    {
        String xml = mapperXml("SopVersionMapper.xml");
        // 每一条修改 version_status 的 UPDATE 语句都必须以源状态为 WHERE 守卫（I3 落点）
        for (String stmt : xml.split("<update"))
        {
            if (stmt.contains("SET version_status") || stmt.contains("version_status = 'SUPERSEDED'")
                    || stmt.contains("version_status = 'EFFECTIVE'"))
            {
                int whereIdx = stmt.indexOf("WHERE");
                assertTrue(whereIdx > 0, "存在无 WHERE 的状态 UPDATE");
                String where = stmt.substring(whereIdx);
                assertTrue(where.contains("version_status = '"),
                        "状态 UPDATE 缺少源状态守卫：" + stmt.substring(0, Math.min(80, stmt.length())));
            }
        }
        // 不存在“仅按 id 改状态”的通用语句形态
        assertFalse(xml.contains("SET version_status = #{"));
    }

    @Test
    void auditColumnsFollowPm68b() throws IOException
    {
        String sql = ddl();
        assertTrue(sql.contains("`create_by` varchar(64)"));
        assertTrue(sql.contains("`is_deleted` tinyint NOT NULL DEFAULT 0"));
        // 惯例：DATETIME(3)，禁 DEFAULT CURRENT_TIMESTAMP(3)（注释行声明禁令不算违例）
        for (String line : sql.split("\n"))
        {
            String t = line.trim();
            assertFalse(t.startsWith("`") && t.contains("DEFAULT CURRENT_TIMESTAMP"),
                    "时间列不得用 DEFAULT CURRENT_TIMESTAMP（应用侧写入，PM-68B）: " + t);
        }
    }

    @Test
    void snapshotTableIsContentAddressed() throws IOException
    {
        String sql = ddl();
        assertTrue(sql.contains("UNIQUE KEY `uk_sop_snapshot_hash` (`content_hash`)"));
        assertTrue(sql.contains("`content` longtext"));
        assertTrue(sql.contains("chk_sop_snapshot_hash") || sql.contains("REGEXP"),
                "sha256 列应带格式 CHECK/正则");
    }
}
