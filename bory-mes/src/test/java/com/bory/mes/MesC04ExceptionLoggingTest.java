package com.bory.mes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.bory.eam.mold.service.impl.MoldLifeServiceImpl;
import com.bory.eam.mold.service.impl.MoldServiceImpl;
import com.bory.eam.mold.service.impl.MoldStateServiceImpl;
import com.bory.eam.mold.service.impl.MoldUsageServiceImpl;
import com.bory.mes.production.domain.ProdInspPlan;
import com.bory.mes.production.mapper.ProdInspPlanMapper;
import com.bory.mes.production.mapper.ProdInspTaskItemMapper;
import com.bory.mes.production.mapper.ProdInspTaskMapper;
import com.bory.mes.production.service.impl.ProdInspScheduleServiceImpl;
import com.bory.mes.production.service.insp.ProdInspScheduleRules;
import com.bory.qms.inspection.domain.InspectionPlan;
import com.bory.qms.inspection.domain.InspectionPlanItem;
import com.bory.qms.inspection.mapper.InspectionPlanItemMapper;
import com.bory.qms.inspection.mapper.InspectionPlanMapper;
import com.bory.system.service.IBusinessCodeService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * C-04 切片的 bory-mes 测试：模具操作人回退与巡检排程并发幂等异常保留上下文和堆栈。
 */
