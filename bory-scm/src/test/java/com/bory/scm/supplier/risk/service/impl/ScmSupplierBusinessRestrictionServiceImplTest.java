package com.bory.scm.supplier.risk.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;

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
import com.bory.scm.supplier.risk.domain.ScmSupplierBusinessRestriction;
import com.bory.scm.supplier.risk.domain.ScmSupplierBusinessRestrictionHistory;
import com.bory.scm.supplier.risk.domain.ScmSupplierRiskEvent;
import com.bory.scm.supplier.risk.dto.ScmSupplierRiskDtos.OperationReasonRequest;
import com.bory.scm.supplier.risk.dto.ScmSupplierRiskDtos.RestrictionCreateRequest;
import com.bory.scm.supplier.risk.dto.ScmSupplierRiskDtos.RestrictionReleaseRequest;
import com.bory.scm.supplier.risk.mapper.ScmSupplierBusinessRestrictionHistoryMapper;
import com.bory.scm.supplier.risk.mapper.ScmSupplierBusinessRestrictionMapper;
import com.bory.scm.supplier.risk.mapper.ScmSupplierRiskEventMapper;

class ScmSupplierBusinessRestrictionServiceImplTest
{
    private ScmSupplierBusinessRestrictionMapper restrictionMapper;
    private ScmSupplierBusinessRestrictionHistoryMapper historyMapper;
    private ScmSupplierMapper supplierMapper;
    private ScmSupplierRiskEventMapper eventMapper;
    private ScmNumberService numberService;
    private ScmSupplierBusinessRestrictionServiceImpl service;

    @BeforeEach
    void setUp()
    {
        initTableInfo(ScmSupplierBusinessRestriction.class);
        initTableInfo(ScmSupplierBusinessRestrictionHistory.class);
        restrictionMapper = mock(ScmSupplierBusinessRestrictionMapper.class);
        historyMapper = mock(ScmSupplierBusinessRestrictionHistoryMapper.class);
        supplierMapper = mock(ScmSupplierMapper.class);
        eventMapper = mock(ScmSupplierRiskEventMapper.class);
        numberService = mock(ScmNumberService.class);
        when(restrictionMapper.insert(any(ScmSupplierBusinessRestriction.class))).thenReturn(1);
        when(restrictionMapper.updateById(any(ScmSupplierBusinessRestriction.class))).thenReturn(1);
        when(historyMapper.insert(any(ScmSupplierBusinessRestrictionHistory.class))).thenReturn(1);
        when(numberService.next(eq("SCM_SUPPLIER_BUSINESS_RESTRICTION"), anyLong()))
                .thenReturn("SCM-BR-202612-000001");
        ScmSupplier supplier = new ScmSupplier();
        supplier.setId(10L);
        supplier.setDeleted(0);
        when(supplierMapper.selectById(10L)).thenReturn(supplier);
        service = new ScmSupplierBusinessRestrictionServiceImpl(restrictionMapper, historyMapper,
                supplierMapper, eventMapper, numberService);
    }

