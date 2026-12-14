package com.bory.hrm.attendance;

import com.bory.hrm.attendance.mapper.HrShiftMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * 测试 2：Mapper 扫描。BaseMapper 的方法能真正执行，而不只是 Bean 存在。
 */
@SpringBootTest(classes = HrmSmokeTestApplication.class)
@ActiveProfiles("hrm-smoke")
@EnabledIfSystemProperty(named = "hrm.smoke", matches = "true")
class HrmMapperSmokeTest {

    @Autowired
    private HrShiftMapper hrShiftMapper;

    @Test
    @DisplayName("T2 HrShiftMapper 被扫描到，且 BaseMapper 基础方法可执行")
    void mapperScannedAndBaseMethodsWork() {
        assertNotNull(hrShiftMapper, "HrShiftMapper 未注册：检查 @MapperScan 的 basePackages 是否覆盖 com.bory.hrm");
        assertDoesNotThrow(() -> hrShiftMapper.selectCount(null),
                "selectCount 执行失败：通常是表不存在，或 @TableName 与真实表名不一致");
        assertNull(hrShiftMapper.selectById(-1L), "不存在的 ID 应返回 null");
    }
}
