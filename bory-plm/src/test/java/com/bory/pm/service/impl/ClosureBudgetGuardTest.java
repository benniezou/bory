package com.bory.pm.service.impl;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import com.bory.common.filter.TraceIdFilter;
import com.bory.common.utils.SecurityUtils;
import com.bory.exchange.service.IExchangeRateService;
import com.bory.pm.constant.ProjectConstants;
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
import com.bory.pm.domain.ProjectTask;
import com.bory.pm.domain.vo.BudgetUsageVO;
import com.bory.pm.domain.vo.ClosureCheckVO;
import com.bory.pm.mapper.ProjectBomLinkMapper;
import com.bory.pm.mapper.ProjectBudgetItemMapper;
import com.bory.pm.mapper.ProjectBudgetMapper;
import com.bory.pm.mapper.ProjectClosureMapper;
import com.bory.pm.mapper.ProjectCostRecordMapper;
import com.bory.pm.mapper.ProjectDeliverableMapper;
import com.bory.pm.mapper.ProjectIssueMapper;
import com.bory.pm.mapper.ProjectMapper;
import com.bory.pm.mapper.ProjectPhaseMapper;
import com.bory.pm.mapper.ProjectStatusLogMapper;
import com.bory.pm.mapper.ProjectTaskMapper;
import com.bory.pm.service.IProjectService;
import com.bory.system.number.service.BusinessNumberService;
import com.bory.system.service.IConfigService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.slf4j.MDC;

import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * BORY-12-0332 姊妹单 Q117（BORY-12-0333）：结项检查补「阶段/任务全部完成」与
 * 「累计确认成本 ≤ 生效预算」两项硬检查，另在成本录入侧提供软阈值提示（不阻断）。
 * <p>
 * 判定口径：阶段完成度复用 Q116 门禁模型（phase.status=COMPLETED 只能经评审守卫写入），
 * 未完成阶段/未完成任务 → PHASES_TASKS_COMPLETE FAIL；累计确认成本超出预算、
 * 无生效预算或币种不可比 → COST_WITHIN_BUDGET FAIL（硬拦截）；达到
 * erp.pm.cost.budgetWarnRatio（缺省 90%）→ PASS 但 detail 输出预警（软提示）。
 */
class ClosureBudgetGuardTest
{
    private static final Long PROJECT_ID = 7L;
    /** 生效预算总额（本位币 CNY） */
    private static final BigDecimal BUDGET_AMOUNT = new BigDecimal("10000");

    private ProjectMapper projectMapper;
    private ProjectDeliverableMapper deliverableMapper;
    private ProjectIssueMapper issueMapper;
    private ProjectCostRecordMapper costRecordMapper;
    private ProjectBudgetMapper budgetMapper;
    private ProjectBudgetItemMapper budgetItemMapper;
    private ProjectBomLinkMapper bomLinkMapper;
    private ProjectPhaseMapper phaseMapper;
    private ProjectTaskMapper taskMapper;
    private IConfigService configService;
    private IProjectService projectService;
    private ClosureServiceImpl closureService;
    private CostServiceImpl costService;
    private ProjectStatusLogMapper statusLogMapper;

    /** 模拟 HTTP 请求线程上 TraceIdFilter 已写入的 traceId */
    private static final String TRACE_ID = "req-trace-n181";

