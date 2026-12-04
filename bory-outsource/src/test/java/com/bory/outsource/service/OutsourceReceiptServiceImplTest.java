package com.bory.outsource.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.InvocationHandler;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

import com.bory.common.exception.ServiceException;
import com.bory.inv.domain.InventoryBalance;
import com.bory.inv.domain.dto.InboundCommand;
import com.bory.inv.domain.dto.InboundLine;
import com.bory.inv.mapper.InventoryBalanceMapper;
import com.bory.inv.service.IInventoryPostingService;
import com.bory.outsource.domain.OsOrder;
import com.bory.outsource.domain.OsOrderDetail;
import com.bory.outsource.domain.OsQcRecord;
import com.bory.outsource.domain.OsReceipt;
import com.bory.outsource.domain.OsReceiptDetail;
import com.bory.outsource.domain.dto.OsQcJudgeDTO;
import com.bory.outsource.mapper.OsOrderDetailMapper;
import com.bory.outsource.mapper.OsOrderMapper;
import com.bory.outsource.mapper.OsOrderOperationMapper;
import com.bory.outsource.mapper.OsQcRecordMapper;
import com.bory.outsource.mapper.OsReceiptDetailMapper;
import com.bory.outsource.mapper.OsReceiptMapper;
import com.bory.outsource.service.impl.OutsourceReceiptServiceImpl;
import com.bory.outsource.support.OutsourceTestSupport;
import com.bory.qc.domain.QcBaseline;
import com.bory.qc.service.IQcBaselineService;
import com.bory.site.domain.Site;
import com.bory.site.mapper.SiteMapper;
import com.bory.system.service.IBusinessCodeService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 收货确认编排单测：一次入库分流、需检/免检分路、累计收货守卫、过账重放守卫。
 *
 * @author bory
 * @date 2026-12-02
 */
class OutsourceReceiptServiceImplTest
{
    private final List<OsQcRecord> qcRecords = new ArrayList<>();
    private final List<InboundCommand> inboundCommands = new ArrayList<>();
    private final List<OsQcJudgeDTO> releasedDtos = new ArrayList<>();
    private final Map<Long, QcBaseline> baselines = new HashMap<>();
    private final AtomicLong ids = new AtomicLong(7000);
    private int postWritten = -1;
    private int balanceLookups;
    private int refreshCount;

    private OsReceipt receipt;
    private OsReceiptDetail receiptDetail;
    private OsOrder order;
    private OsOrderDetail orderDetail;
    private InventoryBalance balance;
    private Site location;
    private Site zone;

    private OutsourceReceiptServiceImpl service;

    private static BigDecimal d(String value)
    {
        return new BigDecimal(value);
    }

    private static void assertQty(String expected, BigDecimal actual)
    {
        assertEquals(0, d(expected).compareTo(actual), "期望 " + expected + " 实际 " + actual);
    }

    @BeforeEach
    void setUp() throws Exception
    {
        receipt = new OsReceipt();
        receipt.setId(301L);
        receipt.setReceiptNo("OR-1");
        receipt.setOrderId(201L);
        receipt.setSupplierId(11L);
        receipt.setWarehouseId(7001L);
        receipt.setReceiptDate(LocalDate.of(2026, 12, 2));
        receipt.setReceiptStatus("DRAFT");

        receiptDetail = new OsReceiptDetail();
        receiptDetail.setId(302L);
        receiptDetail.setReceiptId(301L);
        receiptDetail.setLineNo(1);
        receiptDetail.setOrderDetailId(401L);
        receiptDetail.setMaterialId(9001L);
        receiptDetail.setMaterialCode("M-9001");
        receiptDetail.setMaterialName("外壳");
        receiptDetail.setSpecModel("A");
        receiptDetail.setUnitId(1L);
        receiptDetail.setUnitName("件");
        receiptDetail.setQty(d("60"));
        receiptDetail.setQualifiedQty(BigDecimal.ZERO);
        receiptDetail.setRejectedQty(BigDecimal.ZERO);
        receiptDetail.setScrapQty(BigDecimal.ZERO);
        receiptDetail.setLotNo("L1");
        receiptDetail.setLocationSiteId(7101L);
        receiptDetail.setBackflushStatus("PENDING");
        receiptDetail.setQcRequired("0");

        order = new OsOrder();
        order.setId(201L);
        order.setOrderNo("OO-1");
        order.setSupplierId(11L);
        order.setInWarehouseId(7001L);
        order.setOrderStatus("APPROVED");

        orderDetail = new OsOrderDetail();
        orderDetail.setId(401L);
        orderDetail.setOrderId(201L);
        orderDetail.setLineNo(1);
        orderDetail.setMaterialId(9001L);
        orderDetail.setPlanQty(d("100"));
        orderDetail.setReceivedQty(d("40"));
        orderDetail.setQualifiedQty(BigDecimal.ZERO);
        orderDetail.setRejectedQty(BigDecimal.ZERO);
        orderDetail.setScrapQty(BigDecimal.ZERO);

        balance = new InventoryBalance();
        balance.setId(8001L);
        balance.setMaterialId(9001L);
        balance.setWarehouseSiteId(7001L);
        balance.setLocationSiteId(7101L);
        balance.setLotNo("L1");
        balance.setStockStatus("AVAILABLE");
        balance.setOnHandQty(d("60"));

        location = new Site();
        location.setId(7101L);
        location.setParentId(7100L);
        location.setPrimaryUsage("LOCATION");

        zone = new Site();
        zone.setId(7100L);
        zone.setPrimaryUsage("ZONE");

        service = buildService();
    }

