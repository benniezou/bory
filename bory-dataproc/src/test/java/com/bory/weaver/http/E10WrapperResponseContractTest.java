package com.bory.weaver.http;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import com.bory.common.exception.ServiceException;
import com.bory.common.json.BoryJsonException;
import com.bory.weaver.pojo.NormalRes;
import com.bory.weaver.pojo.dept.params.DeptListParam;
import com.bory.weaver.pojo.dept.params.DeptParamVo;
import com.bory.weaver.pojo.dept.params.DeptSyncData;
import com.bory.weaver.pojo.dept.params.DeptSyncDataRule;
import com.bory.weaver.pojo.dept.params.DeptSyncRequest;
import com.bory.weaver.pojo.dept.res.DeptCreate;
import com.bory.weaver.pojo.dept.res.DeptDisable;
import com.bory.weaver.pojo.eb.params.form.EbFormVo;
import com.bory.weaver.pojo.eb.params.table.EbTableVo;
import com.bory.weaver.pojo.auth.params.AccessTokenParam;
import com.sun.net.httpserver.HttpServer;

/**
 * N-211/N-217②：weaver http wrapper 统一三层响应判据（空响应 / 非法 JSON / null body），
 * 缺 data 或 data 非数组明确抛 ServiceException，失败异常保留 cause。
 */
class E10WrapperResponseContractTest
{
    private final AuthService authService = new AuthService();
    private final DeptService deptService = new DeptService();

    @Test
    @DisplayName("AuthService：HTML 响应抛 ServiceException 并保留 BoryJsonException cause")
    void authServiceRejectsHtmlResponseWithCause() throws IOException
    {
        HttpServer server = startServer(200, "<html>E10 login</html>");
        try
        {
            String baseUrl = baseUrl(server);
            ServiceException tokenEx = assertFailure(
                    () -> authService.getAuthAccessToken(tokenParam(), baseUrl, null),
                    "调用失败", "不是合法 JSON");
            assertTrue(tokenEx.getCause() instanceof BoryJsonException);
            ServiceException profileEx = assertFailure(
                    () -> authService.getProfile("TK-1", baseUrl, null),
                    "调用失败", "不是合法 JSON");
            assertTrue(profileEx.getCause() instanceof BoryJsonException);
        }
        finally
        {
            server.stop(0);
        }
    }

    @Test
    @DisplayName("AuthService：空响应与 null body 按调用失败上抛，不返回 null")
    void authServiceRejectsEmptyAndNullBodyResponses() throws IOException
    {
        HttpServer emptyServer = startServer(200, "");
        try
        {
            String baseUrl = baseUrl(emptyServer);
            assertFailure(() -> authService.getAuthAccessToken(tokenParam(), baseUrl, null),
                    "调用失败", "无响应或返回为空");
            assertFailure(() -> authService.getProfile("TK-1", baseUrl, null),
                    "调用失败", "无响应或返回为空");
        }
        finally
        {
            emptyServer.stop(0);
        }

        HttpServer nullServer = startServer(200, "null");
        try
        {
            String baseUrl = baseUrl(nullServer);
            assertFailure(() -> authService.getAuthAccessToken(tokenParam(), baseUrl, null),
                    "调用失败", "不是合法 JSON 对象");
            assertFailure(() -> authService.getProfile("TK-1", baseUrl, null),
                    "调用失败", "不是合法 JSON 对象");
        }
        finally
        {
            nullServer.stop(0);
        }
    }

    @Test
    @DisplayName("wrapper 层：断网 / 401 / 500 给出可区分失败，且不返回空页")
    void authServiceDistinguishesDisconnectedUnauthorizedAndServerErrors() throws IOException
    {
        HttpServer unauthorized = startServer(401, "{\"code\":401}");
        try
        {
            ServiceException ex = assertFailure(
                    () -> authService.getAuthAccessToken(tokenParam(), baseUrl(unauthorized), null),
                    "远程接口返回状态码 401", "认证或授权失败");
            assertTrue(ex.getMessage().contains("/papi/sso/oauth2.0/accessToken"),
                    "401 不得被当成空响应或成功");
        }
        finally
        {
            unauthorized.stop(0);
        }

        HttpServer broken = startServer(500, "{\"code\":500}");
        try
        {
            assertFailure(() -> authService.getAuthAccessToken(tokenParam(), baseUrl(broken), null),
                    "500", "对端服务异常");
        }
        finally
        {
            broken.stop(0);
        }

        HttpServer probe = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        probe.start();
        int closedPort = probe.getAddress().getPort();
        probe.stop(0);
        assertFailure(
                () -> authService.getAuthAccessToken(tokenParam(), "http://127.0.0.1:" + closedPort, null),
                "连接失败");
    }

