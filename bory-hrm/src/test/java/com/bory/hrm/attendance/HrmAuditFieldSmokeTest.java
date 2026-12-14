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
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 测试 6：BIGINT 审计字段。
 *
 * <p>这一项是整个 BE 阶段最容易漏的一项：
 * 平台 BaseEntity 的 createBy 是 String，HRM 列是 BIGINT。
 * 只要自动填充器按 username 填充，INSERT 就会报 ERROR 1366，
 * 而在没有填充器的情况下只会静默写 NULL。
 *
 * <p>本测试<b>故意不注册 HRM 自己的 MetaObjectHandler</b>。
 * 注册一个本地填充器能让测试变绿，但那只是把平台的类型冲突盖起来，
 * 生产上真正执行填充的仍然是 bory-common 里那个。
 * 所以这里显式 setCreateBy(Long)，验的是"Long ↔ BIGINT 这条链路本身通不通"，
 * 填充口径另由 T6c 查证。
 */
@SpringBootTest(classes = HrmSmokeTestApplication.class)
@ActiveProfiles("hrm-smoke")
@EnabledIfSystemProperty(named = "hrm.smoke", matches = "true")
@Transactional
class HrmAuditFieldSmokeTest {

    private static final long OPERATOR_ID = 1987654321098765432L;

    @Autowired
    private HrShiftMapper hrShiftMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    @DisplayName("T6a create_by / update_by 在库里确实是 BIGINT")
    void auditColumnsAreBigint() {
        for (String column : new String[]{"create_by", "update_by"}) {
            String type = jdbcTemplate.queryForObject(
                    "SELECT data_type FROM information_schema.columns "
                            + "WHERE table_schema = DATABASE() AND table_name = 'hr_shift' AND column_name = ?",
                    String.class, column);
            assertEquals("bigint", type, column + " 的类型是 " + type + "，与 HRM 的 Long 审计口径不一致");
        }
    }

    @Test
    @DisplayName("T6b Long 审计值可写入并原样读回（19 位不做精度截断）")
    void auditLongRoundTrip() {
        HrShift shift = SmokeFixtures.draftShift("AUDIT");
        shift.setCreateBy(OPERATOR_ID);
        shift.setUpdateBy(OPERATOR_ID);
        hrShiftMapper.insert(shift);

        Long stored = jdbcTemplate.queryForObject(
                "SELECT create_by FROM hr_shift WHERE id = ?", Long.class, shift.getId());
        // 装箱成 Long 比较，避免 assertEquals(long, Long) 的重载歧义
        assertEquals(Long.valueOf(OPERATOR_ID), stored, "审计值被截断或转换，检查列类型与 JDBC 参数绑定");
    }

    @Test
    @DisplayName("T6c 未显式赋值时审计列为 NULL，说明没有外部填充器在写字符串")
    void auditIsNullOrLongNeverUsername() {
        HrShift shift = SmokeFixtures.draftShift("AUDIT2");
        hrShiftMapper.insert(shift);

        Object raw = jdbcTemplate.queryForObject(
                "SELECT create_by FROM hr_shift WHERE id = ?", Object.class, shift.getId());

        // 两种情况都接受：NULL（无填充器）或 Long（填充器已适配）。
        // 出现字符串则说明平台填充器写的是 username，BIGINT 列被隐式转换，必须处理。
        assertTrue(raw == null || raw instanceof Long,
                "create_by 的实际类型是 " + (raw == null ? "NULL" : raw.getClass().getName())
                        + "，出现字符串意味着 MetaObjectHandler 填充的是 username 而不是 user_id");
    }
}
