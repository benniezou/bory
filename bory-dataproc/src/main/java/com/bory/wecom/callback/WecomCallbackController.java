package com.bory.wecom.callback;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import com.bory.common.annotation.Anonymous;
import com.bory.wecom.config.WecomProperties;

import jakarta.servlet.http.HttpServletRequest;

/**
 * 企业微信回调 HTTP 入口（仅 {@code bory.wecom.callback.enabled=true} 时注册）。
 *
 * <p>因企业微信请求不携带本系统 JWT，本控制器标注 {@link Anonymous} 由
 * {@code PermitAllUrlProperties} 自动放行匿名访问；<b>但所有真伪判定完全依赖
 * {@link WecomCallbackHandler} 的验签 + 防重放 + 可选 IP 白名单</b>。
 * 关闭开关即彻底移除匿名入口。
 *
 * <p>GET 响应必须 1 秒内原样返回明文 echostr，不得加引号/BOM/换行；
 * POST 响应空串、success 或加密被动回复包，具体以对应回调业务文档为准。
 *
 * @author bory
 */
@RestController
@Anonymous
@ConditionalOnProperty(prefix = "bory.wecom.callback", name = "enabled", havingValue = "true")
public class WecomCallbackController
{
    private static final Logger log = LoggerFactory.getLogger(WecomCallbackController.class);

    private final WecomCallbackHandler handler;
    private final WecomProperties props;

    public WecomCallbackController(WecomCallbackHandler handler, WecomProperties props)
    {
        this.handler = handler;
        this.props = props;
    }

    @GetMapping("${bory.wecom.callback.path:/wecom/callback}")
    public ResponseEntity<String> verifyUrl(HttpServletRequest request)
    {
        try
        {
            WecomCallbackRequest req = new WecomCallbackRequest(
                    request.getParameter("msg_signature"),
                    request.getParameter("timestamp"),
                    request.getParameter("nonce"),
                    request.getParameter("echostr"),
                    null,
                    request.getRemoteAddr());
            return plain(200, handler.verifyUrl(req));
        }
        catch (WecomCallbackException e)
        {
            log.warn("企业微信 URL 验证被拒绝: code={}", e.code());
            return plain(403, "forbidden");
        }
        catch (Exception e)
        {
            log.warn("企业微信 URL 验证异常: {}", e.getClass().getSimpleName());
            return plain(400, "bad request");
        }
    }

    @PostMapping("${bory.wecom.callback.path:/wecom/callback}")
    public ResponseEntity<String> receive(HttpServletRequest request)
    {
        try
        {
            String body = readBoundedBody(request.getInputStream(), props.getCallback().getMaxBodyBytes());
            WecomCallbackRequest req = new WecomCallbackRequest(
                    request.getParameter("msg_signature"),
                    request.getParameter("timestamp"),
                    request.getParameter("nonce"),
                    null,
                    body,
                    request.getRemoteAddr());
            return plain(200, handler.handlePost(req));
        }
        catch (WecomCallbackException e)
        {
            log.warn("企业微信回调被拒绝: code={}", e.code());
            return plain(403, "forbidden");
        }
        catch (Exception e)
        {
            log.warn("企业微信回调异常: {}", e.getClass().getSimpleName());
            return plain(400, "bad request");
        }
    }

    private static String readBoundedBody(InputStream in, int maxBytes) throws IOException
    {
        byte[] buf = new byte[Math.max(1, maxBytes)];
        int total = 0;
        while (total < buf.length)
        {
            int read = in.read(buf, total, buf.length - total);
            if (read < 0)
            {
                break;
            }
            total += read;
        }
        if (total >= buf.length && in.read() >= 0)
        {
            throw new WecomCallbackException("BODY_TOO_LARGE", "回调请求体超出大小限制");
        }
        return new String(buf, 0, total, StandardCharsets.UTF_8);
    }

    private static ResponseEntity<String> plain(int status, String body)
    {
        return ResponseEntity.status(status)
                .contentType(MediaType.parseMediaType("text/plain;charset=UTF-8"))
                .body(body == null ? "" : body);
    }
}
