package com.bory.scm.supplier.source.service.impl;

import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.FLAG_YES;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.optionalOneOf;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.trimToNull;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.upperOrNull;
import static com.bory.scm.supplier.source.constants.ScmSupplierSourceConstants.COOPERATION_ACTIVE;
import static com.bory.scm.supplier.source.constants.ScmSupplierSourceConstants.COOPERATION_TERMINATED;
import static com.bory.scm.supplier.source.constants.ScmSupplierSourceConstants.RELATIONSHIP_ACTIVE;
import static com.bory.scm.supplier.source.constants.ScmSupplierSourceConstants.RELATIONSHIP_AUTHORIZED_DISTRIBUTION;
import static com.bory.scm.supplier.source.constants.ScmSupplierSourceConstants.RELATIONSHIP_CREATE_STATUSES;
import static com.bory.scm.supplier.source.constants.ScmSupplierSourceConstants.RELATIONSHIP_EXPIRED;
import static com.bory.scm.supplier.source.constants.ScmSupplierSourceConstants.RELATIONSHIP_PENDING;
import static com.bory.scm.supplier.source.constants.ScmSupplierSourceConstants.RELATIONSHIP_STATUSES;
import static com.bory.scm.supplier.source.constants.ScmSupplierSourceConstants.RELATIONSHIP_TERMINAL_STATUSES;
import static com.bory.scm.supplier.source.constants.ScmSupplierSourceConstants.RELATIONSHIP_TERMINATED;
import static com.bory.scm.supplier.source.constants.ScmSupplierSourceConstants.RELATIONSHIP_TYPES;
import static com.bory.scm.supplier.source.constants.ScmSupplierSourceConstants.VERIFICATION_STATUSES;
import static com.bory.scm.supplier.source.constants.ScmSupplierSourceConstants.VERIFICATION_UNVERIFIED;
import static com.bory.scm.supplier.source.constants.ScmSupplierSourceConstants.VERIFICATION_VERIFIED;
import static com.bory.scm.supplier.source.constants.ScmSupplierSourceConstants.canTransitionRelationship;
import static com.bory.scm.supplier.source.constants.ScmSupplierSourceConstants.canTransitionVerification;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.scm.supplier.master.domain.ScmSupplier;
import com.bory.scm.supplier.master.mapper.ScmSupplierMapper;
import com.bory.scm.supplier.source.domain.ScmSupplierSource;
import com.bory.scm.supplier.source.domain.ScmSupplierSourceRelation;
import com.bory.scm.supplier.source.dto.ScmSupplierSourceDtos;
import com.bory.scm.supplier.source.mapper.ScmSupplierSourceMapper;
import com.bory.scm.supplier.source.mapper.ScmSupplierSourceRelationMapper;
import com.bory.scm.supplier.source.service.IScmSupplierSourceRelationService;
import com.bory.scm.supplier.source.vo.ScmSupplierSourceVOs.RelationVO;

@Service
public class ScmSupplierSourceRelationServiceImpl implements IScmSupplierSourceRelationService
{
    private final ScmSupplierMapper supplierMapper;
    private final ScmSupplierSourceMapper sourceMapper;
    private final ScmSupplierSourceRelationMapper relationMapper;

    public ScmSupplierSourceRelationServiceImpl(ScmSupplierMapper supplierMapper,
            ScmSupplierSourceMapper sourceMapper,
            ScmSupplierSourceRelationMapper relationMapper)
    {
        this.supplierMapper = supplierMapper;
        this.sourceMapper = sourceMapper;
        this.relationMapper = relationMapper;
    }

