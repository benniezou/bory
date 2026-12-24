package com.bory.qms.noncon.service.impl;

import java.util.LinkedHashMap;
import com.bory.common.json.BoryJson;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.qms.constant.QualityStatus;
import com.bory.qms.inspection.domain.InspectionDefect;
import com.bory.qms.inspection.domain.InspectionOrder;
import com.bory.qms.inspection.domain.InspectionResult;
import com.bory.qms.inspection.domain.InspectionTask;
import com.bory.qms.noncon.domain.Nonconformance;
import com.bory.qms.noncon.domain.NonconformanceAction;
import com.bory.qms.noncon.domain.NonconformanceDisposition;
import com.bory.qms.hold.domain.QualityHold;
import com.bory.qms.noncon.domain.dto.ActionCompleteDTO;
import com.bory.qms.noncon.domain.dto.DispositionApproveDTO;
import com.bory.qms.noncon.domain.dto.DispositionCreateDTO;
import com.bory.qms.hold.domain.dto.HoldCreateDTO;
import com.bory.qms.noncon.domain.dto.NcrCreateDTO;
import com.bory.qms.inspection.mapper.InspectionDefectMapper;
import com.bory.qms.inspection.mapper.InspectionOrderMapper;
import com.bory.qms.inspection.mapper.InspectionResultMapper;
import com.bory.qms.inspection.mapper.InspectionTaskMapper;
import com.bory.qms.noncon.mapper.NonconformanceActionMapper;
import com.bory.qms.noncon.mapper.NonconformanceDispositionMapper;
import com.bory.qms.noncon.mapper.NonconformanceMapper;
import com.bory.qms.noncon.service.INonconformanceService;
import com.bory.qms.hold.service.IQualityHoldService;
import com.bory.qms.outbox.service.IQualityOutboxService;
import com.bory.qms.statuslog.service.IStatusLogService;
import com.bory.system.service.IBusinessCodeService;