    @Test
    @DisplayName("DeptService：HTML 与空响应经统一判据抛 ServiceException")
    void deptTransferHelpersRejectHtmlAndEmptyResponses()
    {
        ServiceException htmlResult = assertFailure(() -> deptService.transferResult("<html>404</html>"),
                "调用失败", "不是合法 JSON");
        assertTrue(htmlResult.getCause() instanceof BoryJsonException);
        ServiceException htmlList = assertFailure(() -> deptService.transferListResult("<html>404</html>"),
                "调用失败", "不是合法 JSON");
        assertTrue(htmlList.getCause() instanceof BoryJsonException);

        assertFailure(() -> deptService.transferResult(""), "调用失败", "无响应或返回为空");
        assertFailure(() -> deptService.transferListResult(""), "调用失败", "无响应或返回为空");
        assertFailure(() -> deptService.transferResult("null"), "调用失败", "不是合法 JSON 对象");
        assertFailure(() -> deptService.transferListResult("null"), "调用失败", "不是合法 JSON 对象");
    }

    @Test
    @DisplayName("DeptService：transferResult 缺 data 或 data 非对象明确抛 ServiceException")
    void deptTransferResultRejectsMissingOrNonObjectData()
    {
        assertFailure(() -> deptService.transferResult("{\"message\":{\"code\":\"0\",\"msg\":\"success\"}}"),
                "缺少 data");
        assertFailure(() -> deptService.transferResult("{\"data\":\"not-object\",\"message\":{\"code\":\"0\"}}"),
                "data 不是对象");
    }

    @Test
    @DisplayName("DeptService：transferListResult 缺 data 或 data 非数组明确抛 ServiceException")
    void deptTransferListResultRejectsMissingOrNonArrayData()
    {
        assertFailure(() -> deptService.transferListResult("{\"message\":{\"code\":\"0\",\"msg\":\"success\"}}"),
                "缺少 data");
        assertFailure(() -> deptService.transferListResult("{\"data\":{},\"message\":{\"code\":\"0\"}}"),
                "data 不是数组");
        assertFailure(() -> deptService.transferListResult("{\"data\":\"x\",\"message\":{\"code\":\"0\"}}"),
                "data 不是数组");
    }

    @Test
    @DisplayName("DeptService：合法响应仍按原结构解析 data 与 message")
    void deptTransferHelpersParseValidEnvelopes()
    {
        NormalRes<DeptCreate> created = deptService.transferResult(
                "{\"data\":{\"depId\":123},\"message\":{\"code\":\"0\",\"msg\":\"success\"}}");
        assertNotNull(created.getData());
        assertEquals(123L, created.getData().getDepId());
        assertEquals("0", created.getMessage().getCode());

        NormalRes<List<DeptDisable>> list = deptService.transferListResult(
                "{\"data\":[{\"id\":456,\"status\":\"1\"}],\"message\":{\"code\":\"0\"}}");
        assertEquals(1, list.getData().size());
        assertEquals(456L, list.getData().get(0).getId());
        assertEquals("1", list.getData().get(0).getStatus());
        assertEquals("0", list.getMessage().getCode());
    }

    @Test
    @DisplayName("DeptService：CRUD 与同步接口对空响应和 HTML 统一按调用失败上抛")
    void deptWrapperMethodsRejectEmptyAndHtmlResponses() throws IOException
    {
        assertWrapperFailures("", "调用失败", "无响应或返回为空");
        assertWrapperFailures("<html>404</html>", "调用失败", "不是合法 JSON");
    }

