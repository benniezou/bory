package com.bory.dataproc.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.bory.common.exception.ServiceException;
import com.bory.dataproc.domain.dto.DataMappingRequest;
import com.bory.system.organization.IOrgSyncGateway;
import com.bory.system.organization.OrgSyncOutcome;
import com.bory.system.organization.OrgSyncRow;

/**
 * 组织域受控写入通道：hr_org 只能以 id 为判重列经网关同步，按 UPDATED/UNCHANGED/SKIPPED 精确计数。
 */
class DispatchSqlExecutorGatewayTest
{
    private final DispatchSqlExecutorService service = new DispatchSqlExecutorService();

    @Test
    @DisplayName("组织同步结果按 UPDATED/UNCHANGED 计成功、SKIPPED 计跳过，并透传行字段与操作人")
    void gatewayChunkCountsOutcomesAndPassesRow() throws Exception
    {
        IOrgSyncGateway gateway = mock(IOrgSyncGateway.class);
        when(gateway.syncOrg(any(OrgSyncRow.class), eq(9L))).thenReturn(
                OrgSyncOutcome.UPDATED, OrgSyncOutcome.SKIPPED, OrgSyncOutcome.UNCHANGED);

        List<Map<String, Object>> chunk = new ArrayList<>();
        chunk.add(row("100", " 研发部 ", "5", " active "));
        chunk.add(row("101", "已删部门", "5", "ACTIVE"));
        chunk.add(row("102", "未变化部门", "5", "ACTIVE"));
        List<String> errors = new ArrayList<>();

        int[] counters = (int[]) invoke("writeGatewayChunk", 4, gateway, 9L, chunk, errors);

        assertEquals(2, counters[0]);
        assertEquals(0, counters[1]);
        assertEquals(1, counters[2]);
        assertTrue(errors.isEmpty());

        ArgumentCaptor<OrgSyncRow> captor = ArgumentCaptor.forClass(OrgSyncRow.class);
        verify(gateway, org.mockito.Mockito.times(3)).syncOrg(captor.capture(), eq(9L));
        OrgSyncRow first = captor.getAllValues().get(0);
        assertEquals(100L, first.getId().longValue());
        assertEquals("研发部", first.getOrgName());
        assertEquals(5L, first.getParentId().longValue());
        assertEquals("active", first.getStatus());
        assertEquals(101L, captor.getAllValues().get(1).getId().longValue());
    }

    @Test
    @DisplayName("parent_id/status 为空白时归一为 null，组织ID 支持数字字符串")
    void gatewayChunkNormalizesBlankFields() throws Exception
    {
        IOrgSyncGateway gateway = mock(IOrgSyncGateway.class);
        when(gateway.syncOrg(any(OrgSyncRow.class), eq(9L))).thenReturn(OrgSyncOutcome.UNCHANGED);

        List<Map<String, Object>> chunk = new ArrayList<>();
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("id", "103");
        r.put("org_name", null);
        r.put("parent_id", "  ");
        r.put("status", "  ");
        chunk.add(r);
        List<String> errors = new ArrayList<>();

        int[] counters = (int[]) invoke("writeGatewayChunk", 4, gateway, 9L, chunk, errors);

        assertEquals(1, counters[0]);
        assertEquals(0, counters[1]);
        assertEquals(0, counters[2]);
        ArgumentCaptor<OrgSyncRow> captor = ArgumentCaptor.forClass(OrgSyncRow.class);
        verify(gateway).syncOrg(captor.capture(), eq(9L));
        OrgSyncRow sent = captor.getValue();
        assertEquals(103L, sent.getId().longValue());
        assertNull(sent.getOrgName());
        assertNull(sent.getParentId());
        assertNull(sent.getStatus());
    }

    @Test
    @DisplayName("出现网关不支持的映射列时该行计失败且不调用网关")
    void gatewayChunkRejectsUnsupportedColumns() throws Exception
    {
        IOrgSyncGateway gateway = mock(IOrgSyncGateway.class);
        List<Map<String, Object>> chunk = new ArrayList<>();
        Map<String, Object> r = row("100", "研发部", "5", "ACTIVE");
        r.put("dept_code", "MF520");
        chunk.add(r);
        List<String> errors = new ArrayList<>();

        int[] counters = (int[]) invoke("writeGatewayChunk", 4, gateway, 9L, chunk, errors);

        assertEquals(0, counters[0]);
        assertEquals(1, counters[1]);
        assertEquals(0, counters[2]);
        assertFalse(errors.isEmpty());
        assertTrue(errors.get(0).contains("不支持的映射列"), "实际错误: " + errors.get(0));
        verifyNoInteractions(gateway);
    }

    @Test
    @DisplayName("组织ID缺失或非数字时该行计失败且不调用网关")
    void gatewayChunkRejectsMissingId() throws Exception
    {
        IOrgSyncGateway gateway = mock(IOrgSyncGateway.class);
        List<Map<String, Object>> chunk = new ArrayList<>();
        Map<String, Object> missing = new LinkedHashMap<>();
        missing.put("org_name", "无ID");
        chunk.add(missing);
        chunk.add(row("abc", "非法ID", "5", "ACTIVE"));
        List<String> errors = new ArrayList<>();

        int[] counters = (int[]) invoke("writeGatewayChunk", 4, gateway, 9L, chunk, errors);

        assertEquals(0, counters[0]);
        assertEquals(2, counters[1]);
        assertEquals(2, errors.size());
        assertTrue(errors.get(0).contains("缺少有效的组织ID"), "实际错误: " + errors.get(0));
        verifyNoInteractions(gateway);
    }

