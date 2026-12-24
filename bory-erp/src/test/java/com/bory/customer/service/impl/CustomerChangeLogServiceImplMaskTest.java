package com.bory.customer.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.util.List;

import com.bory.customer.domain.CustomerChangeLog;
import com.bory.customer.mapper.CustomerChangeLogMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

class CustomerChangeLogServiceImplMaskTest
{
    private CustomerChangeLogMapper changeLogMapper;

    private CustomerChangeLogServiceImpl service;

    @BeforeEach
    void setUp()
    {
        changeLogMapper = mock(CustomerChangeLogMapper.class);
        service = new CustomerChangeLogServiceImpl();
        inject("baseMapper", changeLogMapper);
        inject("objectMapper", new ObjectMapper());
    }

    @Test
    void selectLogsMasksLegacyPlaintextEmailSnapshot()
    {
        CustomerChangeLog log = new CustomerChangeLog();
        log.setBeforeSnapshot("{\"contactName\":\"张三\",\"email\":\"buyer@example.com\"}");
        log.setAfterSnapshot("{\"contactName\":\"李四\",\"email\":\"buyer2@example.com\"}");
        when(changeLogMapper.selectList(any())).thenReturn(List.of(log));

        List<CustomerChangeLog> logs = service.selectLogs(1L, null);

        assertEquals(1, logs.size());
        assertTrue(logs.get(0).getBeforeSnapshot().contains("\"email\":\"bu***@example.com\""));
        assertFalse(logs.get(0).getBeforeSnapshot().contains("buyer@example.com"));
        assertTrue(logs.get(0).getAfterSnapshot().contains("\"email\":\"bu***@example.com\""));
        assertFalse(logs.get(0).getAfterSnapshot().contains("buyer2@example.com"));
    }

    @Test
    void selectLogsKeepsAlreadyMaskedAndNonEmailSnapshotsUnchanged()
    {
        String masked = "{\"contactName\":\"张三\",\"emailMasked\":\"bu***@example.com\"}";
        String master = "{\"customerName\":\"测试客户\",\"status\":\"0\"}";
        CustomerChangeLog first = new CustomerChangeLog();
        first.setBeforeSnapshot(masked);
        first.setAfterSnapshot(master);
        when(changeLogMapper.selectList(any())).thenReturn(List.of(first));

        List<CustomerChangeLog> logs = service.selectLogs(1L, null);

        assertEquals(masked, logs.get(0).getBeforeSnapshot());
        assertEquals(master, logs.get(0).getAfterSnapshot());
    }

    /** C-21：早期快照除 email 外还可能落过手机号与整串账号，读取时必须一并折叠 */
    @Test
    void selectLogsMasksLegacyMobileAndBankAccountSnapshot()
    {
        CustomerChangeLog log = new CustomerChangeLog();
        log.setBeforeSnapshot("{\"contactName\":\"张三\",\"mobile\":\"13812345678\","
                + "\"addresses\":[{\"receiverMobile\":\"13998887777\"}],"
                + "\"bankAccountNo\":\"6222021234567890123\"}");
        when(changeLogMapper.selectList(any())).thenReturn(List.of(log));

        String after = service.selectLogs(1L, null).get(0).getBeforeSnapshot();

        assertFalse(after.contains("13812345678"), "手机号须掩码：" + after);
        assertFalse(after.contains("13998887777"), "嵌套收货电话须掩码：" + after);
        assertFalse(after.contains("6222021234567890123"), "整串账号须折叠：" + after);
        assertTrue(after.contains("\"mobile\":\"138****5678\""), "应保留可辨识的前三位：" + after);
        assertTrue(after.contains("\"bankAccountNo\":\"**** **** **** 0123\""), "账号展示格式与读侧一致：" + after);
    }

    private void inject(String field, Object value)
    {
        Class<?> type = CustomerChangeLogServiceImpl.class;
        while (type != null)
        {
            try
            {
                Field f = type.getDeclaredField(field);
                f.setAccessible(true);
                f.set(service, value);
                return;
            }
            catch (NoSuchFieldException ignored)
            {
                type = type.getSuperclass();
            }
            catch (ReflectiveOperationException e)
            {
                throw new IllegalStateException(e);
            }
        }
        throw new IllegalStateException("Field not found: " + field);
    }
}
