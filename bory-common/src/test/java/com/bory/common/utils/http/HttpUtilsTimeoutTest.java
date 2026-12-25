package com.bory.common.utils.http;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.ConnectException;
import java.net.HttpURLConnection;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.net.URLConnection;
import java.net.URLStreamHandler;
import java.nio.charset.StandardCharsets;
import java.security.cert.Certificate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.HostnameVerifier;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import com.bory.common.exception.ServiceException;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 五个对外入口（sendGet / sendPost / sendSSLPost / sendGetStream / request）打开连接后
 * 都必须设置连接与读取超时，否则对端不可达或挂起响应时会长期占用请求线程。
 * <p>
 * BORY-12-0330（工单 Q115）回归锚点追加于此（URLStreamHandlerFactory 每 JVM 仅能装一次）：
 * sendSSLPost 默认严格校验（不注入全信任工厂 / 不覆盖主机名校验），显式开关打开后才放行
 * 且只允许 TLS 1.2/1.3；sendGet / recv 日志不落完整 URL query 与完整响应体，敏感字段打码。
 */
class HttpUtilsTimeoutTest
{
    private static final int EXPECTED_CONNECT_TIMEOUT = 5000;

    private static final int EXPECTED_READ_TIMEOUT = 30000;

    private static final List<TimeoutRecorder> OPENED = new ArrayList<>();

    /** 录制连接统一返回的响应体（日志脱敏用例改写它） */
    private static volatile String RESPONSE_BODY = "ok";

    /** 录制连接统一返回的状态码（N-217 失败契约用例改写它；非 2xx 只能靠 getResponseCode 发现） */
    private static volatile int RESPONSE_CODE = 200;

    /** 非空时录制连接的 getInputStream 抛出它（模拟断网 / 读超时） */
    private static volatile IOException STREAM_FAILURE;

    @BeforeAll
    static void installRecordingProtocolHandler()
    {
        URL.setURLStreamHandlerFactory(protocol -> {
            if ("http".equals(protocol))
            {
                return new URLStreamHandler()
                {
                    @Override
                    protected URLConnection openConnection(URL url)
                    {
                        RecordingConnection connection = new RecordingConnection(url);
                        OPENED.add(connection);
                        return connection;
                    }
                };
            }
            if ("https".equals(protocol))
            {
                return new URLStreamHandler()
                {
                    @Override
                    protected URLConnection openConnection(URL url)
                    {
                        RecordingSecureConnection connection = new RecordingSecureConnection(url);
                        OPENED.add(connection);
                        return connection;
                    }
                };
            }
            return null;
        });
    }

    @BeforeEach
    void resetConnections()
    {
        OPENED.clear();
        RESPONSE_BODY = "ok";
        RESPONSE_CODE = 200;
        STREAM_FAILURE = null;
    }

    @AfterEach
    void resetInsecureTlsSwitch()
    {
        HttpUtils.setInsecureTlsEnabled(false);
    }

    @Test
    void sendGetAppliesTimeouts()
    {
        HttpUtils.sendGet("http://example.test/get");

        assertSingleConnectionWithTimeouts();
    }

    @Test
    void sendPostAppliesTimeouts()
    {
        HttpUtils.sendPost("http://example.test/post", "k=v");

        assertSingleConnectionWithTimeouts();
    }

    @Test
    void sendGetStreamAppliesTimeouts()
    {
        HttpUtils.sendGetStream("http://example.test/stream", "", Map.of());

        assertSingleConnectionWithTimeouts();
    }

    @Test
    void sendPostJsonAppliesTimeouts()
    {
        HttpUtils.sendPostJson("http://example.test/json", "{}", Map.of());

        assertSingleConnectionWithTimeouts();
    }

    @Test
    void sendSslPostAppliesTimeouts()
    {
        HttpUtils.sendSSLPost("https://example.test/ssl", "k=v");

        assertSingleConnectionWithTimeouts();
    }

