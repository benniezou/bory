package com.bory.scm.supplier.outsourcing.service.impl;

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
import com.bory.scm.supplier.master.support.ScmSnapshotSupport;
import com.bory.scm.supplier.outsourcing.constants.ScmOutsourcingConstants;
import com.bory.scm.supplier.outsourcing.domain.ScmOutsourcingMaterialFeedback;
import com.bory.scm.supplier.outsourcing.domain.ScmOutsourcingOrder;
import com.bory.scm.supplier.outsourcing.domain.ScmOutsourcingProgress;
import com.bory.scm.supplier.outsourcing.domain.ScmOutsourcingTaskRel;
import com.bory.scm.supplier.outsourcing.dto.ScmOutsourcingDtos.MaterialFeedbackRequest;
import com.bory.scm.supplier.outsourcing.dto.ScmOutsourcingDtos.OrderQuery;
import com.bory.scm.supplier.outsourcing.dto.ScmOutsourcingDtos.OrderSyncRequest;
import com.bory.scm.supplier.outsourcing.dto.ScmOutsourcingDtos.ProgressCreateRequest;
import com.bory.scm.supplier.outsourcing.dto.ScmOutsourcingDtos.ProgressReviewRequest;
import com.bory.scm.supplier.outsourcing.dto.ScmOutsourcingDtos.TaskRelationRequest;
import com.bory.scm.supplier.outsourcing.mapper.ScmOutsourcingMaterialFeedbackMapper;
import com.bory.scm.supplier.outsourcing.mapper.ScmOutsourcingOrderMapper;
import com.bory.scm.supplier.outsourcing.mapper.ScmOutsourcingProgressMapper;
import com.bory.scm.supplier.outsourcing.mapper.ScmOutsourcingTaskRelMapper;
import com.bory.scm.supplier.outsourcing.service.IScmOutsourcingService;
import com.bory.scm.supplier.outsourcing.vo.ScmOutsourcingVOs.MaterialFeedbackVO;
import com.bory.scm.supplier.outsourcing.vo.ScmOutsourcingVOs.OrderDetailVO;
import com.bory.scm.supplier.outsourcing.vo.ScmOutsourcingVOs.OrderVO;
import com.bory.scm.supplier.outsourcing.vo.ScmOutsourcingVOs.ProgressVO;
import com.bory.scm.supplier.outsourcing.vo.ScmOutsourcingVOs.TaskRelationVO;

@Service
public class ScmOutsourcingServiceImpl implements IScmOutsourcingService
{
    private final ScmOutsourcingOrderMapper orderMapper;
    private final ScmOutsourcingProgressMapper progressMapper;
    private final ScmOutsourcingMaterialFeedbackMapper feedbackMapper;
    private final ScmOutsourcingTaskRelMapper taskRelMapper;
    private final ScmNumberService numberService;

    public ScmOutsourcingServiceImpl(ScmOutsourcingOrderMapper orderMapper,
            ScmOutsourcingProgressMapper progressMapper,
            ScmOutsourcingMaterialFeedbackMapper feedbackMapper,
            ScmOutsourcingTaskRelMapper taskRelMapper, ScmNumberService numberService)
    {
        this.orderMapper = orderMapper;
        this.progressMapper = progressMapper;
        this.feedbackMapper = feedbackMapper;
        this.taskRelMapper = taskRelMapper;
        this.numberService = numberService;
    }

    @Override
    public IPage<OrderVO> pageOrders(Page<ScmOutsourcingOrder> page, OrderQuery query)
    {
        LambdaQueryWrapper<ScmOutsourcingOrder> wrapper = new LambdaQueryWrapper<>();
        if (query != null)
        {
            String keyword = ScmSupplierConstants.trimToNull(query.getKeyword());
            if (keyword != null)
            {
                wrapper.and(w -> w.like(ScmOutsourcingOrder::getOutsourcingCode, keyword)
                        .or().like(ScmOutsourcingOrder::getSourceOrderCode, keyword));
            }
            if (query.getSupplierId() != null)
            {
                wrapper.eq(ScmOutsourcingOrder::getSupplierId, query.getSupplierId());
            }
            String status = ScmSupplierConstants.upperOrNull(query.getCollaborationStatus());
            if (status != null)
            {
                wrapper.eq(ScmOutsourcingOrder::getCollaborationStatus,
                        ScmOutsourcingConstants.requireOneOf(status,
                                ScmOutsourcingConstants.COLLABORATION_STATUSES, "协同状态"));
            }
        }
        wrapper.orderByDesc(ScmOutsourcingOrder::getCreatedAt)
                .orderByDesc(ScmOutsourcingOrder::getId);
        return orderMapper.selectPage(page, wrapper).convert(OrderVO::from);
    }

