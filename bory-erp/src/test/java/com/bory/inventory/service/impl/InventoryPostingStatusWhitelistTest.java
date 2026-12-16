package com.bory.inventory.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.event.BusinessDocumentPostedEvent;
import com.bory.common.exception.ServiceException;
import com.bory.inventory.domain.InventoryBalance;
import com.bory.inventory.domain.InventoryTransaction;
import com.bory.inventory.domain.dto.OutboundCommand;
import com.bory.inventory.domain.dto.OutboundLine;
import com.bory.inventory.domain.dto.TransferCommand;
import com.bory.inventory.domain.dto.TransferLine;
import com.bory.inventory.integration.InventoryFreezeGuard;
import com.bory.inventory.mapper.InventoryBalanceMapper;
import com.bory.inventory.mapper.InventoryLotMapper;
import com.bory.inventory.mapper.InventoryReservationMapper;
import com.bory.inventory.mapper.InventoryTransactionMapper;
import com.bory.gad.site.domain.Site;
import com.bory.gad.site.mapper.SiteMapper;
import com.bory.system.service.IBusinessCodeService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

/**
 * 库存状态白名单（8.4-01）：出库/调拨仅允许 AVAILABLE 状态记账，
 * HOLD/REJECTED/SCRAP 在余额加锁前即被拒绝；冻结守卫对全部放行路径无条件调用。
 */
@ExtendWith(MockitoExtension.class)
class InventoryPostingStatusWhitelistTest
{
    private static final Long FROM_WAREHOUSE_ID = 100L;
    private static final Long FROM_ZONE_ID = 110L;
    private static final Long FROM_LOCATION_ID = 111L;
    private static final Long TO_WAREHOUSE_ID = 200L;
    private static final Long TO_ZONE_ID = 210L;
    private static final Long TO_LOCATION_ID = 211L;
    private static final Long MATERIAL_ID = 5001L;
    private static final String MATERIAL_CODE = "MAT-OUT-1";

