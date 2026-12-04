package com.bory.outsource.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.InvocationHandler;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.AbstractWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import com.bory.inv.domain.InventoryBalance;
import com.bory.inv.domain.dto.InboundCommand;
import com.bory.inv.domain.dto.InboundLine;
import com.bory.inv.domain.dto.OutboundCommand;
import com.bory.inv.domain.dto.OutboundLine;
import com.bory.inv.mapper.InventoryBalanceMapper;
import com.bory.inv.service.IInventoryPostingService;
import com.bory.outsource.domain.OsMaterialIssue;
import com.bory.outsource.domain.OsMaterialReturn;
import com.bory.outsource.domain.OsMaterialReturnDetail;
import com.bory.outsource.domain.OsOrder;
import com.bory.outsource.domain.OsOrderDetail;
import com.bory.outsource.domain.OsOrderMaterial;
import com.bory.outsource.domain.dto.OsReturnLineDTO;
import com.bory.outsource.domain.dto.OsReturnSaveDTO;
import com.bory.outsource.domain.dto.OutsideStockCommand;
import com.bory.outsource.domain.dto.OutsideStockSegment;
import com.bory.outsource.mapper.OsMaterialIssueMapper;
import com.bory.outsource.mapper.OsMaterialReturnDetailMapper;
import com.bory.outsource.mapper.OsMaterialReturnMapper;
import com.bory.outsource.mapper.OsOrderDetailMapper;
import com.bory.outsource.mapper.OsOrderMapper;
import com.bory.outsource.mapper.OsOrderMaterialMapper;
import com.bory.outsource.service.impl.OutsourceReturnServiceImpl;
import com.bory.outsource.support.OutsourceTestSupport;
import com.bory.site.domain.Site;
import com.bory.site.mapper.SiteMapper;
import com.bory.system.service.IBusinessCodeService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 退补料服务单测：余料退回分段入库、客供补发成本回写、不良退修回减收货、超限/重放/删除守卫。
 *
 * @author bory
 * @date 2026-12-02
 */
class OutsourceReturnServiceImplTest
{
    private final List<OutsideStockCommand> outsideCommands = new ArrayList<>();
    private final List<String> outsideMethods = new ArrayList<>();
    private final List<InboundCommand> inboundCommands = new ArrayList<>();
    private final List<OutboundCommand> outboundCommands = new ArrayList<>();
    private final List<OsMaterialReturnDetail> details = new ArrayList<>();
    private final List<OsMaterialReturnDetail> insertedDetails = new ArrayList<>();
    private final Map<Long, OsMaterialReturnDetail> detailUpdates = new LinkedHashMap<>();
    private final List<OsOrderDetail> orderDetails = new ArrayList<>();
    private final List<OsOrderMaterial> materials = new ArrayList<>();
    private final List<InventoryBalance> balanceQueries = new ArrayList<>();
    private final AtomicLong ids = new AtomicLong(9100);
    private int inboundWritten = -1;
    private int outboundWritten = -1;
    private int refreshCount;
    private int detailDeletes;
    private boolean masterDeleted;
    private boolean issueConfirmed = true;
    private Object issueQueryWrapper;
    private List<OutsideStockSegment> segments = new ArrayList<>();
    private Long receiveInTxnId = 601L;

    private OsMaterialReturn materialReturn;
    private OsMaterialReturnDetail returnDetail;
    private OsOrder order;
    private OsOrderDetail orderDetail;
    private OsOrderMaterial material;
    private OsMaterialIssue issue;
    private InventoryBalance balance;
    private Site location;
    private Site zone;
    private Site warehouse;
    private Site issueWarehouse;

    private OutsourceReturnServiceImpl service;

    private static BigDecimal d(String value)
    {
        return new BigDecimal(value);
    }

    private static void assertQty(String expected, BigDecimal actual)
    {
        assertEquals(0, d(expected).compareTo(actual), "期望 " + expected + " 实际 " + actual);
    }

    private static OutsideStockSegment segment(Long txnId, String lotNo, Long locationSiteId, String qty,
            String unitCost)
    {
        OutsideStockSegment segment = new OutsideStockSegment();
        segment.setTxnId(txnId);
        segment.setLotNo(lotNo);
        segment.setLocationSiteId(locationSiteId);
        segment.setQty(d(qty));
        segment.setUnitCost(d(unitCost));
        return segment;
    }

    private static OsReturnLineDTO line(Long orderMaterialId, Long locationSiteId, String qty, String lotNo)
    {
        OsReturnLineDTO line = new OsReturnLineDTO();
        line.setOrderMaterialId(orderMaterialId);
        line.setLocationSiteId(locationSiteId);
        line.setQty(d(qty));
        line.setLotNo(lotNo);
        return line;
    }

    @BeforeEach
    void setUp() throws Exception
    {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                OsMaterialIssue.class);
        materialReturn = new OsMaterialReturn();
        materialReturn.setId(301L);
        materialReturn.setReturnNo("OR-1");
        materialReturn.setOrderId(201L);
        materialReturn.setSupplierId(11L);
        materialReturn.setWarehouseId(7001L);
        materialReturn.setOutsideWarehouseId(7200L);
        materialReturn.setReturnType("REMAIN_RETURN");
        materialReturn.setReturnDate(LocalDate.of(2026, 12, 2));
        materialReturn.setReturnStatus("DRAFT");