    @BeforeEach
    void setUp()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, ProjectDeliverable.class);
        TableInfoHelper.initTableInfo(assistant, ProjectIssue.class);
        TableInfoHelper.initTableInfo(assistant, ProjectCostRecord.class);
        TableInfoHelper.initTableInfo(assistant, ProjectBudget.class);
        TableInfoHelper.initTableInfo(assistant, ProjectBudgetItem.class);
        TableInfoHelper.initTableInfo(assistant, ProjectBomLink.class);
        TableInfoHelper.initTableInfo(assistant, ProjectPhase.class);
        TableInfoHelper.initTableInfo(assistant, ProjectTask.class);
        TableInfoHelper.initTableInfo(assistant, ProjectClosure.class);
        TableInfoHelper.initTableInfo(assistant, ProjectStatusLog.class);
        TableInfoHelper.initTableInfo(assistant, Project.class);

        projectMapper = mock(ProjectMapper.class);
        deliverableMapper = mock(ProjectDeliverableMapper.class);
        issueMapper = mock(ProjectIssueMapper.class);
        costRecordMapper = mock(ProjectCostRecordMapper.class);
        budgetMapper = mock(ProjectBudgetMapper.class);
        budgetItemMapper = mock(ProjectBudgetItemMapper.class);
        bomLinkMapper = mock(ProjectBomLinkMapper.class);
        phaseMapper = mock(ProjectPhaseMapper.class);
        taskMapper = mock(ProjectTaskMapper.class);
        configService = mock(IConfigService.class);
        projectService = mock(IProjectService.class);
        BudgetUsageSupport support = new BudgetUsageSupport(budgetMapper, costRecordMapper, configService);
        statusLogMapper = mock(ProjectStatusLogMapper.class);
        closureService = new ClosureServiceImpl(projectMapper,
                mock(ProjectClosureMapper.class), statusLogMapper,
                deliverableMapper, issueMapper, costRecordMapper, budgetItemMapper,
                bomLinkMapper, phaseMapper, taskMapper,
                mock(com.bory.pm.mapper.DeliverableVersionMapper.class), support,
                projectService, mock(BusinessNumberService.class), mock(ObjectMapper.class));
        costService = new CostServiceImpl(costRecordMapper, projectService,
                mock(IExchangeRateService.class), mock(BusinessNumberService.class), support);
        MDC.put(TraceIdFilter.TRACE_ID_KEY, TRACE_ID);
    }

    @AfterEach
    void clearTrace()
    {
        MDC.remove(TraceIdFilter.TRACE_ID_KEY);
    }

    /* ================= 桩装配 ================= */

    private static Project project()
    {
        Project project = new Project();
        project.setId(PROJECT_ID);
        project.setStatus(ProjectConstants.PROJECT_ACTIVE);
        project.setBaseCurrency("CNY");
        return project;
    }

    private static ProjectBudget budget(String currency, String amount)
    {
        ProjectBudget budget = new ProjectBudget();
        budget.setId(31L);
        budget.setProjectId(PROJECT_ID);
        budget.setBudgetNo("BUD-202612-00001");
        budget.setBudgetVersion(1);
        budget.setCurrency(currency);
        budget.setTotalBudgetAmount(new BigDecimal(amount));
        budget.setStatus(ProjectConstants.BUDGET_ACTIVE);
        return budget;
    }

    private static ProjectPhase phase(String status)
    {
        ProjectPhase phase = new ProjectPhase();
        phase.setId(21L);
        phase.setProjectId(PROJECT_ID);
        phase.setPhaseName("设计阶段");
        phase.setStatus(status);
        return phase;
    }

    private static ProjectDeliverable delivered()
    {
        ProjectDeliverable deliverable = new ProjectDeliverable();
        deliverable.setProjectId(PROJECT_ID);
        deliverable.setDeliveryStatus(ProjectConstants.DELIVERY_DELIVERED);
        return deliverable;
    }

    /** 除阶段/成本比对外的其余检查项全 PASS 的基础桩；confirmedCost 为本位币累计确认成本 */
    private void stubOtherwisePassing(String confirmedCost)
    {
        when(projectMapper.selectById(PROJECT_ID)).thenReturn(project());
        when(projectService.getProjectById(PROJECT_ID)).thenReturn(project());
        when(deliverableMapper.selectList(any(Wrapper.class))).thenReturn(List.of(delivered()));
        when(issueMapper.selectCount(any(Wrapper.class))).thenReturn(0L);
        when(costRecordMapper.selectCount(any(Wrapper.class))).thenReturn(0L);
        when(costRecordMapper.selectMaps(any(Wrapper.class)))
                .thenReturn(List.of(Map.of("total", new BigDecimal(confirmedCost))));
        when(budgetMapper.selectList(any(Wrapper.class))).thenReturn(List.of(budget("CNY", "10000")));
        when(budgetItemMapper.selectMaps(any(Wrapper.class)))
                .thenReturn(List.of(Map.of("total", BUDGET_AMOUNT)));
        when(bomLinkMapper.selectCount(any(Wrapper.class))).thenReturn(1L);
        when(phaseMapper.selectList(any(Wrapper.class)))
                .thenReturn(List.of(phase(ProjectConstants.PHASE_COMPLETED)));
        when(taskMapper.selectCount(any(Wrapper.class))).thenReturn(0L);
        when(configService.selectConfigByKey(anyString())).thenReturn(null);
    }

    private static ClosureCheckVO.Item item(ClosureCheckVO vo, String code)
    {
        return vo.getItems().stream().filter(i -> code.equals(i.getCode())).findFirst().orElseThrow();
    }

    /* ================= 检查项 6：阶段/任务完成度 ================= */

    @Test
    void check_openPhaseBlocksClosure()
    {
        stubOtherwisePassing("5000");
        when(phaseMapper.selectList(any(Wrapper.class)))
                .thenReturn(List.of(phase(ProjectConstants.PHASE_COMPLETED), phase(ProjectConstants.PHASE_IN_PROGRESS)));

        ClosureCheckVO vo = closureService.check(PROJECT_ID);
        assertEquals("FAIL", item(vo, "PHASES_TASKS_COMPLETE").getResult());
        assertTrue(item(vo, "PHASES_TASKS_COMPLETE").getDetail().contains("未完成 1 个"));
        assertFalse(vo.getPassed());
    }

    @Test
    void check_openTaskBlocksClosure()
    {
        stubOtherwisePassing("5000");
        when(taskMapper.selectCount(any(Wrapper.class))).thenReturn(2L);

        ClosureCheckVO vo = closureService.check(PROJECT_ID);
        assertEquals("FAIL", item(vo, "PHASES_TASKS_COMPLETE").getResult());
        assertTrue(item(vo, "PHASES_TASKS_COMPLETE").getDetail().contains("未完成任务 2 项"));
        assertFalse(vo.getPassed());
    }

    @Test
    void check_missingPhaseFailsStrictClosure()
    {
        stubOtherwisePassing("5000");
        when(phaseMapper.selectList(any(Wrapper.class))).thenReturn(List.of());

        ClosureCheckVO vo = closureService.check(PROJECT_ID);
        assertEquals("FAIL", item(vo, "PHASES_TASKS_COMPLETE").getResult());
        assertTrue(item(vo, "PHASES_TASKS_COMPLETE").getDetail().contains("没有阶段记录"));
    }

    @Test
    void check_cancelledPhaseCountsAsClosed()
    {
        stubOtherwisePassing("5000");
        when(phaseMapper.selectList(any(Wrapper.class)))
                .thenReturn(List.of(phase(ProjectConstants.PHASE_COMPLETED), phase(ProjectConstants.PHASE_CANCELLED)));

        ClosureCheckVO vo = closureService.check(PROJECT_ID);
        assertEquals("PASS", item(vo, "PHASES_TASKS_COMPLETE").getResult());
        assertTrue(vo.getPassed());
    }

    /* ================= 检查项 7：累计确认成本 ≤ 生效预算 ================= */

    @Test
    void check_overBudgetBlocksClosure()
    {
        stubOtherwisePassing("10001");

        ClosureCheckVO vo = closureService.check(PROJECT_ID);
        assertEquals("FAIL", item(vo, "COST_WITHIN_BUDGET").getResult());
        assertTrue(item(vo, "COST_WITHIN_BUDGET").getDetail().contains("超出预算"));
        assertFalse(vo.getPassed());
    }

    @Test
    void check_equalBudgetPasses()
    {
        stubOtherwisePassing("10000");

        ClosureCheckVO vo = closureService.check(PROJECT_ID);
        assertEquals("PASS", item(vo, "COST_WITHIN_BUDGET").getResult());
        assertTrue(vo.getPassed());
    }

    @Test
    void check_nearBudgetWarnsButPasses()
    {
        // 缺省阈值 90%：9200/10000 → PASS + detail 输出超支预警（软提示不拦截）
        stubOtherwisePassing("9200");

        ClosureCheckVO vo = closureService.check(PROJECT_ID);
        assertEquals("PASS", item(vo, "COST_WITHIN_BUDGET").getResult());
        assertTrue(item(vo, "COST_WITHIN_BUDGET").getDetail().contains("预警"));
        assertTrue(vo.getPassed());
    }

    @Test
    void check_warnThresholdIsConfigurable()
    {
        // 阈值调高到 95%：9200/10000 回落为无预警的 NORMAL
        stubOtherwisePassing("9200");
        when(configService.selectConfigByKey(ProjectConstants.CONFIG_BUDGET_WARN_RATIO)).thenReturn("95");

        ClosureCheckVO vo = closureService.check(PROJECT_ID);
        assertEquals("PASS", item(vo, "COST_WITHIN_BUDGET").getResult());
        assertFalse(item(vo, "COST_WITHIN_BUDGET").getDetail().contains("预警"));
    }

    @Test
    void check_noEffectiveBudgetBlocksCostItem()
    {
        stubOtherwisePassing("100");
        when(budgetMapper.selectList(any(Wrapper.class))).thenReturn(List.of());

        ClosureCheckVO vo = closureService.check(PROJECT_ID);
        assertEquals("FAIL", item(vo, "COST_WITHIN_BUDGET").getResult());
        assertFalse(vo.getPassed());
    }

    @Test
    void check_currencyMismatchBlocksCostItem()
    {
        // 预算币种与项目本位币不一致：数值不可比，严格结项按拦截处理
        stubOtherwisePassing("100");
        when(budgetMapper.selectList(any(Wrapper.class))).thenReturn(List.of(budget("USD", "1400")));

        ClosureCheckVO vo = closureService.check(PROJECT_ID);
        assertEquals("FAIL", item(vo, "COST_WITHIN_BUDGET").getResult());
        assertTrue(item(vo, "COST_WITHIN_BUDGET").getDetail().contains("不一致"));
    }

    /* ================= 成本录入侧：软阈值提示不阻断 ================= */

    private static ProjectCostRecord draftCost()
    {
        ProjectCostRecord cost = new ProjectCostRecord();
        cost.setId(41L);
        cost.setProjectId(PROJECT_ID);
        cost.setCostNo("PMCOST-00001");
        cost.setApprovalStatus(ProjectConstants.COST_DRAFT);
        cost.setAmount(new BigDecimal("1200"));
        cost.setBaseAmount(new BigDecimal("1200"));
        cost.setVersion(0);
        return cost;
    }

    @Test
    void confirmCost_overBudgetStillAllowedButUsageIsOver()
    {
        // 录入侧只做提示：超预算确认成功，但 budgetUsage 返回 OVER（结项侧才硬拦截）
        stubOtherwisePassing("10001");
        when(costRecordMapper.selectById(41L)).thenReturn(draftCost());
        when(projectService.requireEditableProject(PROJECT_ID)).thenReturn(project());
        when(costRecordMapper.updateById(any(ProjectCostRecord.class))).thenReturn(1);

        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUserId).thenReturn(111L);
            assertTrue(costService.confirmCost(41L));
        }

        BudgetUsageVO usage = costService.budgetUsage(PROJECT_ID);
        assertEquals(ProjectConstants.BUDGET_USAGE_OVER, usage.getLevel());
        assertEquals(new BigDecimal("10001"), usage.getConfirmedCostAmount());
    }

    @Test
    void budgetUsage_warnLevelCarriesThresholdMessage()
    {
        stubOtherwisePassing("9500");

        BudgetUsageVO usage = costService.budgetUsage(PROJECT_ID);
        assertEquals(ProjectConstants.BUDGET_USAGE_WARN, usage.getLevel());
        assertEquals(Integer.valueOf(90), usage.getWarnThresholdPercent());
        assertEquals(new BigDecimal("95.0"), usage.getUsagePercent());
        assertTrue(usage.getMessage().contains("超支预警阈值 90%"));
    }

    @Test
    void budgetUsage_nullProjectRejected()
    {
        assertThrows(ServiceException.class, () -> costService.budgetUsage(null));
    }

    /* ================= 结项/重开的状态留痕也带 traceId ================= */

    @Test
    void reopenWritesStatusLogWithTraceId()
    {
        Project closed = project();
        closed.setStatus(ProjectConstants.PROJECT_CLOSED);
        when(projectMapper.selectById(PROJECT_ID)).thenReturn(closed);
        when(projectMapper.update(any(), any(Wrapper.class))).thenReturn(1);

        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUserId).thenReturn(111L);
            assertTrue(closureService.reopen(PROJECT_ID, "客户追加需求"));
        }

        ArgumentCaptor<ProjectStatusLog> captor = ArgumentCaptor.forClass(ProjectStatusLog.class);
        verify(statusLogMapper).insert(captor.capture());
        assertEquals(ProjectConstants.PROJECT_CLOSED, captor.getValue().getFromStatus());
        assertEquals(TRACE_ID, captor.getValue().getTraceId());
    }
}
