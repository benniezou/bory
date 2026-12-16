package com.bory.inventory.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.common.exception.ServiceException;
import com.bory.inventory.domain.InventoryIssue;
import com.bory.inventory.domain.InventoryIssueItem;
import com.bory.inventory.mapper.InventoryIssueItemMapper;
import com.bory.inventory.mapper.InventoryIssueMapper;
import com.bory.inventory.mapper.InventoryTransactionMapper;
import com.bory.inventory.service.IInventoryPostingService;
import com.bory.inventory.spi.InventoryIssueReverseHandler;
import com.bory.material.service.MaterialInfoFiller;
import com.bory.gad.site.mapper.SiteMapper;
import com.bory.system.service.IBusinessCodeService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;

/**
 * 出库红冲的来源台账联动（BORY-12-0178）：
 * {@code reverseIssue} 成功后必须同步回调 {@link InventoryIssueReverseHandler}，
 * 让来源域（生产工单用料台账）把已领量退回去；已 REVERSED 的重放短路返回 0，
 * 既不再写红字流水，也绝不二次回调台账回写。非 POSTED 状态整笔拒绝。
 * 纯 Mockito，不启 Spring 上下文。
 */
@ExtendWith(MockitoExtension.class)
class InventoryIssueReverseLedgerHookTest
{
    private static final Long ISSUE_ID = 9001L;
    private static final String OPERATOR = "tester";

    @Mock
    private InventoryIssueMapper issueMapper;
    @Mock
    private InventoryIssueItemMapper itemMapper;
    @Mock
    private InventoryTransactionMapper transactionMapper;
    @Mock
    private MaterialInfoFiller materialInfoFiller;
    @Mock
    private SiteMapper siteMapper;
    @Mock
    private IBusinessCodeService businessCodeService;
    @Mock
    private IInventoryPostingService postingService;
    @Mock
    private ObjectProvider<InventoryIssueReverseHandler> reverseHandlers;
    @Mock
    private InventoryIssueReverseHandler handler;

    @InjectMocks
    private InventoryIssueServiceImpl issueService;

    private static InventoryIssue issue(String docStatus)
    {
        InventoryIssue issue = new InventoryIssue();
        issue.setId(ISSUE_ID);
        issue.setIssueNo("CK20261213001");
        issue.setIssueType("PRODUCTION_PICK");
        issue.setSourceDocType("PRODUCTION_ORDER");
        issue.setSourceDocId(500L);
        issue.setSourceDocNo("MO20261213001");
        issue.setDocStatus(docStatus);
        return issue;
    }

    private static List<InventoryIssueItem> items()
    {
        List<InventoryIssueItem> list = new ArrayList<>();
        InventoryIssueItem first = new InventoryIssueItem();
        first.setId(7001L);
        first.setIssueId(ISSUE_ID);
        first.setLineNo(1);
        first.setSourceLineId(701L);
        first.setIssueQty(new BigDecimal("2.0000"));
        first.setReservationId(3101L);
        list.add(first);
        InventoryIssueItem second = new InventoryIssueItem();
        second.setId(7002L);
        second.setIssueId(ISSUE_ID);
        second.setLineNo(2);
        second.setSourceLineId(702L);
        second.setIssueQty(new BigDecimal("4.0000"));
        list.add(second);
        return list;
    }

