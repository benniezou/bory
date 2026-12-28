package com.bory.scm.supplier.portal.service.impl;

import java.time.Duration;
import java.time.LocalDateTime;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import com.bory.scm.supplier.master.constants.ScmSupplierConstants;
import com.bory.scm.supplier.master.domain.ScmSupplier;
import com.bory.scm.supplier.master.mapper.ScmSupplierMapper;
import com.bory.scm.supplier.portal.constants.ScmSupplierPortalConstants;
import com.bory.scm.supplier.portal.domain.ScmSupplierPortalIdentity;
import com.bory.scm.supplier.portal.domain.ScmSupplierPortalRequestLog;
import com.bory.scm.supplier.portal.dto.ScmSupplierPortalDtos.IdentityBindRequest;
import com.bory.scm.supplier.portal.dto.ScmSupplierPortalDtos.IdentityQuery;
import com.bory.scm.supplier.portal.dto.ScmSupplierPortalDtos.PortalAccessRequest;
import com.bory.scm.supplier.portal.dto.ScmSupplierPortalDtos.PortalRequestBeginRequest;
import com.bory.scm.supplier.portal.dto.ScmSupplierPortalDtos.PortalRequestCompleteRequest;
import com.bory.scm.supplier.portal.dto.ScmSupplierPortalDtos.RequestLogQuery;
import com.bory.scm.supplier.portal.mapper.ScmSupplierPortalIdentityMapper;
import com.bory.scm.supplier.portal.mapper.ScmSupplierPortalRequestLogMapper;
import com.bory.scm.supplier.portal.service.IScmSupplierPortalService;
import com.bory.scm.supplier.portal.vo.ScmSupplierPortalVOs.IdentityVO;
import com.bory.scm.supplier.portal.vo.ScmSupplierPortalVOs.PortalAccessContextVO;
import com.bory.scm.supplier.portal.vo.ScmSupplierPortalVOs.PortalRequestContextVO;
import com.bory.scm.supplier.portal.vo.ScmSupplierPortalVOs.RequestLogVO;

@Service
public class ScmSupplierPortalServiceImpl implements IScmSupplierPortalService
{
    private final ScmSupplierPortalIdentityMapper identityMapper;
    private final ScmSupplierPortalRequestLogMapper requestLogMapper;
    private final ScmSupplierMapper supplierMapper;

    public ScmSupplierPortalServiceImpl(ScmSupplierPortalIdentityMapper identityMapper,
            ScmSupplierPortalRequestLogMapper requestLogMapper, ScmSupplierMapper supplierMapper)
    {
        this.identityMapper = identityMapper;
        this.requestLogMapper = requestLogMapper;
        this.supplierMapper = supplierMapper;
    }

