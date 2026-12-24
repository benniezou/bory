package com.bory.crm.invoice.service.impl;

import static com.bory.crm.invoice.constants.CrmInvoiceConstants.ACTION_APPROVE;
import static com.bory.crm.invoice.constants.CrmInvoiceConstants.ACTION_REJECT;
import static com.bory.crm.invoice.constants.CrmInvoiceConstants.ACTION_SUBMIT;
import static com.bory.crm.invoice.constants.CrmInvoiceConstants.APPLICATION_TYPES;
import static com.bory.crm.invoice.constants.CrmInvoiceConstants.APPLICATION_TYPE_NORMAL;
import static com.bory.crm.invoice.constants.CrmInvoiceConstants.DEL_FLAG_NORMAL;
import static com.bory.crm.invoice.constants.CrmInvoiceConstants.INITIAL_VERSION;
import static com.bory.crm.invoice.constants.CrmInvoiceConstants.INVOICE_TITLE_TYPES;
import static com.bory.crm.invoice.constants.CrmInvoiceConstants.NUMBER_RULE;
import static com.bory.crm.invoice.constants.CrmInvoiceConstants.PERMISSION_APPROVE;
import static com.bory.crm.invoice.constants.CrmInvoiceConstants.PERMISSION_READ;
import static com.bory.crm.invoice.constants.CrmInvoiceConstants.SCALE;
import static com.bory.crm.invoice.constants.CrmInvoiceConstants.STATUS_APPROVED;
import static com.bory.crm.invoice.constants.CrmInvoiceConstants.STATUS_CANCELLED;
import static com.bory.crm.invoice.constants.CrmInvoiceConstants.STATUS_DRAFT;
import static com.bory.crm.invoice.constants.CrmInvoiceConstants.STATUS_REJECTED;
import static com.bory.crm.invoice.constants.CrmInvoiceConstants.STATUS_SUBMITTED;
import static com.bory.crm.invoice.constants.CrmInvoiceConstants.TAX_EXCLUDED;
import static com.bory.crm.invoice.constants.CrmInvoiceConstants.TAX_INCLUDED;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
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
import com.bory.crm.invoice.domain.CrmInvoiceApplication;
import com.bory.crm.invoice.domain.CrmInvoiceApplicationItem;
import com.bory.crm.invoice.domain.CrmInvoiceApproval;
import com.bory.crm.invoice.domain.CrmInvoiceRelationSync;
import com.bory.crm.invoice.domain.CrmInvoiceSync;
import com.bory.crm.invoice.dto.CrmInvoiceDtos;
import com.bory.crm.invoice.mapper.CrmInvoiceApplicationItemMapper;
import com.bory.crm.invoice.mapper.CrmInvoiceApplicationMapper;
import com.bory.crm.invoice.mapper.CrmInvoiceApprovalMapper;
import com.bory.crm.invoice.mapper.CrmInvoiceRelationSyncMapper;
import com.bory.crm.invoice.mapper.CrmInvoiceSyncMapper;
import com.bory.crm.invoice.service.ICrmInvoiceService;
import com.bory.crm.invoice.support.CrmInvoiceAccessScope;
import com.bory.crm.invoice.support.CrmInvoiceContractRef;
import com.bory.crm.invoice.support.CrmInvoiceCustomerRef;
import com.bory.crm.invoice.vo.CrmInvoiceApplicationVO;
import com.bory.crm.invoice.vo.CrmInvoiceRelationSyncVO;
import com.bory.crm.invoice.vo.CrmInvoiceSyncVO;

@Service
public class CrmInvoiceServiceImpl implements ICrmInvoiceService
{
    private final CrmInvoiceApplicationMapper applicationMapper;
    private final CrmInvoiceApplicationItemMapper itemMapper;
    private final CrmInvoiceApprovalMapper approvalMapper;
    private final CrmInvoiceSyncMapper syncMapper;
    private final CrmInvoiceRelationSyncMapper relationSyncMapper;
    private final CrmCompanyContext companyContext;
    private final CrmDataScopeSupport dataScopeSupport;
    private final CrmEmployeeValidator employeeValidator;
    private final CrmNumberService numberService;

