package com.bory.inventory.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.bory.common.json.BoryJson;
import com.bory.inventory.domain.InventoryBalance;
import com.bory.inventory.domain.OutboxEvent;
import com.bory.inventory.domain.dto.QcTransitionCommand;
import com.bory.inventory.mapper.InventoryBalanceMapper;
import com.bory.inventory.mapper.OutboxMapper;
import com.bory.inventory.service.IInventoryPostingService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * RELEASE 消费前的“已冻结量”守卫（BORY-12-0159）：只允许释放同冻结单成功 HOLD 累计冻结、
 * 且尚未成功释放的数量；无成功冻结记录或超额释放直接拒绝并走失败重试路径。
 */
@ExtendWith(MockitoExtension.class)
class ReleaseFrozenQtyGuardTest
{
    @Mock
    private OutboxMapper outboxMapper;
    @Mock
    private InventoryBalanceMapper balanceMapper;
    @Mock
    private IInventoryPostingService postingService;

    @InjectMocks
    private OutboxConsumeTask task;

    @Test
    void releaseWithinHeldQtyMovesHoldToAvailable()
    {
        OutboxEvent event = event(11L, "QUALITY_RELEASE", payload("8"));
        when(outboxMapper.selectConsumable(anyInt(), any(Date.class), anyInt())).thenReturn(List.of(event));
        when(outboxMapper.claim(eq(11L), any(Date.class), anyInt())).thenReturn(1);
        when(outboxMapper.countAppliedTransition(eq(10L), eq("QH-2026-001"), eq("11"))).thenReturn(0L);
        when(outboxMapper.selectSuccessByHoldId(eq(10L)))
                .thenReturn(List.of(event(1L, "QUALITY_HOLD", payload("10"))));
        when(balanceMapper.selectList(any())).thenReturn(List.of(balance(900L, "20.000000")));

        task.consume();

        ArgumentCaptor<QcTransitionCommand> captor = ArgumentCaptor.forClass(QcTransitionCommand.class);
        verify(postingService).postQcStatusTransition(captor.capture());
        assertEquals("HOLD", captor.getValue().getLines().get(0).getFromStatus());
        assertEquals("AVAILABLE", captor.getValue().getLines().get(0).getToStatus());
        assertEquals(0, new BigDecimal("8").compareTo(captor.getValue().getLines().get(0).getQty()));
        verify(outboxMapper).markSuccess(11L);
        verify(outboxMapper, never()).markFailed(anyLong(), anyString(), any(Date.class), anyInt());
    }

    @Test
    void releaseExceedingHeldQtyRejectedWithoutMovingStock()
    {
        OutboxEvent event = event(12L, "QUALITY_RELEASE", payload("11"));
        when(outboxMapper.selectConsumable(anyInt(), any(Date.class), anyInt())).thenReturn(List.of(event));
        when(outboxMapper.claim(eq(12L), any(Date.class), anyInt())).thenReturn(1);
        when(outboxMapper.countAppliedTransition(eq(10L), eq("QH-2026-001"), eq("12"))).thenReturn(0L);
        when(outboxMapper.selectSuccessByHoldId(eq(10L)))
                .thenReturn(List.of(event(1L, "QUALITY_HOLD", payload("10"))));

        task.consume();

        ArgumentCaptor<String> error = ArgumentCaptor.forClass(String.class);
        verify(outboxMapper).markFailed(eq(12L), error.capture(), any(Date.class), anyInt());
        assertTrue(error.getValue().contains("释放数量超已冻结量"));
        assertTrue(error.getValue().contains("QH-2026-001"));
        verify(balanceMapper, never()).selectList(any());
        verify(postingService, never()).postQcStatusTransition(any());
        verify(outboxMapper, never()).markSuccess(anyLong());
    }

    @Test
    void releaseRejectedWhenHoldEventsAllFailed()
    {
        OutboxEvent event = event(13L, "QUALITY_RELEASE", payload("1"));
        when(outboxMapper.selectConsumable(anyInt(), any(Date.class), anyInt())).thenReturn(List.of(event));
        when(outboxMapper.claim(eq(13L), any(Date.class), anyInt())).thenReturn(1);
        when(outboxMapper.countAppliedTransition(eq(10L), eq("QH-2026-001"), eq("13"))).thenReturn(0L);
        when(outboxMapper.selectSuccessByHoldId(eq(10L))).thenReturn(List.of());

        task.consume();

        ArgumentCaptor<String> error = ArgumentCaptor.forClass(String.class);
        verify(outboxMapper).markFailed(eq(13L), error.capture(), any(Date.class), anyInt());
        assertTrue(error.getValue().contains("冻结单无成功冻结记录，不允许释放"));
        assertTrue(error.getValue().contains("QH-2026-001"));
        verify(balanceMapper, never()).selectList(any());
        verify(postingService, never()).postQcStatusTransition(any());
        verify(outboxMapper, never()).markSuccess(anyLong());
    }