    private void assertSingleConnectionWithTimeouts()
    {
        assertEquals(1, OPENED.size());
        TimeoutRecorder connection = OPENED.get(0);
        assertEquals(EXPECTED_CONNECT_TIMEOUT, connection.getConnectTimeout(), "连接超时未设置");
        assertEquals(EXPECTED_READ_TIMEOUT, connection.getReadTimeout(), "读取超时未设置");
    }

    // ---------- BORY-12-0330: TLS 严格校验 + 日志脱敏 回归锚点 ----------

    @Test
    void sendSslPostIsStrictByDefault()
    {
        assertFalse(HttpUtils.isInsecureTlsEnabled(), "默认必须关闭宽松开关");

        HttpUtils.sendSSLPost("https://example.test/ssl", "k=v");

        RecordingSecureConnection connection = (RecordingSecureConnection) OPENED.get(0);
        assertNull(connection.capturedSocketFactory, "默认严格校验不得注入全信任 SSLSocketFactory");
        assertNull(connection.capturedHostnameVerifier, "默认严格校验不得覆盖 HostnameVerifier");
    }

    @Test
    void sendSslPostInsecureSwitchInstallsTlsOnlyTrustAnyWithAudit()
    {
        HttpUtils.setInsecureTlsEnabled(true);
        List<ILoggingEvent> events = captureHttpUtilsLogs(
                () -> HttpUtils.sendSSLPost("https://selfsigned.example.test/ssl", "access_token=v"));
        HttpUtils.setInsecureTlsEnabled(false);

        RecordingSecureConnection connection = (RecordingSecureConnection) OPENED.get(0);
        assertNotNull(connection.capturedSocketFactory, "显式开关打开后应装配宽松 SSLSocketFactory");
        assertNotNull(connection.capturedHostnameVerifier, "显式开关打开后应装配宽松 HostnameVerifier");
        assertTrue(connection.capturedHostnameVerifier.verify("wrong.host.test", null),
                "宽松模式主机名校验恒放行（仅开关打开时可达）");
        try (SSLSocket probe = (SSLSocket) connection.capturedSocketFactory.createSocket())
        {
            assertArrayEquals(new String[] { "TLSv1.3", "TLSv1.2" }, probe.getEnabledProtocols(),
                    "宽松模式工厂必须收窄到 TLS 1.2/1.3，不得回退 SSL/TLS1.0/1.1");
        }
        catch (java.io.IOException e)
        {
            throw new AssertionError("宽松工厂无法创建探测 socket", e);
        }

        String all = joinMessages(events);
        assertTrue(all.contains("TLS 审计") && all.contains("selfsigned.example.test"),
                "开关打开时每次请求应落含目标主机与调用方标识的 WARN 审计日志");
        assertFalse(all.contains("access_token=v"), "sendSSLPost 日志同样不得落 query 参数");
    }

    @Test
    void sendGetLogsPathAndMaskedSummaryOnly()
    {
        RESPONSE_BODY = "{\"code\":0,\"access_token\":\"AT-LEAK-CHECK-9f3a\",\"payload\":\""
                + "a".repeat(150) + "TAILMARKER300charsx" + "b".repeat(150) + "\"}";

        List<ILoggingEvent> events = captureHttpUtilsLogs(() -> HttpUtils.sendGet(
                "http://example.test/get", "access_token=QT-LEAK-001&uin=7"));
        String all = joinMessages(events);

        assertTrue(all.contains("sendGet - http://example.test/get"), "日志应保留去 query 的 URL path");
        assertFalse(all.contains("QT-LEAK-001"), "URL query 中的令牌不得落日志");
        assertFalse(all.contains("uin=7"), "URL query 不得整段落日志");
        assertFalse(all.contains("AT-LEAK-CHECK-9f3a"), "响应体中的令牌不得以明文落日志");
        assertFalse(all.contains("TAILMARKER300charsx"), "超出前缀长度的响应体内容不得落日志");
        assertTrue(all.contains("access_token\":\"***"), "敏感字段值应打码后保留排障线索");

        String recv = events.stream()
                .map(ILoggingEvent::getFormattedMessage)
                .filter(m -> m.startsWith("recv - "))
                .findFirst()
                .orElseThrow(() -> new AssertionError("缺少 recv 日志"));
        assertTrue(recv.startsWith("recv - length=" + RESPONSE_BODY.length()),
                "recv 日志应记录完整响应长度: " + recv);
    }

