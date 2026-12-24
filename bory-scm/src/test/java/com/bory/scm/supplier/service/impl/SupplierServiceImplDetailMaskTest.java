package com.bory.scm.supplier.service.impl;

import java.lang.reflect.Field;
import java.util.List;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.scm.supplier.domain.Supplier;
import com.bory.scm.supplier.domain.SupplierBankAccount;
import com.bory.scm.supplier.domain.SupplierContact;
import com.bory.scm.supplier.mapper.SupplierBankAccountMapper;
import com.bory.scm.supplier.mapper.SupplierContactMapper;
import com.bory.scm.supplier.mapper.SupplierMapper;
import com.bory.scm.supplier.support.SupplierMaskUtils;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * P4-050：供应商详情聚合的联系人在默认请求下必须掩码，
 * 仅显式 unmask 且控制器已校验 supplier:contact:unmask 时返回明文。
 */
class SupplierServiceImplDetailMaskTest
{
    private SupplierMapper supplierMapper;

    private SupplierContactMapper contactMapper;

    private SupplierServiceImpl service;

    @BeforeEach
    void setUp()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, SupplierContact.class);
        TableInfoHelper.initTableInfo(assistant, SupplierBankAccount.class);
        supplierMapper = mock(SupplierMapper.class);
        contactMapper = mock(SupplierContactMapper.class);
        service = new SupplierServiceImpl();
        inject("supplierMapper", supplierMapper);
        inject("contactMapper", contactMapper);
        inject("bankAccountMapper", mock(SupplierBankAccountMapper.class));
    }

    private void inject(String field, Object value) throws RuntimeException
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

    private void seed()
    {
        Supplier supplier = new Supplier();
        supplier.setId(9L);
        SupplierContact contact = new SupplierContact();
        contact.setMobile("13800001234");
        contact.setEmail("buyer@corp.com");
        when(supplierMapper.selectById(9L)).thenReturn(supplier);
        when(contactMapper.selectList(any())).thenReturn(List.of(contact));
    }

    @Test
    void detailMasksContactsByDefault()
    {
        seed();

        Supplier detail = service.selectSupplierDetailById(9L, false);

        SupplierContact contact = detail.getContacts().get(0);
        assertEquals(SupplierMaskUtils.maskMobile("13800001234"), contact.getMobile());
        assertEquals(SupplierMaskUtils.maskEmail("buyer@corp.com"), contact.getEmail());
    }

    @Test
    void detailKeepsPlaintextWhenUnmaskGranted()
    {
        seed();

        Supplier detail = service.selectSupplierDetailById(9L, true);

        SupplierContact contact = detail.getContacts().get(0);
        assertEquals("13800001234", contact.getMobile());
        assertEquals("buyer@corp.com", contact.getEmail());
    }

    @Test
    void missingSupplierReturnsNull()
    {
        when(supplierMapper.selectById(9L)).thenReturn(null);

        org.junit.jupiter.api.Assertions.assertNull(service.selectSupplierDetailById(9L, false));
    }
}
