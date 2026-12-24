package com.bory.scm.supplier.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Set;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.core.domain.entity.User;
import com.bory.common.core.domain.model.LoginUser;
import com.bory.scm.supplier.domain.SupplierContact;
import com.bory.scm.supplier.mapper.SupplierContactMapper;
import com.bory.scm.supplier.mapper.SupplierMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * BORY-12-0363：列表/详情默认脱敏手机号与邮箱；编辑时前端回传的掩码值
 * 不得覆盖库中真实值，真实新值照常写入。
 */
class SupplierContactServiceImplMaskTest
{
    private SupplierContactMapper contactMapper;

    private SupplierContactServiceImpl service;

    @BeforeEach
    void setUp()
    {
        // LambdaQueryWrapper 的列名解析依赖表元数据，先注册实体
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, SupplierContact.class);
        contactMapper = mock(SupplierContactMapper.class);
        service = new SupplierContactServiceImpl();
        inject("contactMapper", contactMapper);
        inject("supplierMapper", mock(SupplierMapper.class));
        loginAs(99L);
    }

    @AfterEach
    void tearDown()
    {
        SecurityContextHolder.clearContext();
    }

    @Test
    void listMasksMobileAndEmailByDefault()
    {
        when(contactMapper.selectList(any()))
                .thenReturn(List.of(contact(7L, "13812348000", "buyer@example.com")));

        List<SupplierContact> rows = service.selectContactListBySupplierId(5L, false);

        assertEquals("138****8000", rows.get(0).getMobile());
        assertEquals("bu***@example.com", rows.get(0).getEmail());
    }

    @Test
    void listKeepsPlaintextWhenUnmaskRequested()
    {
        when(contactMapper.selectList(any()))
                .thenReturn(List.of(contact(7L, "13812348000", "buyer@example.com")));

        List<SupplierContact> rows = service.selectContactListBySupplierId(5L, true);

        assertEquals("13812348000", rows.get(0).getMobile());
        assertEquals("buyer@example.com", rows.get(0).getEmail());
    }

    @Test
    void detailMasksByDefaultAndPassesThroughWhenUnmasked()
    {
        when(contactMapper.selectById(7L)).thenReturn(contact(7L, "13812348000", "buyer@example.com"));
        when(contactMapper.selectById(8L)).thenReturn(contact(8L, "13812348000", "buyer@example.com"));

        assertEquals("138****8000", service.selectContactById(7L, false).getMobile());
        assertEquals("bu***@example.com", service.selectContactById(7L, false).getEmail());
        assertEquals("13812348000", service.selectContactById(8L, true).getMobile());
        assertNull(service.selectContactById(9L, false));
    }

    @Test
    void updateIgnoresMaskedEchoFromListOrDetail()
    {
        when(contactMapper.selectById(7L)).thenReturn(contact(7L, "13812348000", "buyer@example.com"));
        when(contactMapper.updateById(any(SupplierContact.class))).thenReturn(1);

        SupplierContact submit = new SupplierContact();
        submit.setId(7L);
        submit.setContactName("张三");
        submit.setMobile("138****8000");
        submit.setEmail("bu***@example.com");

        assertEquals(1, service.updateContact(submit));

        ArgumentCaptor<SupplierContact> captor = ArgumentCaptor.forClass(SupplierContact.class);
        verify(contactMapper).updateById(captor.capture());
        assertNull(captor.getValue().getMobile(), "掩码回传不得覆盖真实手机号");
        assertNull(captor.getValue().getEmail(), "掩码回传不得覆盖真实邮箱");
    }

    @Test
    void updateWritesRealNewValues()
    {
        when(contactMapper.selectById(7L)).thenReturn(contact(7L, "13812348000", "buyer@example.com"));
        when(contactMapper.updateById(any(SupplierContact.class))).thenReturn(1);

        SupplierContact submit = new SupplierContact();
        submit.setId(7L);
        submit.setContactName("张三");
        submit.setMobile("13900001111");
        submit.setEmail("new@example.com");

        assertEquals(1, service.updateContact(submit));

        ArgumentCaptor<SupplierContact> captor = ArgumentCaptor.forClass(SupplierContact.class);
        verify(contactMapper).updateById(captor.capture());
        assertEquals("13900001111", captor.getValue().getMobile());
        assertEquals("new@example.com", captor.getValue().getEmail());
    }

    private SupplierContact contact(Long id, String mobile, String email)
    {
        SupplierContact contact = new SupplierContact();
        contact.setId(id);
        contact.setSupplierId(5L);
        contact.setContactName("联系人" + id);
        contact.setContactStatus("0");
        contact.setIsPrimary(0);
        contact.setMobile(mobile);
        contact.setEmail(email);
        return contact;
    }

    private void inject(String field, Object value)
    {
        try
        {
            Field f = SupplierContactServiceImpl.class.getDeclaredField(field);
            f.setAccessible(true);
            f.set(service, value);
        }
        catch (ReflectiveOperationException e)
        {
            throw new IllegalStateException(e);
        }
    }

    private void loginAs(long userId)
    {
        User user = new User();
        user.setUserId(userId);
        user.setUserName("operator" + userId);
        user.setCnName("操作员");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(new LoginUser(userId, 100L, user, Set.of()), null));
    }
}
