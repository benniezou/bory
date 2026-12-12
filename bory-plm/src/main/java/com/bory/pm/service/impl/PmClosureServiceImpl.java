package com.bory.pm.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.pm.constant.PmConstants;
import com.bory.pm.domain.PmProject;
import com.bory.pm.domain.PmProjectBomLink;
import com.bory.pm.domain.PmProjectBudget;
import com.bory.pm.domain.PmProjectBudgetItem;
import com.bory.pm.domain.PmProjectClosure;
import com.bory.pm.domain.PmProjectCostRecord;
import com.bory.pm.domain.PmProjectDeliverable;
import com.bory.pm.domain.PmProjectIssue;
import com.bory.pm.domain.PmProjectPhase;
import com.bory.pm.domain.PmProjectStatusLog;
import com.bory.pm.domain.PmProjectTask;
import com.bory.pm.domain.dto.PmClosureSaveDTO;
import com.bory.pm.domain.vo.PmBudgetUsageVO;
import com.bory.pm.domain.vo.PmClosureCheckVO;
import com.bory.pm.mapper.PmProjectBomLinkMapper;
import com.bory.pm.mapper.PmProjectBudgetItemMapper;
import com.bory.pm.mapper.PmProjectClosureMapper;
import com.bory.pm.mapper.PmProjectCostRecordMapper;
import com.bory.pm.mapper.PmProjectDeliverableMapper;
import com.bory.pm.mapper.PmProjectIssueMapper;
import com.bory.pm.mapper.PmProjectMapper;
import com.bory.pm.mapper.PmProjectPhaseMapper;
import com.bory.pm.mapper.PmProjectStatusLogMapper;
import com.bory.pm.mapper.PmProjectTaskMapper;
import com.bory.pm.service.IPmClosureService;
import com.bory.pm.service.IPmProjectService;
import com.bory.system.number.service.BusinessNumberService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 项目严格结项服务实现
 *
 * @author bory
 * @date 2026-12-08
 */
@Service
public class PmClosureServiceImpl implements IPmClosureService
{
    private final PmProjectMapper projectMapper;
    private final PmProjectClosureMapper closureMapper;
    private final PmProjectStatusLogMapper statusLogMapper;
    private final PmProjectDeliverableMapper deliverableMapper;
    private final PmProjectIssueMapper issueMapper;
    private final PmProjectCostRecordMapper costRecordMapper;
    private final PmProjectBudgetItemMapper budgetItemMapper;
    private final PmProjectBomLinkMapper bomLinkMapper;
    private final PmProjectPhaseMapper phaseMapper;
    private final PmProjectTaskMapper taskMapper;
    private final PmBudgetUsageSupport budgetUsageSupport;
    private final IPmProjectService projectService;
    private final BusinessNumberService businessNumberService;
    private final ObjectMapper objectMapper;

    public PmClosureServiceImpl(PmProjectMapper projectMapper,
                                PmProjectClosureMapper closureMapper,
                                PmProjectStatusLogMapper statusLogMapper,
                                PmProjectDeliverableMapper deliverableMapper,
                                PmProjectIssueMapper issueMapper,
                                PmProjectCostRecordMapper costRecordMapper,
                                PmProjectBudgetItemMapper budgetItemMapper,
                                PmProjectBomLinkMapper bomLinkMapper,
                                PmProjectPhaseMapper phaseMapper,
                                PmProjectTaskMapper taskMapper,
                                PmBudgetUsageSupport budgetUsageSupport,
                                IPmProjectService projectService,
                                BusinessNumberService businessNumberService,
                                ObjectMapper objectMapper)
    {
        this.projectMapper = projectMapper;
        this.closureMapper = closureMapper;
        this.statusLogMapper = statusLogMapper;
        this.deliverableMapper = deliverableMapper;
        this.issueMapper = issueMapper;
        this.costRecordMapper = costRecordMapper;
        this.budgetItemMapper = budgetItemMapper;
        this.bomLinkMapper = bomLinkMapper;
        this.phaseMapper = phaseMapper;
        this.taskMapper = taskMapper;
        this.budgetUsageSupport = budgetUsageSupport;
        this.projectService = projectService;
        this.businessNumberService = businessNumberService;
        this.objectMapper = objectMapper;
    }

