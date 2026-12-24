package com.bory.scm.supplier.risk.service.impl;

import java.time.LocalDateTime;
import java.util.List;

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
import com.bory.scm.supplier.master.support.ScmNumberService;
import com.bory.scm.supplier.risk.constants.ScmSupplierRiskConstants;
import com.bory.scm.supplier.risk.domain.ScmSupplierBusinessRestriction;
import com.bory.scm.supplier.risk.domain.ScmSupplierBusinessRestrictionHistory;
import com.bory.scm.supplier.risk.domain.ScmSupplierRiskEvent;
import com.bory.scm.supplier.risk.dto.ScmSupplierRiskDtos.OperationReasonRequest;
import com.bory.scm.supplier.risk.dto.ScmSupplierRiskDtos.RestrictionCreateRequest;
import com.bory.scm.supplier.risk.dto.ScmSupplierRiskDtos.RestrictionQuery;
import com.bory.scm.supplier.risk.dto.ScmSupplierRiskDtos.RestrictionReleaseRequest;
import com.bory.scm.supplier.risk.mapper.ScmSupplierBusinessRestrictionHistoryMapper;
import com.bory.scm.supplier.risk.mapper.ScmSupplierBusinessRestrictionMapper;
import com.bory.scm.supplier.risk.mapper.ScmSupplierRiskEventMapper;
import com.bory.scm.supplier.risk.service.IScmSupplierBusinessRestrictionService;
import com.bory.scm.supplier.risk.vo.ScmSupplierRiskVOs.RestrictionDetailVO;
import com.bory.scm.supplier.risk.vo.ScmSupplierRiskVOs.RestrictionHistoryVO;
import com.bory.scm.supplier.risk.vo.ScmSupplierRiskVOs.RestrictionVO;

@Service
public class ScmSupplierBusinessRestrictionServiceImpl implements IScmSupplierBusinessRestrictionService
{
    private final ScmSupplierBusinessRestrictionMapper restrictionMapper;
    private final ScmSupplierBusinessRestrictionHistoryMapper historyMapper;
    private final ScmSupplierMapper supplierMapper;
    private final ScmSupplierRiskEventMapper eventMapper;
    private final ScmNumberService numberService;

    public ScmSupplierBusinessRestrictionServiceImpl(ScmSupplierBusinessRestrictionMapper restrictionMapper,
            ScmSupplierBusinessRestrictionHistoryMapper historyMapper, ScmSupplierMapper supplierMapper,
            ScmSupplierRiskEventMapper eventMapper, ScmNumberService numberService)
    {
        this.restrictionMapper = restrictionMapper;
        this.historyMapper = historyMapper;
        this.supplierMapper = supplierMapper;
        this.eventMapper = eventMapper;
        this.numberService = numberService;
    }

    @Override
    public IPage<RestrictionVO> pageRestrictions(Page<ScmSupplierBusinessRestriction> page,
            RestrictionQuery query)
    {
        LambdaQueryWrapper<ScmSupplierBusinessRestriction> wrapper = new LambdaQueryWrapper<>();
        if (query != null)
        {
            String keyword = ScmSupplierConstants.trimToNull(query.getKeyword());
            if (keyword != null)
            {
                wrapper.like(ScmSupplierBusinessRestriction::getRestrictionCode, keyword);
            }
            if (query.getSupplierId() != null)
            {
                wrapper.eq(ScmSupplierBusinessRestriction::getSupplierId, query.getSupplierId());
            }
            String restrictionType = ScmSupplierConstants.upperOrNull(query.getRestrictionType());
            if (restrictionType != null)
            {
                wrapper.eq(ScmSupplierBusinessRestriction::getRestrictionType,
                        ScmSupplierConstants.requireOneOf(restrictionType,
                                ScmSupplierRiskConstants.RESTRICTION_TYPES, "限制类型"));
            }
            String actionCode = ScmSupplierConstants.upperOrNull(query.getActionCode());
            if (actionCode != null)
            {
                wrapper.eq(ScmSupplierBusinessRestriction::getActionCode,
                        ScmSupplierRiskConstants.requireActionCode(actionCode));
            }
            String status = ScmSupplierConstants.upperOrNull(query.getRestrictionStatus());
            if (status != null)
            {
                wrapper.eq(ScmSupplierBusinessRestriction::getRestrictionStatus,
                        ScmSupplierRiskConstants.requireRestrictionStatus(status));
            }
            String targetType = ScmSupplierConstants.upperOrNull(query.getTargetType());
            if (targetType != null)
            {
                wrapper.eq(ScmSupplierBusinessRestriction::getTargetType,
                        ScmSupplierConstants.requireOneOf(targetType,
                                ScmSupplierRiskConstants.RESTRICTION_TARGET_TYPES, "限制目标类型"));
            }
            if (query.getMaterialId() != null)
            {
                wrapper.eq(ScmSupplierBusinessRestriction::getMaterialId, query.getMaterialId());
            }
        }
        wrapper.orderByDesc(ScmSupplierBusinessRestriction::getCreatedAt)
                .orderByDesc(ScmSupplierBusinessRestriction::getId);
        return restrictionMapper.selectPage(page, wrapper).convert(RestrictionVO::from);
    }

