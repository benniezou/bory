package com.bory.crm.contract.service.impl;

import static com.bory.crm.contract.constants.CrmContractConstants.ACTION_ADD;
import static com.bory.crm.contract.constants.CrmContractConstants.ACTION_REMOVE;
import static com.bory.crm.contract.constants.CrmContractConstants.ACTION_UPDATE;
import static com.bory.crm.contract.constants.CrmContractConstants.APPROVAL_APPROVE;
import static com.bory.crm.contract.constants.CrmContractConstants.APPROVAL_REJECT;
import static com.bory.crm.contract.constants.CrmContractConstants.APPROVAL_SUBMIT;
import static com.bory.crm.contract.constants.CrmContractConstants.CHANGE_ACTIONS;
import static com.bory.crm.contract.constants.CrmContractConstants.CHANGE_APPLIED;
import static com.bory.crm.contract.constants.CrmContractConstants.CHANGE_APPROVED;
import static com.bory.crm.contract.constants.CrmContractConstants.CHANGE_DRAFT;
import static com.bory.crm.contract.constants.CrmContractConstants.CHANGE_PENDING_APPROVAL;
import static com.bory.crm.contract.constants.CrmContractConstants.CHANGE_REJECTED;
import static com.bory.crm.contract.constants.CrmContractConstants.CHANGE_TYPES;
import static com.bory.crm.contract.constants.CrmContractConstants.CONTRACT_TYPES;
import static com.bory.crm.contract.constants.CrmContractConstants.DEL_NORMAL;
import static com.bory.crm.contract.constants.CrmContractConstants.PERM_LIST;
import static com.bory.crm.contract.constants.CrmContractConstants.QUOTE_VERSION_CONFIRMED;
import static com.bory.crm.contract.constants.CrmContractConstants.RULE_CONTRACT;
import static com.bory.crm.contract.constants.CrmContractConstants.RULE_CONTRACT_CHANGE;
import static com.bory.crm.contract.constants.CrmContractConstants.STATUS_ACTIVE;
import static com.bory.crm.contract.constants.CrmContractConstants.STATUS_APPROVED;
import static com.bory.crm.contract.constants.CrmContractConstants.STATUS_DRAFT;
import static com.bory.crm.contract.constants.CrmContractConstants.STATUS_PENDING_APPROVAL;
import static com.bory.crm.contract.constants.CrmContractConstants.STATUS_PENDING_SIGNATURE;
import static com.bory.crm.contract.constants.CrmContractConstants.TYPE_SALES;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.crm.common.domain.CrmAuditEntity;
import com.bory.crm.common.support.CrmCodeValidator;
import com.bory.crm.common.support.CrmCompanyContext;
import com.bory.crm.common.support.CrmDataScopeSupport;
import com.bory.crm.common.support.CrmEmployeeValidator;
import com.bory.crm.common.support.CrmNumberService;
import com.bory.crm.contract.constants.CrmContractConstants;
import com.bory.crm.contract.domain.CrmContract;
import com.bory.crm.contract.domain.CrmContractApproval;
import com.bory.crm.contract.domain.CrmContractChange;
import com.bory.crm.contract.domain.CrmContractChangeItem;
import com.bory.crm.contract.domain.CrmContractItem;
import com.bory.crm.contract.dto.CrmContractDtos;
import com.bory.crm.contract.dto.CrmQuoteItemRow;
import com.bory.crm.contract.dto.CrmQuoteVersionRow;
import com.bory.crm.contract.mapper.CrmContractApprovalMapper;
import com.bory.crm.contract.mapper.CrmContractChangeItemMapper;
import com.bory.crm.contract.mapper.CrmContractChangeMapper;
import com.bory.crm.contract.mapper.CrmContractItemMapper;
import com.bory.crm.contract.mapper.CrmContractMapper;
import com.bory.crm.contract.mapper.CrmContractQuoteMapper;
import com.bory.crm.contract.service.ICrmContractService;
import com.bory.crm.contract.vo.CrmContractApprovalVO;
import com.bory.crm.contract.vo.CrmContractChangeListVO;
import com.bory.crm.contract.vo.CrmContractChangeVO;
import com.bory.crm.contract.vo.CrmContractDetailVO;
import com.bory.crm.contract.vo.CrmContractLineOptionVO;
import com.bory.crm.contract.vo.CrmContractQuoteVersionVO;
import com.bory.crm.contract.vo.CrmContractVO;
import com.bory.crm.customer.domain.CrmCustomer;
import com.bory.crm.customer.domain.CrmCustomerContact;
import com.bory.crm.customer.mapper.CrmCustomerContactMapper;
import com.bory.crm.customer.mapper.CrmCustomerMapper;

/**
 * CRM-04 销售合同服务实现。
 */
@Service
public class CrmContractServiceImpl implements ICrmContractService
{
    private static final BigDecimal ZERO = BigDecimal.ZERO;
    private static final BigDecimal ONE = BigDecimal.ONE;
    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private final CrmContractMapper contractMapper;
    private final CrmContractItemMapper contractItemMapper;
    private final CrmContractChangeMapper changeMapper;
    private final CrmContractChangeItemMapper changeItemMapper;
    private final CrmContractApprovalMapper approvalMapper;
    private final CrmContractQuoteMapper quoteMapper;
    private final CrmCustomerMapper customerMapper;
    private final CrmCustomerContactMapper customerContactMapper;
    private final CrmCompanyContext companyContext;
    private final CrmDataScopeSupport dataScopeSupport;
    private final CrmEmployeeValidator employeeValidator;
    private final CrmNumberService numberService;

    public CrmContractServiceImpl(CrmContractMapper contractMapper, CrmContractItemMapper contractItemMapper,
            CrmContractChangeMapper changeMapper, CrmContractChangeItemMapper changeItemMapper,
            CrmContractApprovalMapper approvalMapper, CrmContractQuoteMapper quoteMapper,
            CrmCustomerMapper customerMapper, CrmCustomerContactMapper customerContactMapper,
            CrmCompanyContext companyContext, CrmDataScopeSupport dataScopeSupport,
            CrmEmployeeValidator employeeValidator, CrmNumberService numberService)
    {
        this.contractMapper = contractMapper;
        this.contractItemMapper = contractItemMapper;
        this.changeMapper = changeMapper;
        this.changeItemMapper = changeItemMapper;
        this.approvalMapper = approvalMapper;
        this.quoteMapper = quoteMapper;
        this.customerMapper = customerMapper;
        this.customerContactMapper = customerContactMapper;
        this.companyContext = companyContext;
        this.dataScopeSupport = dataScopeSupport;
        this.employeeValidator = employeeValidator;
        this.numberService = numberService;
    }

    private record Amounts(BigDecimal discountAmount, BigDecimal untaxedAmount, BigDecimal taxAmount,
            BigDecimal totalAmount)
    {
    }

    private record ChangePlan(List<CrmContractChangeItem> items, BigDecimal newAmount)
    {
    }

    @Override
    public IPage<CrmContractVO> page(Page<CrmContract> page, CrmContractDtos.Query query)
    {
        CrmContractDtos.Query effective = query == null ? new CrmContractDtos.Query() : query;
        Long companyId = companyContext.currentCompanyId();
        dataScopeSupport.applyListScope(effective, "c", PERM_LIST);
        IPage<CrmContract> result = contractMapper.selectContractPage(page, effective, companyId);
        Page<CrmContractVO> voPage = new Page<>(result.getCurrent(), result.getSize(), result.getTotal());
        List<CrmContractVO> records = result.getRecords() == null ? List.of()
                : result.getRecords().stream().map(CrmContractVO::from).toList();
        voPage.setRecords(records);
        return voPage;
    }

    @Override
    public List<CrmContractLineOptionVO> lineOptions(Long customerId, Long materialId)
    {
        if (customerId == null)
        {
            throw new ServiceException("客户ID不能为空");
        }
        Long companyId = companyContext.currentCompanyId();
        CrmContractDtos.Query query = new CrmContractDtos.Query();
        query.setCustomerId(customerId);
        dataScopeSupport.applyListScope(query, "c", PERM_LIST);
        List<CrmContractLineOptionVO> rows = safeList(contractMapper.selectLineOptions(query, materialId, companyId));
        List<CrmContractLineOptionVO> result = new ArrayList<>();
        for (CrmContractLineOptionVO option : rows)
        {
            BigDecimal occupied = zeroIfNull(contractMapper.sumOrderedQty(option.getId()));
            BigDecimal available = zeroIfNull(option.getContractQty()).subtract(occupied);
            if (available.signum() <= 0)
            {
                continue;
            }
            option.setOccupiedQty(occupied);
            option.setAvailableQty(available);
            option.setUnitPriceExclTax(exclUnitPrice(option));
            result.add(option);
        }
        return result;
    }