/**
 * 不合格品管理实现
 * <p>
 * 数量闭合规则：活动处置数量合计 ≤ 不合格数量；关闭时必须处置全部完成且
 * 完成数量合计 = 不合格数量，并且不存在活动质量冻结。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
@Service
public class NonconformanceServiceImpl implements INonconformanceService
{
    private static final List<String> DISPOSITION_TYPES = List.of(
            "RETURN", "REWORK", "REPAIR", "SCRAP", "USE_AS_IS", "SORTING");

    private static final List<String> ACTIVE_DISPOSITION_STATUSES = List.of(
            QualityStatus.DispositionStatus.PENDING, QualityStatus.DispositionStatus.APPROVED,
            QualityStatus.DispositionStatus.EXECUTING);

    @Autowired
    private NonconformanceMapper ncrMapper;

    @Autowired
    private NonconformanceDispositionMapper dispositionMapper;

    @Autowired
    private NonconformanceActionMapper actionMapper;

    @Autowired
    private InspectionTaskMapper taskMapper;

    @Autowired
    private InspectionOrderMapper orderMapper;

    @Autowired
    private InspectionResultMapper resultMapper;

    @Autowired
    private InspectionDefectMapper defectMapper;

    @Autowired
    private IQualityHoldService holdService;

    @Autowired
    private IStatusLogService statusLogService;

    @Autowired
    private IQualityOutboxService outboxService;

    @Autowired
    private IBusinessCodeService businessCodeService;

    @Override
    public IPage<Nonconformance> selectPage(Page<Nonconformance> page, Nonconformance query)
    {
        Nonconformance q = query == null ? new Nonconformance() : query;
        return ncrMapper.selectPage(page, new LambdaQueryWrapper<Nonconformance>()
                .like(StringUtils.hasText(q.getNcrNo()), Nonconformance::getNcrNo, q.getNcrNo())
                .eq(StringUtils.hasText(q.getSourceType()), Nonconformance::getSourceType, q.getSourceType())
                .eq(StringUtils.hasText(q.getNcrStatus()), Nonconformance::getNcrStatus, q.getNcrStatus())
                .eq(StringUtils.hasText(q.getDefectLevel()), Nonconformance::getDefectLevel, q.getDefectLevel())
                .like(StringUtils.hasText(q.getMaterialCodeSnapshot()), Nonconformance::getMaterialCodeSnapshot,
                        q.getMaterialCodeSnapshot())
                .like(StringUtils.hasText(q.getBatchNo()), Nonconformance::getBatchNo, q.getBatchNo())
                .eq(q.getMaterialId() != null, Nonconformance::getMaterialId, q.getMaterialId())
                .eq(q.getSupplierId() != null, Nonconformance::getSupplierId, q.getSupplierId())
                .eq(q.getSourceOrderId() != null, Nonconformance::getSourceOrderId, q.getSourceOrderId())
                .orderByDesc(Nonconformance::getReportedAt)
                .orderByDesc(Nonconformance::getId));
    }

    @Override
    public Map<String, Object> detail(Long id)
    {
        Nonconformance ncr = get(id);
        List<NonconformanceDisposition> dispositions = dispositionMapper.selectList(
                new LambdaQueryWrapper<NonconformanceDisposition>()
                        .eq(NonconformanceDisposition::getNcrId, id)
                        .orderByAsc(NonconformanceDisposition::getId));
        List<NonconformanceAction> actions = new ArrayList<>();
        if (!dispositions.isEmpty())
        {
            List<Long> ids = dispositions.stream().map(NonconformanceDisposition::getId).toList();
            actions = actionMapper.selectList(new LambdaQueryWrapper<NonconformanceAction>()
                    .in(NonconformanceAction::getDispositionId, ids)
                    .orderByAsc(NonconformanceAction::getId));
        }
        Map<String, Object> result = new HashMap<>();
        result.put("ncr", ncr);
        result.put("dispositions", dispositions);
        result.put("actions", actions);
        result.put("holds", holdService.selectByNcr(id));
        return result;
    }

    @Override
    public Nonconformance get(Long id)
    {
        Nonconformance ncr = id == null ? null : ncrMapper.selectById(id);
        if (ncr == null)
        {
            throw new ServiceException("不合格单不存在：" + id);
        }
        return ncr;
    }

    @Override
    public List<Nonconformance> selectByOrder(Long orderId)
    {
        return ncrMapper.selectList(new LambdaQueryWrapper<Nonconformance>()
                .eq(Nonconformance::getSourceOrderId, orderId)
                .orderByDesc(Nonconformance::getId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(NcrCreateDTO dto, Long userId)
    {
        if (dto == null)
        {
            throw new ServiceException("不合格单参数为空");
        }
        if (!StringUtils.hasText(dto.getSourceType()))
        {
            throw new ServiceException("来源类型必填");
        }
        if (dto.getMaterialId() == null)
        {
            throw new ServiceException("物料必填");
        }
        if (dto.getDefectQty() == null || dto.getDefectQty().signum() <= 0)
        {
            throw new ServiceException("不合格数量必须大于 0");
        }
        BigDecimal affected = dto.getAffectedQty() == null ? dto.getDefectQty() : dto.getAffectedQty();
        if (affected.compareTo(dto.getDefectQty()) < 0)
        {
            throw new ServiceException("受影响数量不能小于不合格数量");
        }
        Nonconformance ncr = new Nonconformance();
        ncr.setNcrNo(businessCodeService.generate(QualityStatus.CodeRule.NCR));
        ncr.setSourceType(dto.getSourceType());
        ncr.setMaterialId(dto.getMaterialId());
        ncr.setMaterialCodeSnapshot(dto.getMaterialCodeSnapshot());
        ncr.setMaterialNameSnapshot(dto.getMaterialNameSnapshot());
        ncr.setSupplierId(dto.getSupplierId());
        ncr.setProductionOrderId(dto.getProductionOrderId());
        ncr.setBatchNo(dto.getBatchNo());
        ncr.setAffectedQty(affected);
        ncr.setDefectQty(dto.getDefectQty());
        ncr.setDefectLevel(StringUtils.hasText(dto.getDefectLevel()) ? dto.getDefectLevel() : "MINOR");
        ncr.setDefectDescription(dto.getDefectDescription());
        ncr.setRootCauseCategory(dto.getRootCauseCategory());
        ncr.setResponsibleType(dto.getResponsibleType());
        ncr.setResponsibleId(dto.getResponsibleId());
        ncr.setHoldRequired(dto.getHoldRequired() == null || dto.getHoldRequired() ? 1 : 0);
        ncr.setNcrStatus(QualityStatus.NcrStatus.OPEN);
        ncr.setReportedBy(userId);
        ncr.setReportedAt(new Date());
        ncrMapper.insert(ncr);
        statusLogService.log(QualityStatus.BusinessType.NCR, ncr.getId(), null, ncr.getNcrStatus(), "登记不合格单", userId);

        if (Integer.valueOf(1).equals(ncr.getHoldRequired()))
        {
            HoldCreateDTO hold = new HoldCreateDTO();
            hold.setNcrId(ncr.getId());
            hold.setHoldScope(StringUtils.hasText(dto.getHoldScope()) ? dto.getHoldScope() : "LOT");
            hold.setInventoryRefType(StringUtils.hasText(dto.getInventoryRefType())
                    ? dto.getInventoryRefType() : "OTHER");
            hold.setInventoryRefId(dto.getInventoryRefId());
            hold.setMaterialId(ncr.getMaterialId());
            hold.setBatchNo(ncr.getBatchNo());
            hold.setWarehouseId(dto.getWarehouseId());
            hold.setLocationId(dto.getLocationId());
            hold.setHoldQty(dto.getHoldQty() == null ? ncr.getDefectQty() : dto.getHoldQty());
            hold.setHoldReason("不合格单登记冻结：" + ncr.getNcrNo());
            holdService.create(hold, userId);
        }
        return ncr.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createFromInspection(InspectionTask task, InspectionOrder order, String failReason, Long userId)
    {
        if (task == null || order == null)
        {
            throw new ServiceException("检验确认不合格缺少任务或执行单");
        }
        BigDecimal failedSamples = countFailedSamples(order.getId());
        BigDecimal defectQty = order.getFailQty() != null && order.getFailQty().signum() > 0
                ? order.getFailQty()
                : (failedSamples.signum() > 0 ? failedSamples : BigDecimal.ONE);
        BigDecimal affectedQty = order.getInspectedQty() != null && order.getInspectedQty().signum() > 0
                ? order.getInspectedQty()
                : (task.getLotQty() == null ? defectQty : task.getLotQty());

        Nonconformance ncr = new Nonconformance();
        ncr.setNcrNo(businessCodeService.generate(QualityStatus.CodeRule.NCR));
        ncr.setSourceType(task.getInspectionType());
        ncr.setSourceTaskId(task.getId());
        ncr.setSourceOrderId(order.getId());
        ncr.setCompanyId(task.getCompanyId());
        ncr.setSiteId(task.getSiteId());
        ncr.setMaterialId(task.getMaterialId());
        ncr.setMaterialCodeSnapshot(task.getMaterialCodeSnapshot());
        ncr.setMaterialNameSnapshot(task.getMaterialNameSnapshot());
        ncr.setSupplierId(task.getSupplierId());
        ncr.setProductionOrderId(task.getProductionOrderId());
        ncr.setBatchNo(task.getBatchNo());
        ncr.setAffectedQty(affectedQty);
        ncr.setDefectQty(defectQty);
        ncr.setDefectLevel(maxDefectLevel(order.getId()));
        ncr.setDefectDescription(failReason);
        ncr.setResponsibleType(deriveResponsibleType(task.getSourceType()));
        ncr.setHoldRequired(Integer.valueOf(1).equals(task.getAutoHoldOnFail()) ? 1 : 0);
        ncr.setNcrStatus(QualityStatus.NcrStatus.OPEN);
        ncr.setReportedBy(userId);
        ncr.setReportedAt(new Date());
        ncrMapper.insert(ncr);
        statusLogService.log(QualityStatus.BusinessType.NCR, ncr.getId(), null, ncr.getNcrStatus(),
                "检验不合格自动生成（任务 " + task.getTaskNo() + "）", userId);

        if (Integer.valueOf(1).equals(ncr.getHoldRequired()))
        {
            holdService.createAutoHold(ncr, userId);
        }
        return ncr.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long addDisposition(DispositionCreateDTO dto, Long userId)
    {
        if (dto == null || dto.getNcrId() == null)
        {
            throw new ServiceException("不合格单ID必填");
        }
        Nonconformance ncr = get(dto.getNcrId());
        if (!QualityStatus.NcrStatus.OPEN.equals(ncr.getNcrStatus())
                && !QualityStatus.NcrStatus.REVIEWING.equals(ncr.getNcrStatus())
                && !QualityStatus.NcrStatus.PROCESSING.equals(ncr.getNcrStatus()))
        {
            throw new ServiceException("当前不合格单状态不允许新增处置：" + ncr.getNcrStatus());
        }
        if (!StringUtils.hasText(dto.getDispositionType())
                || !DISPOSITION_TYPES.contains(dto.getDispositionType()))
        {
            throw new ServiceException("处置方式非法：" + dto.getDispositionType());
        }
        if (dto.getDispositionQty() == null || dto.getDispositionQty().signum() <= 0)
        {
            throw new ServiceException("处置数量必须大于 0");
        }
        BigDecimal activeQty = sumDispositionQty(ncr.getId(), ACTIVE_DISPOSITION_STATUSES);
        if (activeQty.add(dto.getDispositionQty()).compareTo(ncr.getDefectQty()) > 0)
        {
            throw new ServiceException("处置数量合计超过不合格数量（已安排 " + activeQty.toPlainString()
                    + "，不合格 " + ncr.getDefectQty().toPlainString() + "）");
        }
        NonconformanceDisposition disposition = new NonconformanceDisposition();
        disposition.setNcrId(ncr.getId());
        disposition.setDispositionType(dto.getDispositionType());
        disposition.setDispositionQty(dto.getDispositionQty());
        disposition.setDecisionReason(dto.getDecisionReason());
        disposition.setDecisionStatus(QualityStatus.DispositionStatus.PENDING);
        disposition.setRequestedBy(userId);
        disposition.setRequestedAt(new Date());
        dispositionMapper.insert(disposition);
        if (QualityStatus.NcrStatus.OPEN.equals(ncr.getNcrStatus()))
        {
            String from = ncr.getNcrStatus();
            ncr.setNcrStatus(QualityStatus.NcrStatus.REVIEWING);
            ncr.setUpdatedAt(new Date());
            ncrMapper.updateById(ncr);
            statusLogService.log(QualityStatus.BusinessType.NCR, ncr.getId(), from, ncr.getNcrStatus(),
                    "开始评审", userId);
        }
        return disposition.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void approveDisposition(DispositionApproveDTO dto, Long userId)
    {
        if (dto == null || dto.getDispositionId() == null || dto.getApproved() == null)
        {
            throw new ServiceException("审批参数不完整");
        }
        NonconformanceDisposition disposition = dispositionMapper.selectById(dto.getDispositionId());
        if (disposition == null)
        {
            throw new ServiceException("处置决定不存在：" + dto.getDispositionId());
        }
        if (!QualityStatus.DispositionStatus.PENDING.equals(disposition.getDecisionStatus()))
        {
            throw new ServiceException("只有待审批处置可以审批");
        }
        Nonconformance ncr = get(disposition.getNcrId());
        disposition.setApprovedBy(userId);
        disposition.setApprovedAt(new Date());
        disposition.setApprovalRemark(dto.getRemark());
        disposition.setDecisionStatus(dto.getApproved()
                ? QualityStatus.DispositionStatus.APPROVED : QualityStatus.DispositionStatus.REJECTED);
        disposition.setUpdatedAt(new Date());
        dispositionMapper.updateById(disposition);

        if (dto.getApproved())
        {
            if (!QualityStatus.NcrStatus.PROCESSING.equals(ncr.getNcrStatus()))
            {
                String from = ncr.getNcrStatus();
                ncr.setNcrStatus(QualityStatus.NcrStatus.PROCESSING);
                ncr.setUpdatedAt(new Date());
                ncrMapper.updateById(ncr);
                statusLogService.log(QualityStatus.BusinessType.NCR, ncr.getId(), from, ncr.getNcrStatus(),
                        "处置批准，进入执行", userId);
            }
        }
        else
        {
            BigDecimal activeQty = sumDispositionQty(ncr.getId(), ACTIVE_DISPOSITION_STATUSES);
            if (activeQty.signum() == 0 && QualityStatus.NcrStatus.PROCESSING.equals(ncr.getNcrStatus()))
            {
                String from = ncr.getNcrStatus();
                ncr.setNcrStatus(QualityStatus.NcrStatus.REVIEWING);
                ncr.setUpdatedAt(new Date());
                ncrMapper.updateById(ncr);
                statusLogService.log(QualityStatus.BusinessType.NCR, ncr.getId(), from, ncr.getNcrStatus(),
                        "处置全部被驳回，退回评审", userId);
            }
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long addAction(Long dispositionId, Long userId)
    {
        NonconformanceDisposition disposition = dispositionId == null ? null
                : dispositionMapper.selectById(dispositionId);
        if (disposition == null)
        {
            throw new ServiceException("处置决定不存在：" + dispositionId);
        }
        if (!QualityStatus.DispositionStatus.APPROVED.equals(disposition.getDecisionStatus())
                && !QualityStatus.DispositionStatus.EXECUTING.equals(disposition.getDecisionStatus()))
        {
            throw new ServiceException("只有已批准处置可以新增执行记录");
        }
        NonconformanceAction action = new NonconformanceAction();
        action.setDispositionId(dispositionId);
        action.setActionNo(businessCodeService.generate(QualityStatus.CodeRule.DISPOSITION_ACTION));
        action.setActionStatus(QualityStatus.ActionStatus.PENDING);
        actionMapper.insert(action);
        if (QualityStatus.DispositionStatus.APPROVED.equals(disposition.getDecisionStatus()))
        {
            disposition.setDecisionStatus(QualityStatus.DispositionStatus.EXECUTING);
            disposition.setUpdatedAt(new Date());
            dispositionMapper.updateById(disposition);
        }
        return action.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void completeAction(ActionCompleteDTO dto, Long userId)
    {
        if (dto == null || dto.getActionId() == null)
        {
            throw new ServiceException("执行记录ID必填");
        }
        NonconformanceAction action = actionMapper.selectById(dto.getActionId());
        if (action == null)
        {
            throw new ServiceException("处置执行记录不存在：" + dto.getActionId());
        }
        if (QualityStatus.ActionStatus.COMPLETED.equals(action.getActionStatus())
                || QualityStatus.ActionStatus.CANCELLED.equals(action.getActionStatus()))
        {
            throw new ServiceException("执行记录已结束：" + action.getActionStatus());
        }
        if (dto.getHandledQty() == null || dto.getHandledQty().signum() <= 0)
        {
            throw new ServiceException("已处理数量必须大于 0");
        }
        BigDecimal goodQty = dto.getGoodQty() == null ? BigDecimal.ZERO : dto.getGoodQty();
        BigDecimal badQty = dto.getBadQty() == null ? BigDecimal.ZERO : dto.getBadQty();
        if (goodQty.signum() < 0 || badQty.signum() < 0)
        {
            throw new ServiceException("合格/仍不合格数量不能为负数");
        }
        if (goodQty.add(badQty).compareTo(dto.getHandledQty()) > 0)
        {
            throw new ServiceException("处理后合格 + 仍不合格数量不能超过已处理数量");
        }
        NonconformanceDisposition disposition = dispositionMapper.selectById(action.getDispositionId());
        BigDecimal otherHandled = sumHandledQty(disposition.getId(), action.getId());
        if (otherHandled.add(dto.getHandledQty()).compareTo(disposition.getDispositionQty()) > 0)
        {
            throw new ServiceException("执行数量合计超过处置数量（处置 " + disposition.getDispositionQty().toPlainString()
                    + "，其他执行已处理 " + otherHandled.toPlainString() + "）");
        }
        action.setHandledQty(dto.getHandledQty());
        action.setGoodQty(goodQty);
        action.setBadQty(badQty);
        action.setActionResult(dto.getActionResult());
        action.setVerificationOrderId(dto.getVerificationOrderId());
        action.setHandledBy(userId);
        action.setHandledAt(new Date());
        action.setActionStatus(dto.getNeedVerify() != null && dto.getNeedVerify()
                ? QualityStatus.ActionStatus.WAIT_VERIFY : QualityStatus.ActionStatus.COMPLETED);
        action.setUpdatedAt(new Date());
        actionMapper.updateById(action);

        if (QualityStatus.ActionStatus.COMPLETED.equals(action.getActionStatus()))
        {
            long unfinished = actionMapper.selectCount(new LambdaQueryWrapper<NonconformanceAction>()
                    .eq(NonconformanceAction::getDispositionId, disposition.getId())
                    .ne(NonconformanceAction::getId, action.getId())
                    .in(NonconformanceAction::getActionStatus, QualityStatus.ActionStatus.PENDING,
                            QualityStatus.ActionStatus.IN_PROGRESS, QualityStatus.ActionStatus.WAIT_VERIFY));
            if (unfinished == 0)
            {
                BigDecimal handledTotal = sumHandledQty(disposition.getId(), null);
                if (handledTotal.compareTo(disposition.getDispositionQty()) == 0)
                {
                    disposition.setDecisionStatus(QualityStatus.DispositionStatus.COMPLETED);
                    disposition.setUpdatedAt(new Date());
                    dispositionMapper.updateById(disposition);
                }
            }
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void close(Long id, Long userId)
    {
        Nonconformance ncr = get(id);
        if (QualityStatus.NcrStatus.CLOSED.equals(ncr.getNcrStatus())
                || QualityStatus.NcrStatus.CANCELLED.equals(ncr.getNcrStatus()))
        {
            throw new ServiceException("不合格单已关闭或已取消");
        }
        List<NonconformanceDisposition> dispositions = dispositionMapper.selectList(
                new LambdaQueryWrapper<NonconformanceDisposition>()
                        .eq(NonconformanceDisposition::getNcrId, id));
        if (dispositions.isEmpty())
        {
            throw new ServiceException("不合格单没有处置决定，不能关闭");
        }
        BigDecimal completedQty = BigDecimal.ZERO;
        for (NonconformanceDisposition disposition : dispositions)
        {
            if (!QualityStatus.DispositionStatus.COMPLETED.equals(disposition.getDecisionStatus())
                    && !QualityStatus.DispositionStatus.REJECTED.equals(disposition.getDecisionStatus())
                    && !QualityStatus.DispositionStatus.CANCELLED.equals(disposition.getDecisionStatus()))
            {
                throw new ServiceException("存在未完成的处置决定（" + disposition.getDispositionType()
                        + " / " + disposition.getDecisionStatus() + "），不能关闭");
            }
            if (QualityStatus.DispositionStatus.COMPLETED.equals(disposition.getDecisionStatus()))
            {
                completedQty = completedQty.add(disposition.getDispositionQty());
            }
        }
        if (completedQty.compareTo(ncr.getDefectQty()) != 0)
        {
            throw new ServiceException("已完成处置数量（" + completedQty.toPlainString()
                    + "）不等于不合格数量（" + ncr.getDefectQty().toPlainString() + "），不能关闭");
        }
        List<QualityHold> activeHolds = holdService.selectActiveByNcr(id);
        if (!activeHolds.isEmpty())
        {
            throw new ServiceException("存在未释放的质量冻结（" + activeHolds.get(0).getHoldNo() + "），不能关闭");
        }
        String from = ncr.getNcrStatus();
        ncr.setNcrStatus(QualityStatus.NcrStatus.CLOSED);
        ncr.setClosedBy(userId);
        ncr.setClosedAt(new Date());
        ncr.setUpdatedAt(new Date());
        ncrMapper.updateById(ncr);
        statusLogService.log(QualityStatus.BusinessType.NCR, id, from, ncr.getNcrStatus(), "不合格单关闭", userId);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("ncrId", String.valueOf(ncr.getId()));
        payload.put("ncrNo", ncr.getNcrNo());
        payload.put("sourceType", ncr.getSourceType());
        payload.put("sourceTaskId", ncr.getSourceTaskId() == null ? null : String.valueOf(ncr.getSourceTaskId()));
        payload.put("sourceOrderId", ncr.getSourceOrderId() == null ? null : String.valueOf(ncr.getSourceOrderId()));
        payload.put("materialId", ncr.getMaterialId() == null ? null : String.valueOf(ncr.getMaterialId()));
        payload.put("batchNo", ncr.getBatchNo());
        payload.put("defectQty", ncr.getDefectQty() == null ? null : ncr.getDefectQty().toPlainString());
        payload.put("closedAt", String.valueOf(ncr.getClosedAt().getTime()));
        outboxService.enqueue("QMS:NCR_CLOSED:" + ncr.getId(), QualityStatus.EventType.NCR_CLOSED,
                "NONCONFORMANCE", ncr.getId(), BoryJson.wire().toJson(payload));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancel(Long id, String reason, Long userId)
    {
        Nonconformance ncr = get(id);
        if (!QualityStatus.NcrStatus.OPEN.equals(ncr.getNcrStatus())
                && !QualityStatus.NcrStatus.REVIEWING.equals(ncr.getNcrStatus()))
        {
            throw new ServiceException("只有待评审/评审中不合格单可以取消");
        }
        if (!StringUtils.hasText(reason))
        {
            throw new ServiceException("取消原因必填");
        }
        long approvedCount = dispositionMapper.selectCount(new LambdaQueryWrapper<NonconformanceDisposition>()
                .eq(NonconformanceDisposition::getNcrId, id)
                .in(NonconformanceDisposition::getDecisionStatus, QualityStatus.DispositionStatus.APPROVED,
                        QualityStatus.DispositionStatus.EXECUTING, QualityStatus.DispositionStatus.COMPLETED));
        if (approvedCount > 0)
        {
            throw new ServiceException("已有批准/执行中的处置，不能取消不合格单");
        }
        for (QualityHold hold : holdService.selectActiveByNcr(id))
        {
            holdService.cancel(hold.getId(), "不合格单取消：" + reason, userId);
        }
        String from = ncr.getNcrStatus();
        ncr.setNcrStatus(QualityStatus.NcrStatus.CANCELLED);
        ncr.setUpdatedAt(new Date());
        ncrMapper.updateById(ncr);
        statusLogService.log(QualityStatus.BusinessType.NCR, id, from, ncr.getNcrStatus(), reason, userId);
    }

    private BigDecimal sumDispositionQty(Long ncrId, List<String> statuses)
    {
        List<NonconformanceDisposition> list = dispositionMapper.selectList(
                new LambdaQueryWrapper<NonconformanceDisposition>()
                        .eq(NonconformanceDisposition::getNcrId, ncrId)
                        .in(NonconformanceDisposition::getDecisionStatus, statuses));
        BigDecimal total = BigDecimal.ZERO;
        for (NonconformanceDisposition d : list)
        {
            total = total.add(d.getDispositionQty());
        }
        return total;
    }

    private BigDecimal sumHandledQty(Long dispositionId, Long excludeActionId)
    {
        List<NonconformanceAction> actions = actionMapper.selectList(
                new LambdaQueryWrapper<NonconformanceAction>()
                        .eq(NonconformanceAction::getDispositionId, dispositionId)
                        .ne(excludeActionId != null, NonconformanceAction::getId, excludeActionId));
        BigDecimal total = BigDecimal.ZERO;
        for (NonconformanceAction a : actions)
        {
            if (a.getHandledQty() != null)
            {
                total = total.add(a.getHandledQty());
            }
        }
        return total;
    }

    private BigDecimal countFailedSamples(Long orderId)
    {
        Long count = resultMapper.selectCount(new LambdaQueryWrapper<InspectionResult>()
                .eq(InspectionResult::getInspectionOrderId, orderId)
                .eq(InspectionResult::getJudgement, QualityStatus.Judgement.FAIL));
        return BigDecimal.valueOf(count);
    }

    private String maxDefectLevel(Long orderId)
    {
        List<InspectionDefect> defects = defectMapper.selectList(new LambdaQueryWrapper<InspectionDefect>()
                .eq(InspectionDefect::getInspectionOrderId, orderId));
        String level = "MINOR";
        for (InspectionDefect defect : defects)
        {
            if ("CRITICAL".equals(defect.getDefectLevel())
                    || ("MAJOR".equals(defect.getDefectLevel()) && !"CRITICAL".equals(level)))
            {
                level = defect.getDefectLevel();
            }
        }
        return level;
    }

    private String deriveResponsibleType(String sourceType)
    {
        if (QualityStatus.SourceType.PO_RECEIPT.equals(sourceType))
        {
            return "SUPPLIER";
        }
        if (QualityStatus.SourceType.MO.equals(sourceType) || QualityStatus.SourceType.MO_OPERATION.equals(sourceType))
        {
            return "PRODUCTION";
        }
        return "OTHER";
    }
}