    @BeforeAll
    static void initTableInfo()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, InventoryTransaction.class);
    }

    @Mock
    private InventoryLotMapper lotMapper;
    @Mock
    private InventoryBalanceMapper balanceMapper;
    @Mock
    private InventoryTransactionMapper transactionMapper;
    @Mock
    private InventoryReservationMapper reservationMapper;
    @Mock
    private SiteMapper siteMapper;
    @Mock
    private IBusinessCodeService businessCodeService;
    @Mock
    private ApplicationEventPublisher eventPublisher;
    @Mock
    private InventoryFreezeGuard freezeGuard;

    @InjectMocks
    private InventoryPostingServiceImpl postingService;

    private final Map<Long, Site> sites = new HashMap<>();

    @BeforeEach
    void setUp()
    {
        sites.put(FROM_WAREHOUSE_ID, site(FROM_WAREHOUSE_ID, "/100/", "高晟仓库"));
        sites.put(FROM_ZONE_ID, site(FROM_ZONE_ID, "/100/110/", "材料仓"));
        sites.put(FROM_LOCATION_ID, site(FROM_LOCATION_ID, "/100/110/111/", "C1-4D-OPEN"));
        sites.put(TO_WAREHOUSE_ID, site(TO_WAREHOUSE_ID, "/200/", "成品仓"));
        sites.put(TO_ZONE_ID, site(TO_ZONE_ID, "/200/210/", "成品区"));
        sites.put(TO_LOCATION_ID, site(TO_LOCATION_ID, "/200/210/211/", "F1-01"));
        when(siteMapper.selectById(any())).thenAnswer(invocation -> sites.get(invocation.getArgument(0)));
    }

    @Test
    void outboundRejectsHoldStatusBeforeBalanceLock()
    {
        OutboundLine line = outboundLine("5");
        line.setStockStatus("HOLD");

        ServiceException ex = assertThrows(ServiceException.class,
                () -> postingService.postOutbound(outbound(line)));

        assertTrue(ex.getMessage().contains("库存状态[HOLD]不允许出库"));
        verify(balanceMapper, never()).selectForUpdate(anyLong(), anyLong(), anyLong(), anyLong(), any(), any());
        verify(balanceMapper, never()).updateById(any(InventoryBalance.class));
        verify(transactionMapper, never()).insert(any(InventoryTransaction.class));
        verifyNoInteractions(freezeGuard);
        verifyNoInteractions(eventPublisher);
    }

    @Test
    void outboundRejectsRejectedAndScrapStatus()
    {
        for (String status : List.of("REJECTED", "SCRAP", "IQC_PENDING"))
        {
            OutboundLine line = outboundLine("5");
            line.setStockStatus(status);

            ServiceException ex = assertThrows(ServiceException.class,
                    () -> postingService.postOutbound(outbound(line)));
            assertTrue(ex.getMessage().contains("库存状态[" + status + "]不允许出库"));
        }
        verify(balanceMapper, never()).selectForUpdate(anyLong(), anyLong(), anyLong(), anyLong(), any(), any());
        verifyNoInteractions(freezeGuard);
    }

    @Test
    void outboundBlankStatusDefaultsToAvailableAndInvokesFreezeGuard()
    {
        OutboundLine line = outboundLine("5");
        line.setStockStatus(null);
        when(balanceMapper.selectForUpdate(anyLong(), anyLong(), anyLong(), anyLong(), any(), any()))
                .thenReturn(balance("10", "0", "0", "2.5", FROM_WAREHOUSE_ID, FROM_ZONE_ID, FROM_LOCATION_ID));

        assertEquals(1, postingService.postOutbound(outbound(line)));

        verify(balanceMapper).selectForUpdate(eq(MATERIAL_ID), eq(FROM_WAREHOUSE_ID), eq(FROM_ZONE_ID),
                eq(FROM_LOCATION_ID), eq(""), eq("AVAILABLE"));
        verify(freezeGuard).assertNotHeld(MATERIAL_ID, MATERIAL_CODE, "", FROM_WAREHOUSE_ID, FROM_LOCATION_ID);
    }

    @Test
    void outboundAllowsHoldOnlyWhenCommandWhitelistsIt()
    {
        OutboundLine line = outboundLine("4");
        line.setStockStatus("HOLD");
        OutboundCommand command = outbound(line);
        command.setAllowedStockStatuses(Set.of("AVAILABLE", "HOLD"));
        when(balanceMapper.selectForUpdate(anyLong(), anyLong(), anyLong(), anyLong(), any(), any()))
                .thenReturn(balance("9", "0", "0", "1.5", FROM_WAREHOUSE_ID, FROM_ZONE_ID, FROM_LOCATION_ID));

        assertEquals(1, postingService.postOutbound(command));

        verify(balanceMapper).selectForUpdate(eq(MATERIAL_ID), eq(FROM_WAREHOUSE_ID), eq(FROM_ZONE_ID),
                eq(FROM_LOCATION_ID), eq(""), eq("HOLD"));
        verify(freezeGuard).assertNotHeld(MATERIAL_ID, MATERIAL_CODE, "", FROM_WAREHOUSE_ID, FROM_LOCATION_ID);
    }

    @Test
    void outboundWhitelistDoesNotLeakToOtherStatuses()
    {
        OutboundLine line = outboundLine("4");
        line.setStockStatus("REJECTED");
        OutboundCommand command = outbound(line);
        command.setAllowedStockStatuses(Set.of("AVAILABLE", "HOLD"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> postingService.postOutbound(command));

        assertTrue(ex.getMessage().contains("库存状态[REJECTED]不允许出库"));
        verify(balanceMapper, never()).selectForUpdate(anyLong(), anyLong(), anyLong(), anyLong(), any(), any());
        verifyNoInteractions(freezeGuard);
    }

    @Test
    void transferRejectsNonAvailableStatusBeforeBalanceLock()
    {
        TransferLine line = transferLine("5");
        line.setStockStatus("REJECTED");

        ServiceException ex = assertThrows(ServiceException.class,
                () -> postingService.postTransfer(transfer(line)));

        assertTrue(ex.getMessage().contains("库存状态[REJECTED]不允许调拨"));
        verify(balanceMapper, never()).selectForUpdate(anyLong(), anyLong(), anyLong(), anyLong(), any(), any());
        verifyNoInteractions(freezeGuard);
    }

    @Test
    void transferAvailableMovesStockBetweenLocationsAndInvokesFreezeGuard()
    {
        InventoryBalance fromBalance = balance("10", "0", "0", "2.5",
                FROM_WAREHOUSE_ID, FROM_ZONE_ID, FROM_LOCATION_ID);
        InventoryBalance toBalance = balance("0", "0", "0", "0",
                TO_WAREHOUSE_ID, TO_ZONE_ID, TO_LOCATION_ID);
        when(balanceMapper.selectForUpdate(eq(MATERIAL_ID), eq(FROM_WAREHOUSE_ID), eq(FROM_ZONE_ID),
                eq(FROM_LOCATION_ID), eq(""), eq("AVAILABLE"))).thenReturn(fromBalance);
        when(balanceMapper.selectForUpdate(eq(MATERIAL_ID), eq(TO_WAREHOUSE_ID), eq(TO_ZONE_ID),
                eq(TO_LOCATION_ID), eq(""), eq("AVAILABLE"))).thenReturn(toBalance);

        assertEquals(2, postingService.postTransfer(transfer(transferLine("4"))));

        assertEquals(0, fromBalance.getOnHandQty().compareTo(new BigDecimal("6")));
        assertEquals(0, toBalance.getOnHandQty().compareTo(new BigDecimal("4")));
        verify(freezeGuard, times(1)).assertNotHeld(MATERIAL_ID, MATERIAL_CODE, "",
                FROM_WAREHOUSE_ID, FROM_LOCATION_ID);
        verify(transactionMapper, times(2)).insert(any(InventoryTransaction.class));
        verify(eventPublisher, times(1)).publishEvent(any(BusinessDocumentPostedEvent.class));
    }

    private static OutboundCommand outbound(OutboundLine line)
    {
        OutboundCommand command = new OutboundCommand();
        command.setDocType("STOCK_ISSUE");
        command.setDocId(9001L);
        command.setDocNo("SI-2026-001");
        command.setBizType("ISSUE");
        command.setWarehouseSiteId(FROM_WAREHOUSE_ID);
        command.setBizDate(LocalDate.of(2026, 12, 12));
        command.setOperator("tester");
        command.setLines(new ArrayList<>(List.of(line)));
        return command;
    }

    private static OutboundLine outboundLine(String qty)
    {
        OutboundLine line = new OutboundLine();
        line.setLineNo(10);
        line.setDocLineId(9100L);
        line.setMaterialId(MATERIAL_ID);
        line.setMaterialCode(MATERIAL_CODE);
        line.setMaterialName("出库测试物料");
        line.setBaseUom("件");
        line.setQty(new BigDecimal(qty));
        line.setZoneSiteId(FROM_ZONE_ID);
        line.setLocationSiteId(FROM_LOCATION_ID);
        line.setLotNo("");
        line.setStockStatus("AVAILABLE");
        return line;
    }

    private static TransferCommand transfer(TransferLine line)
    {
        TransferCommand command = new TransferCommand();
        command.setDocId(9100L);
        command.setDocNo("TR-2026-001");
        command.setBizType("TRANSFER");
        command.setFromWarehouseSiteId(FROM_WAREHOUSE_ID);
        command.setToWarehouseSiteId(TO_WAREHOUSE_ID);
        command.setBizDate(LocalDate.of(2026, 12, 12));
        command.setOperator("tester");
        command.setLines(new ArrayList<>(List.of(line)));
        return command;
    }

    private static TransferLine transferLine(String qty)
    {
        TransferLine line = new TransferLine();
        line.setLineNo(10);
        line.setDocLineId(9200L);
        line.setMaterialId(MATERIAL_ID);
        line.setMaterialCode(MATERIAL_CODE);
        line.setMaterialName("出库测试物料");
        line.setBaseUom("件");
        line.setQty(new BigDecimal(qty));
        line.setFromZoneSiteId(FROM_ZONE_ID);
        line.setFromLocationSiteId(FROM_LOCATION_ID);
        line.setToZoneSiteId(TO_ZONE_ID);
        line.setToLocationSiteId(TO_LOCATION_ID);
        line.setLotNo("");
        line.setStockStatus("AVAILABLE");
        return line;
    }

    private static InventoryBalance balance(String onHand, String reserved, String frozen, String unitCost,
            Long warehouseId, Long zoneId, Long locationId)
    {
        InventoryBalance balance = new InventoryBalance();
        balance.setId(warehouseId.equals(FROM_WAREHOUSE_ID) ? 8801L : 8802L);
        balance.setMaterialId(MATERIAL_ID);
        balance.setMaterialCode(MATERIAL_CODE);
        balance.setMaterialName("出库测试物料");
        balance.setBaseUom("件");
        balance.setWarehouseSiteId(warehouseId);
        balance.setZoneSiteId(zoneId);
        balance.setLocationSiteId(locationId);
        balance.setLotNo("");
        balance.setStockStatus("AVAILABLE");
        balance.setOnHandQty(new BigDecimal(onHand));
        balance.setReservedQty(new BigDecimal(reserved));
        balance.setFrozenQty(new BigDecimal(frozen));
        balance.setAvailableQty(new BigDecimal(onHand).subtract(new BigDecimal(reserved)).subtract(new BigDecimal(frozen)));
        balance.setUnitCost(new BigDecimal(unitCost));
        return balance;
    }

    private static Site site(Long id, String nodePath, String name)
    {
        Site site = new Site();
        site.setId(id);
        site.setSiteName(name);
        site.setNodePath(nodePath);
        site.setStatus("ENABLED");
        return site;
    }
}
