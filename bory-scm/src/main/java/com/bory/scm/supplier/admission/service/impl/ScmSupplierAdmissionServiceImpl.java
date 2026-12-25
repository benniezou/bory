package com.bory.scm.supplier.admission.service.impl;

import static com.bory.scm.supplier.admission.constants.ScmSupplierAdmissionConstants.ACTIVE_ADMISSION_STATUSES;
import static com.bory.scm.supplier.admission.constants.ScmSupplierAdmissionConstants.ADMISSION_STATUSES;
import static com.bory.scm.supplier.admission.constants.ScmSupplierAdmissionConstants.APPLICANT_INTERNAL;
import static com.bory.scm.supplier.admission.constants.ScmSupplierAdmissionConstants.APPLICANT_PORTAL;
import static com.bory.scm.supplier.admission.constants.ScmSupplierAdmissionConstants.APPLICANT_TYPES;
import static com.bory.scm.supplier.admission.constants.ScmSupplierAdmissionConstants.CANCELLABLE_STATUSES;
import static com.bory.scm.supplier.admission.constants.ScmSupplierAdmissionConstants.canTransition;
import static com.bory.scm.supplier.admission.constants.ScmSupplierAdmissionConstants.EDITABLE_STATUSES;
import static com.bory.scm.supplier.admission.constants.ScmSupplierAdmissionConstants.REVIEWABLE_STATUSES;
import static com.bory.scm.supplier.admission.constants.ScmSupplierAdmissionConstants.REVIEW_RESULTS;
import static com.bory.scm.supplier.admission.constants.ScmSupplierAdmissionConstants.REVIEW_RESULT_APPROVED;
import static com.bory.scm.supplier.admission.constants.ScmSupplierAdmissionConstants.REVIEW_RESULT_CANCELLED;
import static com.bory.scm.supplier.admission.constants.ScmSupplierAdmissionConstants.REVIEW_RESULT_REJECTED;
import static com.bory.scm.supplier.admission.constants.ScmSupplierAdmissionConstants.REVIEW_RESULT_RETURNED;
import static com.bory.scm.supplier.admission.constants.ScmSupplierAdmissionConstants.REVIEW_RESULT_WITHDRAWN;
import static com.bory.scm.supplier.admission.constants.ScmSupplierAdmissionConstants.RULE_STATUS_ACTIVE;
import static com.bory.scm.supplier.admission.constants.ScmSupplierAdmissionConstants.STATUS_APPROVED;
import static com.bory.scm.supplier.admission.constants.ScmSupplierAdmissionConstants.STATUS_CANCELLED;
import static com.bory.scm.supplier.admission.constants.ScmSupplierAdmissionConstants.STATUS_DRAFT;
import static com.bory.scm.supplier.admission.constants.ScmSupplierAdmissionConstants.STATUS_REJECTED;
import static com.bory.scm.supplier.admission.constants.ScmSupplierAdmissionConstants.STATUS_RETURNED;
import static com.bory.scm.supplier.admission.constants.ScmSupplierAdmissionConstants.STATUS_SUBMITTED;
import static com.bory.scm.supplier.admission.constants.ScmSupplierAdmissionConstants.STATUS_UNDER_REVIEW;
import static com.bory.scm.supplier.admission.constants.ScmSupplierAdmissionConstants.STATUS_WITHDRAWN;
import static com.bory.scm.supplier.admission.constants.ScmSupplierAdmissionConstants.WITHDRAWABLE_STATUSES;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.CATEGORY_DIMENSIONS;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.CATEGORY_STATUS_ACTIVE;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.FLAG_NO;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.FLAG_YES;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.optionalOneOf;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.requireFlag;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.requireOneOf;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.trimToNull;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.upperOrNull;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.scm.supplier.admission.constants.ScmSupplierAdmissionConstants;
import com.bory.scm.supplier.admission.domain.ScmSupplierAdmission;
import com.bory.scm.supplier.admission.domain.ScmSupplierAdmissionReview;
import com.bory.scm.supplier.admission.domain.ScmSupplierAdmissionRule;
import com.bory.scm.supplier.admission.domain.ScmSupplierAdmissionRuleScope;
import com.bory.scm.supplier.admission.domain.ScmSupplierAdmissionRuleStep;
import com.bory.scm.supplier.admission.dto.ScmSupplierAdmissionDtos;
import com.bory.scm.supplier.admission.mapper.ScmSupplierAdmissionMapper;
import com.bory.scm.supplier.admission.mapper.ScmSupplierAdmissionReviewMapper;
import com.bory.scm.supplier.admission.mapper.ScmSupplierAdmissionRuleMapper;
import com.bory.scm.supplier.admission.mapper.ScmSupplierAdmissionRuleScopeMapper;
import com.bory.scm.supplier.admission.mapper.ScmSupplierAdmissionRuleStepMapper;
import com.bory.scm.supplier.admission.service.IScmSupplierAdmissionService;
import com.bory.scm.supplier.admission.support.ScmSupplierAdmissionSnapshots;
import com.bory.scm.supplier.admission.support.ScmSupplierAdmissionSnapshots.FrozenRuleSnapshot;
import com.bory.scm.supplier.admission.support.ScmSupplierAdmissionSnapshots.ProposedCategorySnapshot;
import com.bory.scm.supplier.admission.support.ScmSupplierAdmissionSnapshots.ProposedSupplierDataSnapshot;
import com.bory.scm.supplier.admission.support.ScmSupplierAdmissionSnapshots.RuleScopeSnapshot;
import com.bory.scm.supplier.admission.support.ScmSupplierAdmissionSnapshots.RuleStepSnapshot;
import com.bory.scm.supplier.admission.vo.ScmSupplierAdmissionVOs.AdmissionVO;
import com.bory.scm.supplier.admission.vo.ScmSupplierAdmissionVOs.ReviewVO;
import com.bory.scm.supplier.master.domain.ScmSupplier;
import com.bory.scm.supplier.master.domain.ScmSupplierCategory;
import com.bory.scm.supplier.master.dto.ScmSupplierMasterDtos;
import com.bory.scm.supplier.master.mapper.ScmSupplierCategoryMapper;
import com.bory.scm.supplier.master.mapper.ScmSupplierMapper;
import com.bory.scm.supplier.master.service.IScmSupplierMasterService;
import com.bory.scm.supplier.master.support.ScmNumberService;
import com.bory.scm.supplier.master.support.SupplierRegistrationCipher;
import com.bory.scm.supplier.master.vo.ScmSupplierVOs.SupplierVO;

