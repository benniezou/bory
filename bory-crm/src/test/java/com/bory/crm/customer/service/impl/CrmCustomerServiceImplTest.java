package com.bory.crm.customer.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import com.bory.crm.common.support.CrmCompanyContext;
import com.bory.crm.common.support.CrmDataScopeSupport;
import com.bory.crm.common.support.CrmEmployeeValidator;
import com.bory.crm.common.support.CrmNumberService;
import com.bory.crm.customer.domain.CrmCustomer;
import com.bory.crm.customer.domain.CrmCustomerAddress;
import com.bory.crm.customer.domain.CrmCustomerContact;
import com.bory.crm.customer.dto.CrmCustomerDtos;
import com.bory.crm.customer.mapper.CrmCustomerAddressMapper;
import com.bory.crm.customer.mapper.CrmCustomerContactMapper;
import com.bory.crm.customer.mapper.CrmCustomerMapper;
import com.bory.crm.customer.vo.CrmCustomerOptionVO;

class CrmCustomerServiceImplTest
{
    private CrmCustomerMapper customerMapper;
    private CrmCustomerContactMapper contactMapper;
    private CrmCustomerAddressMapper addressMapper;
    private CrmCompanyContext companyContext;
    private CrmDataScopeSupport dataScopeSupport;
    private CrmEmployeeValidator employeeValidator;
    private CrmNumberService numberService;
    private CrmCustomerServiceImpl service;

    @BeforeEach
    void setUp()
    {
        customerMapper = mock(CrmCustomerMapper.class);
        contactMapper = mock(CrmCustomerContactMapper.class);
        addressMapper = mock(CrmCustomerAddressMapper.class);
        companyContext = mock(CrmCompanyContext.class);
        dataScopeSupport = mock(CrmDataScopeSupport.class);
        employeeValidator = mock(CrmEmployeeValidator.class);
        numberService = mock(CrmNumberService.class);
        when(companyContext.currentCompanyId()).thenReturn(1L);
        service = new CrmCustomerServiceImpl(customerMapper, contactMapper, addressMapper, companyContext,
                dataScopeSupport, employeeValidator, numberService);
    }

    @Test
    void pageInjectsDataScopeWithCustomerAlias()
    {
        CrmCustomerDtos.Query query = new CrmCustomerDtos.Query();
        com.baomidou.mybatisplus.extension.plugins.pagination.Page<CrmCustomer> result =
                new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(1, 10, 1);
        CrmCustomer customer = customer(100L, 1L);
        result.setRecords(java.util.List.of(customer));
        when(customerMapper.selectCustomerPage(any(), eq(query), eq(1L))).thenReturn(result);
        var page = service.page(new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(1, 10), query);
        verify(dataScopeSupport).applyListScope(query, "c", "crm:customer:list");
        assertEquals(1, page.getRecords().size());
        assertEquals("客户100", page.getRecords().get(0).customerName());
        assertEquals(1L, page.getTotal());
    }

    @Test
    void createAppliesDefaultsNumberAndAudit()
    {
        when(numberService.next(eq("CRM_CUSTOMER"), anyLong())).thenReturn("CRM-CU-202612-000001");
        AtomicReference<CrmCustomer> inserted = new AtomicReference<>();
        when(customerMapper.insert(any(CrmCustomer.class))).thenAnswer(inv -> {
            inserted.set(inv.getArgument(0));
            return 1;
        });
        when(customerMapper.selectById(anyLong())).thenAnswer(inv -> inserted.get());

        CrmCustomerDtos.SaveRequest request = saveRequest("测试客户", null, 500L, null, "  ", null);
        var vo = service.create(request, 99L);

        CrmCustomer saved = inserted.get();
        assertNotNull(saved.getId());
        assertEquals(1L, saved.getCompanyId());
        assertEquals("测试客户", saved.getCustomerName());
        assertEquals("ENTERPRISE", saved.getCustomerType());
        assertEquals("ACTIVE", saved.getCustomerStatus());
        assertEquals(0, saved.getIsKeyCustomer());
        assertNull(saved.getPaymentTermCode());
        assertNotNull(saved.getStatusChangedAt());
        assertNull(saved.getStatusReason());
        assertEquals("CRM-CU-202612-000001", saved.getCustomerCode());
        assertEquals(1, saved.getVersion());
        assertEquals(99L, saved.getCreateBy());
        assertEquals(99L, saved.getUpdateBy());
        assertNotNull(saved.getCreateTime());
        assertEquals("0", saved.getDelFlag());
        verify(employeeValidator).requireActiveEmployee(500L, "客户负责人");
        assertEquals("CRM-CU-202612-000001", vo.customerCode());
        assertEquals("测试客户", vo.customerName());
    }

