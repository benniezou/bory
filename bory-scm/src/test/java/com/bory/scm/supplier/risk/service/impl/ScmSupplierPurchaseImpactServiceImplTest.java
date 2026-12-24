package com.bory.scm.supplier.risk.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import com.bory.scm.supplier.master.domain.ScmSupplier;
import com.bory.scm.supplier.master.mapper.ScmSupplierMapper;
import com.bory.scm.supplier.master.support.ScmNumberService;
import com.bory.scm.supplier.risk.domain.ScmSupplierPurchaseImpact;
import com.bory.scm.supplier.risk.domain.ScmSupplierPurchaseImpactItem;
import com.bory.scm.supplier.risk.domain.ScmSupplierRiskEvent;
import com.bory.scm.supplier.risk.dto.ScmSupplierRiskDtos.ImpactDecisionRequest;
import com.bory.scm.supplier.risk.dto.ScmSupplierRiskDtos.ImpactItemDecisionRequest;
import com.bory.scm.supplier.risk.dto.ScmSupplierRiskDtos.ImpactItemInput;
import com.bory.scm.supplier.risk.dto.ScmSupplierRiskDtos.PurchaseImpactCreateRequest;
import com.bory.scm.supplier.risk.mapper.ScmSupplierBusinessRestrictionMapper;
import com.bory.scm.supplier.risk.mapper.ScmSupplierPurchaseImpactItemMapper;
import com.bory.scm.supplier.risk.mapper.ScmSupplierPurchaseImpactMapper;
import com.bory.scm.supplier.risk.mapper.ScmSupplierRiskAssessmentMapper;
import com.bory.scm.supplier.risk.mapper.ScmSupplierRiskEventMapper;
import com.bory.scm.supplier.risk.vo.ScmSupplierRiskVOs.ImpactDetailVO;
import com.bory.scm.supplier.risk.vo.ScmSupplierRiskVOs.ImpactItemVO;

class ScmSupplierPurchaseImpactServiceImplTest
{
    private ScmSupplierPurchaseImpactMapper impactMapper;
    private ScmSupplierPurchaseImpactItemMapper itemMapper;
    private ScmSupplierMapper supplierMapper;
    private ScmSupplierRiskEventMapper eventMapper;
    private ScmSupplierRiskAssessmentMapper assessmentMapper;
    private ScmSupplierBusinessRestrictionMapper restrictionMapper;
    private ScmNumberService numberService;
    private ScmSupplierPurchaseImpactServiceImpl service;

    @BeforeEach
    void setUp()
    {
        initTableInfo(ScmSupplierPurchaseImpact.class);
        initTableInfo(ScmSupplierPurchaseImpactItem.class);
        impactMapper = mock(ScmSupplierPurchaseImpactMapper.class);
        itemMapper = mock(ScmSupplierPurchaseImpactItemMapper.class);
        supplierMapper = mock(ScmSupplierMapper.class);
        eventMapper = mock(ScmSupplierRiskEventMapper.class);
        assessmentMapper = mock(ScmSupplierRiskAssessmentMapper.class);
        restrictionMapper = mock(ScmSupplierBusinessRestrictionMapper.class);
        numberService = mock(ScmNumberService.class);
        when(impactMapper.insert(any(ScmSupplierPurchaseImpact.class))).thenReturn(1);
        when(impactMapper.updateById(any(ScmSupplierPurchaseImpact.class))).thenReturn(1);
        when(itemMapper.insert(any(ScmSupplierPurchaseImpactItem.class))).thenReturn(1);
        when(itemMapper.updateById(any(ScmSupplierPurchaseImpactItem.class))).thenReturn(1);
        when(numberService.next(eq("SCM_SUPPLIER_PURCHASE_IMPACT"), anyLong()))
                .thenReturn("SCM-PI-202612-000001");
        ScmSupplier supplier = new ScmSupplier();
        supplier.setId(10L);
        supplier.setDeleted(0);
        when(supplierMapper.selectById(10L)).thenReturn(supplier);
        service = new ScmSupplierPurchaseImpactServiceImpl(impactMapper, itemMapper, supplierMapper,
                eventMapper, assessmentMapper, restrictionMapper, numberService);
    }

