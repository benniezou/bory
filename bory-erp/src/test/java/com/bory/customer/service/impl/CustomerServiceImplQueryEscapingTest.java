package com.bory.customer.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import com.bory.customer.domain.Customer;
import com.bory.customer.mapper.CustomerMapper;
import com.bory.customer.support.CustomerDataScopeTestSupport;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * 客户查询 LIKE 通配符转义与参数长度上限
 */
class CustomerServiceImplQueryEscapingTest
{
    private CustomerMapper customerMapper;

    private CustomerServiceImpl service;

    @BeforeEach
    void setUp()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, Customer.class);
        SecurityContextHolder.clearContext();
        customerMapper = mock(CustomerMapper.class);
        service = new CustomerServiceImpl();
        CustomerDataScopeTestSupport.inject(service, "customerMapper", customerMapper);
    }

    @AfterEach
    void tearDown()
    {
        SecurityContextHolder.clearContext();
    }

    @Test
    void customerListEscapesWildcardsWithParameterizedApply()
    {
        when(customerMapper.selectList(any())).thenReturn(List.of());
        Customer query = new Customer();
        query.setCustomerCode("C%_\\");
        query.setCustomerName("A%B_C\\D");
        query.setShortName("S_T");
        query.setCreditCode("91%");
        query.setIndustry("M\\N");

        service.selectCustomerList(query);

        LambdaQueryWrapper<Customer> wrapper = captureWrapper();
        String sql = wrapper.getSqlSegment();
        assertEquals(5, countOccurrences(sql, "ESCAPE '\\\\'"), "五个模糊条件都应带显式 ESCAPE：" + sql);
        assertTrue(sql.contains("customer_code LIKE #{ew.paramNameValuePairs."), sql);
        assertTrue(sql.contains("customer_name LIKE #{ew.paramNameValuePairs."), sql);
        assertTrue(sql.contains("short_name LIKE #{ew.paramNameValuePairs."), sql);
        assertTrue(sql.contains("credit_code LIKE #{ew.paramNameValuePairs."), sql);
        assertTrue(sql.contains("industry LIKE #{ew.paramNameValuePairs."), sql);
        assertFalse(sql.contains("A%B_C\\D"), "用户输入不得拼入 SQL 文本：" + sql);

        assertTrue(wrapper.getParamNameValuePairs().containsValue("C\\%\\_\\\\%"),
                "客户编码应前缀匹配且转义通配符：" + wrapper.getParamNameValuePairs());
        assertTrue(wrapper.getParamNameValuePairs().containsValue("%A\\%B\\_C\\\\D%"),
                "客户名称应包含匹配且转义通配符：" + wrapper.getParamNameValuePairs());
        assertTrue(wrapper.getParamNameValuePairs().containsValue("%S\\_T%"),
                "简称应包含匹配且转义下划线：" + wrapper.getParamNameValuePairs());
        assertTrue(wrapper.getParamNameValuePairs().containsValue("91\\%%"),
                "信用代码应前缀匹配且转义百分号：" + wrapper.getParamNameValuePairs());
        assertTrue(wrapper.getParamNameValuePairs().containsValue("%M\\\\N%"),
                "行业应包含匹配且转义反斜杠：" + wrapper.getParamNameValuePairs());
    }

    @Test
    void customerListKeepsPrefixAndContainsSemanticsForNormalValues()
    {
        when(customerMapper.selectList(any())).thenReturn(List.of());
        Customer query = new Customer();
        query.setCustomerCode("C001");
        query.setCustomerName("华为");
        query.setShortName("HW");
        query.setCreditCode("9144");
        query.setIndustry("制造");

        service.selectCustomerList(query);

        LambdaQueryWrapper<Customer> wrapper = captureWrapper();
        String sql = wrapper.getSqlSegment();
        assertEquals(5, countOccurrences(sql, "ESCAPE '\\\\'"), sql);
        assertTrue(wrapper.getParamNameValuePairs().containsValue("C001%"),
                "客户编码应前缀匹配：" + wrapper.getParamNameValuePairs());
        assertTrue(wrapper.getParamNameValuePairs().containsValue("9144%"),
                "信用代码应前缀匹配：" + wrapper.getParamNameValuePairs());
        assertTrue(wrapper.getParamNameValuePairs().containsValue("%华为%"),
                "客户名称应包含匹配：" + wrapper.getParamNameValuePairs());
        assertTrue(wrapper.getParamNameValuePairs().containsValue("%HW%"),
                "简称应包含匹配：" + wrapper.getParamNameValuePairs());
        assertTrue(wrapper.getParamNameValuePairs().containsValue("%制造%"),
                "行业应包含匹配：" + wrapper.getParamNameValuePairs());
        assertFalse(wrapper.getParamNameValuePairs().containsValue("C001"));
        assertFalse(wrapper.getParamNameValuePairs().containsValue("%C001%"));
    }

    @Test
    void customerOptionsEscapesWildcardsAndKeepsPrefixContainsSemantics()
    {
        when(customerMapper.selectList(any())).thenReturn(List.of());
        Customer query = new Customer();
        query.setCustomerCode("C%");
        query.setCustomerName("A_B");
        query.setShortName("S\\T");

        service.selectCustomerOptions(query);

        LambdaQueryWrapper<Customer> wrapper = captureWrapper();
        String sql = wrapper.getSqlSegment();
        assertEquals(3, countOccurrences(sql, "ESCAPE '\\\\'"), sql);
        assertTrue(sql.contains("LIMIT 200"), "选项查询上限保持不变：" + sql);
        assertTrue(wrapper.getParamNameValuePairs().containsValue("C\\%%"),
                "客户编码选项应前缀匹配：" + wrapper.getParamNameValuePairs());
        assertTrue(wrapper.getParamNameValuePairs().containsValue("%A\\_B%"),
                "客户名称选项应包含匹配：" + wrapper.getParamNameValuePairs());
        assertTrue(wrapper.getParamNameValuePairs().containsValue("%S\\\\T%"),
                "简称选项应包含匹配：" + wrapper.getParamNameValuePairs());
    }

    @Test
    void customerListRejectsOverlongQueryConditions()
    {
        Customer overlongCode = new Customer();
        overlongCode.setCustomerCode("C".repeat(65));
        assertEquals("客户编码查询条件过长，长度不能超过64个字符",
                assertThrows(ServiceException.class, () -> service.selectCustomerList(overlongCode)).getMessage());

        Customer overlongName = new Customer();
        overlongName.setCustomerName("名".repeat(129));
        assertEquals("客户全称查询条件过长，长度不能超过128个字符",
                assertThrows(ServiceException.class, () -> service.selectCustomerList(overlongName)).getMessage());

        Customer overlongShortName = new Customer();
        overlongShortName.setShortName("S".repeat(65));
        assertEquals("客户简称查询条件过长，长度不能超过64个字符",
                assertThrows(ServiceException.class, () -> service.selectCustomerList(overlongShortName)).getMessage());

        Customer overlongCreditCode = new Customer();
        overlongCreditCode.setCreditCode("9".repeat(65));
        assertEquals("统一社会信用代码查询条件过长，长度不能超过64个字符",
                assertThrows(ServiceException.class, () -> service.selectCustomerList(overlongCreditCode)).getMessage());

        Customer overlongIndustry = new Customer();
        overlongIndustry.setIndustry("行".repeat(65));
        assertEquals("所属行业查询条件过长，长度不能超过64个字符",
                assertThrows(ServiceException.class, () -> service.selectCustomerList(overlongIndustry)).getMessage());

        verifyNoInteractions(customerMapper);
    }

    @Test
    void customerOptionsRejectOverlongQueryConditions()
    {
        Customer overlongCode = new Customer();
        overlongCode.setCustomerCode("C".repeat(65));
        assertEquals("客户编码查询条件过长，长度不能超过64个字符",
                assertThrows(ServiceException.class, () -> service.selectCustomerOptions(overlongCode)).getMessage());

        Customer overlongName = new Customer();
        overlongName.setCustomerName("名".repeat(129));
        assertEquals("客户全称查询条件过长，长度不能超过128个字符",
                assertThrows(ServiceException.class, () -> service.selectCustomerOptions(overlongName)).getMessage());

        Customer overlongShortName = new Customer();
        overlongShortName.setShortName("S".repeat(65));
        assertEquals("客户简称查询条件过长，长度不能超过64个字符",
                assertThrows(ServiceException.class, () -> service.selectCustomerOptions(overlongShortName)).getMessage());

        verifyNoInteractions(customerMapper);
    }

    @Test
    void customerQueryAtLengthLimitIsAccepted()
    {
        when(customerMapper.selectList(any())).thenReturn(List.of());
        Customer query = new Customer();
        query.setCustomerCode("C".repeat(64));
        query.setCustomerName("名".repeat(128));
        query.setShortName("S".repeat(64));
        query.setCreditCode("9".repeat(64));
        query.setIndustry("行".repeat(64));

        service.selectCustomerList(query);

        LambdaQueryWrapper<Customer> wrapper = captureWrapper();
        String sql = wrapper.getSqlSegment();
        assertEquals(5, countOccurrences(sql, "ESCAPE '\\\\'"), sql);
        assertTrue(wrapper.getParamNameValuePairs().containsValue("C".repeat(64) + "%"));
        assertTrue(wrapper.getParamNameValuePairs().containsValue("%" + "名".repeat(128) + "%"));
    }

    @Test
    void blankCustomerQueryConditionsDoNotAppendLikePredicates()
    {
        when(customerMapper.selectList(any())).thenReturn(List.of());
        Customer blank = new Customer();
        blank.setCustomerCode("   ");
        blank.setCustomerName("\t ");
        blank.setShortName(" \n ");
        blank.setCreditCode(" ");
        blank.setIndustry("  ");

        service.selectCustomerList(blank);
        service.selectCustomerList(new Customer());
        service.selectCustomerOptions(blank);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<LambdaQueryWrapper<Customer>> captor = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(customerMapper, times(3)).selectList(captor.capture());
        List<LambdaQueryWrapper<Customer>> wrappers = captor.getAllValues();
        for (LambdaQueryWrapper<Customer> wrapper : wrappers)
        {
            String sql = wrapper.getSqlSegment();
            assertFalse(sql.contains("LIKE"), "空白查询条件不应附加模糊匹配：" + sql);
            assertFalse(sql.contains("ESCAPE"), "空白查询条件不应附加 ESCAPE：" + sql);
        }
        assertTrue(wrappers.get(0).getParamNameValuePairs().isEmpty());
        assertTrue(wrappers.get(1).getParamNameValuePairs().isEmpty());
        // 选项查询仅保留原有客户状态条件
        assertEquals(1, wrappers.get(2).getParamNameValuePairs().size());
        assertTrue(wrappers.get(2).getParamNameValuePairs().containsValue("0"));
    }

    private LambdaQueryWrapper<Customer> captureWrapper()
    {
        @SuppressWarnings("unchecked")
        ArgumentCaptor<LambdaQueryWrapper<Customer>> captor = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(customerMapper).selectList(captor.capture());
        return captor.getValue();
    }

    private static int countOccurrences(String text, String target)
    {
        int count = 0;
        int index = 0;
        while ((index = text.indexOf(target, index)) >= 0)
        {
            count++;
            index += target.length();
        }
        return count;
    }
}
