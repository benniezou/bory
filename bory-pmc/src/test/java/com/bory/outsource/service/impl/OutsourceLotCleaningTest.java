package com.bory.outsource.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.bory.inventory.domain.InventoryBalance;
import com.bory.inventory.domain.dto.InboundCommand;
import com.bory.inventory.domain.dto.InboundLine;
import com.bory.inventory.domain.dto.OutboundCommand;
import com.bory.inventory.domain.dto.OutboundLine;
import com.bory.inventory.service.IInventoryAllocationService;
import com.bory.inventory.service.IInventoryPostingService;
import com.bory.material.domain.Material;
import com.bory.material.service.MaterialInfoFiller;
import com.bory.outsource.domain.OsMaterialIssue;
import com.bory.outsource.domain.OsMaterialIssueDetail;
import com.bory.outsource.domain.OsMaterialReturnDetail;
import com.bory.outsource.domain.OsOrder;
import com.bory.outsource.domain.OsOrderMaterial;
import com.bory.outsource.domain.OsReceipt;
import com.bory.outsource.domain.OsReceiptDetail;
import com.bory.outsource.domain.dto.OutsideStockSegment;
import com.bory.outsource.mapper.OsMaterialIssueDetailMapper;
import com.bory.outsource.mapper.OsMaterialIssueMapper;
import com.bory.outsource.mapper.OsOrderMapper;
import com.bory.outsource.mapper.OsOrderMaterialMapper;
import com.bory.outsource.service.IOutsourceOrderService;
import com.bory.outsource.service.OutsideStockDomainService;
import com.bory.gad.site.domain.Site;
import com.bory.gad.site.mapper.SiteMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * 委外入库/出库批次口径（BORY-12-0323）：批次是否保留一律以物料主档 is_batch 为准，
 * 与出库侧（InventoryIssueServiceImpl 等）同口径。非批次物料即便单据填了批次，
 * 入库也必须落空批次，否则结存按含 lot_no 的六元组定位，单据批次会被永久锁死在余额行上。
 */
@ExtendWith(MockitoExtension.class)
class OutsourceLotCleaningTest
{
    private static final Long NON_BATCH_MATERIAL = 5001L;

    private static final Long BATCH_MATERIAL = 5002L;

    private static final Long UNKNOWN_MATERIAL = 5003L;

    private static final Long LOCATION_ID = 111L;

    private static final Long ZONE_ID = 110L;

    @Mock
    private SiteMapper siteMapper;

    @Mock
    private MaterialInfoFiller materialInfoFiller;

    @Mock
    private OsMaterialIssueMapper issueMapper;

    @Mock
    private OsMaterialIssueDetailMapper detailMapper;

    @Mock
    private OsOrderMapper orderMapper;

    @Mock
    private OsOrderMaterialMapper orderMaterialMapper;

    @Mock
    private IInventoryAllocationService allocationService;

    @Mock
    private IInventoryPostingService postingService;

    @Mock
    private OutsideStockDomainService outsideStockDomainService;

    @Mock
    private IOutsourceOrderService orderService;

    @InjectMocks
    private OutsourceReceiptServiceImpl receiptService;

    @InjectMocks
    private OutsourceReturnServiceImpl returnService;

    @InjectMocks
    private OutsourceIssueServiceImpl issueService;

    @Test
    void receiptInboundClearsLotForNonBatchMaterial() throws Exception
    {
        Map<Long, Material> materials = new HashMap<>();
        materials.put(NON_BATCH_MATERIAL, material(NON_BATCH_MATERIAL, "0"));
        materials.put(BATCH_MATERIAL, material(BATCH_MATERIAL, "1"));

        List<InboundLine> lines = buildReceiptLines(materials, " LOT-A ");

        assertEquals(2, lines.size());
        assertEquals("", lines.get(0).getLotNo(), "非批次物料入库批次必须清空");
        assertEquals("LOT-A", lines.get(1).getLotNo(), "批次管控物料保留批次并 trim");
    }

