package com.bory.web.controller.monitor.ops;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Method;
import java.util.List;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.enums.BusinessType;
import com.bory.common.exception.ServiceException;
import com.bory.qms.outbox.domain.OutboxDeadLetterVo;
import com.bory.qms.outbox.service.IQualityOutboxService;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;

/**
 * N-182 剩余项：死信列表与人工重投的运维出口。
 *
 * <p>只读列表沿用 {@code monitor:server:list}（与 {@link OutboxMetricsController} 同口径，不新增菜单数据），
 * 重投是写操作，单独一个权限点，可以只给运维而不给业务角色。重投走 {@code sys_oper_log} 留痕——
 * {@code qm_integration_outbox} 没有操作人列，补列属 DDL 需另行授权。</p>
 */
class OutboxOpsControllerTest
{
    @Test
    void deadListIsReadOnlyAndReusesServerMonitorPermission() throws Exception
    {
        assertArrayEqualsMapping(OutboxOpsController.class.getAnnotation(RequestMapping.class), "/monitor/outbox");

        Method method = OutboxOpsController.class.getMethod("dead", Integer.class);
        assertArrayEqualsMapping(method.getAnnotation(GetMapping.class), "/dead");
        assertEquals("@ss.hasPermi('monitor:server:list')", permissionOf(method));
        assertTrue(method.getAnnotation(Log.class) == null,
                "只读列表不该挂操作日志——每次刷新面板都写一条日志，噪音会把真正的重投留痕埋掉");
    }

    @Test
    void replayHasItsOwnPermissionAndLeavesAuditTrail() throws Exception
    {
        Method method = OutboxOpsController.class.getMethod("replay", Long.class);

        assertArrayEqualsMapping(method.getAnnotation(PostMapping.class), "/{id}/replay");
        assertEquals("@ss.hasPermi('monitor:outbox:replay')", permissionOf(method),
                "重投与只读列表共用权限点等于把写能力发给所有能看监控的人");

        Log log = method.getAnnotation(Log.class);
        assertNotNull(log, "重投没有操作日志注解，事后无从追溯是谁放回的事件");
        assertEquals(BusinessType.UPDATE, log.businessType());

        assertNotNull(method.getAnnotation(RepeatSubmit.class),
                "重投没有防重复提交，连点会把 retry_count 已清零的行反复放回队列");
    }

    @Test
    void deadListReturnsServiceWindowVerbatim()
    {
        IQualityOutboxService service = mock(IQualityOutboxService.class);
        List<OutboxDeadLetterVo> window = List.of(new OutboxDeadLetterVo());
        when(service.selectDeadLetters(30)).thenReturn(window);

        AjaxResult result = controller(service).dead(30);

        assertTrue(result.isSuccess());
        assertSame(window, result.get(AjaxResult.DATA_TAG));
        verify(service).selectDeadLetters(30);
    }

    /** 空 limit 由服务侧收窄成默认窗口，控制器不自造第二个上限常量。 */
    @Test
    void deadListLeavesDefaultWindowToTheService()
    {
        IQualityOutboxService service = mock(IQualityOutboxService.class);
        when(service.selectDeadLetters(null)).thenReturn(List.of());

        controller(service).dead(null);

        verify(service).selectDeadLetters(null);
    }

    @Test
    void replayReportsSuccessOnlyWhenTheRowWasRevived()
    {
        IQualityOutboxService service = mock(IQualityOutboxService.class);
        when(service.requeueForReplay(88L)).thenReturn(1);

        assertTrue(controller(service).replay(88L).isSuccess());
        verify(service).requeueForReplay(88L);
    }

    @Test
    void zeroRowReplayIsAnErrorNotASilentSuccess()
    {
        IQualityOutboxService service = mock(IQualityOutboxService.class);
        when(service.requeueForReplay(89L)).thenReturn(0);

        ServiceException error = assertThrows(ServiceException.class, () -> controller(service).replay(89L));
        assertTrue(error.getMessage().contains("DEAD"),
                "重投失败的提示要点明可重投的状态，否则运维只会反复点同一个按钮: " + error.getMessage());
        verify(service, never()).enqueue(any(), any(), any(), any(), any());
    }

    // ---------- 夹具 ----------

    private static OutboxOpsController controller(IQualityOutboxService service)
    {
        OutboxOpsController controller = new OutboxOpsController();
        ReflectionTestUtils.setField(controller, "qualityOutboxService", service);
        return controller;
    }

    private static String permissionOf(Method method)
    {
        PreAuthorize preAuthorize = method.getAnnotation(PreAuthorize.class);
        assertNotNull(preAuthorize, method.getName() + " 缺 @PreAuthorize，运维写出口不能裸奔");
        return preAuthorize.value();
    }

    private static void assertArrayEqualsMapping(Object holder, String expected)
    {
        String[] value = holder instanceof RequestMapping mapping ? mapping.value()
                : holder instanceof GetMapping get ? get.value()
                : holder instanceof PostMapping post ? post.value()
                : null;
        assertNotNull(value, holder + " 缺路径注解");
        assertEquals(List.of(expected), List.of(value));
    }
}