    @Override
    public CrmContractDetailVO get(Long id)
    {
        Long companyId = companyContext.currentCompanyId();
        CrmContract contract = requireAccessibleContract(id, companyId);
        return buildDetail(contract);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CrmContractDetailVO create(CrmContractDtos.CreateRequest request, Long operatorId)
    {
        if (request == null)
        {
            throw new ServiceException("合同信息不能为空");
        }
        Long companyId = companyContext.currentCompanyId();
        Long customerId = request.getCustomerId();
        if (customerId == null)
        {
            throw new ServiceException("客户不能为空");
        }
        CrmCustomer customer = customerMapper.selectById(customerId);
        if (customer == null || !Objects.equals(companyId, customer.getCompanyId()))
        {
            throw new ServiceException("客户不存在");
        }
        Long contactId = request.getContactId();
        CrmCustomerContact contact = contactId == null ? null : requireContact(contactId, customerId, companyId);
        Long ownerEmployeeId = request.getOwnerEmployeeId();
        if (ownerEmployeeId == null)
        {
            throw new ServiceException("合同负责人不能为空");
        }
        employeeValidator.requireActiveEmployee(ownerEmployeeId, "合同负责人");
        String contractName = CrmCodeValidator.requireText(request.getContractName(), "合同名称");
        String contractType = request.getContractType() == null ? TYPE_SALES
                : CrmCodeValidator.requireAllowed(request.getContractType(), CONTRACT_TYPES, "合同类型");
        String currencyCode = CrmCodeValidator.requireText(request.getCurrencyCode(), "合同币种");
        BigDecimal exchangeRate = normalizeExchangeRate(request.getExchangeRate());
        int taxIncluded = normalizeTaxIncluded(request.getTaxIncluded());
        validateDateRange(request.getEffectiveDate(), request.getExpiryDate());

        LocalDateTime now = LocalDateTime.now();
        Long contractId = IdWorker.getId();
        List<CrmContractItem> items = buildContractItems(request.getItems(), null, contractId, companyId,
                operatorId, now, taxIncluded);
        BigDecimal totalAmount = sumItemTotals(items);

        CrmContract contract = new CrmContract();
        contract.setId(contractId);
        contract.setContractNo(numberService.next(RULE_CONTRACT, contractId));
        contract.setContractName(contractName);
        contract.setContractType(contractType);
        contract.setCompanyId(companyId);
        contract.setDeptId(request.getDeptId());
        contract.setOwnerEmployeeId(ownerEmployeeId);
        contract.setCustomerId(customerId);
        contract.setContactId(contactId);
        contract.setSellerNameSnapshot(CrmCodeValidator.trimToNull(request.getSellerNameSnapshot()));
        contract.setCustomerNameSnapshot(CrmCodeValidator.requireText(customer.getCustomerName(), "客户名称"));
        contract.setCustomerContactNameSnapshot(contact == null ? null
                : CrmCodeValidator.trimToNull(contact.getContactName()));
        contract.setCustomerTaxpayerNoSnapshot(CrmCodeValidator.trimToNull(customer.getTaxpayerNo()));
        contract.setCurrencyCode(currencyCode);
        contract.setExchangeRate(exchangeRate);
        contract.setTaxIncluded(taxIncluded);
        contract.setOriginalAmount(totalAmount);
        contract.setCurrentAmount(totalAmount);
        contract.setContractVersion(1);
        contract.setSignedDate(request.getSignedDate());
        contract.setEffectiveDate(request.getEffectiveDate());
        contract.setExpiryDate(request.getExpiryDate());
        contract.setDeliveryDate(request.getDeliveryDate());
        contract.setPaymentTerms(CrmCodeValidator.trimToNull(request.getPaymentTerms()));
        contract.setDeliveryTerms(CrmCodeValidator.trimToNull(request.getDeliveryTerms()));
        contract.setWarrantyTerms(CrmCodeValidator.trimToNull(request.getWarrantyTerms()));
        contract.setOtherTerms(CrmCodeValidator.trimToNull(request.getOtherTerms()));
        contract.setContractStatus(STATUS_DRAFT);
        contract.setLastChangeNo(0);
        contract.setRemarks(CrmCodeValidator.trimToNull(request.getRemarks()));
        contract.setVersion(1);
        prepareInsertAudit(contract, operatorId, now);
        contractMapper.insert(contract);
        for (CrmContractItem item : items)
        {
            contractItemMapper.insert(item);
        }
        return buildDetail(contract);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CrmContractDetailVO createFromQuoteVersion(CrmContractDtos.FromQuoteVersionRequest request, Long operatorId)
    {
        if (request == null)
        {
            throw new ServiceException("合同信息不能为空");
        }
        Long companyId = companyContext.currentCompanyId();
        Long versionId = request.getSourceQuoteVersionId();
        if (versionId == null)
        {
            throw new ServiceException("报价版本不能为空");
        }
        // 占用校验必须受报价版本行锁保护（D01：一版本可拆多合同，禁止超转）
        CrmQuoteVersionRow version = quoteMapper.selectQuoteVersionForUpdate(versionId, companyId);
        if (version == null || !Objects.equals(companyId, version.getCompanyId()))
        {
            throw new ServiceException("报价版本不存在");
        }
        if (!QUOTE_VERSION_CONFIRMED.equals(version.getVersionStatus()))
        {
            throw new ServiceException("报价版本未确认，不能转合同");
        }
        Long quoteCustomerId = version.getQuoteCustomerId();
        if (quoteCustomerId == null)
        {
            throw new ServiceException("来源报价客户信息缺失");
        }
        Long requestCustomerId = request.getCustomerId();
        if (requestCustomerId != null && !Objects.equals(requestCustomerId, quoteCustomerId))
        {
            throw new ServiceException("合同客户与报价版本客户不一致");
        }
        Long customerId = requestCustomerId != null ? requestCustomerId : quoteCustomerId;
        CrmCustomer customer = customerMapper.selectById(customerId);
        if (customer == null || !Objects.equals(companyId, customer.getCompanyId()))
        {
            throw new ServiceException("客户不存在");
        }
        Long contactId = request.getContactId() != null ? request.getContactId() : version.getQuoteContactId();
        CrmCustomerContact contact = contactId == null ? null : requireContact(contactId, customerId, companyId);
        Long ownerEmployeeId = request.getOwnerEmployeeId();
        if (ownerEmployeeId == null)
        {
            throw new ServiceException("合同负责人不能为空");
        }
        employeeValidator.requireActiveEmployee(ownerEmployeeId, "合同负责人");
        String contractName = CrmCodeValidator.requireText(request.getContractName(), "合同名称");
        String contractType = request.getContractType() == null ? TYPE_SALES
                : CrmCodeValidator.requireAllowed(request.getContractType(), CONTRACT_TYPES, "合同类型");
        String currencyCode = CrmCodeValidator.requireText(version.getCurrencyCode(), "报价币种");
        int taxIncluded = normalizeTaxIncluded(version.getTaxIncluded());
        validateDateRange(request.getEffectiveDate(), request.getExpiryDate());

        List<CrmQuoteItemRow> quoteItems = safeList(quoteMapper.selectQuoteItems(versionId, companyId));
        if (quoteItems.isEmpty())
        {
            throw new ServiceException("报价版本明细不能为空");
        }
        LocalDateTime now = LocalDateTime.now();
        Long contractId = IdWorker.getId();
        List<CrmContractItem> items = buildQuoteContractItems(quoteItems, request.getItems(), version,
                contractId, companyId, operatorId, now, taxIncluded);
        BigDecimal contractAmount = sumItemTotals(items);

        BigDecimal occupied = zeroIfNull(quoteMapper.sumOccupiedContractAmount(versionId, companyId));
        BigDecimal versionTotal = zeroIfNull(version.getTotalAmount());
        BigDecimal remaining = versionTotal.subtract(occupied);
        if (remaining.compareTo(ZERO) <= 0)
        {
            throw new ServiceException("报价版本剩余可转金额不足");
        }
        if (contractAmount.compareTo(remaining) > 0)
        {
            throw new ServiceException("本次合同金额超过报价版本剩余可转金额");
        }

        String versionCustomerName = CrmCodeValidator.trimToNull(version.getCustomerNameSnapshot());
        String versionContactName = CrmCodeValidator.trimToNull(version.getContactNameSnapshot());
        CrmContract contract = new CrmContract();
        contract.setId(contractId);
        contract.setContractNo(numberService.next(RULE_CONTRACT, contractId));
        contract.setContractName(contractName);
        contract.setContractType(contractType);
        contract.setCompanyId(companyId);
        contract.setDeptId(request.getDeptId() != null ? request.getDeptId() : version.getQuoteDeptId());
        contract.setOwnerEmployeeId(ownerEmployeeId);
        contract.setCustomerId(customerId);
        contract.setContactId(contactId);
        contract.setSourceQuoteId(version.getQuoteId());
        contract.setSourceQuoteVersionId(versionId);
        contract.setSellerNameSnapshot(CrmCodeValidator.trimToNull(request.getSellerNameSnapshot()));
        contract.setCustomerNameSnapshot(versionCustomerName != null ? versionCustomerName
                : CrmCodeValidator.requireText(customer.getCustomerName(), "客户名称"));
        contract.setCustomerContactNameSnapshot(versionContactName != null ? versionContactName
                : (contact == null ? null : CrmCodeValidator.trimToNull(contact.getContactName())));
        contract.setCustomerTaxpayerNoSnapshot(CrmCodeValidator.trimToNull(customer.getTaxpayerNo()));
        contract.setCurrencyCode(currencyCode);
        contract.setExchangeRate(version.getExchangeRate());
        contract.setTaxIncluded(taxIncluded);
        contract.setOriginalAmount(contractAmount);
        contract.setCurrentAmount(contractAmount);
        contract.setContractVersion(1);
        contract.setSignedDate(request.getSignedDate());
        contract.setEffectiveDate(request.getEffectiveDate());
        contract.setExpiryDate(request.getExpiryDate());
        contract.setDeliveryDate(request.getDeliveryDate() != null ? request.getDeliveryDate()
                : version.getDeliveryDate());
        contract.setPaymentTerms(request.getPaymentTerms() != null
                ? CrmCodeValidator.trimToNull(request.getPaymentTerms())
                : CrmCodeValidator.trimToNull(version.getPaymentTerms()));
        contract.setDeliveryTerms(request.getDeliveryTerms() != null
                ? CrmCodeValidator.trimToNull(request.getDeliveryTerms())
                : CrmCodeValidator.trimToNull(version.getDeliveryTerms()));
        contract.setWarrantyTerms(request.getWarrantyTerms() != null
                ? CrmCodeValidator.trimToNull(request.getWarrantyTerms())
                : CrmCodeValidator.trimToNull(version.getWarrantyTerms()));
        contract.setOtherTerms(request.getOtherTerms() != null
                ? CrmCodeValidator.trimToNull(request.getOtherTerms())
                : CrmCodeValidator.trimToNull(version.getOtherTerms()));
        contract.setContractStatus(STATUS_DRAFT);
        contract.setLastChangeNo(0);
        contract.setRemarks(CrmCodeValidator.trimToNull(request.getRemarks()));
        contract.setVersion(1);
        prepareInsertAudit(contract, operatorId, now);
        contractMapper.insert(contract);
        for (CrmContractItem item : items)
        {
            contractItemMapper.insert(item);
        }
        if (version.getQuoteId() != null)
        {
            int touched = quoteMapper.touchQuoteConvertTime(version.getQuoteId(), companyId, now, operatorId);
            if (touched <= 0)
            {
                throw new ServiceException("报价单不存在或已被删除", HttpStatus.CONFLICT);
            }
        }
        return buildDetail(contract);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CrmContractDetailVO update(Long id, CrmContractDtos.UpdateRequest request, Long operatorId)
    {
        if (request == null)
        {
            throw new ServiceException("合同信息不能为空");
        }
        Long companyId = companyContext.currentCompanyId();
        CrmContract contract = lockAccessibleContract(id, companyId);
        OptimisticLockUtils.requireVersion(request.getVersion(), "合同");
        if (!Objects.equals(contract.getVersion(), request.getVersion()))
        {
            throw new ServiceException("合同已被他人修改或删除，请刷新后重试", HttpStatus.CONFLICT);
        }
        if (!STATUS_DRAFT.equals(contract.getContractStatus()))
        {
            throw new ServiceException("仅草稿状态的合同允许修改");
        }
        if (request.getCustomerId() != null && !Objects.equals(request.getCustomerId(), contract.getCustomerId()))
        {
            throw new ServiceException("不能修改合同所属客户");
        }
        if (request.getSourceQuoteId() != null && !Objects.equals(request.getSourceQuoteId(), contract.getSourceQuoteId()))
        {
            throw new ServiceException("不能修改合同来源报价");
        }
        if (request.getSourceQuoteVersionId() != null
                && !Objects.equals(request.getSourceQuoteVersionId(), contract.getSourceQuoteVersionId()))
        {
            throw new ServiceException("不能修改合同来源报价");
        }
        Long ownerEmployeeId = request.getOwnerEmployeeId();
        if (ownerEmployeeId == null)
        {
            throw new ServiceException("合同负责人不能为空");
        }
        employeeValidator.requireActiveEmployee(ownerEmployeeId, "合同负责人");
        CrmCustomerContact contact = request.getContactId() == null ? null
                : requireContact(request.getContactId(), contract.getCustomerId(), companyId);
        String contractName = CrmCodeValidator.requireText(request.getContractName(), "合同名称");
        String contractType = request.getContractType() == null ? contract.getContractType()
                : CrmCodeValidator.requireAllowed(request.getContractType(), CONTRACT_TYPES, "合同类型");
        String currencyCode = CrmCodeValidator.requireText(request.getCurrencyCode(), "合同币种");
        BigDecimal exchangeRate = normalizeExchangeRate(request.getExchangeRate());
        int taxIncluded = request.getTaxIncluded() == null ? normalizeTaxIncluded(contract.getTaxIncluded())
                : normalizeTaxIncluded(request.getTaxIncluded());
        validateDateRange(request.getEffectiveDate(), request.getExpiryDate());

        LocalDateTime now = LocalDateTime.now();
        List<CrmContractItem> existingItems = safeList(contractItemMapper.selectByContractId(id, companyId));
        Map<Integer, Long> sourceQuoteItemIdByLine = new HashMap<>();
        for (CrmContractItem item : existingItems)
        {
            if (item.getLineNo() != null)
            {
                sourceQuoteItemIdByLine.put(item.getLineNo(), item.getSourceQuoteItemId());
            }
        }
        List<CrmContractItem> items = buildContractItems(request.getItems(), sourceQuoteItemIdByLine, id,
                companyId, operatorId, now, taxIncluded);
        BigDecimal totalAmount = sumItemTotals(items);

        contract.setContractName(contractName);
        contract.setContractType(contractType);
        contract.setDeptId(request.getDeptId());
        contract.setOwnerEmployeeId(ownerEmployeeId);
        contract.setContactId(request.getContactId());
        contract.setCustomerContactNameSnapshot(contact == null ? null
                : CrmCodeValidator.trimToNull(contact.getContactName()));
        contract.setSellerNameSnapshot(CrmCodeValidator.trimToNull(request.getSellerNameSnapshot()));
        contract.setCurrencyCode(currencyCode);
        contract.setExchangeRate(exchangeRate);
        contract.setTaxIncluded(taxIncluded);
        contract.setOriginalAmount(totalAmount);
        contract.setCurrentAmount(totalAmount);
        contract.setSignedDate(request.getSignedDate());
        contract.setEffectiveDate(request.getEffectiveDate());
        contract.setExpiryDate(request.getExpiryDate());
        contract.setDeliveryDate(request.getDeliveryDate());
        contract.setPaymentTerms(CrmCodeValidator.trimToNull(request.getPaymentTerms()));
        contract.setDeliveryTerms(CrmCodeValidator.trimToNull(request.getDeliveryTerms()));
        contract.setWarrantyTerms(CrmCodeValidator.trimToNull(request.getWarrantyTerms()));
        contract.setOtherTerms(CrmCodeValidator.trimToNull(request.getOtherTerms()));
        contract.setRemarks(CrmCodeValidator.trimToNull(request.getRemarks()));
        contract.setUpdateBy(operatorId);
        contract.setUpdateTime(now);
        contract.setVersion(request.getVersion());
        OptimisticLockUtils.checkUpdated(contractMapper.updateById(contract), "合同");

        contractItemMapper.deleteByContract(id, companyId);
        for (CrmContractItem item : items)
        {
            contractItemMapper.insert(item);
        }
        return buildDetail(contract);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CrmContractDetailVO submit(Long id, CrmContractDtos.SubmitRequest request, Long operatorId)
    {
        Long companyId = companyContext.currentCompanyId();
        CrmContract contract = lockAccessibleContract(id, companyId);
        if (request != null)
        {
            checkOptionalVersion(request.version(), contract.getVersion());
        }
        if (!STATUS_DRAFT.equals(contract.getContractStatus()))
        {
            throw new ServiceException("仅草稿状态的合同允许提交审批");
        }
        LocalDateTime now = LocalDateTime.now();
        int round = approvalMapper.selectMaxRound(id, null, companyId) + 1;
        contract.setContractStatus(STATUS_PENDING_APPROVAL);
        contract.setUpdateBy(operatorId);
        contract.setUpdateTime(now);
        OptimisticLockUtils.checkUpdated(contractMapper.updateById(contract), "合同");
        String comment = request == null ? null : CrmCodeValidator.trimToNull(request.comment());
        insertApproval(contract, null, round, APPROVAL_SUBMIT, null, comment, operatorId, now);
        return buildDetail(contract);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CrmContractDetailVO approve(Long id, CrmContractDtos.ApproveRequest request, Long operatorId)
    {
        Long companyId = companyContext.currentCompanyId();
        CrmContract contract = lockAccessibleContract(id, companyId);
        if (request != null)
        {
            checkOptionalVersion(request.version(), contract.getVersion());
            if (request.approverEmployeeId() != null)
            {
                employeeValidator.requireActiveEmployee(request.approverEmployeeId(), "审批人");
            }
        }
        if (!STATUS_PENDING_APPROVAL.equals(contract.getContractStatus()))
        {
            throw new ServiceException("仅待审批状态的合同允许审批");
        }
        LocalDateTime now = LocalDateTime.now();
        int round = Math.max(1, approvalMapper.selectMaxRound(id, null, companyId));
        contract.setContractStatus(STATUS_APPROVED);
        contract.setUpdateBy(operatorId);
        contract.setUpdateTime(now);
        OptimisticLockUtils.checkUpdated(contractMapper.updateById(contract), "合同");
        Long approverEmployeeId = request == null ? null : request.approverEmployeeId();
        String comment = request == null ? null : CrmCodeValidator.trimToNull(request.comment());
        insertApproval(contract, null, round, APPROVAL_APPROVE, approverEmployeeId, comment, operatorId, now);
        return buildDetail(contract);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CrmContractDetailVO reject(Long id, CrmContractDtos.RejectRequest request, Long operatorId)
    {
        if (request == null)
        {
            throw new ServiceException("驳回原因不能为空");
        }
        String reason = CrmCodeValidator.requireText(request.rejectReason(), "驳回原因");
        Long companyId = companyContext.currentCompanyId();
        CrmContract contract = lockAccessibleContract(id, companyId);
        checkOptionalVersion(request.version(), contract.getVersion());
        if (request.approverEmployeeId() != null)
        {
            employeeValidator.requireActiveEmployee(request.approverEmployeeId(), "审批人");
        }
        if (!STATUS_PENDING_APPROVAL.equals(contract.getContractStatus()))
        {
            throw new ServiceException("仅待审批状态的合同允许驳回");
        }
        LocalDateTime now = LocalDateTime.now();
        int round = Math.max(1, approvalMapper.selectMaxRound(id, null, companyId));
        contract.setContractStatus(STATUS_DRAFT);
        contract.setUpdateBy(operatorId);
        contract.setUpdateTime(now);
        OptimisticLockUtils.checkUpdated(contractMapper.updateById(contract), "合同");
        insertApproval(contract, null, round, APPROVAL_REJECT, request.approverEmployeeId(), reason, operatorId, now);
        return buildDetail(contract);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CrmContractDetailVO activate(Long id, CrmContractDtos.ActivateRequest request, Long operatorId)
    {
        Long companyId = companyContext.currentCompanyId();
        CrmContract contract = lockAccessibleContract(id, companyId);
        if (request != null)
        {
            checkOptionalVersion(request.version(), contract.getVersion());
        }
        String status = contract.getContractStatus();
        if (!STATUS_APPROVED.equals(status) && !STATUS_PENDING_SIGNATURE.equals(status))
        {
            throw new ServiceException("仅已审批或待签署状态的合同允许生效");
        }
        CrmContractApproval latestApproval = approvalMapper.selectLatestContractApproval(id, companyId);
        if (latestApproval == null || !APPROVAL_APPROVE.equals(latestApproval.getApprovalAction()))
        {
            throw new ServiceException("合同审批尚未通过，不能生效");
        }
        Long signedContractFileId = request != null && request.signedContractFileId() != null
                ? request.signedContractFileId() : contract.getSignedContractFileId();
        if (signedContractFileId == null)
        {
            throw new ServiceException("正式合同文件不能为空");
        }
        if (contractMapper.countUsableFile(signedContractFileId, companyId) <= 0)
        {
            throw new ServiceException("正式合同文件不存在或已删除");
        }
        LocalDate signedDate = request != null && request.signedDate() != null
                ? request.signedDate() : contract.getSignedDate();
        if (signedDate == null)
        {
            throw new ServiceException("合同签署日期不能为空");
        }
        LocalDate effectiveDate = request != null && request.effectiveDate() != null
                ? request.effectiveDate() : signedDate;
        validateDateRange(effectiveDate, contract.getExpiryDate());
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime signedAt = request != null && request.signedAt() != null ? request.signedAt()
                : (contract.getSignedAt() != null ? contract.getSignedAt() : now);
        contract.setContractStatus(STATUS_ACTIVE);
        contract.setSignedContractFileId(signedContractFileId);
        contract.setSignedDate(signedDate);
        contract.setSignedAt(signedAt);
        contract.setEffectiveDate(effectiveDate);
        contract.setUpdateBy(operatorId);
        contract.setUpdateTime(now);
        OptimisticLockUtils.checkUpdated(contractMapper.updateById(contract), "合同");
        return buildDetail(contract);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CrmContractChangeVO createChange(Long id, CrmContractDtos.ChangeCreateRequest request, Long operatorId)
    {
        if (request == null)
        {
            throw new ServiceException("变更信息不能为空");
        }
        Long companyId = companyContext.currentCompanyId();
        CrmContract contract = lockAccessibleContract(id, companyId);
        if (request.getVersion() != null)
        {
            checkOptionalVersion(request.getVersion(), contract.getVersion());
        }
        if (!STATUS_ACTIVE.equals(contract.getContractStatus()))
        {
            throw new ServiceException("仅已生效合同允许发起变更");
        }
        if (changeMapper.countOpenChanges(id, companyId) > 0)
        {
            throw new ServiceException("存在未完成的合同变更单，不能重复创建");
        }
        String changeType = CrmCodeValidator.requireAllowed(request.getChangeType(), CHANGE_TYPES, "变更类型");
        String changeTitle = CrmCodeValidator.requireText(request.getChangeTitle(), "变更标题");
        String changeReason = CrmCodeValidator.requireText(request.getChangeReason(), "变更原因");
        String oldCurrency = CrmCodeValidator.trimToNull(contract.getCurrencyCode());
        String newCurrency = CrmCodeValidator.trimToNull(request.getNewCurrencyCode());
        if (newCurrency == null)
        {
            newCurrency = oldCurrency;
        }
        if (newCurrency == null)
        {
            throw new ServiceException("变更后币种不能为空");
        }
        List<CrmContractItem> existingItems = safeList(contractItemMapper.selectByContractId(id, companyId));
        Map<Long, CrmContractItem> existingById = new LinkedHashMap<>();
        for (CrmContractItem item : existingItems)
        {
            if (item.getId() != null)
            {
                existingById.put(item.getId(), item);
            }
        }
        LocalDateTime now = LocalDateTime.now();
        Long changeId = IdWorker.getId();
        int taxIncluded = normalizeTaxIncluded(contract.getTaxIncluded());
        ChangePlan plan = buildChangeItems(request.getItems(), existingItems, existingById, changeId, companyId,
                operatorId, now, taxIncluded);

        int currentLast = contract.getLastChangeNo() == null ? 0 : contract.getLastChangeNo();
        int maxSeq = changeMapper.selectMaxChangeSeq(id, companyId);
        int changeSeq = Math.max(currentLast, maxSeq) + 1;
        int versionBefore = contract.getContractVersion() == null ? 1 : contract.getContractVersion();
        CrmContractChange change = new CrmContractChange();
        change.setId(changeId);
        change.setCompanyId(companyId);
        change.setChangeNo(numberService.next(RULE_CONTRACT_CHANGE, changeId));
        change.setContractId(id);
        change.setChangeSeq(changeSeq);
        change.setChangeType(changeType);
        change.setChangeTitle(changeTitle);
        change.setChangeReason(changeReason);
        change.setContractVersionBefore(versionBefore);
        change.setContractVersionAfter(null);
        change.setOldAmount(zeroIfNull(contract.getCurrentAmount()));
        change.setNewAmount(plan.newAmount());
        change.setOldCurrencyCode(oldCurrency);
        change.setNewCurrencyCode(newCurrency);
        change.setEffectiveDate(request.getEffectiveDate());
        change.setChangeStatus(CHANGE_DRAFT);
        change.setSubmittedAt(null);
        change.setApprovedAt(null);
        change.setAppliedBy(null);
        change.setAppliedAt(null);
        change.setRemarks(CrmCodeValidator.trimToNull(request.getRemarks()));
        change.setVersion(1);
        prepareInsertAudit(change, operatorId, now);
        changeMapper.insert(change);
        for (CrmContractChangeItem item : plan.items())
        {
            changeItemMapper.insert(item);
        }
        return CrmContractChangeVO.from(change, plan.items());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CrmContractChangeVO submitChange(Long changeId, CrmContractDtos.SubmitRequest request, Long operatorId)
    {
        Long companyId = companyContext.currentCompanyId();
        CrmContractChange change = lockAccessibleChange(changeId, companyId);
        CrmContract contract = lockContractForChange(change, companyId);
        if (request != null)
        {
            checkOptionalChangeVersion(request.version(), change.getVersion());
        }
        if (!CHANGE_DRAFT.equals(change.getChangeStatus()))
        {
            throw new ServiceException("仅草稿状态的合同变更单允许提交审批");
        }
        if (!STATUS_ACTIVE.equals(contract.getContractStatus()))
        {
            throw new ServiceException("仅已生效合同允许提交变更审批");
        }
        LocalDateTime now = LocalDateTime.now();
        int round = approvalMapper.selectMaxRound(contract.getId(), changeId, companyId) + 1;
        change.setChangeStatus(CHANGE_PENDING_APPROVAL);
        change.setSubmittedAt(now);
        change.setUpdateBy(operatorId);
        change.setUpdateTime(now);
        OptimisticLockUtils.checkUpdated(changeMapper.updateById(change), "合同变更单");
        String comment = request == null ? null : CrmCodeValidator.trimToNull(request.comment());
        insertApproval(contract, changeId, round, APPROVAL_SUBMIT, null, comment, operatorId, now);
        return changeDetail(change, companyId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CrmContractChangeVO approveChange(Long changeId, CrmContractDtos.ApproveRequest request, Long operatorId)
    {
        Long companyId = companyContext.currentCompanyId();
        CrmContractChange change = lockAccessibleChange(changeId, companyId);
        CrmContract contract = lockContractForChange(change, companyId);
        if (request != null)
        {
            checkOptionalChangeVersion(request.version(), change.getVersion());
            if (request.approverEmployeeId() != null)
            {
                employeeValidator.requireActiveEmployee(request.approverEmployeeId(), "审批人");
            }
        }
        if (!CHANGE_PENDING_APPROVAL.equals(change.getChangeStatus()))
        {
            throw new ServiceException("仅待审批状态的合同变更单允许审批");
        }
        LocalDateTime now = LocalDateTime.now();
        int round = Math.max(1, approvalMapper.selectMaxRound(contract.getId(), changeId, companyId));
        change.setChangeStatus(CHANGE_APPROVED);
        change.setApprovedAt(now);
        change.setUpdateBy(operatorId);
        change.setUpdateTime(now);
        OptimisticLockUtils.checkUpdated(changeMapper.updateById(change), "合同变更单");
        Long approverEmployeeId = request == null ? null : request.approverEmployeeId();
        String comment = request == null ? null : CrmCodeValidator.trimToNull(request.comment());
        insertApproval(contract, changeId, round, APPROVAL_APPROVE, approverEmployeeId, comment, operatorId, now);
        return changeDetail(change, companyId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CrmContractChangeVO rejectChange(Long changeId, CrmContractDtos.RejectRequest request, Long operatorId)
    {
        if (request == null)
        {
            throw new ServiceException("驳回原因不能为空");
        }
        String reason = CrmCodeValidator.requireText(request.rejectReason(), "驳回原因");
        Long companyId = companyContext.currentCompanyId();
        CrmContractChange change = lockAccessibleChange(changeId, companyId);
        CrmContract contract = lockContractForChange(change, companyId);
        checkOptionalChangeVersion(request.version(), change.getVersion());
        if (request.approverEmployeeId() != null)
        {
            employeeValidator.requireActiveEmployee(request.approverEmployeeId(), "审批人");
        }
        if (!CHANGE_PENDING_APPROVAL.equals(change.getChangeStatus()))
        {
            throw new ServiceException("仅待审批状态的合同变更单允许驳回");
        }
        LocalDateTime now = LocalDateTime.now();
        int round = Math.max(1, approvalMapper.selectMaxRound(contract.getId(), changeId, companyId));
        change.setChangeStatus(CHANGE_REJECTED);
        change.setUpdateBy(operatorId);
        change.setUpdateTime(now);
        OptimisticLockUtils.checkUpdated(changeMapper.updateById(change), "合同变更单");
        insertApproval(contract, changeId, round, APPROVAL_REJECT, request.approverEmployeeId(), reason, operatorId,
                now);
        return changeDetail(change, companyId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CrmContractChangeVO applyChange(Long changeId, CrmContractDtos.ChangeApplyRequest request, Long operatorId)
    {
        Long companyId = companyContext.currentCompanyId();
        CrmContractChange change = changeMapper.selectForUpdate(changeId, companyId);
        if (change == null || !Objects.equals(companyId, change.getCompanyId()))
        {
            throw new ServiceException("合同变更单不存在");
        }
        Long contractId = change.getContractId();
        if (contractId == null)
        {
            throw new ServiceException("合同变更单缺少合同信息");
        }
        CrmContract contract = contractMapper.selectForUpdate(contractId, companyId);
        if (contract == null || !Objects.equals(companyId, contract.getCompanyId()))
        {
            throw new ServiceException("合同不存在");
        }
        dataScopeSupport.assertAccessible(companyId, contract.getDeptId(), contract.getOwnerEmployeeId(), PERM_LIST);
        if (CHANGE_APPLIED.equals(change.getChangeStatus()))
        {
            throw new ServiceException("合同变更单已应用，不能重复应用", HttpStatus.CONFLICT);
        }
        if (!CHANGE_APPROVED.equals(change.getChangeStatus()))
        {
            throw new ServiceException("仅已批准的合同变更单允许应用");
        }
        if (!STATUS_ACTIVE.equals(contract.getContractStatus()))
        {
            throw new ServiceException("当前合同状态不允许应用变更");
        }
        if (request != null)
        {
            if (request.version() != null)
            {
                checkOptionalVersion(request.version(), contract.getVersion());
            }
            if (request.contractVersion() != null
                    && !Objects.equals(request.contractVersion(), contract.getContractVersion()))
            {
                throw new ServiceException("合同版本已发生变化，请刷新后重新提交变更", HttpStatus.CONFLICT);
            }
            if (request.changeVersion() != null && !Objects.equals(request.changeVersion(), change.getVersion()))
            {
                throw new ServiceException("合同变更单已被修改，请刷新后重试", HttpStatus.CONFLICT);
            }
        }
        int currentContractVersion = contract.getContractVersion() == null ? 1 : contract.getContractVersion();
        if (change.getContractVersionBefore() == null
                || !Objects.equals(change.getContractVersionBefore(), currentContractVersion))
        {
            throw new ServiceException("合同版本已发生变化，请刷新后重新提交变更", HttpStatus.CONFLICT);
        }
        List<CrmContractItem> existingItems = safeList(contractItemMapper.selectByContractId(contractId, companyId));
        List<CrmContractChangeItem> changeItems = safeList(changeItemMapper.selectByChangeId(changeId, companyId));
        if (changeItems.isEmpty())
        {
            throw new ServiceException("合同变更明细不能为空");
        }
        LocalDateTime now = LocalDateTime.now();
        int taxIncluded = normalizeTaxIncluded(contract.getTaxIncluded());
        Map<Long, CrmContractItem> existingById = new LinkedHashMap<>();
        Map<Long, BigDecimal> resultingTotals = new LinkedHashMap<>();
        int maxLineNo = 0;
        for (CrmContractItem item : existingItems)
        {
            if (item.getId() != null)
            {
                existingById.put(item.getId(), item);
                resultingTotals.put(item.getId(), zeroIfNull(item.getTotalAmount()));
            }
            if (item.getLineNo() != null && item.getLineNo() > maxLineNo)
            {
                maxLineNo = item.getLineNo();
            }
        }
        int nextAddLineNo = maxLineNo + 1;
        BigDecimal addedTotal = ZERO;
        for (CrmContractChangeItem ci : changeItems)
        {
            String action = CrmCodeValidator.requireAllowed(ci.getChangeAction(), CHANGE_ACTIONS, "变更操作");
            if (ACTION_ADD.equals(action))
            {
                String productCode = CrmCodeValidator.requireText(ci.getNewProductCode(), "产品编码");
                String productName = CrmCodeValidator.requireText(ci.getNewProductName(), "产品名称");
                String unitCode = CrmCodeValidator.requireText(ci.getNewUnitCode(), "计量单位");
                BigDecimal quantity = ci.getNewQuantity();
                BigDecimal unitPrice = ci.getNewUnitPrice();
                BigDecimal discountRate = ci.getNewDiscountRate() == null ? ONE : ci.getNewDiscountRate();
                BigDecimal taxRate = ci.getNewTaxRate() == null ? ZERO : ci.getNewTaxRate();
                validateItemPricing(quantity, unitPrice, discountRate, taxRate);
                Amounts amounts = calculateAmounts(quantity, unitPrice, discountRate, taxRate, taxIncluded);
                CrmContractItem newItem = new CrmContractItem();
                newItem.setId(IdWorker.getId());
                newItem.setCompanyId(companyId);
                newItem.setContractId(contractId);
                newItem.setLineNo(nextAddLineNo++);
                newItem.setSourceQuoteItemId(null);
                newItem.setProductId(ci.getNewProductId());
                newItem.setProductCode(productCode);
                newItem.setProductName(productName);
                newItem.setSpecification(CrmCodeValidator.trimToNull(ci.getNewSpecification()));
                newItem.setUnitCode(unitCode);
                newItem.setQuantity(scale6(quantity));
                newItem.setUnitPrice(scale6(unitPrice));
                newItem.setDiscountRate(scale6(discountRate));
                newItem.setTaxRate(scale6(taxRate));
                newItem.setDiscountAmount(amounts.discountAmount());
                newItem.setUntaxedAmount(amounts.untaxedAmount());
                newItem.setTaxAmount(amounts.taxAmount());
                newItem.setTotalAmount(amounts.totalAmount());
                newItem.setDeliveryDate(ci.getNewDeliveryDate());
                newItem.setRemarks(CrmCodeValidator.trimToNull(ci.getRemarks()));
                prepareInsertAudit(newItem, operatorId, now);
                contractItemMapper.insert(newItem);
                addedTotal = addedTotal.add(amounts.totalAmount());
            }
            else if (ACTION_UPDATE.equals(action))
            {
                CrmContractItem existing = requireExistingItemForChange(ci, existingById);
                validateSnapshotMatches(existing, ci);
                BigDecimal quantity = ci.getNewQuantity() != null ? ci.getNewQuantity() : existing.getQuantity();
                BigDecimal unitPrice = ci.getNewUnitPrice() != null ? ci.getNewUnitPrice() : existing.getUnitPrice();
                BigDecimal discountRate = ci.getNewDiscountRate() != null ? ci.getNewDiscountRate()
                        : (existing.getDiscountRate() == null ? ONE : existing.getDiscountRate());
                BigDecimal taxRate = ci.getNewTaxRate() != null ? ci.getNewTaxRate()
                        : (existing.getTaxRate() == null ? ZERO : existing.getTaxRate());
                validateItemPricing(quantity, unitPrice, discountRate, taxRate);
                String productCode = CrmCodeValidator.trimToNull(ci.getNewProductCode()) != null
                        ? CrmCodeValidator.requireText(ci.getNewProductCode(), "产品编码") : existing.getProductCode();
                String productName = CrmCodeValidator.trimToNull(ci.getNewProductName()) != null
                        ? CrmCodeValidator.requireText(ci.getNewProductName(), "产品名称") : existing.getProductName();
                String unitCode = CrmCodeValidator.trimToNull(ci.getNewUnitCode()) != null
                        ? CrmCodeValidator.requireText(ci.getNewUnitCode(), "计量单位") : existing.getUnitCode();
                Amounts amounts = calculateAmounts(quantity, unitPrice, discountRate, taxRate, taxIncluded);
                existing.setProductId(ci.getNewProductId() != null ? ci.getNewProductId() : existing.getProductId());
                existing.setProductCode(productCode);
                existing.setProductName(productName);
                existing.setSpecification(ci.getNewSpecification() != null
                        ? CrmCodeValidator.trimToNull(ci.getNewSpecification()) : existing.getSpecification());
                existing.setUnitCode(unitCode);
                existing.setQuantity(scale6(quantity));
                existing.setUnitPrice(scale6(unitPrice));
                existing.setDiscountRate(scale6(discountRate));
                existing.setTaxRate(scale6(taxRate));
                existing.setDiscountAmount(amounts.discountAmount());
                existing.setUntaxedAmount(amounts.untaxedAmount());
                existing.setTaxAmount(amounts.taxAmount());
                existing.setTotalAmount(amounts.totalAmount());
                existing.setDeliveryDate(ci.getNewDeliveryDate() != null
                        ? ci.getNewDeliveryDate() : existing.getDeliveryDate());
                existing.setUpdateBy(operatorId);
                existing.setUpdateTime(now);
                OptimisticLockUtils.checkUpdated(contractItemMapper.updateById(existing), "合同明细");
                resultingTotals.put(existing.getId(), amounts.totalAmount());
            }
            else
            {
                CrmContractItem existing = requireExistingItemForChange(ci, existingById);
                validateSnapshotMatches(existing, ci);
                int deleted = contractItemMapper.deleteItem(existing.getId(), contractId, companyId);
                if (deleted <= 0)
                {
                    throw new ServiceException("合同明细删除失败，请刷新后重试", HttpStatus.CONFLICT);
                }
                existingById.remove(existing.getId());
                resultingTotals.remove(existing.getId());
            }
        }
        BigDecimal computedNewAmount = addedTotal;
        for (BigDecimal amount : resultingTotals.values())
        {
            computedNewAmount = computedNewAmount.add(zeroIfNull(amount));
        }
        if (change.getNewAmount() == null || computedNewAmount.compareTo(change.getNewAmount()) != 0)
        {
            throw new ServiceException("变更金额与变更明细不一致，请重新发起变更", HttpStatus.CONFLICT);
        }

        contract.setCurrentAmount(change.getNewAmount());
        String newCurrency = CrmCodeValidator.trimToNull(change.getNewCurrencyCode());
        if (newCurrency != null)
        {
            contract.setCurrencyCode(newCurrency);
        }
        contract.setContractVersion(currentContractVersion + 1);
        contract.setLastChangeNo(change.getChangeSeq());
        contract.setUpdateBy(operatorId);
        contract.setUpdateTime(now);
        OptimisticLockUtils.checkUpdated(contractMapper.updateById(contract), "合同");

        change.setChangeStatus(CHANGE_APPLIED);
        change.setContractVersionAfter(currentContractVersion + 1);
        change.setAppliedBy(operatorId);
        change.setAppliedAt(now);
        change.setUpdateBy(operatorId);
        change.setUpdateTime(now);
        OptimisticLockUtils.checkUpdated(changeMapper.updateById(change), "合同变更单");
        return CrmContractChangeVO.from(change, changeItems);
    }

    @Override
    public List<CrmContractChangeVO> listChanges(Long contractId)
    {
        Long companyId = companyContext.currentCompanyId();
        requireAccessibleContract(contractId, companyId);
        List<CrmContractChange> changes = safeList(changeMapper.selectByContractId(contractId, companyId));
        List<CrmContractChangeVO> result = new ArrayList<>();
        for (CrmContractChange change : changes)
        {
            List<CrmContractChangeItem> items = safeList(changeItemMapper.selectByChangeId(change.getId(), companyId));
            result.add(CrmContractChangeVO.from(change, items));
        }
        return result;
    }

    @Override
    public CrmContractQuoteVersionVO getQuoteVersionAvailability(Long quoteVersionId)
    {
        if (quoteVersionId == null)
        {
            throw new ServiceException("报价版本不能为空");
        }
        Long companyId = companyContext.currentCompanyId();
        CrmQuoteVersionRow row = quoteMapper.selectQuoteVersion(quoteVersionId, companyId);
        if (row == null)
        {
            throw new ServiceException("报价版本不存在");
        }
        return buildQuoteVersionVO(row, companyId);
    }

    private CrmContractDetailVO buildDetail(CrmContract contract)
    {
        Long companyId = contract.getCompanyId();
        List<CrmContractItem> items = safeList(contractItemMapper.selectByContractId(contract.getId(), companyId));
        List<CrmContractApproval> approvals = safeList(approvalMapper.selectByContractId(contract.getId(), companyId));
        List<CrmContractChange> changes = safeList(changeMapper.selectByContractId(contract.getId(), companyId));
        List<CrmContractApprovalVO> approvalVOs = approvals.stream().map(CrmContractApprovalVO::from).toList();
        List<CrmContractChangeListVO> changeVOs = changes.stream().map(CrmContractChangeListVO::from).toList();
        return CrmContractDetailVO.from(contract, items, approvalVOs, changeVOs, loadSourceQuote(contract));
    }

    private CrmContractQuoteVersionVO loadSourceQuote(CrmContract contract)
    {
        if (contract.getSourceQuoteVersionId() == null)
        {
            return null;
        }
        CrmQuoteVersionRow row = quoteMapper.selectQuoteVersion(contract.getSourceQuoteVersionId(),
                contract.getCompanyId());
        if (row == null)
        {
            return null;
        }
        return buildQuoteVersionVO(row, contract.getCompanyId());
    }

    private CrmContractQuoteVersionVO buildQuoteVersionVO(CrmQuoteVersionRow row, Long companyId)
    {
        BigDecimal occupied = zeroIfNull(quoteMapper.sumOccupiedContractAmount(row.getId(), companyId));
        BigDecimal total = zeroIfNull(row.getTotalAmount());
        return CrmContractQuoteVersionVO.from(row, occupied, total.subtract(occupied));
    }

    private CrmContract requireAccessibleContract(Long id, Long companyId)
    {
        CrmContract contract = contractMapper.selectById(id);
        if (contract == null || !Objects.equals(companyId, contract.getCompanyId()))
        {
            throw new ServiceException("合同不存在");
        }
        dataScopeSupport.assertAccessible(companyId, contract.getDeptId(), contract.getOwnerEmployeeId(), PERM_LIST);
        return contract;
    }

    private CrmContract lockAccessibleContract(Long id, Long companyId)
    {
        CrmContract contract = contractMapper.selectForUpdate(id, companyId);
        if (contract == null || !Objects.equals(companyId, contract.getCompanyId()))
        {
            throw new ServiceException("合同不存在");
        }
        dataScopeSupport.assertAccessible(companyId, contract.getDeptId(), contract.getOwnerEmployeeId(), PERM_LIST);
        return contract;
    }

    private CrmCustomerContact requireContact(Long contactId, Long customerId, Long companyId)
    {
        CrmCustomerContact contact = customerContactMapper.selectById(contactId);
        if (contact == null || !Objects.equals(companyId, contact.getCompanyId())
                || !Objects.equals(customerId, contact.getCustomerId()))
        {
            throw new ServiceException("客户联系人不存在或不属于该客户");
        }
        return contact;
    }

    private List<CrmContractItem> buildContractItems(List<CrmContractDtos.ContractItemRequest> requests,
            Map<Integer, Long> sourceQuoteItemIdByLine, Long contractId, Long companyId, Long operatorId,
            LocalDateTime now, int taxIncluded)
    {
        if (requests == null || requests.isEmpty())
        {
            throw new ServiceException("合同明细不能为空");
        }
        List<CrmContractItem> items = new ArrayList<>();
        Set<Integer> lineNos = new HashSet<>();
        for (CrmContractDtos.ContractItemRequest request : requests)
        {
            if (request == null)
            {
                throw new ServiceException("合同明细不能为空");
            }
            Integer lineNo = request.getLineNo();
            if (lineNo == null || lineNo <= 0)
            {
                throw new ServiceException("明细行号不合法");
            }
            if (!lineNos.add(lineNo))
            {
                throw new ServiceException("合同明细行号不能重复");
            }
            String productCode = CrmCodeValidator.requireText(request.getProductCode(), "产品编码");
            String productName = CrmCodeValidator.requireText(request.getProductName(), "产品名称");
            String unitCode = CrmCodeValidator.requireText(request.getUnitCode(), "计量单位");
            validateItemPricing(request.getQuantity(), request.getUnitPrice(), request.getDiscountRate(),
                    request.getTaxRate());
            CrmContractItem item = new CrmContractItem();
            item.setId(IdWorker.getId());
            item.setCompanyId(companyId);
            item.setContractId(contractId);
            item.setLineNo(lineNo);
            item.setSourceQuoteItemId(sourceQuoteItemIdByLine == null ? null : sourceQuoteItemIdByLine.get(lineNo));
            item.setProductId(request.getProductId());
            item.setProductCode(productCode);
            item.setProductName(productName);
            item.setSpecification(CrmCodeValidator.trimToNull(request.getSpecification()));
            item.setUnitCode(unitCode);
            item.setQuantity(scale6(request.getQuantity()));
            item.setUnitPrice(scale6(request.getUnitPrice()));
            item.setDiscountRate(scale6(request.getDiscountRate() == null ? ONE : request.getDiscountRate()));
            item.setTaxRate(scale6(request.getTaxRate() == null ? ZERO : request.getTaxRate()));
            item.setDeliveryDate(request.getDeliveryDate());
            item.setRemarks(CrmCodeValidator.trimToNull(request.getRemarks()));
            applyAmounts(item, taxIncluded);
            prepareInsertAudit(item, operatorId, now);
            items.add(item);
        }
        return items;
    }

    private List<CrmContractItem> buildQuoteContractItems(List<CrmQuoteItemRow> quoteItems,
            List<CrmContractDtos.QuoteItemRequest> requestItems, CrmQuoteVersionRow version, Long contractId,
            Long companyId, Long operatorId, LocalDateTime now, int taxIncluded)
    {
        Map<Long, CrmQuoteItemRow> quoteById = new LinkedHashMap<>();
        for (CrmQuoteItemRow row : quoteItems)
        {
            if (row.getId() != null)
            {
                quoteById.put(row.getId(), row);
            }
        }
        List<CrmContractItem> items = new ArrayList<>();
        Set<Integer> usedLineNos = new HashSet<>();
        int fallbackLineNo = 1;
        if (requestItems == null || requestItems.isEmpty())
        {
            for (CrmQuoteItemRow quoteItem : quoteItems)
            {
                if (quoteItem.getId() == null)
                {
                    throw new ServiceException("报价明细缺少主键，不能转合同");
                }
                int lineNo = resolveLineNo(quoteItem.getLineNo(), usedLineNos, fallbackLineNo);
                fallbackLineNo = Math.max(fallbackLineNo, lineNo + 1);
                CrmContractItem item = new CrmContractItem();
                item.setId(IdWorker.getId());
                item.setCompanyId(companyId);
                item.setContractId(contractId);
                item.setLineNo(lineNo);
                item.setSourceQuoteItemId(quoteItem.getId());
                item.setProductId(quoteItem.getProductId());
                item.setProductCode(CrmCodeValidator.requireText(quoteItem.getProductCode(), "报价产品编码"));
                item.setProductName(CrmCodeValidator.requireText(quoteItem.getProductName(), "报价产品名称"));
                item.setSpecification(CrmCodeValidator.trimToNull(quoteItem.getSpecification()));
                item.setUnitCode(CrmCodeValidator.requireText(quoteItem.getUnitCode(), "报价计量单位"));
                BigDecimal quantity = quoteItem.getQuantity();
                BigDecimal unitPrice = quoteItem.getUnitPrice();
                BigDecimal discountRate = quoteItem.getDiscountRate() == null ? ONE : quoteItem.getDiscountRate();
                BigDecimal taxRate = quoteItem.getTaxRate() == null ? ZERO : quoteItem.getTaxRate();
                validateItemPricing(quantity, unitPrice, discountRate, taxRate);
                item.setQuantity(scale6(quantity));
                item.setUnitPrice(scale6(unitPrice));
                item.setDiscountRate(scale6(discountRate));
                item.setTaxRate(scale6(taxRate));
                item.setDeliveryDate(version.getDeliveryDate());
                item.setRemarks(CrmCodeValidator.trimToNull(quoteItem.getRemarks()));
                applyAmounts(item, taxIncluded);
                prepareInsertAudit(item, operatorId, now);
                items.add(item);
            }
            return items;
        }
        Set<Long> seenSourceItemIds = new HashSet<>();
        for (CrmContractDtos.QuoteItemRequest request : requestItems)
        {
            if (request == null || request.getSourceQuoteItemId() == null)
            {
                throw new ServiceException("来源报价明细不能为空");
            }
            Long sourceItemId = request.getSourceQuoteItemId();
            CrmQuoteItemRow quoteItem = quoteById.get(sourceItemId);
            if (quoteItem == null)
            {
                throw new ServiceException("来源报价明细不存在或不属于该报价版本");
            }
            if (!seenSourceItemIds.add(sourceItemId))
            {
                throw new ServiceException("报价明细不能重复");
            }
            BigDecimal quantity = request.getQuantity() != null ? request.getQuantity() : quoteItem.getQuantity();
            BigDecimal unitPrice = quoteItem.getUnitPrice();
            BigDecimal discountRate = quoteItem.getDiscountRate() == null ? ONE : quoteItem.getDiscountRate();
            BigDecimal taxRate = quoteItem.getTaxRate() == null ? ZERO : quoteItem.getTaxRate();
            validateItemPricing(quantity, unitPrice, discountRate, taxRate);
            int lineNo = resolveLineNo(quoteItem.getLineNo(), usedLineNos, fallbackLineNo);
            fallbackLineNo = Math.max(fallbackLineNo, lineNo + 1);
            CrmContractItem item = new CrmContractItem();
            item.setId(IdWorker.getId());
            item.setCompanyId(companyId);
            item.setContractId(contractId);
            item.setLineNo(lineNo);
            item.setSourceQuoteItemId(quoteItem.getId());
            item.setProductId(quoteItem.getProductId());
            item.setProductCode(CrmCodeValidator.requireText(quoteItem.getProductCode(), "报价产品编码"));
            item.setProductName(CrmCodeValidator.requireText(quoteItem.getProductName(), "报价产品名称"));
            item.setSpecification(CrmCodeValidator.trimToNull(quoteItem.getSpecification()));
            item.setUnitCode(CrmCodeValidator.requireText(quoteItem.getUnitCode(), "报价计量单位"));
            item.setQuantity(scale6(quantity));
            item.setUnitPrice(scale6(unitPrice));
            item.setDiscountRate(scale6(discountRate));
            item.setTaxRate(scale6(taxRate));
            item.setDeliveryDate(request.getDeliveryDate() != null ? request.getDeliveryDate()
                    : version.getDeliveryDate());
            item.setRemarks(request.getRemarks() != null ? CrmCodeValidator.trimToNull(request.getRemarks())
                    : CrmCodeValidator.trimToNull(quoteItem.getRemarks()));
            applyAmounts(item, taxIncluded);
            prepareInsertAudit(item, operatorId, now);
            items.add(item);
        }
        return items;
    }

    private int resolveLineNo(Integer preferred, Set<Integer> usedLineNos, int fallback)
    {
        if (preferred != null && preferred > 0 && usedLineNos.add(preferred))
        {
            return preferred;
        }
        int lineNo = fallback;
        while (!usedLineNos.add(lineNo))
        {
            lineNo++;
        }
        return lineNo;
    }

    private ChangePlan buildChangeItems(List<CrmContractDtos.ChangeItemRequest> requests,
            List<CrmContractItem> existingItems, Map<Long, CrmContractItem> existingById, Long changeId,
            Long companyId, Long operatorId, LocalDateTime now, int taxIncluded)
    {
        if (requests == null || requests.isEmpty())
        {
            throw new ServiceException("变更明细不能为空");
        }
        Map<Long, BigDecimal> resultingTotals = new LinkedHashMap<>();
        for (CrmContractItem item : existingItems)
        {
            if (item.getId() != null)
            {
                resultingTotals.put(item.getId(), zeroIfNull(item.getTotalAmount()));
            }
        }
        BigDecimal addedTotal = ZERO;
        Set<Long> referencedItemIds = new HashSet<>();
        List<CrmContractChangeItem> items = new ArrayList<>();
        int lineNo = 1;
        for (CrmContractDtos.ChangeItemRequest request : requests)
        {
            if (request == null)
            {
                throw new ServiceException("变更明细不能为空");
            }
            String action = CrmCodeValidator.requireAllowed(request.getChangeAction(), CHANGE_ACTIONS, "变更操作");
            CrmContractChangeItem ci = new CrmContractChangeItem();
            ci.setId(IdWorker.getId());
            ci.setCompanyId(companyId);
            ci.setChangeId(changeId);
            ci.setLineNo(lineNo++);
            ci.setChangeAction(action);
            ci.setRemarks(CrmCodeValidator.trimToNull(request.getRemarks()));
            prepareInsertAudit(ci, operatorId, now);
            if (ACTION_ADD.equals(action))
            {
                if (request.getContractItemId() != null)
                {
                    throw new ServiceException("新增变更明细不能指定原合同明细");
                }
                String productCode = CrmCodeValidator.requireText(request.getNewProductCode(), "产品编码");
                String productName = CrmCodeValidator.requireText(request.getNewProductName(), "产品名称");
                String unitCode = CrmCodeValidator.requireText(request.getNewUnitCode(), "计量单位");
                BigDecimal quantity = request.getNewQuantity();
                BigDecimal unitPrice = request.getNewUnitPrice();
                BigDecimal discountRate = request.getNewDiscountRate() == null ? ONE : request.getNewDiscountRate();
                BigDecimal taxRate = request.getNewTaxRate() == null ? ZERO : request.getNewTaxRate();
                validateItemPricing(quantity, unitPrice, discountRate, taxRate);
                Amounts amounts = calculateAmounts(quantity, unitPrice, discountRate, taxRate, taxIncluded);
                ci.setNewProductId(request.getNewProductId());
                ci.setNewProductCode(productCode);
                ci.setNewProductName(productName);
                ci.setNewSpecification(CrmCodeValidator.trimToNull(request.getNewSpecification()));
                ci.setNewUnitCode(unitCode);
                ci.setNewQuantity(scale6(quantity));
                ci.setNewUnitPrice(scale6(unitPrice));
                ci.setNewDiscountRate(scale6(discountRate));
                ci.setNewDiscountAmount(amounts.discountAmount());
                ci.setNewTaxRate(scale6(taxRate));
                ci.setNewUntaxedAmount(amounts.untaxedAmount());
                ci.setNewTaxAmount(amounts.taxAmount());
                ci.setNewTotalAmount(amounts.totalAmount());
                ci.setNewDeliveryDate(request.getNewDeliveryDate());
                addedTotal = addedTotal.add(amounts.totalAmount());
            }
            else
            {
                Long contractItemId = request.getContractItemId();
                if (contractItemId == null)
                {
                    throw new ServiceException("原合同明细不能为空");
                }
                CrmContractItem existing = existingById.get(contractItemId);
                if (existing == null)
                {
                    throw new ServiceException("原合同明细不存在或不属于该合同");
                }
                if (!referencedItemIds.add(contractItemId))
                {
                    throw new ServiceException("原合同明细不能重复变更");
                }
                ci.setContractItemId(contractItemId);
                fillOldSnapshot(ci, existing);
                if (ACTION_REMOVE.equals(action))
                {
                    resultingTotals.remove(contractItemId);
                }
                else
                {
                    BigDecimal quantity = request.getNewQuantity() != null ? request.getNewQuantity()
                            : existing.getQuantity();
                    BigDecimal unitPrice = request.getNewUnitPrice() != null ? request.getNewUnitPrice()
                            : existing.getUnitPrice();
                    BigDecimal discountRate = request.getNewDiscountRate() != null ? request.getNewDiscountRate()
                            : (existing.getDiscountRate() == null ? ONE : existing.getDiscountRate());
                    BigDecimal taxRate = request.getNewTaxRate() != null ? request.getNewTaxRate()
                            : (existing.getTaxRate() == null ? ZERO : existing.getTaxRate());
                    validateItemPricing(quantity, unitPrice, discountRate, taxRate);
                    String productCode = CrmCodeValidator.trimToNull(request.getNewProductCode()) != null
                            ? CrmCodeValidator.requireText(request.getNewProductCode(), "产品编码")
                            : CrmCodeValidator.requireText(existing.getProductCode(), "产品编码");
                    String productName = CrmCodeValidator.trimToNull(request.getNewProductName()) != null
                            ? CrmCodeValidator.requireText(request.getNewProductName(), "产品名称")
                            : CrmCodeValidator.requireText(existing.getProductName(), "产品名称");
                    String unitCode = CrmCodeValidator.trimToNull(request.getNewUnitCode()) != null
                            ? CrmCodeValidator.requireText(request.getNewUnitCode(), "计量单位")
                            : CrmCodeValidator.requireText(existing.getUnitCode(), "计量单位");
                    String specification = request.getNewSpecification() != null
                            ? CrmCodeValidator.trimToNull(request.getNewSpecification())
                            : existing.getSpecification();
                    LocalDate deliveryDate = request.getNewDeliveryDate() != null ? request.getNewDeliveryDate()
                            : existing.getDeliveryDate();
                    Amounts amounts = calculateAmounts(quantity, unitPrice, discountRate, taxRate, taxIncluded);
                    ci.setNewProductId(request.getNewProductId() != null ? request.getNewProductId()
                            : existing.getProductId());
                    ci.setNewProductCode(productCode);
                    ci.setNewProductName(productName);
                    ci.setNewSpecification(specification);
                    ci.setNewUnitCode(unitCode);
                    ci.setNewQuantity(scale6(quantity));
                    ci.setNewUnitPrice(scale6(unitPrice));
                    ci.setNewDiscountRate(scale6(discountRate));
                    ci.setNewDiscountAmount(amounts.discountAmount());
                    ci.setNewTaxRate(scale6(taxRate));
                    ci.setNewUntaxedAmount(amounts.untaxedAmount());
                    ci.setNewTaxAmount(amounts.taxAmount());
                    ci.setNewTotalAmount(amounts.totalAmount());
                    ci.setNewDeliveryDate(deliveryDate);
                    resultingTotals.put(contractItemId, amounts.totalAmount());
                }
            }
            items.add(ci);
        }
        BigDecimal newAmount = addedTotal;
        for (BigDecimal amount : resultingTotals.values())
        {
            newAmount = newAmount.add(zeroIfNull(amount));
        }
        return new ChangePlan(items, newAmount);
    }

    private void fillOldSnapshot(CrmContractChangeItem ci, CrmContractItem existing)
    {
        ci.setOldProductId(existing.getProductId());
        ci.setOldProductCode(existing.getProductCode());
        ci.setOldProductName(existing.getProductName());
        ci.setOldSpecification(existing.getSpecification());
        ci.setOldUnitCode(existing.getUnitCode());
        ci.setOldQuantity(existing.getQuantity());
        ci.setOldUnitPrice(existing.getUnitPrice());
        ci.setOldDiscountRate(existing.getDiscountRate());
        ci.setOldDiscountAmount(existing.getDiscountAmount());
        ci.setOldTaxRate(existing.getTaxRate());
        ci.setOldUntaxedAmount(existing.getUntaxedAmount());
        ci.setOldTaxAmount(existing.getTaxAmount());
        ci.setOldTotalAmount(existing.getTotalAmount());
        ci.setOldDeliveryDate(existing.getDeliveryDate());
    }

    private CrmContractItem requireExistingItemForChange(CrmContractChangeItem ci,
            Map<Long, CrmContractItem> existingById)
    {
        if (ci.getContractItemId() == null)
        {
            throw new ServiceException("合同变更明细缺少原合同明细", HttpStatus.CONFLICT);
        }
        CrmContractItem existing = existingById.get(ci.getContractItemId());
        if (existing == null)
        {
            throw new ServiceException("原合同明细不存在或已发生变化，请刷新后重试", HttpStatus.CONFLICT);
        }
        return existing;
    }

    private void validateSnapshotMatches(CrmContractItem existing, CrmContractChangeItem ci)
    {
        if ((ci.getOldQuantity() != null && !sameValue(existing.getQuantity(), ci.getOldQuantity()))
                || (ci.getOldUnitPrice() != null && !sameValue(existing.getUnitPrice(), ci.getOldUnitPrice()))
                || (ci.getOldTotalAmount() != null && !sameValue(existing.getTotalAmount(), ci.getOldTotalAmount())))
        {
            throw new ServiceException("原合同明细已发生变化，请刷新后重试", HttpStatus.CONFLICT);
        }
    }

    private boolean sameValue(BigDecimal left, BigDecimal right)
    {
        if (left == null || right == null)
        {
            return left == right;
        }
        return left.compareTo(right) == 0;
    }

    private CrmContractApproval insertApproval(CrmContract contract, Long changeId, int round, String action,
            Long approverEmployeeId, String comment, Long operatorId, LocalDateTime now)
    {
        CrmContractApproval approval = new CrmContractApproval();
        approval.setId(IdWorker.getId());
        approval.setCompanyId(contract.getCompanyId());
        approval.setContractId(contract.getId());
        approval.setChangeId(changeId);
        approval.setApprovalRound(round);
        approval.setApprovalAction(action);
        approval.setApprovalLevel(1);
        approval.setApproverEmployeeId(approverEmployeeId);
        approval.setApprovalAt(now);
        approval.setApprovalComment(comment);
        prepareInsertAudit(approval, operatorId, now);
        approvalMapper.insert(approval);
        return approval;
    }

    private CrmContractChange lockAccessibleChange(Long changeId, Long companyId)
    {
        CrmContractChange change = changeMapper.selectForUpdate(changeId, companyId);
        if (change == null || !Objects.equals(companyId, change.getCompanyId()))
        {
            throw new ServiceException("合同变更单不存在");
        }
        if (change.getContractId() == null)
        {
            throw new ServiceException("合同变更单缺少合同信息");
        }
        return change;
    }

    private CrmContract lockContractForChange(CrmContractChange change, Long companyId)
    {
        CrmContract contract = contractMapper.selectForUpdate(change.getContractId(), companyId);
        if (contract == null || !Objects.equals(companyId, contract.getCompanyId()))
        {
            throw new ServiceException("合同不存在");
        }
        dataScopeSupport.assertAccessible(companyId, contract.getDeptId(), contract.getOwnerEmployeeId(), PERM_LIST);
        return contract;
    }

    private CrmContractChangeVO changeDetail(CrmContractChange change, Long companyId)
    {
        List<CrmContractChangeItem> items = safeList(changeItemMapper.selectByChangeId(change.getId(), companyId));
        return CrmContractChangeVO.from(change, items);
    }

    private void checkOptionalChangeVersion(Integer requestVersion, Integer currentVersion)
    {
        if (requestVersion != null && !Objects.equals(requestVersion, currentVersion))
        {
            throw new ServiceException("合同变更单已被修改，请刷新后重试", HttpStatus.CONFLICT);
        }
    }

    private void checkOptionalVersion(Integer requestVersion, Integer currentVersion)
    {
        if (requestVersion != null && !Objects.equals(requestVersion, currentVersion))
        {
            throw new ServiceException("合同已被他人修改或删除，请刷新后重试", HttpStatus.CONFLICT);
        }
    }

    private int normalizeTaxIncluded(Integer value)
    {
        if (value == null)
        {
            return 0;
        }
        if (value != 0 && value != 1)
        {
            throw new ServiceException("是否含税标记不合法");
        }
        return value;
    }

    private BigDecimal normalizeExchangeRate(BigDecimal value)
    {
        if (value == null)
        {
            return null;
        }
        if (value.compareTo(ZERO) <= 0)
        {
            throw new ServiceException("参考汇率必须大于0");
        }
        return value;
    }

    private void validateItemPricing(BigDecimal quantity, BigDecimal unitPrice, BigDecimal discountRate,
            BigDecimal taxRate)
    {
        if (quantity == null || quantity.compareTo(ZERO) <= 0)
        {
            throw new ServiceException("合同数量必须大于0");
        }
        if (unitPrice == null)
        {
            throw new ServiceException("合同单价不能为空");
        }
        if (unitPrice.compareTo(ZERO) < 0)
        {
            throw new ServiceException("合同单价不能为负数");
        }
        BigDecimal discount = discountRate == null ? ONE : discountRate;
        if (discount.compareTo(ZERO) < 0 || discount.compareTo(ONE) > 0)
        {
            throw new ServiceException("折扣系数必须在0到1之间");
        }
        BigDecimal tax = taxRate == null ? ZERO : taxRate;
        if (tax.compareTo(ZERO) < 0 || tax.compareTo(ONE) > 0)
        {
            throw new ServiceException("税率必须在0到1之间");
        }
    }

    private void applyAmounts(CrmContractItem item, int taxIncluded)
    {
        Amounts amounts = calculateAmounts(item.getQuantity(), item.getUnitPrice(), item.getDiscountRate(),
                item.getTaxRate(), taxIncluded);
        item.setDiscountAmount(amounts.discountAmount());
        item.setUntaxedAmount(amounts.untaxedAmount());
        item.setTaxAmount(amounts.taxAmount());
        item.setTotalAmount(amounts.totalAmount());
    }

    private Amounts calculateAmounts(BigDecimal quantity, BigDecimal unitPrice, BigDecimal discountRate,
            BigDecimal taxRate, int taxIncluded)
    {
        BigDecimal qty = quantity == null ? ZERO : quantity;
        BigDecimal price = unitPrice == null ? ZERO : unitPrice;
        BigDecimal discount = discountRate == null ? ONE : discountRate;
        BigDecimal tax = taxRate == null ? ZERO : taxRate;
        BigDecimal gross = qty.multiply(price);
        if (taxIncluded == 1)
        {
            BigDecimal total = round2(gross.multiply(discount));
            BigDecimal discountAmount = round2(gross.subtract(total));
            BigDecimal untaxed = total.divide(ONE.add(tax), 2, RoundingMode.HALF_UP);
            BigDecimal taxAmount = round2(total.subtract(untaxed));
            return new Amounts(discountAmount, untaxed, taxAmount, total);
        }
        BigDecimal untaxed = round2(gross.multiply(discount));
        BigDecimal discountAmount = round2(gross.subtract(untaxed));
        BigDecimal taxAmount = round2(untaxed.multiply(tax));
        BigDecimal total = untaxed.add(taxAmount);
        return new Amounts(discountAmount, untaxed, taxAmount, total);
    }

    private BigDecimal exclUnitPrice(CrmContractLineOptionVO option)
    {
        BigDecimal price = zeroIfNull(option.getContractPrice());
        if ("1".equals(option.getIsTaxIncluded()))
        {
            BigDecimal rate = zeroIfNull(option.getTaxRate());
            return price.divide(ONE.add(rate.divide(HUNDRED, 6, RoundingMode.HALF_UP)), 6, RoundingMode.HALF_UP);
        }
        return price.setScale(6, RoundingMode.HALF_UP);
    }

    private BigDecimal sumItemTotals(List<CrmContractItem> items)
    {
        BigDecimal total = ZERO;
        for (CrmContractItem item : items)
        {
            total = total.add(zeroIfNull(item.getTotalAmount()));
        }
        return total;
    }

    private BigDecimal zeroIfNull(BigDecimal value)
    {
        return value == null ? ZERO : value;
    }

    private BigDecimal scale6(BigDecimal value)
    {
        return value.setScale(6, RoundingMode.HALF_UP);
    }

    private BigDecimal round2(BigDecimal value)
    {
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    private void validateDateRange(LocalDate effectiveDate, LocalDate expiryDate)
    {
        if (effectiveDate != null && expiryDate != null && expiryDate.isBefore(effectiveDate))
        {
            throw new ServiceException("合同到期日期不能早于生效日期");
        }
    }

    private void prepareInsertAudit(CrmAuditEntity entity, Long operatorId, LocalDateTime now)
    {
        entity.setCreateBy(operatorId);
        entity.setCreateTime(now);
        entity.setUpdateBy(operatorId);
        entity.setUpdateTime(now);
        entity.setDelFlag(DEL_NORMAL);
    }

    private <T> List<T> safeList(List<T> list)
    {
        return list == null ? List.of() : list;
    }
}