    @Override
    @Transactional
    public IdentityVO bindIdentity(IdentityBindRequest request)
    {
        if (request == null)
        {
            throw new ServiceException("门户身份绑定请求不能为空");
        }
        ScmSupplierPortalConstants.requireOperator(request.operatorId());
        String portalSystem = ScmSupplierPortalConstants.requireText(request.portalSystem(),
                "门户系统不能为空");
        String externalUserId = ScmSupplierPortalConstants.requireText(request.externalUserId(),
                "门户外部用户ID不能为空");
        if (request.supplierId() == null)
        {
            throw new ServiceException("供应商不能为空");
        }
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime effectiveAt = request.effectiveAt() == null ? now : request.effectiveAt();
        if (request.expireAt() != null && !request.expireAt().isAfter(effectiveAt))
        {
            throw new ServiceException("有效期结束时间必须晚于生效时间");
        }
        requireBindableSupplier(request.supplierId());
        ScmSupplierPortalIdentity existing = identityMapper.selectByPortalUser(portalSystem,
                externalUserId);
        if (existing == null)
        {
            ScmSupplierPortalIdentity identity = new ScmSupplierPortalIdentity();
            identity.setId(IdWorker.getId());
            identity.setPortalSystem(portalSystem);
            identity.setExternalUserId(externalUserId);
            identity.setExternalUsername(ScmSupplierConstants.trimToNull(
                    request.externalUsername()));
            identity.setSupplierId(request.supplierId());
            identity.setSupplierContactId(request.supplierContactId());
            identity.setIdentityStatus(ScmSupplierPortalConstants.STATUS_ACTIVE);
            identity.setPermissionVersion(1L);
            identity.setEffectiveAt(effectiveAt);
            identity.setExpireAt(request.expireAt());
            identity.setBoundBy(request.operatorId());
            identity.setBoundAt(now);
            identity.setCreatedAt(now);
            identity.setUpdatedAt(now);
            try
            {
                identityMapper.insert(identity);
            }
            catch (DuplicateKeyException ex)
            {
                throw new ServiceException("门户身份已绑定", HttpStatus.CONFLICT);
            }
            return IdentityVO.from(identity);
        }
        if (!request.supplierId().equals(existing.getSupplierId()))
        {
            throw new ServiceException("门户身份已绑定其他供应商，不可跨供应商改绑",
                    HttpStatus.CONFLICT);
        }
        if (ScmSupplierPortalConstants.STATUS_ACTIVE.equals(existing.getIdentityStatus()))
        {
            throw new ServiceException("门户身份已绑定", HttpStatus.CONFLICT);
        }
        existing.setExternalUsername(ScmSupplierConstants.trimToNull(request.externalUsername()));
        existing.setSupplierId(request.supplierId());
        existing.setSupplierContactId(request.supplierContactId());
        existing.setIdentityStatus(ScmSupplierPortalConstants.STATUS_ACTIVE);
        existing.setPermissionVersion((existing.getPermissionVersion() == null
                ? 0L : existing.getPermissionVersion()) + 1L);
        existing.setEffectiveAt(effectiveAt);
        existing.setExpireAt(request.expireAt());
        existing.setBoundBy(request.operatorId());
        existing.setBoundAt(now);
        existing.setDisabledBy(null);
        existing.setDisabledAt(null);
        existing.setDisabledReason(null);
        existing.setUpdatedAt(now);
        identityMapper.updateById(existing);
        return IdentityVO.from(existing);
    }

    private void requireBindableSupplier(Long supplierId)
    {
        ScmSupplier supplier = supplierMapper.selectById(supplierId);
        if (supplier == null || Integer.valueOf(1).equals(supplier.getDeleted()))
        {
            throw new ServiceException("供应商不存在或已删除，禁止门户绑定");
        }
        if (!ScmSupplierConstants.COOPERATION_ACTIVE.equals(supplier.getCooperationStatus()))
        {
            throw new ServiceException("供应商非合作状态，禁止门户绑定");
        }
    }

    @Override
    @Transactional
    public IdentityVO changeIdentityStatus(Long identityId, String identityStatus, String reason,
            Long operatorId, LocalDateTime changedAt)
    {
        ScmSupplierPortalConstants.requireOperator(operatorId);
        String target = ScmSupplierPortalConstants.requireOneOf(identityStatus,
                ScmSupplierPortalConstants.IDENTITY_STATUSES, "门户身份状态");
        ScmSupplierPortalIdentity identity = identityMapper.selectByIdForUpdate(identityId);
        if (identity == null)
        {
            throw new ServiceException("门户身份不存在", HttpStatus.NOT_FOUND);
        }
        if (target.equals(identity.getIdentityStatus()))
        {
            throw new ServiceException("门户身份状态未发生变化");
        }
        LocalDateTime now = changedAt == null ? LocalDateTime.now() : changedAt;
        identity.setIdentityStatus(target);
        identity.setPermissionVersion((identity.getPermissionVersion() == null
                ? 0L : identity.getPermissionVersion()) + 1L);
        if (ScmSupplierPortalConstants.STATUS_DISABLED.equals(target))
        {
            identity.setDisabledBy(operatorId);
            identity.setDisabledAt(now);
            identity.setDisabledReason(ScmSupplierConstants.trimToNull(reason));
        }
        else
        {
            identity.setDisabledBy(null);
            identity.setDisabledAt(null);
            identity.setDisabledReason(null);
        }
        identity.setUpdatedAt(now);
        identityMapper.updateById(identity);
        return IdentityVO.from(identity);
    }

