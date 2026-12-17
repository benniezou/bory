package com.bory.web.controller.dataproc.sqldev;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.util.Map;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.dataproc.domain.DispatchLog;
import com.bory.dataproc.domain.dto.DataMappingRequest;
import com.bory.dataproc.service.IDispatchLogService;
import com.bory.dataproc.service.IDispatchSqlExecutorService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.slf4j.LoggerFactory;

/**
 * B-01 验收：手动数据映射失败响应与 dispatch_run_log 失败原因同步净化，日志保留原栈。
 */
class DispatchSqlExecutorControllerErrorSanitizationTest
{
    private static final String RAW_JDBC_ERROR =
            "Communications link failure jdbc:mysql://10.0.0.8:3306/secret";

    private IDispatchSqlExecutorService sqlExecutorService;

    private IDispatchLogService runLogService;

    private DispatchSqlExecutorController controller;

    private Logger controllerLogger;

    private ListAppender<ILoggingEvent> appender;

    @BeforeEach
    void setUp() throws Exception
    {
        sqlExecutorService = mock(IDispatchSqlExecutorService.class);
        runLogService = mock(IDispatchLogService.class);
        controller = new DispatchSqlExecutorController();
        inject("sqlExecutorService", sqlExecutorService);
        inject("runLogService", runLogService);

        controllerLogger = (Logger) LoggerFactory.getLogger(DispatchSqlExecutorController.class);
        appender = new ListAppender<>();
        appender.start();
        controllerLogger.addAppender(appender);
    }

    @AfterEach
    void tearDown()
    {
        controllerLogger.detachAppender(appender);
        appender.stop();
    }

    private void inject(String field, Object value) throws Exception
    {
        Field f = DispatchSqlExecutorController.class.getDeclaredField(field);
        f.setAccessible(true);
        f.set(controller, value);
    }

    private DataMappingRequest request()
    {
        DataMappingRequest request = new DataMappingRequest();
        request.setSourceName("src-main");
        request.setSourceDatabase("source_db");
        request.setSourceSql("select 1");
        request.setTargetSourceName("dst-main");
        request.setTargetDatabase("target_db");
        request.setTargetTable("target_table");
        return request;
    }

    @Test
    @DisplayName("B01-TC-06a ServiceException 业务文案：响应与运行日志同步使用业务提示")
    @SuppressWarnings("unchecked")
    void serviceExceptionKeepsBusinessMessageInResponseAndRunLog()
    {
        when(sqlExecutorService.executeDataMapping(any()))
                .thenThrow(new ServiceException("源端连接失败，请检查数据源配置"));

        AjaxResult result;
        try (MockedStatic<SecurityUtils> su = mockStatic(SecurityUtils.class))
        {
            su.when(SecurityUtils::getUsername).thenReturn("tester");
            result = controller.executeDataMapping(request());
        }

        assertEquals(500, result.get(AjaxResult.CODE_TAG));
        assertEquals("源端连接失败，请检查数据源配置", result.get(AjaxResult.MSG_TAG));
        ArgumentCaptor<DispatchLog> captor = ArgumentCaptor.forClass(DispatchLog.class);
        verify(runLogService).insertDispatchLog(captor.capture());
        DispatchLog row = captor.getValue();
        assertEquals("源端连接失败，请检查数据源配置", row.getErrorMsg());
        assertEquals("FAILED", row.getPhase());
        assertEquals("tester", row.getCreateBy());
    }

    @Test
    @DisplayName("B01-TC-06b 未受控异常：响应与运行日志固定文案，不含 JDBC URL，日志保留堆栈")
    @SuppressWarnings("unchecked")
    void uncontrolledExceptionIsSanitizedEverywhereAndLogged()
    {
        when(sqlExecutorService.executeDataMapping(any())).thenThrow(new RuntimeException(RAW_JDBC_ERROR));

        AjaxResult result;
        try (MockedStatic<SecurityUtils> su = mockStatic(SecurityUtils.class))
        {
            su.when(SecurityUtils::getUsername).thenReturn("tester");
            result = controller.executeDataMapping(request());
        }

        assertEquals(500, result.get(AjaxResult.CODE_TAG));
        assertEquals("数据映射执行失败，请联系管理员", result.get(AjaxResult.MSG_TAG));
        assertFalse(String.valueOf(result.get(AjaxResult.MSG_TAG)).contains("jdbc:mysql"));

        ArgumentCaptor<DispatchLog> captor = ArgumentCaptor.forClass(DispatchLog.class);
        verify(runLogService).insertDispatchLog(captor.capture());
        DispatchLog row = captor.getValue();
        assertEquals("数据映射执行失败，请联系管理员", row.getErrorMsg());
        assertFalse(row.getErrorMsg().contains("10.0.0.8"));
        assertEquals("FAILED", row.getPhase());

        boolean logged = appender.list.stream().anyMatch(e -> e.getFormattedMessage().contains("source=src-main")
                && e.getFormattedMessage().contains("target=dst-main")
                && e.getThrowableProxy() != null
                && String.valueOf(e.getThrowableProxy().getMessage()).contains(RAW_JDBC_ERROR));
        assertTrue(logged, "应记录含源/目标名与完整原始异常堆栈的 error 日志");
    }

    @Test
    @DisplayName("B01-TC-06c 成功路径响应结构不变")
    @SuppressWarnings("unchecked")
    void successPathRemainsUnchanged()
    {
        when(sqlExecutorService.executeDataMapping(any()))
                .thenReturn(Map.of("successCount", 2, "failCount", 0, "rowsRead", 2, "batchCount", 1, "wmTo", "2026-12-18"));
        AjaxResult result;
        try (MockedStatic<SecurityUtils> su = mockStatic(SecurityUtils.class))
        {
            su.when(SecurityUtils::getUsername).thenReturn("tester");
            result = controller.executeDataMapping(request());
        }
        assertEquals(200, result.get(AjaxResult.CODE_TAG));
        Object data = result.get("data");
        assertNotNull(data);
        ArgumentCaptor<DispatchLog> captor = ArgumentCaptor.forClass(DispatchLog.class);
        verify(runLogService).insertDispatchLog(captor.capture());
        assertEquals("DONE", captor.getValue().getPhase());
        assertEquals("2026-12-18", captor.getValue().getWmTo());
    }
}
