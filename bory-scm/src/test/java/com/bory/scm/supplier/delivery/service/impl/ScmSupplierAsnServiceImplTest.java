package com.bory.scm.supplier.delivery.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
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
import com.bory.scm.supplier.delivery.domain.ScmSupplierAsn;
import com.bory.scm.supplier.delivery.domain.ScmSupplierAsnLine;
import com.bory.scm.supplier.delivery.domain.ScmSupplierAsnVersion;
import com.bory.scm.supplier.delivery.domain.ScmSupplierReceiptFeedback;
import com.bory.scm.supplier.delivery.dto.ScmSupplierDeliveryDtos.AsnCreateRequest;
import com.bory.scm.supplier.delivery.dto.ScmSupplierDeliveryDtos.AsnLineRequest;
import com.bory.scm.supplier.delivery.dto.ScmSupplierDeliveryDtos.AsnReviseRequest;
import com.bory.scm.supplier.delivery.dto.ScmSupplierDeliveryDtos.ReceiptFeedbackRequest;
import com.bory.scm.supplier.delivery.mapper.ScmSupplierAsnAppointmentRelMapper;
import com.bory.scm.supplier.delivery.mapper.ScmSupplierAsnLineMapper;
import com.bory.scm.supplier.delivery.mapper.ScmSupplierAsnMapper;
import com.bory.scm.supplier.delivery.mapper.ScmSupplierAsnVersionMapper;
import com.bory.scm.supplier.delivery.mapper.ScmSupplierReceiptFeedbackMapper;
import com.bory.scm.supplier.delivery.vo.ScmSupplierDeliveryVOs.AsnDetailVO;
import com.bory.scm.supplier.delivery.vo.ScmSupplierDeliveryVOs.ReceiptFeedbackVO;
import com.bory.scm.supplier.master.support.ScmNumberService;
import com.bory.scm.supplier.order.domain.ScmSupplierOrder;
import com.bory.scm.supplier.order.domain.ScmSupplierOrderLine;
import com.bory.scm.supplier.order.mapper.ScmSupplierOrderLineMapper;
import com.bory.scm.supplier.order.mapper.ScmSupplierOrderMapper;

class ScmSupplierAsnServiceImplTest
{
    private ScmSupplierAsnMapper asnMapper;
    private ScmSupplierAsnLineMapper lineMapper;
    private ScmSupplierAsnVersionMapper versionMapper;
    private ScmSupplierAsnAppointmentRelMapper relMapper;
    private ScmSupplierOrderMapper orderMapper;
    private ScmSupplierOrderLineMapper orderLineMapper;
    private ScmSupplierReceiptFeedbackMapper feedbackMapper;
    private ScmNumberService numberService;
    private ScmSupplierAsnServiceImpl asnService;
    private ScmSupplierReceiptFeedbackServiceImpl feedbackService;