    private static void initTableInfo(Class<?> type)
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, type);
    }

    private static ScmSupplierBusinessRestriction restriction(Long id, String code, String action,
            String sourceType, String sourceRef, String status)
    {
        ScmSupplierBusinessRestriction restriction = new ScmSupplierBusinessRestriction();
        restriction.setId(id);
        restriction.setRestrictionCode(code);
        restriction.setSupplierId(10L);
        restriction.setRestrictionType("RISK");
        restriction.setTargetType("MATERIAL");
        restriction.setTargetId(100L);
        restriction.setMaterialId(100L);
        restriction.setActionCode(action);
        restriction.setSourceType(sourceType);
        restriction.setSourceIdRef(sourceRef);
        restriction.setRestrictionStatus(status);
        restriction.setEffectiveAt(LocalDateTime.now().minusHours(1));
        restriction.setCreatedAt(LocalDateTime.now().minusHours(1));
        return restriction;
    }

    @Test
    void immediateRestrictionIsCreatedActiveWithHistory()
    {
        RestrictionCreateRequest request = new RestrictionCreateRequest(10L, "RISK", "MATERIAL", null,
                100L, null, null, null, "BLOCK_NEW_PURCHASE", "MANUAL", null, 2, null, null, true);
        service.createRestriction(request, 99L);

        ArgumentCaptor<ScmSupplierBusinessRestriction> rCap = ArgumentCaptor.forClass(
                ScmSupplierBusinessRestriction.class);
        verify(restrictionMapper).insert(rCap.capture());
        ScmSupplierBusinessRestriction restriction = rCap.getValue();
        assertNotNull(restriction.getId());
        assertEquals("SCM-BR-202612-000001", restriction.getRestrictionCode());
        assertEquals(10L, restriction.getSupplierId());
        assertEquals("MATERIAL", restriction.getTargetType());
        assertEquals(100L, restriction.getTargetId());
        assertEquals(100L, restriction.getMaterialId());
        assertEquals("BLOCK_NEW_PURCHASE", restriction.getActionCode());
        assertEquals("ACTIVE", restriction.getRestrictionStatus());
        assertNotNull(restriction.getEffectiveAt());
        assertEquals(2, restriction.getRuleVersion());
        assertNotNull(restriction.getCreatedAt());
        verify(numberService).next("SCM_SUPPLIER_BUSINESS_RESTRICTION", restriction.getId());

        ArgumentCaptor<ScmSupplierBusinessRestrictionHistory> hCap = ArgumentCaptor.forClass(
                ScmSupplierBusinessRestrictionHistory.class);
        verify(historyMapper).insert(hCap.capture());
        assertNull(hCap.getValue().getOldStatus());
        assertEquals("ACTIVE", hCap.getValue().getNewStatus());
        assertEquals("CREATE_ACTIVE", hCap.getValue().getOperationType());
        assertEquals(99L, hCap.getValue().getOperatorId());
    }

    @Test
    void pendingRestrictionCanBeActivated()
    {
        ScmSupplierBusinessRestriction restriction = restriction(700L, "SCM-BR-1", "REVIEW_REQUIRED",
                "MANUAL", null, "PENDING");
        when(restrictionMapper.selectByIdForUpdate(700L)).thenReturn(restriction);
        when(historyMapper.selectMaxTransitionNo(700L)).thenReturn(1);

        service.activateRestriction(700L, new OperationReasonRequest("批准限制"), 77L);

        assertEquals("ACTIVE", restriction.getRestrictionStatus());
        ArgumentCaptor<ScmSupplierBusinessRestrictionHistory> cap = ArgumentCaptor.forClass(
                ScmSupplierBusinessRestrictionHistory.class);
        verify(historyMapper).insert(cap.capture());
        assertEquals(2, cap.getValue().getTransitionNo());
        assertEquals("ACTIVATE", cap.getValue().getOperationType());
        assertEquals("PENDING", cap.getValue().getOldStatus());
        assertEquals("ACTIVE", cap.getValue().getNewStatus());
    }

    @Test
    void releasingOneRestrictionDoesNotReleaseOtherActiveRestrictions()
    {
        ScmSupplierBusinessRestriction first = restriction(701L, "SCM-BR-1", "BLOCK_NEW_PURCHASE",
                "MANUAL", null, "ACTIVE");
        ScmSupplierBusinessRestriction second = restriction(702L, "SCM-BR-2", "BLOCK_ORDER_APPROVAL",
                "MANUAL", null, "ACTIVE");
        when(restrictionMapper.selectByIdForUpdate(701L)).thenReturn(first);
        when(historyMapper.selectMaxTransitionNo(701L)).thenReturn(1, 2);

        service.requestRelease(701L, new RestrictionReleaseRequest("风险解除"), 77L);
        assertEquals("RELEASE_PENDING", first.getRestrictionStatus());
        assertEquals("ACTIVE", second.getRestrictionStatus());

        service.releaseRestriction(701L, new RestrictionReleaseRequest("批准解除"), 78L);
        assertEquals("RELEASED", first.getRestrictionStatus());
        assertNotNull(first.getReleaseAt());
        assertEquals(78L, first.getReleaseBy());
        assertEquals("批准解除", first.getReleaseReason());
        assertEquals("ACTIVE", second.getRestrictionStatus());
        verify(restrictionMapper, never()).updateById(second);
    }

    @Test
    void releaseIsBlockedWhenSourceRiskEventIsNotResolved()
    {
        ScmSupplierBusinessRestriction restriction = restriction(703L, "SCM-BR-3", "BLOCK_NEW_PURCHASE",
                "RISK_EVENT", "70", "RELEASE_PENDING");
        ScmSupplierRiskEvent event = new ScmSupplierRiskEvent();
        event.setId(70L);
        event.setEventStatus("PROCESSING");
        when(restrictionMapper.selectByIdForUpdate(703L)).thenReturn(restriction);
        when(eventMapper.selectById(70L)).thenReturn(event);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.releaseRestriction(703L, new RestrictionReleaseRequest("解除"), 78L));
        assertEquals("原始限制来源尚未解决，不能解除", ex.getMessage());
        assertEquals("RELEASE_PENDING", restriction.getRestrictionStatus());
        assertNull(restriction.getReleaseAt());
        verify(restrictionMapper, never()).updateById(restriction);
    }

    @Test
    void releaseSucceedsAfterSourceRiskEventResolved()
    {
        ScmSupplierBusinessRestriction restriction = restriction(704L, "SCM-BR-4", "BLOCK_NEW_PURCHASE",
                "RISK_EVENT", "70", "RELEASE_PENDING");
        ScmSupplierRiskEvent event = new ScmSupplierRiskEvent();
        event.setId(70L);
        event.setEventStatus("RESOLVED");
        when(restrictionMapper.selectByIdForUpdate(704L)).thenReturn(restriction);
        when(eventMapper.selectById(70L)).thenReturn(event);
        when(historyMapper.selectMaxTransitionNo(704L)).thenReturn(2);

        service.releaseRestriction(704L, new RestrictionReleaseRequest("来源已解决"), 78L);

        assertEquals("RELEASED", restriction.getRestrictionStatus());
        assertNotNull(restriction.getReleaseAt());
        assertEquals(78L, restriction.getReleaseBy());
        assertEquals("来源已解决", restriction.getReleaseReason());
    }

    @Test
    void activateRejectsWrongStatus()
    {
        ScmSupplierBusinessRestriction restriction = restriction(705L, "SCM-BR-5", "REVIEW_REQUIRED",
                "MANUAL", null, "ACTIVE");
        when(restrictionMapper.selectByIdForUpdate(705L)).thenReturn(restriction);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.activateRestriction(705L, new OperationReasonRequest("x"), 77L));
        assertEquals("业务限制状态不允许从 ACTIVE 变更为 ACTIVE", ex.getMessage());
    }
}
