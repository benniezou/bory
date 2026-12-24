package com.bory.scm.supplier.service.impl;

import java.lang.reflect.Field;
import java.util.List;

import com.bory.common.exception.ServiceException;
import com.bory.scm.supplier.domain.Supplier;
import com.bory.scm.supplier.mapper.SupplierBankAccountMapper;
import com.bory.scm.supplier.mapper.SupplierContactMapper;
import com.bory.scm.supplier.mapper.SupplierMapper;
import com.bory.scm.supplier.service.support.SupplierReferenceGuard;
import com.bory.system.service.IDeleteLogService;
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
 * 供应商删除业务引用守卫（BORY-12-0140）：引用方经 SupplierReferenceGuard 返回阻断原因时，
 * 删除必须整体阻断且先于级联删除；无引用时放行并级联软删子表。
 */
class SupplierServiceImplBizGuardTest
{
    private SupplierMapper supplierMapper;

    private SupplierContactMapper contactMapper;

    private SupplierBankAccountMapper bankAccountMapper;

    private SupplierReferenceGuard referenceGuard;

    private SupplierServiceImpl service;

    @BeforeEach
    void setUp()
    {
        supplierMapper = mock(SupplierMapper.class);
        contactMapper = mock(SupplierContactMapper.class);
        bankAccountMapper = mock(SupplierBankAccountMapper.class);
        referenceGuard = mock(SupplierReferenceGuard.class);
        service = new SupplierServiceImpl();
        inject("supplierMapper", supplierMapper);
        inject("contactMapper", contactMapper);
        inject("bankAccountMapper", bankAccountMapper);
        inject("supplierReferenceGuard", referenceGuard);
        inject("deleteLogService", mock(IDeleteLogService.class));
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
        when(referenceGuard.findBlockingReferences(any())).thenReturn(List.of("未完结采购订单 2 张"));
        assertBlockedBeforeCascade("未完结采购订单 2 张");
    }

    @Test
    void deleteBlockedByInFlightAgreement()
    {
        when(referenceGuard.findBlockingReferences(any())).thenReturn(List.of("未终止采购协议 1 份"));
        assertBlockedBeforeCascade("未终止采购协议 1 份");
    }

    @Test
    void deleteBlockedByCapabilityAndPrice()
    {
        when(referenceGuard.findBlockingReferences(any())).thenReturn(List.of("供货关系/价格 5 条"));
        assertBlockedBeforeCascade("供货关系/价格 5 条");
    }

    @Test
    void deleteBlockedWithMultipleReasonsJoined()
    {
        when(referenceGuard.findBlockingReferences(any()))
                .thenReturn(List.of("未完结采购订单 2 张", "未终止采购协议 1 份", "供货关系/价格 5 条"));
        assertBlockedBeforeCascade("未完结采购订单 2 张；未终止采购协议 1 份；供货关系/价格 5 条");
    }

    @Test
    void deleteAllowedWhenNoBusinessReference()
    {
        when(referenceGuard.findBlockingReferences(any())).thenReturn(List.of());
        when(supplierMapper.selectBatchIds(any())).thenReturn(List.<Supplier>of());
        when(supplierMapper.deleteByIds(any())).thenReturn(1);
        int rows = service.deleteSupplierByIds(new Long[] { 7L });
        assertEquals(1, rows);
        verify(contactMapper).delete(any());
        verify(bankAccountMapper).delete(any());
        verify(supplierMapper).deleteByIds(any());
    }
}