    @BeforeEach
    void setUp()
    {
        initTableInfo(ScmSupplierAsn.class);
        initTableInfo(ScmSupplierAsnLine.class);
        initTableInfo(ScmSupplierAsnVersion.class);
        initTableInfo(ScmSupplierReceiptFeedback.class);
        asnMapper = mock(ScmSupplierAsnMapper.class);
        lineMapper = mock(ScmSupplierAsnLineMapper.class);
        versionMapper = mock(ScmSupplierAsnVersionMapper.class);
        relMapper = mock(ScmSupplierAsnAppointmentRelMapper.class);
        orderMapper = mock(ScmSupplierOrderMapper.class);
        orderLineMapper = mock(ScmSupplierOrderLineMapper.class);
        feedbackMapper = mock(ScmSupplierReceiptFeedbackMapper.class);
        numberService = mock(ScmNumberService.class);
        when(asnMapper.insert(any(ScmSupplierAsn.class))).thenReturn(1);
        when(asnMapper.updateById(any(ScmSupplierAsn.class))).thenReturn(1);
        when(lineMapper.insert(any(ScmSupplierAsnLine.class))).thenReturn(1);
        when(versionMapper.insert(any(ScmSupplierAsnVersion.class))).thenReturn(1);
        when(feedbackMapper.insert(any(ScmSupplierReceiptFeedback.class))).thenReturn(1);
        when(numberService.next(eq("SCM_SUPPLIER_ASN"), anyLong()))
                .thenReturn("SCM-ASN-202612-000001");
        when(numberService.next(eq("SCM_SUPPLIER_RECEIPT_FEEDBACK"), anyLong()))
                .thenReturn("SCM-RF-202612-000001");
        ScmSupplierOrder order = new ScmSupplierOrder();
        order.setId(50L);
        order.setSupplierId(10L);
        when(orderMapper.selectById(50L)).thenReturn(order);
        ScmSupplierOrderLine orderLine = new ScmSupplierOrderLine();
        orderLine.setId(60L);
        orderLine.setSupplierOrderId(50L);
        orderLine.setMaterialId(200L);
        orderLine.setMaterialCodeSnapshot("M-001");
        orderLine.setUnitCode("PCS");
        orderLine.setReceiveLocationId(440L);
        orderLine.setSupplyQualificationId(300L);
        orderLine.setQualificationVersionId(301L);
        orderLine.setSourceId(420L);
        orderLine.setSourceSiteId(430L);
        orderLine.setOrderQuantity(new BigDecimal("100"));
        when(orderLineMapper.selectById(60L)).thenReturn(orderLine);
        asnService = new ScmSupplierAsnServiceImpl(asnMapper, lineMapper, versionMapper,
                relMapper, orderMapper, orderLineMapper, numberService);
        feedbackService = new ScmSupplierReceiptFeedbackServiceImpl(feedbackMapper, asnMapper,
                lineMapper, numberService);
    }