    @Override
    public List<RelationVO> list(ScmSupplierSourceDtos.RelationQuery query)
    {
        ScmSupplierSourceDtos.RelationQuery q = query == null ? new ScmSupplierSourceDtos.RelationQuery() : query;
        if (q.getSupplierId() == null && q.getSourceId() == null)
        {
            throw new ServiceException("供应商ID或生产来源ID不能为空");
        }
        String relationshipType = optionalOneOf(upperOrNull(q.getRelationshipType()),
                RELATIONSHIP_TYPES, "合作关系类型");
        String relationshipStatus = optionalOneOf(upperOrNull(q.getRelationshipStatus()),
                RELATIONSHIP_STATUSES, "关系状态");
        String verificationStatus = optionalOneOf(upperOrNull(q.getVerificationStatus()),
                VERIFICATION_STATUSES, "验证状态");
        if (q.getSupplierId() != null && supplierMapper.selectById(q.getSupplierId()) == null)
        {
            throw new ServiceException("供应商不存在或已清理", HttpStatus.NOT_FOUND);
        }
        if (q.getSourceId() != null && sourceMapper.selectById(q.getSourceId()) == null)
        {
            throw new ServiceException("生产来源主体不存在", HttpStatus.NOT_FOUND);
        }
        LambdaQueryWrapper<ScmSupplierSourceRelation> wrapper = new LambdaQueryWrapper<>();
        if (q.getSupplierId() != null)
        {
            wrapper.eq(ScmSupplierSourceRelation::getSupplierId, q.getSupplierId());
        }
        if (q.getSourceId() != null)
        {
            wrapper.eq(ScmSupplierSourceRelation::getSourceId, q.getSourceId());
        }
        if (relationshipType != null)
        {
            wrapper.eq(ScmSupplierSourceRelation::getRelationshipType, relationshipType);
        }
        if (relationshipStatus != null)
        {
            wrapper.eq(ScmSupplierSourceRelation::getRelationshipStatus, relationshipStatus);
        }
        if (verificationStatus != null)
        {
            wrapper.eq(ScmSupplierSourceRelation::getVerificationStatus, verificationStatus);
        }
        if (!Boolean.TRUE.equals(q.getIncludeHistory()))
        {
            wrapper.eq(ScmSupplierSourceRelation::getIsCurrent, FLAG_YES);
        }
        wrapper.orderByDesc(ScmSupplierSourceRelation::getIsCurrent)
                .orderByDesc(ScmSupplierSourceRelation::getEffectiveAt)
                .orderByDesc(ScmSupplierSourceRelation::getId);
        List<ScmSupplierSourceRelation> rows = relationMapper.selectList(wrapper);
        return rows == null ? List.of() : rows.stream().map(RelationVO::from).toList();
    }