@Service
public class ScmSupplierAdmissionServiceImpl implements IScmSupplierAdmissionService
{
    private static final int SNAPSHOT_SCHEMA_VERSION = 1;
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final ScmSupplierAdmissionMapper admissionMapper;
    private final ScmSupplierAdmissionRuleMapper ruleMapper;
    private final ScmSupplierAdmissionRuleScopeMapper scopeMapper;
    private final ScmSupplierAdmissionRuleStepMapper stepMapper;
    private final ScmSupplierAdmissionReviewMapper reviewMapper;
    private final ScmSupplierMapper supplierMapper;
    private final ScmSupplierCategoryMapper categoryMapper;
    private final IScmSupplierMasterService masterService;
    private final ScmNumberService numberService;
    private final SupplierRegistrationCipher registrationCipher;

    public ScmSupplierAdmissionServiceImpl(ScmSupplierAdmissionMapper admissionMapper,
            ScmSupplierAdmissionRuleMapper ruleMapper,
            ScmSupplierAdmissionRuleScopeMapper scopeMapper,
            ScmSupplierAdmissionRuleStepMapper stepMapper,
            ScmSupplierAdmissionReviewMapper reviewMapper,
            ScmSupplierMapper supplierMapper,
            ScmSupplierCategoryMapper categoryMapper,
            IScmSupplierMasterService masterService,
            ScmNumberService numberService,
            SupplierRegistrationCipher registrationCipher)
    {
        this.admissionMapper = admissionMapper;
        this.ruleMapper = ruleMapper;
        this.scopeMapper = scopeMapper;
        this.stepMapper = stepMapper;
        this.reviewMapper = reviewMapper;
        this.supplierMapper = supplierMapper;
        this.categoryMapper = categoryMapper;
        this.masterService = masterService;
        this.numberService = numberService;
        this.registrationCipher = registrationCipher;
    }

    @Override
    public IPage<AdmissionVO> page(Page<ScmSupplierAdmission> page,
            ScmSupplierAdmissionDtos.AdmissionQuery query)
    {
        ScmSupplierAdmissionDtos.AdmissionQuery q = query == null
                ? new ScmSupplierAdmissionDtos.AdmissionQuery() : query;
        LambdaQueryWrapper<ScmSupplierAdmission> wrapper = new LambdaQueryWrapper<>();
        String keyword = trimToNull(q.getKeyword());
        if (keyword != null)
        {
            wrapper.and(w -> w.like(ScmSupplierAdmission::getAdmissionCode, keyword)
                    .or().like(ScmSupplierAdmission::getProposedSupplierName, keyword));
        }
        String status = optionalOneOf(upperOrNull(q.getAdmissionStatus()), ADMISSION_STATUSES, "准入状态");
        if (status != null)
        {
            wrapper.eq(ScmSupplierAdmission::getAdmissionStatus, status);
        }
        String applicantType = optionalOneOf(upperOrNull(q.getApplicantType()), APPLICANT_TYPES, "申请类型");
        if (applicantType != null)
        {
            wrapper.eq(ScmSupplierAdmission::getApplicantType, applicantType);
        }
        if (q.getSupplierId() != null)
        {
            wrapper.eq(ScmSupplierAdmission::getSupplierId, q.getSupplierId());
        }
        if (q.getCreatedSupplierId() != null)
        {
            wrapper.eq(ScmSupplierAdmission::getCreatedSupplierId, q.getCreatedSupplierId());
        }
        wrapper.orderByDesc(ScmSupplierAdmission::getCreatedAt);
        IPage<ScmSupplierAdmission> result = admissionMapper.selectPage(page, wrapper);
        Page<AdmissionVO> voPage = new Page<>(result.getCurrent(), result.getSize(), result.getTotal());
        voPage.setRecords(result.getRecords().stream().map(this::toVO).toList());
        return voPage;
    }

