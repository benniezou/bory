package com.bory.web.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.domain.entity.User;
import com.bory.common.core.domain.model.LoginUser;
import com.bory.print.domain.Job;
import com.bory.print.domain.Template;
import com.bory.print.service.IJobService;
import com.bory.print.service.IRenderService;
import com.bory.print.service.ITemplateService;
import com.bory.purchase.domain.PurchaseOrder;
import com.bory.purchase.service.IPurchaseOrderService;
import com.bory.quartz.domain.ScheduleJob;
import com.bory.quartz.service.IScheduleJobService;
import com.bory.system.service.IUserService;
import com.bory.web.controller.dataproc.dispatch.DispatchSettingController;
import com.bory.web.controller.print.job.BizController;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * C-04 切片的 bory-admin 测试：DI 调度配置中心与打印业务入口异常日志保留上下文和堆栈。
 */
class C04AdminControllerLoggingTest
{
    @BeforeEach
    void clearSecurityContext()
    {
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void restoreSecurityContext()
    {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("修改 DI 调度任务状态失败：返回错误并记录上下文与堆栈")
    void dispatchChangeStatusFailureLogsContextAndThrowable() throws Exception
    {
        DispatchSettingController controller = new DispatchSettingController();
        IScheduleJobService jobService = mock(IScheduleJobService.class);
        inject(controller, "jobService", jobService);
        ScheduleJob db = diJob(5L, "DI同步任务");
        when(jobService.selectJobById(5L)).thenReturn(db);
        doThrow(new IllegalStateException("quartz down")).when(jobService).changeStatus(any());
        ScheduleJob request = new ScheduleJob();
        request.setJobId(5L);
        request.setStatus("1");

        ListAppender<ILoggingEvent> appender = attach(DispatchSettingController.class);
        AjaxResult result;
        try
        {
            result = controller.changeJobStatus(request);
        }
        finally
        {
            detach(DispatchSettingController.class, appender);
        }

        assertTrue(result.isError());
        assertEquals("状态修改失败: quartz down", result.get("msg"));
        ILoggingEvent event = find(appender.list, "修改 DI 调度任务状态失败");
        assertNotNull(event);
        assertTrue(event.getFormattedMessage().contains("jobId=5"));
        assertTrue(event.getFormattedMessage().contains("jobName=DI同步任务"));
        assertTrue(event.getFormattedMessage().contains("status=1"));
        assertNotNull(event.getThrowableProxy(), "日志应携带原始异常堆栈");
    }

    @Test
    @DisplayName("立即执行 DI 调度任务失败：返回错误并记录上下文与堆栈")
    void dispatchRunJobFailureLogsContextAndThrowable() throws Exception
    {
        DispatchSettingController controller = new DispatchSettingController();
        IScheduleJobService jobService = mock(IScheduleJobService.class);
        inject(controller, "jobService", jobService);
        ScheduleJob db = diJob(6L, "DI立即执行任务");
        when(jobService.selectJobById(6L)).thenReturn(db);
        when(jobService.run(any())).thenThrow(new IllegalStateException("trigger down"));

        ListAppender<ILoggingEvent> appender = attach(DispatchSettingController.class);
        AjaxResult result;
        try
        {
            result = controller.runJob(6L);
        }
        finally
        {
            detach(DispatchSettingController.class, appender);
        }

        assertTrue(result.isError());
        assertEquals("执行失败: trigger down", result.get("msg"));
        ILoggingEvent event = find(appender.list, "立即执行 DI 调度任务失败");
        assertNotNull(event);
        assertTrue(event.getFormattedMessage().contains("jobId=6"));
        assertTrue(event.getFormattedMessage().contains("jobName=DI立即执行任务"));
        assertNotNull(event.getThrowableProxy(), "日志应携带原始异常堆栈");
    }

    @Test
    @DisplayName("打印任务渲染失败：保留待打印任务并记录上下文与堆栈")
    void printRenderFailureKeepsJobAndLogsContextAndThrowable() throws Exception
    {
        BizController controller = new BizController();
        ITemplateService templateService = mock(ITemplateService.class);
        IPurchaseOrderService purchaseOrderService = mock(IPurchaseOrderService.class);
        IJobService printJobService = mock(IJobService.class);
        IRenderService printRenderService = mock(IRenderService.class);
        IUserService userService = mock(IUserService.class);
        inject(controller, "printTemplateService", templateService);
        inject(controller, "purchaseOrderService", purchaseOrderService);
        inject(controller, "printJobService", printJobService);
        inject(controller, "printRenderService", printRenderService);
        inject(controller, "userService", userService);

        Template template = new Template();
        template.setId(1L);
        when(templateService.selectActiveTemplateByBizType("PURCHASE_ORDER")).thenReturn(template);
        PurchaseOrder order = new PurchaseOrder();
        order.setId(10L);
        order.setPoNo("PO001");
        when(purchaseOrderService.selectOrderById(10L)).thenReturn(order);
        when(printJobService.createJob(any(Job.class))).thenAnswer(invocation -> {
            Job created = invocation.getArgument(0);
            created.setId(99L);
            return created;
        });
        when(printRenderService.renderJob(anyLong(), anyString()))
                .thenThrow(new IllegalStateException("模板渲染失败"));

        User user = new User();
        user.setUserId(7L);
        user.setUserName("tester");
        LoginUser loginUser = new LoginUser(7L, 100L, user, Collections.emptySet());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(loginUser, null));

        ListAppender<ILoggingEvent> appender = attach(BizController.class);
        AjaxResult result;
        try
        {
            result = controller.printPurchaseOrder(10L, null, null);
        }
        finally
        {
            detach(BizController.class, appender);
        }

        assertFalse(result.isError());
        @SuppressWarnings("unchecked")
        Map<String, Object> data = (Map<String, Object>) result.get("data");
        assertNotNull(data);
        assertEquals("模板渲染失败", data.get("renderError"));
        Job kept = (Job) data.get("job");
        assertNotNull(kept);
        assertEquals(99L, kept.getId());
        ILoggingEvent event = find(appender.list, "打印任务渲染失败");
        assertNotNull(event);
        assertTrue(event.getFormattedMessage().contains("jobId=99"));
        assertTrue(event.getFormattedMessage().contains("bizType=PURCHASE_ORDER"));
        assertTrue(event.getFormattedMessage().contains("bizNo=PO001"));
        assertNotNull(event.getThrowableProxy(), "日志应携带原始异常堆栈");
    }

    private ScheduleJob diJob(Long jobId, String jobName)
    {
        ScheduleJob job = new ScheduleJob();
        job.setJobId(jobId);
        job.setJobName(jobName);
        job.setJobGroup("DI_DISPATCH");
        job.setStatus("0");
        return job;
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
}
