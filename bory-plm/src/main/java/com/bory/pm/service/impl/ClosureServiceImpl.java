package com.bory.pm.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.filter.TraceIdFilter;
import com.bory.common.utils.SecurityUtils;
import com.bory.pm.constant.ProjectConstants;
import com.bory.pm.domain.DeliverableVersion;
import com.bory.pm.domain.Project;
import com.bory.pm.domain.ProjectBomLink;
import com.bory.pm.domain.ProjectBudget;
import com.bory.pm.domain.ProjectBudgetItem;
import com.bory.pm.domain.ProjectClosure;
import com.bory.pm.domain.ProjectCostRecord;
import com.bory.pm.domain.ProjectDeliverable;
import com.bory.pm.domain.ProjectIssue;
import com.bory.pm.domain.ProjectPhase;
import com.bory.pm.domain.ProjectStatusLog;
import com.bory.pm.domain.event.ProjectLifecycleEvent;
import com.bory.pm.domain.ProjectTask;
import com.bory.pm.domain.dto.ClosureSaveDTO;
import com.bory.pm.domain.vo.BudgetUsageVO;
import com.bory.pm.domain.vo.ClosureCheckVO;
import com.bory.pm.mapper.DeliverableVersionMapper;
import com.bory.pm.mapper.ProjectBomLinkMapper;
import com.bory.pm.mapper.ProjectBudgetItemMapper;
import com.bory.pm.mapper.ProjectClosureMapper;
import com.bory.pm.mapper.ProjectCostRecordMapper;
import com.bory.pm.mapper.ProjectDeliverableMapper;
import com.bory.pm.mapper.ProjectIssueMapper;
import com.bory.pm.mapper.ProjectMapper;
import com.bory.pm.mapper.ProjectPhaseMapper;
import com.bory.pm.mapper.ProjectStatusLogMapper;
import com.bory.pm.mapper.ProjectTaskMapper;
import com.bory.pm.service.IClosureService;
import com.bory.pm.service.IProjectService;
import com.bory.system.number.service.BusinessNumberService;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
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
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 项目严格结项服务实现
 *
 * @author bory
 * @date 2026-12-08
 */
@Service
public class ClosureServiceImpl implements IClosureService
{
    private final ProjectMapper projectMapper;
    private final ProjectClosureMapper closureMapper;
    private final ProjectStatusLogMapper statusLogMapper;

    @Autowired(required = false)
    private com.bory.common.event.BoryDomainEventBus eventBus;
    private final ProjectDeliverableMapper deliverableMapper;
    private final ProjectIssueMapper issueMapper;
    private final ProjectCostRecordMapper costRecordMapper;
    private final ProjectBudgetItemMapper budgetItemMapper;
    private final ProjectBomLinkMapper bomLinkMapper;
    private final ProjectPhaseMapper phaseMapper;
    private final ProjectTaskMapper taskMapper;
    private final DeliverableVersionMapper deliverableVersionMapper;
    private final BudgetUsageSupport budgetUsageSupport;
    private final IProjectService projectService;
    private final BusinessNumberService businessNumberService;
    private final ObjectMapper objectMapper;

    public ClosureServiceImpl(ProjectMapper projectMapper,
                                ProjectClosureMapper closureMapper,
                                ProjectStatusLogMapper statusLogMapper,
                                ProjectDeliverableMapper deliverableMapper,
                                ProjectIssueMapper issueMapper,
                                ProjectCostRecordMapper costRecordMapper,
                                ProjectBudgetItemMapper budgetItemMapper,
                                ProjectBomLinkMapper bomLinkMapper,
                                ProjectPhaseMapper phaseMapper,
                                ProjectTaskMapper taskMapper,
                                DeliverableVersionMapper deliverableVersionMapper,
                                BudgetUsageSupport budgetUsageSupport,
                                IProjectService projectService,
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
        this.deliverableVersionMapper = deliverableVersionMapper;
        this.budgetUsageSupport = budgetUsageSupport;
        this.projectService = projectService;
        this.businessNumberService = businessNumberService;
        this.objectMapper = objectMapper;
    }

    @Override
    public ClosureCheckVO check(Long projectId)
    {
        projectService.requireProjectReadAccess(projectId);
        Project project = requireProject(projectId);
        return buildCheck(project);
    }

