package com.bory.dataproc.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;

import com.bory.common.exception.ServiceException;
import com.bory.common.utils.DistributedLockUtils;
import com.bory.common.utils.SecurityUtils;
import com.bory.dataproc.config.DispatchSyncSettings;
import com.bory.dataproc.domain.DispatchInfo;
import com.bory.dataproc.domain.DispatchLog;
import com.bory.dataproc.domain.dto.MappingProgressInfo;
import com.bory.dataproc.domain.dto.TransformRequest;
import com.bory.dataproc.domain.dto.TransformResult;
import com.bory.dataproc.mapper.DispatchInfoMapper;
import com.bory.dataproc.service.IDispatchFunctionService;
import com.bory.dataproc.service.IDispatchLogService;
import com.bory.dataproc.service.IDispatchSqlExecutorService;
import com.bory.dataproc.service.IDispatchSqlViewService;
import com.bory.system.service.IBusinessCodeService;
import com.bory.system.service.IUserService;

/**
 * C-04 dataproc ・ DispatchInfoServiceImpl 异常日志切片：
 * 失败/降级路径保留上下文与异常堆栈，原有返回值、失败标志和抛错语义不变。
 */
class DispatchInfoC04ExceptionLoggingTest
{
    private final Map<Logger, ListAppender<ILoggingEvent>> appenders = new HashMap<>();

    @AfterEach
    void detachLoggers()
    {
        for (Map.Entry<Logger, ListAppender<ILoggingEvent>> e : appenders.entrySet())
        {
            e.getKey().detachAppender(e.getValue());
            e.getValue().stop();
        }
        appenders.clear();
    }

