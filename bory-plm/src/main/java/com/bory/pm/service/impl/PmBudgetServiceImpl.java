package com.bory.pm.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.common.utils.SecurityUtils;
import com.bory.pm.constant.PmConstants;
import com.bory.pm.domain.PmProject;
import com.bory.pm.domain.PmProjectBudget;
import com.bory.pm.domain.PmProjectBudgetAllocation;
import com.bory.pm.domain.PmProjectBudgetChange;
import com.bory.pm.domain.PmProjectBudgetItem;
import com.bory.pm.domain.PmProjectPhase;
import com.bory.pm.domain.dto.PmBudgetAllocationLineDTO;
import com.bory.pm.domain.dto.PmBudgetAllocationSaveDTO;
import com.bory.pm.domain.dto.PmBudgetChangeDTO;
import com.bory.pm.domain.dto.PmBudgetItemSaveDTO;
import com.bory.pm.domain.dto.PmBudgetSaveDTO;
import com.bory.pm.domain.vo.PmBudgetDetailVO;
import com.bory.pm.mapper.PmProjectBudgetAllocationMapper;
import com.bory.pm.mapper.PmProjectBudgetChangeMapper;
import com.bory.pm.mapper.PmProjectBudgetItemMapper;
import com.bory.pm.mapper.PmProjectBudgetMapper;
import com.bory.pm.mapper.PmProjectPhaseMapper;
import com.bory.pm.service.IPmBudgetService;
import com.bory.pm.service.IPmProjectService;
import com.bory.system.number.service.BusinessNumberService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 项目预算服务实现
 * <p>
 * 一个项目仅一份预算（pm_project_budget 活行唯一键 project_id）：创建后再改金额必须走预算调整，
 * 调整会写 pm_project_budget_change 履历并把 budget_version 推进一位。预算总额一律由明细合计得出，
 * 客户端传入的总额不参与计算。
 *
 * @author bory
 * @date 2026-12-08
 */
@Service
public class PmBudgetServiceImpl implements IPmBudgetService
{
    /** 字典 erp_pm_budget_change_status 无 APPLIED 值，调整即生效，取最接近的“已确认” */
    private static final String BUDGET_CHANGE_STATUS_APPLIED = "CONFIRMED";
    /** pm_project_budget_change.remark 长度上限 */
    private static final int SNAPSHOT_REMARK_MAX_LENGTH = 500;
    private static final DateTimeFormatter PERIOD_MONTH_FORMATTER = DateTimeFormatter.ofPattern("uuuu-MM");
    private static final String DEFAULT_CURRENCY = "CNY";

    private final PmProjectBudgetMapper budgetMapper;
    private final PmProjectBudgetItemMapper budgetItemMapper;
    private final PmProjectBudgetAllocationMapper allocationMapper;
    private final PmProjectBudgetChangeMapper budgetChangeMapper;
    private final PmProjectPhaseMapper phaseMapper;
    private final IPmProjectService projectService;
    private final BusinessNumberService businessNumberService;
    private final ObjectMapper objectMapper;

    public PmBudgetServiceImpl(PmProjectBudgetMapper budgetMapper,
                               PmProjectBudgetItemMapper budgetItemMapper,
                               PmProjectBudgetAllocationMapper allocationMapper,
                               PmProjectBudgetChangeMapper budgetChangeMapper,
                               PmProjectPhaseMapper phaseMapper,
                               IPmProjectService projectService,
                               BusinessNumberService businessNumberService,
                               ObjectMapper objectMapper)
    {
        this.budgetMapper = budgetMapper;
        this.budgetItemMapper = budgetItemMapper;
        this.allocationMapper = allocationMapper;
        this.budgetChangeMapper = budgetChangeMapper;
        this.phaseMapper = phaseMapper;
        this.projectService = projectService;
        this.businessNumberService = businessNumberService;
        this.objectMapper = objectMapper;
    }

