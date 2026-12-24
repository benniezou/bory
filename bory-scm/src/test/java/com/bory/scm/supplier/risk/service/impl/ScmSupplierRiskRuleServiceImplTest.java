package com.bory.scm.supplier.risk.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import com.bory.scm.supplier.risk.domain.ScmSupplierRiskHardTriggerRule;
import com.bory.scm.supplier.risk.domain.ScmSupplierRiskRule;
import com.bory.scm.supplier.risk.domain.ScmSupplierRiskRuleItem;
import com.bory.scm.supplier.risk.dto.ScmSupplierRiskDtos.HardTriggerCreateRequest;
import com.bory.scm.supplier.risk.dto.ScmSupplierRiskDtos.RuleCreateRequest;
import com.bory.scm.supplier.risk.dto.ScmSupplierRiskDtos.RuleItemInput;
import com.bory.scm.supplier.risk.mapper.ScmSupplierRiskHardTriggerRuleMapper;
import com.bory.scm.supplier.risk.mapper.ScmSupplierRiskRuleItemMapper;
import com.bory.scm.supplier.risk.mapper.ScmSupplierRiskRuleMapper;
import com.bory.scm.supplier.risk.vo.ScmSupplierRiskVOs.HardTriggerRuleVO;
import com.bory.scm.supplier.risk.vo.ScmSupplierRiskVOs.RuleDetailVO;

class ScmSupplierRiskRuleServiceImplTest
{
    private ScmSupplierRiskRuleMapper ruleMapper;
    private ScmSupplierRiskRuleItemMapper itemMapper;
    private ScmSupplierRiskHardTriggerRuleMapper triggerMapper;
    private ScmSupplierRiskRuleServiceImpl service;

    @BeforeEach
    void setUp()
    {
        initTableInfo(ScmSupplierRiskRule.class);
        initTableInfo(ScmSupplierRiskRuleItem.class);
        initTableInfo(ScmSupplierRiskHardTriggerRule.class);
        ruleMapper = mock(ScmSupplierRiskRuleMapper.class);
        itemMapper = mock(ScmSupplierRiskRuleItemMapper.class);
        triggerMapper = mock(ScmSupplierRiskHardTriggerRuleMapper.class);
        when(ruleMapper.insert(any(ScmSupplierRiskRule.class))).thenReturn(1);
        when(ruleMapper.updateById(any(ScmSupplierRiskRule.class))).thenReturn(1);
        when(itemMapper.insert(any(ScmSupplierRiskRuleItem.class))).thenReturn(1);
        when(triggerMapper.insert(any(ScmSupplierRiskHardTriggerRule.class))).thenReturn(1);
        when(triggerMapper.updateById(any(ScmSupplierRiskHardTriggerRule.class))).thenReturn(1);
        service = new ScmSupplierRiskRuleServiceImpl(ruleMapper, itemMapper, triggerMapper);
    }

