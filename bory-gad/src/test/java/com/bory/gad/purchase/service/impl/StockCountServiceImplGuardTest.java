package com.bory.gad.purchase.service.impl;

import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.purchase.PurchaseGuardTestBase;
import com.bory.gad.purchase.PurchaseTestSupport;
import com.bory.gad.purchase.constants.SupplyActions;
import com.bory.gad.purchase.constants.SupplyPermissions;
import com.bory.gad.purchase.domain.Item;
import com.bory.gad.purchase.domain.StockCount;
import com.bory.gad.purchase.domain.StockCountLine;
import com.bory.gad.purchase.dto.StockCountEntryRequest;
import com.bory.gad.purchase.mapper.ItemMapper;
import com.bory.gad.purchase.mapper.StockBalanceMapper;
import com.bory.gad.purchase.mapper.StockCountLineMapper;
import com.bory.gad.purchase.mapper.StockCountMapper;
import com.bory.gad.purchase.vo.StockCountLineVO;
import com.bory.gad.purchase.vo.StockCountVO;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 库存盘点：盲盘账面数裁剪、计数人不得审批、审核/过账角色隔离、已过账禁取消。
 */
class StockCountServiceImplGuardTest extends PurchaseGuardTestBase {

    private StockCountMapper countMapper;

    private StockCountLineMapper lineMapper;

    private StockBalanceMapper balanceMapper;

    private ItemMapper itemMapper;

    private StockCountTxService txService;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private BusinessNumberGenerator numberGenerator;

    private StockCountServiceImpl service;

    @BeforeAll
    static void initTables() {
        PurchaseTestSupport.initTableInfo();
    }

