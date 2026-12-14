package com.bory.t0;

import java.lang.reflect.Field;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.inner.InnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.framework.plugin.BoryPaginationInnerInterceptor;
import com.bory.hrm.attendance.domain.HrShift;
import com.bory.hrm.attendance.mapper.HrShiftMapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * T0-2 — 平台 {@code BoryPaginationInnerInterceptor} 的真实越界行为（含与 T7 的交叉验证）。
 *
 * <p>样本表沿用冒烟侧的 hr_shift（同 DDL、同最小充分样本），差别只在装配的分页拦截器：
 * 冒烟 T7 挂的是 MP 原生 {@link PaginationInnerInterceptor}，其 {@code handlerOverflow} 默认
 * 把越界页拉回<b>第一页</b>；平台子类覆写为夹回<b>最后一页</b>。同一份数据下比对两者，
 * 才能说明「冒烟通过」为什么不能推定「平台行为已验证」。</p>
 */
class T0PaginationOverflowTest extends T0PlatformTestSupport {

    private static final int ACTIVE_ROWS = 12;
    private static final int SIZE = 5;

    private HrShiftMapper hrShiftMapper;

    @BeforeAll
    void seedShiftSample() {
        hrShiftMapper = context.getBean(HrShiftMapper.class);
        purgeT0Rows();
        // 12 条生效 + 1 条已逻辑删除：总数必须由 del_flag 口径决定，而不是物理行数
        for (int i = 1; i <= ACTIVE_ROWS; i++) {
            update("INSERT INTO hr_shift (id, company_id, shift_code, shift_name, version_no, status, del_flag) "
                    + "VALUES (" + (9901214100L + i) + ", " + T0_COMPANY_ID + ", 'T0_SHIFT_"
                    + String.format("%02d", i) + "', 'T0 班次" + i + "', 1, 'ACTIVE', '0')");
        }
        update("INSERT INTO hr_shift (id, company_id, shift_code, shift_name, version_no, status, del_flag) "
                + "VALUES (" + (9901214199L) + ", " + T0_COMPANY_ID + ", 'T0_SHIFT_DEL', 'T0 已删除班次', 1, 'ACTIVE', '2')");
    }

    @AfterAll
    void cleanShiftSample() {
        purgeT0Rows();
    }

    @Test
    @DisplayName("T0-2 容器里的分页拦截器是平台子类，overflow=true 且 maxLimit=500")
    void platformInterceptorParameters() {
        InnerInterceptor first = platformInnerInterceptors().get(0);
        assertInstanceOf(BoryPaginationInnerInterceptor.class, first,
                "越界语义由平台子类决定，链首却不是它，后续断言全部失效");

        BoryPaginationInnerInterceptor pagination = (BoryPaginationInnerInterceptor) first;
        assertTrue(readBoolean(pagination, "overflow"),
                "overflow 未开启：越界页将直接返回空列表，与 handlerOverflow 的夹回语义无关");
        assertEquals(500L, readLong(pagination, "maxLimit"), "maxLimit 与 MAX_PAGE_SIZE=500 不一致");
    }

    @Test
    @DisplayName("T0-2 范围内分页正常：第 2 页 5 条，总数 12（逻辑删除行不计入）")
    void inRangePageReturnsExpectedSlice() {
        Page<HrShift> page = new Page<>(2, SIZE);
        hrShiftMapper.selectPage(page, wrapper());

        assertEquals(ACTIVE_ROWS, page.getTotal(), "总数应只含 del_flag='0' 的 12 行（逻辑删除口径未生效则会得到 13）");
        assertEquals(3L, page.getPages(), "12 行 / 每页 5 条 = 3 页");
        assertEquals(2L, page.getCurrent());
        assertEquals(SIZE, page.getRecords().size());
    }

    @Test
    @DisplayName("T0-2 越界页夹回最后一页而不是第一页（平台语义，与 T7 原生拦截器相反）")
    void outOfRangePageClampsToLastPage() {
        Page<HrShift> page = new Page<>(99, SIZE);
        hrShiftMapper.selectPage(page, wrapper());

        assertEquals(ACTIVE_ROWS, page.getTotal());
        assertEquals(3L, page.getPages());
        assertEquals(3L, page.getCurrent(),
                "BoryPaginationInnerInterceptor.handlerOverflow 应把 current 夹到最后一页(3)；"
                        + "若为 1，说明生效的是 MP 原生实现，即冒烟侧口径");
        assertEquals(2, page.getRecords().size(),
                "夹回最后一页应返回余数 2 条（12-10）；返回 5 条即代表被拉回了第一页");
        assertFalse(page.getRecords().isEmpty(), "越界不应返回空列表");
        System.out.println("[T0-2][EVID] 入参 current=99 size=5 -> total=" + page.getTotal()
                + " pages=" + page.getPages() + " 实际 current=" + page.getCurrent()
                + " records=" + page.getRecords().size() + "（平台夹回最后一页；MP 原生实现会回到第 1 页给 5 条）");
    }

    @Test
    @DisplayName("T0-2 current=0 归一为第 1 页，不因非法入参落到末页")
    void zeroCurrentNormalizesToFirstPage() {
        Page<HrShift> page = new Page<>(0, SIZE);
        hrShiftMapper.selectPage(page, wrapper());

        assertEquals(1L, page.getCurrent(), "current<1 应由 Page 自身归一为 1");
        assertEquals(SIZE, page.getRecords().size());
    }

    @Test
    @DisplayName("T0-2 每页条数超 maxLimit 时被夹到 500（不放大为全表扫描）")
    void oversizePageIsClampedToMaxLimit() {
        Page<HrShift> page = new Page<>(1, 1000);
        hrShiftMapper.selectPage(page, wrapper());

        assertEquals(500L, page.getSize(), "handlerLimit 应把 size 夹到 maxLimit=500");
        System.out.println("[T0-2][EVID] 入参 size=1000 -> 夹后 size=" + page.getSize()
                + " records=" + page.getRecords().size());
        assertEquals(ACTIVE_ROWS, page.getRecords().size(), "本样本仅 12 行，夹页后仍返回全部生效行");
    }

    private LambdaQueryWrapper<HrShift> wrapper() {
        return new LambdaQueryWrapper<HrShift>()
                .eq(HrShift::getCompanyId, T0_COMPANY_ID)
                .orderByAsc(HrShift::getShiftCode);
    }

    private static boolean readBoolean(Object target, String fieldName) {
        return (boolean) readField(target, fieldName);
    }

    private static long readLong(Object target, String fieldName) {
        return (Long) readField(target, fieldName);
    }

    private static Object readField(Object target, String fieldName) {
        try {
            Field field = PaginationInnerInterceptor.class.getDeclaredField(fieldName);
            field.setAccessible(true);
            return field.get(target);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("读取 PaginationInnerInterceptor." + fieldName + " 失败", e);
        }
    }

}
