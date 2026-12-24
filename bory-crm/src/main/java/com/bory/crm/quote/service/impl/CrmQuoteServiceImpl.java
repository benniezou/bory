package com.bory.crm.quote.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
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
import com.bory.crm.customer.domain.CrmCustomer;
import com.bory.crm.customer.domain.CrmCustomerContact;
import com.bory.crm.customer.mapper.CrmCustomerContactMapper;
import com.bory.crm.customer.mapper.CrmCustomerMapper;
import com.bory.crm.quote.CrmQuoteConstants;
import com.bory.crm.quote.domain.CrmQuote;
import com.bory.crm.quote.domain.CrmQuoteApproval;
import com.bory.crm.quote.domain.CrmQuoteItem;
import com.bory.crm.quote.domain.CrmQuoteVersion;
import com.bory.crm.quote.dto.CrmQuoteDtos;
import com.bory.crm.quote.mapper.CrmQuoteApprovalMapper;
import com.bory.crm.quote.mapper.CrmQuoteItemMapper;
import com.bory.crm.quote.mapper.CrmQuoteMapper;
import com.bory.crm.quote.mapper.CrmQuoteVersionMapper;
import com.bory.crm.quote.service.ICrmQuoteService;
import com.bory.crm.quote.vo.CrmQuoteApprovalVO;
import com.bory.crm.quote.vo.CrmQuoteConvertibleVO;
import com.bory.crm.quote.vo.CrmQuoteDetailVO;
import com.bory.crm.quote.vo.CrmQuoteItemVO;
import com.bory.crm.quote.vo.CrmQuoteSourceContractVO;
import com.bory.crm.quote.vo.CrmQuoteVO;
import com.bory.crm.quote.vo.CrmQuoteVersionVO;

/**
 * 销售报价服务实现。
 *
 * <p>交易与并发规则：</p>
 * <ul>
 *   <li>新建报价：报价主表、V1 版本、明细同事务插入，金额由后端统一重算；</li>
 *   <li>新建版本：对报价主表 {@code selectForUpdate} 行锁，避免并发版本号冲突；</li>
 *   <li>修改草稿版本：校验乐观锁 version，冲突/缺省/0 行抛 409；同事务重建明细；</li>
 *   <li>提交/确认/拒绝：对版本行 {@code selectForUpdate} 行锁，状态机严格校验并写审批记录；</li>
 *   <li>所有读写均带公司隔离与单条数据范围校验。</li>
 * </ul>
 */
@Service
public class CrmQuoteServiceImpl implements ICrmQuoteService
{
    private static final int AMOUNT_SCALE = 6;
    private static final int RATE_SCALE = 10;
    private static final BigDecimal ZERO_AMOUNT = BigDecimal.ZERO.setScale(AMOUNT_SCALE, RoundingMode.HALF_UP);
    private static final String DEFAULT_CONFIRM_COMMENT = "客户确认报价";

    private final CrmQuoteMapper quoteMapper;
    private final CrmQuoteVersionMapper versionMapper;
    private final CrmQuoteItemMapper itemMapper;
    private final CrmQuoteApprovalMapper approvalMapper;
    private final CrmCustomerMapper customerMapper;
    private final CrmCustomerContactMapper contactMapper;
    private final CrmCompanyContext companyContext;
    private final CrmDataScopeSupport dataScopeSupport;
    private final CrmEmployeeValidator employeeValidator;
    private final CrmNumberService numberService;

    public CrmQuoteServiceImpl(CrmQuoteMapper quoteMapper, CrmQuoteVersionMapper versionMapper,
            CrmQuoteItemMapper itemMapper, CrmQuoteApprovalMapper approvalMapper,
            CrmCustomerMapper customerMapper, CrmCustomerContactMapper contactMapper,
            CrmCompanyContext companyContext, CrmDataScopeSupport dataScopeSupport,
            CrmEmployeeValidator employeeValidator, CrmNumberService numberService)
    {
        this.quoteMapper = quoteMapper;
        this.versionMapper = versionMapper;
        this.itemMapper = itemMapper;
        this.approvalMapper = approvalMapper;
        this.customerMapper = customerMapper;
        this.contactMapper = contactMapper;
        this.companyContext = companyContext;
        this.dataScopeSupport = dataScopeSupport;
        this.employeeValidator = employeeValidator;
        this.numberService = numberService;
    }

    @Override
    public IPage<CrmQuoteVO> page(Page<CrmQuote> page, CrmQuoteDtos.Query query)
    {
        CrmQuoteDtos.Query effective = query == null ? new CrmQuoteDtos.Query() : query;
        dataScopeSupport.applyListScope(effective, "q", CrmQuoteConstants.PERMISSION_LIST);
        Long companyId = companyContext.currentCompanyId();
        IPage<CrmQuote> result = quoteMapper.selectQuotePage(page, effective, companyId);
        List<CrmQuote> records = result == null || result.getRecords() == null ? List.of() : result.getRecords();
        Map<Long, String> customerNames = loadCustomerNames(records.stream()
                .map(CrmQuote::getCustomerId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet()));
        Map<Long, CrmQuoteVersion> currentVersions = loadCurrentVersions(records, companyId);
        Page<CrmQuoteVO> voPage = new Page<>(result == null ? page.getCurrent() : result.getCurrent(),
                result == null ? page.getSize() : result.getSize(),
                result == null ? 0L : result.getTotal());
        voPage.setRecords(records.stream()
                .map(q -> CrmQuoteVO.from(q, customerNames.get(q.getCustomerId()), currentVersions.get(q.getId())))
                .toList());
        return voPage;
    }