    private ListAppender<ILoggingEvent> logs()
    {
        Logger logger = (Logger) LoggerFactory.getLogger(DispatchInfoServiceImpl.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        appenders.put(logger, appender);
        return appender;
    }

    private static void assertLog(ListAppender<ILoggingEvent> appender, Level level,
                                  String messagePart, Class<? extends Throwable> throwableType)
    {
        ILoggingEvent event = appender.list.stream()
                .filter(e -> e.getLevel() == level && e.getFormattedMessage().contains(messagePart))
                .findFirst().orElse(null);
        assertNotNull(event, "缺少日志[" + level + " " + messagePart + "]，实际: " + appender.list);
        assertNotNull(event.getThrowableProxy(), "日志必须携带异常堆栈: " + event.getFormattedMessage());
        assertEquals(throwableType.getName(), event.getThrowableProxy().getClassName(),
                "异常类型不符: " + event.getFormattedMessage());
    }

    private static void setField(Object target, String name, Object value) throws Exception
    {
        Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(target, value);
    }

    private static Object invoke(Object target, String name, Class<?>[] parameterTypes, Object... args) throws Exception
    {
        Method m = target.getClass().getDeclaredMethod(name, parameterTypes);
        m.setAccessible(true);
        try
        {
            return m.invoke(target, args);
        }
        catch (InvocationTargetException e)
        {
            Throwable cause = e.getCause();
            if (cause instanceof Exception)
            {
                throw (Exception) cause;
            }
            throw e;
        }
    }

    private static DispatchInfo mapping()
    {
        DispatchInfo m = new DispatchInfo();
        m.setId(1L);
        m.setName("测试映射");
        m.setSourceType("SOURCE");
        m.setSourceName("src");
        m.setSourceDatabase("sdb");
        m.setSourceTable("t_src");
        m.setTargetSourceName("dst");
        m.setTargetDatabase("tdb");
        m.setTargetTable("t_tgt");
        m.setOperationType("UPDATE");
        m.setUpdateKey("id");
        m.setSourceOutKey("id");
        m.setFieldRules("[]");
        m.setSyncMode("FULL");
        m.setMaxRowsPerRun(0);
        m.setBatchSize(2000);
        m.setAutoAddColumn("0");
        m.setStatus("0");
        m.setCreateBy("creator");
        return m;
    }

    private static DispatchInfo insertMapping()
    {
        DispatchInfo m = mapping();
        m.setOperationType("INSERT");
        m.setUpdateKey(null);
        m.setSourceOutKey(null);
        m.setFieldRules("[]");
        return m;
    }

    private DispatchInfoServiceImpl serviceWith(IDispatchSqlExecutorService sqlExecutor,
                                               IDispatchLogService logService,
                                               DispatchInfoMapper mapper) throws Exception
    {
        DispatchInfoServiceImpl svc = new DispatchInfoServiceImpl();
        if (sqlExecutor != null) setField(svc, "sqlExecutorService", sqlExecutor);
        if (logService != null) setField(svc, "sysDataMappingLogService", logService);
        if (mapper != null) setField(svc, "sysFieldMappingMapper", mapper);
        IDispatchFunctionService fn = mock(IDispatchFunctionService.class);
        when(fn.selectEnabledFunctionList()).thenReturn(Collections.emptyList());
        setField(svc, "diFieldFunctionService", fn);
        setField(svc, "diSqlViewService", mock(IDispatchSqlViewService.class));
        setField(svc, "sysUserService", mock(IUserService.class));
        return svc;
    }

    @Test
    @DisplayName("insertDispatchInfo: 无登录态申请人留空并 warn 带堆栈，仍正常插入")
    void insertApplicantUsernameFailureLogsWarn() throws Exception
    {
        ListAppender<ILoggingEvent> logs = logs();
        DispatchInfoMapper mapper = mock(DispatchInfoMapper.class);
        when(mapper.insert(any(DispatchInfo.class))).thenReturn(1);
        IDispatchSqlExecutorService sqlExecutor = mock(IDispatchSqlExecutorService.class);
        when(sqlExecutor.listTableColumns(anyString(), anyString(), anyString()))
                .thenReturn(List.of(Map.of("column_name", "id")));
        IBusinessCodeService codeService = mock(IBusinessCodeService.class);
        when(codeService.generate("DATA_DISPATCH")).thenReturn("D1");
        ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);
        DispatchInfoServiceImpl svc = serviceWith(sqlExecutor, null, mapper);
        setField(svc, "businessCodeService", codeService);
        setField(svc, "eventPublisher", publisher);
        DispatchInfo m = insertMapping();
        m.setApplicant(null);

        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUsername).thenThrow(new RuntimeException("no login"));
            assertEquals(1, svc.insertDispatchInfo(m));
        }
        assertNull(m.getApplicant());
        assertLog(logs, Level.WARN, "获取当前登录用户名失败，申请人留空", RuntimeException.class);
    }

    @Test
    @DisplayName("validateUpdateKey: 目标源不可连通时跳过并 warn 带堆栈")
    void validateUpdateKeyOfflineLogsWarn() throws Exception
    {
        ListAppender<ILoggingEvent> logs = logs();
        IDispatchSqlExecutorService sqlExecutor = mock(IDispatchSqlExecutorService.class);
        when(sqlExecutor.listTableColumns(anyString(), anyString(), anyString()))
                .thenThrow(new RuntimeException("target offline"));
        DispatchInfoServiceImpl svc = serviceWith(sqlExecutor, null, null);
        DispatchInfo m = mapping();

        invoke(svc, "validateUpdateKey", new Class<?>[] { DispatchInfo.class }, m);
        assertLog(logs, Level.WARN,
                "跳过 update_key 校验（目标源不可连通）: dispatchId=1, targetTable=t_tgt",
                RuntimeException.class);
    }

    @Test
    @DisplayName("validateUpdateKey: 列信息缺失仍原样抛 ServiceException（A 合规不吞噬）")
    void validateUpdateKeyMissingColumnsStillThrows()
    {
        IDispatchSqlExecutorService sqlExecutor = mock(IDispatchSqlExecutorService.class);
        when(sqlExecutor.listTableColumns(anyString(), anyString(), anyString()))
                .thenReturn(Collections.emptyList());
        DispatchInfoServiceImpl svc;
        try
        {
            svc = serviceWith(sqlExecutor, null, null);
        }
        catch (Exception e)
        {
            throw new AssertionError(e);
        }
        DispatchInfo m = mapping();
        ServiceException ex = assertThrows(ServiceException.class,
                () -> invoke(svc, "validateUpdateKey", new Class<?>[] { DispatchInfo.class }, m));
        assertTrue(ex.getMessage().contains("目标表不存在或无列信息"));
    }

    @Test
    @DisplayName("lookupTableColumns: 反查表元数据不可用返回 null 并 warn 带堆栈")
    void lookupTableColumnsFailureLogsWarn() throws Exception
    {
        ListAppender<ILoggingEvent> logs = logs();
        IDispatchSqlExecutorService sqlExecutor = mock(IDispatchSqlExecutorService.class);
        when(sqlExecutor.listTableColumns(anyString(), anyString(), anyString()))
                .thenThrow(new RuntimeException("lookup offline"));
        DispatchInfoServiceImpl svc = serviceWith(sqlExecutor, null, null);
        Object result = invoke(svc, "lookupTableColumns",
                new Class<?>[] { DispatchInfo.class, String.class, Map.class },
                mapping(), "ref_tbl", new HashMap<String, Set<String>>());

        assertNull(result);
        assertLog(logs, Level.WARN,
                "[字段映射] 反查表 ref_tbl 列信息不可用，跳过该项目标",
                RuntimeException.class);
    }

    @Test
    @DisplayName("unmappedProjectedColumns: 目标表列信息不可用跳过提示并 warn 带堆栈")
    void unmappedProjectedColumnsFailureLogsWarn() throws Exception
    {
        ListAppender<ILoggingEvent> logs = logs();
        IDispatchSqlExecutorService sqlExecutor = mock(IDispatchSqlExecutorService.class);
        when(sqlExecutor.listTableColumns(anyString(), anyString(), anyString()))
                .thenThrow(new RuntimeException("target meta offline"));
        DispatchInfoServiceImpl svc = serviceWith(sqlExecutor, null, null);
        Object result = invoke(svc, "unmappedProjectedColumns",
                new Class<?>[] { DispatchInfo.class, Set.class },
                mapping(), Set.of("id"));

        assertTrue(((List<?>) result).isEmpty());
        assertLog(logs, Level.WARN,
                "[字段映射] 调度 1 目标表 t_tgt 列信息不可用，跳过未映射列提示",
                RuntimeException.class);
    }

    @Test
    @DisplayName("parsedRules: 字段规则 JSON 坏掉返回 null 并 warn 带堆栈")
    void parsedRulesFailureLogsWarn() throws Exception
    {
        ListAppender<ILoggingEvent> logs = logs();
        DispatchInfoServiceImpl svc = serviceWith(null, null, null);
        DispatchInfo m = mapping();
        m.setFieldRules("{bad");

        assertNull(invoke(svc, "parsedRules", new Class<?>[] { DispatchInfo.class }, m));
        assertLog(logs, Level.WARN,
                "[字段映射] 调度 1 的字段规则 JSON 解析失败，按无法判定处理: fieldRulesLength=4",
                ServiceException.class);
    }

    @Test
    @DisplayName("sourceColumnNames: 源列信息获取失败返回 null 并 warn 带堆栈")
    void sourceColumnNamesFailureLogsWarn() throws Exception
    {
        ListAppender<ILoggingEvent> logs = logs();
        IDispatchSqlExecutorService sqlExecutor = mock(IDispatchSqlExecutorService.class);
        when(sqlExecutor.listTableColumns(anyString(), anyString(), anyString()))
                .thenThrow(new RuntimeException("source meta offline"));
        DispatchInfoServiceImpl svc = serviceWith(sqlExecutor, null, null);

        assertNull(invoke(svc, "sourceColumnNames", new Class<?>[] { DispatchInfo.class }, mapping()));
        assertLog(logs, Level.WARN,
                "[字段映射] 源列信息获取失败，跳过源列比对: dispatchId=1, sourceTable=t_src",
                RuntimeException.class);
    }

    @Test
    @DisplayName("malformedRuleTargetColumns: 字段规则 JSON 解析失败返回空并 warn 带堆栈")
    void malformedRuleTargetColumnsFailureLogsWarn() throws Exception
    {
        ListAppender<ILoggingEvent> logs = logs();
        DispatchInfoServiceImpl svc = serviceWith(null, null, null);
        DispatchInfo m = mapping();
        m.setFieldRules("{bad");

        assertTrue(((List<?>) invoke(svc, "malformedRuleTargetColumns",
                new Class<?>[] { DispatchInfo.class }, m)).isEmpty());
        assertLog(logs, Level.WARN,
                "[字段映射] 调度 1 的字段规则 JSON 解析失败，跳过目标列形状校验: fieldRulesLength=4",
                ServiceException.class);
    }

    @Test
    @DisplayName("missingTargetRequiredColumns: 规则 JSON 坏掉跳过校验并 warn 带堆栈")
    void missingTargetRequiredColumnsParseFailureLogsWarn() throws Exception
    {
        ListAppender<ILoggingEvent> logs = logs();
        DispatchInfoServiceImpl svc = serviceWith(null, null, null);
        DispatchInfo m = mapping();
        m.setOperationType("INSERT");
        m.setTargetTable("t_ins");
        m.setFieldRules("{bad");

        assertTrue(((List<?>) invoke(svc, "missingTargetRequiredColumns",
                new Class<?>[] { DispatchInfo.class }, m)).isEmpty());
        assertLog(logs, Level.WARN,
                "[字段映射] 调度 1 的字段规则 JSON 解析失败，跳过必填列校验: fieldRulesLength=4",
                ServiceException.class);
    }

    @Test
    @DisplayName("missingTargetRequiredColumns: 必填列元数据不可用跳过目标并 warn 带堆栈")
    void missingTargetRequiredColumnsMetadataFailureLogsWarn() throws Exception
    {
        ListAppender<ILoggingEvent> logs = logs();
        IDispatchSqlExecutorService sqlExecutor = mock(IDispatchSqlExecutorService.class);
        when(sqlExecutor.requiredInputColumns(anyString(), anyString(), anyString()))
                .thenThrow(new RuntimeException("required meta offline"));
        DispatchInfoServiceImpl svc = serviceWith(sqlExecutor, null, null);
        DispatchInfo m = mapping();
        m.setOperationType("INSERT");
        m.setTargetTable("t_ins");
        m.setFieldRules("[{\"sourceField\":\"a\",\"targetField\":\"a\"}]");

        assertTrue(((List<?>) invoke(svc, "missingTargetRequiredColumns",
                new Class<?>[] { DispatchInfo.class }, m)).isEmpty());
        assertLog(logs, Level.WARN,
                "[字段映射] 调度 1 目标表 t_ins 必填列元数据不可用，跳过该项目标",
                RuntimeException.class);
    }

    @Test
    @DisplayName("primaryKeyRuleOf: 规则 JSON 解析失败返回 null 并 warn 带堆栈")
    void primaryKeyRuleOfFailureLogsWarn() throws Exception
    {
        ListAppender<ILoggingEvent> logs = logs();
        DispatchInfoServiceImpl svc = serviceWith(null, null, null);

        assertNull(invoke(svc, "primaryKeyRuleOf", new Class<?>[] { String.class }, "{bad"));
        assertLog(logs, Level.WARN,
                "[字段映射] 字段规则 JSON 解析失败，跳过主键规则推导: fieldRulesLength=4",
                ServiceException.class);
    }

    @Test
    @DisplayName("调度事件发布失败: upsert/delete 均 error 带 dispatchId 与堆栈")
    void publishScheduleEventsFailureLogsError() throws Exception
    {
        ListAppender<ILoggingEvent> logs = logs();
        DispatchInfoServiceImpl svc = serviceWith(null, null, null);
        ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);
        doThrow(new RuntimeException("publish boom")).when(publisher).publishEvent(any(Object.class));
        setField(svc, "eventPublisher", publisher);

        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUsername).thenReturn("tester");
            invoke(svc, "publishScheduleUpsert", new Class<?>[] { DispatchInfo.class }, mapping());
            invoke(svc, "publishScheduleDelete", new Class<?>[] { Long.class }, 1L);
        }
        assertLog(logs, Level.ERROR,
                "数据调度Quartz任务同步事件发布失败: dispatchId=1", RuntimeException.class);
        assertLog(logs, Level.ERROR,
                "数据调度Quartz任务删除事件发布失败: dispatchId=1", RuntimeException.class);
    }

    @Test
    @DisplayName("executeFieldMappingAsync: 线程边界 Throwable 兜底 error 带 mappingId 与堆栈")
    void asyncSubmitThrowableGuardLogsError() throws Exception
    {
        ListAppender<ILoggingEvent> logs = logs();
        DispatchInfoMapper mapper = mock(DispatchInfoMapper.class);
        when(mapper.selectById(1L)).thenReturn(mapping());
        DispatchInfoServiceImpl svc = serviceWith(null, null, mapper);
        DispatchSyncSettings settings = mock(DispatchSyncSettings.class);
        when(settings.syncThreads()).thenReturn(4);
        when(settings.runlogKeepDays()).thenReturn(90);
        setField(svc, "settings", settings);
        ThreadPoolExecutor inline = new ThreadPoolExecutor(4, 4, 60L, TimeUnit.SECONDS,
                new LinkedBlockingQueue<>(10))
        {
            @Override
            public void execute(Runnable command)
            {
                command.run();
            }
        };
        setField(svc, "diExecutorRef", inline);

        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class);
             MockedStatic<DistributedLockUtils> locks = mockStatic(DistributedLockUtils.class))
        {
            security.when(SecurityUtils::getUsername).thenReturn("tester");
            locks.when(() -> DistributedLockUtils.tryLock(anyString(), any(Duration.class)))
                    .thenThrow(new AssertionError("lock boom"));
            assertNotNull(svc.executeFieldMappingAsync(1L, false));
        }
        assertLog(logs, Level.ERROR, "异步同步异常 mappingId=1", AssertionError.class);
    }

    @Test
    @DisplayName("asInt: 非数字字符串回落 0 并 warn 带 rawType 与堆栈")
    void asIntNumberFormatFailureLogsWarn() throws Exception
    {
        ListAppender<ILoggingEvent> logs = logs();
        Method m = DispatchInfoServiceImpl.class.getDeclaredMethod("asInt", Object.class);
        m.setAccessible(true);

        assertEquals(0, m.invoke(null, "abc"));
        assertLog(logs, Level.WARN,
                "结果字段整数值解析失败，按 0 处理: rawType=java.lang.String",
                NumberFormatException.class);
    }

    @Test
    @DisplayName("currentUsername: 取登录用户抛异常返回 null 并 warn 带堆栈")
    void currentUsernameFailureLogsWarn() throws Exception
    {
        ListAppender<ILoggingEvent> logs = logs();
        DispatchInfoServiceImpl svc = serviceWith(null, null, null);
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUsername).thenThrow(new RuntimeException("no auth"));
            assertNull(invoke(svc, "currentUsername", new Class<?>[0]));
        }
        assertLog(logs, Level.WARN, "获取当前登录用户失败，按无登录态处理", RuntimeException.class);
    }

    @Test
    @DisplayName("resolveOperatorId: 无登录态与账号反查失败均 warn 带堆栈，最终返回 null")
    void resolveOperatorIdLogsWarn() throws Exception
    {
        ListAppender<ILoggingEvent> logs = logs();
        DispatchInfoServiceImpl svc = serviceWith(null, null, null);
        IUserService userService = mock(IUserService.class);
        when(userService.selectUserByUserName("boom")).thenThrow(new RuntimeException("db down"));
        setField(svc, "sysUserService", userService);
        DispatchInfo m = new DispatchInfo();
        m.setCreateBy(null);

        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUserId).thenThrow(new RuntimeException("no login"));
            assertNull(invoke(svc, "resolveOperatorId",
                    new Class<?>[] { String.class, DispatchInfo.class }, "boom", m));
        }
        assertLog(logs, Level.WARN,
                "获取当前登录用户ID失败，改按账号反查操作人", RuntimeException.class);
        assertLog(logs, Level.WARN, "[DI] 解析操作人失败, username=boom", RuntimeException.class);
    }

    @Test
    @DisplayName("runMaintenanceIfDue: 日志维护失败 warn 带堆栈且不抛出")
    void runMaintenanceIfDueFailureLogsWarn() throws Exception
    {
        ListAppender<ILoggingEvent> logs = logs();
        IDispatchLogService logService = mock(IDispatchLogService.class);
        when(logService.purgeDispatchLogs(90)).thenThrow(new RuntimeException("purge boom"));
        DispatchInfoServiceImpl svc = serviceWith(null, logService, null);
        DispatchSyncSettings settings = mock(DispatchSyncSettings.class);
        when(settings.runlogKeepDays()).thenReturn(90);
        setField(svc, "settings", settings);

        invoke(svc, "runMaintenanceIfDue", new Class<?>[0]);
        assertLog(logs, Level.WARN, "运行日志维护失败", RuntimeException.class);
    }

    @Test
    @DisplayName("doExecute: 执行失败与执行日志保存失败均 error 带 mappingId/runId 与堆栈")
    void doExecuteFailureAndSaveLogFailureLogError() throws Exception
    {
        ListAppender<ILoggingEvent> logs = logs();
        DispatchInfo m = mapping();
        m.setFieldRules("{bad");
        DispatchInfoMapper mapper = mock(DispatchInfoMapper.class);
        when(mapper.selectById(1L)).thenReturn(m);
        IDispatchLogService logService = mock(IDispatchLogService.class);
        when(logService.insertDispatchLog(any(DispatchLog.class)))
                .thenThrow(new RuntimeException("log insert boom"));
        DispatchInfoServiceImpl svc = serviceWith(null, logService, mapper);

        TransformResult result;
        try (MockedStatic<DistributedLockUtils> locks = mockStatic(DistributedLockUtils.class))
        {
            locks.when(() -> DistributedLockUtils.tryLock(anyString(), any(Duration.class)))
                    .thenReturn("lock-token");
            result = (TransformResult) invoke(svc, "doExecute",
                    new Class<?>[] { Long.class, boolean.class,
                            com.bory.dataproc.domain.dto.DispatchRunProgress.class, String.class, String.class },
                    1L, false, null, "tester", null);
        }
        assertEquals(Boolean.FALSE, result.getSuccess());
        assertTrue(result.getMessage().startsWith("执行失败"));
        assertLog(logs, Level.ERROR, "字段映射执行失败: mappingId=1", ServiceException.class);
        assertLog(logs, Level.ERROR, "保存执行日志失败: mappingId=1, runId=", RuntimeException.class);
    }

    @Test
    @DisplayName("flushProgress: 进度回写失败 warn 带 runId 与堆栈且不抛出")
    void flushProgressFailureLogsWarn() throws Exception
    {
        ListAppender<ILoggingEvent> logs = logs();
        IDispatchLogService logService = mock(IDispatchLogService.class);
        when(logService.updateDispatchLog(any(DispatchLog.class)))
                .thenThrow(new RuntimeException("flush boom"));
        DispatchInfoServiceImpl svc = serviceWith(null, logService, null);

        invoke(svc, "flushProgress",
                new Class<?>[] { Long.class, MappingProgressInfo.class },
                123L, new MappingProgressInfo("READING", 1, 2, 3, 4, "wm", 5L));
        assertLog(logs, Level.WARN, "进度回写失败 runId=123", RuntimeException.class);
    }

    @Test
    @DisplayName("dryRunFieldMapping: 外层失败 error 带 mappingId 与堆栈，返回失败结果")
    void dryRunOuterFailureLogsError() throws Exception
    {
        ListAppender<ILoggingEvent> logs = logs();
        DispatchInfo m = mapping();
        m.setFieldRules("{bad");
        DispatchInfoMapper mapper = mock(DispatchInfoMapper.class);
        when(mapper.selectById(1L)).thenReturn(m);
        DispatchInfoServiceImpl svc = serviceWith(null, null, mapper);

        TransformResult result = (TransformResult) invoke(svc, "dryRunFieldMapping",
                new Class<?>[] { Long.class }, 1L);
        assertEquals(Boolean.FALSE, result.getSuccess());
        assertTrue(result.getMessage().startsWith("试跑失败"));
        assertLog(logs, Level.ERROR, "字段映射试跑失败: mappingId=1", ServiceException.class);
    }

    @Test
    @DisplayName("dryRun 内层 4 处防御 catch 均具备 warn 日志与异常对象（源码守卫）")
    void dryRunInnerCatchBranchesHaveWarnLogging() throws Exception
    {
        String source = Files.readString(Path.of(
                "src/main/java/com/bory/dataproc/service/impl/DispatchInfoServiceImpl.java"));
        assertTrue(source.contains(
                "log.warn(\"[字段映射] 试跑校验解析字段规则失败(调度 {})\", mapping.getId(), ignore);"));
        assertTrue(source.contains(
                "log.warn(\"[字段映射] 试跑校验读取目标表必填列失败(调度 {})\", mapping.getId(), ignore);"));
        assertTrue(source.contains(
                "log.warn(\"[字段映射] 试跑校验读取源列信息失败(调度 {})\", mapping.getId(), ignore);"));
        assertTrue(source.contains(
                "log.warn(\"[字段映射] 试跑校验读取目标表列信息失败(调度 {})\", mapping.getId(), ignore);"));
    }

    @Test
    @DisplayName("previewFieldMapping: 外层失败 error 带 mappingId 与堆栈，返回失败结果")
    void previewFailureLogsError() throws Exception
    {
        ListAppender<ILoggingEvent> logs = logs();
        DispatchInfo m = mapping();
        m.setFieldRules("{bad");
        DispatchInfoMapper mapper = mock(DispatchInfoMapper.class);
        when(mapper.selectById(1L)).thenReturn(m);
        DispatchInfoServiceImpl svc = serviceWith(null, null, mapper);
        TransformRequest request = new TransformRequest();
        request.setMappingId(1L);

        TransformResult result = (TransformResult) invoke(svc, "previewFieldMapping",
                new Class<?>[] { TransformRequest.class }, request);
        assertEquals(Boolean.FALSE, result.getSuccess());
        assertTrue(result.getMessage().startsWith("预览失败"));
        assertLog(logs, Level.ERROR, "字段映射预览失败: mappingId=1", ServiceException.class);
    }

    @Test
    @DisplayName("applyTransform MD5: 算法不可用按原值返回并 warn 带堆栈")
    void applyTransformMd5FailureLogsWarn() throws Exception
    {
        ListAppender<ILoggingEvent> logs = logs();
        DispatchInfoServiceImpl svc = serviceWith(null, null, null);
        try (MockedStatic<MessageDigest> mocked = mockStatic(MessageDigest.class))
        {
            mocked.when(() -> MessageDigest.getInstance("MD5"))
                    .thenThrow(new NoSuchAlgorithmException("md5 gone"));
            assertEquals("x", invoke(svc, "applyTransform",
                    new Class<?>[] { Object.class, String.class }, "x", "MD5"));
        }
        assertLog(logs, Level.WARN, "MD5 计算失败，按原值返回: algorithm=MD5",
                NoSuchAlgorithmException.class);
    }

    @Test
    @DisplayName("applyFormula SUBSTR: 参数非法按原值透传并 warn 带公式与堆栈")
    void applyFormulaSubstrFailureLogsWarn() throws Exception
    {
        ListAppender<ILoggingEvent> logs = logs();
        DispatchInfoServiceImpl svc = serviceWith(null, null, null);

        Object result = invoke(svc, "applyFormula",
                new Class<?>[] { Object.class, String.class, Map.class },
                "abc", "SUBSTR(x, bad, 2)", new HashMap<String, Object>());
        assertEquals("abc", result);
        assertLog(logs, Level.WARN,
                "SUBSTR 参数解析失败，按原值透传: formula=SUBSTR(x, bad, 2)",
                NumberFormatException.class);
    }
}
