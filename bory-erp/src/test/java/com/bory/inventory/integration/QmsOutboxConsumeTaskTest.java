package com.bory.inventory.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
import java.util.List;

import com.alibaba.fastjson2.JSONObject;
import com.bory.inventory.domain.InventoryBalance;
import com.bory.inventory.domain.QmsOutboxEvent;
import com.bory.inventory.domain.dto.QcTransitionCommand;
import com.bory.inventory.mapper.InventoryBalanceMapper;
import com.bory.inventory.mapper.QmsOutboxMapper;
import com.bory.inventory.service.IInventoryPostingService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * QMS 发件箱消费：冻结/释放转库存状态搬运，失败保留事件重试，重放按幂等键跳过。
 */
@ExtendWith(MockitoExtension.class)
class QmsOutboxConsumeTaskTest
{
    @Mock
    private QmsOutboxMapper outboxMapper;
    @Mock
    private InventoryBalanceMapper balanceMapper;
    @Mock
    private IInventoryPostingService postingService;

    @InjectMocks
    private QmsOutboxConsumeTask task;

    @Test
    void holdEventMovesAvailableToHold()
    {
        QmsOutboxEvent event = event(1L, "QUALITY_HOLD", payload("30"));
        when(outboxMapper.selectConsumable(anyInt(), any(Date.class), anyInt())).thenReturn(List.of(event));
        when(outboxMapper.claim(eq(1L), any(Date.class))).thenReturn(1);
        when(outboxMapper.countAppliedTransition(eq(10L), eq("QH-2026-001"), eq("1"))).thenReturn(0L);
        when(balanceMapper.selectList(any())).thenReturn(List.of(balance(900L, "100.000000")));

        task.consume();

        ArgumentCaptor<QcTransitionCommand> captor = ArgumentCaptor.forClass(QcTransitionCommand.class);
        verify(postingService).postQcStatusTransition(captor.capture());
        QcTransitionCommand command = captor.getValue();
        assertEquals("QH-2026-001", command.getInspNo());
        assertEquals("1", command.getEventKey());
        assertEquals(1, command.getLines().size());
        assertEquals("AVAILABLE", command.getLines().get(0).getFromStatus());
        assertEquals("HOLD", command.getLines().get(0).getToStatus());
        assertEquals(0, new BigDecimal("30").compareTo(command.getLines().get(0).getQty()));
        verify(outboxMapper).markSuccess(1L);
    }

    @Test
    void holdEventFailsWhenStockInsufficient()
    {
        QmsOutboxEvent event = event(2L, "QUALITY_HOLD", payload("30"));
        when(outboxMapper.selectConsumable(anyInt(), any(Date.class), anyInt())).thenReturn(List.of(event));
        when(outboxMapper.claim(eq(2L), any(Date.class))).thenReturn(1);
        when(outboxMapper.countAppliedTransition(eq(10L), anyString(), eq("2"))).thenReturn(0L);
        when(balanceMapper.selectList(any()))
                .thenReturn(List.of(balance(901L, "10.000000")))
                .thenReturn(List.of(balance(902L, "5.000000")));

        task.consume();

        verify(postingService, never()).postQcStatusTransition(any());
        verify(outboxMapper).markFailed(eq(2L), anyString(), any(Date.class));
        verify(outboxMapper, never()).markSuccess(anyLong());
    }

    @Test
    void releaseEventWithoutHoldStockCompletes()
    {
        QmsOutboxEvent event = event(3L, "QUALITY_RELEASE", payload("30"));
        when(outboxMapper.selectConsumable(anyInt(), any(Date.class), anyInt())).thenReturn(List.of(event));
        when(outboxMapper.claim(eq(3L), any(Date.class))).thenReturn(1);
        when(outboxMapper.countAppliedTransition(eq(10L), anyString(), eq("3"))).thenReturn(0L);
        when(outboxMapper.selectSuccessByHoldId(eq(10L)))
                .thenReturn(List.of(event(13L, "QUALITY_HOLD", payload("30"))));
        when(balanceMapper.selectList(any())).thenReturn(List.of());

        task.consume();

        verify(postingService, never()).postQcStatusTransition(any());
        verify(outboxMapper).markSuccess(3L);
    }

