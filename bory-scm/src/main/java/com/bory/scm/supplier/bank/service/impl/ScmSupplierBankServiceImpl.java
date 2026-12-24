package com.bory.scm.supplier.bank.service.impl;

import static com.bory.scm.supplier.bank.constants.ScmSupplierBankConstants.ACCOUNT_DATA_CHANGE_TYPES;
import static com.bory.scm.supplier.bank.constants.ScmSupplierBankConstants.ACCOUNT_STATUSES;
import static com.bory.scm.supplier.bank.constants.ScmSupplierBankConstants.ACCOUNT_STATUS_ACTIVE;
import static com.bory.scm.supplier.bank.constants.ScmSupplierBankConstants.ACCOUNT_STATUS_CLOSED;
import static com.bory.scm.supplier.bank.constants.ScmSupplierBankConstants.ACCOUNT_STATUS_PENDING;
import static com.bory.scm.supplier.bank.constants.ScmSupplierBankConstants.ACCOUNT_STATUS_SUSPENDED;
import static com.bory.scm.supplier.bank.constants.ScmSupplierBankConstants.ACCOUNT_TYPES;
import static com.bory.scm.supplier.bank.constants.ScmSupplierBankConstants.ACCOUNT_USAGES;
import static com.bory.scm.supplier.bank.constants.ScmSupplierBankConstants.CANCELLABLE_STATUSES;
import static com.bory.scm.supplier.bank.constants.ScmSupplierBankConstants.CHANGE_STATUSES;
import static com.bory.scm.supplier.bank.constants.ScmSupplierBankConstants.CHANGE_TYPES;
import static com.bory.scm.supplier.bank.constants.ScmSupplierBankConstants.CHANGE_TYPE_ADD;
import static com.bory.scm.supplier.bank.constants.ScmSupplierBankConstants.CHANGE_TYPE_CLOSE;
import static com.bory.scm.supplier.bank.constants.ScmSupplierBankConstants.CHANGE_TYPE_MODIFY;
import static com.bory.scm.supplier.bank.constants.ScmSupplierBankConstants.CHANGE_TYPE_RESTORE;
import static com.bory.scm.supplier.bank.constants.ScmSupplierBankConstants.CHANGE_TYPE_SET_PRIMARY;
import static com.bory.scm.supplier.bank.constants.ScmSupplierBankConstants.CHANGE_TYPE_SUSPEND;
import static com.bory.scm.supplier.bank.constants.ScmSupplierBankConstants.EDITABLE_STATUSES;
import static com.bory.scm.supplier.bank.constants.ScmSupplierBankConstants.FLAG_NO;
import static com.bory.scm.supplier.bank.constants.ScmSupplierBankConstants.FLAG_YES;
import static com.bory.scm.supplier.bank.constants.ScmSupplierBankConstants.REVIEWABLE_STATUSES;
import static com.bory.scm.supplier.bank.constants.ScmSupplierBankConstants.REVIEW_RESULTS;
import static com.bory.scm.supplier.bank.constants.ScmSupplierBankConstants.REVIEW_RESULT_APPROVED;
import static com.bory.scm.supplier.bank.constants.ScmSupplierBankConstants.REVIEW_RESULT_REJECTED;
import static com.bory.scm.supplier.bank.constants.ScmSupplierBankConstants.REVIEW_RESULT_RETURNED;
import static com.bory.scm.supplier.bank.constants.ScmSupplierBankConstants.STATUS_APPLIED;
import static com.bory.scm.supplier.bank.constants.ScmSupplierBankConstants.STATUS_APPROVED;
import static com.bory.scm.supplier.bank.constants.ScmSupplierBankConstants.STATUS_CANCELLED;
import static com.bory.scm.supplier.bank.constants.ScmSupplierBankConstants.STATUS_DRAFT;
import static com.bory.scm.supplier.bank.constants.ScmSupplierBankConstants.STATUS_REJECTED;
import static com.bory.scm.supplier.bank.constants.ScmSupplierBankConstants.STATUS_RETURNED;
import static com.bory.scm.supplier.bank.constants.ScmSupplierBankConstants.STATUS_SUBMITTED;
import static com.bory.scm.supplier.bank.constants.ScmSupplierBankConstants.VERSION_STATUS_ACTIVE;
import static com.bory.scm.supplier.bank.constants.ScmSupplierBankConstants.VERSION_STATUS_APPROVED;
import static com.bory.scm.supplier.bank.constants.ScmSupplierBankConstants.VERSION_STATUS_CANCELLED;
import static com.bory.scm.supplier.bank.constants.ScmSupplierBankConstants.VERSION_STATUS_PENDING;
import static com.bory.scm.supplier.bank.constants.ScmSupplierBankConstants.VERSION_STATUS_REJECTED;
import static com.bory.scm.supplier.bank.constants.ScmSupplierBankConstants.VERSION_STATUS_SUPERSEDED;
import static com.bory.scm.supplier.bank.constants.ScmSupplierBankConstants.VERIFICATION_UNVERIFIED;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.optionalOneOf;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.requireFlag;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.requireOneOf;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.trimToNull;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.upperOrNull;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import com.bory.scm.supplier.bank.domain.ScmSupplierBankAccount;
import com.bory.scm.supplier.bank.domain.ScmSupplierBankAccountVersion;
import com.bory.scm.supplier.bank.domain.ScmSupplierBankChange;
import com.bory.scm.supplier.bank.domain.ScmSupplierBankChangeReview;
import com.bory.scm.supplier.bank.domain.ScmSupplierBankControl;
import com.bory.scm.supplier.bank.dto.ScmSupplierBankDtos;
import com.bory.scm.supplier.bank.mapper.ScmSupplierBankAccountMapper;
import com.bory.scm.supplier.bank.mapper.ScmSupplierBankAccountVersionMapper;
import com.bory.scm.supplier.bank.mapper.ScmSupplierBankChangeMapper;
import com.bory.scm.supplier.bank.mapper.ScmSupplierBankChangeReviewMapper;
import com.bory.scm.supplier.bank.mapper.ScmSupplierBankControlMapper;
import com.bory.scm.supplier.bank.service.IScmSupplierBankService;
import com.bory.scm.supplier.bank.support.SupplierBankAccountCipher;
import com.bory.scm.supplier.bank.support.SupplierBankAccountCipher.SealedAccountNo;
import com.bory.scm.supplier.bank.vo.ScmSupplierBankVOs.AccountVO;
import com.bory.scm.supplier.bank.vo.ScmSupplierBankVOs.AccountVersionVO;
import com.bory.scm.supplier.bank.vo.ScmSupplierBankVOs.ChangeVO;
import com.bory.scm.supplier.bank.vo.ScmSupplierBankVOs.ReviewVO;
import com.bory.scm.supplier.master.domain.ScmSupplier;
import com.bory.scm.supplier.master.mapper.ScmSupplierMapper;
import com.bory.scm.supplier.master.support.ScmNumberService;

