package com.bory.web.controller.customer.info;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Set;

import com.bory.common.core.domain.entity.User;
import com.bory.common.core.domain.model.LoginUser;
import com.bory.customer.domain.Customer;
import com.bory.customer.domain.CustomerAddress;
import com.bory.customer.domain.CustomerContact;
import com.bory.customer.service.ICustomerAddressService;
import com.bory.customer.service.ICustomerContactService;
import com.bory.customer.service.ICustomerService;
import com.bory.framework.web.exception.GlobalExceptionHandler;
import com.bory.web.core.audit.SensitiveDataAudit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class CustomerWriteEndpointValidationTest
{
    private ICustomerService customerService;

    private ICustomerAddressService addressService;

    private ICustomerContactService contactService;

    private MockMvc mockMvc;

    private MockMvc addressMockMvc;

    private MockMvc contactMockMvc;

    @BeforeEach
    void setUp()
    {
        customerService = mock(ICustomerService.class);
        CustomerController controller = new CustomerController();
        ReflectionTestUtils.setField(controller, "customerService", customerService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        addressService = mock(ICustomerAddressService.class);
        CustomerAddressController addressController = new CustomerAddressController();
        ReflectionTestUtils.setField(addressController, "addressService", addressService);
        ReflectionTestUtils.setField(addressController, "sensitiveDataAudit", mock(SensitiveDataAudit.class));
        addressMockMvc = MockMvcBuilders.standaloneSetup(addressController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        contactService = mock(ICustomerContactService.class);
        CustomerContactController contactController = new CustomerContactController();
        ReflectionTestUtils.setField(contactController, "contactService", contactService);
        ReflectionTestUtils.setField(contactController, "sensitiveDataAudit", mock(SensitiveDataAudit.class));
        contactMockMvc = MockMvcBuilders.standaloneSetup(contactController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @AfterEach
    void tearDown()
    {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("add 携带归属销售员时必须持有分配权限")
    void addWithOwnerRequiresAssignPermission() throws Exception
    {
        loginAs(2L, Set.of("customer:info:add"));

        mockMvc.perform(post("/customer/info")
                        .contentType("application/json")
                        .content("{\"customerName\":\"测试客户\",\"ownerUserId\":2}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(403));

        verify(customerService, never()).insertCustomer(any(Customer.class));
    }

    @Test
    @DisplayName("add 同时具备新增和分配权限时允许指定归属销售员")
    void addWithOwnerAndAssignPermissionDelegates() throws Exception
    {
        loginAs(2L, Set.of("customer:info:add", "customer:info:assign"));
        when(customerService.insertCustomer(any(Customer.class))).thenReturn(1);

        mockMvc.perform(post("/customer/info")
                        .contentType("application/json")
                        .content("{\"customerName\":\"测试客户\",\"ownerUserId\":2}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        verify(customerService).insertCustomer(any(Customer.class));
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

    @Test
    @DisplayName("地址 edit 允许不带必填项的部分字段更新")
    void addressEditAllowsPartialPayloadWithoutRequiredFields() throws Exception
    {
        when(addressService.updateAddress(any(CustomerAddress.class))).thenReturn(1);

        addressMockMvc.perform(put("/customer/address")
                        .contentType("application/json")
                        .content("{\"id\":7,\"province\":\"浙江省\",\"status\":\"1\",\"isDefault\":\"0\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        verify(addressService).updateAddress(any(CustomerAddress.class));
    }

    @Test
    @DisplayName("地址 edit 显式提交空白必填字段时拦截")
    void addressEditRejectsExplicitBlankRequiredFields() throws Exception
    {
        addressMockMvc.perform(put("/customer/address")
                        .contentType("application/json")
                        .content("{\"id\":7,\"receiverName\":\"   \"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.msg").value("收件人不能为空"));

        addressMockMvc.perform(put("/customer/address")
                        .contentType("application/json")
                        .content("{\"id\":7,\"receiverMobile\":\"  \"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.msg").value("收货电话不能为空"));

        addressMockMvc.perform(put("/customer/address")
                        .contentType("application/json")
                        .content("{\"id\":7,\"detailAddress\":\"\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.msg").value("详细地址不能为空"));

        verify(addressService, never()).updateAddress(any(CustomerAddress.class));
    }

    @Test
    @DisplayName("地址 edit 缺少主键时拦截")
    void addressEditRejectsMissingId() throws Exception
    {
        addressMockMvc.perform(put("/customer/address")
                        .contentType("application/json")
                        .content("{\"receiverName\":\"李四\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.msg").value("地址ID不能为空"));

        verify(addressService, never()).updateAddress(any(CustomerAddress.class));
    }

    @Test
    @DisplayName("地址 edit 拦截非法枚举值与超长字段")
    void addressEditRejectsInvalidEnumsAndOverlongFields() throws Exception
    {
        addressMockMvc.perform(put("/customer/address")
                        .contentType("application/json")
                        .content("{\"id\":7,\"status\":\"9\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.msg").value("地址状态只能是0（启用）或1（停用）"));

        addressMockMvc.perform(put("/customer/address")
                        .contentType("application/json")
                        .content("{\"id\":7,\"isDefault\":\"9\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.msg").value("是否默认地址只能是0（否）或1（是）"));

        addressMockMvc.perform(put("/customer/address")
                        .contentType("application/json")
                        .content("{\"id\":7,\"addressType\":\"12\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.msg").value("地址类型长度不能超过1个字符"));

        addressMockMvc.perform(put("/customer/address")
                        .contentType("application/json")
                        .content("{\"id\":7,\"receiverName\":\"" + "甲".repeat(65) + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.msg").value("收件人长度不能超过64个字符"));

        verify(addressService, never()).updateAddress(any(CustomerAddress.class));
    }

    @Test
    @DisplayName("地址 add 仍按完整必填字段校验")
    void addressAddRequiresFullRequiredFields() throws Exception
    {
        addressMockMvc.perform(post("/customer/address")
                        .contentType("application/json")
                        .content("{\"customerId\":5,\"receiverMobile\":\"13800000000\",\"detailAddress\":\"某市某区某路1号\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.msg").value("收件人不能为空"));

        addressMockMvc.perform(post("/customer/address")
                        .contentType("application/json")
                        .content("{\"customerId\":5,\"receiverName\":\"张三\",\"detailAddress\":\"某市某区某路1号\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.msg").value("收货电话不能为空"));

        addressMockMvc.perform(post("/customer/address")
                        .contentType("application/json")
                        .content("{\"customerId\":5,\"receiverName\":\"张三\",\"receiverMobile\":\"13800000000\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.msg").value("详细地址不能为空"));

        verify(addressService, never()).insertAddress(any(CustomerAddress.class));
    }

    @Test
    @DisplayName("地址 add 完整必填且不带主键时允许新增")
    void addressAddAcceptsCompletePayloadWithoutId() throws Exception
    {
        when(addressService.insertAddress(any(CustomerAddress.class))).thenReturn(1);

        addressMockMvc.perform(post("/customer/address")
                        .contentType("application/json")
                        .content("{\"customerId\":5,\"receiverName\":\"张三\",\"receiverMobile\":\"13800000000\",\"detailAddress\":\"某市某区某路1号\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        verify(addressService).insertAddress(any(CustomerAddress.class));
    }

    @Test
    @DisplayName("联系人 edit 允许不带必填项的部分字段更新")
    void contactEditAllowsPartialPayloadWithoutRequiredFields() throws Exception
    {
        when(contactService.updateContact(any(CustomerContact.class))).thenReturn(1);

        contactMockMvc.perform(put("/customer/contact")
                        .contentType("application/json")
                        .content("{\"id\":9,\"department\":\"采购部\",\"email\":\"buyer@example.com\",\"status\":\"1\",\"isDefault\":\"0\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        verify(contactService).updateContact(any(CustomerContact.class));
    }

    @Test
    @DisplayName("联系人 edit 显式提交空白必填字段时拦截")
    void contactEditRejectsExplicitBlankRequiredFields() throws Exception
    {
        contactMockMvc.perform(put("/customer/contact")
                        .contentType("application/json")
                        .content("{\"id\":9,\"contactName\":\"   \"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.msg").value("联系人姓名不能为空"));

        contactMockMvc.perform(put("/customer/contact")
                        .contentType("application/json")
                        .content("{\"id\":9,\"mobile\":\"\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.msg").value("手机号/座机不能为空"));

        verify(contactService, never()).updateContact(any(CustomerContact.class));
    }

    @Test
    @DisplayName("联系人 edit 缺少主键时拦截")
    void contactEditRejectsMissingId() throws Exception
    {
        contactMockMvc.perform(put("/customer/contact")
                        .contentType("application/json")
                        .content("{\"contactName\":\"王五\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.msg").value("联系人ID不能为空"));

        verify(contactService, never()).updateContact(any(CustomerContact.class));
    }

    @Test
    @DisplayName("联系人 edit 拦截非法枚举值、超长字段与非法邮箱")
    void contactEditRejectsInvalidEnumsOverlongFieldsAndEmail() throws Exception
    {
        contactMockMvc.perform(put("/customer/contact")
                        .contentType("application/json")
                        .content("{\"id\":9,\"status\":\"9\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.msg").value("联系人状态只能是0（启用）或1（停用）"));

        contactMockMvc.perform(put("/customer/contact")
                        .contentType("application/json")
                        .content("{\"id\":9,\"isDefault\":\"9\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.msg").value("是否首要联系人只能是0（否）或1（是）"));

        contactMockMvc.perform(put("/customer/contact")
                        .contentType("application/json")
                        .content("{\"id\":9,\"contactName\":\"" + "乙".repeat(65) + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.msg").value("联系人姓名长度不能超过64个字符"));

        contactMockMvc.perform(put("/customer/contact")
                        .contentType("application/json")
                        .content("{\"id\":9,\"email\":\"not-an-email\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.msg").value("邮箱格式不正确"));

        verify(contactService, never()).updateContact(any(CustomerContact.class));
    }

    @Test
    @DisplayName("联系人 add 仍按完整必填字段校验")
    void contactAddRequiresFullRequiredFields() throws Exception
    {
        contactMockMvc.perform(post("/customer/contact")
                        .contentType("application/json")
                        .content("{\"customerId\":5,\"mobile\":\"13800000000\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.msg").value("联系人姓名不能为空"));

        contactMockMvc.perform(post("/customer/contact")
                        .contentType("application/json")
                        .content("{\"customerId\":5,\"contactName\":\"王五\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.msg").value("手机号/座机不能为空"));

        verify(contactService, never()).insertContact(any(CustomerContact.class));
    }

    @Test
    @DisplayName("联系人 add 完整必填且不带主键时允许新增")
    void contactAddAcceptsCompletePayloadWithoutId() throws Exception
    {
        when(contactService.insertContact(any(CustomerContact.class))).thenReturn(1);

        contactMockMvc.perform(post("/customer/contact")
                        .contentType("application/json")
                        .content("{\"customerId\":5,\"contactName\":\"王五\",\"mobile\":\"13800000000\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        verify(contactService).insertContact(any(CustomerContact.class));
    }

    private void loginAs(long userId, Set<String> permissions)
    {
        User user = new User();
        user.setUserId(userId);
        user.setUserName("operator" + userId);
        LoginUser loginUser = new LoginUser(userId, 100L, user, permissions);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(loginUser, null));
    }
}
