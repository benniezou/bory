package com.bory.fms.number;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import com.bory.system.number.domain.NumberLog;
import com.bory.system.number.domain.NumberRule;
import com.bory.system.number.domain.NumberRuleSegment;
import com.bory.system.number.engine.NumberCodeRenderer;
import com.bory.system.number.engine.NumberRuleResolver;
import com.bory.system.number.engine.NumberSequenceAllocator;
import com.bory.system.number.engine.ResolvedNumberRule;
import com.bory.system.number.mapper.NumberLogMapper;
import com.bory.system.number.service.impl.BusinessNumberServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 流水下界抬升：存量单号高于序列时，按业务类型解析规则并以业务日期定位周期。
 */
class BusinessNumberEnsureMinimumTest
{
    @Mock
    private NumberRuleResolver ruleResolver;

    @Mock
    private NumberSequenceAllocator sequenceAllocator;

    @Mock
    private NumberCodeRenderer codeRenderer;

    @Mock
    private NumberLogMapper numberLogMapper;

    @InjectMocks
    private BusinessNumberServiceImpl service;

    private NumberRule rule;

    @BeforeEach
    void setUp()
    {
        MockitoAnnotations.openMocks(this);
        rule = new NumberRule();
        rule.setId(1L);
        rule.setRuleCode("PRODUCTION_ORDER");
        rule.setBusinessType("PRODUCTION_ORDER");
        rule.setVersion(1);
        when(ruleResolver.resolve(eq("PRODUCTION_ORDER"), anyMap()))
                .thenReturn(new ResolvedNumberRule(rule, List.<NumberRuleSegment>of()));
    }

    @Test
    void raisesSequenceWithResolvedRuleAndBusinessDate()
    {
        Map<String, Object> context = new HashMap<>();
        context.put("businessDate", "2026-12-12");

        service.ensureMinimum("PRODUCTION_ORDER", context, 41L);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, Object>> contextCaptor = ArgumentCaptor.forClass(Map.class);
        ArgumentCaptor<LocalDate> dateCaptor = ArgumentCaptor.forClass(LocalDate.class);
        verify(sequenceAllocator).ensureMinimum(eq(rule), contextCaptor.capture(),
                dateCaptor.capture(), eq(41L));
        assertEquals(LocalDate.of(2026, 12, 12), dateCaptor.getValue());
        assertNotNull(contextCaptor.getValue());
        verify(numberLogMapper, never()).insert(any(NumberLog.class));
    }

    @Test
    void ignoresNonPositiveMinimum()
    {
        service.ensureMinimum("PRODUCTION_ORDER", new HashMap<>(), 0L);

        verifyNoInteractions(ruleResolver);
        verify(sequenceAllocator, never()).ensureMinimum(any(), anyMap(), any(LocalDate.class), anyLong());
    }
}
