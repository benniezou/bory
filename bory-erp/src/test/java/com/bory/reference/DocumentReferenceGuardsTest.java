package com.bory.reference;

import java.lang.reflect.Field;
import java.util.Collection;
import java.util.List;

import com.bory.inventory.integration.InventoryMaterialReferenceGuard;
import com.bory.inventory.integration.InventorySiteReferenceGuard;
import com.bory.inventory.mapper.InventoryBalanceMapper;
import com.bory.material.service.MaterialReferenceGuard;
import com.bory.purchase.domain.PurchaseOrderItem;
import com.bory.purchase.mapper.PurchaseOrderItemMapper;
import com.bory.purchase.mapper.PurchaseOrderMapper;
import com.bory.purchase.service.support.PurchaseMaterialReferenceGuard;
import com.bory.sales.integration.SalesMaterialReferenceGuard;
import com.bory.sales.domain.SalesOrderLine;
import com.bory.sales.mapper.SalesOrderLineMapper;
import com.bory.sales.mapper.SalesOrderMapper;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * ERP 侧业务引用守卫：查询命中（非零库存/未完结采购/销售单据）返回阻断原因，未命中返回 null。
 */
class DocumentReferenceGuardsTest
{
    private InventoryBalanceMapper balanceMapper;

    private PurchaseOrderItemMapper purchaseItemMapper;

    private PurchaseOrderMapper purchaseOrderMapper;

    private SalesOrderLineMapper salesLineMapper;

    private SalesOrderMapper salesOrderMapper;

    @BeforeEach
    void setUp()
    {
        // LambdaQueryWrapper.select(列) 在构建期解析列名，需先注册表元数据
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, PurchaseOrderItem.class);
        TableInfoHelper.initTableInfo(assistant, SalesOrderLine.class);
        balanceMapper = mock(InventoryBalanceMapper.class);
        purchaseItemMapper = mock(PurchaseOrderItemMapper.class);
        purchaseOrderMapper = mock(PurchaseOrderMapper.class);
        salesLineMapper = mock(SalesOrderLineMapper.class);
        salesOrderMapper = mock(SalesOrderMapper.class);
    }

    private static void inject(Object target, String field, Object value)
    {
        try
        {
            Field f = target.getClass().getDeclaredField(field);
            f.setAccessible(true);
            f.set(target, value);
        }
        catch (ReflectiveOperationException e)
        {
            throw new IllegalStateException(e);
        }
    }

    @Test
    void inventoryMaterialGuardHitsNonZeroBalance()
    {
        InventoryMaterialReferenceGuard guard = new InventoryMaterialReferenceGuard();
        inject(guard, "balanceMapper", balanceMapper);
        when(balanceMapper.selectCount(any())).thenReturn(2L);
        assertEquals("存在非零库存余额", guard.blockingReason(List.of(1L)));

        when(balanceMapper.selectCount(any())).thenReturn(0L);
        assertNull(guard.blockingReason(List.of(1L)));
    }

    @Test
    void inventoryMaterialGuardSkipsEmptyInput()
    {
        InventoryMaterialReferenceGuard guard = new InventoryMaterialReferenceGuard();
        inject(guard, "balanceMapper", balanceMapper);
        assertNull(guard.blockingReason(List.of()));
    }

    @Test
    void inventorySiteGuardBlocksOnAnyBalanceRow()
    {
        InventorySiteReferenceGuard guard = new InventorySiteReferenceGuard();
        inject(guard, "balanceMapper", balanceMapper);
        when(balanceMapper.selectCount(any())).thenReturn(1L);
        assertEquals("库存余额引用（仓库/库区/库位）", guard.blockingReason(30L));

        when(balanceMapper.selectCount(any())).thenReturn(0L);
        assertNull(guard.blockingReason(30L));
    }

    @Test
    void purchaseGuardBlocksOnlyOpenOrders()
    {
        PurchaseMaterialReferenceGuard guard = new PurchaseMaterialReferenceGuard();
        inject(guard, "itemMapper", purchaseItemMapper);
        inject(guard, "orderMapper", purchaseOrderMapper);
        PurchaseOrderItem item = new PurchaseOrderItem();
        item.setPoId(700L);
        item.setMaterialId(1L);
        when(purchaseItemMapper.selectList(any())).thenReturn(List.of(item));
        when(purchaseOrderMapper.selectCount(any())).thenReturn(1L);
        MaterialReferenceGuard materialGuard = guard;
        Collection<Long> ids = List.of(1L);
        assertEquals("存在未完结采购订单", materialGuard.blockingReason(ids));

        when(purchaseOrderMapper.selectCount(any())).thenReturn(0L);
        assertNull(materialGuard.blockingReason(ids));
    }

    @Test
    void purchaseGuardSkipsWhenNoItems()
    {
        PurchaseMaterialReferenceGuard guard = new PurchaseMaterialReferenceGuard();
        inject(guard, "itemMapper", purchaseItemMapper);
        inject(guard, "orderMapper", purchaseOrderMapper);
        when(purchaseItemMapper.selectList(any())).thenReturn(List.of());
        assertNull(guard.blockingReason(List.of(1L)));
    }

    @Test
    void salesGuardBlocksOnlyOpenOrders()
    {
        SalesMaterialReferenceGuard guard = new SalesMaterialReferenceGuard();
        inject(guard, "lineMapper", salesLineMapper);
        inject(guard, "orderMapper", salesOrderMapper);
        SalesOrderLine line = new SalesOrderLine();
        line.setOrderId(800L);
        line.setMaterialId(1L);
        when(salesLineMapper.selectList(any())).thenReturn(List.of(line));
        when(salesOrderMapper.selectCount(any())).thenReturn(1L);
        assertEquals("存在未完结销售订单", guard.blockingReason(List.of(1L)));

        when(salesOrderMapper.selectCount(any())).thenReturn(0L);
        assertNull(guard.blockingReason(List.of(1L)));
    }
}
