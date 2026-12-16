package com.bory.mes.production.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.bory.common.exception.ServiceException;
import com.bory.mes.production.domain.MrpPlanRun;
import com.bory.mes.production.mapper.MrpPlanMapper;
import com.bory.mes.production.mapper.MrpPlanRunMapper;
import com.bory.mes.production.service.IMrpService;
import com.bory.mes.production.service.MrpRunRecorder;
import com.bory.mes.production.service.MrpWriteGuard;
import com.bory.mes.production.service.impl.MrpPlanServiceImpl;
import com.bory.system.service.IBusinessCodeService;
import com.bory.system.service.ISysDeleteLogService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * MRP 失败收尾（runRecorder.finishFailure）自身失败时，不得覆盖引擎抛出的原始异常，
 * 保证调用方拿到的是业务失败而非收尾故障。
 */
@ExtendWith(MockitoExtension.class)
class MrpPlanRunFailurePreservesCauseTest
{
    private static final Long PLAN_ID = 77L;

    private static final Long RUN_ID = 9001L;

    @Mock
    private MrpPlanMapper planMapper;

    @Mock
    private MrpPlanRunMapper runMapper;

    @Mock
    private IMrpService mrpService;

    @Mock
    private MrpRunRecorder runRecorder;

    @Mock
    private MrpWriteGuard writeGuard;

    @Mock
    private IBusinessCodeService businessCodeService;

    @Mock
    private ISysDeleteLogService deleteLogService;

    @InjectMocks
    private MrpPlanServiceImpl mrpPlanService;

    @Test
    void recorderFailureDoesNotMaskOriginalServiceException()
    {
        MrpPlanRun run = new MrpPlanRun();
        run.setId(RUN_ID);
        when(runRecorder.start(eq(PLAN_ID), eq("tester"), eq("MANUAL"), eq("MANUAL"), any(), any()))
                .thenReturn(run);
        ServiceException original = new ServiceException("引擎失败");
        when(mrpService.runGlobalMrp("tester", RUN_ID)).thenThrow(original);
        doThrow(new RuntimeException("收尾库不可用")).when(runRecorder)
                .finishFailure(eq(RUN_ID), eq(PLAN_ID), eq(original), eq("tester"));

        ServiceException thrown = assertThrows(ServiceException.class,
                () -> mrpPlanService.runPlan(PLAN_ID, "tester"));

        assertSame(original, thrown);
        verify(runRecorder).finishFailure(RUN_ID, PLAN_ID, original, "tester");
    }

    @Test
    void recorderFailureDoesNotMaskNonServiceExceptionWrapping()
    {
        MrpPlanRun run = new MrpPlanRun();
        run.setId(RUN_ID);
        when(runRecorder.start(eq(PLAN_ID), eq("tester"), eq("MANUAL"), eq("MANUAL"), any(), any()))
                .thenReturn(run);
        when(mrpService.runGlobalMrp("tester", RUN_ID)).thenThrow(new IllegalStateException("db down"));
        doThrow(new RuntimeException("收尾库不可用")).when(runRecorder)
                .finishFailure(eq(RUN_ID), eq(PLAN_ID), any(Throwable.class), eq("tester"));

        ServiceException thrown = assertThrows(ServiceException.class,
                () -> mrpPlanService.runPlan(PLAN_ID, "tester"));

        assertTrue(thrown.getMessage().contains("MRP 运算失败：db down"), thrown.getMessage());
    }
}
