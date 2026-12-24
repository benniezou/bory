package com.bory.scm.supplier.delivery.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import com.bory.scm.supplier.delivery.domain.ScmSupplierDeliveryPlan;
import com.bory.scm.supplier.delivery.domain.ScmSupplierDeliveryPlanVersion;
import com.bory.scm.supplier.delivery.dto.ScmSupplierDeliveryDtos.PlanCreateRequest;
import com.bory.scm.supplier.delivery.dto.ScmSupplierDeliveryDtos.PlanVersionRequest;
import com.bory.scm.supplier.delivery.mapper.ScmSupplierDeliveryPlanMapper;
import com.bory.scm.supplier.delivery.mapper.ScmSupplierDeliveryPlanVersionMapper;
import com.bory.scm.supplier.delivery.vo.ScmSupplierDeliveryVOs.DeliveryPlanVO;
import com.bory.scm.supplier.master.support.ScmNumberService;
import com.bory.scm.supplier.order.domain.ScmSupplierOrder;
import com.bory.scm.supplier.order.domain.ScmSupplierOrderLine;
import com.bory.scm.supplier.order.mapper.ScmSupplierOrderLineMapper;
import com.bory.scm.supplier.order.mapper.ScmSupplierOrderMapper;

class ScmSupplierDeliveryPlanServiceImplTest
{
    private ScmSupplierDeliveryPlanMapper planMapper;
    private ScmSupplierDeliveryPlanVersionMapper versionMapper;
    private ScmSupplierOrderMapper orderMapper;
    private ScmSupplierOrderLineMapper orderLineMapper;
    private ScmNumberService numberService;
    private ScmSupplierDeliveryPlanServiceImpl service;

    @BeforeEach
    void setUp()
    {
        initTableInfo(ScmSupplierDeliveryPlan.class);
        initTableInfo(ScmSupplierDeliveryPlanVersion.class);
        planMapper = mock(ScmSupplierDeliveryPlanMapper.class);
        versionMapper = mock(ScmSupplierDeliveryPlanVersionMapper.class);
        orderMapper = mock(ScmSupplierOrderMapper.class);
        orderLineMapper = mock(ScmSupplierOrderLineMapper.class);
        numberService = mock(ScmNumberService.class);
        when(planMapper.insert(any(ScmSupplierDeliveryPlan.class))).thenReturn(1);
        when(planMapper.updateById(any(ScmSupplierDeliveryPlan.class))).thenReturn(1);
        when(versionMapper.insert(any(ScmSupplierDeliveryPlanVersion.class))).thenReturn(1);
        when(numberService.next(eq("SCM_SUPPLIER_DELIVERY_PLAN"), anyLong()))
                .thenReturn("SCM-DP-202612-000001");
        ScmSupplierOrder order = new ScmSupplierOrder();
        order.setId(50L);
        order.setSupplierId(10L);
        when(orderMapper.selectById(50L)).thenReturn(order);
        ScmSupplierOrderLine line = new ScmSupplierOrderLine();
        line.setId(60L);
        line.setSupplierOrderId(50L);
        when(orderLineMapper.selectById(60L)).thenReturn(line);
        service = new ScmSupplierDeliveryPlanServiceImpl(planMapper, versionMapper, orderMapper,
                orderLineMapper, numberService);
    }

    private static void initTableInfo(Class<?> type)
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, type);
    }

    @Test
    void createPlanCreatesFirstImmutableVersionAndSetsCurrentVersion()
    {
        PlanCreateRequest request = new PlanCreateRequest(50L, 60L, new BigDecimal("100"),
                LocalDate.of(2026, 12, 25), LocalDateTime.of(2026, 12, 25, 9, 0), "INTERNAL",
                "首次计划", "INTERNAL", "U-1", LocalDateTime.of(2026, 12, 20, 9, 0));

        DeliveryPlanVO result = service.createPlan(request);

        assertNotNull(result.id());
        assertEquals("SCM-DP-202612-000001", result.planCode());
        assertEquals("ACTIVE", result.planStatus());
        assertEquals(1, result.lastVersionNo());
        assertEquals(LocalDate.of(2026, 12, 25), result.plannedFinishDate());
        assertEquals(0, result.confirmedQuantity().compareTo(BigDecimal.ZERO));
        assertNotNull(result.currentVersionId());
        ArgumentCaptor<ScmSupplierDeliveryPlanVersion> cap = ArgumentCaptor.forClass(
                ScmSupplierDeliveryPlanVersion.class);
        verify(versionMapper).insert(cap.capture());
        ScmSupplierDeliveryPlanVersion version = cap.getValue();
        assertEquals(1, version.getVersionNo());
        assertEquals("PUBLISHED", version.getVersionStatus());
        assertEquals(64, version.getSnapshotDigest().length());
        assertNotNull(version.getVersionSnapshot());
        verify(versionMapper, never()).updateById(any(ScmSupplierDeliveryPlanVersion.class));
    }

    @Test
    void publishPlanVersionAppendsVersionAndKeepsOldVersionUntouched()
    {
        ScmSupplierDeliveryPlan existing = new ScmSupplierDeliveryPlan();
        existing.setId(100L);
        existing.setPlanCode("SCM-DP-202612-000001");
        existing.setSupplierOrderId(50L);
        existing.setOrderLineId(60L);
        existing.setSupplierId(10L);
        existing.setPlanStatus("ACTIVE");
        existing.setCurrentVersionId(200L);
        existing.setPlannedQuantity(new BigDecimal("100"));
        existing.setConfirmedQuantity(BigDecimal.ZERO);
        existing.setCompletedQuantity(BigDecimal.ZERO);
        existing.setPlannedFinishDate(LocalDate.of(2026, 12, 25));
        existing.setLastVersionNo(1);
        when(planMapper.selectByIdForUpdate(100L)).thenReturn(existing);
        PlanVersionRequest request = new PlanVersionRequest(new BigDecimal("120"),
                LocalDate.of(2026, 12, 28), LocalDateTime.of(2026, 12, 28, 14, 0), "SUPPLIER",
                "客户需求调整", "SUPPLIER", "SUP-1", LocalDateTime.of(2026, 12, 21, 10, 0));

        DeliveryPlanVO result = service.publishPlanVersion(100L, request);

        assertEquals(2, result.lastVersionNo());
        assertNotEquals(200L, result.currentVersionId());
        assertEquals(LocalDate.of(2026, 12, 28), result.plannedFinishDate());
        assertEquals(0, result.plannedQuantity().compareTo(new BigDecimal("120")));
        ArgumentCaptor<ScmSupplierDeliveryPlanVersion> cap = ArgumentCaptor.forClass(
                ScmSupplierDeliveryPlanVersion.class);
        verify(versionMapper).insert(cap.capture());
        assertEquals(2, cap.getValue().getVersionNo());
        assertEquals("SUPPLIER", cap.getValue().getSourceType());
        verify(versionMapper, never()).updateById(any(ScmSupplierDeliveryPlanVersion.class));
        verify(planMapper).updateById(existing);

        PlanVersionRequest bad = new PlanVersionRequest(BigDecimal.ZERO,
                LocalDate.of(2026, 12, 29), null, "INTERNAL", null, "INTERNAL", "U-1",
                LocalDateTime.of(2026, 12, 22, 9, 0));
        assertThrows(ServiceException.class, () -> service.publishPlanVersion(100L, bad));
    }
}