    @Override
    @Transactional(rollbackFor = Exception.class, noRollbackFor = ServiceException.class)
    public ProjectClosure close(Long projectId, ClosureSaveDTO dto)
    {
        Project project = requireProject(projectId);
        projectService.requireProjectWriteAccess(project.getId());
        if (!ProjectConstants.PROJECT_ACTIVE.equals(project.getStatus())
                && !ProjectConstants.PROJECT_ON_HOLD.equals(project.getStatus()))
        {
            throw new ServiceException("仅进行中或暂停中的项目可以结项");
        }
        // 结项事务内重新检查，避免检查页与提交之间的数据漂移
        ClosureCheckVO check = buildCheck(project);
        Long operator = SecurityUtils.getUserId();
        if (!Boolean.TRUE.equals(check.getPassed()))
        {
            String failed = check.getItems().stream()
                    .filter(item -> !("PASS".equals(item.getResult())))
                    .map(ClosureCheckVO.Item::getLabel)
                    .collect(Collectors.joining("、"));
            ProjectClosure rejected = newClosureRecord(project, check, dto, operator);
            rejected.setClosureStatus(ProjectConstants.CLOSURE_REJECTED);
            closureMapper.insert(rejected);
            LambdaUpdateWrapper<Project> update = Wrappers.lambdaUpdate();
            update.set(Project::getClosureStatus, ProjectConstants.CLOSURE_REJECTED)
                    .eq(Project::getId, projectId);
            projectMapper.update(null, update);
            throw new ServiceException("结项检查未通过：" + failed);
        }
        ProjectClosure record = newClosureRecord(project, check, dto, operator);
        record.setClosureStatus(ProjectConstants.CLOSURE_CLOSED);
        record.setClosedBy(operator);
        record.setClosedAt(LocalDateTime.now());
        closureMapper.insert(record);

        LambdaUpdateWrapper<Project> update = Wrappers.lambdaUpdate();
        update.set(Project::getStatus, ProjectConstants.PROJECT_CLOSED)
                .set(Project::getClosureStatus, ProjectConstants.CLOSURE_CLOSED)
                .set(Project::getClosedAt, record.getClosedAt())
                .set(Project::getClosedBy, operator)
                .set(Project::getClosureRecordId, record.getId())
                .set(Project::getActualEndDate, LocalDate.now())
                .eq(Project::getId, projectId);
        projectMapper.update(null, update);
        writeStatusLog(projectId, project.getStatus(), ProjectConstants.PROJECT_CLOSED,
                ProjectConstants.ACTION_CLOSE, "严格结项通过，结项单号 " + record.getClosureNo());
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
        Project project = requireProject(projectId);
        projectService.requireProjectWriteAccess(project.getId());
        if (!ProjectConstants.PROJECT_CLOSED.equals(project.getStatus()))
        {
            throw new ServiceException("仅已结项的项目可以重开");
        }
        LambdaUpdateWrapper<Project> update = Wrappers.lambdaUpdate();
        update.set(Project::getStatus, ProjectConstants.PROJECT_ACTIVE)
                .set(Project::getClosureStatus, ProjectConstants.CLOSURE_NOT_STARTED)
                .set(Project::getClosedAt, null)
                .set(Project::getClosedBy, null)
                .set(Project::getClosureRecordId, null)
                .set(Project::getActualEndDate, null)
                .eq(Project::getId, projectId);
        projectMapper.update(null, update);
        writeStatusLog(projectId, ProjectConstants.PROJECT_CLOSED, ProjectConstants.PROJECT_ACTIVE,
                ProjectConstants.ACTION_REOPEN, reason);
        return true;
    }

    @Override
    public ProjectClosure getLatestClosure(Long projectId)
    {
        projectService.requireProjectReadAccess(projectId);
        LambdaQueryWrapper<ProjectClosure> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(ProjectClosure::getProjectId, projectId)
                .orderByDesc(ProjectClosure::getGmtCreate)
                .last("LIMIT 1");
        List<ProjectClosure> records = closureMapper.selectList(wrapper);
        return records.isEmpty() ? null : records.get(0);
    }

