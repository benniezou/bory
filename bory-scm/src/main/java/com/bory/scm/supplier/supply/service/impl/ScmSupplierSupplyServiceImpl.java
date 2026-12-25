package com.bory.scm.supplier.supply.service.impl;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import com.bory.scm.supplier.master.constants.ScmSupplierConstants;
import com.bory.scm.supplier.master.domain.ScmSupplier;
import com.bory.scm.supplier.master.mapper.ScmSupplierMapper;
import com.bory.scm.supplier.master.support.ScmNumberService;
import com.bory.scm.supplier.master.support.ScmSnapshotSupport.Snapshot;
import com.bory.scm.supplier.site.constants.ScmSupplierSiteConstants;
import com.bory.scm.supplier.site.domain.ScmSupplierSite;
import com.bory.scm.supplier.site.mapper.ScmSupplierSiteMapper;
import com.bory.scm.supplier.site.mapper.ScmSupplierSiteUsageMapper;
import com.bory.scm.supplier.source.constants.ScmSupplierSourceConstants;
import com.bory.scm.supplier.source.domain.ScmSupplierSource;
import com.bory.scm.supplier.source.domain.ScmSupplierSourceRelation;
import com.bory.scm.supplier.source.domain.ScmSupplierSourceSite;
import com.bory.scm.supplier.source.mapper.ScmSupplierSourceMapper;
import com.bory.scm.supplier.source.mapper.ScmSupplierSourceRelationMapper;
import com.bory.scm.supplier.source.mapper.ScmSupplierSourceSiteMapper;
import com.bory.scm.supplier.supply.constants.ScmSupplierSupplyConstants;
import com.bory.scm.supplier.supply.domain.ScmSupplierMaterial;
import com.bory.scm.supplier.supply.domain.ScmSupplierSupplyQualification;
import com.bory.scm.supplier.supply.domain.ScmSupplierSupplyQualificationApply;
import com.bory.scm.supplier.supply.domain.ScmSupplierSupplyQualificationReceive;
import com.bory.scm.supplier.supply.domain.ScmSupplierSupplyQualificationReview;
import com.bory.scm.supplier.supply.domain.ScmSupplierSupplyQualificationVersion;
import com.bory.scm.supplier.supply.domain.ScmSupplierSupplyScopeLock;
import com.bory.scm.supplier.supply.domain.ScmSupplierSupplyShipping;
import com.bory.scm.supplier.supply.dto.ScmSupplierSupplyDtos.ApplyQuery;
import com.bory.scm.supplier.supply.dto.ScmSupplierSupplyDtos.ApplySaveRequest;
import com.bory.scm.supplier.supply.dto.ScmSupplierSupplyDtos.QualificationQuery;
import com.bory.scm.supplier.supply.dto.ScmSupplierSupplyDtos.ReviewRequest;
import com.bory.scm.supplier.supply.dto.ScmSupplierSupplyDtos.ShippingSiteInput;
import com.bory.scm.supplier.supply.mapper.ScmReferenceQueryMapper;
import com.bory.scm.supplier.supply.mapper.ScmSupplierMaterialMapper;
import com.bory.scm.supplier.supply.mapper.ScmSupplierSupplyQualificationApplyMapper;
import com.bory.scm.supplier.supply.mapper.ScmSupplierSupplyQualificationMapper;
import com.bory.scm.supplier.supply.mapper.ScmSupplierSupplyQualificationReceiveMapper;
import com.bory.scm.supplier.supply.mapper.ScmSupplierSupplyQualificationReviewMapper;
import com.bory.scm.supplier.supply.mapper.ScmSupplierSupplyQualificationVersionMapper;
import com.bory.scm.supplier.supply.mapper.ScmSupplierSupplyScopeLockMapper;
import com.bory.scm.supplier.supply.mapper.ScmSupplierSupplyShippingMapper;
import com.bory.scm.supplier.supply.service.IScmSupplierSupplyService;
import com.bory.scm.supplier.supply.support.ScmSupplierSupplySnapshots;
import com.bory.scm.supplier.supply.support.ScmSupplierSupplySnapshots.ShippingSiteSnapshot;
import com.bory.scm.supplier.supply.support.ScmSupplierSupplySnapshots.SupplySnapshot;
import com.bory.scm.supplier.supply.vo.ScmSupplierSupplyVOs.ApplyDetailVO;
import com.bory.scm.supplier.supply.vo.ScmSupplierSupplyVOs.ApplyVO;
import com.bory.scm.supplier.supply.vo.ScmSupplierSupplyVOs.QualificationDetailVO;
import com.bory.scm.supplier.supply.vo.ScmSupplierSupplyVOs.QualificationVO;
import com.bory.scm.supplier.supply.vo.ScmSupplierSupplyVOs.ReceiveVO;
import com.bory.scm.supplier.supply.vo.ScmSupplierSupplyVOs.ReviewVO;
import com.bory.scm.supplier.supply.vo.ScmSupplierSupplyVOs.ShippingVO;
import com.bory.scm.supplier.supply.vo.ScmSupplierSupplyVOs.VersionVO;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ScmSupplierSupplyServiceImpl implements IScmSupplierSupplyService
{
    private static final String UK_SUPPLY_APPLY_NEW_SCOPE = "uk_supply_apply_new_scope";

    private final ScmSupplierSupplyQualificationMapper qualificationMapper;
    private final ScmSupplierSupplyQualificationVersionMapper versionMapper;
    private final ScmSupplierSupplyQualificationReceiveMapper receiveMapper;
    private final ScmSupplierSupplyShippingMapper shippingMapper;
    private final ScmSupplierSupplyQualificationApplyMapper applyMapper;
    private final ScmSupplierSupplyQualificationReviewMapper reviewMapper;
    private final ScmSupplierSupplyScopeLockMapper scopeLockMapper;
    private final ScmSupplierMaterialMapper materialMapper;
    private final ScmSupplierMapper supplierMapper;
    private final ScmSupplierSourceMapper sourceMapper;
    private final ScmSupplierSourceRelationMapper sourceRelMapper;
    private final ScmSupplierSourceSiteMapper sourceSiteMapper;
    private final ScmSupplierSiteMapper supplierSiteMapper;
    private final ScmSupplierSiteUsageMapper siteUsageMapper;
    private final ScmReferenceQueryMapper referenceQueryMapper;
    private final ScmNumberService numberService;

    public ScmSupplierSupplyServiceImpl(ScmSupplierSupplyQualificationMapper qualificationMapper,
            ScmSupplierSupplyQualificationVersionMapper versionMapper,
            ScmSupplierSupplyQualificationReceiveMapper receiveMapper,
            ScmSupplierSupplyShippingMapper shippingMapper,
            ScmSupplierSupplyQualificationApplyMapper applyMapper,
            ScmSupplierSupplyQualificationReviewMapper reviewMapper,
            ScmSupplierSupplyScopeLockMapper scopeLockMapper,
            ScmSupplierMaterialMapper materialMapper,
            ScmSupplierMapper supplierMapper,
            ScmSupplierSourceMapper sourceMapper,
            ScmSupplierSourceRelationMapper sourceRelMapper,
            ScmSupplierSourceSiteMapper sourceSiteMapper,
            ScmSupplierSiteMapper supplierSiteMapper,
            ScmSupplierSiteUsageMapper siteUsageMapper,
            ScmReferenceQueryMapper referenceQueryMapper,
            ScmNumberService numberService)
    {
        this.qualificationMapper = qualificationMapper;
        this.versionMapper = versionMapper;
        this.receiveMapper = receiveMapper;
        this.shippingMapper = shippingMapper;
        this.applyMapper = applyMapper;
        this.reviewMapper = reviewMapper;
        this.scopeLockMapper = scopeLockMapper;
        this.materialMapper = materialMapper;
        this.supplierMapper = supplierMapper;
        this.sourceMapper = sourceMapper;
        this.sourceRelMapper = sourceRelMapper;
        this.sourceSiteMapper = sourceSiteMapper;
        this.supplierSiteMapper = supplierSiteMapper;
        this.siteUsageMapper = siteUsageMapper;
        this.referenceQueryMapper = referenceQueryMapper;
        this.numberService = numberService;
    }

    @Override
    public IPage<QualificationVO> pageQualifications(Page<ScmSupplierSupplyQualification> page,
            QualificationQuery query)
    {
        LambdaQueryWrapper<ScmSupplierSupplyQualification> wrapper = new LambdaQueryWrapper<>();
        if (query != null)
        {
            String keyword = ScmSupplierConstants.trimToNull(query.getKeyword());
            if (keyword != null)
            {
                wrapper.like(ScmSupplierSupplyQualification::getQualificationCode, keyword);
            }
            if (query.getSupplierId() != null)
            {
                wrapper.eq(ScmSupplierSupplyQualification::getSupplierId, query.getSupplierId());
            }
            if (query.getMaterialId() != null)
            {
                wrapper.eq(ScmSupplierSupplyQualification::getMaterialId, query.getMaterialId());
            }
            if (query.getSourceId() != null)
            {
                wrapper.eq(ScmSupplierSupplyQualification::getSourceId, query.getSourceId());
            }
            if (query.getSourceSiteId() != null)
            {
                wrapper.eq(ScmSupplierSupplyQualification::getSourceSiteId, query.getSourceSiteId());
            }
            String status = ScmSupplierConstants.upperOrNull(query.getQualificationStatus());
            if (status != null)
            {
                wrapper.eq(ScmSupplierSupplyQualification::getQualificationStatus,
                        ScmSupplierConstants.requireOneOf(status,
                                ScmSupplierSupplyConstants.QUALIFICATION_STATUSES, "供货资格状态"));
            }
            String scope = ScmSupplierConstants.upperOrNull(query.getReceiveScopeType());
            if (scope != null)
            {
                wrapper.eq(ScmSupplierSupplyQualification::getReceiveScopeType,
                        ScmSupplierSupplyConstants.requireReceiveScopeType(scope));
            }
        }
        wrapper.orderByDesc(ScmSupplierSupplyQualification::getCreatedAt)
                .orderByDesc(ScmSupplierSupplyQualification::getId);
        return qualificationMapper.selectPage(page, wrapper).convert(QualificationVO::from);
    }

    @Override
    public QualificationDetailVO qualificationDetail(Long qualificationId)
    {
        ScmSupplierSupplyQualification qualification = qualificationMapper.selectById(qualificationId);
        if (qualification == null)
        {
            throw new ServiceException("供货资格不存在", HttpStatus.NOT_FOUND);
        }
        VersionVO currentVersion = null;
        if (qualification.getCurrentVersionId() != null)
        {
            ScmSupplierSupplyQualificationVersion version = versionMapper.selectById(
                    qualification.getCurrentVersionId());
            if (version != null)
            {
                currentVersion = VersionVO.from(version);
            }
        }
        List<ReceiveVO> receives = safeList(receiveMapper.selectCurrentByQualificationId(qualificationId))
                .stream().map(ReceiveVO::from).toList();
        List<ShippingVO> shippings = safeList(shippingMapper.selectActiveByQualificationId(qualificationId))
                .stream().map(ShippingVO::from).toList();
        return new QualificationDetailVO(QualificationVO.from(qualification), currentVersion, receives,
                shippings);
    }

    @Override
    public List<VersionVO> listVersions(Long qualificationId)
    {
        if (qualificationMapper.selectById(qualificationId) == null)
        {
            throw new ServiceException("供货资格不存在", HttpStatus.NOT_FOUND);
        }
        return safeList(versionMapper.selectByQualificationId(qualificationId)).stream()
                .map(VersionVO::from).toList();
    }

    @Override
    public VersionVO versionDetail(Long versionId)
    {
        ScmSupplierSupplyQualificationVersion version = versionMapper.selectById(versionId);
        if (version == null)
        {
            throw new ServiceException("供货资格版本不存在", HttpStatus.NOT_FOUND);
        }
        return VersionVO.from(version);
    }

    @Override
    public List<ReviewVO> listVersionReviews(Long versionId)
    {
        if (versionMapper.selectById(versionId) == null)
        {
            throw new ServiceException("供货资格版本不存在", HttpStatus.NOT_FOUND);
        }
        return safeList(reviewMapper.selectByVersionId(versionId)).stream().map(ReviewVO::from).toList();
    }

    @Override
    public IPage<ApplyVO> pageApplies(Page<ScmSupplierSupplyQualificationApply> page, ApplyQuery query)
    {
        LambdaQueryWrapper<ScmSupplierSupplyQualificationApply> wrapper = new LambdaQueryWrapper<>();
        if (query != null)
        {
            String keyword = ScmSupplierConstants.trimToNull(query.getKeyword());
            if (keyword != null)
            {
                wrapper.like(ScmSupplierSupplyQualificationApply::getApplyCode, keyword);
            }
            if (query.getSupplierId() != null)
            {
                wrapper.eq(ScmSupplierSupplyQualificationApply::getSupplierId, query.getSupplierId());
            }
            if (query.getSupplyQualificationId() != null)
            {
                wrapper.eq(ScmSupplierSupplyQualificationApply::getSupplyQualificationId,
                        query.getSupplyQualificationId());
            }
            String type = ScmSupplierConstants.upperOrNull(query.getApplyType());
            if (type != null)
            {
                wrapper.eq(ScmSupplierSupplyQualificationApply::getApplyType,
                        ScmSupplierSupplyConstants.requireApplyType(type));
            }
            String status = ScmSupplierConstants.upperOrNull(query.getApplyStatus());
            if (status != null)
            {
                wrapper.eq(ScmSupplierSupplyQualificationApply::getApplyStatus,
                        ScmSupplierConstants.requireOneOf(status,
                                ScmSupplierSupplyConstants.APPLY_STATUSES, "申请状态"));
            }
        }
        wrapper.orderByDesc(ScmSupplierSupplyQualificationApply::getCreatedAt)
                .orderByDesc(ScmSupplierSupplyQualificationApply::getId);
        return applyMapper.selectPage(page, wrapper).convert(ApplyVO::from);
    }

    @Override
    public ApplyDetailVO applyDetail(Long applyId)
    {
        ScmSupplierSupplyQualificationApply apply = applyMapper.selectById(applyId);
        if (apply == null)
        {
            throw new ServiceException("供货资格申请不存在", HttpStatus.NOT_FOUND);
        }
        ScmSupplierSupplyQualificationVersion version = apply.getProposedVersionId() == null ? null
                : versionMapper.selectById(apply.getProposedVersionId());
        VersionVO versionVO = version == null ? null : VersionVO.from(version);
        return new ApplyDetailVO(ApplyVO.from(apply), versionVO, reviewsOf(applyId));
    }

    @Override
    public List<ReviewVO> listApplyReviews(Long applyId)
    {
        if (applyMapper.selectById(applyId) == null)
        {
            throw new ServiceException("供货资格申请不存在", HttpStatus.NOT_FOUND);
        }
        return reviewsOf(applyId);
    }

    @Override
    @Transactional
    public ApplyDetailVO createApply(ApplySaveRequest request, Long operatorId)
    {
        requireOperator(operatorId);
        NormalizedApply normalized = normalizeApply(request);
        ScmSupplierMaterial supplierMaterial = requireMaterialRelation(normalized.supplierMaterialId(),
                normalized.supplierId(), normalized.materialId());
        ScmSupplierSourceRelation sourceRelation = requireRelationForDraft(normalized);
        LocalDateTime now = LocalDateTime.now();
        ScmSupplierSupplyQualification qualification;
        String qualificationCode;
        int versionNo;
        if (ScmSupplierSupplyConstants.APPLY_TYPE_NEW.equals(normalized.applyType()))
        {
            if (normalized.supplyQualificationId() != null)
            {
                throw new ServiceException("新增供货资格申请不能指定供货资格ID");
            }
            if (!ScmSupplierSupplyConstants.MATERIAL_STATUS_ACTIVE.equals(
                    supplierMaterial.getCooperationStatus()))
            {
                throw new ServiceException("供应商物料合作关系未生效");
            }
            if (qualificationMapper.countOpenByBusinessScope(normalized.supplierMaterialId(),
                    normalized.sourceId(), normalized.sourceSiteId()) > 0)
            {
                throw new ServiceException("该供应商物料及生产来源地点已存在供货资格", HttpStatus.CONFLICT);
            }
            qualification = new ScmSupplierSupplyQualification();
            qualification.setId(IdWorker.getId());
            qualificationCode = numberService.next(ScmSupplierSupplyConstants.NUMBER_RULE_QUALIFICATION,
                    qualification.getId());
            qualification.setQualificationCode(qualificationCode);
            qualification.setSupplierId(normalized.supplierId());
            qualification.setSupplierMaterialId(normalized.supplierMaterialId());
            qualification.setMaterialId(normalized.materialId());
            qualification.setSourceId(normalized.sourceId());
            qualification.setSourceRelId(normalized.sourceRelId());
            qualification.setSourceRelVersionNo(sourceRelation.getVersionNo());
            qualification.setSourceSiteId(normalized.sourceSiteId());
            qualification.setReceiveScopeType(normalized.receiveScopeType());
            qualification.setQualificationStatus(ScmSupplierSupplyConstants.QUALIFICATION_STATUS_DRAFT);
            qualification.setCurrentVersionId(null);
            qualification.setVersion(1);
            qualification.setApprovedAt(null);
            qualification.setExpireAt(null);
            qualification.setCreatedAt(now);
            qualification.setUpdatedAt(now);
            try
            {
                qualificationMapper.insert(qualification);
            }
            catch (DuplicateKeyException e)
            {
                throw new ServiceException("供货资格编码已存在，请重试", HttpStatus.CONFLICT);
            }
            versionNo = 1;
        }
        else
        {
            if (normalized.supplyQualificationId() == null)
            {
                throw new ServiceException("供货资格ID不能为空");
            }
            qualification = qualificationMapper.selectByIdForUpdate(normalized.supplyQualificationId());
            if (qualification == null)
            {
                throw new ServiceException("供货资格不存在", HttpStatus.NOT_FOUND);
            }
            if (!Objects.equals(qualification.getSupplierId(), normalized.supplierId())
                    || !Objects.equals(qualification.getMaterialId(), normalized.materialId())
                    || !Objects.equals(qualification.getSupplierMaterialId(),
                            normalized.supplierMaterialId()))
            {
                throw new ServiceException("申请主体与现有供货资格不一致");
            }
            String status = qualification.getQualificationStatus();
            if (ScmSupplierSupplyConstants.QUALIFICATION_STATUS_TERMINATED.equals(status))
            {
                throw new ServiceException("已终止的供货资格不允许申请变更或恢复");
            }
            if (ScmSupplierSupplyConstants.APPLY_TYPE_RESTORE.equals(normalized.applyType()))
            {
                if (!ScmSupplierSupplyConstants.QUALIFICATION_STATUS_SUSPENDED.equals(status)
                        && !ScmSupplierSupplyConstants.QUALIFICATION_STATUS_EXPIRED.equals(status))
                {
                    throw new ServiceException("仅暂停或已过期状态的供货资格允许恢复申请");
                }
            }
            else if (ScmSupplierSupplyConstants.APPLY_TYPE_RENEW.equals(normalized.applyType()))
            {
                if (!ScmSupplierSupplyConstants.QUALIFICATION_STATUS_APPROVED.equals(status)
                        && !ScmSupplierSupplyConstants.QUALIFICATION_STATUS_SUSPENDED.equals(status)
                        && !ScmSupplierSupplyConstants.QUALIFICATION_STATUS_EXPIRED.equals(status))
                {
                    throw new ServiceException("当前供货资格状态不允许续期申请");
                }
                if (normalized.expireAt() == null)
                {
                    throw new ServiceException("续期申请必须填写新的失效时间");
                }
                if (qualification.getExpireAt() != null
                        && !normalized.expireAt().isAfter(qualification.getExpireAt()))
                {
                    throw new ServiceException("续期失效时间必须晚于当前资格失效时间");
                }
            }
            else
            {
                if (!ScmSupplierSupplyConstants.QUALIFICATION_STATUS_APPROVED.equals(status)
                        && !ScmSupplierSupplyConstants.QUALIFICATION_STATUS_SUSPENDED.equals(status)
                        && !ScmSupplierSupplyConstants.QUALIFICATION_STATUS_EXPIRED.equals(status))
                {
                    throw new ServiceException("当前供货资格状态不允许变更申请");
                }
            }
            if (versionMapper.countInFlightByQualificationId(qualification.getId(), null) > 0)
            {
                throw new ServiceException("该供货资格存在处理中的版本，不能重复申请",
                        HttpStatus.CONFLICT);
            }
            Integer maxVersion = versionMapper.selectMaxVersionNo(qualification.getId());
            versionNo = (maxVersion == null ? 0 : maxVersion) + 1;
            qualificationCode = qualification.getQualificationCode();
        }

        Snapshot built = buildSnapshot(qualificationCode, normalized, sourceRelation.getVersionNo());
        ScmSupplierSupplyQualificationVersion version = new ScmSupplierSupplyQualificationVersion();
        version.setId(IdWorker.getId());
        version.setSupplyQualificationId(qualification.getId());
        version.setVersionNo(versionNo);
        version.setSupplierId(normalized.supplierId());
        version.setMaterialId(normalized.materialId());
        version.setSourceId(normalized.sourceId());
        version.setSourceRelId(normalized.sourceRelId());
        version.setSourceRelVersionNo(sourceRelation.getVersionNo());
        version.setSourceSiteId(normalized.sourceSiteId());
        version.setReceiveScopeType(normalized.receiveScopeType());
        version.setQualificationSnapshot(built.json());
        version.setSnapshotSchemaVersion(ScmSupplierSupplyConstants.SNAPSHOT_SCHEMA_VERSION);
        version.setSnapshotDigest(built.digest());
        version.setReviewStatus(ScmSupplierSupplyConstants.REVIEW_STATUS_DRAFT);
        version.setVersionStatus(ScmSupplierSupplyConstants.VERSION_STATUS_PENDING);
        version.setEffectiveAt(null);
        version.setExpireAt(normalized.expireAt());
        version.setCreatedAt(now);
        try
        {
            versionMapper.insert(version);
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("供货资格版本已存在，请重试", HttpStatus.CONFLICT);
        }

        ScmSupplierSupplyQualificationApply apply = new ScmSupplierSupplyQualificationApply();
        apply.setId(IdWorker.getId());
        apply.setApplyCode(numberService.next(ScmSupplierSupplyConstants.NUMBER_RULE_APPLY,
                apply.getId()));
        apply.setSupplyQualificationId(qualification.getId());
        apply.setSupplierId(normalized.supplierId());
        apply.setSupplierMaterialId(normalized.supplierMaterialId());
        apply.setMaterialId(normalized.materialId());
        apply.setSourceId(normalized.sourceId());
        apply.setSourceRelId(normalized.sourceRelId());
        apply.setSourceSiteId(normalized.sourceSiteId());
        apply.setApplyType(normalized.applyType());
        apply.setProposedVersionId(version.getId());
        apply.setApplyStatus(ScmSupplierSupplyConstants.APPLY_STATUS_DRAFT);
        apply.setApplicantId(operatorId);
        apply.setApplyReason(normalized.applyReason());
        apply.setSubmittedAt(null);
        apply.setCreatedAt(now);
        try
        {
            applyMapper.insert(apply);
        }
        catch (DuplicateKeyException e)
        {
            if (violatesConstraint(e, UK_SUPPLY_APPLY_NEW_SCOPE))
            {
                throw new ServiceException("该供应商物料及生产来源地点已存在供货资格", HttpStatus.CONFLICT);
            }
            throw new ServiceException("供货资格申请编码已存在，请重试", HttpStatus.CONFLICT);
        }
        return new ApplyDetailVO(ApplyVO.from(apply), VersionVO.from(version), List.of());
    }

    @Override
    @Transactional
    public ApplyDetailVO updateApply(Long applyId, ApplySaveRequest request, Long operatorId)
    {
        requireOperator(operatorId);
        NormalizedApply normalized = normalizeApply(request);
        ScmSupplierSupplyQualificationApply apply = lockApply(applyId);
        if (!ScmSupplierSupplyConstants.APPLY_STATUS_DRAFT.equals(apply.getApplyStatus())
                && !ScmSupplierSupplyConstants.APPLY_STATUS_RETURNED.equals(apply.getApplyStatus()))
        {
            throw new ServiceException("当前状态不允许修改供货资格申请");
        }
        if (!normalized.applyType().equals(apply.getApplyType()))
        {
            throw new ServiceException("申请类型不允许修改");
        }
        if (!Objects.equals(normalized.supplierId(), apply.getSupplierId())
                || !Objects.equals(normalized.materialId(), apply.getMaterialId())
                || !Objects.equals(normalized.supplierMaterialId(), apply.getSupplierMaterialId()))
        {
            throw new ServiceException("申请主体不允许修改");
        }
        if ((ScmSupplierSupplyConstants.APPLY_TYPE_RENEW.equals(normalized.applyType())
                || ScmSupplierSupplyConstants.APPLY_TYPE_RESTORE.equals(normalized.applyType()))
                && (!Objects.equals(normalized.sourceId(), apply.getSourceId())
                        || !Objects.equals(normalized.sourceRelId(), apply.getSourceRelId())
                        || !Objects.equals(normalized.sourceSiteId(), apply.getSourceSiteId())))
        {
            throw new ServiceException("续期或恢复申请不允许变更生产来源范围");
        }
        requireMaterialRelation(normalized.supplierMaterialId(), normalized.supplierId(),
                normalized.materialId());
        ScmSupplierSourceRelation sourceRelation = requireRelationForDraft(normalized);
        ScmSupplierSupplyQualification qualification = null;
        if (apply.getSupplyQualificationId() != null)
        {
            qualification = qualificationMapper.selectByIdForUpdate(apply.getSupplyQualificationId());
            if (qualification == null)
            {
                throw new ServiceException("供货资格不存在", HttpStatus.NOT_FOUND);
            }
            if (ScmSupplierSupplyConstants.APPLY_TYPE_RENEW.equals(normalized.applyType()))
            {
                if (normalized.expireAt() == null)
                {
                    throw new ServiceException("续期申请必须填写新的失效时间");
                }
                if (qualification.getExpireAt() != null
                        && !normalized.expireAt().isAfter(qualification.getExpireAt()))
                {
                    throw new ServiceException("续期失效时间必须晚于当前资格失效时间");
                }
            }
        }
        if (apply.getProposedVersionId() == null)
        {
            throw new ServiceException("供货资格版本不存在", HttpStatus.NOT_FOUND);
        }
        ScmSupplierSupplyQualificationVersion version = versionMapper.selectByIdForUpdate(
                apply.getProposedVersionId());
        if (version == null)
        {
            throw new ServiceException("供货资格版本不存在", HttpStatus.NOT_FOUND);
        }
        if (!ScmSupplierSupplyConstants.VERSION_STATUS_PENDING.equals(version.getVersionStatus())
                || (!ScmSupplierSupplyConstants.REVIEW_STATUS_DRAFT.equals(version.getReviewStatus())
                        && !ScmSupplierSupplyConstants.REVIEW_STATUS_RETURNED.equals(
                                version.getReviewStatus())))
        {
            throw new ServiceException("当前供货资格版本不允许修改");
        }
        String qualificationCode = qualification != null ? qualification.getQualificationCode()
                : apply.getApplyCode();
        Snapshot built = buildSnapshot(qualificationCode, normalized, sourceRelation.getVersionNo());
        version.setSupplierId(normalized.supplierId());
        version.setMaterialId(normalized.materialId());
        version.setSourceId(normalized.sourceId());
        version.setSourceRelId(normalized.sourceRelId());
        version.setSourceRelVersionNo(sourceRelation.getVersionNo());
        version.setSourceSiteId(normalized.sourceSiteId());
        version.setReceiveScopeType(normalized.receiveScopeType());
        version.setQualificationSnapshot(built.json());
        version.setSnapshotDigest(built.digest());
        version.setExpireAt(normalized.expireAt());
        versionMapper.updateById(version);

        LocalDateTime now = LocalDateTime.now();
        if (qualification != null && ScmSupplierSupplyConstants.APPLY_TYPE_NEW.equals(apply.getApplyType()))
        {
            qualification.setSourceId(normalized.sourceId());
            qualification.setSourceRelId(normalized.sourceRelId());
            qualification.setSourceRelVersionNo(sourceRelation.getVersionNo());
            qualification.setSourceSiteId(normalized.sourceSiteId());
            qualification.setReceiveScopeType(normalized.receiveScopeType());
            qualification.setUpdatedAt(now);
            qualificationMapper.updateById(qualification);
        }
        apply.setSourceId(normalized.sourceId());
        apply.setSourceRelId(normalized.sourceRelId());
        apply.setSourceSiteId(normalized.sourceSiteId());
        apply.setApplyReason(normalized.applyReason());
        try
        {
            applyMapper.updateById(apply);
        }
        catch (DuplicateKeyException e)
        {
            if (violatesConstraint(e, UK_SUPPLY_APPLY_NEW_SCOPE))
            {
                throw new ServiceException("该供应商物料及生产来源地点已存在供货资格", HttpStatus.CONFLICT);
            }
            throw new ServiceException("供货资格申请已存在，请刷新后重试", HttpStatus.CONFLICT);
        }
        return new ApplyDetailVO(ApplyVO.from(apply), VersionVO.from(version), reviewsOf(applyId));
    }

    @Override
    @Transactional
    public ApplyDetailVO submitApply(Long applyId, Long operatorId)
    {
        requireOperator(operatorId);
        ScmSupplierSupplyQualificationApply apply = lockApply(applyId);
        if (!ScmSupplierSupplyConstants.APPLY_STATUS_DRAFT.equals(apply.getApplyStatus())
                && !ScmSupplierSupplyConstants.APPLY_STATUS_RETURNED.equals(apply.getApplyStatus()))
        {
            throw new ServiceException("当前状态不允许提交供货资格申请");
        }
        ScmSupplierSupplyQualification qualification = requireQualification(
                apply.getSupplyQualificationId(), true);
        ScmSupplierSupplyQualificationVersion version = requireVersion(apply.getProposedVersionId(), true);
        if (!ScmSupplierSupplyConstants.VERSION_STATUS_PENDING.equals(version.getVersionStatus())
                || (!ScmSupplierSupplyConstants.REVIEW_STATUS_DRAFT.equals(version.getReviewStatus())
                        && !ScmSupplierSupplyConstants.REVIEW_STATUS_RETURNED.equals(
                                version.getReviewStatus())))
        {
            throw new ServiceException("当前供货资格版本不允许提交审核");
        }
        if (ScmSupplierConstants.trimToNull(apply.getApplyReason()) == null)
        {
            throw new ServiceException("申请原因不能为空");
        }
        String status = qualification.getQualificationStatus();
        if (ScmSupplierSupplyConstants.QUALIFICATION_STATUS_TERMINATED.equals(status))
        {
            throw new ServiceException("已终止的供货资格不允许提交申请");
        }
        if (ScmSupplierSupplyConstants.APPLY_TYPE_RENEW.equals(apply.getApplyType()))
        {
            if (version.getExpireAt() == null)
            {
                throw new ServiceException("续期申请必须填写新的失效时间");
            }
            if (qualification.getExpireAt() != null
                    && !version.getExpireAt().isAfter(qualification.getExpireAt()))
            {
                throw new ServiceException("续期失效时间必须晚于当前资格失效时间");
            }
        }
        if (ScmSupplierSupplyConstants.APPLY_TYPE_RESTORE.equals(apply.getApplyType())
                && !ScmSupplierSupplyConstants.QUALIFICATION_STATUS_SUSPENDED.equals(status)
                && !ScmSupplierSupplyConstants.QUALIFICATION_STATUS_EXPIRED.equals(status))
        {
            throw new ServiceException("仅暂停或已过期状态的供货资格允许恢复申请");
        }
        if (ScmSupplierSupplyConstants.APPLY_TYPE_NEW.equals(apply.getApplyType())
                && !ScmSupplierSupplyConstants.QUALIFICATION_STATUS_DRAFT.equals(status)
                && !ScmSupplierSupplyConstants.QUALIFICATION_STATUS_PENDING_REVIEW.equals(status))
        {
            throw new ServiceException("当前供货资格状态不允许提交申请");
        }
        SupplySnapshot snapshot = ScmSupplierSupplySnapshots.parse(version.getQualificationSnapshot());
        LocalDateTime now = LocalDateTime.now();
        if (version.getExpireAt() != null && !version.getExpireAt().isAfter(now))
        {
            throw new ServiceException("资格失效时间必须晚于当前时间");
        }
        validatePrerequisites(qualification, version, snapshot, now);

        version.setReviewStatus(ScmSupplierSupplyConstants.REVIEW_STATUS_SUBMITTED);
        versionMapper.updateById(version);
        apply.setApplyStatus(ScmSupplierSupplyConstants.APPLY_STATUS_SUBMITTED);
        apply.setSubmittedAt(now);
        applyMapper.updateById(apply);
        if (ScmSupplierSupplyConstants.APPLY_TYPE_NEW.equals(apply.getApplyType())
                && (ScmSupplierSupplyConstants.QUALIFICATION_STATUS_DRAFT.equals(status)
                        || ScmSupplierSupplyConstants.QUALIFICATION_STATUS_PENDING_REVIEW.equals(status)))
        {
            qualification.setQualificationStatus(
                    ScmSupplierSupplyConstants.QUALIFICATION_STATUS_PENDING_REVIEW);
            qualification.setUpdatedAt(now);
            qualificationMapper.updateById(qualification);
        }
        return new ApplyDetailVO(ApplyVO.from(apply), VersionVO.from(version), reviewsOf(applyId));
    }

    @Override
    @Transactional
    public ApplyDetailVO reviewApply(Long applyId, ReviewRequest request, Long reviewerId)
    {
        requireOperator(reviewerId);
        if (request == null)
        {
            throw new ServiceException("供货资格审核请求不能为空");
        }
        String result = ScmSupplierConstants.requireOneOf(
                ScmSupplierConstants.upperOrNull(request.reviewResult()),
                ScmSupplierSupplyConstants.REVIEW_RESULTS, "审核结果");
        String comment = ScmSupplierConstants.trimToNull(request.reviewComment());
        if (ScmSupplierSupplyConstants.REVIEW_STATUS_REJECTED.equals(result) && comment == null)
        {
            throw new ServiceException("驳回时审核意见不能为空");
        }
        ScmSupplierSupplyQualificationApply apply = lockApply(applyId);
        if (!ScmSupplierSupplyConstants.APPLY_STATUS_SUBMITTED.equals(apply.getApplyStatus())
                && !ScmSupplierSupplyConstants.APPLY_STATUS_UNDER_REVIEW.equals(apply.getApplyStatus()))
        {
            throw new ServiceException("当前状态不允许审核供货资格申请");
        }
        ScmSupplierSupplyQualificationVersion version = requireVersion(apply.getProposedVersionId(), true);
        if (!ScmSupplierSupplyConstants.REVIEW_STATUS_SUBMITTED.equals(version.getReviewStatus())
                && !ScmSupplierSupplyConstants.REVIEW_STATUS_UNDER_REVIEW.equals(
                        version.getReviewStatus()))
        {
            throw new ServiceException("当前供货资格版本不允许审核");
        }
        ScmSupplierSupplyQualification qualification = apply.getSupplyQualificationId() == null ? null
                : qualificationMapper.selectByIdForUpdate(apply.getSupplyQualificationId());
        if (apply.getSupplyQualificationId() != null && qualification == null)
        {
            throw new ServiceException("供货资格不存在", HttpStatus.NOT_FOUND);
        }
        Integer maxRound = reviewMapper.selectMaxRoundByApplyId(applyId);
        int round = maxRound == null ? 1 : maxRound + 1;
        LocalDateTime now = LocalDateTime.now();
        ScmSupplierSupplyQualificationReview review = new ScmSupplierSupplyQualificationReview();
        review.setId(IdWorker.getId());
        review.setApplyId(applyId);
        review.setQualificationVersionId(version.getId());
        review.setReviewRound(round);
        review.setReviewerId(reviewerId);
        review.setReviewResult(result);
        review.setReviewComment(comment);
        review.setReviewedAt(now);
        review.setCreatedAt(now);
        try
        {
            reviewMapper.insert(review);
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("供货资格审核轮次冲突，请重试", HttpStatus.CONFLICT);
        }

        version.setReviewStatus(result);
        if (ScmSupplierSupplyConstants.REVIEW_STATUS_REJECTED.equals(result))
        {
            version.setVersionStatus(ScmSupplierSupplyConstants.VERSION_STATUS_REVOKED);
        }
        versionMapper.updateById(version);
        apply.setApplyStatus(result);
        applyMapper.updateById(apply);
        if (ScmSupplierSupplyConstants.REVIEW_STATUS_REJECTED.equals(result) && qualification != null
                && (ScmSupplierSupplyConstants.QUALIFICATION_STATUS_DRAFT.equals(
                        qualification.getQualificationStatus())
                        || ScmSupplierSupplyConstants.QUALIFICATION_STATUS_PENDING_REVIEW.equals(
                                qualification.getQualificationStatus())))
        {
            qualification.setQualificationStatus(ScmSupplierSupplyConstants.QUALIFICATION_STATUS_REJECTED);
            qualification.setUpdatedAt(now);
            qualificationMapper.updateById(qualification);
        }
        return new ApplyDetailVO(ApplyVO.from(apply), VersionVO.from(version),
                reviewsAfterReview(applyId, review));
    }

    @Override
    @Transactional
    public QualificationDetailVO activateApply(Long applyId, Long operatorId)
    {
        requireOperator(operatorId);
        ScmSupplierSupplyQualificationApply apply = lockApply(applyId);
        if (!ScmSupplierSupplyConstants.APPLY_STATUS_APPROVED.equals(apply.getApplyStatus()))
        {
            throw new ServiceException("当前状态不允许生效供货资格申请");
        }
        ScmSupplierSupplyQualification qualification = requireQualification(
                apply.getSupplyQualificationId(), true);
        ScmSupplierSupplyQualificationVersion version = requireVersion(apply.getProposedVersionId(), true);
        if (!ScmSupplierSupplyConstants.REVIEW_STATUS_APPROVED.equals(version.getReviewStatus()))
        {
            throw new ServiceException("仅审核通过的供货资格版本允许生效");
        }
        if (!ScmSupplierSupplyConstants.VERSION_STATUS_PENDING.equals(version.getVersionStatus()))
        {
            throw new ServiceException("当前供货资格版本不允许生效");
        }
        String qStatus = qualification.getQualificationStatus();
        if (ScmSupplierSupplyConstants.QUALIFICATION_STATUS_TERMINATED.equals(qStatus))
        {
            throw new ServiceException("已终止的供货资格不允许生效");
        }
        LocalDateTime now = LocalDateTime.now();
        if (version.getExpireAt() != null && !version.getExpireAt().isAfter(now))
        {
            throw new ServiceException("供货资格已过期，不能生效");
        }
        if (ScmSupplierSupplyConstants.APPLY_TYPE_RESTORE.equals(apply.getApplyType())
                && !ScmSupplierSupplyConstants.QUALIFICATION_STATUS_SUSPENDED.equals(qStatus)
                && !ScmSupplierSupplyConstants.QUALIFICATION_STATUS_EXPIRED.equals(qStatus))
        {
            throw new ServiceException("仅暂停或已过期状态的供货资格允许恢复生效");
        }
        if (ScmSupplierSupplyConstants.APPLY_TYPE_NEW.equals(apply.getApplyType())
                && !ScmSupplierSupplyConstants.QUALIFICATION_STATUS_DRAFT.equals(qStatus)
                && !ScmSupplierSupplyConstants.QUALIFICATION_STATUS_PENDING_REVIEW.equals(qStatus))
        {
            throw new ServiceException("当前供货资格状态不允许生效");
        }
        SupplySnapshot snapshot = ScmSupplierSupplySnapshots.parse(version.getQualificationSnapshot());
        validatePrerequisites(qualification, version, snapshot, now);

        String proposedType = ScmSupplierSupplyConstants.requireReceiveScopeType(
                version.getReceiveScopeType());
        List<Long> proposedLocations = ScmSupplierSupplyConstants.RECEIVE_SCOPE_ALL.equals(proposedType)
                ? List.of() : snapshot.receiveLocationIds() == null ? List.of()
                        : snapshot.receiveLocationIds();
        validateReceiveSnapshot(proposedType, proposedLocations);
        List<ShippingSiteSnapshot> shippingSites = snapshot.shippingSites() == null ? List.of()
                : snapshot.shippingSites();
        validateShippingSnapshot(shippingSites);

        Long supplierId = version.getSupplierId();
        Long materialId = version.getMaterialId();
        Long sourceId = version.getSourceId();
        Long sourceSiteId = version.getSourceSiteId();
        ScmSupplierSupplyScopeLock newLock = new ScmSupplierSupplyScopeLock();
        newLock.setId(IdWorker.getId());
        newLock.setSupplierId(supplierId);
        newLock.setMaterialId(materialId);
        newLock.setSourceId(sourceId);
        newLock.setSourceSiteId(sourceSiteId);
        newLock.setScopeKey("INIT");
        newLock.setActiveQualificationId(null);
        newLock.setVersion(0);
        newLock.setUpdatedAt(now);
        try
        {
            scopeLockMapper.insertIgnore(newLock);
        }
        catch (DuplicateKeyException ignored)
        {
        }
        ScmSupplierSupplyScopeLock scopeLock = scopeLockMapper.selectByScopeForUpdate(supplierId,
                materialId, sourceId, sourceSiteId);
        if (scopeLock == null)
        {
            throw new ServiceException("供货范围锁获取失败", HttpStatus.CONFLICT);
        }
        List<ScmSupplierSupplyQualification> others = safeList(
                qualificationMapper.selectActiveByScope(supplierId, materialId, sourceId, sourceSiteId,
                        qualification.getId()));
        for (ScmSupplierSupplyQualification other : others)
        {
            if (Objects.equals(other.getId(), qualification.getId()))
            {
                continue;
            }
            String otherType = other.getReceiveScopeType();
            if (ScmSupplierSupplyConstants.RECEIVE_SCOPE_ALL.equals(proposedType)
                    || ScmSupplierSupplyConstants.RECEIVE_SCOPE_ALL.equals(otherType))
            {
                throw new ServiceException("供货范围与其他有效资格冲突", HttpStatus.CONFLICT);
            }
            Set<Long> otherLocations = safeList(
                    receiveMapper.selectCurrentByQualificationId(other.getId())).stream()
                    .map(ScmSupplierSupplyQualificationReceive::getReceiveLocationId)
                    .filter(Objects::nonNull).collect(Collectors.toSet());
            if (proposedLocations.stream().anyMatch(otherLocations::contains))
            {
                throw new ServiceException("指定接收地点与现有有效资格冲突", HttpStatus.CONFLICT);
            }
        }

        syncReceives(qualification.getId(), proposedLocations, version.getExpireAt(), now);
        syncShippings(qualification.getId(), shippingSites, version.getExpireAt(), now);

        Long oldVersionId = qualification.getCurrentVersionId();
        if (oldVersionId != null && !Objects.equals(oldVersionId, version.getId()))
        {
            ScmSupplierSupplyQualificationVersion oldVersion = versionMapper.selectByIdForUpdate(
                    oldVersionId);
            if (oldVersion != null && ScmSupplierSupplyConstants.VERSION_STATUS_ACTIVE.equals(
                    oldVersion.getVersionStatus()))
            {
                oldVersion.setVersionStatus(ScmSupplierSupplyConstants.VERSION_STATUS_SUPERSEDED);
                versionMapper.updateById(oldVersion);
            }
        }
        version.setVersionStatus(ScmSupplierSupplyConstants.VERSION_STATUS_ACTIVE);
        version.setEffectiveAt(now);
        versionMapper.updateById(version);

        qualification.setSupplierId(version.getSupplierId());
        qualification.setMaterialId(version.getMaterialId());
        qualification.setSourceId(version.getSourceId());
        qualification.setSourceRelId(version.getSourceRelId());
        qualification.setSourceRelVersionNo(version.getSourceRelVersionNo());
        qualification.setSourceSiteId(version.getSourceSiteId());
        qualification.setReceiveScopeType(proposedType);
        qualification.setQualificationStatus(ScmSupplierSupplyConstants.QUALIFICATION_STATUS_APPROVED);
        qualification.setCurrentVersionId(version.getId());
        qualification.setApprovedAt(now);
        qualification.setExpireAt(version.getExpireAt());
        qualification.setVersion((qualification.getVersion() == null ? 0 : qualification.getVersion()) + 1);
        qualification.setUpdatedAt(now);
        qualificationMapper.updateById(qualification);

        scopeLock.setScopeKey(ScmSupplierSupplyConstants.normalizeScopeKey(proposedType,
                proposedLocations));
        scopeLock.setActiveQualificationId(qualification.getId());
        scopeLock.setVersion((scopeLock.getVersion() == null ? 0 : scopeLock.getVersion()) + 1);
        scopeLock.setUpdatedAt(now);
        scopeLockMapper.updateById(scopeLock);

        apply.setApplyStatus(ScmSupplierSupplyConstants.APPLY_STATUS_APPLIED);
        applyMapper.updateById(apply);

        List<ReceiveVO> receives = safeList(
                receiveMapper.selectCurrentByQualificationId(qualification.getId())).stream()
                .map(ReceiveVO::from).toList();
        List<ShippingVO> shippings = safeList(
                shippingMapper.selectActiveByQualificationId(qualification.getId())).stream()
                .map(ShippingVO::from).toList();
        return new QualificationDetailVO(QualificationVO.from(qualification), VersionVO.from(version),
                receives, shippings);
    }

    @Override
    @Transactional
    public ApplyDetailVO cancelApply(Long applyId, Long operatorId)
    {
        requireOperator(operatorId);
        ScmSupplierSupplyQualificationApply apply = lockApply(applyId);
        if (!ScmSupplierSupplyConstants.APPLY_STATUS_DRAFT.equals(apply.getApplyStatus())
                && !ScmSupplierSupplyConstants.APPLY_STATUS_SUBMITTED.equals(apply.getApplyStatus())
                && !ScmSupplierSupplyConstants.APPLY_STATUS_UNDER_REVIEW.equals(apply.getApplyStatus())
                && !ScmSupplierSupplyConstants.APPLY_STATUS_RETURNED.equals(apply.getApplyStatus()))
        {
            throw new ServiceException("当前状态不允许取消供货资格申请");
        }
        ScmSupplierSupplyQualification qualification = apply.getSupplyQualificationId() == null ? null
                : qualificationMapper.selectByIdForUpdate(apply.getSupplyQualificationId());
        ScmSupplierSupplyQualificationVersion version = apply.getProposedVersionId() == null ? null
                : versionMapper.selectByIdForUpdate(apply.getProposedVersionId());
        if (version != null)
        {
            version.setVersionStatus(ScmSupplierSupplyConstants.VERSION_STATUS_REVOKED);
            versionMapper.updateById(version);
        }
        LocalDateTime now = LocalDateTime.now();
        if (qualification != null && ScmSupplierSupplyConstants.APPLY_TYPE_NEW.equals(
                apply.getApplyType())
                && (ScmSupplierSupplyConstants.QUALIFICATION_STATUS_DRAFT.equals(
                        qualification.getQualificationStatus())
                        || ScmSupplierSupplyConstants.QUALIFICATION_STATUS_PENDING_REVIEW.equals(
                                qualification.getQualificationStatus())))
        {
            qualification.setQualificationStatus(ScmSupplierSupplyConstants.QUALIFICATION_STATUS_WITHDRAWN);
            qualification.setUpdatedAt(now);
            qualificationMapper.updateById(qualification);
        }
        apply.setApplyStatus(ScmSupplierSupplyConstants.APPLY_STATUS_CANCELLED);
        applyMapper.updateById(apply);
        VersionVO versionVO = version == null ? null : VersionVO.from(version);
        return new ApplyDetailVO(ApplyVO.from(apply), versionVO, reviewsOf(applyId));
    }

    private NormalizedApply normalizeApply(ApplySaveRequest request)
    {
        if (request == null)
        {
            throw new ServiceException("供货资格申请不能为空");
        }
        requireId(request.supplierId(), "供应商ID");
        requireId(request.supplierMaterialId(), "供应商物料关系ID");
        requireId(request.materialId(), "物料ID");
        requireId(request.sourceId(), "生产来源主体ID");
        requireId(request.sourceRelId(), "生产来源关系ID");
        requireId(request.sourceSiteId(), "生产地点ID");
        String applyType = ScmSupplierSupplyConstants.requireApplyType(
                ScmSupplierConstants.upperOrNull(request.applyType()));
        String reason = ScmSupplierConstants.trimToNull(request.applyReason());
        if (reason == null)
        {
            throw new ServiceException("申请原因不能为空");
        }
        String receiveScopeType = ScmSupplierSupplyConstants.requireReceiveScopeType(
                ScmSupplierConstants.upperOrNull(request.receiveScopeType()));
        List<Long> rawLocations = request.receiveLocationIds() == null ? List.of()
                : request.receiveLocationIds();
        for (Long locationId : rawLocations)
        {
            if (locationId == null || locationId <= 0)
            {
                throw new ServiceException("接收地点ID不合法");
            }
        }
        List<Long> locationIds = rawLocations.stream().distinct().sorted().toList();
        if (ScmSupplierSupplyConstants.RECEIVE_SCOPE_ALL.equals(receiveScopeType))
        {
            if (!locationIds.isEmpty())
            {
                throw new ServiceException("ALL 接收范围不能指定接收地点");
            }
        }
        else if (locationIds.isEmpty())
        {
            throw new ServiceException("指定接收范围至少需要一个有效接收地点");
        }
        List<ShippingSiteSnapshot> shippingSites = new ArrayList<>();
        Set<Long> supplierSiteIds = new HashSet<>();
        int primaryCount = 0;
        if (request.shippingSites() != null)
        {
            for (ShippingSiteInput input : request.shippingSites())
            {
                if (input == null || input.supplierSiteId() == null || input.supplierSiteId() <= 0)
                {
                    throw new ServiceException("发货地点ID不合法");
                }
                if (!supplierSiteIds.add(input.supplierSiteId()))
                {
                    throw new ServiceException("发货地点不能重复");
                }
                int primary = ScmSupplierConstants.requireFlag(input.isPrimary(), "主要发货地点标识", 0);
                if (primary == 1)
                {
                    primaryCount++;
                }
                if (primaryCount > 1)
                {
                    throw new ServiceException("最多只能有一个主要发货地点");
                }
                shippingSites.add(new ShippingSiteSnapshot(input.supplierSiteId(), primary));
            }
        }
        shippingSites.sort(Comparator.comparing(ShippingSiteSnapshot::supplierSiteId));
        if (request.expireAt() != null && !request.expireAt().isAfter(LocalDateTime.now()))
        {
            throw new ServiceException("资格失效时间必须晚于当前时间");
        }
        return new NormalizedApply(request.supplyQualificationId(), request.supplierId(),
                request.supplierMaterialId(), request.materialId(), request.sourceId(),
                request.sourceRelId(), request.sourceSiteId(), applyType, reason, receiveScopeType,
                locationIds, shippingSites, request.expireAt());
    }

    private Snapshot buildSnapshot(String qualificationCode, NormalizedApply normalized,
            Integer sourceRelVersionNo)
    {
        SupplySnapshot snapshot = new SupplySnapshot(qualificationCode, normalized.supplierId(),
                normalized.supplierMaterialId(), normalized.materialId(), normalized.sourceId(),
                normalized.sourceRelId(), sourceRelVersionNo, normalized.sourceSiteId(),
                normalized.receiveScopeType(), normalized.receiveLocationIds(),
                normalized.shippingSites(),
                ScmSupplierSupplySnapshots.format(normalized.expireAt()));
        return ScmSupplierSupplySnapshots.build(snapshot);
    }

    private ScmSupplierSupplyQualificationApply lockApply(Long applyId)
    {
        ScmSupplierSupplyQualificationApply apply = applyMapper.selectByIdForUpdate(applyId);
        if (apply == null)
        {
            throw new ServiceException("供货资格申请不存在", HttpStatus.NOT_FOUND);
        }
        return apply;
    }

    private ScmSupplierSupplyQualification requireQualification(Long qualificationId, boolean forUpdate)
    {
        ScmSupplierSupplyQualification qualification = qualificationId == null ? null
                : forUpdate ? qualificationMapper.selectByIdForUpdate(qualificationId)
                        : qualificationMapper.selectById(qualificationId);
        if (qualification == null)
        {
            throw new ServiceException("供货资格不存在", HttpStatus.NOT_FOUND);
        }
        return qualification;
    }

    private ScmSupplierSupplyQualificationVersion requireVersion(Long versionId, boolean forUpdate)
    {
        ScmSupplierSupplyQualificationVersion version = versionId == null ? null
                : forUpdate ? versionMapper.selectByIdForUpdate(versionId)
                        : versionMapper.selectById(versionId);
        if (version == null)
        {
            throw new ServiceException("供货资格版本不存在", HttpStatus.NOT_FOUND);
        }
        return version;
    }

    private ScmSupplierMaterial requireMaterialRelation(Long supplierMaterialId, Long supplierId,
            Long materialId)
    {
        ScmSupplierMaterial material = materialMapper.selectById(supplierMaterialId);
        if (material == null)
        {
            throw new ServiceException("供应商物料合作关系不存在", HttpStatus.NOT_FOUND);
        }
        if (!Objects.equals(material.getSupplierId(), supplierId)
                || !Objects.equals(material.getMaterialId(), materialId))
        {
            throw new ServiceException("供应商物料合作关系与供应商或物料不匹配");
        }
        return material;
    }

    private ScmSupplierSourceRelation requireRelationForDraft(NormalizedApply normalized)
    {
        ScmSupplierSourceRelation relation = sourceRelMapper.selectById(normalized.sourceRelId());
        if (relation == null)
        {
            throw new ServiceException("生产来源关系不存在", HttpStatus.NOT_FOUND);
        }
        if (!Objects.equals(relation.getSupplierId(), normalized.supplierId())
                || !Objects.equals(relation.getSourceId(), normalized.sourceId()))
        {
            throw new ServiceException("生产来源关系与供应商或生产来源主体不匹配");
        }
        if (relation.getVersionNo() == null)
        {
            throw new ServiceException("生产来源关系版本号缺失");
        }
        return relation;
    }

    private void validatePrerequisites(ScmSupplierSupplyQualification qualification,
            ScmSupplierSupplyQualificationVersion version, SupplySnapshot snapshot, LocalDateTime now)
    {
        ScmSupplier supplier = supplierMapper.selectById(version.getSupplierId());
        if (supplier == null || Integer.valueOf(1).equals(supplier.getDeleted()))
        {
            throw new ServiceException("供应商不存在", HttpStatus.NOT_FOUND);
        }
        if (!ScmSupplierConstants.ADMISSION_APPROVED.equals(supplier.getAdmissionStatus()))
        {
            throw new ServiceException("供应商准入未通过，不能开展供货业务");
        }
        if (!ScmSupplierConstants.COOPERATION_ACTIVE.equals(supplier.getCooperationStatus()))
        {
            throw new ServiceException("供应商合作状态不允许开展业务");
        }
        ScmSupplierMaterial supplierMaterial = materialMapper.selectById(
                qualification.getSupplierMaterialId());
        if (supplierMaterial == null)
        {
            throw new ServiceException("供应商物料合作关系不存在", HttpStatus.NOT_FOUND);
        }
        if (!Objects.equals(supplierMaterial.getSupplierId(), version.getSupplierId())
                || !Objects.equals(supplierMaterial.getMaterialId(), version.getMaterialId()))
        {
            throw new ServiceException("供应商物料合作关系与供应商或物料不匹配");
        }
        if (!ScmSupplierSupplyConstants.MATERIAL_STATUS_ACTIVE.equals(
                supplierMaterial.getCooperationStatus()))
        {
            throw new ServiceException("供应商物料合作关系未生效");
        }
        if (referenceQueryMapper.countUsableMaterial(version.getMaterialId()) <= 0)
        {
            throw new ServiceException("物料不存在或已停用");
        }
        ScmSupplierSource source = sourceMapper.selectById(version.getSourceId());
        if (source == null)
        {
            throw new ServiceException("生产来源主体不存在", HttpStatus.NOT_FOUND);
        }
        if (!ScmSupplierSourceConstants.VERIFICATION_VERIFIED.equals(source.getVerificationStatus()))
        {
            throw new ServiceException("生产来源主体未验证通过");
        }
        if (!ScmSupplierSourceConstants.COOPERATION_ACTIVE.equals(source.getCooperationStatus()))
        {
            throw new ServiceException("生产来源主体合作状态不允许开展业务");
        }
        ScmSupplierSourceRelation relation = sourceRelMapper.selectById(version.getSourceRelId());
        if (relation == null)
        {
            throw new ServiceException("生产来源关系不存在", HttpStatus.NOT_FOUND);
        }
        if (!Objects.equals(relation.getSupplierId(), version.getSupplierId())
                || !Objects.equals(relation.getSourceId(), version.getSourceId()))
        {
            throw new ServiceException("生产来源关系与供应商或生产来源主体不匹配");
        }
        if (!ScmSupplierSourceConstants.RELATIONSHIP_ACTIVE.equals(relation.getRelationshipStatus())
                || !Integer.valueOf(1).equals(relation.getIsCurrent()))
        {
            throw new ServiceException("生产来源关系已失效");
        }
        if (relation.getEffectiveAt() != null && relation.getEffectiveAt().isAfter(now))
        {
            throw new ServiceException("生产来源关系尚未生效");
        }
        if (relation.getExpireAt() != null && !relation.getExpireAt().isAfter(now))
        {
            throw new ServiceException("生产来源关系已失效");
        }
        if (!Objects.equals(relation.getVersionNo(), version.getSourceRelVersionNo()))
        {
            throw new ServiceException("生产来源关系版本已变化，请更新申请");
        }
        ScmSupplierSourceSite sourceSite = sourceSiteMapper.selectById(version.getSourceSiteId());
        if (sourceSite == null)
        {
            throw new ServiceException("生产地点不存在", HttpStatus.NOT_FOUND);
        }
        if (!Objects.equals(sourceSite.getSourceId(), version.getSourceId()))
        {
            throw new ServiceException("生产地点不属于当前生产来源主体");
        }
        if (!ScmSupplierSourceConstants.SITE_ACTIVE.equals(sourceSite.getSiteStatus())
                || !ScmSupplierSourceConstants.VERIFICATION_VERIFIED.equals(
                        sourceSite.getVerificationStatus()))
        {
            throw new ServiceException("生产地点未启用或验证未通过");
        }
        String receiveScopeType = ScmSupplierSupplyConstants.requireReceiveScopeType(
                version.getReceiveScopeType());
        List<Long> receiveLocationIds = snapshot.receiveLocationIds() == null ? List.of()
                : snapshot.receiveLocationIds();
        validateReceiveSnapshot(receiveScopeType, receiveLocationIds);
        if (ScmSupplierSupplyConstants.RECEIVE_SCOPE_SPECIFIED.equals(receiveScopeType))
        {
            for (Long locationId : receiveLocationIds)
            {
                if (locationId == null || locationId <= 0)
                {
                    throw new ServiceException("接收地点ID不合法");
                }
                if (referenceQueryMapper.countUsableReceiveLocation(locationId) <= 0)
                {
                    throw new ServiceException("接收地点不存在或已停用：" + locationId);
                }
            }
        }
        List<ShippingSiteSnapshot> shippingSites = snapshot.shippingSites() == null ? List.of()
                : snapshot.shippingSites();
        validateShippingSnapshot(shippingSites);
        for (ShippingSiteSnapshot shippingSite : shippingSites)
        {
            Long supplierSiteId = shippingSite.supplierSiteId();
            ScmSupplierSite site = supplierSiteMapper.selectById(supplierSiteId);
            if (site == null)
            {
                throw new ServiceException("发货地点不存在：" + supplierSiteId, HttpStatus.NOT_FOUND);
            }
            if (!Objects.equals(site.getSupplierId(), version.getSupplierId()))
            {
                throw new ServiceException("发货地点不属于当前供应商");
            }
            if (!ScmSupplierSiteConstants.STATUS_ACTIVE.equals(site.getStatus()))
            {
                throw new ServiceException("发货地点未启用或已停用");
            }
            if (siteUsageMapper.countCurrentShippingUsage(supplierSiteId) <= 0)
            {
                throw new ServiceException("发货地点未启用发货用途");
            }
        }
    }

    private void validateReceiveSnapshot(String receiveScopeType, List<Long> receiveLocationIds)
    {
        if (ScmSupplierSupplyConstants.RECEIVE_SCOPE_ALL.equals(receiveScopeType))
        {
            if (receiveLocationIds != null && !receiveLocationIds.isEmpty())
            {
                throw new ServiceException("ALL 接收范围不能指定接收地点");
            }
            return;
        }
        if (receiveLocationIds == null || receiveLocationIds.isEmpty())
        {
            throw new ServiceException("指定接收范围至少需要一个有效接收地点");
        }
    }

    private void validateShippingSnapshot(List<ShippingSiteSnapshot> shippingSites)
    {
        int primaryCount = 0;
        Set<Long> siteIds = new HashSet<>();
        for (ShippingSiteSnapshot site : shippingSites)
        {
            if (site == null || site.supplierSiteId() == null || site.supplierSiteId() <= 0)
            {
                throw new ServiceException("发货地点ID不合法");
            }
            if (!siteIds.add(site.supplierSiteId()))
            {
                throw new ServiceException("发货地点不能重复");
            }
            int primary = ScmSupplierConstants.requireFlag(site.isPrimary(), "主要发货地点标识", 0);
            if (primary == 1)
            {
                primaryCount++;
            }
            if (primaryCount > 1)
            {
                throw new ServiceException("最多只能有一个主要发货地点");
            }
        }
    }

    private void syncReceives(Long qualificationId, List<Long> locationIds, LocalDateTime expireAt,
            LocalDateTime now)
    {
        List<ScmSupplierSupplyQualificationReceive> existingList = safeList(
                receiveMapper.selectByQualificationId(qualificationId));
        Map<Long, ScmSupplierSupplyQualificationReceive> existingMap = existingList.stream()
                .filter(row -> row.getReceiveLocationId() != null)
                .collect(Collectors.toMap(ScmSupplierSupplyQualificationReceive::getReceiveLocationId,
                        Function.identity(), (a, b) -> a));
        Set<Long> desired = new HashSet<>(locationIds);
        for (ScmSupplierSupplyQualificationReceive row : existingList)
        {
            if (Integer.valueOf(1).equals(row.getIsCurrent())
                    && !desired.contains(row.getReceiveLocationId()))
            {
                row.setIsCurrent(0);
                row.setExpireAt(now);
                receiveMapper.updateById(row);
            }
        }
        for (Long locationId : locationIds)
        {
            ScmSupplierSupplyQualificationReceive existing = existingMap.get(locationId);
            if (existing != null)
            {
                existing.setIsCurrent(1);
                existing.setEffectiveAt(now);
                existing.setExpireAt(expireAt);
                receiveMapper.updateById(existing);
            }
            else
            {
                ScmSupplierSupplyQualificationReceive row = new ScmSupplierSupplyQualificationReceive();
                row.setId(IdWorker.getId());
                row.setSupplyQualificationId(qualificationId);
                row.setReceiveLocationId(locationId);
                row.setIsCurrent(1);
                row.setEffectiveAt(now);
                row.setExpireAt(expireAt);
                row.setCreatedAt(now);
                receiveMapper.insert(row);
            }
        }
    }

    private void syncShippings(Long qualificationId, List<ShippingSiteSnapshot> shippingSites,
            LocalDateTime expireAt, LocalDateTime now)
    {
        List<ScmSupplierSupplyShipping> existingList = safeList(
                shippingMapper.selectByQualificationId(qualificationId));
        Map<Long, ScmSupplierSupplyShipping> existingMap = existingList.stream()
                .filter(row -> row.getSupplierSiteId() != null)
                .collect(Collectors.toMap(ScmSupplierSupplyShipping::getSupplierSiteId,
                        Function.identity(), (a, b) -> a));
        Set<Long> desiredIds = shippingSites.stream().map(ShippingSiteSnapshot::supplierSiteId)
                .collect(Collectors.toSet());
        for (ScmSupplierSupplyShipping row : existingList)
        {
            if (ScmSupplierSupplyConstants.SHIPPING_STATUS_ACTIVE.equals(row.getShippingStatus())
                    && !desiredIds.contains(row.getSupplierSiteId()))
            {
                row.setShippingStatus(ScmSupplierSupplyConstants.SHIPPING_STATUS_INACTIVE);
                row.setExpireAt(now);
                shippingMapper.updateById(row);
            }
        }
        for (ShippingSiteSnapshot site : shippingSites)
        {
            int isPrimary = site.isPrimary() == null ? 0 : site.isPrimary();
            ScmSupplierSupplyShipping existing = existingMap.get(site.supplierSiteId());
            if (existing != null)
            {
                existing.setShippingStatus(ScmSupplierSupplyConstants.SHIPPING_STATUS_ACTIVE);
                existing.setIsPrimary(isPrimary);
                existing.setEffectiveAt(now);
                existing.setExpireAt(expireAt);
                shippingMapper.updateById(existing);
            }
            else
            {
                ScmSupplierSupplyShipping row = new ScmSupplierSupplyShipping();
                row.setId(IdWorker.getId());
                row.setSupplyQualificationId(qualificationId);
                row.setSupplierSiteId(site.supplierSiteId());
                row.setShippingStatus(ScmSupplierSupplyConstants.SHIPPING_STATUS_ACTIVE);
                row.setIsPrimary(isPrimary);
                row.setEffectiveAt(now);
                row.setExpireAt(expireAt);
                row.setCreatedAt(now);
                shippingMapper.insert(row);
            }
        }
    }

    private List<ReviewVO> reviewsOf(Long applyId)
    {
        return safeList(reviewMapper.selectByApplyId(applyId)).stream().map(ReviewVO::from).toList();
    }

    private List<ReviewVO> reviewsAfterReview(Long applyId,
            ScmSupplierSupplyQualificationReview savedReview)
    {
        List<ScmSupplierSupplyQualificationReview> existing = reviewMapper.selectByApplyId(applyId);
        if (existing == null || existing.isEmpty())
        {
            return List.of(ReviewVO.from(savedReview));
        }
        if (existing.stream().anyMatch(review -> Objects.equals(review.getId(), savedReview.getId())))
        {
            return existing.stream().map(ReviewVO::from).toList();
        }
        List<ScmSupplierSupplyQualificationReview> merged = new ArrayList<>(existing);
        merged.add(savedReview);
        return merged.stream().map(ReviewVO::from).toList();
    }

    private static <T> List<T> safeList(List<T> list)
    {
        return list == null ? List.of() : list;
    }

    private static void requireId(Long value, String label)
    {
        if (value == null || value <= 0)
        {
            throw new ServiceException(label + "不能为空");
        }
    }

    private static void requireOperator(Long operatorId)
    {
        if (operatorId == null)
        {
            throw new ServiceException("操作人不能为空");
        }
    }

    private static boolean violatesConstraint(DuplicateKeyException e, String constraintName)
    {
        Throwable cause = e.getMostSpecificCause();
        String message = cause == null ? null : cause.getMessage();
        if (message == null)
        {
            message = e.getMessage();
        }
        return message != null && message.contains(constraintName);
    }

    private record NormalizedApply(
            Long supplyQualificationId,
            Long supplierId,
            Long supplierMaterialId,
            Long materialId,
            Long sourceId,
            Long sourceRelId,
            Long sourceSiteId,
            String applyType,
            String applyReason,
            String receiveScopeType,
            List<Long> receiveLocationIds,
            List<ShippingSiteSnapshot> shippingSites,
            LocalDateTime expireAt)
    {
    }
}
