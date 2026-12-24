package com.bory.qms.inspection.service.impl;

import com.bory.common.json.BoryJson;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.qms.constant.QualityStatus;
import com.bory.qms.masterdata.domain.DefectCode;
import com.bory.qms.inspection.domain.InspectionDefect;
import com.bory.qms.inspection.domain.InspectionOrder;
import com.bory.qms.inspection.domain.InspectionResult;
import com.bory.qms.inspection.domain.InspectionTask;
import com.bory.qms.inspection.domain.InspectionTaskItem;
import com.bory.qms.inspection.domain.dto.DefectEntryDTO;
import com.bory.qms.inspection.domain.dto.OrderConfirmDTO;
import com.bory.qms.inspection.domain.dto.OrderSubmitDTO;
import com.bory.qms.inspection.domain.dto.ReinspectDTO;
import com.bory.qms.inspection.domain.dto.ResultEntry;
import com.bory.qms.inspection.domain.dto.ResultSaveDTO;
import com.bory.qms.masterdata.mapper.DefectCodeMapper;
import com.bory.qms.inspection.mapper.InspectionDefectMapper;
import com.bory.qms.inspection.mapper.InspectionOrderMapper;
import com.bory.qms.inspection.mapper.InspectionResultMapper;
import com.bory.qms.inspection.mapper.InspectionTaskItemMapper;
import com.bory.qms.inspection.mapper.InspectionTaskMapper;
import com.bory.qms.inspection.service.IInspectionExecutionService;
import com.bory.qms.noncon.service.INonconformanceService;
import com.bory.qms.outbox.service.IQualityOutboxService;
import com.bory.qms.statuslog.service.IStatusLogService;
import com.bory.qms.inspection.service.JudgementCalculator;
import com.bory.system.service.IBusinessCodeService;

