package com.bory.system.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.bory.common.exception.ServiceException;
import com.bory.system.domain.CodeRule;
import com.bory.system.domain.CodeSequence;
import com.bory.system.mapper.CodeRuleMapper;
import com.bory.system.mapper.CodeSequenceMapper;

/**
 * N-220：引擎 B 的 generate 链路此前零直接锚点，三道路径守卫只靠代码审阅保障。
 * 本组用例钉住「锁后行不可用就抛」「日期段粒度不得粗于重置周期」「位数用满即停」
 * 「周期键只由 reset_type 决定」四条既有守卫，外加一处惯例补齐——回写影响 0 行必须抛，
 * 不能把号当成已发出去。
 */
class BusinessCodeGenerateGuardTest
{
    private static final String RULE = "MAT";

    private static final String MONTH_PERIOD = LocalDate.now(ZoneId.of("GMT+8"))
            .format(DateTimeFormatter.ofPattern("yyyyMM"));

    private static final String DAY_PERIOD = LocalDate.now(ZoneId.of("GMT+8"))
            .format(DateTimeFormatter.ofPattern("yyyyMMdd"));

    private BusinessCodeServiceImpl service;

    private CodeRuleMapper ruleMapper;

    private CodeSequenceMapper sequenceMapper;

    @BeforeEach
    void setUp() throws Exception
    {
        service = new BusinessCodeServiceImpl();
        ruleMapper = mock(CodeRuleMapper.class);
        sequenceMapper = mock(CodeSequenceMapper.class);
        inject("baseMapper", ruleMapper);
        inject("sequenceMapper", sequenceMapper);
        inject("businessTimeZone", "GMT+8");
        // 未打桩的 int 返回值是 0，会让「回写影响行数」断言把所有正常路径一起打红
        when(sequenceMapper.updateSequenceValue(anyLong(), anyLong())).thenReturn(1);
    }

    @Test
    void generateIssuesNextSerialOfLockedRow()
    {
        when(ruleMapper.selectEnabledByRuleCode(RULE)).thenReturn(rule("MONTH", "yyyyMM", 5));
        when(sequenceMapper.selectSequenceForUpdate(RULE, MONTH_PERIOD)).thenReturn(row(900L, 7L));

        assertEquals("MAT-" + MONTH_PERIOD + "-00008", service.generate(RULE));

        verify(sequenceMapper).insertOrLockSequence(any(Long.class), eq(RULE), eq(MONTH_PERIOD));
        verify(sequenceMapper).updateSequenceValue(900L, 8L);
    }

    @Test
    void generateFailsLoudWhenWriteBackTouchesNoRow()
    {
        when(ruleMapper.selectEnabledByRuleCode(RULE)).thenReturn(rule("MONTH", "yyyyMM", 5));
        when(sequenceMapper.selectSequenceForUpdate(RULE, MONTH_PERIOD)).thenReturn(row(900L, 7L));
        when(sequenceMapper.updateSequenceValue(anyLong(), anyLong())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.generate(RULE));
        assertTrue(ex.getMessage().contains("回写"), ex.getMessage());
    }

