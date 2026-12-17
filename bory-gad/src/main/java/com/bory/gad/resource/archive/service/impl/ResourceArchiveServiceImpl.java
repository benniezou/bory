package com.bory.gad.resource.archive.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.resource.archive.constants.ResourceArchiveConstants;
import com.bory.gad.resource.archive.domain.ResourceArchive;
import com.bory.gad.resource.archive.domain.ResourceAttributeValue;
import com.bory.gad.resource.archive.domain.ResourceBatch;
import com.bory.gad.resource.archive.domain.ResourceLocationHistory;
import com.bory.gad.resource.archive.domain.ResourceOwnership;
import com.bory.gad.resource.archive.domain.ResourceSource;
import com.bory.gad.resource.archive.domain.ResourceStatusHistory;
import com.bory.gad.resource.archive.domain.ResourceVersion;
import com.bory.gad.resource.archive.dto.ResourceArchiveQuery;
import com.bory.gad.resource.archive.dto.ResourceArchiveUpsertRequest;
import com.bory.gad.resource.archive.dto.ResourceLocationChangeRequest;
import com.bory.gad.resource.archive.dto.ResourceOwnershipChangeRequest;
import com.bory.gad.resource.archive.dto.ResourceStatusChangeRequest;
import com.bory.gad.resource.archive.mapper.ResourceArchiveMapper;
import com.bory.gad.resource.archive.mapper.ResourceAttributeValueMapper;
import com.bory.gad.resource.archive.mapper.ResourceBatchMapper;
import com.bory.gad.resource.archive.mapper.ResourceLocationHistoryMapper;
import com.bory.gad.resource.archive.mapper.ResourceOwnershipMapper;
import com.bory.gad.resource.archive.mapper.ResourceSourceMapper;
import com.bory.gad.resource.archive.mapper.ResourceStatusHistoryMapper;
import com.bory.gad.resource.archive.mapper.ResourceVersionMapper;
import com.bory.gad.resource.archive.service.IResourceArchiveService;
import com.bory.gad.resource.archive.vo.ResourceArchiveDetailVO;
import com.bory.gad.resource.archive.vo.ResourceArchiveVO;
import com.bory.gad.resource.archive.vo.ResourceAttributeValueVO;
import com.bory.gad.resource.archive.vo.ResourceLocationHistoryVO;
import com.bory.gad.resource.archive.vo.ResourceOwnershipVO;
import com.bory.gad.resource.archive.vo.ResourceSourceVO;
import com.bory.gad.resource.archive.vo.ResourceStatusHistoryVO;
import com.bory.gad.resource.archive.vo.ResourceVersionVO;
import com.bory.gad.resource.category.constants.ResourceCategoryConstants;
import com.bory.gad.resource.category.domain.ResourceCategory;
import com.bory.gad.resource.category.mapper.ResourceCategoryMapper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 办公资源档案编排（gad_resource 及动态属性/版本/状态/来源/地点/归属历史）。
 *
 * <p>建档仅生成 DRAFT 草稿且不占用资源编码；建档确认时才通过统一编码引擎发放永久编码（GAD-RS-xxxxxx）
 * 并写 CREATE 版本快照、状态历史与批次初始行。修改仅限草稿；状态/地点/归属变更均以 CAS 推进版本号，
 * 历史记录只追加不覆盖。
 */
@Service
public class ResourceArchiveServiceImpl implements IResourceArchiveService {

    private static final String BIZ = ResourceArchiveTxService.BIZ;

    private final ResourceArchiveTxService txService;

    private final ResourceArchiveMapper archiveMapper;

    private final ResourceBatchMapper batchMapper;

    private final ResourceAttributeValueMapper attributeValueMapper;

    private final ResourceVersionMapper versionMapper;

    private final ResourceStatusHistoryMapper statusHistoryMapper;

    private final ResourceSourceMapper sourceMapper;

    private final ResourceLocationHistoryMapper locationHistoryMapper;

    private final ResourceOwnershipMapper ownershipMapper;

    private final ResourceCategoryMapper categoryMapper;

