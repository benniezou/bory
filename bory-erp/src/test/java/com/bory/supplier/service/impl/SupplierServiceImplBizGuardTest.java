package com.bory.supplier.service.impl;

import java.lang.reflect.Field;
import java.util.List;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import com.bory.purchase.domain.Agreement;
import com.bory.purchase.domain.PurchaseOrder;
import com.bory.purchase.domain.SupplierMaterial;
import com.bory.purchase.mapper.AgreementMapper;
import com.bory.purchase.mapper.PurchaseOrderMapper;
import com.bory.purchase.mapper.SupplierMaterialMapper;
import com.bory.supplier.domain.Supplier;
import com.bory.supplier.mapper.SupplierBankAccountMapper;
import com.bory.supplier.mapper.SupplierContactMapper;
import com.bory.supplier.mapper.SupplierMapper;
import com.bory.system.service.ISysDeleteLogService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 供应商删除业务引用守卫（BORY-12-0140）：未完结采购订单、未终止协议、
 * 供货关系（含价格）任一命中即阻断，且阻断先于级联删除；无引用时放行。
 */
class SupplierServiceImplBizGuardTest
{
    private SupplierMapper supplierMapper;

    private SupplierContactMapper contactMapper;

    private SupplierBankAccountMapper bankAccountMapper;

    private PurchaseOrderMapper purchaseOrderMapper;

    private AgreementMapper agreementMapper;

    private SupplierMaterialMapper supplierMaterialMapper;

    private SupplierServiceImpl service;

    @BeforeEach
    void setUp()
    {
        // LambdaQueryWrapper 的列名解析依赖表元数据，先注册实体
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, PurchaseOrder.class);
        TableInfoHelper.initTableInfo(assistant, Agreement.class);
        TableInfoHelper.initTableInfo(assistant, SupplierMaterial.class);
        supplierMapper = mock(SupplierMapper.class);
        contactMapper = mock(SupplierContactMapper.class);
        bankAccountMapper = mock(SupplierBankAccountMapper.class);
        purchaseOrderMapper = mock(PurchaseOrderMapper.class);
        agreementMapper = mock(AgreementMapper.class);
        supplierMaterialMapper = mock(SupplierMaterialMapper.class);
        service = new SupplierServiceImpl();
        inject("supplierMapper", supplierMapper);
        inject("contactMapper", contactMapper);
        inject("bankAccountMapper", bankAccountMapper);
        inject("purchaseOrderMapper", purchaseOrderMapper);
        inject("agreementMapper", agreementMapper);
        inject("supplierMaterialMapper", supplierMaterialMapper);
        inject("deleteLogService", mock(ISysDeleteLogService.class));
    }

    private void inject(String field, Object value)
    {
        try
        {
            Field f = SupplierServiceImpl.class.getDeclaredField(field);
            f.setAccessible(true);
            f.set(service, value);
        }
        catch (ReflectiveOperationException e)
        {
            throw new IllegalStateException(e);
        }
    }

    private void stubNoReference()
    {
        when(purchaseOrderMapper.selectCount(any())).thenReturn(0L);
        when(agreementMapper.selectCount(any())).thenReturn(0L);
        when(supplierMaterialMapper.selectCount(any())).thenReturn(0L);
    }

    private void assertBlockedBeforeCascade(String expectedReason)
    {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.deleteSupplierByIds(new Long[] { 7L }));
        assertTrue(ex.getMessage().contains(expectedReason), ex.getMessage());
        assertTrue(ex.getMessage().contains("禁止删除"));
        verify(contactMapper, never()).delete(any());
        verify(bankAccountMapper, never()).delete(any());
        verify(supplierMapper, never()).deleteByIds(any());
    }

    @Test
    void deleteBlockedByUnfinishedPurchaseOrder()
    {
        when(purchaseOrderMapper.selectCount(any())).thenReturn(2L);
        when(agreementMapper.selectCount(any())).thenReturn(0L);
        when(supplierMaterialMapper.selectCount(any())).thenReturn(0L);
        assertBlockedBeforeCascade("未完结采购订单 2 张");
    }

    @Test
    void deleteBlockedByInFlightAgreement()
    {
        when(purchaseOrderMapper.selectCount(any())).thenReturn(0L);
        when(agreementMapper.selectCount(any())).thenReturn(1L);
        when(supplierMaterialMapper.selectCount(any())).thenReturn(0L);
        assertBlockedBeforeCascade("未终止采购协议 1 份");
    }

    @Test
    void deleteBlockedByCapabilityAndPrice()
    {
        when(purchaseOrderMapper.selectCount(any())).thenReturn(0L);
        when(agreementMapper.selectCount(any())).thenReturn(0L);
        when(supplierMaterialMapper.selectCount(any())).thenReturn(5L);
        assertBlockedBeforeCascade("供货关系/价格 5 条");
    }

    @Test
    void deleteAllowedWhenNoBusinessReference()
    {
        stubNoReference();
        when(supplierMapper.selectBatchIds(any())).thenReturn(List.<Supplier>of());
        when(supplierMapper.deleteByIds(any())).thenReturn(1);
        int rows = service.deleteSupplierByIds(new Long[] { 7L });
        assertEquals(1, rows);
        verify(contactMapper).delete(any());
        verify(bankAccountMapper).delete(any());
        verify(supplierMapper).deleteByIds(any());
    }
}