    @Override
    public RestrictionDetailVO restrictionDetail(Long restrictionId)
    {
        ScmSupplierBusinessRestriction restriction = restrictionMapper.selectById(restrictionId);
        if (restriction == null)
        {
            throw new ServiceException("供应商业务限制不存在", HttpStatus.NOT_FOUND);
        }
        List<ScmSupplierBusinessRestrictionHistory> histories = historyMapper
                .selectByRestrictionId(restrictionId);
        List<RestrictionHistoryVO> historyVOs = histories == null ? List.of()
                : histories.stream().map(RestrictionHistoryVO::from).toList();
        return new RestrictionDetailVO(RestrictionVO.from(restriction), historyVOs);
    }

    @Override
    @Transactional
    public RestrictionDetailVO createRestriction(RestrictionCreateRequest request, Long operatorId)
    {
        requireOperator(operatorId);
        if (request == null)
        {
            throw new ServiceException("供应商业务限制请求不能为空");
        }
        if (request.supplierId() == null)
        {
            throw new ServiceException("供应商ID不能为空");
        }
        ScmSupplier supplier = supplierMapper.selectById(request.supplierId());
        if (supplier == null || (supplier.getDeleted() != null && supplier.getDeleted() != 0))
        {
            throw new ServiceException("供应商不存在", HttpStatus.NOT_FOUND);
        }
        String restrictionType = ScmSupplierConstants.upperOrNull(request.restrictionType());
        if (restrictionType == null)
        {
            throw new ServiceException("限制类型不能为空");
        }
        ScmSupplierConstants.requireOneOf(restrictionType, ScmSupplierRiskConstants.RESTRICTION_TYPES,
                "限制类型");
        String targetType = ScmSupplierConstants.requireOneOf(
                ScmSupplierConstants.upperOrNull(request.targetType()),
                ScmSupplierRiskConstants.RESTRICTION_TARGET_TYPES, "限制目标类型");
        String actionCode = ScmSupplierRiskConstants.requireActionCode(request.actionCode());
        String sourceType = ScmSupplierConstants.upperOrNull(request.sourceType());
        if (sourceType == null)
        {
            throw new ServiceException("限制来源类型不能为空");
        }
        ScmSupplierConstants.requireOneOf(sourceType, ScmSupplierRiskConstants.RESTRICTION_SOURCE_TYPES,
                "限制来源类型");
        Long targetId = request.targetId();
        if (targetId == null)
        {
            targetId = switch (targetType)
            {
                case "SUPPLIER" -> request.supplierId();
                case "MATERIAL", "SUPPLIER_MATERIAL" -> request.materialId();
                case "SOURCE" -> request.sourceId();
                case "SOURCE_SITE" -> request.sourceSiteId();
                case "RECEIVE_LOCATION" -> request.receiveLocationId();
                default -> null;
            };
        }
        Long materialId = request.materialId();
        if (materialId == null && "MATERIAL".equals(targetType))
        {
            materialId = targetId;
        }
        boolean immediate = Boolean.TRUE.equals(request.immediate());
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime effectiveAt = request.effectiveAt() == null ? now : request.effectiveAt();
        String status = immediate ? ScmSupplierRiskConstants.RESTRICTION_STATUS_ACTIVE
                : ScmSupplierRiskConstants.RESTRICTION_STATUS_PENDING;
        Long restrictionId = IdWorker.getId();
        String restrictionCode = numberService.next(
                ScmSupplierRiskConstants.NUMBER_RULE_RESTRICTION, restrictionId);
        ScmSupplierBusinessRestriction restriction = new ScmSupplierBusinessRestriction();
        restriction.setId(restrictionId);
        restriction.setRestrictionCode(restrictionCode);
        restriction.setSupplierId(request.supplierId());
        restriction.setRestrictionType(restrictionType);
        restriction.setTargetType(targetType);
        restriction.setTargetId(targetId);
        restriction.setMaterialId(materialId);
        restriction.setSourceId(request.sourceId());
        restriction.setSourceSiteId(request.sourceSiteId());
        restriction.setReceiveLocationId(request.receiveLocationId());
        restriction.setActionCode(actionCode);
        restriction.setSourceType(sourceType);
        restriction.setSourceIdRef(ScmSupplierConstants.trimToNull(request.sourceIdRef()));
        restriction.setRuleVersion(request.ruleVersion());
        restriction.setRestrictionStatus(status);
        restriction.setEffectiveAt(effectiveAt);
        restriction.setExpireAt(request.expireAt());
        restriction.setReleaseAt(null);
        restriction.setReleaseBy(null);
        restriction.setReleaseReason(null);
        restriction.setCreatedAt(now);
        try
        {
            restrictionMapper.insert(restriction);
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("供应商业务限制编码已存在，请重试", HttpStatus.CONFLICT);
        }
        ScmSupplierBusinessRestrictionHistory history = appendHistory(restrictionId, 1, null, status,
                immediate ? "CREATE_ACTIVE" : "CREATE_PENDING", operatorId, "创建业务限制", now);
        return new RestrictionDetailVO(RestrictionVO.from(restriction),
                List.of(RestrictionHistoryVO.from(history)));
    }