    @Test
    void postedIssueReversalDispatchesLedgerHandlerAfterStockRedFlush()
    {
        InventoryIssue posted = issue("POSTED");
        List<InventoryIssueItem> items = items();
        when(issueMapper.selectByIdForUpdate(ISSUE_ID)).thenReturn(posted);
        when(itemMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(items);
        when(postingService.reverseOutbound(ISSUE_ID, OPERATOR)).thenReturn(2);
        when(reverseHandlers.stream()).thenReturn(Stream.of(handler));
        when(handler.supports(posted)).thenReturn(true);

        int written = issueService.reverseIssue(ISSUE_ID, OPERATOR);

        assertEquals(2, written);
        // 红字流水先落，预占按行回补，然后才是台账回写
        verify(postingService, times(1)).reverseOutbound(ISSUE_ID, OPERATOR);
        verify(postingService, times(1)).restoreReservation(3101L, new BigDecimal("2.0000"), OPERATOR);
        // 只有带预占的行回补，无 reservationId 的行不产生额外调用
        verify(postingService, times(1)).restoreReservation(anyLong(), any(), any());

        ArgumentCaptor<InventoryIssue> headerUpdate = ArgumentCaptor.forClass(InventoryIssue.class);
        verify(issueMapper, times(1)).updateById(headerUpdate.capture());
        assertEquals("REVERSED", headerUpdate.getValue().getDocStatus());

        ArgumentCaptor<List<InventoryIssueItem>> handledItems = ArgumentCaptor.forClass(List.class);
        verify(handler, times(1)).onIssueReversed(eq(posted), handledItems.capture(), eq(OPERATOR));
        assertEquals(2, handledItems.getValue().size());
        assertEquals(701L, handledItems.getValue().get(0).getSourceLineId());
    }

    @Test
    void reversedIssueReplayReturnsZeroAndNeverTouchesLedgerAgain()
    {
        when(issueMapper.selectByIdForUpdate(ISSUE_ID)).thenReturn(issue("REVERSED"));

        int written = issueService.reverseIssue(ISSUE_ID, OPERATOR);

        assertEquals(0, written, "已红冲重放必须返回 0");
        verify(postingService, never()).reverseOutbound(anyLong(), any());
        verify(issueMapper, never()).updateById(any(InventoryIssue.class));
        // 台账回写的唯一门禁：短路路径连扩展点都不取，重放不会二次扣减
        verify(reverseHandlers, never()).stream();
        verify(handler, never()).onIssueReversed(any(), any(), any());
    }

    @Test
    void draftIssueReversalRejectedWithoutLedgerDispatch()
    {
        when(issueMapper.selectByIdForUpdate(ISSUE_ID)).thenReturn(issue("DRAFT"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> issueService.reverseIssue(ISSUE_ID, OPERATOR));

        assertEquals("仅已过账的出库单允许红冲，当前状态：DRAFT", ex.getMessage());
        verify(postingService, never()).reverseOutbound(anyLong(), any());
        verify(issueMapper, never()).updateById(any(InventoryIssue.class));
        verify(reverseHandlers, never()).stream();
    }

    @Test
    void cancelledIssueReversalRejectedWithoutLedgerDispatch()
    {
        when(issueMapper.selectByIdForUpdate(ISSUE_ID)).thenReturn(issue("CANCELLED"));

        assertThrows(ServiceException.class, () -> issueService.reverseIssue(ISSUE_ID, OPERATOR));

        verify(postingService, never()).reverseOutbound(anyLong(), any());
        verify(reverseHandlers, never()).stream();
    }

    @Test
    void salesOutIssueRejectedFromInventoryEntryWithoutAnyStockWrite()
    {
        InventoryIssue salesOut = issue("POSTED");
        salesOut.setIssueType("SALES_OUT");
        salesOut.setSourceDocType("SALES_DELIVERY");
        when(issueMapper.selectById(ISSUE_ID)).thenReturn(salesOut);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> issueService.reverseIssueFromInventory(ISSUE_ID, OPERATOR));

        assertTrue(ex.getMessage().contains("发货单"), "报错必须指向正确入口：" + ex.getMessage());
        // 半态防线：连锁单和红字流水都不能发生，销售发货状态与订单已发量仍由发货单红冲编排
        verify(issueMapper, never()).selectByIdForUpdate(ISSUE_ID);
        verify(postingService, never()).reverseOutbound(anyLong(), any());
        verify(issueMapper, never()).updateById(any(InventoryIssue.class));
    }

    @Test
    void productionPickIssuePassesInventoryEntryGuardAndReverses()
    {
        InventoryIssue posted = issue("POSTED");
        when(issueMapper.selectById(ISSUE_ID)).thenReturn(posted);
        when(issueMapper.selectByIdForUpdate(ISSUE_ID)).thenReturn(posted);
        when(itemMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(items());
        when(postingService.reverseOutbound(ISSUE_ID, OPERATOR)).thenReturn(2);
        when(reverseHandlers.stream()).thenReturn(Stream.of(handler));
        when(handler.supports(posted)).thenReturn(true);

        assertEquals(2, issueService.reverseIssueFromInventory(ISSUE_ID, OPERATOR));

        verify(handler, times(1)).onIssueReversed(eq(posted), any(), eq(OPERATOR));
    }

    @Test
    void repairPartIssueIsReversibleFromInventoryBecauseCostIsDerivedRead()
    {
        InventoryIssue repairPart = issue("POSTED");
        repairPart.setIssueType("REPAIR_PART");
        repairPart.setSourceDocType("ASSET_REPAIR");
        when(issueMapper.selectById(ISSUE_ID)).thenReturn(repairPart);
        when(issueMapper.selectByIdForUpdate(ISSUE_ID)).thenReturn(repairPart);
        when(itemMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(items());
        when(postingService.reverseOutbound(ISSUE_ID, OPERATOR)).thenReturn(2);
        when(reverseHandlers.stream()).thenReturn(Stream.of(handler));
        when(handler.supports(repairPart)).thenReturn(false);

        assertEquals(2, issueService.reverseIssueFromInventory(ISSUE_ID, OPERATOR));

        // 维修备件成本按 doc_status='POSTED' 派生读，置 REVERSED 即自动出账，无需台账回写
        verify(handler, never()).onIssueReversed(any(), any(), any());
    }

    @Test
    void internalEntryStillReversesSalesOutForDeliveryOrchestration()
    {
        // 反向锁死：发货单红冲编排（SalesDeliveryServiceImpl.reverseDelivery）走的是不带守卫的
        // reverseIssue，若把守卫下沉到该方法会直接打断既有销售红冲链路。
        InventoryIssue salesOut = issue("POSTED");
        salesOut.setIssueType("SALES_OUT");
        salesOut.setSourceDocType("SALES_DELIVERY");
        when(issueMapper.selectByIdForUpdate(ISSUE_ID)).thenReturn(salesOut);
        when(itemMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(items());
        when(postingService.reverseOutbound(ISSUE_ID, OPERATOR)).thenReturn(2);
        when(reverseHandlers.stream()).thenReturn(Stream.of(handler));
        when(handler.supports(salesOut)).thenReturn(false);

        assertEquals(2, issueService.reverseIssue(ISSUE_ID, OPERATOR));

        verify(handler, never()).onIssueReversed(any(), any(), any());
    }

    @Test
    void missingIssueRejectedFromInventoryEntryWithoutLock()
    {
        when(issueMapper.selectById(ISSUE_ID)).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> issueService.reverseIssueFromInventory(ISSUE_ID, OPERATOR));

        assertEquals("出库单不存在或已删除", ex.getMessage());
        verify(issueMapper, never()).selectByIdForUpdate(ISSUE_ID);
    }

    @Test
    void redFlushSkippedWhenStockNotActuallyReversed()
    {
        // 红字流水被其它链路冲平（reverseOutbound 返回 0）：库存没回补就不该扣台账
        when(issueMapper.selectByIdForUpdate(ISSUE_ID)).thenReturn(issue("POSTED"));
        when(itemMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(items());
        when(postingService.reverseOutbound(ISSUE_ID, OPERATOR)).thenReturn(0);

        assertEquals(0, issueService.reverseIssue(ISSUE_ID, OPERATOR));

        verify(reverseHandlers, never()).stream();
        verify(handler, never()).onIssueReversed(any(), any(), any());
    }

    @Test
    void handlerNotOwningSourceDocTypeIsSkipped()
    {
        InventoryIssue posted = issue("POSTED");
        posted.setIssueType("SALES_OUT");
        posted.setSourceDocType("SALES_ORDER");
        when(issueMapper.selectByIdForUpdate(ISSUE_ID)).thenReturn(posted);
        when(itemMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(items());
        when(postingService.reverseOutbound(ISSUE_ID, OPERATOR)).thenReturn(2);
        when(reverseHandlers.stream()).thenReturn(Stream.of(handler));
        when(handler.supports(posted)).thenReturn(false);

        assertEquals(2, issueService.reverseIssue(ISSUE_ID, OPERATOR));

        verify(handler, never()).onIssueReversed(any(), any(), any());
    }
}