    private void assertWrapperFailures(String body, String... expected) throws IOException
    {
        HttpServer server = startServer(200, body);
        try
        {
            String baseUrl = baseUrl(server);
            DeptListParam listParam = new DeptListParam("TK", "1", "0", 1L);
            DeptParamVo createParam = new DeptParamVo(1L, "TK", "测试部", "desc", 1, "D001");
            DeptParamVo updateParam = new DeptParamVo(1L, "TK", "测试部", "desc", 1, "D001", 2L);
            List<Long> ids = List.of(1L, 2L);
            DeptSyncData dept = new DeptSyncData();
            dept.setName("测试部");
            dept.setParent("总部");
            dept.setStatus("1");
            DeptSyncRequest syncRequest = new DeptSyncRequest("TK", List.of(dept),
                    new DeptSyncDataRule("name", null));
            Executable[] calls = {
                    () -> deptService.syncDepartment(syncRequest, baseUrl, null),
                    () -> deptService.listDeptV2(listParam, baseUrl, null),
                    () -> deptService.createDeptV2(createParam, baseUrl, null),
                    () -> deptService.updateDeptV2(updateParam, baseUrl, null),
                    () -> deptService.delDeptV2("TK", 2L, baseUrl, null),
                    () -> deptService.getDeptV2("TK", 2L, baseUrl, null),
                    () -> deptService.findUpdateDepartmentV2("TK", "2026-01-01", "2026-01-02", baseUrl, null),
                    () -> deptService.disableDepartmentV2("TK", ids, baseUrl, null),
                    () -> deptService.enableDepartmentV2("TK", ids, baseUrl, null)
            };
            for (Executable call : calls)
            {
                ServiceException ex = assertFailure(call, expected);
                if ("<html>404</html>".equals(body))
                {
                    assertTrue(ex.getCause() instanceof BoryJsonException, "HTML 响应须保留解析失败 cause");
                }
            }
        }
        finally
        {
            server.stop(0);
        }
    }

    @Test
    @DisplayName("v1 wrapper（EbFormService / EbTableService）：空响应与 HTML 抛 ServiceException")
    void legacyV1WrappersRejectEmptyAndHtmlResponses() throws IOException
    {
        EbFormVo formVo = new EbFormVo();
        formVo.setAccessToken("TK");
        formVo.setUserid(1L);
        formVo.setObjId(2L);
        formVo.setIsReturnDetail("y");
        formVo.setDataId(3L);
        EbTableVo tableVo = new EbTableVo();
        tableVo.setAccessToken("TK");
        tableVo.setUserid(1L);
        tableVo.setListId(4L);
        EbFormService formService = new EbFormService();
        EbTableService tableService = new EbTableService();

        assertLegacyV1Failures(formService, tableService, formVo, tableVo, "", "调用失败", "无响应或返回为空");
        assertLegacyV1Failures(formService, tableService, formVo, tableVo, "<html>404</html>",
                "调用失败", "不是合法 JSON");
    }

    private void assertLegacyV1Failures(EbFormService formService, EbTableService tableService,
                                        EbFormVo formVo, EbTableVo tableVo, String body,
                                        String... expected) throws IOException
    {
        HttpServer server = startServer(200, body);
        try
        {
            String baseUrl = baseUrl(server);
            Executable[] calls = {
                    () -> formService.getFields(formVo, baseUrl, null),
                    () -> formService.getDetail(formVo, baseUrl, null),
                    () -> tableService.getSearchFilters(tableVo, baseUrl, null),
                    () -> tableService.listInit(tableVo, baseUrl, null),
                    () -> tableService.getListPermission(tableVo, baseUrl, null),
                    () -> tableService.getListDatas(tableVo, baseUrl, null)
            };
            for (Executable call : calls)
            {
                ServiceException ex = assertFailure(call, expected);
                if ("<html>404</html>".equals(body))
                {
                    assertTrue(ex.getCause() instanceof BoryJsonException, "HTML 响应须保留解析失败 cause");
                }
            }
        }
        finally
        {
            server.stop(0);
        }
    }

    private static ServiceException assertFailure(Executable call, String... expectedFragments)
    {
        ServiceException ex = assertThrows(ServiceException.class, call);
        for (String fragment : expectedFragments)
        {
            assertTrue(ex.getMessage() != null && ex.getMessage().contains(fragment),
                    "期望消息包含[" + fragment + "]，实际：" + ex.getMessage());
        }
        return ex;
    }

    private static AccessTokenParam tokenParam()
    {
        return new AccessTokenParam("CLIENT-1", "SECRET-1", "authorization_code",
                "ST-57-xxx", "https://bory.example.com/oauth/callback");
    }

    private static HttpServer startServer(int status, String body) throws IOException
    {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            exchange.getRequestBody().readAllBytes();
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
            exchange.sendResponseHeaders(status, bytes.length == 0 ? -1 : bytes.length);
            if (bytes.length > 0)
            {
                try (OutputStream out = exchange.getResponseBody())
                {
                    out.write(bytes);
                }
            }
        });
        server.start();
        return server;
    }

    private static String baseUrl(HttpServer server)
    {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }
}
