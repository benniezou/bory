package com.bory.dataproc.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Timestamp;
import java.time.Duration;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

import com.bory.common.utils.DistributedLockUtils;
import com.bory.dataproc.domain.DispatchInfo;
import com.bory.dataproc.domain.DispatchLog;
import com.bory.dataproc.domain.dto.TransformResult;
import com.bory.dataproc.mapper.DispatchInfoMapper;
import com.bory.dataproc.service.IDispatchFunctionService;
import com.bory.dataproc.service.IDispatchLogService;
import com.bory.dataproc.service.IDispatchSqlExecutorService;
import com.bory.dataproc.service.IDispatchSqlViewService;
import com.bory.system.service.IUserService;

/**
 * B-05 验收：executeDataMapping 返回的裸 Map 结果不再直接强转，水位/计数/文案按安全口径消费。
 */
class DispatchInfoResultConversionTest
{
    private static void setField(Object target, String name, Object value) throws Exception
    {
        Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(target, value);
    }

    private static Object invokeStatic(String name, Object arg) throws Exception
    {
        Method m = DispatchInfoServiceImpl.class.getDeclaredMethod(name, Object.class);
        m.setAccessible(true);
        return m.invoke(null, arg);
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

    private static final class Harness
    {
        final DispatchInfoServiceImpl service = new DispatchInfoServiceImpl();

        final IDispatchLogService logService = mock(IDispatchLogService.class);

        final IDispatchSqlExecutorService sqlExecutor = mock(IDispatchSqlExecutorService.class);

        Harness(DispatchInfo mapping) throws Exception
        {
            DispatchInfoMapper mapper = mock(DispatchInfoMapper.class);
            when(mapper.selectById(1L)).thenReturn(mapping);
            IDispatchFunctionService fnService = mock(IDispatchFunctionService.class);
            when(fnService.selectEnabledFunctionList()).thenReturn(Collections.emptyList());
            setField(service, "sysFieldMappingMapper", mapper);
            setField(service, "sqlExecutorService", sqlExecutor);
            setField(service, "sysDataMappingLogService", logService);
            setField(service, "diFieldFunctionService", fnService);
            setField(service, "diSqlViewService", mock(IDispatchSqlViewService.class));
            setField(service, "sysUserService", mock(IUserService.class));
        }

        TransformResult execute(Map<String, Object> execResult) throws Exception
        {
            when(sqlExecutor.executeDataMapping(any())).thenReturn(execResult);
            Method m = DispatchInfoServiceImpl.class.getDeclaredMethod("doExecute", Long.class, boolean.class,
                    com.bory.dataproc.domain.dto.DispatchRunProgress.class, String.class, String.class);
            m.setAccessible(true);
            try (MockedStatic<DistributedLockUtils> locks = mockStatic(DistributedLockUtils.class))
            {
                locks.when(() -> DistributedLockUtils.tryLock(anyString(), any(Duration.class))).thenReturn("lock-token");
                try
                {
                    return (TransformResult) m.invoke(service, 1L, false, null, "tester", null);
                }
                catch (InvocationTargetException e)
                {
                    Throwable cause = e.getCause();
                    if (cause instanceof Exception)
                    {
                        throw (Exception) cause;
                    }
                    throw new RuntimeException(cause);
                }
            }
        }

        TransformResult dryRun(Map<String, Object> plan) throws Exception
        {
            when(sqlExecutor.executeDataMapping(any())).thenReturn(plan);
            Method m = DispatchInfoServiceImpl.class.getDeclaredMethod("dryRunFieldMapping", Long.class);
            m.setAccessible(true);
            try
            {
                return (TransformResult) m.invoke(service, 1L);
            }
            catch (InvocationTargetException e)
            {
                Throwable cause = e.getCause();
                if (cause instanceof Exception)
                {
                    throw (Exception) cause;
                }
                throw new RuntimeException(cause);
            }
        }

        DispatchLog finalLog()
        {
            ArgumentCaptor<DispatchLog> captor = ArgumentCaptor.forClass(DispatchLog.class);
            verify(logService).updateDispatchLog(captor.capture());
            return captor.getValue();
        }
    }

    @Test
    @DisplayName("B05-TC-00 静态守卫：结果消费不再直接强转 Map 值")
    void staticGuardUsesSafeConversions() throws Exception
    {
        String source = Files.readString(Path.of(
                "src/main/java/com/bory/dataproc/service/impl/DispatchInfoServiceImpl.java"));
        assertFalse(source.contains("(Integer) execResult.getOrDefault("));
        assertFalse(source.contains("(String) execResult.get("));
        assertFalse(source.contains("(String) execResult.getOrDefault("));
        assertFalse(source.contains("(String) plan.getOrDefault("));
        assertTrue(source.contains("asInt(execResult.get(\"successCount\"))"));
        assertTrue(source.contains("asString(execResult.get(\"wmTo\"))"));
        assertTrue(source.contains("asString(plan.get(\"message\"))"));
    }

    @Test
    @DisplayName("B05-TC-01 asString/asInt 类型矩阵：不抛 ClassCastException")
    void conversionHelpersHandleAllTypes() throws Exception
    {
        assertEquals("abc", invokeStatic("asString", "abc"));
        assertNull(invokeStatic("asString", null));
        assertEquals("123", invokeStatic("asString", 123));
        assertEquals("123", invokeStatic("asString", 123L));
        assertEquals("1.50", invokeStatic("asString", new BigDecimal("1.50")));
        Date date = new Date(0L);
        assertEquals(date.toString(), invokeStatic("asString", date));
        Timestamp ts = new Timestamp(0L);
        assertEquals(ts.toString(), invokeStatic("asString", ts));

        assertEquals(5, invokeStatic("asInt", 5));
        assertEquals(7, invokeStatic("asInt", 7L));
        assertEquals(3, invokeStatic("asInt", new BigDecimal("3")));
        assertEquals(9, invokeStatic("asInt", "9"));
        assertEquals(4, invokeStatic("asInt", " 4 "));
        assertEquals(0, invokeStatic("asInt", null));
        assertEquals(0, invokeStatic("asInt", ""));
        assertEquals(0, invokeStatic("asInt", "abc"));
        assertEquals(0, invokeStatic("asInt", true));
    }

    @Test
    @DisplayName("B05-TC-02a 执行结果：字符串/数值/空水位与混合类型计数均可安全消费")
    void executeConsumesMixedTypesWithoutClassCastException() throws Exception
    {
        for (Object wm : new Object[] { "2026-12-01", 20261201, 20261201L, null })
        {
            DispatchInfo mapping = mapping();
            Harness h = new Harness(mapping);
            Map<String, Object> execResult = new HashMap<>();
            execResult.put("successCount", 5);
            execResult.put("writtenCount", 7L);
            execResult.put("failCount", new BigDecimal("2"));
            execResult.put("skippedCount", "3");
            execResult.put("rowsRead", " 8 ");
            execResult.put("batchCount", 2L);
            execResult.put("message", 123);
            execResult.put("wmTo", wm);

            TransformResult result = h.execute(execResult);

            assertEquals(Boolean.TRUE, result.getSuccess(), "wm=" + wm);
            assertEquals(5, result.getSuccessCount());
            assertEquals(2, result.getFailCount());
            assertEquals(8, result.getRowsRead());
            assertEquals(2, result.getBatchCount());
            assertEquals(wm == null ? null : String.valueOf(wm), result.getWmTo());
            assertTrue(result.getMessage().startsWith("123"), "message: " + result.getMessage());
            DispatchLog log = h.finalLog();
            assertEquals(7, log.getWrittenCount());
            assertEquals(3, log.getSkippedCount());
        }
    }

    @Test
    @DisplayName("B05-TC-02b 水位列开启且 wmTo=null：wmValueTooLong 与水位推进按 null 语义不 NPE")
    void nullWatermarkWithWatermarkColumnDoesNotThrow() throws Exception
    {
        DispatchInfo mapping = mapping();
        mapping.setWmColumn("updated_at");
        Harness h = new Harness(mapping);
        Map<String, Object> execResult = new HashMap<>();
        execResult.put("successCount", 1);
        execResult.put("failCount", 0);
        execResult.put("message", "执行完成");
        execResult.put("wmTo", null);

        TransformResult result = h.execute(execResult);

        assertEquals(Boolean.TRUE, result.getSuccess());
        assertNull(result.getWmTo());
        assertEquals(1, result.getSuccessCount());
    }

    @Test
    @DisplayName("B05-TC-03 缺省语义：writtenCount 回退 successCount、rowsRead 回退 successCount+failCount")
    void missingCountsKeepFallbackSemantics() throws Exception
    {
        DispatchInfo mapping = mapping();
        Harness h = new Harness(mapping);
        Map<String, Object> execResult = new HashMap<>();
        execResult.put("successCount", 3);
        execResult.put("failCount", 2);
        execResult.put("message", "执行完成");
        execResult.put("wmTo", "2026-12-01");

        TransformResult result = h.execute(execResult);

        assertEquals(Boolean.TRUE, result.getSuccess());
        assertEquals(3, result.getSuccessCount());
        assertEquals(2, result.getFailCount());
        assertEquals(5, result.getRowsRead());
        DispatchLog log = h.finalLog();
        assertEquals(3, log.getWrittenCount(), "缺省 writtenCount 必须回退 successCount");
        assertEquals(5, log.getRowsRead(), "缺省 rowsRead 必须回退 successCount + failCount");
        assertEquals(5, log.getTotalCount());
    }

    @Test
    @DisplayName("B05-TC-04 试跑路径：message 为 null/缺失/非 String 均安全处理")
    void dryRunMessageHandlesNullMissingAndNonString() throws Exception
    {
        DispatchInfo mapping = mapping();

        Harness h1 = new Harness(mapping);
        Map<String, Object> planNull = new HashMap<>();
        planNull.put("message", null);
        TransformResult r1 = h1.dryRun(planNull);
        assertEquals(Boolean.TRUE, r1.getSuccess());
        assertEquals("试跑完成", r1.getMessage());

        Harness h2 = new Harness(mapping());
        TransformResult r2 = h2.dryRun(new HashMap<>());
        assertEquals(Boolean.TRUE, r2.getSuccess());
        assertEquals("试跑完成", r2.getMessage());

        Harness h3 = new Harness(mapping());
        Map<String, Object> planNum = new HashMap<>();
        planNum.put("message", 123);
        TransformResult r3 = h3.dryRun(planNum);
        assertEquals(Boolean.TRUE, r3.getSuccess());
        assertEquals("123", r3.getMessage());
    }
}
