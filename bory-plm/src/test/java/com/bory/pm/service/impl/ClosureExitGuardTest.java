package com.bory.pm.service.impl;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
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
import com.bory.pm.domain.ProjectTask;
import com.bory.pm.domain.vo.ClosureCheckVO;
import com.bory.pm.mapper.DeliverableVersionMapper;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 结项增量守卫（pm-spec §6）：
 * <ul>
 *   <li>EXIT 机器判据 DELIVERABLE_EXIT_ACCEPTED——required_flag=1 且 accept_required=1
 *       的交付物须存在 ACCEPTED 版本行；WAIVED/HANDOVER 存量有效状态兼容不误伤；</li>
 *   <li>C11 预算硬拦截：BUDGET_USAGE_OVER/UNKNOWN 显式纳入 check 并输出 budgetUsageLevel；</li>
 *   <li>C12 bom_consistent 接入 C 系列输出与 VO 列。</li>
 * </ul>
 *
 * @author bory
 */
class ClosureExitGuardTest
{
    private static final Long PROJECT_ID = 7L;

    private ProjectDeliverableMapper deliverableMapper;
    private DeliverableVersionMapper deliverableVersionMapper;
    private ProjectBomLinkMapper bomLinkMapper;
    private ProjectBudgetMapper budgetMapper;
    private ProjectBudgetItemMapper budgetItemMapper;
    private ProjectCostRecordMapper costRecordMapper;
    private ClosureServiceImpl closureService;