    @Override
    @Transactional
    public RestrictionDetailVO activateRestriction(Long restrictionId, OperationReasonRequest request,
            Long operatorId)
    {
        requireOperator(operatorId);
        ScmSupplierBusinessRestriction restriction = lockRestriction(restrictionId);
        String oldStatus = restriction.getRestrictionStatus();
        String target = ScmSupplierRiskConstants.RESTRICTION_STATUS_ACTIVE;
        ScmSupplierRiskConstants.validateRestrictionTransition(oldStatus, target);
        restriction.setRestrictionStatus(target);
        restrictionMapper.updateById(restriction);
        ScmSupplierBusinessRestrictionHistory history = appendHistory(restrictionId,
                nextHistoryNo(restrictionId), oldStatus, target, "ACTIVATE", operatorId,
                reasonOf(request), LocalDateTime.now());
        return new RestrictionDetailVO(RestrictionVO.from(restriction),
                List.of(RestrictionHistoryVO.from(history)));
    }

    @Override
    @Transactional
    public RestrictionDetailVO requestRelease(Long restrictionId, RestrictionReleaseRequest request,
            Long operatorId)
    {
        requireOperator(operatorId);
        ScmSupplierBusinessRestriction restriction = lockRestriction(restrictionId);
        String oldStatus = restriction.getRestrictionStatus();
        String target = ScmSupplierRiskConstants.RESTRICTION_STATUS_RELEASE_PENDING;
        ScmSupplierRiskConstants.validateRestrictionTransition(oldStatus, target);
        restriction.setRestrictionStatus(target);
        restrictionMapper.updateById(restriction);
        ScmSupplierBusinessRestrictionHistory history = appendHistory(restrictionId,
                nextHistoryNo(restrictionId), oldStatus, target, "REQUEST_RELEASE", operatorId,
                releaseReasonOf(request), LocalDateTime.now());
        return new RestrictionDetailVO(RestrictionVO.from(restriction),
                List.of(RestrictionHistoryVO.from(history)));
    }

    @Override
    @Transactional
    public RestrictionDetailVO releaseRestriction(Long restrictionId, RestrictionReleaseRequest request,
            Long operatorId)
    {
        requireOperator(operatorId);
        ScmSupplierBusinessRestriction restriction = lockRestriction(restrictionId);
        String oldStatus = restriction.getRestrictionStatus();
        String target = ScmSupplierRiskConstants.RESTRICTION_STATUS_RELEASED;
        ScmSupplierRiskConstants.validateRestrictionTransition(oldStatus, target);
        if ("RISK_EVENT".equals(ScmSupplierConstants.upperOrNull(restriction.getSourceType())))
        {
            Long eventId = parseLongOrNull(restriction.getSourceIdRef());
            ScmSupplierRiskEvent event = eventId == null ? null : eventMapper.selectById(eventId);
            String eventStatus = event == null ? null
                    : ScmSupplierConstants.upperOrNull(event.getEventStatus());
            if (eventStatus == null
                    || !ScmSupplierRiskConstants.RESOLVED_EVENT_STATUSES.contains(eventStatus))
            {
                throw new ServiceException("原始限制来源尚未解决，不能解除");
            }
        }
        LocalDateTime now = LocalDateTime.now();
        String reason = releaseReasonOf(request);
        restriction.setRestrictionStatus(target);
        restriction.setReleaseAt(now);
        restriction.setReleaseBy(operatorId);
        restriction.setReleaseReason(reason);
        restrictionMapper.updateById(restriction);
        ScmSupplierBusinessRestrictionHistory history = appendHistory(restrictionId,
                nextHistoryNo(restrictionId), oldStatus, target, "RELEASE", operatorId, reason, now);
        return new RestrictionDetailVO(RestrictionVO.from(restriction),
                List.of(RestrictionHistoryVO.from(history)));
    }