    private OutsourceReceiptServiceImpl buildService() throws Exception
    {
        OutsourceReceiptServiceImpl impl = new OutsourceReceiptServiceImpl();
        OutsourceTestSupport.inject(impl, "receiptMapper", receiptMapper());
        OutsourceTestSupport.inject(impl, "receiptDetailMapper", receiptDetailMapper());
        OutsourceTestSupport.inject(impl, "orderMapper", orderMapper());
        OutsourceTestSupport.inject(impl, "orderDetailMapper", orderDetailMapper());
        OutsourceTestSupport.inject(impl, "orderOperationMapper", orderOperationMapper());
        OutsourceTestSupport.inject(impl, "qcRecordMapper", qcRecordMapper());
        OutsourceTestSupport.inject(impl, "balanceMapper", balanceMapper());
        OutsourceTestSupport.inject(impl, "siteMapper", siteMapper());
        OutsourceTestSupport.inject(impl, "postingService", postingService());
        OutsourceTestSupport.inject(impl, "qcBaselineService", qcBaselineService());
        OutsourceTestSupport.inject(impl, "businessCodeService", businessCodeService());
        OutsourceTestSupport.inject(impl, "subcontractPassProcessor", passProcessor());
        OutsourceTestSupport.inject(impl, "orderService", orderService());
        return impl;
    }

    @Test
    @DisplayName("免检行：一次入库 AVAILABLE，建 NOT_REQUIRED 记录并立即自动放行")
    void confirmExemptLinePostsAvailableAndAutoReleases()
    {
        service.confirmReceipt(301L, "tester");

        assertEquals(1, inboundCommands.size());
        InboundCommand command = inboundCommands.get(0);
        assertEquals("OUTSOURCE_RECEIPT", command.getDocType());
        assertEquals("OR-1", command.getDocNo());
        assertEquals(301L, command.getDocId());
        assertEquals(11L, command.getSupplierId());
        assertEquals(7001L, command.getWarehouseSiteId());
        assertEquals(1, command.getLines().size());
        InboundLine line = command.getLines().get(0);
        assertEquals(302L, line.getDocLineId());
        assertEquals(9001L, line.getMaterialId());
        assertEquals(7100L, line.getZoneSiteId());
        assertEquals(7101L, line.getLocationSiteId());
        assertFalse(line.isIqcRequired());
        assertQty("0", line.getUnitCost());
        assertQty("60", line.getQty());

        assertEquals(1, qcRecords.size());
        OsQcRecord qcRecord = qcRecords.get(0);
        assertEquals("OR-1-QC1", qcRecord.getQcNo());
        assertEquals("NOT_REQUIRED", qcRecord.getQcResult());
        assertQty("60", qcRecord.getInspectionQty());
        assertEquals(302L, qcRecord.getReceiptDetailId());

        assertEquals(1, releasedDtos.size());
        assertQty("60", releasedDtos.get(0).getQualifiedQty());
        assertQty("0", releasedDtos.get(0).getRejectedQty());
        assertEquals("COMPANY", releasedDtos.get(0).getDutyParty());

        assertEquals("CONFIRMED", receipt.getReceiptStatus());
        assertEquals("tester", receipt.getConfirmedBy());
        assertNotNull(receipt.getConfirmedTime());
        assertEquals("0", receiptDetail.getQcRequired());
        assertNotNull(receiptDetail.getQcRecordId());
        assertQty("100", orderDetail.getReceivedQty());
        assertEquals("IN_PROGRESS", order.getOrderStatus());
        assertEquals(1, refreshCount);
        assertEquals(1, balanceLookups);
    }

