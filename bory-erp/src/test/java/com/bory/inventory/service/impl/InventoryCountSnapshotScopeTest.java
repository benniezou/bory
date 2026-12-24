package com.bory.inventory.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.inventory.domain.InventoryBalance;
import com.bory.inventory.domain.InventoryCount;
import com.bory.inventory.domain.InventoryCountItem;
import com.bory.inventory.mapper.InventoryBalanceMapper;
import com.bory.inventory.mapper.InventoryCountItemMapper;
import com.bory.inventory.mapper.InventoryCountMapper;
import com.bory.inventory.service.IInventoryPostingService;
import com.bory.gad.site.domain.Site;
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
 * B9 批 8（BORY-12-0158 C 路）盘点快照口径：
 * ① 快照不再「只取在库量大于 0 的余额行」，零库存/负库存的可用行也必须生成明细；
 * ② 非 AVAILABLE 状态行按过账端盘亏核销白名单（InventoryPostingServiceImpl:509
 *    assertDisposalAllowed(Set.of("AVAILABLE"))）不纳入可盘明细，且必须在盘点单上留可读提示，
 *    不允许静默丢行；范围（仓库/库区）条件保持不变。
 * 纯 Mockito，不启 Spring 上下文。
 */
@ExtendWith(MockitoExtension.class)
class InventoryCountSnapshotScopeTest
{
    private static final Long WAREHOUSE_ID = 100L;
    private static final Long ZONE_ID = 110L;

    @Mock
    private InventoryCountMapper countMapper;
    @Mock
    private InventoryCountItemMapper itemMapper;
    @Mock
    private InventoryBalanceMapper balanceMapper;
    @Mock
    private SiteMapper siteMapper;
    @Mock
    private IBusinessCodeService businessCodeService;
    @Mock
    private IInventoryPostingService postingService;

    @InjectMocks
    private InventoryCountServiceImpl countService;