    @Override
    public OrderDetailVO orderDetail(Long orderId)
    {
        ScmOutsourcingOrder order = orderMapper.selectById(orderId);
        if (order == null)
        {
            throw new ServiceException("委外协同订单不存在", HttpStatus.NOT_FOUND);
        }
        List<ScmOutsourcingProgress> progressList = progressMapper.selectByOrderId(orderId);
        List<ScmOutsourcingMaterialFeedback> feedbacks = feedbackMapper.selectByOrderId(orderId);
        List<ScmOutsourcingTaskRel> relations = taskRelMapper.selectByOrderId(orderId);
        return new OrderDetailVO(OrderVO.from(order),
                progressList == null ? List.of()
                        : progressList.stream().map(ProgressVO::from).toList(),
                feedbacks == null ? List.of()
                        : feedbacks.stream().map(MaterialFeedbackVO::from).toList(),
                relations == null ? List.of()
                        : relations.stream().map(TaskRelationVO::from).toList());
    }

    @Override
    @Transactional
    public OrderVO syncOrder(OrderSyncRequest request)
    {
        if (request == null)
        {
            throw new ServiceException("委外订单同步请求不能为空");
        }
        String sourceSystem = ScmSupplierConstants.upperOrNull(request.sourceSystem());
        if (!"PUR".equals(sourceSystem))
        {
            throw new ServiceException("委外协同来源系统必须是PUR");
        }
        if (StringUtils.isBlank(request.sourceOrderId())
                || StringUtils.isBlank(request.sourceOrderCode())
                || StringUtils.isBlank(request.sourceVersion()))
        {
            throw new ServiceException("来源订单ID、编号和版本不能为空");
        }
        if (request.supplierId() == null)
        {
            throw new ServiceException("委外供应商不能为空");
        }
        String type = ScmOutsourcingConstants.requireOneOf(request.outsourcingType(),
                ScmOutsourcingConstants.OUTSOURCING_TYPES, "委外类型");
        if (request.plannedQuantity() == null
                || request.plannedQuantity().compareTo(BigDecimal.ZERO) <= 0)
        {
            throw new ServiceException("委外计划数量必须大于0");
        }
        if (request.completedQuantitySnapshot() != null
                && request.completedQuantitySnapshot().compareTo(BigDecimal.ZERO) < 0)
        {
            throw new ServiceException("完成数量快照不能小于0");
        }
        String sourceOrderId = request.sourceOrderId().trim();
        String sourceOrderLineId = ScmSupplierConstants.trimToNull(request.sourceOrderLineId());
        String sourceVersion = request.sourceVersion().trim();
        LocalDateTime now = LocalDateTime.now();
        ScmOutsourcingOrder existing = orderMapper.selectBySourceLine(sourceSystem,
                sourceOrderId, sourceOrderLineId);
        if (existing == null)
        {
            Long id = IdWorker.getId();
            ScmOutsourcingOrder order = new ScmOutsourcingOrder();
            order.setId(id);
            order.setOutsourcingCode(
                    numberService.next(ScmOutsourcingConstants.NUMBER_RULE_ORDER, id));
            order.setSourceSystem(sourceSystem);
            order.setSourceOrderId(sourceOrderId);
            order.setSourceOrderCode(request.sourceOrderCode().trim());
            order.setSourceOrderLineId(sourceOrderLineId);
            order.setSourceVersion(sourceVersion);
            order.setSupplierId(request.supplierId());
            order.setSourceId(request.sourceId());
            order.setSourceSiteId(request.sourceSiteId());
            order.setMaterialId(request.materialId());
            order.setOutsourcingType(type);
            order.setPlannedQuantity(request.plannedQuantity());
            order.setCompletedQuantitySnapshot(BigDecimal.ZERO);
            order.setPlannedStartAt(request.plannedStartAt());
            order.setPlannedFinishAt(request.plannedFinishAt());
            order.setCollaborationStatus("WAITING_CONFIRMATION");
            order.setCreatedAt(now);
            order.setUpdatedAt(now);
            try
            {
                orderMapper.insert(order);
            }
            catch (DuplicateKeyException ex)
            {
                throw new ServiceException("委外协同订单已存在", HttpStatus.CONFLICT);
            }
            return OrderVO.from(order);
        }
        if (!isVersionNewer(sourceVersion, existing.getSourceVersion()))
        {
            throw new ServiceException("来源订单版本不是最新版本，拒绝旧版本覆盖");
        }
        existing.setSourceOrderCode(request.sourceOrderCode().trim());
        existing.setSourceVersion(sourceVersion);
        existing.setSupplierId(request.supplierId());
        existing.setSourceId(request.sourceId());
        existing.setSourceSiteId(request.sourceSiteId());
        existing.setMaterialId(request.materialId());
        existing.setOutsourcingType(type);
        existing.setPlannedQuantity(request.plannedQuantity());
        existing.setCompletedQuantitySnapshot(request.completedQuantitySnapshot() == null
                ? existing.getCompletedQuantitySnapshot()
                : request.completedQuantitySnapshot());
        existing.setPlannedStartAt(request.plannedStartAt());
        existing.setPlannedFinishAt(request.plannedFinishAt());
        existing.setUpdatedAt(now);
        orderMapper.updateById(existing);
        return OrderVO.from(existing);
    }

