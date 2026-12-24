package com.bory.customer.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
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
import com.bory.common.exception.ServiceException;
import com.bory.customer.domain.CustomerContact;
import com.bory.customer.mapper.CustomerContactMapper;
import com.bory.customer.mapper.CustomerMapper;
import com.bory.customer.service.ICustomerChangeLogService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * P4-027：客户联系人编辑为部分更新接口（不触发 bean @Valid），
 * email 格式/长度与 isDefault/status 枚举须在服务层兜底校验；
 * 未提交字段（null）保持原值语义不受影响。
 */
class CustomerContactServiceImplUpdateValidationTest
{
    private CustomerContactMapper contactMapper;

    private CustomerContactServiceImpl service;

    @BeforeEach
    void setUp()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, CustomerContact.class);
        contactMapper = mock(CustomerContactMapper.class);
        service = new CustomerContactServiceImpl();
        inject("contactMapper", contactMapper);
        inject("customerMapper", mock(CustomerMapper.class));
        inject("changeLogService", mock(ICustomerChangeLogService.class));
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
        CustomerContact submit = submit();
        submit.setEmail("not-an-email");

        ServiceException e = assertThrows(ServiceException.class, () -> service.updateContact(submit));
        assertTrue(e.getMessage().contains("邮箱格式不正确"));
    }

    @Test
    void updateRejectsOverlongEmail()
    {
        when(contactMapper.selectById(7L)).thenReturn(existing());
        CustomerContact submit = submit();
        submit.setEmail("a".repeat(120) + "@example.com");

        ServiceException e = assertThrows(ServiceException.class, () -> service.updateContact(submit));
        assertTrue(e.getMessage().contains("邮箱长度不能超过128个字符"));
    }

    @Test
    void updateRejectsIllegalIsDefault()
    {
        when(contactMapper.selectById(7L)).thenReturn(existing());
        CustomerContact submit = submit();
        submit.setIsDefault("9");

        ServiceException e = assertThrows(ServiceException.class, () -> service.updateContact(submit));
        assertTrue(e.getMessage().contains("首要联系人"));
    }

    @Test
    void updateRejectsIllegalStatus()
    {
        when(contactMapper.selectById(7L)).thenReturn(existing());
        CustomerContact submit = submit();
        submit.setStatus("9");

        ServiceException e = assertThrows(ServiceException.class, () -> service.updateContact(submit));
        assertTrue(e.getMessage().contains("联系人状态"));
    }

    @Test
    void updateAcceptsLegalPayload()
    {
        when(contactMapper.selectById(7L)).thenReturn(existing());
        when(contactMapper.updateById(any(CustomerContact.class))).thenReturn(1);
        CustomerContact submit = submit();
        submit.setEmail("new@example.com");
        submit.setIsDefault("0");
        submit.setStatus("1");

        assertEquals(1, service.updateContact(submit));
    }

    @Test
    void listMasksMobileAndEmailByDefault()
    {
        when(contactMapper.selectList(any())).thenReturn(List.of(existing()));

        List<CustomerContact> rows = service.selectContactListByCustomerId(5L, false);

        assertEquals("138****8000", rows.get(0).getMobile());
        assertEquals("bu***@example.com", rows.get(0).getEmail());
    }

    @Test
    void detailMasksByDefaultAndUnmasksWhenRequested()
    {
        when(contactMapper.selectById(7L)).thenReturn(existing());
        when(contactMapper.selectById(8L)).thenReturn(existing());
        when(contactMapper.selectById(9L)).thenReturn(null);

        CustomerContact masked = service.selectContactById(7L, false);
        assertEquals("138****8000", masked.getMobile());
        assertEquals("bu***@example.com", masked.getEmail());

        CustomerContact plain = service.selectContactById(8L, true);
        assertEquals("13812348000", plain.getMobile());
        assertEquals("buyer@example.com", plain.getEmail());
        assertNull(service.selectContactById(9L, false));
    }

    @Test
    void updateIgnoresMaskedEchoFromListOrDetail()
    {
        when(contactMapper.selectById(7L)).thenReturn(existing());
        when(contactMapper.updateById(any(CustomerContact.class))).thenReturn(1);
        CustomerContact submit = submit();
        submit.setMobile("138****8000");
        submit.setEmail("bu***@example.com");

        assertEquals(1, service.updateContact(submit));

        ArgumentCaptor<CustomerContact> captor = ArgumentCaptor.forClass(CustomerContact.class);
        verify(contactMapper).updateById(captor.capture());
        assertNull(captor.getValue().getMobile());
        assertNull(captor.getValue().getEmail());
    }

    @Test
    void updateWritesRealNewContactValues()
    {
        when(contactMapper.selectById(7L)).thenReturn(existing());
        when(contactMapper.updateById(any(CustomerContact.class))).thenReturn(1);
        CustomerContact submit = submit();
        submit.setMobile("13900001111");
        submit.setEmail("new@example.com");

        assertEquals(1, service.updateContact(submit));

        ArgumentCaptor<CustomerContact> captor = ArgumentCaptor.forClass(CustomerContact.class);
        verify(contactMapper).updateById(captor.capture());
        assertEquals("13900001111", captor.getValue().getMobile());
        assertEquals("new@example.com", captor.getValue().getEmail());
    }

    private CustomerContact existing()
    {
        CustomerContact contact = new CustomerContact();
        contact.setId(7L);
        contact.setCustomerId(5L);
        contact.setContactName("联系人");
        contact.setMobile("13812348000");
        contact.setEmail("buyer@example.com");
        contact.setIsDefault("0");
        contact.setStatus("0");
        return contact;
    }

    private CustomerContact submit()
    {
        CustomerContact contact = new CustomerContact();
        contact.setId(7L);
        contact.setContactName("张三");
        return contact;
    }

    private void inject(String field, Object value)
    {
        try
        {
            Field f = CustomerContactServiceImpl.class.getDeclaredField(field);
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