    @Override
    public CrmQuoteDetailVO get(Long id, Long versionId)
    {
        Long companyId = companyContext.currentCompanyId();
        CrmQuote quote = quoteMapper.selectById(id);
        if (quote == null || !companyId.equals(quote.getCompanyId()))
        {
            throw new ServiceException("报价单不存在");
        }
        assertQuoteAccessible(quote, companyId);
        List<CrmQuoteVersion> versionRows = versionMapper.selectList(new LambdaQueryWrapper<CrmQuoteVersion>()
                .eq(CrmQuoteVersion::getCompanyId, companyId)
                .eq(CrmQuoteVersion::getQuoteId, id)
                .orderByDesc(CrmQuoteVersion::getVersionNo));
        if (versionRows == null)
        {
            versionRows = List.of();
        }
        List<Long> versionIds = versionRows.stream().map(CrmQuoteVersion::getId).filter(Objects::nonNull).toList();
        Map<Long, List<CrmQuoteItemVO>> itemMap = new HashMap<>();
        if (!versionIds.isEmpty())
        {
            List<CrmQuoteItem> itemRows = itemMapper.selectList(new LambdaQueryWrapper<CrmQuoteItem>()
                    .eq(CrmQuoteItem::getCompanyId, companyId)
                    .in(CrmQuoteItem::getQuoteVersionId, versionIds)
                    .orderByAsc(CrmQuoteItem::getLineNo)
                    .orderByAsc(CrmQuoteItem::getId));
            if (itemRows != null)
            {
                for (CrmQuoteItem item : itemRows)
                {
                    itemMap.computeIfAbsent(item.getQuoteVersionId(), key -> new ArrayList<>())
                            .add(CrmQuoteItemVO.from(item));
                }
            }
        }
        List<CrmQuoteVersionVO> versionVOs = versionRows.stream()
                .map(v -> CrmQuoteVersionVO.from(v, itemMap.getOrDefault(v.getId(), List.of())))
                .toList();
        CrmQuoteVersion currentEntity = null;
        CrmQuoteVersionVO currentVersion = null;
        for (int i = 0; i < versionRows.size(); i++)
        {
            if (Objects.equals(quote.getCurrentVersionNo(), versionRows.get(i).getVersionNo()))
            {
                currentEntity = versionRows.get(i);
                currentVersion = versionVOs.get(i);
                break;
            }
        }
        CrmQuoteVersionVO selectedVersion = currentVersion;
        if (versionId != null)
        {
            selectedVersion = null;
            for (CrmQuoteVersionVO vo : versionVOs)
            {
                if (Objects.equals(vo.id(), versionId))
                {
                    selectedVersion = vo;
                    break;
                }
            }
            if (selectedVersion == null)
            {
                throw new ServiceException("报价版本不存在");
            }
        }
        String customerName = null;
        if (quote.getCustomerId() != null)
        {
            CrmCustomer customer = customerMapper.selectById(quote.getCustomerId());
            if (customer != null && companyId.equals(customer.getCompanyId()))
            {
                customerName = customer.getCustomerName();
            }
        }
        CrmQuoteVO quoteVO = CrmQuoteVO.from(quote, customerName, currentEntity);
        List<CrmQuoteApproval> approvals = approvalMapper.selectByQuoteId(id, companyId);
        List<CrmQuoteApprovalVO> approvalVOs = approvals == null ? List.of()
                : approvals.stream().map(CrmQuoteApprovalVO::from).toList();
        return new CrmQuoteDetailVO(quoteVO, versionVOs, currentVersion, selectedVersion, approvalVOs);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CrmQuoteDetailVO create(CrmQuoteDtos.CreateRequest request, Long operatorId)
    {
        if (request == null)
        {
            throw new ServiceException("报价参数不能为空");
        }
        Long companyId = companyContext.currentCompanyId();
        if (request.ownerEmployeeId() == null)
        {
            throw new ServiceException("报价负责人不能为空");
        }
        employeeValidator.requireActiveEmployee(request.ownerEmployeeId(), "报价负责人");
        CrmCustomer customer = requireCustomer(request.customerId(), companyId);
        CrmCustomerContact contact = validateContact(request.contactId(), customer, companyId);
        String currencyCode = normalizeCurrencyCode(request.currencyCode());
        BigDecimal exchangeRate = normalizeExchangeRate(request.exchangeRate());
        int taxIncluded = resolveTaxIncluded(request.taxIncluded(), CrmQuoteConstants.FLAG_NO);
        String sendMethod = validateSendMethod(request.sendMethod());
        CrmQuoteCalculator.CalculationResult calc = CrmQuoteCalculator.calculate(taxIncluded, request.items());
        LocalDateTime now = LocalDateTime.now();

        CrmQuote quote = new CrmQuote();
        quote.setId(IdWorker.getId());
        quote.setCompanyId(companyId);
        quote.setQuoteNo(numberService.next(CrmQuoteConstants.RULE_QUOTE_NO, quote.getId()));
        quote.setDeptId(request.deptId());
        quote.setOwnerEmployeeId(request.ownerEmployeeId());
        quote.setCustomerId(customer.getId());
        quote.setContactId(request.contactId());
        quote.setCurrentVersionNo(1);
        quote.setQuoteStatus(CrmQuoteConstants.QUOTE_STATUS_DRAFT);
        quote.setSourceActivityId(request.sourceActivityId());
        quote.setConvertContractTime(null);
        quote.setRemarks(trimToNull(request.remarks(), 1000, "报价备注"));
        prepareInsertAudit(quote, operatorId, now);
        quote.setVersion(1);

        CrmQuoteVersion version = new CrmQuoteVersion();
        version.setId(IdWorker.getId());
        version.setCompanyId(companyId);
        version.setQuoteId(quote.getId());
        version.setVersionNo(1);
        version.setVersionCode(numberService.next(CrmQuoteConstants.RULE_QUOTE_VERSION, version.getId()));
        version.setCurrencyCode(currencyCode);
        version.setExchangeRate(exchangeRate);
        version.setTaxIncluded(taxIncluded);
        applyAmounts(version, calc);
        applyTerms(version, request.validFrom(), request.validUntil(), request.shippingAddressSnapshot(),
                request.paymentTerms(), request.deliveryTerms(), request.deliveryDate(),
                request.warrantyTerms(), request.otherTerms());
        version.setCustomerNameSnapshot(trimToNull(customer.getCustomerName(), 200, "客户名称快照"));
        version.setContactNameSnapshot(contact == null ? null
                : trimToNull(contact.getContactName(), 100, "联系人姓名快照"));
        version.setContactPhoneSnapshot(contact == null ? null
                : trimToNull(primaryPhone(contact), 40, "联系人电话快照"));
        version.setContactEmailSnapshot(contact == null ? null
                : trimToNull(contact.getEmail(), 160, "联系人邮箱快照"));
        version.setQuoteFileId(request.quoteFileId());
        version.setSendMethod(sendMethod);
        version.setSendRemark(trimToNull(request.sendRemark(), 500, "发送说明"));
        version.setCustomerFeedback(CrmQuoteConstants.CUSTOMER_FEEDBACK_NOT_SENT);
        version.setApprovalStatus(CrmQuoteConstants.APPROVAL_STATUS_NOT_REQUIRED);
        version.setVersionStatus(CrmQuoteConstants.VERSION_STATUS_DRAFT);
        version.setSubmittedAt(null);
        version.setApprovedAt(null);
        version.setSentAt(null);
        version.setConfirmedAt(null);
        version.setRevisionReason(trimToNull(request.revisionReason(), 500, "修改原因"));
        version.setCustomerFeedbackRemark(null);
        prepareInsertAudit(version, operatorId, now);
        version.setVersion(1);

        List<CrmQuoteItem> items = buildItems(calc, quote.getId(), version.getId(), companyId, operatorId, now);
        quoteMapper.insert(quote);
        versionMapper.insert(version);
        for (CrmQuoteItem item : items)
        {
            itemMapper.insert(item);
        }
        CrmQuoteVO quoteVO = CrmQuoteVO.from(quote, customer.getCustomerName(), version);
        CrmQuoteVersionVO versionVO = CrmQuoteVersionVO.from(version, toItemVOs(items));
        return new CrmQuoteDetailVO(quoteVO, List.of(versionVO), versionVO, versionVO, List.of());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CrmQuoteVersionVO createVersion(Long quoteId, CrmQuoteDtos.VersionCreateRequest request, Long operatorId)
    {
        if (quoteId == null)
        {
            throw new ServiceException("报价单不能为空");
        }
        CrmQuoteDtos.VersionCreateRequest req = request == null
                ? CrmQuoteDtos.VersionCreateRequest.empty() : request;
        Long companyId = companyContext.currentCompanyId();
        CrmQuote quote = quoteMapper.selectForUpdate(quoteId, companyId);
        if (quote == null)
        {
            throw new ServiceException("报价单不存在");
        }
        assertQuoteAccessible(quote, companyId);
        requireQuoteOwnerActive(quote);
        CrmCustomer customer = requireCustomer(quote.getCustomerId(), companyId);
        int currentNo = quote.getCurrentVersionNo() == null ? 0 : quote.getCurrentVersionNo();
        CrmQuoteVersion source = versionMapper.selectByQuoteAndNo(quoteId, currentNo, companyId);
        if (source == null)
        {
            throw new ServiceException("当前报价版本不存在");
        }
        List<CrmQuoteItem> sourceItems = loadItems(source.getId(), companyId);
        List<CrmQuoteDtos.ItemInput> itemInputs = req.items() != null ? req.items() : toItemInputs(sourceItems);
        int taxIncluded = req.taxIncluded() != null
                ? resolveTaxIncluded(req.taxIncluded(), CrmQuoteConstants.FLAG_NO)
                : resolveTaxIncluded(source.getTaxIncluded(), CrmQuoteConstants.FLAG_NO);
        String currencyCode = normalizeCurrencyCode(
                req.currencyCode() != null ? req.currencyCode() : source.getCurrencyCode());
        BigDecimal exchangeRate = normalizeExchangeRate(
                req.exchangeRate() != null ? req.exchangeRate() : source.getExchangeRate());
        LocalDate validFrom = req.validFrom() != null ? req.validFrom() : source.getValidFrom();
        LocalDate validUntil = req.validUntil() != null ? req.validUntil() : source.getValidUntil();
        String sendMethod = req.sendMethod() != null
                ? validateSendMethod(req.sendMethod()) : source.getSendMethod();
        CrmQuoteCalculator.CalculationResult calc = CrmQuoteCalculator.calculate(taxIncluded, itemInputs);
        LocalDateTime now = LocalDateTime.now();
        int nextNo = currentNo + 1;

        CrmQuoteVersion version = new CrmQuoteVersion();
        version.setId(IdWorker.getId());
        version.setCompanyId(companyId);
        version.setQuoteId(quoteId);
        version.setVersionNo(nextNo);
        version.setVersionCode(numberService.next(CrmQuoteConstants.RULE_QUOTE_VERSION, version.getId()));
        version.setCurrencyCode(currencyCode);
        version.setExchangeRate(exchangeRate);
        version.setTaxIncluded(taxIncluded);
        applyAmounts(version, calc);
        applyTerms(version, validFrom, validUntil,
                req.shippingAddressSnapshot() != null ? req.shippingAddressSnapshot() : source.getShippingAddressSnapshot(),
                req.paymentTerms() != null ? req.paymentTerms() : source.getPaymentTerms(),
                req.deliveryTerms() != null ? req.deliveryTerms() : source.getDeliveryTerms(),
                req.deliveryDate() != null ? req.deliveryDate() : source.getDeliveryDate(),
                req.warrantyTerms() != null ? req.warrantyTerms() : source.getWarrantyTerms(),
                req.otherTerms() != null ? req.otherTerms() : source.getOtherTerms());
        version.setCustomerNameSnapshot(trimToNull(customer.getCustomerName(), 200, "客户名称快照"));
        version.setContactNameSnapshot(source.getContactNameSnapshot());
        version.setContactPhoneSnapshot(source.getContactPhoneSnapshot());
        version.setContactEmailSnapshot(source.getContactEmailSnapshot());
        version.setQuoteFileId(req.quoteFileId() != null ? req.quoteFileId() : source.getQuoteFileId());
        version.setSendMethod(sendMethod);
        version.setSendRemark(req.sendRemark() != null
                ? trimToNull(req.sendRemark(), 500, "发送说明") : source.getSendRemark());
        version.setCustomerFeedback(CrmQuoteConstants.CUSTOMER_FEEDBACK_NOT_SENT);
        version.setApprovalStatus(CrmQuoteConstants.APPROVAL_STATUS_NOT_REQUIRED);
        version.setVersionStatus(CrmQuoteConstants.VERSION_STATUS_DRAFT);
        version.setSubmittedAt(null);
        version.setApprovedAt(null);
        version.setSentAt(null);
        version.setConfirmedAt(null);
        version.setRevisionReason(trimToNull(req.revisionReason(), 500, "修改原因"));
        version.setCustomerFeedbackRemark(null);
        prepareInsertAudit(version, operatorId, now);
        version.setVersion(1);
        versionMapper.insert(version);

        List<CrmQuoteItem> items = buildItems(calc, quoteId, version.getId(), companyId, operatorId, now);
        for (CrmQuoteItem item : items)
        {
            itemMapper.insert(item);
        }
        quote.setCurrentVersionNo(nextNo);
        if (CrmQuoteConstants.QUOTE_STATUS_CLOSED.equals(quote.getQuoteStatus()))
        {
            quote.setQuoteStatus(CrmQuoteConstants.QUOTE_STATUS_DRAFT);
        }
        quote.setUpdateBy(operatorId);
        quote.setUpdateTime(now);
        int rows = quoteMapper.updateById(quote);
        OptimisticLockUtils.checkUpdated(rows, "报价单");
        return CrmQuoteVersionVO.from(version, toItemVOs(items));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CrmQuoteVersionVO updateVersion(Long versionId, CrmQuoteDtos.VersionUpdateRequest request, Long operatorId)
    {
        if (request == null)
        {
            throw new ServiceException("报价版本参数不能为空");
        }
        Long companyId = companyContext.currentCompanyId();
        CrmQuoteVersion existing = versionMapper.selectById(versionId);
        if (existing == null || !companyId.equals(existing.getCompanyId()))
        {
            throw new ServiceException("报价版本不存在");
        }
        CrmQuote quote = quoteMapper.selectById(existing.getQuoteId());
        if (quote == null || !companyId.equals(quote.getCompanyId()))
        {
            throw new ServiceException("报价单不存在");
        }
        assertQuoteAccessible(quote, companyId);
        requireQuoteOwnerActive(quote);
        requireCustomer(quote.getCustomerId(), companyId);
        if (!CrmQuoteConstants.VERSION_STATUS_DRAFT.equals(existing.getVersionStatus()))
        {
            throw new ServiceException("仅草稿状态的报价版本允许修改");
        }
        if (!Objects.equals(quote.getCurrentVersionNo(), existing.getVersionNo()))
        {
            throw new ServiceException("历史版本不允许修改");
        }
        OptimisticLockUtils.requireVersion(request.version(), "报价版本");
        if (!Objects.equals(existing.getVersion(), request.version()))
        {
            throw new ServiceException("报价版本已被他人修改或删除，请刷新后重试", HttpStatus.CONFLICT);
        }
        String currencyCode = normalizeCurrencyCode(request.currencyCode());
        BigDecimal exchangeRate = normalizeExchangeRate(request.exchangeRate());
        int taxIncluded = resolveTaxIncluded(request.taxIncluded(),
                existing.getTaxIncluded() == null ? CrmQuoteConstants.FLAG_NO : existing.getTaxIncluded());
        String sendMethod = validateSendMethod(request.sendMethod());
        CrmQuoteCalculator.CalculationResult calc = CrmQuoteCalculator.calculate(taxIncluded, request.items());

        existing.setCurrencyCode(currencyCode);
        existing.setExchangeRate(exchangeRate);
        existing.setTaxIncluded(taxIncluded);
        applyAmounts(existing, calc);
        applyTerms(existing, request.validFrom(), request.validUntil(), request.shippingAddressSnapshot(),
                request.paymentTerms(), request.deliveryTerms(), request.deliveryDate(),
                request.warrantyTerms(), request.otherTerms());
        existing.setQuoteFileId(request.quoteFileId());
        existing.setSendMethod(sendMethod);
        existing.setSendRemark(trimToNull(request.sendRemark(), 500, "发送说明"));
        existing.setRevisionReason(trimToNull(request.revisionReason(), 500, "修改原因"));
        LocalDateTime now = LocalDateTime.now();
        existing.setUpdateBy(operatorId);
        existing.setUpdateTime(now);
        existing.setVersion(request.version());
        int rows = versionMapper.updateById(existing);
        OptimisticLockUtils.checkUpdated(rows, "报价版本");

        itemMapper.deleteByVersionId(versionId, companyId);
        List<CrmQuoteItem> items = buildItems(calc, existing.getQuoteId(), versionId, companyId, operatorId, now);
        for (CrmQuoteItem item : items)
        {
            itemMapper.insert(item);
        }
        return CrmQuoteVersionVO.from(existing, toItemVOs(items));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CrmQuoteVersionVO submit(Long versionId, CrmQuoteDtos.SubmitRequest request, Long operatorId)
    {
        Long companyId = companyContext.currentCompanyId();
        CrmQuoteVersion version = versionMapper.selectForUpdate(versionId, companyId);
        if (version == null)
        {
            throw new ServiceException("报价版本不存在");
        }
        CrmQuote quote = requireQuoteForVersion(version, companyId);
        requireQuoteOwnerActive(quote);
        requireCustomer(quote.getCustomerId(), companyId);
        if (!Objects.equals(quote.getCurrentVersionNo(), version.getVersionNo()))
        {
            throw new ServiceException("该报价版本已被新版本取代，不能提交");
        }
        String status = version.getVersionStatus();
        if (!CrmQuoteConstants.VERSION_STATUS_DRAFT.equals(status))
        {
            if (CrmQuoteConstants.VERSION_STATUS_SUBMITTED.equals(status))
            {
                throw new ServiceException("报价版本已提交，请勿重复提交");
            }
            if (CrmQuoteConstants.VERSION_STATUS_CONFIRMED.equals(status))
            {
                throw new ServiceException("已确认的报价版本不允许提交");
            }
            if (CrmQuoteConstants.VERSION_STATUS_REJECTED.equals(status))
            {
                throw new ServiceException("已拒绝的报价版本不允许提交");
            }
            if (CrmQuoteConstants.VERSION_STATUS_EXPIRED.equals(status))
            {
                throw new ServiceException("已过期的报价版本不允许提交");
            }
            throw new ServiceException("当前状态不允许提交报价");
        }
        if (version.getValidUntil() != null && version.getValidUntil().isBefore(LocalDate.now()))
        {
            throw new ServiceException("报价版本已过有效期，不能提交");
        }
        List<CrmQuoteItem> items = loadItems(version.getId(), companyId);
        if (items.isEmpty())
        {
            throw new ServiceException("报价明细不能为空，不能提交");
        }
        LocalDateTime now = LocalDateTime.now();
        String comment = request == null ? null
                : trimToNull(request.approvalComment(), 1000, "审批意见");
        int round = approvalMapper.selectMaxRound(version.getId(), companyId) + 1;
        version.setVersionStatus(CrmQuoteConstants.VERSION_STATUS_SUBMITTED);
        version.setApprovalStatus(CrmQuoteConstants.APPROVAL_STATUS_PENDING);
        version.setCustomerFeedback(CrmQuoteConstants.CUSTOMER_FEEDBACK_PENDING);
        version.setSubmittedAt(now);
        version.setSentAt(now);
        version.setUpdateBy(operatorId);
        version.setUpdateTime(now);
        int rows = versionMapper.updateById(version);
        OptimisticLockUtils.checkUpdated(rows, "报价版本");
        if (quote.getCurrentVersionNo() == null)
        {
            quote.setCurrentVersionNo(version.getVersionNo());
        }
        quote.setQuoteStatus(CrmQuoteConstants.QUOTE_STATUS_ACTIVE);
        quote.setUpdateBy(operatorId);
        quote.setUpdateTime(now);
        int quoteRows = quoteMapper.updateById(quote);
        OptimisticLockUtils.checkUpdated(quoteRows, "报价单");
        approvalMapper.insert(buildApproval(quote, version, round, CrmQuoteConstants.APPROVAL_ACTION_SUBMIT,
                comment, null, operatorId, now));
        return CrmQuoteVersionVO.from(version, toItemVOs(items));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CrmQuoteVersionVO confirm(Long versionId, CrmQuoteDtos.ConfirmRequest request, Long operatorId)
    {
        Long companyId = companyContext.currentCompanyId();
        CrmQuoteVersion version = versionMapper.selectForUpdate(versionId, companyId);
        if (version == null)
        {
            throw new ServiceException("报价版本不存在");
        }
        CrmQuote quote = requireQuoteForVersion(version, companyId);
        requireQuoteOwnerActive(quote);
        requireCustomer(quote.getCustomerId(), companyId);
        String status = version.getVersionStatus();
        if (CrmQuoteConstants.VERSION_STATUS_CONFIRMED.equals(status))
        {
            throw new ServiceException("报价版本已确认，不能重复确认");
        }
        if (CrmQuoteConstants.VERSION_STATUS_REJECTED.equals(status))
        {
            throw new ServiceException("报价版本已拒绝，不能确认");
        }
        if (CrmQuoteConstants.VERSION_STATUS_EXPIRED.equals(status))
        {
            throw new ServiceException("报价版本已过期，不能确认");
        }
        if (CrmQuoteConstants.VERSION_STATUS_DRAFT.equals(status))
        {
            throw new ServiceException("报价版本尚未提交，不能确认");
        }
        if (!CrmQuoteConstants.VERSION_STATUS_SUBMITTED.equals(status))
        {
            throw new ServiceException("当前状态不允许确认报价");
        }
        if (CrmQuoteConstants.APPROVAL_STATUS_REJECTED.equals(version.getApprovalStatus()))
        {
            throw new ServiceException("报价版本审批已驳回，不能确认");
        }
        if (CrmQuoteConstants.QUOTE_STATUS_CLOSED.equals(quote.getQuoteStatus()))
        {
            throw new ServiceException("报价单已关闭，不能确认");
        }
        if (!Objects.equals(quote.getCurrentVersionNo(), version.getVersionNo()))
        {
            throw new ServiceException("该报价版本已被新版本取代，不能确认");
        }
        if (version.getValidUntil() != null && version.getValidUntil().isBefore(LocalDate.now()))
        {
            throw new ServiceException("报价版本已过有效期，不能确认");
        }
        if (versionMapper.countConfirmed(quote.getId(), version.getId(), companyId) > 0)
        {
            throw new ServiceException("同一报价已存在客户确认版本，不能重复确认");
        }
        LocalDateTime now = LocalDateTime.now();
        String remark = request == null ? null : trimToNull(request.remark(), 1000, "确认说明");
        version.setVersionStatus(CrmQuoteConstants.VERSION_STATUS_CONFIRMED);
        version.setApprovalStatus(CrmQuoteConstants.APPROVAL_STATUS_APPROVED);
        version.setCustomerFeedback(CrmQuoteConstants.CUSTOMER_FEEDBACK_ACCEPTED);
        version.setConfirmedAt(now);
        if (version.getApprovedAt() == null)
        {
            version.setApprovedAt(now);
        }
        if (version.getSentAt() == null)
        {
            version.setSentAt(now);
        }
        if (remark != null)
        {
            version.setCustomerFeedbackRemark(remark);
        }
        version.setUpdateBy(operatorId);
        version.setUpdateTime(now);
        int rows = versionMapper.updateById(version);
        OptimisticLockUtils.checkUpdated(rows, "报价版本");
        // convert_contract_time 由合同模块实际转合同时回写，此处仅推进报价单状态
        quote.setQuoteStatus(CrmQuoteConstants.QUOTE_STATUS_ACTIVE);
        quote.setUpdateBy(operatorId);
        quote.setUpdateTime(now);
        int quoteRows = quoteMapper.updateById(quote);
        OptimisticLockUtils.checkUpdated(quoteRows, "报价单");
        int maxRound = approvalMapper.selectMaxRound(version.getId(), companyId);
        int round = maxRound <= 0 ? 1 : maxRound;
        String comment = remark == null ? DEFAULT_CONFIRM_COMMENT : remark;
        approvalMapper.insert(buildApproval(quote, version, round, CrmQuoteConstants.APPROVAL_ACTION_APPROVE,
                comment, null, operatorId, now));
        List<CrmQuoteItem> items = loadItems(version.getId(), companyId);
        return CrmQuoteVersionVO.from(version, toItemVOs(items));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CrmQuoteVersionVO reject(Long versionId, CrmQuoteDtos.RejectRequest request, Long operatorId)
    {
        String reason = CrmCodeValidator.requireText(request == null ? null : request.reason(), "拒绝原因");
        if (reason.length() > 1000)
        {
            throw new ServiceException("拒绝原因不能超过1000个字符");
        }
        Long companyId = companyContext.currentCompanyId();
        CrmQuoteVersion version = versionMapper.selectForUpdate(versionId, companyId);
        if (version == null)
        {
            throw new ServiceException("报价版本不存在");
        }
        CrmQuote quote = requireQuoteForVersion(version, companyId);
        requireQuoteOwnerActive(quote);
        requireCustomer(quote.getCustomerId(), companyId);
        String status = version.getVersionStatus();
        if (CrmQuoteConstants.VERSION_STATUS_CONFIRMED.equals(status))
        {
            throw new ServiceException("已确认的报价版本不允许拒绝");
        }
        if (CrmQuoteConstants.VERSION_STATUS_REJECTED.equals(status))
        {
            throw new ServiceException("报价版本已拒绝，请勿重复操作");
        }
        if (CrmQuoteConstants.VERSION_STATUS_EXPIRED.equals(status))
        {
            throw new ServiceException("已过期的报价版本不允许拒绝");
        }
        if (!CrmQuoteConstants.VERSION_STATUS_SUBMITTED.equals(status))
        {
            throw new ServiceException("仅已提交的报价版本可以拒绝");
        }
        if (!Objects.equals(quote.getCurrentVersionNo(), version.getVersionNo()))
        {
            throw new ServiceException("该报价版本已被新版本取代，不能拒绝");
        }
        LocalDateTime now = LocalDateTime.now();
        version.setVersionStatus(CrmQuoteConstants.VERSION_STATUS_REJECTED);
        version.setApprovalStatus(CrmQuoteConstants.APPROVAL_STATUS_REJECTED);
        version.setCustomerFeedback(CrmQuoteConstants.CUSTOMER_FEEDBACK_REJECTED);
        version.setCustomerFeedbackRemark(reason);
        version.setUpdateBy(operatorId);
        version.setUpdateTime(now);
        int rows = versionMapper.updateById(version);
        OptimisticLockUtils.checkUpdated(rows, "报价版本");
        boolean hasConfirmed = versionMapper.countConfirmed(quote.getId(), version.getId(), companyId) > 0;
        if (!hasConfirmed)
        {
            quote.setQuoteStatus(CrmQuoteConstants.QUOTE_STATUS_CLOSED);
        }
        quote.setUpdateBy(operatorId);
        quote.setUpdateTime(now);
        int quoteRows = quoteMapper.updateById(quote);
        OptimisticLockUtils.checkUpdated(quoteRows, "报价单");
        int maxRound = approvalMapper.selectMaxRound(version.getId(), companyId);
        int round = maxRound <= 0 ? 1 : maxRound;
        approvalMapper.insert(buildApproval(quote, version, round, CrmQuoteConstants.APPROVAL_ACTION_REJECT,
                reason, null, operatorId, now));
        List<CrmQuoteItem> items = loadItems(version.getId(), companyId);
        return CrmQuoteVersionVO.from(version, toItemVOs(items));
    }

    @Override
    public CrmQuoteConvertibleVO convertible(Long versionId)
    {
        Long companyId = companyContext.currentCompanyId();
        CrmQuoteVersion version = requireAccessibleVersion(versionId, companyId);
        if (!CrmQuoteConstants.VERSION_STATUS_CONFIRMED.equals(version.getVersionStatus()))
        {
            throw new ServiceException("仅客户已确认的报价版本可以转合同");
        }
        BigDecimal confirmed = scaleAmount(version.getTotalAmount());
        BigDecimal occupied = scaleAmount(quoteMapper.sumOccupiedAmount(versionId, companyId));
        if (occupied.compareTo(BigDecimal.ZERO) < 0)
        {
            occupied = ZERO_AMOUNT;
        }
        BigDecimal remaining = confirmed.subtract(occupied);
        if (remaining.compareTo(BigDecimal.ZERO) < 0)
        {
            remaining = ZERO_AMOUNT;
        }
        return new CrmQuoteConvertibleVO(versionId, version.getQuoteId(), companyId,
                version.getCurrencyCode(), version.getVersionStatus(), confirmed, occupied, remaining);
    }

    @Override
    public List<CrmQuoteSourceContractVO> contracts(Long versionId)
    {
        Long companyId = companyContext.currentCompanyId();
        requireAccessibleVersion(versionId, companyId);
        List<CrmQuoteSourceContractVO> rows = quoteMapper.selectSourceContracts(versionId, companyId);
        return rows == null ? List.of() : rows;
    }

    private CrmQuoteVersion requireAccessibleVersion(Long versionId, Long companyId)
    {
        CrmQuoteVersion version = versionMapper.selectById(versionId);
        if (version == null || !companyId.equals(version.getCompanyId()))
        {
            throw new ServiceException("报价版本不存在");
        }
        requireQuoteForVersion(version, companyId);
        return version;
    }

    private CrmQuote requireQuoteForVersion(CrmQuoteVersion version, Long companyId)
    {
        CrmQuote quote = quoteMapper.selectById(version.getQuoteId());
        if (quote == null || !companyId.equals(quote.getCompanyId()))
        {
            throw new ServiceException("报价单不存在");
        }
        assertQuoteAccessible(quote, companyId);
        return quote;
    }

    private void assertQuoteAccessible(CrmQuote quote, Long companyId)
    {
        dataScopeSupport.assertAccessible(companyId, quote.getDeptId(), quote.getOwnerEmployeeId(),
                CrmQuoteConstants.PERMISSION_LIST);
    }

    private void requireQuoteOwnerActive(CrmQuote quote)
    {
        if (quote.getOwnerEmployeeId() == null)
        {
            throw new ServiceException("报价负责人不能为空");
        }
        employeeValidator.requireActiveEmployee(quote.getOwnerEmployeeId(), "报价负责人");
    }

    private CrmCustomer requireCustomer(Long customerId, Long companyId)
    {
        if (customerId == null)
        {
            throw new ServiceException("报价客户不能为空");
        }
        CrmCustomer customer = customerMapper.selectById(customerId);
        if (customer == null || !companyId.equals(customer.getCompanyId()))
        {
            throw new ServiceException("客户不存在");
        }
        return customer;
    }

    private CrmCustomerContact validateContact(Long contactId, CrmCustomer customer, Long companyId)
    {
        if (contactId == null)
        {
            return null;
        }
        CrmCustomerContact contact = contactMapper.selectById(contactId);
        if (contact == null
                || !companyId.equals(contact.getCompanyId())
                || !Objects.equals(customer.getId(), contact.getCustomerId()))
        {
            throw new ServiceException("联系人不存在或不属于该客户");
        }
        return contact;
    }

    private String primaryPhone(CrmCustomerContact contact)
    {
        String mobile = CrmCodeValidator.trimToNull(contact.getMobile());
        if (mobile != null)
        {
            return mobile;
        }
        return CrmCodeValidator.trimToNull(contact.getTelephone());
    }

    private String normalizeCurrencyCode(String currencyCode)
    {
        String code = CrmCodeValidator.requireText(currencyCode, "币种");
        if (code.length() > 12)
        {
            throw new ServiceException("币种不能超过12个字符");
        }
        return code.toUpperCase(Locale.ROOT);
    }

    private BigDecimal normalizeExchangeRate(BigDecimal exchangeRate)
    {
        if (exchangeRate == null)
        {
            return null;
        }
        if (exchangeRate.compareTo(BigDecimal.ZERO) < 0)
        {
            throw new ServiceException("汇率不能为负数");
        }
        return exchangeRate.setScale(RATE_SCALE, RoundingMode.HALF_UP);
    }

    private int resolveTaxIncluded(Integer value, int defaultValue)
    {
        Integer resolved = value == null ? Integer.valueOf(defaultValue) : value;
        if (resolved != CrmQuoteConstants.FLAG_NO && resolved != CrmQuoteConstants.FLAG_YES)
        {
            throw new ServiceException("含税标识仅支持0或1");
        }
        return resolved;
    }

    private String validateSendMethod(String sendMethod)
    {
        return CrmCodeValidator.optionalAllowed(sendMethod, CrmQuoteConstants.SEND_METHODS, "发送方式");
    }

    private void validateValidDates(LocalDate validFrom, LocalDate validUntil)
    {
        if (validFrom != null && validUntil != null && validUntil.isBefore(validFrom))
        {
            throw new ServiceException("报价有效截止日期不能早于生效日期");
        }
    }

    private String trimToNull(String value, int maxLength, String label)
    {
        String normalized = CrmCodeValidator.trimToNull(value);
        if (normalized != null && normalized.length() > maxLength)
        {
            throw new ServiceException(label + "不能超过" + maxLength + "个字符");
        }
        return normalized;
    }

    private void applyTerms(CrmQuoteVersion version, LocalDate validFrom, LocalDate validUntil,
            String shippingAddressSnapshot, String paymentTerms, String deliveryTerms, LocalDate deliveryDate,
            String warrantyTerms, String otherTerms)
    {
        validateValidDates(validFrom, validUntil);
        version.setValidFrom(validFrom);
        version.setValidUntil(validUntil);
        version.setShippingAddressSnapshot(trimToNull(shippingAddressSnapshot, 500, "收货地址"));
        version.setPaymentTerms(trimToNull(paymentTerms, 1000, "付款条款"));
        version.setDeliveryTerms(trimToNull(deliveryTerms, 1000, "交付条款"));
        version.setDeliveryDate(deliveryDate);
        version.setWarrantyTerms(trimToNull(warrantyTerms, 1000, "保固条款"));
        version.setOtherTerms(CrmCodeValidator.trimToNull(otherTerms));
    }

    private void applyAmounts(CrmQuoteVersion version, CrmQuoteCalculator.CalculationResult calc)
    {
        version.setSubtotalAmount(scaleAmount(calc.subtotalAmount()));
        version.setDiscountAmount(scaleAmount(calc.discountAmount()));
        version.setUntaxedAmount(scaleAmount(calc.untaxedAmount()));
        version.setTaxAmount(scaleAmount(calc.taxAmount()));
        version.setTotalAmount(scaleAmount(calc.totalAmount()));
    }

    private List<CrmQuoteItem> buildItems(CrmQuoteCalculator.CalculationResult calc, Long quoteId, Long versionId,
            Long companyId, Long operatorId, LocalDateTime now)
    {
        List<CrmQuoteItem> items = new ArrayList<>();
        for (CrmQuoteCalculator.CalculatedLine line : calc.lines())
        {
            CrmQuoteItem item = new CrmQuoteItem();
            item.setId(IdWorker.getId());
            item.setCompanyId(companyId);
            item.setQuoteId(quoteId);
            item.setQuoteVersionId(versionId);
            item.setLineNo(line.lineNo());
            item.setSortOrder(line.sortOrder());
            item.setProductId(line.productId());
            item.setProductCode(line.productCode());
            item.setProductName(line.productName());
            item.setSpecification(line.specification());
            item.setUnitCode(line.unitCode());
            item.setQuantity(line.quantity());
            item.setUnitPrice(line.unitPrice());
            item.setDiscountRate(line.discountRate());
            item.setDiscountAmount(line.discountAmount());
            item.setTaxRate(line.taxRate());
            item.setUntaxedAmount(line.untaxedAmount());
            item.setTaxAmount(line.taxAmount());
            item.setTotalAmount(line.totalAmount());
            item.setRemarks(line.remarks());
            prepareInsertAudit(item, operatorId, now);
            items.add(item);
        }
        return items;
    }

    private List<CrmQuoteItem> loadItems(Long versionId, Long companyId)
    {
        List<CrmQuoteItem> items = itemMapper.selectList(new LambdaQueryWrapper<CrmQuoteItem>()
                .eq(CrmQuoteItem::getCompanyId, companyId)
                .eq(CrmQuoteItem::getQuoteVersionId, versionId)
                .orderByAsc(CrmQuoteItem::getLineNo)
                .orderByAsc(CrmQuoteItem::getId));
        return items == null ? List.of() : items;
    }

    private List<CrmQuoteDtos.ItemInput> toItemInputs(List<CrmQuoteItem> items)
    {
        if (items == null || items.isEmpty())
        {
            return List.of();
        }
        List<CrmQuoteDtos.ItemInput> inputs = new ArrayList<>();
        for (CrmQuoteItem item : items)
        {
            inputs.add(new CrmQuoteDtos.ItemInput(
                    item.getLineNo(),
                    item.getSortOrder(),
                    item.getProductId(),
                    item.getProductCode(),
                    item.getProductName(),
                    item.getSpecification(),
                    item.getUnitCode(),
                    item.getQuantity(),
                    item.getUnitPrice(),
                    item.getDiscountRate(),
                    item.getTaxRate(),
                    item.getRemarks()));
        }
        return inputs;
    }

    private List<CrmQuoteItemVO> toItemVOs(List<CrmQuoteItem> items)
    {
        return items.stream().map(CrmQuoteItemVO::from).toList();
    }

    private Map<Long, String> loadCustomerNames(java.util.Collection<Long> customerIds)
    {
        if (customerIds == null || customerIds.isEmpty())
        {
            return Map.of();
        }
        List<CrmCustomer> customers = customerMapper.selectBatchIds(customerIds);
        if (customers == null || customers.isEmpty())
        {
            return Map.of();
        }
        Map<Long, String> result = new HashMap<>();
        for (CrmCustomer customer : customers)
        {
            if (customer != null && customer.getId() != null)
            {
                result.put(customer.getId(), customer.getCustomerName());
            }
        }
        return result;
    }

    private Map<Long, CrmQuoteVersion> loadCurrentVersions(List<CrmQuote> quotes, Long companyId)
    {
        if (quotes == null || quotes.isEmpty())
        {
            return Map.of();
        }
        List<Long> quoteIds = quotes.stream().map(CrmQuote::getId).filter(Objects::nonNull).toList();
        if (quoteIds.isEmpty())
        {
            return Map.of();
        }
        List<CrmQuoteVersion> versions = versionMapper.selectList(new LambdaQueryWrapper<CrmQuoteVersion>()
                .eq(CrmQuoteVersion::getCompanyId, companyId)
                .in(CrmQuoteVersion::getQuoteId, quoteIds));
        if (versions == null || versions.isEmpty())
        {
            return Map.of();
        }
        Map<Long, CrmQuoteVersion> result = new HashMap<>();
        for (CrmQuote quote : quotes)
        {
            for (CrmQuoteVersion version : versions)
            {
                if (version != null
                        && Objects.equals(version.getQuoteId(), quote.getId())
                        && Objects.equals(version.getVersionNo(), quote.getCurrentVersionNo()))
                {
                    result.put(quote.getId(), version);
                    break;
                }
            }
        }
        return result;
    }

    private CrmQuoteApproval buildApproval(CrmQuote quote, CrmQuoteVersion version, int round, String action,
            String comment, Long approverEmployeeId, Long operatorId, LocalDateTime now)
    {
        CrmQuoteApproval approval = new CrmQuoteApproval();
        approval.setId(IdWorker.getId());
        approval.setCompanyId(version.getCompanyId());
        approval.setQuoteId(quote.getId());
        approval.setQuoteVersionId(version.getId());
        approval.setApprovalRound(round);
        approval.setApprovalAction(action);
        approval.setApprovalLevel(1);
        approval.setApproverEmployeeId(approverEmployeeId);
        approval.setApprovalAt(now);
        approval.setApprovalComment(comment);
        prepareInsertAudit(approval, operatorId, now);
        return approval;
    }

    private void prepareInsertAudit(CrmAuditEntity entity, Long operatorId, LocalDateTime now)
    {
        entity.setCreateBy(operatorId);
        entity.setCreateTime(now);
        entity.setUpdateBy(operatorId);
        entity.setUpdateTime(now);
        entity.setDelFlag("0");
    }

    private BigDecimal scaleAmount(BigDecimal value)
    {
        if (value == null)
        {
            return ZERO_AMOUNT;
        }
        return value.setScale(AMOUNT_SCALE, RoundingMode.HALF_UP);
    }
}
