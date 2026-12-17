package com.bory.gad.resource.usage.service.impl;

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
import com.bory.gad.resource.archive.domain.ResourceArchive;
import com.bory.gad.resource.archive.mapper.ResourceArchiveMapper;
import com.bory.gad.resource.usage.constants.UsageConstants;
import com.bory.gad.resource.usage.domain.ResourceException;
import com.bory.gad.resource.usage.dto.ResourceExceptionAssignRequest;
import com.bory.gad.resource.usage.dto.ResourceExceptionQuery;
import com.bory.gad.resource.usage.dto.ResourceExceptionResolveRequest;
import com.bory.gad.resource.usage.dto.ResourceExceptionUpsertRequest;
import com.bory.gad.resource.usage.mapper.ResourceExceptionMapper;
import com.bory.gad.resource.usage.service.IResourceExceptionService;
import com.bory.gad.resource.usage.vo.ResourceExceptionVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * 办公资源异常记录编排（gad_resource_exception）。
 *
 * <p>流程：OPEN → ASSIGNED（必填处理责任人）→ PROCESSING → RESOLVED（必填处理结果）
 * → CLOSED（复核人不得为解决人）；仅 OPEN/ASSIGNED 允许修改，resource_id/exception_no 不可变；
 * 严重度默认 MEDIUM。
 */
@Service
public class ResourceExceptionServiceImpl implements IResourceExceptionService {

    private static final String BIZ = ResourceExceptionTxService.BIZ;

    private final ResourceExceptionTxService txService;

    private final ResourceExceptionMapper exceptionMapper;

    private final ResourceArchiveMapper archiveMapper;