    @Test
    @DisplayName("需检行：入库 IQC_PENDING，建 PENDING 记录且不自动放行")
    void confirmRequiredLineCreatesPendingQc()
    {
        QcBaseline baseline = new QcBaseline();
        baseline.setId(3001L);
        baselines.put(9001L, baseline);
        balance.setStockStatus("IQC_PENDING");

        service.confirmReceipt(301L, "tester");

        assertEquals(1, inboundCommands.size());
        assertTrue(inboundCommands.get(0).getLines().get(0).isIqcRequired());
        assertEquals(1, qcRecords.size());
        assertEquals("PENDING", qcRecords.get(0).getQcResult());
        assertEquals(3001L, qcRecords.get(0).getBaselineId());
        assertEquals(0, releasedDtos.size());
        assertEquals("1", receiptDetail.getQcRequired());
        assertEquals("CONFIRMED", receipt.getReceiptStatus());
        assertQty("100", orderDetail.getReceivedQty());
    }

    @Test
    @DisplayName("累计收货守卫：超计划直接拒绝，过账与建单均不发生")
    void confirmRejectsOverPlan()
    {
        orderDetail.setReceivedQty(d("90"));
        receiptDetail.setQty(d("20"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.confirmReceipt(301L, "tester"));

        assertTrue(ex.getMessage().contains("OS_RECEIPT_QTY_EXCEED"));
        assertEquals(0, inboundCommands.size());
        assertEquals(0, qcRecords.size());
        assertEquals("DRAFT", receipt.getReceiptStatus());
        assertEquals(0, refreshCount);
    }

    @Test
    @DisplayName("过账重放守卫：入库流水已存在时拒绝确认")
    void confirmRejectsPostingReplay()
    {
        postWritten = 0;

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.confirmReceipt(301L, "tester"));

        assertTrue(ex.getMessage().contains("OS_RECEIPT_POSTING_REPLAY"));
        assertEquals(0, qcRecords.size());
        assertEquals("DRAFT", receipt.getReceiptStatus());
    }

    private OsReceiptMapper receiptMapper()
    {
        InvocationHandler handler = (proxy, method, args) -> {
            if ("selectByIdForUpdate".equals(method.getName()) || "selectById".equals(method.getName()))
            {
                return receipt;
            }
            if ("updateById".equals(method.getName()))
            {
                OsReceipt update = (OsReceipt) args[0];
                if (update.getReceiptStatus() != null)
                {
                    receipt.setReceiptStatus(update.getReceiptStatus());
                }
                if (update.getConfirmedBy() != null)
                {
                    receipt.setConfirmedBy(update.getConfirmedBy());
                }
                if (update.getConfirmedTime() != null)
                {
                    receipt.setConfirmedTime(update.getConfirmedTime());
                }
                return 1;
            }
            return null;
        };
        return OutsourceTestSupport.proxy(OsReceiptMapper.class, handler);
    }

    private OsReceiptDetailMapper receiptDetailMapper()
    {
        InvocationHandler handler = (proxy, method, args) -> {
            if ("selectList".equals(method.getName()))
            {
                return List.of(receiptDetail);
            }
            if ("updateById".equals(method.getName()))
            {
                OsReceiptDetail update = (OsReceiptDetail) args[0];
                if (update.getQcRequired() != null)
                {
                    receiptDetail.setQcRequired(update.getQcRequired());
                }
                if (update.getQcRecordId() != null)
                {
                    receiptDetail.setQcRecordId(update.getQcRecordId());
                }
                return 1;
            }
            return null;
        };
        return OutsourceTestSupport.proxy(OsReceiptDetailMapper.class, handler);
    }