    @Test
    @DisplayName("parent_id 非数字时该行计失败且不调用网关")
    void gatewayChunkRejectsInvalidParentId() throws Exception
    {
        IOrgSyncGateway gateway = mock(IOrgSyncGateway.class);
        List<Map<String, Object>> chunk = new ArrayList<>();
        chunk.add(row("100", "研发部", "not-a-number", "ACTIVE"));
        List<String> errors = new ArrayList<>();

        int[] counters = (int[]) invoke("writeGatewayChunk", 4, gateway, 9L, chunk, errors);

        assertEquals(0, counters[0]);
        assertEquals(1, counters[1]);
        assertTrue(errors.get(0).contains("上级ID(parent_id)不是有效数字"), "实际错误: " + errors.get(0));
        verifyNoInteractions(gateway);
    }

    @Test
    @DisplayName("网关业务异常转为可读失败（含组织ID与原因），不回显 SQL")
    void gatewayChunkMapsServiceExceptionToFailure() throws Exception
    {
        IOrgSyncGateway gateway = mock(IOrgSyncGateway.class);
        when(gateway.syncOrg(any(OrgSyncRow.class), eq(9L)))
                .thenThrow(new ServiceException("组织状态非法（仅支持 ACTIVE/INACTIVE）: 1"));
        List<Map<String, Object>> chunk = new ArrayList<>();
        chunk.add(row("7", "研发部", "5", "1"));
        List<String> errors = new ArrayList<>();

        int[] counters = (int[]) invoke("writeGatewayChunk", 4, gateway, 9L, chunk, errors);

        assertEquals(0, counters[0]);
        assertEquals(1, counters[1]);
        assertEquals(1, errors.size());
        assertEquals("组织同步失败(组织ID 7): 组织状态非法（仅支持 ACTIVE/INACTIVE）: 1", errors.get(0));
    }

    @Test
    @DisplayName("网关未知异常脱敏为通用提示，不泄露内部异常文本")
    void gatewayChunkSanitizesUnexpectedException() throws Exception
    {
        IOrgSyncGateway gateway = mock(IOrgSyncGateway.class);
        when(gateway.syncOrg(any(OrgSyncRow.class), eq(9L)))
                .thenThrow(new RuntimeException("boom near sql_table_secret"));
        List<Map<String, Object>> chunk = new ArrayList<>();
        chunk.add(row("8", "研发部", "5", "ACTIVE"));
        List<String> errors = new ArrayList<>();

        int[] counters = (int[]) invoke("writeGatewayChunk", 4, gateway, 9L, chunk, errors);

        assertEquals(0, counters[0]);
        assertEquals(1, counters[1]);
        assertEquals(1, errors.size());
        assertTrue(errors.get(0).contains("请检查组织数据或稍后重试"), "实际错误: " + errors.get(0));
        assertFalse(errors.get(0).contains("sql_table_secret"));
    }

    @Test
    @DisplayName("hr_org 受控写入只接受 UPDATE/UPSERT，且判重列必须为 id")
    void gatewayWriteCtxValidatesOperationAndKey() throws Exception
    {
        setField(service, "orgSyncGateway", mock(IOrgSyncGateway.class));

        DataMappingRequest upsert = request("UPSERT", "id");
        Object ctx = invoke("prepareGatewayWriteCtx", 2, upsert, "UPSERT");
        assertEquals(Boolean.TRUE, field(ctx, "keyed"));
        assertEquals(List.of("id"), field(ctx, "effKeys"));
        assertEquals("hr_org", field(ctx, "table"));

        ServiceException insertEx = assertThrows(ServiceException.class,
                () -> invoke("prepareGatewayWriteCtx", 2, request("INSERT", "id"), "INSERT"));
        assertTrue(insertEx.getMessage().contains("仅支持 UPDATE/UPSERT"), "实际消息: " + insertEx.getMessage());

        ServiceException keyEx = assertThrows(ServiceException.class,
                () -> invoke("prepareGatewayWriteCtx", 2, request("UPDATE", "dept_id"), "UPDATE"));
        assertTrue(keyEx.getMessage().contains("仅支持以 id 作为判重列"), "实际消息: " + keyEx.getMessage());
    }

    @Test
    @DisplayName("组织同步网关未装配时拒绝写入 hr_org")
    void gatewayWriteCtxRequiresGatewayBean() throws Exception
    {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> invoke("prepareGatewayWriteCtx", 2, request("UPDATE", "id"), "UPDATE"));
        assertTrue(ex.getMessage().contains("组织同步网关未装配"), "实际消息: " + ex.getMessage());
    }

    // ---------- helpers ----------

    private static DataMappingRequest request(String targetTable, String updateKey)
    {
        DataMappingRequest req = new DataMappingRequest();
        req.setTargetTable("hr_org");
        req.setUpdateKey(updateKey);
        return req;
    }

    private static Map<String, Object> row(String id, String orgName, String parentId, String status)
    {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("id", id);
        r.put("org_name", orgName);
        r.put("parent_id", parentId);
        r.put("status", status);
        return r;
    }

    private Object invoke(String name, int paramCount, Object... args) throws Exception
    {
        Method m = findMethod(DispatchSqlExecutorService.class, name, paramCount);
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

    private static Method findMethod(Class<?> type, String name, int paramCount)
    {
        for (Method m : type.getDeclaredMethods())
        {
            if (m.getName().equals(name) && m.getParameterCount() == paramCount)
            {
                m.setAccessible(true);
                return m;
            }
        }
        throw new IllegalArgumentException("未找到方法: " + name + "/" + paramCount);
    }

    private static Object field(Object target, String name) throws Exception
    {
        Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f.get(target);
    }

    private static void setField(Object target, String name, Object value) throws Exception
    {
        Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(target, value);
    }
}