        returnDetail = new OsMaterialReturnDetail();
        returnDetail.setId(302L);
        returnDetail.setReturnId(301L);
        returnDetail.setLineNo(1);
        returnDetail.setOrderMaterialId(501L);
        returnDetail.setMaterialId(9001L);
        returnDetail.setMaterialCode("M-9001");
        returnDetail.setMaterialName("外壳料");
        returnDetail.setSpecModel("A");
        returnDetail.setWarehouseSiteId(7001L);
        returnDetail.setZoneSiteId(7100L);
        returnDetail.setLocationSiteId(7101L);
        returnDetail.setLotNo("L1");
        returnDetail.setQty(d("40"));
        details.add(returnDetail);

        order = new OsOrder();
        order.setId(201L);
        order.setOrderNo("OO-1");
        order.setSupplierId(11L);
        order.setInWarehouseId(7001L);
        order.setOutWarehouseId(7200L);
        order.setOrderStatus("APPROVED");

        orderDetail = new OsOrderDetail();
        orderDetail.setId(401L);
        orderDetail.setOrderId(201L);
        orderDetail.setLineNo(1);
        orderDetail.setMaterialId(9001L);
        orderDetail.setMaterialCode("M-9001");
        orderDetail.setMaterialName("外壳");
        orderDetail.setSpecModel("A");
        orderDetail.setUnitName("件");
        orderDetail.setPlanQty(d("100"));
        orderDetail.setReceivedQty(d("100"));
        orderDetail.setLineStatus("RECEIVED");
        orderDetails.add(orderDetail);

        material = new OsOrderMaterial();
        material.setId(501L);
        material.setOrderId(201L);
        material.setOrderDetailId(401L);
        material.setLineNo(1);
        material.setSupplyMode("COMPANY");
        material.setMaterialId(9001L);
        material.setMaterialCode("M-9001");
        material.setMaterialName("外壳料");
        material.setSpecModel("A");
        material.setUnitId(1L);
        material.setUnitName("件");
        material.setPlanQty(d("100"));
        material.setIssuedQty(d("100"));
        material.setReturnedQty(d("5"));
        material.setConsumedQty(d("40"));
        material.setUnitCost(d("2"));
        materials.add(material);

        issue = new OsMaterialIssue();
        issue.setId(601L);
        issue.setOrderId(201L);
        issue.setIssueStatus("CONFIRMED");
        issue.setOutWarehouseId(7300L);

        balance = new InventoryBalance();
        balance.setId(8001L);
        balance.setMaterialId(9001L);
        balance.setWarehouseSiteId(7001L);
        balance.setZoneSiteId(7100L);
        balance.setLocationSiteId(7101L);
        balance.setLotNo("L1");
        balance.setStockStatus("AVAILABLE");
        balance.setOnHandQty(d("100"));
        balance.setAvailableQty(d("50"));
        balance.setUnitCost(d("3.5"));

        location = new Site();
        location.setId(7101L);
        location.setParentId(7100L);
        location.setPrimaryUsage("LOCATION");

        zone = new Site();
        zone.setId(7100L);
        zone.setPrimaryUsage("ZONE");

        warehouse = new Site();
        warehouse.setId(7001L);
        warehouse.setPrimaryUsage("WAREHOUSE");

        issueWarehouse = new Site();
        issueWarehouse.setId(7300L);
        issueWarehouse.setPrimaryUsage("WAREHOUSE");