    private final BusinessNumberGenerator numberGenerator;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public ResourceExceptionServiceImpl(ResourceExceptionTxService txService,
                                        ResourceExceptionMapper exceptionMapper,
                                        ResourceArchiveMapper archiveMapper,
                                        BusinessNumberGenerator numberGenerator,
                                        IdempotencyGuard idempotencyGuard,
                                        CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.exceptionMapper = exceptionMapper;
        this.archiveMapper = archiveMapper;
        this.numberGenerator = numberGenerator;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<ResourceExceptionVO> page(ResourceExceptionQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = UsageSupport.requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<ResourceException> page = new Page<>(pageNum, pageSize);
        String keyword = UsageSupport.trimToNull(query.getKeyword());
        var wrapper = Wrappers.<ResourceException>lambdaQuery()
                .eq(ResourceException::getCompanyId, companyId)
                .eq(query.getResourceId() != null, ResourceException::getResourceId, query.getResourceId())
                .eq(StringUtils.hasText(query.getStatus()), ResourceException::getStatus,
                        UsageSupport.upperOrNull(query.getStatus()))
                .eq(StringUtils.hasText(query.getExceptionType()), ResourceException::getExceptionType,
                        UsageSupport.upperOrNull(query.getExceptionType()))
                .eq(StringUtils.hasText(query.getSeverity()), ResourceException::getSeverity,
                        UsageSupport.upperOrNull(query.getSeverity()))
                .and(keyword != null, w -> w
                        .like(ResourceException::getExceptionNo, keyword)
                        .or()
                        .like(ResourceException::getDescription, keyword))
                .orderByDesc(ResourceException::getCreatedAt)
                .orderByDesc(ResourceException::getId);
        IPage<ResourceException> source = exceptionMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<ResourceExceptionVO> result = new Page<>(source.getCurrent(), source.getSize(),
                source.getTotal());
        result.setRecords(source.getRecords().stream().map(ResourceExceptionServiceImpl::toVO)
                .collect(Collectors.toList()));
        return result;
    }

    @Override
    public ResourceExceptionVO detail(Long companyId, Long id) {
        ResourceException exception = requireAccessible(companyId, id, false);
        return toVO(exception);
    }

    // ------------------------------------------------------------ 维护

    @Override
    public String create(ResourceExceptionUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = UsageSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long resourceId = ValueFormats.requireId(request.getResourceId(), "异常资源ID");
        String exceptionType = UsageSupport.normalizeRequired(request.getExceptionType(),
                UsageConstants.EXCEPTION_TYPES, "异常类型");
        String severity = UsageSupport.normalizeOptional(request.getSeverity(),
                UsageConstants.EXCEPTION_SEVERITIES, "严重程度", UsageConstants.EXCEPTION_SEVERITY_DEFAULT);
        String description = ValueFormats.requireText(request.getDescription(), "异常描述",
                UsageConstants.DESCRIPTION_MAX_LEN);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, UsageConstants.ACTION_CREATE,
                UsageSupport.str(companyId), UsageSupport.str(resourceId), exceptionType, severity,
                description, UsageSupport.str(request.getOccurredAt())));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        requireResource(companyId, resourceId);
        String exceptionNo = numberGenerator.next(UsageConstants.NUMBER_EXCEPTION, null);
        if (!StringUtils.hasText(exceptionNo)) {
            throw new ServiceException("异常编号生成失败");
        }
        ResourceException exception = new ResourceException();
        exception.setCompanyId(companyId);
        exception.setExceptionNo(exceptionNo);
        exception.setResourceId(resourceId);
        exception.setExceptionType(exceptionType);
        exception.setSeverity(severity);
        exception.setDescription(description);
        exception.setOccurredAt(request.getOccurredAt());
        exception.setReportedBy(operator.getOperatorId());
        exception.setStatus(UsageConstants.EXCEPTION_STATUS_OPEN);
        return String.valueOf(txService.create(exception, operator, key, fingerprint));
    }

    @Override
    public void update(Long id, ResourceExceptionUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long exceptionId = ValueFormats.requireId(id, "异常记录ID");
        Long companyId = UsageSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String exceptionType = UsageSupport.normalizeRequired(request.getExceptionType(),
                UsageConstants.EXCEPTION_TYPES, "异常类型");
        String severity = UsageSupport.normalizeOptional(request.getSeverity(),
                UsageConstants.EXCEPTION_SEVERITIES, "严重程度", UsageConstants.EXCEPTION_SEVERITY_DEFAULT);
        String description = ValueFormats.requireText(request.getDescription(), "异常描述",
                UsageConstants.DESCRIPTION_MAX_LEN);
        ResourceException patch = new ResourceException();
        patch.setExceptionType(exceptionType);
        patch.setSeverity(severity);
        patch.setDescription(description);
        patch.setOccurredAt(request.getOccurredAt());
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, UsageConstants.ACTION_UPDATE,
                UsageSupport.str(exceptionId), UsageSupport.str(companyId), exceptionType, severity,
                description, UsageSupport.str(patch.getOccurredAt())));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceException current = requireAccessible(companyId, exceptionId, true);
        if (!UsageConstants.EXCEPTION_EDITABLE_STATUSES.contains(current.getStatus())) {
            throw new ServiceException("仅待处理或已分配状态的异常记录允许修改，当前状态："
                    + current.getStatus());
        }
        patch.setId(current.getId());
        txService.update(current, patch, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 状态动作

    @Override
    public void assign(Long companyId, Long id, ResourceExceptionAssignRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = UsageSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long exceptionId = ValueFormats.requireId(id, "异常记录ID");
        Long assignedTo = ValueFormats.requireId(request.getAssignedTo(), "处理责任人ID");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, UsageConstants.ACTION_ASSIGN,
                UsageSupport.str(resolvedCompanyId), UsageSupport.str(exceptionId),
                UsageSupport.str(assignedTo)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceException current = requireAccessible(resolvedCompanyId, exceptionId, true);
        if (!UsageConstants.EXCEPTION_STATUS_OPEN.equals(current.getStatus())) {
            throw new ServiceException("仅待处理状态的异常记录允许分配，当前状态：" + current.getStatus());
        }
        txService.assign(current, assignedTo, operator, key, fingerprint);
    }

    @Override
    public void process(Long companyId, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = UsageSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long exceptionId = ValueFormats.requireId(id, "异常记录ID");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, UsageConstants.ACTION_PROCESS,
                UsageSupport.str(resolvedCompanyId), UsageSupport.str(exceptionId)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceException current = requireAccessible(resolvedCompanyId, exceptionId, true);
        if (!UsageConstants.EXCEPTION_STATUS_ASSIGNED.equals(current.getStatus())) {
            throw new ServiceException("仅已分配状态的异常记录允许开始处理，当前状态：" + current.getStatus());
        }
        txService.process(current, operator, key, fingerprint);
    }

    @Override
    public void resolve(Long companyId, Long id, ResourceExceptionResolveRequest request,
                        String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = UsageSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long exceptionId = ValueFormats.requireId(id, "异常记录ID");
        String resolution = ValueFormats.requireText(request.getResolution(), "处理结果",
                UsageConstants.RESOLUTION_MAX_LEN);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, UsageConstants.ACTION_RESOLVE,
                UsageSupport.str(resolvedCompanyId), UsageSupport.str(exceptionId), resolution));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceException current = requireAccessible(resolvedCompanyId, exceptionId, true);
        if (!UsageConstants.EXCEPTION_STATUS_PROCESSING.equals(current.getStatus())) {
            throw new ServiceException("仅处理中状态的异常记录允许解决，当前状态：" + current.getStatus());
        }
        txService.resolve(current, resolution, operator, key, fingerprint);
    }

    @Override
    public void verify(Long companyId, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = UsageSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long exceptionId = ValueFormats.requireId(id, "异常记录ID");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, UsageConstants.ACTION_VERIFY,
                UsageSupport.str(resolvedCompanyId), UsageSupport.str(exceptionId)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceException current = requireAccessible(resolvedCompanyId, exceptionId, true);
        if (!UsageConstants.EXCEPTION_STATUS_RESOLVED.equals(current.getStatus())) {
            throw new ServiceException("仅已解决状态的异常记录允许复核，当前状态：" + current.getStatus());
        }
        if (current.getResolvedBy() != null
                && current.getResolvedBy().equals(operator.getOperatorId())) {
            throw new ServiceException("复核人不得为解决人");
        }
        txService.verify(current, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 校验与装配

    private ResourceException requireAccessible(Long companyId, Long id, boolean write) {
        Long resolvedCompanyId = UsageSupport.requireCompany(companyId);
        Long exceptionId = ValueFormats.requireId(id, "异常记录ID");
        ResourceException exception = exceptionMapper.selectById(exceptionId);
        if (exception == null || !resolvedCompanyId.equals(exception.getCompanyId())) {
            throw new ServiceException("异常记录不存在或无权访问");
        }
        if (write) {
            companyScopeResolver.assertWritable(OperatorContext.current().getOperatorId(), resolvedCompanyId);
        }
        return exception;
    }

    private ResourceArchive requireResource(Long companyId, Long resourceId) {
        ResourceArchive resource = archiveMapper.selectById(resourceId);
        if (resource == null || !companyId.equals(resource.getCompanyId())) {
            throw new ServiceException("异常资源不存在或无权访问");
        }
        return resource;
    }

    private static ResourceExceptionVO toVO(ResourceException exception) {
        ResourceExceptionVO vo = new ResourceExceptionVO();
        vo.setId(ValueFormats.id(exception.getId()));
        vo.setCompanyId(ValueFormats.id(exception.getCompanyId()));
        vo.setExceptionNo(exception.getExceptionNo());
        vo.setResourceId(ValueFormats.id(exception.getResourceId()));
        vo.setExceptionType(exception.getExceptionType());
        vo.setSeverity(exception.getSeverity());
        vo.setDescription(exception.getDescription());
        vo.setOccurredAt(ValueFormats.dateTime(exception.getOccurredAt()));
        vo.setReportedBy(ValueFormats.id(exception.getReportedBy()));
        vo.setStatus(exception.getStatus());
        vo.setAssignedTo(ValueFormats.id(exception.getAssignedTo()));
        vo.setResolution(exception.getResolution());
        vo.setResolvedBy(ValueFormats.id(exception.getResolvedBy()));
        vo.setResolvedAt(ValueFormats.dateTime(exception.getResolvedAt()));
        vo.setVerifiedBy(ValueFormats.id(exception.getVerifiedBy()));
        vo.setVerifiedAt(ValueFormats.dateTime(exception.getVerifiedAt()));
        vo.setCreatedAt(ValueFormats.dateTime(exception.getCreatedAt()));
        return vo;
    }
}
