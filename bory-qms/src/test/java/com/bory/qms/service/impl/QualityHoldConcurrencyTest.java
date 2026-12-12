package com.bory.qms.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;

import com.bory.common.exception.ServiceException;
import com.bory.qms.domain.QmQualityHold;
import com.bory.qms.domain.QmQualityHoldEvent;
import com.bory.qms.domain.dto.QmsDtos.HoldReleaseDTO;
import com.bory.qms.mapper.QmNonconformanceMapper;
import com.bory.qms.mapper.QmQualityHoldEventMapper;
import com.bory.qms.mapper.QmQualityHoldMapper;
import com.bory.qms.service.IQualityOutboxService;
import com.bory.qms.service.IQmsStatusLogService;
import com.bory.system.service.IBusinessCodeService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * 冻结释放/取消并发守卫（SM-5.7-003）：先对 qm_quality_hold 行加锁再累计释放与编号事件，
 * 并发释放不得超放或产生重复事件序号。
 */
@ExtendWith(MockitoExtension.class)
class QualityHoldConcurrencyTest
{
    @Mock
    private QmQualityHoldMapper holdMapper;
    @Mock
    private QmQualityHoldEventMapper eventMapper;
    @Mock
    private QmNonconformanceMapper ncrMapper;
    @Mock
    private IQmsStatusLogService statusLogService;
    @Mock
    private IQualityOutboxService outboxService;
    @Mock
    private IBusinessCodeService businessCodeService;

    @InjectMocks
    private QualityHoldServiceImpl service;

    private QmQualityHold hold;

    @BeforeEach
    void setUp()
    {
        hold = new QmQualityHold();
        hold.setId(5L);
        hold.setHoldNo("QH-2026-001");
        hold.setHoldQty(new BigDecimal("30"));
        hold.setReleasedQty(BigDecimal.ZERO);
        hold.setHoldStatus("HELD");
    }

    @Test
    void releaseLocksHoldRowBeforeAccumulating()
    {
        when(holdMapper.selectByIdForUpdate(5L)).thenReturn(hold);
        when(eventMapper.selectCount(any())).thenReturn(1L);

        service.release(dto("10"), 9L);

        verify(holdMapper).selectByIdForUpdate(5L);
        verify(holdMapper, never()).selectById(anyLong());
        ArgumentCaptor<QmQualityHoldEvent> captor = ArgumentCaptor.forClass(QmQualityHoldEvent.class);
        verify(eventMapper).insert((QmQualityHoldEvent) captor.capture());
        assertEquals("QH-2026-001-RELEASE-2", captor.getValue().getEventNo());
        assertEquals(0, new BigDecimal("10").compareTo(captor.getValue().getEventQty()));
    }

    @Test
    void releaseRejectsOverReleaseUnderLock()
    {
        hold.setReleasedQty(new BigDecimal("25"));
        when(holdMapper.selectByIdForUpdate(5L)).thenReturn(hold);

        assertThrows(ServiceException.class, () -> service.release(dto("10"), 9L));

        verify(eventMapper, never()).insert((QmQualityHoldEvent) any());
        verify(outboxService, never()).enqueue(any(), any(), any(), any(), any());
    }

    @Test
    void cancelLocksHoldRowBeforeReleasingRemainder()
    {
        when(holdMapper.selectByIdForUpdate(5L)).thenReturn(hold);
        when(eventMapper.selectCount(any())).thenReturn(0L);

        service.cancel(5L, "客户取消", 9L);

        verify(holdMapper).selectByIdForUpdate(5L);
        verify(holdMapper, never()).selectById(anyLong());
        verify(holdMapper).updateById(hold);
        assertEquals("CANCELLED", hold.getHoldStatus());
        ArgumentCaptor<QmQualityHoldEvent> captor = ArgumentCaptor.forClass(QmQualityHoldEvent.class);
        verify(eventMapper).insert((QmQualityHoldEvent) captor.capture());
        assertEquals("QH-2026-001-CANCEL-1", captor.getValue().getEventNo());
        verify(outboxService).enqueue(eq("QMS:HOLD_EVENT:null"), any(), any(), eq(5L), any());
    }

    private HoldReleaseDTO dto(String qty)
    {
        HoldReleaseDTO dto = new HoldReleaseDTO();
        dto.setHoldId(5L);
        dto.setReleaseQty(new BigDecimal(qty));
        dto.setReason("复检合格");
        return dto;
    }
}