@Service
public class ScmSupplierBankServiceImpl implements IScmSupplierBankService
{
    private static final String ACCOUNT_NUMBER_RULE = "SCM_SUPPLIER_BANK_ACCOUNT";
    private static final String CHANGE_NUMBER_RULE = "SCM_SUPPLIER_BANK_CHANGE";
    private static final Pattern CURRENCY_PATTERN = Pattern.compile("^[A-Z]{3}$");
    private static final Pattern COUNTRY_PATTERN = Pattern.compile("^[A-Z]{2}$");

    private final ScmSupplierBankAccountMapper accountMapper;
    private final ScmSupplierBankAccountVersionMapper versionMapper;
    private final ScmSupplierBankChangeMapper changeMapper;
    private final ScmSupplierBankChangeReviewMapper reviewMapper;
    private final ScmSupplierBankControlMapper controlMapper;
    private final ScmSupplierMapper supplierMapper;
    private final ScmNumberService numberService;
    private final SupplierBankAccountCipher cipher;

    public ScmSupplierBankServiceImpl(ScmSupplierBankAccountMapper accountMapper,
            ScmSupplierBankAccountVersionMapper versionMapper,
            ScmSupplierBankChangeMapper changeMapper,
            ScmSupplierBankChangeReviewMapper reviewMapper,
            ScmSupplierBankControlMapper controlMapper,
            ScmSupplierMapper supplierMapper,
            ScmNumberService numberService,
            SupplierBankAccountCipher cipher)
    {
        this.accountMapper = accountMapper;
        this.versionMapper = versionMapper;
        this.changeMapper = changeMapper;
        this.reviewMapper = reviewMapper;
        this.controlMapper = controlMapper;
        this.supplierMapper = supplierMapper;
        this.numberService = numberService;
        this.cipher = cipher;
    }

    @Override
    public IPage<AccountVO> pageAccounts(Page<ScmSupplierBankAccount> page,
            ScmSupplierBankDtos.AccountQuery query)
    {
        ScmSupplierBankDtos.AccountQuery q = query == null ? new ScmSupplierBankDtos.AccountQuery() : query;
        LambdaQueryWrapper<ScmSupplierBankAccount> wrapper = new LambdaQueryWrapper<>();
        String keyword = trimToNull(q.getKeyword());
        if (keyword != null)
        {
            wrapper.and(w -> w.like(ScmSupplierBankAccount::getAccountCode, keyword)
                    .or().like(ScmSupplierBankAccount::getAccountName, keyword)
                    .or().like(ScmSupplierBankAccount::getBankName, keyword));
        }
        if (q.getSupplierId() != null)
        {
            wrapper.eq(ScmSupplierBankAccount::getSupplierId, q.getSupplierId());
        }
        String status = optionalOneOf(upperOrNull(q.getAccountStatus()), ACCOUNT_STATUSES, "账户状态");
        if (status != null)
        {
            wrapper.eq(ScmSupplierBankAccount::getAccountStatus, status);
        }
        String currency = optionalCurrency(q.getCurrencyCode());
        if (currency != null)
        {
            wrapper.eq(ScmSupplierBankAccount::getCurrencyCode, currency);
        }
        String usage = optionalOneOf(upperOrNull(q.getAccountUsage()), ACCOUNT_USAGES, "账户用途");
        if (usage != null)
        {
            wrapper.eq(ScmSupplierBankAccount::getAccountUsage, usage);
        }
        if (q.getIsPrimary() != null)
        {
            wrapper.eq(ScmSupplierBankAccount::getIsPrimary,
                    requireFlag(q.getIsPrimary(), "是否主账户", FLAG_NO));
        }
        wrapper.orderByDesc(ScmSupplierBankAccount::getCreatedAt);
        wrapper.orderByDesc(ScmSupplierBankAccount::getId);
        IPage<ScmSupplierBankAccount> result = accountMapper.selectPage(page, wrapper);
        Page<AccountVO> voPage = new Page<>(result.getCurrent(), result.getSize(), result.getTotal());
        voPage.setRecords(result.getRecords().stream().map(this::toAccountVO).toList());
        return voPage;
    }

    @Override
    public AccountVO accountDetail(Long accountId)
    {
        ScmSupplierBankAccount account = requireAccount(accountId);
        return toAccountVO(account);
    }

    @Override
    public List<AccountVersionVO> listVersions(Long accountId)
    {
        requireAccount(accountId);
        List<ScmSupplierBankAccountVersion> versions = versionMapper.selectByBankAccountId(accountId);
        if (versions == null || versions.isEmpty())
        {
            return List.of();
        }
        return versions.stream().map(AccountVersionVO::from).toList();
    }

    @Override
    public IPage<ChangeVO> pageChanges(Page<ScmSupplierBankChange> page,
            ScmSupplierBankDtos.ChangeQuery query)
    {
        ScmSupplierBankDtos.ChangeQuery q = query == null ? new ScmSupplierBankDtos.ChangeQuery() : query;
        LambdaQueryWrapper<ScmSupplierBankChange> wrapper = new LambdaQueryWrapper<>();
        String keyword = trimToNull(q.getKeyword());
        if (keyword != null)
        {
            wrapper.like(ScmSupplierBankChange::getChangeCode, keyword);
        }
        if (q.getSupplierId() != null)
        {
            wrapper.eq(ScmSupplierBankChange::getSupplierId, q.getSupplierId());
        }
        if (q.getBankAccountId() != null)
        {
            wrapper.eq(ScmSupplierBankChange::getBankAccountId, q.getBankAccountId());
        }
        String type = optionalOneOf(upperOrNull(q.getChangeType()), CHANGE_TYPES, "变更类型");
        if (type != null)
        {
            wrapper.eq(ScmSupplierBankChange::getChangeType, type);
        }
        String status = optionalOneOf(upperOrNull(q.getChangeStatus()), CHANGE_STATUSES, "变更状态");
        if (status != null)
        {
            wrapper.eq(ScmSupplierBankChange::getChangeStatus, status);
        }
        wrapper.orderByDesc(ScmSupplierBankChange::getCreatedAt);
        wrapper.orderByDesc(ScmSupplierBankChange::getId);
        IPage<ScmSupplierBankChange> result = changeMapper.selectPage(page, wrapper);
        Page<ChangeVO> voPage = new Page<>(result.getCurrent(), result.getSize(), result.getTotal());
        voPage.setRecords(result.getRecords().stream().map(change -> ChangeVO.from(change,
                loadVersion(change.getProposedAccountVersionId()))).toList());
        return voPage;
    }

    @Override
    public ChangeVO changeDetail(Long changeId)
    {
        ScmSupplierBankChange change = requireChange(changeId);
        return ChangeVO.from(change, loadVersion(change.getProposedAccountVersionId()));
    }