    @Override
    @Transactional
    public ProgressVO submitProgress(Long orderId, ProgressCreateRequest request)
    {
        if (request == null)
        {
            throw new ServiceException("委外进度请求不能为空");
        }
        ScmOutsourcingOrder order = orderMapper.selectById(orderId);
        if (order == null)
        {
            throw new ServiceException("委外协同订单不存在", HttpStatus.NOT_FOUND);
        }
        String sourceRequestId = ScmSupplierConstants.trimToNull(request.sourceRequestId());
        if (sourceRequestId != null)
        {
            ScmOutsourcingProgress existing = progressMapper.selectBySourceRequest(orderId,
                    sourceRequestId);
            if (existing != null)
            {
                return ProgressVO.from(existing);
            }
        }
        String stage = ScmOutsourcingConstants.requireOneOf(request.progressStage(),
                ScmOutsourcingConstants.PROGRESS_STAGES, "进度阶段");
        String submitterType = ScmOutsourcingConstants.requireOneOf(request.submittedByType(),
                ScmOutsourcingConstants.SUBMITTER_TYPES, "提交人类型");
        if (StringUtils.isBlank(request.submittedById()) || request.submittedAt() == null)
        {
            throw new ServiceException("提交人和提交时间不能为空");
        }
        requireNonNegative(request.plannedQuantity(), "计划数量不能小于0");
        requireNonNegative(request.completedQuantity(), "已完成数量不能小于0");
        requireNonNegative(request.reportedQuantity(), "本次报告数量不能小于0");
        int delayFlag = request.delayFlag() == null ? 0 : request.delayFlag();
        if (delayFlag != 0 && delayFlag != 1)
        {
            throw new ServiceException("是否延期只能是0或1");
        }
        LocalDateTime now = LocalDateTime.now();
        int round = progressMapper.selectMaxRound(orderId) + 1;
        Long id = IdWorker.getId();
        ScmOutsourcingProgress progress = new ScmOutsourcingProgress();
        progress.setId(id);
        progress.setProgressCode(
                numberService.next(ScmOutsourcingConstants.NUMBER_RULE_PROGRESS, id));
        progress.setOutsourcingOrderId(orderId);
        progress.setSupplierId(order.getSupplierId());
        progress.setProgressRound(round);
        progress.setProgressStage(stage);
        progress.setPlannedQuantity(request.plannedQuantity());
        progress.setCompletedQuantity(request.completedQuantity());
        progress.setReportedQuantity(request.reportedQuantity());
        progress.setExpectedFinishAt(request.expectedFinishAt());
        progress.setActualFinishAt(request.actualFinishAt());
        progress.setProgressDescription(
                ScmSupplierConstants.trimToNull(request.progressDescription()));
        progress.setDelayFlag(delayFlag);
        progress.setDelayReason(ScmSupplierConstants.trimToNull(request.delayReason()));
        progress.setSourceRequestId(sourceRequestId);
        progress.setSubmittedByType(submitterType);
        progress.setSubmittedById(request.submittedById().trim());
        progress.setSubmittedAt(request.submittedAt());
        progress.setReviewStatus("SUBMITTED");
        progress.setCreatedAt(now);
        try
        {
            progressMapper.insert(progress);
        }
        catch (DuplicateKeyException ex)
        {
            if (sourceRequestId != null)
            {
                ScmOutsourcingProgress replay = progressMapper.selectBySourceRequest(orderId,
                        sourceRequestId);
                if (replay != null)
                {
                    return ProgressVO.from(replay);
                }
            }
            throw new ServiceException("委外进度轮次冲突", HttpStatus.CONFLICT);
        }
        order.setLastProgressAt(request.submittedAt());
        order.setUpdatedAt(now);
        orderMapper.updateById(order);
        return ProgressVO.from(progress);
    }

