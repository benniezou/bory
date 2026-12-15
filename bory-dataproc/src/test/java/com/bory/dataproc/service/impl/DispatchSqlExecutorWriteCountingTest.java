package com.bory.dataproc.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.Savepoint;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 写入计数与判重键绑定：0 行 UPDATE 不能再被算成成功，主键恰为判重列时不能把判重列从行里剥掉。
 */
class DispatchSqlExecutorWriteCountingTest
{
    private final DispatchSqlExecutorService service = new DispatchSqlExecutorService();

    @Test
    @DisplayName("UPDATE 判重列就是主键 id 时，WHERE 必须绑定行里的 id 值而不是 null")
    void updateKeyEqualsIdKeepsIdForWhereBinding() throws Exception
    {
        Connection conn = connectionWithSavepoint(true);
        PreparedStatement ps = mock(PreparedStatement.class);
        when(conn.prepareStatement(anyString())).thenReturn(ps);
        when(ps.executeBatch()).thenReturn(new int[]{1});

        Object ctx = writeCtx("UPDATE", List.of("id"), "id", Set.of("id", "org_name"), true);
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", 123L);
        row.put("org_name", "新名称");
        List<Map<String, Object>> rows = new ArrayList<>();
        rows.add(row);
        List<String> errors = new ArrayList<>();

        Object result = invoke("writeMappedChunk", 4, conn, ctx, rows, errors);
        int[] counters = (int[]) result;

        assertEquals(1, counters[0]);
        assertEquals(0, counters[1]);
        verify(ps).setObject(1, "新名称");
        verify(ps).setObject(2, 123L);
    }

    @Test
    @DisplayName("UPDATE 批 [1,0]：命中行计成功，未命中行计失败并给出可见原因")
    void updateBatchCountsZeroAffectedAsFailure() throws Exception
    {
        Connection conn = connectionWithSavepoint(true);
        PreparedStatement ps = mock(PreparedStatement.class);
        when(conn.prepareStatement(anyString())).thenReturn(ps);
        when(ps.executeBatch()).thenReturn(new int[]{1, 0});

        Object ctx = writeCtx("UPDATE", List.of("id"), "id", Set.of("id", "org_name"), true);
        List<Map<String, Object>> rows = twoRows();
        int[] counters = new int[]{0, 0};
        List<String> errors = new ArrayList<>();

        invoke("groupAndWrite", 7, conn, ctx, rows, counters, errors, false, true);

        assertEquals(1, counters[0]);
        assertEquals(1, counters[1]);
        assertFalse(errors.isEmpty(), "未命中行应留下可读错误原因");
        assertTrue(errors.get(0).contains("未匹配"), "实际错误: " + errors.get(0));
    }

    @Test
    @DisplayName("UPDATE 批 [0,0]：全未命中不得被兜底逻辑整体翻成成功")
    void updateBatchAllZeroNotPromotedToSuccess() throws Exception
    {
        Connection conn = connectionWithSavepoint(true);
        PreparedStatement ps = mock(PreparedStatement.class);
        when(conn.prepareStatement(anyString())).thenReturn(ps);
        when(ps.executeBatch()).thenReturn(new int[]{0, 0});

        Object ctx = writeCtx("UPDATE", List.of("id"), "id", Set.of("id", "org_name"), true);
        int[] counters = new int[]{0, 0};
        List<String> errors = new ArrayList<>();

        invoke("groupAndWrite", 7, conn, ctx, twoRows(), counters, errors, false, true);

        assertEquals(0, counters[0]);
        assertEquals(2, counters[1]);
        assertFalse(errors.isEmpty());
    }

    @Test
    @DisplayName("INSERT 批 SUCCESS_NO_INFO 逐行返回时全部计成功")
    void insertBatchSuccessNoInfoCountsSuccess() throws Exception
    {
        Connection conn = connectionWithSavepoint(true);
        PreparedStatement ps = mock(PreparedStatement.class);
        when(conn.prepareStatement(anyString())).thenReturn(ps);
        when(ps.executeBatch()).thenReturn(new int[]{Statement.SUCCESS_NO_INFO, Statement.SUCCESS_NO_INFO});

        Object ctx = writeCtx("INSERT", List.of("id"), null, Set.of("id", "org_name"), false);
        int[] counters = new int[]{0, 0};
        List<String> errors = new ArrayList<>();

        invoke("groupAndWrite", 7, conn, ctx, twoRows(), counters, errors, false, false);

        assertEquals(2, counters[0]);
        assertEquals(0, counters[1]);
        assertTrue(errors.isEmpty());
    }

