package com.bory.scm.supplier.quality.service.impl;

import java.math.BigDecimal;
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
import com.bory.common.utils.StringUtils;
import com.bory.scm.supplier.master.constants.ScmSupplierConstants;
import com.bory.scm.supplier.master.support.ScmNumberService;
import com.bory.scm.supplier.quality.constants.ScmSupplierQualityConstants;
import com.bory.scm.supplier.quality.domain.ScmSupplierQualityAction;
import com.bory.scm.supplier.quality.domain.ScmSupplierQualityIssue;
import com.bory.scm.supplier.quality.domain.ScmSupplierQualityIssueRel;
import com.bory.scm.supplier.quality.domain.ScmSupplierQualityResponse;
import com.bory.scm.supplier.quality.dto.ScmSupplierQualityDtos.ActionCreateRequest;
import com.bory.scm.supplier.quality.dto.ScmSupplierQualityDtos.IssueCreateRequest;
import com.bory.scm.supplier.quality.dto.ScmSupplierQualityDtos.IssueQuery;
import com.bory.scm.supplier.quality.dto.ScmSupplierQualityDtos.ResponsibilityRequest;
import com.bory.scm.supplier.quality.dto.ScmSupplierQualityDtos.ResponseCreateRequest;
import com.bory.scm.supplier.quality.dto.ScmSupplierQualityDtos.ResponseReviewRequest;
import com.bory.scm.supplier.quality.mapper.ScmSupplierQualityActionMapper;
import com.bory.scm.supplier.quality.mapper.ScmSupplierQualityIssueMapper;
import com.bory.scm.supplier.quality.mapper.ScmSupplierQualityIssueRelMapper;
import com.bory.scm.supplier.quality.mapper.ScmSupplierQualityResponseMapper;
import com.bory.scm.supplier.quality.service.IScmSupplierQualityService;
import com.bory.scm.supplier.quality.vo.ScmSupplierQualityVOs.ActionVO;
import com.bory.scm.supplier.quality.vo.ScmSupplierQualityVOs.IssueDetailVO;
import com.bory.scm.supplier.quality.vo.ScmSupplierQualityVOs.IssueVO;
import com.bory.scm.supplier.quality.vo.ScmSupplierQualityVOs.ResponsibilityVO;
import com.bory.scm.supplier.quality.vo.ScmSupplierQualityVOs.ResponseVO;

@Service
public class ScmSupplierQualityServiceImpl implements IScmSupplierQualityService
{
    private final ScmSupplierQualityIssueMapper issueMapper;
    private final ScmSupplierQualityResponseMapper responseMapper;
    private final ScmSupplierQualityActionMapper actionMapper;
    private final ScmSupplierQualityIssueRelMapper relMapper;
    private final ScmNumberService numberService;

    public ScmSupplierQualityServiceImpl(ScmSupplierQualityIssueMapper issueMapper,
            ScmSupplierQualityResponseMapper responseMapper,
            ScmSupplierQualityActionMapper actionMapper,
            ScmSupplierQualityIssueRelMapper relMapper, ScmNumberService numberService)
    {
        this.issueMapper = issueMapper;
        this.responseMapper = responseMapper;
        this.actionMapper = actionMapper;
        this.relMapper = relMapper;
        this.numberService = numberService;
    }

    @Override
    public IPage<IssueVO> pageIssues(Page<ScmSupplierQualityIssue> page, IssueQuery query)
    {
        LambdaQueryWrapper<ScmSupplierQualityIssue> wrapper = new LambdaQueryWrapper<>();
        if (query != null)
        {
            String keyword = ScmSupplierConstants.trimToNull(query.getKeyword());
            if (keyword != null)
            {
                wrapper.and(w -> w.like(ScmSupplierQualityIssue::getIssueCode, keyword)
                        .or().like(ScmSupplierQualityIssue::getSourceIssueCode, keyword));
            }
            if (query.getSupplierId() != null)
            {
                wrapper.eq(ScmSupplierQualityIssue::getSupplierId, query.getSupplierId());
            }
            String status = ScmSupplierConstants.upperOrNull(query.getIssueStatus());
            if (status != null)
            {
                wrapper.eq(ScmSupplierQualityIssue::getIssueStatus,
                        ScmSupplierQualityConstants.requireOneOf(status,
                                ScmSupplierQualityConstants.ISSUE_STATUSES, "问题状态"));
            }
        }
        wrapper.orderByDesc(ScmSupplierQualityIssue::getCreatedAt)
                .orderByDesc(ScmSupplierQualityIssue::getId);
        return issueMapper.selectPage(page, wrapper).convert(IssueVO::from);
    }

