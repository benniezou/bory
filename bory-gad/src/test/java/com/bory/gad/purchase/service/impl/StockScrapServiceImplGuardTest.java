package com.bory.gad.purchase.service.impl;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.purchase.PurchaseGuardTestBase;
import com.bory.gad.purchase.PurchaseTestSupport;
import com.bory.gad.purchase.constants.SupplyActions;
import com.bory.gad.purchase.domain.StockScrap;
import com.bory.gad.purchase.domain.StockScrapLine;
import com.bory.gad.purchase.mapper.ItemMapper;
import com.bory.gad.purchase.mapper.StockScrapLineMapper;
import com.bory.gad.purchase.mapper.StockScrapMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 库存报废：自审隔离、处置人隔离、已过账禁取消、动作列表可见性。
 */
class StockScrapServiceImplGuardTest extends PurchaseGuardTestBase {

    private StockScrapMapper scrapMapper;

    private StockScrapLineMapper lineMapper;

    private ItemMapper itemMapper;

    private StockScrapTxService txService;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private BusinessNumberGenerator numberGenerator;

    private StockScrapServiceImpl service;

    @BeforeAll
    static void initTables() {
        PurchaseTestSupport.initTableInfo();
    }

    @BeforeEach
    void setUp() {
        scrapMapper = mock(StockScrapMapper.class);
        lineMapper = mock(StockScrapLineMapper.class);
        itemMapper = mock(ItemMapper.class);
        txService = mock(StockScrapTxService.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        service = new StockScrapServiceImpl(scrapMapper, lineMapper, itemMapper, txService,
                idempotencyGuard, companyScopeResolver, numberGenerator);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
    }

    private StockScrap scrap(long id, String status) {
        StockScrap scrap = new StockScrap();
        scrap.setId(id);
        scrap.setCompanyId(1L);
        scrap.setScrapNo("GAD-SC-000001");
        scrap.setStatus(status);
        scrap.setCreatedBy(8L);
        scrap.setApplicantId(9L);
        return scrap;
    }

    private StockScrapLine line(long id) {
        StockScrapLine line = new StockScrapLine();
        line.setId(id);
        line.setScrapId(10L);
        line.setLineNo(1);
        line.setItemId(5L);
        line.setLocationId(6L);
        line.setScrapQty(new BigDecimal("2"));
        return line;
    }

    @Test
    void approve_byApplicantOrCreatorIsRejected() {
        StockScrap current = scrap(10L, StockScrap.STATUS_SUBMITTED);
        current.setCreatedBy(2L);
        when(txService.selectInCompany(1L, 10L)).thenReturn(current);
        setOperator(2L);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.approve(1L, 10L, "同意", "k"));

        assertTrue(ex.getMessage().contains("不能由申请人/制单人本人审批"));
        verify(txService, never()).approve(any(), any(), anyList(), any(), any(), any(), any(), any());
    }

    @Test
    void approve_byOtherDelegatesWithReviewerStamp() {
        StockScrap current = scrap(10L, StockScrap.STATUS_SUBMITTED);
        when(txService.selectInCompany(1L, 10L)).thenReturn(current);
        when(lineMapper.selectList(any())).thenReturn(List.of(line(100L)));
        setOperator(3L);

        service.approve(1L, 10L, "同意", "k");

        ArgumentCaptor<StockScrap> patchCaptor = ArgumentCaptor.forClass(StockScrap.class);
        verify(txService).approve(eq(1L), eq(current), anyList(), patchCaptor.capture(),
                eq("同意"), eq(operator), eq("k"), anyString());
        StockScrap patch = patchCaptor.getValue();
        assertEquals(StockScrap.STATUS_APPROVED, patch.getStatus());
        assertEquals(StockScrap.REVIEW_APPROVED, patch.getReviewResult());
        assertEquals(Long.valueOf(3L), patch.getReviewerId());
        assertEquals("同意", patch.getReviewComment());
    }

    @Test
    void dispose_byReviewerIsRejected() {
        StockScrap current = scrap(10L, StockScrap.STATUS_APPROVED);
        current.setReviewerId(3L);
        when(txService.selectInCompany(1L, 10L)).thenReturn(current);
        setOperator(3L);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.dispose(1L, 10L, "k"));

        assertTrue(ex.getMessage().contains("处置人不能是申请人、制单人或审核人本人"));
        verify(txService, never()).dispose(any(), any(), anyList(), any(), any(), any());
    }

    @Test
    void dispose_byUnrelatedOperatorDelegates() {
        StockScrap current = scrap(10L, StockScrap.STATUS_APPROVED);
        current.setReviewerId(3L);
        when(txService.selectInCompany(1L, 10L)).thenReturn(current);
        when(lineMapper.selectList(any())).thenReturn(List.of(line(100L)));

        service.dispose(1L, 10L, "k");

        verify(txService).dispose(eq(1L), eq(current), anyList(), eq(operator), eq("k"), anyString());
    }

    @Test
    void cancel_ofPostedScrapIsRejected() {
        StockScrap current = scrap(10L, StockScrap.STATUS_POSTED);
        when(txService.selectInCompany(1L, 10L)).thenReturn(current);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.cancel(1L, 10L, "撤销", "k"));

        assertTrue(ex.getMessage().contains("已处置过账的报废单不能取消"));
    }

    @Test
    void cancel_ofApprovedScrapReleasesHoldViaTxService() {
        StockScrap current = scrap(10L, StockScrap.STATUS_APPROVED);
        current.setReviewerId(3L);
        when(txService.selectInCompany(1L, 10L)).thenReturn(current);
        when(lineMapper.selectList(any())).thenReturn(List.of(line(100L)));

        service.cancel(1L, 10L, "取消报废", "k");

        verify(txService).cancel(eq(1L), eq(current), anyList(), eq("取消报废"),
                eq(operator), eq("k"), anyString());
    }

    @Test
    void submit_withoutLinesIsRejected() {
        StockScrap current = scrap(10L, StockScrap.STATUS_DRAFT);
        when(txService.selectInCompany(1L, 10L)).thenReturn(current);
        when(lineMapper.selectList(any())).thenReturn(List.of());

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.submit(1L, 10L, "k"));

        assertTrue(ex.getMessage().contains("报废明细为空，不能提交"));
    }

    @Test
    void availableActions_hideDisposeFromApplicantAndReviewer() {
        StockScrap current = scrap(10L, StockScrap.STATUS_APPROVED);
        current.setReviewerId(3L);
        when(txService.selectInCompany(1L, 10L)).thenReturn(current);

        setOperator(2L);
        List<String> others = service.availableActions(1L, 10L);
        assertTrue(others.contains(SupplyActions.DISPOSE));
        assertTrue(others.contains(SupplyActions.CANCEL));

        setOperator(3L);
        List<String> reviewer = service.availableActions(1L, 10L);
        assertFalse(reviewer.contains(SupplyActions.DISPOSE));
        assertTrue(reviewer.contains(SupplyActions.CANCEL));
    }
}