    @Override
    public RelationVO detail(Long relId)
    {
        return RelationVO.from(requireRelation(relId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RelationVO create(ScmSupplierSourceDtos.RelationSaveRequest request, Long operatorId)
    {
        requireOperator(operatorId);
        if (request == null)
        {
            throw new ServiceException("生产来源关系信息不能为空");
        }
        if (request.supplierId() == null)
        {
            throw new ServiceException("供应商ID不能为空");
        }
        if (request.sourceId() == null)
        {
            throw new ServiceException("生产来源主体ID不能为空");
        }
        String relationshipType = optionalOneOf(upperOrNull(request.relationshipType()),
                RELATIONSHIP_TYPES, "合作关系类型");
        if (relationshipType == null)
        {
            throw new ServiceException("合作关系类型取值不合法：null");
        }
        ScmSupplier supplier = supplierMapper.selectByIdForUpdate(request.supplierId());
        if (supplier == null)
        {
            throw new ServiceException("供应商不存在或已清理", HttpStatus.NOT_FOUND);
        }
        if (COOPERATION_TERMINATED.equals(supplier.getCooperationStatus()))
        {
            throw new ServiceException("供应商已终止合作，不能建立生产来源关系");
        }
        ScmSupplierSource source = sourceMapper.selectByIdForUpdate(request.sourceId());
        if (source == null)
        {
            throw new ServiceException("生产来源主体不存在", HttpStatus.NOT_FOUND);
        }
        if (COOPERATION_TERMINATED.equals(source.getCooperationStatus()))
        {
            throw new ServiceException("生产来源主体已终止合作，不能建立生产来源关系");
        }
        String requestedStatus = optionalOneOf(upperOrNull(request.relationshipStatus()),
                RELATIONSHIP_STATUSES, "关系状态");
        String relationshipStatus = requestedStatus == null ? RELATIONSHIP_PENDING : requestedStatus;
        if (!RELATIONSHIP_CREATE_STATUSES.contains(relationshipStatus))
        {
            throw new ServiceException("新建生产来源关系状态只能是待生效或生效");
        }
        String requestedVerification = optionalOneOf(upperOrNull(request.verificationStatus()),
                VERIFICATION_STATUSES, "验证状态");
        String verificationStatus = requestedVerification == null ? VERIFICATION_UNVERIFIED : requestedVerification;
        String authorizationNo = trimToNull(request.authorizationNo());
        Long authorizationFileId = request.authorizationFileId();
        if (authorizationFileId != null && authorizationFileId <= 0)
        {
            throw new ServiceException("授权文件ID必须大于0");
        }
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime effectiveAt = request.effectiveAt() == null ? now : request.effectiveAt();
        LocalDateTime expireAt = request.expireAt();
        validateExpireAt(effectiveAt, expireAt);
        if (RELATIONSHIP_ACTIVE.equals(relationshipStatus))
        {
            validateActivation(supplier, source, relationshipType, verificationStatus,
                    authorizationNo, authorizationFileId);
        }
        List<ScmSupplierSourceRelation> currentRows = relationMapper.selectList(
                new LambdaQueryWrapper<ScmSupplierSourceRelation>()
                        .eq(ScmSupplierSourceRelation::getSupplierId, supplier.getId())
                        .eq(ScmSupplierSourceRelation::getSourceId, source.getId())
                        .eq(ScmSupplierSourceRelation::getRelationshipType, relationshipType)
                        .eq(ScmSupplierSourceRelation::getIsCurrent, FLAG_YES));
        if (currentRows != null && !currentRows.isEmpty())
        {
            ScmSupplierSourceRelation current = currentRows.get(0);
            if (current == null || !RELATIONSHIP_TERMINAL_STATUSES.contains(current.getRelationshipStatus()))
            {
                throw new ServiceException("当前已存在相同类型的有效生产来源关系", HttpStatus.CONFLICT);
            }
            int archived = relationMapper.expireCurrentById(current.getId(), now);
            if (archived != 1)
            {
                throw new ServiceException("当前生产来源关系已被他人修改，请刷新后重试", HttpStatus.CONFLICT);
            }
        }
        Integer maxVersion = relationMapper.selectMaxVersionNo(supplier.getId(), source.getId(), relationshipType);
        int versionNo = (maxVersion == null ? 0 : maxVersion) + 1;
        ScmSupplierSourceRelation relation = new ScmSupplierSourceRelation();
        relation.setId(IdWorker.getId());
        relation.setSupplierId(supplier.getId());
        relation.setSourceId(source.getId());
        relation.setRelationshipType(relationshipType);
        relation.setAuthorizationNo(authorizationNo);
        relation.setAuthorizationFileId(authorizationFileId);
        relation.setVerificationStatus(verificationStatus);
        relation.setRelationshipStatus(relationshipStatus);
        relation.setEffectiveAt(effectiveAt);
        relation.setExpireAt(expireAt);
        relation.setIsCurrent(FLAG_YES);
        relation.setVersionNo(versionNo);
        relation.setCreatedAt(now);
        try
        {
            relationMapper.insert(relation);
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("生产来源关系版本或当前关系冲突，请刷新后重试", HttpStatus.CONFLICT);
        }
        return RelationVO.from(relation);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RelationVO update(Long relId, ScmSupplierSourceDtos.RelationSaveRequest request, Long operatorId)
    {
        requireOperator(operatorId);
        if (relId == null)
        {
            throw new ServiceException("生产来源关系ID不能为空");
        }
        if (request == null)
        {
            throw new ServiceException("生产来源关系信息不能为空");
        }
        ScmSupplierSourceRelation existing = relationMapper.selectById(relId);
        if (existing == null)
        {
            throw new ServiceException("生产来源关系不存在", HttpStatus.NOT_FOUND);
        }
        if (!Integer.valueOf(FLAG_YES).equals(existing.getIsCurrent()))
        {
            throw new ServiceException("历史生产来源关系版本不允许修改", HttpStatus.CONFLICT);
        }
        if (request.supplierId() != null && !request.supplierId().equals(existing.getSupplierId()))
        {
            throw new ServiceException("生产来源关系归属不可变更");
        }
        if (request.sourceId() != null && !request.sourceId().equals(existing.getSourceId()))
        {
            throw new ServiceException("生产来源关系归属不可变更");
        }
        if (request.relationshipType() != null
                && !upperOrNull(request.relationshipType()).equals(existing.getRelationshipType()))
        {
            throw new ServiceException("生产来源关系归属不可变更");
        }
        if (RELATIONSHIP_TERMINAL_STATUSES.contains(existing.getRelationshipStatus()))
        {
            throw new ServiceException("已终止或失效的生产来源关系不允许修改", HttpStatus.CONFLICT);
        }
        ScmSupplier supplier = supplierMapper.selectByIdForUpdate(existing.getSupplierId());
        if (supplier == null)
        {
            throw new ServiceException("供应商不存在或已清理", HttpStatus.NOT_FOUND);
        }
        ScmSupplierSource source = sourceMapper.selectByIdForUpdate(existing.getSourceId());
        if (source == null)
        {
            throw new ServiceException("生产来源主体不存在", HttpStatus.NOT_FOUND);
        }
        ScmSupplierSourceRelation locked = relationMapper.selectByIdForUpdate(relId);
        if (locked == null)
        {
            throw new ServiceException("生产来源关系不存在", HttpStatus.NOT_FOUND);
        }
        existing = locked;
        OptimisticLockUtils.requireVersion(request.versionNo(), "生产来源关系");
        if (!Objects.equals(existing.getVersionNo(), request.versionNo()))
        {
            throw new ServiceException("生产来源关系已被他人修改，请刷新后重试", HttpStatus.CONFLICT);
        }
        String requestedStatus = optionalOneOf(upperOrNull(request.relationshipStatus()),
                RELATIONSHIP_STATUSES, "关系状态");
        String currentStatus = existing.getRelationshipStatus();
        String newStatus = requestedStatus == null ? currentStatus : requestedStatus;
        if (!Objects.equals(currentStatus, newStatus) && !canTransitionRelationship(currentStatus, newStatus))
        {
            throw new ServiceException("生产来源关系状态不允许从" + currentStatus + "变更为" + newStatus,
                    HttpStatus.CONFLICT);
        }
        String requestedVerification = optionalOneOf(upperOrNull(request.verificationStatus()),
                VERIFICATION_STATUSES, "验证状态");
        String currentVerification = existing.getVerificationStatus();
        String newVerification = requestedVerification == null ? currentVerification : requestedVerification;
        if (!Objects.equals(currentVerification, newVerification)
                && !canTransitionVerification(currentVerification, newVerification))
        {
            throw new ServiceException("关系验证状态不允许从" + currentVerification + "变更为"
                    + newVerification, HttpStatus.CONFLICT);
        }
        if (COOPERATION_TERMINATED.equals(supplier.getCooperationStatus())
                && !RELATIONSHIP_TERMINATED.equals(newStatus))
        {
            throw new ServiceException("供应商已终止合作，生产来源关系仅允许终止");
        }
        if (COOPERATION_TERMINATED.equals(source.getCooperationStatus())
                && !RELATIONSHIP_TERMINATED.equals(newStatus))
        {
            throw new ServiceException("生产来源主体已终止合作，生产来源关系仅允许终止");
        }
        String authorizationNo = request.authorizationNo() != null
                ? trimToNull(request.authorizationNo()) : existing.getAuthorizationNo();
        Long authorizationFileId = request.authorizationFileId() != null
                ? request.authorizationFileId() : existing.getAuthorizationFileId();
        if (authorizationFileId != null && authorizationFileId <= 0)
        {
            throw new ServiceException("授权文件ID必须大于0");
        }
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime effectiveAt = request.effectiveAt() == null ? now : request.effectiveAt();
        LocalDateTime expireAt = request.expireAt();
        if (expireAt == null)
        {
            expireAt = RELATIONSHIP_TERMINAL_STATUSES.contains(newStatus) ? now : existing.getExpireAt();
        }
        if (request.expireAt() != null || !RELATIONSHIP_TERMINAL_STATUSES.contains(newStatus))
        {
            validateExpireAt(effectiveAt, expireAt);
        }
        if (RELATIONSHIP_ACTIVE.equals(newStatus))
        {
            validateActivation(supplier, source, existing.getRelationshipType(), newVerification,
                    authorizationNo, authorizationFileId);
        }
        int archived = relationMapper.expireCurrentById(existing.getId(), now);
        if (archived != 1)
        {
            throw new ServiceException("生产来源关系已被他人修改，请刷新后重试", HttpStatus.CONFLICT);
        }
        int baseVersion = existing.getVersionNo() == null ? 1 : existing.getVersionNo();
        ScmSupplierSourceRelation next = new ScmSupplierSourceRelation();
        next.setId(IdWorker.getId());
        next.setSupplierId(existing.getSupplierId());
        next.setSourceId(existing.getSourceId());
        next.setRelationshipType(existing.getRelationshipType());
        next.setAuthorizationNo(authorizationNo);
        next.setAuthorizationFileId(authorizationFileId);
        next.setVerificationStatus(newVerification);
        next.setRelationshipStatus(newStatus);
        next.setEffectiveAt(effectiveAt);
        next.setExpireAt(expireAt);
        next.setIsCurrent(FLAG_YES);
        next.setVersionNo(baseVersion + 1);
        next.setCreatedAt(now);
        try
        {
            relationMapper.insert(next);
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("生产来源关系版本冲突，请刷新后重试", HttpStatus.CONFLICT);
        }
        return RelationVO.from(next);
    }

    @Override
    public List<RelationVO> listHistory(Long relId)
    {
        ScmSupplierSourceRelation relation = requireRelation(relId);
        List<ScmSupplierSourceRelation> rows = relationMapper.selectList(
                new LambdaQueryWrapper<ScmSupplierSourceRelation>()
                        .eq(ScmSupplierSourceRelation::getSupplierId, relation.getSupplierId())
                        .eq(ScmSupplierSourceRelation::getSourceId, relation.getSourceId())
                        .eq(ScmSupplierSourceRelation::getRelationshipType, relation.getRelationshipType())
                        .orderByDesc(ScmSupplierSourceRelation::getVersionNo)
                        .orderByDesc(ScmSupplierSourceRelation::getId));
        return rows == null ? List.of() : rows.stream().map(RelationVO::from).toList();
    }

    private ScmSupplierSourceRelation requireRelation(Long relId)
    {
        if (relId == null)
        {
            throw new ServiceException("生产来源关系ID不能为空");
        }
        ScmSupplierSourceRelation relation = relationMapper.selectById(relId);
        if (relation == null)
        {
            throw new ServiceException("生产来源关系不存在", HttpStatus.NOT_FOUND);
        }
        return relation;
    }

    private static void requireOperator(Long operatorId)
    {
        if (operatorId == null)
        {
            throw new ServiceException("操作人不能为空");
        }
    }

    private static void validateExpireAt(LocalDateTime effectiveAt, LocalDateTime expireAt)
    {
        if (expireAt != null && !expireAt.isAfter(effectiveAt))
        {
            throw new ServiceException("失效时间必须晚于生效时间");
        }
    }

    private static void validateActivation(ScmSupplier supplier, ScmSupplierSource source,
            String relationshipType, String verificationStatus, String authorizationNo, Long authorizationFileId)
    {
        if (!VERIFICATION_VERIFIED.equals(verificationStatus))
        {
            throw new ServiceException("关系验证通过后才能生效");
        }
        if (!VERIFICATION_VERIFIED.equals(source.getVerificationStatus()))
        {
            throw new ServiceException("生产来源主体未验证通过，不能生效供应关系");
        }
        if (!COOPERATION_ACTIVE.equals(source.getCooperationStatus()))
        {
            throw new ServiceException("生产来源主体合作未生效，不能生效供应关系");
        }
        if (!COOPERATION_ACTIVE.equals(supplier.getCooperationStatus()))
        {
            throw new ServiceException("供应商合作关系未生效，不能生效生产来源关系");
        }
        if (RELATIONSHIP_AUTHORIZED_DISTRIBUTION.equals(relationshipType)
                && (authorizationNo == null || authorizationFileId == null))
        {
            throw new ServiceException("授权经销关系生效必须填写授权编号和授权文件");
        }
    }
}