    @Override
    public IssueDetailVO issueDetail(Long issueId)
    {
        ScmSupplierQualityIssue issue = issueMapper.selectById(issueId);
        if (issue == null)
        {
            throw new ServiceException("供应商质量问题不存在", HttpStatus.NOT_FOUND);
        }
        List<ScmSupplierQualityIssueRel> rels = relMapper.selectByIssueId(issueId);
        List<ScmSupplierQualityResponse> responses = responseMapper.selectByIssueId(issueId);
        List<ScmSupplierQualityAction> actions = actionMapper.selectByIssueId(issueId);
        return new IssueDetailVO(IssueVO.from(issue),
                rels == null ? List.of()
                        : rels.stream().map(ResponsibilityVO::from).toList(),
                responses == null ? List.of()
                        : responses.stream().map(ResponseVO::from).toList(),
                actions == null ? List.of()
                        : actions.stream().map(ActionVO::from).toList());
    }

    @Override
    @Transactional
    public IssueVO createIssue(IssueCreateRequest request)
    {
        if (request == null)
        {
            throw new ServiceException("质量问题请求不能为空");
        }
        String sourceSystem = ScmSupplierConstants.upperOrNull(request.sourceSystem());
        if (sourceSystem == null || StringUtils.isBlank(request.sourceIssueId()))
        {
            throw new ServiceException("来源系统和来源问题ID不能为空");
        }
        if (StringUtils.isBlank(request.issueType()) || StringUtils.isBlank(request.issueLevel())
                || StringUtils.isBlank(request.issueDescription()))
        {
            throw new ServiceException("问题类型、严重程度和问题描述不能为空");
        }
        if (request.discoveredAt() == null)
        {
            throw new ServiceException("发现时间不能为空");
        }
        if (request.affectedQuantity() != null
                && request.affectedQuantity().compareTo(BigDecimal.ZERO) < 0)
        {
            throw new ServiceException("影响数量不能小于0");
        }
        String sourceIssueId = request.sourceIssueId().trim();
        ScmSupplierQualityIssue existing = issueMapper.selectBySourceIssue(sourceSystem,
                sourceIssueId);
        if (existing != null)
        {
            return IssueVO.from(existing);
        }
        LocalDateTime now = LocalDateTime.now();
        Long id = IdWorker.getId();
        ScmSupplierQualityIssue issue = new ScmSupplierQualityIssue();
        issue.setId(id);
        issue.setIssueCode(numberService.next(ScmSupplierQualityConstants.NUMBER_RULE_ISSUE, id));
        issue.setSourceSystem(sourceSystem);
        issue.setSourceIssueId(sourceIssueId);
        issue.setSourceIssueCode(ScmSupplierConstants.trimToNull(request.sourceIssueCode()));
        issue.setSourceVersion(ScmSupplierConstants.trimToNull(request.sourceVersion()));
        issue.setIssueType(request.issueType().trim());
        issue.setIssueLevel(request.issueLevel().trim());
        issue.setMaterialId(request.materialId());
        issue.setSupplierId(request.supplierId());
        issue.setSupplierBatchNo(ScmSupplierConstants.trimToNull(request.supplierBatchNo()));
        issue.setManufacturerBatchNo(
                ScmSupplierConstants.trimToNull(request.manufacturerBatchNo()));
        issue.setSourceId(request.sourceId());
        issue.setSourceSiteId(request.sourceSiteId());
        issue.setAsnId(request.asnId());
        issue.setAsnLineId(request.asnLineId());
        issue.setIssueDescription(request.issueDescription().trim());
        issue.setAffectedQuantity(request.affectedQuantity());
        issue.setIssueStatus("OPEN");
        issue.setDiscoveredAt(request.discoveredAt());
        issue.setCreatedAt(now);
        try
        {
            issueMapper.insert(issue);
        }
        catch (DuplicateKeyException ex)
        {
            ScmSupplierQualityIssue replay = issueMapper.selectBySourceIssue(sourceSystem,
                    sourceIssueId);
            if (replay != null)
            {
                return IssueVO.from(replay);
            }
            throw new ServiceException("来源质量问题已存在", HttpStatus.CONFLICT);
        }
        return IssueVO.from(issue);
    }

