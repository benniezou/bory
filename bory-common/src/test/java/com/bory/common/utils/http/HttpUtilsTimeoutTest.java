package com.bory.common.utils.http;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLConnection;
import java.net.URLStreamHandler;
import java.security.cert.Certificate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.HostnameVerifier;
import javax.net.ssl.SSLSocketFactory;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 五个对外入口（sendGet / sendPost / sendSSLPost / sendGetStream / request）打开连接后
 * 都必须设置连接与读取超时，否则对端不可达或挂起响应时会长期占用请求线程。
 */
class HttpUtilsTimeoutTest
{
    private static final int EXPECTED_CONNECT_TIMEOUT = 5000;

    private static final int EXPECTED_READ_TIMEOUT = 30000;

    private static final List<TimeoutRecorder> OPENED = new ArrayList<>();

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
        public InputStream getInputStream()
        {
            return new ByteArrayInputStream("ok".getBytes());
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
        }

        @Override
        public void setHostnameVerifier(HostnameVerifier hostnameVerifier)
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
        public InputStream getInputStream()
        {
            return new ByteArrayInputStream("ok".getBytes());
        }

        @Override
        public OutputStream getOutputStream()
        {
            return new ByteArrayOutputStream();
        }
    }
}
