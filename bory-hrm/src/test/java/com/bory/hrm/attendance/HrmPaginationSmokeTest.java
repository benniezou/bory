package com.bory.hrm.attendance;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.hrm.attendance.domain.HrShift;
import com.bory.hrm.attendance.mapper.HrShiftMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 测试 7：分页。
 *
 * <p>两个隐藏失败模式：
 * 1) 分页插件没装 —— 查询不带 LIMIT，返回全表，看起来"有数据"，实际翻页失效；
 * 2) mybatis-plus-jsqlparser 缺失 —— 翻页时 NoClassDefFoundError。
 *
 * <p>所以断言必须验 total 与当前页条数都成立，只验"不为空"没有意义。
 */
@SpringBootTest(classes = HrmSmokeTestApplication.class)
@ActiveProfiles("hrm-smoke")
@EnabledIfSystemProperty(named = "hrm.smoke", matches = "true")
@Transactional
class HrmPaginationSmokeTest {

    @Autowired
    private HrShiftMapper hrShiftMapper;

    @Test
    @DisplayName("T7 分页返回当前页条数与总数均正确")
    void paginationWorks() {
        for (int i = 0; i < 5; i++) {
            hrShiftMapper.insert(SmokeFixtures.draftShift("PAGE"));
        }

        Page<HrShift> page = new Page<>(1, 2);
        Page<HrShift> result = hrShiftMapper.selectPage(page,
                Wrappers.<HrShift>lambdaQuery()
                        .eq(HrShift::getCompanyId, SmokeFixtures.SMOKE_COMPANY_ID)
                        .orderByAsc(HrShift::getId));

        assertEquals(2, result.getRecords().size(),
                "每页应为 2 条。若为 5 条，说明 PaginationInnerInterceptor 未生效，LIMIT 没拼上");
        assertTrue(result.getTotal() >= 5,
                "total 应为 5 及以上，实际 " + result.getTotal() + "。total 为 0 或等于页大小，说明 COUNT 查询没执行");
        assertTrue(result.getPages() >= 3, "总页数应 >= 3，实际 " + result.getPages());
    }

    @Test
    @DisplayName("T7b 第二页内容与第一页不重复")
    void secondPageDiffers() {
        for (int i = 0; i < 5; i++) {
            hrShiftMapper.insert(SmokeFixtures.draftShift("PAGE2"));
        }

        Page<HrShift> first = hrShiftMapper.selectPage(new Page<>(1, 2),
                Wrappers.<HrShift>lambdaQuery()
                        .eq(HrShift::getCompanyId, SmokeFixtures.SMOKE_COMPANY_ID)
                        .orderByAsc(HrShift::getId));
        Page<HrShift> second = hrShiftMapper.selectPage(new Page<>(2, 2),
                Wrappers.<HrShift>lambdaQuery()
                        .eq(HrShift::getCompanyId, SmokeFixtures.SMOKE_COMPANY_ID)
                        .orderByAsc(HrShift::getId));

        Long firstLastId = first.getRecords().get(first.getRecords().size() - 1).getId();
        Long secondFirstId = second.getRecords().get(0).getId();
        assertTrue(secondFirstId > firstLastId,
                "第二页首条 ID 不大于第一页末条 ID，OFFSET 没有生效");
    }
}