    @Override
    public AdmissionVO detail(Long admissionId)
    {
        if (admissionId == null)
        {
            throw new ServiceException("准入申请ID不能为空");
        }
        ScmSupplierAdmission admission = admissionMapper.selectById(admissionId);
        if (admission == null)
        {
            throw new ServiceException("准入申请不存在或已清理", HttpStatus.NOT_FOUND);
        }
        return toVO(admission);
    }

    @Override
    public List<ReviewVO> listReviews(Long admissionId)
    {
        if (admissionId == null)
        {
            throw new ServiceException("准入申请ID不能为空");
        }
        ScmSupplierAdmission admission = admissionMapper.selectById(admissionId);
        if (admission == null)
        {
            throw new ServiceException("准入申请不存在或已清理", HttpStatus.NOT_FOUND);
        }
        List<ScmSupplierAdmissionReview> reviews = reviewMapper.selectByAdmissionId(admissionId);
        if (reviews == null)
        {
            return List.of();
        }
        return reviews.stream().map(ReviewVO::from).toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AdmissionVO createInternal(ScmSupplierAdmissionDtos.AdmissionSaveRequest request, Long operatorId)
    {
        if (operatorId == null)
        {
            throw new ServiceException("操作人不能为空");
        }
        if (request == null)
        {
            throw new ServiceException("准入申请不能为空");
        }
        String name = requireProposedName(request.proposedSupplierName());
        Long supplierId = request.supplierId();
        if (supplierId != null)
        {
            if (supplierMapper.selectById(supplierId) == null)
            {
                throw new ServiceException("供应商不存在");
            }
            if (admissionMapper.countActiveBySupplierId(supplierId, ACTIVE_ADMISSION_STATUSES, null) > 0)
            {
                throw new ServiceException("该供应商已存在未完成的准入申请，请勿重复提交");
            }
        }
        ProposedSupplierDataSnapshot snapshot = buildProposedSnapshot(request, name);
        if (supplierId == null
                && admissionMapper.countActiveByProposedName(name, null) > 0)
        {
            throw new ServiceException("该供应商已存在未完成的准入申请，请勿重复提交");
        }
        return createAdmission(request, snapshot, APPLICANT_INTERNAL, String.valueOf(operatorId), null,
                supplierId, admission -> { });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AdmissionVO createPortal(ScmSupplierAdmissionDtos.AdmissionSaveRequest request,
            String externalApplicantId, Long authenticatedSupplierId)
    {
        String applicantId = trimToNull(externalApplicantId);
        if (applicantId == null)
        {
            throw new ServiceException("门户申请人标识不能为空");
        }
        if (authenticatedSupplierId == null)
        {
            throw new ServiceException("门户供应商身份不能为空");
        }
        if (request == null)
        {
            throw new ServiceException("准入申请不能为空");
        }
        String name = requireProposedName(request.proposedSupplierName());
        if (supplierMapper.selectById(authenticatedSupplierId) == null)
        {
            throw new ServiceException("供应商不存在");
        }
        if (request.supplierId() != null && !Objects.equals(request.supplierId(), authenticatedSupplierId))
        {
            throw new ServiceException("门户不能为其他供应商提交准入申请");
        }
        if (admissionMapper.countActiveBySupplierId(authenticatedSupplierId, ACTIVE_ADMISSION_STATUSES, null) > 0)
        {
            throw new ServiceException("该供应商已存在未完成的准入申请，请勿重复提交");
        }
        ProposedSupplierDataSnapshot snapshot = buildProposedSnapshot(request, name);
        return createAdmission(request, snapshot, APPLICANT_PORTAL, applicantId, authenticatedSupplierId,
                authenticatedSupplierId, admission -> { });
    }

    private AdmissionVO createAdmission(ScmSupplierAdmissionDtos.AdmissionSaveRequest request,
            ProposedSupplierDataSnapshot snapshot, String applicantType, String applicantId,
            Long applicantSupplierId, Long supplierId, java.util.function.Consumer<ScmSupplierAdmission> customizer)
    {
        LocalDateTime now = LocalDateTime.now();
        ScmSupplierAdmission admission = new ScmSupplierAdmission();
        admission.setId(IdWorker.getId());
        admission.setAdmissionCode(numberService.next("SCM_ADMISSION", admission.getId()));
        admission.setSupplierId(supplierId);
        admission.setApplicantType(applicantType);
        admission.setApplicantId(applicantId);
        admission.setApplicantSupplierId(applicantSupplierId);
        admission.setProposedSupplierName(snapshot.proposedSupplierName());
        admission.setProposedSupplierData(ScmSupplierAdmissionSnapshots.serializeProposed(snapshot));
        admission.setAdmissionStatus(STATUS_DRAFT);
        admission.setRemark(trimToNull(request.remark()));
        admission.setCreatedAt(now);
        admission.setUpdatedAt(now);
        customizer.accept(admission);
        try
        {
            admissionMapper.insert(admission);
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("准入申请编号冲突，请刷新后重试", HttpStatus.CONFLICT);
        }
        return toVO(admission);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AdmissionVO update(Long admissionId, ScmSupplierAdmissionDtos.AdmissionSaveRequest request,
            Long operatorId)
    {
        if (operatorId == null)
        {
            throw new ServiceException("操作人不能为空");
        }
        if (admissionId == null)
        {
            throw new ServiceException("准入申请ID不能为空");
        }
        if (request == null)
        {
            throw new ServiceException("准入申请不能为空");
        }
        ScmSupplierAdmission existing = admissionMapper.selectByIdForUpdate(admissionId);
        if (existing == null)
        {
            throw new ServiceException("准入申请不存在或已清理", HttpStatus.NOT_FOUND);
        }
        if (!EDITABLE_STATUSES.contains(existing.getAdmissionStatus()))
        {
            throw new ServiceException("当前状态不允许修改准入申请");
        }
        String name = requireProposedName(request.proposedSupplierName());
        Long supplierId = existing.getSupplierId();
        if (APPLICANT_PORTAL.equals(existing.getApplicantType()))
        {
            if (request.supplierId() != null && !Objects.equals(request.supplierId(), existing.getSupplierId()))
            {
                throw new ServiceException("门户不能为其他供应商提交准入申请");
            }
        }
        else if (request.supplierId() != null && !Objects.equals(request.supplierId(), existing.getSupplierId()))
        {
            if (supplierMapper.selectById(request.supplierId()) == null)
            {
                throw new ServiceException("供应商不存在");
            }
            if (admissionMapper.countActiveBySupplierId(request.supplierId(), ACTIVE_ADMISSION_STATUSES,
                    admissionId) > 0)
            {
                throw new ServiceException("该供应商已存在未完成的准入申请，请勿重复提交");
            }
            supplierId = request.supplierId();
        }
        ProposedSupplierDataSnapshot snapshot = buildProposedSnapshot(request, name);
        existing.setSupplierId(supplierId);
        existing.setProposedSupplierName(snapshot.proposedSupplierName());
        existing.setProposedSupplierData(ScmSupplierAdmissionSnapshots.serializeProposed(snapshot));
        existing.setRemark(trimToNull(request.remark()));
        existing.setUpdatedAt(LocalDateTime.now());
        admissionMapper.updateById(existing);
        return toVO(existing);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AdmissionVO submit(Long admissionId, Long operatorId)
    {
        if (operatorId == null)
        {
            throw new ServiceException("操作人不能为空");
        }
        if (admissionId == null)
        {
            throw new ServiceException("准入申请ID不能为空");
        }
        ScmSupplierAdmission admission = admissionMapper.selectByIdForUpdate(admissionId);
        if (admission == null)
        {
            throw new ServiceException("准入申请不存在或已清理", HttpStatus.NOT_FOUND);
        }
        if (!EDITABLE_STATUSES.contains(admission.getAdmissionStatus()))
        {
            throw new ServiceException("当前状态不允许提交准入申请");
        }
        requireTransition(admission.getAdmissionStatus(), STATUS_SUBMITTED, "当前状态不允许提交准入申请");
        if (admission.getSupplierId() != null
                && admissionMapper.countActiveBySupplierId(admission.getSupplierId(),
                        ACTIVE_ADMISSION_STATUSES, admissionId) > 0)
        {
            throw new ServiceException("该供应商已存在未完成的准入申请，请勿重复提交");
        }
        LocalDateTime now = LocalDateTime.now();
        if (StringUtils.isBlank(admission.getRuleSnapshot()))
        {
            ProposedSupplierDataSnapshot proposed = ScmSupplierAdmissionSnapshots
                    .parseProposed(admission.getProposedSupplierData());
            ScmSupplierAdmissionRule matched = matchUniqueRule(proposed, now);
            List<ScmSupplierAdmissionRuleScope> scopes = nullToEmpty(scopeMapper.selectByRuleId(matched.getId()));
            List<ScmSupplierAdmissionRuleStep> steps = nullToEmpty(stepMapper.selectByRuleId(matched.getId()));
            FrozenRuleSnapshot frozen = new FrozenRuleSnapshot(
                    SNAPSHOT_SCHEMA_VERSION,
                    matched.getId(),
                    matched.getRuleCode(),
                    matched.getRuleName(),
                    matched.getVersionNo(),
                    matched.getMaxReviewLevel(),
                    formatTime(matched.getEffectiveAt()),
                    formatTime(matched.getExpireAt()),
                    scopes.stream().map(s -> new RuleScopeSnapshot(s.getId(), s.getCategoryDimension(),
                            s.getCategoryId(), s.getBusinessScopeCode(), s.getMaterialCategoryId(),
                            s.getIsExclude())).toList(),
                    steps.stream().map(s -> new RuleStepSnapshot(s.getId(), s.getStepNo(), s.getDepartmentId(),
                            s.getPermissionCode(), s.getRequiredFlag())).toList(),
                    formatTime(now));
            admission.setRuleId(matched.getId());
            admission.setRuleVersionNo(matched.getVersionNo());
            admission.setRuleSnapshot(ScmSupplierAdmissionSnapshots.serializeFrozenRule(frozen));
        }
        admission.setAdmissionStatus(STATUS_SUBMITTED);
        admission.setSubmittedAt(now);
        admission.setUpdatedAt(now);
        admissionMapper.updateById(admission);
        return toVO(admission);
    }

    private ScmSupplierAdmissionRule matchUniqueRule(ProposedSupplierDataSnapshot proposed, LocalDateTime now)
    {
        List<ScmSupplierAdmissionRule> activeRules = nullToEmpty(ruleMapper.selectActiveRules());
        List<ScmSupplierAdmissionRule> matches = new ArrayList<>();
        for (ScmSupplierAdmissionRule rule : activeRules)
        {
            if (rule == null || !RULE_STATUS_ACTIVE.equals(rule.getRuleStatus()))
            {
                continue;
            }
            if (rule.getEffectiveAt() == null || now.isBefore(rule.getEffectiveAt()))
            {
                continue;
            }
            if (rule.getExpireAt() != null && !now.isBefore(rule.getExpireAt()))
            {
                continue;
            }
            List<ScmSupplierAdmissionRuleScope> scopes = nullToEmpty(scopeMapper.selectByRuleId(rule.getId()));
            if (ruleMatchesProposal(scopes, proposed))
            {
                matches.add(rule);
            }
        }
        if (matches.isEmpty())
        {
            throw new ServiceException("未匹配到有效供应商准入规则，无法提交");
        }
        if (matches.size() > 1)
        {
            throw new ServiceException("存在多个匹配的有效准入规则，请联系管理员配置唯一规则");
        }
        return matches.get(0);
    }

    private boolean ruleMatchesProposal(List<ScmSupplierAdmissionRuleScope> scopes,
            ProposedSupplierDataSnapshot proposed)
    {
        boolean included = false;
        List<ProposedCategorySnapshot> categories = proposed.categories() == null
                ? List.of() : proposed.categories();
        List<String> scopeCodes = proposed.businessScopeCodes() == null
                ? List.of() : proposed.businessScopeCodes();
        List<Long> materialIds = proposed.materialCategoryIds() == null
                ? List.of() : proposed.materialCategoryIds();
        for (ScmSupplierAdmissionRuleScope scope : scopes)
        {
            if (scope == null)
            {
                continue;
            }
            if (scope.getCategoryId() == null)
            {
                continue;
            }
            String dimension = upperOrNull(scope.getCategoryDimension());
            boolean categoryMatched = false;
            for (ProposedCategorySnapshot category : categories)
            {
                if (category != null && Objects.equals(category.categoryId(), scope.getCategoryId())
                        && Objects.equals(upperOrNull(category.categoryDimension()), dimension))
                {
                    categoryMatched = true;
                    break;
                }
            }
            if (!categoryMatched)
            {
                continue;
            }
            String scopeCode = upperOrNull(scope.getBusinessScopeCode());
            if (scopeCode != null && !scopeCodes.contains(scopeCode))
            {
                continue;
            }
            if (scope.getMaterialCategoryId() != null && !materialIds.contains(scope.getMaterialCategoryId()))
            {
                continue;
            }
            if (scope.getIsExclude() != null && scope.getIsExclude() == 1)
            {
                return false;
            }
            included = true;
        }
        return included;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AdmissionVO withdraw(Long admissionId, ScmSupplierAdmissionDtos.AdmissionActionRequest request,
            Long operatorId)
    {
        return action(admissionId, request, operatorId, WITHDRAWABLE_STATUSES, "当前状态不允许撤回准入申请",
                STATUS_WITHDRAWN, REVIEW_RESULT_WITHDRAWN);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AdmissionVO cancel(Long admissionId, ScmSupplierAdmissionDtos.AdmissionActionRequest request,
            Long operatorId)
    {
        return action(admissionId, request, operatorId, CANCELLABLE_STATUSES, "当前状态不允许取消准入申请",
                STATUS_CANCELLED, REVIEW_RESULT_CANCELLED);
    }

    private AdmissionVO action(Long admissionId, ScmSupplierAdmissionDtos.AdmissionActionRequest request,
            Long operatorId, Set<String> allowedStatuses, String invalidStatusMessage,
            String targetStatus, String reviewResult)
    {
        if (operatorId == null)
        {
            throw new ServiceException("操作人不能为空");
        }
        if (admissionId == null)
        {
            throw new ServiceException("准入申请ID不能为空");
        }
        ScmSupplierAdmission admission = admissionMapper.selectByIdForUpdate(admissionId);
        if (admission == null)
        {
            throw new ServiceException("准入申请不存在或已清理", HttpStatus.NOT_FOUND);
        }
        if (!allowedStatuses.contains(admission.getAdmissionStatus()))
        {
            throw new ServiceException(invalidStatusMessage);
        }
        requireTransition(admission.getAdmissionStatus(), targetStatus, invalidStatusMessage);
        LocalDateTime now = LocalDateTime.now();
        Integer maxRound = reviewMapper.selectMaxRound(admissionId);
        int round = maxRound == null ? 0 : maxRound;
        ScmSupplierAdmissionReview review = new ScmSupplierAdmissionReview();
        review.setId(IdWorker.getId());
        review.setAdmissionId(admissionId);
        review.setStepNo(0);
        review.setReviewRound(round);
        review.setReviewerId(operatorId);
        review.setReviewResult(reviewResult);
        review.setReviewComment(request == null ? null : trimToNull(request.reason()));
        review.setReviewedAt(now);
        review.setCreatedAt(now);
        try
        {
            reviewMapper.insert(review);
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("该准入申请状态已变化，请刷新后重试", HttpStatus.CONFLICT);
        }
        admission.setAdmissionStatus(targetStatus);
        admission.setUpdatedAt(now);
        admissionMapper.updateById(admission);
        return toVO(admission);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AdmissionVO review(Long admissionId, ScmSupplierAdmissionDtos.ReviewRequest request,
            Long reviewerId, Set<String> reviewerPermissions)
    {
        if (reviewerId == null)
        {
            throw new ServiceException("审核人不能为空");
        }
        if (admissionId == null)
        {
            throw new ServiceException("准入申请ID不能为空");
        }
        if (request == null)
        {
            throw new ServiceException("审核请求不能为空");
        }
        ScmSupplierAdmission admission = admissionMapper.selectByIdForUpdate(admissionId);
        if (admission == null)
        {
            throw new ServiceException("准入申请不存在或已清理", HttpStatus.NOT_FOUND);
        }
        if (!REVIEWABLE_STATUSES.contains(admission.getAdmissionStatus()))
        {
            throw new ServiceException("当前准入申请状态不允许审核：" + admission.getAdmissionStatus());
        }
        String result = upperOrNull(request.reviewResult());
        if (result == null || !REVIEW_RESULTS.contains(result))
        {
            throw new ServiceException("审核结果取值不合法：" + result);
        }
        FrozenRuleSnapshot frozen = ScmSupplierAdmissionSnapshots.parseFrozenRule(admission.getRuleSnapshot());
        List<RuleStepSnapshot> steps = frozen.steps() == null ? List.of() : frozen.steps().stream()
                .filter(Objects::nonNull)
                .sorted(Comparator.comparing(RuleStepSnapshot::stepNo,
                        Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
        Integer maxRound = reviewMapper.selectMaxRound(admissionId);
        int currentRound;
        if (STATUS_SUBMITTED.equals(admission.getAdmissionStatus()))
        {
            currentRound = maxRound == null ? 1 : maxRound + 1;
        }
        else
        {
            currentRound = maxRound == null ? 1 : maxRound;
        }
        if (request.reviewRound() != null && request.reviewRound() != currentRound)
        {
            throw new ServiceException("审核轮次已变化，请刷新后重试", HttpStatus.CONFLICT);
        }
        List<ScmSupplierAdmissionReview> currentReviews = nullToEmpty(
                reviewMapper.selectByRound(admissionId, currentRound));
        Set<Integer> approvedSteps = currentReviews.stream()
                .filter(r -> r != null && REVIEW_RESULT_APPROVED.equals(r.getReviewResult()))
                .map(ScmSupplierAdmissionReview::getStepNo)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        List<RuleStepSnapshot> pendingSteps = steps.stream()
                .filter(s -> s.stepNo() != null && !approvedSteps.contains(s.stepNo()))
                .toList();
        if (pendingSteps.isEmpty())
        {
            throw new ServiceException("当前审核环节已全部完成，请刷新后重试", HttpStatus.CONFLICT);
        }
        RuleStepSnapshot pending = pendingSteps.get(0);
        if (request.stepNo() == null || !Objects.equals(request.stepNo(), pending.stepNo()))
        {
            throw new ServiceException("当前审核环节为第" + pending.stepNo() + "级，请刷新后重试",
                    HttpStatus.CONFLICT);
        }
        String requiredPermission = trimToNull(pending.permissionCode());
        if (requiredPermission == null || reviewerPermissions == null
                || !reviewerPermissions.contains(requiredPermission))
        {
            throw new ServiceException("当前用户无权审核该环节", HttpStatus.FORBIDDEN);
        }
        boolean finalStep = pendingSteps.size() == 1;
        String targetStatus = REVIEW_RESULT_RETURNED.equals(result) ? STATUS_RETURNED
                : REVIEW_RESULT_REJECTED.equals(result) ? STATUS_REJECTED
                : finalStep ? STATUS_APPROVED : STATUS_UNDER_REVIEW;
        requireTransition(admission.getAdmissionStatus(), targetStatus,
                "当前准入申请状态不允许审核：" + admission.getAdmissionStatus() + " -> " + targetStatus);
        LocalDateTime now = LocalDateTime.now();
        ScmSupplierAdmissionReview review = new ScmSupplierAdmissionReview();
        review.setId(IdWorker.getId());
        review.setAdmissionId(admissionId);
        review.setStepNo(pending.stepNo());
        review.setReviewRound(currentRound);
        review.setReviewerId(reviewerId);
        review.setReviewResult(result);
        review.setReviewComment(trimToNull(request.reviewComment()));
        review.setReviewedAt(now);
        review.setCreatedAt(now);
        try
        {
            reviewMapper.insert(review);
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("该审核环节已处理，请刷新后重试", HttpStatus.CONFLICT);
        }

        if (REVIEW_RESULT_RETURNED.equals(result))
        {
            admission.setAdmissionStatus(STATUS_RETURNED);
            admission.setUpdatedAt(now);
            admissionMapper.updateById(admission);
            return toVO(admission);
        }
        if (REVIEW_RESULT_REJECTED.equals(result))
        {
            admission.setAdmissionStatus(STATUS_REJECTED);
            admission.setAdmissionResultAt(now);
            admission.setUpdatedAt(now);
            admissionMapper.updateById(admission);
            return toVO(admission);
        }
        if (!finalStep)
        {
            admission.setAdmissionStatus(STATUS_UNDER_REVIEW);
            admission.setUpdatedAt(now);
            admissionMapper.updateById(admission);
            return toVO(admission);
        }
        approveFinal(admission, reviewerId, now);
        admissionMapper.updateById(admission);
        return toVO(admission);
    }

    private static void requireTransition(String fromStatus, String toStatus, String message)
    {
        if (!canTransition(fromStatus, toStatus))
        {
            throw new ServiceException(message);
        }
    }

    private void approveFinal(ScmSupplierAdmission admission, Long reviewerId, LocalDateTime now)
    {
        requireTransition(admission.getAdmissionStatus(), STATUS_APPROVED,
                "当前准入申请状态不允许审核通过：" + admission.getAdmissionStatus());
        if (admission.getSupplierId() != null)
        {
            ScmSupplier supplier = supplierMapper.selectById(admission.getSupplierId());
            if (supplier == null)
            {
                throw new ServiceException("供应商不存在");
            }
        }
        else
        {
            ProposedSupplierDataSnapshot snapshot = ScmSupplierAdmissionSnapshots
                    .parseProposed(admission.getProposedSupplierData());
            String registrationNo = StringUtils.isBlank(snapshot.registrationNoEncrypted()) ? null
                    : registrationCipher.decrypt(snapshot.registrationNoEncrypted());
            List<ScmSupplierMasterDtos.CategorySelection> categories = snapshot.categories() == null
                    ? List.of()
                    : snapshot.categories().stream()
                            .filter(Objects::nonNull)
                            .map(c -> new ScmSupplierMasterDtos.CategorySelection(c.categoryId(), c.isPrimary()))
                            .toList();
            ScmSupplierMasterDtos.SaveRequest masterRequest = new ScmSupplierMasterDtos.SaveRequest(
                    snapshot.proposedSupplierName(),
                    snapshot.supplierNameEn(),
                    snapshot.supplierShortName(),
                    snapshot.registrationCountryCode(),
                    snapshot.registrationType(),
                    registrationNo,
                    snapshot.legalRepresentative(),
                    snapshot.registeredAddress(),
                    snapshot.businessAddress(),
                    parseDate(snapshot.establishmentDate()),
                    parseDecimal(snapshot.registeredCapital()),
                    snapshot.registeredCapitalCurrency(),
                    snapshot.businessScope(),
                    admission.getRemark(),
                    categories,
                    null,
                    "准入申请通过：" + admission.getAdmissionCode());
            SupplierVO created = masterService.createApproved(masterRequest, reviewerId);
            admission.setSupplierId(created.id());
            admission.setCreatedSupplierId(created.id());
            admission.setCreatedProfileVersionId(created.currentProfileVersionId());
        }
        admission.setAdmissionStatus(STATUS_APPROVED);
        admission.setAdmissionResultAt(now);
        admission.setUpdatedAt(now);
    }

    private String requireProposedName(String raw)
    {
        String name = trimToNull(raw);
        if (name == null)
        {
            throw new ServiceException("申请企业名称不能为空");
        }
        return name;
    }

    private ProposedSupplierDataSnapshot buildProposedSnapshot(ScmSupplierAdmissionDtos.AdmissionSaveRequest request,
            String proposedSupplierName)
    {
        String country = upperOrNull(request.registrationCountryCode());
        if (country != null && country.length() != 2)
        {
            throw new ServiceException("注册国家/地区代码必须为2位");
        }
        String registrationType = upperOrNull(request.registrationType());
        String registrationNo = trimToNull(request.registrationNo());
        String encrypted = null;
        String hash = null;
        if (registrationNo == null)
        {
            if (country != null || registrationType != null)
            {
                throw new ServiceException("填写注册国家/地区或证件类型时必须同时填写注册编号");
            }
        }
        else
        {
            if (country == null || registrationType == null)
            {
                throw new ServiceException("填写注册编号时必须同时填写注册国家/地区和注册证件类型");
            }
            encrypted = registrationCipher.encrypt(registrationNo);
            hash = registrationCipher.hash(registrationNo);
        }
        if (request.registeredCapital() != null && request.registeredCapital().signum() < 0)
        {
            throw new ServiceException("注册资本不能为负数");
        }
        String currency = upperOrNull(request.registeredCapitalCurrency());
        if (currency != null && currency.length() != 3)
        {
            throw new ServiceException("注册资本币种必须为3位字母代码");
        }
        List<ProposedCategorySnapshot> categories = buildCategories(request.categories());
        List<String> scopeCodes = normalizeScopeCodes(request.businessScopeCodes());
        List<Long> materialIds = normalizeMaterialIds(request.materialCategoryIds());
        return new ProposedSupplierDataSnapshot(
                SNAPSHOT_SCHEMA_VERSION,
                proposedSupplierName,
                trimToNull(request.supplierNameEn()),
                trimToNull(request.supplierShortName()),
                country,
                registrationType,
                encrypted,
                hash,
                trimToNull(request.legalRepresentative()),
                trimToNull(request.registeredAddress()),
                trimToNull(request.businessAddress()),
                request.establishmentDate() == null ? null : request.establishmentDate().toString(),
                request.registeredCapital() == null ? null : request.registeredCapital().toPlainString(),
                currency,
                trimToNull(request.businessScope()),
                categories,
                scopeCodes,
                materialIds);
    }

    private List<ProposedCategorySnapshot> buildCategories(
            List<ScmSupplierAdmissionDtos.CategorySelection> selections)
    {
        if (selections == null || selections.isEmpty())
        {
            return List.of();
        }
        Set<Long> seen = new HashSet<>();
        List<Long> ids = new ArrayList<>();
        Map<Long, Integer> primaryFlags = new HashMap<>();
        for (ScmSupplierAdmissionDtos.CategorySelection selection : selections)
        {
            if (selection == null || selection.categoryId() == null)
            {
                throw new ServiceException("分类ID不能为空");
            }
            if (!seen.add(selection.categoryId()))
            {
                throw new ServiceException("同一分类不能重复选择");
            }
            int flag = requireFlag(selection.isPrimary(), "主要分类标记", FLAG_NO);
            primaryFlags.put(selection.categoryId(), flag);
            ids.add(selection.categoryId());
        }
        Map<Long, ScmSupplierCategory> categoryMap = loadCategories(ids);
        List<CategoryDraft> drafts = new ArrayList<>();
        Map<String, List<CategoryDraft>> byDimension = new LinkedHashMap<>();
        for (Long categoryId : ids)
        {
            ScmSupplierCategory category = categoryMap.get(categoryId);
            if (category == null)
            {
                throw new ServiceException("供应商分类不存在：" + categoryId);
            }
            if (!CATEGORY_STATUS_ACTIVE.equals(category.getStatus()))
            {
                throw new ServiceException("供应商分类已停用：" + category.getCategoryName());
            }
            String dimension = requireOneOf(upperOrNull(category.getCategoryDimension()),
                    CATEGORY_DIMENSIONS, "分类维度");
            CategoryDraft draft = new CategoryDraft(category, dimension, primaryFlags.get(categoryId));
            drafts.add(draft);
            byDimension.computeIfAbsent(dimension, k -> new ArrayList<>()).add(draft);
        }
        for (Map.Entry<String, List<CategoryDraft>> entry : byDimension.entrySet())
        {
            List<CategoryDraft> group = entry.getValue();
            long primaryCount = group.stream().filter(d -> d.isPrimary == FLAG_YES).count();
            if (primaryCount > 1)
            {
                throw new ServiceException("同一分类维度只能指定一个主要分类：" + entry.getKey());
            }
            if (primaryCount == 0)
            {
                group.get(0).isPrimary = FLAG_YES;
            }
        }
        return drafts.stream().map(d -> new ProposedCategorySnapshot(
                d.category.getId(), d.dimension, d.category.getCategoryCode(),
                d.category.getCategoryName(), d.isPrimary)).toList();
    }

    private Map<Long, ScmSupplierCategory> loadCategories(Collection<Long> ids)
    {
        if (ids == null || ids.isEmpty())
        {
            return Map.of();
        }
        List<ScmSupplierCategory> rows = categoryMapper.selectBatchIds(ids);
        if (rows == null || rows.isEmpty())
        {
            return Map.of();
        }
        return rows.stream().collect(Collectors.toMap(ScmSupplierCategory::getId, c -> c, (a, b) -> a));
    }

    private List<String> normalizeScopeCodes(List<String> codes)
    {
        if (codes == null || codes.isEmpty())
        {
            return List.of();
        }
        Set<String> result = new LinkedHashSet<>();
        for (String code : codes)
        {
            String normalized = upperOrNull(code);
            if (normalized != null)
            {
                result.add(normalized);
            }
        }
        return List.copyOf(result);
    }

    private List<Long> normalizeMaterialIds(List<Long> ids)
    {
        if (ids == null || ids.isEmpty())
        {
            return List.of();
        }
        Set<Long> result = new LinkedHashSet<>();
        for (Long id : ids)
        {
            if (id != null)
            {
                result.add(id);
            }
        }
        return List.copyOf(result);
    }

    private AdmissionVO toVO(ScmSupplierAdmission admission)
    {
        if (admission == null)
        {
            return null;
        }
        String data = admission.getProposedSupplierData();
        String sanitized = StringUtils.isBlank(data) ? null
                : ScmSupplierAdmissionSnapshots.sanitizeProposed(data);
        boolean hasRegistrationNo = !StringUtils.isBlank(data)
                && ScmSupplierAdmissionSnapshots.hasRegistrationNo(data);
        return AdmissionVO.from(admission, sanitized, hasRegistrationNo);
    }

    private static LocalDate parseDate(String value)
    {
        return StringUtils.isBlank(value) ? null : LocalDate.parse(value);
    }

    private static BigDecimal parseDecimal(String value)
    {
        return StringUtils.isBlank(value) ? null : new BigDecimal(value);
    }

    private static String formatTime(LocalDateTime time)
    {
        return time == null ? null : time.format(TIME_FORMAT);
    }

    private static <T> List<T> nullToEmpty(List<T> list)
    {
        return list == null ? List.of() : list;
    }

    private static final class CategoryDraft
    {
        private final ScmSupplierCategory category;
        private final String dimension;
        private int isPrimary;

        private CategoryDraft(ScmSupplierCategory category, String dimension, int isPrimary)
        {
            this.category = category;
            this.dimension = dimension;
            this.isPrimary = isPrimary;
        }
    }
}
