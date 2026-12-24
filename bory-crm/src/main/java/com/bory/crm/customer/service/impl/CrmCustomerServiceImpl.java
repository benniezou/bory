package com.bory.crm.customer.service.impl;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.crm.common.support.CrmCodeValidator;
import com.bory.crm.common.support.CrmCompanyContext;
import com.bory.crm.common.support.CrmDataScopeSupport;
import com.bory.crm.common.support.CrmEmployeeValidator;
import com.bory.crm.common.support.CrmNumberService;
import com.bory.crm.common.support.CrmOptionSets;
import com.bory.crm.customer.domain.CrmCustomer;
import com.bory.crm.customer.domain.CrmCustomerAddress;
import com.bory.crm.customer.domain.CrmCustomerContact;
import com.bory.crm.customer.dto.CrmCustomerDtos;
import com.bory.crm.customer.mapper.CrmCustomerAddressMapper;
import com.bory.crm.customer.mapper.CrmCustomerContactMapper;
import com.bory.crm.customer.mapper.CrmCustomerMapper;
import com.bory.crm.customer.service.ICrmCustomerService;
import com.bory.crm.customer.vo.CrmCustomerAddressVO;
import com.bory.crm.customer.vo.CrmCustomerContactVO;
import com.bory.crm.customer.vo.CrmCustomerOptionVO;
import com.bory.crm.customer.vo.CrmCustomerVO;

@Service
public class CrmCustomerServiceImpl implements ICrmCustomerService
{
    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final String STATUS_INACTIVE = "INACTIVE";
    private static final int FLAG_NO = 0;
    private static final int FLAG_YES = 1;
    private static final String CUSTOMER_LIST_PERMISSION = "crm:customer:list";

    private final CrmCustomerMapper customerMapper;
    private final CrmCustomerContactMapper contactMapper;
    private final CrmCustomerAddressMapper addressMapper;
    private final CrmCompanyContext companyContext;
    private final CrmDataScopeSupport dataScopeSupport;
    private final CrmEmployeeValidator employeeValidator;
    private final CrmNumberService numberService;

    public CrmCustomerServiceImpl(CrmCustomerMapper customerMapper, CrmCustomerContactMapper contactMapper,
            CrmCustomerAddressMapper addressMapper, CrmCompanyContext companyContext,
            CrmDataScopeSupport dataScopeSupport, CrmEmployeeValidator employeeValidator,
            CrmNumberService numberService)
    {
        this.customerMapper = customerMapper;
        this.contactMapper = contactMapper;
        this.addressMapper = addressMapper;
        this.companyContext = companyContext;
        this.dataScopeSupport = dataScopeSupport;
        this.employeeValidator = employeeValidator;
        this.numberService = numberService;
    }

    @Override
    public IPage<CrmCustomerVO> page(Page<CrmCustomer> page, CrmCustomerDtos.Query query)
    {
        dataScopeSupport.applyListScope(query, "c", CUSTOMER_LIST_PERMISSION);
        IPage<CrmCustomer> result = customerMapper.selectCustomerPage(page, query,
                companyContext.currentCompanyId());
        Page<CrmCustomerVO> voPage = new Page<>(result.getCurrent(), result.getSize(), result.getTotal());
        voPage.setRecords(result.getRecords().stream().map(CrmCustomerVO::from).toList());
        return voPage;
    }

    @Override
    public List<CrmCustomerOptionVO> options(CrmCustomerDtos.Query query)
    {
        CrmCustomerDtos.Query effective = query == null ? new CrmCustomerDtos.Query() : query;
        dataScopeSupport.applyListScope(effective, "c", CUSTOMER_LIST_PERMISSION);
        List<CrmCustomerOptionVO> rows = customerMapper.selectCustomerOptions(effective,
                companyContext.currentCompanyId());
        return rows == null ? List.of() : rows;
    }

