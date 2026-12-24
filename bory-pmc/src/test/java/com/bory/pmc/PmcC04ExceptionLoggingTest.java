package com.bory.pmc;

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
import java.util.List;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.bory.pmc.domain.ChangeLine;
import com.bory.pmc.domain.ChangeOrder;
import com.bory.pmc.domain.vo.ChangeApplyResultVO;
import com.bory.pmc.domain.vo.KitCheckLineVO;
import com.bory.pmc.mapper.ChangeLineMapper;
import com.bory.pmc.mapper.ChangeOrderMapper;
import com.bory.pmc.mapper.MpsLineMapper;
import com.bory.pmc.service.impl.KitCheckServiceImpl;
import com.bory.pmc.service.impl.PlanChangeServiceImpl;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;

/**
 * C-04 切片：齐套来源备注还原与计划变更生效失败保留上下文与异常堆栈。
 */
class PmcC04ExceptionLoggingTest
{
    @Test
    @DisplayName("齐套来源备注残缺段解析失败：仍跳过残段，日志含上下文与异常堆栈")
    void kitCheckRemarkParseFailuresLogContextAndThrowable() throws Exception
    {
        KitCheckServiceImpl service = new KitCheckServiceImpl(new TestTransactionManager());
        Method parseSourceRemark = KitCheckServiceImpl.class
                .getDeclaredMethod("parseSourceRemark", String.class, KitCheckLineVO.class);
        parseSourceRemark.setAccessible(true);
        KitCheckLineVO vo = new KitCheckLineVO();
        String remark = "SRC=STOCK:badQty@badDate,PO:5@2026-01-01;ECD=bad-date";

        ListAppender<ILoggingEvent> appender = attach(KitCheckServiceImpl.class);
        try
        {
            parseSourceRemark.invoke(service, remark, vo);
        }
        finally
        {
            detach(KitCheckServiceImpl.class, appender);
        }

        assertNull(vo.getEarliestCoverDate());
        assertEquals(1, vo.getItems().size(), "仅保留可解析的 PO 供应段");
        assertEquals("PO", vo.getItems().get(0).sourceType());
        ILoggingEvent ecdEvent = find(appender.list, "齐套来源备注最早覆盖日期解析失败");
        assertNotNull(ecdEvent);
        assertTrue(ecdEvent.getFormattedMessage().contains("remarkLength=" + remark.length()));
        assertNotNull(ecdEvent.getThrowableProxy(), "日志应携带原始异常堆栈");
        ILoggingEvent segmentEvent = find(appender.list, "齐套来源备注供应段解析失败");
        assertNotNull(segmentEvent);
        assertTrue(segmentEvent.getFormattedMessage().contains("sourceType=STOCK"));
        assertNotNull(segmentEvent.getThrowableProxy(), "日志应携带原始异常堆栈");
    }

    @Test
    @DisplayName("取消类变更单生效业务失败：仍回写 FAILED 结果，日志含单号/对象与异常堆栈")
    void cancelOrderServiceExceptionLogsContextAndKeepsFailedResult() throws Exception
    {
        PlanChangeServiceImpl service = new PlanChangeServiceImpl(new TestTransactionManager());
        ChangeOrderMapper orderMapper = mock(ChangeOrderMapper.class);
        MpsLineMapper mpsLineMapper = mock(MpsLineMapper.class);
        inject(service, "changeOrderMapper", orderMapper);
        inject(service, "mpsLineMapper", mpsLineMapper);
        when(mpsLineMapper.selectById(99L)).thenReturn(null);
        ChangeOrder order = changeOrder(1L, "CHG-1", "MPS_LINE", 99L);
        Method applyCancelOrder = PlanChangeServiceImpl.class
                .getDeclaredMethod("applyCancelOrder", ChangeOrder.class, String.class);
        applyCancelOrder.setAccessible(true);

        ListAppender<ILoggingEvent> appender = attach(PlanChangeServiceImpl.class);
        ChangeApplyResultVO result;
        try
        {
            result = (ChangeApplyResultVO) applyCancelOrder.invoke(service, order, "tester");
        }
        finally
        {
            detach(PlanChangeServiceImpl.class, appender);
        }

        assertEquals("FAILED", result.getEffectStatus());
        assertEquals(1, result.getFailedCount());
        assertTrue(result.getEffectMessage().startsWith("取消失败："));
        verify(orderMapper).updateById(any(ChangeOrder.class));
        ILoggingEvent event = find(appender.list, "取消类变更单生效失败");
        assertNotNull(event);
        assertTrue(event.getFormattedMessage().contains("changeId=1"));
        assertTrue(event.getFormattedMessage().contains("changeNo=CHG-1"));
        assertTrue(event.getFormattedMessage().contains("sourceDocType=MPS_LINE"));
        assertTrue(event.getFormattedMessage().contains("sourceDocId=99"));
        assertNotNull(event.getThrowableProxy(), "日志应携带原始异常堆栈");
    }