    @Override
    public PortalAccessContextVO authorizePortalAccess(PortalAccessRequest request)
    {
        if (request == null)
        {
            throw new ServiceException("门户访问请求不能为空");
        }
        String portalSystem = ScmSupplierPortalConstants.requireText(request.portalSystem(),
                "门户系统不能为空");
        String externalUserId = ScmSupplierPortalConstants.requireText(request.externalUserId(),
                "门户外部用户ID不能为空");
        LocalDateTime accessTime = request.accessTime() == null
                ? LocalDateTime.now() : request.accessTime();
        ScmSupplierPortalIdentity identity = requireUsableIdentity(portalSystem, externalUserId,
                request.claimedSupplierId(), accessTime);
        identity.setLastAccessAt(accessTime);
        identity.setUpdatedAt(accessTime);
        identityMapper.updateById(identity);
        return new PortalAccessContextVO(identity.getId(), identity.getPortalSystem(),
                identity.getExternalUserId(), identity.getSupplierId(),
                identity.getSupplierContactId(), identity.getPermissionVersion(),
                identity.getIdentityStatus(), identity.getEffectiveAt(), identity.getExpireAt(),
                accessTime);
    }

    private ScmSupplierPortalIdentity requireUsableIdentity(String portalSystem,
            String externalUserId, Long claimedSupplierId, LocalDateTime accessTime)
    {
        ScmSupplierPortalIdentity identity = identityMapper.selectByPortalUser(portalSystem,
                externalUserId);
        if (identity == null
                || !ScmSupplierPortalConstants.STATUS_ACTIVE.equals(identity.getIdentityStatus()))
        {
            throw new ServiceException("门户身份不可用");
        }
        if (identity.getEffectiveAt() != null && accessTime.isBefore(identity.getEffectiveAt()))
        {
            throw new ServiceException("门户身份不可用");
        }
        if (identity.getExpireAt() != null && !accessTime.isBefore(identity.getExpireAt()))
        {
            throw new ServiceException("门户身份不可用");
        }
        if (claimedSupplierId != null && !claimedSupplierId.equals(identity.getSupplierId()))
        {
            throw new ServiceException("门户请求供应商与身份绑定不一致");
        }
        ScmSupplier supplier = supplierMapper.selectById(identity.getSupplierId());
        if (supplier == null || Integer.valueOf(1).equals(supplier.getDeleted())
                || !ScmSupplierConstants.COOPERATION_ACTIVE.equals(supplier.getCooperationStatus()))
        {
            throw new ServiceException("供应商非合作状态，禁止门户访问");
        }
        return identity;
    }

