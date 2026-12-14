package com.bory.hrm.attendance;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 测试 3：MySQL 连接与真实表存在性。
 *
 * <p>先验 SELECT 1（连接层），再验 schema 与版本，最后验 hr_shift 在不在（schema 层）。
 * 分开验是为了失败时能立刻分清"连不上"还是"表没建"。
 */
@SpringBootTest(classes = HrmSmokeTestApplication.class)
@ActiveProfiles("hrm-smoke")
@EnabledIfSystemProperty(named = "hrm.smoke", matches = "true")
class HrmMysqlQueryTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    @DisplayName("T3a JDBC 连接可用")
    void jdbcConnectionAlive() {
        Integer one = jdbcTemplate.queryForObject("SELECT 1", Integer.class);
        // 用 Integer 装箱比较，避免 assertEquals(int, Integer) 的重载歧义
        assertEquals(Integer.valueOf(1), one);
    }

    @Test
    @DisplayName("T3b 已连到具体 schema，且 MySQL >= 8.0.16（否则 CHECK 约束被静默忽略）")
    void schemaAndVersion() {
        String schema = jdbcTemplate.queryForObject("SELECT DATABASE()", String.class);
        assertTrue(schema != null && !schema.isEmpty(), "未连到具体库，JDBC URL 里要带库名");

        String version = jdbcTemplate.queryForObject("SELECT VERSION()", String.class);
        int[] v = parseVersion(version);
        boolean enough = v[0] > 8 || (v[0] == 8 && (v[1] > 0 || v[2] >= 16));
        assertTrue(enough,
                "MySQL 版本 " + version + " 低于 8.0.16，CHECK 约束不会被强制执行，"
                        + "全部枚举与范围校验都会失效");
    }

    @Test
    @DisplayName("T3c hr_shift 表已建立")
    void smokeTableExists() {
        Integer cnt = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.tables "
                        + "WHERE table_schema = DATABASE() AND table_name = 'hr_shift'", Integer.class);
        assertEquals(Integer.valueOf(1), cnt, "hr_shift 不存在，先执行 db/hrm-smoke/V0__smoke_hr_shift.sql");
    }

    /** 把 "8.0.36-0ubuntu0.22.04.1" 这类版本串拆成 [major, minor, patch] */
    static int[] parseVersion(String raw) {
        String digits = raw.replaceAll("^([0-9]+(\\.[0-9]+)*).*$", "$1");
        String[] parts = digits.split("\\.");
        int major = parts.length > 0 ? Integer.parseInt(parts[0]) : 0;
        int minor = parts.length > 1 ? Integer.parseInt(parts[1]) : 0;
        int patch = parts.length > 2 ? Integer.parseInt(parts[2]) : 0;
        return new int[]{major, minor, patch};
    }
}