    @Override
    public IPage<ProjectClosure> pageClosures(Page<ProjectClosure> page, ProjectClosure query)
    {
        LambdaQueryWrapper<ProjectClosure> wrapper = Wrappers.lambdaQuery();
        if (query != null)
        {
            wrapper.eq(query.getProjectId() != null, ProjectClosure::getProjectId, query.getProjectId())
                    .eq(StringUtils.hasText(query.getClosureStatus()),
                            ProjectClosure::getClosureStatus, query.getClosureStatus());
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
                    wrapper.eq(ProjectClosure::getProjectId, -1L);
                }
                else
                {
                    wrapper.in(ProjectClosure::getProjectId, readableProjectIds);
                }
            }
        }
        wrapper.orderByDesc(ProjectClosure::getGmtCreate);
        return closureMapper.selectPage(page, wrapper);
    }

    /* ================= 内部方法 ================= */

    private Project requireProject(Long projectId)
    {
        Project project = projectMapper.selectById(projectId);
        if (project == null)
        {
            throw new ServiceException("项目不存在或已删除");
        }
        return project;
    }

    private ClosureCheckVO buildCheck(Project project)
    {
        Long projectId = project.getId();
        ClosureCheckVO vo = new ClosureCheckVO();
        vo.setProjectId(projectId);
        List<ClosureCheckVO.Item> items = new ArrayList<>();

        // 1. 交付物齐套：至少一条交付物，且全部为有效交付状态
        //    （DELIVERY_VALID 含 WAIVED/HANDOVER：A03 PM-G56 豁免并入 delivery_status 视为满足，规则⑤）
        LambdaQueryWrapper<ProjectDeliverable> deliverableWrapper = Wrappers.lambdaQuery();
        deliverableWrapper.eq(ProjectDeliverable::getProjectId, projectId);
        List<ProjectDeliverable> deliverables = deliverableMapper.selectList(deliverableWrapper);
        long invalidDeliverables = deliverables.stream()
                .filter(d -> !ProjectConstants.DELIVERY_VALID.contains(d.getDeliveryStatus()))
                .count();
        boolean deliverableComplete = !deliverables.isEmpty() && invalidDeliverables == 0;
        items.add(new ClosureCheckVO.Item("DELIVERABLE_COMPLETE", "交付物全部交付/验收",
                deliverableComplete ? "PASS" : "FAIL",
                deliverables.isEmpty() ? "项目没有交付物记录"
                        : "共 " + deliverables.size() + " 项，未交付/未验收 " + invalidDeliverables + " 项"));

        // 1b. 结项 EXIT 机器判据（AUDIT-002 §九 / pm-spec §6）：required_flag=1 且
        //     accept_required=1 的交付物须存在 ACCEPTED 版本行；存量兼容口径——版本行机制
        //     启用前（DDL 未执行或项目未建版本行），主档已达有效交付状态视为满足，不误伤既有数据。
        List<ProjectDeliverable> exitRequired = deliverables.stream()
                .filter(d -> Integer.valueOf(1).equals(d.getRequiredFlag())
                        && Integer.valueOf(1).equals(d.getAcceptRequired()))
                .filter(d -> !ProjectConstants.DELIVERY_VALID.contains(d.getDeliveryStatus()))
                .collect(Collectors.toList());
        Set<Long> acceptedVersionDeliverableIds = exitRequired.isEmpty() ? Set.of()
                : deliverableVersionMapper.selectList(Wrappers.<DeliverableVersion>lambdaQuery()
                        .in(DeliverableVersion::getDeliverableId,
                                exitRequired.stream().map(ProjectDeliverable::getId)
                                        .collect(Collectors.toList()))
                        .eq(DeliverableVersion::getSubmitStatus, ProjectConstants.VERSION_ACCEPTED))
                        .stream().map(DeliverableVersion::getDeliverableId)
                        .collect(Collectors.toSet());
        long exitMissingAccepted = exitRequired.stream()
                .filter(d -> !acceptedVersionDeliverableIds.contains(d.getId()))
                .count();
        items.add(new ClosureCheckVO.Item("DELIVERABLE_EXIT_ACCEPTED", "必需交付物存在已验收版本",
                exitMissingAccepted == 0 ? "PASS" : "FAIL",
                exitMissingAccepted == 0
                        ? "必需且需验收的交付物均存在 ACCEPTED 版本行（或存量有效交付兼容口径满足）"
                        : "仍有 " + exitMissingAccepted + " 项必需交付物缺少 ACCEPTED 版本行"));

        // 2. 无未关闭的高/严重问题
        LambdaQueryWrapper<ProjectIssue> issueWrapper = Wrappers.lambdaQuery();
        issueWrapper.eq(ProjectIssue::getProjectId, projectId)
                .in(ProjectIssue::getSeverity, ProjectConstants.ISSUE_SEVERE)
                .notIn(ProjectIssue::getStatus, ProjectConstants.ISSUE_RESOLVED,
                        ProjectConstants.ISSUE_CLOSED, ProjectConstants.ISSUE_CANCELLED);
        int unresolvedIssues = Math.toIntExact(issueMapper.selectCount(issueWrapper));
        vo.setUnresolvedIssueCount(unresolvedIssues);
        items.add(new ClosureCheckVO.Item("NO_OPEN_SEVERE_ISSUE", "无未关闭的高/严重问题",
                unresolvedIssues == 0 ? "PASS" : "FAIL",
                unresolvedIssues == 0 ? "高/严重问题均已关闭或解决"
                        : "仍有 " + unresolvedIssues + " 个未关闭的高/严重问题"));

        // 3. 无未确认成本
        LambdaQueryWrapper<ProjectCostRecord> costWrapper = Wrappers.lambdaQuery();
        costWrapper.eq(ProjectCostRecord::getProjectId, projectId)
                .notIn(ProjectCostRecord::getApprovalStatus,
                        ProjectConstants.COST_CONFIRMED, ProjectConstants.COST_VOID);
        int unconfirmedCosts = Math.toIntExact(costRecordMapper.selectCount(costWrapper));
        vo.setUnconfirmedCostCount(unconfirmedCosts);
        items.add(new ClosureCheckVO.Item("NO_UNCONFIRMED_COST", "成本全部确认",
                unconfirmedCosts == 0 ? "PASS" : "FAIL",
                unconfirmedCosts == 0 ? "所有成本记录均已确认或作废"
                        : "仍有 " + unconfirmedCosts + " 条草稿成本未确认"));

        // 4. 预算平衡：存在生效预算且明细金额之和等于预算总额
        ProjectBudget budget = budgetUsageSupport.latestEffectiveBudget(projectId);
        boolean budgetReconciled = false;
        String budgetDetail;
        if (budget == null)
        {
            budgetDetail = "项目没有生效预算";
        }
        else
        {
            QueryWrapper<ProjectBudgetItem> itemQuery = new QueryWrapper<>();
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
        items.add(new ClosureCheckVO.Item("BUDGET_RECONCILED", "预算平衡",
                budgetReconciled ? "PASS" : "FAIL", budgetDetail));

        // 5. BOM 关联一致：存在且仅存在一条 ACTIVE 关联
        LambdaQueryWrapper<ProjectBomLink> bomWrapper = Wrappers.lambdaQuery();
        bomWrapper.eq(ProjectBomLink::getProjectId, projectId)
                .eq(ProjectBomLink::getRelationStatus, ProjectConstants.BOM_RELATION_ACTIVE);
        long activeBomLinks = bomLinkMapper.selectCount(bomWrapper);
        boolean bomConsistent = activeBomLinks == 1;
        // C12：bom_consistent 列已存在，本批接入 C 系列输出与 VO（不加新表新列）
        vo.setBomConsistent(bomConsistent ? 1 : 0);
        items.add(new ClosureCheckVO.Item("BOM_CONSISTENT", "BOM 关联一致",
                bomConsistent ? "PASS" : "FAIL",
                activeBomLinks == 1 ? "已关联唯一有效 BOM" : "有效 BOM 关联数量为 " + activeBomLinks));

        // 6. Q117：阶段/任务全部完成（阶段完成判据复用 Q116 门禁评审：
        //    pm_project_phase.status=COMPLETED 只能经 completePhase 评审守卫写入）
        LambdaQueryWrapper<ProjectPhase> phaseWrapper = Wrappers.lambdaQuery();
        phaseWrapper.eq(ProjectPhase::getProjectId, projectId);
        List<ProjectPhase> phases = phaseMapper.selectList(phaseWrapper);
        long openPhases = phases.stream()
                .filter(p -> !ProjectConstants.PHASE_COMPLETED.equals(p.getStatus())
                        && !ProjectConstants.PHASE_CANCELLED.equals(p.getStatus()))
                .count();
        LambdaQueryWrapper<ProjectTask> taskWrapper = Wrappers.lambdaQuery();
        taskWrapper.eq(ProjectTask::getProjectId, projectId)
                .notIn(ProjectTask::getStatus, ProjectConstants.TASK_COMPLETED, ProjectConstants.TASK_CANCELLED);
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
        items.add(new ClosureCheckVO.Item("PHASES_TASKS_COMPLETE", "阶段与任务全部完成",
                executionComplete ? "PASS" : "FAIL", executionDetail));

        // 7. Q117：累计确认成本 ≤ 生效预算（超支硬拦截；达预警阈值输出软提示，
        //    阈值走 sys_config 参数 erp.pm.cost.budgetWarnRatio，缺省 90%）
        // C11 预算硬拦截（pm-spec §6/§7）：BUDGET_USAGE_OVER 与 BUDGET_USAGE_UNKNOWN
        // （无生效预算/币种不可比）显式纳入结项 check——仅 NORMAL/WARN 通过，其余一律 FAIL 硬拦截。
        BudgetUsageVO usage = budgetUsageSupport.evaluate(project, budget,
                budgetUsageSupport.sumConfirmedBaseAmount(projectId));
        vo.setBudgetUsageLevel(usage.getLevel());
        boolean costWithinBudget = ProjectConstants.BUDGET_USAGE_NORMAL.equals(usage.getLevel())
                || ProjectConstants.BUDGET_USAGE_WARN.equals(usage.getLevel());
        String costDetail = usage.getMessage();
        if (ProjectConstants.BUDGET_USAGE_OVER.equals(usage.getLevel()))
        {
            costDetail = "预算用量超支（结项硬拦截）：" + costDetail;
        }
        else if (ProjectConstants.BUDGET_USAGE_UNKNOWN.equals(usage.getLevel()))
        {
            costDetail = "预算用量无法比对（无生效预算或币种不可比，结项硬拦截）：" + costDetail;
        }
        items.add(new ClosureCheckVO.Item("COST_WITHIN_BUDGET", "累计确认成本不超预算",
                costWithinBudget ? "PASS" : "FAIL", costDetail));

        vo.setItems(items);
        vo.setPassed(items.stream().allMatch(item -> "PASS".equals(item.getResult())));
        return vo;
    }

    private ProjectClosure newClosureRecord(Project project, ClosureCheckVO check,
                                               ClosureSaveDTO dto, Long operator)
    {
        ProjectClosure record = new ProjectClosure();
        record.setProjectId(project.getId());
        record.setClosureNo(businessNumberService.generate(ProjectConstants.NUMBER_CLOSURE, Map.of()));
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

    private String itemResult(ClosureCheckVO check, String code)
    {
        return check.getItems().stream()
                .filter(item -> code.equals(item.getCode()))
                .map(ClosureCheckVO.Item::getResult)
                .findFirst()
                .orElse("FAIL");
    }

    private String toSnapshot(ClosureCheckVO check)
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
        ProjectStatusLog statusLog = new ProjectStatusLog();
        statusLog.setProjectId(projectId);
        statusLog.setFromStatus(from);
        statusLog.setToStatus(to);
        statusLog.setActionCode(action);
        statusLog.setReason(reason);
        statusLog.setOperatorUserId(SecurityUtils.getUserId());
        statusLog.setOperatedAt(LocalDateTime.now());
        statusLog.setTraceId(MDC.get(TraceIdFilter.TRACE_ID_KEY));
        statusLogMapper.insert(statusLog);
        // A02-007 一期：结项/重开同样经门面发布（裸构造单测缺席时静默跳过）
        if (eventBus != null)
        {
            eventBus.publishEvent(ProjectLifecycleEvent.statusChanged(statusLog.getProjectId(),
                    statusLog.getFromStatus(), statusLog.getToStatus(), statusLog.getActionCode(),
                    statusLog.getOperatorUserId(), statusLog.getOperatedAt(), statusLog.getTraceId()));
        }
    }
}
