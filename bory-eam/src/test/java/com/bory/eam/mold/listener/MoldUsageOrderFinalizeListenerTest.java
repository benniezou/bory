package com.bory.eam.mold.listener;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.bory.common.event.ProductionOrderStatusEvent;
import com.bory.common.exception.ServiceException;
import com.bory.eam.mold.domain.MoldUsage;
import com.bory.eam.mold.domain.dto.FinishUsageDTO;
import com.bory.eam.mold.service.IMoldUsageService;

/**
 * 生产工单终态自动下模（EAM-00-B B3：MES 事件 → EAM 单写累计）。
 * <p>
 * 口径：到 COMPLETED/CLOSED/CANCELLED 的工单，其进行中 PRODUCTION 使用记录逐条走
 * {@code finishUsage} 结算（OUTPUT_QTY 取系统自动值）；COUNTER 计量无法自动取结束读数，
 * 跳过并 WARN 留痕； PARTIAL_COMPLETED/其余状态不动模具。结算异常照抛——与报工/完工
 * 同事务，联动失败不允许留下"工单已终、模具仍占用"的不一致（同 AssetScrapEquipmentListener 先例）。
 * </p>
 *
 * @author bory
 * @date 2026-12-25
 */
@ExtendWith(MockitoExtension.class)
class MoldUsageOrderFinalizeListenerTest
{
    @Mock
    private IMoldUsageService moldUsageService;

    @InjectMocks
    private MoldUsageOrderFinalizeListener listener;

    private static MoldUsage using(Long id, String lifeMethod)
    {
        MoldUsage usage = new MoldUsage();
        usage.setId(id);
        usage.setMoldId(id + 1);
        usage.setUsageNo("MU-" + id);
        usage.setUsageType("PRODUCTION");
        usage.setLifeMethod(lifeMethod);
        usage.setStatus("USING");
        usage.setProductionOrderId(800L);
        return usage;
    }

    private static ProductionOrderStatusEvent event(String eventCode, String toMoStatus)
    {
        return new ProductionOrderStatusEvent(800L, "MO-20251225-001", eventCode,
                "IN_PROGRESS", toMoStatus, "zhangsan");
    }

    @Test
    void completedOrderSettlesOpenOutputQtyUsageWithAutoValue()
    {
        when(moldUsageService.selectOpenProductionsByOrder(800L))
                .thenReturn(List.of(using(601L, "OUTPUT_QTY")));

        listener.onMoStatusChanged(event(ProductionOrderStatusEvent.EVENT_COMPLETE, "COMPLETED"));

        ArgumentCaptor<FinishUsageDTO> captor = ArgumentCaptor.forClass(FinishUsageDTO.class);
        verify(moldUsageService).finishUsage(captor.capture(), eq("zhangsan"));
        FinishUsageDTO dto = captor.getValue();
        assertEquals(601L, dto.getUsageId());
        assertNull(dto.getOutputQty(), "自动下模必须取系统基线差，不得预设车间确认值");
        assertNull(dto.getEndCounter());
        assertNull(dto.getAdjustReason());
    }

    @Test
    void closedAndCancelledOrdersAlsoSettle()
    {
        when(moldUsageService.selectOpenProductionsByOrder(800L))
                .thenReturn(List.of(using(602L, "OUTPUT_QTY")));

        listener.onMoStatusChanged(event(ProductionOrderStatusEvent.EVENT_CLOSE, "CLOSED"));
        listener.onMoStatusChanged(event(ProductionOrderStatusEvent.EVENT_VOID, "CANCELLED"));

        verify(moldUsageService, times(2)).finishUsage(any(FinishUsageDTO.class), eq("zhangsan"));
    }

    @Test
    void partialCompletionKeepsMoldMounted()
    {
        listener.onMoStatusChanged(event(ProductionOrderStatusEvent.EVENT_COMPLETE, "PARTIAL_COMPLETED"));

        verifyNoInteractions(moldUsageService);
    }