    @BeforeEach
    void setUp()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, ProjectDeliverable.class);
        TableInfoHelper.initTableInfo(assistant, DeliverableVersion.class);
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

        ProjectMapper projectMapper = mock(ProjectMapper.class);
        deliverableMapper = mock(ProjectDeliverableMapper.class);
        deliverableVersionMapper = mock(DeliverableVersionMapper.class);
        ProjectIssueMapper issueMapper = mock(ProjectIssueMapper.class);
        costRecordMapper = mock(ProjectCostRecordMapper.class);
        budgetMapper = mock(ProjectBudgetMapper.class);
        budgetItemMapper = mock(ProjectBudgetItemMapper.class);
        bomLinkMapper = mock(ProjectBomLinkMapper.class);
        ProjectPhaseMapper phaseMapper = mock(ProjectPhaseMapper.class);
        ProjectTaskMapper taskMapper = mock(ProjectTaskMapper.class);

        Project project = new Project();
        project.setId(PROJECT_ID);
        project.setStatus(ProjectConstants.PROJECT_ACTIVE);
        project.setBaseCurrency("CNY");
        when(projectMapper.selectById(PROJECT_ID)).thenReturn(project);

        IConfigService configService = mock(IConfigService.class);
        BudgetUsageSupport support = new BudgetUsageSupport(budgetMapper, costRecordMapper, configService);
        closureService = new ClosureServiceImpl(projectMapper,
                mock(ProjectClosureMapper.class), mock(ProjectStatusLogMapper.class),
                deliverableMapper, issueMapper, costRecordMapper, budgetItemMapper,
                bomLinkMapper, phaseMapper, taskMapper, deliverableVersionMapper, support,
                mock(IProjectService.class), mock(BusinessNumberService.class), mock(ObjectMapper.class));

        // 非本用例焦点的检查项铺平：无问题/无未确认成本/阶段任务完成
        when(issueMapper.selectCount(any(Wrapper.class))).thenReturn(0L);
        when(costRecordMapper.selectCount(any(Wrapper.class))).thenReturn(0L);
        ProjectPhase donePhase = new ProjectPhase();
        donePhase.setId(21L);
        donePhase.setProjectId(PROJECT_ID);
        donePhase.setStatus(ProjectConstants.PHASE_COMPLETED);
        when(phaseMapper.selectList(any(Wrapper.class))).thenReturn(List.of(donePhase));
        when(taskMapper.selectCount(any(Wrapper.class))).thenReturn(0L);
    }

    /* ================= 桩装配 ================= */

    private static ProjectDeliverable deliverable(Long id, String deliveryStatus,
            Integer requiredFlag, Integer acceptRequired)
    {
        ProjectDeliverable deliverable = new ProjectDeliverable();
        deliverable.setId(id);
        deliverable.setProjectId(PROJECT_ID);
        deliverable.setDeliveryStatus(deliveryStatus);
        deliverable.setRequiredFlag(requiredFlag);
        deliverable.setAcceptRequired(acceptRequired);
        return deliverable;
    }

    private static DeliverableVersion accepted(Long deliverableId)
    {
        DeliverableVersion version = new DeliverableVersion();
        version.setDeliverableId(deliverableId);
        version.setSubmitStatus(ProjectConstants.VERSION_ACCEPTED);
        return version;
    }

    private static ClosureCheckVO.Item item(ClosureCheckVO vo, String code)
    {
        return vo.getItems().stream().filter(i -> code.equals(i.getCode())).findFirst().orElseThrow();
    }

    /** 生效预算+明细平（BUDGET_RECONSITLED/用量可控） */
    private void stubBalancedBudget()
    {
        ProjectBudget budget = new ProjectBudget();
        budget.setId(31L);
        budget.setProjectId(PROJECT_ID);
        budget.setCurrency("CNY");
        budget.setTotalBudgetAmount(new BigDecimal("10000"));
        budget.setStatus(ProjectConstants.BUDGET_ACTIVE);
        when(budgetMapper.selectList(any(Wrapper.class))).thenReturn(List.of(budget));
        when(budgetItemMapper.selectMaps(any(Wrapper.class)))
                .thenReturn(List.of(Map.of("total", new BigDecimal("10000"))));
        when(costRecordMapper.selectMaps(any(Wrapper.class)))
                .thenReturn(List.of(Map.of("total", BigDecimal.ZERO)));
    }

    /* ================= EXIT 判据 ================= */

    @Test
    void requiredAcceptDeliverableWithoutAcceptedVersionFailsExit()
    {
        when(deliverableMapper.selectList(any(Wrapper.class)))
                .thenReturn(List.of(deliverable(101L, ProjectConstants.DELIVERY_PLANNED, 1, 1)));
        when(deliverableVersionMapper.selectList(any(Wrapper.class))).thenReturn(List.of());

        ClosureCheckVO vo = closureService.check(PROJECT_ID);
        assertEquals("FAIL", item(vo, "DELIVERABLE_EXIT_ACCEPTED").getResult());
        assertFalse(vo.getPassed());
    }

    @Test
    void acceptedVersionRowSatisfiesExit()
    {
        when(deliverableMapper.selectList(any(Wrapper.class)))
                .thenReturn(List.of(deliverable(101L, ProjectConstants.DELIVERY_IN_REVIEW, 1, 1)));
        when(deliverableVersionMapper.selectList(any(Wrapper.class)))
                .thenReturn(List.of(accepted(101L)));
        stubBalancedBudget();
        when(bomLinkMapper.selectCount(any(Wrapper.class))).thenReturn(1L);

        ClosureCheckVO vo = closureService.check(PROJECT_ID);
        assertEquals("PASS", item(vo, "DELIVERABLE_EXIT_ACCEPTED").getResult());
        // DELIVERABLE_COMPLETE 仍看主档状态（IN_REVIEW 非有效交付）——两判据正交
        assertEquals("FAIL", item(vo, "DELIVERABLE_COMPLETE").getResult());
    }

    @Test
    void waivedOrNotRequiredDeliverablesPassExitCompat()
    {
        // WAIVED 并入 delivery_status（§2.3 规则⑤）：豁免留痕即视为 EXIT 满足，不误伤存量
        // 非必需（required_flag=0）/无需验收（accept_required=0）不参与判据
        when(deliverableMapper.selectList(any(Wrapper.class))).thenReturn(List.of(
                deliverable(101L, ProjectConstants.DELIVERY_WAIVED, 1, 1),
                deliverable(102L, ProjectConstants.DELIVERY_HANDOVER, 1, 1),
                deliverable(103L, ProjectConstants.DELIVERY_DELIVERED, 0, 1),
                deliverable(104L, ProjectConstants.DELIVERY_ACCEPTED, 1, 0)));
        stubBalancedBudget();
        when(bomLinkMapper.selectCount(any(Wrapper.class))).thenReturn(1L);

        ClosureCheckVO vo = closureService.check(PROJECT_ID);
        assertEquals("PASS", item(vo, "DELIVERABLE_EXIT_ACCEPTED").getResult());
        assertTrue(vo.getPassed(), "WAIVED/HANDOVER+豁免口径下应整体通过: " + vo.getItems());
    }

    /* ================= C11 预算硬拦截 ================= */

    @Test
    void budgetUnknownHardBlocksClosure()
    {
        // 无生效预算 → UNKNOWN：显式纳入结项 check 硬拦截（此前仅靠成本汇总隐式比对）
        when(budgetMapper.selectList(any(Wrapper.class))).thenReturn(List.of());
        when(costRecordMapper.selectMaps(any(Wrapper.class)))
                .thenReturn(List.of(Map.of("total", BigDecimal.ZERO)));
        when(deliverableMapper.selectList(any(Wrapper.class)))
                .thenReturn(List.of(deliverable(101L, ProjectConstants.DELIVERY_ACCEPTED, 1, 1)));
        when(bomLinkMapper.selectCount(any(Wrapper.class))).thenReturn(1L);

        ClosureCheckVO vo = closureService.check(PROJECT_ID);
        assertEquals(ProjectConstants.BUDGET_USAGE_UNKNOWN, vo.getBudgetUsageLevel());
        assertEquals("FAIL", item(vo, "COST_WITHIN_BUDGET").getResult());
        assertTrue(item(vo, "COST_WITHIN_BUDGET").getDetail().contains("无法比对"));
    }

    @Test
    void budgetOverHardBlocksClosure()
    {
        ProjectBudget budget = new ProjectBudget();
        budget.setId(31L);
        budget.setProjectId(PROJECT_ID);
        budget.setCurrency("CNY");
        budget.setTotalBudgetAmount(new BigDecimal("10000"));
        budget.setStatus(ProjectConstants.BUDGET_ACTIVE);
        when(budgetMapper.selectList(any(Wrapper.class))).thenReturn(List.of(budget));
        when(budgetItemMapper.selectMaps(any(Wrapper.class)))
                .thenReturn(List.of(Map.of("total", new BigDecimal("10000"))));
        when(costRecordMapper.selectMaps(any(Wrapper.class)))
                .thenReturn(List.of(Map.of("total", new BigDecimal("12000"))));
        when(deliverableMapper.selectList(any(Wrapper.class)))
                .thenReturn(List.of(deliverable(101L, ProjectConstants.DELIVERY_ACCEPTED, 1, 1)));
        when(bomLinkMapper.selectCount(any(Wrapper.class))).thenReturn(1L);

        ClosureCheckVO vo = closureService.check(PROJECT_ID);
        assertEquals(ProjectConstants.BUDGET_USAGE_OVER, vo.getBudgetUsageLevel());
        assertEquals("FAIL", item(vo, "COST_WITHIN_BUDGET").getResult());
        assertTrue(item(vo, "COST_WITHIN_BUDGET").getDetail().contains("超支"));
    }

    /* ================= C12 BOM 输出接入 VO ================= */

    @Test
    void bomConsistentReflectedInVoColumn()
    {
        stubBalancedBudget();
        when(deliverableMapper.selectList(any(Wrapper.class)))
                .thenReturn(List.of(deliverable(101L, ProjectConstants.DELIVERY_ACCEPTED, 1, 1)));
        when(bomLinkMapper.selectCount(any(Wrapper.class))).thenReturn(1L);

        ClosureCheckVO vo = closureService.check(PROJECT_ID);
        assertEquals(1, vo.getBomConsistent());
        assertEquals("PASS", item(vo, "BOM_CONSISTENT").getResult());
        assertTrue(vo.getPassed());
    }

    @Test
    void bomMissingOrDuplicatedReflectedInVoColumn()
    {
        stubBalancedBudget();
        when(deliverableMapper.selectList(any(Wrapper.class)))
                .thenReturn(List.of(deliverable(101L, ProjectConstants.DELIVERY_ACCEPTED, 1, 1)));
        when(bomLinkMapper.selectCount(any(Wrapper.class))).thenReturn(2L);

        ClosureCheckVO vo = closureService.check(PROJECT_ID);
        assertEquals(0, vo.getBomConsistent());
        assertEquals("FAIL", item(vo, "BOM_CONSISTENT").getResult());
        assertFalse(vo.getPassed());
    }
}