    @Test
    void sendPostJsonRequestLogsPathAndSummaryOnly()
    {
        RESPONSE_BODY = "{\"msg\":\"ok\",\"refresh_token\":\"RT-LEAK-777\"}";

        List<ILoggingEvent> events = captureHttpUtilsLogs(() -> HttpUtils.sendPostJson(
                "http://example.test/api", "{}",
                Map.of("access_token", "HDR-LEAK-888")));
        String all = joinMessages(events);

        assertTrue(all.contains("sendPOST - http://example.test/api"), "request 应记录去 query 的 path");
        assertFalse(all.contains("RT-LEAK-777"), "request 响应令牌不得明文落日志");
        assertFalse(all.contains("HDR-LEAK-888"), "请求头令牌本就未入日志，保持不回退");
        assertTrue(all.contains("refresh_token\":\"***"), "request recv 也应走脱敏摘要");
    }

    // ---------- N-217: 失败不得回落为空串 ----------

    /** 断网（ConnectException）：必须上抛且能认出是连接失败，不得返回空串 */
    @Test
    void connectFailureThrowsInsteadOfEmptyString()
    {
        STREAM_FAILURE = new ConnectException("Connection refused");

        ServiceException ex = assertThrows(ServiceException.class,
                () -> HttpUtils.sendGet("http://example.test/get", "access_token=QT-LEAK-217&uin=7", Map.of()));

        assertTrue(ex.getMessage().contains("连接失败"), "断网应识别为连接失败，实际=" + ex.getMessage());
        assertTrue(ex.getMessage().contains("http://example.test/get"), "异常消息应含去 query 的 path");
        assertFalse(ex.getMessage().contains("QT-LEAK-217"), "异常消息不得带 query 中的令牌");
    }

    /** 读超时：与断网在消息上可区分 */
    @Test
    void readTimeoutThrowsInsteadOfEmptyString()
    {
        STREAM_FAILURE = new SocketTimeoutException("Read timed out");

        ServiceException ex = assertThrows(ServiceException.class,
                () -> HttpUtils.sendPostJson("http://example.test/api", "{}", Map.of()));

        assertTrue(ex.getMessage().contains("超时"), "读超时应识别为超时，实际=" + ex.getMessage());
    }

    /** 401：只能靠 getResponseCode 分档（流的桩不抛异常），消息须带 401 与认证提示 */
    @Test
    void non2xx401ThrowsWithStatusAndAuthHint()
    {
        RESPONSE_CODE = 401;

        ServiceException ex = assertThrows(ServiceException.class,
                () -> HttpUtils.sendGet("http://example.test/get", "", Map.of()));

        assertTrue(ex.getMessage().contains("401"), "消息应含状态码 401，实际=" + ex.getMessage());
        assertTrue(ex.getMessage().contains("认证"), "401 应提示认证或授权失败，实际=" + ex.getMessage());
    }

