package com.bory.fms.number;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import com.bory.common.exception.ServiceException;
import com.bory.system.number.domain.SysNumberLog;
import com.bory.system.number.domain.SysNumberRule;
import com.bory.system.number.domain.SysNumberRuleSegment;
import com.bory.system.number.engine.AllocatedSequence;
import com.bory.system.number.engine.NumberCodeRenderer;
import com.bory.system.number.engine.NumberRenderContext;
import com.bory.system.number.engine.NumberRuleResolver;
import com.bory.system.number.engine.NumberSequenceAllocator;
import com.bory.system.number.engine.ResolvedNumberRule;
import com.bory.system.number.mapper.SysNumberLogMapper;
import com.bory.system.number.service.impl.BusinessNumberServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 编码中心业务日期覆盖：FMS 凭证补录历史月份时，日期片段与流水周期必须按凭证日期取。
 */
class BusinessNumberBusinessDateTest
{
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    @Mock
    private NumberRuleResolver ruleResolver;

    @Mock
    private NumberSequenceAllocator sequenceAllocator;

    @Mock
    private NumberCodeRenderer codeRenderer;

    @Mock
    private SysNumberLogMapper numberLogMapper;

    @InjectMocks
    private BusinessNumberServiceImpl service;

    @BeforeEach
    void setUp()
    {
        MockitoAnnotations.openMocks(this);
        SysNumberRule rule = new SysNumberRule();
        rule.setId(1L);
        rule.setRuleCode("FM_VOUCHER");
        rule.setBusinessType("FM_VOUCHER");
        rule.setVersion(1);
        List<SysNumberRuleSegment> segments = List.of(new SysNumberRuleSegment());
        when(ruleResolver.resolve(eq("FM_VOUCHER"), any())).thenReturn(new ResolvedNumberRule(rule, segments));
        when(sequenceAllocator.allocate(any(), anyMap(), any(LocalDate.class)))
                .thenReturn(new AllocatedSequence(1L, "00001", "FM_VOUCHER:202603", "202603"));
        when(codeRenderer.render(any(), any())).thenReturn("PV-202603-00001");
        when(numberLogMapper.insert(any(SysNumberLog.class))).thenReturn(1);
    }

    @Test
    void usesBusinessDateFromContext()
    {
        Map<String, Object> context = new HashMap<>();
        context.put("businessDate", LocalDate.of(2026, 3, 15));

        String code = service.generate("FM_VOUCHER", context);

        assertEquals("PV-202603-00001", code);
        ArgumentCaptor<LocalDate> dateCaptor = ArgumentCaptor.forClass(LocalDate.class);
        verify(sequenceAllocator).allocate(any(), anyMap(), dateCaptor.capture());
        assertEquals(LocalDate.of(2026, 3, 15), dateCaptor.getValue());
        ArgumentCaptor<NumberRenderContext> renderCaptor = ArgumentCaptor.forClass(NumberRenderContext.class);
        verify(codeRenderer).render(any(), renderCaptor.capture());
        assertEquals(LocalDate.of(2026, 3, 15), renderCaptor.getValue().getBusinessDate());
    }

    @Test
    void acceptsIsoDateText()
    {
        Map<String, Object> context = new HashMap<>();
        context.put("businessDate", "2026-02-01");

        service.generate("FM_VOUCHER", context);

        ArgumentCaptor<LocalDate> dateCaptor = ArgumentCaptor.forClass(LocalDate.class);
        verify(sequenceAllocator).allocate(any(), anyMap(), dateCaptor.capture());
        assertEquals(LocalDate.of(2026, 2, 1), dateCaptor.getValue());
    }

    @Test
    void defaultsToTodayWhenMissing()
    {
        service.generate("FM_VOUCHER", new HashMap<>());

        ArgumentCaptor<LocalDate> dateCaptor = ArgumentCaptor.forClass(LocalDate.class);
        verify(sequenceAllocator).allocate(any(), anyMap(), dateCaptor.capture());
        assertEquals(LocalDate.now(BUSINESS_ZONE), dateCaptor.getValue());
    }

    @Test
    void rejectsIllegalDateText()
    {
        Map<String, Object> context = new HashMap<>();
        context.put("businessDate", "2026/02/01");

        ServiceException exception = assertThrows(ServiceException.class,
                () -> service.generate("FM_VOUCHER", context));
        org.junit.jupiter.api.Assertions.assertTrue(exception.getMessage().contains("格式非法"));
    }

    @Test
    void previewUsesBusinessDateToo()
    {
        SysNumberRule rule = new SysNumberRule();
        rule.setId(1L);
        rule.setRuleCode("FM_VOUCHER");
        when(sequenceAllocator.previewNext(any(), anyMap(), any(LocalDate.class)))
                .thenReturn(new AllocatedSequence(2L, "00002", "FM_VOUCHER:202601", "202601"));
        when(codeRenderer.render(any(), any())).thenReturn("PV-202601-00002");
        Map<String, Object> context = new HashMap<>();
        context.put("businessDate", LocalDate.of(2026, 1, 31));

        service.previewDraft(rule, List.of(new SysNumberRuleSegment()), context);

        ArgumentCaptor<LocalDate> dateCaptor = ArgumentCaptor.forClass(LocalDate.class);
        verify(sequenceAllocator).previewNext(any(), anyMap(), dateCaptor.capture());
        assertEquals(LocalDate.of(2026, 1, 31), dateCaptor.getValue());
    }
}
