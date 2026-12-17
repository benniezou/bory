package com.bory.pmc.mrp.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Method;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.pmc.mrp.domain.MrpPlan;
import com.bory.pmc.mrp.domain.MrpPlanRun;
import com.bory.pmc.mrp.mapper.MrpPlanMapper;
import com.bory.pmc.mrp.mapper.MrpPlanRunMapper;
import com.bory.pmc.mrp.mapper.MrpRunLockMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * A-02 验收：看门狗回收的三步写必须有事务边界。
 * 第②步/第③步失败时第①步的 FAILED 也必须回滚，不能留下「批次 FAILED 但计划仍被占用」。
 */
class MrpRunWatchdogTxServiceTransactionTest
{
    private static final Long RUN_ID = 55L;

    private MrpPlanRunMapper runMapper;

    private MrpPlanMapper planMapper;

    private MrpRunLockMapper runLockMapper;

    private RecordingTransactionManager transactionManager;

    private AnnotationConfigApplicationContext context;

    private MrpRunWatchdogTxService txService;

    @BeforeAll
    static void initTableInfo()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, MrpPlanRun.class);
        TableInfoHelper.initTableInfo(assistant, MrpPlan.class);
    }

    @BeforeEach
    void setUp()
    {
        runMapper = mock(MrpPlanRunMapper.class);
        planMapper = mock(MrpPlanMapper.class);
        runLockMapper = mock(MrpRunLockMapper.class);
        transactionManager = new RecordingTransactionManager();

        context = new AnnotationConfigApplicationContext();
        context.register(ProxyConfig.class);
        context.registerBean("transactionManager", RecordingTransactionManager.class, () -> transactionManager);
        context.registerBean(MrpPlanRunMapper.class, () -> runMapper);
        context.registerBean(MrpPlanMapper.class, () -> planMapper);
        context.registerBean(MrpRunLockMapper.class, () -> runLockMapper);
        context.registerBean(MrpRunWatchdogTxService.class,
                () -> new MrpRunWatchdogTxService(runMapper, planMapper, runLockMapper));
        context.refresh();
        txService = context.getBean(MrpRunWatchdogTxService.class);
    }

    @AfterEach
    void tearDown()
    {
        if (context != null)
        {
            context.close();
        }
    }

    @Test
    @DisplayName("A02-TC-01 正常回收：三步写处于同一事务并一次提交")
    void recoverRunsAllThreeWritesInOneTransaction()
    {
        stubRunUpdate(1);
        stubPlanUpdate();
        stubRelease();

        boolean recovered = txService.recover(staleRun());

        assertTrue(recovered);
        assertEquals(List.of("begin", "runUpdate", "planUpdate", "release", "commit"), transactionManager.events);
        verify(runLockMapper).release(RUN_ID);
    }

    @Test
    @DisplayName("A02-TC-02 CAS=0（批次已正常收尾）：不做计划清理与闸门释放")
    void casZeroSkipsPlanAndLockWrites()
    {
        stubRunUpdate(0);

        boolean recovered = txService.recover(staleRun());

        assertFalse(recovered);
        assertEquals(List.of("begin", "runUpdate", "commit"), transactionManager.events);
        verify(planMapper, never()).update(any(MrpPlan.class), ArgumentMatchersHelper.<MrpPlan>anyWrapper());
        verify(runLockMapper, never()).release(anyLong());
    }

    @Test
    @DisplayName("A02-TC-03 第②步抛异常：第①步 FAILED 一并回滚，不执行第③步")
    void planUpdateFailureRollsBackRunUpdate()
    {
        stubRunUpdate(1);
        when(planMapper.update(any(MrpPlan.class), ArgumentMatchersHelper.<MrpPlan>anyWrapper()))
                .thenAnswer(invocation -> {
                    transactionManager.events.add("planUpdate");
                    throw new RuntimeException("模拟清空计划占用失败");
                });

        RuntimeException ex = assertThrows(RuntimeException.class, () -> txService.recover(staleRun()));

        assertEquals("模拟清空计划占用失败", ex.getMessage());
        assertEquals(List.of("begin", "runUpdate", "planUpdate", "rollback"), transactionManager.events);
        assertFalse(transactionManager.events.contains("commit"));
        verify(runLockMapper, never()).release(anyLong());
    }

    @Test
    @DisplayName("A02-TC-04 第③步抛异常：前两步一并回滚")
    void lockReleaseFailureRollsBackAllWrites()
    {
        stubRunUpdate(1);
        stubPlanUpdate();
        when(runLockMapper.release(anyLong())).thenAnswer(invocation -> {
            transactionManager.events.add("release");
            throw new RuntimeException("模拟释放闸门失败");
        });

        assertThrows(RuntimeException.class, () -> txService.recover(staleRun()));

        assertEquals(List.of("begin", "runUpdate", "planUpdate", "release", "rollback"),
                transactionManager.events);
        assertFalse(transactionManager.events.contains("commit"));
    }

    @Test
    @DisplayName("A02-TC-00 静态守卫：事务声明在 TxService 且为 REQUIRED/Exception 回滚")
    void recoverDeclaresRequiredTransaction() throws Exception
    {
        Method method = MrpRunWatchdogTxService.class.getMethod("recover", MrpPlanRun.class);
        Transactional annotation = method.getAnnotation(Transactional.class);
        assertNotNull(annotation);
        assertEquals(Propagation.REQUIRED, annotation.propagation());
        assertTrue(Arrays.asList(annotation.rollbackFor()).contains(Exception.class));
    }

    private void stubRunUpdate(int updated)
    {
        when(runMapper.update(isNull(), ArgumentMatchersHelper.<MrpPlanRun>anyWrapper()))
                .thenAnswer(invocation -> {
                    assertTrue(TransactionSynchronizationManager.isActualTransactionActive(), "run 更新必须处于事务中");
                    transactionManager.events.add("runUpdate");
                    return updated;
                });
    }

    private void stubPlanUpdate()
    {
        when(planMapper.update(any(MrpPlan.class), ArgumentMatchersHelper.<MrpPlan>anyWrapper()))
                .thenAnswer(invocation -> {
                    assertTrue(TransactionSynchronizationManager.isActualTransactionActive(), "计划清理必须处于事务中");
                    transactionManager.events.add("planUpdate");
                    MrpPlan patch = invocation.getArgument(0, MrpPlan.class);
                    assertEquals("system", patch.getUpdateBy());
                    return 1;
                });
    }

    private void stubRelease()
    {
        when(runLockMapper.release(anyLong())).thenAnswer(invocation -> {
            assertTrue(TransactionSynchronizationManager.isActualTransactionActive(), "闸门释放必须处于事务中");
            transactionManager.events.add("release");
            return 1;
        });
    }

    private MrpPlanRun staleRun()
    {
        MrpPlanRun run = new MrpPlanRun();
        run.setId(RUN_ID);
        run.setPlanId(7L);
        run.setRunNo("MRP-RUN-55");
        run.setStatus("RUNNING");
        run.setStartTime(LocalDateTime.now().minusMinutes(40));
        return run;
    }

    /** 统一包装 Mockito 泛型匹配，避免 lambda wrapper 原始类型告警扩散 */
    private static final class ArgumentMatchersHelper
    {
        @SuppressWarnings("unchecked")
        private static <T> Wrapper<T> anyWrapper()
        {
            return (Wrapper<T>) any(Wrapper.class);
        }
    }

    @Configuration
    @EnableTransactionManagement
    static class ProxyConfig
    {
    }

    private static final class RecordingTransactionManager extends AbstractPlatformTransactionManager
    {
        private final List<String> events = new ArrayList<>();

        @Override
        protected Object doGetTransaction()
        {
            return new Object();
        }

        @Override
        protected void doBegin(Object transaction, TransactionDefinition definition)
        {
            events.add("begin");
        }

        @Override
        protected void doCommit(DefaultTransactionStatus status)
        {
            events.add("commit");
        }

        @Override
        protected void doRollback(DefaultTransactionStatus status)
        {
            events.add("rollback");
        }
    }
}