    @Test
    void releaseEventRestoresIqcPendingSourceStatus()
    {
        QmsOutboxEvent event = event(6L, "QUALITY_RELEASE", payload("30"));
        when(outboxMapper.selectConsumable(anyInt(), any(Date.class), anyInt())).thenReturn(List.of(event));
        when(outboxMapper.claim(eq(6L), any(Date.class))).thenReturn(1);
        when(outboxMapper.countAppliedTransition(eq(10L), anyString(), eq("6"))).thenReturn(0L);
        when(outboxMapper.selectSuccessByHoldId(eq(10L)))
                .thenReturn(List.of(event(16L, "QUALITY_HOLD", payload("30"))));
        when(outboxMapper.selectHoldSourceStatus(eq(10L))).thenReturn("IQC_PENDING");
        when(balanceMapper.selectList(any())).thenReturn(List.of(balance(903L, "30.000000")));

        task.consume();

        ArgumentCaptor<QcTransitionCommand> captor = ArgumentCaptor.forClass(QcTransitionCommand.class);
        verify(postingService).postQcStatusTransition(captor.capture());
        assertEquals("HOLD", captor.getValue().getLines().get(0).getFromStatus());
        assertEquals("IQC_PENDING", captor.getValue().getLines().get(0).getToStatus());
        verify(outboxMapper).markSuccess(6L);
    }

    @Test
    void appliedEventIsMarkedSuccessWithoutMovingStockAgain()
    {
        QmsOutboxEvent event = event(4L, "QUALITY_HOLD", payload("30"));
        when(outboxMapper.selectConsumable(anyInt(), any(Date.class), anyInt())).thenReturn(List.of(event));
        when(outboxMapper.claim(eq(4L), any(Date.class))).thenReturn(1);
        when(outboxMapper.countAppliedTransition(eq(10L), anyString(), eq("4"))).thenReturn(2L);

        task.consume();

        verify(balanceMapper, never()).selectList(any());
        verify(postingService, never()).postQcStatusTransition(any());
        verify(outboxMapper).markSuccess(4L);
    }

    @Test
    void claimedByOtherInstanceIsSkipped()
    {
        QmsOutboxEvent event = event(5L, "QUALITY_HOLD", payload("30"));
        when(outboxMapper.selectConsumable(anyInt(), any(Date.class), anyInt())).thenReturn(List.of(event));
        when(outboxMapper.claim(eq(5L), any(Date.class))).thenReturn(0);

        task.consume();

        verify(postingService, never()).postQcStatusTransition(any());
        verify(outboxMapper, never()).markSuccess(anyLong());
        verify(outboxMapper, never()).markFailed(anyLong(), anyString(), any(Date.class));
    }

    private QmsOutboxEvent event(Long id, String eventType, String payloadJson)
    {
        QmsOutboxEvent event = new QmsOutboxEvent();
        event.setId(id);
        event.setEventKey("QMS:HOLD_EVENT:" + id);
        event.setEventType(eventType);
        event.setPayloadJson(payloadJson);
        event.setPublishStatus("PENDING");
        event.setRetryCount(0);
        return event;
    }

    private String payload(String qty)
    {
        JSONObject payload = new JSONObject();
        payload.put("holdId", "10");
        payload.put("holdNo", "QH-2026-001");
        payload.put("eventType", "QUALITY_HOLD");
        payload.put("inventoryRefType", "INVENTORY_LOT");
        payload.put("inventoryRefId", "7001");
        payload.put("materialId", "5001");
        payload.put("batchNo", "B1");
        payload.put("warehouseId", "100");
        payload.put("locationId", "111");
        payload.put("qty", qty);
        return payload.toJSONString();
    }

    private InventoryBalance balance(Long id, String onHand)
    {
        InventoryBalance balance = new InventoryBalance();
        balance.setId(id);
        balance.setOnHandQty(new BigDecimal(onHand));
        return balance;
    }
}
