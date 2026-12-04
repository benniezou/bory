package com.bory.production.service.impl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.production.domain.ProdInspTask;
import com.bory.production.domain.ProdInspTaskItem;
import com.bory.production.domain.dto.ProdInspTaskItemSubmitDTO;
import com.bory.production.domain.dto.ProdInspTaskSubmitDTO;
import com.bory.production.domain.vo.ProdInspTaskDetailVO;
import com.bory.production.mapper.ProdInspTaskItemMapper;
import com.bory.production.mapper.ProdInspTaskMapper;
import com.bory.production.service.IProdInspTaskService;
import com.bory.qc.domain.QcBaseline;
import com.bory.qc.domain.QcNcr;
import com.bory.qc.mapper.QcBaselineMapper;
import com.bory.qc.mapper.QcNcrMapper;
import com.bory.system.service.IBusinessCodeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * 生产巡检任务服务实现
 * <p>
 * 提交事务内先对任务行加锁（FOR UPDATE），再逐条重算单项判定并回写；
 * 不合格项生成 NCR 时 inspId 留空、qtyHold=0——品保处置环节会因 inspId 为空跳过
 * HOLD 库存移动（QcNcrServiceImpl.dispose），因此 IPQC 巡检只落质量单据、不触碰库存。
 * </p>
 *
 * @author bory
 * @date 2026-12-02
 */
@Service
public class ProdInspTaskServiceImpl implements IProdInspTaskService
{
    /** 任务状态（字典 prod_insp_task_status） */
    private static final String TASK_PENDING = "PENDING";

    private static final String TASK_IN_PROGRESS = "IN_PROGRESS";

    private static final String TASK_COMPLETED = "COMPLETED";

    private static final String TASK_CANCELLED = "CANCELLED";

    /** 业务结论（字典 prod_insp_biz_result） */
    private static final String BIZ_PASS = "PASS";

    private static final String BIZ_FAIL = "FAIL";

    /** 单项判定（字典 prod_insp_item_result） */
    private static final String ITEM_UNCHECKED = "UNCHECKED";

    private static final String ITEM_PASS = "PASS";

    private static final String ITEM_FAIL = "FAIL";

    /** 值类型与定性结果（字典 prod_insp_value_type / prod_insp_qualitative_val） */
    private static final String VALUE_TYPE_NUMERIC = "NUMERIC";

    private static final String QUAL_NORMAL = "NORMAL";

    private static final String QUAL_ABNORMAL = "ABNORMAL";

    private static final String QUAL_NA = "NA";

    /** 必检标识 */
    private static final String MANDATORY_YES = "1";

    /** 逾期标识 */
    private static final String OVERDUE_YES = "1";

    /** NCR 联动：来源类型、初始状态、默认缺陷等级 */
    private static final String SOURCE_TYPE_IPQC = "IPQC";

    private static final String NCR_DISPOSITION_PENDING = "PENDING";

    private static final String NCR_STATUS_OPEN = "OPEN";

    private static final String DEFAULT_DEFECT_LEVEL = "MAJOR";

    private static final String RULE_NCR = "QC_NCR";

    /** 文本列长度上限 */
    private static final int DEFECT_SUMMARY_MAX_LENGTH = 500;

    private static final int EXEC_REMARK_MAX_LENGTH = 500;

    @Autowired
    private ProdInspTaskMapper taskMapper;

    @Autowired
    private ProdInspTaskItemMapper taskItemMapper;

    @Autowired
    private QcBaselineMapper baselineMapper;

    @Autowired
    private QcNcrMapper ncrMapper;

    @Autowired
    private IBusinessCodeService businessCodeService;