    @Override
    public IPage<PmProjectBudget> pageBudgets(Page<PmProjectBudget> page, PmProjectBudget query)
    {
        LambdaQueryWrapper<PmProjectBudget> wrapper = Wrappers.lambdaQuery();
        if (query != null)
        {
            wrapper.eq(query.getProjectId() != null, PmProjectBudget::getProjectId, query.getProjectId())
                    .like(StringUtils.hasText(query.getBudgetNo()), PmProjectBudget::getBudgetNo, query.getBudgetNo())
                    .eq(StringUtils.hasText(query.getStatus()), PmProjectBudget::getStatus, query.getStatus())
                    .eq(StringUtils.hasText(query.getCurrency()), PmProjectBudget::getCurrency, query.getCurrency());
        }
        if (query != null && query.getProjectId() != null)
        {
            projectService.requireProjectReadAccess(query.getProjectId());
        }
        else
        {
            List<Long> readableProjectIds = projectService.listReadableProjectIds();
            if (readableProjectIds != null)
            {
                if (readableProjectIds.isEmpty())
                {
                    wrapper.eq(PmProjectBudget::getProjectId, -1L);
                }
                else
                {
                    wrapper.in(PmProjectBudget::getProjectId, readableProjectIds);
                }
            }
        }
        wrapper.orderByDesc(PmProjectBudget::getGmtCreate);
        return budgetMapper.selectPage(page, wrapper);
    }

    @Override
    public PmBudgetDetailVO getBudgetDetail(Long id)
    {
        PmProjectBudget budget = requireBudget(id);
        PmBudgetDetailVO vo = new PmBudgetDetailVO();
        vo.setBudget(budget);
        vo.setItems(listItems(id));
        LambdaQueryWrapper<PmProjectBudgetAllocation> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(PmProjectBudgetAllocation::getBudgetId, id)
                .orderByAsc(PmProjectBudgetAllocation::getBudgetItemId)
                .orderByAsc(PmProjectBudgetAllocation::getPhaseId)
                .orderByAsc(PmProjectBudgetAllocation::getPeriodMonth);
        vo.setAllocations(allocationMapper.selectList(wrapper));
        return vo;
    }