/**
 * 检验执行服务实现
 * <p>
 * 判定规则：数值型按上下限/目标值自动判定；选项型按合格选项自动判定；
 * 文本/手判型必须显式给出判定。人工改判与自动结果不一致时强制备注（审计）。
 * 提交按任务项快照的 Ac/Re 聚合：单项不合格样本数 ≥ Re 即项目不合格，任一项目不合格即整单不合格。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
@Service
public class InspectionExecutionServiceImpl implements IInspectionExecutionService
{
    @Autowired
    private InspectionTaskMapper taskMapper;

    @Autowired
    private InspectionTaskItemMapper taskItemMapper;

    @Autowired
    private InspectionOrderMapper orderMapper;

    @Autowired
    private InspectionResultMapper resultMapper;

    @Autowired
    private InspectionDefectMapper defectMapper;

    @Autowired
    private DefectCodeMapper defectCodeMapper;

    @Autowired
    private INonconformanceService nonconformanceService;

    @Autowired
    private IStatusLogService statusLogService;

    @Autowired
    private IQualityOutboxService outboxService;

    @Autowired
    private IBusinessCodeService businessCodeService;

    @Override
    public IPage<InspectionOrder> selectPage(Page<InspectionOrder> page, InspectionOrder query)
    {
        InspectionOrder q = query == null ? new InspectionOrder() : query;
        return orderMapper.selectPage(page, new LambdaQueryWrapper<InspectionOrder>()
                .like(StringUtils.hasText(q.getInspectionNo()), InspectionOrder::getInspectionNo, q.getInspectionNo())
                .eq(q.getTaskId() != null, InspectionOrder::getTaskId, q.getTaskId())
                .eq(StringUtils.hasText(q.getOrderStatus()), InspectionOrder::getOrderStatus, q.getOrderStatus())
                .eq(StringUtils.hasText(q.getOverallResult()), InspectionOrder::getOverallResult, q.getOverallResult())
                .eq(q.getInspectorId() != null, InspectionOrder::getInspectorId, q.getInspectorId())
                .orderByDesc(InspectionOrder::getCreatedAt)
                .orderByDesc(InspectionOrder::getId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long start(Long taskId, Long userId)
    {
        // 先锁任务行（当前读）：并发「开始」串行化，后到者拿锁后能看到前者的进行中执行单并直接返回，
        // 杜绝同一任务并发双开执行单（双份 attemptNo 相同的 IN_PROGRESS 单）
        InspectionTask task = taskMapper.selectByIdForUpdate(taskId);
        if (task == null)
        {
            throw new ServiceException("检验任务不存在：" + taskId);
        }
        if (QualityStatus.TaskStatus.CANCELLED.equals(task.getTaskStatus())
                || QualityStatus.TaskStatus.COMPLETED.equals(task.getTaskStatus()))
        {
            throw new ServiceException("任务已" + (QualityStatus.TaskStatus.CANCELLED.equals(task.getTaskStatus()) ? "取消" : "完成")
                    + "，不能开始检验；已完成任务请发起复检");
        }
        InspectionOrder active = orderMapper.selectOne(new LambdaQueryWrapper<InspectionOrder>()
                .eq(InspectionOrder::getTaskId, taskId)
                .eq(InspectionOrder::getOrderStatus, QualityStatus.OrderStatus.IN_PROGRESS)
                .orderByDesc(InspectionOrder::getAttemptNo)
                .last("limit 1"));
        if (active != null)
        {
            return active.getId();
        }
        InspectionOrder last = orderMapper.selectOne(new LambdaQueryWrapper<InspectionOrder>()
                .eq(InspectionOrder::getTaskId, taskId)
                .orderByDesc(InspectionOrder::getAttemptNo)
                .last("limit 1"));
        InspectionOrder order = new InspectionOrder();
        order.setInspectionNo(businessCodeService.generate(QualityStatus.CodeRule.ORDER));
        order.setTaskId(taskId);
        order.setAttemptNo(last == null || last.getAttemptNo() == null ? 1 : last.getAttemptNo() + 1);
        order.setOrderStatus(QualityStatus.OrderStatus.IN_PROGRESS);
        order.setOverallResult(QualityStatus.Result.PENDING);
        order.setInspectorId(userId);
        order.setInspectedAt(new Date());
        orderMapper.insert(order);

        String from = task.getTaskStatus();
        task.setTaskStatus(QualityStatus.TaskStatus.IN_PROGRESS);
        task.setLatestOrderId(order.getId());
        task.setUpdatedBy(userId);
        if (task.getAssignedTo() == null)
        {
            task.setAssignedTo(userId);
            task.setAssignedAt(new Date());
        }
        taskMapper.updateById(task);
        statusLogService.log(QualityStatus.BusinessType.TASK, taskId, from, task.getTaskStatus(), "开始检验", userId);
        statusLogService.log(QualityStatus.BusinessType.INSPECTION_ORDER, order.getId(), null,
                order.getOrderStatus(), "创建执行单（第 " + order.getAttemptNo() + " 轮）", userId);
        return order.getId();
    }

    @Override
    public Map<String, Object> detail(Long orderId)
    {
        InspectionOrder order = getOrder(orderId);
        Map<String, Object> result = new HashMap<>();
        result.put("order", order);
        result.put("task", taskMapper.selectById(order.getTaskId()));
        result.put("items", taskItemMapper.selectList(new LambdaQueryWrapper<InspectionTaskItem>()
                .eq(InspectionTaskItem::getTaskId, order.getTaskId())
                .orderByAsc(InspectionTaskItem::getSortNo)
                .orderByAsc(InspectionTaskItem::getId)));
        result.put("results", resultMapper.selectList(new LambdaQueryWrapper<InspectionResult>()
                .eq(InspectionResult::getInspectionOrderId, orderId)
                .orderByAsc(InspectionResult::getTaskItemId)
                .orderByAsc(InspectionResult::getSampleNo)));
        result.put("defects", defectMapper.selectList(new LambdaQueryWrapper<InspectionDefect>()
                .eq(InspectionDefect::getInspectionOrderId, orderId)
                .orderByAsc(InspectionDefect::getId)));
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveResults(ResultSaveDTO dto, Long userId)
    {
        if (dto == null || dto.getOrderId() == null)
        {
            throw new ServiceException("执行单ID必填");
        }
        InspectionOrder order = getOrder(dto.getOrderId());
        requireInProgress(order);
        Map<Long, InspectionTaskItem> itemMap = loadTaskItems(order.getTaskId());

        List<ResultEntry> entries = dto.getResults() == null ? new ArrayList<>() : dto.getResults();
        for (ResultEntry entry : entries)
        {
            if (entry.getTaskItemId() == null || !itemMap.containsKey(entry.getTaskItemId()))
            {
                throw new ServiceException("结果条目引用了不属于该任务的项目：" + entry.getTaskItemId());
            }
            if (entry.getSampleNo() == null || entry.getSampleNo() <= 0)
            {
                throw new ServiceException("样本序号必须为正整数");
            }
        }

        defectMapper.delete(new LambdaQueryWrapper<InspectionDefect>()
                .eq(InspectionDefect::getInspectionOrderId, order.getId()));
        resultMapper.delete(new LambdaQueryWrapper<InspectionResult>()
                .eq(InspectionResult::getInspectionOrderId, order.getId()));

        Date now = new Date();
        for (ResultEntry entry : entries)
        {
            InspectionTaskItem item = itemMap.get(entry.getTaskItemId());
            String judgement = resolveJudgement(item, entry);
            InspectionResult row = new InspectionResult();
            row.setInspectionOrderId(order.getId());
            row.setTaskItemId(entry.getTaskItemId());
            row.setSampleNo(entry.getSampleNo());
            row.setResultNumeric(entry.getResultNumeric());
            row.setResultText(entry.getResultText());
            row.setResultOption(entry.getResultOption());
            row.setResultBoolean(entry.getResultBoolean());
            row.setJudgement(judgement);
            row.setMeasuredBy(userId);
            row.setMeasuredAt(now);
            row.setEquipmentId(entry.getEquipmentId());
            row.setCalibrationRecordId(entry.getCalibrationRecordId());
            row.setRemark(entry.getRemark());
            resultMapper.insert(row);
        }
        order.setSampledQty(entries.size());
        order.setUpdatedAt(now);
        // 条件更新：保存结果与提交并发时，后到者影响行数为 0 抛错回滚，
        // 不允许用旧快照把已提交（SUBMITTED）的单子回写成 IN_PROGRESS
        InspectionOrder touch = new InspectionOrder();
        touch.setId(order.getId());
        touch.setSampledQty(entries.size());
        touch.setUpdatedAt(now);
        int updated = orderMapper.update(touch, new LambdaUpdateWrapper<InspectionOrder>()
                .eq(InspectionOrder::getId, order.getId())
                .eq(InspectionOrder::getOrderStatus, QualityStatus.OrderStatus.IN_PROGRESS));
        if (updated == 0)
        {
            throw new ServiceException("检验单已被提交或状态已变化，结果未保存，请刷新后重试");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void addDefect(DefectEntryDTO dto, Long userId)
    {
        if (dto == null || dto.getOrderId() == null)
        {
            throw new ServiceException("执行单ID必填");
        }
        InspectionOrder order = getOrder(dto.getOrderId());
        requireInProgress(order);
        if (dto.getDefectCodeId() == null)
        {
            throw new ServiceException("缺陷代码必填");
        }
        if (dto.getDefectQty() == null || dto.getDefectQty().signum() <= 0)
        {
            throw new ServiceException("缺陷数量必须大于 0");
        }
        DefectCode code = defectCodeMapper.selectById(dto.getDefectCodeId());
        if (code == null)
        {
            throw new ServiceException("缺陷代码不存在：" + dto.getDefectCodeId());
        }
        if (dto.getTaskItemId() != null && !loadTaskItems(order.getTaskId()).containsKey(dto.getTaskItemId()))
        {
            throw new ServiceException("缺陷条目引用了不属于该任务的项目：" + dto.getTaskItemId());
        }
        InspectionDefect defect = new InspectionDefect();
        defect.setInspectionOrderId(order.getId());
        defect.setTaskItemId(dto.getTaskItemId());
        defect.setInspectionResultId(dto.getInspectionResultId());
        defect.setDefectCodeId(code.getId());
        defect.setDefectCodeSnapshot(code.getDefectCode());
        defect.setDefectNameSnapshot(code.getDefectName());
        defect.setDefectLevel(StringUtils.hasText(code.getDefectLevel()) ? code.getDefectLevel() : "MINOR");
        defect.setDefectQty(dto.getDefectQty());
        defect.setDescription(dto.getDescription());
        defect.setCreatedBy(userId);
        defectMapper.insert(defect);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void submit(Long orderId, OrderSubmitDTO dto, Long userId)
    {
        InspectionOrder order = getOrder(orderId);
        requireInProgress(order);
        InspectionTask task = taskMapper.selectById(order.getTaskId());
        Map<Long, InspectionTaskItem> itemMap = loadTaskItems(order.getTaskId());
        List<InspectionResult> results = resultMapper.selectList(new LambdaQueryWrapper<InspectionResult>()
                .eq(InspectionResult::getInspectionOrderId, orderId));

        Map<Long, Integer> failCountMap = new HashMap<>();
        for (InspectionResult row : results)
        {
            if (QualityStatus.Judgement.FAIL.equals(row.getJudgement()))
            {
                failCountMap.merge(row.getTaskItemId(), 1, Integer::sum);
            }
        }

        List<String> missing = new ArrayList<>();
        boolean anyItemFail = false;
        for (InspectionTaskItem item : itemMap.values())
        {
            boolean hasResult = results.stream().anyMatch(r -> r.getTaskItemId().equals(item.getId())
                    && !QualityStatus.Judgement.PENDING.equals(r.getJudgement()));
            if (Integer.valueOf(1).equals(item.getRequiredFlag()) && !hasResult)
            {
                if (Integer.valueOf(1).equals(item.getAllowNa()))
                {
                    boolean hasNa = results.stream().anyMatch(r -> r.getTaskItemId().equals(item.getId())
                            && QualityStatus.Judgement.NA.equals(r.getJudgement()));
                    if (!hasNa)
                    {
                        missing.add(item.getItemCodeSnapshot());
                    }
                }
                else
                {
                    missing.add(item.getItemCodeSnapshot());
                }
            }
            int failCount = failCountMap.getOrDefault(item.getId(), 0);
            int rejectQty = item.getRejectQty() == null ? 1 : item.getRejectQty();
            if (failCount >= rejectQty)
            {
                anyItemFail = true;
            }
        }
        if (!missing.isEmpty())
        {
            throw new ServiceException("以下必检项目尚未录入有效结果：" + String.join("、", missing));
        }

        BigDecimal inspectedQty = dto == null || dto.getInspectedQty() == null
                ? (task.getLotQty() == null ? BigDecimal.ZERO : task.getLotQty())
                : dto.getInspectedQty();
        if (inspectedQty.signum() <= 0)
        {
            throw new ServiceException("实际检验数量必须大于 0");
        }
        BigDecimal passQty = dto == null ? null : dto.getPassQty();
        BigDecimal failQty = dto == null ? null : dto.getFailQty();
        if (passQty != null || failQty != null)
        {
            if (passQty == null || failQty == null)
            {
                throw new ServiceException("合格数量与不合格数量必须同时填写");
            }
            if (passQty.add(failQty).compareTo(inspectedQty) != 0)
            {
                throw new ServiceException("合格数量 + 不合格数量必须等于实际检验数量");
            }
        }
        else
        {
            BigDecimal defectTotal = sumDefectQty(orderId);
            failQty = defectTotal.min(inspectedQty);
            passQty = inspectedQty.subtract(failQty);
        }

        String overall = anyItemFail ? QualityStatus.Result.FAIL : QualityStatus.Result.PASS;
        InspectionOrder finish = new InspectionOrder();
        finish.setId(orderId);
        finish.setInspectedQty(inspectedQty);
        finish.setPassQty(passQty);
        finish.setFailQty(failQty);
        finish.setSampledQty(results.size());
        finish.setOverallResult(overall);
        finish.setOrderStatus(QualityStatus.OrderStatus.SUBMITTED);
        finish.setSubmittedAt(new Date());
        finish.setConclusion(dto == null ? null : dto.getConclusion());
        // 条件更新（当前读）：并发双提交只有一次 IN_PROGRESS→SUBMITTED 能命中，
        // 后到者影响行数为 0 即抛错回滚，杜绝双份检验结论与状态日志
        int updated = orderMapper.update(finish, new LambdaUpdateWrapper<InspectionOrder>()
                .eq(InspectionOrder::getId, orderId)
                .eq(InspectionOrder::getOrderStatus, QualityStatus.OrderStatus.IN_PROGRESS));
        if (updated == 0)
        {
            throw new ServiceException("检验单已被他人提交或状态已变化，请刷新后重试");
        }
        statusLogService.log(QualityStatus.BusinessType.INSPECTION_ORDER, orderId,
                QualityStatus.OrderStatus.IN_PROGRESS, QualityStatus.OrderStatus.SUBMITTED, "提交检验，判定：" + overall, userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void confirm(Long orderId, OrderConfirmDTO dto, Long userId)
    {
        InspectionOrder order = getOrder(orderId);
        if (!QualityStatus.OrderStatus.SUBMITTED.equals(order.getOrderStatus()))
        {
            throw new ServiceException("只有已提交的检验单可以质量确认");
        }
        if (dto == null || !StringUtils.hasText(dto.getResult()))
        {
            throw new ServiceException("确认判定结果必填");
        }
        String result = dto.getResult();
        if (!QualityStatus.Result.PASS.equals(result) && !QualityStatus.Result.FAIL.equals(result)
                && !QualityStatus.Result.CONCESSION.equals(result))
        {
            throw new ServiceException("确认判定结果非法：" + result);
        }
        if (QualityStatus.Result.CONCESSION.equals(result) && !StringUtils.hasText(dto.getConclusion()))
        {
            throw new ServiceException("让步接收必须填写让步结论/审批依据");
        }
        order.setOverallResult(result);
        order.setConfirmedBy(userId);
        order.setConfirmedAt(new Date());
        if (StringUtils.hasText(dto.getConclusion()))
        {
            order.setConclusion(dto.getConclusion());
        }
        order.setOrderStatus(QualityStatus.OrderStatus.CONFIRMED);
        InspectionOrder finish = new InspectionOrder();
        finish.setId(orderId);
        finish.setOverallResult(result);
        finish.setConfirmedBy(userId);
        finish.setConfirmedAt(order.getConfirmedAt());
        finish.setConclusion(order.getConclusion());
        finish.setOrderStatus(QualityStatus.OrderStatus.CONFIRMED);
        // 条件更新（当前读）：并发双确认只有一次 SUBMITTED→CONFIRMED 能命中，
        // 后到者影响行数为 0 即抛错回滚，杜绝双份不合格单（NCR）/双份状态日志/双份事件投递
        int updated = orderMapper.update(finish, new LambdaUpdateWrapper<InspectionOrder>()
                .eq(InspectionOrder::getId, orderId)
                .eq(InspectionOrder::getOrderStatus, QualityStatus.OrderStatus.SUBMITTED));
        if (updated == 0)
        {
            throw new ServiceException("检验单已被他人确认或状态已变化，请刷新后重试");
        }

        InspectionTask task = taskMapper.selectById(order.getTaskId());
        String fromTask = task.getTaskStatus();
        task.setTaskStatus(QualityStatus.TaskStatus.COMPLETED);
        task.setCompletedAt(new Date());
        task.setLatestOrderId(orderId);
        task.setUpdatedBy(userId);
        taskMapper.updateById(task);

        statusLogService.log(QualityStatus.BusinessType.INSPECTION_ORDER, orderId,
                QualityStatus.OrderStatus.SUBMITTED, order.getOrderStatus(), "质量确认：" + result, userId);
        statusLogService.log(QualityStatus.BusinessType.TASK, task.getId(), fromTask,
                QualityStatus.TaskStatus.COMPLETED, "检验完成，判定：" + result, userId);

        if (QualityStatus.Result.FAIL.equals(result))
        {
            nonconformanceService.createFromInspection(task, order,
                    StringUtils.hasText(dto.getConclusion()) ? dto.getConclusion() : "检验判定不合格", userId);
        }
        enqueueInspectionResult(task, order);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long reinspect(ReinspectDTO dto, Long userId)
    {
        if (dto == null || dto.getTaskId() == null)
        {
            throw new ServiceException("任务ID必填");
        }
        if (!StringUtils.hasText(dto.getReason()))
        {
            throw new ServiceException("复检原因必填");
        }
        // 同 start：复检插入新执行单前先锁任务行，串行化并发复检（防 attemptNo 撞车/双生进行中单）
        InspectionTask task = taskMapper.selectByIdForUpdate(dto.getTaskId());
        if (task == null)
        {
            throw new ServiceException("检验任务不存在：" + dto.getTaskId());
        }
        Long activeCount = orderMapper.selectCount(new LambdaQueryWrapper<InspectionOrder>()
                .eq(InspectionOrder::getTaskId, task.getId())
                .eq(InspectionOrder::getOrderStatus, QualityStatus.OrderStatus.IN_PROGRESS));
        if (activeCount > 0)
        {
            throw new ServiceException("存在进行中的检验单，不能发起复检");
        }
        InspectionOrder last = orderMapper.selectOne(new LambdaQueryWrapper<InspectionOrder>()
                .eq(InspectionOrder::getTaskId, task.getId())
                .orderByDesc(InspectionOrder::getAttemptNo)
                .last("limit 1"));
        if (last == null || !QualityStatus.OrderStatus.CONFIRMED.equals(last.getOrderStatus()))
        {
            throw new ServiceException("任务没有已完成质量确认的检验单，不能发起复检");
        }
        if (QualityStatus.Result.PASS.equals(last.getOverallResult()))
        {
            throw new ServiceException("最近一轮检验判定合格，无需复检");
        }
        InspectionOrder order = new InspectionOrder();
        order.setInspectionNo(businessCodeService.generate(QualityStatus.CodeRule.ORDER));
        order.setTaskId(task.getId());
        order.setAttemptNo(last.getAttemptNo() + 1);
        order.setReinspectionOfOrderId(last.getId());
        order.setReinspectionReason(dto.getReason());
        order.setOrderStatus(QualityStatus.OrderStatus.IN_PROGRESS);
        order.setOverallResult(QualityStatus.Result.PENDING);
        order.setInspectorId(userId);
        order.setInspectedAt(new Date());
        orderMapper.insert(order);

        String from = task.getTaskStatus();
        task.setTaskStatus(QualityStatus.TaskStatus.IN_PROGRESS);
        task.setLatestOrderId(order.getId());
        task.setUpdatedBy(userId);
        taskMapper.updateById(task);
        statusLogService.log(QualityStatus.BusinessType.TASK, task.getId(), from,
                QualityStatus.TaskStatus.IN_PROGRESS, "发起复检：" + dto.getReason(), userId);
        statusLogService.log(QualityStatus.BusinessType.INSPECTION_ORDER, order.getId(), null,
                order.getOrderStatus(), "复检第 " + order.getAttemptNo() + " 轮", userId);
        return order.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancelOrder(Long orderId, String reason, Long userId)
    {
        InspectionOrder order = getOrder(orderId);
        requireInProgress(order);
        if (!StringUtils.hasText(reason))
        {
            throw new ServiceException("取消检验单必须填写原因");
        }
        // 条件更新（当前读）：取消与提交/确认并发时只有一方能命中 IN_PROGRESS，
        // 后到者影响行数为 0 抛错回滚，不允许取消掉已被提交的单子
        InspectionOrder cancel = new InspectionOrder();
        cancel.setId(orderId);
        cancel.setOrderStatus(QualityStatus.OrderStatus.CANCELLED);
        cancel.setConclusion(reason);
        int updated = orderMapper.update(cancel, new LambdaUpdateWrapper<InspectionOrder>()
                .eq(InspectionOrder::getId, orderId)
                .eq(InspectionOrder::getOrderStatus, QualityStatus.OrderStatus.IN_PROGRESS));
        if (updated == 0)
        {
            throw new ServiceException("检验单已被他人处理或状态已变化，请刷新后重试");
        }
        statusLogService.log(QualityStatus.BusinessType.INSPECTION_ORDER, orderId,
                QualityStatus.OrderStatus.IN_PROGRESS, QualityStatus.OrderStatus.CANCELLED, reason, userId);

        InspectionTask task = taskMapper.selectById(order.getTaskId());
        if (task != null && QualityStatus.TaskStatus.IN_PROGRESS.equals(task.getTaskStatus()))
        {
            // 任务退回同样带当前状态条件：并发的确认已把任务置 COMPLETED 时不回退
            InspectionTask revert = new InspectionTask();
            revert.setId(task.getId());
            revert.setTaskStatus(task.getAssignedTo() == null
                    ? QualityStatus.TaskStatus.PENDING : QualityStatus.TaskStatus.ASSIGNED);
            revert.setUpdatedBy(userId);
            int reverted = taskMapper.update(revert, new LambdaUpdateWrapper<InspectionTask>()
                    .eq(InspectionTask::getId, task.getId())
                    .eq(InspectionTask::getTaskStatus, QualityStatus.TaskStatus.IN_PROGRESS));
            if (reverted > 0)
            {
                statusLogService.log(QualityStatus.BusinessType.TASK, task.getId(),
                        QualityStatus.TaskStatus.IN_PROGRESS, revert.getTaskStatus(), "检验单取消，任务退回", userId);
            }
        }
    }

    private InspectionOrder getOrder(Long orderId)
    {
        InspectionOrder order = orderId == null ? null : orderMapper.selectById(orderId);
        if (order == null)
        {
            throw new ServiceException("检验执行单不存在：" + orderId);
        }
        return order;
    }

    private void requireInProgress(InspectionOrder order)
    {
        if (!QualityStatus.OrderStatus.IN_PROGRESS.equals(order.getOrderStatus()))
        {
            throw new ServiceException("检验单当前状态不允许该操作：" + order.getOrderStatus());
        }
    }

    private Map<Long, InspectionTaskItem> loadTaskItems(Long taskId)
    {
        List<InspectionTaskItem> items = taskItemMapper.selectList(new LambdaQueryWrapper<InspectionTaskItem>()
                .eq(InspectionTaskItem::getTaskId, taskId));
        Map<Long, InspectionTaskItem> map = new LinkedHashMap<>();
        for (InspectionTaskItem item : items)
        {
            map.put(item.getId(), item);
        }
        return map;
    }

    private BigDecimal sumDefectQty(Long orderId)
    {
        List<InspectionDefect> defects = defectMapper.selectList(new LambdaQueryWrapper<InspectionDefect>()
                .eq(InspectionDefect::getInspectionOrderId, orderId));
        BigDecimal total = BigDecimal.ZERO;
        for (InspectionDefect defect : defects)
        {
            if (defect.getDefectQty() != null)
            {
                total = total.add(defect.getDefectQty());
            }
        }
        return total;
    }

    /**
     * 自动判定 + 人工改判审计校验
     */
    private String resolveJudgement(InspectionTaskItem item, ResultEntry entry)
    {
        String auto;
        try
        {
            auto = JudgementCalculator.autoJudge(item, entry);
        }
        catch (IllegalArgumentException e)
        {
            throw new ServiceException("项目 " + item.getItemCodeSnapshot() + " 判定失败：" + e.getMessage());
        }
        String manual = entry.getJudgement();
        if (!StringUtils.hasText(manual))
        {
            if (QualityStatus.Judgement.PENDING.equals(auto))
            {
                throw new ServiceException("项目 " + item.getItemCodeSnapshot() + " 无法自动判定，请人工给出判定");
            }
            return auto;
        }
        if (!QualityStatus.Judgement.PASS.equals(manual) && !QualityStatus.Judgement.FAIL.equals(manual)
                && !QualityStatus.Judgement.NA.equals(manual))
        {
            throw new ServiceException("判定值非法：" + manual);
        }
        if (QualityStatus.Judgement.NA.equals(manual) && !Integer.valueOf(1).equals(item.getAllowNa()))
        {
            throw new ServiceException("项目 " + item.getItemCodeSnapshot() + " 不允许 N/A");
        }
        if (!manual.equals(auto) && !StringUtils.hasText(entry.getRemark()))
        {
            throw new ServiceException("项目 " + item.getItemCodeSnapshot() + " 人工判定与自动判定不一致，必须填写改判备注");
        }
        return manual;
    }

    private void enqueueInspectionResult(InspectionTask task, InspectionOrder order)
    {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("orderId", String.valueOf(order.getId()));
        payload.put("inspectionNo", order.getInspectionNo());
        payload.put("taskId", String.valueOf(task.getId()));
        payload.put("taskNo", task.getTaskNo());
        payload.put("inspectionType", task.getInspectionType());
        payload.put("sourceType", task.getSourceType());
        payload.put("sourceId", task.getSourceId() == null ? null : String.valueOf(task.getSourceId()));
        payload.put("materialId", task.getMaterialId() == null ? null : String.valueOf(task.getMaterialId()));
        payload.put("batchNo", task.getBatchNo());
        payload.put("lotQty", task.getLotQty() == null ? null : task.getLotQty().toPlainString());
        payload.put("inspectedQty", order.getInspectedQty() == null ? null : order.getInspectedQty().toPlainString());
        payload.put("passQty", order.getPassQty() == null ? null : order.getPassQty().toPlainString());
        payload.put("failQty", order.getFailQty() == null ? null : order.getFailQty().toPlainString());
        payload.put("overallResult", order.getOverallResult());
        payload.put("conclusion", order.getConclusion());
        payload.put("confirmedAt", order.getConfirmedAt() == null ? null : String.valueOf(order.getConfirmedAt().getTime()));
        outboxService.enqueue("QMS:INSPECTION_RESULT:" + order.getId(), QualityStatus.EventType.INSPECTION_RESULT,
                "INSPECTION_ORDER", order.getId(), BoryJson.wire().toJson(payload));
    }
}