    @Override
    public IPage<ProdInspTask> selectTaskPage(Page<ProdInspTask> page, ProdInspTask query,
            LocalDateTime plannedFrom, LocalDateTime plannedTo)
    {
        ProdInspTask q = query == null ? new ProdInspTask() : query;
        LambdaQueryWrapper<ProdInspTask> wrapper = new LambdaQueryWrapper<ProdInspTask>()
                .like(StringUtils.hasText(q.getTaskNo()), ProdInspTask::getTaskNo, q.getTaskNo())
                .like(StringUtils.hasText(q.getPlanCode()), ProdInspTask::getPlanCode, q.getPlanCode())
                .like(StringUtils.hasText(q.getPlanName()), ProdInspTask::getPlanName, q.getPlanName())
                .like(StringUtils.hasText(q.getMaterialCode()), ProdInspTask::getMaterialCode, q.getMaterialCode())
                .like(StringUtils.hasText(q.getMaterialName()), ProdInspTask::getMaterialName, q.getMaterialName())
                .like(StringUtils.hasText(q.getProdOrderNo()), ProdInspTask::getProdOrderNo, q.getProdOrderNo())
                .eq(q.getPlanId() != null, ProdInspTask::getPlanId, q.getPlanId())
                .eq(q.getMaterialId() != null, ProdInspTask::getMaterialId, q.getMaterialId())
                .eq(q.getInspectorId() != null, ProdInspTask::getInspectorId, q.getInspectorId())
                .eq(StringUtils.hasText(q.getTaskStatus()), ProdInspTask::getTaskStatus, q.getTaskStatus())
                .eq(StringUtils.hasText(q.getBizResult()), ProdInspTask::getBizResult, q.getBizResult())
                .eq(StringUtils.hasText(q.getIsOverdue()), ProdInspTask::getIsOverdue, q.getIsOverdue())
                .ge(plannedFrom != null, ProdInspTask::getScheduledAt, plannedFrom)
                .le(plannedTo != null, ProdInspTask::getScheduledAt, plannedTo)
                .orderByDesc(ProdInspTask::getScheduledAt)
                .orderByDesc(ProdInspTask::getId);
        return taskMapper.selectPage(page, wrapper);
    }

