package com.bory.scm.supplier.qualification.service.impl;

import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.optionalOneOf;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.requireOneOf;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.trimToNull;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.upperOrNull;
import static com.bory.scm.supplier.qualification.constants.ScmSupplierQualificationConstants.EDITABLE_REVIEW_STATUSES;
import static com.bory.scm.supplier.qualification.constants.ScmSupplierQualificationConstants.NON_VERSIONABLE_STATUSES;
import static com.bory.scm.supplier.qualification.constants.ScmSupplierQualificationConstants.NUMBER_RULE_CODE;
import static com.bory.scm.supplier.qualification.constants.ScmSupplierQualificationConstants.OWNER_TYPES;
import static com.bory.scm.supplier.qualification.constants.ScmSupplierQualificationConstants.OWNER_TYPE_SOURCE;
import static com.bory.scm.supplier.qualification.constants.ScmSupplierQualificationConstants.OWNER_TYPE_SOURCE_SITE;
import static com.bory.scm.supplier.qualification.constants.ScmSupplierQualificationConstants.OWNER_TYPE_SUPPLIER;
import static com.bory.scm.supplier.qualification.constants.ScmSupplierQualificationConstants.QUALIFICATION_STATUSES;
import static com.bory.scm.supplier.qualification.constants.ScmSupplierQualificationConstants.QUALIFICATION_STATUS_ACTIVE;
import static com.bory.scm.supplier.qualification.constants.ScmSupplierQualificationConstants.QUALIFICATION_STATUS_PENDING;
import static com.bory.scm.supplier.qualification.constants.ScmSupplierQualificationConstants.REVIEWABLE_REVIEW_STATUSES;
import static com.bory.scm.supplier.qualification.constants.ScmSupplierQualificationConstants.REVIEW_RESULTS;
import static com.bory.scm.supplier.qualification.constants.ScmSupplierQualificationConstants.REVIEW_RESULT_APPROVED;
import static com.bory.scm.supplier.qualification.constants.ScmSupplierQualificationConstants.REVIEW_RESULT_REJECTED;
import static com.bory.scm.supplier.qualification.constants.ScmSupplierQualificationConstants.REVIEW_STATUS_APPROVED;
import static com.bory.scm.supplier.qualification.constants.ScmSupplierQualificationConstants.REVIEW_STATUS_DRAFT;
import static com.bory.scm.supplier.qualification.constants.ScmSupplierQualificationConstants.REVIEW_STATUS_SUBMITTED;
import static com.bory.scm.supplier.qualification.constants.ScmSupplierQualificationConstants.SCOPE_STATUS_ACTIVE;
import static com.bory.scm.supplier.qualification.constants.ScmSupplierQualificationConstants.SCOPE_TYPES;
import static com.bory.scm.supplier.qualification.constants.ScmSupplierQualificationConstants.SCOPE_TYPE_ALL;
import static com.bory.scm.supplier.qualification.constants.ScmSupplierQualificationConstants.SCOPE_TYPE_MATERIAL;
import static com.bory.scm.supplier.qualification.constants.ScmSupplierQualificationConstants.SCOPE_TYPE_MATERIAL_CATEGORY;
import static com.bory.scm.supplier.qualification.constants.ScmSupplierQualificationConstants.SCOPE_TYPE_SOURCE_SITE;
import static com.bory.scm.supplier.qualification.constants.ScmSupplierQualificationConstants.SCOPE_TYPE_SUPPLY_SCOPE;
import static com.bory.scm.supplier.qualification.constants.ScmSupplierQualificationConstants.SNAPSHOT_SCHEMA_VERSION;
import static com.bory.scm.supplier.qualification.constants.ScmSupplierQualificationConstants.TYPE_STATUS_ACTIVE;
import static com.bory.scm.supplier.qualification.constants.ScmSupplierQualificationConstants.VERSION_STATUS_ACTIVE;
import static com.bory.scm.supplier.qualification.constants.ScmSupplierQualificationConstants.VERSION_STATUS_PENDING;
import static com.bory.scm.supplier.qualification.constants.ScmSupplierQualificationConstants.VERSION_STATUS_SUPERSEDED;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import com.bory.scm.supplier.master.domain.ScmSupplier;
import com.bory.scm.supplier.source.domain.ScmSupplierSource;
import com.bory.scm.supplier.source.domain.ScmSupplierSourceSite;
import com.bory.scm.supplier.master.mapper.ScmSupplierMapper;
import com.bory.scm.supplier.source.mapper.ScmSupplierSourceMapper;
import com.bory.scm.supplier.source.mapper.ScmSupplierSourceSiteMapper;
import com.bory.scm.supplier.master.support.ScmNumberService;
import com.bory.scm.supplier.master.support.ScmSnapshotSupport.Snapshot;
import com.bory.scm.supplier.qualification.domain.ScmSupplierQualification;
import com.bory.scm.supplier.qualification.domain.ScmSupplierQualificationReview;
import com.bory.scm.supplier.qualification.domain.ScmSupplierQualificationScope;
import com.bory.scm.supplier.qualification.domain.ScmSupplierQualificationType;
import com.bory.scm.supplier.qualification.domain.ScmSupplierQualificationVersion;
import com.bory.scm.supplier.qualification.dto.ScmSupplierQualificationDtos;
import com.bory.scm.supplier.qualification.mapper.ScmSupplierQualificationMapper;
import com.bory.scm.supplier.qualification.mapper.ScmSupplierQualificationReviewMapper;
import com.bory.scm.supplier.qualification.mapper.ScmSupplierQualificationScopeMapper;
import com.bory.scm.supplier.qualification.mapper.ScmSupplierQualificationTypeMapper;
import com.bory.scm.supplier.qualification.mapper.ScmSupplierQualificationVersionMapper;
import com.bory.scm.supplier.qualification.service.IScmSupplierQualificationService;
import com.bory.scm.supplier.qualification.support.ScmSupplierQualificationSnapshots;
import com.bory.scm.supplier.qualification.support.ScmSupplierQualificationSnapshots.QualificationSnapshot;
import com.bory.scm.supplier.qualification.support.ScmSupplierQualificationSnapshots.ScopeSnapshot;
import com.bory.scm.supplier.qualification.vo.ScmSupplierQualificationVOs.QualificationDetailVO;
import com.bory.scm.supplier.qualification.vo.ScmSupplierQualificationVOs.QualificationVO;
import com.bory.scm.supplier.qualification.vo.ScmSupplierQualificationVOs.ReviewVO;
import com.bory.scm.supplier.qualification.vo.ScmSupplierQualificationVOs.ScopeVO;
import com.bory.scm.supplier.qualification.vo.ScmSupplierQualificationVOs.VersionScopeVO;
import com.bory.scm.supplier.qualification.vo.ScmSupplierQualificationVOs.VersionVO;