    @Override
    public List<ReviewVO> listReviews(Long changeId)
    {
        requireChange(changeId);
        List<ScmSupplierBankChangeReview> reviews = reviewMapper.selectByChangeId(changeId);
        if (reviews == null || reviews.isEmpty())
        {
            return List.of();
        }
        return reviews.stream().map(ReviewVO::from).toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ChangeVO createChange(ScmSupplierBankDtos.ChangeSaveRequest request, Long operatorId)
    {
        requireOperator(operatorId);
        if (request == null)
        {
            throw new ServiceException("银行账户变更申请不能为空");
        }
        if (request.supplierId() == null)
        {
            throw new ServiceException("供应商ID不能为空");
        }
        String changeType = upperOrNull(request.changeType());
        if (changeType == null || !CHANGE_TYPES.contains(changeType))
        {
            throw new ServiceException("变更类型取值不合法：" + request.changeType());
        }
        String reason = trimToNull(request.changeReason());
        if (reason == null)
        {
            throw new ServiceException("变更原因不能为空");
        }
        ValidatedAccount payload = null;
        if (ACCOUNT_DATA_CHANGE_TYPES.contains(changeType))
        {
            payload = validatePayload(request.account());
        }
        else if (request.bankAccountId() == null)
        {
            throw new ServiceException("银行账户ID不能为空");
        }
        ScmSupplier supplier = supplierMapper.selectByIdForUpdate(request.supplierId());
        if (supplier == null)
        {
            throw new ServiceException("供应商不存在或已清理", HttpStatus.NOT_FOUND);
        }
        LocalDateTime now = LocalDateTime.now();
        if (CHANGE_TYPE_ADD.equals(changeType))
        {
            return createAddChange(supplier.getId(), reason, payload, operatorId, now);
        }
        if (CHANGE_TYPE_MODIFY.equals(changeType))
        {
            return createModifyChange(supplier.getId(), request.bankAccountId(), reason, payload, operatorId, now);
        }
        return createAccountActionChange(supplier.getId(), request.bankAccountId(), changeType, reason, operatorId, now);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ChangeVO updateChange(Long changeId, ScmSupplierBankDtos.ChangeSaveRequest request, Long operatorId)
    {
        requireOperator(operatorId);
        if (request == null)
        {
            throw new ServiceException("银行账户变更申请不能为空");
        }
        ScmSupplierBankChange change = lockChange(changeId);
        if (!EDITABLE_STATUSES.contains(change.getChangeStatus()))
        {
            throw new ServiceException("当前状态不允许修改变更申请");
        }
        String changeType = upperOrNull(request.changeType());
        if (changeType == null || !CHANGE_TYPES.contains(changeType))
        {
            throw new ServiceException("变更类型取值不合法：" + request.changeType());
        }
        if (!Objects.equals(changeType, change.getChangeType()))
        {
            throw new ServiceException("变更类型不允许修改");
        }
        if (request.supplierId() != null && !Objects.equals(request.supplierId(), change.getSupplierId()))
        {
            throw new ServiceException("变更申请所属供应商不允许修改");
        }
        if (request.bankAccountId() != null && !Objects.equals(request.bankAccountId(), change.getBankAccountId()))
        {
            throw new ServiceException("变更申请所属银行账户不允许修改");
        }
        String reason = trimToNull(request.changeReason());
        if (reason == null)
        {
            throw new ServiceException("变更原因不能为空");
        }
        LocalDateTime now = LocalDateTime.now();
        ScmSupplierBankAccountVersion proposed = null;
        if (CHANGE_TYPE_ADD.equals(changeType))
        {
            ValidatedAccount payload = validatePayload(request.account());
            proposed = updateAddProposal(change, payload);
        }
        else if (CHANGE_TYPE_MODIFY.equals(changeType))
        {
            ValidatedAccount payload = validatePayload(request.account());
            proposed = updateModifyProposal(change, payload);
        }
        change.setChangeReason(reason);
        changeMapper.updateById(change);
        return ChangeVO.from(change, proposed);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ChangeVO submitChange(Long changeId, Long operatorId)
    {
        requireOperator(operatorId);
        ScmSupplierBankChange change = lockChange(changeId);
        if (!EDITABLE_STATUSES.contains(change.getChangeStatus()))
        {
            throw new ServiceException("当前状态不允许提交变更申请");
        }
        if (trimToNull(change.getChangeReason()) == null)
        {
            throw new ServiceException("变更原因不能为空");
        }
        ScmSupplierBankAccountVersion proposed = null;
        if (change.getProposedAccountVersionId() != null)
        {
            proposed = lockVersion(change.getProposedAccountVersionId());
            if (!VERSION_STATUS_PENDING.equals(proposed.getVersionStatus()))
            {
                throw new ServiceException("待提交账户版本状态不正确");
            }
            if (change.getBankAccountId() != null)
            {
                assertNoInFlightChange(change.getBankAccountId(), change.getId());
                assertNoBlockingHmac(change.getSupplierId(), proposed.getAccountNoHmac(), change.getBankAccountId());
            }
            else
            {
                assertNoBlockingHmac(change.getSupplierId(), proposed.getAccountNoHmac(),
                        proposed.getBankAccountId());
            }
        }
        else if (change.getBankAccountId() != null)
        {
            assertNoInFlightChange(change.getBankAccountId(), change.getId());
        }
        change.setChangeStatus(STATUS_SUBMITTED);
        change.setSubmittedAt(LocalDateTime.now());
        changeMapper.updateById(change);
        return ChangeVO.from(change, proposed);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ChangeVO cancelChange(Long changeId, ScmSupplierBankDtos.ChangeActionRequest request, Long operatorId)
    {
        requireOperator(operatorId);
        ScmSupplierBankChange change = lockChange(changeId);
        if (!CANCELLABLE_STATUSES.contains(change.getChangeStatus()))
        {
            throw new ServiceException("当前状态不允许取消变更申请");
        }
        LocalDateTime now = LocalDateTime.now();
        ScmSupplierBankAccountVersion proposed = null;
        if (change.getProposedAccountVersionId() != null)
        {
            proposed = lockVersion(change.getProposedAccountVersionId());
            proposed.setVersionStatus(VERSION_STATUS_CANCELLED);
            versionMapper.updateById(proposed);
            if (CHANGE_TYPE_ADD.equals(change.getChangeType()) && proposed.getBankAccountId() != null)
            {
                ScmSupplierBankAccount shell = accountMapper.selectByIdForUpdate(proposed.getBankAccountId());
                if (shell == null)
                {
                    throw new ServiceException("银行账户不存在或已清理", HttpStatus.NOT_FOUND);
                }
                if (ACCOUNT_STATUS_PENDING.equals(shell.getAccountStatus()))
                {
                    shell.setAccountStatus(ACCOUNT_STATUS_CLOSED);
                    shell.setUpdatedAt(now);
                    accountMapper.updateById(shell);
                }
            }
        }
        change.setChangeStatus(STATUS_CANCELLED);
        changeMapper.updateById(change);
        return ChangeVO.from(change, proposed);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ChangeVO reviewChange(Long changeId, ScmSupplierBankDtos.ChangeReviewRequest request, Long reviewerId)
    {
        if (reviewerId == null)
        {
            throw new ServiceException("审核人不能为空");
        }
        if (request == null)
        {
            throw new ServiceException("审核请求不能为空");
        }
        ScmSupplierBankChange change = lockChange(changeId);
        if (!REVIEWABLE_STATUSES.contains(change.getChangeStatus()))
        {
            throw new ServiceException("当前状态不允许审核变更申请");
        }
        String result = upperOrNull(request.reviewResult());
        if (result == null || !REVIEW_RESULTS.contains(result))
        {
            throw new ServiceException("审核结果取值不合法：" + result);
        }
        ScmSupplierBankAccountVersion proposed = null;
        if (change.getProposedAccountVersionId() != null)
        {
            proposed = lockVersion(change.getProposedAccountVersionId());
            if (!VERSION_STATUS_PENDING.equals(proposed.getVersionStatus()))
            {
                throw new ServiceException("待审核账户版本状态不正确");
            }
        }
        LocalDateTime now = LocalDateTime.now();
        ScmSupplierBankChangeReview review = new ScmSupplierBankChangeReview();
        review.setId(IdWorker.getId());
        review.setBankChangeId(change.getId());
        review.setReviewerId(reviewerId);
        review.setReviewResult(result);
        review.setReviewComment(trimToNull(request.reviewComment()));
        review.setReviewedAt(now);
        review.setCreatedAt(now);
        reviewMapper.insert(review);
        if (REVIEW_RESULT_APPROVED.equals(result))
        {
            change.setChangeStatus(STATUS_APPROVED);
            change.setApprovedAt(now);
            if (proposed != null)
            {
                proposed.setVersionStatus(VERSION_STATUS_APPROVED);
                proposed.setApprovedAt(now);
                versionMapper.updateById(proposed);
            }
        }
        else if (REVIEW_RESULT_RETURNED.equals(result))
        {
            change.setChangeStatus(STATUS_RETURNED);
        }
        else if (REVIEW_RESULT_REJECTED.equals(result))
        {
            change.setChangeStatus(STATUS_REJECTED);
            if (proposed != null)
            {
                proposed.setVersionStatus(VERSION_STATUS_REJECTED);
                versionMapper.updateById(proposed);
            }
            if (CHANGE_TYPE_ADD.equals(change.getChangeType()) && proposed != null
                    && proposed.getBankAccountId() != null)
            {
                ScmSupplierBankAccount shell = accountMapper.selectByIdForUpdate(proposed.getBankAccountId());
                if (shell != null && ACCOUNT_STATUS_PENDING.equals(shell.getAccountStatus()))
                {
                    shell.setAccountStatus(ACCOUNT_STATUS_CLOSED);
                    shell.setUpdatedAt(now);
                    accountMapper.updateById(shell);
                }
            }
        }
        changeMapper.updateById(change);
        return ChangeVO.from(change, proposed);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ChangeVO applyChange(Long changeId, Long operatorId)
    {
        requireOperator(operatorId);
        ScmSupplierBankChange change = lockChange(changeId);
        if (!STATUS_APPROVED.equals(change.getChangeStatus()))
        {
            throw new ServiceException("当前状态不允许应用变更申请");
        }
        LocalDateTime now = LocalDateTime.now();
        String type = change.getChangeType();
        if (CHANGE_TYPE_ADD.equals(type))
        {
            return applyAddChange(change, now);
        }
        if (CHANGE_TYPE_MODIFY.equals(type))
        {
            return applyModifyChange(change, now);
        }
        if (CHANGE_TYPE_SET_PRIMARY.equals(type))
        {
            return applySetPrimaryChange(change, now);
        }
        if (CHANGE_TYPE_SUSPEND.equals(type))
        {
            return applyStatusChange(change, ACCOUNT_STATUS_SUSPENDED, now);
        }
        if (CHANGE_TYPE_CLOSE.equals(type))
        {
            return applyStatusChange(change, ACCOUNT_STATUS_CLOSED, now);
        }
        if (CHANGE_TYPE_RESTORE.equals(type))
        {
            return applyRestoreChange(change, now);
        }
        throw new ServiceException("变更类型不支持应用");
    }

    private ChangeVO createAddChange(Long supplierId, String reason, ValidatedAccount payload, Long operatorId,
            LocalDateTime now)
    {
        SealedAccountNo sealed = cipher.seal(payload.accountNo());
        assertNoBlockingHmac(supplierId, sealed.hmac(), null);
        Long accountId = IdWorker.getId();
        Long changeId = IdWorker.getId();
        Long versionId = IdWorker.getId();
        ScmSupplierBankAccount account = new ScmSupplierBankAccount();
        account.setId(accountId);
        account.setSupplierId(supplierId);
        account.setAccountCode(numberService.next(ACCOUNT_NUMBER_RULE, accountId));
        account.setAccountName(payload.accountName());
        account.setAccountType(payload.accountType());
        account.setAccountUsage(payload.accountUsage());
        account.setCurrencyCode(payload.currencyCode());
        account.setBankName(payload.bankName());
        account.setBankBranchName(payload.bankBranchName());
        account.setBankCountryCode(payload.bankCountryCode());
        account.setCurrentVersionId(null);
        account.setAccountStatus(ACCOUNT_STATUS_PENDING);
        account.setIsPrimary(FLAG_NO);
        account.setVersion(1);
        account.setCreatedAt(now);
        account.setUpdatedAt(now);
        accountMapper.insert(account);
        ScmSupplierBankAccountVersion version = buildVersion(versionId, accountId, 1, changeId, payload, sealed, now);
        versionMapper.insert(version);
        ScmSupplierBankChange change = buildChange(changeId, supplierId, null, CHANGE_TYPE_ADD, reason,
                operatorId, versionId, now);
        change.setChangeCode(numberService.next(CHANGE_NUMBER_RULE, changeId));
        changeMapper.insert(change);
        return ChangeVO.from(change, version);
    }

    private ChangeVO createModifyChange(Long supplierId, Long accountId, String reason, ValidatedAccount payload,
            Long operatorId, LocalDateTime now)
    {
        if (accountId == null)
        {
            throw new ServiceException("银行账户ID不能为空");
        }
        ScmSupplierBankAccount account = accountMapper.selectByIdForUpdate(accountId);
        if (account == null)
        {
            throw new ServiceException("银行账户不存在或已清理", HttpStatus.NOT_FOUND);
        }
        requireAccountOwnership(account, supplierId);
        if (!ACCOUNT_STATUS_ACTIVE.equals(account.getAccountStatus())
                && !ACCOUNT_STATUS_SUSPENDED.equals(account.getAccountStatus()))
        {
            throw new ServiceException("当前账户状态不允许发起账户信息变更");
        }
        validateModifyAgainstAccount(account, payload);
        SealedAccountNo sealed = cipher.seal(payload.accountNo());
        assertNoBlockingHmac(supplierId, sealed.hmac(), account.getId());
        assertNoInFlightChange(account.getId(), null);
        Integer maxVersion = versionMapper.selectMaxVersionNo(account.getId());
        int nextVersionNo = (maxVersion == null ? 0 : maxVersion) + 1;
        Long changeId = IdWorker.getId();
        Long versionId = IdWorker.getId();
        ScmSupplierBankAccountVersion version = buildVersion(versionId, account.getId(), nextVersionNo, changeId,
                payload, sealed, now);
        versionMapper.insert(version);
        ScmSupplierBankChange change = buildChange(changeId, supplierId, account.getId(), CHANGE_TYPE_MODIFY,
                reason, operatorId, versionId, now);
        change.setChangeCode(numberService.next(CHANGE_NUMBER_RULE, changeId));
        changeMapper.insert(change);
        return ChangeVO.from(change, version);
    }

    private ChangeVO createAccountActionChange(Long supplierId, Long accountId, String changeType, String reason,
            Long operatorId, LocalDateTime now)
    {
        ScmSupplierBankAccount account = accountMapper.selectByIdForUpdate(accountId);
        if (account == null)
        {
            throw new ServiceException("银行账户不存在或已清理", HttpStatus.NOT_FOUND);
        }
        requireAccountOwnership(account, supplierId);
        validateActionAccountState(changeType, account);
        assertNoInFlightChange(accountId, null);
        Long changeId = IdWorker.getId();
        ScmSupplierBankChange change = buildChange(changeId, supplierId, accountId, changeType, reason,
                operatorId, null, now);
        change.setChangeCode(numberService.next(CHANGE_NUMBER_RULE, changeId));
        changeMapper.insert(change);
        return ChangeVO.from(change, null);
    }

    private ScmSupplierBankAccountVersion updateAddProposal(ScmSupplierBankChange change, ValidatedAccount payload)
    {
        ScmSupplier supplier = supplierMapper.selectByIdForUpdate(change.getSupplierId());
        if (supplier == null)
        {
            throw new ServiceException("供应商不存在或已清理", HttpStatus.NOT_FOUND);
        }
        SealedAccountNo sealed = cipher.seal(payload.accountNo());
        assertNoBlockingHmac(change.getSupplierId(), sealed.hmac(), null);
        ScmSupplierBankAccountVersion proposed = lockVersion(change.getProposedAccountVersionId());
        if (!VERSION_STATUS_PENDING.equals(proposed.getVersionStatus()))
        {
            throw new ServiceException("待修改账户版本状态不正确");
        }
        applyPayloadToVersion(proposed, payload, sealed);
        versionMapper.updateById(proposed);
        if (proposed.getBankAccountId() != null)
        {
            ScmSupplierBankAccount shell = accountMapper.selectByIdForUpdate(proposed.getBankAccountId());
            if (shell != null)
            {
                shell.setAccountName(payload.accountName());
                shell.setBankName(payload.bankName());
                shell.setBankBranchName(payload.bankBranchName());
                shell.setCurrencyCode(payload.currencyCode());
                shell.setAccountUsage(payload.accountUsage());
                shell.setAccountType(payload.accountType());
                shell.setBankCountryCode(payload.bankCountryCode());
                shell.setUpdatedAt(LocalDateTime.now());
                accountMapper.updateById(shell);
            }
        }
        return proposed;
    }

    private ScmSupplierBankAccountVersion updateModifyProposal(ScmSupplierBankChange change, ValidatedAccount payload)
    {
        ScmSupplierBankAccount account = accountMapper.selectByIdForUpdate(change.getBankAccountId());
        if (account == null)
        {
            throw new ServiceException("银行账户不存在或已清理", HttpStatus.NOT_FOUND);
        }
        requireAccountOwnership(account, change.getSupplierId());
        if (!ACCOUNT_STATUS_ACTIVE.equals(account.getAccountStatus())
                && !ACCOUNT_STATUS_SUSPENDED.equals(account.getAccountStatus()))
        {
            throw new ServiceException("当前账户状态不允许修改账户信息");
        }
        validateModifyAgainstAccount(account, payload);
        SealedAccountNo sealed = cipher.seal(payload.accountNo());
        assertNoBlockingHmac(change.getSupplierId(), sealed.hmac(), account.getId());
        ScmSupplierBankAccountVersion proposed = lockVersion(change.getProposedAccountVersionId());
        if (!Objects.equals(proposed.getBankAccountId(), account.getId()))
        {
            throw new ServiceException("待修改账户版本与银行账户不匹配");
        }
        if (!VERSION_STATUS_PENDING.equals(proposed.getVersionStatus()))
        {
            throw new ServiceException("待修改账户版本状态不正确");
        }
        applyPayloadToVersion(proposed, payload, sealed);
        versionMapper.updateById(proposed);
        return proposed;
    }

    private ChangeVO applyAddChange(ScmSupplierBankChange change, LocalDateTime now)
    {
        if (change.getProposedAccountVersionId() == null)
        {
            throw new ServiceException("新增账户变更缺少待应用版本");
        }
        ScmSupplierBankAccountVersion proposed = lockVersion(change.getProposedAccountVersionId());
        if (!VERSION_STATUS_APPROVED.equals(proposed.getVersionStatus()))
        {
            throw new ServiceException("待应用账户版本未审核通过");
        }
        if (proposed.getBankAccountId() == null)
        {
            throw new ServiceException("待应用账户版本缺少银行账户归属");
        }
        ScmSupplierBankAccount shell = accountMapper.selectByIdForUpdate(proposed.getBankAccountId());
        if (shell == null)
        {
            throw new ServiceException("银行账户不存在或已清理", HttpStatus.NOT_FOUND);
        }
        requireAccountOwnership(shell, change.getSupplierId());
        if (!ACCOUNT_STATUS_PENDING.equals(shell.getAccountStatus()))
        {
            throw new ServiceException("银行账户当前状态不允许应用新增");
        }
        assertNoBlockingHmac(change.getSupplierId(), proposed.getAccountNoHmac(), shell.getId());
        proposed.setVersionStatus(VERSION_STATUS_ACTIVE);
        proposed.setEffectiveAt(now);
        versionMapper.updateById(proposed);
        shell.setAccountStatus(ACCOUNT_STATUS_ACTIVE);
        shell.setCurrentVersionId(proposed.getId());
        shell.setVersion(nextVersion(shell.getVersion()));
        shell.setAccountName(proposed.getAccountName());
        shell.setBankName(proposed.getBankName());
        shell.setBankBranchName(proposed.getBankBranchName());
        shell.setCurrencyCode(proposed.getCurrencyCode());
        shell.setAccountUsage(proposed.getAccountUsage());
        shell.setIsPrimary(FLAG_NO);
        shell.setUpdatedAt(now);
        accountMapper.updateById(shell);
        return finishApply(change, proposed, now);
    }

    private ChangeVO applyModifyChange(ScmSupplierBankChange change, LocalDateTime now)
    {
        if (change.getBankAccountId() == null || change.getProposedAccountVersionId() == null)
        {
            throw new ServiceException("修改账户变更缺少银行账户或待应用版本");
        }
        ScmSupplierBankAccount account = accountMapper.selectByIdForUpdate(change.getBankAccountId());
        if (account == null)
        {
            throw new ServiceException("银行账户不存在或已清理", HttpStatus.NOT_FOUND);
        }
        requireAccountOwnership(account, change.getSupplierId());
        if (!ACCOUNT_STATUS_ACTIVE.equals(account.getAccountStatus()))
        {
            throw new ServiceException("银行账户当前状态不允许应用修改");
        }
        ScmSupplierBankAccountVersion proposed = lockVersion(change.getProposedAccountVersionId());
        if (!Objects.equals(proposed.getBankAccountId(), account.getId()))
        {
            throw new ServiceException("待应用账户版本与银行账户不匹配");
        }
        if (!VERSION_STATUS_APPROVED.equals(proposed.getVersionStatus()))
        {
            throw new ServiceException("待应用账户版本未审核通过");
        }
        assertNoBlockingHmac(change.getSupplierId(), proposed.getAccountNoHmac(), account.getId());
        if (account.getCurrentVersionId() != null)
        {
            ScmSupplierBankAccountVersion current = versionMapper.selectByIdForUpdate(account.getCurrentVersionId());
            if (current != null && VERSION_STATUS_ACTIVE.equals(current.getVersionStatus()))
            {
                current.setVersionStatus(VERSION_STATUS_SUPERSEDED);
                current.setExpireAt(now);
                versionMapper.updateById(current);
            }
        }
        proposed.setVersionStatus(VERSION_STATUS_ACTIVE);
        proposed.setEffectiveAt(now);
        versionMapper.updateById(proposed);
        account.setCurrentVersionId(proposed.getId());
        account.setVersion(nextVersion(account.getVersion()));
        account.setAccountName(proposed.getAccountName());
        account.setBankName(proposed.getBankName());
        account.setBankBranchName(proposed.getBankBranchName());
        account.setCurrencyCode(proposed.getCurrencyCode());
        account.setAccountUsage(proposed.getAccountUsage());
        account.setUpdatedAt(now);
        accountMapper.updateById(account);
        return finishApply(change, proposed, now);
    }

    private ChangeVO applySetPrimaryChange(ScmSupplierBankChange change, LocalDateTime now)
    {
        Long targetId = change.getBankAccountId();
        if (targetId == null)
        {
            throw new ServiceException("银行账户ID不能为空");
        }
        ScmSupplierBankAccount preview = accountMapper.selectById(targetId);
        if (preview == null)
        {
            throw new ServiceException("银行账户不存在或已清理", HttpStatus.NOT_FOUND);
        }
        requireAccountOwnership(preview, change.getSupplierId());
        if (!ACCOUNT_STATUS_ACTIVE.equals(preview.getAccountStatus()))
        {
            throw new ServiceException("仅启用状态的银行账户可设为主账户");
        }
        if (isYes(preview.getIsPrimary()))
        {
            throw new ServiceException("该银行账户已是主账户");
        }
        ScmSupplierBankControl control = lockControl(change.getSupplierId(), preview.getCurrencyCode(),
                preview.getAccountUsage(), now);
        Long previousPrimaryId = control.getPrimaryAccountId();
        if (Objects.equals(previousPrimaryId, targetId))
        {
            throw new ServiceException("该银行账户已是主账户");
        }
        ScmSupplierBankAccount target = accountMapper.selectByIdForUpdate(targetId);
        if (target == null)
        {
            throw new ServiceException("银行账户不存在或已清理", HttpStatus.NOT_FOUND);
        }
        requireAccountOwnership(target, change.getSupplierId());
        if (!ACCOUNT_STATUS_ACTIVE.equals(target.getAccountStatus()))
        {
            throw new ServiceException("仅启用状态的银行账户可设为主账户");
        }
        if (isYes(target.getIsPrimary()))
        {
            throw new ServiceException("该银行账户已是主账户");
        }
        if (previousPrimaryId != null && !Objects.equals(previousPrimaryId, targetId))
        {
            ScmSupplierBankAccount previous = accountMapper.selectByIdForUpdate(previousPrimaryId);
            if (previous == null)
            {
                throw new ServiceException("原主账户数据异常，无法切换主账户");
            }
            previous.setIsPrimary(FLAG_NO);
            previous.setVersion(nextVersion(previous.getVersion()));
            previous.setUpdatedAt(now);
            accountMapper.updateById(previous);
        }
        target.setIsPrimary(FLAG_YES);
        target.setVersion(nextVersion(target.getVersion()));
        target.setUpdatedAt(now);
        accountMapper.updateById(target);
        control.setPrimaryAccountId(targetId);
        control.setVersion(nextVersion(control.getVersion()));
        control.setUpdatedAt(now);
        controlMapper.updateById(control);
        return finishApply(change, null, now);
    }

    private ChangeVO applyStatusChange(ScmSupplierBankChange change, String targetStatus, LocalDateTime now)
    {
        Long accountId = change.getBankAccountId();
        if (accountId == null)
        {
            throw new ServiceException("银行账户ID不能为空");
        }
        ScmSupplierBankAccount preview = accountMapper.selectById(accountId);
        if (preview == null)
        {
            throw new ServiceException("银行账户不存在或已清理", HttpStatus.NOT_FOUND);
        }
        requireAccountOwnership(preview, change.getSupplierId());
        validateTargetStatusForApply(change.getChangeType(), preview.getAccountStatus());
        ScmSupplierBankControl control = lockControl(change.getSupplierId(), preview.getCurrencyCode(),
                preview.getAccountUsage(), now);
        ScmSupplierBankAccount account = accountMapper.selectByIdForUpdate(accountId);
        if (account == null)
        {
            throw new ServiceException("银行账户不存在或已清理", HttpStatus.NOT_FOUND);
        }
        requireAccountOwnership(account, change.getSupplierId());
        validateTargetStatusForApply(change.getChangeType(), account.getAccountStatus());
        boolean wasPrimary = isYes(account.getIsPrimary());
        account.setAccountStatus(targetStatus);
        if (wasPrimary)
        {
            account.setIsPrimary(FLAG_NO);
        }
        account.setVersion(nextVersion(account.getVersion()));
        account.setUpdatedAt(now);
        accountMapper.updateById(account);
        if (control != null && (Objects.equals(control.getPrimaryAccountId(), accountId)
                || (wasPrimary && control.getPrimaryAccountId() == null)))
        {
            control.setPrimaryAccountId(null);
            control.setVersion(nextVersion(control.getVersion()));
            control.setUpdatedAt(now);
            controlMapper.updateById(control);
        }
        return finishApply(change, null, now);
    }

    private ChangeVO applyRestoreChange(ScmSupplierBankChange change, LocalDateTime now)
    {
        Long accountId = change.getBankAccountId();
        if (accountId == null)
        {
            throw new ServiceException("银行账户ID不能为空");
        }
        ScmSupplierBankAccount account = accountMapper.selectByIdForUpdate(accountId);
        if (account == null)
        {
            throw new ServiceException("银行账户不存在或已清理", HttpStatus.NOT_FOUND);
        }
        requireAccountOwnership(account, change.getSupplierId());
        if (!ACCOUNT_STATUS_SUSPENDED.equals(account.getAccountStatus()))
        {
            throw new ServiceException("仅暂停状态的银行账户可恢复");
        }
        account.setAccountStatus(ACCOUNT_STATUS_ACTIVE);
        if (account.getIsPrimary() == null)
        {
            account.setIsPrimary(FLAG_NO);
        }
        account.setVersion(nextVersion(account.getVersion()));
        account.setUpdatedAt(now);
        accountMapper.updateById(account);
        return finishApply(change, null, now);
    }

    private ChangeVO finishApply(ScmSupplierBankChange change, ScmSupplierBankAccountVersion proposed,
            LocalDateTime now)
    {
        change.setChangeStatus(STATUS_APPLIED);
        change.setEffectiveAt(now);
        changeMapper.updateById(change);
        return ChangeVO.from(change, proposed);
    }

    private ScmSupplierBankControl lockControl(Long supplierId, String currencyCode, String accountUsage,
            LocalDateTime now)
    {
        controlMapper.insertIgnore(IdWorker.getId(), supplierId, currencyCode, accountUsage, now);
        ScmSupplierBankControl control = controlMapper.selectForUpdate(supplierId, currencyCode, accountUsage);
        if (control == null)
        {
            throw new ServiceException("主账户控制记录不存在，请重试", HttpStatus.CONFLICT);
        }
        return control;
    }

    private void validateActionAccountState(String changeType, ScmSupplierBankAccount account)
    {
        String status = account.getAccountStatus();
        if (CHANGE_TYPE_SET_PRIMARY.equals(changeType))
        {
            if (!ACCOUNT_STATUS_ACTIVE.equals(status) || isYes(account.getIsPrimary()))
            {
                throw new ServiceException("仅启用且非主账户的银行账户可设置为主账户");
            }
        }
        else if (CHANGE_TYPE_SUSPEND.equals(changeType))
        {
            if (!ACCOUNT_STATUS_ACTIVE.equals(status))
            {
                throw new ServiceException("仅启用状态的银行账户可暂停");
            }
        }
        else if (CHANGE_TYPE_RESTORE.equals(changeType))
        {
            if (!ACCOUNT_STATUS_SUSPENDED.equals(status))
            {
                throw new ServiceException("仅暂停状态的银行账户可恢复");
            }
        }
        else if (CHANGE_TYPE_CLOSE.equals(changeType))
        {
            if (!ACCOUNT_STATUS_ACTIVE.equals(status) && !ACCOUNT_STATUS_SUSPENDED.equals(status))
            {
                throw new ServiceException("仅启用或暂停状态的银行账户可关闭");
            }
        }
        else
        {
            throw new ServiceException("不支持的账户操作类型：" + changeType);
        }
    }

    private void validateTargetStatusForApply(String changeType, String currentStatus)
    {
        if (CHANGE_TYPE_SUSPEND.equals(changeType))
        {
            if (!ACCOUNT_STATUS_ACTIVE.equals(currentStatus))
            {
                throw new ServiceException("仅启用状态的银行账户可暂停");
            }
        }
        else if (CHANGE_TYPE_CLOSE.equals(changeType))
        {
            if (!ACCOUNT_STATUS_ACTIVE.equals(currentStatus) && !ACCOUNT_STATUS_SUSPENDED.equals(currentStatus))
            {
                throw new ServiceException("仅启用或暂停状态的银行账户可关闭");
            }
        }
    }

    private void validateModifyAgainstAccount(ScmSupplierBankAccount account, ValidatedAccount payload)
    {
        if (isYes(account.getIsPrimary())
                && (!Objects.equals(account.getCurrencyCode(), payload.currencyCode())
                        || !Objects.equals(account.getAccountUsage(), payload.accountUsage())))
        {
            throw new ServiceException("主账户不允许修改币种或账户用途");
        }
        if (!Objects.equals(account.getAccountType(), payload.accountType()))
        {
            throw new ServiceException("账户类型不允许修改");
        }
        if (!Objects.equals(account.getBankCountryCode(), payload.bankCountryCode()))
        {
            throw new ServiceException("银行国家不允许修改");
        }
    }

    private ValidatedAccount validatePayload(ScmSupplierBankDtos.AccountPayload payload)
    {
        if (payload == null)
        {
            throw new ServiceException("银行账户资料不能为空");
        }
        String accountName = trimToNull(payload.accountName());
        if (accountName == null)
        {
            throw new ServiceException("账户名称不能为空");
        }
        if (accountName.length() > 200)
        {
            throw new ServiceException("账户名称长度不能超过200");
        }
        String accountNo = trimToNull(payload.accountNo());
        if (accountNo == null)
        {
            throw new ServiceException("银行账号不能为空");
        }
        String accountType = requireOneOf(upperOrNull(payload.accountType()), ACCOUNT_TYPES, "账户类型");
        String accountUsage = requireOneOf(upperOrNull(payload.accountUsage()), ACCOUNT_USAGES, "账户用途");
        String currencyCode = upperOrNull(payload.currencyCode());
        if (currencyCode == null || !CURRENCY_PATTERN.matcher(currencyCode).matches())
        {
            throw new ServiceException("币种代码格式不正确：" + payload.currencyCode());
        }
        String bankName = trimToNull(payload.bankName());
        if (bankName == null)
        {
            throw new ServiceException("开户行名称不能为空");
        }
        if (bankName.length() > 128)
        {
            throw new ServiceException("开户行名称长度不能超过128");
        }
        String bankBranchName = trimToNull(payload.bankBranchName());
        if (bankBranchName != null && bankBranchName.length() > 200)
        {
            throw new ServiceException("开户支行名称长度不能超过200");
        }
        String bankCountryCode = upperOrNull(payload.bankCountryCode());
        if (bankCountryCode == null || !COUNTRY_PATTERN.matcher(bankCountryCode).matches())
        {
            throw new ServiceException("银行国家代码格式不正确：" + payload.bankCountryCode());
        }
        return new ValidatedAccount(accountName, accountNo, accountType, accountUsage, currencyCode,
                bankName, bankBranchName, bankCountryCode);
    }

    private String optionalCurrency(String value)
    {
        String currency = upperOrNull(value);
        if (currency != null && !CURRENCY_PATTERN.matcher(currency).matches())
        {
            throw new ServiceException("币种代码格式不正确：" + value);
        }
        return currency;
    }

    private ScmSupplierBankAccountVersion buildVersion(Long versionId, Long accountId, int versionNo,
            Long changeId, ValidatedAccount payload, SealedAccountNo sealed, LocalDateTime now)
    {
        ScmSupplierBankAccountVersion version = new ScmSupplierBankAccountVersion();
        version.setId(versionId);
        version.setBankAccountId(accountId);
        version.setVersionNo(versionNo);
        version.setCreatedFromChangeId(changeId);
        version.setAccountName(payload.accountName());
        version.setAccountNoEncrypted(sealed.encrypted());
        version.setAccountNoMasked(sealed.masked());
        version.setAccountNoHmac(sealed.hmac());
        version.setBankName(payload.bankName());
        version.setBankBranchName(payload.bankBranchName());
        version.setCurrencyCode(payload.currencyCode());
        version.setAccountUsage(payload.accountUsage());
        version.setVersionStatus(VERSION_STATUS_PENDING);
        version.setVerificationStatus(VERIFICATION_UNVERIFIED);
        version.setVerificationCompletedAt(null);
        version.setApprovedAt(null);
        version.setEffectiveAt(null);
        version.setExpireAt(null);
        version.setKeyVersion(sealed.keyVersion());
        version.setCreatedAt(now);
        return version;
    }

    private void applyPayloadToVersion(ScmSupplierBankAccountVersion version, ValidatedAccount payload,
            SealedAccountNo sealed)
    {
        version.setAccountName(payload.accountName());
        version.setAccountNoEncrypted(sealed.encrypted());
        version.setAccountNoMasked(sealed.masked());
        version.setAccountNoHmac(sealed.hmac());
        version.setBankName(payload.bankName());
        version.setBankBranchName(payload.bankBranchName());
        version.setCurrencyCode(payload.currencyCode());
        version.setAccountUsage(payload.accountUsage());
        version.setKeyVersion(sealed.keyVersion());
    }

    private ScmSupplierBankChange buildChange(Long changeId, Long supplierId, Long bankAccountId,
            String changeType, String reason, Long operatorId, Long proposedVersionId, LocalDateTime now)
    {
        ScmSupplierBankChange change = new ScmSupplierBankChange();
        change.setId(changeId);
        change.setSupplierId(supplierId);
        change.setBankAccountId(bankAccountId);
        change.setChangeType(changeType);
        change.setProposedAccountVersionId(proposedVersionId);
        change.setChangeStatus(STATUS_DRAFT);
        change.setApplicantId(operatorId);
        change.setChangeReason(reason);
        change.setCreatedAt(now);
        return change;
    }

    private void assertNoInFlightChange(Long bankAccountId, Long excludeChangeId)
    {
        Long count = changeMapper.countInFlightByAccountId(bankAccountId, excludeChangeId);
        if (count != null && count > 0)
        {
            throw new ServiceException("该银行账户存在待处理变更，请先处理后再操作", HttpStatus.CONFLICT);
        }
    }

    private void assertNoBlockingHmac(Long supplierId, String hmac, Long excludeAccountId)
    {
        Long count = versionMapper.countBlockingByHmac(supplierId, hmac, excludeAccountId);
        if (count != null && count > 0)
        {
            throw new ServiceException("供应商已存在相同账号的银行账户，请勿重复提交", HttpStatus.CONFLICT);
        }
    }

    private void requireAccountOwnership(ScmSupplierBankAccount account, Long supplierId)
    {
        if (!Objects.equals(account.getSupplierId(), supplierId))
        {
            throw new ServiceException("银行账户不属于该供应商", HttpStatus.FORBIDDEN);
        }
    }

    private void requireOperator(Long operatorId)
    {
        if (operatorId == null)
        {
            throw new ServiceException("操作人不能为空");
        }
    }

    private ScmSupplierBankAccount requireAccount(Long accountId)
    {
        if (accountId == null)
        {
            throw new ServiceException("银行账户ID不能为空");
        }
        ScmSupplierBankAccount account = accountMapper.selectById(accountId);
        if (account == null)
        {
            throw new ServiceException("银行账户不存在或已清理", HttpStatus.NOT_FOUND);
        }
        return account;
    }

    private ScmSupplierBankAccountVersion loadVersion(Long versionId)
    {
        return versionId == null ? null : versionMapper.selectById(versionId);
    }

    private ScmSupplierBankAccountVersion lockVersion(Long versionId)
    {
        if (versionId == null)
        {
            throw new ServiceException("账户版本ID不能为空");
        }
        ScmSupplierBankAccountVersion version = versionMapper.selectByIdForUpdate(versionId);
        if (version == null)
        {
            throw new ServiceException("账户版本不存在或已清理", HttpStatus.NOT_FOUND);
        }
        return version;
    }

    private ScmSupplierBankChange requireChange(Long changeId)
    {
        if (changeId == null)
        {
            throw new ServiceException("变更申请ID不能为空");
        }
        ScmSupplierBankChange change = changeMapper.selectById(changeId);
        if (change == null)
        {
            throw new ServiceException("变更申请不存在或已清理", HttpStatus.NOT_FOUND);
        }
        return change;
    }

    private ScmSupplierBankChange lockChange(Long changeId)
    {
        if (changeId == null)
        {
            throw new ServiceException("变更申请ID不能为空");
        }
        ScmSupplierBankChange change = changeMapper.selectByIdForUpdate(changeId);
        if (change == null)
        {
            throw new ServiceException("变更申请不存在或已清理", HttpStatus.NOT_FOUND);
        }
        return change;
    }

    private AccountVO toAccountVO(ScmSupplierBankAccount account)
    {
        ScmSupplierBankAccountVersion current = loadVersion(account.getCurrentVersionId());
        return AccountVO.from(account, current);
    }

    private static int nextVersion(Integer version)
    {
        return (version == null ? 1 : version) + 1;
    }

    private static boolean isYes(Integer flag)
    {
        return Integer.valueOf(FLAG_YES).equals(flag);
    }

    private record ValidatedAccount(
            String accountName,
            String accountNo,
            String accountType,
            String accountUsage,
            String currencyCode,
            String bankName,
            String bankBranchName,
            String bankCountryCode)
    {
    }
}