    @Test
    @DisplayName("取消类变更单生效意外异常：仍回写 FAILED 结果，日志含上下文与异常堆栈")
    void cancelOrderUnexpectedExceptionLogsContextAndKeepsFailedResult() throws Exception
    {
        PlanChangeServiceImpl service = new PlanChangeServiceImpl(new TestTransactionManager());
        ChangeOrderMapper orderMapper = mock(ChangeOrderMapper.class);
        MpsLineMapper mpsLineMapper = mock(MpsLineMapper.class);
        inject(service, "changeOrderMapper", orderMapper);
        inject(service, "mpsLineMapper", mpsLineMapper);
        when(mpsLineMapper.selectById(99L)).thenThrow(new IllegalStateException("db down"));
        ChangeOrder order = changeOrder(2L, "CHG-2", "MPS_LINE", 99L);
        Method applyCancelOrder = PlanChangeServiceImpl.class
                .getDeclaredMethod("applyCancelOrder", ChangeOrder.class, String.class);
        applyCancelOrder.setAccessible(true);

        ListAppender<ILoggingEvent> appender = attach(PlanChangeServiceImpl.class);
        ChangeApplyResultVO result;
        try
        {
            result = (ChangeApplyResultVO) applyCancelOrder.invoke(service, order, "tester");
        }
        finally
        {
            detach(PlanChangeServiceImpl.class, appender);
        }

        assertEquals("FAILED", result.getEffectStatus());
        assertTrue(result.getEffectMessage().contains("取消执行异常：db down"));
        verify(orderMapper).updateById(any(ChangeOrder.class));
        ILoggingEvent event = find(appender.list, "取消类变更单生效异常");
        assertNotNull(event);
        assertTrue(event.getFormattedMessage().contains("changeId=2"));
        assertTrue(event.getFormattedMessage().contains("changeNo=CHG-2"));
        assertNotNull(event.getThrowableProxy(), "日志应携带原始异常堆栈");
    }

    @Test
    @DisplayName("计划变更行写回业务失败：仍写失败痕迹，日志含行定位与异常堆栈")
    void applyLineServiceExceptionLogsContextAndUpdatesTrace() throws Exception
    {
        PlanChangeServiceImpl service = new PlanChangeServiceImpl(new TestTransactionManager());
        ChangeLineMapper lineMapper = mock(ChangeLineMapper.class);
        inject(service, "changeLineMapper", lineMapper);
        ChangeLine line = changeLine(200L, 100L, "UNKNOWN", 300L, "planQty");
        Method applyLine = PlanChangeServiceImpl.class
                .getDeclaredMethod("applyLine", ChangeLine.class, String.class);
        applyLine.setAccessible(true);

        ListAppender<ILoggingEvent> appender = attach(PlanChangeServiceImpl.class);
        Object reason;
        try
        {
            reason = applyLine.invoke(service, line, "tester");
        }
        finally
        {
            detach(PlanChangeServiceImpl.class, appender);
        }

        assertNotNull(reason);
        ArgumentCaptor<ChangeLine> trace = ArgumentCaptor.forClass(ChangeLine.class);
        verify(lineMapper).update(trace.capture(), any());
        assertEquals(Boolean.FALSE, trace.getValue().getAppliedFlag());
        ILoggingEvent event = find(appender.list, "计划变更行写回失败");
        assertNotNull(event);
        assertTrue(event.getFormattedMessage().contains("changeId=100"));
        assertTrue(event.getFormattedMessage().contains("lineId=200"));
        assertTrue(event.getFormattedMessage().contains("lineNo=10"));
        assertTrue(event.getFormattedMessage().contains("bizType=UNKNOWN"));
        assertTrue(event.getFormattedMessage().contains("fieldName=planQty"));
        assertNotNull(event.getThrowableProxy(), "日志应携带原始异常堆栈");
    }