    @Override
    public ProdInspTaskDetailVO selectTaskDetail(Long id)
    {
        ProdInspTask task = selectTaskById(id);
        List<ProdInspTaskItem> items = taskItemMapper.selectList(new LambdaQueryWrapper<ProdInspTaskItem>()
                .eq(ProdInspTaskItem::getTaskId, task.getId())
                .orderByAsc(ProdInspTaskItem::getSortOrder)
                .orderByAsc(ProdInspTaskItem::getId));
        ProdInspTaskDetailVO vo = new ProdInspTaskDetailVO();
        vo.setTask(task);
        vo.setItems(items);
        QcBaseline baseline = task.getBaselineId() == null ? null : baselineMapper.selectById(task.getBaselineId());
        vo.setBaselineName(baseline == null ? null : baseline.getBaselineName());
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveTaskDraft(Long id, ProdInspTaskSubmitDTO dto, String operator)
    {
        ProdInspTask task = lockTask(id);
        if (!TASK_PENDING.equals(task.getTaskStatus()) && !TASK_IN_PROGRESS.equals(task.getTaskStatus()))
        {
            throw new ServiceException("当前任务状态不允许编辑实测值");
        }
        applySubmittedValues(task, dto, false, operator);
        if (task.getStartedAt() == null)
        {
            task.setStartedAt(LocalDateTime.now());
        }
        task.setTaskStatus(TASK_IN_PROGRESS);
        if (dto != null && StringUtils.hasText(dto.getExecRemark()))
        {
            task.setExecRemark(truncate(dto.getExecRemark(), EXEC_REMARK_MAX_LENGTH));
        }
        task.setUpdateBy(operator);
        taskMapper.updateById(task);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void submitTask(Long id, ProdInspTaskSubmitDTO dto, String operator)
    {
        ProdInspTask task = lockTask(id);
        if (!TASK_PENDING.equals(task.getTaskStatus()) && !TASK_IN_PROGRESS.equals(task.getTaskStatus()))
        {
            throw new ServiceException("当前任务状态不允许提交");
        }
        List<ProdInspTaskItem> items = applySubmittedValues(task, dto, true, operator);
        boolean hasFail = false;
        for (ProdInspTaskItem item : items)
        {
            if (ITEM_FAIL.equals(item.getItemResult()))
            {
                hasFail = true;
                break;
            }
        }
        task.setBizResult(hasFail ? BIZ_FAIL : BIZ_PASS);
        if (hasFail)
        {
            QcNcr ncr = createNcr(task, dto, items, operator);
            task.setQcNcrId(ncr.getId());
            task.setQcNcrNo(ncr.getNcrNo());
        }
        LocalDateTime now = LocalDateTime.now();
        if (task.getStartedAt() == null)
        {
            task.setStartedAt(now);
        }
        task.setTaskStatus(TASK_COMPLETED);
        task.setCompletedAt(now);
        if (dto != null && StringUtils.hasText(dto.getExecRemark()))
        {
            task.setExecRemark(truncate(dto.getExecRemark(), EXEC_REMARK_MAX_LENGTH));
        }
        task.setUpdateBy(operator);
        taskMapper.updateById(task);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancelTask(Long id, String operator)
    {
        ProdInspTask task = lockTask(id);
        if (!TASK_PENDING.equals(task.getTaskStatus()) && !TASK_IN_PROGRESS.equals(task.getTaskStatus()))
        {
            throw new ServiceException("只有待执行或执行中的任务可以取消");
        }
        task.setTaskStatus(TASK_CANCELLED);
        task.setUpdateBy(operator);
        taskMapper.updateById(task);
    }

    @Override
    public Map<String, Object> selectTaskStats()
    {
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("pendingCount", countByStatus(TASK_PENDING));
        stats.put("inProgressCount", countByStatus(TASK_IN_PROGRESS));
        stats.put("completedCount", countByStatus(TASK_COMPLETED));
        stats.put("cancelledCount", countByStatus(TASK_CANCELLED));
        stats.put("overdueCount", taskMapper.selectCount(new LambdaQueryWrapper<ProdInspTask>()
                .eq(ProdInspTask::getIsOverdue, OVERDUE_YES)
                .in(ProdInspTask::getTaskStatus, TASK_PENDING, TASK_IN_PROGRESS)));
        stats.put("todayCompletedCount", taskMapper.selectCount(new LambdaQueryWrapper<ProdInspTask>()
                .eq(ProdInspTask::getTaskStatus, TASK_COMPLETED)
                .ge(ProdInspTask::getCompletedAt, LocalDate.now().atStartOfDay())));
        return stats;
    }

    /**
     * 回填提交行并重算单项判定：只更新属于当前任务的明细，拒绝跨任务写入。
     * finalize=true 时执行必检未检与不合格未描述的拦截。
     */
    private List<ProdInspTaskItem> applySubmittedValues(ProdInspTask task, ProdInspTaskSubmitDTO dto,
            boolean finalize, String operator)
    {
        List<ProdInspTaskItem> items = taskItemMapper.selectList(new LambdaQueryWrapper<ProdInspTaskItem>()
                .eq(ProdInspTaskItem::getTaskId, task.getId())
                .orderByAsc(ProdInspTaskItem::getSortOrder)
                .orderByAsc(ProdInspTaskItem::getId));
        if (items.isEmpty())
        {
            throw new ServiceException("巡检任务没有明细项目，无法执行");
        }
        Map<Long, ProdInspTaskItem> itemById = new HashMap<>();
        for (ProdInspTaskItem item : items)
        {
            itemById.put(item.getId(), item);
        }
        Map<Long, ProdInspTaskItemSubmitDTO> submitted = new HashMap<>();
        if (dto != null && dto.getItems() != null)
        {
            for (ProdInspTaskItemSubmitDTO row : dto.getItems())
            {
                if (row == null || row.getTaskItemId() == null)
                {
                    throw new ServiceException("提交的明细行缺少任务明细ID");
                }
                if (!itemById.containsKey(row.getTaskItemId()))
                {
                    throw new ServiceException("提交的明细不属于当前巡检任务：" + row.getTaskItemId());
                }
                submitted.put(row.getTaskItemId(), row);
            }
        }
        for (ProdInspTaskItem item : items)
        {
            ProdInspTaskItemSubmitDTO row = submitted.get(item.getId());
            if (row != null)
            {
                item.setMeasuredVal(row.getMeasuredVal());
                item.setQualitativeVal(row.getQualitativeVal());
                item.setDefectDesc(row.getDefectDesc());
                item.setAttachmentUrls(row.getAttachmentUrls());
                item.setRemark(row.getRemark());
            }
            String result = evaluateItem(item);
            item.setItemResult(result);
            if (finalize)
            {
                if (MANDATORY_YES.equals(item.getIsMandatory()) && ITEM_UNCHECKED.equals(result))
                {
                    throw new ServiceException("必检项[" + item.getItemName() + "]未填写检验结果");
                }
                if (ITEM_FAIL.equals(result) && !StringUtils.hasText(item.getDefectDesc()))
                {
                    throw new ServiceException("不合格项[" + item.getItemName() + "]必须填写异常现象描述");
                }
            }
            item.setUpdateBy(operator);
            taskItemMapper.updateById(item);
        }
        return items;
    }

    /**
     * 服务端判定：
     * 定量项按上下限（LSL/USL）比对，未填上限或下限的一侧不参与判定；
     * 定性/文本项 NORMAL/NA=PASS、ABNORMAL=FAIL，未填=UNCHECKED。
     */
    private String evaluateItem(ProdInspTaskItem item)
    {
        if (VALUE_TYPE_NUMERIC.equals(item.getValueType()))
        {
            BigDecimal measured = item.getMeasuredVal();
            if (measured == null)
            {
                return ITEM_UNCHECKED;
            }
            if (item.getUpperLimit() != null && measured.compareTo(item.getUpperLimit()) > 0)
            {
                return ITEM_FAIL;
            }
            if (item.getLowerLimit() != null && measured.compareTo(item.getLowerLimit()) < 0)
            {
                return ITEM_FAIL;
            }
            return ITEM_PASS;
        }
        String qualitative = item.getQualitativeVal();
        if (!StringUtils.hasText(qualitative))
        {
            return ITEM_UNCHECKED;
        }
        if (QUAL_ABNORMAL.equals(qualitative))
        {
            return ITEM_FAIL;
        }
        return QUAL_NORMAL.equals(qualitative) || QUAL_NA.equals(qualitative) ? ITEM_PASS : ITEM_UNCHECKED;
    }

    /**
     * 不合格联动：生成 source_type=IPQC 的 NCR，inspId 留空（处置时跳过库存移动），
     * qtyNg 以 1 作批次数占位，批次号沿用生产工单号便于追溯。
     */
    private QcNcr createNcr(ProdInspTask task, ProdInspTaskSubmitDTO dto, List<ProdInspTaskItem> items,
            String operator)
    {
        QcNcr ncr = new QcNcr();
        ncr.setNcrNo(businessCodeService.generate(RULE_NCR));
        ncr.setSourceType(SOURCE_TYPE_IPQC);
        ncr.setMaterialId(task.getMaterialId());
        ncr.setMaterialCode(task.getMaterialCode());
        ncr.setMaterialName(task.getMaterialName());
        ncr.setBatchNo(task.getProdOrderNo());
        ncr.setQtyNg(BigDecimal.ONE);
        ncr.setQtyHold(BigDecimal.ZERO);
        ncr.setQtyDisposed(BigDecimal.ZERO);
        ncr.setDefectLevel(dto != null && StringUtils.hasText(dto.getDefectLevel()) ? dto.getDefectLevel()
                : DEFAULT_DEFECT_LEVEL);
        ncr.setDefectSummary(resolveDefectSummary(task, dto, items));
        ncr.setDispositionType(NCR_DISPOSITION_PENDING);
        ncr.setNcrStatus(NCR_STATUS_OPEN);
        ncr.setHandlerName(operator);
        ncr.setCreateBy(operator);
        ncr.setUpdateBy(operator);
        ncrMapper.insert(ncr);
        return ncr;
    }

    /**
     * 不合格描述：优先取提交入参，否则按不合格项自动汇总，超长截断到列宽。
     */
    private String resolveDefectSummary(ProdInspTask task, ProdInspTaskSubmitDTO dto, List<ProdInspTaskItem> items)
    {
        if (dto != null && StringUtils.hasText(dto.getDefectSummary()))
        {
            return truncate(dto.getDefectSummary(), DEFECT_SUMMARY_MAX_LENGTH);
        }
        List<String> parts = new ArrayList<>();
        for (ProdInspTaskItem item : items)
        {
            if (ITEM_FAIL.equals(item.getItemResult()))
            {
                parts.add(item.getItemName() + "：" + item.getDefectDesc());
            }
        }
        String prefix = "巡检任务[" + task.getTaskNo() + "]不合格：";
        return truncate(prefix + String.join("；", parts), DEFECT_SUMMARY_MAX_LENGTH);
    }

    private Long countByStatus(String taskStatus)
    {
        return taskMapper.selectCount(new LambdaQueryWrapper<ProdInspTask>()
                .eq(ProdInspTask::getTaskStatus, taskStatus));
    }

    private ProdInspTask selectTaskById(Long id)
    {
        ProdInspTask task = id == null ? null : taskMapper.selectById(id);
        if (task == null)
        {
            throw new ServiceException("巡检任务不存在或已删除");
        }
        return task;
    }

    /**
     * 行锁读取：并发提交/取消时串行化状态流转。
     */
    private ProdInspTask lockTask(Long id)
    {
        if (id == null)
        {
            throw new ServiceException("巡检任务ID不能为空");
        }
        ProdInspTask task = taskMapper.selectByIdForUpdate(id);
        if (task == null)
        {
            throw new ServiceException("巡检任务不存在或已删除");
        }
        return task;
    }

    private String truncate(String text, int maxLength)
    {
        if (text == null || text.length() <= maxLength)
        {
            return text;
        }
        return text.substring(0, maxLength);
    }
}
