package com.bory.quartz;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.bory.common.exception.ServiceException;
import com.bory.quartz.mapper.ScheduleJobLogMapper;
import com.bory.quartz.service.impl.ScheduleJobLogServiceImpl;

/**
 * P4-013：调度日志清理由 TRUNCATE 改为按期分批 DELETE（只删保留期之前的行）。
 */
class ScheduleJobLogRetentionCleanTest
{
    private ScheduleJobLogMapper mapper;
    private ScheduleJobLogServiceImpl service;

    @BeforeEach
    void setUp()
    {
        mapper = mock(ScheduleJobLogMapper.class);
        service = new ScheduleJobLogServiceImpl();
        ReflectionTestUtils.setField(service, "jobLogMapper", mapper);
    }

    @Test
    @DisplayName("按期分批删除并累计行数")
    void cleanDeletesInBatchesAndReturnsTotal()
    {
        when(mapper.cleanJobLogBefore(180, 5000)).thenReturn(5000, 3000, 0);

        int deleted = service.cleanJobLog(180);

        assertEquals(8000, deleted);
        verify(mapper, times(3)).cleanJobLogBefore(180, 5000);
    }

    @Test
    @DisplayName("无可删行时单次调用即返回 0")
    void cleanStopsWhenNoRows()
    {
        when(mapper.cleanJobLogBefore(180, 5000)).thenReturn(0);

        assertEquals(0, service.cleanJobLog(180));
        verify(mapper, times(1)).cleanJobLogBefore(180, 5000);
    }

    @Test
    @DisplayName("保留天数越界拒绝且不触碰 Mapper")
    void cleanRejectsRetentionOutsideRange()
    {
        assertThrows(ServiceException.class, () -> service.cleanJobLog(0));
        assertThrows(ServiceException.class, () -> service.cleanJobLog(29));
        assertThrows(ServiceException.class, () -> service.cleanJobLog(3651));
        verify(mapper, never()).cleanJobLogBefore(anyInt(), anyInt());
    }

    @Test
    @DisplayName("分批轮数达上限后停止，防止单请求无限删除")
    void cleanStopsAtRoundCap()
    {
        when(mapper.cleanJobLogBefore(180, 5000)).thenReturn(5000);

        int deleted = service.cleanJobLog(180);

        assertEquals(200 * 5000, deleted);
        verify(mapper, times(200)).cleanJobLogBefore(180, 5000);
    }
}
