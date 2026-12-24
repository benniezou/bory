package com.bory.purchase.service.support;

import java.lang.reflect.Field;
import java.util.List;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.purchase.domain.Agreement;
import com.bory.purchase.domain.PurchaseOrder;
import com.bory.purchase.domain.SupplierMaterial;
import com.bory.purchase.mapper.AgreementMapper;
import com.bory.purchase.mapper.PurchaseOrderMapper;
import com.bory.purchase.mapper.SupplierMaterialMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 供应商删除业务引用守卫（BORY-12-0140）：未完结采购订单、未终止协议、
 * 供货关系（含价格）任一命中即返回阻断原因；无引用时返回空列表。
 */
class SupplierReferenceGuardImplTest
{
    private PurchaseOrderMapper purchaseOrderMapper;

    private AgreementMapper agreementMapper;

    private SupplierMaterialMapper supplierMaterialMapper;

    private SupplierReferenceGuardImpl guard;

    @BeforeEach
    void setUp()
    {
        // LambdaQueryWrapper 的列名解析依赖表元数据，先注册实体
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, PurchaseOrder.class);
        TableInfoHelper.initTableInfo(assistant, Agreement.class);
        TableInfoHelper.initTableInfo(assistant, SupplierMaterial.class);
        purchaseOrderMapper = mock(PurchaseOrderMapper.class);
        agreementMapper = mock(AgreementMapper.class);
        supplierMaterialMapper = mock(SupplierMaterialMapper.class);
        guard = new SupplierReferenceGuardImpl();
        inject("purchaseOrderMapper", purchaseOrderMapper);
        inject("agreementMapper", agreementMapper);
        inject("supplierMaterialMapper", supplierMaterialMapper);
    }

    private void inject(String field, Object value)
    {
        try
        {
            Field f = SupplierReferenceGuardImpl.class.getDeclaredField(field);
            f.setAccessible(true);
            f.set(guard, value);
        }
        catch (ReflectiveOperationException e)
        {
            throw new IllegalStateException(e);
        }
    }

    @Test
    void returnsEmptyWhenNoBusinessReference()
    {
        when(purchaseOrderMapper.selectCount(any())).thenReturn(0L);
        when(agreementMapper.selectCount(any())).thenReturn(0L);
        when(supplierMaterialMapper.selectCount(any())).thenReturn(0L);
        assertTrue(guard.findBlockingReferences(List.of(7L)).isEmpty());
    }

    @Test
    void returnsEmptyWhenSupplierIdsEmpty()
    {
        assertTrue(guard.findBlockingReferences(List.of()).isEmpty());
    }

    @Test
    void reportsUnfinishedPurchaseOrderCount()
    {
        when(purchaseOrderMapper.selectCount(any())).thenReturn(2L);
        when(agreementMapper.selectCount(any())).thenReturn(0L);
        when(supplierMaterialMapper.selectCount(any())).thenReturn(0L);
        assertEquals(List.of("未完结采购订单 2 张"), guard.findBlockingReferences(List.of(7L)));
    }

    @Test
    void reportsInFlightAgreementCount()
    {
        when(purchaseOrderMapper.selectCount(any())).thenReturn(0L);
        when(agreementMapper.selectCount(any())).thenReturn(1L);
        when(supplierMaterialMapper.selectCount(any())).thenReturn(0L);
        assertEquals(List.of("未终止采购协议 1 份"), guard.findBlockingReferences(List.of(7L)));
    }

    @Test
    void reportsCapabilityAndPriceCount()
    {
        when(purchaseOrderMapper.selectCount(any())).thenReturn(0L);
        when(agreementMapper.selectCount(any())).thenReturn(0L);
        when(supplierMaterialMapper.selectCount(any())).thenReturn(5L);
        assertEquals(List.of("供货关系/价格 5 条"), guard.findBlockingReferences(List.of(7L)));
    }

    @Test
    void reportsAllReasonsInOrder()
    {
        when(purchaseOrderMapper.selectCount(any())).thenReturn(2L);
        when(agreementMapper.selectCount(any())).thenReturn(1L);
        when(supplierMaterialMapper.selectCount(any())).thenReturn(5L);
        assertEquals(List.of("未完结采购订单 2 张", "未终止采购协议 1 份", "供货关系/价格 5 条"),
                guard.findBlockingReferences(List.of(7L)));
    }
}
