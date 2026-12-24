package com.bory.scm.supplier.delivery.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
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
import com.bory.scm.supplier.delivery.domain.ScmDeliveryResource;
import com.bory.scm.supplier.delivery.domain.ScmDeliveryResourceReservation;
import com.bory.scm.supplier.delivery.domain.ScmSupplierAsnAppointmentRel;
import com.bory.scm.supplier.delivery.domain.ScmSupplierDeliveryAppointment;
import com.bory.scm.supplier.delivery.domain.ScmSupplierDeliveryAppointmentLine;
import com.bory.scm.supplier.delivery.dto.ScmSupplierDeliveryDtos.AppointmentCreateRequest;
import com.bory.scm.supplier.delivery.dto.ScmSupplierDeliveryDtos.AppointmentLineRequest;
import com.bory.scm.supplier.delivery.mapper.ScmDeliveryResourceCapacityMapper;
import com.bory.scm.supplier.delivery.mapper.ScmDeliveryResourceMapper;
import com.bory.scm.supplier.delivery.mapper.ScmDeliveryResourceReservationMapper;
import com.bory.scm.supplier.delivery.mapper.ScmSupplierAsnAppointmentRelMapper;
import com.bory.scm.supplier.delivery.mapper.ScmSupplierDeliveryAppointmentLineMapper;
import com.bory.scm.supplier.delivery.mapper.ScmSupplierDeliveryAppointmentMapper;
import com.bory.scm.supplier.delivery.vo.ScmSupplierDeliveryVOs.AppointmentVO;
import com.bory.scm.supplier.master.support.ScmNumberService;
import com.bory.scm.supplier.order.domain.ScmSupplierOrder;
import com.bory.scm.supplier.order.domain.ScmSupplierOrderLine;
import com.bory.scm.supplier.order.mapper.ScmSupplierOrderLineMapper;
import com.bory.scm.supplier.order.mapper.ScmSupplierOrderMapper;

class ScmSupplierDeliveryAppointmentServiceImplTest
{
    private ScmSupplierDeliveryAppointmentMapper appointmentMapper;
    private ScmSupplierDeliveryAppointmentLineMapper lineMapper;
    private ScmDeliveryResourceMapper resourceMapper;
    private ScmDeliveryResourceCapacityMapper capacityMapper;
    private ScmDeliveryResourceReservationMapper reservationMapper;
    private ScmSupplierAsnAppointmentRelMapper relMapper;
    private ScmSupplierOrderMapper orderMapper;
    private ScmSupplierOrderLineMapper orderLineMapper;
    private ScmNumberService numberService;
    private ScmSupplierDeliveryAppointmentServiceImpl service;

    @BeforeEach
    void setUp()
    {
        initTableInfo(ScmSupplierDeliveryAppointment.class);
        initTableInfo(ScmDeliveryResource.class);
        initTableInfo(ScmDeliveryResourceReservation.class);
        initTableInfo(ScmSupplierAsnAppointmentRel.class);
        appointmentMapper = mock(ScmSupplierDeliveryAppointmentMapper.class);
        lineMapper = mock(ScmSupplierDeliveryAppointmentLineMapper.class);
        resourceMapper = mock(ScmDeliveryResourceMapper.class);
        capacityMapper = mock(ScmDeliveryResourceCapacityMapper.class);
        reservationMapper = mock(ScmDeliveryResourceReservationMapper.class);
        relMapper = mock(ScmSupplierAsnAppointmentRelMapper.class);
        orderMapper = mock(ScmSupplierOrderMapper.class);
        orderLineMapper = mock(ScmSupplierOrderLineMapper.class);
        numberService = mock(ScmNumberService.class);
        when(appointmentMapper.insert(any(ScmSupplierDeliveryAppointment.class))).thenReturn(1);
        when(appointmentMapper.updateById(any(ScmSupplierDeliveryAppointment.class))).thenReturn(1);
        when(lineMapper.insert(any(ScmSupplierDeliveryAppointmentLine.class))).thenReturn(1);
        when(reservationMapper.insert(any(ScmDeliveryResourceReservation.class))).thenReturn(1);
        when(reservationMapper.updateById(any(ScmDeliveryResourceReservation.class))).thenReturn(1);
        when(relMapper.insert(any(ScmSupplierAsnAppointmentRel.class))).thenReturn(1);
        when(numberService.next(eq("SCM_SUPPLIER_DELIVERY_APPOINTMENT"), anyLong()))
                .thenReturn("SCM-DA-202612-000001");
        when(numberService.next(eq("SCM_DELIVERY_RESERVATION"), anyLong()))
                .thenReturn("SCM-DRR-202612-000001");
        ScmSupplierOrder order = new ScmSupplierOrder();
        order.setId(50L);
        order.setSupplierId(10L);
        when(orderMapper.selectById(50L)).thenReturn(order);
        ScmSupplierOrderLine orderLine = new ScmSupplierOrderLine();
        orderLine.setId(60L);
        orderLine.setSupplierOrderId(50L);
        orderLine.setMaterialId(200L);
        when(orderLineMapper.selectById(60L)).thenReturn(orderLine);
        service = new ScmSupplierDeliveryAppointmentServiceImpl(appointmentMapper, lineMapper,
                resourceMapper, capacityMapper, reservationMapper, relMapper, orderMapper,
                orderLineMapper, numberService);
    }