    private final BusinessNumberGenerator numberGenerator;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public ResourceArchiveServiceImpl(ResourceArchiveTxService txService,
                                      ResourceArchiveMapper archiveMapper,
                                      ResourceBatchMapper batchMapper,
                                      ResourceAttributeValueMapper attributeValueMapper,
                                      ResourceVersionMapper versionMapper,
                                      ResourceStatusHistoryMapper statusHistoryMapper,
                                      ResourceSourceMapper sourceMapper,
                                      ResourceLocationHistoryMapper locationHistoryMapper,
                                      ResourceOwnershipMapper ownershipMapper,
                                      ResourceCategoryMapper categoryMapper,
                                      BusinessNumberGenerator numberGenerator,
                                      IdempotencyGuard idempotencyGuard,
                                      CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.archiveMapper = archiveMapper;
        this.batchMapper = batchMapper;
        this.attributeValueMapper = attributeValueMapper;
        this.versionMapper = versionMapper;
        this.statusHistoryMapper = statusHistoryMapper;
        this.sourceMapper = sourceMapper;
        this.locationHistoryMapper = locationHistoryMapper;
        this.ownershipMapper = ownershipMapper;
        this.categoryMapper = categoryMapper;
        this.numberGenerator = numberGenerator;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<ResourceArchiveVO> page(ResourceArchiveQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = ArchiveSupport.requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<ResourceArchive> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<ResourceArchive>lambdaQuery()
                .eq(ResourceArchive::getCompanyId, companyId)
                .eq(query.getCategoryId() != null, ResourceArchive::getCategoryId, query.getCategoryId())
                .eq(StringUtils.hasText(query.getManagementMode()), ResourceArchive::getManagementMode,
                        ArchiveSupport.upperOrNull(query.getManagementMode()))
                .eq(StringUtils.hasText(query.getStatus()), ResourceArchive::getStatus,
                        ArchiveSupport.upperOrNull(query.getStatus()))
                .eq(StringUtils.hasText(query.getOwnershipStatus()), ResourceArchive::getOwnershipStatus,
                        ArchiveSupport.upperOrNull(query.getOwnershipStatus()))
                .orderByDesc(ResourceArchive::getCreatedAt)
                .orderByDesc(ResourceArchive::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(ResourceArchive::getResourceCode, kw)
                    .or().like(ResourceArchive::getResourceName, kw)
                    .or().like(ResourceArchive::getSerialNo, kw));
        }
        IPage<ResourceArchive> source = archiveMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<ResourceArchiveVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public ResourceArchiveDetailVO detail(Long companyId, Long id) {
        ResourceArchive resource = requireAccessible(companyId, id, false);
        ResourceArchiveDetailVO vo = new ResourceArchiveDetailVO();
        fillVO(vo, resource);
        List<ResourceAttributeValue> attributes = attributeValueMapper.selectList(
                Wrappers.<ResourceAttributeValue>lambdaQuery()
                        .eq(ResourceAttributeValue::getResourceId, resource.getId())
                        .orderByAsc(ResourceAttributeValue::getId));
        vo.setAttributeValues(attributes == null ? new ArrayList<>()
                : attributes.stream().map(this::toAttributeValueVO).collect(Collectors.toList()));
        List<ResourceSource> sources = sourceMapper.selectList(
                Wrappers.<ResourceSource>lambdaQuery()
                        .eq(ResourceSource::getResourceId, resource.getId())
                        .orderByDesc(ResourceSource::getCreatedAt)
                        .orderByDesc(ResourceSource::getId));
        vo.setSources(sources == null ? new ArrayList<>()
                : sources.stream().map(this::toSourceVO).collect(Collectors.toList()));
        List<ResourceOwnership> ownerships = ownershipMapper.selectList(
                Wrappers.<ResourceOwnership>lambdaQuery()
                        .eq(ResourceOwnership::getResourceId, resource.getId())
                        .orderByDesc(ResourceOwnership::getIsCurrent)
                        .orderByDesc(ResourceOwnership::getValidFrom)
                        .orderByDesc(ResourceOwnership::getId));
        vo.setOwnerships(ownerships == null ? new ArrayList<>()
                : ownerships.stream().map(this::toOwnershipVO).collect(Collectors.toList()));
        return vo;
    }

    @Override
    public List<ResourceVersionVO> versions(Long companyId, Long id) {
        ResourceArchive resource = requireAccessible(companyId, id, false);
        List<ResourceVersion> rows = versionMapper.selectList(
                Wrappers.<ResourceVersion>lambdaQuery()
                        .eq(ResourceVersion::getResourceId, resource.getId())
                        .orderByDesc(ResourceVersion::getVersionNo));
        return rows == null ? new ArrayList<>()
                : rows.stream().map(this::toVersionVO).collect(Collectors.toList());
    }

    @Override
    public List<ResourceStatusHistoryVO> statusHistory(Long companyId, Long id) {
        ResourceArchive resource = requireAccessible(companyId, id, false);
        List<ResourceStatusHistory> rows = statusHistoryMapper.selectList(
                Wrappers.<ResourceStatusHistory>lambdaQuery()
                        .eq(ResourceStatusHistory::getResourceId, resource.getId())
                        .orderByDesc(ResourceStatusHistory::getOperatedAt)
                        .orderByDesc(ResourceStatusHistory::getId));
        return rows == null ? new ArrayList<>()
                : rows.stream().map(this::toStatusHistoryVO).collect(Collectors.toList());
    }

    @Override
    public List<ResourceSourceVO> sources(Long companyId, Long id) {
        ResourceArchive resource = requireAccessible(companyId, id, false);
        List<ResourceSource> rows = sourceMapper.selectList(
                Wrappers.<ResourceSource>lambdaQuery()
                        .eq(ResourceSource::getResourceId, resource.getId())
                        .orderByDesc(ResourceSource::getCreatedAt)
                        .orderByDesc(ResourceSource::getId));
        return rows == null ? new ArrayList<>()
                : rows.stream().map(this::toSourceVO).collect(Collectors.toList());
    }

    @Override
    public List<ResourceLocationHistoryVO> locationHistory(Long companyId, Long id) {
        ResourceArchive resource = requireAccessible(companyId, id, false);
        List<ResourceLocationHistory> rows = locationHistoryMapper.selectList(
                Wrappers.<ResourceLocationHistory>lambdaQuery()
                        .eq(ResourceLocationHistory::getResourceId, resource.getId())
                        .orderByDesc(ResourceLocationHistory::getEffectiveAt)
                        .orderByDesc(ResourceLocationHistory::getId));
        return rows == null ? new ArrayList<>()
                : rows.stream().map(this::toLocationHistoryVO).collect(Collectors.toList());
    }

    @Override
    public List<ResourceOwnershipVO> ownership(Long companyId, Long id) {
        ResourceArchive resource = requireAccessible(companyId, id, false);
        List<ResourceOwnership> rows = ownershipMapper.selectList(
                Wrappers.<ResourceOwnership>lambdaQuery()
                        .eq(ResourceOwnership::getResourceId, resource.getId())
                        .orderByDesc(ResourceOwnership::getIsCurrent)
                        .orderByDesc(ResourceOwnership::getValidFrom)
                        .orderByDesc(ResourceOwnership::getId));
        return rows == null ? new ArrayList<>()
                : rows.stream().map(this::toOwnershipVO).collect(Collectors.toList());
    }

    // ------------------------------------------------------------ 建档 / 修改 / 确认

    @Override
    public String create(ResourceArchiveUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = ArchiveSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        rejectManualResourceCode(request.getResourceCode());
        ResourceArchive resource = buildBusinessFields(request);
        List<ResourceAttributeValue> attributes = ArchiveSupport.normalizeAttributes(request.getAttributeValues());
        List<ResourceSource> sources = ArchiveSupport.normalizeSources(request.getSources(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, ResourceArchiveConstants.ACTION_CREATE,
                ArchiveSupport.str(companyId), resourceFingerprint(resource),
                ArchiveSupport.attributesFingerprint(attributes), ArchiveSupport.sourcesFingerprint(sources)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        requireActiveCategory(companyId, resource.getCategoryId(), resource.getManagementMode());
        resource.setCompanyId(companyId);
        resource.setResourceCode(null);
        resource.setStatus(ResourceArchiveConstants.STATUS_DRAFT);
        resource.setOwnershipStatus(ResourceArchiveConstants.OWNERSHIP_STATUS_UNASSIGNED);
        resource.setVersionNo(1);
        return String.valueOf(txService.create(resource, attributes, sources, operator, key, fingerprint));
    }

    @Override
    public void update(ResourceArchiveUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long id = ValueFormats.requireId(request.getId(), "资源ID");
        Long companyId = ArchiveSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        rejectManualResourceCode(request.getResourceCode());
        ResourceArchive patch = buildBusinessFields(request);
        boolean replaceAttributes = request.getAttributeValues() != null;
        List<ResourceAttributeValue> attributes = replaceAttributes
                ? ArchiveSupport.normalizeAttributes(request.getAttributeValues()) : null;
        String key = idempotencyGuard.requireKey(rawKey);
        String attrsFp = replaceAttributes ? ArchiveSupport.attributesFingerprint(attributes) : "NULL";
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, ResourceArchiveConstants.ACTION_UPDATE,
                ArchiveSupport.str(id), ArchiveSupport.str(companyId), resourceFingerprint(patch), attrsFp));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceArchive current = requireAccessible(companyId, id, true);
        if (!ResourceArchiveConstants.STATUS_DRAFT.equals(current.getStatus())) {
            throw new ServiceException("仅草稿状态的资源档案允许修改，当前状态：" + current.getStatus());
        }
        requireActiveCategory(companyId, patch.getCategoryId(), patch.getManagementMode());
        patch.setId(current.getId());
        patch.setUpdatedBy(operator.getOperatorId());
        txService.updateDraft(current, patch, attributes, replaceAttributes, operator, key, fingerprint);
    }

    @Override
    public void confirm(Long companyId, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = ArchiveSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long resourceId = ValueFormats.requireId(id, "资源ID");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, ResourceArchiveConstants.ACTION_CONFIRM,
                ArchiveSupport.str(resolvedCompanyId), ArchiveSupport.str(resourceId)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceArchive current = requireAccessible(resolvedCompanyId, resourceId, true);
        if (!ResourceArchiveConstants.STATUS_DRAFT.equals(current.getStatus())) {
            throw new ServiceException("仅草稿状态的资源档案允许建档确认，当前状态：" + current.getStatus());
        }
        String resourceCode = numberGenerator.next(ResourceArchiveConstants.NUMBER_RESOURCE, null);
        if (!StringUtils.hasText(resourceCode)) {
            throw new ServiceException("资源编码生成失败");
        }
        LocalDateTime now = LocalDateTime.now();
        List<ResourceAttributeValue> attributes = attributeValueMapper.selectList(
                Wrappers.<ResourceAttributeValue>lambdaQuery()
                        .eq(ResourceAttributeValue::getResourceId, current.getId())
                        .orderByAsc(ResourceAttributeValue::getId));
        ResourceArchive after = ArchiveSupport.copyForSnapshot(current);
        after.setResourceCode(resourceCode);
        after.setStatus(ResourceArchiveConstants.STATUS_AVAILABLE);
        after.setVersionNo(1);
        ResourceVersion version = new ResourceVersion();
        version.setVersionNo(1);
        version.setBeforeSnapshot(null);
        version.setAfterSnapshot(ArchiveSupport.resourceSnapshot(after,
                attributes == null ? new ArrayList<>() : attributes));
        version.setChangeReason(ResourceArchiveConstants.DEFAULT_CONFIRM_REASON);
        version.setChangeType(ResourceArchiveConstants.CHANGE_TYPE_CREATE);
        version.setSubmitterId(operator.getOperatorId());
        version.setSubmittedAt(now);
        version.setEffectiveAt(now);
        ResourceStatusHistory statusHistory = new ResourceStatusHistory();
        statusHistory.setBeforeStatus(ResourceArchiveConstants.STATUS_DRAFT);
        statusHistory.setAfterStatus(ResourceArchiveConstants.STATUS_AVAILABLE);
        statusHistory.setChangeReason(ResourceArchiveConstants.DEFAULT_CONFIRM_REASON);
        statusHistory.setSourceType(ResourceArchiveConstants.SOURCE_TYPE_CONFIRM);
        statusHistory.setOperatorId(operator.getOperatorId());
        statusHistory.setOperatedAt(now);
        ResourceBatch initialBatch = null;
        if (ResourceArchiveConstants.MODE_BATCH.equals(current.getManagementMode())) {
            Long existing = batchMapper.selectCount(Wrappers.<ResourceBatch>lambdaQuery()
                    .eq(ResourceBatch::getResourceId, current.getId()));
            if (existing == null || existing == 0L) {
                initialBatch = ArchiveSupport.initialBatch(resourceCode, current.getQuantity(),
                        current.getUnitCode());
            }
        }
        txService.confirm(current, resourceCode, initialBatch, version, statusHistory,
                operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 状态变更

    @Override
    public void changeStatus(Long companyId, Long id, ResourceStatusChangeRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = ArchiveSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long resourceId = ValueFormats.requireId(id, "资源ID");
        String target = ArchiveSupport.normalizeRequired(
                ArchiveSupport.firstNonBlank(request.getTargetStatus(), request.getStatus()),
                ResourceArchiveConstants.RESOURCE_STATUSES, "目标状态");
        String reason = ValueFormats.requireText(
                ArchiveSupport.firstNonBlank(request.getChangeReason(), request.getReason()),
                "变更原因", ResourceArchiveConstants.REASON_MAX_LEN);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, ResourceArchiveConstants.ACTION_STATUS,
                ArchiveSupport.str(resolvedCompanyId), ArchiveSupport.str(resourceId), target, reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceArchive current = requireAccessible(resolvedCompanyId, resourceId, true);
        String from = current.getStatus();
        if (ResourceArchiveConstants.STATUS_DRAFT.equals(from)) {
            throw new ServiceException("草稿状态资源档案请使用建档确认");
        }
        if (ResourceArchiveConstants.TERMINAL_STATUSES.contains(from)) {
            throw new ServiceException("资源档案已处于终态 " + from + "，不允许变更状态");
        }
        if (target.equals(from)) {
            throw new ServiceException("资源档案状态不能从 " + from + " 变更为 " + target);
        }
        if (ResourceArchiveConstants.MANUAL_FORBIDDEN_TARGETS.contains(target)) {
            throw new ServiceException("目标状态 " + target + " 由分配/借用业务驱动，不允许手工变更");
        }
        if (!ResourceArchiveConstants.allowedTransitions(from).contains(target)) {
            throw new ServiceException("资源档案状态不允许从 " + from + " 变更为 " + target);
        }
        int newVersion = ValueFormats.nextVersion(current.getVersionNo());
        LocalDateTime now = LocalDateTime.now();
        ResourceArchive before = ArchiveSupport.copyForSnapshot(current);
        ResourceArchive after = ArchiveSupport.copyForSnapshot(current);
        after.setStatus(target);
        after.setVersionNo(newVersion);
        ResourceArchive patch = new ResourceArchive();
        patch.setId(current.getId());
        patch.setStatus(target);
        patch.setVersionNo(newVersion);
        patch.setUpdatedBy(operator.getOperatorId());
        ResourceVersion version = new ResourceVersion();
        version.setVersionNo(newVersion);
        version.setBeforeSnapshot(ArchiveSupport.resourceSnapshot(before, null));
        version.setAfterSnapshot(ArchiveSupport.resourceSnapshot(after, null));
        version.setChangeReason(reason);
        version.setChangeType(ResourceArchiveConstants.CHANGE_TYPE_UPDATE);
        version.setSubmitterId(operator.getOperatorId());
        version.setSubmittedAt(now);
        version.setEffectiveAt(now);
        ResourceStatusHistory statusHistory = new ResourceStatusHistory();
        statusHistory.setBeforeStatus(from);
        statusHistory.setAfterStatus(target);
        statusHistory.setChangeReason(reason);
        statusHistory.setSourceType(ResourceArchiveConstants.SOURCE_TYPE_STATUS);
        statusHistory.setOperatorId(operator.getOperatorId());
        statusHistory.setOperatedAt(now);
        txService.transition(current, patch, version, statusHistory,
                ResourceArchiveConstants.ACTION_STATUS, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 地点变更

    @Override
    public void changeLocation(Long companyId, Long id, ResourceLocationChangeRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = ArchiveSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long resourceId = ValueFormats.requireId(id, "资源ID");
        String locationRole = ArchiveSupport.normalizeRequired(request.getLocationRole(),
                ResourceArchiveConstants.LOCATION_ROLES, "地点角色");
        Long afterLocationId = ValueFormats.requireId(request.getAfterLocationId(), "新地点ID");
        String reason = ValueFormats.requireText(
                ArchiveSupport.firstNonBlank(request.getChangeReason(), request.getReason()),
                "变更原因", ResourceArchiveConstants.REASON_MAX_LEN);
        ArchiveSupport.checkOptionalId(request.getConfirmerId(), "确认人ID");
        LocalDateTime requestedEffectiveAt = request.getEffectiveAt();
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, ResourceArchiveConstants.ACTION_LOCATION,
                ArchiveSupport.str(resolvedCompanyId), ArchiveSupport.str(resourceId), locationRole,
                ArchiveSupport.str(afterLocationId), reason, ArchiveSupport.str(request.getConfirmerId()),
                ArchiveSupport.str(requestedEffectiveAt)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceArchive current = requireAccessible(resolvedCompanyId, resourceId, true);
        String status = current.getStatus();
        if (ResourceArchiveConstants.STATUS_DRAFT.equals(status)) {
            throw new ServiceException("草稿状态资源档案不允许变更地点");
        }
        if (ResourceArchiveConstants.TERMINAL_STATUSES.contains(status)) {
            throw new ServiceException("资源档案已处于终态 " + status + "，不允许变更地点");
        }
        Long beforeLocationId;
        if (ResourceArchiveConstants.LOCATION_ROLE_STORAGE.equals(locationRole)) {
            beforeLocationId = current.getCurrentLocationId();
        } else if (ResourceArchiveConstants.LOCATION_ROLE_USAGE.equals(locationRole)) {
            beforeLocationId = current.getCurrentUseLocationId();
        } else {
            beforeLocationId = null;
        }
        if (beforeLocationId != null && beforeLocationId.equals(afterLocationId)) {
            throw new ServiceException("新地点与当前地点相同，无需变更");
        }
        int newVersion = ValueFormats.nextVersion(current.getVersionNo());
        LocalDateTime now = LocalDateTime.now();
        ResourceArchive before = ArchiveSupport.copyForSnapshot(current);
        ResourceArchive after = ArchiveSupport.copyForSnapshot(current);
        after.setVersionNo(newVersion);
        if (ResourceArchiveConstants.LOCATION_ROLE_STORAGE.equals(locationRole)) {
            after.setCurrentLocationId(afterLocationId);
        } else if (ResourceArchiveConstants.LOCATION_ROLE_USAGE.equals(locationRole)) {
            after.setCurrentUseLocationId(afterLocationId);
        }
        ResourceArchive patch = new ResourceArchive();
        patch.setId(current.getId());
        patch.setVersionNo(newVersion);
        patch.setUpdatedBy(operator.getOperatorId());
        if (ResourceArchiveConstants.LOCATION_ROLE_STORAGE.equals(locationRole)) {
            patch.setCurrentLocationId(afterLocationId);
        } else if (ResourceArchiveConstants.LOCATION_ROLE_USAGE.equals(locationRole)) {
            patch.setCurrentUseLocationId(afterLocationId);
        }
        ResourceLocationHistory history = new ResourceLocationHistory();
        history.setLocationRole(locationRole);
        history.setBeforeLocationId(beforeLocationId);
        history.setAfterLocationId(afterLocationId);
        history.setChangeReason(reason);
        history.setOperatorId(operator.getOperatorId());
        history.setConfirmerId(request.getConfirmerId());
        if (request.getConfirmerId() != null) {
            history.setConfirmedAt(now);
        }
        history.setEffectiveAt(requestedEffectiveAt == null ? now : requestedEffectiveAt);
        ResourceVersion version = new ResourceVersion();
        version.setVersionNo(newVersion);
        version.setBeforeSnapshot(ArchiveSupport.resourceSnapshot(before, null));
        version.setAfterSnapshot(ArchiveSupport.resourceSnapshot(after, null));
        version.setChangeReason(reason);
        version.setChangeType(ResourceArchiveConstants.CHANGE_TYPE_UPDATE);
        version.setSubmitterId(operator.getOperatorId());
        version.setSubmittedAt(now);
        version.setEffectiveAt(now);
        txService.changeLocation(current, patch, history, version, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 归属变更

    @Override
    public void changeOwnership(Long companyId, Long id, ResourceOwnershipChangeRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = ArchiveSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long resourceId = ValueFormats.requireId(id, "资源ID");
        String relationType = ArchiveSupport.normalizeOptional(request.getRelationType(),
                ResourceArchiveConstants.RELATION_TYPES, "归属关系类型",
                ResourceArchiveConstants.RELATION_MANAGEMENT);
        String reason = ValueFormats.requireText(
                ArchiveSupport.firstNonBlank(request.getChangeReason(), request.getReason()),
                "变更原因", ResourceArchiveConstants.REASON_MAX_LEN);
        OwnerResolution owner = resolveOwnership(request);
        String sourceType = ValueFormats.trimToNull(request.getSourceType(),
                ResourceArchiveConstants.SOURCE_TYPE_MAX_LEN, "来源业务类型");
        if (sourceType != null) {
            sourceType = sourceType.toUpperCase();
        }
        ArchiveSupport.checkOptionalId(request.getSourceId(), "来源业务ID");
        LocalDateTime requestedValidFrom = request.getValidFrom();
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, ResourceArchiveConstants.ACTION_OWNERSHIP,
                ArchiveSupport.str(resolvedCompanyId), ArchiveSupport.str(resourceId), relationType,
                owner.ownerType, ArchiveSupport.str(owner.ownerId), ArchiveSupport.str(owner.deptId),
                ArchiveSupport.str(owner.employeeId), ArchiveSupport.str(owner.locationId), reason,
                ArchiveSupport.str(requestedValidFrom), ArchiveSupport.str(sourceType),
                ArchiveSupport.str(request.getSourceId())));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceArchive current = requireAccessible(resolvedCompanyId, resourceId, true);
        String status = current.getStatus();
        if (ResourceArchiveConstants.STATUS_DRAFT.equals(status)) {
            throw new ServiceException("草稿状态资源档案不允许变更归属");
        }
        if (ResourceArchiveConstants.TERMINAL_STATUSES.contains(status)) {
            throw new ServiceException("资源档案已处于终态 " + status + "，不允许变更归属");
        }
        int newVersion = ValueFormats.nextVersion(current.getVersionNo());
        LocalDateTime now = LocalDateTime.now();
        ResourceArchive before = ArchiveSupport.copyForSnapshot(current);
        ResourceArchive after = ArchiveSupport.copyForSnapshot(current);
        after.setOwnershipStatus(owner.ownershipStatus);
        after.setVersionNo(newVersion);
        ResourceArchive patch = new ResourceArchive();
        patch.setId(current.getId());
        patch.setOwnershipStatus(owner.ownershipStatus);
        patch.setVersionNo(newVersion);
        patch.setUpdatedBy(operator.getOperatorId());
        ResourceOwnership ownership = new ResourceOwnership();
        ownership.setRelationType(relationType);
        ownership.setOwnerType(owner.ownerType);
        ownership.setOwnerId(owner.ownerId);
        ownership.setDeptId(owner.deptId);
        ownership.setEmployeeId(owner.employeeId);
        ownership.setLocationId(owner.locationId);
        ownership.setValidFrom(requestedValidFrom == null ? now : requestedValidFrom);
        ownership.setIsCurrent(1);
        ownership.setChangeReason(reason);
        ownership.setSourceType(sourceType);
        ownership.setSourceId(request.getSourceId());
        ownership.setConfirmedBy(operator.getOperatorId());
        ownership.setConfirmedAt(now);
        ResourceVersion version = new ResourceVersion();
        version.setVersionNo(newVersion);
        version.setBeforeSnapshot(ArchiveSupport.resourceSnapshot(before, null));
        version.setAfterSnapshot(ArchiveSupport.resourceSnapshot(after, null));
        version.setChangeReason(reason);
        version.setChangeType(ResourceArchiveConstants.CHANGE_TYPE_UPDATE);
        version.setSubmitterId(operator.getOperatorId());
        version.setSubmittedAt(now);
        version.setEffectiveAt(now);
        txService.changeOwnership(current, patch, ownership, version, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 校验与装配

    private ResourceArchive requireAccessible(Long companyId, Long id, boolean write) {
        Long resolvedCompanyId = ArchiveSupport.requireCompany(companyId);
        Long resourceId = ValueFormats.requireId(id, "资源ID");
        ResourceArchive resource = archiveMapper.selectById(resourceId);
        if (resource == null || !resolvedCompanyId.equals(resource.getCompanyId())) {
            throw new ServiceException("资源档案不存在或无权访问");
        }
        if (write) {
            companyScopeResolver.assertWritable(OperatorContext.current().getOperatorId(), resolvedCompanyId);
        }
        return resource;
    }

    private static void rejectManualResourceCode(String resourceCode) {
        if (StringUtils.hasText(resourceCode)) {
            throw new ServiceException("资源编码仅在建档确认时生成，不允许手工指定");
        }
    }

    private void requireActiveCategory(Long companyId, Long categoryId, String managementMode) {
        ResourceCategory category = categoryMapper.selectById(categoryId);
        if (category == null) {
            throw new ServiceException("资源分类不存在或无权访问");
        }
        if (category.getCompanyId() != null && !category.getCompanyId().equals(companyId)) {
            throw new ServiceException("资源分类不存在或无权访问");
        }
        if (!ResourceCategoryConstants.STATUS_ACTIVE.equals(category.getStatus())) {
            throw new ServiceException("资源分类未启用，不允许建档");
        }
        List<String> modes = ArchiveSupport.parseModesOrNull(category.getManagementModes());
        if (modes != null && !modes.isEmpty() && !modes.contains(managementMode)) {
            throw new ServiceException("所选管理形态不在分类允许范围内：" + managementMode);
        }
    }

    private static ResourceArchive buildBusinessFields(ResourceArchiveUpsertRequest request) {
        Long categoryId = ValueFormats.requireId(request.getCategoryId(), "资源分类ID");
        String resourceName = ValueFormats.requireText(request.getResourceName(), "资源名称",
                ResourceArchiveConstants.NAME_MAX_LEN);
        String managementMode = ArchiveSupport.normalizeRequired(request.getManagementMode(),
                ResourceArchiveConstants.MANAGEMENT_MODES, "管理形态");
        String brand = ValueFormats.trimToNull(request.getBrand(),
                ResourceArchiveConstants.BRAND_MAX_LEN, "品牌");
        String model = ValueFormats.trimToNull(request.getModel(),
                ResourceArchiveConstants.MODEL_MAX_LEN, "型号");
        String specification = ValueFormats.trimToNull(request.getSpecification(),
                ResourceArchiveConstants.SPECIFICATION_MAX_LEN, "规格");
        String serialNo = ValueFormats.trimToNull(request.getSerialNo(),
                ResourceArchiveConstants.SERIAL_MAX_LEN, "出厂序列号");
        ArchiveSupport.checkOptionalId(request.getAssetCardId(), "资产卡片ID");
        String assetCardNo = ValueFormats.trimToNull(request.getAssetCardNo(),
                ResourceArchiveConstants.ASSET_CARD_NO_MAX_LEN, "资产卡片编号");
        String acquisitionType = ArchiveSupport.normalizeOptional(request.getAcquisitionType(),
                ResourceArchiveConstants.ACQUISITION_TYPES, "取得方式",
                ResourceArchiveConstants.DEFAULT_ACQUISITION_TYPE);
        LocalDate acquisitionDate = request.getAcquisitionDate();
        LocalDate warrantyStart = request.getWarrantyStart();
        LocalDate warrantyEnd = request.getWarrantyEnd();
        if (warrantyStart != null && warrantyEnd != null && warrantyStart.isAfter(warrantyEnd)) {
            throw new ServiceException("保修开始日期不能晚于保修结束日期");
        }
        Integer usefulLifeMonths = request.getUsefulLifeMonths();
        if (usefulLifeMonths != null && usefulLifeMonths <= 0) {
            throw new ServiceException("预计使用期限必须大于 0");
        }
        BigDecimal quantity = resolveQuantity(managementMode, request.getQuantity());
        String unitCode = ValueFormats.trimToNull(request.getUnitCode(),
                ResourceArchiveConstants.UNIT_MAX_LEN, "数量单位");
        Long managerDeptId = ValueFormats.requireId(request.getManagerDeptId(), "管理责任部门ID");
        Long managerEmployeeId = request.getManagerEmployeeId();
        ArchiveSupport.checkOptionalId(managerEmployeeId, "管理责任人ID");
        String description = ValueFormats.trimToNull(request.getDescription(),
                ResourceArchiveConstants.DESCRIPTION_MAX_LEN, "资源说明");
        String remark = ValueFormats.trimToNull(request.getRemark(),
                ResourceArchiveConstants.REMARK_MAX_LEN, "备注");
        ResourceArchive resource = new ResourceArchive();
        resource.setCategoryId(categoryId);
        resource.setResourceName(resourceName);
        resource.setManagementMode(managementMode);
        resource.setBrand(brand);
        resource.setModel(model);
        resource.setSpecification(specification);
        resource.setSerialNo(serialNo);
        resource.setAssetCardId(request.getAssetCardId());
        resource.setAssetCardNo(assetCardNo);
        resource.setAcquisitionType(acquisitionType);
        resource.setAcquisitionDate(acquisitionDate);
        resource.setWarrantyStart(warrantyStart);
        resource.setWarrantyEnd(warrantyEnd);
        resource.setUsefulLifeMonths(usefulLifeMonths);
        resource.setQuantity(quantity);
        resource.setUnitCode(unitCode);
        resource.setManagerDeptId(managerDeptId);
        resource.setManagerEmployeeId(managerEmployeeId);
        resource.setDescription(description);
        resource.setRemark(remark);
        return resource;
    }

    private static BigDecimal resolveQuantity(String managementMode, BigDecimal quantity) {
        if (ResourceArchiveConstants.MODE_INDIVIDUAL.equals(managementMode)) {
            return BigDecimal.ONE;
        }
        if (ResourceArchiveConstants.MODE_BATCH.equals(managementMode)) {
            if (quantity == null) {
                throw new ServiceException("批量资源数量不能为空");
            }
            if (quantity.compareTo(BigDecimal.ZERO) <= 0) {
                throw new ServiceException("资源数量必须大于 0");
            }
            return quantity;
        }
        if (quantity == null) {
            return BigDecimal.ONE;
        }
        if (quantity.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ServiceException("资源数量必须大于 0");
        }
        return quantity;
    }

    private static String resourceFingerprint(ResourceArchive resource) {
        return String.join("|",
                ArchiveSupport.str(resource.getCategoryId()),
                ArchiveSupport.str(resource.getResourceName()),
                ArchiveSupport.str(resource.getManagementMode()),
                ArchiveSupport.str(resource.getBrand()),
                ArchiveSupport.str(resource.getModel()),
                ArchiveSupport.str(resource.getSpecification()),
                ArchiveSupport.str(resource.getSerialNo()),
                ArchiveSupport.str(resource.getAssetCardId()),
                ArchiveSupport.str(resource.getAssetCardNo()),
                ArchiveSupport.str(resource.getAcquisitionType()),
                ArchiveSupport.str(resource.getAcquisitionDate()),
                ArchiveSupport.str(resource.getWarrantyStart()),
                ArchiveSupport.str(resource.getWarrantyEnd()),
                ArchiveSupport.str(resource.getUsefulLifeMonths()),
                ValueFormats.decimal(resource.getQuantity()),
                ArchiveSupport.str(resource.getUnitCode()),
                ArchiveSupport.str(resource.getManagerDeptId()),
                ArchiveSupport.str(resource.getManagerEmployeeId()),
                ArchiveSupport.str(resource.getDescription()),
                ArchiveSupport.str(resource.getRemark()));
    }

    private static OwnerResolution resolveOwnership(ResourceOwnershipChangeRequest request) {
        String rawOwnerType = ArchiveSupport.upperOrNull(request.getOwnerType());
        if (rawOwnerType != null && !ResourceArchiveConstants.OWNER_TYPES.contains(rawOwnerType)) {
            throw new ServiceException("归属对象类型不正确：" + rawOwnerType);
        }
        Long ownerId = request.getOwnerId();
        Long deptId = request.getDeptId();
        Long employeeId = request.getEmployeeId();
        Long locationId = request.getLocationId();
        ArchiveSupport.checkOptionalId(ownerId, "归属对象ID");
        ArchiveSupport.checkOptionalId(deptId, "部门ID");
        ArchiveSupport.checkOptionalId(employeeId, "员工ID");
        ArchiveSupport.checkOptionalId(locationId, "区域地点ID");
        boolean anyOwner = ownerId != null || deptId != null || employeeId != null || locationId != null;
        if (!anyOwner) {
            return new OwnerResolution(ResourceArchiveConstants.OWNER_UNASSIGNED, null, null, null, null,
                    ResourceArchiveConstants.OWNERSHIP_STATUS_UNASSIGNED);
        }
        if (ResourceArchiveConstants.OWNER_UNASSIGNED.equals(rawOwnerType)) {
            throw new ServiceException("归属对象类型为 UNASSIGNED 时不允许指定归属对象");
        }
        String ownerType = rawOwnerType;
        if (ownerType == null) {
            if (deptId != null) {
                ownerType = ResourceArchiveConstants.OWNER_DEPARTMENT;
            } else if (employeeId != null) {
                ownerType = ResourceArchiveConstants.OWNER_PERSON;
            } else if (locationId != null) {
                ownerType = ResourceArchiveConstants.OWNER_PUBLIC_AREA;
            } else {
                ownerType = ResourceArchiveConstants.OWNER_COMPANY;
            }
        }
        if (ResourceArchiveConstants.OWNER_DEPARTMENT.equals(ownerType) && deptId == null) {
            throw new ServiceException("部门归属必须指定部门ID");
        }
        if (ResourceArchiveConstants.OWNER_PERSON.equals(ownerType) && employeeId == null) {
            throw new ServiceException("个人归属必须指定员工ID");
        }
        if (ResourceArchiveConstants.OWNER_PUBLIC_AREA.equals(ownerType) && locationId == null) {
            throw new ServiceException("公共区域归属必须指定区域地点ID");
        }
        if (ResourceArchiveConstants.OWNER_COMPANY.equals(ownerType) && ownerId == null) {
            throw new ServiceException("公司归属必须指定归属对象ID");
        }
        String ownershipStatus;
        if (ResourceArchiveConstants.OWNER_DEPARTMENT.equals(ownerType)) {
            ownershipStatus = ResourceArchiveConstants.OWNERSHIP_STATUS_DEPARTMENT;
        } else if (ResourceArchiveConstants.OWNER_PERSON.equals(ownerType)) {
            ownershipStatus = ResourceArchiveConstants.OWNERSHIP_STATUS_PERSON;
        } else if (ResourceArchiveConstants.OWNER_PUBLIC_AREA.equals(ownerType)) {
            ownershipStatus = ResourceArchiveConstants.OWNERSHIP_STATUS_PUBLIC_AREA;
        } else {
            ownershipStatus = ResourceArchiveConstants.OWNERSHIP_STATUS_ASSIGNED;
        }
        return new OwnerResolution(ownerType, ownerId, deptId, employeeId, locationId, ownershipStatus);
    }

    // ------------------------------------------------------------ VO 装配

    private ResourceArchiveVO toVO(ResourceArchive resource) {
        ResourceArchiveVO vo = new ResourceArchiveVO();
        fillVO(vo, resource);
        return vo;
    }

    private static void fillVO(ResourceArchiveVO vo, ResourceArchive resource) {
        vo.setId(ValueFormats.id(resource.getId()));
        vo.setCompanyId(ValueFormats.id(resource.getCompanyId()));
        vo.setCategoryId(ValueFormats.id(resource.getCategoryId()));
        vo.setResourceCode(resource.getResourceCode());
        vo.setResourceName(resource.getResourceName());
        vo.setManagementMode(resource.getManagementMode());
        vo.setBrand(resource.getBrand());
        vo.setModel(resource.getModel());
        vo.setSpecification(resource.getSpecification());
        vo.setSerialNo(resource.getSerialNo());
        vo.setAssetCardId(ValueFormats.id(resource.getAssetCardId()));
        vo.setAssetCardNo(resource.getAssetCardNo());
        vo.setAcquisitionType(resource.getAcquisitionType());
        vo.setAcquisitionDate(ArchiveSupport.date(resource.getAcquisitionDate()));
        vo.setWarrantyStart(ArchiveSupport.date(resource.getWarrantyStart()));
        vo.setWarrantyEnd(ArchiveSupport.date(resource.getWarrantyEnd()));
        vo.setUsefulLifeMonths(resource.getUsefulLifeMonths());
        vo.setQuantity(ValueFormats.decimal(resource.getQuantity()));
        vo.setUnitCode(resource.getUnitCode());
        vo.setStatus(resource.getStatus());
        vo.setAssignmentStatus(resource.getAssignmentStatus());
        vo.setCurrentLocationId(ValueFormats.id(resource.getCurrentLocationId()));
        vo.setCurrentUseLocationId(ValueFormats.id(resource.getCurrentUseLocationId()));
        vo.setManagerDeptId(ValueFormats.id(resource.getManagerDeptId()));
        vo.setManagerEmployeeId(ValueFormats.id(resource.getManagerEmployeeId()));
        vo.setOwnershipStatus(resource.getOwnershipStatus());
        vo.setSourceBatchId(ValueFormats.id(resource.getSourceBatchId()));
        vo.setVersionNo(resource.getVersionNo());
        vo.setDescription(resource.getDescription());
        vo.setRemark(resource.getRemark());
        vo.setCreatedBy(ValueFormats.id(resource.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(resource.getCreatedAt()));
        vo.setUpdatedBy(ValueFormats.id(resource.getUpdatedBy()));
        vo.setUpdatedAt(ValueFormats.dateTime(resource.getUpdatedAt()));
    }

    private ResourceAttributeValueVO toAttributeValueVO(ResourceAttributeValue value) {
        ResourceAttributeValueVO vo = new ResourceAttributeValueVO();
        vo.setId(ValueFormats.id(value.getId()));
        vo.setResourceId(ValueFormats.id(value.getResourceId()));
        vo.setFieldCode(value.getFieldCode());
        vo.setFieldType(value.getFieldType());
        vo.setValueText(value.getValueText());
        vo.setValueNumber(ValueFormats.decimal(value.getValueNumber()));
        vo.setValueDate(ArchiveSupport.date(value.getValueDate()));
        vo.setValueDatetime(ValueFormats.dateTime(value.getValueDatetime()));
        vo.setValueBoolean(value.getValueBoolean());
        vo.setValueJson(value.getValueJson());
        vo.setDefinitionSnapshot(value.getDefinitionSnapshot());
        vo.setUpdatedAt(ValueFormats.dateTime(value.getUpdatedAt()));
        return vo;
    }

    private ResourceSourceVO toSourceVO(ResourceSource source) {
        ResourceSourceVO vo = new ResourceSourceVO();
        vo.setId(ValueFormats.id(source.getId()));
        vo.setCompanyId(ValueFormats.id(source.getCompanyId()));
        vo.setResourceId(ValueFormats.id(source.getResourceId()));
        vo.setSourceType(source.getSourceType());
        vo.setSourceBusinessId(ValueFormats.id(source.getSourceBusinessId()));
        vo.setSourceLineId(ValueFormats.id(source.getSourceLineId()));
        vo.setSourceDocumentNo(source.getSourceDocumentNo());
        vo.setSupplierId(ValueFormats.id(source.getSupplierId()));
        vo.setSourceSystem(source.getSourceSystem());
        vo.setSourceRecordKey(source.getSourceRecordKey());
        vo.setOriginalQty(ValueFormats.decimal(source.getOriginalQty()));
        vo.setAcquisitionPrice(ValueFormats.decimal(source.getAcquisitionPrice()));
        vo.setCurrencyCode(source.getCurrencyCode());
        vo.setSourceSnapshot(source.getSourceSnapshot());
        vo.setCreatedAt(ValueFormats.dateTime(source.getCreatedAt()));
        return vo;
    }

    private ResourceVersionVO toVersionVO(ResourceVersion version) {
        ResourceVersionVO vo = new ResourceVersionVO();
        vo.setId(ValueFormats.id(version.getId()));
        vo.setCompanyId(ValueFormats.id(version.getCompanyId()));
        vo.setResourceId(ValueFormats.id(version.getResourceId()));
        vo.setVersionNo(version.getVersionNo());
        vo.setBeforeSnapshot(version.getBeforeSnapshot());
        vo.setAfterSnapshot(version.getAfterSnapshot());
        vo.setChangeReason(version.getChangeReason());
        vo.setChangeType(version.getChangeType());
        vo.setSubmitterId(ValueFormats.id(version.getSubmitterId()));
        vo.setSubmittedAt(ValueFormats.dateTime(version.getSubmittedAt()));
        vo.setReviewerId(ValueFormats.id(version.getReviewerId()));
        vo.setReviewedAt(ValueFormats.dateTime(version.getReviewedAt()));
        vo.setReviewResult(version.getReviewResult());
        vo.setReviewComment(version.getReviewComment());
        vo.setEffectiveAt(ValueFormats.dateTime(version.getEffectiveAt()));
        vo.setCreatedAt(ValueFormats.dateTime(version.getCreatedAt()));
        return vo;
    }

    private ResourceStatusHistoryVO toStatusHistoryVO(ResourceStatusHistory history) {
        ResourceStatusHistoryVO vo = new ResourceStatusHistoryVO();
        vo.setId(ValueFormats.id(history.getId()));
        vo.setCompanyId(ValueFormats.id(history.getCompanyId()));
        vo.setResourceId(ValueFormats.id(history.getResourceId()));
        vo.setBeforeStatus(history.getBeforeStatus());
        vo.setAfterStatus(history.getAfterStatus());
        vo.setChangeReason(history.getChangeReason());
        vo.setSourceType(history.getSourceType());
        vo.setSourceId(ValueFormats.id(history.getSourceId()));
        vo.setRuleVersion(history.getRuleVersion());
        vo.setOperatorId(ValueFormats.id(history.getOperatorId()));
        vo.setOperatedAt(ValueFormats.dateTime(history.getOperatedAt()));
        vo.setCreatedAt(ValueFormats.dateTime(history.getCreatedAt()));
        return vo;
    }

    private ResourceLocationHistoryVO toLocationHistoryVO(ResourceLocationHistory history) {
        ResourceLocationHistoryVO vo = new ResourceLocationHistoryVO();
        vo.setId(ValueFormats.id(history.getId()));
        vo.setCompanyId(ValueFormats.id(history.getCompanyId()));
        vo.setResourceId(ValueFormats.id(history.getResourceId()));
        vo.setLocationRole(history.getLocationRole());
        vo.setBeforeLocationId(ValueFormats.id(history.getBeforeLocationId()));
        vo.setAfterLocationId(ValueFormats.id(history.getAfterLocationId()));
        vo.setChangeReason(history.getChangeReason());
        vo.setOperatorId(ValueFormats.id(history.getOperatorId()));
        vo.setConfirmerId(ValueFormats.id(history.getConfirmerId()));
        vo.setConfirmedAt(ValueFormats.dateTime(history.getConfirmedAt()));
        vo.setEffectiveAt(ValueFormats.dateTime(history.getEffectiveAt()));
        vo.setCreatedAt(ValueFormats.dateTime(history.getCreatedAt()));
        return vo;
    }

    private ResourceOwnershipVO toOwnershipVO(ResourceOwnership ownership) {
        ResourceOwnershipVO vo = new ResourceOwnershipVO();
        vo.setId(ValueFormats.id(ownership.getId()));
        vo.setCompanyId(ValueFormats.id(ownership.getCompanyId()));
        vo.setResourceId(ValueFormats.id(ownership.getResourceId()));
        vo.setRelationType(ownership.getRelationType());
        vo.setOwnerType(ownership.getOwnerType());
        vo.setOwnerId(ValueFormats.id(ownership.getOwnerId()));
        vo.setDeptId(ValueFormats.id(ownership.getDeptId()));
        vo.setEmployeeId(ValueFormats.id(ownership.getEmployeeId()));
        vo.setLocationId(ValueFormats.id(ownership.getLocationId()));
        vo.setValidFrom(ValueFormats.dateTime(ownership.getValidFrom()));
        vo.setValidTo(ValueFormats.dateTime(ownership.getValidTo()));
        vo.setIsCurrent(ownership.getIsCurrent());
        vo.setChangeReason(ownership.getChangeReason());
        vo.setSourceType(ownership.getSourceType());
        vo.setSourceId(ValueFormats.id(ownership.getSourceId()));
        vo.setConfirmedBy(ValueFormats.id(ownership.getConfirmedBy()));
        vo.setConfirmedAt(ValueFormats.dateTime(ownership.getConfirmedAt()));
        vo.setCreatedAt(ValueFormats.dateTime(ownership.getCreatedAt()));
        return vo;
    }

    private static final class OwnerResolution {
        private final String ownerType;
        private final Long ownerId;
        private final Long deptId;
        private final Long employeeId;
        private final Long locationId;
        private final String ownershipStatus;

        private OwnerResolution(String ownerType, Long ownerId, Long deptId, Long employeeId,
                                Long locationId, String ownershipStatus) {
            this.ownerType = ownerType;
            this.ownerId = ownerId;
            this.deptId = deptId;
            this.employeeId = employeeId;
            this.locationId = locationId;
            this.ownershipStatus = ownershipStatus;
        }
    }
}