    @Override
    @Transactional
    public RestrictionDetailVO cancelRestriction(Long restrictionId, OperationReasonRequest request,
            Long operatorId)
    {
        requireOperator(operatorId);
        ScmSupplierBusinessRestriction restriction = lockRestriction(restrictionId);
        String oldStatus = restriction.getRestrictionStatus();
        String target = ScmSupplierRiskConstants.RESTRICTION_STATUS_CANCELLED;
        ScmSupplierRiskConstants.validateRestrictionTransition(oldStatus, target);
        restriction.setRestrictionStatus(target);
        restrictionMapper.updateById(restriction);
        ScmSupplierBusinessRestrictionHistory history = appendHistory(restrictionId,
                nextHistoryNo(restrictionId), oldStatus, target, "CANCEL", operatorId,
                reasonOf(request), LocalDateTime.now());
        return new RestrictionDetailVO(RestrictionVO.from(restriction),
                List.of(RestrictionHistoryVO.from(history)));
    }

    @Override
    @Transactional
    public RestrictionDetailVO expireRestriction(Long restrictionId, OperationReasonRequest request,
            Long operatorId)
    {
        requireOperator(operatorId);
        ScmSupplierBusinessRestriction restriction = lockRestriction(restrictionId);
        String oldStatus = restriction.getRestrictionStatus();
        String target = ScmSupplierRiskConstants.RESTRICTION_STATUS_EXPIRED;
        ScmSupplierRiskConstants.validateRestrictionTransition(oldStatus, target);
        restriction.setRestrictionStatus(target);
        restrictionMapper.updateById(restriction);
        ScmSupplierBusinessRestrictionHistory history = appendHistory(restrictionId,
                nextHistoryNo(restrictionId), oldStatus, target, "EXPIRE", operatorId,
                reasonOf(request), LocalDateTime.now());
        return new RestrictionDetailVO(RestrictionVO.from(restriction),
                List.of(RestrictionHistoryVO.from(history)));
    }

    private ScmSupplierBusinessRestriction lockRestriction(Long restrictionId)
    {
        ScmSupplierBusinessRestriction restriction = restrictionMapper.selectByIdForUpdate(restrictionId);
        if (restriction == null)
        {
            throw new ServiceException("供应商业务限制不存在", HttpStatus.NOT_FOUND);
        }
        return restriction;
    }

    private int nextHistoryNo(Long restrictionId)
    {
        Integer max = historyMapper.selectMaxTransitionNo(restrictionId);
        return (max == null ? 0 : max) + 1;
    }

    private ScmSupplierBusinessRestrictionHistory appendHistory(Long restrictionId, int transitionNo,
            String oldStatus, String newStatus, String operationType, Long operatorId, String reason,
            LocalDateTime operatedAt)
    {
        ScmSupplierBusinessRestrictionHistory history = new ScmSupplierBusinessRestrictionHistory();
        history.setId(IdWorker.getId());
        history.setRestrictionId(restrictionId);
        history.setTransitionNo(transitionNo);
        history.setOldStatus(oldStatus);
        history.setNewStatus(newStatus);
        history.setOperationType(operationType);
        history.setOperatorId(operatorId);
        history.setOperationReason(reason);
        history.setOperatedAt(operatedAt);
        historyMapper.insert(history);
        return history;
    }

    private static String reasonOf(OperationReasonRequest request)
    {
        return request == null ? null : ScmSupplierConstants.trimToNull(request.reason());
    }

    private static String releaseReasonOf(RestrictionReleaseRequest request)
    {
        return request == null ? null : ScmSupplierConstants.trimToNull(request.reason());
    }

    private static Long parseLongOrNull(String value)
    {
        String trimmed = ScmSupplierConstants.trimToNull(value);
        if (trimmed == null)
        {
            return null;
        }
        try
        {
            return Long.parseLong(trimmed);
        }
        catch (NumberFormatException e)
        {
            return null;
        }
    }

    private static void requireOperator(Long operatorId)
    {
        if (operatorId == null)
        {
            throw new ServiceException("操作人不能为空");
        }
    }
}