    private static void initTableInfo(Class<?> type)
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, type);
    }

    private static AppointmentCreateRequest appointmentRequest()
    {
        return new AppointmentCreateRequest(10L, 400L, 500L, LocalDate.of(2026, 12, 25),
                LocalDateTime.of(2026, 12, 25, 9, 0), LocalDateTime.of(2026, 12, 25, 11, 0),
                300L, "浙B12345", "张三", "13800000000", 2, new BigDecimal("3"),
                "REQ-AP-1", "备注",
                List.of(new AppointmentLineRequest(60L, 70L, 200L, new BigDecimal("30"), "PCS",
                        2, null)));
    }

    private static ScmSupplierDeliveryAppointment appointment(Long id, String status)
    {
        ScmSupplierDeliveryAppointment a = new ScmSupplierDeliveryAppointment();
        a.setId(id);
        a.setAppointmentCode("SCM-DA-202612-000001");
        a.setSupplierId(10L);
        a.setReceiveLocationId(500L);
        a.setAppointmentDate(LocalDate.of(2026, 12, 25));
        a.setAppointmentStartAt(LocalDateTime.of(2026, 12, 25, 9, 0));
        a.setAppointmentEndAt(LocalDateTime.of(2026, 12, 25, 11, 0));
        a.setAppointmentStatus(status);
        a.setResourceId(300L);
        a.setEstimatedQuantity(new BigDecimal("3"));
        return a;
    }

    private static ScmDeliveryResource resource()
    {
        ScmDeliveryResource r = new ScmDeliveryResource();
        r.setId(300L);
        r.setResourceCode("DOCK-01");
        r.setResourceName("1号月台");
        r.setReceiveLocationId(500L);
        r.setResourceType("DOCK");
        r.setCapacityUnit("TRUCK");
        r.setDefaultCapacity(new BigDecimal("10"));
        r.setMaxVehicleCount(2);
        r.setResourceStatus("ACTIVE");
        return r;
    }

    private static ScmDeliveryResourceReservation reservation(Long id, BigDecimal capacity)
    {
        ScmDeliveryResourceReservation r = new ScmDeliveryResourceReservation();
        r.setId(id);
        r.setResourceId(300L);
        r.setReservationStatus("ACTIVE");
        r.setReservedCapacity(capacity);
        return r;
    }

    @Test
    void createAppointmentStartsWithDraftAndRejectsMissingOrderLine()
    {
        AppointmentVO created = service.createAppointment(appointmentRequest());
        assertEquals("DRAFT", created.appointmentStatus());
        assertEquals("SCM-DA-202612-000001", created.appointmentCode());
        assertEquals(500L, created.receiveLocationId());
        verify(appointmentMapper).insert(any(ScmSupplierDeliveryAppointment.class));
        verify(lineMapper).insert(any(ScmSupplierDeliveryAppointmentLine.class));

        AppointmentCreateRequest badLine = new AppointmentCreateRequest(10L, 400L, 500L,
                LocalDate.of(2026, 12, 25), LocalDateTime.of(2026, 12, 25, 9, 0),
                LocalDateTime.of(2026, 12, 25, 11, 0), 300L, null, null, null, null,
                new BigDecimal("3"), null, null,
                List.of(new AppointmentLineRequest(999L, null, 200L, BigDecimal.ONE, "PCS",
                        1, null)));
        assertThrows(ServiceException.class, () -> service.createAppointment(badLine));
    }

    @Test
    void confirmLocksResourceChecksCapacityAndCreatesReservationOnce()
    {
        ScmSupplierDeliveryAppointment a = appointment(700L, "SUBMITTED");
        when(appointmentMapper.selectByIdForUpdate(700L)).thenReturn(a);
        when(resourceMapper.selectByIdForUpdate(300L)).thenReturn(resource());
        when(reservationMapper.selectActiveOverlapping(eq(300L), any(), any()))
                .thenReturn(List.of(reservation(801L, new BigDecimal("8"))));

        ServiceException over = assertThrows(ServiceException.class,
                () -> service.confirmAppointment(700L, 9L));
        assertEquals("收货资源容量不足", over.getMessage());
        verify(reservationMapper, never()).insert(any(ScmDeliveryResourceReservation.class));
        assertEquals("SUBMITTED", a.getAppointmentStatus());

        when(reservationMapper.selectActiveOverlapping(eq(300L), any(), any()))
                .thenReturn(List.of(reservation(801L, new BigDecimal("5"))));
        AppointmentVO confirmed = service.confirmAppointment(700L, 9L);
        assertEquals("CONFIRMED", confirmed.appointmentStatus());
        assertEquals(9L, confirmed.reviewedBy());
        ArgumentCaptor<ScmDeliveryResourceReservation> cap = ArgumentCaptor.forClass(
                ScmDeliveryResourceReservation.class);
        verify(reservationMapper).insert(cap.capture());
        assertEquals(0, cap.getValue().getReservedCapacity().compareTo(new BigDecimal("3")));
        assertEquals("ACTIVE", cap.getValue().getReservationStatus());
        verify(resourceMapper, times(2)).selectByIdForUpdate(300L);
        verify(appointmentMapper).updateById(a);

        assertThrows(ServiceException.class, () -> service.confirmAppointment(700L, 9L));
    }

    @Test
    void cancelConfirmedAppointmentReleasesActiveReservation()
    {
        ScmSupplierDeliveryAppointment a = appointment(700L, "CONFIRMED");
        ScmDeliveryResourceReservation active = reservation(801L, new BigDecimal("3"));
        active.setAppointmentId(700L);
        when(appointmentMapper.selectByIdForUpdate(700L)).thenReturn(a);
        when(reservationMapper.selectByAppointmentId(700L)).thenReturn(List.of(active));

        AppointmentVO cancelled = service.cancelAppointment(700L, 9L);

        assertEquals("CANCELLED", cancelled.appointmentStatus());
        assertEquals("RELEASED", active.getReservationStatus());
        assertNotNull(active.getReleasedAt());
        verify(reservationMapper).updateById(active);
        verify(appointmentMapper).updateById(a);
    }

    @Test
    void relateAsnAppointmentSupportsMultiplePairsAndRejectsDuplicate()
    {
        when(relMapper.selectByAsnAndAppointment(900L, 700L)).thenReturn(null);
        service.relateAsnToAppointment(900L, 700L, "PRIMARY");
        verify(relMapper).insert(any(ScmSupplierAsnAppointmentRel.class));

        when(relMapper.selectByAsnAndAppointment(900L, 700L))
                .thenReturn(new ScmSupplierAsnAppointmentRel());
        assertThrows(ServiceException.class,
                () -> service.relateAsnToAppointment(900L, 700L, "PRIMARY"));
    }
}
