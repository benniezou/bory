package com.bory.system;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.bory.common.core.domain.entity.UserInfo;
import com.bory.system.domain.DeleteLog;
import com.bory.system.helper.UserInfoHelper;
import com.bory.system.mapper.DeleteLogMapper;
import com.bory.system.number.service.impl.BusinessNumberServiceImpl;
import com.bory.system.number.service.impl.NumberRuleServiceImpl;
import com.bory.system.service.impl.DeleteLogServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.context.SecurityContextHolder;
import tools.jackson.databind.json.JsonMapper;

/**
 * C-04 切片：编码/删除日志兜底与反射字段写入失败保留上下文与异常堆栈。
 */
public class SystemC04ExceptionLoggingTest
{
    @AfterEach
    void tearDown()
    {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("发号上下文快照序列化失败：仍写空快照，日志含规则与业务类型及异常堆栈")
    void businessNumberSnapshotFailureLogsContextAndThrowable() throws Exception
    {
        BusinessNumberServiceImpl service = new BusinessNumberServiceImpl();
        Method toJson = BusinessNumberServiceImpl.class.getDeclaredMethod(
                "toJson", Map.class, String.class, String.class);
        toJson.setAccessible(true);
        Map<String, Object> context = new HashMap<>();
        context.put("broken", new BrokenBean());

        ListAppender<ILoggingEvent> appender = attach(BusinessNumberServiceImpl.class);
        Object result;
        try
        {
            result = toJson.invoke(service, context, "MATERIAL", "MATERIAL");
        }
        finally
        {
            detach(BusinessNumberServiceImpl.class, appender);
        }

        assertEquals("", result);
        ILoggingEvent event = find(appender.list, "业务编码上下文快照序列化失败");
        assertNotNull(event);
        assertTrue(event.getFormattedMessage().contains("ruleCode=MATERIAL"));
        assertTrue(event.getFormattedMessage().contains("businessType=MATERIAL"));
        assertNotNull(event.getThrowableProxy(), "日志应携带原始异常堆栈");
    }

    @Test
    @DisplayName("无登录态管理员判定：仍按非管理员拒绝，日志带异常堆栈")
    void adminJudgeFailureLogsThrowableAndReturnsFalse() throws Exception
    {
        SecurityContextHolder.clearContext();
        NumberRuleServiceImpl service = new NumberRuleServiceImpl();
        Method isAdminOperator = NumberRuleServiceImpl.class.getDeclaredMethod("isAdminOperator");
        isAdminOperator.setAccessible(true);

        ListAppender<ILoggingEvent> appender = attach(NumberRuleServiceImpl.class);
        Object result;
        try
        {
            result = isAdminOperator.invoke(service);
        }
        finally
        {
            detach(NumberRuleServiceImpl.class, appender);
        }

        assertEquals(false, result);
        ILoggingEvent event = find(appender.list, "管理员判定按非管理员处理");
        assertNotNull(event);
        assertNotNull(event.getThrowableProxy(), "日志应携带原始异常堆栈");
    }

    @Test
    @DisplayName("无登录态删除日志操作人：仍落 SYSTEM，日志含模块/业务类型/主键及异常堆栈")
    void deleteLogOperatorFallbackLogsContextAndThrowable() throws Exception
    {
        SecurityContextHolder.clearContext();
        DeleteLogMapper mapper = mock(DeleteLogMapper.class);
        DeleteLogServiceImpl service = new DeleteLogServiceImpl();
        inject(service, "deleteLogMapper", mapper);
        inject(service, "objectMapper", JsonMapper.builder().build());

        ListAppender<ILoggingEvent> appender = attach(DeleteLogServiceImpl.class);
        try
        {
            service.record("ERP", "SUPPLIER", 7L, "S0007", null, "重复建档", null);
        }
        finally
        {
            detach(DeleteLogServiceImpl.class, appender);
        }

        ArgumentCaptor<DeleteLog> captor = ArgumentCaptor.forClass(DeleteLog.class);
        verify(mapper).insert(captor.capture());
        assertEquals("SYSTEM", captor.getValue().getOperator());
        ILoggingEvent event = find(appender.list, "删除日志操作人回退为 SYSTEM");
        assertNotNull(event);
        assertTrue(event.getFormattedMessage().contains("module=ERP"));
        assertTrue(event.getFormattedMessage().contains("bizType=SUPPLIER"));
        assertTrue(event.getFormattedMessage().contains("bizId=7"));
        assertNotNull(event.getThrowableProxy(), "日志应携带原始异常堆栈");
    }

    @Test
    @DisplayName("UserInfoHelper 反射写入异常：不阻断列表输出，日志含字段/目标类型与异常堆栈")
    void userInfoHelperSetterFailureLogsContextAndThrowable() throws Exception
    {
        UserInfoHelper helper = new UserInfoHelper();
        Method invokeSetter = UserInfoHelper.class.getDeclaredMethod(
                "invokeSetter", Object.class, String.class, UserInfo.class);
        invokeSetter.setAccessible(true);

        ListAppender<ILoggingEvent> appender = attach(UserInfoHelper.class);
        try
        {
            invokeSetter.invoke(helper, new FailingTarget(), "setCreateUser", new UserInfo());
        }
        finally
        {
            detach(UserInfoHelper.class, appender);
        }

        ILoggingEvent event = find(appender.list, "UserInfoHelper 设置字段失败");
        assertNotNull(event);
        assertTrue(event.getFormattedMessage().contains("methodName=setCreateUser"));
        assertTrue(event.getFormattedMessage().contains("targetType=" + FailingTarget.class.getName()));
        assertNotNull(event.getThrowableProxy(), "日志应携带原始异常堆栈");
    }

    public static class BrokenBean
    {
        public String getBroken()
        {
            throw new IllegalStateException("快照对象不可序列化");
        }
    }

    public static class FailingTarget
    {
        public void setCreateUser(UserInfo userInfo)
        {
            throw new IllegalStateException("反射写入失败");
        }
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

    private void inject(Object target, String fieldName, Object value) throws Exception
    {
        Field field = target.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(target, value);
    }

    private ILoggingEvent find(List<ILoggingEvent> events, String keyword)
    {
        return events.stream()
                .filter(e -> e.getFormattedMessage().contains(keyword))
                .findFirst().orElse(null);
    }
}