    @Override
    public CrmCustomerVO get(Long id)
    {
        return CrmCustomerVO.from(requireAccessibleCustomer(id));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CrmCustomerVO create(CrmCustomerDtos.SaveRequest request, Long operatorId)
    {
        Long companyId = companyContext.currentCompanyId();
        LocalDateTime now = LocalDateTime.now();
        CrmCustomer customer = new CrmCustomer();
        customer.setId(IdWorker.getId());
        customer.setCompanyId(companyId);
        applyEditableFields(customer, request, companyId);
        if (customer.getCustomerType() == null)
        {
            customer.setCustomerType("ENTERPRISE");
        }
        customer.setCustomerStatus(STATUS_ACTIVE);
        customer.setStatusChangedAt(now);
        customer.setStatusReason(null);
        if (customer.getIsKeyCustomer() == null)
        {
            customer.setIsKeyCustomer(FLAG_NO);
        }
        customer.setCustomerCode(numberService.next("CRM_CUSTOMER", customer.getId()));
        prepareInsertAudit(customer, operatorId, now);
        customer.setVersion(1);
        customerMapper.insert(customer);
        return CrmCustomerVO.from(customerMapper.selectById(customer.getId()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CrmCustomerVO update(Long id, CrmCustomerDtos.SaveRequest request, Long operatorId)
    {
        Long companyId = companyContext.currentCompanyId();
        CrmCustomer existing = requireAccessibleCustomer(id);
        OptimisticLockUtils.requireVersion(request.version(), "客户");
        if (!Objects.equals(existing.getVersion(), request.version()))
        {
            throw new ServiceException("客户已被他人修改或删除，请刷新后重试", HttpStatus.CONFLICT);
        }
        applyEditableFields(existing, request, companyId);
        existing.setUpdateBy(operatorId);
        existing.setUpdateTime(LocalDateTime.now());
        existing.setVersion(request.version());
        int rows = customerMapper.updateById(existing);
        OptimisticLockUtils.checkUpdated(rows, "客户");
        return CrmCustomerVO.from(customerMapper.selectById(id));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CrmCustomerVO changeStatus(Long id, CrmCustomerDtos.StatusRequest request, Long operatorId)
    {
        CrmCustomer existing = requireAccessibleCustomer(id);
        String targetStatus = CrmCodeValidator.requireAllowed(request.customerStatus(),
                CrmOptionSets.CUSTOMER_STATUS, "客户状态");
        String reason = CrmCodeValidator.requireText(request.statusReason(), "状态变更原因");
        if (targetStatus.equals(existing.getCustomerStatus()))
        {
            throw new ServiceException("客户状态未发生变化");
        }
        existing.setCustomerStatus(targetStatus);
        existing.setStatusReason(reason);
        existing.setStatusChangedAt(LocalDateTime.now());
        existing.setUpdateBy(operatorId);
        existing.setUpdateTime(LocalDateTime.now());
        int rows = customerMapper.updateById(existing);
        OptimisticLockUtils.checkUpdated(rows, "客户");
        return CrmCustomerVO.from(customerMapper.selectById(id));
    }

    @Override
    public List<CrmCustomerContactVO> listContacts(Long customerId)
    {
        requireAccessibleCustomer(customerId);
        Long companyId = companyContext.currentCompanyId();
        List<CrmCustomerContact> rows = contactMapper.selectList(new LambdaQueryWrapper<CrmCustomerContact>()
                .eq(CrmCustomerContact::getCompanyId, companyId)
                .eq(CrmCustomerContact::getCustomerId, customerId)
                .orderByDesc(CrmCustomerContact::getIsPrimary)
                .orderByAsc(CrmCustomerContact::getCreateTime));
        return rows.stream().map(CrmCustomerContactVO::from).toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CrmCustomerContactVO addContact(Long customerId, CrmCustomerDtos.ContactSaveRequest request,
            Long operatorId)
    {
        Long companyId = companyContext.currentCompanyId();
        requireAccessibleCustomer(customerId);
        CrmCustomer customer = lockCustomer(customerId, companyId);
        LocalDateTime now = LocalDateTime.now();
        CrmCustomerContact contact = new CrmCustomerContact();
        contact.setId(IdWorker.getId());
        contact.setCompanyId(companyId);
        contact.setCustomerId(customer.getId());
        String status = CrmCodeValidator.optionalAllowed(request.contactStatus(),
                CrmOptionSets.CONTACT_STATUS, "联系人状态");
        contact.setContactStatus(status == null ? STATUS_ACTIVE : status);
        int primary = validateFlag(request.isPrimary(), "主要联系人标识", FLAG_NO);
        if (STATUS_INACTIVE.equals(contact.getContactStatus()))
        {
            primary = FLAG_NO;
        }
        contact.setIsPrimary(primary);
        applyContactFields(contact, request);
        if (primary == FLAG_YES)
        {
            contactMapper.clearPrimary(companyId, customerId, contact.getId(), operatorId, now);
        }
        prepareInsertAudit(contact, operatorId, now);
        contactMapper.insert(contact);
        return CrmCustomerContactVO.from(contactMapper.selectById(contact.getId()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CrmCustomerContactVO updateContact(Long contactId, CrmCustomerDtos.ContactSaveRequest request,
            Long operatorId)
    {
        Long companyId = companyContext.currentCompanyId();
        CrmCustomerContact existing = contactMapper.selectById(contactId);
        if (existing == null || !companyId.equals(existing.getCompanyId()))
        {
            throw new ServiceException("联系人不存在");
        }
        requireAccessibleCustomer(existing.getCustomerId());
        lockCustomer(existing.getCustomerId(), companyId);
        LocalDateTime now = LocalDateTime.now();
        String status = request.contactStatus() == null ? existing.getContactStatus()
                : CrmCodeValidator.requireAllowed(request.contactStatus(), CrmOptionSets.CONTACT_STATUS, "联系人状态");
        int primary;
        if (request.isPrimary() != null)
        {
            primary = validateFlag(request.isPrimary(), "主要联系人标识", FLAG_NO);
        }
        else
        {
            primary = existing.getIsPrimary() == null ? FLAG_NO : existing.getIsPrimary();
        }
        if (STATUS_INACTIVE.equals(status))
        {
            primary = FLAG_NO;
        }
        if (primary == FLAG_YES)
        {
            contactMapper.clearPrimary(companyId, existing.getCustomerId(), contactId, operatorId, now);
        }
        applyContactFields(existing, request);
        existing.setContactStatus(status);
        existing.setIsPrimary(primary);
        existing.setUpdateBy(operatorId);
        existing.setUpdateTime(now);
        int rows = contactMapper.updateById(existing);
        if (rows <= 0)
        {
            throw new ServiceException("联系人已被删除或修改，请刷新后重试");
        }
        return CrmCustomerContactVO.from(contactMapper.selectById(contactId));
    }

    @Override
    public List<CrmCustomerAddressVO> listAddresses(Long customerId)
    {
        requireAccessibleCustomer(customerId);
        Long companyId = companyContext.currentCompanyId();
        List<CrmCustomerAddress> rows = addressMapper.selectList(new LambdaQueryWrapper<CrmCustomerAddress>()
                .eq(CrmCustomerAddress::getCompanyId, companyId)
                .eq(CrmCustomerAddress::getCustomerId, customerId)
                .orderByDesc(CrmCustomerAddress::getIsDefault)
                .orderByAsc(CrmCustomerAddress::getCreateTime));
        return rows.stream().map(CrmCustomerAddressVO::from).toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CrmCustomerAddressVO addAddress(Long customerId, CrmCustomerDtos.AddressSaveRequest request,
            Long operatorId)
    {
        Long companyId = companyContext.currentCompanyId();
        requireAccessibleCustomer(customerId);
        lockCustomer(customerId, companyId);
        LocalDateTime now = LocalDateTime.now();
        CrmCustomerAddress address = new CrmCustomerAddress();
        address.setId(IdWorker.getId());
        address.setCompanyId(companyId);
        address.setCustomerId(customerId);
        String status = CrmCodeValidator.optionalAllowed(request.addressStatus(),
                CrmOptionSets.ADDRESS_STATUS, "地址状态");
        address.setAddressStatus(status == null ? STATUS_ACTIVE : status);
        int isDefault = validateFlag(request.isDefault(), "默认地址标识", FLAG_NO);
        if (STATUS_INACTIVE.equals(address.getAddressStatus()))
        {
            isDefault = FLAG_NO;
        }
        String addressType = CrmCodeValidator.requireAllowed(request.addressType(),
                CrmOptionSets.ADDRESS_TYPE, "地址类型");
        applyAddressFields(address, request);
        address.setAddressType(addressType);
        address.setIsDefault(isDefault);
        if (isDefault == FLAG_YES)
        {
            addressMapper.clearDefault(companyId, customerId, addressType, address.getId(), operatorId, now);
        }
        prepareInsertAudit(address, operatorId, now);
        addressMapper.insert(address);
        return CrmCustomerAddressVO.from(addressMapper.selectById(address.getId()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CrmCustomerAddressVO updateAddress(Long addressId, CrmCustomerDtos.AddressSaveRequest request,
            Long operatorId)
    {
        Long companyId = companyContext.currentCompanyId();
        CrmCustomerAddress existing = addressMapper.selectById(addressId);
        if (existing == null || !companyId.equals(existing.getCompanyId()))
        {
            throw new ServiceException("地址不存在");
        }
        requireAccessibleCustomer(existing.getCustomerId());
        lockCustomer(existing.getCustomerId(), companyId);
        LocalDateTime now = LocalDateTime.now();
        String addressType = CrmCodeValidator.requireAllowed(request.addressType(),
                CrmOptionSets.ADDRESS_TYPE, "地址类型");
        String status = request.addressStatus() == null ? existing.getAddressStatus()
                : CrmCodeValidator.requireAllowed(request.addressStatus(), CrmOptionSets.ADDRESS_STATUS, "地址状态");
        int isDefault;
        if (request.isDefault() != null)
        {
            isDefault = validateFlag(request.isDefault(), "默认地址标识", FLAG_NO);
        }
        else
        {
            isDefault = existing.getIsDefault() == null ? FLAG_NO : existing.getIsDefault();
        }
        if (STATUS_INACTIVE.equals(status))
        {
            isDefault = FLAG_NO;
        }
        applyAddressFields(existing, request);
        existing.setAddressType(addressType);
        existing.setAddressStatus(status);
        existing.setIsDefault(isDefault);
        if (isDefault == FLAG_YES)
        {
            addressMapper.clearDefault(companyId, existing.getCustomerId(), addressType, addressId,
                    operatorId, now);
        }
        existing.setUpdateBy(operatorId);
        existing.setUpdateTime(now);
        int rows = addressMapper.updateById(existing);
        if (rows <= 0)
        {
            throw new ServiceException("地址已被删除或修改，请刷新后重试");
        }
        return CrmCustomerAddressVO.from(addressMapper.selectById(addressId));
    }

    private void applyEditableFields(CrmCustomer customer, CrmCustomerDtos.SaveRequest request, Long companyId)
    {
        String name = CrmCodeValidator.requireText(request.customerName(), "客户名称");
        String type = request.customerType() == null ? "ENTERPRISE"
                : CrmCodeValidator.requireAllowed(request.customerType(), CrmOptionSets.CUSTOMER_TYPE, "客户类型");
        if (request.parentCustomerId() != null)
        {
            validateParentCustomer(request.parentCustomerId(), customer.getId(), companyId);
        }
        if (request.ownerEmployeeId() != null)
        {
            employeeValidator.requireActiveEmployee(request.ownerEmployeeId(), "客户负责人");
        }
        if (request.creditLimit() != null && request.creditLimit().compareTo(BigDecimal.ZERO) < 0)
        {
            throw new ServiceException("信用额度不能为负数");
        }
        Integer keyFlag;
        if (request.isKeyCustomer() != null)
        {
            keyFlag = validateFlag(request.isKeyCustomer(), "重点客户标识", FLAG_NO);
        }
        else
        {
            keyFlag = customer.getIsKeyCustomer();
        }
        customer.setCustomerName(name);
        customer.setCustomerShortName(CrmCodeValidator.trimToNull(request.customerShortName()));
        customer.setCustomerType(type);
        customer.setCustomerSource(CrmCodeValidator.trimToNull(request.customerSource()));
        customer.setCustomerCategory(CrmCodeValidator.trimToNull(request.customerCategory()));
        customer.setCustomerLevel(CrmCodeValidator.trimToNull(request.customerLevel()));
        customer.setIndustryCode(CrmCodeValidator.trimToNull(request.industryCode()));
        customer.setParentCustomerId(request.parentCustomerId());
        customer.setCountryCode(CrmCodeValidator.trimToNull(request.countryCode()));
        customer.setWebsite(CrmCodeValidator.trimToNull(request.website()));
        customer.setMainPhone(CrmCodeValidator.trimToNull(request.mainPhone()));
        customer.setMainEmail(CrmCodeValidator.trimToNull(request.mainEmail()));
        customer.setTaxpayerNo(CrmCodeValidator.trimToNull(request.taxpayerNo()));
        customer.setRegistrationNo(CrmCodeValidator.trimToNull(request.registrationNo()));
        customer.setLegalRepresentative(CrmCodeValidator.trimToNull(request.legalRepresentative()));
        customer.setDeptId(request.deptId());
        customer.setOwnerEmployeeId(request.ownerEmployeeId());
        customer.setCreditLimit(request.creditLimit());
        customer.setCreditCurrencyCode(CrmCodeValidator.trimToNull(request.creditCurrencyCode()));
        customer.setPaymentTermCode(CrmCodeValidator.trimToNull(request.paymentTermCode()));
        customer.setIsKeyCustomer(keyFlag == null ? FLAG_NO : keyFlag);
        customer.setFirstBusinessDate(request.firstBusinessDate());
        customer.setRemarks(CrmCodeValidator.trimToNull(request.remarks()));
    }

    private void validateParentCustomer(Long parentId, Long selfId, Long companyId)
    {
        if (parentId.equals(selfId))
        {
            throw new ServiceException("上级客户不能是客户自身");
        }
        Long cursor = parentId;
        int depth = 0;
        while (cursor != null)
        {
            if (++depth > 100)
            {
                throw new ServiceException("客户上级关系层级异常");
            }
            CrmCustomer parent = customerMapper.selectById(cursor);
            if (parent == null || !companyId.equals(parent.getCompanyId()))
            {
                throw new ServiceException("上级客户不存在");
            }
            if (cursor.equals(selfId))
            {
                throw new ServiceException("客户上级关系不能形成循环");
            }
            cursor = parent.getParentCustomerId();
        }
    }

    private void applyContactFields(CrmCustomerContact contact, CrmCustomerDtos.ContactSaveRequest request)
    {
        contact.setContactName(CrmCodeValidator.requireText(request.contactName(), "联系人姓名"));
        contact.setDepartmentName(CrmCodeValidator.trimToNull(request.departmentName()));
        contact.setPositionName(CrmCodeValidator.trimToNull(request.positionName()));
        contact.setMobile(CrmCodeValidator.trimToNull(request.mobile()));
        contact.setTelephone(CrmCodeValidator.trimToNull(request.telephone()));
        contact.setEmail(CrmCodeValidator.trimToNull(request.email()));
        contact.setWechatOrMessaging(CrmCodeValidator.trimToNull(request.wechatOrMessaging()));
        contact.setDecisionRole(CrmCodeValidator.optionalAllowed(request.decisionRole(),
                CrmOptionSets.CONTACT_DECISION_ROLE, "联系人角色"));
        contact.setPreferredContactMethod(CrmCodeValidator.optionalAllowed(request.preferredContactMethod(),
                CrmOptionSets.CONTACT_PREFERRED_METHOD, "首选联系方式"));
        contact.setRemarks(CrmCodeValidator.trimToNull(request.remarks()));
    }

    private void applyAddressFields(CrmCustomerAddress address, CrmCustomerDtos.AddressSaveRequest request)
    {
        address.setAddressName(CrmCodeValidator.requireText(request.addressName(), "地址名称"));
        address.setCountryCode(CrmCodeValidator.trimToNull(request.countryCode()));
        address.setProvince(CrmCodeValidator.trimToNull(request.province()));
        address.setCity(CrmCodeValidator.trimToNull(request.city()));
        address.setDistrict(CrmCodeValidator.trimToNull(request.district()));
        address.setPostalCode(CrmCodeValidator.trimToNull(request.postalCode()));
        address.setAddressLine(CrmCodeValidator.requireText(request.addressLine(), "详细地址"));
        address.setContactName(CrmCodeValidator.trimToNull(request.contactName()));
        address.setContactPhone(CrmCodeValidator.trimToNull(request.contactPhone()));
        address.setRemarks(CrmCodeValidator.trimToNull(request.remarks()));
    }

    private CrmCustomer requireAccessibleCustomer(Long id)
    {
        Long companyId = companyContext.currentCompanyId();
        CrmCustomer customer = customerMapper.selectById(id);
        if (customer == null || !companyId.equals(customer.getCompanyId()))
        {
            throw new ServiceException("客户不存在");
        }
        dataScopeSupport.assertAccessible(companyId, customer.getDeptId(), customer.getOwnerEmployeeId(),
                CUSTOMER_LIST_PERMISSION);
        return customer;
    }

    private CrmCustomer lockCustomer(Long customerId, Long companyId)
    {
        CrmCustomer customer = customerMapper.selectForUpdate(customerId, companyId);
        if (customer == null)
        {
            throw new ServiceException("客户不存在");
        }
        dataScopeSupport.assertAccessible(companyId, customer.getDeptId(), customer.getOwnerEmployeeId(),
                CUSTOMER_LIST_PERMISSION);
        return customer;
    }

    private int validateFlag(Integer value, String label, int defaultValue)
    {
        if (value == null)
        {
            return defaultValue;
        }
        if (value != FLAG_NO && value != FLAG_YES)
        {
            throw new ServiceException(label + "仅支持0或1");
        }
        return value;
    }

    private void prepareInsertAudit(com.bory.crm.common.domain.CrmAuditEntity entity, Long operatorId,
            LocalDateTime now)
    {
        entity.setCreateBy(operatorId);
        entity.setCreateTime(now);
        entity.setUpdateBy(operatorId);
        entity.setUpdateTime(now);
        entity.setDelFlag("0");
    }
}
