package com.bory.qms.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import com.bory.qms.constant.QmsStatus;
import com.bory.qms.domain.QmSamplingPlan;
import com.bory.qms.domain.QmSamplingRule;
import com.bory.qms.mapper.QmSamplingPlanMapper;
import com.bory.qms.mapper.QmSamplingRuleMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * 抽样方案保存/发布规则校验异常转换（Q160）：
 * <p>
 * {@code SamplingCalculator.validateRuleSet} 抛出的是 {@code IllegalArgumentException}，
 * create/update/publish 此前未转业务异常，会落到全局 500「系统内部错误」；
 * 现要求与 preview 同口径统一转为 {@link ServiceException}，且携带可读校验文案。
 * </p>
 */
@ExtendWith(MockitoExtension.class)
class SamplingPlanServiceImplTest
{
    @BeforeAll
    static void initTableInfo()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, QmSamplingPlan.class);
        TableInfoHelper.initTableInfo(assistant, QmSamplingRule.class);
    }

    @Mock
    private QmSamplingPlanMapper planMapper;

    @Mock
    private QmSamplingRuleMapper ruleMapper;

    @InjectMocks
    private SamplingPlanServiceImpl samplingPlanService;

    @Test
    void createRejectsEmptyRulesWithServiceException()
    {
        QmSamplingPlan plan = plan();

        ServiceException ex = assertThrows(ServiceException.class,
                () -> samplingPlanService.create(plan, List.of(), 88L));

        assertTrue(ex.getMessage().contains("未配置任何抽样规则"), "应返回校验文案：" + ex.getMessage());
        verify(planMapper, never()).insert(any(QmSamplingPlan.class));
        verify(ruleMapper, never()).insert(any(QmSamplingRule.class));
    }

    @Test
    void createRejectsInvalidRulesWithServiceException()
    {
        QmSamplingPlan plan = plan();
        List<QmSamplingRule> rules = List.of(fixedRule("R1", "1", "100", "5", 1, 1, 1));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> samplingPlanService.create(plan, rules, 88L));

        assertTrue(ex.getMessage().contains("Re 必须大于允收数 Ac"), "应返回校验文案：" + ex.getMessage());
        verify(planMapper, never()).insert(any(QmSamplingPlan.class));
        verify(ruleMapper, never()).insert(any(QmSamplingRule.class));
    }

    @Test
    void createSucceedsWithValidRules()
    {
        QmSamplingPlan plan = plan();
        List<QmSamplingRule> rules = Arrays.asList(
                fixedRule("R1", "1", "100", "5", 1, 0, 1),
                fixedRule("R2", "101", null, "8", 1, 0, 1));
        when(planMapper.selectCount(any())).thenReturn(0L);
        when(planMapper.insert(any(QmSamplingPlan.class))).thenAnswer(invocation ->
        {
            invocation.getArgument(0, QmSamplingPlan.class).setId(100L);
            return 1;
        });

        Long id = samplingPlanService.create(plan, rules, 88L);

        assertEquals(100L, id);
        ArgumentCaptor<QmSamplingPlan> captor = ArgumentCaptor.forClass(QmSamplingPlan.class);
        verify(planMapper, times(1)).insert(captor.capture());
        QmSamplingPlan inserted = captor.getValue();
        assertEquals(QmsStatus.PlanStatus.DRAFT, inserted.getStatus());
        assertEquals(1, inserted.getVersionNo());
        assertEquals(88L, inserted.getCreatedBy());
        verify(ruleMapper, times(2)).insert(any(QmSamplingRule.class));
    }

    @Test
    void updateRejectsInvalidRulesWithServiceException()
    {
        QmSamplingPlan exists = existingPlan(10L, QmsStatus.PlanStatus.DRAFT);
        when(planMapper.selectById(10L)).thenReturn(exists);
        QmSamplingPlan plan = plan();
        plan.setId(10L);
        List<QmSamplingRule> rules = List.of(fixedRule("R1", "1", "100", "0", 1, 0, 1));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> samplingPlanService.update(plan, rules, 88L));

        assertTrue(ex.getMessage().contains("固定样本模式必须配置大于 0 的样本数"),
                "应返回校验文案：" + ex.getMessage());
        verify(planMapper, never()).updateById(any(QmSamplingPlan.class));
        verify(ruleMapper, never()).insert(any(QmSamplingRule.class));
    }

    @Test
    void updateSucceedsWithValidRules()
    {
        QmSamplingPlan exists = existingPlan(10L, QmsStatus.PlanStatus.DRAFT);
        when(planMapper.selectById(10L)).thenReturn(exists);
        QmSamplingPlan plan = plan();
        plan.setId(10L);
        List<QmSamplingRule> rules = List.of(fixedRule("R1", "1", null, "5", 1, 0, 1));

        samplingPlanService.update(plan, rules, 88L);

        ArgumentCaptor<QmSamplingPlan> captor = ArgumentCaptor.forClass(QmSamplingPlan.class);
        verify(planMapper, times(1)).updateById(captor.capture());
        QmSamplingPlan updated = captor.getValue();
        assertEquals("SP-001", updated.getSamplingCode());
        assertEquals(1, updated.getVersionNo());
        assertEquals(QmsStatus.PlanStatus.DRAFT, updated.getStatus());
        verify(ruleMapper, times(1)).insert(any(QmSamplingRule.class));
    }

    @Test
    void publishRejectsInvalidRulesWithServiceException()
    {
        QmSamplingPlan exists = existingPlan(10L, QmsStatus.PlanStatus.DRAFT);
        when(planMapper.selectById(10L)).thenReturn(exists);
        List<QmSamplingRule> rules = Arrays.asList(
                fixedRule("R1", "1", "100", "5", 1, 0, 1),
                fixedRule("R2", "100", "200", "8", 1, 0, 1));
        when(ruleMapper.selectList(any())).thenReturn(rules);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> samplingPlanService.publish(10L, 88L));

        assertTrue(ex.getMessage().contains("批量区间重叠"), "应返回校验文案：" + ex.getMessage());
        verify(planMapper, never()).updateById(any(QmSamplingPlan.class));
    }

    @Test
    void publishSucceedsWithValidRules()
    {
        QmSamplingPlan exists = existingPlan(10L, QmsStatus.PlanStatus.DRAFT);
        when(planMapper.selectById(10L)).thenReturn(exists);
        List<QmSamplingRule> rules = List.of(fixedRule("R1", "1", null, "5", 1, 0, 1));
        when(ruleMapper.selectList(any())).thenReturn(rules);

        samplingPlanService.publish(10L, 88L);

        ArgumentCaptor<QmSamplingPlan> captor = ArgumentCaptor.forClass(QmSamplingPlan.class);
        verify(planMapper, times(1)).updateById(captor.capture());
        QmSamplingPlan published = captor.getValue();
        assertEquals(QmsStatus.PlanStatus.PUBLISHED, published.getStatus());
        assertEquals(88L, published.getPublishedBy());
        assertNotNull(published.getPublishedAt());
        assertNotNull(published.getEffectiveFrom());
    }

    private QmSamplingPlan plan()
    {
        QmSamplingPlan plan = new QmSamplingPlan();
        plan.setSamplingCode("SP-001");
        plan.setSamplingName("来料抽样方案");
        return plan;
    }

    private QmSamplingPlan existingPlan(Long id, String status)
    {
        QmSamplingPlan plan = new QmSamplingPlan();
        plan.setId(id);
        plan.setSamplingCode("SP-001");
        plan.setSamplingName("来料抽样方案");
        plan.setVersionNo(1);
        plan.setStatus(status);
        plan.setCreatedBy(5L);
        return plan;
    }

    private QmSamplingRule fixedRule(String ruleNo, String min, String max, String value,
            int minSample, int ac, int re)
    {
        QmSamplingRule rule = new QmSamplingRule();
        rule.setRuleNo(ruleNo);
        rule.setLotQtyMin(new BigDecimal(min));
        rule.setLotQtyMax(max == null ? null : new BigDecimal(max));
        rule.setSampleSizeMode(QmsStatus.SamplingMode.FIXED);
        rule.setSampleSizeValue(new BigDecimal(value));
        rule.setMinSampleQty(minSample);
        rule.setAcceptQty(ac);
        rule.setRejectQty(re);
        return rule;
    }
}