    public CrmInvoiceServiceImpl(CrmInvoiceApplicationMapper applicationMapper,
            CrmInvoiceApplicationItemMapper itemMapper, CrmInvoiceApprovalMapper approvalMapper,
            CrmInvoiceSyncMapper syncMapper, CrmInvoiceRelationSyncMapper relationSyncMapper,
            CrmCompanyContext companyContext, CrmDataScopeSupport dataScopeSupport,
            CrmEmployeeValidator employeeValidator, CrmNumberService numberService)
    {
        this.applicationMapper = applicationMapper;
        this.itemMapper = itemMapper;
        this.approvalMapper = approvalMapper;
        this.syncMapper = syncMapper;
        this.relationSyncMapper = relationSyncMapper;
        this.companyContext = companyContext;
        this.dataScopeSupport = dataScopeSupport;
        this.employeeValidator = employeeValidator;
        this.numberService = numberService;
    }

    @Override
    public IPage<CrmInvoiceApplicationVO> pageApplications(Page<CrmInvoiceApplication> page,
            CrmInvoiceDtos.Query query)
    {
        Long companyId = companyContext.currentCompanyId();
        CrmInvoiceDtos.Query effective = query == null ? new CrmInvoiceDtos.Query() : query;
        dataScopeSupport.applyListScope(effective, "a", PERMISSION_READ);
        IPage<CrmInvoiceApplication> result = applicationMapper.selectApplicationPage(page, effective, companyId);
        Page<CrmInvoiceApplicationVO> voPage = new Page<>(result.getCurrent(), result.getSize(), result.getTotal());
        List<CrmInvoiceApplication> records = result.getRecords() == null ? List.of() : result.getRecords();
        voPage.setRecords(records.stream().map(CrmInvoiceApplicationVO::from).toList());
        return voPage;
    }

