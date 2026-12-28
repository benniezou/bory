package com.bory.system.number.service.impl;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Date;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.bory.common.exception.ServiceException;
import com.bory.system.number.domain.NumberRule;
import com.bory.system.number.domain.NumberRuleSegment;
import com.bory.system.number.dto.NumberRuleDesign;
import com.bory.system.number.engine.NumberConditionEvaluator;
import com.bory.system.number.engine.NumberFieldCatalog;
import com.bory.system.number.mapper.NumberRuleMapper;

/**
 * N-218：发布期条件重叠检测此前按 `String.valueOf(value)` 逐字比文本，而运行时匹配走的是
 * 「任一侧是数字就按数值比」（N-209）。两条规则写 1000 与 1000.00 在发布期判不重叠、
 * 在运行时判同一批单据，同优先级并列入库后谁命中取决于片段顺序，属静默重号。
 * 本组用例把归一口径钉回同一处实现，并保住「带前导零的编号按原文」这条反向断言。
 */
class NumberRulePublishConflictNormalizeTest
{
    private static final String BUSINESS_TYPE = "PURCHASE_ORDER";

    private NumberRuleServiceImpl service;

    private NumberRuleMapper ruleMapper;

    @BeforeEach
    void setUp() throws Exception
    {
        service = new NumberRuleServiceImpl();
        ruleMapper = mock(NumberRuleMapper.class);
        NumberFieldCatalog catalog = mock(NumberFieldCatalog.class);
        when(catalog.contains(any(), any())).thenReturn(true);
        inject("ruleMapper", ruleMapper);
        inject("fieldCatalog", catalog);
        inject("conditionEvaluator", new NumberConditionEvaluator());
    }

    @Test
    void numberFormAndDecimalTextOfSameValueConflict()
    {
        stubEnabled("SEQ_OLD", 10, condition("amount", "1000.00"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.validateRule(design("SEQ_NEW", 10, condition("amount", "1000"))));
        assertTrue(ex.getMessage().contains("SEQ_OLD"), ex.getMessage());
    }

    @Test
    void trailingZeroVariantsConflict()
    {
        stubEnabled("SEQ_OLD", 7, condition("amount", "1.0"));

        assertThrows(ServiceException.class,
                () -> service.validateRule(design("SEQ_NEW", 7, condition("amount", "1.00"))));
    }

    @Test
    void caseAndWhitespaceOnlyDifferenceStillConflicts()
    {
        stubEnabled("SEQ_OLD", 10, condition("sourceType", "\" RAW \""));

        assertThrows(ServiceException.class,
                () -> service.validateRule(design("SEQ_NEW", 10, condition("sourceType", "\"raw\""))));
    }

    @Test
    void leadingZeroCodeStaysDistinctFromPlainNumber()
    {
        stubEnabled("SEQ_OLD", 10, condition("serial", "\"007\""));

        assertDoesNotThrow(() -> service.validateRule(design("SEQ_NEW", 10, condition("serial", "\"7\""))),
                "带前导零的编号按原文比，发布期不能把它和 7 判成同一个条件（与运行时的反向断言同源）");
    }

    @Test
    void differentFieldOrDifferentPriorityIsNotAConflict()
    {
        when(ruleMapper.selectEnabledByBusinessType(eq(BUSINESS_TYPE), any(Date.class))).thenReturn(List.of(
                oldRule("SEQ_OTHER_FIELD", 10, condition("grade", "1")),
                oldRule("SEQ_OTHER_PRIORITY", 20, condition("amount", "1"))));

        assertDoesNotThrow(() -> service.validateRule(design("SEQ_NEW", 10, condition("amount", "1"))));
    }

    @Test
    void sameRuleCodeIsNotItsOwnConflict()
    {
        stubEnabled("SEQ_NEW", 10, condition("amount", "1000"));

        assertDoesNotThrow(() -> service.validateRule(design("SEQ_NEW", 10, condition("amount", "1000.00"))));
    }

    @Test
    void publishSideReusesTheEvaluatorsSingleNormalizer() throws Exception
    {
        String impl = Files.readString(Path.of("src/main/java/com/bory/system/number/service/impl/NumberRuleServiceImpl.java"));
        String matcher = Files.readString(Path.of("src/main/java/com/bory/system/number/engine/NumberConditionEvaluator.java"));

        assertTrue(impl.contains("NumberConditionEvaluator.canonicalValue("),
                "发布期归一必须复用引擎侧的单一实现，不能在规则服务里再抄一套数值比较");
        assertFalse(impl.contains("String.valueOf(condition.getValue())"),
                "逐字比文本会漏掉 1000 与 1000.00 这类等价条件，正是 N-218 的成因");
        assertTrue(matcher.contains("public static String canonicalValue("),
                "归一实现的归属地是 NumberConditionEvaluator，matches 与发布检测共用同一处");
    }

    private void stubEnabled(String ruleCode, Integer priority, String conditionJson)
    {
        when(ruleMapper.selectEnabledByBusinessType(eq(BUSINESS_TYPE), any(Date.class)))
                .thenReturn(List.of(oldRule(ruleCode, priority, conditionJson)));
    }

    private String condition(String field, String valueJson)
    {
        return "{\"operator\":\"AND\",\"conditions\":[{\"field\":\"" + field
                + "\",\"operator\":\"EQ\",\"value\":" + valueJson + "}]}";
    }

    private NumberRule oldRule(String ruleCode, Integer priority, String conditionJson)
    {
        return rule(ruleCode, priority, conditionJson);
    }

    private NumberRule rule(String ruleCode, Integer priority, String conditionJson)
    {
        NumberRule rule = new NumberRule();
        rule.setRuleCode(ruleCode);
        rule.setRuleName(ruleCode + " 规则");
        rule.setBusinessType(BUSINESS_TYPE);
        rule.setPriority(priority);
        rule.setConditionConfig(conditionJson);
        rule.setResetType("NEVER");
        rule.setSequenceScope("GLOBAL");
        return rule;
    }

    /** 一条最小可发布设计：固定文本 + 流水，除条件外其余校验必须全过，红态才只可能来自重叠检测 */
    private NumberRuleDesign design(String ruleCode, Integer priority, String conditionJson)
    {
        NumberRuleDesign design = new NumberRuleDesign();
        design.setRule(rule(ruleCode, priority, conditionJson));
        design.setSegments(List.of(segment("PREFIX", "FIXED", "前缀", "PO", 1),
                segment("SEQ", "SEQUENCE", "流水", null, 2)));
        return design;
    }

    private NumberRuleSegment segment(String code, String type, String name, String value, int order)
    {
        NumberRuleSegment segment = new NumberRuleSegment();
        segment.setSegmentCode(code);
        segment.setSegmentType(type);
        segment.setSegmentName(name);
        segment.setSegmentValue(value);
        segment.setSegmentOrder(order);
        return segment;
    }

    private void inject(String field, Object value) throws Exception
    {
        Field target = NumberRuleServiceImpl.class.getDeclaredField(field);
        target.setAccessible(true);
        target.set(service, value);
    }
}
