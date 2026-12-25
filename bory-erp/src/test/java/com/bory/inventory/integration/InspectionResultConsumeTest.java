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
import com.bory.common.json.BoryTypeReference;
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
 * INSPECTION_RESULT / NCR_CLOSED 事件消费（BORY-12-0155 无 DDL 子项）：
 * 合格结论把 IQC_PENDING 搬运到 AVAILABLE、不合格搬运到 REJECTED；NCR 关闭仅对
 * 全部 SCRAP 处置做 REJECTED→SCRAP，退供/返工等一律失败留痕交人工。
 * 所有防御路径（缺字段、未知结论、库存不足、非法数量）必须 markFailed 且零库存动作。
 */
@ExtendWith(MockitoExtension.class)
class InspectionResultConsumeTest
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
    void inspectionPassMovesIqcPendingToAvailable()
    {
        OutboxEvent event = inspectionEvent(21L, "PASS", "4", "1", null);
        when(outboxMapper.selectConsumable(anyInt(), any(Date.class), anyInt())).thenReturn(List.of(event));
        when(outboxMapper.claim(eq(21L), any(Date.class), anyInt())).thenReturn(1);
        when(outboxMapper.countAppliedTransition(eq(555L), eq("QI-20261209-0001"), eq("21"))).thenReturn(0L);
        when(balanceMapper.selectList(any())).thenReturn(List.of(balance(900L, "10.000000")));

        task.consume();

        ArgumentCaptor<QcTransitionCommand> captor = ArgumentCaptor.forClass(QcTransitionCommand.class);
        verify(postingService).postQcStatusTransition(captor.capture());
        QcTransitionCommand command = captor.getValue();
        assertEquals(555L, command.getInspId());
        assertEquals("QI-20261209-0001", command.getInspNo());
        assertEquals("21", command.getEventKey());
        assertEquals(1, command.getLines().size());
        assertEquals("IQC_PENDING", command.getLines().get(0).getFromStatus());
        assertEquals("AVAILABLE", command.getLines().get(0).getToStatus());
        assertEquals(0, new BigDecimal("4").compareTo(command.getLines().get(0).getQty()));
        verify(outboxMapper).markSuccess(21L);
        verify(outboxMapper, never()).markFailed(anyLong(), anyString(), any(Date.class), anyInt());
    }

    @Test
    void inspectionFailMovesFailQtyToRejected()
    {
        OutboxEvent event = inspectionEvent(22L, "FAIL", "4", "1", null);
        when(outboxMapper.selectConsumable(anyInt(), any(Date.class), anyInt())).thenReturn(List.of(event));
        when(outboxMapper.claim(eq(22L), any(Date.class), anyInt())).thenReturn(1);
        when(outboxMapper.countAppliedTransition(eq(555L), eq("QI-20261209-0001"), eq("22"))).thenReturn(0L);
        when(balanceMapper.selectList(any())).thenReturn(List.of(balance(901L, "5.000000")));

        task.consume();

        ArgumentCaptor<QcTransitionCommand> captor = ArgumentCaptor.forClass(QcTransitionCommand.class);
        verify(postingService).postQcStatusTransition(captor.capture());
        assertEquals(1, captor.getValue().getLines().size());
        assertEquals("IQC_PENDING", captor.getValue().getLines().get(0).getFromStatus());
        assertEquals("REJECTED", captor.getValue().getLines().get(0).getToStatus());
        assertEquals(0, new BigDecimal("1").compareTo(captor.getValue().getLines().get(0).getQty()));
        verify(outboxMapper).markSuccess(22L);
    }

    @Test
    void inspectionConcessionFailsWithoutTouchingStock()
    {
        OutboxEvent event = inspectionEvent(23L, "CONCESSION", "4", "1", null);
        when(outboxMapper.selectConsumable(anyInt(), any(Date.class), anyInt())).thenReturn(List.of(event));
        when(outboxMapper.claim(eq(23L), any(Date.class), anyInt())).thenReturn(1);

        task.consume();

        ArgumentCaptor<String> error = ArgumentCaptor.forClass(String.class);
        verify(outboxMapper).markFailed(eq(23L), error.capture(), any(Date.class), anyInt());
        assertTrue(error.getValue().contains("特采"));
        verify(balanceMapper, never()).selectList(any());
        verify(postingService, never()).postQcStatusTransition(any());
        verify(outboxMapper, never()).markSuccess(anyLong());
    }

    @Test
    void inspectionNonIqcTypeFailsWithoutTouchingStock()
    {
        OutboxEvent event = inspectionEvent(24L, "PASS", "4", "1", "IPQC");
        when(outboxMapper.selectConsumable(anyInt(), any(Date.class), anyInt())).thenReturn(List.of(event));
        when(outboxMapper.claim(eq(24L), any(Date.class), anyInt())).thenReturn(1);

        task.consume();

        ArgumentCaptor<String> error = ArgumentCaptor.forClass(String.class);
        verify(outboxMapper).markFailed(eq(24L), error.capture(), any(Date.class), anyInt());
        assertTrue(error.getValue().contains("IPQC"));
        verify(balanceMapper, never()).selectList(any());
        verify(postingService, never()).postQcStatusTransition(any());
    }

    @Test
    void inspectionMissingMaterialIdFailsWithoutTouchingStock()
    {
        OutboxEvent event = inspectionEvent(25L, "PASS", "4", "1", null);
        Map<String, Object> payload = parsePayload(event.getPayloadJson());
        payload.remove("materialId");
        event.setPayloadJson(BoryJson.wire().toJson(payload));
        when(outboxMapper.selectConsumable(anyInt(), any(Date.class), anyInt())).thenReturn(List.of(event));
        when(outboxMapper.claim(eq(25L), any(Date.class), anyInt())).thenReturn(1);

        task.consume();

        ArgumentCaptor<String> error = ArgumentCaptor.forClass(String.class);
        verify(outboxMapper).markFailed(eq(25L), error.capture(), any(Date.class), anyInt());
        assertTrue(error.getValue().contains("物料"));
        verify(balanceMapper, never()).selectList(any());
        verify(postingService, never()).postQcStatusTransition(any());
    }

    @Test
    void inspectionZeroQtyFails()
    {
        OutboxEvent event = inspectionEvent(26L, "PASS", "0", "1", null);
        when(outboxMapper.selectConsumable(anyInt(), any(Date.class), anyInt())).thenReturn(List.of(event));
        when(outboxMapper.claim(eq(26L), any(Date.class), anyInt())).thenReturn(1);

        task.consume();

        ArgumentCaptor<String> error = ArgumentCaptor.forClass(String.class);
        verify(outboxMapper).markFailed(eq(26L), error.capture(), any(Date.class), anyInt());
        assertTrue(error.getValue().contains("数量"));
        verify(balanceMapper, never()).selectList(any());
        verify(postingService, never()).postQcStatusTransition(any());
    }

    @Test
    void inspectionInsufficientPendingAndNotAlreadyAvailableFails()
    {
        OutboxEvent event = inspectionEvent(27L, "FAIL", "4", "3", null);
        when(outboxMapper.selectConsumable(anyInt(), any(Date.class), anyInt())).thenReturn(List.of(event));
        when(outboxMapper.claim(eq(27L), any(Date.class), anyInt())).thenReturn(1);
        when(outboxMapper.countAppliedTransition(eq(555L), eq("QI-20261209-0001"), eq("27"))).thenReturn(0L);
        when(balanceMapper.selectList(any()))
                .thenReturn(List.of(balance(902L, "1.000000")))
                .thenReturn(List.of());

        task.consume();

        ArgumentCaptor<String> error = ArgumentCaptor.forClass(String.class);
        verify(outboxMapper).markFailed(eq(27L), error.capture(), any(Date.class), anyInt());
        assertTrue(error.getValue().contains("不足"));
        verify(postingService, never()).postQcStatusTransition(any());
        verify(outboxMapper, never()).markSuccess(anyLong());
    }

    @Test
    void inspectionAlreadyInTargetStatusCompletesWithoutMoving()
    {
        OutboxEvent event = inspectionEvent(28L, "PASS", "4", "1", null);
        when(outboxMapper.selectConsumable(anyInt(), any(Date.class), anyInt())).thenReturn(List.of(event));
        when(outboxMapper.claim(eq(28L), any(Date.class), anyInt())).thenReturn(1);
        when(outboxMapper.countAppliedTransition(eq(555L), eq("QI-20261209-0001"), eq("28"))).thenReturn(0L);
        when(balanceMapper.selectList(any()))
                .thenReturn(List.of())
                .thenReturn(List.of(balance(903L, "20.000000")));

        task.consume();

        verify(postingService, never()).postQcStatusTransition(any());
        verify(outboxMapper).markSuccess(28L);
    }

    @Test
    void inspectionReplaySkipsWithoutMoving()
    {
        OutboxEvent event = inspectionEvent(29L, "PASS", "4", "1", null);
        when(outboxMapper.selectConsumable(anyInt(), any(Date.class), anyInt())).thenReturn(List.of(event));
        when(outboxMapper.claim(eq(29L), any(Date.class), anyInt())).thenReturn(1);
        when(outboxMapper.countAppliedTransition(eq(555L), eq("QI-20261209-0001"), eq("29"))).thenReturn(2L);

        task.consume();

        verify(balanceMapper, never()).selectList(any());
        verify(postingService, never()).postQcStatusTransition(any());
        verify(outboxMapper).markSuccess(29L);
    }

    @Test
    void inspectionClaimedByOtherInstanceIsSkipped()
    {
        OutboxEvent event = inspectionEvent(30L, "PASS", "4", "1", null);
        when(outboxMapper.selectConsumable(anyInt(), any(Date.class), anyInt())).thenReturn(List.of(event));
        when(outboxMapper.claim(eq(30L), any(Date.class), anyInt())).thenReturn(0);

        task.consume();

        verify(balanceMapper, never()).selectList(any());
        verify(postingService, never()).postQcStatusTransition(any());
        verify(outboxMapper, never()).markSuccess(anyLong());
        verify(outboxMapper, never()).markFailed(anyLong(), anyString(), any(Date.class), anyInt());
    }

    @Test
    void ncrClosedScrapMovesRejectedToScrap()
    {
        OutboxEvent event = ncrEvent(31L, "1");
        when(outboxMapper.selectConsumable(anyInt(), any(Date.class), anyInt())).thenReturn(List.of(event));
        when(outboxMapper.claim(eq(31L), any(Date.class), anyInt())).thenReturn(1);
        when(outboxMapper.countAppliedTransition(eq(777L), eq("NCR-20261209-0001"), eq("31"))).thenReturn(0L);
        when(outboxMapper.selectCompletedDispositionTypes(eq(777L))).thenReturn(List.of("SCRAP"));
        when(outboxMapper.selectCompletedScrapQty(eq(777L))).thenReturn(new BigDecimal("1.000000"));
        when(balanceMapper.selectList(any())).thenReturn(List.of(balance(904L, "3.000000")));

        task.consume();

        ArgumentCaptor<QcTransitionCommand> captor = ArgumentCaptor.forClass(QcTransitionCommand.class);
        verify(postingService).postQcStatusTransition(captor.capture());
        QcTransitionCommand command = captor.getValue();
        assertEquals(777L, command.getInspId());
        assertEquals("NCR-20261209-0001", command.getInspNo());
        assertEquals("31", command.getEventKey());
        assertEquals("REJECTED", command.getLines().get(0).getFromStatus());
        assertEquals("SCRAP", command.getLines().get(0).getToStatus());
        assertEquals(0, new BigDecimal("1").compareTo(command.getLines().get(0).getQty()));
        verify(outboxMapper).markSuccess(31L);
        verify(outboxMapper, never()).markFailed(anyLong(), anyString(), any(Date.class), anyInt());
    }

    @Test
    void ncrClosedReturnDispositionFailsWithoutTouchingStock()
    {
        OutboxEvent event = ncrEvent(32L, "1");
        when(outboxMapper.selectConsumable(anyInt(), any(Date.class), anyInt())).thenReturn(List.of(event));
        when(outboxMapper.claim(eq(32L), any(Date.class), anyInt())).thenReturn(1);
        when(outboxMapper.countAppliedTransition(eq(777L), eq("NCR-20261209-0001"), eq("32"))).thenReturn(0L);
        when(outboxMapper.selectCompletedDispositionTypes(eq(777L))).thenReturn(List.of("RETURN"));

        task.consume();

        ArgumentCaptor<String> error = ArgumentCaptor.forClass(String.class);
        verify(outboxMapper).markFailed(eq(32L), error.capture(), any(Date.class), anyInt());
        assertTrue(error.getValue().contains("RETURN"));
        assertTrue(error.getValue().contains("人工"));
        verify(balanceMapper, never()).selectList(any());
        verify(postingService, never()).postQcStatusTransition(any());
        verify(outboxMapper, never()).markSuccess(anyLong());
    }

    @Test
    void ncrClosedMixedDispositionFailsWithoutTouchingStock()
    {
        OutboxEvent event = ncrEvent(33L, "3");
        when(outboxMapper.selectConsumable(anyInt(), any(Date.class), anyInt())).thenReturn(List.of(event));
        when(outboxMapper.claim(eq(33L), any(Date.class), anyInt())).thenReturn(1);
        when(outboxMapper.countAppliedTransition(eq(777L), eq("NCR-20261209-0001"), eq("33"))).thenReturn(0L);
        when(outboxMapper.selectCompletedDispositionTypes(eq(777L))).thenReturn(List.of("REWORK", "SCRAP"));

        task.consume();

        ArgumentCaptor<String> error = ArgumentCaptor.forClass(String.class);
        verify(outboxMapper).markFailed(eq(33L), error.capture(), any(Date.class), anyInt());
        assertTrue(error.getValue().contains("REWORK"));
        verify(balanceMapper, never()).selectList(any());
        verify(postingService, never()).postQcStatusTransition(any());
    }

    @Test
    void ncrClosedWithoutCompletedDispositionFails()
    {
        OutboxEvent event = ncrEvent(34L, "1");
        when(outboxMapper.selectConsumable(anyInt(), any(Date.class), anyInt())).thenReturn(List.of(event));
        when(outboxMapper.claim(eq(34L), any(Date.class), anyInt())).thenReturn(1);
        when(outboxMapper.countAppliedTransition(eq(777L), eq("NCR-20261209-0001"), eq("34"))).thenReturn(0L);
        when(outboxMapper.selectCompletedDispositionTypes(eq(777L))).thenReturn(List.of());

        task.consume();

        ArgumentCaptor<String> error = ArgumentCaptor.forClass(String.class);
        verify(outboxMapper).markFailed(eq(34L), error.capture(), any(Date.class), anyInt());
        assertTrue(error.getValue().contains("无已完成处置"));
        verify(balanceMapper, never()).selectList(any());
        verify(postingService, never()).postQcStatusTransition(any());
    }

    @Test
    void ncrClosedScrapQtyMismatchFails()
    {
        OutboxEvent event = ncrEvent(35L, "2");
        when(outboxMapper.selectConsumable(anyInt(), any(Date.class), anyInt())).thenReturn(List.of(event));
        when(outboxMapper.claim(eq(35L), any(Date.class), anyInt())).thenReturn(1);
        when(outboxMapper.countAppliedTransition(eq(777L), eq("NCR-20261209-0001"), eq("35"))).thenReturn(0L);
        when(outboxMapper.selectCompletedDispositionTypes(eq(777L))).thenReturn(List.of("SCRAP"));
        when(outboxMapper.selectCompletedScrapQty(eq(777L))).thenReturn(new BigDecimal("1.000000"));

        task.consume();

        ArgumentCaptor<String> error = ArgumentCaptor.forClass(String.class);
        verify(outboxMapper).markFailed(eq(35L), error.capture(), any(Date.class), anyInt());
        assertTrue(error.getValue().contains("不一致"));
        verify(balanceMapper, never()).selectList(any());
        verify(postingService, never()).postQcStatusTransition(any());
    }

    @Test
    void ncrClosedInsufficientRejectedStockFails()
    {
        OutboxEvent event = ncrEvent(36L, "3");
        when(outboxMapper.selectConsumable(anyInt(), any(Date.class), anyInt())).thenReturn(List.of(event));
        when(outboxMapper.claim(eq(36L), any(Date.class), anyInt())).thenReturn(1);
        when(outboxMapper.countAppliedTransition(eq(777L), eq("NCR-20261209-0001"), eq("36"))).thenReturn(0L);
        when(outboxMapper.selectCompletedDispositionTypes(eq(777L))).thenReturn(List.of("SCRAP"));
        when(outboxMapper.selectCompletedScrapQty(eq(777L))).thenReturn(new BigDecimal("3.000000"));
        when(balanceMapper.selectList(any()))
                .thenReturn(List.of(balance(905L, "1.000000")))
                .thenReturn(List.of());

        task.consume();

        ArgumentCaptor<String> error = ArgumentCaptor.forClass(String.class);
        verify(outboxMapper).markFailed(eq(36L), error.capture(), any(Date.class), anyInt());
        assertTrue(error.getValue().contains("不足"));
        verify(postingService, never()).postQcStatusTransition(any());
        verify(outboxMapper, never()).markSuccess(anyLong());
    }

    @Test
    void ncrClosedAlreadyScrappedCompletesWithoutMoving()
    {
        OutboxEvent event = ncrEvent(37L, "3");
        when(outboxMapper.selectConsumable(anyInt(), any(Date.class), anyInt())).thenReturn(List.of(event));
        when(outboxMapper.claim(eq(37L), any(Date.class), anyInt())).thenReturn(1);
        when(outboxMapper.countAppliedTransition(eq(777L), eq("NCR-20261209-0001"), eq("37"))).thenReturn(0L);
        when(outboxMapper.selectCompletedDispositionTypes(eq(777L))).thenReturn(List.of("SCRAP"));
        when(outboxMapper.selectCompletedScrapQty(eq(777L))).thenReturn(new BigDecimal("3.000000"));
        when(balanceMapper.selectList(any()))
                .thenReturn(List.of())
                .thenReturn(List.of(balance(906L, "5.000000")));

        task.consume();

        verify(postingService, never()).postQcStatusTransition(any());
        verify(outboxMapper).markSuccess(37L);
    }

    @Test
    void ncrClosedMissingBatchFailsWithoutTouchingStock()
    {
        OutboxEvent event = ncrEvent(38L, "1");
        Map<String, Object> payload = parsePayload(event.getPayloadJson());
        payload.remove("batchNo");
        event.setPayloadJson(BoryJson.wire().toJson(payload));
        when(outboxMapper.selectConsumable(anyInt(), any(Date.class), anyInt())).thenReturn(List.of(event));
        when(outboxMapper.claim(eq(38L), any(Date.class), anyInt())).thenReturn(1);

        task.consume();

        ArgumentCaptor<String> error = ArgumentCaptor.forClass(String.class);
        verify(outboxMapper).markFailed(eq(38L), error.capture(), any(Date.class), anyInt());
        assertTrue(error.getValue().contains("批次"));
        verify(balanceMapper, never()).selectList(any());
        verify(postingService, never()).postQcStatusTransition(any());
    }

    @Test
    void consumableSqlCoversAllFourEventTypes() throws Exception
    {
        String sql = String.join(" ", OutboxMapper.class
                .getMethod("selectConsumable", int.class, Date.class, int.class)
                .getAnnotation(org.apache.ibatis.annotations.Select.class).value());
        assertTrue(sql.contains("'QUALITY_HOLD'"));
        assertTrue(sql.contains("'QUALITY_RELEASE'"));
        assertTrue(sql.contains("'INSPECTION_RESULT'"));
        assertTrue(sql.contains("'NCR_CLOSED'"));
    }

    private static Map<String, Object> parsePayload(String payloadJson)
    {
        return BoryJson.wire().fromJson(payloadJson, new BoryTypeReference<LinkedHashMap<String, Object>>() {});
    }

    private OutboxEvent ncrEvent(Long id, String defectQty)
    {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("ncrId", "777");
        payload.put("ncrNo", "NCR-20261209-0001");
        payload.put("sourceType", "IQC");
        payload.put("sourceTaskId", "666");
        payload.put("sourceOrderId", "555");
        payload.put("materialId", "5001");
        payload.put("batchNo", "B1");
        payload.put("defectQty", defectQty + ".000000");
        payload.put("closedAt", "1796781581491");
        OutboxEvent event = new OutboxEvent();
        event.setId(id);
        event.setEventKey("QMS:NCR_CLOSED:777");
        event.setEventType("NCR_CLOSED");
        event.setAggregateId(777L);
        event.setPayloadJson(BoryJson.wire().toJson(payload));
        event.setPublishStatus("PENDING");
        event.setRetryCount(0);
        return event;
    }

    private OutboxEvent inspectionEvent(Long id, String overallResult, String passQty, String failQty,
            String inspectionType)
    {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("orderId", "555");
        payload.put("inspectionNo", "QI-20261209-0001");
        payload.put("taskId", "666");
        payload.put("taskNo", "IQC-20261209-0001");
        payload.put("inspectionType", inspectionType == null ? "IQC" : inspectionType);
        payload.put("sourceType", "MANUAL");
        payload.put("materialId", "5001");
        payload.put("batchNo", "B1");
        payload.put("lotQty", "10.000000");
        payload.put("inspectedQty", "5.000000");
        payload.put("passQty", passQty);
        payload.put("failQty", failQty);
        payload.put("overallResult", overallResult);
        OutboxEvent event = new OutboxEvent();
        event.setId(id);
        event.setEventKey("QMS:INSPECTION_RESULT:555");
        event.setEventType("INSPECTION_RESULT");
        event.setAggregateId(555L);
        event.setPayloadJson(BoryJson.wire().toJson(payload));
        event.setPublishStatus("PENDING");
        event.setRetryCount(0);
        return event;
    }

    private InventoryBalance balance(Long id, String onHand)
    {
        InventoryBalance balance = new InventoryBalance();
        balance.setId(id);
        balance.setOnHandQty(new BigDecimal(onHand));
        return balance;
    }
}