@Service
public class ScmSupplierQualificationServiceImpl implements IScmSupplierQualificationService
{
    private final ScmSupplierQualificationMapper qualificationMapper;
    private final ScmSupplierQualificationTypeMapper typeMapper;
    private final ScmSupplierQualificationVersionMapper versionMapper;
    private final ScmSupplierQualificationScopeMapper scopeMapper;
    private final ScmSupplierQualificationReviewMapper reviewMapper;
    private final ScmSupplierMapper supplierMapper;
    private final ScmSupplierSourceMapper sourceMapper;
    private final ScmSupplierSourceSiteMapper sourceSiteMapper;
    private final ScmNumberService numberService;

    public ScmSupplierQualificationServiceImpl(ScmSupplierQualificationMapper qualificationMapper,
            ScmSupplierQualificationTypeMapper typeMapper,
            ScmSupplierQualificationVersionMapper versionMapper,
            ScmSupplierQualificationScopeMapper scopeMapper,
            ScmSupplierQualificationReviewMapper reviewMapper,
            ScmSupplierMapper supplierMapper,
            ScmSupplierSourceMapper sourceMapper,
            ScmSupplierSourceSiteMapper sourceSiteMapper,
            ScmNumberService numberService)
    {
        this.qualificationMapper = qualificationMapper;
        this.typeMapper = typeMapper;
        this.versionMapper = versionMapper;
        this.scopeMapper = scopeMapper;
        this.reviewMapper = reviewMapper;
        this.supplierMapper = supplierMapper;
        this.sourceMapper = sourceMapper;
        this.sourceSiteMapper = sourceSiteMapper;
        this.numberService = numberService;
    }

    @Override
    public IPage<QualificationVO> page(Page<ScmSupplierQualification> page,
            ScmSupplierQualificationDtos.QualificationQuery query)
    {
        ScmSupplierQualificationDtos.QualificationQuery q = query == null
                ? new ScmSupplierQualificationDtos.QualificationQuery() : query;
        LambdaQueryWrapper<ScmSupplierQualification> wrapper = new LambdaQueryWrapper<>();
        String keyword = trimToNull(q.getKeyword());
        if (keyword != null)
        {
            wrapper.and(w -> w.like(ScmSupplierQualification::getQualificationCode, keyword)
                    .or().like(ScmSupplierQualification::getQualificationName, keyword)
                    .or().like(ScmSupplierQualification::getCertificateNo, keyword));
        }
        String ownerType = optionalOneOf(upperOrNull(q.getOwnerType()), OWNER_TYPES, "资质归属主体类型");
        if (ownerType != null)
        {
            wrapper.eq(ScmSupplierQualification::getOwnerType, ownerType);
        }
        if (q.getOwnerId() != null)
        {
            wrapper.eq(ScmSupplierQualification::getOwnerId, q.getOwnerId());
        }
        if (q.getQualificationTypeId() != null)
        {
            wrapper.eq(ScmSupplierQualification::getQualificationTypeId, q.getQualificationTypeId());
        }
        String status = optionalOneOf(upperOrNull(q.getQualificationStatus()), QUALIFICATION_STATUSES,
                "资质状态");
        if (status != null)
        {
            wrapper.eq(ScmSupplierQualification::getQualificationStatus, status);
        }
        wrapper.orderByDesc(ScmSupplierQualification::getCreatedAt)
                .orderByDesc(ScmSupplierQualification::getId);
        IPage<ScmSupplierQualification> result = qualificationMapper.selectPage(page, wrapper);
        Page<QualificationVO> voPage = new Page<>(result.getCurrent(), result.getSize(), result.getTotal());
        voPage.setRecords(result.getRecords().stream().map(QualificationVO::from).toList());
        return voPage;
    }