    @Test
    void receiptInboundClearsLotWhenMaterialMissing() throws Exception
    {
        Map<Long, Material> materials = new HashMap<>();
        materials.put(NON_BATCH_MATERIAL, material(NON_BATCH_MATERIAL, "0"));
        materials.put(BATCH_MATERIAL, material(BATCH_MATERIAL, "1"));

        List<InboundLine> lines = buildReceiptLines(materials, "LOT-A");
        assertEquals(2, lines.size());

        OsReceiptDetail unknown = receiptDetail(3, UNKNOWN_MATERIAL, "LOT-X");
        List<OsReceiptDetail> details = new ArrayList<>();
        details.add(unknown);
        InboundCommand command = invokeReceiptCommand(details, new HashMap<>());
        assertEquals(1, command.getLines().size());
        assertEquals("", command.getLines().get(0).getLotNo(), "物料主档查不到按不管控批次处理");
    }

    @Test
    void returnInboundLineFollowsSameLotRule() throws Exception
    {
        OutsideStockSegment segment = new OutsideStockSegment();
        segment.setQty(new BigDecimal("3"));
        segment.setUnitCost(BigDecimal.ONE);
        segment.setLotNo("LOT-R");

        OsMaterialReturnDetail detail = new OsMaterialReturnDetail();
        detail.setLineNo(1);
        detail.setMaterialId(NON_BATCH_MATERIAL);
        detail.setQty(new BigDecimal("3"));
        detail.setLotNo("LOT-R");
        detail.setZoneSiteId(ZONE_ID);
        detail.setLocationSiteId(LOCATION_ID);

        OsOrderMaterial orderMaterial = new OsOrderMaterial();
        orderMaterial.setUnitId(9L);
        orderMaterial.setUnitName("PCS");

        Method method = OutsourceReturnServiceImpl.class.getDeclaredMethod("buildReturnInboundLine", int.class,
                OsMaterialReturnDetail.class, OsOrderMaterial.class, OutsideStockSegment.class, Material.class);
        method.setAccessible(true);

        InboundLine nonBatch = (InboundLine) method.invoke(returnService, 1, detail, orderMaterial, segment,
                material(NON_BATCH_MATERIAL, "0"));
        assertEquals("", nonBatch.getLotNo());

        detail.setMaterialId(BATCH_MATERIAL);
        InboundLine batch = (InboundLine) method.invoke(returnService, 2, detail, orderMaterial, segment,
                material(BATCH_MATERIAL, "1"));
        assertEquals("LOT-R", batch.getLotNo());

        InboundLine missing = (InboundLine) method.invoke(returnService, 3, detail, orderMaterial, segment, null);
        assertEquals("", missing.getLotNo());
    }

    /**
     * 发料出库侧同口径：非批次物料即便发料单填了批次，锁余额与出库行都必须用空批次，
     * 否则清洗后的空批次结存会报 OS_ISSUE_STOCK_NOT_FOUND。
     */
    @Test
    void issueOutboundLocksAndIssuesWithClearedLot()
    {
        OsMaterialIssue issue = new OsMaterialIssue();
        issue.setId(7001L);
        issue.setIssueNo("OSI-202612-0001");
        issue.setIssueStatus("DRAFT");
        issue.setOrderId(6001L);
        issue.setOutWarehouseId(100L);
        when(issueMapper.selectByIdForUpdate(7001L)).thenReturn(issue);

        OsOrder order = new OsOrder();
        order.setId(6001L);
        order.setOrderNo("OO-202612-0001");
        order.setOrderStatus("APPROVED");
        when(orderMapper.selectByIdForUpdate(6001L)).thenReturn(order);

        OsOrderMaterial orderMaterial = new OsOrderMaterial();
        orderMaterial.setId(3001L);
        orderMaterial.setSupplyMode("COMPANY");
        orderMaterial.setPlanQty(new BigDecimal("10"));
        orderMaterial.setUnitName("PCS");
        when(orderMaterialMapper.selectList(any())).thenReturn(List.of(orderMaterial));

        Map<Long, Material> materials = new HashMap<>();
        materials.put(NON_BATCH_MATERIAL, material(NON_BATCH_MATERIAL, "0"));
        materials.put(BATCH_MATERIAL, material(BATCH_MATERIAL, "1"));
        when(materialInfoFiller.loadMaterials(any())).thenReturn(materials);

        List<OsMaterialIssueDetail> details = new ArrayList<>();
        details.add(issueDetail(1, NON_BATCH_MATERIAL, "LOT-A"));
        details.add(issueDetail(2, BATCH_MATERIAL, "LOT-A"));
        when(detailMapper.selectList(any())).thenReturn(details);

        List<String> lockedLots = new ArrayList<>();
        when(allocationService.lockBalance(anyLong(), anyLong(), anyLong(), anyLong(), anyString(), anyString()))
                .thenAnswer(invocation ->
                {
                    lockedLots.add(invocation.getArgument(4));
                    InventoryBalance balance = new InventoryBalance();
                    balance.setAvailableQty(new BigDecimal("10"));
                    balance.setUnitCost(BigDecimal.ONE);
                    return balance;
                });
        when(postingService.postOutbound(any())).thenAnswer(invocation ->
        {
            OutboundCommand command = invocation.getArgument(0);
            return command.getLines().size();
        });

        issueService.confirmIssue(7001L, "tester");

        assertEquals(List.of("", "LOT-A"), lockedLots, "锁余额批次必须按 is_batch 清洗");
        ArgumentCaptor<OutboundCommand> captor = ArgumentCaptor.forClass(OutboundCommand.class);
        verify(postingService).postOutbound(captor.capture());
        List<String> lineLots = new ArrayList<>();
        for (OutboundLine line : captor.getValue().getLines())
        {
            assertNotNull(line.getMaterialId());
            lineLots.add(line.getLotNo());
        }
        assertEquals(List.of("", "LOT-A"), lineLots, "出库行批次必须与结存口径一致");
    }

