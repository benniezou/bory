package com.bory.outsource.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import com.bory.inventory.domain.InventoryBalance;
import com.bory.inventory.domain.dto.OutboundCommand;
import com.bory.inventory.service.IInventoryAllocationService;
import com.bory.inventory.service.IInventoryPostingService;
import com.bory.material.service.MaterialInfoFiller;
import com.bory.outsource.domain.OsMaterialIssue;
import com.bory.outsource.domain.OsMaterialIssueDetail;
import com.bory.outsource.domain.OsOrder;
import com.bory.outsource.domain.OsOrderMaterial;
import com.bory.outsource.mapper.OsMaterialIssueDetailMapper;
import com.bory.outsource.mapper.OsMaterialIssueMapper;
import com.bory.outsource.mapper.OsOrderMapper;
import com.bory.outsource.mapper.OsOrderMaterialMapper;
import com.bory.outsource.service.IOutsourceOrderService;
import com.bory.outsource.service.OutsideStockDomainService;
import com.bory.gad.site.mapper.SiteMapper;
import com.bory.system.service.IBusinessCodeService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * 委外发料确认幂等窗口：已确认单据拒绝二次确认；出库流水 0 写入（重放）
 * 与部分写入（1/2 行）都会在下游外协台账/用料回填/状态迁移之前被拒。
 */
@ExtendWith(MockitoExtension.class)
class OutsourceIssueConfirmIdempotencyTest
{
    private static final Long ISSUE_ID = 7001L;
    private static final String ISSUE_NO = "OI-202612-0007";
    private static final Long ORDER_ID = 6001L;
    private static final Long MATERIAL_ID = 5001L;
    private static final Long ORDER_MATERIAL_ID = 8001L;
    private static final Long WAREHOUSE_ID = 100L;
    private static final Long ZONE_ID = 110L;
    private static final Long LOCATION_ID = 111L;

