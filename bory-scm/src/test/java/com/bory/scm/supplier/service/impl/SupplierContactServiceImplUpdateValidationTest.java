package com.bory.scm.supplier.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.util.Set;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.core.domain.entity.User;
import com.bory.common.core.domain.model.LoginUser;
import com.bory.common.exception.ServiceException;
import com.bory.scm.supplier.domain.SupplierContact;
import com.bory.scm.supplier.mapper.SupplierContactMapper;
import com.bory.scm.supplier.mapper.SupplierMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * P4-027：联系人编辑为部分更新接口（不触发 bean @Valid），
 * email 的格式与长度须在服务层对显式提交值兜底校验；空串=清空不拦截。
 */
class SupplierContactServiceImplUpdateValidationTest
{
    private SupplierContactMapper contactMapper;

    private SupplierContactServiceImpl service;

    @BeforeEach
    void setUp()
    {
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
    void updateRejectsMalformedEmail()
    {
        when(contactMapper.selectById(7L)).thenReturn(existing());
        when(contactMapper.updateById(any(SupplierContact.class))).thenReturn(1);

        SupplierContact submit = submit("not-an-email");

        ServiceException e = assertThrows(ServiceException.class, () -> service.updateContact(submit));
        assertTrue(e.getMessage().contains("邮箱格式不正确"));
    }

    @Test
    void updateRejectsOverlongEmail()
    {
        when(contactMapper.selectById(7L)).thenReturn(existing());
        when(contactMapper.updateById(any(SupplierContact.class))).thenReturn(1);

        SupplierContact submit = submit("a".repeat(112) + "@example.com");

        ServiceException e = assertThrows(ServiceException.class, () -> service.updateContact(submit));
        assertTrue(e.getMessage().contains("邮箱长度不能超过120个字符"));
    }

    @Test
    void updateAcceptsValidEmailAndBlankClear()
    {
        when(contactMapper.selectById(7L)).thenReturn(existing());
        when(contactMapper.updateById(any(SupplierContact.class))).thenReturn(1);

        assertEquals(1, service.updateContact(submit("new@example.com")));
        assertEquals(1, service.updateContact(submit("")), "空串意图是清空，不应被格式校验拦截");
        verify(contactMapper, org.mockito.Mockito.times(2)).updateById(any(SupplierContact.class));
    }

    private SupplierContact existing()
    {
        SupplierContact contact = new SupplierContact();
        contact.setId(7L);
        contact.setSupplierId(5L);
        contact.setContactName("联系人");
        contact.setContactStatus("0");
        contact.setIsPrimary(0);
        contact.setMobile("13812348000");
        contact.setEmail("buyer@example.com");
        return contact;
    }

    private SupplierContact submit(String email)
    {
        SupplierContact contact = new SupplierContact();
        contact.setId(7L);
        contact.setContactName("张三");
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