    @BeforeEach
    void setUp() {
        countMapper = mock(StockCountMapper.class);
        lineMapper = mock(StockCountLineMapper.class);
        balanceMapper = mock(StockBalanceMapper.class);
        itemMapper = mock(ItemMapper.class);
        txService = mock(StockCountTxService.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        service = new StockCountServiceImpl(countMapper, lineMapper, balanceMapper, itemMapper,
                txService, idempotencyGuard, companyScopeResolver, numberGenerator);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
    }

    private StockCount count(long id, String status) {
        StockCount count = new StockCount();
        count.setId(id);
        count.setCompanyId(1L);
        count.setCountNo("GAD-CT-000001");
        count.setStatus(status);
        count.setOwnerId(8L);
        count.setCreatedBy(9L);
        count.setSubmittedBy(7L);
        count.setReviewerId(5L);
        return count;
    }

    private StockCountLine line(long id, long counterId, long recounterId) {
        StockCountLine line = new StockCountLine();
        line.setId(id);
        line.setCountId(50L);
        line.setLineNo(1);
        line.setItemId(5L);
        line.setLocationId(6L);
        line.setLotNo("");
        line.setUnitCode("PCS");
        line.setBookQty(new BigDecimal("10"));
        line.setCountedQty(new BigDecimal("8"));
        line.setDifferenceQty(new BigDecimal("-2"));
        line.setCounterId(counterId);
        line.setRecounterId(recounterId);
        line.setLineStatus(StockCountLine.LINE_COUNTED);
        return line;
    }

    private Item item(long id) {
        Item item = new Item();
        item.setId(id);
        item.setItemCode("IT-" + id);
        item.setItemName("物品" + id);
        return item;
    }

    @Test
    void detail_blindCountTrimsBookQtyAndDifferenceWithoutPermission() {
        when(txService.selectInCompany(1L, 50L)).thenReturn(count(50L, StockCount.STATUS_COUNTING));
        when(lineMapper.selectList(any())).thenReturn(List.of(line(60L, 5L, 6L)));
        when(itemMapper.selectBatchIds(anyList())).thenReturn(List.of(item(5L)));

        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class)) {
            security.when(() -> SecurityUtils.hasPermi(SupplyPermissions.COUNT_VIEW_BOOK)).thenReturn(false);

            StockCountVO vo = service.detail(1L, 50L);

            assertEquals(1, vo.getLines().size());
            StockCountLineVO lineVO = vo.getLines().get(0);
            assertNull(lineVO.getBookQty());
            assertNull(lineVO.getDifferenceQty());
            assertEquals("8", lineVO.getCountedQty());
            assertEquals("IT-5", lineVO.getItemCode());
        }
    }

    @Test
    void detail_withViewBookPermissionKeepsBookQtyAndDifference() {
        when(txService.selectInCompany(1L, 50L)).thenReturn(count(50L, StockCount.STATUS_COUNTING));
        when(lineMapper.selectList(any())).thenReturn(List.of(line(60L, 5L, 6L)));
        when(itemMapper.selectBatchIds(anyList())).thenReturn(List.of(item(5L)));

        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class)) {
            security.when(() -> SecurityUtils.hasPermi(SupplyPermissions.COUNT_VIEW_BOOK)).thenReturn(true);

            StockCountVO vo = service.detail(1L, 50L);

            StockCountLineVO lineVO = vo.getLines().get(0);
            assertEquals("10", lineVO.getBookQty());
            assertEquals("-2", lineVO.getDifferenceQty());
        }
    }

    @Test
    void approve_byOwnerIsRejected() {
        StockCount current = count(50L, StockCount.STATUS_SUBMITTED);
        current.setOwnerId(2L);
        when(txService.selectInCompany(1L, 50L)).thenReturn(current);
        when(lineMapper.selectList(any())).thenReturn(List.of(line(60L, 5L, 6L)));
        setOperator(2L);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.approve(1L, 50L, "同意", "k"));

        assertTrue(ex.getMessage().contains("不能由盘点负责人/制单人/提交人本人审批"));
        verify(txService, never()).transition(any(), any(), anyString(), any(), any(), any(), any(),
                any(), any(), anyString(), anyString());
    }

    @Test
    void approve_byParticipatingCounterIsRejected() {
        StockCount current = count(50L, StockCount.STATUS_SUBMITTED);
        when(txService.selectInCompany(1L, 50L)).thenReturn(current);
        when(lineMapper.selectList(any())).thenReturn(List.of(line(60L, 2L, 6L)));
        setOperator(2L);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.approve(1L, 50L, "同意", "k"));

        assertTrue(ex.getMessage().contains("参与本盘点单计数/复盘的人员不能审批"));
    }

    @Test
    void approve_byIndependentReviewerDelegates() {
        StockCount current = count(50L, StockCount.STATUS_SUBMITTED);
        when(txService.selectInCompany(1L, 50L)).thenReturn(current);
        when(lineMapper.selectList(any())).thenReturn(List.of(line(60L, 5L, 6L)));
        setOperator(2L);

        service.approve(1L, 50L, "同意", "k");

        ArgumentCaptor<StockCount> patchCaptor = ArgumentCaptor.forClass(StockCount.class);
        verify(txService).transition(eq(1L), eq(50L), eq(StockCount.STATUS_SUBMITTED),
                patchCaptor.capture(), eq(SupplyActions.CONFIRM), any(), eq(StockCount.REVIEW_APPROVED),
                eq("同意"), eq(operator), eq("k"), anyString());
        StockCount patch = patchCaptor.getValue();
        assertEquals(StockCount.STATUS_APPROVED, patch.getStatus());
        assertEquals(StockCount.REVIEW_APPROVED, patch.getReviewResult());
        assertEquals(Long.valueOf(2L), patch.getReviewerId());
    }

    @Test
    void post_byReviewerIsRejected() {
        StockCount current = count(50L, StockCount.STATUS_APPROVED);
        current.setReviewerId(2L);
        when(txService.selectInCompany(1L, 50L)).thenReturn(current);
        when(lineMapper.selectList(any())).thenReturn(List.of(line(60L, 5L, 6L)));
        setOperator(2L);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.post(1L, 50L, "k"));

        assertTrue(ex.getMessage().contains("过账人不能是盘点负责人、制单人、提交人或审核人本人"));
        verify(txService, never()).post(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void post_byRecounterIsRejected() {
        StockCount current = count(50L, StockCount.STATUS_APPROVED);
        when(txService.selectInCompany(1L, 50L)).thenReturn(current);
        when(lineMapper.selectList(any())).thenReturn(List.of(line(60L, 6L, 2L)));
        setOperator(2L);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.post(1L, 50L, "k"));

        assertTrue(ex.getMessage().contains("参与本盘点单计数/复盘的人员不能过账"));
    }

    @Test
    void post_byIndependentPosterDelegates() {
        StockCount current = count(50L, StockCount.STATUS_APPROVED);
        when(txService.selectInCompany(1L, 50L)).thenReturn(current);
        when(lineMapper.selectList(any())).thenReturn(List.of(line(60L, 5L, 6L)));
        setOperator(2L);

        service.post(1L, 50L, "k");

        verify(txService).post(eq(1L), eq(current), eq(operator), eq("k"), anyString());
    }

    @Test
    void cancel_ofPostedCountIsRejected() {
        when(txService.selectInCompany(1L, 50L)).thenReturn(count(50L, StockCount.STATUS_POSTED));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.cancel(1L, 50L, "撤销", "k"));

        assertTrue(ex.getMessage().contains("已过账的盘点单不能取消"));
    }

    @Test
    void entry_withoutItemsIsRejected() {
        when(txService.selectInCompany(1L, 50L)).thenReturn(count(50L, StockCount.STATUS_COUNTING));
        StockCountEntryRequest request = new StockCountEntryRequest();

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.entry(1L, 50L, request, "k"));

        assertTrue(ex.getMessage().contains("请至少填写一行录入明细"));
    }
}
