package com.bory.web.controller.dataproc.dispatch;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.bory.common.core.domain.AjaxResult;
import com.bory.quartz.domain.ScheduleJob;
import com.bory.quartz.service.IScheduleJobService;

/**
 * P4-027：DI 任务状态端点只接受 0（恢复）/1（暂停），
 * 非法值必须返回业务错误且不触碰调度器。
 */
class DispatchSettingControllerJobStatusTest
{
    private IScheduleJobService jobService;

    private DispatchSettingController controller;

    @BeforeEach
    void setUp()
    {
        jobService = mock(IScheduleJobService.class);
        controller = new DispatchSettingController();
        ReflectionTestUtils.setField(controller, "jobService", jobService);
    }

    @Test
    void rejectsIllegalStatusWithoutTouchingScheduler() throws Exception
    {
        ScheduleJob db = diJob();
        when(jobService.selectJobById(11L)).thenReturn(db);

        AjaxResult result = controller.changeJobStatus(request("9"));

        assertEquals(500, result.get(AjaxResult.CODE_TAG));
        assertTrue(result.get(AjaxResult.MSG_TAG).toString().contains("任务状态"));
        verify(jobService, never()).changeStatus(any(ScheduleJob.class));
    }

    @Test
    void acceptsPauseAndResume() throws Exception
    {
        when(jobService.selectJobById(11L)).thenReturn(diJob());

        assertEquals(200, controller.changeJobStatus(request("1")).get(AjaxResult.CODE_TAG));
        assertEquals(200, controller.changeJobStatus(request("0")).get(AjaxResult.CODE_TAG));
    }

    private ScheduleJob diJob()
    {
        ScheduleJob job = new ScheduleJob();
        job.setJobId(11L);
        job.setJobGroup("DI_DISPATCH");
        job.setStatus("0");
        return job;
    }

    private ScheduleJob request(String status)
    {
        ScheduleJob job = new ScheduleJob();
        job.setJobId(11L);
        job.setStatus(status);
        return job;
    }
}