    private OsOrderMapper orderMapper()
    {
        InvocationHandler handler = (proxy, method, args) -> {
            if ("selectByIdForUpdate".equals(method.getName()))
            {
                return order;
            }
            if ("updateById".equals(method.getName()))
            {
                OsOrder update = (OsOrder) args[0];
                if (update.getOrderStatus() != null)
                {
                    order.setOrderStatus(update.getOrderStatus());
                }
                return 1;
            }
            return null;
        };
        return OutsourceTestSupport.proxy(OsOrderMapper.class, handler);
    }

    private OsOrderDetailMapper orderDetailMapper()
    {
        InvocationHandler handler = (proxy, method, args) -> {
            if ("selectList".equals(method.getName()))
            {
                return List.of(orderDetail);
            }
            if ("updateById".equals(method.getName()))
            {
                OsOrderDetail update = (OsOrderDetail) args[0];
                if (update.getReceivedQty() != null)
                {
                    orderDetail.setReceivedQty(update.getReceivedQty());
                }
                return 1;
            }
            return null;
        };
        return OutsourceTestSupport.proxy(OsOrderDetailMapper.class, handler);
    }

    private OsOrderOperationMapper orderOperationMapper()
    {
        InvocationHandler handler = (proxy, method, args) -> null;
        return OutsourceTestSupport.proxy(OsOrderOperationMapper.class, handler);
    }

    private OsQcRecordMapper qcRecordMapper()
    {
        InvocationHandler handler = (proxy, method, args) -> {
            if ("insert".equals(method.getName()))
            {
                OsQcRecord record = (OsQcRecord) args[0];
                record.setId(ids.incrementAndGet());
                qcRecords.add(record);
                return 1;
            }
            return null;
        };
        return OutsourceTestSupport.proxy(OsQcRecordMapper.class, handler);
    }

    private InventoryBalanceMapper balanceMapper()
    {
        InvocationHandler handler = (proxy, method, args) -> {
            if ("selectList".equals(method.getName()))
            {
                balanceLookups++;
                return List.of(balance);
            }
            return null;
        };
        return OutsourceTestSupport.proxy(InventoryBalanceMapper.class, handler);
    }

    private SiteMapper siteMapper()
    {
        InvocationHandler handler = (proxy, method, args) -> {
            if ("selectById".equals(method.getName()))
            {
                Long id = (Long) args[0];
                if (7101L == id)
                {
                    return location;
                }
                if (7100L == id)
                {
                    return zone;
                }
                return null;
            }
            return null;
        };
        return OutsourceTestSupport.proxy(SiteMapper.class, handler);
    }

    private IInventoryPostingService postingService()
    {
        InvocationHandler handler = (proxy, method, args) -> {
            if ("postInbound".equals(method.getName()))
            {
                InboundCommand command = (InboundCommand) args[0];
                inboundCommands.add(command);
                return postWritten < 0 ? command.getLines().size() : postWritten;
            }
            return 0;
        };
        return OutsourceTestSupport.proxy(IInventoryPostingService.class, handler);
    }

    private IQcBaselineService qcBaselineService()
    {
        InvocationHandler handler = (proxy, method, args) -> {
            if ("resolveIqcBaselines".equals(method.getName()))
            {
                return new HashMap<>(baselines);
            }
            return null;
        };
        return OutsourceTestSupport.proxy(IQcBaselineService.class, handler);
    }

    private IBusinessCodeService businessCodeService()
    {
        InvocationHandler handler = (proxy, method, args) -> {
            if ("generate".equals(method.getName()))
            {
                return "OR-9";
            }
            return null;
        };
        return OutsourceTestSupport.proxy(IBusinessCodeService.class, handler);
    }

    private SubcontractPassProcessor passProcessor()
    {
        InvocationHandler handler = (proxy, method, args) -> {
            if ("release".equals(method.getName()))
            {
                releasedDtos.add((OsQcJudgeDTO) args[1]);
                return null;
            }
            return null;
        };
        return OutsourceTestSupport.proxy(SubcontractPassProcessor.class, handler);
    }

    private IOutsourceOrderService orderService()
    {
        InvocationHandler handler = (proxy, method, args) -> {
            if ("refreshOrderStatus".equals(method.getName()))
            {
                refreshCount++;
                return null;
            }
            return null;
        };
        return OutsourceTestSupport.proxy(IOutsourceOrderService.class, handler);
    }
}