    @Override
    @Transactional
    public ResponsibilityVO addResponsibility(Long issueId, ResponsibilityRequest request)
    {
        if (request == null || request.supplierId() == null)
        {
            throw new ServiceException("责任供应商不能为空");
        }
        if (issueMapper.selectById(issueId) == null)
        {
            throw new ServiceException("供应商质量问题不存在", HttpStatus.NOT_FOUND);
        }
        String type = ScmSupplierQualityConstants.requireOneOf(request.responsibilityType(),
                ScmSupplierQualityConstants.RESPONSIBILITY_TYPES, "责任类型");
        String status = ScmSupplierQualityConstants.requireOneOf(request.responsibilityStatus(),
                ScmSupplierQualityConstants.RESPONSIBILITY_STATUSES, "责任认定状态");
        if (request.responsibilityRatio() != null && (request.responsibilityRatio()
                .compareTo(BigDecimal.ZERO) <= 0
                || request.responsibilityRatio().compareTo(BigDecimal.ONE) > 0))
        {
            throw new ServiceException("责任比例必须大于0且不超过1");
        }
        if (relMapper.selectByIssueSupplierType(issueId, request.supplierId(), type) != null)
        {
            throw new ServiceException("该供应商责任主体已存在", HttpStatus.CONFLICT);
        }
        List<ScmSupplierQualityIssueRel> existing = relMapper.selectByIssueId(issueId);
        BigDecimal total = BigDecimal.ZERO;
        if (existing != null)
        {
            for (ScmSupplierQualityIssueRel rel : existing)
            {
                if (rel.getResponsibilityRatio() != null)
                {
                    total = total.add(rel.getResponsibilityRatio());
                }
            }
        }
        if (request.responsibilityRatio() != null
                && total.add(request.responsibilityRatio()).compareTo(BigDecimal.ONE) > 0)
        {
            throw new ServiceException("责任比例合计不能超过1");
        }
        LocalDateTime now = LocalDateTime.now();
        ScmSupplierQualityIssueRel rel = new ScmSupplierQualityIssueRel();
        rel.setId(IdWorker.getId());
        rel.setIssueId(issueId);
        rel.setSupplierId(request.supplierId());
        rel.setResponsibilityType(type);
        rel.setResponsibilityRatio(request.responsibilityRatio());
        rel.setResponsibilityStatus(status);
        rel.setSourceId(request.sourceId());
        rel.setSourceSiteId(request.sourceSiteId());
        rel.setRemark(ScmSupplierConstants.trimToNull(request.remark()));
        if (request.confirmedBy() != null)
        {
            rel.setConfirmedBy(request.confirmedBy());
            rel.setConfirmedAt(now);
        }
        rel.setCreatedAt(now);
        try
        {
            relMapper.insert(rel);
        }
        catch (DuplicateKeyException ex)
        {
            throw new ServiceException("该供应商责任主体已存在", HttpStatus.CONFLICT);
        }
        return ResponsibilityVO.from(rel);
    }

    @Override
    @Transactional
    public ResponseVO submitResponse(Long issueId, ResponseCreateRequest request)
    {
        if (request == null || request.supplierId() == null)
        {
            throw new ServiceException("回复供应商不能为空");
        }
        String type = ScmSupplierQualityConstants.requireOneOf(request.responseType(),
                ScmSupplierQualityConstants.RESPONSE_TYPES, "回复类型");
        String submitterType = ScmSupplierQualityConstants.requireOneOf(request.submittedByType(),
                ScmSupplierQualityConstants.SUBMITTER_TYPES, "提交人类型");
        if (StringUtils.isBlank(request.submittedById()) || request.submittedAt() == null)
        {
            throw new ServiceException("提交人和提交时间不能为空");
        }
        String sourceRequestId = ScmSupplierConstants.trimToNull(request.sourceRequestId());
        if (sourceRequestId != null)
        {
            ScmSupplierQualityResponse existing = responseMapper
                    .selectBySourceRequest(sourceRequestId);
            if (existing != null)
            {
                return ResponseVO.from(existing);
            }
        }
        if (issueMapper.selectById(issueId) == null)
        {
            throw new ServiceException("供应商质量问题不存在", HttpStatus.NOT_FOUND);
        }
        LocalDateTime now = LocalDateTime.now();
        int round = responseMapper.selectMaxRound(issueId, request.supplierId()) + 1;
        Long id = IdWorker.getId();
        ScmSupplierQualityResponse response = new ScmSupplierQualityResponse();
        response.setId(id);
        response.setResponseCode(numberService.next(
                ScmSupplierQualityConstants.NUMBER_RULE_RESPONSE, id));
        response.setIssueId(issueId);
        response.setSupplierId(request.supplierId());
        response.setResponseRound(round);
        response.setResponseType(type);
        response.setProblemAnalysis(
                ScmSupplierConstants.trimToNull(request.problemAnalysis()));
        response.setContainmentAction(
                ScmSupplierConstants.trimToNull(request.containmentAction()));
        response.setCorrectiveAction(
                ScmSupplierConstants.trimToNull(request.correctiveAction()));
        response.setPreventiveAction(
                ScmSupplierConstants.trimToNull(request.preventiveAction()));
        response.setExpectedFinishAt(request.expectedFinishAt());
        response.setResponseStatus("SUBMITTED");
        response.setSourceRequestId(sourceRequestId);
        response.setSubmittedByType(submitterType);
        response.setSubmittedById(request.submittedById().trim());
        response.setSubmittedAt(request.submittedAt());
        response.setCreatedAt(now);
        try
        {
            responseMapper.insert(response);
        }
        catch (DuplicateKeyException ex)
        {
            if (sourceRequestId != null)
            {
                ScmSupplierQualityResponse replay = responseMapper
                        .selectBySourceRequest(sourceRequestId);
                if (replay != null)
                {
                    return ResponseVO.from(replay);
                }
            }
            throw new ServiceException("质量回复轮次或请求已存在", HttpStatus.CONFLICT);
        }
        return ResponseVO.from(response);
    }

