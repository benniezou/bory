package com.bory.wecom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.bory.common.exception.ServiceException;
import com.bory.dataproc.outbound.exec.CanonicalJson;
import com.bory.dataproc.outbound.service.ApiOutboundFacade;
import com.bory.dataproc.outbound.service.OutboundSubmission;
import com.bory.wecom.auth.WecomAccessTokenAuthStrategy;
import com.bory.wecom.config.WecomProperties;
import com.bory.wecom.service.WecomApiService;

/** 覆盖门面投递参数（URL/authType/credentialKey/幂等键/报文约束）。 */
class WecomApiServiceTest
{
    private final ApiOutboundFacade facade = mock(ApiOutboundFacade.class);
    private final WecomProperties props = wecomProps();
    private final WecomApiService service = new WecomApiService(props, facade, new CanonicalJson());

    @Test
    void submitsTextMessageWithWecomAuthAndIdempotency()
    {
        when(facade.submit(any())).thenReturn(null);
        service.sendTextMessage("T_WECOM", "zhangsan|lisi", "系统告警", "ALERT-001");

        ArgumentCaptor<OutboundSubmission> captor = ArgumentCaptor.forClass(OutboundSubmission.class);
        verify(facade).submit(captor.capture());
        OutboundSubmission s = captor.getValue();
        assertEquals("T_WECOM", s.tenantId());
        assertEquals("WECOM_MESSAGE", s.bizType());
        assertEquals("ALERT-001", s.bizTraceId());
        assertNotNull(s.idempotencyKey());
        assertTrue(s.idempotencyKey().length() <= 128);
        assertEquals("https://qyapi.weixin.qq.com/cgi-bin/message/send", s.request().url());
        assertEquals("POST", s.request().method());
        assertEquals(WecomAccessTokenAuthStrategy.TYPE, s.request().authType());
        assertEquals(WecomTestSupport.CREDENTIAL_KEY, s.request().credentialKey());
        @SuppressWarnings("unchecked")
        Map<String, Object> body = (Map<String, Object>) s.request().body();
        assertEquals("zhangsan|lisi", body.get("touser"));
        assertEquals("text", body.get("msgtype"));
        assertEquals(1000002, body.get("agentid"));
        assertEquals(1, body.get("enable_duplicate_check"));
    }

    @Test
    void submitsDepartmentListWithQueryParam()
    {
        service.getDepartmentList("T_WECOM", 2L, "SYNC-1");
        ArgumentCaptor<OutboundSubmission> captor = ArgumentCaptor.forClass(OutboundSubmission.class);
        verify(facade).submit(captor.capture());
        OutboundSubmission s = captor.getValue();
        assertEquals("GET", s.request().method());
        assertEquals("https://qyapi.weixin.qq.com/cgi-bin/department/list", s.request().url());
        assertEquals(Map.of("id", "2"), s.request().queryParams());
        assertEquals(WecomAccessTokenAuthStrategy.TYPE, s.request().authType());
    }

    @Test
    void rejectsInvalidMessageInput()
    {
        assertThrows(ServiceException.class, () -> service.sendTextMessage("T_WECOM", "", "hi", "T1"));
        assertThrows(ServiceException.class, () -> service.sendTextMessage("T_WECOM", "zhangsan", "  ", "T1"));
        assertThrows(ServiceException.class, () -> service.sendTextMessage("T_WECOM", "zhangsan", "x".repeat(2049), "T1"));
        StringBuilder users = new StringBuilder();
        for (int i = 0; i < 1001; i++)
        {
            if (i > 0) users.append('|');
            users.append("u").append(i);
        }
        assertThrows(ServiceException.class,
                () -> service.sendTextMessage("T_WECOM", users.toString(), "hi", "T1"));
    }

    private static WecomProperties wecomProps()
    {
        WecomProperties p = new WecomProperties();
        p.setCorpId(WecomTestSupport.CORP_ID);
        p.setAgentId(1000002);
        p.setCredentialKey(WecomTestSupport.CREDENTIAL_KEY);
        return p;
    }
}