    private static void initTableInfo(Class<?> type)
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, type);
    }

    private static RuleItemInput item(String dimension, String metric, String weight)
    {
        return new RuleItemInput(dimension, metric, metric + "名称", new BigDecimal(weight), "SCORE", null,
                "QMS", null, "REVIEW_REQUIRED", 1, null);
    }

    private static RuleCreateRequest request(List<RuleItemInput> items)
    {
        return new RuleCreateRequest("supplier_risk_default", "供应商风险规则", "SUPPLIER",
                LocalDateTime.of(2026, 12, 23, 8, 0), null, null, null, null, null, items);
    }

    @Test
    void createRulePersistsDraftVersionWithDefaultThresholdsAndItems()
    {
        when(ruleMapper.selectMaxVersionNo("SUPPLIER_RISK_DEFAULT")).thenReturn(1);
        RuleDetailVO result = service.createRule(request(List.of(
                item("COMPLIANCE", "COMPLIANCE_SCORE", "0.40"),
                item("QUALITY", "QUALITY_SCORE", "0.60"))), 9L);

        ArgumentCaptor<ScmSupplierRiskRule> ruleCap = ArgumentCaptor.forClass(ScmSupplierRiskRule.class);
        verify(ruleMapper).insert(ruleCap.capture());
        ScmSupplierRiskRule rule = ruleCap.getValue();
        assertNotNull(rule.getId());
        assertEquals("SUPPLIER_RISK_DEFAULT", rule.getRuleCode());
        assertEquals(2, rule.getVersionNo());
        assertEquals("SUPPLIER", rule.getAssessmentScope());
        assertEquals(0, new BigDecimal("24").compareTo(rule.getLowMaxScore()));
        assertEquals(0, new BigDecimal("49").compareTo(rule.getMediumMaxScore()));
        assertEquals(0, new BigDecimal("74").compareTo(rule.getHighMaxScore()));
        assertEquals(0, new BigDecimal("75").compareTo(rule.getCriticalMinScore()));
        assertEquals("DRAFT", rule.getRuleStatus());
        assertNotNull(rule.getCreatedAt());

        ArgumentCaptor<ScmSupplierRiskRuleItem> itemCap = ArgumentCaptor.forClass(ScmSupplierRiskRuleItem.class);
        verify(itemMapper, org.mockito.Mockito.times(2)).insert(itemCap.capture());
        assertEquals(rule.getId(), itemCap.getAllValues().get(0).getRuleId());
        assertEquals("COMPLIANCE", itemCap.getAllValues().get(0).getDimensionCode());
        assertEquals(1, itemCap.getAllValues().get(0).getSortOrder());
        assertEquals(2, itemCap.getAllValues().get(1).getSortOrder());
        assertEquals("DRAFT", result.rule().ruleStatus());
        assertEquals(2, result.items().size());
    }

    @Test
    void createRuleRejectsInvalidWeightsThresholdsAndDuplicateMetrics()
    {
        ServiceException weight = assertThrows(ServiceException.class,
                () -> service.createRule(request(List.of(item("QUALITY", "Q1", "0.50"))), 9L));
        assertEquals("指标权重合计必须等于1", weight.getMessage());

        RuleCreateRequest badThreshold = new RuleCreateRequest("RULE", "规则", "SUPPLIER",
                LocalDateTime.now(), null, new BigDecimal("30"), new BigDecimal("20"), new BigDecimal("70"),
                new BigDecimal("80"), List.of(item("QUALITY", "Q1", "1")));
        ServiceException threshold = assertThrows(ServiceException.class,
                () -> service.createRule(badThreshold, 9L));
        assertEquals("评分区间配置不合法", threshold.getMessage());

        RuleCreateRequest duplicate = new RuleCreateRequest("RULE", "规则", "SUPPLIER",
                LocalDateTime.now(), null, null, null, null, null,
                List.of(item("QUALITY", "Q1", "0.50"), item("QUALITY", "Q1", "0.50")));
        ServiceException dup = assertThrows(ServiceException.class,
                () -> service.createRule(duplicate, 9L));
        assertEquals("同一规则内指标不能重复：QUALITY/Q1", dup.getMessage());
    }

    @Test
    void activateRuleSupersedesPreviousActiveVersion()
    {
        ScmSupplierRiskRule draft = new ScmSupplierRiskRule();
        draft.setId(30L);
        draft.setRuleCode("RISK_RULE");
        draft.setRuleName("规则");
        draft.setVersionNo(2);
        draft.setAssessmentScope("SUPPLIER");
        draft.setEffectiveAt(LocalDateTime.now().minusDays(1));
        draft.setLowMaxScore(new BigDecimal("24"));
        draft.setMediumMaxScore(new BigDecimal("49"));
        draft.setHighMaxScore(new BigDecimal("74"));
        draft.setCriticalMinScore(new BigDecimal("75"));
        draft.setRuleStatus("DRAFT");
        draft.setCreatedAt(LocalDateTime.now().minusDays(1));

        ScmSupplierRiskRule old = new ScmSupplierRiskRule();
        old.setId(20L);
        old.setRuleCode("RISK_RULE");
        old.setVersionNo(1);
        old.setRuleStatus("ACTIVE");

        when(ruleMapper.selectByIdForUpdate(30L)).thenReturn(draft);
        when(ruleMapper.selectActiveByCodeForUpdate("RISK_RULE")).thenReturn(List.of(old));

        service.activateRule(30L, 9L);

        assertEquals("ACTIVE", draft.getRuleStatus());
        assertEquals("SUPERSEDED", old.getRuleStatus());
        verify(ruleMapper).updateById(old);
        verify(ruleMapper).updateById(draft);
    }

    @Test
    void activateAlreadyActiveRuleIsRejected()
    {
        ScmSupplierRiskRule active = new ScmSupplierRiskRule();
        active.setId(30L);
        active.setRuleStatus("ACTIVE");
        when(ruleMapper.selectByIdForUpdate(30L)).thenReturn(active);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.activateRule(30L, 9L));
        assertEquals("仅草稿状态的风险规则允许启用", ex.getMessage());
    }

    @Test
    void createAndActivateHardTriggerRuleValidatesConditionJsonAndSupersedesVersion()
    {
        ServiceException badJson = assertThrows(ServiceException.class,
                () -> service.createHardTrigger(new HardTriggerCreateRequest("TRG", "触发", "SUPPLIER",
                        "FRAUD", "not-json", "CRITICAL", "BLOCK_NEW_PURCHASE", 1, 1), 9L));
        assertEquals("触发条件必须是合法JSON对象", badJson.getMessage());

        when(triggerMapper.selectMaxVersionNo("FRAUD_TRIGGER")).thenReturn(1);
        HardTriggerRuleVO created = service.createHardTrigger(new HardTriggerCreateRequest(
                "fraud_trigger", "欺诈触发", "SUPPLIER", "FRAUD", "{\"eventLevels\":[\"CRITICAL\"]}",
                "CRITICAL", "BLOCK_NEW_PURCHASE", 1, 1), 9L);
        assertEquals("DRAFT", created.ruleStatus());
        assertEquals(2, created.versionNo());

        ScmSupplierRiskHardTriggerRule draft = new ScmSupplierRiskHardTriggerRule();
        draft.setId(50L);
        draft.setTriggerCode("FRAUD_TRIGGER");
        draft.setVersionNo(2);
        draft.setRuleStatus("DRAFT");
        draft.setCreatedAt(LocalDateTime.now());
        ScmSupplierRiskHardTriggerRule old = new ScmSupplierRiskHardTriggerRule();
        old.setId(40L);
        old.setTriggerCode("FRAUD_TRIGGER");
        old.setVersionNo(1);
        old.setRuleStatus("ACTIVE");
        when(triggerMapper.selectByIdForUpdate(50L)).thenReturn(draft);
        when(triggerMapper.selectActiveByCodeForUpdate("FRAUD_TRIGGER")).thenReturn(List.of(old));
        service.activateHardTrigger(50L, 9L);
        assertEquals("ACTIVE", draft.getRuleStatus());
        assertEquals("SUPERSEDED", old.getRuleStatus());
    }
}