    @Override
    public PmClosureCheckVO check(Long projectId)
    {
        projectService.requireProjectReadAccess(projectId);
        PmProject project = requireProject(projectId);
        return buildCheck(project);
    }

    @Override
    @Transactional(rollbackFor = Exception.class, noRollbackFor = ServiceException.class)
    public PmProjectClosure close(Long projectId, PmClosureSaveDTO dto)
    {
        PmProject project = requireProject(projectId);
        projectService.requireProjectWriteAccess(project.getId());
        if (!PmConstants.PROJECT_ACTIVE.equals(project.getStatus())
                && !PmConstants.PROJECT_ON_HOLD.equals(project.getStatus()))
        {
            throw new ServiceException("仅进行中或暂停中的项目可以结项");
        }
        // 结项事务内重新检查，避免检查页与提交之间的数据漂移
        PmClosureCheckVO check = buildCheck(project);
        Long operator = SecurityUtils.getUserId();
        if (!Boolean.TRUE.equals(check.getPassed()))
        {
            String failed = check.getItems().stream()
                    .filter(item -> !("PASS".equals(item.getResult())))
                    .map(PmClosureCheckVO.Item::getLabel)
                    .collect(Collectors.joining("、"));
            PmProjectClosure rejected = newClosureRecord(project, check, dto, operator);
            rejected.setClosureStatus(PmConstants.CLOSURE_REJECTED);
            closureMapper.insert(rejected);
            LambdaUpdateWrapper<PmProject> update = Wrappers.lambdaUpdate();
            update.set(PmProject::getClosureStatus, PmConstants.CLOSURE_REJECTED)
                    .eq(PmProject::getId, projectId);
            projectMapper.update(null, update);
            throw new ServiceException("结项检查未通过：" + failed);
        }
        PmProjectClosure record = newClosureRecord(project, check, dto, operator);
        record.setClosureStatus(PmConstants.CLOSURE_CLOSED);
        record.setClosedBy(operator);
        record.setClosedAt(LocalDateTime.now());
        closureMapper.insert(record);

        LambdaUpdateWrapper<PmProject> update = Wrappers.lambdaUpdate();
        update.set(PmProject::getStatus, PmConstants.PROJECT_CLOSED)
                .set(PmProject::getClosureStatus, PmConstants.CLOSURE_CLOSED)
                .set(PmProject::getClosedAt, record.getClosedAt())
                .set(PmProject::getClosedBy, operator)
                .set(PmProject::getClosureRecordId, record.getId())
                .set(PmProject::getActualEndDate, LocalDate.now())
                .eq(PmProject::getId, projectId);
        projectMapper.update(null, update);
        writeStatusLog(projectId, project.getStatus(), PmConstants.PROJECT_CLOSED,
                PmConstants.ACTION_CLOSE, "严格结项通过，结项单号 " + record.getClosureNo());
        return record;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean reopen(Long projectId, String reason)
    {
        if (!StringUtils.hasText(reason))
        {
            throw new ServiceException("重开原因不能为空");
        }
        PmProject project = requireProject(projectId);
        projectService.requireProjectWriteAccess(project.getId());
        if (!PmConstants.PROJECT_CLOSED.equals(project.getStatus()))
        {
            throw new ServiceException("仅已结项的项目可以重开");
        }
        LambdaUpdateWrapper<PmProject> update = Wrappers.lambdaUpdate();
        update.set(PmProject::getStatus, PmConstants.PROJECT_ACTIVE)
                .set(PmProject::getClosureStatus, PmConstants.CLOSURE_NOT_STARTED)
                .set(PmProject::getClosedAt, null)
                .set(PmProject::getClosedBy, null)
                .set(PmProject::getClosureRecordId, null)
                .set(PmProject::getActualEndDate, null)
                .eq(PmProject::getId, projectId);
        projectMapper.update(null, update);
        writeStatusLog(projectId, PmConstants.PROJECT_CLOSED, PmConstants.PROJECT_ACTIVE,
                PmConstants.ACTION_REOPEN, reason);
        return true;
    }

    @Override
    public PmProjectClosure getLatestClosure(Long projectId)
    {
        projectService.requireProjectReadAccess(projectId);
        LambdaQueryWrapper<PmProjectClosure> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(PmProjectClosure::getProjectId, projectId)
                .orderByDesc(PmProjectClosure::getGmtCreate)
                .last("LIMIT 1");
        List<PmProjectClosure> records = closureMapper.selectList(wrapper);
        return records.isEmpty() ? null : records.get(0);
    }

    @Override
    public IPage<PmProjectClosure> pageClosures(Page<PmProjectClosure> page, PmProjectClosure query)
    {
        LambdaQueryWrapper<PmProjectClosure> wrapper = Wrappers.lambdaQuery();
        if (query != null)
        {
            wrapper.eq(query.getProjectId() != null, PmProjectClosure::getProjectId, query.getProjectId())
                    .eq(StringUtils.hasText(query.getClosureStatus()),
                            PmProjectClosure::getClosureStatus, query.getClosureStatus());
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
                    wrapper.eq(PmProjectClosure::getProjectId, -1L);
                }
                else
                {
                    wrapper.in(PmProjectClosure::getProjectId, readableProjectIds);
                }
            }
        }
        wrapper.orderByDesc(PmProjectClosure::getGmtCreate);
        return closureMapper.selectPage(page, wrapper);
    }

    /* ================= 内部方法 ================= */

    private PmProject requireProject(Long projectId)
    {
        PmProject project = projectMapper.selectById(projectId);
        if (project == null)
        {
            throw new ServiceException("项目不存在或已删除");
        }
        return project;
    }

    private PmClosureCheckVO buildCheck(PmProject project)
    {
        Long projectId = project.getId();
        PmClosureCheckVO vo = new PmClosureCheckVO();
        vo.setProjectId(projectId);
        List<PmClosureCheckVO.Item> items = new ArrayList<>();

        // 1. 交付物齐套：至少一条交付物，且全部为 DELIVERED/ACCEPTED
        LambdaQueryWrapper<PmProjectDeliverable> deliverableWrapper = Wrappers.lambdaQuery();
        deliverableWrapper.eq(PmProjectDeliverable::getProjectId, projectId);
        List<PmProjectDeliverable> deliverables = deliverableMapper.selectList(deliverableWrapper);
        long invalidDeliverables = deliverables.stream()
                .filter(d -> !PmConstants.DELIVERY_VALID.contains(d.getDeliveryStatus()))
                .count();
        boolean deliverableComplete = !deliverables.isEmpty() && invalidDeliverables == 0;
        items.add(new PmClosureCheckVO.Item("DELIVERABLE_COMPLETE", "交付物全部交付/验收",
                deliverableComplete ? "PASS" : "FAIL",
                deliverables.isEmpty() ? "项目没有交付物记录"
                        : "共 " + deliverables.size() + " 项，未交付/未验收 " + invalidDeliverables + " 项"));

        // 2. 无未关闭的高/严重问题
        LambdaQueryWrapper<PmProjectIssue> issueWrapper = Wrappers.lambdaQuery();
        issueWrapper.eq(PmProjectIssue::getProjectId, projectId)
                .in(PmProjectIssue::getSeverity, PmConstants.ISSUE_SEVERE)
                .notIn(PmProjectIssue::getStatus, PmConstants.ISSUE_RESOLVED,
                        PmConstants.ISSUE_CLOSED, PmConstants.ISSUE_CANCELLED);
        int unresolvedIssues = Math.toIntExact(issueMapper.selectCount(issueWrapper));
        vo.setUnresolvedIssueCount(unresolvedIssues);
        items.add(new PmClosureCheckVO.Item("NO_OPEN_SEVERE_ISSUE", "无未关闭的高/严重问题",
                unresolvedIssues == 0 ? "PASS" : "FAIL",
                unresolvedIssues == 0 ? "高/严重问题均已关闭或解决"
                        : "仍有 " + unresolvedIssues + " 个未关闭的高/严重问题"));

        // 3. 无未确认成本
        LambdaQueryWrapper<PmProjectCostRecord> costWrapper = Wrappers.lambdaQuery();
        costWrapper.eq(PmProjectCostRecord::getProjectId, projectId)
                .notIn(PmProjectCostRecord::getApprovalStatus,
                        PmConstants.COST_CONFIRMED, PmConstants.COST_VOID);
        int unconfirmedCosts = Math.toIntExact(costRecordMapper.selectCount(costWrapper));
        vo.setUnconfirmedCostCount(unconfirmedCosts);
        items.add(new PmClosureCheckVO.Item("NO_UNCONFIRMED_COST", "成本全部确认",
                unconfirmedCosts == 0 ? "PASS" : "FAIL",
                unconfirmedCosts == 0 ? "所有成本记录均已确认或作废"
                        : "仍有 " + unconfirmedCosts + " 条草稿成本未确认"));

        // 4. 预算平衡：存在生效预算且明细金额之和等于预算总额
        PmProjectBudget budget = budgetUsageSupport.latestEffectiveBudget(projectId);
        boolean budgetReconciled = false;
        String budgetDetail;
        if (budget == null)
        {
            budgetDetail = "项目没有生效预算";
        }
        else
        {
            QueryWrapper<PmProjectBudgetItem> itemQuery = new QueryWrapper<>();
            itemQuery.select("COALESCE(SUM(budget_amount), 0) AS total")
                    .eq("budget_id", budget.getId())
                    .eq("is_deleted", 0);
            List<Map<String, Object>> rows = budgetItemMapper.selectMaps(itemQuery);
            BigDecimal itemTotal = BigDecimal.ZERO;
            if (!rows.isEmpty() && rows.get(0).get("total") != null)
            {
                itemTotal = new BigDecimal(rows.get(0).get("total").toString());
            }
            budgetReconciled = itemTotal.compareTo(budget.getTotalBudgetAmount()) == 0;
            budgetDetail = "预算总额 " + budget.getTotalBudgetAmount().toPlainString()
                    + "，明细合计 " + itemTotal.toPlainString();
        }
        items.add(new PmClosureCheckVO.Item("BUDGET_RECONCILED", "预算平衡",
                budgetReconciled ? "PASS" : "FAIL", budgetDetail));

        // 5. BOM 关联一致：存在且仅存在一条 ACTIVE 关联
        LambdaQueryWrapper<PmProjectBomLink> bomWrapper = Wrappers.lambdaQuery();
        bomWrapper.eq(PmProjectBomLink::getProjectId, projectId)
                .eq(PmProjectBomLink::getRelationStatus, PmConstants.BOM_RELATION_ACTIVE);
        long activeBomLinks = bomLinkMapper.selectCount(bomWrapper);
        boolean bomConsistent = activeBomLinks == 1;
        items.add(new PmClosureCheckVO.Item("BOM_CONSISTENT", "BOM 关联一致",
                bomConsistent ? "PASS" : "FAIL",
                activeBomLinks == 1 ? "已关联唯一有效 BOM" : "有效 BOM 关联数量为 " + activeBomLinks));

        // 6. Q117：阶段/任务全部完成（阶段完成判据复用 Q116 门禁评审：
        //    pm_project_phase.status=COMPLETED 只能经 completePhase 评审守卫写入）
        LambdaQueryWrapper<PmProjectPhase> phaseWrapper = Wrappers.lambdaQuery();
        phaseWrapper.eq(PmProjectPhase::getProjectId, projectId);
        List<PmProjectPhase> phases = phaseMapper.selectList(phaseWrapper);
        long openPhases = phases.stream()
                .filter(p -> !PmConstants.PHASE_COMPLETED.equals(p.getStatus())
                        && !PmConstants.PHASE_CANCELLED.equals(p.getStatus()))
                .count();
        LambdaQueryWrapper<PmProjectTask> taskWrapper = Wrappers.lambdaQuery();
        taskWrapper.eq(PmProjectTask::getProjectId, projectId)
                .notIn(PmProjectTask::getStatus, PmConstants.TASK_COMPLETED, PmConstants.TASK_CANCELLED);
        long openTasks = taskMapper.selectCount(taskWrapper);
        boolean executionComplete = !phases.isEmpty() && openPhases == 0 && openTasks == 0;
        String executionDetail;
        if (phases.isEmpty())
        {
            executionDetail = "项目没有阶段记录";
        }
        else if (openPhases > 0 || openTasks > 0)
        {
            executionDetail = "共 " + phases.size() + " 个阶段，未完成 " + openPhases + " 个"
                    + (openTasks > 0 ? "；未完成任务 " + openTasks + " 项" : "");
        }
        else
        {
            executionDetail = "全部 " + phases.size() + " 个阶段已完成/取消，无未完成任务";
        }
        items.add(new PmClosureCheckVO.Item("PHASES_TASKS_COMPLETE", "阶段与任务全部完成",
                executionComplete ? "PASS" : "FAIL", executionDetail));

        // 7. Q117：累计确认成本 ≤ 生效预算（超支硬拦截；达预警阈值输出软提示，
        //    阈值走 sys_config 参数 erp.pm.cost.budgetWarnRatio，缺省 90%）
        PmBudgetUsageVO usage = budgetUsageSupport.evaluate(project, budget,
                budgetUsageSupport.sumConfirmedBaseAmount(projectId));
        boolean costWithinBudget = PmConstants.BUDGET_USAGE_NORMAL.equals(usage.getLevel())
                || PmConstants.BUDGET_USAGE_WARN.equals(usage.getLevel());
        items.add(new PmClosureCheckVO.Item("COST_WITHIN_BUDGET", "累计确认成本不超预算",
                costWithinBudget ? "PASS" : "FAIL", usage.getMessage()));

        vo.setItems(items);
        vo.setPassed(items.stream().allMatch(item -> "PASS".equals(item.getResult())));
        return vo;
    }

    private PmProjectClosure newClosureRecord(PmProject project, PmClosureCheckVO check,
                                               PmClosureSaveDTO dto, Long operator)
    {
        PmProjectClosure record = new PmProjectClosure();
        record.setProjectId(project.getId());
        record.setClosureNo(businessNumberService.generate(PmConstants.NUMBER_CLOSURE, Map.of()));
        record.setChecklistSnapshot(toSnapshot(check));
        record.setDeliverableComplete(
                "PASS".equals(itemResult(check, "DELIVERABLE_COMPLETE")) ? 1 : 0);
        record.setUnresolvedIssueCount(check.getUnresolvedIssueCount());
        record.setUnconfirmedCostCount(check.getUnconfirmedCostCount());
        record.setBudgetReconciled(
                "PASS".equals(itemResult(check, "BUDGET_RECONCILED")) ? 1 : 0);
        record.setBomConsistent(
                "PASS".equals(itemResult(check, "BOM_CONSISTENT")) ? 1 : 0);
        if (dto != null)
        {
            record.setSummary(dto.getSummary());
            record.setLessonsLearned(dto.getLessonsLearned());
            record.setResidualRisk(dto.getResidualRisk());
        }
        record.setRequestedBy(operator);
        record.setRequestedAt(LocalDateTime.now());
        return record;
    }

    private String itemResult(PmClosureCheckVO check, String code)
    {
        return check.getItems().stream()
                .filter(item -> code.equals(item.getCode()))
                .map(PmClosureCheckVO.Item::getResult)
                .findFirst()
                .orElse("FAIL");
    }

    private String toSnapshot(PmClosureCheckVO check)
    {
        try
        {
            return objectMapper.writeValueAsString(check.getItems());
        }
        catch (JacksonException e)
        {
            throw new ServiceException("结项检查快照序列化失败：" + e.getMessage());
        }
    }

    private void writeStatusLog(Long projectId, String from, String to, String action, String reason)
    {
        PmProjectStatusLog statusLog = new PmProjectStatusLog();
        statusLog.setProjectId(projectId);
        statusLog.setFromStatus(from);
        statusLog.setToStatus(to);
        statusLog.setActionCode(action);
        statusLog.setReason(reason);
        statusLog.setOperatorUserId(SecurityUtils.getUserId());
        statusLog.setOperatedAt(LocalDateTime.now());
        statusLogMapper.insert(statusLog);
    }
}