    @Test
    void releaseRejectedWhenOnlyReleaseHistoryExists()
    {
        OutboxEvent event = event(14L, "QUALITY_RELEASE", payload("1"));
        when(outboxMapper.selectConsumable(anyInt(), any(Date.class), anyInt())).thenReturn(List.of(event));
        when(outboxMapper.claim(eq(14L), any(Date.class), anyInt())).thenReturn(1);
        when(outboxMapper.countAppliedTransition(eq(10L), eq("QH-2026-001"), eq("14"))).thenReturn(0L);
        when(outboxMapper.selectSuccessByHoldId(eq(10L)))
                .thenReturn(List.of(event(2L, "QUALITY_RELEASE", payload("8"))));

        task.consume();

        ArgumentCaptor<String> error = ArgumentCaptor.forClass(String.class);
        verify(outboxMapper).markFailed(eq(14L), error.capture(), any(Date.class), anyInt());
        assertTrue(error.getValue().contains("冻结单无成功冻结记录，不允许释放"));
        verify(balanceMapper, never()).selectList(any());
        verify(postingService, never()).postQcStatusTransition(any());
        verify(outboxMapper, never()).markSuccess(anyLong());
    }

    @Test
    void previousReleasesAreDeductedFromHeldQty()
    {
        OutboxEvent event = event(15L, "QUALITY_RELEASE", payload("3"));
        when(outboxMapper.selectConsumable(anyInt(), any(Date.class), anyInt())).thenReturn(List.of(event));
        when(outboxMapper.claim(eq(15L), any(Date.class), anyInt())).thenReturn(1);
        when(outboxMapper.countAppliedTransition(eq(10L), eq("QH-2026-001"), eq("15"))).thenReturn(0L);
        when(outboxMapper.selectSuccessByHoldId(eq(10L))).thenReturn(List.of(
                event(1L, "QUALITY_HOLD", payload("10")),
                event(2L, "QUALITY_RELEASE", payload("8"))));

        task.consume();

        ArgumentCaptor<String> error = ArgumentCaptor.forClass(String.class);
        verify(outboxMapper).markFailed(eq(15L), error.capture(), any(Date.class), anyInt());
        assertTrue(error.getValue().contains("释放数量超已冻结量"));
        verify(balanceMapper, never()).selectList(any());
        verify(postingService, never()).postQcStatusTransition(any());
        verify(outboxMapper, never()).markSuccess(anyLong());
    }

    @Test
    void heldHistoryWithoutQtyCannotLoosenGuard()
    {
        OutboxEvent event = event(16L, "QUALITY_RELEASE", payload("1"));
        when(outboxMapper.selectConsumable(anyInt(), any(Date.class), anyInt())).thenReturn(List.of(event));
        when(outboxMapper.claim(eq(16L), any(Date.class), anyInt())).thenReturn(1);
        when(outboxMapper.countAppliedTransition(eq(10L), eq("QH-2026-001"), eq("16"))).thenReturn(0L);
        when(outboxMapper.selectSuccessByHoldId(eq(10L)))
                .thenReturn(List.of(event(1L, "QUALITY_HOLD", payloadWithoutQty())));

        task.consume();

        ArgumentCaptor<String> error = ArgumentCaptor.forClass(String.class);
        verify(outboxMapper).markFailed(eq(16L), error.capture(), any(Date.class), anyInt());
        assertTrue(error.getValue().contains("释放数量超已冻结量"));
        verify(balanceMapper, never()).selectList(any());
        verify(postingService, never()).postQcStatusTransition(any());
        verify(outboxMapper, never()).markSuccess(anyLong());
    }

    private OutboxEvent event(Long id, String eventType, String payloadJson)
    {
        OutboxEvent event = new OutboxEvent();
        event.setId(id);
        event.setEventKey("QMS:HOLD_EVENT:" + id);
        event.setEventType(eventType);
        event.setAggregateId(10L);
        event.setPayloadJson(payloadJson);
        event.setPublishStatus("SUCCESS");
        event.setRetryCount(0);
        return event;
    }

    private String payload(String qty)
    {
        Map<String, Object> payload = basePayload();
        payload.put("qty", qty);
        return BoryJson.wire().toJson(payload);
    }

    private String payloadWithoutQty()
    {
        return BoryJson.wire().toJson(basePayload());
    }

    private Map<String, Object> basePayload()
    {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("holdId", "10");
        payload.put("holdNo", "QH-2026-001");
        payload.put("eventType", "QUALITY_HOLD");
        payload.put("inventoryRefType", "INVENTORY_LOT");
        payload.put("inventoryRefId", "7001");
        payload.put("materialId", "5001");
        payload.put("batchNo", "B1");
        payload.put("warehouseId", "100");
        payload.put("locationId", "111");
        return payload;
    }

    private InventoryBalance balance(Long id, String onHand)
    {
        InventoryBalance balance = new InventoryBalance();
        balance.setId(id);
        balance.setOnHandQty(new BigDecimal(onHand));
        return balance;
    }
}
