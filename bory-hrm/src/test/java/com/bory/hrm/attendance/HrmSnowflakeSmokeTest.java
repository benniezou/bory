package com.bory.hrm.attendance;

import com.bory.hrm.attendance.domain.HrShift;
import com.bory.hrm.attendance.mapper.HrShiftMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 测试 4：Snowflake ID。
 *
 * <p>验三件事：ID 被回填进实体、为正、连续生成不重复。
 * 特别注意断言 ID 位数——Snowflake 是 19 位，超 JS 安全整数范围（2^53-1 ≈ 9.007e15），
 * 这是接口侧必须把 ID 转 String 的根据。
 */
@SpringBootTest(classes = HrmSmokeTestApplication.class)
@ActiveProfiles("hrm-smoke")
@EnabledIfSystemProperty(named = "hrm.smoke", matches = "true")
@Transactional
class HrmSnowflakeSmokeTest {

    @Autowired
    private HrShiftMapper hrShiftMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    @DisplayName("T4 插入时 ASSIGN_ID 自动生成并回填，连续生成不重复")
    void snowflakeAssignedAndUnique() {
        Set<Long> ids = new HashSet<>();
        for (int i = 0; i < 5; i++) {
            HrShift shift = SmokeFixtures.draftShift("SNOW");
            hrShiftMapper.insert(shift);
            assertNotNull(shift.getId(), "插入后 id 未被回填：IdType.ASSIGN_ID 未生效");
            assertTrue(shift.getId() > 0, "Snowflake ID 应为正数，实际 " + shift.getId());
            ids.add(shift.getId());
        }
        assertEquals(5, ids.size(), "连续生成的 5 个 ID 出现重复，Snowflake 配置有问题");

        Long sample = ids.iterator().next();
        assertTrue(String.valueOf(sample).length() >= 18,
                "ID 位数 " + String.valueOf(sample).length() + " 不足 18 位，"
                        + "若平台改用了 auto increment，前端字符串化的必要性要重新评估");
    }

    @Test
    @DisplayName("T4b 回填的 ID 与库内主键一致")
    void backfilledIdMatchesDatabase() {
        HrShift shift = SmokeFixtures.draftShift("SNOWDB");
        hrShiftMapper.insert(shift);

        Long dbId = jdbcTemplate.queryForObject(
                "SELECT id FROM hr_shift WHERE shift_code = ?", Long.class, shift.getShiftCode());
        assertEquals(shift.getId(), dbId);
    }
}