    /** 500：与 401 措辞可区分，且错误响应体绝不当数据返回 */
    @Test
    void non2xx500IsDistinguishableFrom401AndNeverReturnsBody()
    {
        RESPONSE_CODE = 401;
        String auth401 = assertThrows(ServiceException.class,
                () -> HttpUtils.sendGet("http://example.test/get", "", Map.of())).getMessage();

        RESPONSE_CODE = 500;
        RESPONSE_BODY = "{\"error\":\"internal\"}";
        ServiceException ex = assertThrows(ServiceException.class,
                () -> HttpUtils.sendGet("http://example.test/get", "", Map.of()));

        assertTrue(ex.getMessage().contains("500"), "消息应含状态码 500，实际=" + ex.getMessage());
        assertTrue(ex.getMessage().contains("对端服务异常"), "5xx 应提示对端服务异常，实际=" + ex.getMessage());
        assertNotEquals(auth401, ex.getMessage(), "401 与 500 在异常消息上必须可区分");
        assertFalse(ex.getMessage().contains("internal"), "错误响应体不得拼进异常消息");
    }

    /** 4xx 带响应体：照样上抛，错误体绝不当数据返回 */
    @Test
    void non2xx400WithErrorBodyStillThrows()
    {
        RESPONSE_CODE = 400;
        RESPONSE_BODY = "{\"code\":400,\"msg\":\"bad request\"}";

        ServiceException ex = assertThrows(ServiceException.class,
                () -> HttpUtils.sendPostJson("http://example.test/api", "{}", Map.of()));

        assertTrue(ex.getMessage().contains("400"), "实际=" + ex.getMessage());
    }

    /** 旧版 sendGet(url, param, charset) 断网同样上抛 */
    @Test
    void legacySendGetThrowsOnConnectFailure()
    {
        STREAM_FAILURE = new ConnectException("Connection refused");

        ServiceException ex = assertThrows(ServiceException.class,
                () -> HttpUtils.sendGet("http://example.test/get", "q=1", "UTF-8"));

        assertTrue(ex.getMessage().contains("连接失败"), "实际=" + ex.getMessage());
    }

    /** 旧版 sendPost(url, param) 非 2xx 同样上抛 */
    @Test
    void legacySendPostThrowsOnNon2xx()
    {
        RESPONSE_CODE = 500;

        ServiceException ex = assertThrows(ServiceException.class,
                () -> HttpUtils.sendPost("http://example.test/post", "k=v"));

        assertTrue(ex.getMessage().contains("500"), "实际=" + ex.getMessage());
    }

    /** 旧版 sendSSLPost 断网同样上抛 */
    @Test
    void sendSslPostThrowsOnConnectFailure()
    {
        STREAM_FAILURE = new ConnectException("Connection refused");

        ServiceException ex = assertThrows(ServiceException.class,
                () -> HttpUtils.sendSSLPost("https://example.test/ssl", "k=v"));

        assertTrue(ex.getMessage().contains("连接失败"), "实际=" + ex.getMessage());
    }

    /** sendGetStream 对非 2xx 也不得把错误页当下载流交出去 */
    @Test
    void sendGetStreamThrowsOnNon2xx()
    {
        RESPONSE_CODE = 404;

        ServiceException ex = assertThrows(ServiceException.class,
                () -> HttpUtils.sendGetStream("http://example.test/stream", "", Map.of()));

        assertTrue(ex.getMessage().contains("404"), "实际=" + ex.getMessage());
    }

    /** 旧版 sendGet(url, param, charset) 同型缺陷，一并改为上抛 */
    @Test
    void legacySendGetThrowsOnNon2xx()
    {
        RESPONSE_CODE = 503;

        ServiceException ex = assertThrows(ServiceException.class,
                () -> HttpUtils.sendGet("http://example.test/get", "q=1", "UTF-8"));

        assertTrue(ex.getMessage().contains("503"), "实际=" + ex.getMessage());
        assertFalse(ex.getMessage().contains("q=1"), "异常消息不得带 query 明文");
    }

    /** 旧版 sendPost(url, param) 同型缺陷：断网必抛 */
    @Test
    void legacySendPostThrowsOnConnectFailure()
    {
        STREAM_FAILURE = new ConnectException("Connection refused");

        ServiceException ex = assertThrows(ServiceException.class,
                () -> HttpUtils.sendPost("http://example.test/post", "k=v"));

        assertTrue(ex.getMessage().contains("连接失败"), "实际=" + ex.getMessage());
    }

