package com.bory.customer.contract.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.customer.contract.domain.CustomerContract;
import com.bory.customer.contract.mapper.CustomerContractMapper;
import com.bory.customer.support.CustomerDataScopeTestSupport;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/**
 * 客户合约分页查询 LIKE 通配符转义与参数长度上限
 */
class CustomerContractServiceImplQueryTest
{
    private CustomerContractMapper contractMapper;

    private CustomerContractServiceImpl service;

    @BeforeEach
    void setUp()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, CustomerContract.class);
        contractMapper = mock(CustomerContractMapper.class);
        // 列表查询前置的过期刷新会先查一次待过期合约，默认返回空集合
        when(contractMapper.selectList(any())).thenReturn(List.of());
        service = new CustomerContractServiceImpl();
        CustomerDataScopeTestSupport.inject(service, "contractMapper", contractMapper);
    }

    @Test
    void contractPageEscapesWildcardsWithParameterizedApply()
    {
        CustomerContract query = new CustomerContract();
        query.setSystemCode("CC%_\\");
        query.setContractNo("HT_%");
        query.setCustomerName("客%户_\\");
        Page<CustomerContract> page = new Page<>(1, 10);
        when(contractMapper.selectPage(any(), any())).thenReturn(page);

        service.selectContractPage(page, query);

        LambdaQueryWrapper<CustomerContract> wrapper = captureWrapper();
        String sql = wrapper.getSqlSegment();
        verify(contractMapper).selectList(any());
        assertEquals(3, countOccurrences(sql, "ESCAPE '\\\\'"), "三个模糊条件都应带显式 ESCAPE：" + sql);
        assertTrue(sql.contains("system_code LIKE #{ew.paramNameValuePairs."), sql);
        assertTrue(sql.contains("contract_no LIKE #{ew.paramNameValuePairs."), sql);
        assertTrue(sql.contains("customer_name LIKE #{ew.paramNameValuePairs."), sql);
        assertFalse(sql.contains("客%户_\\"), "用户输入不得拼入 SQL 文本：" + sql);
        assertTrue(wrapper.getParamNameValuePairs().containsValue("CC\\%\\_\\\\%"),
                "系统合约号应前缀匹配且转义通配符：" + wrapper.getParamNameValuePairs());
        assertTrue(wrapper.getParamNameValuePairs().containsValue("HT\\_\\%%"),
                "合同编号应前缀匹配且转义通配符：" + wrapper.getParamNameValuePairs());
        assertTrue(wrapper.getParamNameValuePairs().containsValue("%客\\%户\\_\\\\%"),
                "客户名称应包含匹配且转义通配符：" + wrapper.getParamNameValuePairs());
    }

    @Test
    void contractPagePlainQueryKeepsPrefixAndContainsSemantics()
    {
        CustomerContract query = new CustomerContract();
        query.setSystemCode("CC-2026");
        query.setContractNo("HT-001");
        query.setCustomerName("华为");
        Page<CustomerContract> page = new Page<>(1, 10);
        when(contractMapper.selectPage(any(), any())).thenReturn(page);

        service.selectContractPage(page, query);

        LambdaQueryWrapper<CustomerContract> wrapper = captureWrapper();
        String sql = wrapper.getSqlSegment();
        assertEquals(3, countOccurrences(sql, "ESCAPE '\\\\'"), sql);
        assertTrue(wrapper.getParamNameValuePairs().containsValue("CC-2026%"),
                "系统合约号应前缀匹配：" + wrapper.getParamNameValuePairs());
        assertTrue(wrapper.getParamNameValuePairs().containsValue("HT-001%"),
                "合同编号应前缀匹配：" + wrapper.getParamNameValuePairs());
        assertTrue(wrapper.getParamNameValuePairs().containsValue("%华为%"),
                "客户名称应包含匹配：" + wrapper.getParamNameValuePairs());
        assertFalse(wrapper.getParamNameValuePairs().containsValue("%CC-2026%"));
        assertFalse(wrapper.getParamNameValuePairs().containsValue("%HT-001%"));
    }

    @Test
    void contractPageRejectsOverlongQueryConditions()
    {
        Page<CustomerContract> page = new Page<>(1, 10);

        CustomerContract overlongSystemCode = new CustomerContract();
        overlongSystemCode.setSystemCode("S".repeat(49));
        assertEquals("合约流水号查询条件过长，长度不能超过48个字符",
                assertThrows(ServiceException.class,
                        () -> service.selectContractPage(page, overlongSystemCode)).getMessage());

        CustomerContract overlongContractNo = new CustomerContract();
        overlongContractNo.setContractNo("H".repeat(65));
        assertEquals("合同编号查询条件过长，长度不能超过64个字符",
                assertThrows(ServiceException.class,
                        () -> service.selectContractPage(page, overlongContractNo)).getMessage());

        CustomerContract overlongCustomerName = new CustomerContract();
        overlongCustomerName.setCustomerName("客".repeat(129));
        assertEquals("客户名称查询条件过长，长度不能超过128个字符",
                assertThrows(ServiceException.class,
                        () -> service.selectContractPage(page, overlongCustomerName)).getMessage());

        verify(contractMapper, never()).selectPage(any(), any());
    }

    @Test
    void contractPageAcceptsQueryAtLengthLimit()
    {
        Page<CustomerContract> page = new Page<>(1, 10);
        when(contractMapper.selectPage(any(), any())).thenReturn(page);
        String systemCode = "S".repeat(48);
        String contractNo = "H".repeat(64);
        String customerName = "客".repeat(128);
        CustomerContract query = new CustomerContract();
        query.setSystemCode(systemCode);
        query.setContractNo(contractNo);
        query.setCustomerName(customerName);

        service.selectContractPage(page, query);

        LambdaQueryWrapper<CustomerContract> wrapper = captureWrapper();
        String sql = wrapper.getSqlSegment();
        assertEquals(3, countOccurrences(sql, "ESCAPE '\\\\'"), sql);
        assertTrue(wrapper.getParamNameValuePairs().containsValue(systemCode + "%"));
        assertTrue(wrapper.getParamNameValuePairs().containsValue(contractNo + "%"));
        assertTrue(wrapper.getParamNameValuePairs().containsValue("%" + customerName + "%"));
    }

    @Test
    void contractPageBlankQueryConditionsDoNotAppendLikePredicates()
    {
        Page<CustomerContract> page = new Page<>(1, 10);
        when(contractMapper.selectPage(any(), any())).thenReturn(page);
        CustomerContract blank = new CustomerContract();
        blank.setSystemCode("  ");
        blank.setContractNo("\t ");
        blank.setCustomerName(" \n ");
        blank.setContractStatus("  ");

        service.selectContractPage(page, blank);
        service.selectContractPage(page, null);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<LambdaQueryWrapper<CustomerContract>> captor = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(contractMapper, times(2)).selectPage(any(), captor.capture());
        for (LambdaQueryWrapper<CustomerContract> wrapper : captor.getAllValues())
        {
            String sql = wrapper.getSqlSegment();
            assertFalse(sql.contains("LIKE"), "空白查询条件不应附加模糊匹配：" + sql);
            assertFalse(sql.contains("ESCAPE"), "空白查询条件不应附加 ESCAPE：" + sql);
            assertTrue(wrapper.getParamNameValuePairs().isEmpty(),
                    "空白查询条件不应产生额外参数：" + wrapper.getParamNameValuePairs());
        }
    }

    private LambdaQueryWrapper<CustomerContract> captureWrapper()
    {
        @SuppressWarnings("unchecked")
        ArgumentCaptor<LambdaQueryWrapper<CustomerContract>> captor = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(contractMapper).selectPage(any(), captor.capture());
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