    @Test
    @DisplayName("ODKU 批 [0,2]：匹配未变化/更新均计成功，不误报失败")
    void odkuBatchZeroAndTwoCountAsSuccess() throws Exception
    {
        Connection conn = connectionWithSavepoint(true);
        PreparedStatement ps = mock(PreparedStatement.class);
        when(conn.prepareStatement(anyString())).thenReturn(ps);
        when(ps.executeBatch()).thenReturn(new int[]{0, 2});

        Object ctx = writeCtx("UPSERT", List.of("id"), null, Set.of("id", "org_name"), false);
        int[] counters = new int[]{0, 0};
        List<String> errors = new ArrayList<>();

        invoke("groupAndWrite", 7, conn, ctx, twoRows(), counters, errors, true, false);

        assertEquals(2, counters[0]);
        assertEquals(0, counters[1]);
        assertTrue(errors.isEmpty());
    }

    @Test
    @DisplayName("批返回行数与提交行数不一致：退回逐行写入并精确计数")
    void batchRcLengthMismatchFallsBackToPerRow() throws Exception
    {
        Connection conn = connectionWithSavepoint(true);
        PreparedStatement ps = mock(PreparedStatement.class);
        when(conn.prepareStatement(anyString())).thenReturn(ps);
        when(ps.executeBatch()).thenReturn(new int[]{1});
        when(ps.executeUpdate()).thenReturn(1);

        Object ctx = writeCtx("UPDATE", List.of("id"), "id", Set.of("id", "org_name"), true);
        int[] counters = new int[]{0, 0};
        List<String> errors = new ArrayList<>();

        invoke("groupAndWrite", 7, conn, ctx, twoRows(), counters, errors, false, true);

        assertEquals(2, counters[0]);
        assertEquals(0, counters[1]);
        verify(ps, org.mockito.Mockito.times(2)).executeUpdate();
    }

    @Test
    @DisplayName("无 savepoint 退化逐行时，UPDATE 影响 0 行必须计失败")
    void singleUpdateZeroAffectedCountsFailure() throws Exception
    {
        Connection conn = connectionWithSavepoint(false);
        PreparedStatement ps = mock(PreparedStatement.class);
        when(conn.prepareStatement(anyString())).thenReturn(ps);
        when(ps.executeUpdate()).thenReturn(0);

        Object ctx = writeCtx("UPDATE", List.of("id"), "id", Set.of("id", "org_name"), true);
        List<Map<String, Object>> rows = new ArrayList<>();
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", 123L);
        row.put("org_name", "新名称");
        rows.add(row);
        int[] counters = new int[]{0, 0};
        List<String> errors = new ArrayList<>();

        invoke("groupAndWrite", 7, conn, ctx, rows, counters, errors, false, true);

        assertEquals(0, counters[0]);
        assertEquals(1, counters[1]);
        assertFalse(errors.isEmpty());
    }

    // ---------- helpers ----------

    private static Connection connectionWithSavepoint(boolean supports) throws Exception
    {
        Connection conn = mock(Connection.class);
        DatabaseMetaData meta = mock(DatabaseMetaData.class);
        when(conn.getMetaData()).thenReturn(meta);
        when(meta.supportsSavepoints()).thenReturn(supports);
        if (supports)
        {
            when(conn.setSavepoint()).thenReturn(mock(Savepoint.class));
        }
        return conn;
    }

    private static List<Map<String, Object>> twoRows()
    {
        List<Map<String, Object>> rows = new ArrayList<>();
        Map<String, Object> r1 = new LinkedHashMap<>();
        r1.put("id", 1L);
        r1.put("org_name", "A");
        rows.add(r1);
        Map<String, Object> r2 = new LinkedHashMap<>();
        r2.put("id", 2L);
        r2.put("org_name", "B");
        rows.add(r2);
        return rows;
    }

    private static Object writeCtx(String op, List<String> keys, String idCol,
                                   Set<String> knownCols, boolean keyed) throws Exception
    {
        Class<?> ctxClass = Class.forName("com.bory.dataproc.service.impl.DispatchSqlExecutorService$WriteCtx");
        var ctor = ctxClass.getDeclaredConstructor();
        ctor.setAccessible(true);
        Object ctx = ctor.newInstance();
        setField(ctx, "table", "hr_org");
        setField(ctx, "op", op);
        setField(ctx, "knownCols", knownCols);
        setField(ctx, "autoAdd", false);
        setField(ctx, "keyed", keyed);
        setField(ctx, "effKey", String.join(",", keys));
        setField(ctx, "effKeys", keys);
        setField(ctx, "idCol", idCol);
        setField(ctx, "mysql", true);
        setField(ctx, "useOdku", false);
        return ctx;
    }

    private static void setField(Object target, String name, Object value) throws Exception
    {
        Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(target, value);
    }

    private Object invoke(String name, int paramCount, Object... args) throws Exception
    {
        Method m = findMethod(name, paramCount);
        try
        {
            return m.invoke(service, args);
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

    private static Method findMethod(String name, int paramCount)
    {
        for (Method m : DispatchSqlExecutorService.class.getDeclaredMethods())
        {
            if (m.getName().equals(name) && m.getParameterCount() == paramCount)
            {
                m.setAccessible(true);
                return m;
            }
        }
        throw new IllegalArgumentException("未找到方法: " + name + "/" + paramCount);
    }
}