    @Override
    public QualificationDetailVO detail(Long qualificationId)
    {
        ScmSupplierQualification qualification = requireQualification(qualificationId);
        ScmSupplierQualificationVersion currentVersion = qualification.getCurrentVersionId() == null
                ? null : versionMapper.selectById(qualification.getCurrentVersionId());
        List<ScopeVO> scopes = nullToEmpty(scopeMapper.selectByQualificationId(qualificationId)).stream()
                .map(ScopeVO::from).toList();
        VersionVO currentVo = currentVersion == null ? null : versionVO(currentVersion);
        return new QualificationDetailVO(QualificationVO.from(qualification), currentVo, scopes);
    }

    @Override
    public List<VersionVO> listVersions(Long qualificationId)
    {
        requireQualification(qualificationId);
        return nullToEmpty(versionMapper.selectByQualificationId(qualificationId)).stream()
                .map(this::versionVO).toList();
    }

    @Override
    public VersionVO versionDetail(Long versionId)
    {
        return versionVO(requireVersion(versionId));
    }

    @Override
    public List<ReviewVO> listReviews(Long versionId)
    {
        requireVersion(versionId);
        return nullToEmpty(reviewMapper.selectByVersionId(versionId)).stream()
                .map(ReviewVO::from).toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public QualificationDetailVO create(ScmSupplierQualificationDtos.QualificationCreateRequest request,
            Long operatorId)
    {
        requireOperator(operatorId);
        if (request == null)
        {
            throw new ServiceException("资质档案不能为空");
        }
        String ownerType = requireOneOf(upperOrNull(request.ownerType()), OWNER_TYPES, "资质归属主体类型");
        if (request.ownerId() == null)
        {
            throw new ServiceException("资质归属主体ID不能为空");
        }
        if (request.qualificationTypeId() == null)
        {
            throw new ServiceException("资质类型ID不能为空");
        }
        String qualificationName = trimToNull(request.qualificationName());
        if (qualificationName == null)
        {
            throw new ServiceException("资质名称不能为空");
        }
        ScmSupplierQualificationType type = requireType(request.qualificationTypeId());
        validateOwner(ownerType, request.ownerId());
        if (!TYPE_STATUS_ACTIVE.equals(type.getStatus()))
        {
            throw new ServiceException("资质类型已停用");
        }
        if (!Objects.equals(ownerType, type.getOwnerType()))
        {
            throw new ServiceException("资质类型归属主体类型不匹配");
        }
        NormalizedVersion normalized = normalizeVersion(request.version());

        LocalDateTime now = LocalDateTime.now();
        Long qualificationId = IdWorker.getId();
        String qualificationCode = numberService.next(NUMBER_RULE_CODE, qualificationId);
        QualificationSnapshot snapshot = snapshot(qualificationCode, ownerType, request.ownerId(),
                request.qualificationTypeId(), qualificationName, normalized);
        Snapshot built = ScmSupplierQualificationSnapshots.build(snapshot);

        ScmSupplierQualification qualification = new ScmSupplierQualification();
        qualification.setId(qualificationId);
        qualification.setQualificationCode(qualificationCode);
        qualification.setOwnerType(ownerType);
        qualification.setOwnerId(request.ownerId());
        qualification.setQualificationTypeId(request.qualificationTypeId());
        qualification.setQualificationName(qualificationName);
        qualification.setCertificateNo(normalized.certificateNo);
        qualification.setIssuingAuthority(normalized.issuingAuthority);
        qualification.setIssueDate(normalized.issueDate);
        qualification.setFirstSubmitAt(null);
        qualification.setCurrentVersionId(null);
        qualification.setQualificationStatus(QUALIFICATION_STATUS_PENDING);
        qualification.setCreatedAt(now);
        qualification.setUpdatedAt(now);
        try
        {
            qualificationMapper.insert(qualification);
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("资质编码冲突，请刷新后重试", HttpStatus.CONFLICT);
        }

        ScmSupplierQualificationVersion version = new ScmSupplierQualificationVersion();
        version.setId(IdWorker.getId());
        version.setQualificationId(qualificationId);
        version.setVersionNo(1);
        applyVersionFields(version, normalized, built);
        version.setReviewStatus(REVIEW_STATUS_DRAFT);
        version.setVersionStatus(VERSION_STATUS_PENDING);
        version.setSubmittedAt(null);
        version.setEffectiveAt(null);
        version.setCreatedBy(operatorId);
        version.setCreatedAt(now);
        try
        {
            versionMapper.insert(version);
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("资质版本冲突，请刷新后重试", HttpStatus.CONFLICT);
        }
        List<VersionScopeVO> versionScopes = normalized.scopes.stream()
                .map(s -> new VersionScopeVO(s.scopeType, s.materialCategoryId, s.materialId,
                        s.businessScopeCode, s.sourceSiteId))
                .toList();
        return new QualificationDetailVO(QualificationVO.from(qualification),
                VersionVO.from(version, versionScopes), List.of());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public VersionVO createVersion(Long qualificationId,
            ScmSupplierQualificationDtos.VersionSaveRequest request, Long operatorId)
    {
        requireOperator(operatorId);
        if (qualificationId == null)
        {
            throw new ServiceException("资质档案ID不能为空");
        }
        if (request == null)
        {
            throw new ServiceException("资质版本资料不能为空");
        }
        ScmSupplierQualification qualification = qualificationMapper.selectByIdForUpdate(qualificationId);
        if (qualification == null)
        {
            throw new ServiceException("资质档案不存在", HttpStatus.NOT_FOUND);
        }
        if (NON_VERSIONABLE_STATUSES.contains(qualification.getQualificationStatus()))
        {
            throw new ServiceException("当前资质状态不允许新增版本");
        }
        ScmSupplierQualificationType type = requireType(qualification.getQualificationTypeId());
        if (!TYPE_STATUS_ACTIVE.equals(type.getStatus()))
        {
            throw new ServiceException("资质类型已停用");
        }
        if (versionMapper.countInFlightByQualificationId(qualificationId, null) > 0)
        {
            throw new ServiceException("该资质档案存在处理中的版本，不能重复新增", HttpStatus.CONFLICT);
        }
        NormalizedVersion normalized = normalizeVersion(request);
        LocalDateTime now = LocalDateTime.now();
        QualificationSnapshot snapshot = snapshot(qualification.getQualificationCode(),
                qualification.getOwnerType(), qualification.getOwnerId(),
                qualification.getQualificationTypeId(), qualification.getQualificationName(), normalized);
        Snapshot built = ScmSupplierQualificationSnapshots.build(snapshot);
        Integer maxVersion = versionMapper.selectMaxVersionNo(qualificationId);
        ScmSupplierQualificationVersion version = new ScmSupplierQualificationVersion();
        version.setId(IdWorker.getId());
        version.setQualificationId(qualificationId);
        version.setVersionNo(maxVersion == null ? 1 : maxVersion + 1);
        applyVersionFields(version, normalized, built);
        version.setReviewStatus(REVIEW_STATUS_DRAFT);
        version.setVersionStatus(VERSION_STATUS_PENDING);
        version.setSubmittedAt(null);
        version.setEffectiveAt(null);
        version.setCreatedBy(operatorId);
        version.setCreatedAt(now);
        try
        {
            versionMapper.insert(version);
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("资质版本冲突，请刷新后重试", HttpStatus.CONFLICT);
        }
        qualification.setUpdatedAt(now);
        qualificationMapper.updateById(qualification);
        return VersionVO.from(version, toVersionScopes(normalized.scopes));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public VersionVO updateVersion(Long versionId,
            ScmSupplierQualificationDtos.VersionSaveRequest request, Long operatorId)
    {
        requireOperator(operatorId);
        if (request == null)
        {
            throw new ServiceException("资质版本资料不能为空");
        }
        ScmSupplierQualificationVersion existing = requireVersion(versionId);
        ScmSupplierQualification qualification = qualificationMapper
                .selectByIdForUpdate(existing.getQualificationId());
        if (qualification == null)
        {
            throw new ServiceException("资质档案不存在", HttpStatus.NOT_FOUND);
        }
        ScmSupplierQualificationVersion version = versionMapper.selectByIdForUpdate(versionId);
        if (version == null)
        {
            throw new ServiceException("资质版本不存在", HttpStatus.NOT_FOUND);
        }
        if (!EDITABLE_REVIEW_STATUSES.contains(version.getReviewStatus()))
        {
            throw new ServiceException("仅草稿或退回状态的资质版本允许修改");
        }
        ScmSupplierQualificationType type = requireType(qualification.getQualificationTypeId());
        if (!TYPE_STATUS_ACTIVE.equals(type.getStatus()))
        {
            throw new ServiceException("资质类型已停用");
        }
        NormalizedVersion normalized = normalizeVersion(request);
        QualificationSnapshot snapshot = snapshot(qualification.getQualificationCode(),
                qualification.getOwnerType(), qualification.getOwnerId(),
                qualification.getQualificationTypeId(), qualification.getQualificationName(), normalized);
        Snapshot built = ScmSupplierQualificationSnapshots.build(snapshot);
        applyVersionFields(version, normalized, built);
        try
        {
            versionMapper.updateById(version);
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("资质版本冲突，请刷新后重试", HttpStatus.CONFLICT);
        }
        return VersionVO.from(version, toVersionScopes(normalized.scopes));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public VersionVO submitVersion(Long versionId, Long operatorId)
    {
        requireOperator(operatorId);
        ScmSupplierQualificationVersion existing = requireVersion(versionId);
        ScmSupplierQualification qualification = lockQualification(existing.getQualificationId());
        ScmSupplierQualificationVersion version = lockVersion(versionId);
        if (!EDITABLE_REVIEW_STATUSES.contains(version.getReviewStatus()))
        {
            throw new ServiceException("仅草稿或退回状态的资质版本允许提交审核");
        }
        ScmSupplierQualificationType type = requireType(qualification.getQualificationTypeId());
        if (trimToNull(version.getCertificateNo()) == null)
        {
            throw new ServiceException("证书编号不能为空");
        }
        if (trimToNull(version.getIssuingAuthority()) == null)
        {
            throw new ServiceException("发证机构不能为空");
        }
        if (version.getEffectiveDate() == null)
        {
            throw new ServiceException("生效日期不能为空");
        }
        if (version.getFileId() == null)
        {
            throw new ServiceException("证据文件ID不能为空");
        }
        if (type.getExpiryRequired() != null && type.getExpiryRequired() == 1 && version.getExpireDate() == null)
        {
            throw new ServiceException("有效期截止日期不能为空");
        }
        if (version.getExpireDate() != null
                && !version.getExpireDate().isAfter(version.getEffectiveDate()))
        {
            throw new ServiceException("失效日期必须晚于生效日期");
        }
        if (version.getExpireDate() != null && version.getExpireDate().isBefore(LocalDate.now()))
        {
            throw new ServiceException("证书已过期，不能提交审核");
        }
        List<ScopeSnapshot> scopes = ScmSupplierQualificationSnapshots.parseScopes(
                version.getQualificationSnapshot());
        if (scopes.isEmpty())
        {
            throw new ServiceException("资质适用范围不能为空");
        }
        LocalDateTime now = LocalDateTime.now();
        version.setSubmittedAt(now);
        version.setVersionStatus(VERSION_STATUS_PENDING);
        if (type.getRequiredReview() != null && type.getRequiredReview() == 1)
        {
            version.setReviewStatus(REVIEW_STATUS_SUBMITTED);
        }
        else
        {
            version.setReviewStatus(REVIEW_STATUS_APPROVED);
        }
        versionMapper.updateById(version);
        if (qualification.getFirstSubmitAt() == null)
        {
            qualification.setFirstSubmitAt(now);
            qualification.setUpdatedAt(now);
            qualificationMapper.updateById(qualification);
        }
        return versionVO(version);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public VersionVO reviewVersion(Long versionId,
            ScmSupplierQualificationDtos.ReviewRequest request, Long reviewerId)
    {
        if (reviewerId == null)
        {
            throw new ServiceException("审核人不能为空");
        }
        if (request == null)
        {
            throw new ServiceException("审核请求不能为空");
        }
        String result = requireOneOf(upperOrNull(request.reviewResult()), REVIEW_RESULTS, "审核结果");
        String comment = trimToNull(request.reviewComment());
        String rejectedReason = trimToNull(request.rejectedReason());
        if (REVIEW_RESULT_REJECTED.equals(result) && rejectedReason == null)
        {
            throw new ServiceException("驳回原因不能为空");
        }
        ScmSupplierQualificationVersion existing = requireVersion(versionId);
        ScmSupplierQualification qualification = lockQualification(existing.getQualificationId());
        ScmSupplierQualificationVersion version = lockVersion(versionId);
        if (!REVIEWABLE_REVIEW_STATUSES.contains(version.getReviewStatus()))
        {
            throw new ServiceException("仅已提交或审核中的资质版本允许审核");
        }
        Integer maxRound = reviewMapper.selectMaxRoundByVersionId(versionId);
        LocalDateTime now = LocalDateTime.now();
        ScmSupplierQualificationReview review = new ScmSupplierQualificationReview();
        review.setId(IdWorker.getId());
        review.setQualificationId(qualification.getId());
        review.setQualificationVersionId(version.getId());
        review.setReviewRound(maxRound == null ? 1 : maxRound + 1);
        review.setReviewerId(reviewerId);
        review.setReviewResult(result);
        review.setReviewComment(comment);
        review.setRejectedReason(rejectedReason);
        review.setReviewedAt(now);
        review.setCreatedAt(now);
        reviewMapper.insert(review);
        version.setReviewStatus(result);
        version.setVersionStatus(VERSION_STATUS_PENDING);
        versionMapper.updateById(version);
        return versionVO(version);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public VersionVO activateVersion(Long versionId, Long operatorId)
    {
        requireOperator(operatorId);
        ScmSupplierQualificationVersion existing = requireVersion(versionId);
        ScmSupplierQualification qualification = lockQualification(existing.getQualificationId());
        ScmSupplierQualificationVersion version = lockVersion(versionId);
        if (!REVIEW_STATUS_APPROVED.equals(version.getReviewStatus()))
        {
            throw new ServiceException("仅审核通过的资质版本允许生效");
        }
        if (!VERSION_STATUS_PENDING.equals(version.getVersionStatus()))
        {
            throw new ServiceException("仅待生效状态的资质版本允许生效");
        }
        ScmSupplierQualificationType type = requireType(qualification.getQualificationTypeId());
        LocalDate today = LocalDate.now();
        if (version.getEffectiveDate() == null)
        {
            throw new ServiceException("生效日期不能为空");
        }
        if (version.getEffectiveDate().isAfter(today))
        {
            throw new ServiceException("资质版本尚未到生效日期");
        }
        if (type.getExpiryRequired() != null && type.getExpiryRequired() == 1 && version.getExpireDate() == null)
        {
            throw new ServiceException("有效期截止日期不能为空");
        }
        if (version.getExpireDate() != null && version.getExpireDate().isBefore(today))
        {
            throw new ServiceException("资质版本已过期，不能生效");
        }
        if (version.getExpireDate() != null
                && !version.getExpireDate().isAfter(version.getEffectiveDate()))
        {
            throw new ServiceException("失效日期必须晚于生效日期");
        }
        List<ScopeSnapshot> scopes = ScmSupplierQualificationSnapshots.parseScopes(
                version.getQualificationSnapshot());
        if (scopes.isEmpty())
        {
            throw new ServiceException("资质适用范围不能为空");
        }
        LocalDateTime now = LocalDateTime.now();
        scopeMapper.deactivateActiveByQualificationId(qualification.getId(), now);
        LocalDateTime scopeExpireAt = version.getExpireDate() == null ? null
                : version.getExpireDate().atTime(23, 59, 59);
        for (ScopeSnapshot scope : scopes)
        {
            String scopeType = requireOneOf(upperOrNull(scope.scopeType()), SCOPE_TYPES, "适用范围类型");
            ScmSupplierQualificationScope entity = new ScmSupplierQualificationScope();
            entity.setId(IdWorker.getId());
            entity.setQualificationId(qualification.getId());
            entity.setScopeType(scopeType);
            entity.setMaterialCategoryId(scope.materialCategoryId());
            entity.setMaterialId(scope.materialId());
            entity.setBusinessScopeCode(scope.businessScopeCode());
            entity.setSourceSiteId(scope.sourceSiteId());
            entity.setScopeStatus(SCOPE_STATUS_ACTIVE);
            entity.setEffectiveAt(now);
            entity.setExpireAt(scopeExpireAt);
            entity.setCreatedAt(now);
            try
            {
                scopeMapper.insert(entity);
            }
            catch (DuplicateKeyException e)
            {
                throw new ServiceException("资质适用范围已存在，请刷新后重试", HttpStatus.CONFLICT);
            }
        }
        Long oldVersionId = qualification.getCurrentVersionId();
        if (oldVersionId != null && !oldVersionId.equals(version.getId()))
        {
            ScmSupplierQualificationVersion oldVersion = versionMapper.selectByIdForUpdate(oldVersionId);
            if (oldVersion != null && VERSION_STATUS_ACTIVE.equals(oldVersion.getVersionStatus()))
            {
                oldVersion.setVersionStatus(VERSION_STATUS_SUPERSEDED);
                versionMapper.updateById(oldVersion);
            }
        }
        version.setVersionStatus(VERSION_STATUS_ACTIVE);
        version.setEffectiveAt(now);
        versionMapper.updateById(version);
        qualification.setCurrentVersionId(version.getId());
        qualification.setQualificationStatus(QUALIFICATION_STATUS_ACTIVE);
        qualification.setCertificateNo(version.getCertificateNo());
        qualification.setIssuingAuthority(version.getIssuingAuthority());
        qualification.setIssueDate(version.getIssueDate());
        qualification.setUpdatedAt(now);
        qualificationMapper.updateById(qualification);
        return VersionVO.from(version, scopes.stream().map(VersionScopeVO::from).toList());
    }

    private NormalizedVersion normalizeVersion(ScmSupplierQualificationDtos.VersionSaveRequest request)
    {
        if (request == null)
        {
            throw new ServiceException("资质版本资料不能为空");
        }
        if (request.fileId() == null)
        {
            throw new ServiceException("证据文件ID不能为空");
        }
        String certificateNo = trimToNull(request.certificateNo());
        String issuingAuthority = trimToNull(request.issuingAuthority());
        LocalDate issueDate = request.issueDate();
        LocalDate effectiveDate = request.effectiveDate();
        LocalDate expireDate = request.expireDate();
        if (effectiveDate != null && expireDate != null && !expireDate.isAfter(effectiveDate))
        {
            throw new ServiceException("失效日期必须晚于生效日期");
        }
        List<NormalizedScope> scopes = normalizeScopes(request.scopes());
        return new NormalizedVersion(certificateNo, issuingAuthority, issueDate, effectiveDate,
                expireDate, request.fileId(), scopes);
    }

    private List<NormalizedScope> normalizeScopes(
            List<ScmSupplierQualificationDtos.VersionScopeInput> inputs)
    {
        if (inputs == null || inputs.isEmpty())
        {
            return List.of();
        }
        List<NormalizedScope> scopes = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (ScmSupplierQualificationDtos.VersionScopeInput input : inputs)
        {
            if (input == null)
            {
                throw new ServiceException("资质适用范围不能为空");
            }
            String scopeType = requireOneOf(upperOrNull(input.scopeType()), SCOPE_TYPES, "适用范围类型");
            Long materialCategoryId = input.materialCategoryId();
            Long materialId = input.materialId();
            String businessScopeCode = upperOrNull(input.businessScopeCode());
            Long sourceSiteId = input.sourceSiteId();
            boolean hasAny = materialCategoryId != null || materialId != null
                    || businessScopeCode != null || sourceSiteId != null;
            if (SCOPE_TYPE_ALL.equals(scopeType))
            {
                if (hasAny)
                {
                    throw new ServiceException("ALL 适用范围不能指定具体范围");
                }
            }
            else if (SCOPE_TYPE_MATERIAL.equals(scopeType))
            {
                if (materialId == null)
                {
                    throw new ServiceException("物料ID不能为空");
                }
                if (materialCategoryId != null || businessScopeCode != null || sourceSiteId != null)
                {
                    throw new ServiceException("MATERIAL 适用范围不能指定其他范围");
                }
            }
            else if (SCOPE_TYPE_MATERIAL_CATEGORY.equals(scopeType))
            {
                if (materialCategoryId == null)
                {
                    throw new ServiceException("物料分类ID不能为空");
                }
                if (materialId != null || businessScopeCode != null || sourceSiteId != null)
                {
                    throw new ServiceException("MATERIAL_CATEGORY 适用范围不能指定其他范围");
                }
            }
            else if (SCOPE_TYPE_SOURCE_SITE.equals(scopeType))
            {
                if (sourceSiteId == null)
                {
                    throw new ServiceException("来源场地ID不能为空");
                }
                if (materialCategoryId != null || materialId != null || businessScopeCode != null)
                {
                    throw new ServiceException("SOURCE_SITE 适用范围不能指定其他范围");
                }
                if (sourceSiteMapper.selectById(sourceSiteId) == null)
                {
                    throw new ServiceException("适用范围来源场地不存在：" + sourceSiteId);
                }
            }
            else if (SCOPE_TYPE_SUPPLY_SCOPE.equals(scopeType))
            {
                if (businessScopeCode == null)
                {
                    throw new ServiceException("供货范围编码不能为空");
                }
                if (materialCategoryId != null || materialId != null || sourceSiteId != null)
                {
                    throw new ServiceException("SUPPLY_SCOPE 适用范围不能指定其他范围");
                }
            }
            String key = String.join("|", scopeType,
                    materialCategoryId == null ? "*" : String.valueOf(materialCategoryId),
                    materialId == null ? "*" : String.valueOf(materialId),
                    businessScopeCode == null ? "*" : businessScopeCode,
                    sourceSiteId == null ? "*" : String.valueOf(sourceSiteId));
            if (!seen.add(key))
            {
                throw new ServiceException("资质适用范围不能重复");
            }
            scopes.add(new NormalizedScope(scopeType, materialCategoryId, materialId,
                    businessScopeCode, sourceSiteId));
        }
        return scopes;
    }

    private QualificationSnapshot snapshot(String qualificationCode, String ownerType, Long ownerId,
            Long qualificationTypeId, String qualificationName, NormalizedVersion normalized)
    {
        List<ScopeSnapshot> scopes = normalized.scopes.stream()
                .map(s -> new ScopeSnapshot(s.scopeType, s.materialCategoryId, s.materialId,
                        s.businessScopeCode, s.sourceSiteId))
                .toList();
        return new QualificationSnapshot(qualificationCode, ownerType, ownerId, qualificationTypeId,
                qualificationName, normalized.certificateNo, normalized.issuingAuthority,
                dateText(normalized.issueDate), dateText(normalized.effectiveDate),
                dateText(normalized.expireDate), normalized.fileId, scopes);
    }

    private void applyVersionFields(ScmSupplierQualificationVersion version, NormalizedVersion normalized,
            Snapshot built)
    {
        version.setCertificateNo(normalized.certificateNo);
        version.setIssuingAuthority(normalized.issuingAuthority);
        version.setIssueDate(normalized.issueDate);
        version.setEffectiveDate(normalized.effectiveDate);
        version.setExpireDate(normalized.expireDate);
        version.setFileId(normalized.fileId);
        version.setQualificationSnapshot(built.json());
        version.setSnapshotSchemaVersion(SNAPSHOT_SCHEMA_VERSION);
        version.setSnapshotDigest(built.digest());
    }

    private void validateOwner(String ownerType, Long ownerId)
    {
        if (OWNER_TYPE_SUPPLIER.equals(ownerType))
        {
            ScmSupplier supplier = supplierMapper.selectById(ownerId);
            if (supplier == null)
            {
                throw new ServiceException("资质归属供应商不存在", HttpStatus.NOT_FOUND);
            }
        }
        else if (OWNER_TYPE_SOURCE.equals(ownerType))
        {
            ScmSupplierSource source = sourceMapper.selectById(ownerId);
            if (source == null)
            {
                throw new ServiceException("资质归属来源不存在", HttpStatus.NOT_FOUND);
            }
        }
        else if (OWNER_TYPE_SOURCE_SITE.equals(ownerType))
        {
            ScmSupplierSourceSite sourceSite = sourceSiteMapper.selectById(ownerId);
            if (sourceSite == null)
            {
                throw new ServiceException("资质归属来源场地不存在", HttpStatus.NOT_FOUND);
            }
        }
        else
        {
            throw new ServiceException("资质归属主体类型取值不合法：" + ownerType);
        }
    }

    private ScmSupplierQualificationType requireType(Long typeId)
    {
        ScmSupplierQualificationType type = typeMapper.selectById(typeId);
        if (type == null)
        {
            throw new ServiceException("资质类型不存在", HttpStatus.NOT_FOUND);
        }
        return type;
    }

    private ScmSupplierQualification requireQualification(Long qualificationId)
    {
        if (qualificationId == null)
        {
            throw new ServiceException("资质档案ID不能为空");
        }
        ScmSupplierQualification qualification = qualificationMapper.selectById(qualificationId);
        if (qualification == null)
        {
            throw new ServiceException("资质档案不存在", HttpStatus.NOT_FOUND);
        }
        return qualification;
    }

    private ScmSupplierQualification lockQualification(Long qualificationId)
    {
        ScmSupplierQualification qualification = qualificationMapper.selectByIdForUpdate(qualificationId);
        if (qualification == null)
        {
            throw new ServiceException("资质档案不存在", HttpStatus.NOT_FOUND);
        }
        return qualification;
    }

    private ScmSupplierQualificationVersion requireVersion(Long versionId)
    {
        if (versionId == null)
        {
            throw new ServiceException("资质版本ID不能为空");
        }
        ScmSupplierQualificationVersion version = versionMapper.selectById(versionId);
        if (version == null)
        {
            throw new ServiceException("资质版本不存在", HttpStatus.NOT_FOUND);
        }
        return version;
    }

    private ScmSupplierQualificationVersion lockVersion(Long versionId)
    {
        ScmSupplierQualificationVersion version = versionMapper.selectByIdForUpdate(versionId);
        if (version == null)
        {
            throw new ServiceException("资质版本不存在", HttpStatus.NOT_FOUND);
        }
        return version;
    }

    private void requireOperator(Long operatorId)
    {
        if (operatorId == null)
        {
            throw new ServiceException("操作人不能为空");
        }
    }

    private VersionVO versionVO(ScmSupplierQualificationVersion version)
    {
        List<ScopeSnapshot> scopes = ScmSupplierQualificationSnapshots.parseScopes(
                version.getQualificationSnapshot());
        return VersionVO.from(version, scopes.stream().map(VersionScopeVO::from).toList());
    }

    private List<VersionScopeVO> toVersionScopes(List<NormalizedScope> scopes)
    {
        return scopes.stream().map(s -> new VersionScopeVO(s.scopeType, s.materialCategoryId,
                s.materialId, s.businessScopeCode, s.sourceSiteId)).toList();
    }

    private String dateText(LocalDate date)
    {
        return date == null ? null : date.toString();
    }

    private <T> List<T> nullToEmpty(List<T> list)
    {
        return list == null ? List.of() : list;
    }

    private record NormalizedScope(String scopeType, Long materialCategoryId, Long materialId,
            String businessScopeCode, Long sourceSiteId)
    {
    }

    private record NormalizedVersion(String certificateNo, String issuingAuthority, LocalDate issueDate,
            LocalDate effectiveDate, LocalDate expireDate, Long fileId, List<NormalizedScope> scopes)
    {
    }
}