    @Override
    @Transactional
    public ProgressVO reviewProgress(Long progressId, ProgressReviewRequest request,
            Long reviewerId)
    {
        ScmOutsourcingConstants.requireOperator(reviewerId);
        if (request == null)
        {
            throw new ServiceException("进度审核请求不能为空");
        }
        String decision = ScmSupplierConstants.upperOrNull(request.reviewDecision());
        if (!"ACCEPTED".equals(decision) && !"REJECTED".equals(decision))
        {
            throw new ServiceException("审核决定只能是ACCEPTED或REJECTED");
        }
        ScmOutsourcingProgress progress = progressMapper.selectByIdForUpdate(progressId);
        if (progress == null)
        {
            throw new ServiceException("委外进度反馈不存在", HttpStatus.NOT_FOUND);
        }
        if (!"SUBMITTED".equals(progress.getReviewStatus()))
        {
            throw new ServiceException("进度反馈已处理，不能重复审核");
        }
        progress.setReviewStatus(decision);
        progress.setReviewedBy(reviewerId);
        progress.setReviewedAt(LocalDateTime.now());
        progressMapper.updateById(progress);
        return ProgressVO.from(progress);
    }

    @Override
    @Transactional
    public MaterialFeedbackVO recordMaterialFeedback(MaterialFeedbackRequest request)
    {
        if (request == null)
        {
            throw new ServiceException("委外物料反馈请求不能为空");
        }
        if (request.outsourcingOrderId() == null)
        {
            throw new ServiceException("委外协同订单不能为空");
        }
        ScmOutsourcingOrder order = orderMapper.selectById(request.outsourcingOrderId());
        if (order == null)
        {
            throw new ServiceException("委外协同订单不存在", HttpStatus.NOT_FOUND);
        }
        if (request.supplierId() == null
                || !request.supplierId().equals(order.getSupplierId()))
        {
            throw new ServiceException("供应商与委外协同订单不匹配");
        }
        if (request.materialId() == null
                || StringUtils.isBlank(request.materialCodeSnapshot()))
        {
            throw new ServiceException("物料和物料编码不能为空");
        }
        String type = ScmOutsourcingConstants.requireOneOf(request.feedbackType(),
                ScmOutsourcingConstants.MATERIAL_FEEDBACK_TYPES, "物料反馈类型");
        if (request.feedbackQuantity() == null
                || request.feedbackQuantity().compareTo(BigDecimal.ZERO) < 0)
        {
            throw new ServiceException("反馈数量不能小于0");
        }
        if (StringUtils.isBlank(request.unitCode()))
        {
            throw new ServiceException("计量单位不能为空");
        }
        if (request.occurredAt() == null)
        {
            throw new ServiceException("业务发生时间不能为空");
        }
        String submitterType = ScmOutsourcingConstants.requireOneOf(request.submittedByType(),
                ScmOutsourcingConstants.SUBMITTER_TYPES, "提交人类型");
        if (StringUtils.isBlank(request.submittedById()))
        {
            throw new ServiceException("提交人不能为空");
        }
        String sourceSystem = ScmSupplierConstants.upperOrNull(request.sourceSystem());
        String sourceEventId = ScmSupplierConstants.trimToNull(request.sourceEventId());
        if (sourceSystem != null && sourceEventId != null)
        {
            ScmOutsourcingMaterialFeedback existing = feedbackMapper
                    .selectBySourceEvent(sourceSystem, sourceEventId);
            if (existing != null)
            {
                return MaterialFeedbackVO.from(existing);
            }
        }
        LocalDateTime now = LocalDateTime.now();
        Long id = IdWorker.getId();
        ScmOutsourcingMaterialFeedback feedback = new ScmOutsourcingMaterialFeedback();
        feedback.setId(id);
        feedback.setFeedbackCode(numberService.next(
                ScmOutsourcingConstants.NUMBER_RULE_MATERIAL_FEEDBACK, id));
        feedback.setOutsourcingOrderId(order.getId());
        feedback.setSupplierId(request.supplierId());
        feedback.setMaterialId(request.materialId());
        feedback.setMaterialCodeSnapshot(request.materialCodeSnapshot().trim());
        feedback.setFeedbackType(type);
        feedback.setSourceSystem(sourceSystem);
        feedback.setSourceEventId(sourceEventId);
        feedback.setSourceDocumentId(
                ScmSupplierConstants.trimToNull(request.sourceDocumentId()));
        feedback.setWmsTransactionId(
                ScmSupplierConstants.trimToNull(request.wmsTransactionId()));
        feedback.setBatchNo(ScmSupplierConstants.trimToNull(request.batchNo()));
        feedback.setFeedbackQuantity(request.feedbackQuantity());
        feedback.setUnitCode(request.unitCode().trim());
        feedback.setFeedbackStatus("SUBMITTED");
        feedback.setOccurredAt(request.occurredAt());
        feedback.setSubmittedByType(submitterType);
        feedback.setSubmittedById(request.submittedById().trim());
        feedback.setFeedbackSnapshot(ScmSnapshotSupport.build(request).json());
        feedback.setCreatedAt(now);
        try
        {
            feedbackMapper.insert(feedback);
        }
        catch (DuplicateKeyException ex)
        {
            if (sourceSystem != null && sourceEventId != null)
            {
                ScmOutsourcingMaterialFeedback replay = feedbackMapper
                        .selectBySourceEvent(sourceSystem, sourceEventId);
                if (replay != null)
                {
                    return MaterialFeedbackVO.from(replay);
                }
            }
            throw new ServiceException("委外物料反馈事件重复", HttpStatus.CONFLICT);
        }
        return MaterialFeedbackVO.from(feedback);
    }