    @Override
    @Transactional
    public ResponseVO reviewResponse(Long responseId, ResponseReviewRequest request,
            Long reviewerId)
    {
        ScmSupplierQualityConstants.requireOperator(reviewerId);
        if (request == null)
        {
            throw new ServiceException("回复审核请求不能为空");
        }
        String decision = ScmSupplierConstants.upperOrNull(request.reviewDecision());
        if (!"ACCEPTED".equals(decision) && !"REJECTED".equals(decision))
        {
            throw new ServiceException("审核决定只能是ACCEPTED或REJECTED");
        }
        ScmSupplierQualityResponse response = responseMapper.selectByIdForUpdate(responseId);
        if (response == null)
        {
            throw new ServiceException("质量回复不存在", HttpStatus.NOT_FOUND);
        }
        if (!"SUBMITTED".equals(response.getResponseStatus()))
        {
            throw new ServiceException("回复已审核或状态不允许审核");
        }
        LocalDateTime now = LocalDateTime.now();
        response.setResponseStatus(decision);
        response.setReviewedBy(reviewerId);
        response.setReviewedAt(now);
        response.setReviewRemark(ScmSupplierConstants.trimToNull(request.reviewRemark()));
        responseMapper.updateById(response);
        return ResponseVO.from(response);
    }

    @Override
    @Transactional
    public ActionVO createAction(Long issueId, ActionCreateRequest request)
    {
        if (request == null || request.supplierId() == null)
        {
            throw new ServiceException("整改供应商不能为空");
        }
        if (issueMapper.selectById(issueId) == null)
        {
            throw new ServiceException("供应商质量问题不存在", HttpStatus.NOT_FOUND);
        }
        if (request.responseId() != null)
        {
            ScmSupplierQualityResponse response = responseMapper.selectById(request.responseId());
            if (response == null || !issueId.equals(response.getIssueId()))
            {
                throw new ServiceException("整改来源回复不属于当前质量问题");
            }
        }
        String type = ScmSupplierQualityConstants.requireOneOf(request.actionType(),
                ScmSupplierQualityConstants.ACTION_TYPES, "整改类型");
        if (StringUtils.isBlank(request.actionDescription()) || request.plannedFinishAt() == null)
        {
            throw new ServiceException("整改内容和计划完成时间不能为空");
        }
        LocalDateTime now = LocalDateTime.now();
        Long id = IdWorker.getId();
        ScmSupplierQualityAction action = new ScmSupplierQualityAction();
        action.setId(id);
        action.setActionCode(numberService.next(
                ScmSupplierQualityConstants.NUMBER_RULE_ACTION, id));
        action.setIssueId(issueId);
        action.setResponseId(request.responseId());
        action.setSupplierId(request.supplierId());
        action.setActionType(type);
        action.setActionDescription(request.actionDescription().trim());
        action.setResponsibleContactId(request.responsibleContactId());
        action.setInternalOwnerId(request.internalOwnerId());
        action.setPlannedFinishAt(request.plannedFinishAt());
        action.setActionStatus("OPEN");
        action.setCreatedAt(now);
        action.setUpdatedAt(now);
        try
        {
            actionMapper.insert(action);
        }
        catch (DuplicateKeyException ex)
        {
            throw new ServiceException("整改行动编号冲突", HttpStatus.CONFLICT);
        }
        return ActionVO.from(action);
    }

    @Override
    @Transactional
    public ActionVO completeAction(Long actionId, Long evidenceFileId,
            LocalDateTime actualFinishAt)
    {
        ScmSupplierQualityAction action = actionMapper.selectByIdForUpdate(actionId);
        if (action == null)
        {
            throw new ServiceException("整改行动不存在", HttpStatus.NOT_FOUND);
        }
        if (!"OPEN".equals(action.getActionStatus())
                && !"IN_PROGRESS".equals(action.getActionStatus()))
        {
            throw new ServiceException("当前整改行动状态不允许完成");
        }
        LocalDateTime now = LocalDateTime.now();
        action.setActionStatus("COMPLETED");
        action.setEvidenceFileId(evidenceFileId);
        action.setActualFinishAt(actualFinishAt == null ? now : actualFinishAt);
        action.setUpdatedAt(now);
        actionMapper.updateById(action);
        return ActionVO.from(action);
    }
}
