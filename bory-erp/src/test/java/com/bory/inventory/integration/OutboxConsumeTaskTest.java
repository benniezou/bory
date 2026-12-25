package com.bory.inventory.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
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
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.bory.inventory.domain.InventoryBalance;
import com.bory.inventory.domain.OutboxEvent;
import com.bory.inventory.domain.dto.QcTransitionCommand;
import com.bory.inventory.mapper.InventoryBalanceMapper;
import com.bory.inventory.mapper.OutboxMapper;
import com.bory.inventory.service.IInventoryPostingService;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.LoggerFactory;

/**
 * QMS 发件箱消费：冻结/释放转库存状态搬运，失败保留事件重试，重放按幂等键跳过。
 */
@ExtendWith(MockitoExtension.class)
class OutboxConsumeTaskTest
{
    @Mock
    private OutboxMapper outboxMapper;
    @Mock
    private InventoryBalanceMapper balanceMapper;
    @Mock
    private IInventoryPostingService postingService;

    @InjectMocks
    private OutboxConsumeTask task;

    private static ListAppender<ILoggingEvent> logAppender;

    @BeforeAll
    static void attachLogAppender()
    {
        logAppender = new ListAppender<>();
        logAppender.start();
        ((Logger) LoggerFactory.getLogger(OutboxConsumeTask.class)).addAppender(logAppender);
    }

    @AfterAll
    static void detachLogAppender()
    {
        ((Logger) LoggerFactory.getLogger(OutboxConsumeTask.class)).detachAppender(logAppender);
        logAppender.stop();
    }

    @BeforeEach
    void clearLogAppender()
    {
        logAppender.list.clear();
    }

    @Test
    void holdEventMovesAvailableToHold()
    {
        OutboxEvent event = event(1L, "QUALITY_HOLD", payload("30"));
        when(outboxMapper.selectConsumable(anyInt(), any(Date.class), anyInt())).thenReturn(List.of(event));
        when(outboxMapper.claim(eq(1L), any(Date.class), anyInt())).thenReturn(1);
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
        OutboxEvent event = event(2L, "QUALITY_HOLD", payload("30"));
        when(outboxMapper.selectConsumable(anyInt(), any(Date.class), anyInt())).thenReturn(List.of(event));
        when(outboxMapper.claim(eq(2L), any(Date.class), anyInt())).thenReturn(1);
        when(outboxMapper.countAppliedTransition(eq(10L), anyString(), eq("2"))).thenReturn(0L);
        when(balanceMapper.selectList(any()))
                .thenReturn(List.of(balance(901L, "10.000000")))
                .thenReturn(List.of(balance(902L, "5.000000")));

        task.consume();

        verify(postingService, never()).postQcStatusTransition(any());
        verify(outboxMapper).markFailed(eq(2L), anyString(), any(Date.class), anyInt());
        verify(outboxMapper, never()).markSuccess(anyLong());
        ILoggingEvent logEvent = logAppender.list.stream()
                .filter(e -> e.getFormattedMessage().contains("QMS 库存联动失败"))
                .findFirst().orElse(null);
        assertNotNull(logEvent, "消费失败应有 warn 日志");
        assertTrue(logEvent.getFormattedMessage().contains("outbox=2"));
        assertTrue(logEvent.getFormattedMessage().contains("type=QUALITY_HOLD"));
        assertNotNull(logEvent.getThrowableProxy(), "日志应携带原始异常堆栈");
    }

    @Test
    void releaseEventWithoutHoldStockCompletes()
    {
        OutboxEvent event = event(3L, "QUALITY_RELEASE", payload("30"));
        when(outboxMapper.selectConsumable(anyInt(), any(Date.class), anyInt())).thenReturn(List.of(event));
        when(outboxMapper.claim(eq(3L), any(Date.class), anyInt())).thenReturn(1);
        when(outboxMapper.countAppliedTransition(eq(10L), anyString(), eq("3"))).thenReturn(0L);
        when(outboxMapper.selectSuccessByHoldId(eq(10L)))
                .thenReturn(List.of(event(13L, "QUALITY_HOLD", payload("30"))));
        when(balanceMapper.selectList(any())).thenReturn(List.of());

        task.consume();

        verify(postingService, never()).postQcStatusTransition(any());
        verify(outboxMapper).markSuccess(3L);
    }

    @Test
    void corruptedAppliedEventPayloadLogsThrowableWhenReleaseGuardReadsIt()
    {
        OutboxEvent event = event(6L, "QUALITY_RELEASE", payload("30"));
        when(outboxMapper.selectConsumable(anyInt(), any(Date.class), anyInt())).thenReturn(List.of(event));
        when(outboxMapper.claim(eq(6L), any(Date.class), anyInt())).thenReturn(1);
        when(outboxMapper.countAppliedTransition(eq(10L), anyString(), eq("6"))).thenReturn(0L);
        when(outboxMapper.selectSuccessByHoldId(eq(10L)))
                .thenReturn(List.of(event(13L, "QUALITY_HOLD", "{bad-json")));

        task.consume();

        verify(outboxMapper).markFailed(eq(6L), anyString(), any(Date.class), anyInt());
        assertTrue(logAppender.list.stream().anyMatch(e ->
                e.getFormattedMessage().contains("QMS 已消费事件数量解析失败")
                        && e.getFormattedMessage().contains("outbox=13")
                        && e.getThrowableProxy() != null),
                "已消费事件数量解析失败应按 0 计入并记录上下文与异常堆栈");
    }

    @Test
    void appliedEventIsMarkedSuccessWithoutMovingStockAgain()
    {
        OutboxEvent event = event(4L, "QUALITY_HOLD", payload("30"));
        when(outboxMapper.selectConsumable(anyInt(), any(Date.class), anyInt())).thenReturn(List.of(event));
        when(outboxMapper.claim(eq(4L), any(Date.class), anyInt())).thenReturn(1);
        when(outboxMapper.countAppliedTransition(eq(10L), anyString(), eq("4"))).thenReturn(2L);

        task.consume();

        verify(balanceMapper, never()).selectList(any());
        verify(postingService, never()).postQcStatusTransition(any());
        verify(outboxMapper).markSuccess(4L);
    }

    @Test
    void claimedByOtherInstanceIsSkipped()
    {
        OutboxEvent event = event(5L, "QUALITY_HOLD", payload("30"));
        when(outboxMapper.selectConsumable(anyInt(), any(Date.class), anyInt())).thenReturn(List.of(event));
        when(outboxMapper.claim(eq(5L), any(Date.class), anyInt())).thenReturn(0);

        task.consume();

        verify(postingService, never()).postQcStatusTransition(any());
        verify(outboxMapper, never()).markSuccess(anyLong());
        verify(outboxMapper, never()).markFailed(anyLong(), anyString(), any(Date.class), anyInt());
    }

    private OutboxEvent event(Long id, String eventType, String payloadJson)
    {
        OutboxEvent event = new OutboxEvent();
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
        payload.put("qty", qty);
        return BoryJson.wire().toJson(payload);
    }

    private InventoryBalance balance(Long id, String onHand)
    {
        InventoryBalance balance = new InventoryBalance();
        balance.setId(id);
        balance.setOnHandQty(new BigDecimal(onHand));
        return balance;
    }
}