    @Override
    public List<MaterialFeedbackVO> listMaterialFeedbacks(Long orderId)
    {
        List<ScmOutsourcingMaterialFeedback> list = feedbackMapper.selectByOrderId(orderId);
        return list == null ? List.of() : list.stream().map(MaterialFeedbackVO::from).toList();
    }

    @Override
    @Transactional
    public TaskRelationVO relateMesTask(Long orderId, TaskRelationRequest request)
    {
        if (request == null)
        {
            throw new ServiceException("MES任务关联请求不能为空");
        }
        if (orderMapper.selectById(orderId) == null)
        {
            throw new ServiceException("委外协同订单不存在", HttpStatus.NOT_FOUND);
        }
        String sourceSystem = ScmSupplierConstants.upperOrNull(request.sourceSystem());
        if (sourceSystem == null)
        {
            sourceSystem = "MES";
        }
        if (StringUtils.isBlank(request.mesTaskId()))
        {
            throw new ServiceException("MES任务ID不能为空");
        }
        String relationType = ScmOutsourcingConstants.requireOneOf(request.relationType(),
                ScmOutsourcingConstants.TASK_RELATION_TYPES, "关联类型");
        if (request.relatedQuantity() != null
                && request.relatedQuantity().compareTo(BigDecimal.ZERO) <= 0)
        {
            throw new ServiceException("关联数量必须大于0");
        }
        String mesTaskId = request.mesTaskId().trim();
        if (taskRelMapper.selectByOrderAndTask(orderId, mesTaskId) != null)
        {
            throw new ServiceException("MES任务关联已存在", HttpStatus.CONFLICT);
        }
        LocalDateTime now = LocalDateTime.now();
        ScmOutsourcingTaskRel relation = new ScmOutsourcingTaskRel();
        relation.setId(IdWorker.getId());
        relation.setOutsourcingOrderId(orderId);
        relation.setSourceSystem(sourceSystem);
        relation.setMesTaskId(mesTaskId);
        relation.setMesTaskCode(ScmSupplierConstants.trimToNull(request.mesTaskCode()));
        relation.setMesTaskVersion(ScmSupplierConstants.trimToNull(request.mesTaskVersion()));
        relation.setRelationType(relationType);
        relation.setRelatedQuantity(request.relatedQuantity());
        relation.setRelationStatus("ACTIVE");
        relation.setCreatedAt(now);
        try
        {
            taskRelMapper.insert(relation);
        }
        catch (DuplicateKeyException ex)
        {
            throw new ServiceException("MES任务关联已存在", HttpStatus.CONFLICT);
        }
        return TaskRelationVO.from(relation);
    }

    @Override
    public List<TaskRelationVO> listTaskRelations(Long orderId)
    {
        List<ScmOutsourcingTaskRel> list = taskRelMapper.selectByOrderId(orderId);
        return list == null ? List.of() : list.stream().map(TaskRelationVO::from).toList();
    }

    private static void requireNonNegative(BigDecimal value, String message)
    {
        if (value != null && value.compareTo(BigDecimal.ZERO) < 0)
        {
            throw new ServiceException(message);
        }
    }

    private static boolean isVersionNewer(String incoming, String existing)
    {
        if (StringUtils.isBlank(existing))
        {
            return true;
        }
        if (StringUtils.isNumeric(incoming) && StringUtils.isNumeric(existing))
        {
            return new BigDecimal(incoming).compareTo(new BigDecimal(existing)) > 0;
        }
        return incoming.compareTo(existing) > 0;
    }
}
