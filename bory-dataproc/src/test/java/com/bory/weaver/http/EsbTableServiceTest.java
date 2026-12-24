package com.bory.weaver.http;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.bory.common.exception.ServiceException;
import com.sun.net.httpserver.HttpServer;

/** E10 ESB 数据接口容错契约：错误码透出、非 JSON/空响应/缺 data 不再抛 NPE。 */
class EsbTableServiceTest
{
    private final EsbTableService service = new EsbTableService();
    private HttpServer server;
    private String baseUrl;

    @BeforeEach
    void startServer() throws IOException
    {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        register("/ok", "{\"code\":\"0\",\"data\":[{\"id\":1}]}");
        register("/ok-null", "{\"code\":\"0\",\"data\":null}");
        register("/token-invalid", "{\"code\":\"1012\",\"msg\":\"参数access_token值失效\",\"status\":400}");
        register("/no-data", "{\"code\":\"0\",\"msg\":\"SUCCESS\"}");
        register("/empty", "");
        register("/html", "<html>404</html>");
        server.start();
        baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
    }

    @AfterEach
    void stopServer()
    {
        server.stop(0);
    }

    @Test
    @DisplayName("正常返回解析 data 列表")
    void parsesDataList()
    {
        List<?> rows = service.getEsbTable(baseUrl + "/ok", new HashMap<>(), null);
        assertEquals(1, rows.size());
    }

    @Test
    @DisplayName("data 为 null 返回空列表而非 null")
    void nullDataReturnsEmptyList()
    {
        assertTrue(service.getEsbTable(baseUrl + "/ok-null", new HashMap<>(), null).isEmpty());
    }

    @Test
    @DisplayName("E10 错误码透出 code 与 msg，便于定位失效令牌")
    void surfacesE10Error()
    {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.getEsbTable(baseUrl + "/token-invalid", new HashMap<>(), null));
        assertTrue(ex.getMessage().contains("1012"));
        assertTrue(ex.getMessage().contains("access_token"));
    }

    @Test
    @DisplayName("缺少 data 字段、空响应、非 JSON 均抛出可读异常")
    void rejectsMalformedResponses()
    {
        assertTrue(assertThrows(ServiceException.class,
                () -> service.getEsbTable(baseUrl + "/no-data", new HashMap<>(), null))
                .getMessage().contains("data"));
        assertThrows(ServiceException.class, () -> service.getEsbTable(baseUrl + "/empty", new HashMap<>(), null));
        assertThrows(ServiceException.class, () -> service.getEsbTable(baseUrl + "/html", new HashMap<>(), null));
    }

    private void register(String path, String body)
    {
        server.createContext(path, exchange -> {
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
            exchange.sendResponseHeaders(200, bytes.length == 0 ? -1 : bytes.length);
            if (bytes.length > 0)
            {
                try (OutputStream out = exchange.getResponseBody())
                {
                    out.write(bytes);
                }
            }
        });
    }
}
