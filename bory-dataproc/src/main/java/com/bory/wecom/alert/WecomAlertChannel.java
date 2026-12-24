package com.bory.wecom.alert;

import java.nio.charset.StandardCharsets;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import com.bory.dataproc.outbound.service.DeadLetterAlerter;
import com.bory.wecom.config.WecomProperties;
import com.bory.wecom.service.WecomApiService;

/**
 * 死信告警的企业微信通道：仅当 {@code bory.wecom.enabled=true} 时接管
 * {@link DeadLetterAlerter}，未开启时保持默认日志输出。
 *
 * <p>告警投递走 Outbox 异步链路，不阻塞外呼主流程；{@code DeadLetterAlerter} 已经做了窗口聚合、
 * 每分钟上限与在途并发限制，与企微消息频率限制叠加后不会形成告警风暴。
 *
 * @author bory
 */
@Component
@ConditionalOnProperty(prefix = "bory.wecom", name = "enabled", havingValue = "true")
public class WecomAlertChannel implements DeadLetterAlerter.AlertChannel
{
    private static final int MAX_CONTENT_BYTES = 2048;

    private final WecomApiService api;
    private final WecomProperties props;

    public WecomAlertChannel(WecomApiService api, WecomProperties props, DeadLetterAlerter alerter)
    {
        this.api = api;
        this.props = props;
        alerter.setChannel(this);
    }

    @Override
    public void send(String title, String markdown) throws Exception
    {
        String userid = props.getAlertUserId();
        if (userid == null || userid.isBlank())
        {
            throw new IllegalStateException("未配置 bory.wecom.alert-user-id，企业微信告警通道不可用");
        }
        String content = truncateUtf8((title == null ? "" : title) + "\n" + (markdown == null ? "" : markdown));
        api.sendTextMessage(props.getTenantId(), userid, content, "WECOM_ALERT");
    }

    /** 企微消息上限按字节算，截断不能把一个 UTF-8 汉字劈成两半 */
    static String truncateUtf8(String text)
    {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        if (bytes.length <= MAX_CONTENT_BYTES)
        {
            return text;
        }
        int end = MAX_CONTENT_BYTES;
        while (end > 0 && (bytes[end] & 0xC0) == 0x80)
        {
            end--;
        }
        return new String(bytes, 0, end, StandardCharsets.UTF_8);
    }
}