    @Test
    void createRejectsUnknownCustomerType()
    {
        CrmCustomerDtos.SaveRequest request = saveRequest("测试客户", "BAD_TYPE", null, null, null, null);
        ServiceException e = assertThrows(ServiceException.class, () -> service.create(request, 99L));
        assertEquals("客户类型不合法", e.getMessage());
        verify(customerMapper, never()).insert(any(CrmCustomer.class));
    }

    @Test
    void createRejectsMissingParentCustomer()
    {
        CrmCustomerDtos.SaveRequest request = saveRequest("测试客户", null, null, 100L, null, null);
        ServiceException e = assertThrows(ServiceException.class, () -> service.create(request, 99L));
        assertEquals("上级客户不存在", e.getMessage());
        verify(customerMapper, never()).insert(any(CrmCustomer.class));
    }

    @Test
    void updateRejectsMissingOrMismatchedVersionWithConflict()
    {
        CrmCustomer existing = customer(100L, 1L);
        existing.setVersion(2);
        when(customerMapper.selectById(100L)).thenReturn(existing);

        ServiceException missing = assertThrows(ServiceException.class,
                () -> service.update(100L, saveRequest("新名称", null, null, null, null, null), 99L));
        assertEquals(HttpStatus.CONFLICT, missing.getCode());

        ServiceException mismatch = assertThrows(ServiceException.class,
                () -> service.update(100L, saveRequest("新名称", null, null, null, null, 1), 99L));
        assertEquals(HttpStatus.CONFLICT, mismatch.getCode());
        assertEquals("客户已被他人修改或删除，请刷新后重试", mismatch.getMessage());
        verify(customerMapper, never()).updateById(any(CrmCustomer.class));
    }

