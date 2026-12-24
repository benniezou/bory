package com.bory.wecom;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import com.bory.dataproc.outbound.config.OutboundProperties;
import com.bory.dataproc.outbound.policy.UrlSecurityValidator;
import com.bory.wecom.config.WecomProperties;

/** 企业微信本地 Mock 夹具：复用环回钉扎口径，不往生产配置里加「允许内网」开关。 */
final class WecomTestSupport
{
    static final String CREDENTIAL_KEY = "WECOM_CORP_SECRET";
    static final String CORP_ID = "wwdemo0001";

    private WecomTestSupport()
    {
    }

    static OutboundProperties outboundProps(int port)
    {
        OutboundProperties props = new OutboundProperties();
        List<Integer> ports = new ArrayList<>(props.getHttp().getAllowedPorts());
        ports.add(port);
        props.getHttp().setAllowedPorts(ports);
        return props;
    }

    static UrlSecurityValidator loopbackValidator(OutboundProperties props)
    {
        return new UrlSecurityValidator(props.getHttp())
        {
            @Override
            public List<InetAddress> resolveAndCheck(String host)
            {
                try
                {
                    return List.of(InetAddress.getByName("127.0.0.1"));
                }
                catch (Exception e)
                {
                    throw new TargetRejectedException("DNS_UNRESOLVED", host);
                }
            }
        };
    }

    static WecomProperties wecomProps(int port)
    {
        WecomProperties props = new WecomProperties();
        props.setBaseUrl("http://127.0.0.1:" + port);
        props.setCorpId(CORP_ID);
        props.setAgentId(1000002);
        props.setCredentialKey(CREDENTIAL_KEY);
        props.setTenantId("T_WECOM");
        props.setAlertUserId("zhangsan");
        return props;
    }

    static Map<String, String> query(HttpExchange ex)
    {
        Map<String, String> out = new HashMap<>();
        String raw = ex.getRequestURI().getRawQuery();
        if (raw == null)
        {
            return out;
        }
        for (String pair : raw.split("&"))
        {
            int i = pair.indexOf('=');
            if (i > 0)
            {
                out.put(URLDecoder.decode(pair.substring(0, i), StandardCharsets.UTF_8),
                        URLDecoder.decode(pair.substring(i + 1), StandardCharsets.UTF_8));
            }
        }
        return out;
    }

    static void json(HttpExchange ex, int status, String body) throws IOException
    {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        ex.sendResponseHeaders(status, bytes.length);
        try (var os = ex.getResponseBody())
        {
            os.write(bytes);
        }
    }

    static final class StubServer implements AutoCloseable
    {
        private final HttpServer server;

        StubServer(HttpHandler handler) throws IOException
        {
            server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
            server.createContext("/", handler);
            server.start();
        }

        String baseUrl()
        {
            return "http://127.0.0.1:" + server.getAddress().getPort();
        }

        int port()
        {
            return server.getAddress().getPort();
        }

        @Override
        public void close()
        {
            server.stop(0);
        }
    }
}
