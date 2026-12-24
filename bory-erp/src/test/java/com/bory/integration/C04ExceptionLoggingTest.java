package com.bory.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.bory.customer.contract.domain.CustomerContract;
import com.bory.customer.contract.service.impl.CustomerContractServiceImpl;
import com.bory.customer.domain.CustomerChangeLog;
import com.bory.customer.mapper.CustomerChangeLogMapper;
import com.bory.customer.service.impl.CustomerChangeLogServiceImpl;
import com.bory.purchase.domain.Agreement;
import com.bory.purchase.service.IPurchaseAgreementService;
import com.bory.purchase.service.impl.PurchaseAgreementServiceImpl;
import com.bory.purchase.task.PurchaseAgreementExpireScheduler;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.context.SecurityContextHolder;
import tools.jackson.databind.ObjectMapper;

/**
 * C-04 切片：ERP 审计快照降级与定时任务失败不再静默，保留业务上下文与异常堆栈。
 */
class C04ExceptionLoggingTest
{
    @AfterEach
    void tearDown()
    {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("客户变更审计快照/操作人降级：仍按原值兜底落库，日志含上下文与异常堆栈")
    void customerChangeLogFallbackLogsContextAndThrowable() throws Exception
    {
        ObjectMapper objectMapper = mock(ObjectMapper.class);
        when(objectMapper.writeValueAsString(any())).thenThrow(new IllegalStateException("序列化失败"));
        CustomerChangeLogMapper changeLogMapper = mock(CustomerChangeLogMapper.class);
        CustomerChangeLogServiceImpl service = new CustomerChangeLogServiceImpl();
        inject(service, "objectMapper", objectMapper);
        injectHierarchy(service, "baseMapper", changeLogMapper);

        ListAppender<ILoggingEvent> appender = attach(CustomerChangeLogServiceImpl.class);
        try
        {
            SecurityContextHolder.clearContext();
            service.record(10L, "C001", "MASTER", "UPDATE", "beforeRaw", "afterRaw", "更新客户");
        }
        finally
        {
            detach(CustomerChangeLogServiceImpl.class, appender);
        }

        ArgumentCaptor<CustomerChangeLog> captor = ArgumentCaptor.forClass(CustomerChangeLog.class);
        verify(changeLogMapper).insert(captor.capture());
        CustomerChangeLog saved = captor.getValue();
        assertEquals("beforeRaw", saved.getBeforeSnapshot());
        assertEquals("afterRaw", saved.getAfterSnapshot());
        assertEquals("SYSTEM", saved.getOperator());

        ILoggingEvent beforeEvent = find(appender, "snapshot=beforeSnapshot");
        assertNotNull(beforeEvent);
        assertTrue(beforeEvent.getFormattedMessage().contains("customerId=10"));
        assertTrue(beforeEvent.getFormattedMessage().contains("moduleType=MASTER"));
        assertTrue(beforeEvent.getFormattedMessage().contains("operationType=UPDATE"));
        assertNotNull(beforeEvent.getThrowableProxy());
        ILoggingEvent afterEvent = find(appender, "snapshot=afterSnapshot");
        assertNotNull(afterEvent);
        assertNotNull(afterEvent.getThrowableProxy());
        ILoggingEvent operatorEvent = find(appender, "客户变更审计操作人回退为 SYSTEM");
        assertNotNull(operatorEvent);
        assertTrue(operatorEvent.getFormattedMessage().contains("customerId=10"));
        assertNotNull(operatorEvent.getThrowableProxy());
    }

    @Test
    @DisplayName("客户合约快照序列化失败：仍返回 null，日志补充合约主键与场景")
    void customerContractSnapshotFallbackLogsContext() throws Exception
    {
        ObjectMapper objectMapper = mock(ObjectMapper.class);
        when(objectMapper.writeValueAsString(any())).thenThrow(new IllegalStateException("序列化失败"));
        CustomerContractServiceImpl service = new CustomerContractServiceImpl();
        inject(service, "objectMapper", objectMapper);
        CustomerContract contract = new CustomerContract();
        contract.setId(77L);
        contract.setSystemCode("CC-001");
        Method method = CustomerContractServiceImpl.class.getDeclaredMethod(
                "toJson", Object.class, CustomerContract.class, String.class, String.class);
        method.setAccessible(true);

        ListAppender<ILoggingEvent> appender = attach(CustomerContractServiceImpl.class);
        Object result;
        try
        {
            result = method.invoke(service, Map.of("k", "v"), contract, "CREATE", "beforeData");
        }
        finally
        {
            detach(CustomerContractServiceImpl.class, appender);
        }

        assertNull(result);
        ILoggingEvent event = find(appender, "客户合约变更快照序列化失败");
        assertNotNull(event);
        assertTrue(event.getFormattedMessage().contains("contractId=77"));
        assertTrue(event.getFormattedMessage().contains("code=CC-001"));
        assertTrue(event.getFormattedMessage().contains("changeType=CREATE"));
        assertTrue(event.getFormattedMessage().contains("snapshot=beforeData"));
        assertNotNull(event.getThrowableProxy());
    }

    @Test
    @DisplayName("采购协议快照序列化失败：仍返回 {}，日志补充协议主键与场景")
    void purchaseAgreementSnapshotFallbackLogsContext() throws Exception
    {
        ObjectMapper objectMapper = mock(ObjectMapper.class);
        when(objectMapper.writeValueAsString(any())).thenThrow(new IllegalStateException("序列化失败"));
        PurchaseAgreementServiceImpl service = new PurchaseAgreementServiceImpl();
        inject(service, "objectMapper", objectMapper);
        Agreement agreement = new Agreement();
        agreement.setId(88L);
        agreement.setAgreementNo("AG-001");
        Method method = PurchaseAgreementServiceImpl.class.getDeclaredMethod(
                "toJson", Map.class, Agreement.class, String.class, String.class);
        method.setAccessible(true);

        ListAppender<ILoggingEvent> appender = attach(PurchaseAgreementServiceImpl.class);
        Object result;
        try
        {
            result = method.invoke(service, Map.of("k", "v"), agreement, "approve", "afterData");
        }
        finally
        {
            detach(PurchaseAgreementServiceImpl.class, appender);
        }

        assertEquals("{}", result);
        ILoggingEvent event = find(appender, "合约变更留痕序列化失败");
        assertNotNull(event);
        assertTrue(event.getFormattedMessage().contains("agreementId=88"));
        assertTrue(event.getFormattedMessage().contains("agreementNo=AG-001"));
        assertTrue(event.getFormattedMessage().contains("scene=approve"));
        assertTrue(event.getFormattedMessage().contains("snapshot=afterData"));
        assertNotNull(event.getThrowableProxy());
    }

    @Test
    @DisplayName("采购协议到期定时任务异常：仍不向外抛错，warn 日志带触发标识与异常堆栈")
    void purchaseAgreementExpireSchedulerLogsThrowable() throws Exception
    {
        IPurchaseAgreementService agreementService = mock(IPurchaseAgreementService.class);
        when(agreementService.expireOverdueAgreements()).thenThrow(new IllegalStateException("到期处理失败"));
        PurchaseAgreementExpireScheduler scheduler = new PurchaseAgreementExpireScheduler();
        inject(scheduler, "agreementService", agreementService);
        inject(scheduler, "schedulerEnabled", true);

        ListAppender<ILoggingEvent> appender = attach(PurchaseAgreementExpireScheduler.class);
        try
        {
            scheduler.expireOverdue();
        }
        finally
        {
            detach(PurchaseAgreementExpireScheduler.class, appender);
        }

        ILoggingEvent event = find(appender, "采购协议到期任务未完成");
        assertNotNull(event);
        assertTrue(event.getFormattedMessage().contains("SCHEDULED"));
        assertNotNull(event.getThrowableProxy());
        assertTrue(event.getThrowableProxy().getMessage().contains("到期处理失败"));
    }

    private static ListAppender<ILoggingEvent> attach(Class<?> loggerClass)
    {
        Logger logger = (Logger) LoggerFactory.getLogger(loggerClass);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        return appender;
    }

    private static void detach(Class<?> loggerClass, ListAppender<ILoggingEvent> appender)
    {
        ((Logger) LoggerFactory.getLogger(loggerClass)).detachAppender(appender);
        appender.stop();
    }

    private static ILoggingEvent find(ListAppender<ILoggingEvent> appender, String messagePart)
    {
        return appender.list.stream()
                .filter(event -> event.getFormattedMessage().contains(messagePart))
                .findFirst().orElse(null);
    }

    private static void inject(Object target, String fieldName, Object value) throws Exception
    {
        Field field = target.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(target, value);
    }

    private static void injectHierarchy(Object target, String fieldName, Object value) throws Exception
    {
        for (Class<?> type = target.getClass(); type != null; type = type.getSuperclass())
        {
            try
            {
                Field field = type.getDeclaredField(fieldName);
                field.setAccessible(true);
                field.set(target, value);
                return;
            }
            catch (NoSuchFieldException ignored)
            {
                // 继续向父类查找
            }
        }
        throw new NoSuchFieldException(fieldName);
    }
}
