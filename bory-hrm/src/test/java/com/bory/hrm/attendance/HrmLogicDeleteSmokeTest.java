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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * 测试 5：@TableLogic 生效。
 *
 * <p>验三件事：普通查询看不到已删行、删后查不到、库里标志位是 '2' 而不是 0/1。
 * 第三项最重要——全库口径是 0/2，不是 RuoYi 默认的 0/1，写错不会报错，只会让
 * 历史数据与新建数据用两套删除语义。
 */
@SpringBootTest(classes = HrmSmokeTestApplication.class)
@ActiveProfiles("hrm-smoke")
@EnabledIfSystemProperty(named = "hrm.smoke", matches = "true")
@Transactional
class HrmLogicDeleteSmokeTest {

    @Autowired
    private HrShiftMapper hrShiftMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    @DisplayName("T5 逻辑删除后普通查询不可见，库内标志位为 '2'")
    void logicDeleteHidesRowAndWritesFlagTwo() {
        HrShift shift = SmokeFixtures.draftShift("DEL");
        hrShiftMapper.insert(shift);
        Long id = shift.getId();

        assertEquals(Integer.valueOf(1), jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM hr_shift WHERE id = ?", Integer.class, id),
                "插入后库内应有一条");

        hrShiftMapper.deleteById(id);

        assertNull(hrShiftMapper.selectById(id), "逻辑删除后 selectById 仍能查到，@TableLogic 未生效");

        String flag = jdbcTemplate.queryForObject(
                "SELECT del_flag FROM hr_shift WHERE id = ?", String.class, id);
        assertEquals("2", flag, "del_flag 应为 '2'（全库口径 0/2），实际为 " + flag);
    }

    @Test
    @DisplayName("T5b 删除条件带 del_flag='0'，不会重复更新已删行")
    void deleteOnlyTouchesAliveRow() {
        HrShift shift = SmokeFixtures.draftShift("DEL2");
        hrShiftMapper.insert(shift);
        Long id = shift.getId();

        hrShiftMapper.deleteById(id);
        int affected = hrShiftMapper.deleteById(id);

        // 已删除的行不该再被命中；若这里返回 1，说明逻辑删除条件里漏了 del_flag
        assertEquals(0, affected, "第二次删除仍命中行，逻辑删除的 WHERE 条件有问题");
    }
}