    private List<InboundLine> buildReceiptLines(Map<Long, Material> materials, String lotNo) throws Exception
    {
        List<OsReceiptDetail> details = new ArrayList<>();
        details.add(receiptDetail(1, NON_BATCH_MATERIAL, lotNo));
        details.add(receiptDetail(2, BATCH_MATERIAL, lotNo));
        return invokeReceiptCommand(details, materials).getLines();
    }

    private InboundCommand invokeReceiptCommand(List<OsReceiptDetail> details, Map<Long, Material> materials)
            throws Exception
    {
        Site location = new Site();
        location.setId(LOCATION_ID);
        location.setParentId(ZONE_ID);
        Site zone = new Site();
        zone.setId(ZONE_ID);
        zone.setPrimaryUsage("ZONE");
        when(siteMapper.selectById(anyLong())).thenAnswer(invocation ->
        {
            Long id = invocation.getArgument(0);
            return ZONE_ID.equals(id) ? zone : location;
        });

        OsReceipt receipt = new OsReceipt();
        receipt.setId(9101L);
        receipt.setReceiptNo("OSR-202612-0001");
        receipt.setReceiptDate(LocalDate.now());

        OsOrder order = new OsOrder();
        order.setId(6001L);
        order.setOrderNo("OO-202612-0001");
        order.setSupplierId(7001L);
        order.setInWarehouseId(100L);

        Method method = OutsourceReceiptServiceImpl.class.getDeclaredMethod("buildInboundCommand", OsReceipt.class,
                OsOrder.class, List.class, Map.class, Map.class, String.class);
        method.setAccessible(true);
        try
        {
            return (InboundCommand) method.invoke(receiptService, receipt, order, details,
                    new HashMap<Long, Site>(), materials, "tester");
        }
        catch (InvocationTargetException e)
        {
            throw (Exception) e.getCause();
        }
    }

    private static OsMaterialIssueDetail issueDetail(int lineNo, Long materialId, String lotNo)
    {
        OsMaterialIssueDetail detail = new OsMaterialIssueDetail();
        detail.setId(7000L + lineNo);
        detail.setLineNo(lineNo);
        detail.setOrderMaterialId(3001L);
        detail.setMaterialId(materialId);
        detail.setMaterialCode("M-" + materialId);
        detail.setQty(new BigDecimal("5"));
        detail.setZoneSiteId(ZONE_ID);
        detail.setLocationSiteId(LOCATION_ID);
        detail.setLotNo(lotNo);
        return detail;
    }

    private static OsReceiptDetail receiptDetail(int lineNo, Long materialId, String lotNo)
    {
        OsReceiptDetail detail = new OsReceiptDetail();
        detail.setId(8000L + lineNo);
        detail.setLineNo(lineNo);
        detail.setMaterialId(materialId);
        detail.setMaterialCode("M-" + materialId);
        detail.setUnitId(9L);
        detail.setUnitName("PCS");
        detail.setQty(new BigDecimal("5"));
        detail.setLocationSiteId(LOCATION_ID);
        detail.setLotNo(lotNo);
        return detail;
    }

    private static Material material(Long id, String isBatch)
    {
        Material material = new Material();
        material.setId(id);
        material.setMaterialCode("M-" + id);
        material.setIsBatch(isBatch);
        return material;
    }
}
