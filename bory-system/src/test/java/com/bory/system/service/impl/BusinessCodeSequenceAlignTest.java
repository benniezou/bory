package com.bory.system.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.lang.reflect.Method;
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
import com.bory.system.mapper.CodeRuleMapper;
import com.bory.system.mapper.CodeSequenceMapper;

/**
 * N-215：MRP 采购建议号有两个写入点，引擎 A（sys_number_*）早有「按存量最大号对齐」的取号守卫
 * （BORY-12-0119），引擎 B（sys_code_sequence）没有——两条路径交替发号会撞 uk_mrp_no。
 * 本组用例钉住新入口的三条契约：前缀按规则推导且不占号、抬升只走一条只升不降的语句、
 * 规则非法时必须在对齐阶段就抛（不能退化成静默不抬），以及事务传播必须是 REQUIRES_NEW
 * （否则本方法持有的流水行锁会挡住随后走独立连接的 generate，自锁到锁超时）。
 */
class BusinessCodeSequenceAlignTest
{
    private static final String RULE = "MRP_SUGGESTION";

    /** 周期键与实现同源：业务时区的今天按 MONTH 推导 */
    private static final String PERIOD = LocalDate.now(ZoneId.of("GMT+8"))
            .format(DateTimeFormatter.ofPattern("yyyyMM"));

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
    }

    @Test
    void currentPrefixFollowsRuleFormatWithoutConsumingSequence()
    {
        when(ruleMapper.selectEnabledByRuleCode(RULE)).thenReturn(rule("MONTH", "yyyyMM", 5));

        assertEquals("MRP-" + PERIOD + "-", service.currentPrefix(RULE));
        verifyNoInteractions(sequenceMapper);
    }

    @Test
    void currentPrefixRejectsMissingOrDisabledRule()
    {
        when(ruleMapper.selectEnabledByRuleCode(RULE)).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.currentPrefix(RULE));
        assertTrue(ex.getMessage().contains("不存在或已停用"), ex.getMessage());
    }

    @Test
    void currentPrefixRejectsIllegalResetTypeInsteadOfGuessing()
    {
        when(ruleMapper.selectEnabledByRuleCode(RULE)).thenReturn(rule("WEEKLY", "yyyyMM", 5));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.currentPrefix(RULE));
        assertTrue(ex.getMessage().contains("非法"), ex.getMessage());
        verifyNoInteractions(sequenceMapper);
    }

    @Test
    void ensureMinimumRaisesCurrentPeriodFloorOnlyThroughUpsert()
    {
        when(ruleMapper.selectEnabledByRuleCode(RULE)).thenReturn(rule("MONTH", "yyyyMM", 5));

        service.ensureMinimum(RULE, 47L);

        verify(sequenceMapper).raiseSequenceToAtLeast(any(Long.class), eq(RULE), eq(PERIOD), eq(47L));
    }

    @Test
    void ensureMinimumSkipsNonPositiveFloorWithoutTouchingRuleOrSequence()
    {
        service.ensureMinimum(RULE, 0L);

        verifyNoInteractions(sequenceMapper);
        verifyNoInteractions(ruleMapper);
    }

    @Test
    void ensureMinimumRejectsIllegalResetTypeBeforeRaising()
    {
        when(ruleMapper.selectEnabledByRuleCode(RULE)).thenReturn(rule("QUARTER", "yyyyMMdd", 5));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.ensureMinimum(RULE, 47L));
        assertTrue(ex.getMessage().contains("非法"), ex.getMessage());
        verifyNoInteractions(sequenceMapper);
    }

    @Test
    void ensureMinimumRunsInItsOwnTransaction() throws Exception
    {
        Method method = BusinessCodeServiceImpl.class.getDeclaredMethod("ensureMinimum", String.class, long.class);
        Transactional transactional = method.getAnnotation(Transactional.class);

        assertTrue(transactional != null && transactional.propagation() == Propagation.REQUIRES_NEW,
                "ensureMinimum 必须与 generate 一样跑在独立事务里，否则行锁会跨连接自锁");
    }

    @Test
    void raiseStatementIsMonotonicAndMaintainsUpdateTime() throws Exception
    {
        String xml = Files.readString(Path.of("src/main/resources/mapper/system/CodeSequenceMapper.xml"));
        Matcher matcher = Pattern.compile("<insert\\s+id=\"raiseSequenceToAtLeast\"[\\s\\S]*?</insert>").matcher(xml);
        assertTrue(matcher.find(), "CodeSequenceMapper.xml 未找到语句 raiseSequenceToAtLeast");
        String sql = matcher.group().replaceAll("\\s+", " ");

        assertTrue(sql.contains("greatest(current_value, #{minimumValue})"),
                "抬升必须走 greatest：普通赋值会在流水已领先时把它倒拨回去，等于把已发出的号重新发一遍");
        assertTrue(sql.contains("update_time = sysdate()"), "自定义语句绕过 MetaObjectHandler，需自行维护 update_time");
    }

    private CodeRule rule(String resetType, String dateFormat, Integer sequenceLength)
    {
        CodeRule rule = new CodeRule();
        rule.setId(1L);
        rule.setRuleCode(RULE);
        rule.setPrefix("MRP");
        rule.setResetType(resetType);
        rule.setDateFormat(dateFormat);
        rule.setSequenceLength(sequenceLength);
        rule.setStatus("0");
        return rule;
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