    @Override
    @Transactional
    public PortalRequestContextVO beginPortalRequest(PortalRequestBeginRequest request)
    {
        if (request == null)
        {
            throw new ServiceException("门户请求不能为空");
        }
        String portalSystem = ScmSupplierPortalConstants.requireText(request.portalSystem(),
                "门户系统不能为空");
        String requestId = ScmSupplierPortalConstants.requireText(request.requestId(),
                "门户请求ID不能为空");
        String externalUserId = ScmSupplierPortalConstants.requireText(request.externalUserId(),
                "门户外部用户ID不能为空");
        String apiCode = ScmSupplierPortalConstants.requireText(request.apiCode(),
                "门户接口编码不能为空");
        String requestDigest = ScmSupplierPortalConstants.requireText(request.requestDigest(),
                "请求摘要不能为空");
        String idempotencyKey = ScmSupplierConstants.trimToNull(request.idempotencyKey());
        LocalDateTime startedAt = request.startedAt() == null
                ? LocalDateTime.now() : request.startedAt();
        PortalAccessContextVO context = authorizePortalAccess(new PortalAccessRequest(portalSystem,
                externalUserId, request.claimedSupplierId(), startedAt));
        Long supplierId = context.supplierId();
        if (idempotencyKey != null)
        {
            ScmSupplierPortalRequestLog existing = requestLogMapper
                    .selectByIdempotencyKey(portalSystem, idempotencyKey);
            if (existing != null)
            {
                return replayExisting(existing, supplierId, requestDigest,
                        "幂等键已被不同请求内容占用");
            }
        }
        ScmSupplierPortalRequestLog byRequestId = requestLogMapper.selectByRequestId(portalSystem,
                requestId);
        if (byRequestId != null)
        {
            if (!supplierId.equals(byRequestId.getSupplierId())
                    || !requestDigest.equals(byRequestId.getRequestDigest()))
            {
                throw new ServiceException("门户请求ID已存在", HttpStatus.CONFLICT);
            }
            return PortalRequestContextVO.from(byRequestId, true);
        }
        ScmSupplierPortalRequestLog log = new ScmSupplierPortalRequestLog();
        log.setId(IdWorker.getId());
        log.setPortalSystem(portalSystem);
        log.setRequestId(requestId);
        log.setIdempotencyKey(idempotencyKey);
        log.setExternalUserId(externalUserId);
        log.setSupplierId(supplierId);
        log.setApiCode(apiCode);
        log.setBusinessType(ScmSupplierConstants.trimToNull(request.businessType()));
        log.setBusinessId(ScmSupplierConstants.trimToNull(request.businessId()));
        log.setRequestDigest(requestDigest);
        log.setRequestStatus(ScmSupplierPortalConstants.REQUEST_PROCESSING);
        log.setStartedAt(startedAt);
        log.setCreatedAt(LocalDateTime.now());
        try
        {
            requestLogMapper.insert(log);
        }
        catch (DuplicateKeyException ex)
        {
            ScmSupplierPortalRequestLog existing = idempotencyKey == null ? null
                    : requestLogMapper.selectByIdempotencyKey(portalSystem, idempotencyKey);
            if (existing == null)
            {
                existing = requestLogMapper.selectByRequestId(portalSystem, requestId);
            }
            if (existing == null)
            {
                throw new ServiceException("门户请求重复提交", HttpStatus.CONFLICT);
            }
            return replayExisting(existing, supplierId, requestDigest,
                    "幂等键已被不同请求内容占用");
        }
        return PortalRequestContextVO.from(log, false);
    }

    private PortalRequestContextVO replayExisting(ScmSupplierPortalRequestLog existing,
            Long supplierId, String requestDigest, String conflictMessage)
    {
        if (!supplierId.equals(existing.getSupplierId())
                || !requestDigest.equals(existing.getRequestDigest()))
        {
            throw new ServiceException(conflictMessage, HttpStatus.CONFLICT);
        }
        return PortalRequestContextVO.from(existing, true);
    }

    @Override
    @Transactional
    public PortalRequestContextVO completePortalRequest(PortalRequestCompleteRequest request)
    {
        if (request == null || request.logId() == null)
        {
            throw new ServiceException("门户请求完成参数不能为空");
        }
        String targetStatus = ScmSupplierPortalConstants.requireOneOf(request.requestStatus(),
                ScmSupplierPortalConstants.REQUEST_TERMINAL_STATUSES, "门户请求状态");
        ScmSupplierPortalRequestLog log = requestLogMapper.selectByIdForUpdate(request.logId());
        if (log == null)
        {
            throw new ServiceException("门户请求日志不存在", HttpStatus.NOT_FOUND);
        }
        if (!ScmSupplierPortalConstants.REQUEST_PROCESSING.equals(log.getRequestStatus()))
        {
            throw new ServiceException("门户请求已处理完成");
        }
        LocalDateTime completedAt = request.completedAt() == null
                ? LocalDateTime.now() : request.completedAt();
        long durationMs = log.getStartedAt() == null ? 0L
                : Math.max(0L, Duration.between(log.getStartedAt(), completedAt).toMillis());
        log.setRequestStatus(targetStatus);
        log.setResponseDigest(ScmSupplierConstants.trimToNull(request.responseDigest()));
        log.setErrorCode(ScmSupplierConstants.trimToNull(request.errorCode()));
        log.setCompletedAt(completedAt);
        log.setDurationMs(durationMs);
        requestLogMapper.updateById(log);
        return PortalRequestContextVO.from(log, false);
    }

