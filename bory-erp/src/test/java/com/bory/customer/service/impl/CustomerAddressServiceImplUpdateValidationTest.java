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
import com.bory.customer.domain.CustomerAddress;
import com.bory.customer.mapper.CustomerAddressMapper;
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
 * P4-027：客户地址编辑为部分更新接口（不触发 bean @Valid），
 * status/isDefault 枚举须在服务层兜底校验，非法值不得写入库。
 */
class CustomerAddressServiceImplUpdateValidationTest
{
    private CustomerAddressMapper addressMapper;

    private CustomerAddressServiceImpl service;

    @BeforeEach
    void setUp()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, CustomerAddress.class);
        addressMapper = mock(CustomerAddressMapper.class);
        service = new CustomerAddressServiceImpl();
        inject("addressMapper", addressMapper);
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
    void updateRejectsIllegalStatus()
    {
        when(addressMapper.selectById(7L)).thenReturn(existing());
        CustomerAddress submit = submit();
        submit.setStatus("9");

        ServiceException e = assertThrows(ServiceException.class, () -> service.updateAddress(submit));
        assertTrue(e.getMessage().contains("地址状态"));
    }

    @Test
    void updateRejectsIllegalIsDefault()
    {
        when(addressMapper.selectById(7L)).thenReturn(existing());
        CustomerAddress submit = submit();
        submit.setIsDefault("9");

        ServiceException e = assertThrows(ServiceException.class, () -> service.updateAddress(submit));
        assertTrue(e.getMessage().contains("默认地址"));
    }

    @Test
    void updateAcceptsLegalValues()
    {
        when(addressMapper.selectById(7L)).thenReturn(existing());
        when(addressMapper.updateById(any(CustomerAddress.class))).thenReturn(1);
        CustomerAddress submit = submit();
        submit.setStatus("1");
        submit.setIsDefault("0");

        assertEquals(1, service.updateAddress(submit));
    }

    @Test
    void listMasksReceiverMobileByDefault()
    {
        when(addressMapper.selectList(any())).thenReturn(List.of(existing()));

        List<CustomerAddress> rows = service.selectAddressListByCustomerId(5L, false);

        assertEquals("138****8000", rows.get(0).getReceiverMobile());
    }

    @Test
    void detailMasksByDefaultAndUnmasksWhenRequested()
    {
        when(addressMapper.selectById(7L)).thenReturn(existing());
        when(addressMapper.selectById(8L)).thenReturn(existing());
        when(addressMapper.selectById(9L)).thenReturn(null);

        assertEquals("138****8000", service.selectAddressById(7L, false).getReceiverMobile());
        assertEquals("13812348000", service.selectAddressById(8L, true).getReceiverMobile());
        assertNull(service.selectAddressById(9L, false));
    }

    @Test
    void updateIgnoresMaskedEchoFromListOrDetail()
    {
        when(addressMapper.selectById(7L)).thenReturn(existing());
        when(addressMapper.updateById(any(CustomerAddress.class))).thenReturn(1);
        CustomerAddress submit = submit();
        submit.setReceiverMobile("138****8000");

        assertEquals(1, service.updateAddress(submit));

        ArgumentCaptor<CustomerAddress> captor = ArgumentCaptor.forClass(CustomerAddress.class);
        verify(addressMapper).updateById(captor.capture());
        assertNull(captor.getValue().getReceiverMobile());
    }

    @Test
    void updateWritesRealNewReceiverMobile()
    {
        when(addressMapper.selectById(7L)).thenReturn(existing());
        when(addressMapper.updateById(any(CustomerAddress.class))).thenReturn(1);
        CustomerAddress submit = submit();
        submit.setReceiverMobile("13900001111");

        assertEquals(1, service.updateAddress(submit));

        ArgumentCaptor<CustomerAddress> captor = ArgumentCaptor.forClass(CustomerAddress.class);
        verify(addressMapper).updateById(captor.capture());
        assertEquals("13900001111", captor.getValue().getReceiverMobile());
    }

    private CustomerAddress existing()
    {
        CustomerAddress address = new CustomerAddress();
        address.setId(7L);
        address.setCustomerId(5L);
        address.setAddressType("1");
        address.setReceiverName("张三");
        address.setReceiverMobile("13812348000");
        address.setDetailAddress("某市某区某路1号");
        address.setIsDefault("0");
        address.setStatus("0");
        return address;
    }

    private CustomerAddress submit()
    {
        CustomerAddress address = new CustomerAddress();
        address.setId(7L);
        address.setReceiverName("李四");
        return address;
    }

    private void inject(String field, Object value)
    {
        try
        {
            Field f = CustomerAddressServiceImpl.class.getDeclaredField(field);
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