    @Test
    void generateRejectsMissingSequenceRowAfterLock()
    {
        when(ruleMapper.selectEnabledByRuleCode(RULE)).thenReturn(rule("MONTH", "yyyyMM", 5));
        when(sequenceMapper.selectSequenceForUpdate(RULE, MONTH_PERIOD)).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.generate(RULE));
        assertTrue(ex.getMessage().contains("流水行不可用"), ex.getMessage());
        verify(sequenceMapper, never()).updateSequenceValue(anyLong(), anyLong());
    }

    @Test
    void generateRejectsNullCurrentValueOnLockedRow()
    {
        when(ruleMapper.selectEnabledByRuleCode(RULE)).thenReturn(rule("MONTH", "yyyyMM", 5));
        when(sequenceMapper.selectSequenceForUpdate(RULE, MONTH_PERIOD)).thenReturn(row(900L, null));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.generate(RULE));
        assertTrue(ex.getMessage().contains("流水行不可用"), ex.getMessage());
        verify(sequenceMapper, never()).updateSequenceValue(anyLong(), anyLong());
    }

    @Test
    void generateRejectsDateFormatCoarserThanResetPeriod()
    {
        when(ruleMapper.selectEnabledByRuleCode(RULE)).thenReturn(rule("MONTH", "yyyy", 5));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.generate(RULE));
        assertTrue(ex.getMessage().contains("粒度粗于重置周期"), ex.getMessage());
        verifyNoSequenceAccess();
    }

    @Test
    void generateStopsWhenSerialExhaustsConfiguredLength()
    {
        when(ruleMapper.selectEnabledByRuleCode(RULE)).thenReturn(rule("MONTH", "yyyyMM", 1));
        when(sequenceMapper.selectSequenceForUpdate(RULE, MONTH_PERIOD)).thenReturn(row(900L, 9L));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.generate(RULE));
        assertTrue(ex.getMessage().contains("已用满"), ex.getMessage());
        verify(sequenceMapper, never()).updateSequenceValue(anyLong(), anyLong());
    }

    @Test
    void generateLocksPeriodRowFromResetTypeNotDateFormat()
    {
        // 按月重置 + 按天打印：锁的是月行，号上打的是日段（:186-188 的口径，两个周期键混用会锁错行）
        when(ruleMapper.selectEnabledByRuleCode(RULE)).thenReturn(rule("MONTH", "yyyyMMdd", 5));
        when(sequenceMapper.selectSequenceForUpdate(RULE, MONTH_PERIOD)).thenReturn(row(910L, 41L));

        String code = service.generate(RULE);

        assertTrue(code.startsWith("MAT-" + DAY_PERIOD + "-00042"), code);
        verify(sequenceMapper).insertOrLockSequence(any(Long.class), eq(RULE), eq(MONTH_PERIOD));
        verify(sequenceMapper).updateSequenceValue(910L, 42L);
    }

    @Test
    void generateNeverRuleUsesSingleAllRowAndNoDatePart()
    {
        when(ruleMapper.selectEnabledByRuleCode(RULE)).thenReturn(rule("NEVER", "", 4));
        when(sequenceMapper.selectSequenceForUpdate(RULE, "ALL")).thenReturn(row(920L, 0L));

        assertEquals("MAT0001", service.generate(RULE));

        verify(sequenceMapper).insertOrLockSequence(any(Long.class), eq(RULE), eq("ALL"));
    }

    @Test
    void generateRejectsIllegalSequenceLengthBeforeLocking()
    {
        when(ruleMapper.selectEnabledByRuleCode(RULE)).thenReturn(rule("MONTH", "yyyyMM", 0));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.generate(RULE));
        assertTrue(ex.getMessage().contains("流水位数"), ex.getMessage());
        verifyNoSequenceAccess();
    }

    @Test
    void generateRejectsIllegalResetTypeBeforeTouchingSequence()
    {
        when(ruleMapper.selectEnabledByRuleCode(RULE)).thenReturn(rule("WEEK", "yyyyMMdd", 5));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.generate(RULE));
        assertTrue(ex.getMessage().contains("非法"), ex.getMessage());
        verifyNoSequenceAccess();
    }

    @Test
    void generateRunsInItsOwnTransaction() throws Exception
    {
        Method method = BusinessCodeServiceImpl.class.getDeclaredMethod("generate", String.class);
        Transactional transactional = method.getAnnotation(Transactional.class);

        assertTrue(transactional != null && transactional.propagation() == Propagation.REQUIRES_NEW,
                "发号必须独立事务：FOR UPDATE 的行锁只持到发号事务提交，落在业务事务里等于随外层排队");
    }

    @Test
    void threeStatementKeepLockAndRowScopedWriteBack() throws Exception
    {
        String xml = Files.readString(Path.of("src/main/resources/mapper/system/CodeSequenceMapper.xml"));

        String init = statement(xml, "insertOrLockSequence");
        assertTrue(init.endsWith("on duplicate key update current_value = current_value </insert>"),
                "并发首取必须用 upsert 直接取排他锁且保持已有值；insert ignore 只取共享锁，随后的 for update 会 S→X 死锁，"
                        + "右侧若加运算或改用 values() 会在已有行上改写流水（N-230）");
        assertFalse(init.toLowerCase().contains("insert ignore"),
                "insert ignore 命中重复键只取共享锁，不能与 for update 组合（N-230）");
        String lock = statement(xml, "selectSequenceForUpdate");
        assertTrue(lock.contains("rule_code = #{ruleCode}") && lock.contains("period_key = #{periodKey}"),
                "锁粒度必须是 (rule_code, period_key) 一行，否则跨周期互相阻塞");
        assertTrue(lock.contains("for update"), "锁行语句去掉 for update 等于没锁，两个事务会读到同一个 current_value");
        String writeBack = statement(xml, "updateSequenceValue");
        assertTrue(writeBack.contains("where id = #{id}"), "回写必须按上一步锁到的行主键，按 rule_code 回写会改到别的周期行");
        assertTrue(writeBack.contains("update_time = sysdate()"), "自定义语句绕过 MetaObjectHandler，需自行维护 update_time");
    }

    private void verifyNoSequenceAccess()
    {
        verify(sequenceMapper, never()).insertOrLockSequence(any(), any(), any());
        verify(sequenceMapper, never()).selectSequenceForUpdate(any(), any());
    }

    private String statement(String xml, String id)
    {
        Matcher matcher = Pattern.compile("<(insert|update|select)\\s+id=\"" + id + "\"[\\s\\S]*?</\\1>").matcher(xml);
        assertTrue(matcher.find(), "CodeSequenceMapper.xml 未找到语句 " + id);
        return matcher.group().replaceAll("\\s+", " ");
    }

    private CodeRule rule(String resetType, String dateFormat, Integer sequenceLength)
    {
        CodeRule rule = new CodeRule();
        rule.setId(1L);
        rule.setRuleCode(RULE);
        rule.setPrefix("MAT");
        rule.setResetType(resetType);
        rule.setDateFormat(dateFormat);
        rule.setSequenceLength(sequenceLength);
        rule.setStatus("0");
        return rule;
    }

    private CodeSequence row(Long id, Long currentValue)
    {
        CodeSequence row = new CodeSequence();
        row.setId(id);
        row.setRuleCode(RULE);
        row.setCurrentValue(currentValue);
        return row;
    }

    /** baseMapper 声明在 MyBatis-Plus 的父类里，按字段名沿继承链注入 */
    private void inject(String field, Object value) throws Exception
    {
        for (Class<?> type = service.getClass(); type != null; type = type.getSuperclass())
        {
            try
            {
                Field target = type.getDeclaredField(field);
                target.setAccessible(true);
                target.set(service, value);
                return;
            }
            catch (NoSuchFieldException ignored)
            {
                // 继续向父类查找
            }
        }
        throw new NoSuchFieldException(field);
    }
}
