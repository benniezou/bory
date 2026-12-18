package com.bory.web.controller.customer.info;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bory.customer.domain.Customer;
import com.bory.customer.service.ICustomerService;
import com.bory.framework.web.exception.GlobalExceptionHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class CustomerWriteEndpointValidationTest
{
    private ICustomerService customerService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp()
    {
        customerService = mock(ICustomerService.class);
        CustomerController controller = new CustomerController();
        ReflectionTestUtils.setField(controller, "customerService", customerService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("edit 拦截越界税率且不触达服务")
    void editRejectsInvalidTaxRateBeforeService() throws Exception
    {
        mockMvc.perform(put("/customer/info")
                        .contentType("application/json")
                        .content("{\"id\":1,\"taxRate\":200}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.msg").value("默认税率不能超过100"));

        verify(customerService, never()).updateCustomer(any(Customer.class));
    }

    @Test
    @DisplayName("edit 允许不带 customerName 的部分字段更新")
    void editAllowsPartialPayloadWithoutCustomerName() throws Exception
    {
        when(customerService.updateCustomer(any(Customer.class))).thenReturn(1);

        mockMvc.perform(put("/customer/info")
                        .contentType("application/json")
                        .content("{\"id\":1,\"shortName\":\"简称\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        verify(customerService).updateCustomer(any(Customer.class));
    }

    @Test
    @DisplayName("edit 显式提交空白 customerName 时拦截")
    void editRejectsExplicitBlankCustomerName() throws Exception
    {
        mockMvc.perform(put("/customer/info")
                        .contentType("application/json")
                        .content("{\"id\":1,\"customerName\":\"   \"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.msg").value("客户全称不能为空"));

        verify(customerService, never()).updateCustomer(any(Customer.class));
    }

    @Test
    @DisplayName("edit 缺少主键时拦截")
    void editRejectsMissingId() throws Exception
    {
        mockMvc.perform(put("/customer/info")
                        .contentType("application/json")
                        .content("{\"shortName\":\"简称\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.msg").value("客户ID不能为空"));

        verify(customerService, never()).updateCustomer(any(Customer.class));
    }

    @Test
    @DisplayName("changeStatus 缺少状态时拦截")
    void changeStatusRejectsMissingStatus() throws Exception
    {
        mockMvc.perform(put("/customer/info/changeStatus")
                        .contentType("application/json")
                        .content("{\"id\":1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.msg").value("客户状态不能为空"));

        verify(customerService, never()).changeStatus(any(Customer.class));
    }

    @Test
    @DisplayName("changeStatus 拦截非法状态值")
    void changeStatusRejectsInvalidStatus() throws Exception
    {
        mockMvc.perform(put("/customer/info/changeStatus")
                        .contentType("application/json")
                        .content("{\"id\":1,\"status\":\"9\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.msg").value("客户状态只能是0（正常）、1（冻结）或2（流失）"));

        verify(customerService, never()).changeStatus(any(Customer.class));
    }

    @Test
    @DisplayName("changeStatus 合法请求正常委托服务")
    void changeStatusDelegatesValidPayload() throws Exception
    {
        when(customerService.changeStatus(any(Customer.class))).thenReturn(1);

        mockMvc.perform(put("/customer/info/changeStatus")
                        .contentType("application/json")
                        .content("{\"id\":1,\"status\":\"1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        verify(customerService).changeStatus(any(Customer.class));
    }

    @Test
    @DisplayName("transfer 拦截非法归属状态与缺少主键")
    void transferRejectsInvalidPayloads() throws Exception
    {
        mockMvc.perform(put("/customer/info/transfer")
                        .contentType("application/json")
                        .content("{\"id\":1,\"poolStatus\":\"9\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.msg").value("归属状态只能是0（公海池）、1（私海跟进中）或2（已成交）"));

        mockMvc.perform(put("/customer/info/transfer")
                        .contentType("application/json")
                        .content("{\"ownerUserId\":2}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.msg").value("客户ID不能为空"));

        verify(customerService, never()).transferOwner(any(Customer.class));
    }

    @Test
    @DisplayName("transfer 允许仅带主键退回公海池且不要求 customerName")
    void transferAllowsPublicPoolReturn() throws Exception
    {
        when(customerService.transferOwner(any(Customer.class))).thenReturn(1);

        mockMvc.perform(put("/customer/info/transfer")
                        .contentType("application/json")
                        .content("{\"id\":1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        verify(customerService).transferOwner(any(Customer.class));
    }
}
