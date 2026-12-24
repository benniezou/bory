package com.bory.inventory.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.event.BusinessDocumentPostedEvent;
import com.bory.common.exception.ServiceException;
import com.bory.inventory.domain.InventoryBalance;
import com.bory.inventory.integration.InventoryFreezeGuard;
import com.bory.inventory.domain.InventoryTransaction;
import com.bory.inventory.domain.dto.OutboundCommand;
import com.bory.inventory.domain.dto.OutboundLine;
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
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

/**
 * 库存出库幂等窗口：同一单据号重放时按流水幂等键跳过，行锁后按
 * (在库-预占-冻结) 复核可用量，跨行超卖在第二行扣减前被拦下。
 */
@ExtendWith(MockitoExtension.class)
class InventoryPostingOutboundIdempotencyTest
{
    private static final Long WAREHOUSE_ID = 100L;
    private static final Long ZONE_ID = 110L;
    private static final Long LOCATION_ID = 111L;
    private static final Long MATERIAL_ID = 5001L;
    private static final String DOC_NO = "SI-2026-001";
    private static final String EXPECTED_KEY = "STOCK_ISSUE:" + DOC_NO + ":10:OUT";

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
        sites.put(WAREHOUSE_ID, site(WAREHOUSE_ID, "/100/", "高晟仓库"));
        sites.put(ZONE_ID, site(ZONE_ID, "/100/110/", "材料仓"));
        sites.put(LOCATION_ID, site(LOCATION_ID, "/100/110/111/", "C1-4D-OPEN"));
        when(siteMapper.selectById(any())).thenAnswer(invocation -> sites.get(invocation.getArgument(0)));
    }

    @Test
    void duplicateIdempotentKeySkipsLineWithoutTouchingBalance()
    {
        when(transactionMapper.selectCount(any())).thenReturn(1L);

        int written = postingService.postOutbound(command(line(10, "5")));

        assertEquals(0, written);
        verify(transactionMapper).selectCount(any());
        verify(balanceMapper, never()).selectForUpdate(anyLong(), anyLong(), anyLong(), anyLong(), any(), any());
        verify(balanceMapper, never()).updateById(any(InventoryBalance.class));
        verify(transactionMapper, never()).insert(any(InventoryTransaction.class));
    }

    @Test
    @SuppressWarnings("unchecked")
    void idempotentKeyIsBuiltFromDocTypeDocNoLineNoDirection()
    {
        when(transactionMapper.selectCount(any())).thenReturn(1L);

        postingService.postOutbound(command(line(10, "5")));

        ArgumentCaptor<Wrapper<InventoryTransaction>> captor = ArgumentCaptor.forClass(Wrapper.class);
        verify(transactionMapper).selectCount(captor.capture());
        LambdaQueryWrapper<InventoryTransaction> wrapper = (LambdaQueryWrapper<InventoryTransaction>) captor.getValue();
        assertTrue(wrapper.getSqlSegment().contains("idempotent_key"));
        assertTrue(wrapper.getParamNameValuePairs().containsValue(EXPECTED_KEY));
    }

    @Test
    void replayAfterSuccessfulPostIsSkippedAndWritesNothing()
    {
        when(transactionMapper.selectCount(any())).thenReturn(0L, 1L);
        InventoryBalance balance = balance("10", "0", "0", "2.5");
        when(balanceMapper.selectForUpdate(anyLong(), anyLong(), anyLong(), anyLong(), any(), any()))
                .thenReturn(balance);

        assertEquals(1, postingService.postOutbound(command(line(10, "5"))));
        assertEquals(0, postingService.postOutbound(command(line(10, "5"))));

        verify(balanceMapper, times(1)).updateById(balance);
        ArgumentCaptor<InventoryTransaction> txCaptor = ArgumentCaptor.forClass(InventoryTransaction.class);
        verify(transactionMapper, times(1)).insert(txCaptor.capture());
        InventoryTransaction tx = txCaptor.getValue();
        assertEquals(EXPECTED_KEY, tx.getIdempotentKey());
        assertEquals("OUT", tx.getDirection());
        assertEquals(0, tx.getBeforeQty().compareTo(new BigDecimal("10")));
        assertEquals(0, tx.getChangeQty().compareTo(new BigDecimal("5")));
        assertEquals(0, tx.getAfterQty().compareTo(new BigDecimal("5")));
        assertEquals(0, tx.getChangeAmount().compareTo(new BigDecimal("12.50")));
    }

    @Test
    void secondLineOversellIsRejectedAfterFirstLineDeduction()
    {
        InventoryBalance locked = balance("5", "0", "0", "1.0");
        when(balanceMapper.selectForUpdate(anyLong(), anyLong(), anyLong(), anyLong(), any(), any()))
                .thenReturn(locked);

        OutboundCommand command = command(line(10, "5"), line(20, "5"));
        ServiceException ex = assertThrows(ServiceException.class, () -> postingService.postOutbound(command));

        assertTrue(ex.getMessage().contains("出库可用量不足：第 20 行"));
        verify(balanceMapper, times(1)).updateById(locked);
        verify(transactionMapper, times(1)).insert(any(InventoryTransaction.class));
    }

    @Test
    void availableShortfallAfterLockIsRejectedBeforeAnyWrite()
    {
        InventoryBalance locked = balance("10", "4", "2", "1.0");
        when(balanceMapper.selectForUpdate(anyLong(), anyLong(), anyLong(), anyLong(), any(), any()))
                .thenReturn(locked);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> postingService.postOutbound(command(line(10, "5"))));

        assertTrue(ex.getMessage().contains("可用 4，本次出库 5"));
        verify(balanceMapper, never()).updateById(any(InventoryBalance.class));
        verify(transactionMapper, never()).insert(any(InventoryTransaction.class));
    }

    @Test
    void deductionRefreshesAvailableFromOnHandMinusReservedMinusFrozen()
    {
        InventoryBalance locked = balance("10", "4", "1", "3.0");
        when(balanceMapper.selectForUpdate(anyLong(), anyLong(), anyLong(), anyLong(), any(), any()))
                .thenReturn(locked);

        int written = postingService.postOutbound(command(line(10, "4")));

        assertEquals(1, written);
        assertEquals(0, locked.getOnHandQty().compareTo(new BigDecimal("6")));
        assertEquals(0, locked.getAvailableQty().compareTo(new BigDecimal("1")));
        verify(balanceMapper, times(1)).updateById(locked);
    }

    @Test
    void balanceIsLockedBySelectForUpdateAndNeverReadByPlainSelect()
    {
        InventoryBalance locked = balance("10", "0", "0", "1.0");
        when(balanceMapper.selectForUpdate(eq(MATERIAL_ID), eq(WAREHOUSE_ID), eq(ZONE_ID), eq(LOCATION_ID),
                eq(""), eq("AVAILABLE"))).thenReturn(locked);

        assertEquals(1, postingService.postOutbound(command(line(10, "2"))));

        verify(balanceMapper).selectForUpdate(MATERIAL_ID, WAREHOUSE_ID, ZONE_ID, LOCATION_ID, "", "AVAILABLE");
        verify(balanceMapper, never()).selectById(any());
    }

    @Test
    void successfulPostPublishesOnePostedEventWithOutAmountAndQty()
    {
        when(transactionMapper.selectCount(any())).thenReturn(0L);
        when(balanceMapper.selectForUpdate(anyLong(), anyLong(), anyLong(), anyLong(), any(), any()))
                .thenReturn(balance("10", "0", "0", "2.5"));

        assertEquals(1, postingService.postOutbound(command(line(10, "5"))));

        ArgumentCaptor<BusinessDocumentPostedEvent> eventCaptor =
                ArgumentCaptor.forClass(BusinessDocumentPostedEvent.class);
        verify(eventPublisher, times(1)).publishEvent(eventCaptor.capture());
        BusinessDocumentPostedEvent event = eventCaptor.getValue();
        assertEquals("ERP", event.getSourceSystem());
        assertEquals("STOCK_ISSUE", event.getSourceType());
        assertEquals(9001L, event.getSourceId());
        assertEquals(DOC_NO, event.getSourceNo());
        assertEquals(LocalDate.of(2026, 12, 11), event.getBizDate());
        assertEquals("tester", event.getOperator());
        assertNull(event.getSummary());
        // 与流水 change_amount 同式：5 × 2.5 = 12.50（scale 2）
        assertEquals(new BigDecimal("12.50"), event.getVariables().get("outAmount"));
        assertEquals(new BigDecimal("0.00"), event.getVariables().get("inAmount"));
        assertEquals(new BigDecimal("-12.50"), event.getVariables().get("amount"));
        assertEquals(new BigDecimal("5.000000"), event.getVariables().get("qty"));
    }

    @Test
    void replayWithoutWrittenLinesPublishesNoEvent()
    {
        when(transactionMapper.selectCount(any())).thenReturn(1L);

        assertEquals(0, postingService.postOutbound(command(line(10, "5"))));

        verify(eventPublisher, never()).publishEvent(any(BusinessDocumentPostedEvent.class));
    }

    @Test
    void successfulPostThenReplayPublishesOnlyOnce()
    {
        when(transactionMapper.selectCount(any())).thenReturn(0L, 1L);
        InventoryBalance balance = balance("10", "0", "0", "2.5");
        when(balanceMapper.selectForUpdate(anyLong(), anyLong(), anyLong(), anyLong(), any(), any()))
                .thenReturn(balance);

        assertEquals(1, postingService.postOutbound(command(line(10, "5"))));
        assertEquals(0, postingService.postOutbound(command(line(10, "5"))));

        verify(eventPublisher, times(1)).publishEvent(any(BusinessDocumentPostedEvent.class));
    }

    private static OutboundCommand command(OutboundLine... lines)
    {
        OutboundCommand command = new OutboundCommand();
        command.setDocType("STOCK_ISSUE");
        command.setDocId(9001L);
        command.setDocNo(DOC_NO);
        command.setBizType("ISSUE");
        command.setWarehouseSiteId(WAREHOUSE_ID);
        command.setBizDate(LocalDate.of(2026, 12, 11));
        command.setOperator("tester");
        command.setLines(new ArrayList<>(List.of(lines)));
        return command;
    }

    private static OutboundLine line(int lineNo, String qty)
    {
        OutboundLine line = new OutboundLine();
        line.setLineNo(lineNo);
        line.setDocLineId(lineNo == 10 ? 9100L : 9200L);
        line.setMaterialId(MATERIAL_ID);
        line.setMaterialCode("MAT-OUT-1");
        line.setMaterialName("出库测试物料");
        line.setBaseUom("件");
        line.setQty(new BigDecimal(qty));
        line.setZoneSiteId(ZONE_ID);
        line.setLocationSiteId(LOCATION_ID);
        line.setLotNo("");
        line.setStockStatus("AVAILABLE");
        return line;
    }

    private static InventoryBalance balance(String onHand, String reserved, String frozen, String unitCost)
    {
        InventoryBalance balance = new InventoryBalance();
        balance.setId(8801L);
        balance.setMaterialId(MATERIAL_ID);
        balance.setMaterialCode("MAT-OUT-1");
        balance.setMaterialName("出库测试物料");
        balance.setBaseUom("件");
        balance.setWarehouseSiteId(WAREHOUSE_ID);
        balance.setWarehouseName("高晟仓库");
        balance.setZoneSiteId(ZONE_ID);
        balance.setZoneName("材料仓");
        balance.setLocationSiteId(LOCATION_ID);
        balance.setLocationCode("C1-4D-OPEN");
        balance.setLocationName("期初导入位");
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