class MesC04ExceptionLoggingTest
{
    @BeforeEach
    void clearSecurityContext()
    {
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void restoreSecurityContext()
    {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("模具寿命操作人回退：日志含上下文与异常堆栈")
    void moldLifeOperatorFallbackLogsThrowable() throws Exception
    {
        ListAppender<ILoggingEvent> appender = attach(MoldLifeServiceImpl.class);
        Object result;
        try
        {
            result = invokeCurrentUserId(MoldLifeServiceImpl.class);
        }
        finally
        {
            detach(MoldLifeServiceImpl.class, appender);
        }

        assertNull(result);
        ILoggingEvent event = find(appender.list, "模具寿命操作人ID按空值继续");
        assertNotNull(event);
        assertNotNull(event.getThrowableProxy(), "日志应携带原始异常堆栈");
    }

    @Test
    @DisplayName("模具使用操作人回退：日志含上下文与异常堆栈")
    void moldUsageOperatorFallbackLogsThrowable() throws Exception
    {
        ListAppender<ILoggingEvent> appender = attach(MoldUsageServiceImpl.class);
        Object result;
        try
        {
            result = invokeCurrentUserId(MoldUsageServiceImpl.class);
        }
        finally
        {
            detach(MoldUsageServiceImpl.class, appender);
        }

        assertNull(result);
        ILoggingEvent event = find(appender.list, "模具使用操作人ID按空值继续");
        assertNotNull(event);
        assertNotNull(event.getThrowableProxy(), "日志应携带原始异常堆栈");
    }

    @Test
    @DisplayName("模具主档操作人回退：日志含上下文与异常堆栈")
    void moldMasterOperatorFallbackLogsThrowable() throws Exception
    {
        ListAppender<ILoggingEvent> appender = attach(MoldServiceImpl.class);
        Object result;
        try
        {
            result = invokeCurrentUserId(MoldServiceImpl.class);
        }
        finally
        {
            detach(MoldServiceImpl.class, appender);
        }

        assertNull(result);
        ILoggingEvent event = find(appender.list, "模具主档操作人ID按空值继续");
        assertNotNull(event);
        assertNotNull(event.getThrowableProxy(), "日志应携带原始异常堆栈");
    }

    @Test
    @DisplayName("模具状态操作人回退：日志含上下文与异常堆栈")
    void moldStateOperatorFallbackLogsThrowable() throws Exception
    {
        ListAppender<ILoggingEvent> appender = attach(MoldStateServiceImpl.class);
        Object result;
        try
        {
            result = invokeCurrentUserId(MoldStateServiceImpl.class);
        }
        finally
        {
            detach(MoldStateServiceImpl.class, appender);
        }

        assertNull(result);
        ILoggingEvent event = find(appender.list, "模具状态操作人ID按空值继续");
        assertNotNull(event);
        assertNotNull(event.getThrowableProxy(), "日志应携带原始异常堆栈");
    }

    @Test
    @DisplayName("巡检排程并发命中唯一索引：继续跳过并记录 debug 异常堆栈")
    void inspScheduleDuplicateKeyLogsContextAndThrowable() throws Exception
    {
        ProdInspScheduleServiceImpl service = new ProdInspScheduleServiceImpl();
        ProdInspPlanMapper planMapper = mock(ProdInspPlanMapper.class);
        ProdInspTaskMapper taskMapper = mock(ProdInspTaskMapper.class);
        ProdInspTaskItemMapper taskItemMapper = mock(ProdInspTaskItemMapper.class);
        InspectionPlanMapper inspectionPlanMapper = mock(InspectionPlanMapper.class);
        InspectionPlanItemMapper inspectionPlanItemMapper = mock(InspectionPlanItemMapper.class);
        IBusinessCodeService businessCodeService = mock(IBusinessCodeService.class);
        inject(service, "planMapper", planMapper);
        inject(service, "taskMapper", taskMapper);
        inject(service, "taskItemMapper", taskItemMapper);
        inject(service, "inspectionPlanMapper", inspectionPlanMapper);
        inject(service, "inspectionPlanItemMapper", inspectionPlanItemMapper);
        inject(service, "businessCodeService", businessCodeService);

        ProdInspPlan plan = new ProdInspPlan();
        plan.setId(1L);
        plan.setPlanCode("PIT-TEST");
        plan.setBaselineId(10L);
        plan.setRuleType(ProdInspScheduleRules.RULE_INTERVAL);
        plan.setIntervalValue(1);
        plan.setIntervalUnit(ProdInspScheduleRules.UNIT_HOUR);
        plan.setFirstExecTime(LocalDateTime.of(2026, 1, 1, 8, 0));
        plan.setEffectiveStart(LocalDate.of(2026, 1, 1));
        plan.setEffectiveEnd(LocalDate.of(2026, 1, 2));

        when(taskMapper.selectCount(any())).thenReturn(0L);
        when(inspectionPlanMapper.selectById(10L)).thenReturn(new InspectionPlan());
        when(inspectionPlanItemMapper.selectList(any())).thenReturn(List.of(new InspectionPlanItem()));
        when(businessCodeService.generate(anyString())).thenThrow(new DuplicateKeyException("dup"));

        Logger logger = (Logger) LoggerFactory.getLogger(ProdInspScheduleServiceImpl.class);
        Level previous = logger.getLevel();
        logger.setLevel(Level.DEBUG);
        ListAppender<ILoggingEvent> appender = attach(ProdInspScheduleServiceImpl.class);
        int created;
        try
        {
            created = service.generateTasksForPlan(plan,
                    LocalDateTime.of(2026, 1, 1, 8, 0), LocalDateTime.of(2026, 1, 1, 9, 0));
        }
        finally
        {
            detach(ProdInspScheduleServiceImpl.class, appender);
            logger.setLevel(previous);
        }

        assertEquals(0, created);
        ILoggingEvent event = find(appender.list, "已存在，跳过生成");
        assertNotNull(event, "应记录并发已存在的 debug 日志");
        assertTrue(event.getFormattedMessage().contains("1_202601010800"),
                event.getFormattedMessage());
        assertNotNull(event.getThrowableProxy(), "日志应携带原始异常堆栈");
    }

    @Test
    @DisplayName("巡检规则 JSON 解析失败跳过展开：日志含计划编码与异常堆栈")
    void inspRuleExpandFailureLogsContextAndThrowable()
    {
        ProdInspPlan plan = new ProdInspPlan();
        plan.setPlanCode("PIT-TEST");
        plan.setRuleType(ProdInspScheduleRules.RULE_FIXED_TIME);
        plan.setFixedTimes("{\"bad\":true}");

        ListAppender<ILoggingEvent> appender = attach(ProdInspScheduleRules.class);
        List<LocalDateTime> times;
        try
        {
            times = ProdInspScheduleRules.expand(plan,
                    LocalDateTime.of(2026, 1, 1, 0, 0), LocalDateTime.of(2026, 1, 1, 23, 59));
        }
        finally
        {
            detach(ProdInspScheduleRules.class, appender);
        }

        assertTrue(times.isEmpty());
        ILoggingEvent event = find(appender.list, "时间规则 JSON 解析失败，跳过展开");
        assertNotNull(event);
        assertTrue(event.getFormattedMessage().contains("PIT-TEST"),
                event.getFormattedMessage());
        assertNotNull(event.getThrowableProxy(), "日志应携带原始异常堆栈");
    }

    private Object invokeCurrentUserId(Class<?> type) throws Exception
    {
        Method method = type.getDeclaredMethod("currentUserIdQuietly");
        method.setAccessible(true);
        return method.invoke(null);
    }

    private void inject(Object target, String fieldName, Object value) throws Exception
    {
        Field field = target.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(target, value);
    }

    private ListAppender<ILoggingEvent> attach(Class<?> type)
    {
        Logger logger = (Logger) LoggerFactory.getLogger(type);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        return appender;
    }

    private void detach(Class<?> type, ListAppender<ILoggingEvent> appender)
    {
        ((Logger) LoggerFactory.getLogger(type)).detachAppender(appender);
        appender.stop();
    }

    private ILoggingEvent find(List<ILoggingEvent> events, String keyword)
    {
        return events.stream()
                .filter(e -> e.getFormattedMessage().contains(keyword))
                .findFirst().orElse(null);
    }
}
