package com.bory.crm.customer.service;

import java.util.List;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.crm.customer.domain.CrmCustomer;
import com.bory.crm.customer.dto.CrmCustomerDtos;
import com.bory.crm.customer.vo.CrmCustomerAddressVO;
import com.bory.crm.customer.vo.CrmCustomerContactVO;
import com.bory.crm.customer.vo.CrmCustomerOptionVO;
import com.bory.crm.customer.vo.CrmCustomerVO;

public interface ICrmCustomerService
{
    IPage<CrmCustomerVO> page(Page<CrmCustomer> page, CrmCustomerDtos.Query query);

    CrmCustomerVO get(Long id);

    List<CrmCustomerOptionVO> options(CrmCustomerDtos.Query query);

    CrmCustomerVO create(CrmCustomerDtos.SaveRequest request, Long operatorId);

    CrmCustomerVO update(Long id, CrmCustomerDtos.SaveRequest request, Long operatorId);

    CrmCustomerVO changeStatus(Long id, CrmCustomerDtos.StatusRequest request, Long operatorId);

    List<CrmCustomerContactVO> listContacts(Long customerId);

    CrmCustomerContactVO addContact(Long customerId, CrmCustomerDtos.ContactSaveRequest request, Long operatorId);

    CrmCustomerContactVO updateContact(Long contactId, CrmCustomerDtos.ContactSaveRequest request, Long operatorId);

    List<CrmCustomerAddressVO> listAddresses(Long customerId);

    CrmCustomerAddressVO addAddress(Long customerId, CrmCustomerDtos.AddressSaveRequest request, Long operatorId);

    CrmCustomerAddressVO updateAddress(Long addressId, CrmCustomerDtos.AddressSaveRequest request, Long operatorId);
}
