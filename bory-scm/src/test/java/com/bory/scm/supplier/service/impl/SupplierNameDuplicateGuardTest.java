package com.bory.scm.supplier.service.impl;

import java.lang.reflect.Field;
import java.util.Set;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.core.domain.model.LoginUser;
import com.bory.common.exception.ServiceException;
import com.bory.scm.supplier.domain.Supplier;
import com.bory.scm.supplier.mapper.SupplierMapper;
import com.bory.system.service.IBusinessCodeService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 供应商重名守卫（BORY-12-0153）：新增与改名时对全称做精确重复检测并阻断，
 * 名称未变化放行；只拦新增重名，不清洗存量重名数据。
 */
class SupplierNameDuplicateGuardTest
{
    private SupplierMapper supplierMapper;

    private IBusinessCodeService businessCodeService;

    private SupplierServiceImpl service;

    @BeforeEach
    void setUp()
    {
        // LambdaQueryWrapper 的列名解析依赖表元数据，先注册实体
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, Supplier.class);
        supplierMapper = mock(SupplierMapper.class);
        businessCodeService = mock(IBusinessCodeService.class);
        service = new SupplierServiceImpl();
        inject("supplierMapper", supplierMapper);
        inject("businessCodeService", businessCodeService);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(new LoginUser(1L, null, null, Set.of()), null));
    }

    @AfterEach
    void tearDown()
    {
        SecurityContextHolder.clearContext();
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

    private Supplier supplier(Long id, String code, String name)
    {
        Supplier supplier = new Supplier();
        supplier.setId(id);
        supplier.setSupplierCode(code);
        supplier.setSupplierName(name);
        return supplier;
    }

    @Test
    @SuppressWarnings("unchecked")
    void insertRejectsDuplicateNameIgnoringSurroundingSpaces()
    {
        when(supplierMapper.selectOne(any())).thenReturn(supplier(88L, "SUP-202612-00088", "华强电子"));

        Supplier input = new Supplier();
        input.setSupplierName("  华强电子 ");
        ServiceException ex = assertThrows(ServiceException.class, () -> service.insertSupplier(input));

        assertTrue(ex.getMessage().contains("供应商名称【华强电子】已存在"), ex.getMessage());
        assertTrue(ex.getMessage().contains("SUP-202612-00088"), ex.getMessage());
        assertTrue(ex.getMessage().contains("区分后缀"), ex.getMessage());
        verify(supplierMapper, never()).insert(any(Supplier.class));
        // 查重入参已按 trim 后的名称匹配
        ArgumentCaptor<Wrapper<Supplier>> captor = ArgumentCaptor.forClass(Wrapper.class);
        verify(supplierMapper).selectOne(captor.capture());
        LambdaQueryWrapper<Supplier> wrapper = (LambdaQueryWrapper<Supplier>) captor.getValue();
        // 参数表在生成 SQL 片段时才填充
        assertTrue(wrapper.getSqlSegment().contains("supplier_name"));
        assertTrue(wrapper.getParamNameValuePairs().containsValue("华强电子"));
    }

    @Test
    void updateRejectsRenameToExistingName()
    {
        when(supplierMapper.selectById(5L)).thenReturn(supplier(5L, "SUP-202612-00005", "旧名称"));
        when(supplierMapper.selectOne(any())).thenReturn(supplier(88L, "SUP-202612-00088", "华强电子"));

        Supplier input = new Supplier();
        input.setId(5L);
        input.setSupplierName("华强电子");
        ServiceException ex = assertThrows(ServiceException.class, () -> service.updateSupplier(input));

        assertTrue(ex.getMessage().contains("供应商名称【华强电子】已存在"), ex.getMessage());
        assertTrue(ex.getMessage().contains("SUP-202612-00088"), ex.getMessage());
        verify(supplierMapper, never()).updateById(any(Supplier.class));
    }

    @Test
    void updateAllowsUnchangedOwnName()
    {
        when(supplierMapper.selectById(5L)).thenReturn(supplier(5L, "SUP-202612-00005", "华强电子"));
        when(supplierMapper.updateById(any(Supplier.class))).thenReturn(1);

        Supplier input = new Supplier();
        input.setId(5L);
        input.setSupplierName(" 华强电子 ");
        assertEquals(1, service.updateSupplier(input));

        // 名称未变化：不触发查重，避免历史重名组内改其他字段被误拦
        verify(supplierMapper, never()).selectOne(any());
        ArgumentCaptor<Supplier> captor = ArgumentCaptor.forClass(Supplier.class);
        verify(supplierMapper).updateById(captor.capture());
        assertEquals("华强电子", captor.getValue().getSupplierName());
    }

    @Test
    void insertWithUniqueNameSaves()
    {
        when(supplierMapper.selectOne(any())).thenReturn(null);
        when(businessCodeService.generate("SUPPLIER")).thenReturn("SUP-202612-00001");
        when(supplierMapper.insert(any(Supplier.class))).thenReturn(1);

        Supplier input = new Supplier();
        input.setSupplierName("  新供应商 ");
        assertEquals(1, service.insertSupplier(input));

        ArgumentCaptor<Supplier> captor = ArgumentCaptor.forClass(Supplier.class);
        verify(supplierMapper).insert(captor.capture());
        assertEquals("新供应商", captor.getValue().getSupplierName());
        assertEquals("SUP-202612-00001", captor.getValue().getSupplierCode());
        assertEquals("0", captor.getValue().getStatus());
    }
}