    @BeforeAll
    static void initTableInfo()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, OsMaterialIssue.class);
        TableInfoHelper.initTableInfo(assistant, OsMaterialIssueDetail.class);
        TableInfoHelper.initTableInfo(assistant, OsOrder.class);
        TableInfoHelper.initTableInfo(assistant, OsOrderMaterial.class);
    }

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
    private MaterialInfoFiller materialInfoFiller;
    @Mock
    private IInventoryPostingService postingService;
    @Mock
    private OutsideStockDomainService outsideStockDomainService;
    @Mock
    private IOutsourceOrderService orderService;
    @Mock
    private IBusinessCodeService businessCodeService;
    @Mock
    private SiteMapper siteMapper;

    @InjectMocks
    private OutsourceIssueServiceImpl issueService;

    @Test
    void confirmedIssueRejectsSecondConfirmBeforeAnyDownstreamCall()
    {
        when(issueMapper.selectByIdForUpdate(ISSUE_ID)).thenReturn(issue("CONFIRMED"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> issueService.confirmIssue(ISSUE_ID, "tester"));

        assertTrue(ex.getMessage().contains("OS_ISSUE_CONFIRMED_LOCK"));
        verify(issueMapper, never()).selectById(any());
        verifyNoInteractions(detailMapper, orderMapper, orderMaterialMapper, allocationService,
                materialInfoFiller, postingService, outsideStockDomainService, orderService, businessCodeService,
                siteMapper);
        verify(issueMapper, never()).updateById(any(OsMaterialIssue.class));
    }

    @Test
    void nonDraftIssueRejectsConfirmedFlow()
    {
        when(issueMapper.selectByIdForUpdate(ISSUE_ID)).thenReturn(issue("CANCELLED"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> issueService.confirmIssue(ISSUE_ID, "tester"));

        assertTrue(ex.getMessage().contains("OS_ISSUE_STATUS_INVALID"));
        verifyNoInteractions(detailMapper, orderMapper, orderMaterialMapper, allocationService,
                materialInfoFiller, postingService, outsideStockDomainService, orderService);
        verify(issueMapper, never()).updateById(any(OsMaterialIssue.class));
    }

    @Test
    void outboundReplayWithZeroWrittenRowsIsRejectedBeforeDownstreamWrites()
    {
        stubDraftFlow(Collections.singletonList(detail(9001L, 10, "5")));
        when(postingService.postOutbound(any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> issueService.confirmIssue(ISSUE_ID, "tester"));

        assertTrue(ex.getMessage().contains("OS_ISSUE_POSTING_REPLAY"));
        verify(outsideStockDomainService, never()).receiveIn(any());
        verify(detailMapper, never()).updateById(any(OsMaterialIssueDetail.class));
        verify(orderMaterialMapper, never()).updateById(any(OsOrderMaterial.class));
        verify(orderMapper, never()).updateById(any(OsOrder.class));
        verify(orderService, never()).refreshOrderStatus(anyLong(), anyString());
        verify(issueMapper, never()).updateById(any(OsMaterialIssue.class));
    }

    @Test
    void partialOutboundWritesAreRejectedBeforeDownstreamWrites()
    {
        stubDraftFlow(Arrays.asList(detail(9001L, 10, "2"), detail(9002L, 20, "3")));
        when(postingService.postOutbound(any())).thenReturn(1);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> issueService.confirmIssue(ISSUE_ID, "tester"));

        assertTrue(ex.getMessage().contains("OS_ISSUE_POSTING_PARTIAL"));
        assertTrue(ex.getMessage().contains("1/2"));
        verify(outsideStockDomainService, never()).receiveIn(any());
        verify(detailMapper, never()).updateById(any(OsMaterialIssueDetail.class));
        verify(orderMaterialMapper, never()).updateById(any(OsOrderMaterial.class));
        verify(issueMapper, never()).updateById(any(OsMaterialIssue.class));
    }

    @Test
    void sameBalanceLinesAreAggregatedBeforePosting()
    {
        // 两行分别 3、3 单看都不超可用 5，合计 6 超发：聚合预检必须在过账前拒绝
        stubDraftFlow(Arrays.asList(detail(9001L, 10, "3"), detail(9002L, 20, "3")));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> issueService.confirmIssue(ISSUE_ID, "tester"));

        assertTrue(ex.getMessage().contains("OS_ISSUE_STOCK_SHORT"));
        assertTrue(ex.getMessage().contains("10、20"));
        assertTrue(ex.getMessage().contains("小于本次发料合计 6"));
        verify(allocationService, times(1)).lockBalance(anyLong(), anyLong(), anyLong(), anyLong(), anyString(),
                anyString());
        verifyNoInteractions(postingService, outsideStockDomainService);
        verify(detailMapper, never()).updateById(any(OsMaterialIssueDetail.class));
        verify(orderMaterialMapper, never()).updateById(any(OsOrderMaterial.class));
        verify(issueMapper, never()).updateById(any(OsMaterialIssue.class));
    }

    @Test
    void successfulConfirmWritesOnceAndSecondConfirmIsBlockedByStatus()
    {
        stubMaterialMasters();
        when(issueMapper.selectByIdForUpdate(ISSUE_ID)).thenReturn(issue("DRAFT"), issue("CONFIRMED"));
        when(detailMapper.selectList(any())).thenReturn(Collections.singletonList(detail(9001L, 10, "5")));
        when(orderMapper.selectByIdForUpdate(ORDER_ID)).thenReturn(order());
        when(orderMaterialMapper.selectList(any())).thenReturn(Collections.singletonList(material()));
        when(allocationService.lockBalance(anyLong(), anyLong(), anyLong(), anyLong(), anyString(), anyString()))
                .thenReturn(stock("5", "2.0"));
        when(postingService.postOutbound(any())).thenReturn(1);
        when(outsideStockDomainService.receiveIn(any())).thenReturn(70001L);

        issueService.confirmIssue(ISSUE_ID, "tester");

        ArgumentCaptor<OutboundCommand> outboundCaptor = ArgumentCaptor.forClass(OutboundCommand.class);
        verify(postingService, times(1)).postOutbound(outboundCaptor.capture());
        OutboundCommand outbound = outboundCaptor.getValue();
        assertEquals("OUTSOURCE_ISSUE", outbound.getDocType());
        assertEquals(ISSUE_NO, outbound.getDocNo());
        assertEquals(WAREHOUSE_ID, outbound.getWarehouseSiteId());
        assertEquals(1, outbound.getLines().size());
        assertEquals(Integer.valueOf(10), outbound.getLines().get(0).getLineNo());
        assertEquals("ISSUE", outbound.getBizType());

        ArgumentCaptor<OsMaterialIssueDetail> detailUpdate = ArgumentCaptor.forClass(OsMaterialIssueDetail.class);
        verify(detailMapper, times(1)).updateById(detailUpdate.capture());
        assertEquals(Long.valueOf(70001L), detailUpdate.getValue().getOutsideTxnId());
        assertEquals(0, detailUpdate.getValue().getUnitCost().compareTo(new BigDecimal("2")));

        ArgumentCaptor<OsOrderMaterial> materialUpdate = ArgumentCaptor.forClass(OsOrderMaterial.class);
        verify(orderMaterialMapper, times(1)).updateById(materialUpdate.capture());
        assertEquals(0, materialUpdate.getValue().getIssuedQty().compareTo(new BigDecimal("5")));
        assertEquals(0, materialUpdate.getValue().getUnitCost().compareTo(new BigDecimal("2")));

        ArgumentCaptor<OsOrder> orderUpdate = ArgumentCaptor.forClass(OsOrder.class);
        verify(orderMapper, times(1)).updateById(orderUpdate.capture());
        assertEquals("IN_PROGRESS", orderUpdate.getValue().getOrderStatus());

        verify(orderService, times(1)).refreshOrderStatus(ORDER_ID, "tester");

        ArgumentCaptor<OsMaterialIssue> issueUpdate = ArgumentCaptor.forClass(OsMaterialIssue.class);
        verify(issueMapper, times(1)).updateById(issueUpdate.capture());
        assertEquals("CONFIRMED", issueUpdate.getValue().getIssueStatus());
        assertEquals("tester", issueUpdate.getValue().getConfirmedBy());
        verify(orderMapper).selectByIdForUpdate(ORDER_ID);
        verify(orderMapper, never()).selectById(any());
        verify(issueMapper).selectByIdForUpdate(ISSUE_ID);
        verify(issueMapper, never()).selectById(any());

        ServiceException ex = assertThrows(ServiceException.class,
                () -> issueService.confirmIssue(ISSUE_ID, "tester"));

        assertTrue(ex.getMessage().contains("OS_ISSUE_CONFIRMED_LOCK"));
        verify(postingService, times(1)).postOutbound(any());
        verify(outsideStockDomainService, times(1)).receiveIn(any());
        verify(issueMapper, times(1)).updateById(any(OsMaterialIssue.class));
    }

    private void stubDraftFlow(List<OsMaterialIssueDetail> details)
    {
        stubMaterialMasters();
        when(issueMapper.selectByIdForUpdate(ISSUE_ID)).thenReturn(issue("DRAFT"));
        when(detailMapper.selectList(any())).thenReturn(details);
        when(orderMapper.selectByIdForUpdate(ORDER_ID)).thenReturn(order());
        when(orderMaterialMapper.selectList(any())).thenReturn(Collections.singletonList(material()));
        when(allocationService.lockBalance(anyLong(), anyLong(), anyLong(), anyLong(), anyString(), anyString()))
                .thenReturn(stock("5", "2.0"));
    }

    /** 0323 批次口径：主档缺失按不管控批次处理，出库批次与结存同为空串 */
    private void stubMaterialMasters()
    {
        when(materialInfoFiller.loadMaterials(any())).thenReturn(Collections.emptyMap());
    }

    private static OsMaterialIssue issue(String status)
    {
        OsMaterialIssue issue = new OsMaterialIssue();
        issue.setId(ISSUE_ID);
        issue.setIssueNo(ISSUE_NO);
        issue.setOrderId(ORDER_ID);
        issue.setSupplierId(4001L);
        issue.setOutWarehouseId(WAREHOUSE_ID);
        issue.setIssueDate(LocalDate.of(2026, 12, 11));
        issue.setIssueStatus(status);
        return issue;
    }

    private static OsOrder order()
    {
        OsOrder order = new OsOrder();
        order.setId(ORDER_ID);
        order.setOrderNo("OS-202612-0007");
        order.setOrderStatus("APPROVED");
        return order;
    }

    private static OsOrderMaterial material()
    {
        OsOrderMaterial material = new OsOrderMaterial();
        material.setId(ORDER_MATERIAL_ID);
        material.setOrderId(ORDER_ID);
        material.setLineNo(10);
        material.setSupplyMode("COMPANY");
        material.setMaterialId(MATERIAL_ID);
        material.setMaterialCode("MAT-OS-1");
        material.setMaterialName("委外原材料");
        material.setUnitId(1L);
        material.setUnitName("件");
        material.setPlanQty(new BigDecimal("10"));
        material.setIssuedQty(new BigDecimal("0"));
        material.setReturnedQty(new BigDecimal("0"));
        material.setUnitCost(new BigDecimal("1.5"));
        return material;
    }

    private static OsMaterialIssueDetail detail(Long id, int lineNo, String qty)
    {
        OsMaterialIssueDetail detail = new OsMaterialIssueDetail();
        detail.setId(id);
        detail.setIssueId(ISSUE_ID);
        detail.setLineNo(lineNo);
        detail.setOrderMaterialId(ORDER_MATERIAL_ID);
        detail.setMaterialId(MATERIAL_ID);
        detail.setMaterialCode("MAT-OS-1");
        detail.setMaterialName("委外原材料");
        detail.setWarehouseSiteId(WAREHOUSE_ID);
        detail.setWarehouseName("高晟仓库");
        detail.setZoneSiteId(ZONE_ID);
        detail.setLocationSiteId(LOCATION_ID);
        detail.setLocationName("C1-4D-OPEN");
        detail.setLotNo("");
        detail.setQty(new BigDecimal(qty));
        detail.setUnitCost(new BigDecimal("0"));
        return detail;
    }

    private static InventoryBalance stock(String available, String unitCost)
    {
        InventoryBalance balance = new InventoryBalance();
        balance.setId(8801L);
        balance.setMaterialId(MATERIAL_ID);
        balance.setMaterialCode("MAT-OS-1");
        balance.setMaterialName("委外原材料");
        balance.setBaseUom("件");
        balance.setWarehouseSiteId(WAREHOUSE_ID);
        balance.setWarehouseName("高晟仓库");
        balance.setZoneSiteId(ZONE_ID);
        balance.setLocationSiteId(LOCATION_ID);
        balance.setLocationName("C1-4D-OPEN");
        balance.setLotNo("");
        balance.setStockStatus("AVAILABLE");
        balance.setOnHandQty(new BigDecimal(available));
        balance.setAvailableQty(new BigDecimal(available));
        balance.setReservedQty(new BigDecimal("0"));
        balance.setFrozenQty(new BigDecimal("0"));
        balance.setUnitCost(new BigDecimal(unitCost));
        return balance;
    }
}