    @Override
    public List<PmProjectBudgetItem> listItems(Long budgetId)
    {
        LambdaQueryWrapper<PmProjectBudgetItem> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(PmProjectBudgetItem::getBudgetId, budgetId)
                .orderByAsc(PmProjectBudgetItem::getItemNo);
        return budgetItemMapper.selectList(wrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createBudget(PmBudgetSaveDTO dto)
    {
        if (dto == null || dto.getProjectId() == null)
        {
            throw new ServiceException("项目ID不能为空");
        }
        PmProject project = projectService.requireEditableProject(dto.getProjectId());
        LambdaQueryWrapper<PmProjectBudget> dupWrapper = Wrappers.lambdaQuery();
        dupWrapper.eq(PmProjectBudget::getProjectId, dto.getProjectId());
        if (budgetMapper.selectCount(dupWrapper) > 0)
        {
            throw new ServiceException("项目已存在预算，请走预算变更");
        }
        PmProjectBudget budget = new PmProjectBudget();
        budget.setProjectId(project.getId());
        budget.setBudgetNo(businessNumberService.generate(PmConstants.NUMBER_BUDGET, Map.of()));
        budget.setBudgetVersion(1);
        budget.setCurrency(StringUtils.hasText(dto.getCurrency())
                ? dto.getCurrency() : baseCurrencyOf(project));
        budget.setTotalBudgetAmount(BigDecimal.ZERO);
        budget.setApprovedAmount(BigDecimal.ZERO);
        budget.setStatus(PmConstants.BUDGET_DRAFT);
        budget.setRemark(dto.getRemark());
        budgetMapper.insert(budget);

        List<PmProjectBudgetItem> items = buildItems(budget.getId(), project.getId(), dto.getItems());
        for (PmProjectBudgetItem item : items)
        {
            budgetItemMapper.insert(item);
        }
        LambdaUpdateWrapper<PmProjectBudget> update = Wrappers.lambdaUpdate();
        update.set(PmProjectBudget::getTotalBudgetAmount, sumAmount(items))
                .eq(PmProjectBudget::getId, budget.getId());
        budgetMapper.update(null, update);
        return budget.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateBudget(PmBudgetSaveDTO dto)
    {
        if (dto == null || dto.getId() == null)
        {
            throw new ServiceException("预算ID不能为空");
        }
        OptimisticLockUtils.requireVersion(dto.getVersion(), "预算");
        PmProjectBudget existing = requireBudget(dto.getId());
        projectService.requireEditableProject(existing.getProjectId());
        if (!PmConstants.BUDGET_DRAFT.equals(existing.getStatus()))
        {
            throw new ServiceException("仅草稿状态的预算可以修改");
        }
        if (dto.getProjectId() != null && !Objects.equals(dto.getProjectId(), existing.getProjectId()))
        {
            throw new ServiceException("预算不允许跨项目移动");
        }
        // 先校验新明细，避免删旧数据后才发现校验不通过
        List<PmProjectBudgetItem> items = buildItems(existing.getId(), existing.getProjectId(), dto.getItems());
        deleteAllocations(existing.getId(), null);
        deleteItems(existing.getId());
        for (PmProjectBudgetItem item : items)
        {
            budgetItemMapper.insert(item);
        }
        if (StringUtils.hasText(dto.getCurrency()))
        {
            existing.setCurrency(dto.getCurrency());
        }
        if (dto.getRemark() != null)
        {
            existing.setRemark(dto.getRemark());
        }
        existing.setTotalBudgetAmount(sumAmount(items));
        existing.setVersion(dto.getVersion());
        int rows = budgetMapper.updateById(existing);
        OptimisticLockUtils.checkUpdated(rows, "预算");
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteBudget(Long id)
    {
        PmProjectBudget existing = requireBudget(id);
        projectService.requireEditableProject(existing.getProjectId());
        if (!PmConstants.BUDGET_DRAFT.equals(existing.getStatus()))
        {
            throw new ServiceException("仅草稿状态的预算可以删除");
        }
        deleteAllocations(id, null);
        deleteItems(id);
        budgetMapper.deleteById(id);
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean activate(Long id)
    {
        PmProjectBudget existing = requireBudget(id);
        projectService.requireEditableProject(existing.getProjectId());
        if (!PmConstants.BUDGET_DRAFT.equals(existing.getStatus()))
        {
            throw new ServiceException("仅草稿状态的预算可以生效");
        }
        Long operator = SecurityUtils.getUserId();
        LocalDateTime now = LocalDateTime.now();
        BigDecimal total = existing.getTotalBudgetAmount() == null
                ? BigDecimal.ZERO : existing.getTotalBudgetAmount();
        LambdaUpdateWrapper<PmProjectBudget> update = Wrappers.lambdaUpdate();
        update.set(PmProjectBudget::getStatus, PmConstants.BUDGET_ACTIVE)
                .set(PmProjectBudget::getSubmittedBy, operator)
                .set(PmProjectBudget::getSubmittedAt, now)
                .set(PmProjectBudget::getApprovedBy, operator)
                .set(PmProjectBudget::getApprovedAt, now)
                .set(PmProjectBudget::getApprovedAmount, total)
                .eq(PmProjectBudget::getId, id)
                .eq(PmProjectBudget::getStatus, PmConstants.BUDGET_DRAFT);
        int rows = budgetMapper.update(null, update);
        if (rows <= 0)
        {
            throw new ServiceException("预算状态已被他人变更，请刷新后重试");
        }
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean freeze(Long id, String reason)
    {
        if (!StringUtils.hasText(reason))
        {
            throw new ServiceException("冻结原因不能为空");
        }
        PmProjectBudget existing = requireBudget(id);
        projectService.requireEditableProject(existing.getProjectId());
        if (!PmConstants.BUDGET_ACTIVE.equals(existing.getStatus()))
        {
            throw new ServiceException("仅生效状态的预算可以冻结");
        }
        LambdaUpdateWrapper<PmProjectBudget> update = Wrappers.lambdaUpdate();
        update.set(PmProjectBudget::getStatus, PmConstants.BUDGET_FROZEN)
                .set(PmProjectBudget::getRemark, reason)
                .eq(PmProjectBudget::getId, id)
                .eq(PmProjectBudget::getStatus, PmConstants.BUDGET_ACTIVE);
        int rows = budgetMapper.update(null, update);
        if (rows <= 0)
        {
            throw new ServiceException("预算状态已被他人变更，请刷新后重试");
        }
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean saveAllocations(PmBudgetAllocationSaveDTO dto)
    {
        if (dto == null || dto.getBudgetItemId() == null)
        {
            throw new ServiceException("预算明细ID不能为空");
        }
        PmProjectBudgetItem item = budgetItemMapper.selectById(dto.getBudgetItemId());
        if (item == null)
        {
            throw new ServiceException("预算明细不存在或已删除");
        }
        PmProjectBudget budget = requireBudget(item.getBudgetId());
        if (dto.getBudgetId() != null && !Objects.equals(dto.getBudgetId(), budget.getId()))
        {
            throw new ServiceException("预算ID与预算明细不一致");
        }
        if (!PmConstants.BUDGET_DRAFT.equals(budget.getStatus())
                && !PmConstants.BUDGET_ACTIVE.equals(budget.getStatus()))
        {
            throw new ServiceException("仅草稿或生效状态的预算可以维护分配");
        }
        projectService.requireEditableProject(budget.getProjectId());
        List<PmProjectBudgetAllocation> allocations = buildAllocations(budget, item, dto.getLines());
        deleteAllocations(budget.getId(), item.getId());
        for (PmProjectBudgetAllocation allocation : allocations)
        {
            allocationMapper.insert(allocation);
        }
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long changeBudget(Long id, PmBudgetChangeDTO dto)
    {
        if (dto == null || !StringUtils.hasText(dto.getChangeReason()))
        {
            throw new ServiceException("预算调整原因不能为空");
        }
        OptimisticLockUtils.requireVersion(dto.getVersion(), "预算");
        PmProjectBudget budget = requireBudget(id);
        projectService.requireEditableProject(budget.getProjectId());
        if (!PmConstants.BUDGET_ACTIVE.equals(budget.getStatus()))
        {
            throw new ServiceException("仅生效状态的预算可以调整");
        }
        List<PmProjectBudgetItem> oldItems = listItems(budget.getId());
        List<PmProjectBudgetItem> newItems = buildItems(budget.getId(), budget.getProjectId(), dto.getItems());
        BigDecimal beforeAmount = budget.getTotalBudgetAmount() == null
                ? BigDecimal.ZERO : budget.getTotalBudgetAmount();
        BigDecimal afterAmount = sumAmount(newItems);
        int fromVersion = budget.getBudgetVersion() == null ? 0 : budget.getBudgetVersion();

        deleteAllocations(budget.getId(), null);
        deleteItems(budget.getId());
        for (PmProjectBudgetItem item : newItems)
        {
            budgetItemMapper.insert(item);
        }
        budget.setTotalBudgetAmount(afterAmount);
        budget.setBudgetVersion(fromVersion + 1);
        budget.setVersion(dto.getVersion());
        int rows = budgetMapper.updateById(budget);
        OptimisticLockUtils.checkUpdated(rows, "预算");

        PmProjectBudgetChange change = new PmProjectBudgetChange();
        change.setProjectId(budget.getProjectId());
        change.setBudgetId(budget.getId());
        change.setChangeNo(businessNumberService.generate(PmConstants.NUMBER_BUDGET_CHANGE, Map.of()));
        change.setFromVersion(fromVersion);
        change.setToVersion(fromVersion + 1);
        change.setBeforeAmount(beforeAmount);
        change.setAfterAmount(afterAmount);
        change.setChangeReason(dto.getChangeReason());
        change.setApprovalStatus(BUDGET_CHANGE_STATUS_APPLIED);
        change.setApprovedBy(SecurityUtils.getUserId());
        change.setApprovedAt(LocalDateTime.now());
        change.setRemark(snapshotRemark(oldItems, newItems, beforeAmount, afterAmount));
        budgetChangeMapper.insert(change);
        return change.getId();
    }

    @Override
    public IPage<PmProjectBudgetChange> pageChanges(Page<PmProjectBudgetChange> page,
                                                     PmProjectBudgetChange query)
    {
        LambdaQueryWrapper<PmProjectBudgetChange> wrapper = Wrappers.lambdaQuery();
        if (query != null)
        {
            wrapper.eq(query.getProjectId() != null, PmProjectBudgetChange::getProjectId, query.getProjectId())
                    .eq(query.getBudgetId() != null, PmProjectBudgetChange::getBudgetId, query.getBudgetId())
                    .like(StringUtils.hasText(query.getChangeNo()), PmProjectBudgetChange::getChangeNo, query.getChangeNo())
                    .eq(StringUtils.hasText(query.getApprovalStatus()),
                            PmProjectBudgetChange::getApprovalStatus, query.getApprovalStatus());
        }
        if (query != null && query.getProjectId() != null)
        {
            projectService.requireProjectReadAccess(query.getProjectId());
        }
        else
        {
            List<Long> readableProjectIds = projectService.listReadableProjectIds();
            if (readableProjectIds != null)
            {
                if (readableProjectIds.isEmpty())
                {
                    wrapper.eq(PmProjectBudgetChange::getProjectId, -1L);
                }
                else
                {
                    wrapper.in(PmProjectBudgetChange::getProjectId, readableProjectIds);
                }
            }
        }
        wrapper.orderByDesc(PmProjectBudgetChange::getGmtCreate);
        return budgetChangeMapper.selectPage(page, wrapper);
    }

    /* ================= 内部方法 ================= */

    private PmProjectBudget requireBudget(Long id)
    {
        if (id == null)
        {
            throw new ServiceException("预算ID不能为空");
        }
        PmProjectBudget budget = budgetMapper.selectById(id);
        if (budget == null)
        {
            throw new ServiceException("预算不存在或已删除");
        }
        return budget;
    }

    /**
     * 明细全量重建：行号按提交顺序重排 1..n，金额与类别必填，阶段必须属于本项目。
     */
    private List<PmProjectBudgetItem> buildItems(Long budgetId, Long projectId,
                                                 List<PmBudgetItemSaveDTO> itemDtos)
    {
        if (itemDtos == null || itemDtos.isEmpty())
        {
            throw new ServiceException("预算明细不能为空");
        }
        List<PmProjectBudgetItem> items = new ArrayList<>();
        int itemNo = 0;
        for (PmBudgetItemSaveDTO dto : itemDtos)
        {
            if (dto == null)
            {
                throw new ServiceException("预算明细存在空行");
            }
            itemNo++;
            if (!StringUtils.hasText(dto.getCostCategory()))
            {
                throw new ServiceException("第 " + itemNo + " 行成本类别不能为空");
            }
            if (!StringUtils.hasText(dto.getItemName()))
            {
                throw new ServiceException("第 " + itemNo + " 行预算项目名称不能为空");
            }
            if (dto.getBudgetAmount() == null || dto.getBudgetAmount().signum() < 0)
            {
                throw new ServiceException("第 " + itemNo + " 行预算金额不能为空且不能为负数");
            }
            if (dto.getPeriodStart() != null && dto.getPeriodEnd() != null
                    && dto.getPeriodEnd().isBefore(dto.getPeriodStart()))
            {
                throw new ServiceException("第 " + itemNo + " 行预算期间结束不能早于开始");
            }
            if (dto.getPhaseId() != null)
            {
                requirePhaseInProject(projectId, dto.getPhaseId());
            }
            PmProjectBudgetItem item = new PmProjectBudgetItem();
            item.setBudgetId(budgetId);
            item.setProjectId(projectId);
            item.setPhaseId(dto.getPhaseId());
            item.setItemNo(itemNo);
            item.setCostCategory(dto.getCostCategory());
            item.setItemName(dto.getItemName());
            item.setPeriodStart(dto.getPeriodStart());
            item.setPeriodEnd(dto.getPeriodEnd());
            item.setBudgetQty(dto.getBudgetQty());
            item.setUnitPrice(dto.getUnitPrice());
            item.setBudgetAmount(dto.getBudgetAmount());
            item.setAllocationRequired(dto.getAllocationRequired() == null ? 0 : dto.getAllocationRequired());
            item.setRemark(dto.getRemark());
            items.add(item);
        }
        return items;
    }

    /**
     * 分配切片校验：阶段/月份二选一、金额非负、同维度不重复、单项合计不超明细金额。
     */
    private List<PmProjectBudgetAllocation> buildAllocations(PmProjectBudget budget, PmProjectBudgetItem item,
                                                            List<PmBudgetAllocationLineDTO> lines)
    {
        List<PmProjectBudgetAllocation> allocations = new ArrayList<>();
        if (lines == null || lines.isEmpty())
        {
            return allocations;
        }
        BigDecimal itemAmount = item.getBudgetAmount() == null ? BigDecimal.ZERO : item.getBudgetAmount();
        BigDecimal allocated = BigDecimal.ZERO;
        Set<String> sliceKeys = new HashSet<>();
        for (PmBudgetAllocationLineDTO line : lines)
        {
            if (line == null)
            {
                throw new ServiceException("分配明细存在空行");
            }
            boolean hasPhase = line.getPhaseId() != null;
            boolean hasMonth = StringUtils.hasText(line.getPeriodMonth());
            if (hasPhase == hasMonth)
            {
                throw new ServiceException("分配维度必须且只能指定阶段或月份其中之一");
            }
            String periodMonth = hasMonth ? normalizePeriodMonth(line.getPeriodMonth()) : null;
            if (hasPhase)
            {
                requirePhaseInProject(budget.getProjectId(), line.getPhaseId());
            }
            if (line.getAllocationAmount() == null || line.getAllocationAmount().signum() < 0)
            {
                throw new ServiceException("分配金额不能为空且不能为负数");
            }
            String sliceKey = (hasPhase ? String.valueOf(line.getPhaseId()) : "0")
                    + "|" + (periodMonth == null ? "0000-00" : periodMonth);
            if (!sliceKeys.add(sliceKey))
            {
                throw new ServiceException("分配维度重复：阶段 " + (hasPhase ? line.getPhaseId() : "无")
                        + " / 月份 " + (periodMonth == null ? "无" : periodMonth));
            }
            allocated = allocated.add(line.getAllocationAmount());
            PmProjectBudgetAllocation allocation = new PmProjectBudgetAllocation();
            allocation.setProjectId(budget.getProjectId());
            allocation.setBudgetId(budget.getId());
            allocation.setBudgetItemId(item.getId());
            allocation.setPhaseId(line.getPhaseId());
            allocation.setPeriodMonth(periodMonth);
            allocation.setAllocationAmount(line.getAllocationAmount());
            allocation.setAllocationNote(line.getAllocationNote());
            allocations.add(allocation);
        }
        if (allocated.compareTo(itemAmount) > 0)
        {
            throw new ServiceException("分配金额合计 " + allocated.toPlainString()
                    + " 超出预算明细金额 " + itemAmount.toPlainString());
        }
        return allocations;
    }

    private void requirePhaseInProject(Long projectId, Long phaseId)
    {
        PmProjectPhase phase = phaseMapper.selectById(phaseId);
        if (phase == null || !Objects.equals(phase.getProjectId(), projectId))
        {
            throw new ServiceException("阶段不存在或不属于该项目");
        }
    }

    private String normalizePeriodMonth(String periodMonth)
    {
        try
        {
            return YearMonth.parse(periodMonth.trim(), PERIOD_MONTH_FORMATTER)
                    .format(PERIOD_MONTH_FORMATTER);
        }
        catch (DateTimeParseException e)
        {
            throw new ServiceException("月份格式必须为 yyyy-MM：" + periodMonth);
        }
    }

    private BigDecimal sumAmount(List<PmProjectBudgetItem> items)
    {
        BigDecimal total = BigDecimal.ZERO;
        for (PmProjectBudgetItem item : items)
        {
            if (item.getBudgetAmount() != null)
            {
                total = total.add(item.getBudgetAmount());
            }
        }
        return total;
    }

    private String baseCurrencyOf(PmProject project)
    {
        return StringUtils.hasText(project.getBaseCurrency())
                ? project.getBaseCurrency() : DEFAULT_CURRENCY;
    }

    private void deleteItems(Long budgetId)
    {
        LambdaQueryWrapper<PmProjectBudgetItem> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(PmProjectBudgetItem::getBudgetId, budgetId);
        budgetItemMapper.delete(wrapper);
    }

    /**
     * 软删分配：budgetItemId 为空表示整个预算的分配。
     */
    private void deleteAllocations(Long budgetId, Long budgetItemId)
    {
        LambdaQueryWrapper<PmProjectBudgetAllocation> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(PmProjectBudgetAllocation::getBudgetId, budgetId)
                .eq(budgetItemId != null, PmProjectBudgetAllocation::getBudgetItemId, budgetItemId);
        allocationMapper.delete(wrapper);
    }

    /**
     * 调整前后快照：pm_project_budget_change 无 JSON 列，快照以 JSON 文本形式存入 remark。
     * 整份明细快照超过 remark 长度上限时退化为汇总快照，避免超长写入失败。
     */
    private String snapshotRemark(List<PmProjectBudgetItem> before, List<PmProjectBudgetItem> after,
                                  BigDecimal beforeAmount, BigDecimal afterAmount)
    {
        String full = "before=" + toSnapshotJson(before) + ";after=" + toSnapshotJson(after);
        if (full.length() <= SNAPSHOT_REMARK_MAX_LENGTH)
        {
            return full;
        }
        Map<String, Object> compact = new LinkedHashMap<>();
        compact.put("beforeAmount", beforeAmount.toPlainString());
        compact.put("afterAmount", afterAmount.toPlainString());
        compact.put("beforeItemCount", before.size());
        compact.put("afterItemCount", after.size());
        compact.put("note", "明细快照超出备注长度上限，仅保留汇总");
        return writeJson(compact);
    }

    private String toSnapshotJson(List<PmProjectBudgetItem> items)
    {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (PmProjectBudgetItem item : items)
        {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("itemNo", item.getItemNo());
            row.put("costCategory", item.getCostCategory());
            row.put("itemName", item.getItemName());
            row.put("budgetAmount", item.getBudgetAmount() == null
                    ? null : item.getBudgetAmount().toPlainString());
            rows.add(row);
        }
        return writeJson(rows);
    }

    private String writeJson(Object value)
    {
        try
        {
            return objectMapper.writeValueAsString(value);
        }
        catch (JacksonException e)
        {
            throw new ServiceException("预算调整快照序列化失败：" + e.getMessage());
        }
    }
}