    private static void initTableInfo(Class<?> type)
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, type);
    }

    private static AsnCreateRequest createRequest(String requestId)
    {
        return new AsnCreateRequest(50L, 10L, 410L, 420L, 430L, 440L, 1,
                LocalDateTime.of(2026, 12, 22, 8, 0), LocalDateTime.of(2026, 12, 23, 8, 0),
                "顺丰物流", "浙B12345", "TRACK-1", "PORTAL", "EXT-ASN-1", requestId,
                "SUPPLIER", "SUP-1",
                List.of(new AsnLineRequest(60L, 200L, "M-001", 300L, 301L, 420L, 430L, 410L,
                        440L, "SB-1", "MB-1", new BigDecimal("50"), "PCS", 2,
                        LocalDate.of(2026, 12, 20), LocalDate.of(2027, 12, 20), "备注")));
    }

    private static ScmSupplierAsn existingAsn(Long id, String status)
    {
        ScmSupplierAsn asn = new ScmSupplierAsn();
        asn.setId(id);
        asn.setAsnCode("SCM-ASN-202612-000001");
        asn.setSupplierId(10L);
        asn.setSupplierOrderId(50L);
        asn.setSupplierSiteId(410L);
        asn.setSourceId(420L);
        asn.setSourceSiteId(430L);
        asn.setReceiveLocationId(440L);
        asn.setAppointmentRequired(1);
        asn.setShipmentDate(LocalDateTime.of(2026, 12, 22, 8, 0));
        asn.setAsnStatus(status);
        asn.setSourceSystem("PORTAL");
        asn.setSourceAsnId("EXT-ASN-1");
        asn.setSourceRequestId("REQ-ASN-1");
        asn.setSubmittedByType("SUPPLIER");
        asn.setSubmittedById("SUP-1");
        asn.setCreatedAt(LocalDateTime.of(2026, 12, 22, 8, 0));
        return asn;
    }

    private static ScmSupplierAsnLine asnLine(Long id, Long asnId)
    {
        ScmSupplierAsnLine line = new ScmSupplierAsnLine();
        line.setId(id);
        line.setAsnId(asnId);
        line.setLineNo(1);
        line.setOrderLineId(60L);
        line.setMaterialId(200L);
        line.setMaterialCodeSnapshot("M-001");
        line.setSupplyQualificationId(300L);
        line.setQualificationVersionId(301L);
        line.setSourceId(420L);
        line.setSourceSiteId(430L);
        line.setSupplierSiteId(410L);
        line.setReceiveLocationId(440L);
        line.setSupplierBatchNo("SB-1");
        line.setManufacturerBatchNo("MB-1");
        line.setShipmentQuantity(new BigDecimal("50"));
        line.setUnitCode("PCS");
        return line;
    }

    @Test
    void createAsnSeparatesSitesFreezesQualificationAndIsIdempotentByRequest()
    {
        when(asnMapper.selectBySourceRequest("PORTAL", "REQ-ASN-1")).thenReturn(null);
        when(asnMapper.selectBySourceAsn("PORTAL", "EXT-ASN-1")).thenReturn(null);

        AsnDetailVO created = asnService.createAsn(createRequest("REQ-ASN-1"));

        assertEquals("SCM-ASN-202612-000001", created.asn().asnCode());
        assertEquals("DRAFT", created.asn().asnStatus());
        assertEquals(410L, created.asn().supplierSiteId());
        assertEquals(420L, created.asn().sourceId());
        assertEquals(430L, created.asn().sourceSiteId());
        assertEquals(440L, created.asn().receiveLocationId());
        assertEquals(300L, created.lines().get(0).supplyQualificationId());
        assertEquals(301L, created.lines().get(0).qualificationVersionId());
        assertEquals(430L, created.lines().get(0).sourceSiteId());
        assertEquals(410L, created.lines().get(0).supplierSiteId());
        verify(asnMapper).insert(any(ScmSupplierAsn.class));
        verify(lineMapper).insert(any(ScmSupplierAsnLine.class));

        ScmSupplierAsn existing = existingAsn(900L, "DRAFT");
        when(asnMapper.selectBySourceRequest("PORTAL", "REQ-ASN-1")).thenReturn(existing);
        AsnDetailVO replay = asnService.createAsn(createRequest("REQ-ASN-1"));
        assertEquals(900L, replay.asn().id());
        verify(asnMapper, times(1)).insert(any(ScmSupplierAsn.class));

        when(asnMapper.selectBySourceRequest("PORTAL", "REQ-ASN-2")).thenReturn(null);
        when(asnMapper.selectBySourceAsn("PORTAL", "EXT-ASN-1")).thenReturn(existing);
        ServiceException dupAsn = assertThrows(ServiceException.class,
                () -> asnService.createAsn(createRequest("REQ-ASN-2")));
        assertEquals("来源ASN已存在", dupAsn.getMessage());
    }

    @Test
    void createAsnRejectsCumulativeOverShipmentAgainstOrderQuantity()
    {
        when(asnMapper.selectBySourceRequest("PORTAL", "REQ-ASN-1")).thenReturn(null);
        when(asnMapper.selectBySourceAsn("PORTAL", "EXT-ASN-1")).thenReturn(null);
        // 订单行数量 100，历史有效 ASN 已发 30，本次发 50 累计 80 允许
        when(lineMapper.sumActiveShippedQty(60L)).thenReturn(new BigDecimal("30"));
        AsnDetailVO created = asnService.createAsn(createRequest("REQ-ASN-1"));
        assertEquals("DRAFT", created.asn().asnStatus());
        verify(asnMapper, times(1)).insert(any(ScmSupplierAsn.class));

        // 历史已发 60，本次 50 累计 110 > 100，拒绝且不再落库
        reset(asnMapper, lineMapper);
        when(asnMapper.selectBySourceRequest("PORTAL", "REQ-ASN-3")).thenReturn(null);
        when(asnMapper.selectBySourceAsn("PORTAL", "EXT-ASN-1")).thenReturn(null);
        when(lineMapper.sumActiveShippedQty(60L)).thenReturn(new BigDecimal("60"));
        ServiceException over = assertThrows(ServiceException.class,
                () -> asnService.createAsn(createRequest("REQ-ASN-3")));
        assertEquals(400, over.getCode().intValue());
        verify(asnMapper, never()).insert(any(ScmSupplierAsn.class));
        verify(lineMapper, never()).insert(any(ScmSupplierAsnLine.class));

        // 同一请求拆成多条同订单行明细也按合计校验：40 + 20 + 已发 50 = 110 > 100
        reset(asnMapper, lineMapper);
        when(asnMapper.selectBySourceRequest("PORTAL", "REQ-ASN-4")).thenReturn(null);
        when(asnMapper.selectBySourceAsn("PORTAL", "EXT-ASN-1")).thenReturn(null);
        when(lineMapper.sumActiveShippedQty(60L)).thenReturn(new BigDecimal("50"));
        AsnCreateRequest splitRequest = createRequest("REQ-ASN-4");
        AsnLineRequest baseLine = splitRequest.lines().get(0);
        AsnCreateRequest split = new AsnCreateRequest(splitRequest.supplierOrderId(),
                splitRequest.supplierId(), splitRequest.supplierSiteId(),
                splitRequest.sourceId(), splitRequest.sourceSiteId(),
                splitRequest.receiveLocationId(), splitRequest.appointmentRequired(),
                splitRequest.shipmentDate(), splitRequest.estimatedArrivalAt(),
                splitRequest.logisticsCompany(), splitRequest.vehicleNo(),
                splitRequest.trackingNo(), splitRequest.sourceSystem(),
                splitRequest.sourceAsnId(), splitRequest.sourceRequestId(),
                splitRequest.submittedByType(), splitRequest.submittedById(),
                List.of(withQuantity(baseLine, "40"), withQuantity(baseLine, "20")));
        assertThrows(ServiceException.class, () -> asnService.createAsn(split));
        verify(asnMapper, never()).insert(any(ScmSupplierAsn.class));
    }

    private static AsnLineRequest withQuantity(AsnLineRequest line, String quantity)
    {
        return new AsnLineRequest(line.orderLineId(), line.materialId(),
                line.materialCodeSnapshot(), line.supplyQualificationId(),
                line.qualificationVersionId(), line.sourceId(), line.sourceSiteId(),
                line.supplierSiteId(), line.receiveLocationId(), line.supplierBatchNo(),
                line.manufacturerBatchNo(), new BigDecimal(quantity), line.unitCode(),
                line.packageCount(), line.productionDate(), line.expiryDate(), line.remark());
    }

    @Test
    void submitFreezesSnapshotVersionAndRevisionAppendsNewVersionWithoutOverwriting()
    {
        ScmSupplierAsn asn = existingAsn(900L, "DRAFT");
        when(asnMapper.selectByIdForUpdate(900L)).thenReturn(asn);
        when(lineMapper.selectByAsnId(900L)).thenReturn(List.of(asnLine(901L, 900L)));
        when(versionMapper.selectMaxVersionNo(900L)).thenReturn(0);

        AsnDetailVO submitted = asnService.submitAsn(900L);

        assertEquals("SUBMITTED", submitted.asn().asnStatus());
        assertNotNull(submitted.asn().submittedAt());
        assertNotNull(submitted.asn().currentVersionId());
        ArgumentCaptor<ScmSupplierAsnVersion> cap = ArgumentCaptor.forClass(
                ScmSupplierAsnVersion.class);
        verify(versionMapper).insert(cap.capture());
        ScmSupplierAsnVersion version = cap.getValue();
        assertEquals(1, version.getVersionNo());
        assertEquals(64, version.getSnapshotDigest().length());
        assertTrue(version.getAsnSnapshot().contains("\"qualificationVersionId\":301"));
        assertTrue(version.getAsnSnapshot().contains("\"sourceSiteId\":430"));
        assertTrue(version.getAsnSnapshot().contains("\"supplierSiteId\":410"));
        verify(versionMapper, never()).updateById(any(ScmSupplierAsnVersion.class));

        assertThrows(ServiceException.class, () -> asnService.submitAsn(900L));

        when(versionMapper.selectMaxVersionNo(900L)).thenReturn(1);
        AsnDetailVO revised = asnService.reviseAsn(900L, new AsnReviseRequest("船期调整",
                LocalDateTime.of(2026, 12, 23, 9, 0), LocalDateTime.of(2026, 12, 24, 9, 0),
                "新物流", "浙B99999", "TRACK-2", "INTERNAL", "U-9"));
        assertEquals("SUBMITTED", revised.asn().asnStatus());
        assertEquals(LocalDateTime.of(2026, 12, 23, 9, 0), revised.asn().shipmentDate());
        ArgumentCaptor<ScmSupplierAsnVersion> caps = ArgumentCaptor.forClass(
                ScmSupplierAsnVersion.class);
        verify(versionMapper, times(2)).insert(caps.capture());
        ScmSupplierAsnVersion v2 = caps.getAllValues().get(1);
        assertEquals(2, v2.getVersionNo());
        assertEquals("船期调整", v2.getChangeReason());
        verify(versionMapper, never()).updateById(any(ScmSupplierAsnVersion.class));
    }

    @Test
    void receiptFeedbackIsIdempotentBySourceEventAndSupportsMultiplePartialReceipts()
    {
        ScmSupplierAsn asn = existingAsn(900L, "SUBMITTED");
        when(asnMapper.selectById(900L)).thenReturn(asn);
        ScmSupplierAsnLine line = asnLine(901L, 900L);
        when(lineMapper.selectById(901L)).thenReturn(line);
        when(feedbackMapper.selectBySourceEvent("WMS", "EVT-1")).thenReturn(null);
        ReceiptFeedbackRequest first = new ReceiptFeedbackRequest(900L, 901L, "WMS", "EVT-1",
                "WMS-R-1", "WMS-RL-1", "1", new BigDecimal("30"), new BigDecimal("28"),
                new BigDecimal("2"), "PARTIAL", LocalDateTime.of(2026, 12, 23, 10, 0));

        ReceiptFeedbackVO saved = feedbackService.recordFeedback(first);

        assertEquals("SCM-RF-202612-000001", saved.feedbackCode());
        assertEquals(50L, saved.supplierOrderId());
        assertEquals(60L, saved.orderLineId());
        assertEquals(0, saved.acceptedQuantity().compareTo(new BigDecimal("28")));
        assertNotNull(saved.processedAt());
        verify(feedbackMapper).insert(any(ScmSupplierReceiptFeedback.class));

        ScmSupplierReceiptFeedback existing = new ScmSupplierReceiptFeedback();
        existing.setId(950L);
        existing.setFeedbackCode("SCM-RF-202612-000001");
        existing.setAsnId(900L);
        existing.setAsnLineId(901L);
        when(feedbackMapper.selectBySourceEvent("WMS", "EVT-1")).thenReturn(existing);
        ReceiptFeedbackVO replay = feedbackService.recordFeedback(first);
        assertEquals(950L, replay.id());
        verify(feedbackMapper, times(1)).insert(any(ScmSupplierReceiptFeedback.class));

        when(feedbackMapper.selectBySourceEvent("WMS", "EVT-2")).thenReturn(null);
        ReceiptFeedbackRequest second = new ReceiptFeedbackRequest(900L, 901L, "WMS", "EVT-2",
                "WMS-R-1", "WMS-RL-1", "1", new BigDecimal("20"), new BigDecimal("20"),
                BigDecimal.ZERO, "RECEIVED", LocalDateTime.of(2026, 12, 23, 11, 0));
        feedbackService.recordFeedback(second);
        verify(feedbackMapper, times(2)).insert(any(ScmSupplierReceiptFeedback.class));

        ReceiptFeedbackRequest badLine = new ReceiptFeedbackRequest(900L, 999L, "WMS", "EVT-3",
                "WMS-R-1", "WMS-RL-1", "1", new BigDecimal("20"), null, null, "RECEIVED",
                LocalDateTime.of(2026, 12, 23, 12, 0));
        assertThrows(ServiceException.class, () -> feedbackService.recordFeedback(badLine));
    }
}