        service = buildService();
    }

    private OutsourceReturnServiceImpl buildService() throws Exception
    {
        OutsourceReturnServiceImpl impl = new OutsourceReturnServiceImpl();
        OutsourceTestSupport.inject(impl, "returnMapper", returnMapper());
        OutsourceTestSupport.inject(impl, "returnDetailMapper", returnDetailMapper());
        OutsourceTestSupport.inject(impl, "orderMapper", orderMapper());
        OutsourceTestSupport.inject(impl, "orderDetailMapper", orderDetailMapper());
        OutsourceTestSupport.inject(impl, "orderMaterialMapper", orderMaterialMapper());
        OutsourceTestSupport.inject(impl, "issueMapper", issueMapper());
        OutsourceTestSupport.inject(impl, "balanceMapper", balanceMapper());
        OutsourceTestSupport.inject(impl, "siteMapper", siteMapper());
        OutsourceTestSupport.inject(impl, "postingService", postingService());
        OutsourceTestSupport.inject(impl, "outsideStockService", outsideStockService());
        OutsourceTestSupport.inject(impl, "businessCodeService", businessCodeService());
        OutsourceTestSupport.inject(impl, "orderService", orderService());
        return impl;
    }

    @Test
    @DisplayName("余料退回：指定批次扣减台账，按段入库并回写成本/流水/已退量")
    void confirmRemainReturnPostsLedgerOutThenInboundBySegment()
    {
        segments = List.of(segment(5011L, "L1", 7101L, "30", "2"), segment(5012L, "L2", 7102L, "10", "4"));

        service.confirmReturn(301L, "tester");

        assertEquals(1, outsideCommands.size());
        OutsideStockCommand command = outsideCommands.get(0);
        assertEquals("RETURN_OUT", command.getTxnType());
        assertEquals("RETURN", command.getBizType());
        assertEquals("OR-1", command.getBizNo());
        assertEquals(301L, command.getDocId());
        assertEquals(302L, command.getDocLineId());
        assertEquals(7300L, command.getWarehouseSiteId());
        assertEquals("L1", command.getLotNo());
        assertQty("40", command.getQty());

        assertEquals(1, inboundCommands.size());
        InboundCommand inbound = inboundCommands.get(0);
        assertEquals("OUTSOURCE_RETURN", inbound.getDocType());
        assertEquals("OUTSOURCE_RETURN", inbound.getBizType());
        assertEquals("OR-1", inbound.getDocNo());
        assertEquals(301L, inbound.getDocId());
        assertEquals("OO-1", inbound.getSourceDocNo());
        assertEquals(7001L, inbound.getWarehouseSiteId());
        assertEquals(2, inbound.getLines().size());
        InboundLine first = inbound.getLines().get(0);
        assertEquals(1, first.getLineNo());
        assertEquals(302L, first.getDocLineId());
        assertEquals("L1", first.getLotNo());
        assertEquals(7100L, first.getZoneSiteId());
        assertEquals(7101L, first.getLocationSiteId());
        assertQty("2", first.getUnitCost());
        InboundLine second = inbound.getLines().get(1);
        assertEquals(2, second.getLineNo());
        assertEquals("L2", second.getLotNo());
        assertEquals(7101L, second.getLocationSiteId());
        assertQty("4", second.getUnitCost());

        assertEquals("CONFIRMED", materialReturn.getReturnStatus());
        assertEquals("tester", materialReturn.getConfirmedBy());
        assertEquals(5011L, returnDetail.getOutsideTxnId());
        assertQty("2.5", returnDetail.getUnitCost());
        assertQty("45", material.getReturnedQty());
        assertEquals(1, refreshCount);
        assertEquals(0, outboundCommands.size());
    }

    @Test
    @DisplayName("客供补发：本厂 AVAILABLE 出库后按行成本入外协台账，加权回写已发量与成本")
    void confirmReplenishIssuePostsOutboundAndReplenishesLedger()
    {
        materialReturn.setReturnType("REPLENISH_ISSUE");
        material.setIssuedQty(d("80"));
        returnDetail.setQty(d("20"));

        service.confirmReturn(301L, "tester");

        assertEquals(1, outboundCommands.size());
        OutboundCommand outbound = outboundCommands.get(0);
        assertEquals("OUTSOURCE_REPLENISH", outbound.getDocType());
        assertEquals("REPLENISH", outbound.getBizType());
        assertEquals("OO-1", outbound.getSourceDocNo());
        assertEquals(7001L, outbound.getWarehouseSiteId());
        assertEquals(1, outbound.getLines().size());
        OutboundLine outboundLine = outbound.getLines().get(0);
        assertEquals(302L, outboundLine.getDocLineId());
        assertEquals("AVAILABLE", outboundLine.getStockStatus());
        assertEquals(7100L, outboundLine.getZoneSiteId());
        assertEquals(7101L, outboundLine.getLocationSiteId());
        assertEquals("L1", outboundLine.getLotNo());
        assertQty("20", outboundLine.getQty());

        assertEquals(1, outsideCommands.size());
        OutsideStockCommand command = outsideCommands.get(0);
        assertEquals("REPLENISH_IN", command.getTxnType());
        assertEquals("REPLENISH", command.getBizType());
        assertEquals("OR-1", command.getBizNo());
        assertEquals(7300L, command.getWarehouseSiteId());
        assertEquals(7101L, command.getLocationSiteId());
        assertQty("3.5", command.getUnitCost());
        assertQty("20", command.getQty());

        assertEquals(601L, returnDetail.getOutsideTxnId());
        assertQty("3.5", returnDetail.getUnitCost());
        assertQty("100", material.getIssuedQty());
        assertQty("2.3", material.getUnitCost());
        assertEquals("CONFIRMED", materialReturn.getReturnStatus());
        assertEquals(1, refreshCount);
        assertEquals(0, inboundCommands.size());
    }

    @Test
    @DisplayName("不良退修：HOLD 出库、不写外协台账，回减唯一匹配订单行的收货量")
    void confirmDefectReturnPostsHoldOutboundAndReducesReceived()
    {
        materialReturn.setReturnType("DEFECT_RETURN");
        returnDetail.setOrderMaterialId(null);
        returnDetail.setQty(d("20"));

        service.confirmReturn(301L, "tester");

        assertEquals(1, outboundCommands.size());
        OutboundCommand outbound = outboundCommands.get(0);
        assertEquals("OUTSOURCE_DEFECT_RETURN", outbound.getDocType());
        assertEquals("RETURN", outbound.getBizType());
        assertEquals(7001L, outbound.getWarehouseSiteId());
        assertEquals(1, outbound.getLines().size());
        OutboundLine outboundLine = outbound.getLines().get(0);
        assertEquals("HOLD", outboundLine.getStockStatus());
        assertEquals(9001L, outboundLine.getMaterialId());
        assertQty("20", outboundLine.getQty());

        assertEquals(0, outsideCommands.size());
        assertEquals(0, inboundCommands.size());
        assertQty("80", orderDetail.getReceivedQty());
        assertEquals("CONFIRMED", materialReturn.getReturnStatus());
        assertEquals(1, refreshCount);
    }

    @Test
    @DisplayName("不良退修：同物料多条订单行且无关联用料时拒绝，不静默选行")
    void confirmDefectRejectsAmbiguousOrderDetail()
    {
        materialReturn.setReturnType("DEFECT_RETURN");
        returnDetail.setOrderMaterialId(null);
        returnDetail.setQty(d("20"));
        OsOrderDetail duplicate = new OsOrderDetail();
        duplicate.setId(403L);
        duplicate.setOrderId(201L);
        duplicate.setLineNo(3);
        duplicate.setMaterialId(9001L);
        duplicate.setUnitName("件");
        orderDetails.add(duplicate);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.confirmReturn(301L, "tester"));

        assertTrue(ex.getMessage().contains("OS_RETURN_ORDER_DETAIL_AMBIGUOUS"), ex.getMessage());
        assertEquals(0, outboundCommands.size());
        assertEquals("DRAFT", materialReturn.getReturnStatus());
        assertQty("100", orderDetail.getReceivedQty());
    }

    @Test
    @DisplayName("不良退修：关联用料单位与成品不同时，出库单位取订单行成品")
    void confirmDefectUsesFinishedGoodsUnitWhenLinkedMaterialDiffers()
    {
        materialReturn.setReturnType("DEFECT_RETURN");
        returnDetail.setOrderMaterialId(501L);
        returnDetail.setQty(d("20"));
        material.setUnitName("kg");

        service.confirmReturn(301L, "tester");

        assertEquals(1, outboundCommands.size());
        OutboundLine line = outboundCommands.get(0).getLines().get(0);
        assertEquals(9001L, line.getMaterialId());
        assertEquals("件", line.getBaseUom());
        assertQty("80", orderDetail.getReceivedQty());
    }

    @Test
    @DisplayName("余料退回：超过可退余量时整单拒绝且零过账")
    void confirmRemainReturnRejectsOverReturnWithoutPosting()
    {
        returnDetail.setQty(d("56"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.confirmReturn(301L, "tester"));

        assertTrue(ex.getMessage().contains("OS_RETURN_QTY_EXCEED"), ex.getMessage());
        assertEquals(0, outsideCommands.size());
        assertEquals(0, inboundCommands.size());
        assertEquals("DRAFT", materialReturn.getReturnStatus());
        assertQty("5", material.getReturnedQty());
        assertNull(returnDetail.getOutsideTxnId());
    }

    @Test
    @DisplayName("客供补发：本厂可用库存不足时拒绝且不写出库/台账")
    void confirmReplenishIssueRejectsStockShort()
    {
        materialReturn.setReturnType("REPLENISH_ISSUE");
        material.setIssuedQty(d("80"));
        returnDetail.setQty(d("20"));
        balance.setAvailableQty(d("10"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.confirmReturn(301L, "tester"));

        assertTrue(ex.getMessage().contains("OS_RETURN_STOCK_SHORT"), ex.getMessage());
        assertEquals(0, outboundCommands.size());
        assertEquals(0, outsideCommands.size());
        assertEquals("DRAFT", materialReturn.getReturnStatus());
    }

    @Test
    @DisplayName("客供补发：同物料多行合计超过可补上限时拒绝且不写出库")
    void confirmReplenishRejectsMultiLineOverIssue()
    {
        materialReturn.setReturnType("REPLENISH_ISSUE");
        material.setIssuedQty(d("80"));
        OsMaterialReturnDetail second = new OsMaterialReturnDetail();
        second.setId(303L);
        second.setReturnId(301L);
        second.setLineNo(2);
        second.setOrderMaterialId(501L);
        second.setMaterialId(9001L);
        second.setMaterialCode("M-9001");
        second.setMaterialName("外壳料");
        second.setZoneSiteId(7100L);
        second.setLocationSiteId(7101L);
        second.setQty(d("16"));
        details.add(second);
        returnDetail.setQty(d("20"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.confirmReturn(301L, "tester"));

        assertTrue(ex.getMessage().contains("OS_RETURN_QTY_EXCEED"), ex.getMessage());
        assertEquals(0, outboundCommands.size());
        assertEquals("DRAFT", materialReturn.getReturnStatus());
    }

    @Test
    @DisplayName("余料退回：入库流水重放（写入 0 行）时拒绝并保持草稿")
    void confirmRemainReturnRejectsPostingReplay()
    {
        segments = List.of(segment(5011L, "L1", 7101L, "40", "2"));
        inboundWritten = 0;

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.confirmReturn(301L, "tester"));

        assertTrue(ex.getMessage().contains("OS_RETURN_POSTING_REPLAY"), ex.getMessage());
        assertEquals("DRAFT", materialReturn.getReturnStatus());
        assertNull(returnDetail.getOutsideTxnId());
        assertQty("5", material.getReturnedQty());
    }

    @Test
    @DisplayName("余料退回：未指定批次时走 FIFO 扣减，批次取台账段")
    void confirmRemainReturnUsesFifoWhenLotMissing()
    {
        returnDetail.setLotNo(null);
        segments = List.of(segment(5011L, "L9", 7101L, "40", "2"));

        service.confirmReturn(301L, "tester");

        assertEquals(List.of("deductFifo"), outsideMethods);
        assertEquals(1, inboundCommands.size());
        assertEquals("L9", inboundCommands.get(0).getLines().get(0).getLotNo());
    }

    @Test
    @DisplayName("余料退回：同物料多行合计超过可退余量时拒绝")
    void confirmRemainReturnsRejectsMultiLineOverReturn()
    {
        OsMaterialReturnDetail second = new OsMaterialReturnDetail();
        second.setId(303L);
        second.setReturnId(301L);
        second.setLineNo(2);
        second.setOrderMaterialId(501L);
        second.setMaterialId(9001L);
        second.setMaterialCode("M-9001");
        second.setMaterialName("外壳料");
        second.setZoneSiteId(7100L);
        second.setLocationSiteId(7101L);
        second.setQty(d("16"));
        details.add(second);
        returnDetail.setQty(d("40"));
        segments = List.of(segment(5011L, "L1", 7101L, "40", "2"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.confirmReturn(301L, "tester"));

        assertTrue(ex.getMessage().contains("OS_RETURN_QTY_EXCEED"), ex.getMessage());
        assertEquals(0, inboundCommands.size());
        assertEquals("DRAFT", materialReturn.getReturnStatus());
        assertQty("5", material.getReturnedQty());
    }

    @Test
    @DisplayName("余料退回：订单无已确认发料单时无法定位台账桶")
    void confirmRemainReturnRequiresConfirmedIssue()
    {
        issueConfirmed = false;
        segments = List.of(segment(5011L, "L1", 7101L, "40", "2"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.confirmReturn(301L, "tester"));

        assertTrue(ex.getMessage().contains("OS_RETURN_ISSUE_REQUIRED"), ex.getMessage());
        assertEquals(0, outsideCommands.size());
        assertEquals(0, inboundCommands.size());
    }

    @Test
    @DisplayName("余料退回：台账桶只取已确认发料单")
    void confirmRemainReturnQueriesOnlyConfirmedIssue()
    {
        segments = List.of(segment(5011L, "L1", 7101L, "40", "2"));

        service.confirmReturn(301L, "tester");

        assertNotNull(issueQueryWrapper);
        AbstractWrapper<?, ?, ?> wrapper = (AbstractWrapper<?, ?, ?>) issueQueryWrapper;
        String sqlSegment = wrapper.getSqlSegment();
        assertTrue(sqlSegment.contains("issue_status ="), sqlSegment);
        assertTrue(wrapper.getParamNameValuePairs().containsValue("CONFIRMED"), "未按 CONFIRMED 过滤发料单");
    }

    @Test
    @DisplayName("余料退回：入库仅写入部分行时拒绝")
    void confirmRemainReturnRejectsPartialPosting()
    {
        segments = List.of(segment(5011L, "L1", 7101L, "30", "2"),
                segment(5012L, "L2", 7102L, "10", "4"));
        inboundWritten = 1;

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.confirmReturn(301L, "tester"));

        assertTrue(ex.getMessage().contains("OS_RETURN_POSTING_PARTIAL"), ex.getMessage());
        assertEquals("DRAFT", materialReturn.getReturnStatus());
    }

    @Test
    @DisplayName("已确认单据不允许再次确认")
    void confirmRejectsConfirmedReturn()
    {
        materialReturn.setReturnStatus("CONFIRMED");

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.confirmReturn(301L, "tester"));

        assertTrue(ex.getMessage().contains("OS_RETURN_CONFIRMED_LOCK"), ex.getMessage());
        assertEquals(0, outsideCommands.size());
        assertEquals(0, inboundCommands.size());
    }

    @Test
    @DisplayName("新建草稿：默认仓取订单入库仓/外协仓，明细回填快照与库区")
    void saveReturnCreatesDraftWithDefaults()
    {
        OsReturnSaveDTO dto = new OsReturnSaveDTO();
        dto.setOrderId(201L);
        dto.setReturnType("REMAIN_RETURN");
        dto.setLines(List.of(line(501L, 7101L, "10", "L1")));

        Long id = service.saveReturn(dto, "tester");

        assertEquals(301L, id);
        assertEquals("OR-9", materialReturn.getReturnNo());
        assertEquals("DRAFT", materialReturn.getReturnStatus());
        assertEquals(LocalDate.now(), materialReturn.getReturnDate());
        assertEquals(7001L, materialReturn.getWarehouseId());
        assertEquals(7200L, materialReturn.getOutsideWarehouseId());
        assertEquals("tester", materialReturn.getCreateBy());
        assertEquals(1, insertedDetails.size());
        OsMaterialReturnDetail saved = insertedDetails.get(0);
        assertEquals(301L, saved.getReturnId());
        assertEquals(1, saved.getLineNo());
        assertEquals(501L, saved.getOrderMaterialId());
        assertEquals(9001L, saved.getMaterialId());
        assertEquals("M-9001", saved.getMaterialCode());
        assertEquals("外壳料", saved.getMaterialName());
        assertEquals(7001L, saved.getWarehouseSiteId());
        assertEquals(7100L, saved.getZoneSiteId());
        assertEquals(7101L, saved.getLocationSiteId());
        assertEquals("L1", saved.getLotNo());
        assertQty("10", saved.getQty());
    }

    @Test
    @DisplayName("客供补发草稿：未指定仓库时取最近已确认发料单出库仓")
    void saveReplenishDefaultsToLatestIssueWarehouse()
    {
        OsReturnSaveDTO dto = new OsReturnSaveDTO();
        dto.setOrderId(201L);
        dto.setReturnType("REPLENISH_ISSUE");
        dto.setLines(List.of(line(501L, 7101L, "5", null)));

        service.saveReturn(dto, "tester");

        assertEquals(7300L, materialReturn.getWarehouseId());
        assertEquals(7200L, materialReturn.getOutsideWarehouseId());
        assertEquals(1, insertedDetails.size());
    }

    @Test
    @DisplayName("保存：用料行不属于该订单时拒绝")
    void saveReturnRejectsForeignMaterial()
    {
        OsReturnSaveDTO dto = new OsReturnSaveDTO();
        dto.setOrderId(201L);
        dto.setReturnType("REMAIN_RETURN");
        dto.setLines(List.of(line(999L, 7101L, "10", null)));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.saveReturn(dto, "tester"));

        assertTrue(ex.getMessage().contains("OS_RETURN_MATERIAL_INVALID"), ex.getMessage());
        assertEquals(0, insertedDetails.size());
    }

    @Test
    @DisplayName("保存：数量非正或库位缺失时拒绝")
    void saveReturnRejectsInvalidQtyAndLocation()
    {
        OsReturnSaveDTO zeroQty = new OsReturnSaveDTO();
        zeroQty.setOrderId(201L);
        zeroQty.setReturnType("REMAIN_RETURN");
        zeroQty.setLines(List.of(line(501L, 7101L, "0", null)));
        ServiceException qtyEx = assertThrows(ServiceException.class,
                () -> service.saveReturn(zeroQty, "tester"));
        assertTrue(qtyEx.getMessage().contains("OS_RETURN_QTY_INVALID"), qtyEx.getMessage());

        OsReturnSaveDTO noLocation = new OsReturnSaveDTO();
        noLocation.setOrderId(201L);
        noLocation.setReturnType("REMAIN_RETURN");
        noLocation.setLines(List.of(line(501L, null, "5", null)));
        ServiceException locationEx = assertThrows(ServiceException.class,
                () -> service.saveReturn(noLocation, "tester"));
        assertTrue(locationEx.getMessage().contains("OS_RETURN_LOCATION_REQUIRED"), locationEx.getMessage());
        assertEquals(0, insertedDetails.size());
    }

    @Test
    @DisplayName("保存：本厂仓必须是用途为 WAREHOUSE 的地点")
    void saveReturnRejectsNonWarehouseSite()
    {
        OsReturnSaveDTO dto = new OsReturnSaveDTO();
        dto.setOrderId(201L);
        dto.setReturnType("REMAIN_RETURN");
        dto.setWarehouseId(7101L);
        dto.setLines(List.of(line(501L, 7101L, "5", null)));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.saveReturn(dto, "tester"));

        assertTrue(ex.getMessage().contains("OS_RETURN_WAREHOUSE_INVALID"), ex.getMessage());
        assertEquals(0, insertedDetails.size());
    }

    @Test
    @DisplayName("保存：无已确认发料单且未指定本厂仓时拒绝")
    void saveReplenishRequiresWarehouseWithoutIssue()
    {
        issueConfirmed = false;
        OsReturnSaveDTO dto = new OsReturnSaveDTO();
        dto.setOrderId(201L);
        dto.setReturnType("REPLENISH_ISSUE");
        dto.setLines(List.of(line(501L, 7101L, "5", null)));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.saveReturn(dto, "tester"));

        assertTrue(ex.getMessage().contains("OS_RETURN_WAREHOUSE_REQUIRED"), ex.getMessage());
        assertEquals(0, insertedDetails.size());
    }

    @Test
    @DisplayName("保存不良退修行：未指定订单行且物料对应多条成品行时拒绝")
    void saveDefectReturnRejectsAmbiguousMaterial()
    {
        OsOrderDetail duplicate = new OsOrderDetail();
        duplicate.setId(403L);
        duplicate.setOrderId(201L);
        duplicate.setLineNo(3);
        duplicate.setMaterialId(9001L);
        duplicate.setUnitName("件");
        orderDetails.add(duplicate);
        OsReturnLineDTO line = new OsReturnLineDTO();
        line.setMaterialId(9001L);
        line.setMaterialCode("M-9001");
        line.setLocationSiteId(7101L);
        line.setQty(d("5"));
        OsReturnSaveDTO dto = new OsReturnSaveDTO();
        dto.setOrderId(201L);
        dto.setReturnType("DEFECT_RETURN");
        dto.setLines(List.of(line));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.saveReturn(dto, "tester"));

        assertTrue(ex.getMessage().contains("OS_RETURN_ORDER_DETAIL_AMBIGUOUS"), ex.getMessage());
        assertEquals(0, insertedDetails.size());
    }

    @Test
    @DisplayName("保存不良退修行：指定订单行但成品行未挂用料且同物料多行时拒绝")
    void saveDefectReturnRejectsUnlinkedOrderDetailWithDuplicateMaterial()
    {
        OsOrderDetail duplicate = new OsOrderDetail();
        duplicate.setId(403L);
        duplicate.setOrderId(201L);
        duplicate.setLineNo(3);
        duplicate.setMaterialId(9001L);
        duplicate.setUnitName("件");
        orderDetails.add(duplicate);
        OsReturnLineDTO line = new OsReturnLineDTO();
        line.setOrderDetailId(403L);
        line.setLocationSiteId(7101L);
        line.setQty(d("5"));
        OsReturnSaveDTO dto = new OsReturnSaveDTO();
        dto.setOrderId(201L);
        dto.setReturnType("DEFECT_RETURN");
        dto.setLines(List.of(line));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.saveReturn(dto, "tester"));

        assertTrue(ex.getMessage().contains("OS_RETURN_ORDER_DETAIL_AMBIGUOUS"), ex.getMessage());
        assertEquals(0, insertedDetails.size());
    }

    @Test
    @DisplayName("不良退修：成品行无用料关联但同物料唯一时可保存并确认")
    void saveDefectWithoutMaterialLinkSingleCandidateStaysConfirmable()
    {
        orderDetails.clear();
        OsOrderDetail only = new OsOrderDetail();
        only.setId(403L);
        only.setOrderId(201L);
        only.setLineNo(1);
        only.setMaterialId(9001L);
        only.setMaterialCode("FG-9");
        only.setMaterialName("成品九");
        only.setUnitName("件");
        only.setPlanQty(d("50"));
        only.setReceivedQty(d("50"));
        only.setLineStatus("RECEIVED");
        orderDetails.add(only);
        OsReturnLineDTO line = new OsReturnLineDTO();
        line.setMaterialId(9001L);
        line.setMaterialCode("M-9001");
        line.setLocationSiteId(7101L);
        line.setQty(d("5"));
        OsReturnSaveDTO dto = new OsReturnSaveDTO();
        dto.setOrderId(201L);
        dto.setReturnType("DEFECT_RETURN");
        dto.setLines(List.of(line));

        service.saveReturn(dto, "tester");

        assertEquals(1, insertedDetails.size());
        OsMaterialReturnDetail saved = insertedDetails.get(0);
        assertNull(saved.getOrderMaterialId());
        assertEquals(9001L, saved.getMaterialId());
        details.clear();
        details.add(saved);

        service.confirmReturn(301L, "tester");

        assertEquals(1, outboundCommands.size());
        OutboundLine outboundLine = outboundCommands.get(0).getLines().get(0);
        assertEquals(9001L, outboundLine.getMaterialId());
        assertEquals("件", outboundLine.getBaseUom());
        assertQty("45", orderDetails.get(0).getReceivedQty());
        assertEquals("CONFIRMED", materialReturn.getReturnStatus());
    }

    @Test
    @DisplayName("保存不良退修行：指定订单行时固化关联用料并回填成品快照")
    void saveDefectReturnPersistsOrderDetailLink()
    {
        OsOrderDetail third = new OsOrderDetail();
        third.setId(403L);
        third.setOrderId(201L);
        third.setLineNo(3);
        third.setMaterialId(9001L);
        third.setMaterialCode("FG-3");
        third.setMaterialName("成品三");
        third.setSpecModel("C");
        third.setUnitName("件");
        orderDetails.add(third);
        OsOrderMaterial linked = new OsOrderMaterial();
        linked.setId(502L);
        linked.setOrderId(201L);
        linked.setOrderDetailId(403L);
        linked.setLineNo(1);
        linked.setSupplyMode("COMPANY");
        linked.setMaterialId(8001L);
        linked.setMaterialCode("M-8001");
        linked.setMaterialName("组件B");
        linked.setUnitId(1L);
        linked.setUnitName("件");
        materials.add(linked);
        OsReturnLineDTO line = new OsReturnLineDTO();
        line.setOrderDetailId(403L);
        line.setLocationSiteId(7101L);
        line.setQty(d("5"));
        OsReturnSaveDTO dto = new OsReturnSaveDTO();
        dto.setOrderId(201L);
        dto.setReturnType("DEFECT_RETURN");
        dto.setLines(List.of(line));

        service.saveReturn(dto, "tester");

        assertEquals(1, insertedDetails.size());
        OsMaterialReturnDetail saved = insertedDetails.get(0);
        assertEquals(502L, saved.getOrderMaterialId());
        assertEquals(9001L, saved.getMaterialId());
        assertEquals("FG-3", saved.getMaterialCode());
        assertEquals("成品三", saved.getMaterialName());
    }

    @Test
    @DisplayName("修改草稿：保留单号，整单重建明细")
    void saveReturnRebuildsDetailsOnUpdate()
    {
        OsReturnSaveDTO dto = new OsReturnSaveDTO();
        dto.setId(301L);
        dto.setReturnType("REMAIN_RETURN");
        dto.setLines(List.of(line(501L, 7101L, "12", null)));

        Long id = service.saveReturn(dto, "tester");

        assertEquals(301L, id);
        assertEquals("OR-1", materialReturn.getReturnNo());
        assertEquals(1, detailDeletes);
        assertEquals(1, insertedDetails.size());
        assertQty("12", insertedDetails.get(0).getQty());
    }

    @Test
    @DisplayName("修改草稿：不允许变更所属订单")
    void saveReturnRejectsOrderChange()
    {
        OsReturnSaveDTO dto = new OsReturnSaveDTO();
        dto.setId(301L);
        dto.setOrderId(999L);
        dto.setReturnType("REMAIN_RETURN");
        dto.setLines(List.of(line(501L, 7101L, "10", null)));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.saveReturn(dto, "tester"));

        assertTrue(ex.getMessage().contains("OS_RETURN_ORDER_IMMUTABLE"), ex.getMessage());
        assertEquals(0, detailDeletes);
    }

    @Test
    @DisplayName("删除草稿：删明细后逻辑删主档")
    void removeReturnDeletesDraftDetails()
    {
        service.removeReturn(301L, "tester");

        assertEquals(1, detailDeletes);
        assertTrue(masterDeleted);
    }

    @Test
    @DisplayName("删除：已确认单据拒绝")
    void removeReturnRejectsConfirmed()
    {
        materialReturn.setReturnStatus("CONFIRMED");

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.removeReturn(301L, "tester"));

        assertTrue(ex.getMessage().contains("OS_RETURN_CONFIRMED_LOCK"), ex.getMessage());
        assertEquals(0, detailDeletes);
        assertFalse(masterDeleted);
    }

    private void applyDetailUpdate(OsMaterialReturnDetail update)
    {
        detailUpdates.put(update.getId(), update);
        for (OsMaterialReturnDetail detail : details)
        {
            if (detail.getId().equals(update.getId()))
            {
                if (update.getUnitCost() != null)
                {
                    detail.setUnitCost(update.getUnitCost());
                }
                if (update.getOutsideTxnId() != null)
                {
                    detail.setOutsideTxnId(update.getOutsideTxnId());
                }
            }
        }
    }

    private OsMaterialReturnMapper returnMapper()
    {
        InvocationHandler handler = (proxy, method, args) -> {
            if ("selectByIdForUpdate".equals(method.getName()) || "selectById".equals(method.getName()))
            {
                return materialReturn;
            }
            if ("insert".equals(method.getName()))
            {
                OsMaterialReturn insert = (OsMaterialReturn) args[0];
                if (insert.getId() == null)
                {
                    insert.setId(301L);
                }
                materialReturn = insert;
                return 1;
            }
            if ("updateById".equals(method.getName()))
            {
                OsMaterialReturn update = (OsMaterialReturn) args[0];
                if (update.getReturnStatus() != null)
                {
                    materialReturn.setReturnStatus(update.getReturnStatus());
                }
                if (update.getConfirmedBy() != null)
                {
                    materialReturn.setConfirmedBy(update.getConfirmedBy());
                }
                if (update.getConfirmedTime() != null)
                {
                    materialReturn.setConfirmedTime(update.getConfirmedTime());
                }
                return 1;
            }
            if ("deleteById".equals(method.getName()))
            {
                masterDeleted = true;
                return 1;
            }
            return null;
        };
        return OutsourceTestSupport.proxy(OsMaterialReturnMapper.class, handler);
    }

    private OsMaterialReturnDetailMapper returnDetailMapper()
    {
        InvocationHandler handler = (proxy, method, args) -> {
            if ("selectList".equals(method.getName()))
            {
                return new ArrayList<>(details);
            }
            if ("insert".equals(method.getName()))
            {
                OsMaterialReturnDetail insert = (OsMaterialReturnDetail) args[0];
                insert.setId(ids.incrementAndGet());
                insertedDetails.add(insert);
                return 1;
            }
            if ("updateById".equals(method.getName()))
            {
                applyDetailUpdate((OsMaterialReturnDetail) args[0]);
                return 1;
            }
            if ("delete".equals(method.getName()))
            {
                detailDeletes++;
                return 1;
            }
            return null;
        };
        return OutsourceTestSupport.proxy(OsMaterialReturnDetailMapper.class, handler);
    }

    private OsOrderMapper orderMapper()
    {
        InvocationHandler handler = (proxy, method, args) -> {
            if ("selectByIdForUpdate".equals(method.getName()))
            {
                return order;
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
                return new ArrayList<>(orderDetails);
            }
            if ("updateById".equals(method.getName()))
            {
                OsOrderDetail update = (OsOrderDetail) args[0];
                for (OsOrderDetail target : orderDetails)
                {
                    if (target.getId().equals(update.getId()))
                    {
                        if (update.getReceivedQty() != null)
                        {
                            target.setReceivedQty(update.getReceivedQty());
                        }
                        if (update.getLineStatus() != null)
                        {
                            target.setLineStatus(update.getLineStatus());
                        }
                    }
                }
                return 1;
            }
            return null;
        };
        return OutsourceTestSupport.proxy(OsOrderDetailMapper.class, handler);
    }

    private OsOrderMaterialMapper orderMaterialMapper()
    {
        InvocationHandler handler = (proxy, method, args) -> {
            if ("selectList".equals(method.getName()))
            {
                return new ArrayList<>(materials);
            }
            if ("updateById".equals(method.getName()))
            {
                OsOrderMaterial update = (OsOrderMaterial) args[0];
                for (OsOrderMaterial target : materials)
                {
                    if (target.getId().equals(update.getId()))
                    {
                        if (update.getReturnedQty() != null)
                        {
                            target.setReturnedQty(update.getReturnedQty());
                        }
                        if (update.getIssuedQty() != null)
                        {
                            target.setIssuedQty(update.getIssuedQty());
                        }
                        if (update.getUnitCost() != null)
                        {
                            target.setUnitCost(update.getUnitCost());
                        }
                    }
                }
                return 1;
            }
            return null;
        };
        return OutsourceTestSupport.proxy(OsOrderMaterialMapper.class, handler);
    }

    private OsMaterialIssueMapper issueMapper()
    {
        InvocationHandler handler = (proxy, method, args) -> {
            if ("selectList".equals(method.getName()))
            {
                issueQueryWrapper = args[0];
                return issueConfirmed ? List.of(issue) : List.of();
            }
            return null;
        };
        return OutsourceTestSupport.proxy(OsMaterialIssueMapper.class, handler);
    }

    private InventoryBalanceMapper balanceMapper()
    {
        InvocationHandler handler = (proxy, method, args) -> {
            if ("selectForUpdate".equals(method.getName()))
            {
                balanceQueries.add(balance);
                return balance;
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
                if (7001L == id)
                {
                    return warehouse;
                }
                if (7300L == id)
                {
                    return issueWarehouse;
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
                return inboundWritten < 0 ? command.getLines().size() : inboundWritten;
            }
            if ("postOutbound".equals(method.getName()))
            {
                OutboundCommand command = (OutboundCommand) args[0];
                outboundCommands.add(command);
                return outboundWritten < 0 ? command.getLines().size() : outboundWritten;
            }
            return 0;
        };
        return OutsourceTestSupport.proxy(IInventoryPostingService.class, handler);
    }

    private OutsideStockDomainService outsideStockService()
    {
        InvocationHandler handler = (proxy, method, args) -> {
            if ("deductByLot".equals(method.getName()) || "deductFifo".equals(method.getName()))
            {
                outsideMethods.add(method.getName());
                outsideCommands.add((OutsideStockCommand) args[0]);
                return new ArrayList<>(segments);
            }
            if ("receiveIn".equals(method.getName()))
            {
                outsideMethods.add(method.getName());
                outsideCommands.add((OutsideStockCommand) args[0]);
                return receiveInTxnId;
            }
            return null;
        };
        return OutsourceTestSupport.proxy(OutsideStockDomainService.class, handler);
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
