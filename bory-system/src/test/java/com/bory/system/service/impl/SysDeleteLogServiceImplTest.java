package com.bory.system.service.impl;

import java.lang.reflect.Field;
import java.util.LinkedHashMap;
import java.util.Map;

import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.system.domain.SysDeleteLog;
import com.bory.system.mapper.SysDeleteLogMapper;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * BORY-12-0046 统一删除日志服务层可用性单测：
 * 字段落库映射、快照序列化（对象/字符串/空）、操作人三级回落
 * （显式传入 → 登录用户 → SYSTEM）、序列化失败必须连带阻断删除（不静默丢审计）。
 */
class SysDeleteLogServiceImplTest
{

    private static SysDeleteLogServiceImpl newService(SysDeleteLogMapper mapper, ObjectMapper json)
            throws Exception
    {
        SysDeleteLogServiceImpl service = new SysDeleteLogServiceImpl();
        Field m = SysDeleteLogServiceImpl.class.getDeclaredField("deleteLogMapper");
        m.setAccessible(true);
        m.set(service, mapper);
        Field o = SysDeleteLogServiceImpl.class.getDeclaredField("objectMapper");
        o.setAccessible(true);
        o.set(service, json);
        return service;
    }

    @Test
    void recordPersistsAllFieldsWithRealSerializer() throws Exception
    {
        SysDeleteLogMapper mapper = mock(SysDeleteLogMapper.class);
        SysDeleteLogServiceImpl service = newService(mapper, JsonMapper.builder().build());
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("id", 7L);
        snapshot.put("supplierCode", "S0007");
        snapshot.put("status", "ACTIVE");

        service.record("ERP", "SUPPLIER", 7L, "S0007", snapshot, "重复建档", "zhangsan");

        ArgumentCaptor<SysDeleteLog> captor = ArgumentCaptor.forClass(SysDeleteLog.class);
        verify(mapper).insert(captor.capture());
        SysDeleteLog log = captor.getValue();
        assertEquals("ERP", log.getModule());
        assertEquals("SUPPLIER", log.getBizType());
        assertEquals(7L, log.getBizId());
        assertEquals("S0007", log.getBizCode());
        assertEquals("重复建档", log.getReason());
        assertEquals("zhangsan", log.getOperator());
        assertNotNull(log.getOperateTime());
        assertNotNull(log.getBeforeSnapshot());
        assertTrue(log.getBeforeSnapshot().contains("\"supplierCode\":\"S0007\""),
                "快照应序列化为含业务字段的 JSON，实际：" + log.getBeforeSnapshot());
    }

    @Test
    void recordPassesStringSnapshotThroughUnchanged() throws Exception
    {
        SysDeleteLogMapper mapper = mock(SysDeleteLogMapper.class);
        SysDeleteLogServiceImpl service = newService(mapper, JsonMapper.builder().build());

        service.record("FMS", "VOUCHER", 1L, "V2026120001", "{\"raw\":true}", null, null);

        ArgumentCaptor<SysDeleteLog> captor = ArgumentCaptor.forClass(SysDeleteLog.class);
        verify(mapper).insert(captor.capture());
        assertEquals("{\"raw\":true}", captor.getValue().getBeforeSnapshot());
        assertNull(captor.getValue().getReason());
    }

    @Test
    void recordNullSnapshotStoresNull() throws Exception
    {
        SysDeleteLogMapper mapper = mock(SysDeleteLogMapper.class);
        SysDeleteLogServiceImpl service = newService(mapper, JsonMapper.builder().build());

        service.record("MD", "BOM", 3L, "B003", null, null, "lisi");

        ArgumentCaptor<SysDeleteLog> captor = ArgumentCaptor.forClass(SysDeleteLog.class);
        verify(mapper).insert(captor.capture());
        assertNull(captor.getValue().getBeforeSnapshot());
        assertEquals("lisi", captor.getValue().getOperator());
    }

    @Test
    void recordWithoutOperatorUsesLoginUser() throws Exception
    {
        SysDeleteLogMapper mapper = mock(SysDeleteLogMapper.class);
        SysDeleteLogServiceImpl service = newService(mapper, JsonMapper.builder().build());

        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUsername).thenReturn("alice");
            service.record("MES", "PRODUCTION_ORDER", 9L, "MO009", "snap", "误建", null);
        }

        ArgumentCaptor<SysDeleteLog> captor = ArgumentCaptor.forClass(SysDeleteLog.class);
        verify(mapper).insert(captor.capture());
        assertEquals("alice", captor.getValue().getOperator());
    }

    @Test
    void recordFallsBackToSystemWhenNoLoginContext() throws Exception
    {
        SysDeleteLogMapper mapper = mock(SysDeleteLogMapper.class);
        SysDeleteLogServiceImpl service = newService(mapper, JsonMapper.builder().build());

        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUsername)
                    .thenThrow(new ServiceException("获取用户账户异常"));
            service.record("PMC", "DEMAND", 5L, "D005", "snap", null, "");
        }

        ArgumentCaptor<SysDeleteLog> captor = ArgumentCaptor.forClass(SysDeleteLog.class);
        verify(mapper).insert(captor.capture());
        assertEquals("SYSTEM", captor.getValue().getOperator());
    }

    @Test
    void recordFailsLoudlyWhenSnapshotSerializationFails() throws Exception
    {
        SysDeleteLogMapper mapper = mock(SysDeleteLogMapper.class);
        ObjectMapper brokenJson = mock(ObjectMapper.class);
        when(brokenJson.writeValueAsString(any())).thenThrow(new RuntimeException("boom"));
        SysDeleteLogServiceImpl service = newService(mapper, brokenJson);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.record("ERP", "PURCHASE_ORDER", 2L, "PO002", new Object(), null, "bob"));

        assertTrue(ex.getMessage().contains("删除日志快照序列化失败"),
                "异常应显式提示快照序列化失败，实际：" + ex.getMessage());
        assertFalse(ex.getMessage().isEmpty());
        // 序列化失败必须抛出阻断业务删除（同事务回滚），不允许出现"有删除无日志"
        verify(mapper, never()).insert(any(SysDeleteLog.class));
    }
}