    /** 旧版 sendSSLPost 同型缺陷：非 2xx 必抛 */
    @Test
    void sendSslPostThrowsOnNon2xx()
    {
        RESPONSE_CODE = 500;

        ServiceException ex = assertThrows(ServiceException.class,
                () -> HttpUtils.sendSSLPost("https://example.test/ssl", "k=v"));

        assertTrue(ex.getMessage().contains("500"), "实际=" + ex.getMessage());
    }

    /** sendGetStream 与 request 统一失败契约：不再抛裸 RuntimeException */
    @Test
    void sendGetStreamUsesSameFailureContract()
    {
        STREAM_FAILURE = new ConnectException("Connection refused");

        ServiceException ex = assertThrows(ServiceException.class,
                () -> HttpUtils.sendGetStream("http://example.test/stream", "", Map.of()));

        assertTrue(ex.getMessage().contains("连接失败"), "实际=" + ex.getMessage());
    }

    /** 四个入口的读超时臂逐一上抛（旧三条与 request 的 catch 臂逐字同构，这里按入口各钉一次） */
    @Test
    void allEntryPointsThrowOnReadTimeout()
    {
        STREAM_FAILURE = new SocketTimeoutException("Read timed out");
        for (Runnable call : List.<Runnable>of(
                () -> HttpUtils.sendGet("http://example.test/g", "q=1", "UTF-8"),
                () -> HttpUtils.sendPost("http://example.test/p", "k=v"),
                () -> HttpUtils.sendSSLPost("https://example.test/s", "k=v"),
                () -> HttpUtils.sendGet("http://example.test/h", "q=1", Map.of()),
                () -> HttpUtils.sendGetStream("http://example.test/st", "", Map.of())))
        {
            ServiceException ex = assertThrows(ServiceException.class, call::run);
            assertTrue(ex.getMessage().contains("超时"), "实际=" + ex.getMessage());
        }
    }

    /** 四个入口的通用 IOException 臂同样上抛，不得落回空串 */
    @Test
    void allEntryPointsThrowOnGenericIoFailure()
    {
        STREAM_FAILURE = new IOException("Connection reset");
        for (Runnable call : List.<Runnable>of(
                () -> HttpUtils.sendGet("http://example.test/g", "q=1", "UTF-8"),
                () -> HttpUtils.sendPost("http://example.test/p", "k=v"),
                () -> HttpUtils.sendSSLPost("https://example.test/s", "k=v"),
                () -> HttpUtils.sendGet("http://example.test/h", "q=1", Map.of()),
                () -> HttpUtils.sendGetStream("http://example.test/st", "", Map.of())))
        {
            ServiceException ex = assertThrows(ServiceException.class, call::run);
            assertTrue(ex.getMessage().contains("调用失败"), "实际=" + ex.getMessage());
        }
    }

    /** 反向锚点：2xx 空响应体是合法空页，仍返回空串且不抛 */
    @Test
    void successWithEmptyBodyStillReturnsEmptyString()
    {
        RESPONSE_BODY = "";

        assertEquals("", HttpUtils.sendGet("http://example.test/get", "", Map.of()),
                "200 空响应体是合法空页，不得当失败");
    }

    private static String joinMessages(List<ILoggingEvent> events)
    {
        StringBuilder sb = new StringBuilder();
        for (ILoggingEvent event : events)
        {
            sb.append(event.getFormattedMessage()).append('\n');
        }
        return sb.toString();
    }

