package com.bory.wecom.alert;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.Test;

import com.bory.dataproc.outbound.config.OutboundProperties;
import com.bory.dataproc.outbound.service.DeadLetterAlerter;
import com.bory.wecom.config.WecomProperties;
import com.bory.wecom.service.WecomApiService;

/** 覆盖死信告警通道接管与 UTF-8 安全截断。 */
class WecomAlertChannelTest
{
    @Test
    void registersItselfAsAlertChannelAndEnforcesRecipient() throws Exception
    {
        WecomApiService api = mock(WecomApiService.class);
        WecomProperties props = new WecomProperties();
        props.setTenantId("T_WECOM");
        DeadLetterAlerter alerter = new DeadLetterAlerter(new OutboundProperties());
        WecomAlertChannel channel = new WecomAlertChannel(api, props, alerter);

        // 未配置 alert-user-id 时 fail-closed
        assertThrows(IllegalStateException.class, () -> channel.send("title", "body"));

        props.setAlertUserId("zhangsan");
        channel.send("外呼死信告警", "中文内容");
        verify(api).sendTextMessage(eq("T_WECOM"), eq("zhangsan"),
                eq("外呼死信告警\n中文内容"), eq("WECOM_ALERT"));
    }

    @Test
    void truncatesAtUtf8Boundary()
    {
        String text = "中".repeat(2000);
        String cut = WecomAlertChannel.truncateUtf8(text);
        assertTrue(cut.getBytes(java.nio.charset.StandardCharsets.UTF_8).length <= 2048);
        assertEquals(0, cut.getBytes(java.nio.charset.StandardCharsets.UTF_8).length % 3,
                "不能把 UTF-8 汉字劈成半个字符");
        assertEquals("短文本", WecomAlertChannel.truncateUtf8("短文本"));
    }
}