    @Override
    public IPage<IdentityVO> pageIdentities(Page<ScmSupplierPortalIdentity> page,
            IdentityQuery query)
    {
        LambdaQueryWrapper<ScmSupplierPortalIdentity> wrapper = new LambdaQueryWrapper<>();
        if (query != null)
        {
            String portalSystem = ScmSupplierConstants.trimToNull(query.getPortalSystem());
            if (portalSystem != null)
            {
                wrapper.eq(ScmSupplierPortalIdentity::getPortalSystem, portalSystem);
            }
            if (query.getSupplierId() != null)
            {
                wrapper.eq(ScmSupplierPortalIdentity::getSupplierId, query.getSupplierId());
            }
            String status = ScmSupplierConstants.upperOrNull(query.getIdentityStatus());
            if (status != null)
            {
                wrapper.eq(ScmSupplierPortalIdentity::getIdentityStatus,
                        ScmSupplierPortalConstants.requireOneOf(status,
                                ScmSupplierPortalConstants.IDENTITY_STATUSES, "门户身份状态"));
            }
            String keyword = ScmSupplierConstants.trimToNull(query.getKeyword());
            if (keyword != null)
            {
                wrapper.and(w -> w.like(ScmSupplierPortalIdentity::getExternalUserId, keyword)
                        .or().like(ScmSupplierPortalIdentity::getExternalUsername, keyword));
            }
        }
        wrapper.orderByDesc(ScmSupplierPortalIdentity::getCreatedAt)
                .orderByDesc(ScmSupplierPortalIdentity::getId);
        return identityMapper.selectPage(page, wrapper).convert(IdentityVO::from);
    }

    @Override
    public IdentityVO identityDetail(Long identityId)
    {
        ScmSupplierPortalIdentity identity = identityMapper.selectById(identityId);
        if (identity == null)
        {
            throw new ServiceException("门户身份不存在", HttpStatus.NOT_FOUND);
        }
        return IdentityVO.from(identity);
    }

    @Override
    public IPage<RequestLogVO> pageRequestLogs(Page<ScmSupplierPortalRequestLog> page,
            RequestLogQuery query)
    {
        LambdaQueryWrapper<ScmSupplierPortalRequestLog> wrapper = new LambdaQueryWrapper<>();
        if (query != null)
        {
            String portalSystem = ScmSupplierConstants.trimToNull(query.getPortalSystem());
            if (portalSystem != null)
            {
                wrapper.eq(ScmSupplierPortalRequestLog::getPortalSystem, portalSystem);
            }
            if (query.getSupplierId() != null)
            {
                wrapper.eq(ScmSupplierPortalRequestLog::getSupplierId, query.getSupplierId());
            }
            String externalUserId = ScmSupplierConstants.trimToNull(query.getExternalUserId());
            if (externalUserId != null)
            {
                wrapper.eq(ScmSupplierPortalRequestLog::getExternalUserId, externalUserId);
            }
            String status = ScmSupplierConstants.upperOrNull(query.getRequestStatus());
            if (status != null)
            {
                wrapper.eq(ScmSupplierPortalRequestLog::getRequestStatus,
                        ScmSupplierPortalConstants.requireOneOf(status,
                                ScmSupplierPortalConstants.REQUEST_STATUSES, "门户请求状态"));
            }
            String keyword = ScmSupplierConstants.trimToNull(query.getKeyword());
            if (keyword != null)
            {
                wrapper.and(w -> w.like(ScmSupplierPortalRequestLog::getRequestId, keyword)
                        .or().like(ScmSupplierPortalRequestLog::getIdempotencyKey, keyword)
                        .or().like(ScmSupplierPortalRequestLog::getApiCode, keyword));
            }
        }
        wrapper.orderByDesc(ScmSupplierPortalRequestLog::getCreatedAt)
                .orderByDesc(ScmSupplierPortalRequestLog::getId);
        return requestLogMapper.selectPage(page, wrapper).convert(RequestLogVO::from);
    }

    @Override
    public RequestLogVO requestLogDetail(Long logId)
    {
        ScmSupplierPortalRequestLog log = requestLogMapper.selectById(logId);
        if (log == null)
        {
            throw new ServiceException("门户请求日志不存在", HttpStatus.NOT_FOUND);
        }
        return RequestLogVO.from(log);
    }
}
