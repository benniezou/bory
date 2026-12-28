package com.bory.qms.outbox.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.interceptor.TransactionInterceptor;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

import com.bory.qms.hold.domain.dto.HoldCreateDTO;
import com.bory.qms.hold.domain.dto.HoldReleaseDTO;
import com.bory.qms.hold.service.impl.QualityHoldServiceImpl;
import com.bory.qms.inspection.domain.dto.OrderConfirmDTO;
import com.bory.qms.inspection.service.impl.InspectionExecutionServiceImpl;
import com.bory.qms.noncon.domain.Nonconformance;
import com.bory.qms.noncon.service.impl.NonconformanceServiceImpl;
import com.bory.qms.outbox.domain.IntegrationOutbox;
import com.bory.qms.outbox.mapper.IntegrationOutboxMapper;
import com.bory.qms.outbox.service.IQualityOutboxService;

class QualityOutboxTransactionGuardTest
{
    @Test
    void enqueueOutsideTransactionFailsBeforeTouchingMapper() throws Exception
    {
        IntegrationOutboxMapper mapper = mock(IntegrationOutboxMapper.class);
        IQualityOutboxService proxy = transactionalProxy(serviceWith(mapper), new StubTransactionManager());

        assertThrows(IllegalTransactionStateException.class, () -> proxy.enqueue(
                "QMS:INSPECTION_RESULT:1", "INSPECTION_RESULT", "INSPECTION_ORDER", 1L, "{}"));
        verifyNoInteractions(mapper);
    }

    @Test
    void enqueueInsideTransactionStillInserts() throws Exception
    {
        IntegrationOutboxMapper mapper = mock(IntegrationOutboxMapper.class);
        when(mapper.insert(any(IntegrationOutbox.class))).thenReturn(1);
        StubTransactionManager txManager = new StubTransactionManager();
        IQualityOutboxService proxy = transactionalProxy(serviceWith(mapper), txManager);

        new TransactionTemplate(txManager).executeWithoutResult(status -> proxy.enqueue(
                "QMS:INSPECTION_RESULT:2", "INSPECTION_RESULT", "INSPECTION_ORDER", 2L, "{}"));

        ArgumentCaptor<IntegrationOutbox> captor = ArgumentCaptor.forClass(IntegrationOutbox.class);
        verify(mapper).insert(captor.capture());
        IntegrationOutbox event = captor.getValue();
        assertEquals("QMS:INSPECTION_RESULT:2", event.getEventKey());
        assertEquals("PENDING", event.getPublishStatus());
    }

    @Test
    void allOutboxCallSitesDeclareTransactions() throws Exception
    {
        assertTransactional(QualityHoldServiceImpl.class, "create", HoldCreateDTO.class, Long.class);
        assertTransactional(QualityHoldServiceImpl.class, "createAutoHold", Nonconformance.class, Long.class);
        assertTransactional(QualityHoldServiceImpl.class, "release", HoldReleaseDTO.class, Long.class);
        assertTransactional(QualityHoldServiceImpl.class, "cancel", Long.class, String.class, Long.class);
        assertTransactional(InspectionExecutionServiceImpl.class, "confirm", Long.class, OrderConfirmDTO.class, Long.class);
        assertTransactional(NonconformanceServiceImpl.class, "close", Long.class, Long.class);
    }

    private static void assertTransactional(Class<?> type, String methodName, Class<?>... parameterTypes) throws Exception
    {
        Method method = type.getDeclaredMethod(methodName, parameterTypes);
        assertNotNull(method.getAnnotation(Transactional.class),
                type.getSimpleName() + "." + methodName + " 是 Outbox 入队上游，必须在事务内");
    }

    private static IQualityOutboxService transactionalProxy(QualityOutboxServiceImpl target,
            StubTransactionManager txManager)
    {
        TransactionInterceptor interceptor = new TransactionInterceptor();
        interceptor.setTransactionManager(txManager);
        interceptor.setTransactionAttributeSource(new AnnotationTransactionAttributeSource());
        ProxyFactory factory = new ProxyFactory(target);
        factory.setInterfaces(IQualityOutboxService.class);
        factory.addAdvice(interceptor);
        return (IQualityOutboxService) factory.getProxy();
    }

    private static QualityOutboxServiceImpl serviceWith(IntegrationOutboxMapper mapper) throws Exception
    {
        QualityOutboxServiceImpl service = new QualityOutboxServiceImpl();
        Field field = QualityOutboxServiceImpl.class.getDeclaredField("outboxMapper");
        field.setAccessible(true);
        field.set(service, mapper);
        return service;
    }

    private static class StubTransactionManager extends AbstractPlatformTransactionManager
    {
        private static final long serialVersionUID = 1L;

        private final ThreadLocal<Boolean> active = ThreadLocal.withInitial(() -> Boolean.FALSE);

        @Override
        protected Object doGetTransaction()
        {
            return new Object();
        }

        @Override
        protected boolean isExistingTransaction(Object transaction)
        {
            return active.get();
        }

        @Override
        protected void doBegin(Object transaction, TransactionDefinition definition)
        {
            active.set(Boolean.TRUE);
        }

        @Override
        protected void doCommit(DefaultTransactionStatus status)
        {
        }

        @Override
        protected void doRollback(DefaultTransactionStatus status)
        {
        }

        @Override
        protected void doSetRollbackOnly(DefaultTransactionStatus status)
        {
        }

        @Override
        protected void doCleanupAfterCompletion(Object transaction)
        {
            active.set(Boolean.FALSE);
        }
    }
}