    @BeforeAll
    static void initTableInfo()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, InventoryBalance.class);
    }

    // ---------- ① 零库存/负库存行纳入 ----------

    @Test
    @SuppressWarnings("unchecked")
    void snapshotQueryDropsPositiveOnlyFilterButKeepsScope()
    {
        stubWarehouse();
        when(businessCodeService.generate("STOCK_COUNT")).thenReturn("PD-2026-001");
        when(balanceMapper.selectList(any())).thenReturn(List.of());

        countService.createCount(warehouseCount(null), "tester");

        ArgumentCaptor<Wrapper<InventoryBalance>> captor = ArgumentCaptor.forClass(Wrapper.class);
        verify(balanceMapper).selectList(captor.capture());
        LambdaQueryWrapper<InventoryBalance> wrapper = (LambdaQueryWrapper<InventoryBalance>) captor.getValue();
        // 生成 SQL 片段时才会填充列名/参数
        String sqlSegment = wrapper.getSqlSegment();
        assertFalse(sqlSegment.contains("on_hand_qty"),
                "快照查询不得再按在库量过滤（只取正库存）：实际片段 " + sqlSegment);
        assertTrue(sqlSegment.contains("warehouse_site_id"), sqlSegment);
        assertFalse(sqlSegment.contains("stock_status"),
                "状态口径在 Java 侧分列并留痕，查询条件本身不加状态过滤也不静默：实际片段 " + sqlSegment);
    }

    @Test
    @SuppressWarnings("unchecked")
    void zoneScopeSnapshotKeepsZoneCondition()
    {
        stubWarehouse();
        stubZone();
        when(businessCodeService.generate("STOCK_COUNT")).thenReturn("PD-2026-002");
        when(balanceMapper.selectList(any())).thenReturn(List.of());

        InventoryCount count = warehouseCount(null);
        count.setCountScope("ZONE");
        count.setZoneSiteId(ZONE_ID);
        countService.createCount(count, "tester");

        ArgumentCaptor<Wrapper<InventoryBalance>> captor = ArgumentCaptor.forClass(Wrapper.class);
        verify(balanceMapper).selectList(captor.capture());
        LambdaQueryWrapper<InventoryBalance> wrapper = (LambdaQueryWrapper<InventoryBalance>) captor.getValue();
        String sqlSegment = wrapper.getSqlSegment();
        assertTrue(sqlSegment.contains("warehouse_site_id"), sqlSegment);
        assertTrue(sqlSegment.contains("zone_site_id"), sqlSegment);
        assertFalse(sqlSegment.contains("on_hand_qty"), sqlSegment);
        assertTrue(wrapper.getParamNameValuePairs().containsValue(WAREHOUSE_ID));
        assertTrue(wrapper.getParamNameValuePairs().containsValue(ZONE_ID));
    }

    @Test
    void snapshotGeneratesItemsForZeroAndNegativeAvailableBalances()
    {
        stubWarehouse();
        when(businessCodeService.generate("STOCK_COUNT")).thenReturn("PD-2026-003");
        when(balanceMapper.selectList(any())).thenReturn(List.of(
                balance(9001L, "AVAILABLE", "5"),
                balance(9002L, "AVAILABLE", "0"),
                balance(9003L, "AVAILABLE", "-2")));

        countService.createCount(warehouseCount(null), "tester");

        ArgumentCaptor<InventoryCountItem> captor = ArgumentCaptor.forClass(InventoryCountItem.class);
        verify(itemMapper, times(3)).insert(captor.capture());
        List<InventoryCountItem> items = captor.getAllValues();
        assertEquals(0, items.get(1).getBookQty().compareTo(BigDecimal.ZERO));
        assertEquals(9002L, items.get(1).getBalanceId());
        assertEquals(0, items.get(2).getBookQty().compareTo(new BigDecimal("-2")));
        assertEquals(9003L, items.get(2).getBalanceId());
        assertEquals(List.of(1, 2, 3), items.stream().map(InventoryCountItem::getLineNo).toList());
    }

    // ---------- ② 状态口径与过账端对齐 + 可观测出口 ----------

    @Test
    void snapshotExcludesNonAvailableRowsAndLeavesRemarkHint()
    {
        stubWarehouse();
        when(businessCodeService.generate("STOCK_COUNT")).thenReturn("PD-2026-004");
        when(balanceMapper.selectList(any())).thenReturn(List.of(
                balance(9001L, "AVAILABLE", "5"),
                balance(9002L, "HOLD", "3"),
                balance(9003L, "IQC_PENDING", "2"),
                balance(9004L, "SCRAP", "1"),
                balance(9005L, "REJECTED", "0"),
                balance(9006L, null, "4")));

        InventoryCount count = warehouseCount("季度例行盘点");
        countService.createCount(count, "tester");

        // 仅 AVAILABLE 行进入可盘明细
        ArgumentCaptor<InventoryCountItem> itemCaptor = ArgumentCaptor.forClass(InventoryCountItem.class);
        verify(itemMapper, times(1)).insert(itemCaptor.capture());
        assertEquals(9001L, itemCaptor.getValue().getBalanceId());
        assertEquals("AVAILABLE", itemCaptor.getValue().getStockStatus());

        // 被排除行必须落在盘点单 remark 上（可读提示，不静默丢行），且保留用户原文
        ArgumentCaptor<InventoryCount> countCaptor = ArgumentCaptor.forClass(InventoryCount.class);
        verify(countMapper).insert(countCaptor.capture());
        String remark = countCaptor.getValue().getRemark();
        assertTrue(remark.startsWith("季度例行盘点"), remark);
        assertTrue(remark.contains("5 行非可用状态库存"), remark);
        assertTrue(remark.contains("HOLD 1 行"), remark);
        assertTrue(remark.contains("IQC_PENDING 1 行"), remark);
        assertTrue(remark.contains("REJECTED 1 行"), remark);
        assertTrue(remark.contains("SCRAP 1 行"), remark);
    }

    @Test
    void snapshotWithoutNonAvailableRowsLeavesRemarkUntouched()
    {
        stubWarehouse();
        when(businessCodeService.generate("STOCK_COUNT")).thenReturn("PD-2026-005");
        when(balanceMapper.selectList(any())).thenReturn(List.of(balance(9001L, "AVAILABLE", "5")));

        InventoryCount count = warehouseCount("季度例行盘点");
        countService.createCount(count, "tester");

        ArgumentCaptor<InventoryCount> countCaptor = ArgumentCaptor.forClass(InventoryCount.class);
        verify(countMapper).insert(countCaptor.capture());
        assertEquals("季度例行盘点", countCaptor.getValue().getRemark());
        verify(countMapper, never()).updateById(any(InventoryCount.class));
    }

    // ---------- ③ 正库存明细字段防口径漂移 ----------

    @Test
    void snapshotKeepsPositiveLineFieldsVerbatim()
    {
        stubWarehouse();
        when(businessCodeService.generate("STOCK_COUNT")).thenReturn("PD-2026-006");
        InventoryBalance source = balance(9001L, "AVAILABLE", "7.5");
        source.setSpecModel("10x20");
        source.setBaseUnitId(55L);
        source.setLocationSiteId(111L);
        source.setLocationCode("A-01-01");
        source.setLotNo("LOT-2026");
        when(balanceMapper.selectList(any())).thenReturn(List.of(source));

        InventoryCount count = warehouseCount(null);
        count.setId(null);
        countService.createCount(count, "tester");

        ArgumentCaptor<InventoryCountItem> captor = ArgumentCaptor.forClass(InventoryCountItem.class);
        verify(itemMapper).insert(captor.capture());
        InventoryCountItem item = captor.getValue();
        assertEquals(0, item.getBookQty().compareTo(new BigDecimal("7.5")));
        assertEquals(new BigDecimal("2"), item.getUnitCost());
        assertEquals("LOT-2026", item.getLotNo());
        assertEquals("AVAILABLE", item.getStockStatus());
        assertEquals(9001L, item.getBalanceId());
        assertEquals("A-01-01", item.getLocationCode());
        assertEquals(111L, item.getLocationSiteId());
        assertEquals(55L, item.getBaseUnitId());
        assertEquals("件", item.getBaseUom());
        assertEquals("10x20", item.getSpecModel());
        assertEquals(WAREHOUSE_ID, item.getWarehouseSiteId());
        assertEquals(ZONE_ID, item.getZoneSiteId());
        assertEquals(1, item.getLineNo());
        assertEquals("tester", item.getCreateBy());
        assertEquals("tester", item.getUpdateBy());
    }

    @Test
    void overLongUserRemarkKeepsInsertWithinColumnWidth()
    {
        stubWarehouse();
        when(businessCodeService.generate("STOCK_COUNT")).thenReturn("PD-2026-007");
        when(balanceMapper.selectList(any())).thenReturn(List.of(
                balance(9001L, "AVAILABLE", "5"),
                balance(9002L, "HOLD", "3"),
                balance(9003L, "IQC_PENDING", "2")));

        // inv_count.remark = varchar(500) + STRICT_TRANS_TABLES：超长不是截断警告而是 insert 失败
        String userRemark = "备".repeat(500);
        countService.createCount(warehouseCount(userRemark), "tester");

        ArgumentCaptor<InventoryCount> countCaptor = ArgumentCaptor.forClass(InventoryCount.class);
        verify(countMapper).insert(countCaptor.capture());
        String remark = countCaptor.getValue().getRemark();
        assertTrue(remark.length() <= 500, "落库 remark 不得超过列宽 500，实际 " + remark.length());
        assertEquals(userRemark, remark, "无剩余空间时用户原文原样保留，提示只走 log.warn");
        verify(itemMapper, times(1)).insert(any(InventoryCountItem.class));
    }

    @Test
    void longTipIsTruncatedBeforeUserRemarkIsPushedOverColumnWidth()
    {
        stubWarehouse();
        when(businessCodeService.generate("STOCK_COUNT")).thenReturn("PD-2026-008");
        when(balanceMapper.selectList(any())).thenReturn(List.of(
                balance(9001L, "AVAILABLE", "5"),
                balance(9002L, "HOLD", "3"),
                balance(9003L, "IQC_PENDING", "2"),
                balance(9004L, "SCRAP", "1"),
                balance(9005L, "REJECTED", "0"),
                balance(9006L, "AVAILABLE", "4")));

        String userRemark = "季度例行盘点备注".repeat(52);
        assertEquals(416, userRemark.length());
        countService.createCount(warehouseCount(userRemark), "tester");

        ArgumentCaptor<InventoryCount> countCaptor = ArgumentCaptor.forClass(InventoryCount.class);
        verify(countMapper).insert(countCaptor.capture());
        String remark = countCaptor.getValue().getRemark();
        assertTrue(remark.startsWith(userRemark + " | "), "用户原文必须完整保留在前");
        assertTrue(remark.length() <= 500, "提示超长时截断提示而非撑爆列宽，实际 " + remark.length());
        assertFalse(remark.endsWith("消化"), "提示应被截断，不应完整落盘");
    }

    // ---------- 组装 ----------

    private InventoryCount warehouseCount(String remark)
    {
        InventoryCount count = new InventoryCount();
        count.setCountScope("WAREHOUSE");
        count.setWarehouseSiteId(WAREHOUSE_ID);
        count.setRemark(remark);
        return count;
    }

    private void stubWarehouse()
    {
        Site site = new Site();
        site.setId(WAREHOUSE_ID);
        site.setSiteName("测试仓库");
        site.setNodePath("/100/");
        site.setStatus("ENABLED");
        when(siteMapper.selectById(WAREHOUSE_ID)).thenReturn(site);
    }

    private void stubZone()
    {
        Site zone = new Site();
        zone.setId(ZONE_ID);
        zone.setSiteName("测试库区");
        zone.setNodePath("/100/110/");
        zone.setStatus("ENABLED");
        when(siteMapper.selectById(ZONE_ID)).thenReturn(zone);
    }

    private static InventoryBalance balance(Long id, String status, String onHand)
    {
        InventoryBalance balance = new InventoryBalance();
        balance.setId(id);
        balance.setMaterialId(6001L);
        balance.setMaterialCode("MAT-COUNT-1");
        balance.setMaterialName("盘点快照测试物料");
        balance.setBaseUom("件");
        balance.setWarehouseSiteId(WAREHOUSE_ID);
        balance.setZoneSiteId(ZONE_ID);
        balance.setLotNo("");
        balance.setStockStatus(status);
        balance.setOnHandQty(new BigDecimal(onHand));
        balance.setUnitCost(new BigDecimal("2"));
        return balance;
    }
}
