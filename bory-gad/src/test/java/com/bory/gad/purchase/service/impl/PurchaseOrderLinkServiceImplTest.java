package com.bory.gad.purchase.service.impl;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.purchase.PurchaseGuardTestBase;
import com.bory.gad.purchase.PurchaseTestSupport;
import com.bory.gad.purchase.domain.PurchaseOrderLink;
import com.bory.gad.purchase.domain.Requisition;
import com.bory.gad.purchase.domain.RequisitionLine;
import com.bory.gad.purchase.dto.PurchaseOrderLinkUpsertRequest;
import com.bory.gad.purchase.mapper.PurchaseOrderLinkMapper;
import com.bory.gad.purchase.mapper.RequisitionLineMapper;
import com.bory.gad.purchase.mapper.RequisitionMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 采购申请行与采购订单行关联：申请归属校验、重复关联互斥、逻辑解绑留痕。
 */
class PurchaseOrderLinkServiceImplTest extends PurchaseGuardTestBase {

    private PurchaseOrderLinkMapper linkMapper;

    private RequisitionMapper requisitionMapper;

    private RequisitionLineMapper requisitionLineMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private AuditTrail auditTrail;

    private PurchaseOrderLinkServiceImpl service;

    @BeforeAll
    static void initTables() {
        PurchaseTestSupport.initTableInfo();
    }

    @BeforeEach
    void setUp() {
        linkMapper = mock(PurchaseOrderLinkMapper.class);
        requisitionMapper = mock(RequisitionMapper.class);
        requisitionLineMapper = mock(RequisitionLineMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        auditTrail = mock(AuditTrail.class);
        service = new PurchaseOrderLinkServiceImpl(linkMapper, requisitionMapper, requisitionLineMapper,
                idempotencyGuard, companyScopeResolver, auditTrail);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
    }

    private PurchaseOrderLinkUpsertRequest request() {
        PurchaseOrderLinkUpsertRequest request = new PurchaseOrderLinkUpsertRequest();
        request.setCompanyId(1L);
        request.setRequestId(10L);
        request.setRequestLineId(11L);
        request.setPurchaseOrderId(20L);
        request.setPurchaseOrderNo("PO-2026-001");
        request.setPurchaseOrderLineId(21L);
        request.setSupplierId(30L);
        request.setOrderedQty(new BigDecimal("5"));
        request.setOrderStatus("ORDERED");
        request.setSourceEventId("EVT-001");
        return request;
    }

    private Requisition requisition() {
        Requisition requisition = new Requisition();
        requisition.setId(10L);
        requisition.setCompanyId(1L);
        requisition.setRequestNo("GAD-PR-000001");
        return requisition;
    }

    private RequisitionLine requisitionLine(long id) {
        RequisitionLine line = new RequisitionLine();
        line.setId(id);
        line.setRequestId(10L);
        line.setLineNo(1);
        return line;
    }

    @Test
    void create_nonPositiveOrderedQtyIsRejected() {
        PurchaseOrderLinkUpsertRequest request = request();
        request.setOrderedQty(BigDecimal.ZERO);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("关联订单数量必须大于 0"));
    }

    @Test
    void create_missingRequisitionIsRejected() {
        when(requisitionMapper.selectOne(any())).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request(), "k"));

        assertTrue(ex.getMessage().contains("采购申请不存在或无权访问"));
    }

    @Test
    void create_requestLineNotBelongingToRequisitionIsRejected() {
        when(requisitionMapper.selectOne(any())).thenReturn(requisition());
        when(requisitionLineMapper.selectByRequest(10L)).thenReturn(List.of(requisitionLine(99L)));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request(), "k"));

        assertTrue(ex.getMessage().contains("采购申请行不存在或不属于该采购申请"));
    }

    @Test
    void create_duplicateLinkIsRejected() {
        when(requisitionMapper.selectOne(any())).thenReturn(requisition());
        when(requisitionLineMapper.selectByRequest(10L)).thenReturn(List.of(requisitionLine(11L)));
        when(linkMapper.selectCount(any())).thenReturn(1L);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request(), "k"));

        assertTrue(ex.getMessage().contains("该采购申请行与采购订单行已建立关联"));
        verify(linkMapper, never()).insert(any(PurchaseOrderLink.class));
    }

    @Test
    void create_validRequestInsertsLinkAndRecordsAudit() {
        when(requisitionMapper.selectOne(any())).thenReturn(requisition());
        when(requisitionLineMapper.selectByRequest(10L)).thenReturn(List.of(requisitionLine(11L)));
        when(linkMapper.selectCount(any())).thenReturn(0L);
        when(linkMapper.insert(any(PurchaseOrderLink.class))).thenAnswer(invocation -> {
            PurchaseOrderLink link = invocation.getArgument(0);
            link.setId(777L);
            return 1;
        });

        String result = service.create(request(), "k");

        assertEquals("777", result);
        ArgumentCaptor<PurchaseOrderLink> captor = ArgumentCaptor.forClass(PurchaseOrderLink.class);
        verify(linkMapper).insert(captor.capture());
        PurchaseOrderLink link = captor.getValue();
        assertEquals(Long.valueOf(1L), link.getCompanyId());
        assertEquals(Long.valueOf(10L), link.getRequestId());
        assertEquals(Long.valueOf(11L), link.getRequestLineId());
        assertEquals(Long.valueOf(20L), link.getPurchaseOrderId());
        assertEquals("PO-2026-001", link.getPurchaseOrderNo());
        assertEquals(Long.valueOf(21L), link.getPurchaseOrderLineId());
        assertEquals(Long.valueOf(30L), link.getSupplierId());
        assertEquals(new BigDecimal("5"), link.getOrderedQty());
        assertEquals("ORDERED", link.getOrderStatus());
        assertEquals("EVT-001", link.getSourceEventId());
        assertNotNull(link.getLinkedAt());
        assertNotNull(link.getCreatedAt());
        verify(auditTrail).logStatus(1L, "GAD_PURCHASE_ORDER_LINK", 777L, StatusLog.DIM_BUSINESS,
                null, "LINKED", "CREATE", operator, null);
        verify(idempotencyGuard).record(eq("GAD_PURCHASE_ORDER_LINK"), eq("k"), anyString(),
                eq(777L), eq(1L), eq(2L));
    }

    @Test
    void remove_missingLinkIsRejected() {
        when(linkMapper.selectOne(any())).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.remove(1L, 777L, "k"));

        assertTrue(ex.getMessage().contains("关联记录不存在或无权访问"));
    }

    @Test
    void remove_existingLinkDeletesAndLogsUnlink() {
        PurchaseOrderLink link = new PurchaseOrderLink();
        link.setId(777L);
        link.setCompanyId(1L);
        when(linkMapper.selectOne(any())).thenReturn(link);
        when(linkMapper.delete(any())).thenReturn(1);

        service.remove(1L, 777L, "k");

        verify(linkMapper).delete(any());
        verify(auditTrail).logStatus(1L, "GAD_PURCHASE_ORDER_LINK", 777L, StatusLog.DIM_BUSINESS,
                "LINKED", "UNLINKED", "REMOVE", operator, null);
        verify(idempotencyGuard).record(eq("GAD_PURCHASE_ORDER_LINK"), eq("k"), anyString(),
                eq(777L), eq(1L), eq(2L));
    }
}