    @Test
    @DisplayName("计划变更行写回意外异常：仍写失败痕迹，日志含行定位与异常堆栈")
    void applyLineUnexpectedExceptionLogsContextAndUpdatesTrace() throws Exception
    {
        PlanChangeServiceImpl service = new PlanChangeServiceImpl(new TestTransactionManager());
        ChangeLineMapper lineMapper = mock(ChangeLineMapper.class);
        MpsLineMapper mpsLineMapper = mock(MpsLineMapper.class);
        inject(service, "changeLineMapper", lineMapper);
        inject(service, "mpsLineMapper", mpsLineMapper);
        when(mpsLineMapper.selectById(300L)).thenThrow(new IllegalStateException("db down"));
        ChangeLine line = changeLine(201L, 101L, "MPS_LINE", 300L, "planQty");
        Method applyLine = PlanChangeServiceImpl.class
                .getDeclaredMethod("applyLine", ChangeLine.class, String.class);
        applyLine.setAccessible(true);

        ListAppender<ILoggingEvent> appender = attach(PlanChangeServiceImpl.class);
        Object reason;
        try
        {
            reason = applyLine.invoke(service, line, "tester");
        }
        finally
        {
            detach(PlanChangeServiceImpl.class, appender);
        }

        assertEquals("写回异常：db down", reason);
        ArgumentCaptor<ChangeLine> trace = ArgumentCaptor.forClass(ChangeLine.class);
        verify(lineMapper).update(trace.capture(), any());
        assertEquals(Boolean.FALSE, trace.getValue().getAppliedFlag());
        ILoggingEvent event = find(appender.list, "计划变更行写回异常");
        assertNotNull(event);
        assertTrue(event.getFormattedMessage().contains("changeId=101"));
        assertTrue(event.getFormattedMessage().contains("lineId=201"));
        assertTrue(event.getFormattedMessage().contains("bizType=MPS_LINE"));
        assertTrue(event.getFormattedMessage().contains("bizId=300"));
        assertNotNull(event.getThrowableProxy(), "日志应携带原始异常堆栈");
    }

    private ChangeOrder changeOrder(Long id, String changeNo, String sourceDocType, Long sourceDocId)
    {
        ChangeOrder order = new ChangeOrder();
        order.setId(id);
        order.setChangeNo(changeNo);
        order.setSourceDocType(sourceDocType);
        order.setSourceDocId(sourceDocId);
        return order;
    }

    private ChangeLine changeLine(Long id, Long changeId, String bizType, Long bizId, String fieldName)
    {
        ChangeLine line = new ChangeLine();
        line.setId(id);
        line.setChangeId(changeId);
        line.setLineNo(10);
        line.setBizType(bizType);
        line.setBizId(bizId);
        line.setFieldName(fieldName);
        return line;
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

    private static final class TestTransactionManager extends AbstractPlatformTransactionManager
    {
        @Override
        protected Object doGetTransaction()
        {
            return new Object();
        }

        @Override
        protected void doBegin(Object transaction, TransactionDefinition definition)
        {
        }

        @Override
        protected void doCommit(DefaultTransactionStatus status)
        {
        }

        @Override
        protected void doRollback(DefaultTransactionStatus status)
        {
        }
    }
}
