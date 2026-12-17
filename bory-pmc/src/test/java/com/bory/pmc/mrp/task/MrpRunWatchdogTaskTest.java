package com.bory.pmc.mrp.task;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.bory.pmc.mrp.domain.MrpPlanRun;
import com.bory.pmc.mrp.mapper.MrpPlanMapper;
import com.bory.pmc.mrp.mapper.MrpPlanRunMapper;
import com.bory.pmc.mrp.mapper.MrpRunLockMapper;
import com.bory.pmc.mrp.service.MrpRunWatchdogTxService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * A-02 看门狗任务层单测：经代理逐条调用 TxService、单条异常隔离不中断同轮其它批次。
 */
class MrpRunWatchdogTaskTest
{
    private MrpPlanRunMapper runMapper;

    private MrpRunWatchdogTxService watchdogTxService;

    private MrpRunWatchdogTask task;

    @BeforeEach
    void setUp() throws Exception
    {
        runMapper = mock(MrpPlanRunMapper.class);
        watchdogTxService = mock(MrpRunWatchdogTxService.class);
        task = new MrpRunWatchdogTask();
        setField(task, "runMapper", runMapper);
        setField(task, "watchdogTxService", watchdogTxService);
    }

    @Test
    @DisplayName("A02-TC-05 第 1 条失败被捕获，第 2 条仍成功回收，返回成功计数")
    void failedRunDoesNotStopLoopAndSuccessIsCounted()
    {
        MrpPlanRun first = run(1L, "R1");
        MrpPlanRun second = run(2L, "R2");
        when(runMapper.selectList(any())).thenReturn(List.of(first, second));
        when(watchdogTxService.recover(first)).thenThrow(new RuntimeException("boom"));
        when(watchdogTxService.recover(second)).thenReturn(true);

        Logger logger = (Logger) LoggerFactory.getLogger(MrpRunWatchdogTask.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try
        {
            assertEquals(1, task.recoverStaleRuns());

            verify(watchdogTxService).recover(first);
            verify(watchdogTxService).recover(second);
            assertTrue(appender.list.stream()
                    .anyMatch(e -> e.getFormattedMessage().contains("MRP 残留批次回收失败：runId=1")));
            assertTrue(appender.list.stream()
                    .anyMatch(e -> e.getFormattedMessage().contains("MRP 残留批次已回收：planId=20, runId=2")));
            assertFalse(appender.list.stream()
                    .anyMatch(e -> e.getFormattedMessage().contains("MRP 残留批次已回收：planId=10, runId=1")));
        }
        finally
        {
            logger.detachAppender(appender);
        }
    }

    @Test
    @DisplayName("A02-TC-06 无滞留批次时不触发回收")
    void emptyStaleListSkipsRecovery()
    {
        when(runMapper.selectList(any())).thenReturn(List.of());

        assertEquals(0, task.recoverStaleRuns());

        verify(runMapper).selectList(any());
        verifyNoInteractions(watchdogTxService);
    }

    @Test
    @DisplayName("A02-TC-02 任务层：CAS 未命中（返回 false）不计数、不打印成功日志")
    void recoveredFalseIsNotCounted()
    {
        MrpPlanRun run = run(3L, "R3");
        when(runMapper.selectList(any())).thenReturn(List.of(run));
        when(watchdogTxService.recover(run)).thenReturn(false);

        assertEquals(0, task.recoverStaleRuns());

        verify(watchdogTxService).recover(run);
    }

    @Test
    @DisplayName("A02-TC-00/13 静态守卫：Bean 名、入口签名不变，任务类无事务与写 Mapper 依赖")
    void watchdogKeepsBeanNameAndHasNoOwnTransactionBoundary() throws Exception
    {
        Component component = MrpRunWatchdogTask.class.getAnnotation(Component.class);
        assertNotNull(component);
        assertEquals("mrpRunWatchdogTask", component.value());

        Method entry = MrpRunWatchdogTask.class.getMethod("recoverStaleRuns");
        assertEquals(int.class, entry.getReturnType());
        assertEquals(0, entry.getParameterCount());
        assertNull(entry.getAnnotation(Transactional.class));
        assertNull(MrpRunWatchdogTask.class.getAnnotation(Transactional.class));
        assertThrows(NoSuchMethodException.class,
                () -> MrpRunWatchdogTask.class.getDeclaredMethod("recover", MrpPlanRun.class));

        for (Field field : MrpRunWatchdogTask.class.getDeclaredFields())
        {
            assertNotEquals(MrpPlanMapper.class, field.getType());
            assertNotEquals(MrpRunLockMapper.class, field.getType());
        }

        Method txRecover = MrpRunWatchdogTxService.class.getMethod("recover", MrpPlanRun.class);
        Transactional tx = txRecover.getAnnotation(Transactional.class);
        assertNotNull(tx);
        assertEquals(Propagation.REQUIRED, tx.propagation());
        assertTrue(Arrays.asList(tx.rollbackFor()).contains(Exception.class));
    }

    private MrpPlanRun run(Long id, String runNo)
    {
        MrpPlanRun run = new MrpPlanRun();
        run.setId(id);
        run.setPlanId(id * 10);
        run.setRunNo(runNo);
        run.setStatus("RUNNING");
        run.setStartTime(LocalDateTime.now().minusMinutes(40));
        return run;
    }

    private static void setField(Object target, String fieldName, Object value) throws Exception
    {
        Field field = target.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(target, value);
    }
}
