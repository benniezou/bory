package com.bory.qms.service.impl;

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

import com.alibaba.fastjson2.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.qms.constant.QmsStatus;
import com.bory.qms.domain.QmDefectCode;
import com.bory.qms.domain.QmInspectionDefect;
import com.bory.qms.domain.QmInspectionOrder;
import com.bory.qms.domain.QmInspectionResult;
import com.bory.qms.domain.QmInspectionTask;
import com.bory.qms.domain.QmInspectionTaskItem;
import com.bory.qms.domain.dto.QmsDtos.DefectEntryDTO;
import com.bory.qms.domain.dto.QmsDtos.OrderConfirmDTO;
import com.bory.qms.domain.dto.QmsDtos.OrderSubmitDTO;
import com.bory.qms.domain.dto.QmsDtos.ReinspectDTO;
import com.bory.qms.domain.dto.QmsDtos.ResultEntry;
import com.bory.qms.domain.dto.QmsDtos.ResultSaveDTO;
import com.bory.qms.mapper.QmDefectCodeMapper;
import com.bory.qms.mapper.QmInspectionDefectMapper;
import com.bory.qms.mapper.QmInspectionOrderMapper;
import com.bory.qms.mapper.QmInspectionResultMapper;
import com.bory.qms.mapper.QmInspectionTaskItemMapper;
import com.bory.qms.mapper.QmInspectionTaskMapper;
import com.bory.qms.service.IInspectionExecutionService;
import com.bory.qms.service.INonconformanceService;
import com.bory.qms.service.IPatrolSchedulerService;
import com.bory.qms.service.IQualityOutboxService;
import com.bory.qms.service.IQmsStatusLogService;
import com.bory.qms.service.judgement.JudgementCalculator;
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
    private QmInspectionTaskMapper taskMapper;

    @Autowired
    private QmInspectionTaskItemMapper taskItemMapper;

    @Autowired
    private QmInspectionOrderMapper orderMapper;

    @Autowired
    private QmInspectionResultMapper resultMapper;

    @Autowired
    private QmInspectionDefectMapper defectMapper;

    @Autowired
    private QmDefectCodeMapper defectCodeMapper;

    @Autowired
    private INonconformanceService nonconformanceService;

    @Autowired
    private IQmsStatusLogService statusLogService;

    @Autowired
    private IPatrolSchedulerService patrolSchedulerService;

    @Autowired
    private IQualityOutboxService outboxService;

    @Autowired
    private IBusinessCodeService businessCodeService;

    @Override
    public IPage<QmInspectionOrder> selectPage(Page<QmInspectionOrder> page, QmInspectionOrder query)
    {
        QmInspectionOrder q = query == null ? new QmInspectionOrder() : query;
        return orderMapper.selectPage(page, new LambdaQueryWrapper<QmInspectionOrder>()
                .like(StringUtils.hasText(q.getInspectionNo()), QmInspectionOrder::getInspectionNo, q.getInspectionNo())
                .eq(q.getTaskId() != null, QmInspectionOrder::getTaskId, q.getTaskId())
                .eq(StringUtils.hasText(q.getOrderStatus()), QmInspectionOrder::getOrderStatus, q.getOrderStatus())
                .eq(StringUtils.hasText(q.getOverallResult()), QmInspectionOrder::getOverallResult, q.getOverallResult())
                .eq(q.getInspectorId() != null, QmInspectionOrder::getInspectorId, q.getInspectorId())
                .orderByDesc(QmInspectionOrder::getCreatedAt)
                .orderByDesc(QmInspectionOrder::getId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long start(Long taskId, Long userId)
    {
        // 先锁任务行（当前读）：并发「开始」串行化，后到者拿锁后能看到前者的进行中执行单并直接返回，
        // 杜绝同一任务并发双开执行单（双份 attemptNo 相同的 IN_PROGRESS 单）
        QmInspectionTask task = taskMapper.selectByIdForUpdate(taskId);
        if (task == null)
        {
            throw new ServiceException("检验任务不存在：" + taskId);
        }
        if (QmsStatus.TaskStatus.CANCELLED.equals(task.getTaskStatus())
                || QmsStatus.TaskStatus.COMPLETED.equals(task.getTaskStatus()))
        {
            throw new ServiceException("任务已" + (QmsStatus.TaskStatus.CANCELLED.equals(task.getTaskStatus()) ? "取消" : "完成")
                    + "，不能开始检验；已完成任务请发起复检");
        }
        QmInspectionOrder active = orderMapper.selectOne(new LambdaQueryWrapper<QmInspectionOrder>()
                .eq(QmInspectionOrder::getTaskId, taskId)
                .eq(QmInspectionOrder::getOrderStatus, QmsStatus.OrderStatus.IN_PROGRESS)
                .orderByDesc(QmInspectionOrder::getAttemptNo)
                .last("limit 1"));
        if (active != null)
        {
            return active.getId();
        }
        QmInspectionOrder last = orderMapper.selectOne(new LambdaQueryWrapper<QmInspectionOrder>()
                .eq(QmInspectionOrder::getTaskId, taskId)
                .orderByDesc(QmInspectionOrder::getAttemptNo)
                .last("limit 1"));
        QmInspectionOrder order = new QmInspectionOrder();
        order.setInspectionNo(businessCodeService.generate(QmsStatus.CodeRule.ORDER));
        order.setTaskId(taskId);
        order.setAttemptNo(last == null || last.getAttemptNo() == null ? 1 : last.getAttemptNo() + 1);
        order.setOrderStatus(QmsStatus.OrderStatus.IN_PROGRESS);
        order.setOverallResult(QmsStatus.Result.PENDING);
        order.setInspectorId(userId);
        order.setInspectedAt(new Date());
        orderMapper.insert(order);

        String from = task.getTaskStatus();
        task.setTaskStatus(QmsStatus.TaskStatus.IN_PROGRESS);
        task.setLatestOrderId(order.getId());
        task.setUpdatedBy(userId);
        if (task.getAssignedTo() == null)
        {
            task.setAssignedTo(userId);
            task.setAssignedAt(new Date());
        }
        taskMapper.updateById(task);
        statusLogService.log(QmsStatus.BusinessType.TASK, taskId, from, task.getTaskStatus(), "开始检验", userId);
        statusLogService.log(QmsStatus.BusinessType.INSPECTION_ORDER, order.getId(), null,
                order.getOrderStatus(), "创建执行单（第 " + order.getAttemptNo() + " 轮）", userId);
        return order.getId();
    }

    @Override
    public Map<String, Object> detail(Long orderId)
    {
        QmInspectionOrder order = getOrder(orderId);
        Map<String, Object> result = new HashMap<>();
        result.put("order", order);
        result.put("task", taskMapper.selectById(order.getTaskId()));
        result.put("items", taskItemMapper.selectList(new LambdaQueryWrapper<QmInspectionTaskItem>()
                .eq(QmInspectionTaskItem::getTaskId, order.getTaskId())
                .orderByAsc(QmInspectionTaskItem::getSortNo)
                .orderByAsc(QmInspectionTaskItem::getId)));
        result.put("results", resultMapper.selectList(new LambdaQueryWrapper<QmInspectionResult>()
                .eq(QmInspectionResult::getInspectionOrderId, orderId)
                .orderByAsc(QmInspectionResult::getTaskItemId)
                .orderByAsc(QmInspectionResult::getSampleNo)));
        result.put("defects", defectMapper.selectList(new LambdaQueryWrapper<QmInspectionDefect>()
                .eq(QmInspectionDefect::getInspectionOrderId, orderId)
                .orderByAsc(QmInspectionDefect::getId)));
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
        QmInspectionOrder order = getOrder(dto.getOrderId());
        requireInProgress(order);
        Map<Long, QmInspectionTaskItem> itemMap = loadTaskItems(order.getTaskId());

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

        defectMapper.delete(new LambdaQueryWrapper<QmInspectionDefect>()
                .eq(QmInspectionDefect::getInspectionOrderId, order.getId()));
        resultMapper.delete(new LambdaQueryWrapper<QmInspectionResult>()
                .eq(QmInspectionResult::getInspectionOrderId, order.getId()));

        Date now = new Date();
        for (ResultEntry entry : entries)
        {
            QmInspectionTaskItem item = itemMap.get(entry.getTaskItemId());
            String judgement = resolveJudgement(item, entry);
            QmInspectionResult row = new QmInspectionResult();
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
        QmInspectionOrder touch = new QmInspectionOrder();
        touch.setId(order.getId());
        touch.setSampledQty(entries.size());
        touch.setUpdatedAt(now);
        int updated = orderMapper.update(touch, new LambdaUpdateWrapper<QmInspectionOrder>()
                .eq(QmInspectionOrder::getId, order.getId())
                .eq(QmInspectionOrder::getOrderStatus, QmsStatus.OrderStatus.IN_PROGRESS));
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
        QmInspectionOrder order = getOrder(dto.getOrderId());
        requireInProgress(order);
        if (dto.getDefectCodeId() == null)
        {
            throw new ServiceException("缺陷代码必填");
        }
        if (dto.getDefectQty() == null || dto.getDefectQty().signum() <= 0)
        {
            throw new ServiceException("缺陷数量必须大于 0");
        }
        QmDefectCode code = defectCodeMapper.selectById(dto.getDefectCodeId());
        if (code == null)
        {
            throw new ServiceException("缺陷代码不存在：" + dto.getDefectCodeId());
        }
        if (dto.getTaskItemId() != null && !loadTaskItems(order.getTaskId()).containsKey(dto.getTaskItemId()))
        {
            throw new ServiceException("缺陷条目引用了不属于该任务的项目：" + dto.getTaskItemId());
        }
        QmInspectionDefect defect = new QmInspectionDefect();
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
        QmInspectionOrder order = getOrder(orderId);
        requireInProgress(order);
        QmInspectionTask task = taskMapper.selectById(order.getTaskId());
        Map<Long, QmInspectionTaskItem> itemMap = loadTaskItems(order.getTaskId());
        List<QmInspectionResult> results = resultMapper.selectList(new LambdaQueryWrapper<QmInspectionResult>()
                .eq(QmInspectionResult::getInspectionOrderId, orderId));

        Map<Long, Integer> failCountMap = new HashMap<>();
        for (QmInspectionResult row : results)
        {
            if (QmsStatus.Judgement.FAIL.equals(row.getJudgement()))
            {
                failCountMap.merge(row.getTaskItemId(), 1, Integer::sum);
            }
        }

        List<String> missing = new ArrayList<>();
        boolean anyItemFail = false;
        for (QmInspectionTaskItem item : itemMap.values())
        {
            boolean hasResult = results.stream().anyMatch(r -> r.getTaskItemId().equals(item.getId())
                    && !QmsStatus.Judgement.PENDING.equals(r.getJudgement()));
            if (Integer.valueOf(1).equals(item.getRequiredFlag()) && !hasResult)
            {
                if (Integer.valueOf(1).equals(item.getAllowNa()))
                {
                    boolean hasNa = results.stream().anyMatch(r -> r.getTaskItemId().equals(item.getId())
                            && QmsStatus.Judgement.NA.equals(r.getJudgement()));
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

        String overall = anyItemFail ? QmsStatus.Result.FAIL : QmsStatus.Result.PASS;
        QmInspectionOrder finish = new QmInspectionOrder();
        finish.setId(orderId);
        finish.setInspectedQty(inspectedQty);
        finish.setPassQty(passQty);
        finish.setFailQty(failQty);
        finish.setSampledQty(results.size());
        finish.setOverallResult(overall);
        finish.setOrderStatus(QmsStatus.OrderStatus.SUBMITTED);
        finish.setSubmittedAt(new Date());
        finish.setConclusion(dto == null ? null : dto.getConclusion());
        // 条件更新（当前读）：并发双提交只有一次 IN_PROGRESS→SUBMITTED 能命中，
        // 后到者影响行数为 0 即抛错回滚，杜绝双份检验结论与状态日志
        int updated = orderMapper.update(finish, new LambdaUpdateWrapper<QmInspectionOrder>()
                .eq(QmInspectionOrder::getId, orderId)
                .eq(QmInspectionOrder::getOrderStatus, QmsStatus.OrderStatus.IN_PROGRESS));
        if (updated == 0)
        {
            throw new ServiceException("检验单已被他人提交或状态已变化，请刷新后重试");
        }
        statusLogService.log(QmsStatus.BusinessType.INSPECTION_ORDER, orderId,
                QmsStatus.OrderStatus.IN_PROGRESS, QmsStatus.OrderStatus.SUBMITTED, "提交检验，判定：" + overall, userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void confirm(Long orderId, OrderConfirmDTO dto, Long userId)
    {
        QmInspectionOrder order = getOrder(orderId);
        if (!QmsStatus.OrderStatus.SUBMITTED.equals(order.getOrderStatus()))
        {
            throw new ServiceException("只有已提交的检验单可以质量确认");
        }
        if (dto == null || !StringUtils.hasText(dto.getResult()))
        {
            throw new ServiceException("确认判定结果必填");
        }
        String result = dto.getResult();
        if (!QmsStatus.Result.PASS.equals(result) && !QmsStatus.Result.FAIL.equals(result)
                && !QmsStatus.Result.CONCESSION.equals(result))
        {
            throw new ServiceException("确认判定结果非法：" + result);
        }
        if (QmsStatus.Result.CONCESSION.equals(result) && !StringUtils.hasText(dto.getConclusion()))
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
        order.setOrderStatus(QmsStatus.OrderStatus.CONFIRMED);
        QmInspectionOrder finish = new QmInspectionOrder();
        finish.setId(orderId);
        finish.setOverallResult(result);
        finish.setConfirmedBy(userId);
        finish.setConfirmedAt(order.getConfirmedAt());
        finish.setConclusion(order.getConclusion());
        finish.setOrderStatus(QmsStatus.OrderStatus.CONFIRMED);
        // 条件更新（当前读）：并发双确认只有一次 SUBMITTED→CONFIRMED 能命中，
        // 后到者影响行数为 0 即抛错回滚，杜绝双份不合格单（NCR）/双份状态日志/双份事件投递
        int updated = orderMapper.update(finish, new LambdaUpdateWrapper<QmInspectionOrder>()
                .eq(QmInspectionOrder::getId, orderId)
                .eq(QmInspectionOrder::getOrderStatus, QmsStatus.OrderStatus.SUBMITTED));
        if (updated == 0)
        {
            throw new ServiceException("检验单已被他人确认或状态已变化，请刷新后重试");
        }

        QmInspectionTask task = taskMapper.selectById(order.getTaskId());
        String fromTask = task.getTaskStatus();
        task.setTaskStatus(QmsStatus.TaskStatus.COMPLETED);
        task.setCompletedAt(new Date());
        task.setLatestOrderId(orderId);
        task.setUpdatedBy(userId);
        taskMapper.updateById(task);

        statusLogService.log(QmsStatus.BusinessType.INSPECTION_ORDER, orderId,
                QmsStatus.OrderStatus.SUBMITTED, order.getOrderStatus(), "质量确认：" + result, userId);
        statusLogService.log(QmsStatus.BusinessType.TASK, task.getId(), fromTask,
                QmsStatus.TaskStatus.COMPLETED, "检验完成，判定：" + result, userId);

        if (QmsStatus.Result.FAIL.equals(result))
        {
            nonconformanceService.createFromInspection(task, order,
                    StringUtils.hasText(dto.getConclusion()) ? dto.getConclusion() : "检验判定不合格", userId);
        }
        if (task.getPatrolScheduleId() != null)
        {
            patrolSchedulerService.completeByTask(task.getId());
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
        QmInspectionTask task = taskMapper.selectByIdForUpdate(dto.getTaskId());
        if (task == null)
        {
            throw new ServiceException("检验任务不存在：" + dto.getTaskId());
        }
        Long activeCount = orderMapper.selectCount(new LambdaQueryWrapper<QmInspectionOrder>()
                .eq(QmInspectionOrder::getTaskId, task.getId())
                .eq(QmInspectionOrder::getOrderStatus, QmsStatus.OrderStatus.IN_PROGRESS));
        if (activeCount > 0)
        {
            throw new ServiceException("存在进行中的检验单，不能发起复检");
        }
        QmInspectionOrder last = orderMapper.selectOne(new LambdaQueryWrapper<QmInspectionOrder>()
                .eq(QmInspectionOrder::getTaskId, task.getId())
                .orderByDesc(QmInspectionOrder::getAttemptNo)
                .last("limit 1"));
        if (last == null || !QmsStatus.OrderStatus.CONFIRMED.equals(last.getOrderStatus()))
        {
            throw new ServiceException("任务没有已完成质量确认的检验单，不能发起复检");
        }
        if (QmsStatus.Result.PASS.equals(last.getOverallResult()))
        {
            throw new ServiceException("最近一轮检验判定合格，无需复检");
        }
        QmInspectionOrder order = new QmInspectionOrder();
        order.setInspectionNo(businessCodeService.generate(QmsStatus.CodeRule.ORDER));
        order.setTaskId(task.getId());
        order.setAttemptNo(last.getAttemptNo() + 1);
        order.setReinspectionOfOrderId(last.getId());
        order.setReinspectionReason(dto.getReason());
        order.setOrderStatus(QmsStatus.OrderStatus.IN_PROGRESS);
        order.setOverallResult(QmsStatus.Result.PENDING);
        order.setInspectorId(userId);
        order.setInspectedAt(new Date());
        orderMapper.insert(order);

        String from = task.getTaskStatus();
        task.setTaskStatus(QmsStatus.TaskStatus.IN_PROGRESS);
        task.setLatestOrderId(order.getId());
        task.setUpdatedBy(userId);
        taskMapper.updateById(task);
        statusLogService.log(QmsStatus.BusinessType.TASK, task.getId(), from,
                QmsStatus.TaskStatus.IN_PROGRESS, "发起复检：" + dto.getReason(), userId);
        statusLogService.log(QmsStatus.BusinessType.INSPECTION_ORDER, order.getId(), null,
                order.getOrderStatus(), "复检第 " + order.getAttemptNo() + " 轮", userId);
        return order.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancelOrder(Long orderId, String reason, Long userId)
    {
        QmInspectionOrder order = getOrder(orderId);
        requireInProgress(order);
        if (!StringUtils.hasText(reason))
        {
            throw new ServiceException("取消检验单必须填写原因");
        }
        // 条件更新（当前读）：取消与提交/确认并发时只有一方能命中 IN_PROGRESS，
        // 后到者影响行数为 0 抛错回滚，不允许取消掉已被提交的单子
        QmInspectionOrder cancel = new QmInspectionOrder();
        cancel.setId(orderId);
        cancel.setOrderStatus(QmsStatus.OrderStatus.CANCELLED);
        cancel.setConclusion(reason);
        int updated = orderMapper.update(cancel, new LambdaUpdateWrapper<QmInspectionOrder>()
                .eq(QmInspectionOrder::getId, orderId)
                .eq(QmInspectionOrder::getOrderStatus, QmsStatus.OrderStatus.IN_PROGRESS));
        if (updated == 0)
        {
            throw new ServiceException("检验单已被他人处理或状态已变化，请刷新后重试");
        }
        statusLogService.log(QmsStatus.BusinessType.INSPECTION_ORDER, orderId,
                QmsStatus.OrderStatus.IN_PROGRESS, QmsStatus.OrderStatus.CANCELLED, reason, userId);

        QmInspectionTask task = taskMapper.selectById(order.getTaskId());
        if (task != null && QmsStatus.TaskStatus.IN_PROGRESS.equals(task.getTaskStatus()))
        {
            // 任务退回同样带当前状态条件：并发的确认已把任务置 COMPLETED 时不回退
            QmInspectionTask revert = new QmInspectionTask();
            revert.setId(task.getId());
            revert.setTaskStatus(task.getAssignedTo() == null
                    ? QmsStatus.TaskStatus.PENDING : QmsStatus.TaskStatus.ASSIGNED);
            revert.setUpdatedBy(userId);
            int reverted = taskMapper.update(revert, new LambdaUpdateWrapper<QmInspectionTask>()
                    .eq(QmInspectionTask::getId, task.getId())
                    .eq(QmInspectionTask::getTaskStatus, QmsStatus.TaskStatus.IN_PROGRESS));
            if (reverted > 0)
            {
                statusLogService.log(QmsStatus.BusinessType.TASK, task.getId(),
                        QmsStatus.TaskStatus.IN_PROGRESS, revert.getTaskStatus(), "检验单取消，任务退回", userId);
            }
        }
    }

    private QmInspectionOrder getOrder(Long orderId)
    {
        QmInspectionOrder order = orderId == null ? null : orderMapper.selectById(orderId);
        if (order == null)
        {
            throw new ServiceException("检验执行单不存在：" + orderId);
        }
        return order;
    }

    private void requireInProgress(QmInspectionOrder order)
    {
        if (!QmsStatus.OrderStatus.IN_PROGRESS.equals(order.getOrderStatus()))
        {
            throw new ServiceException("检验单当前状态不允许该操作：" + order.getOrderStatus());
        }
    }

    private Map<Long, QmInspectionTaskItem> loadTaskItems(Long taskId)
    {
        List<QmInspectionTaskItem> items = taskItemMapper.selectList(new LambdaQueryWrapper<QmInspectionTaskItem>()
                .eq(QmInspectionTaskItem::getTaskId, taskId));
        Map<Long, QmInspectionTaskItem> map = new LinkedHashMap<>();
        for (QmInspectionTaskItem item : items)
        {
            map.put(item.getId(), item);
        }
        return map;
    }

    private BigDecimal sumDefectQty(Long orderId)
    {
        List<QmInspectionDefect> defects = defectMapper.selectList(new LambdaQueryWrapper<QmInspectionDefect>()
                .eq(QmInspectionDefect::getInspectionOrderId, orderId));
        BigDecimal total = BigDecimal.ZERO;
        for (QmInspectionDefect defect : defects)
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
    private String resolveJudgement(QmInspectionTaskItem item, ResultEntry entry)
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
            if (QmsStatus.Judgement.PENDING.equals(auto))
            {
                throw new ServiceException("项目 " + item.getItemCodeSnapshot() + " 无法自动判定，请人工给出判定");
            }
            return auto;
        }
        if (!QmsStatus.Judgement.PASS.equals(manual) && !QmsStatus.Judgement.FAIL.equals(manual)
                && !QmsStatus.Judgement.NA.equals(manual))
        {
            throw new ServiceException("判定值非法：" + manual);
        }
        if (QmsStatus.Judgement.NA.equals(manual) && !Integer.valueOf(1).equals(item.getAllowNa()))
        {
            throw new ServiceException("项目 " + item.getItemCodeSnapshot() + " 不允许 N/A");
        }
        if (!manual.equals(auto) && !StringUtils.hasText(entry.getRemark()))
        {
            throw new ServiceException("项目 " + item.getItemCodeSnapshot() + " 人工判定与自动判定不一致，必须填写改判备注");
        }
        return manual;
    }

    private void enqueueInspectionResult(QmInspectionTask task, QmInspectionOrder order)
    {
        JSONObject payload = new JSONObject();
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
        outboxService.enqueue("QMS:INSPECTION_RESULT:" + order.getId(), QmsStatus.EventType.INSPECTION_RESULT,
                "INSPECTION_ORDER", order.getId(), payload.toJSONString());
    }
}