    private static List<ILoggingEvent> captureHttpUtilsLogs(Runnable action)
    {
        Logger logger = (Logger) LoggerFactory.getLogger(HttpUtils.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.setContext(logger.getLoggerContext());
        appender.start();
        logger.addAppender(appender);
        try
        {
            action.run();
        }
        finally
        {
            logger.detachAppender(appender);
            appender.stop();
        }
        return new ArrayList<>(appender.list);
    }

    private interface TimeoutRecorder
    {
        int getConnectTimeout();

        int getReadTimeout();
    }

    private static class RecordingConnection extends HttpURLConnection implements TimeoutRecorder
    {
        private int connectTimeout = -1;

        private int readTimeout = -1;

        RecordingConnection(URL url)
        {
            super(url);
        }

        @Override
        public int getConnectTimeout()
        {
            return connectTimeout;
        }

        @Override
        public int getReadTimeout()
        {
            return readTimeout;
        }

        @Override
        public void setConnectTimeout(int timeout)
        {
            connectTimeout = timeout;
        }

        @Override
        public void setReadTimeout(int timeout)
        {
            readTimeout = timeout;
        }

        @Override
        public void setRequestProperty(String key, String value)
        {
        }

        @Override
        public void setDoOutput(boolean doOutput)
        {
        }

        @Override
        public void setDoInput(boolean doInput)
        {
        }

        @Override
        public void connect()
        {
            connected = true;
        }

        @Override
        public void disconnect()
        {
        }

        @Override
        public boolean usingProxy()
        {
            return false;
        }

        @Override
        public int getResponseCode() throws IOException
        {
            return RESPONSE_CODE;
        }

        @Override
        public InputStream getInputStream() throws IOException
        {
            if (STREAM_FAILURE != null)
            {
                throw STREAM_FAILURE;
            }
            return new ByteArrayInputStream(RESPONSE_BODY.getBytes(StandardCharsets.UTF_8));
        }

        @Override
        public OutputStream getOutputStream()
        {
            return new ByteArrayOutputStream();
        }
    }

    private static final class RecordingSecureConnection extends HttpsURLConnection implements TimeoutRecorder
    {
        private int connectTimeout = -1;

        private int readTimeout = -1;

        SSLSocketFactory capturedSocketFactory;

        HostnameVerifier capturedHostnameVerifier;

        RecordingSecureConnection(URL url)
        {
            super(url);
        }

        @Override
        public int getConnectTimeout()
        {
            return connectTimeout;
        }

        @Override
        public int getReadTimeout()
        {
            return readTimeout;
        }

        @Override
        public void setConnectTimeout(int timeout)
        {
            connectTimeout = timeout;
        }

        @Override
        public void setReadTimeout(int timeout)
        {
            readTimeout = timeout;
        }

        @Override
        public void setRequestProperty(String key, String value)
        {
        }

        @Override
        public void setDoOutput(boolean doOutput)
        {
        }

        @Override
        public void setDoInput(boolean doInput)
        {
        }

        @Override
        public void setSSLSocketFactory(SSLSocketFactory socketFactory)
        {
            capturedSocketFactory = socketFactory;
        }

        @Override
        public void setHostnameVerifier(HostnameVerifier hostnameVerifier)
        {
            capturedHostnameVerifier = hostnameVerifier;
        }

        @Override
        public void connect()
        {
            connected = true;
        }

        @Override
        public void disconnect()
        {
        }

        @Override
        public boolean usingProxy()
        {
            return false;
        }

        @Override
        public String getCipherSuite()
        {
            return null;
        }

        @Override
        public Certificate[] getLocalCertificates()
        {
            return new Certificate[0];
        }

        @Override
        public Certificate[] getServerCertificates()
        {
            return new Certificate[0];
        }

        @Override
        public int getResponseCode() throws IOException
        {
            return RESPONSE_CODE;
        }

        @Override
        public InputStream getInputStream() throws IOException
        {
            if (STREAM_FAILURE != null)
            {
                throw STREAM_FAILURE;
            }
            return new ByteArrayInputStream(RESPONSE_BODY.getBytes(StandardCharsets.UTF_8));
        }

        @Override
        public OutputStream getOutputStream()
        {
            return new ByteArrayOutputStream();
        }
    }
}