    @Test
    void nonTerminalStatusesIgnored()
    {
        listener.onMoStatusChanged(event(ProductionOrderStatusEvent.EVENT_REPORT, "IN_PROGRESS"));
        listener.onMoStatusChanged(event(ProductionOrderStatusEvent.EVENT_PAUSE, "PAUSED"));
        listener.onMoStatusChanged(event(ProductionOrderStatusEvent.EVENT_RESUME, "RELEASED"));

        verifyNoInteractions(moldUsageService);
    }

    @Test
    void nullEventOrOrderTouchesNothing()
    {
        listener.onMoStatusChanged(null);
        listener.onMoStatusChanged(new ProductionOrderStatusEvent(null, null,
                ProductionOrderStatusEvent.EVENT_CLOSE, "IN_PROGRESS", "CLOSED", "zhangsan"));

        verifyNoInteractions(moldUsageService);
    }

    @Test
    void counterUsageSkippedWithWarnAndStillSettlesOthers()
    {
        when(moldUsageService.selectOpenProductionsByOrder(800L))
                .thenReturn(List.of(using(603L, "COUNTER"), using(604L, "OUTPUT_QTY")));

        ListAppenderHolder holder = new ListAppenderHolder();
        try
        {
            listener.onMoStatusChanged(event(ProductionOrderStatusEvent.EVENT_COMPLETE, "COMPLETED"));

            ArgumentCaptor<FinishUsageDTO> captor = ArgumentCaptor.forClass(FinishUsageDTO.class);
            verify(moldUsageService, times(1)).finishUsage(captor.capture(), eq("zhangsan"));
            assertEquals(604L, captor.getValue().getUsageId(), "COUNTER 记录不得自动结算");
            assertTrue(holder.messages().stream()
                            .anyMatch(m -> m.contains("MU-603") && m.contains("结束读数")),
                    "跳过 COUNTER 记录必须 WARN 留痕（含使用单号与原因）");
        }
        finally
        {
            holder.detach();
        }
    }

    @Test
    void settlementFailurePropagatesToRollBackOrderStatusChange()
    {
        when(moldUsageService.selectOpenProductionsByOrder(800L))
                .thenReturn(List.of(using(605L, "OUTPUT_QTY")));
        doThrow(new ServiceException("模具不存在或已删除：606"))
                .when(moldUsageService).finishUsage(any(FinishUsageDTO.class), eq("zhangsan"));

        assertThrows(ServiceException.class,
                () -> listener.onMoStatusChanged(event(ProductionOrderStatusEvent.EVENT_COMPLETE, "COMPLETED")));
    }

    @Test
    void blankOperatorFallsBackToSystem()
    {
        when(moldUsageService.selectOpenProductionsByOrder(800L))
                .thenReturn(List.of(using(606L, "OUTPUT_QTY")));

        listener.onMoStatusChanged(new ProductionOrderStatusEvent(800L, "MO-1",
                ProductionOrderStatusEvent.EVENT_CLOSE, "IN_PROGRESS", "CLOSED", " "));

        verify(moldUsageService).finishUsage(any(FinishUsageDTO.class), eq("system"));
    }

    /** logback ListAppender 挂载工具（同 EamEquipmentImportDuplicateKeyTest 口径） */
    private static final class ListAppenderHolder
    {
        private final ch.qos.logback.classic.Logger logger;
        private final ch.qos.logback.core.read.ListAppender<ch.qos.logback.classic.spi.ILoggingEvent> appender;

        ListAppenderHolder()
        {
            logger = (ch.qos.logback.classic.Logger)
                    org.slf4j.LoggerFactory.getLogger(MoldUsageOrderFinalizeListener.class);
            appender = new ch.qos.logback.core.read.ListAppender<>();
            appender.start();
            logger.addAppender(appender);
        }

        List<String> messages()
        {
            return appender.list.stream().map(e -> e.getFormattedMessage()).toList();
        }

        void detach()
        {
            logger.detachAppender(appender);
            appender.stop();
        }
    }
}