    @Override
    public CrmInvoiceApplicationVO getApplication(Long id)
    {
        Long companyId = companyContext.currentCompanyId();
        CrmInvoiceApplication application = requireAccessibleApplication(id, companyId);
        return loadDetailVO(application, companyId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CrmInvoiceApplicationVO createApplication(CrmInvoiceDtos.SaveRequest request, Long operatorId)
    {
        if (request == null)
        {
            throw new ServiceException("开票申请参数不能为空");
        }
        Long companyId = companyContext.currentCompanyId();
        CrmInvoiceCustomerRef customer = requireCustomer(request.customerId(), companyId);
        CrmInvoiceContractRef contract = requireContract(request.contractId(), companyId);
        validateContractAndOwner(contract, customer, request.customerId(), companyId);
        dataScopeSupport.assertAccessible(companyId, resolveDeptId(contract, customer),
                resolveOwnerEmployeeId(contract, customer), PERMISSION_READ);

        String applicationType = normalizeApplicationType(request.applicationType());
        String invoiceTitleType = CrmCodeValidator.optionalAllowed(request.invoiceTitleType(),
                INVOICE_TITLE_TYPES, "抬头类型");
        String invoiceType = CrmCodeValidator.requireText(request.invoiceType(), "发票类型");
        String currencyCode = CrmCodeValidator.requireText(request.currencyCode(), "币种");
        int taxIncluded = validateTaxIncluded(request.taxIncluded());
        validateOriginalInvoice(request.originalInvoiceId(), companyId);

        Long applicationId = IdWorker.getId();
        LocalDateTime now = LocalDateTime.now();
        List<CrmInvoiceApplicationItem> items = buildItems(applicationId, companyId, request.items(), taxIncluded,
                operatorId, now);

        CrmInvoiceApplication application = new CrmInvoiceApplication();
        application.setId(applicationId);
        application.setCompanyId(companyId);
        application.setCustomerId(request.customerId());
        application.setContractId(request.contractId());
        application.setApplicationType(applicationType);
        application.setOriginalInvoiceId(request.originalInvoiceId());
        application.setCustomerNameSnapshot(resolveCustomerNameSnapshot(request.customerNameSnapshot(), customer));
        application.setTaxpayerNoSnapshot(resolveTaxpayerNoSnapshot(request.taxpayerNoSnapshot(), customer));
        application.setInvoiceAddressSnapshot(CrmCodeValidator.trimToNull(request.invoiceAddressSnapshot()));
        application.setInvoicePhoneSnapshot(CrmCodeValidator.trimToNull(request.invoicePhoneSnapshot()));
        application.setBankNameSnapshot(CrmCodeValidator.trimToNull(request.bankNameSnapshot()));
        application.setBankAccountSnapshot(CrmCodeValidator.trimToNull(request.bankAccountSnapshot()));
        application.setInvoiceType(invoiceType);
        application.setInvoiceTitleType(invoiceTitleType);
        application.setCurrencyCode(currencyCode);
        application.setTaxIncluded(taxIncluded);
        applyAmountTotals(application, items);
        application.setApplicationReason(CrmCodeValidator.trimToNull(request.applicationReason()));
        application.setApplicationStatus(STATUS_DRAFT);
        application.setSubmittedAt(null);
        application.setErpSubmittedAt(null);
        application.setRemarks(CrmCodeValidator.trimToNull(request.remarks()));
        prepareInsertAudit(application, operatorId, now);
        application.setVersion(INITIAL_VERSION);
        application.setApplicationNo(numberService.next(NUMBER_RULE, application.getId()));
        applicationMapper.insert(application);
        for (CrmInvoiceApplicationItem item : items)
        {
            itemMapper.insert(item);
        }
        return CrmInvoiceApplicationVO.from(application, items, List.of());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CrmInvoiceApplicationVO updateApplication(Long id, CrmInvoiceDtos.SaveRequest request, Long operatorId)
    {
        if (request == null)
        {
            throw new ServiceException("开票申请参数不能为空");
        }
        Long companyId = companyContext.currentCompanyId();
        CrmInvoiceApplication existing = requireAccessibleApplication(id, companyId);
        if (!STATUS_DRAFT.equals(existing.getApplicationStatus()))
        {
            throw new ServiceException("仅草稿状态的开票申请可以修改");
        }
        OptimisticLockUtils.requireVersion(request.version(), "开票申请");
        if (!Objects.equals(existing.getVersion(), request.version()))
        {
            throw new ServiceException("开票申请已被他人修改或删除，请刷新后重试", HttpStatus.CONFLICT);
        }
        if (!Objects.equals(existing.getCustomerId(), request.customerId()))
        {
            throw new ServiceException("不允许修改开票申请所属客户");
        }
        if (!Objects.equals(existing.getContractId(), request.contractId()))
        {
            throw new ServiceException("不允许修改开票申请所属合同");
        }
        CrmInvoiceCustomerRef customer = requireCustomer(existing.getCustomerId(), companyId);
        CrmInvoiceContractRef contract = requireContract(existing.getContractId(), companyId);
        validateContractAndOwner(contract, customer, existing.getCustomerId(), companyId);

        String applicationType = normalizeApplicationType(request.applicationType());
        String invoiceTitleType = CrmCodeValidator.optionalAllowed(request.invoiceTitleType(),
                INVOICE_TITLE_TYPES, "抬头类型");
        String invoiceType = CrmCodeValidator.requireText(request.invoiceType(), "发票类型");
        String currencyCode = CrmCodeValidator.requireText(request.currencyCode(), "币种");
        int taxIncluded = validateTaxIncluded(request.taxIncluded());
        validateOriginalInvoice(request.originalInvoiceId(), companyId);

        LocalDateTime now = LocalDateTime.now();
        List<CrmInvoiceApplicationItem> items = buildItems(existing.getId(), companyId, request.items(), taxIncluded,
                operatorId, now);
        existing.setApplicationType(applicationType);
        existing.setOriginalInvoiceId(request.originalInvoiceId());
        existing.setCustomerNameSnapshot(resolveCustomerNameSnapshot(request.customerNameSnapshot(), customer));
        existing.setTaxpayerNoSnapshot(resolveTaxpayerNoSnapshot(request.taxpayerNoSnapshot(), customer));
        existing.setInvoiceAddressSnapshot(CrmCodeValidator.trimToNull(request.invoiceAddressSnapshot()));
        existing.setInvoicePhoneSnapshot(CrmCodeValidator.trimToNull(request.invoicePhoneSnapshot()));
        existing.setBankNameSnapshot(CrmCodeValidator.trimToNull(request.bankNameSnapshot()));
        existing.setBankAccountSnapshot(CrmCodeValidator.trimToNull(request.bankAccountSnapshot()));
        existing.setInvoiceType(invoiceType);
        existing.setInvoiceTitleType(invoiceTitleType);
        existing.setCurrencyCode(currencyCode);
        existing.setTaxIncluded(taxIncluded);
        applyAmountTotals(existing, items);
        existing.setApplicationReason(CrmCodeValidator.trimToNull(request.applicationReason()));
        existing.setRemarks(CrmCodeValidator.trimToNull(request.remarks()));
        existing.setUpdateBy(operatorId);
        existing.setUpdateTime(now);
        existing.setVersion(request.version());
        int rows = applicationMapper.updateById(existing);
        OptimisticLockUtils.checkUpdated(rows, "开票申请");
        itemMapper.deleteByApplication(existing.getId(), companyId);
        for (CrmInvoiceApplicationItem item : items)
        {
            itemMapper.insert(item);
        }
        existing.setVersion(request.version() + 1);
        return CrmInvoiceApplicationVO.from(existing, items, loadApprovals(existing.getId(), companyId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CrmInvoiceApplicationVO submitApplication(Long id, CrmInvoiceDtos.SubmitRequest request, Long operatorId)
    {
        if (request == null)
        {
            throw new ServiceException("提交参数不能为空");
        }
        Long companyId = companyContext.currentCompanyId();
        CrmInvoiceApplication existing = requireLockedAccessibleApplication(id, companyId, PERMISSION_READ);
        validateSubmitState(existing.getApplicationStatus());
        checkVersion(existing, request.version(), "开票申请");
        LocalDateTime now = LocalDateTime.now();
        existing.setApplicationStatus(STATUS_SUBMITTED);
        existing.setSubmittedAt(now);
        existing.setUpdateBy(operatorId);
        existing.setUpdateTime(now);
        existing.setVersion(request.version());
        int rows = applicationMapper.updateById(existing);
        OptimisticLockUtils.checkUpdated(rows, "开票申请");
        existing.setVersion(request.version() + 1);
        int round = approvalMapper.selectMaxApprovalRound(existing.getId(), companyId) + 1;
        insertApproval(existing, companyId, round, 1, ACTION_SUBMIT, null, null, operatorId, now);
        return loadDetailVO(existing, companyId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CrmInvoiceApplicationVO approveApplication(Long id, CrmInvoiceDtos.ApproveRequest request, Long operatorId)
    {
        if (request == null)
        {
            throw new ServiceException("审批参数不能为空");
        }
        Long companyId = companyContext.currentCompanyId();
        CrmInvoiceApplication existing = requireLockedAccessibleApplication(id, companyId, PERMISSION_APPROVE);
        validateApproveState(existing.getApplicationStatus());
        if (request.approverEmployeeId() != null)
        {
            employeeValidator.requireActiveEmployee(request.approverEmployeeId(), "审批人");
        }
        checkVersion(existing, request.version(), "开票申请");
        LocalDateTime now = LocalDateTime.now();
        String comment = CrmCodeValidator.trimToNull(request.approvalComment());
        existing.setApplicationStatus(STATUS_APPROVED);
        existing.setUpdateBy(operatorId);
        existing.setUpdateTime(now);
        existing.setVersion(request.version());
        int rows = applicationMapper.updateById(existing);
        OptimisticLockUtils.checkUpdated(rows, "开票申请");
        existing.setVersion(request.version() + 1);
        int maxRound = approvalMapper.selectMaxApprovalRound(existing.getId(), companyId);
        int round = maxRound <= 0 ? 1 : maxRound;
        insertApproval(existing, companyId, round, 1, ACTION_APPROVE, request.approverEmployeeId(), comment,
                operatorId, now);
        return loadDetailVO(existing, companyId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CrmInvoiceApplicationVO rejectApplication(Long id, CrmInvoiceDtos.RejectRequest request, Long operatorId)
    {
        if (request == null)
        {
            throw new ServiceException("驳回参数不能为空");
        }
        Long companyId = companyContext.currentCompanyId();
        CrmInvoiceApplication existing = requireLockedAccessibleApplication(id, companyId, PERMISSION_APPROVE);
        validateRejectState(existing.getApplicationStatus());
        String reason = CrmCodeValidator.requireText(request.rejectReason(), "驳回原因");
        if (request.approverEmployeeId() != null)
        {
            employeeValidator.requireActiveEmployee(request.approverEmployeeId(), "审批人");
        }
        checkVersion(existing, request.version(), "开票申请");
        LocalDateTime now = LocalDateTime.now();
        existing.setApplicationStatus(STATUS_REJECTED);
        existing.setUpdateBy(operatorId);
        existing.setUpdateTime(now);
        existing.setVersion(request.version());
        int rows = applicationMapper.updateById(existing);
        OptimisticLockUtils.checkUpdated(rows, "开票申请");
        existing.setVersion(request.version() + 1);
        int maxRound = approvalMapper.selectMaxApprovalRound(existing.getId(), companyId);
        int round = maxRound <= 0 ? 1 : maxRound;
        insertApproval(existing, companyId, round, 1, ACTION_REJECT, request.approverEmployeeId(), reason,
                operatorId, now);
        return loadDetailVO(existing, companyId);
    }

    @Override
    public IPage<CrmInvoiceSyncVO> pageSync(Page<CrmInvoiceSync> page, CrmInvoiceDtos.SyncQuery query)
    {
        Long companyId = companyContext.currentCompanyId();
        CrmInvoiceDtos.SyncQuery effective = query == null ? new CrmInvoiceDtos.SyncQuery() : query;
        dataScopeSupport.applyListScope(effective, "s", PERMISSION_READ);
        IPage<CrmInvoiceSync> result = syncMapper.selectSyncPage(page, effective, companyId);
        Page<CrmInvoiceSyncVO> voPage = new Page<>(result.getCurrent(), result.getSize(), result.getTotal());
        List<CrmInvoiceSync> records = result.getRecords() == null ? List.of() : result.getRecords();
        voPage.setRecords(records.stream().map(CrmInvoiceSyncVO::from).toList());
        return voPage;
    }

    @Override
    public IPage<CrmInvoiceRelationSyncVO> pageRelations(Page<CrmInvoiceRelationSync> page,
            CrmInvoiceDtos.RelationQuery query)
    {
        Long companyId = companyContext.currentCompanyId();
        CrmInvoiceDtos.RelationQuery effective = query == null ? new CrmInvoiceDtos.RelationQuery() : query;
        dataScopeSupport.applyListScope(effective, "r", PERMISSION_READ);
        IPage<CrmInvoiceRelationSync> result = relationSyncMapper.selectRelationPage(page, effective, companyId);
        Page<CrmInvoiceRelationSyncVO> voPage = new Page<>(result.getCurrent(), result.getSize(), result.getTotal());
        List<CrmInvoiceRelationSync> records = result.getRecords() == null ? List.of() : result.getRecords();
        voPage.setRecords(records.stream().map(CrmInvoiceRelationSyncVO::from).toList());
        return voPage;
    }

    private CrmInvoiceCustomerRef requireCustomer(Long customerId, Long companyId)
    {
        if (customerId == null)
        {
            throw new ServiceException("客户不能为空");
        }
        CrmInvoiceCustomerRef customer = applicationMapper.selectCustomerRef(customerId, companyId);
        if (customer == null || !Objects.equals(companyId, customer.getCompanyId()))
        {
            throw new ServiceException("客户不存在或不属于当前公司");
        }
        return customer;
    }

    private CrmInvoiceContractRef requireContract(Long contractId, Long companyId)
    {
        if (contractId == null)
        {
            throw new ServiceException("合同不能为空");
        }
        CrmInvoiceContractRef contract = applicationMapper.selectContractRef(contractId, companyId);
        if (contract == null || !Objects.equals(companyId, contract.getCompanyId()))
        {
            throw new ServiceException("合同不存在或不属于当前公司");
        }
        return contract;
    }

    private void validateContractAndOwner(CrmInvoiceContractRef contract, CrmInvoiceCustomerRef customer,
            Long expectedCustomerId, Long companyId)
    {
        if (!Objects.equals(companyId, customer.getCompanyId()))
        {
            throw new ServiceException("客户不存在或不属于当前公司");
        }
        if (!Objects.equals(companyId, contract.getCompanyId()))
        {
            throw new ServiceException("合同不存在或不属于当前公司");
        }
        if (!Objects.equals(contract.getCustomerId(), expectedCustomerId))
        {
            throw new ServiceException("合同与客户不一致");
        }
        if (contract.getOwnerEmployeeId() == null)
        {
            throw new ServiceException("合同负责人不能为空");
        }
        employeeValidator.requireActiveEmployee(contract.getOwnerEmployeeId(), "合同负责人");
    }

    private Long resolveDeptId(CrmInvoiceContractRef contract, CrmInvoiceCustomerRef customer)
    {
        return contract.getDeptId() != null ? contract.getDeptId() : customer.getDeptId();
    }

    private Long resolveOwnerEmployeeId(CrmInvoiceContractRef contract, CrmInvoiceCustomerRef customer)
    {
        return contract.getOwnerEmployeeId() != null ? contract.getOwnerEmployeeId() : customer.getOwnerEmployeeId();
    }

    private void validateOriginalInvoice(Long originalInvoiceId, Long companyId)
    {
        if (originalInvoiceId == null)
        {
            return;
        }
        CrmInvoiceSync original = syncMapper.selectById(originalInvoiceId);
        if (original == null || !Objects.equals(companyId, original.getCompanyId()))
        {
            throw new ServiceException("原发票同步记录不存在或不属于当前公司");
        }
    }

    private String normalizeApplicationType(String value)
    {
        String normalized = CrmCodeValidator.trimToNull(value);
        if (normalized == null)
        {
            return APPLICATION_TYPE_NORMAL;
        }
        return CrmCodeValidator.requireAllowed(normalized, APPLICATION_TYPES, "申请类型");
    }

    private int validateTaxIncluded(Integer value)
    {
        if (value == null)
        {
            return TAX_INCLUDED;
        }
        if (value != TAX_EXCLUDED && value != TAX_INCLUDED)
        {
            throw new ServiceException("含税标识仅支持0或1");
        }
        return value;
    }

    private String resolveCustomerNameSnapshot(String requested, CrmInvoiceCustomerRef customer)
    {
        String snapshot = CrmCodeValidator.trimToNull(requested);
        if (snapshot == null)
        {
            snapshot = CrmCodeValidator.requireText(customer.getCustomerName(), "客户名称");
        }
        return snapshot;
    }

    private String resolveTaxpayerNoSnapshot(String requested, CrmInvoiceCustomerRef customer)
    {
        if (requested != null)
        {
            return CrmCodeValidator.trimToNull(requested);
        }
        return CrmCodeValidator.trimToNull(customer.getTaxpayerNo());
    }

    private List<CrmInvoiceApplicationItem> buildItems(Long applicationId, Long companyId,
            List<CrmInvoiceDtos.ItemInput> inputs, int taxIncluded, Long operatorId, LocalDateTime now)
    {
        if (inputs == null || inputs.isEmpty())
        {
            throw new ServiceException("开票明细不能为空");
        }
        List<CrmInvoiceApplicationItem> items = new ArrayList<>();
        int lineNo = 1;
        for (CrmInvoiceDtos.ItemInput input : inputs)
        {
            if (input == null)
            {
                throw new ServiceException("开票明细不能为空");
            }
            CrmInvoiceApplicationItem item = new CrmInvoiceApplicationItem();
            item.setId(IdWorker.getId());
            item.setCompanyId(companyId);
            item.setApplicationId(applicationId);
            item.setLineNo(lineNo++);
            item.setProductId(input.productId());
            item.setProductCode(CrmCodeValidator.trimToNull(input.productCode()));
            item.setProductName(CrmCodeValidator.requireText(input.productName(), "商品名称"));
            item.setSpecification(CrmCodeValidator.trimToNull(input.specification()));
            item.setUnitCode(CrmCodeValidator.trimToNull(input.unitCode()));
            item.setQuantity(requirePositiveAmount(input.quantity(), "数量"));
            item.setUnitPrice(requireNonNegativeAmount(input.unitPrice(), "单价"));
            item.setTaxRate(requireTaxRate(input.taxRate()));
            item.setInvoiceItemCategory(CrmCodeValidator.trimToNull(input.invoiceItemCategory()));
            item.setRemarks(CrmCodeValidator.trimToNull(input.remarks()));
            applyItemAmounts(item, taxIncluded);
            prepareInsertAudit(item, operatorId, now);
            items.add(item);
        }
        return items;
    }

    private BigDecimal requirePositiveAmount(BigDecimal value, String label)
    {
        if (value == null)
        {
            throw new ServiceException(label + "不能为空");
        }
        if (value.compareTo(BigDecimal.ZERO) <= 0)
        {
            throw new ServiceException(label + "必须大于0");
        }
        return value.setScale(SCALE, RoundingMode.HALF_UP);
    }

    private BigDecimal requireNonNegativeAmount(BigDecimal value, String label)
    {
        if (value == null)
        {
            throw new ServiceException(label + "不能为空");
        }
        if (value.compareTo(BigDecimal.ZERO) < 0)
        {
            throw new ServiceException(label + "不能为负数");
        }
        return value.setScale(SCALE, RoundingMode.HALF_UP);
    }

    private BigDecimal requireTaxRate(BigDecimal value)
    {
        if (value == null)
        {
            throw new ServiceException("税率不能为空");
        }
        if (value.compareTo(BigDecimal.ZERO) < 0 || value.compareTo(BigDecimal.ONE) > 0)
        {
            throw new ServiceException("税率必须在0到1之间");
        }
        return value.setScale(SCALE, RoundingMode.HALF_UP);
    }

    private void applyItemAmounts(CrmInvoiceApplicationItem item, int taxIncluded)
    {
        BigDecimal base = item.getQuantity().multiply(item.getUnitPrice()).setScale(SCALE, RoundingMode.HALF_UP);
        BigDecimal untaxed;
        BigDecimal tax;
        BigDecimal total;
        if (taxIncluded == TAX_INCLUDED)
        {
            total = base;
            untaxed = total.divide(BigDecimal.ONE.add(item.getTaxRate()), SCALE, RoundingMode.HALF_UP);
            tax = total.subtract(untaxed).setScale(SCALE, RoundingMode.HALF_UP);
        }
        else
        {
            untaxed = base;
            tax = untaxed.multiply(item.getTaxRate()).setScale(SCALE, RoundingMode.HALF_UP);
            total = untaxed.add(tax).setScale(SCALE, RoundingMode.HALF_UP);
        }
        item.setUntaxedAmount(untaxed.setScale(SCALE, RoundingMode.HALF_UP));
        item.setTaxAmount(tax.setScale(SCALE, RoundingMode.HALF_UP));
        item.setTotalAmount(total.setScale(SCALE, RoundingMode.HALF_UP));
    }

    private void applyAmountTotals(CrmInvoiceApplication application, List<CrmInvoiceApplicationItem> items)
    {
        application.setUntaxedAmount(sum(items, CrmInvoiceApplicationItem::getUntaxedAmount));
        application.setTaxAmount(sum(items, CrmInvoiceApplicationItem::getTaxAmount));
        application.setTotalAmount(sum(items, CrmInvoiceApplicationItem::getTotalAmount));
    }

    private BigDecimal sum(List<CrmInvoiceApplicationItem> items,
            Function<CrmInvoiceApplicationItem, BigDecimal> getter)
    {
        BigDecimal sum = BigDecimal.ZERO.setScale(SCALE, RoundingMode.HALF_UP);
        for (CrmInvoiceApplicationItem item : items)
        {
            BigDecimal value = getter.apply(item);
            if (value != null)
            {
                sum = sum.add(value);
            }
        }
        return sum.setScale(SCALE, RoundingMode.HALF_UP);
    }

    private CrmInvoiceApplication requireAccessibleApplication(Long id, Long companyId)
    {
        return requireAccessibleApplication(id, companyId, false, PERMISSION_READ);
    }

    private CrmInvoiceApplication requireLockedAccessibleApplication(Long id, Long companyId, String permission)
    {
        return requireAccessibleApplication(id, companyId, true, permission);
    }

    private CrmInvoiceApplication requireAccessibleApplication(Long id, Long companyId, boolean lock,
            String permission)
    {
        if (id == null)
        {
            throw new ServiceException("开票申请不存在");
        }
        CrmInvoiceApplication application = lock ? applicationMapper.selectForUpdate(id, companyId)
                : applicationMapper.selectById(id);
        if (application == null || !Objects.equals(companyId, application.getCompanyId()))
        {
            throw new ServiceException("开票申请不存在");
        }
        CrmInvoiceAccessScope scope = applicationMapper.selectAccessScope(id, companyId);
        Long deptId = scope == null ? null : scope.getDeptId();
        Long ownerEmployeeId = scope == null ? null : scope.getOwnerEmployeeId();
        dataScopeSupport.assertAccessible(companyId, deptId, ownerEmployeeId, permission);
        return application;
    }

    private void checkVersion(CrmInvoiceApplication existing, Integer version, String label)
    {
        OptimisticLockUtils.requireVersion(version, label);
        if (!Objects.equals(existing.getVersion(), version))
        {
            throw new ServiceException(label + "已被他人修改或删除，请刷新后重试", HttpStatus.CONFLICT);
        }
    }

    private void validateSubmitState(String status)
    {
        if (STATUS_SUBMITTED.equals(status))
        {
            throw new ServiceException("开票申请已提交，请勿重复提交");
        }
        if (STATUS_APPROVED.equals(status))
        {
            throw new ServiceException("开票申请已审批通过，不能重复提交");
        }
        if (STATUS_REJECTED.equals(status))
        {
            throw new ServiceException("已驳回的开票申请不允许提交");
        }
        if (STATUS_CANCELLED.equals(status))
        {
            throw new ServiceException("已取消的开票申请不允许提交");
        }
        if (!STATUS_DRAFT.equals(status))
        {
            throw new ServiceException("仅草稿状态的开票申请可以提交");
        }
    }

    private void validateApproveState(String status)
    {
        if (STATUS_APPROVED.equals(status))
        {
            throw new ServiceException("开票申请已审批通过，请勿重复审批");
        }
        if (STATUS_REJECTED.equals(status))
        {
            throw new ServiceException("开票申请已驳回，不能再次审批");
        }
        if (STATUS_DRAFT.equals(status))
        {
            throw new ServiceException("草稿状态的开票申请不能审批，请先提交");
        }
        if (STATUS_CANCELLED.equals(status))
        {
            throw new ServiceException("已取消的开票申请不能审批");
        }
        if (!STATUS_SUBMITTED.equals(status))
        {
            throw new ServiceException("仅待审批状态的开票申请可以审批");
        }
    }

    private void validateRejectState(String status)
    {
        if (STATUS_REJECTED.equals(status))
        {
            throw new ServiceException("开票申请已驳回，请勿重复驳回");
        }
        if (STATUS_APPROVED.equals(status))
        {
            throw new ServiceException("开票申请已审批通过，不能驳回");
        }
        if (STATUS_DRAFT.equals(status))
        {
            throw new ServiceException("草稿状态的开票申请不能驳回");
        }
        if (STATUS_CANCELLED.equals(status))
        {
            throw new ServiceException("已取消的开票申请不能驳回");
        }
        if (!STATUS_SUBMITTED.equals(status))
        {
            throw new ServiceException("仅待审批状态的开票申请可以驳回");
        }
    }

    private void insertApproval(CrmInvoiceApplication application, Long companyId, int round, int level,
            String action, Long approverEmployeeId, String comment, Long operatorId, LocalDateTime now)
    {
        CrmInvoiceApproval approval = new CrmInvoiceApproval();
        approval.setId(IdWorker.getId());
        approval.setCompanyId(companyId);
        approval.setApplicationId(application.getId());
        approval.setApprovalRound(round);
        approval.setApprovalLevel(level);
        approval.setApprovalAction(action);
        approval.setApproverEmployeeId(approverEmployeeId);
        approval.setApprovalComment(comment);
        approval.setApprovalAt(now);
        prepareInsertAudit(approval, operatorId, now);
        approvalMapper.insert(approval);
    }

    private CrmInvoiceApplicationVO loadDetailVO(CrmInvoiceApplication application, Long companyId)
    {
        List<CrmInvoiceApplicationItem> items = itemMapper.selectList(
                new LambdaQueryWrapper<CrmInvoiceApplicationItem>()
                        .eq(CrmInvoiceApplicationItem::getCompanyId, companyId)
                        .eq(CrmInvoiceApplicationItem::getApplicationId, application.getId())
                        .orderByAsc(CrmInvoiceApplicationItem::getLineNo)
                        .orderByAsc(CrmInvoiceApplicationItem::getId));
        return CrmInvoiceApplicationVO.from(application, items == null ? List.of() : items,
                loadApprovals(application.getId(), companyId));
    }

    private List<CrmInvoiceApproval> loadApprovals(Long applicationId, Long companyId)
    {
        List<CrmInvoiceApproval> approvals = approvalMapper.selectList(
                new LambdaQueryWrapper<CrmInvoiceApproval>()
                        .eq(CrmInvoiceApproval::getCompanyId, companyId)
                        .eq(CrmInvoiceApproval::getApplicationId, applicationId)
                        .orderByAsc(CrmInvoiceApproval::getApprovalRound)
                        .orderByAsc(CrmInvoiceApproval::getApprovalAt)
                        .orderByAsc(CrmInvoiceApproval::getId));
        return approvals == null ? List.of() : approvals;
    }

    private void prepareInsertAudit(CrmAuditEntity entity, Long operatorId, LocalDateTime now)
    {
        entity.setCreateBy(operatorId);
        entity.setCreateTime(now);
        entity.setUpdateBy(operatorId);
        entity.setUpdateTime(now);
        entity.setDelFlag(DEL_FLAG_NORMAL);
    }
}