    @Test
    void updateChecksUpdatedRows()
    {
        CrmCustomer existing = customer(100L, 1L);
        existing.setVersion(2);
        when(customerMapper.selectById(100L)).thenReturn(existing);
        when(customerMapper.updateById(any(CrmCustomer.class))).thenReturn(0);
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.update(100L, saveRequest("新名称", null, null, null, null, 2), 99L));
        assertEquals(HttpStatus.CONFLICT, e.getCode());
    }

    @Test
    void updatePersistsTrimmedFields()
    {
        CrmCustomer existing = customer(100L, 1L);
        existing.setVersion(2);
        existing.setIsKeyCustomer(0);
        when(customerMapper.selectById(100L)).thenReturn(existing);
        when(customerMapper.updateById(any(CrmCustomer.class))).thenReturn(1);
        var vo = service.update(100L, saveRequest(" 新名称 ", "INDIVIDUAL", 500L, null, " NET30 ", 2), 99L);
        assertEquals("新名称", existing.getCustomerName());
        assertEquals("INDIVIDUAL", existing.getCustomerType());
        assertEquals(500L, existing.getOwnerEmployeeId());
        assertEquals("NET30", existing.getPaymentTermCode());
        assertEquals(99L, existing.getUpdateBy());
        assertNotNull(existing.getUpdateTime());
        assertEquals("新名称", vo.customerName());
        verify(employeeValidator).requireActiveEmployee(500L, "客户负责人");
    }

    @Test
    void changeStatusValidatesReasonAndChange()
    {
        CrmCustomer existing = customer(100L, 1L);
        existing.setCustomerStatus("ACTIVE");
        when(customerMapper.selectById(100L)).thenReturn(existing);

        ServiceException same = assertThrows(ServiceException.class,
                () -> service.changeStatus(100L, new CrmCustomerDtos.StatusRequest("ACTIVE", "原因"), 99L));
        assertEquals("客户状态未发生变化", same.getMessage());

        ServiceException bad = assertThrows(ServiceException.class,
                () -> service.changeStatus(100L, new CrmCustomerDtos.StatusRequest("STOPPED", "原因"), 99L));
        assertEquals("客户状态不合法", bad.getMessage());

        assertThrows(ServiceException.class,
                () -> service.changeStatus(100L, new CrmCustomerDtos.StatusRequest("INACTIVE", " "), 99L));

        when(customerMapper.updateById(any(CrmCustomer.class))).thenReturn(1);
        service.changeStatus(100L, new CrmCustomerDtos.StatusRequest("INACTIVE", " 停止合作 "), 99L);
        assertEquals("INACTIVE", existing.getCustomerStatus());
        assertEquals("停止合作", existing.getStatusReason());
        assertNotNull(existing.getStatusChangedAt());
        assertEquals(99L, existing.getUpdateBy());
    }

    @Test
    void addContactPrimaryClearsExistingPrimaryAndLocksCustomer()
    {
        CrmCustomer customer = customer(10L, 1L);
        when(customerMapper.selectById(10L)).thenReturn(customer);
        when(customerMapper.selectForUpdate(10L, 1L)).thenReturn(customer);
        AtomicReference<CrmCustomerContact> inserted = new AtomicReference<>();
        when(contactMapper.insert(any(CrmCustomerContact.class))).thenAnswer(inv -> {
            inserted.set(inv.getArgument(0));
            return 1;
        });
        when(contactMapper.selectById(anyLong())).thenAnswer(inv -> inserted.get());

        var vo = service.addContact(10L, contactRequest("张三", "DECISION", 1, null), 99L);
        CrmCustomerContact saved = inserted.get();
        assertNotNull(saved.getId());
        assertEquals("ACTIVE", saved.getContactStatus());
        assertEquals(1, saved.getIsPrimary());
        assertEquals("DECISION", saved.getDecisionRole());
        assertEquals(10L, saved.getCustomerId());
        assertEquals(1L, saved.getCompanyId());
        assertEquals(99L, saved.getCreateBy());
        assertEquals("0", saved.getDelFlag());
        verify(contactMapper).clearPrimary(eq(1L), eq(10L), eq(saved.getId()), eq(99L), any(LocalDateTime.class));
        verify(customerMapper).selectForUpdate(10L, 1L);
        assertEquals(1, vo.isPrimary());
    }

    @Test
    void addContactInactiveForcesNonPrimaryWithoutClearing()
    {
        CrmCustomer customer = customer(10L, 1L);
        when(customerMapper.selectById(10L)).thenReturn(customer);
        when(customerMapper.selectForUpdate(10L, 1L)).thenReturn(customer);
        AtomicReference<CrmCustomerContact> inserted = new AtomicReference<>();
        when(contactMapper.insert(any(CrmCustomerContact.class))).thenAnswer(inv -> {
            inserted.set(inv.getArgument(0));
            return 1;
        });
        when(contactMapper.selectById(anyLong())).thenAnswer(inv -> inserted.get());

        service.addContact(10L, contactRequest("张三", null, 0, "INACTIVE"), 99L);
        assertEquals("INACTIVE", inserted.get().getContactStatus());
        assertEquals(0, inserted.get().getIsPrimary());
        verify(contactMapper, never()).clearPrimary(anyLong(), anyLong(), anyLong(), anyLong(), any());
    }

    @Test
    void addContactRejectsInvalidDecisionRole()
    {
        CrmCustomer customer = customer(10L, 1L);
        when(customerMapper.selectById(10L)).thenReturn(customer);
        when(customerMapper.selectForUpdate(10L, 1L)).thenReturn(customer);
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.addContact(10L, contactRequest("张三", "BOSS", 0, null), 99L));
        assertEquals("联系人角色不合法", e.getMessage());
        verify(contactMapper, never()).insert(any(CrmCustomerContact.class));
    }

    @Test
    void updateContactInactiveResetsPrimaryAndClearsWhenPrimary()
    {
        CrmCustomer customer = customer(10L, 1L);
        CrmCustomerContact contact = new CrmCustomerContact();
        contact.setId(5L);
        contact.setCompanyId(1L);
        contact.setCustomerId(10L);
        contact.setContactStatus("ACTIVE");
        contact.setIsPrimary(1);
        when(contactMapper.selectById(5L)).thenReturn(contact);
        when(customerMapper.selectById(10L)).thenReturn(customer);
        when(customerMapper.selectForUpdate(10L, 1L)).thenReturn(customer);
        when(contactMapper.updateById(any(CrmCustomerContact.class))).thenReturn(1);

        service.updateContact(5L, contactRequest("张三", null, null, "INACTIVE"), 99L);
        assertEquals("INACTIVE", contact.getContactStatus());
        assertEquals(0, contact.getIsPrimary());
        verify(contactMapper, never()).clearPrimary(anyLong(), anyLong(), anyLong(), anyLong(), any());

        contact.setContactStatus("ACTIVE");
        when(contactMapper.selectById(5L)).thenReturn(contact);
        service.updateContact(5L, contactRequest("张三", null, 1, "ACTIVE"), 99L);
        assertEquals(1, contact.getIsPrimary());
        verify(contactMapper).clearPrimary(eq(1L), eq(10L), eq(5L), eq(99L), any(LocalDateTime.class));
    }

    @Test
    void updateContactRejectsMissingOrForeignCompanyContact()
    {
        ServiceException missing = assertThrows(ServiceException.class,
                () -> service.updateContact(5L, contactRequest("张三", null, 0, null), 99L));
        assertEquals("联系人不存在", missing.getMessage());

        CrmCustomerContact foreign = new CrmCustomerContact();
        foreign.setId(5L);
        foreign.setCompanyId(2L);
        foreign.setCustomerId(10L);
        when(contactMapper.selectById(5L)).thenReturn(foreign);
        ServiceException foreignError = assertThrows(ServiceException.class,
                () -> service.updateContact(5L, contactRequest("张三", null, 0, null), 99L));
        assertEquals("联系人不存在", foreignError.getMessage());
    }

    @Test
    void addAddressDefaultClearsSameTypeDefaultsUnderCustomerLock()
    {
        CrmCustomer customer = customer(10L, 1L);
        when(customerMapper.selectById(10L)).thenReturn(customer);
        when(customerMapper.selectForUpdate(10L, 1L)).thenReturn(customer);
        AtomicReference<CrmCustomerAddress> inserted = new AtomicReference<>();
        when(addressMapper.insert(any(CrmCustomerAddress.class))).thenAnswer(inv -> {
            inserted.set(inv.getArgument(0));
            return 1;
        });
        when(addressMapper.selectById(anyLong())).thenAnswer(inv -> inserted.get());

        var vo = service.addAddress(10L,
                addressRequest("总部", "REGISTERED", "上海市浦东新区", 1, null), 99L);
        CrmCustomerAddress saved = inserted.get();
        assertNotNull(saved.getId());
        assertEquals("REGISTERED", saved.getAddressType());
        assertEquals(1, saved.getIsDefault());
        assertEquals("ACTIVE", saved.getAddressStatus());
        assertEquals("上海市浦东新区", saved.getAddressLine());
        verify(addressMapper).clearDefault(eq(1L), eq(10L), eq("REGISTERED"), eq(saved.getId()), eq(99L),
                any(LocalDateTime.class));
        assertEquals(1, vo.isDefault());
    }

    @Test
    void addAddressInactiveForcesNotDefaultAndInvalidTypeRejected()
    {
        CrmCustomer customer = customer(10L, 1L);
        when(customerMapper.selectById(10L)).thenReturn(customer);
        when(customerMapper.selectForUpdate(10L, 1L)).thenReturn(customer);
        AtomicReference<CrmCustomerAddress> inserted = new AtomicReference<>();
        when(addressMapper.insert(any(CrmCustomerAddress.class))).thenAnswer(inv -> {
            inserted.set(inv.getArgument(0));
            return 1;
        });
        when(addressMapper.selectById(anyLong())).thenAnswer(inv -> inserted.get());

        service.addAddress(10L, addressRequest("备用仓", "SHIPPING", "苏州", 1, "INACTIVE"), 99L);
        assertEquals(0, inserted.get().getIsDefault());
        verify(addressMapper, never()).clearDefault(anyLong(), anyLong(), any(), anyLong(), anyLong(), any());

        ServiceException bad = assertThrows(ServiceException.class,
                () -> service.addAddress(10L, addressRequest("X", "MOON", "地址", 0, null), 99L));
        assertEquals("地址类型不合法", bad.getMessage());
    }

    @Test
    void getRejectsCustomerFromAnotherCompany()
    {
        CrmCustomer foreign = customer(100L, 2L);
        when(customerMapper.selectById(100L)).thenReturn(foreign);
        ServiceException e = assertThrows(ServiceException.class, () -> service.get(100L));
        assertEquals("客户不存在", e.getMessage());
    }

    @Test
    void listContactsAndAddressesRequireAccessibleCustomer()
    {
        CrmCustomer customer = customer(10L, 1L);
        when(customerMapper.selectById(10L)).thenReturn(customer);
        when(contactMapper.selectList(any())).thenReturn(java.util.List.of());
        when(addressMapper.selectList(any())).thenReturn(java.util.List.of());
        assertTrue(service.listContacts(10L).isEmpty());
        assertTrue(service.listAddresses(10L).isEmpty());
        verify(dataScopeSupport, times(2)).assertAccessible(eq(1L), eq(customer.getDeptId()),
                eq(customer.getOwnerEmployeeId()), eq("crm:customer:list"));
    }

    @Test
    void optionsAppliesDataScopeAndReturnsSelectableCustomers()
    {
        CrmCustomerDtos.Query query = new CrmCustomerDtos.Query();
        query.setKeyword("华东");
        CrmCustomerOptionVO row = new CrmCustomerOptionVO();
        row.setId(100L);
        row.setCustomerCode("CRM-CU-001");
        row.setCustomerName("华东客户");
        row.setStatus("0");
        when(customerMapper.selectCustomerOptions(query, 1L)).thenReturn(List.of(row));

        List<CrmCustomerOptionVO> result = service.options(query);

        verify(dataScopeSupport).applyListScope(query, "c", "crm:customer:list");
        assertEquals(1, result.size());
        assertEquals("CRM-CU-001", result.get(0).getCustomerCode());
        assertEquals("0", result.get(0).getStatus());
    }

    @Test
    void optionsWithNullQueryBuildsFreshQueryWithDataScope()
    {
        when(customerMapper.selectCustomerOptions(any(CrmCustomerDtos.Query.class), eq(1L)))
                .thenReturn(List.of());

        List<CrmCustomerOptionVO> result = service.options(null);

        assertTrue(result.isEmpty());
        ArgumentCaptor<CrmCustomerDtos.Query> captor = ArgumentCaptor.forClass(CrmCustomerDtos.Query.class);
        verify(dataScopeSupport).applyListScope(captor.capture(), eq("c"), eq("crm:customer:list"));
        verify(customerMapper).selectCustomerOptions(any(CrmCustomerDtos.Query.class), eq(1L));
    }

    private static CrmCustomer customer(Long id, Long companyId)
    {
        CrmCustomer customer = new CrmCustomer();
        customer.setId(id);
        customer.setCompanyId(companyId);
        customer.setCustomerName("客户" + id);
        customer.setCustomerStatus("ACTIVE");
        customer.setDeptId(100L);
        customer.setOwnerEmployeeId(200L);
        return customer;
    }

    private static CrmCustomerDtos.SaveRequest saveRequest(String name, String type, Long ownerEmployeeId,
            Long parentCustomerId, String paymentTermCode, Integer version)
    {
        return new CrmCustomerDtos.SaveRequest(name, null, type, null, null, null, null, parentCustomerId, null,
                null, null, null, null, null, null, 100L, ownerEmployeeId, BigDecimal.valueOf(1000), "CNY",
                paymentTermCode, null, LocalDate.of(2026, 1, 1), null, version);
    }

    private static CrmCustomerDtos.ContactSaveRequest contactRequest(String name, String decisionRole,
            Integer isPrimary, String status)
    {
        return new CrmCustomerDtos.ContactSaveRequest(name, null, null, "13800000000", null, null, null,
                decisionRole, null, isPrimary, status, null);
    }

    private static CrmCustomerDtos.AddressSaveRequest addressRequest(String name, String type, String line,
            Integer isDefault, String status)
    {
        return new CrmCustomerDtos.AddressSaveRequest(name, type, null, null, null, null, null, line, null, null,
                isDefault, status, null);
    }
}
