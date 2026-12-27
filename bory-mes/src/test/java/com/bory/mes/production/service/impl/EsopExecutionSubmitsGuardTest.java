package com.bory.mes.production.service.impl;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import com.bory.mes.production.domain.MesEsopExecution;
import com.bory.mes.production.domain.MesEsopExecutionStep;
import com.bory.mes.production.domain.MesEsopExecutionStepDetail;
import com.bory.mes.production.mapper.MesEsopEvidenceMapper;
import com.bory.mes.production.mapper.MesEsopExecutionMapper;
import com.bory.mes.production.mapper.MesEsopExecutionStepDetailMapper;
import com.bory.mes.production.mapper.MesEsopExecutionStepMapper;
import com.bory.mes.production.mapper.MesEsopMatchItemMapper;
import com.bory.mes.production.mapper.MesEsopMatchMapper;
import com.bory.mes.production.service.esop.EsopSnapshotService;

import org.apache.ibatis.builder.MapperBuilderAssistant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 步骤追加提交明细只读端点守卫（FE-07 K01/H04）：归属校验（步骤必须属于该执行），
 * 命中后按提交时间升序全量返回（同刻按 submission_no 链序），不做覆盖式读写。
 */
class EsopExecutionSubmitsGuardTest
{
    private MesEsopExecutionStepMapper stepMapper;
    private MesEsopExecutionStepDetailMapper detailMapper;
    private EsopExecutionServiceImpl service;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp()
    {
        for (Class<?> c : List.of(MesEsopExecution.class, MesEsopExecutionStep.class,
                MesEsopExecutionStepDetail.class))
        {
            TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), c);
        }
        stepMapper = mock(MesEsopExecutionStepMapper.class);
        detailMapper = mock(MesEsopExecutionStepDetailMapper.class);
        service = new EsopExecutionServiceImpl(mock(MesEsopMatchMapper.class),
                mock(MesEsopMatchItemMapper.class), mock(MesEsopExecutionMapper.class),
                stepMapper, detailMapper, mock(MesEsopEvidenceMapper.class),
                mock(ObjectProvider.class), new EsopSnapshotService());
    }

    private static MesEsopExecutionStepDetail detail(int no, LocalDateTime at, String value)
    {
        MesEsopExecutionStepDetail d = new MesEsopExecutionStepDetail();
        d.setId((long) (500 + no));
        d.setExecutionStepId(700L);
        d.setSubmissionNo(no);
        d.setSubmittedAt(at);
        d.setMeasuredValue(value);
        return d;
    }

    @Test
    void returnsAllSubmissionsForOwnedStep()
    {
        MesEsopExecutionStep step = new MesEsopExecutionStep();
        step.setId(700L);
        step.setExecutionId(800L);
        when(stepMapper.selectById(700L)).thenReturn(step);
        List<MesEsopExecutionStepDetail> details = List.of(
                detail(1, LocalDateTime.of(2026, 12, 28, 9, 0, 0), "10.1"),
                detail(2, LocalDateTime.of(2026, 12, 28, 9, 5, 0), "10.4"));
        when(detailMapper.selectList(any())).thenReturn(details);

        List<MesEsopExecutionStepDetail> out = service.listStepSubmits(800L, 700L);
        assertEquals(2, out.size());
        assertEquals("10.1", out.get(0).getMeasuredValue()); // 首次失败值不被重测覆盖（H04 只读回显）
        assertEquals(1, out.get(0).getSubmissionNo());
    }

    @Test
    void rejectsForeignOrMissingStep()
    {
        MesEsopExecutionStep step = new MesEsopExecutionStep();
        step.setId(700L);
        step.setExecutionId(801L); // 属于别的执行
        when(stepMapper.selectById(700L)).thenReturn(step);
        ServiceException cross = assertThrows(ServiceException.class, () -> service.listStepSubmits(800L, 700L));
        assertTrue(cross.getMessage().contains("不属于执行"));

        when(stepMapper.selectById(999L)).thenReturn(null);
        assertThrows(ServiceException.class, () -> service.listStepSubmits(800L, 999L));
        assertThrows(ServiceException.class, () -> service.listStepSubmits(null, 700L));
    }
}
