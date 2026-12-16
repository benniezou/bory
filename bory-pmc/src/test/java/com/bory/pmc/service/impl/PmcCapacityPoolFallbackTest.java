package com.bory.pmc.service.impl;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.NavigableMap;

import com.bory.pmc.domain.vo.PmcCalendarVO;
import com.bory.pmc.mapper.PmcScheduleCalendarMapper;
import com.bory.mes.production.service.IWorkCenterService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 排程产能池兜底口径（Q089 / BORY-12-0168）：日历未维护日优先取工作中心主档
 * （启用中心标准日产能合计，经 IWorkCenterService 读取），主档未配置时退回
 * 该车间 WORK 日均值；产能扣减算法本身（逐日消耗）不变。
 */
class PmcCapacityPoolFallbackTest
{
    private static final LocalDate WINDOW_START = LocalDate.of(2026, 12, 1);

    private static final LocalDate WINDOW_END = LocalDate.of(2026, 12, 4);

    private PmcScheduleCalendarMapper calendarMapper;

    private IWorkCenterService workCenterService;

    private PmcScheduleServiceImpl service;

    @BeforeEach
    void setUp()
    {
        calendarMapper = mock(PmcScheduleCalendarMapper.class);
        workCenterService = mock(IWorkCenterService.class);
        service = new PmcScheduleServiceImpl();
        inject(service, "calendarMapper", calendarMapper);
        inject(service, "workCenterService", workCenterService);
    }

    private static void inject(Object target, String field, Object value)
    {
        try
        {
            Field f = target.getClass().getDeclaredField(field);
            f.setAccessible(true);
            f.set(target, value);
        }
        catch (ReflectiveOperationException e)
        {
            throw new IllegalStateException(e);
        }
    }

    private static PmcCalendarVO.DayCapacity day(LocalDate date, String workQty)
    {
        PmcCalendarVO.DayCapacity row = new PmcCalendarVO.DayCapacity();
        row.setSiteId(100L);
        row.setCalendarDate(date);
        row.setWorkQty(new BigDecimal(workQty));
        return row;
    }

    @Test
    void uncoveredDayFallsBackToWorkCenterStdCapacity()
    {
        when(calendarMapper.selectWorkCapacityBySiteDates(anyList(), any(), any()))
                .thenReturn(List.of(day(WINDOW_START, "100"), day(WINDOW_START.plusDays(1), "200")));
        when(workCenterService.selectEnabledStdCapacity(100L)).thenReturn(new BigDecimal("500"));

        NavigableMap<LocalDate, BigDecimal> pool = service.buildCapacityPool(100L, WINDOW_START, WINDOW_END);

        assertEquals(0, pool.get(WINDOW_START).compareTo(new BigDecimal("100")));
        assertEquals(0, pool.get(WINDOW_START.plusDays(1)).compareTo(new BigDecimal("200")));
        // 12-03 / 12-04 未维护：取主档标准产能 500 而非日历均值 150
        assertEquals(0, pool.get(WINDOW_START.plusDays(2)).compareTo(new BigDecimal("500")));
        assertEquals(0, pool.get(WINDOW_END).compareTo(new BigDecimal("500")));
    }

    @Test
    void uncoveredDayFallsBackToCalendarAverageWithoutMaster()
    {
        when(calendarMapper.selectWorkCapacityBySiteDates(anyList(), any(), any()))
                .thenReturn(List.of(day(WINDOW_START, "100"), day(WINDOW_START.plusDays(1), "200")));
        when(workCenterService.selectEnabledStdCapacity(100L)).thenReturn(null);

        NavigableMap<LocalDate, BigDecimal> pool = service.buildCapacityPool(100L, WINDOW_START, WINDOW_END);

        assertEquals(0, pool.get(WINDOW_START.plusDays(2)).compareTo(new BigDecimal("150")));
    }

    @Test
    void noWorkCapacityReturnsNullPool()
    {
        when(calendarMapper.selectWorkCapacityBySiteDates(anyList(), any(), any()))
                .thenReturn(List.of(day(WINDOW_START, "0")));

        assertNull(service.buildCapacityPool(100L, WINDOW_START, WINDOW_END));
    }

    @Test
    void nullWorkCenterServiceKeepsLegacyAverage()
    {
        inject(service, "workCenterService", null);
        when(calendarMapper.selectWorkCapacityBySiteDates(anyList(), any(), any()))
                .thenReturn(List.of(day(WINDOW_START, "300")));

        NavigableMap<LocalDate, BigDecimal> pool = service.buildCapacityPool(100L, WINDOW_START, WINDOW_END);

        assertEquals(0, pool.get(WINDOW_END).compareTo(new BigDecimal("300")));
    }
}
