package com.bory.weaver.http;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.alibaba.fastjson2.JSONObject;
import com.bory.common.exception.ServiceException;
import com.bory.weaver.pojo.dept.params.DeptSyncData;
import com.bory.weaver.pojo.dept.params.DeptSyncDataRule;
import com.bory.weaver.pojo.dept.params.DeptSyncMultiObj;
import com.bory.weaver.pojo.dept.params.DeptSyncRequest;
import com.sun.net.httpserver.HttpServer;

/** E10「同步部门」协议契约：POST JSON 到 syncDepartment，请求体字段对齐官方文档。 */
class DeptServiceSyncDepartmentTest
{
    private final DeptService deptService = new DeptService();
    private HttpServer server;
    private String baseUrl;
    private final AtomicReference<String> method = new AtomicReference<>();
    private final AtomicReference<String> path = new AtomicReference<>();
    private final AtomicReference<String> contentType = new AtomicReference<>();
    private final AtomicReference<String> body = new AtomicReference<>();

    @BeforeEach
    void startServer() throws IOException
    {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext(DeptService.SYNC_DEPARTMENT_PATH, exchange -> {
            method.set(exchange.getRequestMethod());
            path.set(exchange.getRequestURI().getPath());
            contentType.set(exchange.getRequestHeaders().getFirst("Content-Type"));
            body.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] bytes = "{\"code\":\"0\",\"msg\":\"SUCCESS\",\"data\":{\"success\":1}}".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream out = exchange.getResponseBody())
            {
                out.write(bytes);
            }
        });
        server.start();
        baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
    }

    @AfterEach
    void stopServer()
    {
        server.stop(0);
    }

    @Test
    @DisplayName("POST JSON 到 /papi/openapi/api/hrm/restful/syncDepartment，请求体含 access_token/data/dataRule")
    void postsE10SyncDepartmentContract()
    {
        DeptSyncData dept = new DeptSyncData();
        dept.setName("测试部");
        dept.setCode("D001");
        dept.setParent("总部");
        dept.setStatus("1");
        dept.setDisporder(10);
        DeptSyncMultiObj multi = new DeptSyncMultiObj();
        multi.setName(Map.of("7", "测试部", "8", "Test Dept"));
        dept.setMultiObj(multi);

        DeptSyncRequest request = new DeptSyncRequest("TK-ACCESS-1", List.of(dept),
                new DeptSyncDataRule("code", "job_num"));

        JSONObject result = deptService.syncDepartment(request, baseUrl, null);

        assertEquals("0", result.getString("code"));
        assertEquals("POST", method.get());
        assertEquals("/papi/openapi/api/hrm/restful/syncDepartment", path.get());
        assertTrue(contentType.get().startsWith("application/json"));

        JSONObject sent = JSONObject.parseObject(body.get());
        assertEquals("TK-ACCESS-1", sent.getString("access_token"));
        JSONObject item = sent.getJSONArray("data").getJSONObject(0);
        assertEquals("测试部", item.getString("name"));
        assertEquals("D001", item.getString("code"));
        assertEquals("总部", item.getString("parent"));
        assertEquals("1", item.getString("status"));
        assertEquals(10, item.getIntValue("disporder"));
        assertEquals("Test Dept", item.getJSONObject("multiObj").getJSONObject("name").getString("8"));
        JSONObject rule = sent.getJSONObject("dataRule");
        assertEquals("code", rule.getString("department"));
        assertEquals("job_num", rule.getString("employee"));
    }

    @Test
    @DisplayName("必填项缺失时直接拒绝，不发起 HTTP 请求")
    void rejectsMissingRequiredFields()
    {
        assertThrows(ServiceException.class, () -> deptService.syncDepartment(null, baseUrl, null));
        assertTrue(assertThrows(ServiceException.class,
                () -> deptService.syncDepartment(new DeptSyncRequest(" ", List.of(new DeptSyncData()), new DeptSyncDataRule("name", null)),
                        baseUrl, null)).getMessage().contains("access_token"));
        assertTrue(assertThrows(ServiceException.class,
                () -> deptService.syncDepartment(new DeptSyncRequest("TK", List.of(), new DeptSyncDataRule("name", null)),
                        baseUrl, null)).getMessage().contains("data"));
        assertTrue(assertThrows(ServiceException.class,
                () -> deptService.syncDepartment(new DeptSyncRequest("TK", List.of(dept(null, "总部", null)), new DeptSyncDataRule("name", null)),
                        baseUrl, null)).getMessage().contains("name"));
        assertTrue(assertThrows(ServiceException.class,
                () -> deptService.syncDepartment(new DeptSyncRequest("TK", List.of(dept("测试部", " ", null)), new DeptSyncDataRule("name", null)),
                        baseUrl, null)).getMessage().contains("parent"));
        assertTrue(assertThrows(ServiceException.class,
                () -> deptService.syncDepartment(new DeptSyncRequest("TK", List.of(dept("测试部", "总部", "2")), new DeptSyncDataRule("name", null)),
                        baseUrl, null)).getMessage().contains("status"));
        assertTrue(assertThrows(ServiceException.class,
                () -> deptService.syncDepartment(new DeptSyncRequest("TK", List.of(dept("测试部", "总部", "1")), null),
                        baseUrl, null)).getMessage().contains("dataRule.department"));
    }

    private static DeptSyncData dept(String name, String parent, String status)
    {
        DeptSyncData d = new DeptSyncData();
        d.setName(name);
        d.setParent(parent);
        d.setStatus(status);
        return d;
    }
}
