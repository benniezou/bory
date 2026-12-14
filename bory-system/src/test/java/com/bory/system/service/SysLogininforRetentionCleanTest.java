package com.bory.system.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.bory.common.exception.ServiceException;
import com.bory.system.mapper.SysLogininforMapper;
import com.bory.system.service.impl.SysLogininforServiceImpl;

/**
 * P4-013：登录日志清理由 TRUNCATE 改为按期分批 DELETE（只删保留期之前的行）。
 */
@ExtendWith(MockitoExtension.class)
class SysLogininforRetentionCleanTest
{
    @Mock
    private SysLogininforMapper mapper;

    @InjectMocks
    private SysLogininforServiceImpl service;

    @Test
    @DisplayName("按期分批删除并累计行数")
    void cleanDeletesInBatchesAndReturnsTotal()
    {
        when(mapper.cleanLogininforBefore(180, 5000)).thenReturn(5000, 3000, 0);

        int deleted = service.cleanLogininfor(180);

        assertEquals(8000, deleted);
        verify(mapper, times(3)).cleanLogininforBefore(180, 5000);
    }

    @Test
    @DisplayName("无可删行时单次调用即返回 0")
    void cleanStopsWhenNoRows()
    {
        when(mapper.cleanLogininforBefore(180, 5000)).thenReturn(0);

        assertEquals(0, service.cleanLogininfor(180));
        verify(mapper, times(1)).cleanLogininforBefore(180, 5000);
    }

    @Test
    @DisplayName("保留天数越界拒绝且不触碰 Mapper")
    void cleanRejectsRetentionOutsideRange()
    {
        assertThrows(ServiceException.class, () -> service.cleanLogininfor(0));
        assertThrows(ServiceException.class, () -> service.cleanLogininfor(29));
        assertThrows(ServiceException.class, () -> service.cleanLogininfor(3651));
        verify(mapper, never()).cleanLogininforBefore(anyInt(), anyInt());
    }

    @Test
    @DisplayName("分批轮数达上限后停止，防止单请求无限删除")
    void cleanStopsAtRoundCap()
    {
        when(mapper.cleanLogininforBefore(180, 5000)).thenReturn(5000);

        int deleted = service.cleanLogininfor(180);

        assertEquals(200 * 5000, deleted);
        verify(mapper, times(200)).cleanLogininforBefore(180, 5000);
    }
}