    private static void initTableInfo(Class<?> type)
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, type);
    }

    private static ImpactItemInput item(String lineId, String ordered, String delivered, String received,
            String unfulfilled, String status)
    {
        return new ImpactItemInput(lineId, lineId + "-NO", 100L, 200L, 300L, 30L, 40L, 50L,
                new BigDecimal(ordered), new BigDecimal(delivered), new BigDecimal(received),
                new BigDecimal(unfulfilled), status, "处置说明");
    }

    @Test
    void createImpactStoresSnapshotQuantitiesAndAllItems()
    {
        PurchaseImpactCreateRequest request = new PurchaseImpactCreateRequest(10L, "PUR", "PO-1", "v1",
                70L, 80L, 90L, "REVIEW_REQUIRED", "需复核", List.of(
                        item("LINE-1", "100", "20", "10", "80", "REVIEW_REQUIRED"),
                        item("LINE-2", "50", "50", "50", "0", "CONTINUE")));
        ScmSupplierRiskEvent event = new ScmSupplierRiskEvent();
        event.setId(70L);
        when(eventMapper.selectById(70L)).thenReturn(event);
        when(assessmentMapper.selectById(80L)).thenReturn(new com.bory.scm.supplier.risk.domain.ScmSupplierRiskAssessment());
        when(restrictionMapper.selectById(90L)).thenReturn(new com.bory.scm.supplier.risk.domain.ScmSupplierBusinessRestriction());

        ImpactDetailVO result = service.createImpact(request, 99L);

        ArgumentCaptor<ScmSupplierPurchaseImpact> pCap = ArgumentCaptor.forClass(
                ScmSupplierPurchaseImpact.class);
        verify(impactMapper).insert(pCap.capture());
        ScmSupplierPurchaseImpact impact = pCap.getValue();
        assertNotNull(impact.getId());
        assertEquals("SCM-PI-202612-000001", impact.getImpactCode());
        assertEquals(10L, impact.getSupplierId());
        assertEquals("PUR", impact.getSourceSystem());
        assertEquals("PO-1", impact.getSourceOrderId());
        assertEquals("v1", impact.getSourceOrderVersion());
        assertEquals(70L, impact.getRiskEventId());
        assertEquals(80L, impact.getRiskAssessmentId());
        assertEquals(90L, impact.getRestrictionId());
        assertEquals("REVIEW_REQUIRED", impact.getImpactStatus());
        assertEquals("需复核", impact.getImpactSummary());
        assertNotNull(impact.getEvaluatedAt());
        assertNull(impact.getResolvedAt());
        assertNotNull(impact.getCreatedAt());
        verify(numberService).next("SCM_SUPPLIER_PURCHASE_IMPACT", impact.getId());

        ArgumentCaptor<ScmSupplierPurchaseImpactItem> iCap = ArgumentCaptor.forClass(
                ScmSupplierPurchaseImpactItem.class);
        verify(itemMapper, times(2)).insert(iCap.capture());
        ScmSupplierPurchaseImpactItem first = iCap.getAllValues().get(0);
        assertEquals(impact.getId(), first.getPurchaseImpactId());
        assertEquals("LINE-1", first.getSourceOrderLineId());
        assertEquals("LINE-1-NO", first.getSourceOrderLineNo());
        assertEquals(100L, first.getMaterialId());
        assertEquals(200L, first.getSupplyQualificationId());
        assertEquals(300L, first.getQualificationVersionId());
        assertEquals(0, new BigDecimal("100").compareTo(first.getOrderedQuantity()));
        assertEquals(0, new BigDecimal("20").compareTo(first.getDeliveredQuantity()));
        assertEquals(0, new BigDecimal("10").compareTo(first.getReceivedQuantity()));
        assertEquals(0, new BigDecimal("80").compareTo(first.getUnfulfilledQuantity()));
        assertEquals("REVIEW_REQUIRED", first.getImpactStatus());
        assertEquals("处置说明", first.getDecisionReason());
        assertEquals(2, result.items().size());
    }

    @Test
    void createImpactRejectsDuplicateOrderLinesAndDirectBlockOnDeliveredButNotReceivedGoods()
    {
        PurchaseImpactCreateRequest duplicate = new PurchaseImpactCreateRequest(10L, "PUR", "PO-1", null,
                null, null, null, "REVIEW_REQUIRED", null, List.of(
                        item("LINE-1", "100", "0", "0", "100", "REVIEW_REQUIRED"),
                        item("LINE-1", "50", "0", "0", "50", "REVIEW_REQUIRED")));
        ServiceException dup = assertThrows(ServiceException.class,
                () -> service.createImpact(duplicate, 99L));
        assertEquals("采购影响明细订单行重复：LINE-1", dup.getMessage());

        PurchaseImpactCreateRequest inTransit = new PurchaseImpactCreateRequest(10L, "PUR", "PO-1", null,
                null, null, null, "SUSPENDED", null, List.of(
                        item("LINE-1", "100", "60", "20", "80", "SUSPENDED")));
        ServiceException blocked = assertThrows(ServiceException.class,
                () -> service.createImpact(inTransit, 99L));
        assertEquals("已发货未收货的采购行不能直接禁止收货或取消", blocked.getMessage());
    }

    @Test
    void updateImpactDecisionSetsResolvedAtWhenResolved()
    {
        ScmSupplierPurchaseImpact impact = new ScmSupplierPurchaseImpact();
        impact.setId(900L);
        impact.setImpactStatus("REVIEW_REQUIRED");
        impact.setCreatedAt(LocalDateTime.now().minusHours(1));
        when(impactMapper.selectByIdForUpdate(900L)).thenReturn(impact);

        service.updateImpactDecision(900L, new ImpactDecisionRequest("CONTINUE", "已确认继续执行", true),
                99L);

        assertEquals("CONTINUE", impact.getImpactStatus());
        assertEquals("已确认继续执行", impact.getImpactSummary());
        assertNotNull(impact.getResolvedAt());
        assertNotNull(impact.getUpdatedAt());
        verify(impactMapper).updateById(impact);
    }

    @Test
    void updateItemDecisionRequiresAuthoritativeQuantityConfirmationAndValidatesInTransit()
    {
        ScmSupplierPurchaseImpactItem existing = new ScmSupplierPurchaseImpactItem();
        existing.setId(950L);
        existing.setPurchaseImpactId(900L);
        existing.setSourceOrderLineId("LINE-1");
        existing.setMaterialId(100L);
        existing.setOrderedQuantity(new BigDecimal("100"));
        existing.setDeliveredQuantity(new BigDecimal("60"));
        existing.setReceivedQuantity(new BigDecimal("20"));
        existing.setUnfulfilledQuantity(new BigDecimal("80"));
        existing.setImpactStatus("REVIEW_REQUIRED");
        when(itemMapper.selectById(950L)).thenReturn(existing);

        ServiceException unconfirmed = assertThrows(ServiceException.class,
                () -> service.updateImpactItemDecision(900L, 950L, new ImpactItemDecisionRequest(
                        "REVIEW_REQUIRED", "复核", null, null, null, null, false), 99L));
        assertEquals("更新采购影响处置前必须重新确认PUR/WMS权威数量", unconfirmed.getMessage());

        ServiceException blocked = assertThrows(ServiceException.class,
                () -> service.updateImpactItemDecision(900L, 950L, new ImpactItemDecisionRequest(
                        "SUSPENDED", "暂停", new BigDecimal("100"), new BigDecimal("60"),
                        new BigDecimal("20"), new BigDecimal("80"), true), 99L));
        assertEquals("已发货未收货的采购行不能直接禁止收货或取消", blocked.getMessage());

        ImpactItemVO updated = service.updateImpactItemDecision(900L, 950L,
                new ImpactItemDecisionRequest("REVIEW_REQUIRED", "已重新核对数量",
                        new BigDecimal("100"), new BigDecimal("70"), new BigDecimal("25"),
                        new BigDecimal("75"), true), 99L);
        assertEquals(new BigDecimal("70"), existing.getDeliveredQuantity());
        assertEquals(new BigDecimal("25"), existing.getReceivedQuantity());
        assertEquals(new BigDecimal("75"), existing.getUnfulfilledQuantity());
        assertNotNull(existing.getEvaluatedAt());
        assertEquals("已重新核对数量", updated.decisionReason());
        verify(itemMapper).updateById(existing);
    }
}
